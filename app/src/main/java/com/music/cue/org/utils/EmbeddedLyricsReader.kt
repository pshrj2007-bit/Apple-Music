package com.music.cue.org.utils

import android.content.Context
import android.net.Uri
import android.util.LruCache
import androidx.core.net.toUri
import com.music.cue.org.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.InputStream
import java.nio.charset.Charset

/**
 * Pure-Kotlin, zero-dependency embedded lyrics extractor.
 * Streams header/metadata bytes via ContentResolver so large lossless files
 * are never loaded completely into RAM.
 *
 * Priority order:
 *  1. Sidecar .lrc file alongside the audio file
 *  2. FLAC Vorbis comments (SYNCEDLYRICS, LYRICS, UNSYNCEDLYRICS)
 *  3. MP3 ID3v2.3 (32-bit BE sizes) / ID3v2.4 (synchsafe 28-bit sizes) SYLT & USLT
 *  4. MP4/M4A moov -> udta -> meta (skip 4-byte FullBox header) -> ilst -> ©lyr -> data
 *  5. Optional fallback text from Media3 MediaMetadata
 */
object EmbeddedLyricsReader {

    private const val MAX_CACHE_ENTRIES = 64
    private const val MAX_LYRICS_BYTES = 512 * 1024 // 512 KB cap per tag
    private const val MAX_ID3_TAG_BYTES = 8 * 1024 * 1024
    private const val MAX_ATOM_SCAN_BYTES = 16L * 1024L * 1024L

    private val cache = LruCache<String, List<LyricLine>>(MAX_CACHE_ENTRIES)
    private val sourceCache = LruCache<String, String>(MAX_CACHE_ENTRIES)

    fun getLyricsSource(song: Song): String? {
        val cacheKey = "${song.contentUri}|${song.dateAdded}"
        return sourceCache.get(cacheKey)
    }

