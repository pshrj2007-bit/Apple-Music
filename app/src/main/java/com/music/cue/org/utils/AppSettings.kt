package com.music.cue.org.utils

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

enum class OutputPrecision(val key: String, val label: String) {
    PCM_16("pcm_16", "16-bit PCM"),
    FLOAT_32("float_32", "32-bit float");

    companion object {
        fun fromKey(key: String?): OutputPrecision =
            entries.firstOrNull { it.key == key } ?: PCM_16
    }
}

enum class AppFontStyle(val key: String, val label: String, val description: String) {
    SYSTEM_DEFAULT("system_default", "System Default", "Clean native Android typography"),
    HEAVY_DISPLAY("heavy_display", "Heavy Display", "Bold titles with tighter tracking"),
    ROUNDED("rounded", "Rounded", "Softer sans-serif proportions");

    companion object {
        fun fromKey(key: String?): AppFontStyle =
            entries.firstOrNull { it.key == key } ?: SYSTEM_DEFAULT
    }
}

enum class PlayerTheme(val key: String, val label: String) {
    DEFAULT("default", "Default"),
    GLASSY("glassy", "Glassy"),
    LEGACY("legacy", "Legacy"),
    SIMPLE("simple", "Simple");

    companion object {
        fun fromKey(key: String?): PlayerTheme =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

enum class HomeSectionId(val key: String, val label: String) {
    SPEED_DIAL("speed_dial", "Listen Again"),
    TOP_PICKS("top_picks", "Top Picks for You"),
    RECENT("recent", "Recently Played");

    companion object {
        fun fromKey(key: String?): HomeSectionId? =
            entries.firstOrNull { it.key == key }
    }
}

val EqBandLabels: List<String> = listOf("60", "150", "400", "1k", "2.4k", "6k", "15k")
val EqBandCenterFreqHz: List<Float> = listOf(60f, 150f, 400f, 1000f, 2400f, 6000f, 15000f)

@Immutable
data class AppSettings(
    // Playback
    val outputPrecision: OutputPrecision = OutputPrecision.PCM_16,
    val preferUsbDac: Boolean = false,
    val bitPerfectEnabled: Boolean = false,
    val allowDacWithoutVolumeControl: Boolean = false,
    val convertForLowerSpecDac: Boolean = true,
    val loudnessNormalization: Boolean = false,
    val disableNormalizationOnSpeaker: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val skipSilence: Boolean = false,
    val smartTrackBuffering: Boolean = true,
    val hapticFeedback: Boolean = true,
    val fadeOutBeforePause: Boolean = false,
    val fadeOutDurationMs: Int = 1200,
    val autoPlayOnBluetoothConnect: Boolean = false,
    val spatialAudio: Boolean = false,
    val eqEnabled: Boolean = false,
    val eqPreampDb: Float = 0f,
    val eqBandsDb: List<Float> = List(7) { 0f },
    val channelBalance: Float = 0f,
    val playbackSpeed: Float = 1.0f,
    // Appearance
    val fontStyle: AppFontStyle = AppFontStyle.SYSTEM_DEFAULT,
    val reduceAnimation: Boolean = false,
    val reduceDynamicBlur: Boolean = false,
    val disableBlendEffects: Boolean = false,
    val liquidGlassEnabled: Boolean = true,
    val betterGlassPerformance: Boolean = false,
    val progressiveBlur: Boolean = true,
    val fullScreenCoverArt: Boolean = false,
    val fullScreenAlbumCover: Boolean = false,
    val coverArt4x3: Boolean = false,
    val showTotalDuration: Boolean = false,
    val playerTheme: PlayerTheme = PlayerTheme.DEFAULT,
    val hideLyricsPreview: Boolean = false,
    val blurUnfocusedLyrics: Boolean = true,
    // Home customization (Phase A)
    val homeSectionOrder: List<HomeSectionId> = HomeSectionId.entries,
    val hiddenHomeSections: Set<HomeSectionId> = emptySet()
)

@Immutable
data class BitPerfectStatus(
    val active: Boolean = false,
    val title: String = "Waiting for a lossless track on a supported output",
    val detail: String = "Standard Android mixer is active.",
    val deviceName: String? = null,
    val formatLabel: String? = null
)

@Immutable
data class OutputRouteStatus(
    val model: String = android.os.Build.MODEL.orEmpty(),
    val sampleRateHz: Int = 48000,
    val encodingLabel: String = "PCM 16-bit",
    val activeDeviceName: String = "Phone speaker",
    val isUsbDevice: Boolean = false,
    val isSpeaker: Boolean = true,
    val floatFallbackNote: String? = null,
    val spatializerSupported: Boolean = false
) {
    fun subtitle(): String {
        val khz = if (sampleRateHz % 1000 == 0) {
            "${sampleRateHz / 1000} kHz"
        } else {
            String.format(java.util.Locale.US, "%.1f kHz", sampleRateHz / 1000.0)
        }
        val base = "AudioTrack · $model · $khz · $encodingLabel"
        return if (floatFallbackNote != null) "$base ($floatFallbackNote)" else base
    }
}

val LocalAppSettings = staticCompositionLocalOf { AppSettings() }
