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
    val isLossless: Boolean = false
)
