package com.music.cue.org.utils

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.util.Locale

@Immutable
data class ReplayGainTags(
    val trackGainDb: Double? = null,
    val albumGainDb: Double? = null,
    val trackPeak: Double? = null,
    val albumPeak: Double? = null,
    /** Raw R128 Q7.8 integer already divided by 256.0 (relative to -23 LUFS). */
    val r128TrackGainDb: Double? = null,
    /** Raw R128 album Q7.8 integer already divided by 256.0 (relative to -23 LUFS). */
    val r128AlbumGainDb: Double? = null,
    val source: String? = null
) {
    /**
     * Effective gain in dB aligned to the ReplayGain (-18 LUFS) reference.
     * R128 tags target -23 LUFS, so +5.0 dB aligns them to -18 LUFS (unless
     * skipped when the Opus decoder already applies header output gain).
     */
    fun effectiveTrackGainDb(isOpusContainer: Boolean = false): Double? {
        if (trackGainDb != null) return trackGainDb
        val r128 = r128TrackGainDb ?: return null
        return if (isOpusContainer) r128 else r128 + 5.0
    }

    fun isEmpty(): Boolean =
        trackGainDb == null && albumGainDb == null &&
            r128TrackGainDb == null && r128AlbumGainDb == null
}

/**
 * Pure-Kotlin, header-only streaming reader for offline ReplayGain / R128 tags.
 * Reads bounded headers on Dispatchers.IO with zero full-file RAM buffering:
 *  - FLAC: Vorbis Comment metadata block (type 4)
 *  - MP3 / ID3v2: TXXX frames (UTF-8, UTF-16, UTF-16BE, ISO-8859-1)
 *  - MP4 / M4A: freeform `----` atoms inside moov/udta/meta/ilst
 *  - Ogg (Vorbis / Opus): VorbisComment header packet (read-only bounded prefix)
 */
object ReplayGainTagReader {

    private const val MAX_HEADER_BYTES = 1024 * 1024 * 2 // 2 MB hard cap for header scanning
    private const val MAX_BLOCK_BYTES = 512 * 1024 // 512 KB cap per individual tag block

    private val GAIN_REGEX = Regex("""([+-]?\d+(?:\.\d+)?)""")

    fun read(context: Context, uri: Uri, fileExtension: String): ReplayGainTags {
        return runCatching {
            val ext = fileExtension.lowercase(Locale.US)
            context.contentResolver.openInputStream(uri)?.use { raw ->
                BufferedInputStream(raw, 16 * 1024).use { stream ->
                    stream.mark(16)
                    val magic = ByteArray(12)
                    val n = readFullyAllowEof(stream, magic)
                    stream.reset()
                    if (n < 4) return@use ReplayGainTags()

                    when {
                        startsWithAscii(magic, "fLaC") -> readFlac(stream)
                        startsWithAscii(magic, "ID3") -> readId3v2(stream)
                        n >= 8 && startsWithAscii(magic, "ftyp", offset = 4) -> readMp4(stream)
                        startsWithAscii(magic, "OggS") -> readOggVorbisComments(stream)
                        ext == "flac" -> readFlac(stream)
                        ext == "mp3" -> readId3v2(stream)
                        ext == "m4a" || ext == "mp4" || ext == "alac" -> readMp4(stream)
                        else -> ReplayGainTags()
                    }
                }
            } ?: ReplayGainTags()
        }.getOrDefault(ReplayGainTags())
    }

    private fun readFlac(input: InputStream): ReplayGainTags {
        val magic = ByteArray(4)
        if (readFullyAllowEof(input, magic) < 4 || !startsWithAscii(magic, "fLaC")) {
            return ReplayGainTags()
        }
        var totalRead = 4L
        val header = ByteArray(4)
        while (totalRead < MAX_HEADER_BYTES) {
            if (readFullyAllowEof(input, header) < 4) break
            totalRead += 4
            val isLast = (header[0].toInt() and 0x80) != 0
            val blockType = header[0].toInt() and 0x7F
            val length = ((header[1].toInt() and 0xFF) shl 16) or
                ((header[2].toInt() and 0xFF) shl 8) or
                (header[3].toInt() and 0xFF)
            if (length < 0 || totalRead + length > MAX_HEADER_BYTES) break
            if (blockType == 4 && length in 8..MAX_BLOCK_BYTES) {
                val block = ByteArray(length)
                if (readFullyAllowEof(input, block) == length) {
                    return parseVorbisCommentBlock(block, startOffset = 0, source = "FLAC Vorbis")
                }
                break
            } else {
                skipFully(input, length.toLong())
                totalRead += length
            }
            if (isLast) break
        }
        return ReplayGainTags()
    }

