package com.music.cue.org.utils

import androidx.compose.runtime.Immutable
import java.io.File

@Immutable
data class LyricWord(
    val timestampMs: Long,
    val text: String
)

@Immutable
data class LyricLine(
    val timestampMs: Long,
    val text: String,
    val isInstrumental: Boolean = false,
    val isBackgroundVocal: Boolean = false,
    val words: List<LyricWord> = emptyList()
)

/**
 * Pure-Kotlin LRC parser supporting synced timestamps, multi-timestamp lines,
 * [offset:+/-ms], metadata header skipping, inline enhanced word-timing tag
 * parsing/stripping (<mm:ss.xx>), voice/agent marker stripping (v1:, [v1], <v ...>, bg:),
 * background-vocal flagging, standalone instrumental (♪) detection, escaped
 * punctuation decoding, plain-text fallback, and binary-search lookup.
 */
object LrcParser {

    private val TIMESTAMP_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val OFFSET_REGEX = Regex("\\[offset:\\s*([+-]?\\d+)\\s*]", RegexOption.IGNORE_CASE)
    private val META_TAG_REGEX = Regex("^\\[[a-zA-Z]+:.*]$")
    private val INLINE_WORD_TIME_REGEX = Regex("<(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?>")

    // Voice/agent marker patterns (include \u00A0 non-breaking space as whitespace)
    private val INLINE_VOICE_XML_REGEX = Regex("</?v(?:[\\s\\u00A0]+[^>]*)?>", RegexOption.IGNORE_CASE)
    private val LEADING_BG_TAG_REGEX = Regex("^(?:[\\[({<]bg[\\])}>][\\s\\u00A0]*:?|bg[\\s\\u00A0]*[:\\-–])[\\s\\u00A0]*", RegexOption.IGNORE_CASE)
    private val LEADING_BRACKET_VOICE_REGEX = Regex("^[\\[({<](?:v[1-9]|bg)[\\])}>][\\s\\u00A0]*:?[\\s\\u00A0]*", RegexOption.IGNORE_CASE)
    private val LEADING_DELIM_VOICE_REGEX = Regex("^(?:v[1-9]|bg)[\\s\\u00A0]*[:\\-–][\\s\\u00A0]*", RegexOption.IGNORE_CASE)
    private val LEADING_SPACE_VOICE_REGEX = Regex("^v[1-9][\\s\\u00A0]+(?=\\S)", RegexOption.IGNORE_CASE)
    private val INSTRUMENTAL_ONLY_REGEX = Regex("^[♪♫♩♬🎵🎶\\s·•.\\-–—]+$")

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

