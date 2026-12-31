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
