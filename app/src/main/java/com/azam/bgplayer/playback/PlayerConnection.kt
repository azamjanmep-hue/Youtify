package com.azam.bgplayer.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.azam.bgplayer.data.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayerUiState(
    val current: Track? = null,
    val isPlaying: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val queue: List<Track> = emptyList(),
    val index: Int = -1,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF
)

/** UI-side remote control for [PlaybackService]. */
class PlayerConnection(context: Context) {

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var controller: MediaController? = null
    private val pending = mutableListOf<(MediaController) -> Unit>()

    private val future = MediaController.Builder(
        context,
        SessionToken(context, ComponentName(context, PlaybackService::class.java))
    ).buildAsync()

    init {
        future.addListener({
            val c = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = c
            c.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) = refresh()
            })
            pending.forEach { it(c) }
            pending.clear()
            refresh()
        }, ContextCompat.getMainExecutor(context))
    }

    private fun withController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else pending.add(block)
    }

    private fun durationOf(c: MediaController, current: Track?): Long {
        val d = c.duration
        return if (d != C.TIME_UNSET && d > 0) d else (current?.durationSec ?: 0) * 1000
    }

    fun refresh() {
        val c = controller ?: return
        val current = c.currentMediaItem?.let(Track::fromMediaItem)
        _state.value = PlayerUiState(
            current = current,
            isPlaying = c.isPlaying,
            buffering = c.playbackState == Player.STATE_BUFFERING,
            positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = durationOf(c, current),
            queue = (0 until c.mediaItemCount).map { Track.fromMediaItem(c.getMediaItemAt(it)) },
            index = c.currentMediaItemIndex,
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode
        )
    }

    /** Cheap update for the seek bar, called a couple of times a second. */
    fun tick() {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        val s = _state.value
        _state.value = s.copy(
            positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = durationOf(c, s.current)
        )
    }

    fun playList(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        withController {
            it.setMediaItems(tracks.map(Track::toMediaItem), startIndex.coerceIn(0, tracks.size - 1), 0L)
            it.prepare()
            it.play()
        }
    }

    fun playNext(track: Track) = withController { c ->
        if (c.mediaItemCount == 0) playList(listOf(track))
        else c.addMediaItem(c.currentMediaItemIndex + 1, track.toMediaItem())
    }

    fun addToQueue(track: Track) = withController { c ->
        if (c.mediaItemCount == 0) playList(listOf(track)) else c.addMediaItem(track.toMediaItem())
    }

    fun toggle() = withController {
        if (it.isPlaying) it.pause()
        else {
            if (it.playbackState == Player.STATE_IDLE) it.prepare()
            it.play()
        }
    }

    fun next() = withController { it.seekToNext() }
    fun previous() = withController { it.seekToPrevious() }
    fun seekTo(ms: Long) = withController { it.seekTo(ms) }
    fun skipTo(index: Int) = withController {
        it.seekToDefaultPosition(index)
        it.play()
    }
    fun removeAt(index: Int) = withController { it.removeMediaItem(index) }
    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun release() {
        MediaController.releaseFuture(future)
        controller = null
    }
}
