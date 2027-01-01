package com.music.cue.org.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.cue.org.utils.LocalAppSettings
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.glass.hazeGlassContainer
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Shared screen-level backdrop handle backed by Haze 2 [HazeState].
 *
 * Wrap scrolling content or ambient mesh backdrops with [Modifier.liquidGlassBackdropSource]
 * (never wrap the floating dock or glass overlays themselves to avoid feedback loops).
 */
@Stable
class LiquidGlassBackdropState(
    val hazeState: HazeState
)

@Composable
fun rememberLiquidGlassBackdrop(): LiquidGlassBackdropState {
    val hazeState = rememberHazeState()
    return remember(hazeState) { LiquidGlassBackdropState(hazeState) }
}

val LocalLiquidGlassBackdrop = staticCompositionLocalOf<LiquidGlassBackdropState?> { null }

/**
 * Marks this container as a live Haze 2 backdrop source.
 */
fun Modifier.liquidGlassBackdropSource(
    backdrop: LiquidGlassBackdropState
): Modifier = this.hazeSource(backdrop.hazeState)

/**
 * Wraps adjacent glass controls so Haze 2 merges nearby pills with smooth liquid bridges.
 */
@Composable
fun Modifier.hazeGlassCluster(
    spacing: Dp = 10.dp,
    scrollState: ScrollableState? = null
): Modifier {
    val settings = LocalAppSettings.current
    return if (settings.liquidGlassEnabled && !settings.reduceDynamicBlur) {
        this.hazeGlassContainer(mergeDistance = spacing, scrollState = scrollState)
    } else {
        this
    }
}

/**
 * Resolves Haze 2 [HazePerformanceMode] from user settings.
 */
@Composable
fun rememberHazePerformanceMode(): HazePerformanceMode {
    val settings = LocalAppSettings.current
    return if (settings.betterGlassPerformance || settings.reduceDynamicBlur) {
        HazePerformanceMode.Performance
    } else {
        HazePerformanceMode.Default
    }
}

/**
 * Builds and remembers a Haze 2 [GlassStyle] with [ContinuousRoundedCornerShape],
 * rim highlights, subtle edge outline, and tactile pressed refraction response.
 */
@Composable
fun rememberAppleGlassStyle(
    cornerRadius: Dp = 24.dp,
    clear: Boolean = false,
    tintColor: Color = Color.Unspecified,
    rimIntensity: Float = 0.28f,
    edgeOutlineColor: Color = Color.White.copy(alpha = 0.22f),
    edgeOutlineWidth: Dp = 0.75.dp,
    reduceMotion: Boolean = false
): GlassStyle {
    return remember(cornerRadius, clear, tintColor, rimIntensity, edgeOutlineColor, edgeOutlineWidth, reduceMotion) {
        val base = if (clear) GlassStyle.clear else GlassStyle.regular
        base.then {
            shape(ContinuousRoundedCornerShape(cornerRadius))
            if (tintColor != Color.Unspecified) {
                tint(tintColor)
            }
            rimHighlight(rimIntensity, 1.dp, 0.45f)
            edgeOutline(edgeOutlineColor, edgeOutlineWidth, 0.35f)
            if (!reduceMotion) {
                pressed {
                    lightingIntensity(1.0f)
                    refractionMultiplier(1.08f)
                    whitePointDelta(0.06f)
                    scale(0.97f)
                }
            }
        }
    }
}

/**
 * Applies real Haze 2 Liquid Glass when enabled, or a crisp frosted translucent fallback
 * when `!liquidGlassEnabled || reduceDynamicBlur`.
 */
fun Modifier.hazeGlassPill(
    backdrop: LiquidGlassBackdropState?,
    cornerRadius: Dp = 24.dp,
    shape: Shape = ContinuousRoundedCornerShape(cornerRadius),
    clear: Boolean = false,
    tintColor: Color = Color.Unspecified,
    fallbackColor: Color = Color(0xFF1A1A1E).copy(alpha = 0.88f),
    interactionSource: InteractionSource? = null
): Modifier = composed {
    val settings = LocalAppSettings.current
    val useGlass = backdrop != null && settings.liquidGlassEnabled && !settings.reduceDynamicBlur
    if (useGlass) {
        val performanceMode = rememberHazePerformanceMode()
        val style = rememberAppleGlassStyle(
            cornerRadius = cornerRadius,
            clear = clear,
            tintColor = tintColor,
            reduceMotion = settings.reduceAnimation
        )
        this.hazeGlass(
            input = HazeInput.Sources(backdrop.hazeState),
            style = style,
            performanceMode = performanceMode,
            interactionSource = interactionSource
        )
    } else {
        this
            .clip(shape)
            .background(if (tintColor != Color.Unspecified) tintColor.copy(alpha = tintColor.alpha.coerceAtLeast(0.75f)) else fallbackColor)
    }
}

/**
 * Applies a remembered Haze 2 blur surface over [backdrop], with clean fallback when blur is reduced.
 */