    suspend fun loadLyrics(
        context: Context,
        song: Song,
        mediaMetadataLyrics: String? = null
    ): List<LyricLine> = withContext(Dispatchers.IO) {
        val cacheKey = "${song.contentUri}|${song.dateAdded}"
        cache.get(cacheKey)?.let { cached ->
            if (cached.isNotEmpty() || mediaMetadataLyrics.isNullOrBlank()) {
                return@withContext cached
            }
        }

        // 1. Sidecar .lrc file
        val sidecar = LrcParser.loadForAudioPath(song.filePath)
        if (sidecar.isNotEmpty()) {
            cache.put(cacheKey, sidecar)
            sourceCache.put(cacheKey, "Local lyrics")
            return@withContext sidecar
        }

        // 2-4. Embedded container tags (streamed)
        val uri = runCatching { song.contentUri.toUri() }.getOrNull()
        val embedded = if (uri != null) {
            runCatching { readEmbeddedFromUri(context, uri, song.fileExtension) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }

        if (embedded.isNotEmpty()) {
            cache.put(cacheKey, embedded)
            sourceCache.put(cacheKey, "Embedded lyrics")
            return@withContext embedded
        }

        // 5. Fallback to Media3 MediaMetadata lyrics if provided
        val fromMeta = if (!mediaMetadataLyrics.isNullOrBlank()) {
            LrcParser.parse(mediaMetadataLyrics)
        } else {
            emptyList()
        }
        cache.put(cacheKey, fromMeta)
        if (fromMeta.isNotEmpty()) {
            sourceCache.put(cacheKey, "Embedded lyrics")
        }
        fromMeta
    }

    private fun readEmbeddedFromUri(
        context: Context,
        uri: Uri,
        extHint: String
    ): List<LyricLine> {
        context.contentResolver.openInputStream(uri)?.use { raw ->
            val stream = BufferedInputStream(raw, 16 * 1024)
            stream.mark(16)
            val magic = ByteArray(12)
            val read = readFullyUpTo(stream, magic)
            if (read < 4) return emptyList()
            stream.reset()

            // FLAC: "fLaC"
            if (magic[0] == 'f'.code.toByte() &&
                magic[1] == 'L'.code.toByte() &&
                magic[2] == 'a'.code.toByte() &&
                magic[3] == 'C'.code.toByte()
            ) {
                return readFlacLyrics(stream)
            }

            // ID3v2: "ID3"
            if (magic[0] == 'I'.code.toByte() &&
                magic[1] == 'D'.code.toByte() &&
                magic[2] == '3'.code.toByte()
            ) {
                return readId3v2Lyrics(stream)
            }

            // MP4/M4A: "ftyp" at offset 4
            if (read >= 8 &&
                magic[4] == 'f'.code.toByte() &&
                magic[5] == 't'.code.toByte() &&
                magic[6] == 'y'.code.toByte() &&
                magic[7] == 'p'.code.toByte()
            ) {
                return readMp4Lyrics(stream)
            }

            // Extension fallback hint
            return when (extHint.lowercase()) {
                "flac" -> readFlacLyrics(stream)
                "mp3" -> readId3v2Lyrics(stream)
                "m4a", "mp4", "alac" -> readMp4Lyrics(stream)
                else -> emptyList()
            }
        }
        return emptyList()
    }

    // ---- FLAC Vorbis Comments ----

    private fun readFlacLyrics(stream: InputStream): List<LyricLine> {
        val header = ByteArray(4)
        if (!readFully(stream, header)) return emptyList()
        if (header.decodeToString() != "fLaC") return emptyList()

        val blockHeader = ByteArray(4)
        var syncedText: String? = null
        var lyricsText: String? = null
        var unsyncedText: String? = null

        var isLast = false
        var blockCount = 0
        while (!isLast && blockCount < 64) {
            blockCount++
            if (!readFully(stream, blockHeader)) break
            val b0 = blockHeader[0].toInt() and 0xFF
            isLast = (b0 and 0x80) != 0
            val blockType = b0 and 0x7F
            val blockLen = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                ((blockHeader[2].toInt() and 0xFF) shl 8) or
                (blockHeader[3].toInt() and 0xFF)

            if (blockType == 4 && blockLen in 8..MAX_ID3_TAG_BYTES) {
                val payload = ByteArray(blockLen)
                if (!readFully(stream, payload)) break
                parseVorbisComments(payload).forEach { (key, value) ->
                    when (key.uppercase()) {
                        "SYNCEDLYRICS" -> if (syncedText.isNullOrBlank()) syncedText = value
                        "LYRICS" -> if (lyricsText.isNullOrBlank()) lyricsText = value
                        "UNSYNCEDLYRICS" -> if (unsyncedText.isNullOrBlank()) unsyncedText = value
                    }
                }
                if (!syncedText.isNullOrBlank()) break
            } else {
                if (!skipExactly(stream, blockLen.toLong())) break
            }
        }

        val chosen = listOfNotNull(syncedText, lyricsText, unsyncedText).firstOrNull { it.isNotBlank() }
        return if (chosen != null) LrcParser.parse(chosen) else emptyList()
    }

    private fun parseVorbisComments(data: ByteArray): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        var pos = 0
        if (pos + 4 > data.size) return result
        val vendorLen = readIntLE(data, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen > data.size) return result
        pos += vendorLen

        if (pos + 4 > data.size) return result
        val commentCount = readIntLE(data, pos)
        pos += 4
        if (commentCount < 0 || commentCount > 2000) return result

        repeat(commentCount) {
            if (pos + 4 > data.size) return result
            val len = readIntLE(data, pos)
            pos += 4
            if (len < 0 || pos + len > data.size) return result
            val entry = String(data, pos, len, Charsets.UTF_8)
            pos += len
            val eq = entry.indexOf('=')
            if (eq > 0) {
                val key = entry.substring(0, eq).trim()
                val value = entry.substring(eq + 1)
                if (key.equals("SYNCEDLYRICS", true) ||
                    key.equals("LYRICS", true) ||
                    key.equals("UNSYNCEDLYRICS", true)
                ) {
                    result.add(key to value)
                }
            }
        }
        return result
    }

    // ---- MP3 ID3v2.3 / ID3v2.4 ----

