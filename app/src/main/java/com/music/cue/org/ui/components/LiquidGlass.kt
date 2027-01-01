package com.music.cue.org.ui.components

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared screen-level backdrop handle for live Liquid Glass refraction/blur.
 *
 * The scrolling content container records once per draw pass into [layer] and
 * updates [originInRoot]. Glass capsules read both values strictly in the Draw
 * phase to draw the shifted slice underneath translucent tints and specular
 * rim borders — never blurring foreground text, icons, or artwork.
 */
@Stable
class LiquidGlassBackdropState(
    val layer: GraphicsLayer
) {
    var originInRoot by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberLiquidGlassBackdrop(): LiquidGlassBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidGlassBackdropState(layer) }
}

val LocalLiquidGlassBackdrop = staticCompositionLocalOf<LiquidGlassBackdropState?> { null }

/**
 * Records this container's draw output into [backdrop] once per frame and draws
 * it cleanly without double-drawing content.
 *
 * Only wrap the scrolling tab container — never wrap the floating dock or
 * mini-player to avoid self-capture feedback loops.
 */
fun Modifier.liquidGlassBackdropSource(
    backdrop: LiquidGlassBackdropState
): Modifier = this
    .onGloballyPositioned { coords ->
        val pos = coords.positionInRoot()
        if (backdrop.originInRoot != pos) {
            backdrop.originInRoot = pos
        }
    }
    .drawWithContent {
        backdrop.layer.record {
            this@drawWithContent.drawContent()
        }
        drawLayer(backdrop.layer)
    }

private const val LIQUID_GLASS_AGSL_SHADER = """
uniform shader content;
uniform float2 size;

half4 main(float2 fragCoord) {
    float2 halfSize = size * 0.5;
    float radius = min(halfSize.x, halfSize.y);
    float2 p = fragCoord - halfSize;
    float2 q = abs(p) - (halfSize - float2(radius));
    float sdf = length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;

    // Only bend near the outer capsule rim; keep center text razor sharp.
    float rimWidth = max(radius * 0.42, 6.0);
    float edgeT = clamp(1.0 + (sdf / rimWidth), 0.0, 1.0);
    float lens = edgeT * edgeT;

    float2 dir = length(p) > 0.001 ? normalize(p) : float2(0.0);
    float2 offset = dir * lens * 5.0;
    float2 sampleCoord = clamp(fragCoord - offset, float2(0.0), max(size - float2(1.0), float2(0.0)));
    half4 color = content.eval(sampleCoord);

    // Subtle angled top-left to bottom-right specular rim sheen
    float diag = clamp(1.0 - ((fragCoord.x + fragCoord.y) / max(size.x + size.y, 1.0)), 0.0, 1.0);
    float sheen = lens * diag * 0.08;
    return half4(clamp(color.rgb + half3(sheen), half3(0.0), half3(1.0)), color.a);
}
"""

@androidx.annotation.RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createLiquidGlassRenderEffectTiramisu(
    widthPx: Int,
    heightPx: Int,
    blurRadiusPx: Float,
    useRefraction: Boolean
): androidx.compose.ui.graphics.RenderEffect? {
    val blurEffect = if (blurRadiusPx > 0f) {
        android.graphics.RenderEffect.createBlurEffect(
            blurRadiusPx,
            blurRadiusPx,
            android.graphics.Shader.TileMode.CLAMP
        )
    } else {
        null
    }

    if (!useRefraction || widthPx <= 0 || heightPx <= 0) {
        return blurEffect?.asComposeRenderEffect()
    }

    return runCatching {
        val shader = android.graphics.RuntimeShader(LIQUID_GLASS_AGSL_SHADER).apply {
            setFloatUniform("size", widthPx.toFloat(), heightPx.toFloat())
        }
        val lensEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
        val finalEffect = if (blurEffect != null) {
            android.graphics.RenderEffect.createChainEffect(lensEffect, blurEffect)
        } else {
            lensEffect
        }
        finalEffect.asComposeRenderEffect()
    }.getOrElse {
        blurEffect?.asComposeRenderEffect()
    }
}

/**
 * Draws the live blurred (and on API 33+, subtly capsule-refracted) slice of
 * [LocalLiquidGlassBackdrop] behind a glass capsule, translating by
 * (backdropOrigin - glassPos) in the Draw phase. Falls back cleanly (no-op)
 * on API 24–30 so callers' translucent tint and specular rim border provide
 * crisp frosted glass.
 *
 * Always place this composable *behind* foreground text/icons inside a Box so
 * foreground content remains razor sharp and never receives RenderEffect blur.
 */
