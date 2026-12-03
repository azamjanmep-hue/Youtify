package com.azam.bgplayer.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.azam.bgplayer.MainActivity
import com.azam.bgplayer.data.DownloadStore
import com.azam.bgplayer.data.LibraryStore
import com.azam.bgplayer.data.Track
import com.azam.bgplayer.data.YouTubeRepo
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground media service. Runs ExoPlayer outside the Activity so audio keeps
 * playing with the screen off / app closed, and exposes a MediaSession so the
 * notification, lock screen, Bluetooth headset and car controls all work.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val retried = mutableSetOf<String>()
    private var fetchingRelated = false

    private companion object { const val TAG = "Youtify" }

    override fun onCreate() {
        super.onCreate()

        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)

        // Media items carry the YouTube watch URL; it is turned into the real
        // audio URL here, on ExoPlayer's loading thread, only when it is needed.
        // DefaultDataSource = http + local files (downloaded songs are file:// URIs).
        val upstream = DefaultDataSource.Factory(this, http)
        val resolving = ResolvingDataSource.Factory(upstream) { spec: DataSpec ->
            val uri = spec.uri.toString()
            val local = DownloadStore.localUri(uri)
            if (local != null) {
                // Downloaded: play from the phone, works without internet.
                spec.buildUpon().setUri(local).build()
            } else if (YouTubeRepo.isYouTube(uri)) {
                val stream = YouTubeRepo.streamUrl(uri)
                val headers = spec.httpRequestHeaders.toMutableMap()
                headers["User-Agent"] = YouTubeRepo.userAgentFor(stream)
                val b = spec.buildUpon().setUri(Uri.parse(stream))
                if (YouTubeRepo.needsPost(stream)) {
                    headers["Origin"] = "https://www.youtube.com"
                    headers["Referer"] = "https://www.youtube.com/"
                    b.setHttpMethod(DataSpec.HTTP_METHOD_POST)
                        .setHttpBody(byteArrayOf(0x78, 0))
                }
                b.setHttpRequestHeaders(headers).build()
            } else spec
        }

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(resolving))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true) // pause when headphones unplug
            .setWakeMode(C.WAKE_MODE_NETWORK)  // keep CPU + Wi-Fi awake with screen off
            .build()
        player.addListener(listener)
        SleepTimer.attach(player) { stopSelf() }

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        session = MediaSession.Builder(this, player)
            .setCallback(callback)
            .setSessionActivity(openApp)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Swiping the app away keeps music playing; stop only if nothing is playing. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        SleepTimer.detach()
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private val callback = object : MediaSession.Callback {
        // URIs are not sent across from the UI; rebuild them from the media id.
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(
                mediaItems.map { it.buildUpon().setUri(it.mediaId).build() }.toMutableList()
            )
    }

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val item = mediaItem ?: return
            LibraryStore.addRecent(Track.fromMediaItem(item))

            // Pre-resolve the next song so the switch is quick.
            if (player.hasNextMediaItem()) {
                val nextId = player.getMediaItemAt(player.nextMediaItemIndex).mediaId
                if (!DownloadStore.isDownloaded(nextId)) scope.launch(Dispatchers.IO) { runCatching { YouTubeRepo.streamUrl(nextId) } }
            }
            // Spotify-style radio: keep the queue going with similar songs.
            if (player.currentMediaItemIndex >= player.mediaItemCount - 2) appendRelated(item.mediaId)
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "Playback failed", error)
            val id = player.currentMediaItem?.mediaId ?: return
            if (retried.add(id)) {
                // Usually an expired/blocked stream URL: fetch a fresh one and retry once.
                YouTubeRepo.invalidate(id)
                val pos = player.currentPosition
                player.prepare()
                player.seekTo(pos)
                player.play()
                return
            }
            // Second failure: tell the user why instead of skipping silently.
            val cause = generateSequence(error as Throwable) { it.cause }.last()
            Toast.makeText(
                this@PlaybackService,
                "Can't play: ${cause.message ?: cause.javaClass.simpleName}",
                Toast.LENGTH_LONG
            ).show()
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.prepare()
                player.play()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) player.currentMediaItem?.mediaId?.let { retried.remove(it) }
        }
    }

    private fun appendRelated(url: String) {
        if (fetchingRelated || !YouTubeRepo.isYouTube(url)) return
        fetchingRelated = true
        scope.launch {
            val related = withContext(Dispatchers.IO) {
                runCatching { YouTubeRepo.related(url) }.getOrNull()
            }
            fetchingRelated = false
            if (related.isNullOrEmpty()) return@launch
            val inQueue = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }.toSet()
            val fresh = related.filter { it.url !in inQueue }.take(6).map { it.toMediaItem() }
            if (fresh.isNotEmpty()) player.addMediaItems(fresh)
        }
    }
}