    private fun readId3v2Lyrics(stream: InputStream): List<LyricLine> {
        val header = ByteArray(10)
        if (!readFully(stream, header)) return emptyList()
        if (header[0] != 'I'.code.toByte() ||
            header[1] != 'D'.code.toByte() ||
            header[2] != '3'.code.toByte()
        ) {
            return emptyList()
        }

        val majorVersion = header[3].toInt() and 0xFF
        val flags = header[5].toInt() and 0xFF
        val tagSize = readSynchsafeInt(header, 6)
        if (tagSize <= 0 || tagSize > MAX_ID3_TAG_BYTES) return emptyList()

        var remaining = tagSize
        // Skip extended header if present
        if ((flags and 0x40) != 0) {
            val extHeader = ByteArray(4)
            if (!readFully(stream, extHeader)) return emptyList()
            val extSize = if (majorVersion == 4) {
                readSynchsafeInt(extHeader, 0) - 4
            } else {
                readIntBE(extHeader, 0)
            }
            if (extSize < 0 || extSize > remaining) return emptyList()
            if (!skipExactly(stream, extSize.toLong())) return emptyList()
            remaining -= (4 + extSize)
        }

        var syltLines: List<LyricLine> = emptyList()
        var usltText: String? = null
        val frameHeader = ByteArray(10)

        while (remaining >= 10) {
            if (!readFully(stream, frameHeader)) break
            remaining -= 10
            if (frameHeader[0] == 0.toByte() && frameHeader[1] == 0.toByte()) break

            val frameId = String(frameHeader, 0, 4, Charsets.ISO_8859_1)
            // ID3v2.3 uses plain 32-bit BE frame sizes; ID3v2.4 uses synchsafe 28-bit sizes.
            val frameSize = if (majorVersion >= 4) {
                readSynchsafeInt(frameHeader, 4)
            } else {
                readIntBE(frameHeader, 4)
            }
            if (frameSize <= 0 || frameSize > remaining) break

            if (frameSize <= MAX_LYRICS_BYTES && (frameId == "SYLT" || frameId == "USLT")) {
                val frameData = ByteArray(frameSize)
                if (!readFully(stream, frameData)) break
                remaining -= frameSize
                when (frameId) {
                    "SYLT" -> {
                        val parsed = parseSyltFrame(frameData)
                        if (parsed.isNotEmpty() && syltLines.isEmpty()) {
                            syltLines = parsed
                        }
                    }
                    "USLT" -> {
                        val parsedText = parseUsltFrame(frameData)
                        if (!parsedText.isNullOrBlank() && usltText.isNullOrBlank()) {
                            usltText = parsedText
                        }
                    }
                }
            } else {
                if (!skipExactly(stream, frameSize.toLong())) break
                remaining -= frameSize
            }
        }

        if (syltLines.isNotEmpty()) return syltLines.sortedBy { it.timestampMs }
        if (!usltText.isNullOrBlank()) return LrcParser.parse(usltText!!)
        return emptyList()
    }

    private fun parseUsltFrame(data: ByteArray): String? {
        if (data.size < 5) return null
        val encoding = data[0].toInt() and 0xFF
        val charset = charsetForId3Encoding(encoding)
        val isWide = encoding == 1 || encoding == 2
        // Skip encoding (1) + language (3)
        var pos = 4
        // Skip null-terminated content descriptor
        pos = skipNullTerminated(data, pos, isWide)
        if (pos >= data.size) return null
        return decodeId3String(data, pos, data.size - pos, charset).trim().ifEmpty { null }
    }

    private fun parseSyltFrame(data: ByteArray): List<LyricLine> {
        if (data.size < 7) return emptyList()
        val encoding = data[0].toInt() and 0xFF
        val charset = charsetForId3Encoding(encoding)
        val isWide = encoding == 1 || encoding == 2
        // encoding (1) + language (3) + timeStampFormat (1) + contentType (1)
        val timeStampFormat = data[4].toInt() and 0xFF
        var pos = 6
        pos = skipNullTerminated(data, pos, isWide)
        if (pos >= data.size) return emptyList()

        val lines = mutableListOf<LyricLine>()
        val pendingText = StringBuilder()

        while (pos < data.size) {
            val textEnd = findNullTerminator(data, pos, isWide)
            if (textEnd < 0) break
            val segment = decodeId3String(data, pos, textEnd - pos, charset)
            pos = textEnd + if (isWide) 2 else 1
            if (pos + 4 > data.size) break
            val rawStamp = readIntBE(data, pos).toLong() and 0xFFFFFFFFL
            pos += 4
            // Format 2 = milliseconds; Format 1 = MPEG frames (fallback raw)
            val timestampMs = if (timeStampFormat == 2) rawStamp else rawStamp

            val clean = LrcParser.stripInlineTags(segment)
            if (clean.contains('\n')) {
                val parts = clean.split('\n')
                parts.forEach { p ->
                    pendingText.append(p)
                    val built = pendingText.toString().trim()
                    if (built.isNotEmpty()) {
                        lines.add(LyricLine(timestampMs = timestampMs, text = built))
                    }
                    pendingText.clear()
                }
            } else if (clean.isNotEmpty()) {
                lines.add(LyricLine(timestampMs = timestampMs, text = clean))
            }
        }
        return lines
    }

    private fun charsetForId3Encoding(encoding: Int): Charset = when (encoding) {
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> Charsets.ISO_8859_1
    }

    private fun findNullTerminator(data: ByteArray, start: Int, isWide: Boolean): Int {
        var i = start
        if (isWide) {
            while (i + 1 < data.size) {
                if (data[i] == 0.toByte() && data[i + 1] == 0.toByte()) return i
                i += 2
            }
        } else {
            while (i < data.size) {
                if (data[i] == 0.toByte()) return i
                i++
            }
        }
        return -1
    }

    private fun skipNullTerminated(data: ByteArray, start: Int, isWide: Boolean): Int {
        val term = findNullTerminator(data, start, isWide)
        return if (term >= 0) term + (if (isWide) 2 else 1) else data.size
    }

