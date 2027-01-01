package com.music.cue.org.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.music.cue.org.screens.home.ThemeMode
import com.music.cue.org.utils.AppSettings
import com.music.cue.org.utils.BitPerfectStatus
import com.music.cue.org.utils.OutputRouteStatus

enum class SettingsRoute {
    Root, Playback, Appearance, Equalizer, BitPerfect, FontPicker
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    themeMode: ThemeMode,
    bitPerfectStatus: BitPerfectStatus,
    outputRouteStatus: OutputRouteStatus,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var route by remember { mutableStateOf(SettingsRoute.Root) }

    BackHandler {
        route = when (route) {
            SettingsRoute.Root -> {
                onClose()
                SettingsRoute.Root
            }
            SettingsRoute.Equalizer, SettingsRoute.BitPerfect -> SettingsRoute.Playback
            SettingsRoute.FontPicker -> SettingsRoute.Appearance
            SettingsRoute.Playback, SettingsRoute.Appearance -> SettingsRoute.Root
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        androidx.compose.animation.AnimatedContent(
            targetState = route,
            transitionSpec = {
                if (settings.reduceAnimation) {
                    androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                } else {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val enterSlide = androidx.compose.animation.slideInHorizontally(
                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 420f)
                    ) { width -> if (forward) width / 8 else -width / 8 }
                    val exitSlide = androidx.compose.animation.slideOutHorizontally(
                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 420f)
                    ) { width -> if (forward) -width / 10 else width / 10 }
                    (enterSlide + androidx.compose.animation.fadeIn(tween(180)) +
                        androidx.compose.animation.scaleIn(tween(180), initialScale = 0.985f)) togetherWith
                        (exitSlide + androidx.compose.animation.fadeOut(tween(130)))
                }
            },
            label = "settings_route_transition"
        ) { current ->
            when (current) {
                SettingsRoute.Root -> SettingsRootPage(
                    settings = settings,
                    themeMode = themeMode,
                    outputRouteStatus = outputRouteStatus,
                    onOpenPlayback = { route = SettingsRoute.Playback },
                    onOpenAppearance = { route = SettingsRoute.Appearance },
                    onOpenEqualizer = { route = SettingsRoute.Equalizer },
                    onBack = onClose
                )

                SettingsRoute.Playback -> PlaybackSettingsScreen(
                    settings = settings,
                    bitPerfectStatus = bitPerfectStatus,
                    outputRouteStatus = outputRouteStatus,
                    onUpdateSettings = onUpdateSettings,
                    onOpenBitPerfect = { route = SettingsRoute.BitPerfect },
                    onOpenEqualizer = { route = SettingsRoute.Equalizer },
                    onBack = { route = SettingsRoute.Root }
                )

                SettingsRoute.BitPerfect -> BitPerfectSettingsScreen(
                    settings = settings,
                    status = bitPerfectStatus,
                    onUpdateSettings = onUpdateSettings,
                    onBack = { route = SettingsRoute.Playback }
                )

                SettingsRoute.Equalizer -> EqualizerScreen(
                    settings = settings,
                    bitPerfectActive = bitPerfectStatus.active,
                    onUpdateSettings = onUpdateSettings,
                    onBack = { route = SettingsRoute.Playback }
                )

                SettingsRoute.Appearance -> AppearanceSettingsScreen(
                    settings = settings,
                    themeMode = themeMode,
                    onUpdateSettings = onUpdateSettings,
                    onSelectThemeMode = onSelectThemeMode,
                    onOpenFontPicker = { route = SettingsRoute.FontPicker },
                    onBack = { route = SettingsRoute.Root }
                )

                SettingsRoute.FontPicker -> FontPickerScreen(
                    selected = settings.fontStyle,
                    onSelect = { style ->
                        onUpdateSettings { it.copy(fontStyle = style) }
                    },
                    onBack = { route = SettingsRoute.Appearance }
                )
            }
        }
    }
}

@Composable
private fun SettingsRootPage(
    settings: AppSettings,
    themeMode: ThemeMode,
    outputRouteStatus: OutputRouteStatus,
    onOpenPlayback: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            SettingsHeader(title = "Settings", onBack = onBack)
        }
        item {
            SettingsSectionLabel("Audio & Look")
            SettingsGroupCard {
                SettingsNavRow(
                    title = "Playback",
                    subtitle = outputRouteStatus.activeDeviceName,
                    leadingIcon = Icons.Default.GraphicEq,
                    leadingTint = Color(0xFF0A84FF),
                    onClick = onOpenPlayback
                )
                SettingsInsetDivider()
                SettingsNavRow(
                    title = "Appearance",
                    trailingText = themeMode.label,
                    leadingIcon = Icons.Default.Palette,
                    leadingTint = Color(0xFFFF375F),
                    onClick = onOpenAppearance
                )
                SettingsInsetDivider()
                SettingsNavRow(
                    title = "Equalizer",
                    subtitle = "Tone, seven bands and balance",
                    trailingText = if (settings.eqEnabled) "On" else "Off",
                    leadingIcon = Icons.Default.Equalizer,
                    leadingTint = Color(0xFF34C759),
                    onClick = onOpenEqualizer
                )
            }
        }
        item {
            SettingsSectionLabel("About")
            SettingsGroupCard {
                SettingsInfoRow(
                    title = "Offline Mode",
                    value = "Active",
                    subtitle = "No INTERNET permission. All audio playback, embedded lyrics, and settings stay strictly on device."
                )
                SettingsInsetDivider()
                SettingsInfoRow(
                    title = "Lyrics Sources",
                    value = "Local only",
                    subtitle = "Embedded tags (FLAC, ID3v2, M4A) · Sidecar .lrc files"
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