fun Modifier.hazeBlurSurface(
    backdrop: LiquidGlassBackdropState?,
    blurRadius: Dp = 24.dp,
    tintColor: Color = Color(0xFF0A0A0D).copy(alpha = 0.45f),
    backgroundColor: Color = Color(0xFF0A0A0D)
): Modifier = composed {
    val settings = LocalAppSettings.current
    val useBlur = backdrop != null && settings.liquidGlassEnabled && !settings.reduceDynamicBlur
    if (useBlur) {
        val performanceMode = rememberHazePerformanceMode()
        val style = remember(blurRadius, tintColor, backgroundColor) {
            HazeBlurStyle {
                blurEnabled(true)
                blurRadius(blurRadius)
                backgroundColor(backgroundColor)
                colorEffects(listOf(HazeColorEffect.tint(tintColor)))
            }
        }
        this.hazeBlur(
            input = HazeInput.Sources(backdrop.hazeState),
            style = style,
            performanceMode = performanceMode
        )
    } else {
        this.background(backgroundColor.copy(alpha = 0.90f))
    }
}

/**
 * Draws a Haze 2 Liquid Glass backdrop slice behind foreground text/icons inside a Box.
 * Falls back cleanly to a no-op when glass or dynamic blur is disabled so callers'
 * frosted scrim remains crisp and legible.
 */
@Composable
fun LiquidGlassBackdropLayer(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    blurRadius: Dp = 18.dp,
    cornerRadius: Dp = 28.dp,
    tintColor: Color = Color(0xFF101014).copy(alpha = 0.24f),
    clear: Boolean = false
) {
    val backdrop = LocalLiquidGlassBackdrop.current ?: return
    val settings = LocalAppSettings.current
    if (!settings.liquidGlassEnabled || settings.reduceDynamicBlur) return

    val performanceMode = rememberHazePerformanceMode()
    val effectiveRadius = if (shape == CircleShape) 50.dp else cornerRadius
    val style = rememberAppleGlassStyle(
        cornerRadius = effectiveRadius,
        clear = clear,
        tintColor = tintColor,
        reduceMotion = settings.reduceAnimation
    )

    Box(
        modifier = modifier
            .clip(shape)
            .hazeGlass(
                input = HazeInput.Sources(backdrop.hazeState),
                style = style,
                performanceMode = performanceMode
            )
    )
}

/**
 * Styling tokens for Liquid Glass fallback fills, specular highlight borders,
 * inner hairline strokes, and soft ambient shadows.
 */
@Immutable
data class LiquidGlassColors(
    val topFill: Color,
    val bottomFill: Color,
    val sheenTop: Color,
    val borderTop: Color,
    val borderMid: Color,
    val borderBottom: Color,
    val innerStroke: Color,
    val ambientShadow: Color,
    val spotShadow: Color
)

object LiquidGlassDefaults {
    fun colors(
        isDark: Boolean,
        emphasized: Boolean = false,
        useSolidFallback: Boolean = false
    ): LiquidGlassColors {
        val useTranslucent = !useSolidFallback
        return if (isDark) {
            if (emphasized) {
                LiquidGlassColors(
                    topFill = Color(0xFF28282C).copy(alpha = if (useTranslucent) 0.42f else 0.90f),
                    bottomFill = Color(0xFF161619).copy(alpha = if (useTranslucent) 0.54f else 0.94f),
                    sheenTop = Color.White.copy(alpha = 0.16f),
                    borderTop = Color.White.copy(alpha = 0.34f),
                    borderMid = Color.White.copy(alpha = 0.12f),
                    borderBottom = Color.White.copy(alpha = 0.06f),
                    innerStroke = Color.White.copy(alpha = 0.09f),
                    ambientShadow = Color.Black.copy(alpha = 0.52f),
                    spotShadow = Color.Black.copy(alpha = 0.68f)
                )
            } else {
                LiquidGlassColors(
                    topFill = Color(0xFF222225).copy(alpha = if (useTranslucent) 0.38f else 0.86f),
                    bottomFill = Color(0xFF18181A).copy(alpha = if (useTranslucent) 0.48f else 0.92f),
                    sheenTop = Color.White.copy(alpha = 0.11f),
                    borderTop = Color.White.copy(alpha = 0.26f),
                    borderMid = Color.White.copy(alpha = 0.10f),
                    borderBottom = Color.White.copy(alpha = 0.05f),
                    innerStroke = Color.White.copy(alpha = 0.07f),
                    ambientShadow = Color.Black.copy(alpha = 0.42f),
                    spotShadow = Color.Black.copy(alpha = 0.58f)
                )
            }
        } else {
            if (emphasized) {
                LiquidGlassColors(
                    topFill = Color.White.copy(alpha = if (useTranslucent) 0.52f else 0.94f),
                    bottomFill = Color(0xFFF2F2F7).copy(alpha = if (useTranslucent) 0.48f else 0.92f),
                    sheenTop = Color.White.copy(alpha = 0.55f),
                    borderTop = Color.White.copy(alpha = 0.92f),
                    borderMid = Color.Black.copy(alpha = 0.07f),
                    borderBottom = Color.Black.copy(alpha = 0.10f),
                    innerStroke = Color.White.copy(alpha = 0.58f),
                    ambientShadow = Color.Black.copy(alpha = 0.12f),
                    spotShadow = Color.Black.copy(alpha = 0.18f)
                )
            } else {
                LiquidGlassColors(
                    topFill = Color(0xFFF7F7FA).copy(alpha = if (useTranslucent) 0.46f else 0.90f),
                    bottomFill = Color(0xFFECECF1).copy(alpha = if (useTranslucent) 0.44f else 0.88f),
                    sheenTop = Color.White.copy(alpha = 0.45f),
                    borderTop = Color.White.copy(alpha = 0.85f),
                    borderMid = Color.Black.copy(alpha = 0.06f),
                    borderBottom = Color.Black.copy(alpha = 0.09f),
                    innerStroke = Color.White.copy(alpha = 0.50f),
                    ambientShadow = Color.Black.copy(alpha = 0.08f),
                    spotShadow = Color.Black.copy(alpha = 0.12f)
                )
            }
        }
    }
}