    private fun decodeId3String(data: ByteArray, offset: Int, length: Int, charset: Charset): String {
        if (length <= 0) return ""
        return String(data, offset, length, charset).removePrefix("\uFEFF")
    }

    // ---- MP4 / M4A (©lyr atom) ----

    private fun readMp4Lyrics(stream: InputStream): List<LyricLine> {
        val text = scanMp4Container(stream, MAX_ATOM_SCAN_BYTES, targetPath = listOf("moov", "udta", "meta", "ilst", "©lyr", "data"))
        return if (!text.isNullOrBlank()) LrcParser.parse(text) else emptyList()
    }

    private fun scanMp4Container(
        stream: InputStream,
        maxBytes: Long,
        targetPath: List<String>
    ): String? {
        var remaining = maxBytes
        val header = ByteArray(8)
        val extSizeBuf = ByteArray(8)
        val target = targetPath.firstOrNull() ?: return null

        while (remaining >= 8) {
            if (!readFully(stream, header)) return null
            val boxSize32 = readIntBE(header, 0).toLong() and 0xFFFFFFFFL
            val boxType = String(header, 4, 4, Charsets.ISO_8859_1)
            var headerSize = 8L
            val boxSize = when (boxSize32) {
                1L -> {
                    if (remaining < 16 || !readFully(stream, extSizeBuf)) return null
                    headerSize = 16L
                    readLongBE(extSizeBuf, 0)
                }
                0L -> remaining
                else -> boxSize32
            }

            if (boxSize < headerSize || boxSize > MAX_ATOM_SCAN_BYTES * 64L) {
                return null
            }
            val payloadSize = (boxSize - headerSize).coerceAtMost(remaining - headerSize)
            if (payloadSize < 0) return null
            remaining -= boxSize

            if (boxType == target) {
                if (targetPath.size == 1) {
                    // "data" atom: 4-byte type indicator + 4-byte locale + UTF-8 text
                    if (payloadSize in 9..MAX_LYRICS_BYTES.toLong()) {
                        val payload = ByteArray(payloadSize.toInt())
                        if (!readFully(stream, payload)) return null
                        return String(payload, 8, payload.size - 8, Charsets.UTF_8)
                    }
                    return null
                }

                var childSize = payloadSize
                // MP4 "meta" box is a FullBox: skip 4-byte version/flags header before children.
                if (boxType == "meta") {
                    if (childSize < 4 || !skipExactly(stream, 4L)) return null
                    childSize -= 4
                }
                val found = scanMp4Container(stream, childSize, targetPath.drop(1))
                if (!found.isNullOrBlank()) return found
                return null
            } else {
                // Skip non-target boxes safely (avoid huge mdat hangs)
                if (boxType == "mdat" && payloadSize > MAX_ATOM_SCAN_BYTES) {
                    return null
                }
                if (!skipExactly(stream, payloadSize)) return null
            }
        }
        return null
    }

    // ---- Binary Helpers ----

    private fun readIntBE(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
    }

    private fun readIntLE(data: ByteArray, offset: Int): Int {
        return (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8) or
            ((data[offset + 2].toInt() and 0xFF) shl 16) or
            ((data[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun readLongBE(data: ByteArray, offset: Int): Long {
        var result = 0L
        for (i in 0 until 8) {
            result = (result shl 8) or (data[offset + i].toLong() and 0xFFL)
        }
        return result
    }

    private fun readSynchsafeInt(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0x7F) shl 21) or
            ((data[offset + 1].toInt() and 0x7F) shl 14) or
            ((data[offset + 2].toInt() and 0x7F) shl 7) or
            (data[offset + 3].toInt() and 0x7F)
    }

    private fun readFully(stream: InputStream, buffer: ByteArray): Boolean {
        var offset = 0
        while (offset < buffer.size) {
            val n = stream.read(buffer, offset, buffer.size - offset)
            if (n <= 0) return false
            offset += n
        }
        return true
    }

    private fun readFullyUpTo(stream: InputStream, buffer: ByteArray): Int {
        var offset = 0
        while (offset < buffer.size) {
            val n = stream.read(buffer, offset, buffer.size - offset)
            if (n <= 0) break
            offset += n
        }
        return offset
    }

    private fun skipExactly(stream: InputStream, bytes: Long): Boolean {
        if (bytes <= 0L) return true
        var remaining = bytes
        val scratch = ByteArray(4096)
        while (remaining > 0L) {
            val skipped = stream.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val toRead = remaining.coerceAtMost(scratch.size.toLong()).toInt()
                val n = stream.read(scratch, 0, toRead)
                if (n <= 0) return false
                remaining -= n
            }
        }
        return true
    }
}
