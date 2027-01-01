package com.music.cue.org.screens.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.cue.org.screens.home.ThemeMode
import com.music.cue.org.utils.AppFontStyle
import com.music.cue.org.utils.AppSettings
import com.music.cue.org.utils.HomeSectionId
import com.music.cue.org.utils.PlayerTheme
import com.music.cue.org.utils.rememberHapticsManager

@Composable
fun AppearanceSettingsScreen(
    settings: AppSettings,
    themeMode: ThemeMode,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onOpenFontPicker: () -> Unit,
    onBack: () -> Unit
) {
    val supportsLiquidGlass = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        item {
            SettingsHeader(title = "Appearance", onBack = onBack)
        }

        // Theme & Typography
        item {
            SettingsSectionLabel("Theme & Typography")
            SettingsGroupCard {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = "Theme",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SettingsSegmentedPill(
                        options = listOf(ThemeMode.System, ThemeMode.Light, ThemeMode.Dark),
                        selected = themeMode,
                        labelOf = {
                            when (it) {
                                ThemeMode.System -> "System"
                                ThemeMode.Light -> "Light"
                                ThemeMode.Dark -> "Dark"
                            }
                        },
                        onSelect = onSelectThemeMode
                    )
                }
                SettingsInsetDivider()
                SettingsNavRow(
                    title = "Font",
                    subtitle = settings.fontStyle.description,
                    trailingText = settings.fontStyle.label,
                    onClick = onOpenFontPicker
                )
            }
        }

        // Glass & Effects
        item {
            SettingsSectionLabel("Glass & Motion")
            SettingsGroupCard {
                SettingsToggleRow(
                    title = "Reduce animation",
                    subtitle = "Freezes drifting Now Playing gradients and shortens transitions",
                    checked = settings.reduceAnimation,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(reduceAnimation = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Reduce dynamic blur",
                    subtitle = "Uses solid translucent fills instead of live backdrop blur",
                    checked = settings.reduceDynamicBlur,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(reduceDynamicBlur = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Disable blend effects",
                    subtitle = "Renders player controls in plain crisp white",
                    checked = settings.disableBlendEffects,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(disableBlendEffects = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Liquid Glass",
                    subtitle = if (supportsLiquidGlass) {
                        "Live RenderEffect blur on dock and mini-player capsules"
                    } else {
                        "Android 12+ only"
                    },
                    checked = settings.liquidGlassEnabled && supportsLiquidGlass,
                    enabled = supportsLiquidGlass,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(liquidGlassEnabled = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Better Performance for Glass",
                    subtitle = "Lowers blur radius to keep fast scrolling fluid",
                    checked = settings.betterGlassPerformance,
                    enabled = supportsLiquidGlass && settings.liquidGlassEnabled && !settings.reduceDynamicBlur,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(betterGlassPerformance = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Progressive Blur",
                    subtitle = "Soft edge gradient scrim behind floating dock and headers",
                    checked = settings.progressiveBlur,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(progressiveBlur = enabled) }
                    }
                )
            }
        }

        // Now Playing & Covers
        item {
            SettingsSectionLabel("Now Playing & Covers")
            SettingsGroupCard {
                SettingsToggleRow(
                    title = "Full-screen cover art",
                    subtitle = "Runs Now Playing artwork edge-to-edge behind controls",
                    checked = settings.fullScreenCoverArt,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(fullScreenCoverArt = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Full-screen album/playlist cover",
                    subtitle = "Runs header artwork edge-to-edge in detail views",
                    checked = settings.fullScreenAlbumCover,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(fullScreenAlbumCover = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "4:3 cover art",
                    subtitle = "Displays Now Playing artwork in a slightly wider 4:3 frame",
                    checked = settings.coverArt4x3,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(coverArt4x3 = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Show total duration",
                    subtitle = "Displays total track length (4:13) instead of remaining (-3:58)",
                    checked = settings.showTotalDuration,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(showTotalDuration = enabled) }
                    }
                )
                SettingsInsetDivider()
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = "Player theme",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SettingsSegmentedPill(
                        options = PlayerTheme.entries,
                        selected = settings.playerTheme,
                        labelOf = { it.label },
                        onSelect = { theme ->
                            onUpdateSettings { it.copy(playerTheme = theme) }
                        }
                    )
                }
            }
        }

        // Lyrics
        item {
            SettingsSectionLabel("Lyrics")
            SettingsGroupCard {
                SettingsToggleRow(
                    title = "Hide Lyrics Preview",
                    subtitle = "Keeps the main Now Playing view free of lyric previews",
                    checked = settings.hideLyricsPreview,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(hideLyricsPreview = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsToggleRow(
                    title = "Blur unfocused lyrics",
                    subtitle = if (supportsLiquidGlass) {
                        "Dims and softly blurs non-active synced lines"
                    } else {
                        "Dims non-active synced lines on Android < 12"
                    },
                    checked = settings.blurUnfocusedLyrics,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(blurUnfocusedLyrics = enabled) }
                    }
                )
                SettingsInsetDivider()
                SettingsInfoRow(
                    title = "Lyrics sources",
                    value = "Offline",
                    subtitle = "Embedded tags · Local .lrc files (online fetchers like LRCLIB and Genius are disabled in offline mode)"
                )
            }
        }

        // Home your way
        item {
            val haptics = rememberHapticsManager()
            val orderedSections = settings.homeSectionOrder.distinct() +
                HomeSectionId.entries.filter { it !in settings.homeSectionOrder }
            SettingsSectionLabel("Home your way")
            SettingsGroupCard {
                orderedSections.forEachIndexed { idx, section ->
                    val isVisible = section !in settings.hiddenHomeSections
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = section.label,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (isVisible) "Visible on Home" else "Hidden",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                if (idx > 0) {
                                    haptics.tap()
                                    val mutable = orderedSections.toMutableList()
                                    val item = mutable.removeAt(idx)
                                    mutable.add(idx - 1, item)
                                    onUpdateSettings { it.copy(homeSectionOrder = mutable) }
                                }
                            },
                            enabled = idx > 0,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = "Move up",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (idx < orderedSections.lastIndex) {
                                    haptics.tap()
                                    val mutable = orderedSections.toMutableList()
                                    val item = mutable.removeAt(idx)
                                    mutable.add(idx + 1, item)
                                    onUpdateSettings { it.copy(homeSectionOrder = mutable) }
                                }
                            },
                            enabled = idx < orderedSections.lastIndex,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = "Move down",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Switch(
                            checked = isVisible,
                            onCheckedChange = { checked ->
                                haptics.tap()
                                onUpdateSettings { s ->
                                    val updatedHidden = s.hiddenHomeSections.toMutableSet()
                                    if (checked) {
                                        updatedHidden.remove(section)
                                    } else {
                                        updatedHidden.add(section)
                                    }
                                    s.copy(hiddenHomeSections = updatedHidden)
                                }
                            }
                        )
                    }
                    if (idx < orderedSections.lastIndex) {
                        SettingsInsetDivider()
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun FontPickerScreen(
    selected: AppFontStyle,
    onSelect: (AppFontStyle) -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        item {
            SettingsHeader(title = "Font", onBack = onBack)
        }
        item {
            SettingsSectionLabel("Style")
            SettingsGroupCard {
                AppFontStyle.entries.forEachIndexed { index, style ->
                    if (index > 0) SettingsInsetDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(style) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = style.label,
                                fontSize = 16.sp,
                                fontWeight = if (style == AppFontStyle.HEAVY_DISPLAY) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = if (style == AppFontStyle.HEAVY_DISPLAY) (-0.4).sp else 0.sp,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = style.description,
                                fontSize = 12.sp,
                                color = settingsSubtitleColor()
                            )
                        }
                        if (style == selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = IosGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
