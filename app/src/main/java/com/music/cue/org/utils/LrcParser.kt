package com.music.cue.org.utils

import androidx.compose.runtime.Immutable
import java.io.File

@Immutable
data class LyricLine(
    val timestampMs: Long,
    val text: String
)

/**
 * Parses local sidecar .lrc lyric files located alongside the audio file.
 * Fails silently to emptyList() under scoped storage restrictions or when absent.
 */
object LrcParser {

    private val TIMESTAMP_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")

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
        val lines = mutableListOf<LyricLine>()
        content.lineSequence().forEach { rawLine ->
            val matches = TIMESTAMP_REGEX.findAll(rawLine).toList()
            if (matches.isEmpty()) return@forEach
            val text = rawLine.substring(matches.last().range.last + 1).trim()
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
                val totalMs = minutes * 60_000L + seconds * 1_000L + millis
                lines.add(LyricLine(timestampMs = totalMs, text = text))
            }
        }
        return lines.sortedBy { it.timestampMs }
    }

    fun findActiveIndex(lyrics: List<LyricLine>, positionMs: Long): Int {
        if (lyrics.isEmpty()) return -1
        var active = -1
        for (i in lyrics.indices) {
            if (lyrics[i].timestampMs <= positionMs) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}