        // Pre-scan [offset:+/-ms] across the entire file so headers placed anywhere
        // (top or bottom) apply uniformly to every line and inline word timestamp.
        var offsetMs = 0L
        val lines = normalized.lines()
        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            OFFSET_REGEX.find(trimmed)?.let { offsetMatch ->
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: offsetMs
            }
        }

        val syncedLines = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<LyricLine>()

        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach

            if (OFFSET_REGEX.matches(trimmed)) {
                return@forEach
            }

            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) {
                if (!META_TAG_REGEX.matches(trimmed)) {
                    val line = buildLyricLine(-1L, trimmed, offsetMs)
                    if (line != null) plainLines.add(line)
                }
                return@forEach
            }

            val afterLastTag = trimmed.substring(matches.last().range.last + 1)
            val templateLine = buildLyricLine(0L, afterLastTag, offsetMs) ?: return@forEach

            val parsedTimestamps = matches.mapNotNull { match ->
                parseTimestampMatchToMs(match)?.let { rawMs -> (rawMs - offsetMs).coerceAtLeast(0L) }
            }
            if (parsedTimestamps.isEmpty()) return@forEach

            val firstLineTs = parsedTimestamps.first()
            parsedTimestamps.forEachIndexed { occurrenceIdx, shiftedMs ->
                val resolvedWords = when {
                    templateLine.words.isEmpty() -> emptyList()
                    occurrenceIdx == 0 -> {
                        templateLine.words.map { w ->
                            if (w.timestampMs < 0L) w.copy(timestampMs = shiftedMs) else w
                        }.sortedBy { it.timestampMs }
                    }
                    else -> {
                        // For repeated multi-timestamp lines (e.g. [00:10.00][01:20.00]...),
                        // shift each word by the delta from the first line timestamp.
                        val delta = shiftedMs - firstLineTs
                        templateLine.words.map { w ->
                            val baseTs = if (w.timestampMs < 0L) firstLineTs else w.timestampMs
                            w.copy(timestampMs = (baseTs + delta).coerceAtLeast(0L))
                        }.sortedBy { it.timestampMs }
                    }
                }
                syncedLines.add(templateLine.copy(timestampMs = shiftedMs, words = resolvedWords))
            }
        }

        return if (syncedLines.isNotEmpty()) {
            syncedLines.sortedBy { it.timestampMs }
        } else {
            plainLines
        }
    }

    private fun parseTimestampMatchToMs(match: MatchResult): Long? {
        val minutes = match.groupValues[1].toLongOrNull() ?: return null
        val seconds = match.groupValues[2].toLongOrNull() ?: return null
        val fractionRaw = match.groupValues.getOrNull(3).orEmpty()
        val millis = when (fractionRaw.length) {
            0 -> 0L
            1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10L
            else -> fractionRaw.take(3).toLongOrNull() ?: 0L
        }
        return minutes * 60_000L + seconds * 1_000L + millis
    }

    private fun parseInlineWords(rawText: String, offsetMs: Long): List<LyricWord> {
        val wordMatches = INLINE_WORD_TIME_REGEX.findAll(rawText).toList()
        if (wordMatches.isEmpty()) return emptyList()
        val parsed = mutableListOf<LyricWord>()
        val leadingRaw = rawText.substring(0, wordMatches[0].range.first)
        val leadingClean = decodeEscapedPunctuation(stripVoiceTags(leadingRaw))
        if (leadingClean.isNotEmpty()) {
            val withTrailingSpace = if (leadingRaw.endsWith(" ") && !leadingClean.endsWith(" ")) "$leadingClean " else leadingClean
            parsed.add(LyricWord(timestampMs = -1L, text = withTrailingSpace))
        }
        for (i in wordMatches.indices) {
            val match = wordMatches[i]
            val rawMs = parseTimestampMatchToMs(match) ?: continue
            val shiftedMs = (rawMs - offsetMs).coerceAtLeast(0L)
            val start = match.range.last + 1
            val end = if (i + 1 < wordMatches.size) wordMatches[i + 1].range.first else rawText.length
            if (start >= end) continue
            val segmentRaw = rawText.substring(start, end)
            val segmentClean = decodeEscapedPunctuation(segmentRaw.replace(INLINE_VOICE_XML_REGEX, ""))
            if (segmentClean.isNotEmpty()) {
                parsed.add(LyricWord(timestampMs = shiftedMs, text = segmentClean))
            }
        }
        return parsed
    }

    private fun buildLyricLine(timestampMs: Long, rawText: String, offsetMs: Long): LyricLine? {
        val words = if (timestampMs >= 0L) parseInlineWords(rawText, offsetMs) else emptyList()
        val noInline = stripInlineTags(rawText)
        val hasBgPrefix = LEADING_BG_TAG_REGEX.containsMatchIn(noInline.trimStart())
        val cleaned = decodeEscapedPunctuation(stripVoiceTags(noInline))
        if (cleaned.isEmpty()) return null
        val isInstrumental = cleaned.any { it == '♪' || it == '♫' || it == '♩' || it == '♬' } &&
            INSTRUMENTAL_ONLY_REGEX.matches(cleaned)
        val isParenBg = cleaned.length >= 3 && cleaned.startsWith("(") && cleaned.endsWith(")")
        val cleanedWords = if (!isInstrumental && words.size >= 2) {
            words
        } else {
            emptyList()
        }
        return LyricLine(
            timestampMs = timestampMs,
            text = if (isInstrumental) "♪" else cleaned,
            isInstrumental = isInstrumental,
            isBackgroundVocal = !isInstrumental && (hasBgPrefix || isParenBg),
            words = cleanedWords
        )
    }

    fun decodeEscapedPunctuation(text: String): String {
        if (!text.contains('\\') && !text.contains('&')) return text
        return text
            .replace("\\\"", "\"")
            .replace("\\'", "'")
            .replace("\\&", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }

    fun stripInlineTags(text: String): String {
        return text.replace(INLINE_WORD_TIME_REGEX, "").trim()
    }

    /**
     * Strips leading voice/agent tags such as v1:, V1:, [v1], (v1), {v1}, <v1>,
     * bg:, <v ...>, </v>, and delimiter-less "v1 " / "V1 " prefixes while
     * preserving real words like "V12" or "VIP".
     */
    fun stripVoiceTags(text: String): String {
        var cleaned = text.replace(INLINE_VOICE_XML_REGEX, "").trimStart { it.isWhitespace() || it == '\u00A0' }
        var previous: String
        do {
            previous = cleaned
            cleaned = cleaned
                .replace(LEADING_BRACKET_VOICE_REGEX, "")
                .replace(LEADING_DELIM_VOICE_REGEX, "")
                .replace(LEADING_SPACE_VOICE_REGEX, "")
                .trimStart { it.isWhitespace() || it == '\u00A0' }
        } while (cleaned != previous && cleaned.isNotEmpty())
        return cleaned.trim { it.isWhitespace() || it == '\u00A0' }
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