    private fun readId3v2(input: InputStream): ReplayGainTags {
        val header = ByteArray(10)
        if (readFullyAllowEof(input, header) < 10 || !startsWithAscii(header, "ID3")) {
            return ReplayGainTags()
        }
        val majorVersion = header[3].toInt() and 0xFF
        val flags = header[5].toInt() and 0xFF
        val tagSize = decodeSynchsafe(header, 6)
        if (tagSize <= 0 || tagSize > MAX_HEADER_BYTES) return ReplayGainTags()

        val tagBytes = ByteArray(tagSize)
        val actual = readFullyAllowEof(input, tagBytes)
        if (actual <= 10) return ReplayGainTags()

        var pos = 0
        // Skip extended header if present
        if ((flags and 0x40) != 0 && actual >= 4) {
            val extSize = if (majorVersion >= 4) {
                decodeSynchsafe(tagBytes, 0)
            } else {
                readIntBE(tagBytes, 0) + 4
            }
            pos = extSize.coerceIn(0, actual)
        }

        val acc = TagAccumulator("ID3v2.$majorVersion")
        while (pos + 10 <= actual) {
            if (tagBytes[pos].toInt() == 0) break // padding
            val frameId = String(tagBytes, pos, 4, Charsets.ISO_8859_1)
            val frameSize = if (majorVersion >= 4) {
                decodeSynchsafe(tagBytes, pos + 4)
            } else {
                readIntBE(tagBytes, pos + 4)
            }
            pos += 10
            if (frameSize <= 0 || frameSize > MAX_BLOCK_BYTES || pos + frameSize > actual) break

            if (frameId == "TXXX") {
                parseId3Txxx(tagBytes, pos, frameSize, acc)
            }
            pos += frameSize
        }
        return acc.build()
    }

    private fun parseId3Txxx(data: ByteArray, offset: Int, size: Int, acc: TagAccumulator) {
        if (size < 2) return
        val encoding = data[offset].toInt() and 0xFF
        val charset: Charset
        val isTwoByteNull: Boolean
        when (encoding) {
            0 -> { charset = Charsets.ISO_8859_1; isTwoByteNull = false }
            1 -> { charset = Charsets.UTF_16; isTwoByteNull = true }
            2 -> { charset = Charsets.UTF_16BE; isTwoByteNull = true }
            3 -> { charset = Charsets.UTF_8; isTwoByteNull = false }
            else -> return
        }
        val start = offset + 1
        val end = offset + size
        var sep = -1
        if (isTwoByteNull) {
            var i = start
            while (i + 1 < end) {
                if (data[i].toInt() == 0 && data[i + 1].toInt() == 0) {
                    sep = i
                    break
                }
                i += 2
            }
        } else {
            for (i in start until end) {
                if (data[i].toInt() == 0) {
                    sep = i
                    break
                }
            }
        }
        if (sep <= start) return
        val key = String(data, start, sep - start, charset).trim().trim('\u0000')
        val valueStart = sep + if (isTwoByteNull) 2 else 1
        if (valueStart >= end) return
        val value = String(data, valueStart, end - valueStart, charset).trim().trim('\u0000')
        acc.put(key, value)
    }

    private fun readMp4(input: InputStream): ReplayGainTags {
        val acc = TagAccumulator("MP4/M4A")
        val bytes = readUpTo(input, MAX_HEADER_BYTES)
        if (bytes.size < 16) return ReplayGainTags()
        scanMp4Atoms(bytes, 0, bytes.size, depth = 0, acc = acc)
        return acc.build()
    }

