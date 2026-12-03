package com.azam.bgplayer.ui

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.azam.bgplayer.data.Track
import com.azam.bgplayer.data.YouTubeRepo
import com.azam.bgplayer.playback.PlayerConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {

    val player = PlayerConnection(app)

    val query = MutableStateFlow("")
    val results = MutableStateFlow<List<Track>>(emptyList())
    val loading = MutableStateFlow(false)
    val songsOnly = MutableStateFlow(true)
    val error = MutableStateFlow<String?>(null)

    private var searchJob: Job? = null

    fun setSongsOnly(value: Boolean) {
        if (songsOnly.value == value) return
        songsOnly.value = value
        if (query.value.isNotBlank()) search()
    }

    fun search() {
        val q = query.value.trim()
        if (q.isEmpty()) return
        // A pasted link plays straight away instead of searching.
        if (q.startsWith("http") && YouTubeRepo.isYouTube(q)) {
            openLink(q)
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            loading.value = true
            error.value = null
            val songs = songsOnly.value
            val found = withContext(Dispatchers.IO) {
                runCatching { YouTubeRepo.search(q, songs) }
                    .recoverCatching { if (songs) YouTubeRepo.search(q, false) else throw it }
            }
            found.onSuccess { results.value = it }
                .onFailure { error.value = "Search failed: ${it.message ?: it.javaClass.simpleName}" }
            loading.value = false
        }
    }

    /** Handles text shared from the YouTube app or a tapped youtube.com link. */
    fun openLink(text: String) {
        val link = Regex("https?://\\S+").find(text)?.value ?: return
        viewModelScope.launch {
            val url = withContext(Dispatchers.IO) { YouTubeRepo.normalize(link) }
            if (url == null) {
                toast("Not a YouTube video link")
                return@launch
            }
            toast("Loading…")
            val track = withContext(Dispatchers.IO) { runCatching { YouTubeRepo.track(url) }.getOrNull() }
            if (track == null) toast("Couldn't load this video") else player.playList(listOf(track))
        }
    }

    fun toast(msg: String) = Toast.makeText(getApplication(), msg, Toast.LENGTH_SHORT).show()

    override fun onCleared() {
        player.release()
    }
}
