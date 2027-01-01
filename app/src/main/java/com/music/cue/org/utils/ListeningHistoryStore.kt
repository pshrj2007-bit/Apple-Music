package com.music.cue.org.utils

import android.content.Context
import androidx.compose.runtime.Immutable
import com.music.cue.org.data.Song
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ReplayTimeframe(val key: String, val label: String, val days: Int?) {
    WEEKLY("weekly", "Weekly", 7),
    MONTHLY("monthly", "Monthly", 30),
    YEARLY("yearly", "Yearly", 365),
    LIFETIME("lifetime", "Lifetime", null);

    val subtitleLabel: String
        get() = when (this) {
            WEEKLY -> "Last 7 days"
            MONTHLY -> "This month"
            YEARLY -> "This year"
            LIFETIME -> "All time"
        }
}

@Immutable
data class ListeningEvent(
    val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val listenedMs: Long,
    val timestampMs: Long,
    val hourOfDay: Int,
    val dayKey: String,
    val artworkUri: String? = null
)

@Immutable
data class RankedReplayItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val totalMinutes: Int,
    val playCount: Int,
    val artworkUri: String? = null,
    val songId: Long? = null
)

@Immutable
data class ReplaySnapshot(
    val timeframe: ReplayTimeframe,
    val totalMinutes: Int,
    val totalPlays: Int,
    val memberSinceLabel: String,
    val topSongs: List<RankedReplayItem>,
    val topArtists: List<RankedReplayItem>,
    val topAlbums: List<RankedReplayItem>,
    val topGenres: List<RankedReplayItem>,
    val uniqueSongsCount: Int,
    val uniqueArtistsCount: Int,
    val uniqueAlbumsCount: Int,
    val peakHourLabel: String,
    val biggestDayLabel: String
)

/**
 * Atomic, 100% offline listening history store persisted in `filesDir` via
 * temp-write + rename (`r9_listening_history.json`). Zero database dependencies.
 *
 * Call [recordPlaybackProgress] from a playback tick loop; a play is counted once
 * per track session when listened duration reaches >= 30s or >= 50% of shorter tracks,
 * without double-counting pauses or seeks.
 */
class ListeningHistoryStore(context: Context) {

    private val appContext = context.applicationContext
    private val historyFile: File = File(appContext.filesDir, FILE_NAME)
    private val tempFile: File = File(appContext.filesDir, "$FILE_NAME.tmp")
    private val lock = Any()

    // In-memory session guard to avoid double-counting pauses/seeks
    private var activeSongId: Long = -1L
    private var activeAccumulatedMs: Long = 0L
    private var activeLastTickMs: Long = 0L
    private var activeCounted: Boolean = false
    private var activeRecordedMs: Long = 0L

    private var cachedMemberSinceMs: Long = 0L
    private var cachedEvents: MutableList<ListeningEvent> = mutableListOf()
    private var loaded: Boolean = false

