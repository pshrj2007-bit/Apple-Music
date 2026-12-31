package com.music.cue.org.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

class UserPrefs(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("cue_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_LAST_SONG_ID = "last_song_id"
        private const val KEY_LAST_POSITION = "last_position"
        private const val KEY_PLAYLISTS = "local_playlists"
        private const val KEY_RECENTLY_PLAYED = "recently_played"
        private const val KEY_FAVORITES = "favorite_song_ids"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_SORT_ORDER = "sort_order"
        private const val MAX_RECENTLY_PLAYED = 50
    }

    fun saveLastSongId(id: Long) {
        prefs.edit { putLong(KEY_LAST_SONG_ID, id) }
    }

    fun getLastSongId(): Long {
        return prefs.getLong(KEY_LAST_SONG_ID, -1L)
    }

    fun saveLastPosition(position: Long) {
        prefs.edit { putLong(KEY_LAST_POSITION, position) }
    }

    fun getLastPosition(): Long {
        return prefs.getLong(KEY_LAST_POSITION, 0L)
    }

    fun getThemeMode(): String {
        return prefs.getString(KEY_THEME_MODE, "dark") ?: "dark"
    }

    fun saveThemeMode(mode: String) {
        prefs.edit { putString(KEY_THEME_MODE, mode) }
    }

    fun getSortOrder(): String {
        return prefs.getString(KEY_SORT_ORDER, "title") ?: "title"
    }

    fun saveSortOrder(order: String) {
        prefs.edit { putString(KEY_SORT_ORDER, order) }
    }

    fun getRecentlyPlayed(): List<Long> {
        val raw = prefs.getString(KEY_RECENTLY_PLAYED, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { index -> arr.getLong(index) }
        }.getOrDefault(emptyList())
    }

    fun addRecentlyPlayed(songId: Long): List<Long> {
        val updated = buildList {
            add(songId)
            getRecentlyPlayed().forEach { id ->
                if (id != songId && size < MAX_RECENTLY_PLAYED) {
                    add(id)
                }
            }
        }
        val arr = JSONArray()
        updated.forEach { arr.put(it) }
        prefs.edit { putString(KEY_RECENTLY_PLAYED, arr.toString()) }
        return updated
    }

    fun getFavoriteIds(): Set<Long> {
        val raw = prefs.getString(KEY_FAVORITES, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    add(arr.getLong(i))
                }
            }
        }.getOrDefault(emptySet())
    }

    fun toggleFavorite(songId: Long): Set<Long> {
        val updated = getFavoriteIds().toMutableSet()
        if (!updated.add(songId)) {
            updated.remove(songId)
        }
        val arr = JSONArray()
        updated.forEach { arr.put(it) }
        prefs.edit { putString(KEY_FAVORITES, arr.toString()) }
        return updated
    }

    fun getPlaylists(): Map<String, List<Long>> {
        val raw = prefs.getString(KEY_PLAYLISTS, null) ?: return emptyMap()
        return try {
            val json = JSONObject(raw)
            val result = linkedMapOf<String, List<Long>>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                val arr = json.optJSONArray(name) ?: JSONArray()
                val ids = mutableListOf<Long>()
                for (i in 0 until arr.length()) {
                    ids.add(arr.getLong(i))
                }
                result[name] = ids
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun createPlaylist(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val playlists = getPlaylists().toMutableMap()
        if (playlists.containsKey(trimmed)) return false
        playlists[trimmed] = emptyList()
        savePlaylists(playlists)
        return true
    }

    fun addSongsToPlaylist(name: String, songIds: Collection<Long>): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val playlists = getPlaylists().toMutableMap()
        val existing = playlists[trimmed]?.toMutableSet() ?: linkedSetOf()
        existing.addAll(songIds)
        playlists[trimmed] = existing.toList()
        savePlaylists(playlists)
        return true
    }

    fun deletePlaylist(name: String) {
        val playlists = getPlaylists().toMutableMap()
        if (playlists.remove(name) != null) {
            savePlaylists(playlists)
        }
    }

    private fun savePlaylists(playlists: Map<String, List<Long>>) {
        val json = JSONObject()
        playlists.forEach { (name, ids) ->
            val arr = JSONArray()
            ids.forEach { arr.put(it) }
            json.put(name, arr)
        }
        prefs.edit { putString(KEY_PLAYLISTS, json.toString()) }
    }
}
