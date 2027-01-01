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

        // Playback settings
        private const val KEY_OUTPUT_PRECISION = "r6_output_precision"
        private const val KEY_PREFER_USB_DAC = "r6_prefer_usb_dac"
        private const val KEY_BIT_PERFECT = "r6_bit_perfect"
        private const val KEY_ALLOW_DAC_NO_VOL = "r6_allow_dac_no_vol"
        private const val KEY_CONVERT_LOWER_DAC = "r6_convert_lower_dac"
        private const val KEY_LOUDNESS_NORM = "r6_loudness_norm"
        private const val KEY_DISABLE_NORM_SPEAKER = "r6_disable_norm_speaker"
        private const val KEY_CROSSFADE_SEC = "r6_crossfade_sec"
        private const val KEY_SKIP_SILENCE = "r6_skip_silence"
        private const val KEY_SMART_BUFFER = "r6_smart_buffer"
        private const val KEY_HAPTIC_FEEDBACK = "r6_haptic_feedback"
        private const val KEY_FADE_OUT_PAUSE = "r6_fade_out_pause"
        private const val KEY_FADE_OUT_MS = "r6_fade_out_ms"
        private const val KEY_AUTO_PLAY_BT = "r6_auto_play_bt"
        private const val KEY_SPATIAL_AUDIO = "r6_spatial_audio"
        private const val KEY_EQ_ENABLED = "r6_eq_enabled"
        private const val KEY_EQ_PREAMP = "r6_eq_preamp"
        private const val KEY_EQ_BANDS = "r6_eq_bands"
        private const val KEY_CHANNEL_BALANCE = "r6_channel_balance"

        // Appearance settings
        private const val KEY_FONT_STYLE = "r6_font_style"
        private const val KEY_REDUCE_ANIMATION = "r6_reduce_animation"
        private const val KEY_REDUCE_DYNAMIC_BLUR = "r6_reduce_dynamic_blur"
        private const val KEY_DISABLE_BLEND = "r6_disable_blend"
        private const val KEY_LIQUID_GLASS = "r6_liquid_glass"
        private const val KEY_BETTER_GLASS_PERF = "r6_better_glass_perf"
        private const val KEY_PROGRESSIVE_BLUR = "r6_progressive_blur"
        private const val KEY_FULLSCREEN_COVER = "r6_fullscreen_cover"
        private const val KEY_FULLSCREEN_ALBUM = "r6_fullscreen_album"
        private const val KEY_SHOW_TOTAL_DURATION = "r6_show_total_duration"
        private const val KEY_PLAYER_THEME = "r6_player_theme"
        private const val KEY_HIDE_LYRICS_PREVIEW = "r6_hide_lyrics_preview"
        private const val KEY_BLUR_UNFOCUSED_LYRICS = "r6_blur_unfocused_lyrics"

        // Round 8 Phase A isolated keys
        private const val KEY_PINNED_PLAYLISTS = "r8_pinned_playlists"
        private const val KEY_HOME_SECTION_ORDER = "r8_home_section_order"
        private const val KEY_HIDDEN_HOME_SECTIONS = "r8_hidden_home_sections"

        // Round 8 Phase B isolated keys
        private const val KEY_COVER_ART_4X3 = "r8_cover_art_4x3"
        private const val KEY_PLAYBACK_SPEED = "r8_playback_speed"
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

    fun removeSongFromPlaylist(name: String, songId: Long): Boolean {
        val playlists = getPlaylists().toMutableMap()
        val existing = playlists[name]?.toMutableList() ?: return false
        if (!existing.remove(songId)) return false
        playlists[name] = existing
        savePlaylists(playlists)
        return true
    }

    fun renamePlaylist(oldName: String, newName: String): Boolean {
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed == oldName) return false
        val playlists = getPlaylists().toMutableMap()
        val songs = playlists[oldName] ?: return false
        if (playlists.containsKey(trimmed)) return false
        playlists.remove(oldName)
        playlists[trimmed] = songs
        savePlaylists(playlists)
        val pinned = getPinnedPlaylists().toMutableSet()
        if (pinned.remove(oldName)) {
            pinned.add(trimmed)
            prefs.edit { putStringSet(KEY_PINNED_PLAYLISTS, pinned) }
        }
        return true
    }

    fun deletePlaylist(name: String) {
        val playlists = getPlaylists().toMutableMap()
        if (playlists.remove(name) != null) {
            savePlaylists(playlists)
        }
        val pinned = getPinnedPlaylists().toMutableSet()
        if (pinned.remove(name)) {
            prefs.edit { putStringSet(KEY_PINNED_PLAYLISTS, pinned) }
        }
    }

    fun getPinnedPlaylists(): Set<String> {
        val raw = prefs.getStringSet(KEY_PINNED_PLAYLISTS, null) ?: return emptySet()
        return raw.toSet()
    }

    fun togglePinPlaylist(name: String): Set<String> {
        val updated = getPinnedPlaylists().toMutableSet()
        if (!updated.add(name)) {
            updated.remove(name)
        }
        prefs.edit { putStringSet(KEY_PINNED_PLAYLISTS, updated) }
        return updated.toSet()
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

    fun getAppSettings(): AppSettings {
        val defaultBands = List(7) { 0f }
        val bandsRaw = prefs.getString(KEY_EQ_BANDS, null)
        val bands = if (bandsRaw != null) {
            runCatching {
                val arr = JSONArray(bandsRaw)
                List(7) { i -> arr.optDouble(i, 0.0).toFloat().coerceIn(-12f, 12f) }
            }.getOrDefault(defaultBands)
        } else {
            defaultBands
        }

        return AppSettings(
            outputPrecision = OutputPrecision.fromKey(prefs.getString(KEY_OUTPUT_PRECISION, null)),
            preferUsbDac = prefs.getBoolean(KEY_PREFER_USB_DAC, false),
            bitPerfectEnabled = prefs.getBoolean(KEY_BIT_PERFECT, false),
            allowDacWithoutVolumeControl = prefs.getBoolean(KEY_ALLOW_DAC_NO_VOL, false),
            convertForLowerSpecDac = prefs.getBoolean(KEY_CONVERT_LOWER_DAC, true),
            loudnessNormalization = prefs.getBoolean(KEY_LOUDNESS_NORM, false),
            disableNormalizationOnSpeaker = prefs.getBoolean(KEY_DISABLE_NORM_SPEAKER, true),
            crossfadeSeconds = prefs.getInt(KEY_CROSSFADE_SEC, 0).coerceIn(0, 12),
            skipSilence = prefs.getBoolean(KEY_SKIP_SILENCE, false),
            smartTrackBuffering = prefs.getBoolean(KEY_SMART_BUFFER, true),
            hapticFeedback = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true),
            fadeOutBeforePause = prefs.getBoolean(KEY_FADE_OUT_PAUSE, false),
            fadeOutDurationMs = prefs.getInt(KEY_FADE_OUT_MS, 1200).coerceIn(500, 3000),
            autoPlayOnBluetoothConnect = prefs.getBoolean(KEY_AUTO_PLAY_BT, false),
            spatialAudio = prefs.getBoolean(KEY_SPATIAL_AUDIO, false),
            eqEnabled = prefs.getBoolean(KEY_EQ_ENABLED, false),
            eqPreampDb = prefs.getFloat(KEY_EQ_PREAMP, 0f).coerceIn(-6f, 6f),
            eqBandsDb = bands,
            channelBalance = prefs.getFloat(KEY_CHANNEL_BALANCE, 0f).coerceIn(-1f, 1f),
            fontStyle = AppFontStyle.fromKey(prefs.getString(KEY_FONT_STYLE, null)),
            reduceAnimation = prefs.getBoolean(KEY_REDUCE_ANIMATION, false),
            reduceDynamicBlur = prefs.getBoolean(KEY_REDUCE_DYNAMIC_BLUR, false),
            disableBlendEffects = prefs.getBoolean(KEY_DISABLE_BLEND, false),
            liquidGlassEnabled = prefs.getBoolean(KEY_LIQUID_GLASS, true),
            betterGlassPerformance = prefs.getBoolean(KEY_BETTER_GLASS_PERF, false),
            progressiveBlur = prefs.getBoolean(KEY_PROGRESSIVE_BLUR, true),
            fullScreenCoverArt = prefs.getBoolean(KEY_FULLSCREEN_COVER, false),
            fullScreenAlbumCover = prefs.getBoolean(KEY_FULLSCREEN_ALBUM, false),
            showTotalDuration = prefs.getBoolean(KEY_SHOW_TOTAL_DURATION, false),
            playerTheme = PlayerTheme.fromKey(prefs.getString(KEY_PLAYER_THEME, null)),
            hideLyricsPreview = prefs.getBoolean(KEY_HIDE_LYRICS_PREVIEW, false),
            blurUnfocusedLyrics = prefs.getBoolean(KEY_BLUR_UNFOCUSED_LYRICS, true),
            playbackSpeed = prefs.getFloat(KEY_PLAYBACK_SPEED, 1.0f).coerceIn(0.5f, 2.0f),
            coverArt4x3 = prefs.getBoolean(KEY_COVER_ART_4X3, false),
            homeSectionOrder = parseHomeSectionOrder(prefs.getString(KEY_HOME_SECTION_ORDER, null)),
            hiddenHomeSections = parseHiddenHomeSections(prefs.getStringSet(KEY_HIDDEN_HOME_SECTIONS, null))
        )
    }

    private fun parseHomeSectionOrder(raw: String?): List<HomeSectionId> {
        val parsed = raw?.split(',')
            ?.mapNotNull { HomeSectionId.fromKey(it.trim()) }
            ?.distinct()
            .orEmpty()
        val missing = HomeSectionId.entries.filter { it !in parsed }
        return parsed + missing
    }

    private fun parseHiddenHomeSections(raw: Set<String>?): Set<HomeSectionId> {
        if (raw == null) return emptySet()
        return raw.toSet().mapNotNull { HomeSectionId.fromKey(it) }.toSet()
    }

    fun saveAppSettings(s: AppSettings) {
        val bandsArr = JSONArray()
        s.eqBandsDb.take(7).forEach { bandsArr.put(it.coerceIn(-12f, 12f).toDouble()) }
        val normalizedOrder = (s.homeSectionOrder.distinct() + HomeSectionId.entries.filter { it !in s.homeSectionOrder })
            .joinToString(",") { it.key }
        val hiddenKeys = s.hiddenHomeSections.map { it.key }.toMutableSet()
        prefs.edit {
            putString(KEY_OUTPUT_PRECISION, s.outputPrecision.key)
            putBoolean(KEY_PREFER_USB_DAC, s.preferUsbDac)
            putBoolean(KEY_BIT_PERFECT, s.bitPerfectEnabled)
            putBoolean(KEY_ALLOW_DAC_NO_VOL, s.allowDacWithoutVolumeControl)
            putBoolean(KEY_CONVERT_LOWER_DAC, s.convertForLowerSpecDac)
            putBoolean(KEY_LOUDNESS_NORM, s.loudnessNormalization)
            putBoolean(KEY_DISABLE_NORM_SPEAKER, s.disableNormalizationOnSpeaker)
            putInt(KEY_CROSSFADE_SEC, s.crossfadeSeconds.coerceIn(0, 12))
            putBoolean(KEY_SKIP_SILENCE, s.skipSilence)
            putBoolean(KEY_SMART_BUFFER, s.smartTrackBuffering)
            putBoolean(KEY_HAPTIC_FEEDBACK, s.hapticFeedback)
            putBoolean(KEY_FADE_OUT_PAUSE, s.fadeOutBeforePause)
            putInt(KEY_FADE_OUT_MS, s.fadeOutDurationMs.coerceIn(500, 3000))
            putBoolean(KEY_AUTO_PLAY_BT, s.autoPlayOnBluetoothConnect)
            putBoolean(KEY_SPATIAL_AUDIO, s.spatialAudio)
            putBoolean(KEY_EQ_ENABLED, s.eqEnabled)
            putFloat(KEY_EQ_PREAMP, s.eqPreampDb.coerceIn(-6f, 6f))
            putString(KEY_EQ_BANDS, bandsArr.toString())
            putFloat(KEY_CHANNEL_BALANCE, s.channelBalance.coerceIn(-1f, 1f))
            putString(KEY_FONT_STYLE, s.fontStyle.key)
            putBoolean(KEY_REDUCE_ANIMATION, s.reduceAnimation)
            putBoolean(KEY_REDUCE_DYNAMIC_BLUR, s.reduceDynamicBlur)
            putBoolean(KEY_DISABLE_BLEND, s.disableBlendEffects)
            putBoolean(KEY_LIQUID_GLASS, s.liquidGlassEnabled)
            putBoolean(KEY_BETTER_GLASS_PERF, s.betterGlassPerformance)
            putBoolean(KEY_PROGRESSIVE_BLUR, s.progressiveBlur)
            putBoolean(KEY_FULLSCREEN_COVER, s.fullScreenCoverArt)
            putBoolean(KEY_FULLSCREEN_ALBUM, s.fullScreenAlbumCover)
            putBoolean(KEY_COVER_ART_4X3, s.coverArt4x3)
            putBoolean(KEY_SHOW_TOTAL_DURATION, s.showTotalDuration)
            putString(KEY_PLAYER_THEME, s.playerTheme.key)
            putBoolean(KEY_HIDE_LYRICS_PREVIEW, s.hideLyricsPreview)
            putBoolean(KEY_BLUR_UNFOCUSED_LYRICS, s.blurUnfocusedLyrics)
            putFloat(KEY_PLAYBACK_SPEED, s.playbackSpeed.coerceIn(0.5f, 2.0f))
            putString(KEY_HOME_SECTION_ORDER, normalizedOrder)
            putStringSet(KEY_HIDDEN_HOME_SECTIONS, hiddenKeys)
        }
    }

    /** Per-device USB DAC volume memory (isolated key prefix). */
    fun getUsbDacVolume(deviceKey: String): Int? {
        if (deviceKey.isBlank()) return null
        val key = "usb_vol_${sanitizeDeviceKey(deviceKey)}"
        return if (prefs.contains(key)) prefs.getInt(key, -1).takeIf { it >= 0 } else null
    }

    fun saveUsbDacVolume(deviceKey: String, volume: Int) {
        if (deviceKey.isBlank() || volume < 0) return
        val key = "usb_vol_${sanitizeDeviceKey(deviceKey)}"
        prefs.edit { putInt(key, volume) }
    }

    private fun sanitizeDeviceKey(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9_]+"), "_").trim('_').take(48)

    fun hasRequestedPostNotifications(): Boolean {
        return prefs.getBoolean("r6_notif_requested", false)
    }

    fun markPostNotificationsRequested() {
        prefs.edit { putBoolean("r6_notif_requested", true) }
    }

    /** Per-song manual lyrics timing offset in ms (isolated prefix key; never mutates .lrc files). */
    fun getLyricOffsetMs(trackKey: String): Long {
        if (trackKey.isBlank()) return 0L
        return prefs.getLong("lyric_offset_ms_$trackKey", 0L).coerceIn(-10_000L, 10_000L)
    }

    fun setLyricOffsetMs(trackKey: String, offsetMs: Long) {
        if (trackKey.isBlank()) return
        val clamped = offsetMs.coerceIn(-10_000L, 10_000L)
        prefs.edit {
            if (clamped == 0L) {
                remove("lyric_offset_ms_$trackKey")
            } else {
                putLong("lyric_offset_ms_$trackKey", clamped)
            }
        }
    }
}