    private fun scanMp4Atoms(
        data: ByteArray,
        start: Int,
        end: Int,
        depth: Int,
        acc: TagAccumulator
    ) {
        if (depth > 8) return
        var pos = start
        while (pos + 8 <= end) {
            val size32 = readIntBE(data, pos).toLong() and 0xFFFFFFFFL
            val type = String(data, pos + 4, 4, Charsets.ISO_8859_1)
            var headerSize = 8
            val atomSize: Long = when (size32) {
                0L -> (end - pos).toLong()
                1L -> {
                    if (pos + 16 > end) return
                    headerSize = 16
                    readLongBE(data, pos + 8)
                }
                else -> size32
            }
            if (atomSize < headerSize || pos + atomSize > end) return
            val bodyStart = pos + headerSize
            val bodyEnd = (pos + atomSize).toInt()

            when (type) {
                "moov", "udta", "ilst" -> scanMp4Atoms(data, bodyStart, bodyEnd, depth + 1, acc)
                "meta" -> {
                    // `meta` has a 4-byte version/flags header before child atoms
                    if (bodyStart + 4 <= bodyEnd) {
                        scanMp4Atoms(data, bodyStart + 4, bodyEnd, depth + 1, acc)
                    }
                }
                "----" -> parseMp4Freeform(data, bodyStart, bodyEnd, acc)
            }
            pos = bodyEnd
        }
    }

    private fun parseMp4Freeform(data: ByteArray, start: Int, end: Int, acc: TagAccumulator) {
        var name: String? = null
        var value: String? = null
        var pos = start
        while (pos + 8 <= end) {
            val size = readIntBE(data, pos)
            if (size < 8 || pos + size > end) break
            val type = String(data, pos + 4, 4, Charsets.ISO_8859_1)
            when (type) {
                "name" -> {
                    // 4 bytes version/flags + UTF-8 string
                    if (size > 12) {
                        name = String(data, pos + 12, size - 12, Charsets.UTF_8).trim()
                    }
                }
                "data" -> {
                    // 4 bytes type + 4 bytes locale + UTF-8 payload
                    if (size > 16) {
                        value = String(data, pos + 16, size - 16, Charsets.UTF_8).trim()
                    }
                }
            }
            pos += size
        }
        if (!name.isNullOrBlank() && !value.isNullOrBlank()) {
            acc.put(name, value)
        }
    }

    private fun readOggVorbisComments(input: InputStream): ReplayGainTags {
        // Bounded header scan for Ogg Vorbis (\x03vorbis) or Opus (OpusTags)
        val buf = readUpTo(input, 256 * 1024)
        if (buf.size < 32) return ReplayGainTags()

        val opusSig = "OpusTags".toByteArray(Charsets.ISO_8859_1)
        val opusIdx = indexOf(buf, opusSig)
        if (opusIdx >= 0) {
            return parseVorbisCommentBlock(buf, opusIdx + opusSig.size, source = "OpusTags")
        }

        val vorbisSig = byteArrayOf(0x03, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte())
        val vorbisIdx = indexOf(buf, vorbisSig)
        if (vorbisIdx >= 0) {
            return parseVorbisCommentBlock(buf, vorbisIdx + vorbisSig.size, source = "Ogg Vorbis")
        }
        return ReplayGainTags()
    }

    private fun parseVorbisCommentBlock(data: ByteArray, startOffset: Int, source: String): ReplayGainTags {
        return runCatching {
            val buf = ByteBuffer.wrap(data, startOffset, data.size - startOffset).order(ByteOrder.LITTLE_ENDIAN)
            if (buf.remaining() < 8) return ReplayGainTags()
            val vendorLen = buf.int
            if (vendorLen < 0 || vendorLen > buf.remaining()) return ReplayGainTags()
            buf.position(buf.position() + vendorLen)
            if (buf.remaining() < 4) return ReplayGainTags()
            val commentCount = buf.int.coerceIn(0, 512)
            val acc = TagAccumulator(source)
            for (i in 0 until commentCount) {
                if (buf.remaining() < 4) break
                val len = buf.int
                if (len <= 0 || len > buf.remaining() || len > 16_384) break
                val str = ByteArray(len)
                buf.get(str)
                val entry = String(str, Charsets.UTF_8)
                val eq = entry.indexOf('=')
                if (eq > 0 && eq < entry.lastIndex) {
                    acc.put(entry.substring(0, eq).trim(), entry.substring(eq + 1).trim())
                }
            }
            acc.build()
        }.getOrDefault(ReplayGainTags())
    }

