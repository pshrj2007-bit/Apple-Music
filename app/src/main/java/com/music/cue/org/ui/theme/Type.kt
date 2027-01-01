package com.music.cue.org.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.music.cue.org.utils.AppFontStyle

val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
)

fun typographyFor(fontStyle: AppFontStyle): Typography {
    return when (fontStyle) {
        AppFontStyle.SYSTEM_DEFAULT -> Typography
        AppFontStyle.HEAVY_DISPLAY -> Typography(
            displayLarge = Typography.displayLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp),
            headlineLarge = Typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp),
            titleLarge = Typography.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
            titleMedium = Typography.titleMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
            bodyLarge = Typography.bodyLarge.copy(fontWeight = FontWeight.Medium, letterSpacing = (-0.15).sp),
            bodyMedium = Typography.bodyMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = (-0.1).sp),
            bodySmall = Typography.bodySmall.copy(fontWeight = FontWeight.Normal, letterSpacing = (-0.05).sp),
            labelLarge = Typography.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp),
            labelSmall = Typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
        )
        AppFontStyle.ROUNDED -> Typography(
            displayLarge = Typography.displayLarge.copy(fontFamily = FontFamily.SansSerif, letterSpacing = 0.sp),
            headlineLarge = Typography.headlineLarge.copy(fontFamily = FontFamily.SansSerif, letterSpacing = 0.1.sp),
            titleLarge = Typography.titleLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, letterSpacing = 0.15.sp),
            titleMedium = Typography.titleMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, letterSpacing = 0.15.sp),
            bodyLarge = Typography.bodyLarge.copy(fontFamily = FontFamily.SansSerif, letterSpacing = 0.25.sp),
            bodyMedium = Typography.bodyMedium.copy(fontFamily = FontFamily.SansSerif, letterSpacing = 0.2.sp),
            bodySmall = Typography.bodySmall.copy(fontFamily = FontFamily.SansSerif, letterSpacing = 0.25.sp),
            labelLarge = Typography.labelLarge.copy(fontFamily = FontFamily.SansSerif, letterSpacing = 0.2.sp),
            labelSmall = Typography.labelSmall.copy(fontFamily = FontFamily.SansSerif, letterSpacing = 0.35.sp)
        )
    }
}