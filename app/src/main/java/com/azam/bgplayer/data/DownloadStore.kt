package com.azam.bgplayer.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Offline downloads for Youtify.
 *
 * Audio is saved in the app's private storage (filesDir/downloads), so no storage
 * permission is needed and the files are removed if the app is uninstalled.
 * PlaybackService asks [localUri] before resolving a YouTube stream, so a downloaded
 * song always plays from the phone, with or without internet.
 */
object DownloadStore {

    private const val PREFS = "youtify_downloads"
    private const val KEY_LIST = "downloads"
    private const val KEY_AUTO_LIKED = "auto_download_liked"
    private const val CHUNK = 1L shl 20            // 1 MiB per request (avoids YouTube throttling)
    private const val PARALLEL = 2                 // songs downloaded at the same time

    private lateinit var prefs: SharedPreferences
    private lateinit var dir: File
    @Volatile private var initialized = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Semaphore(PARALLEL)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val _downloads = MutableStateFlow<List<Track>>(emptyList())
    /** Downloaded songs, newest first. Their thumb points to the saved local image. */
    val downloads: StateFlow<List<Track>> = _downloads.asStateFlow()

    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    /** keyOf(url) -> 0f..1f for songs currently downloading. */
    val progress: StateFlow<Map<String, Float>> = _progress.asStateFlow()

    private val _autoLiked = MutableStateFlow(false)
    /** When on, every liked song is downloaded automatically. */
    val autoDownloadLiked: StateFlow<Boolean> = _autoLiked.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    /** Short messages for a Toast ("Downloaded: …", "Download failed: …"). */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** Call once from App.onCreate(), after LibraryStore.init(this). */
    fun init(context: Context) {
        if (initialized) return
        val app = context.applicationContext
        prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        dir = File(app.filesDir, "downloads").apply { mkdirs() }
        dir.listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() }
        _downloads.value = readList().filter { audioFile(keyOf(it.url)).exists() }
        _autoLiked.value = prefs.getBoolean(KEY_AUTO_LIKED, false)
        initialized = true

