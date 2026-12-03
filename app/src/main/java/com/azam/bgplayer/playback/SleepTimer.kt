package com.azam.bgplayer.playback

import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Sleep timer: when time is up the music fades out, playback stops,
 * the notification goes away and the app closes.
 *
 * PlaybackService calls [attach] / [detach]; MainActivity listens to [closeApp].
 */
object SleepTimer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null
    private var player: Player? = null
    private var onStop: (() -> Unit)? = null

    private val _remainingMs = MutableStateFlow<Long?>(null)
    /** Time left in ms, or null when no countdown is running. */
    val remainingMs: StateFlow<Long?> = _remainingMs.asStateFlow()

    private val _endOfTrack = MutableStateFlow(false)
    /** True when the timer is set to "end of current song". */
    val endOfTrack: StateFlow<Boolean> = _endOfTrack.asStateFlow()

    private val _closeApp = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Emits once when the timer finishes – MainActivity closes itself. */
    val closeApp: SharedFlow<Unit> = _closeApp.asSharedFlow()

    val isActive: Boolean get() = _remainingMs.value != null || _endOfTrack.value

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (_endOfTrack.value &&
                (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
            ) fire(fade = false)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (_endOfTrack.value && playbackState == Player.STATE_ENDED) fire(fade = false)
        }
    }

    /** Called from PlaybackService.onCreate() once the ExoPlayer exists. */
    fun attach(player: Player, onStop: () -> Unit) {
        detach()
        this.player = player
        this.onStop = onStop
        player.addListener(listener)
    }

    /** Called from PlaybackService.onDestroy(). */
    fun detach() {
        player?.removeListener(listener)
        player = null
        onStop = null
    }

    fun start(minutes: Int) = startMs(minutes * 60_000L)

    /** Adds time to a running countdown (or starts one). */
    fun extend(minutes: Int) = startMs((_remainingMs.value ?: 0L) + minutes * 60_000L)

    fun startEndOfTrack() {
        cancel()
        _endOfTrack.value = true
    }

    fun cancel() {
        tickJob?.cancel()
        tickJob = null
        _remainingMs.value = null
        _endOfTrack.value = false
    }

    private fun startMs(durationMs: Long) {
        cancel()
        val endAt = SystemClock.elapsedRealtime() + durationMs
        _remainingMs.value = durationMs
        tickJob = scope.launch {
            while (true) {
                val left = endAt - SystemClock.elapsedRealtime()
                if (left <= 0) break
                _remainingMs.value = left
                delay(minOf(1_000L, left))
            }
            fire(fade = true)
        }
    }

    private fun fire(fade: Boolean) {
        tickJob = null
        _remainingMs.value = null
        _endOfTrack.value = false
        scope.launch {
            player?.let { p ->
                if (fade && p.isPlaying) {
                    val start = p.volume
                    for (step in 10 downTo 1) {          // ~3 second fade-out
                        p.volume = start * step / 10f
                        delay(300)
                    }
                    p.pause()
                    p.volume = start
                } else {
                    p.pause()
                }
                p.stop()
            }
            _closeApp.tryEmit(Unit)
            onStop?.invoke()
        }
    }
}
