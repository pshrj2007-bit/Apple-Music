package com.music.cue.org.utils

import androidx.compose.runtime.Immutable
import java.io.File

@Immutable
data class LyricLine(
    val timestampMs: Long,
    val text: String
)

/**
 * Pure-Kotlin LRC parser supporting synced timestamps, multi-timestamp lines,
 * [offset:+/-ms], metadata header skipping, inline enhanced word-timing tag
 * stripping (<mm:ss.xx>), plain-text fallback, and binary-search lookup.
 */
object LrcParser {

    private val TIMESTAMP_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val OFFSET_REGEX = Regex("\\[offset:\\s*([+-]?\\d+)\\s*]", RegexOption.IGNORE_CASE)
    private val META_TAG_REGEX = Regex("^\\[[a-zA-Z]+:.*]$")
    private val INLINE_WORD_TIME_REGEX = Regex("<\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?>")

    fun loadForAudioPath(audioFilePath: String): List<LyricLine> {
        if (audioFilePath.isBlank()) return emptyList()
        return runCatching {
            val audioFile = File(audioFilePath)
            val baseName = audioFile.nameWithoutExtension
            val parent = audioFile.parentFile ?: return emptyList()
            val lrcFile = File(parent, "$baseName.lrc")
            if (!lrcFile.exists() || !lrcFile.canRead()) return emptyList()
            parse(lrcFile.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    fun parse(content: String): List<LyricLine> {
        if (content.isBlank()) return emptyList()
        val normalized = content.removePrefix("\uFEFF")

        var offsetMs = 0L
        val syncedLines = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<LyricLine>()

        normalized.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach

            OFFSET_REGEX.find(trimmed)?.let { offsetMatch ->
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: offsetMs
                return@forEach
            }

            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) {
                if (!META_TAG_REGEX.matches(trimmed)) {
                    val clean = stripInlineTags(trimmed)
                    if (clean.isNotEmpty()) {
                        plainLines.add(LyricLine(timestampMs = -1L, text = clean))
                    }
                }
                return@forEach
            }

            val afterLastTag = trimmed.substring(matches.last().range.last + 1)
            val text = stripInlineTags(afterLastTag)
            if (text.isEmpty()) return@forEach

            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@forEach
                val seconds = match.groupValues[2].toLongOrNull() ?: return@forEach
                val fractionRaw = match.groupValues.getOrNull(3).orEmpty()
                val millis = when (fractionRaw.length) {
                    0 -> 0L
                    1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fractionRaw.take(3).toLongOrNull() ?: 0L
                }
                val rawMs = minutes * 60_000L + seconds * 1_000L + millis
                val shiftedMs = (rawMs - offsetMs).coerceAtLeast(0L)
                syncedLines.add(LyricLine(timestampMs = shiftedMs, text = text))
            }
        }

        return if (syncedLines.isNotEmpty()) {
            syncedLines.sortedBy { it.timestampMs }
        } else {
            plainLines
        }
    }

    fun stripInlineTags(text: String): String {
        return text.replace(INLINE_WORD_TIME_REGEX, "").trim()
    }

    fun isSynced(lyrics: List<LyricLine>): Boolean {
        return lyrics.any { it.timestampMs >= 0L }
    }

    /**
     * Binary search for the active synced lyric index at [positionMs].
     * Returns -1 when empty or unsynced.
     */
    fun findActiveIndex(lyrics: List<LyricLine>, positionMs: Long): Int {
        if (lyrics.isEmpty() || lyrics.first().timestampMs < 0L) return -1
        var low = 0
        var high = lyrics.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lyrics[mid].timestampMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
