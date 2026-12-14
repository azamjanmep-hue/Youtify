package com.azam.bgplayer.data

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONObject

/** One song/video. [url] is the YouTube watch URL and doubles as the media id. */
data class Track(
    val url: String,
    val title: String,
    val artist: String,
    val thumb: String,
    val durationSec: Long
) {
    fun toMediaItem(): MediaItem {
        val extras = Bundle().apply { putLong(KEY_DURATION, durationSec) }
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setArtworkUri(if (thumb.isNotEmpty()) Uri.parse(thumb) else null)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(url)
            .setUri(url)
            .setMediaMetadata(meta)
            .build()
    }

    fun toJson(): JSONObject = JSONObject()
        .put("u", url).put("t", title).put("a", artist).put("i", thumb).put("d", durationSec)

    companion object {
        private const val KEY_DURATION = "bg_duration"

        fun fromMediaItem(item: MediaItem): Track {
            val m = item.mediaMetadata
            return Track(
                url = item.mediaId,
                title = m.title?.toString() ?: "",
                artist = m.artist?.toString() ?: "",
                thumb = m.artworkUri?.toString() ?: "",
                durationSec = m.extras?.getLong(KEY_DURATION) ?: 0L
            )
        }

        fun fromJson(o: JSONObject) = Track(
            url = o.optString("u"),
            title = o.optString("t"),
            artist = o.optString("a"),
            thumb = o.optString("i"),
            durationSec = o.optLong("d")
        )
    }
}

fun formatDuration(sec: Long): String {
    if (sec <= 0) return ""
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatMs(ms: Long): String = formatDuration(ms / 1000).ifEmpty { "0:00" }