/**
 * Liquid Glass rim/fill modifier paired with Haze 2 [LiquidGlassBackdropLayer] or [LiquidGlassSurface].
 */
fun Modifier.liquidGlass(
    cornerRadius: Dp = 22.dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
    isDark: Boolean? = null,
    emphasized: Boolean = false,
    shadowElevation: Dp = 10.dp,
    borderWidth: Dp = 0.75.dp,
    innerStrokeWidth: Dp = 0.5.dp,
    tintOverride: Color? = null
): Modifier = composed {
    val dark = isDark ?: isSystemInDarkTheme()
    val settings = LocalAppSettings.current
    val solidFallback = !settings.liquidGlassEnabled || settings.reduceDynamicBlur
    val colors = LiquidGlassDefaults.colors(
        isDark = dark,
        emphasized = emphasized,
        useSolidFallback = solidFallback
    )
    val isCapsule = shape == CircleShape

    this
        .then(
            if (shadowElevation > 0.dp) {
                Modifier.shadow(
                    elevation = shadowElevation,
                    shape = shape,
                    clip = false,
                    ambientColor = colors.ambientShadow,
                    spotColor = colors.spotShadow
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .drawBehind {
            val radiusPx = if (isCapsule) {
                size.minDimension / 2f
            } else {
                cornerRadius.toPx().coerceAtMost(size.minDimension / 2f)
            }
            val corner = CornerRadius(radiusPx, radiusPx)
            val borderPx = borderWidth.toPx()
            val innerPx = innerStrokeWidth.toPx()

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.topFill, colors.bottomFill)
                ),
                cornerRadius = corner
            )

            if (tintOverride != null) {
                drawRoundRect(color = tintOverride, cornerRadius = corner)
            }

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to colors.sheenTop,
                        0.45f to Color.Transparent
                    )
                ),
                cornerRadius = corner
            )

            val insetInner = borderPx + innerPx / 2f
            if (size.width > insetInner * 2f && size.height > insetInner * 2f) {
                drawRoundRect(
                    color = colors.innerStroke,
                    topLeft = Offset(insetInner, insetInner),
                    size = Size(size.width - insetInner * 2f, size.height - insetInner * 2f),
                    cornerRadius = CornerRadius(
                        (radiusPx - insetInner).coerceAtLeast(0f),
                        (radiusPx - insetInner).coerceAtLeast(0f)
                    ),
                    style = Stroke(width = innerPx)
                )
            }

            val halfBorder = borderPx / 2f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to colors.borderTop,
                        0.45f to colors.borderMid,
                        1.0f to colors.borderBottom
                    )
                ),
                topLeft = Offset(halfBorder, halfBorder),
                size = Size(
                    (size.width - borderPx).coerceAtLeast(0f),
                    (size.height - borderPx).coerceAtLeast(0f)
                ),
                cornerRadius = CornerRadius(
                    (radiusPx - halfBorder).coerceAtLeast(0f),
                    (radiusPx - halfBorder).coerceAtLeast(0f)
                ),
                style = Stroke(width = borderPx)
            )
        }
}

/**
 * Convenience capsule/rounded container backed by Haze 2 Liquid Glass when [useBackdropBlur] is true.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
    emphasized: Boolean = false,
    shadowElevation: Dp = 10.dp,
    useBackdropBlur: Boolean = false,
    blurRadius: Dp = 18.dp,
    contentAlignment: Alignment = Alignment.CenterStart,
    tintOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .then(
                if (shadowElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = shadowElevation,
                        shape = shape,
                        clip = false
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape),
        contentAlignment = contentAlignment
    ) {
        if (useBackdropBlur) {
            LiquidGlassBackdropLayer(
                modifier = Modifier.matchParentSize(),
                shape = shape,
                blurRadius = blurRadius,
                cornerRadius = cornerRadius
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .liquidGlass(
                    cornerRadius = cornerRadius,
                    shape = shape,
                    emphasized = emphasized,
                    shadowElevation = 0.dp,
                    tintOverride = tintOverride
                )
        )
        content()
    }
}