    private class TagAccumulator(private val source: String) {
        private var trackGainDb: Double? = null
        private var albumGainDb: Double? = null
        private var trackPeak: Double? = null
        private var albumPeak: Double? = null
        private var r128TrackGainDb: Double? = null
        private var r128AlbumGainDb: Double? = null

        fun put(rawKey: String, rawValue: String) {
            val key = rawKey.uppercase(Locale.US)
            when (key) {
                "REPLAYGAIN_TRACK_GAIN" -> parseDb(rawValue)?.let { trackGainDb = it }
                "REPLAYGAIN_ALBUM_GAIN" -> parseDb(rawValue)?.let { albumGainDb = it }
                "REPLAYGAIN_TRACK_PEAK" -> rawValue.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }?.let { trackPeak = it }
                "REPLAYGAIN_ALBUM_PEAK" -> rawValue.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }?.let { albumPeak = it }
                "R128_TRACK_GAIN" -> rawValue.trim().toIntOrNull()?.let { r128TrackGainDb = it / 256.0 }
                "R128_ALBUM_GAIN" -> rawValue.trim().toIntOrNull()?.let { r128AlbumGainDb = it / 256.0 }
            }
        }

        private fun parseDb(raw: String): Double? {
            val m = GAIN_REGEX.find(raw) ?: return null
            return m.groupValues[1].toDoubleOrNull()?.takeIf { it.isFinite() && it in -30.0..30.0 }
        }

        fun build(): ReplayGainTags = ReplayGainTags(
            trackGainDb = trackGainDb,
            albumGainDb = albumGainDb,
            trackPeak = trackPeak,
            albumPeak = albumPeak,
            r128TrackGainDb = r128TrackGainDb,
            r128AlbumGainDb = r128AlbumGainDb,
            source = if (
                trackGainDb != null || albumGainDb != null ||
                r128TrackGainDb != null || r128AlbumGainDb != null
            ) {
                source
            } else {
                null
            }
        )
    }

    private fun readFullyAllowEof(input: InputStream, dest: ByteArray): Int {
        var offset = 0
        while (offset < dest.size) {
            val r = input.read(dest, offset, dest.size - offset)
            if (r <= 0) break
            offset += r
        }
        return offset
    }

    private fun skipFully(input: InputStream, bytes: Long) {
        var remaining = bytes
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped <= 0L) {
                if (input.read() < 0) throw EOFException()
                remaining -= 1L
            } else {
                remaining -= skipped
            }
        }
    }

    private fun readUpTo(input: InputStream, maxBytes: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream(minOf(64 * 1024, maxBytes))
        val chunk = ByteArray(16 * 1024)
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(chunk.size, maxBytes - total)
            val r = input.read(chunk, 0, toRead)
            if (r <= 0) break
            out.write(chunk, 0, r)
            total += r
        }
        return out.toByteArray()
    }

    private fun startsWithAscii(bytes: ByteArray, ascii: String, offset: Int = 0): Boolean {
        if (offset + ascii.length > bytes.size) return false
        for (i in ascii.indices) {
            if (bytes[offset + i].toInt() != ascii[i].code) return false
        }
        return true
    }

    private fun decodeSynchsafe(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0x7F) shl 21) or
            ((data[offset + 1].toInt() and 0x7F) shl 14) or
            ((data[offset + 2].toInt() and 0x7F) shl 7) or
            (data[offset + 3].toInt() and 0x7F)
    }

    private fun readIntBE(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
    }

    private fun readLongBE(data: ByteArray, offset: Int): Long {
        var v = 0L
        for (i in 0 until 8) {
            v = (v shl 8) or (data[offset + i].toLong() and 0xFFL)
        }
        return v
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        outer@ for (i in 0..(haystack.size - needle.size)) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}
