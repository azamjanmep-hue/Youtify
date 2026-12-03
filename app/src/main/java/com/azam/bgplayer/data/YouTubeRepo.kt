package com.azam.bgplayer.data

import android.net.Uri
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Everything that talks to YouTube: search, resolving a watch URL to a playable
 * audio URL, and "related" songs for autoplay. All functions block — call them
 * from a background thread.
 */
object YouTubeRepo {

    private class Cached(val info: StreamInfo, val streamUrl: String, val time: Long)

    private val cache = ConcurrentHashMap<String, Cached>()
    private const val TTL_MS = 3L * 60 * 60 * 1000 // stream URLs expire after ~6h

    fun isYouTube(url: String): Boolean {
        val host = Uri.parse(url).host?.lowercase() ?: return false
        return host.endsWith("youtube.com") || host == "youtu.be"
    }

    /** Turns any YouTube link (shorts, youtu.be, music, m.) into a clean watch URL. */
    fun normalize(link: String): String? =
        runCatching { ServiceList.YouTube.streamLHFactory.fromUrl(link).url }.getOrNull()

    fun search(query: String, songsOnly: Boolean): List<Track> {
        val yt = ServiceList.YouTube
        val filter = if (songsOnly) YoutubeSearchQueryHandlerFactory.MUSIC_SONGS
        else YoutubeSearchQueryHandlerFactory.VIDEOS
        val handler = yt.searchQHFactory.fromQuery(query, listOf(filter), "")
        val info = SearchInfo.getInfo(yt, handler)
        return info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .map { it.toTrack() }
    }

    private fun load(url: String): Cached {
        val now = System.currentTimeMillis()
        cache[url]?.let { if (now - it.time < TTL_MS) return it }
        val info = StreamInfo.getInfo(ServiceList.YouTube, url)
        val stream = pickStream(info) ?: throw IOException("No playable audio stream for $url")
        return Cached(info, stream, now).also { cache[url] = it }
    }

    fun streamUrl(url: String): String = load(url).streamUrl

    fun track(url: String): Track = load(url).info.toTrack()

    fun related(url: String): List<Track> =
        load(url).info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter { it.duration in 1..(20 * 60) } // skip live streams & very long mixes
            .map { it.toTrack() }

    fun invalidate(url: String) {
        cache.remove(url)
    }

    /** Best audio-only stream (original language, prefer M4A for reliable seeking). */
    private fun pickStream(info: StreamInfo): String? {
        val audio = info.audioStreams.filter {
            it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
        }
        val original = audio.filter {
            it.audioTrackType == null || it.audioTrackType == AudioTrackType.ORIGINAL
        }.ifEmpty { audio }

        val best = original.filter { it.format == MediaFormat.M4A }.maxByOrNull { it.averageBitrate }
            ?: original.maxByOrNull { it.averageBitrate }
        if (best != null) return best.content

        // Fallback: a normal muxed video stream (audio still plays fine).
        return info.videoStreams.firstOrNull {
            !it.isVideoOnly && it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
        }?.content
    }

    /**
     * YouTube checks that the player's User-Agent matches the client that got the URL.
     * Take the exact strings from NewPipeExtractor so they always match its client versions
     * (hard-coded versions go stale and cause HTTP 403).
     */
    fun userAgentFor(streamUrl: String): String = when {
        Uri.parse(streamUrl).getQueryParameter("c").equals("ANDROID_VR", ignoreCase = true) ->
            "com.google.android.apps.youtube.vr.oculus/1.62.27 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        YoutubeParsingHelper.isIosStreamingUrl(streamUrl) -> YoutubeParsingHelper.getIosUserAgent(null)
        YoutubeParsingHelper.isAndroidStreamingUrl(streamUrl) -> YoutubeParsingHelper.getAndroidUserAgent(null)
        else -> OkDownloader.USER_AGENT
    }

    /** Web client URLs must be fetched with POST like the YouTube website does. */
    fun needsPost(streamUrl: String): Boolean = YoutubeParsingHelper.isWebStreamingUrl(streamUrl)
}

private fun pickThumb(url: String, thumbs: List<Image>): String {
    thumbs.maxByOrNull { it.height }?.url?.let { return it }
    val id = Regex("(?:v=|youtu\\.be/|/shorts/)([A-Za-z0-9_-]{11})").find(url)?.groupValues?.get(1)
    return if (id != null) "https://i.ytimg.com/vi/$id/hqdefault.jpg" else ""
}

fun StreamInfoItem.toTrack() = Track(
    url = url,
    title = name ?: "",
    artist = uploaderName ?: "",
    thumb = pickThumb(url, thumbnails),
    durationSec = duration
)

fun StreamInfo.toTrack() = Track(
    url = url,
    title = name ?: "",
    artist = uploaderName ?: "",
    thumb = pickThumb(url, thumbnails),
    durationSec = duration
)
