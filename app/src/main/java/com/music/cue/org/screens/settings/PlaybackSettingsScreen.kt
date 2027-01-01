package com.music.cue.org.screens.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.cue.org.utils.AppSettings
import com.music.cue.org.utils.BitPerfectStatus
import com.music.cue.org.utils.OutputPrecision
import com.music.cue.org.utils.OutputRouteStatus
import kotlin.math.roundToInt

@Composable
fun PlaybackSettingsScreen(
    settings: AppSettings,
    bitPerfectStatus: BitPerfectStatus,
    outputRouteStatus: OutputRouteStatus,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onOpenBitPerfect: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onBack: () -> Unit
) {
    val spatialSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2 && outputRouteStatus.spatializerSupported

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        item {
            SettingsHeader(title = "Playback", onBack = onBack)
        }

        // Output Precision & USB DAC
        item {
            SettingsSectionLabel("Audio Output")
            SettingsGroupCard {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = "Output precision",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = outputRouteStatus.subtitle(),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = settingsSubtitleColor()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SettingsSegmentedPill(
                        options = OutputPrecision.entries,
                        selected = settings.outputPrecision,
                        labelOf = { it.label },
                        onSelect = { precision ->
                            onUpdateSettings { it.copy(outputPrecision = precision) }
                        }
                    )
                }
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Prefer USB DAC",
                    subtitle = if (outputRouteStatus.isUsbDevice) {
                        "Active route: ${outputRouteStatus.activeDeviceName}"
                    } else {
                        "No USB DAC detected · Route: ${outputRouteStatus.activeDeviceName}"
                    },
                    checked = settings.preferUsbDac,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(preferUsbDac = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsNavRow(
                    title = "Bit-perfect output",
                    subtitle = bitPerfectStatus.title,
                    trailingText = if (bitPerfectStatus.active) "Active" else if (settings.bitPerfectEnabled) "Waiting" else "Off",
                    onClick = onOpenBitPerfect
                )
            }
        }

        // Loudness, Crossfade, Buffering
        item {
            SettingsSectionLabel("Dynamics & Transitions")
            SettingsGroupCard {
                SettingsToggleRow(
                    title = "Loudness normalization",
                    subtitle = if (bitPerfectStatus.active) {
                        "Bypassed in bit-perfect mode"
                    } else {
                        "Conservative level boost via LoudnessEnhancer"
                    },
                    checked = settings.loudnessNormalization,
                    enabled = !bitPerfectStatus.active,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(loudnessNormalization = enabled) }
                    }
                )
                if (settings.loudnessNormalization) {
                    SettingsInsetDivider()
                    SettingsToggleRow(
                        title = "Disable on Phone Speaker",
                        subtitle = "Auto-bypass when playing through built-in speaker",
                        checked = settings.disableNormalizationOnSpeaker,
                        enabled = !bitPerfectStatus.active,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(disableNormalizationOnSpeaker = enabled) }
                        }
                    )
                }
                SettingsInsetDivider()
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Crossfade",
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = when {
                                bitPerfectStatus.active -> "Bypassed"
                                settings.crossfadeSeconds == 0 -> "Off"
                                else -> "${settings.crossfadeSeconds}s"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = settingsSubtitleColor()
                        )
                    }
                    Slider(
                        value = settings.crossfadeSeconds.toFloat(),
                        onValueChange = { v ->
                            onUpdateSettings { it.copy(crossfadeSeconds = v.roundToInt().coerceIn(0, 12)) }
                        },
                        valueRange = 0f..12f,
                        steps = 11,
                        enabled = !bitPerfectStatus.active,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.onBackground,
                            activeTrackColor = IosGreen
                        )
                    )
                }
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Skip silence",
                    subtitle = "Automatically shorten silent gaps between passages",
                    checked = settings.skipSilence,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(skipSilence = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Smart track buffering",
                    subtitle = "Extended buffer durations for smoother lossless playback",
                    checked = settings.smartTrackBuffering,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(smartTrackBuffering = enabled) }
                    }
                )
            }
        }

        // Interaction, Bluetooth, Spatial, Equalizer
        item {
            SettingsSectionLabel("Controls & Devices")
            SettingsGroupCard {
                SettingsToggleRow(
                    title = "Haptic feedback",
                    subtitle = "Subtle taps on controls, scrubber, and track changes",
                    checked = settings.hapticFeedback,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(hapticFeedback = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Fade out before pausing",
                    subtitle = "Smooth ~${String.format(java.util.Locale.US, "%.1f", settings.fadeOutDurationMs / 1000f)}s ramp-down on manual pause",
                    checked = settings.fadeOutBeforePause,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(fadeOutBeforePause = enabled) }
                    }
                )
                if (settings.fadeOutBeforePause) {
                    val haptics = com.music.cue.org.utils.rememberHapticsManager()
                    SettingsInsetDivider()
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Fade duration",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = String.format(java.util.Locale.US, "%.1fs", settings.fadeOutDurationMs / 1000f),
                                fontSize = 13.sp,
                                color = settingsSubtitleColor()
                            )
                        }
                        Slider(
                            value = settings.fadeOutDurationMs.toFloat(),
                            onValueChange = { v ->
                                val snapped = ((v / 100f).roundToInt() * 100).coerceIn(500, 3000)
                                if (snapped != settings.fadeOutDurationMs) {
                                    haptics.segmentFrequentTick()
                                    onUpdateSettings { it.copy(fadeOutDurationMs = snapped) }
                                }
                            },
                            valueRange = 500f..3000f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.onBackground,
                                activeTrackColor = IosGreen
                            )
                        )
                    }
                }
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Auto-play on Bluetooth connect",
                    subtitle = "Resumes only if playback wasn't explicitly paused",
                    checked = settings.autoPlayOnBluetoothConnect,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(autoPlayOnBluetoothConnect = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Spatial audio",
                    subtitle = when {
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.S_V2 -> "Requires Android 12L (API 32+)"
                        !spatialSupported -> "Spatializer not supported on this device"
                        else -> "Uses system Spatializer when headphones support it"
                    },
                    checked = settings.spatialAudio && spatialSupported,
                    enabled = spatialSupported,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(spatialAudio = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsNavRow(
                    title = "Equalizer",
                    subtitle = "Tone, seven bands and balance",
                    trailingText = if (bitPerfectStatus.active) {
                        "Bypassed"
                    } else if (settings.eqEnabled) {
                        "On"
                    } else {
                        "Off"
                    },
                    onClick = onOpenEqualizer
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun BitPerfectSettingsScreen(
    settings: AppSettings,
    status: BitPerfectStatus,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        item {
            SettingsHeader(title = "Bit-perfect output", onBack = onBack)
        }
        item {
            SettingsSectionLabel("Status")
            SettingsGroupCard {
                SettingsInfoRow(
                    title = status.title,
                    value = if (status.active) "Active" else "Standby",
                    subtitle = status.detail
                )
                SettingsInsetDivider()
                SettingsInfoRow(
                    title = "Driver",
                    value = "USB DAC (direct driver)",
                    subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        "Requests MIXER_BEHAVIOR_BIT_PERFECT via Android 14+ AudioMixerAttributes."
                    } else {
                        "Direct bit-perfect mixer requests require Android 14 (API 34+). Current device uses standard Android mixer."
                    }
                )
            }
        }
        item {
            SettingsSectionLabel("Options")
            SettingsGroupCard {
                SettingsToggleRow(
                    title = "Bit-perfect output",
                    subtitle = "Bypass resampling and effects on supported USB DACs",
                    checked = settings.bitPerfectEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(bitPerfectEnabled = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Allow DACs without volume control",
                    subtitle = "Enable eligibility for fixed-output USB DACs",
                    checked = settings.allowDacWithoutVolumeControl,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(allowDacWithoutVolumeControl = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Convert for lower-spec DACs",
                    subtitle = "Allow fallback when track sample rate exceeds DAC capability (standard mixer handles resampling)",
                    checked = settings.convertForLowerSpecDac,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(convertForLowerSpecDac = enabled) }
                    }
                )
            }
        }
    }
}
