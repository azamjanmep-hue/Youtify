package com.azam.bgplayer.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/** Liked songs + listening history, saved on the phone. */
object LibraryStore {
    private lateinit var prefs: SharedPreferences

    private val _liked = MutableStateFlow<List<Track>>(emptyList())
    val liked: StateFlow<List<Track>> = _liked.asStateFlow()

    private val _recent = MutableStateFlow<List<Track>>(emptyList())
    val recent: StateFlow<List<Track>> = _recent.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
        _liked.value = load("liked")
        _recent.value = load("recent")
    }

    fun isLiked(url: String) = _liked.value.any { it.url == url }

    @Synchronized
    fun toggleLike(track: Track) {
        _liked.value = if (isLiked(track.url)) _liked.value.filterNot { it.url == track.url }
        else listOf(track) + _liked.value
        save("liked", _liked.value)
    }

    @Synchronized
    fun addRecent(track: Track) {
        if (track.url.isBlank() || track.title.isBlank()) return
        _recent.value = (listOf(track) + _recent.value.filterNot { it.url == track.url }).take(100)
        save("recent", _recent.value)
    }

    @Synchronized
    fun clearRecent() {
        _recent.value = emptyList()
        save("recent", emptyList())
    }

    private fun load(key: String): List<Track> = runCatching {
        val arr = JSONArray(prefs.getString(key, "[]"))
        List(arr.length()) { Track.fromJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    private fun save(key: String, list: List<Track>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}
