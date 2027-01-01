package com.music.cue.org.data

import androidx.compose.runtime.Immutable

enum class AudioQualityTier {
    HI_RES_LOSSLESS,
    LOSSLESS,
    HIGH_QUALITY,
    STANDARD
}

@Immutable
data class AudioQualityInfo(
    val tier: AudioQualityTier,
    val badgeLabel: String,
    val mimeType: String? = null,
    val codecLabel: String = "Unknown",
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val bitrateBps: Int? = null,
    val fileExtension: String = "",
    val sizeBytes: Long = 0L,
    val isLossless: Boolean = false,
    val channelCount: Int? = null,
    val filePathSummary: String? = null,
    val replayGainTrackDb: Double? = null,
    val replayGainAlbumDb: Double? = null,
    val replayGainTrackPeak: Double? = null,
    val r128TrackGainDb: Double? = null,
    val replayGainSource: String? = null,
    val genre: String? = null,
    val composer: String? = null,
    val lyricist: String? = null,
    val comment: String? = null,
    val fileName: String? = null
) {
    /** Effective ReplayGain track gain aligned to -18 LUFS (or null if none). */
    fun effectiveReplayGainDb(): Double? {
        if (replayGainTrackDb != null) return replayGainTrackDb
        val r128 = r128TrackGainDb ?: return null
        val isOpus = mimeType?.contains("opus", ignoreCase = true) == true ||
            fileExtension.equals("OPUS", ignoreCase = true)
        return if (isOpus) r128 else r128 + 5.0
    }
}
