package com.music.cue.org.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = AppleRedDark,
    onPrimary = AppleOnRedDark,
    primaryContainer = AppleRedContainerDark,
    onPrimaryContainer = AppleOnRedContainerDark,
    secondary = AppleRedDark,
    onSecondary = AppleOnRedDark,
    secondaryContainer = AppleSurfaceVariantDark,
    onSecondaryContainer = AppleOnSurfaceDark,
    tertiary = BluePrimary,
    onTertiary = AppleOnRedDark,
    background = AppleBackgroundDark,
    onBackground = AppleOnSurfaceDark,
    surface = AppleSurfaceDark,
    onSurface = AppleOnSurfaceDark,
    surfaceVariant = AppleSurfaceVariantDark,
    onSurfaceVariant = AppleOnSurfaceVariantDark,
    surfaceContainer = AppleSurfaceContainerDark,
    surfaceContainerHigh = AppleSurfaceVariantDark,
    outline = AppleOutlineDark,
    outlineVariant = AppleOutlineDark.copy(alpha = 0.6f)
)

private val LightColorScheme = lightColorScheme(
    primary = AppleRedLight,
    onPrimary = AppleOnRedLight,
    primaryContainer = AppleRedContainerLight,
    onPrimaryContainer = AppleOnRedContainerLight,
    secondary = AppleRedLight,
    onSecondary = AppleOnRedLight,
    secondaryContainer = AppleSurfaceVariantLight,
    onSecondaryContainer = AppleOnSurfaceLight,
    tertiary = BluePrimary,
    onTertiary = AppleOnRedLight,
    background = AppleBackgroundLight,
    onBackground = AppleOnSurfaceLight,
    surface = AppleSurfaceLight,
    onSurface = AppleOnSurfaceLight,
    surfaceVariant = AppleSurfaceVariantLight,
    onSurfaceVariant = AppleOnSurfaceVariantLight,
    surfaceContainer = AppleSurfaceContainerLight,
    surfaceContainerHigh = AppleSurfaceVariantLight,
    outline = AppleOutlineLight,
    outlineVariant = AppleOutlineLight.copy(alpha = 0.6f)
)

@Composable
fun CueTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Keep dynamicColor false by default so Apple Music palette is always used
    dynamicColor: Boolean = false,
    fontStyle: com.music.cue.org.utils.AppFontStyle = com.music.cue.org.utils.AppFontStyle.SYSTEM_DEFAULT,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typographyFor(fontStyle)
    ) {
        CompositionLocalProvider(
            LocalContentColor provides colorScheme.onBackground,
            content = content
        )
    }
}