        scope.launch {
            LibraryStore.liked.collect { liked ->
                if (_autoLiked.value) downloadAll(liked)
            }
        }
    }

    // ---------- lookup ----------

    private val ID_REGEX = Regex("""(?:[?&]v=|youtu\.be/|/shorts/|/embed/|/live/)([A-Za-z0-9_-]{11})""")

    /** Stable key for a song: the YouTube video id (falls back to a hash of the url). */
    fun keyOf(url: String): String =
        ID_REGEX.find(url)?.groupValues?.get(1) ?: Integer.toHexString(url.hashCode())

    private fun audioFile(key: String) = File(dir, "$key.audio")
    private fun thumbFile(key: String) = File(dir, "$key.jpg")
    private fun partFile(key: String) = File(dir, "$key.part")

    fun isDownloaded(url: String): Boolean = initialized && audioFile(keyOf(url)).exists()

    fun isDownloading(url: String): Boolean = jobs.containsKey(keyOf(url))

    /** file:// uri of the downloaded audio, or null if this song is not downloaded. */
    fun localUri(url: String): Uri? {
        if (!initialized) return null
        val f = audioFile(keyOf(url))
        return if (f.exists() && f.length() > 0) Uri.fromFile(f) else null
    }

    /** Total size of downloaded songs in bytes. */
    fun usedBytes(): Long =
        if (!initialized) 0L else dir.listFiles()?.sumOf { it.length() } ?: 0L

    // ---------- actions ----------

    fun download(track: Track) {
        if (!initialized) return
        val key = keyOf(track.url)
        if (audioFile(key).exists() || jobs.containsKey(key)) return

        _progress.update { it + (key to 0f) }
        val job = scope.launch(start = CoroutineStart.LAZY) {
            gate.withPermit {
                try {
                    fetch(track, key)
                    saveThumb(track.thumb, key)
                    add(track, key)
                    _messages.tryEmit("Downloaded: ${track.title}")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _messages.tryEmit("Download failed: ${track.title}")
                } finally {
                    partFile(key).delete()
                }
            }
        }
        jobs[key] = job
        job.invokeOnCompletion {
            jobs.remove(key)
            _progress.update { it - key }
        }
        job.start()
    }

    fun downloadAll(tracks: List<Track>) = tracks.forEach { download(it) }

    fun cancel(track: Track) {
        jobs[keyOf(track.url)]?.cancel()
    }

    fun delete(track: Track) {
        if (!initialized) return
        val key = keyOf(track.url)
        jobs[key]?.cancel()
        audioFile(key).delete()
        thumbFile(key).delete()
        synchronized(this) {
            _downloads.update { list -> list.filterNot { keyOf(it.url) == key } }
            writeList(_downloads.value)
        }
    }

    fun deleteAll() = _downloads.value.forEach { delete(it) }

    fun setAutoDownloadLiked(on: Boolean) {
        if (!initialized) return
        _autoLiked.value = on
        prefs.edit().putBoolean(KEY_AUTO_LIKED, on).apply()
        if (on) downloadAll(LibraryStore.liked.value)
    }

    // ---------- download internals ----------

    private suspend fun fetch(track: Track, key: String) {
        var lastError: Exception? = null
        for (attempt in 0 until 2) {
            if (attempt > 0) YouTubeRepo.invalidate(track.url)   // stream link expired -> fetch a fresh one
            try {
                val streamUrl = YouTubeRepo.streamUrl(track.url)
                pull(streamUrl, key)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException("download failed")
    }

    /** Downloads the stream in 1 MiB ranges into a .part file, then renames it. */
    private suspend fun pull(streamUrl: String, key: String) {
        val part = partFile(key)
        part.delete()
        val userAgent = YouTubeRepo.userAgentFor(streamUrl)
        val post = YouTubeRepo.needsPost(streamUrl)
        var pos = 0L
        var total = -1L

        FileOutputStream(part).use { out ->
            while (total < 0 || pos < total) {
                currentCoroutineContext().ensureActive()
                val end = pos + CHUNK - 1
                val req = Request.Builder()
                    .url(streamUrl)
                    .header("User-Agent", userAgent)
                    .header("Range", "bytes=$pos-$end")
                    .apply {
                        if (post) {   // same as PlaybackService: web-client streams need POST
                            header("Origin", "https://www.youtube.com")
                            header("Referer", "https://www.youtube.com/")
                            post(byteArrayOf(0x78, 0x00).toRequestBody())
                        }
                    }
                    .build()

                var got = 0L
                var wholeFile = false
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    val body = resp.body ?: throw IOException("Empty response")
                    if (total < 0) {
                        total = resp.header("Content-Range")
                            ?.substringAfterLast('/')
                            ?.toLongOrNull()
                            ?: -1L
                    }
                    wholeFile = resp.code == 200            // server ignored the range
                    got = body.byteStream().use { it.copyTo(out) }
                }
                pos += got
                if (wholeFile) total = pos
                if (got == 0L) break
                if (total > 0) {
                    _progress.update { it + (key to (pos.toFloat() / total).coerceIn(0f, 1f)) }
                }
            }
        }
        if (pos == 0L) throw IOException("Nothing downloaded")
        if (!part.renameTo(audioFile(key))) throw IOException("Could not save file")
    }

    private fun saveThumb(thumbUrl: String?, key: String) {
        if (thumbUrl.isNullOrBlank() || !thumbUrl.startsWith("http")) return
        runCatching {
            client.newCall(Request.Builder().url(thumbUrl).build()).execute().use { resp ->
                if (resp.isSuccessful) {
                    resp.body?.byteStream()?.use { input ->
                        thumbFile(key).outputStream().use { input.copyTo(it) }
                    }
                }
            }
        }
    }

    private fun add(track: Track, key: String) {
        val tf = thumbFile(key)
        val local = if (tf.exists()) track.copy(thumb = Uri.fromFile(tf).toString()) else track
        synchronized(this) {
            _downloads.update { list -> listOf(local) + list.filterNot { keyOf(it.url) == key } }
            writeList(_downloads.value)
        }
    }

    // ---------- persistence ----------

    private fun writeList(list: List<Track>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_LIST, arr.toString()).apply()
    }

    private fun readList(): List<Track> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_LIST, "[]"))
        List(arr.length()) { Track.fromJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList())
}
