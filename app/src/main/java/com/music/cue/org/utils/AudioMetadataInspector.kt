package com.music.cue.org.utils

import android.content.Context
import android.media.AudioFormat
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.core.net.toUri
import com.music.cue.org.data.AudioQualityInfo
import com.music.cue.org.data.AudioQualityTier
import com.music.cue.org.data.Song

/**
 * Inspects local audio tracks using content:// URIs with MediaExtractor and
 * MediaMetadataRetriever off the main thread.
 */
object AudioMetadataInspector {

    private val LOSSLESS_EXTENSIONS = setOf("flac", "wav", "alac", "ape")
    private val LOSSLESS_MIMES = setOf(
        "audio/flac",
        "audio/alac",
        "audio/x-alac",
        "audio/raw",
        "audio/x-wav",
        "audio/wav",
        "audio/ape",
        "audio/x-ape"
    )
    private const val ALAC_MIME_TYPE = "audio/alac"
    private const val HI_RES_SAMPLE_RATE = 48_000
    private const val HI_RES_BIT_DEPTH = 24
    private const val HIGH_QUALITY_BITRATE = 256_000

    fun inspect(context: Context, song: Song): AudioQualityInfo {
        val uri = song.contentUri.toUri()
        var mimeType: String? = null
        var sampleRateHz: Int? = null
        var bitDepth: Int? = null
        var bitrateBps: Int? = null
        var channelCount: Int? = null

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.safeString(MediaFormat.KEY_MIME)
                if (mime != null && mime.startsWith("audio/", ignoreCase = true)) {
                    mimeType = mime.lowercase()
                    sampleRateHz = format.safeInt(MediaFormat.KEY_SAMPLE_RATE)?.takeIf { it > 0 }
                    bitrateBps = format.safeInt(MediaFormat.KEY_BIT_RATE)?.takeIf { it > 0 }
                    channelCount = format.safeInt(MediaFormat.KEY_CHANNEL_COUNT)?.takeIf { it > 0 }
                    bitDepth = extractBitDepth(format)
                    break
                }
            }
        } catch (_: Exception) {
            // Fall through to MediaMetadataRetriever fallback
        } finally {
            runCatching { extractor.release() }
        }

        var genre: String? = null
        var composer: String? = null
        var lyricist: String? = null

        run {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                if (bitrateBps == null) {
                    bitrateBps = runCatching {
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
                    }.getOrNull()?.takeIf { it > 0 }
                }
                if (sampleRateHz == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    sampleRateHz = runCatching {
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
                    }.getOrNull()?.takeIf { it > 0 }
                }
                if (bitDepth == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    bitDepth = runCatching {
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()
                    }.getOrNull()?.takeIf { it > 0 }
                }
                genre = runCatching {
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.trim()
                }.getOrNull()?.takeIf { it.isNotBlank() }
                composer = runCatching {
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER)?.trim()
                }.getOrNull()?.takeIf { it.isNotBlank() }
                lyricist = runCatching {
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_WRITER)?.trim()
                }.getOrNull()?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                // Keep whatever values were retrieved
            } finally {
                runCatching { retriever.release() }
            }
        }

        val ext = song.fileExtension.lowercase()
        val isAlac = mimeType.equals(ALAC_MIME_TYPE, ignoreCase = true) ||
            mimeType.equals("audio/x-alac", ignoreCase = true)
        val isLossless = isAlac ||
            (mimeType != null && mimeType in LOSSLESS_MIMES) ||
            (ext in LOSSLESS_EXTENSIONS && ext != "m4a") ||
            (song.isLossless && ext != "m4a")

        val tier: AudioQualityTier
        val badgeLabel: String
        if (isLossless) {
            val isHiRes = (sampleRateHz != null && sampleRateHz > HI_RES_SAMPLE_RATE) ||
                (bitDepth != null && bitDepth >= HI_RES_BIT_DEPTH)
            if (isHiRes) {
                tier = AudioQualityTier.HI_RES_LOSSLESS
                badgeLabel = "Hi-Res Lossless"
            } else {
                tier = AudioQualityTier.LOSSLESS
                badgeLabel = "Lossless"
            }
        } else if (bitrateBps != null && bitrateBps >= HIGH_QUALITY_BITRATE) {
            tier = AudioQualityTier.HIGH_QUALITY
            badgeLabel = "High Quality"
        } else if (bitrateBps != null && bitrateBps > 0) {
            tier = AudioQualityTier.STANDARD
            val kbps = (bitrateBps + 500) / 1000
            badgeLabel = "$kbps kbps"
        } else {
            tier = AudioQualityTier.STANDARD
            badgeLabel = "Standard"
        }

        val rgTags = ReplayGainTagReader.read(context, uri, ext)
        val shortPath = song.folderPath
            .removePrefix("/storage/emulated/0/")
            .removePrefix("/sdcard/")
            .trim('/')
            .takeIf { it.isNotBlank() }
        val fileName = song.filePath.substringAfterLast('/').takeIf { it.isNotBlank() }

        return AudioQualityInfo(
            tier = tier,
            badgeLabel = badgeLabel,
            mimeType = mimeType,
            codecLabel = resolveCodecLabel(mimeType, ext, isAlac),
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            bitrateBps = bitrateBps,
            fileExtension = ext.uppercase(),
            sizeBytes = song.sizeBytes,
            isLossless = isLossless,
            channelCount = channelCount,
            filePathSummary = shortPath,
            replayGainTrackDb = rgTags.trackGainDb,
            replayGainAlbumDb = rgTags.albumGainDb,
            replayGainTrackPeak = rgTags.trackPeak,
            r128TrackGainDb = rgTags.r128TrackGainDb,
            replayGainSource = rgTags.source,
            genre = genre,
            composer = composer,
            lyricist = lyricist,
            fileName = fileName
        )
    }

    private fun extractBitDepth(format: MediaFormat): Int? {
        format.safeInt("bits-per-sample")?.takeIf { it > 0 }?.let { return it }
        val pcmEncoding = format.safeInt(MediaFormat.KEY_PCM_ENCODING) ?: return null
        return when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_8BIT -> 8
            AudioFormat.ENCODING_PCM_16BIT -> 16
            AudioFormat.ENCODING_PCM_FLOAT -> 32
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    when (pcmEncoding) {
                        AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                        AudioFormat.ENCODING_PCM_32BIT -> 32
                        else -> null
                    }
                } else {
                    null
                }
            }
        }
    }

    private fun resolveCodecLabel(mimeType: String?, ext: String, isAlac: Boolean): String {
        if (isAlac) return "ALAC"
        val mime = mimeType?.lowercase().orEmpty()
        return when {
            mime.contains("flac") -> "FLAC"
            mime.contains("mp4a") || mime.contains("aac") -> "AAC"
            mime.contains("mpeg") || mime.contains("mp3") -> "MP3"
            mime.contains("opus") -> "Opus"
            mime.contains("vorbis") -> "Vorbis"
            mime.contains("wav") || mime.contains("raw") -> "PCM / WAV"
            mime.contains("ape") -> "APE"
            ext.isNotBlank() -> ext.uppercase()
            else -> "Audio"
        }
    }

    private fun MediaFormat.safeString(key: String): String? {
        return runCatching {
            if (containsKey(key)) getString(key) else null
        }.getOrNull()
    }

    private fun MediaFormat.safeInt(key: String): Int? {
        return runCatching {
            if (containsKey(key)) getInteger(key) else null
        }.getOrNull()
    }
}