    private fun ensureLoadedLocked() {
        if (loaded) return
        loaded = true
        if (!historyFile.exists()) {
            cachedMemberSinceMs = System.currentTimeMillis()
            return
        }
        runCatching {
            val raw = historyFile.readText(Charsets.UTF_8)
            val root = JSONObject(raw)
            cachedMemberSinceMs = root.optLong("memberSinceMs", System.currentTimeMillis())
                .takeIf { it > 0L } ?: System.currentTimeMillis()
            val arr = root.optJSONArray("events") ?: JSONArray()
            val list = ArrayList<ListeningEvent>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    ListeningEvent(
                        songId = o.optLong("songId", -1L),
                        title = o.optString("title", ""),
                        artist = o.optString("artist", ""),
                        album = o.optString("album", ""),
                        genre = o.optString("genre", "Music").ifBlank { "Music" },
                        listenedMs = o.optLong("listenedMs", 0L).coerceAtLeast(0L),
                        timestampMs = o.optLong("timestampMs", 0L),
                        hourOfDay = o.optInt("hourOfDay", 12).coerceIn(0, 23),
                        dayKey = o.optString("dayKey", ""),
                        artworkUri = o.optString("artworkUri", "").ifBlank { null }
                    )
                )
            }
            cachedEvents = list
        }.onFailure {
            cachedMemberSinceMs = System.currentTimeMillis()
            cachedEvents = mutableListOf()
        }
    }

    private fun persistLocked() {
        runCatching {
            if (cachedEvents.size > MAX_EVENTS) {
                val dropCount = cachedEvents.size - MAX_EVENTS
                cachedEvents = cachedEvents.drop(dropCount).toMutableList()
            }
            val root = JSONObject()
            root.put("version", 1)
            root.put("memberSinceMs", cachedMemberSinceMs)
            val arr = JSONArray()
            for (e in cachedEvents) {
                val o = JSONObject()
                o.put("songId", e.songId)
                o.put("title", e.title)
                o.put("artist", e.artist)
                o.put("album", e.album)
                o.put("genre", e.genre)
                o.put("listenedMs", e.listenedMs)
                o.put("timestampMs", e.timestampMs)
                o.put("hourOfDay", e.hourOfDay)
                o.put("dayKey", e.dayKey)
                if (!e.artworkUri.isNullOrBlank()) {
                    o.put("artworkUri", e.artworkUri)
                }
                arr.put(o)
            }
            root.put("events", arr)
            tempFile.writeText(root.toString(), Charsets.UTF_8)
            if (historyFile.exists() && !tempFile.renameTo(historyFile)) {
                historyFile.writeText(root.toString(), Charsets.UTF_8)
                tempFile.delete()
            }
        }
    }

    /**
     * Tracks active listening time without double-counting pauses or seeks.
     * Commits a play event when `listened >= 30s` or `>= 50%` of a shorter track.
     */
    fun recordPlaybackProgress(
        song: Song?,
        durationMs: Long,
        isPlaying: Boolean,
        nowElapsedMs: Long = System.currentTimeMillis()
    ) {
        if (song == null) {
            flushActiveSession()
            return
        }
        synchronized(lock) {
            ensureLoadedLocked()
            if (activeSongId != song.id) {
                activeSongId = song.id
                activeAccumulatedMs = 0L
                activeLastTickMs = if (isPlaying) nowElapsedMs else 0L
                activeCounted = false
                activeRecordedMs = 0L
                return
            }

            if (!isPlaying) {
                activeLastTickMs = 0L
                return
            }

            if (activeLastTickMs == 0L) {
                activeLastTickMs = nowElapsedMs
                return
            }

            val delta = (nowElapsedMs - activeLastTickMs).coerceIn(0L, 5_000L)
            activeLastTickMs = nowElapsedMs
            activeAccumulatedMs += delta

            val thresholdMs = when {
                durationMs in 1L..59_999L -> (durationMs / 2L).coerceAtLeast(3_000L)
                else -> 30_000L
            }

            if (!activeCounted && activeAccumulatedMs >= thresholdMs) {
                activeCounted = true
                activeRecordedMs = activeAccumulatedMs
                val nowWall = System.currentTimeMillis()
                val cal = Calendar.getInstance().apply { timeInMillis = nowWall }
                val dayKey = DAY_FMT.format(Date(nowWall))
                val inferredGenre = inferGenre(song)
                cachedEvents.add(
                    ListeningEvent(
                        songId = song.id,
                        title = song.title,
                        artist = song.artist.ifBlank { "Unknown Artist" },
                        album = song.album.ifBlank { "Unknown Album" },
                        genre = inferredGenre,
                        listenedMs = activeAccumulatedMs,
                        timestampMs = nowWall,
                        hourOfDay = cal.get(Calendar.HOUR_OF_DAY),
                        dayKey = dayKey,
                        artworkUri = song.albumArtUri
                    )
                )
                persistLocked()
            } else if (activeCounted && (activeAccumulatedMs - activeRecordedMs) >= 15_000L) {
                val extraMs = activeAccumulatedMs - activeRecordedMs
                activeRecordedMs = activeAccumulatedMs
                val lastIdx = cachedEvents.lastIndex
                if (lastIdx >= 0 && cachedEvents[lastIdx].songId == song.id) {
                    val prev = cachedEvents[lastIdx]
                    cachedEvents[lastIdx] = prev.copy(listenedMs = prev.listenedMs + extraMs)
                    persistLocked()
                }
            }
        }
    }

    fun flushActiveSession() {
        synchronized(lock) {
            if (activeCounted && activeAccumulatedMs > activeRecordedMs && cachedEvents.isNotEmpty()) {
                val extraMs = activeAccumulatedMs - activeRecordedMs
                val lastIdx = cachedEvents.lastIndex
                if (cachedEvents[lastIdx].songId == activeSongId) {
                    val prev = cachedEvents[lastIdx]
                    cachedEvents[lastIdx] = prev.copy(listenedMs = prev.listenedMs + extraMs)
                    persistLocked()
                }
            }
            activeLastTickMs = 0L
            activeRecordedMs = activeAccumulatedMs
        }
    }

    fun getSnapshot(timeframe: ReplayTimeframe): ReplaySnapshot {
        val (events, memberSinceMs) = synchronized(lock) {
            ensureLoadedLocked()
            cachedEvents.toList() to cachedMemberSinceMs
        }
        val now = System.currentTimeMillis()
        val cutoff = timeframe.days?.let { now - it.toLong() * 86_400_000L } ?: 0L
        val filtered = if (cutoff > 0L) events.filter { it.timestampMs >= cutoff } else events

        val totalMs = filtered.sumOf { it.listenedMs }
        val totalMinutes = (totalMs / 60_000L).toInt().coerceAtLeast(if (filtered.isNotEmpty()) 1 else 0)
        val totalPlays = filtered.size
        val memberLabel = "MEMBER SINCE ${MEMBER_FMT.format(Date(memberSinceMs))}"

        val topSongs = filtered
            .groupBy { it.songId }
            .map { (id, group) ->
                val sample = group.last()
                val mins = (group.sumOf { it.listenedMs } / 60_000L).toInt().coerceAtLeast(1)
                RankedReplayItem(
                    key = "song_$id",
                    title = sample.title,
                    subtitle = "${sample.artist} · $mins min",
                    totalMinutes = mins,
                    playCount = group.size,
                    artworkUri = sample.artworkUri,
                    songId = id
                )
            }
            .sortedWith(compareByDescending<RankedReplayItem> { it.totalMinutes }.thenByDescending { it.playCount })
            .take(5)

        val topArtists = filtered
            .groupBy { it.artist.lowercase(Locale.getDefault()) }
            .map { (_, group) ->
                val sample = group.last()
                val mins = (group.sumOf { it.listenedMs } / 60_000L).toInt().coerceAtLeast(1)
                RankedReplayItem(
                    key = "artist_${sample.artist}",
                    title = sample.artist,
                    subtitle = "$mins min",
                    totalMinutes = mins,
                    playCount = group.size,
                    artworkUri = group.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
                )
            }
            .sortedWith(compareByDescending<RankedReplayItem> { it.totalMinutes }.thenByDescending { it.playCount })
            .take(5)

        val topAlbums = filtered
            .groupBy { "${it.album.lowercase(Locale.getDefault())}|${it.artist.lowercase(Locale.getDefault())}" }
            .map { (k, group) ->
                val sample = group.last()
                val mins = (group.sumOf { it.listenedMs } / 60_000L).toInt().coerceAtLeast(1)
                RankedReplayItem(
                    key = "album_$k",
                    title = sample.album,
                    subtitle = "${sample.artist} · $mins min",
                    totalMinutes = mins,
                    playCount = group.size,
                    artworkUri = group.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
                )
            }
            .sortedWith(compareByDescending<RankedReplayItem> { it.totalMinutes }.thenByDescending { it.playCount })
            .take(5)

        val topGenres = filtered
            .groupBy { it.genre }
            .map { (genre, group) ->
                val mins = (group.sumOf { it.listenedMs } / 60_000L).toInt().coerceAtLeast(1)
                RankedReplayItem(
                    key = "genre_$genre",
                    title = genre,
                    subtitle = "$mins min",
                    totalMinutes = mins,
                    playCount = group.size
                )
            }
            .sortedWith(compareByDescending<RankedReplayItem> { it.totalMinutes }.thenByDescending { it.playCount })
            .take(5)

        val peakHour = filtered
            .groupingBy { it.hourOfDay }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        val peakHourLabel = when (peakHour) {
            null -> "Anytime"
            in 5..11 -> "Mornings (${formatHour(peakHour)})"
            in 12..16 -> "Afternoons (${formatHour(peakHour)})"
            in 17..20 -> "Evenings (${formatHour(peakHour)})"
            else -> "Late nights (${formatHour(peakHour)})"
        }

        val biggestDay = filtered
            .groupBy { it.dayKey }
            .maxByOrNull { (_, list) -> list.sumOf { it.listenedMs } }
        val biggestDayLabel = if (biggestDay != null && biggestDay.key.isNotBlank()) {
            val mins = (biggestDay.value.sumOf { it.listenedMs } / 60_000L).toInt().coerceAtLeast(1)
            "${formatDayKey(biggestDay.key)} ($mins min)"
        } else {
            "No standout day yet"
        }

        return ReplaySnapshot(
            timeframe = timeframe,
            totalMinutes = totalMinutes,
            totalPlays = totalPlays,
            memberSinceLabel = memberLabel,
            topSongs = topSongs,
            topArtists = topArtists,
            topAlbums = topAlbums,
            topGenres = topGenres,
            uniqueSongsCount = filtered.map { it.songId }.distinct().size,
            uniqueArtistsCount = filtered.map { it.artist.lowercase(Locale.getDefault()) }.distinct().size,
            uniqueAlbumsCount = filtered.map { it.album.lowercase(Locale.getDefault()) }.distinct().size,
            peakHourLabel = peakHourLabel,
            biggestDayLabel = biggestDayLabel
        )
    }

    fun getRecentEvents(limit: Int = 40): List<ListeningEvent> {
        return synchronized(lock) {
            ensureLoadedLocked()
            cachedEvents.asReversed().take(limit)
        }
    }

    private fun inferGenre(song: Song): String {
        val hay = "${song.folderName} ${song.album} ${song.artist}".lowercase(Locale.getDefault())
        return when {
            "hip" in hay || "rap" in hay || "trap" in hay -> "Hip-Hop"
            "rock" in hay || "metal" in hay || "punk" in hay -> "Rock"
            "pop" in hay -> "Pop"
            "jazz" in hay -> "Jazz"
            "classical" in hay || "symphon" in hay || "piano" in hay -> "Classical"
            "electronic" in hay || "edm" in hay || "house" in hay || "techno" in hay -> "Electronic"
            "r&b" in hay || "soul" in hay -> "R&B"
            "indie" in hay || "alt" in hay -> "Indie"
            "world" in hay || "hindi" in hay || "punjabi" in hay || "bollywood" in hay -> "World"
            "lofi" in hay || "lo-fi" in hay || "chill" in hay || "ambient" in hay -> "Chill"
            song.folderName.isNotBlank() -> song.folderName.replaceFirstChar { it.uppercase() }
            else -> "Pop"
        }
    }

    private fun formatHour(hour: Int): String {
        val h = hour % 12
        val display = if (h == 0) 12 else h
        val suffix = if (hour < 12) "AM" else "PM"
        return "$display $suffix"
    }

    private fun formatDayKey(dayKey: String): String {
        return runCatching {
            val parsed = DAY_FMT.parse(dayKey) ?: return dayKey
            DISPLAY_DAY_FMT.format(parsed)
        }.getOrDefault(dayKey)
    }

    companion object {
        private const val FILE_NAME = "r9_listening_history.json"
        private const val MAX_EVENTS = 5_000
        private val DAY_FMT = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        private val DISPLAY_DAY_FMT = SimpleDateFormat("MMM d", Locale.getDefault())
        private val MEMBER_FMT = SimpleDateFormat("MM/yy", Locale.US)
    }
}