@Composable
fun LiquidGlassBackdropLayer(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    blurRadius: Dp = 18.dp
) {
    val backdrop = LocalLiquidGlassBackdrop.current ?: return
    val settings = com.music.cue.org.utils.LocalAppSettings.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    if (!settings.liquidGlassEnabled || settings.reduceDynamicBlur) return

    val effectiveBlur = if (settings.betterGlassPerformance) {
        (blurRadius * 0.55f).coerceAtLeast(6.dp)
    } else {
        blurRadius
    }
    val useRefraction = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !settings.betterGlassPerformance &&
        !settings.reduceAnimation

    val density = LocalDensity.current
    val blurRadiusPx = with(density) { effectiveBlur.toPx() }
    var glassPosInRoot by remember { mutableStateOf(Offset.Zero) }
    var layerWidthPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var layerHeightPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    val cachedEffect = remember(blurRadiusPx, layerWidthPx, layerHeightPx, useRefraction) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            createLiquidGlassRenderEffectTiramisu(
                widthPx = layerWidthPx,
                heightPx = layerHeightPx,
                blurRadiusPx = blurRadiusPx,
                useRefraction = useRefraction
            )
        } else if (blurRadiusPx > 0f) {
            android.graphics.RenderEffect.createBlurEffect(
                blurRadiusPx,
                blurRadiusPx,
                android.graphics.Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                if (glassPosInRoot != pos) {
                    glassPosInRoot = pos
                }
                val w = coords.size.width
                val h = coords.size.height
                if (layerWidthPx != w || layerHeightPx != h) {
                    layerWidthPx = w
                    layerHeightPx = h
                }
            }
            .graphicsLayer {
                this.shape = shape
                clip = true
                renderEffect = cachedEffect
            }
            .drawBehind {
                val offset = backdrop.originInRoot - glassPosInRoot
                translate(left = offset.x, top = offset.y) {
                    drawLayer(backdrop.layer)
                }
            }
    )
}

/**
 * Styling tokens for pure-Compose Liquid Glass chrome.
 *
 * Uses layered translucent fills, specular highlight borders, inner hairline strokes,
 * and soft ambient shadows. On API 31+, pair with [LiquidGlassBackdropLayer] behind
 * foreground content for real live backdrop blur.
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
        val supportsLiveBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !useSolidFallback
        return if (isDark) {
            if (emphasized) {
                LiquidGlassColors(
                    topFill = Color(0xFF28282C).copy(alpha = if (supportsLiveBlur) 0.56f else 0.90f),
                    bottomFill = Color(0xFF161619).copy(alpha = if (supportsLiveBlur) 0.66f else 0.94f),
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
                    topFill = Color(0xFF222225).copy(alpha = if (supportsLiveBlur) 0.50f else 0.86f),
                    bottomFill = Color(0xFF18181A).copy(alpha = if (supportsLiveBlur) 0.60f else 0.92f),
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
                    topFill = Color.White.copy(alpha = if (supportsLiveBlur) 0.66f else 0.94f),
                    bottomFill = Color(0xFFF2F2F7).copy(alpha = if (supportsLiveBlur) 0.60f else 0.92f),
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
                    topFill = Color(0xFFF7F7FA).copy(alpha = if (supportsLiveBlur) 0.58f else 0.90f),
                    bottomFill = Color(0xFFECECF1).copy(alpha = if (supportsLiveBlur) 0.54f else 0.88f),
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
 * Pure-Compose Liquid Glass chrome modifier.
 *
 * Applies:
 * 1. Soft elevation shadow (optional)
 * 2. Clipping to [shape]
 * 3. Layered translucent vertical fill + subtle top specular sheen
 * 4. Top-to-bottom specular highlight outer rim border (0.5–1.dp)
 * 5. Inset inner hairline stroke for crisp glass rim depth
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
    val settings = com.music.cue.org.utils.LocalAppSettings.current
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

            // Base layered translucent fill
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.topFill, colors.bottomFill)
                ),
                cornerRadius = corner
            )

            // Optional subtle brand/scrim tint wash
            if (tintOverride != null) {
                drawRoundRect(color = tintOverride, cornerRadius = corner)
            }

            // Soft top specular sheen fading downwards
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to colors.sheenTop,
                        0.45f to Color.Transparent
                    )
                ),
                cornerRadius = corner
            )

            // Inner hairline stroke slightly inset from outer rim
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

            // Outer top-to-bottom specular highlight border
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
 * Convenience capsule/rounded container with pure-Compose Liquid Glass chrome
 * and optional live backdrop blur behind foreground content on API 31+.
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
                blurRadius = blurRadius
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
