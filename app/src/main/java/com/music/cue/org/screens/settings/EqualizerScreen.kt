package com.music.cue.org.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.cue.org.utils.AppSettings
import com.music.cue.org.utils.EqBandLabels
import com.music.cue.org.utils.OutputPrecision
import java.util.Locale

@Composable
fun EqualizerScreen(
    settings: AppSettings,
    bitPerfectActive: Boolean,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit
) {
    val haptics = com.music.cue.org.utils.rememberHapticsManager()
    val isFloat = settings.outputPrecision == OutputPrecision.FLOAT_32
    val isBypassed = bitPerfectActive || isFloat

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        item {
            SettingsHeader(title = "Equalizer", onBack = onBack)
        }

        if (isBypassed) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFFF9F0A).copy(alpha = 0.16f))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (bitPerfectActive) {
                            "EQ, loudness normalization & L/R balance bypassed in bit-perfect mode"
                        } else {
                            "EQ, loudness normalization & L/R balance bypassed in 32-bit float mode"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFFF9F0A)
                    )
                }
            }
        }

        item {
            SettingsSectionLabel("Tone & Master")
            SettingsGroupCard {
                SettingsToggleRow(
                    title = "Enable Equalizer",
                    subtitle = "7-band DynamicsProcessing (API 28+) with Equalizer fallback",
                    checked = settings.eqEnabled,
                    enabled = !isBypassed,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(eqEnabled = enabled) }
                    }
                )
                SettingsInsetDivider()
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Preamp", fontSize = 15.sp, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            text = String.format(Locale.US, "%+.1f dB", settings.eqPreampDb),
                            fontSize = 13.sp,
                            color = settingsSubtitleColor()
                        )
                    }
                    Slider(
                        value = settings.eqPreampDb,
                        onValueChange = { v ->
                            onUpdateSettings { it.copy(eqPreampDb = v.coerceIn(-6f, 6f)) }
                        },
                        valueRange = -6f..6f,
                        enabled = !isBypassed && settings.eqEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.onBackground,
                            activeTrackColor = IosGreen
                        )
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 12.dp, top = 16.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SEVEN BANDS",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    color = settingsSubtitleColor()
                )
                TextButton(
                        onClick = {
                            haptics.confirm()
                            onUpdateSettings {
                                it.copy(
                                    eqPreampDb = 0f,
                                    eqBandsDb = List(7) { 0f },
                                    channelBalance = 0f
                                )
                            }
                        }
                ) {
                    Text("Reset", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
            SettingsGroupCard {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    EqBandLabels.forEachIndexed { idx, label ->
                        val gain = settings.eqBandsDb.getOrElse(idx) { 0f }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$label Hz",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(0.22f)
                            )
                            Slider(
                                value = gain,
                                onValueChange = { v ->
                                    val snapped = kotlin.math.round(v * 2f) / 2f
                                    if (snapped != gain) {
                                        haptics.segmentFrequentTick()
                                    }
                                    onUpdateSettings { current ->
                                        val updated = current.eqBandsDb.toMutableList()
                                        while (updated.size < 7) updated.add(0f)
                                        updated[idx] = v.coerceIn(-12f, 12f)
                                        current.copy(eqBandsDb = updated)
                                    }
                                },
                                valueRange = -12f..12f,
                                enabled = !isBypassed && settings.eqEnabled,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.onBackground,
                                    activeTrackColor = IosGreen
                                ),
                                modifier = Modifier.weight(0.60f)
                            )
                            Text(
                                text = String.format(Locale.US, "%+.0f", gain),
                                fontSize = 12.sp,
                                color = settingsSubtitleColor(),
                                modifier = Modifier.weight(0.18f)
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionLabel("Balance")
            SettingsGroupCard {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Left / Right Balance",
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val balLabel = when {
                            isBypassed -> "Bypassed"
                            settings.channelBalance < -0.05f -> "L ${(kotlin.math.abs(settings.channelBalance) * 100).toInt()}%"
                            settings.channelBalance > 0.05f -> "R ${(settings.channelBalance * 100).toInt()}%"
                            else -> "Center"
                        }
                        Text(
                            text = balLabel,
                            fontSize = 13.sp,
                            color = if (isBypassed) Color(0xFFFF9F0A) else settingsSubtitleColor()
                        )
                    }
                    Slider(
                        value = settings.channelBalance,
                        onValueChange = { v ->
                            val wasCenter = kotlin.math.abs(settings.channelBalance) < 0.03f
                            val isNowCenter = kotlin.math.abs(v) < 0.03f
                            if (!wasCenter && isNowCenter) haptics.segmentTick()
                            onUpdateSettings { it.copy(channelBalance = v.coerceIn(-1f, 1f)) }
                        },
                        valueRange = -1f..1f,
                        enabled = !isBypassed,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.onBackground,
                            activeTrackColor = IosGreen
                        )
                    )
                    Text(
                        text = if (isBypassed) {
                            "Bypassed (${if (bitPerfectActive) "bit-perfect USB DAC" else "32-bit float output"}). Switch to 16-bit PCM standard mixer to adjust L/R balance."
                        } else {
                            "Applied via custom 16-bit PCM stereo processor. Bypassed in 32-bit float, non-stereo, or bit-perfect mode."
                        },
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = settingsSubtitleColor()
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
