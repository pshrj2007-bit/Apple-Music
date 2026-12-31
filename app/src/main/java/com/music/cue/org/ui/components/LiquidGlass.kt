package com.music.cue.org.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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

/**
 * Styling tokens for pure-Compose Liquid Glass chrome.
 *
 * Uses layered translucent fills, specular highlight borders, inner hairline strokes,
 * and soft ambient shadows rather than Modifier.blur so foreground text, icons, and
 * artwork remain razor sharp on all API levels.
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
    fun colors(isDark: Boolean, emphasized: Boolean = false): LiquidGlassColors {
        return if (isDark) {
            if (emphasized) {
                LiquidGlassColors(
                    topFill = Color(0xFF2C2C2E).copy(alpha = 0.86f),
                    bottomFill = Color(0xFF1C1C1E).copy(alpha = 0.90f),
                    sheenTop = Color.White.copy(alpha = 0.14f),
                    borderTop = Color.White.copy(alpha = 0.36f),
                    borderMid = Color.White.copy(alpha = 0.14f),
                    borderBottom = Color.White.copy(alpha = 0.08f),
                    innerStroke = Color.White.copy(alpha = 0.10f),
                    ambientShadow = Color.Black.copy(alpha = 0.55f),
                    spotShadow = Color.Black.copy(alpha = 0.70f)
                )
            } else {
                LiquidGlassColors(
                    topFill = Color(0xFF222225).copy(alpha = 0.78f),
                    bottomFill = Color(0xFF18181A).copy(alpha = 0.84f),
                    sheenTop = Color.White.copy(alpha = 0.09f),
                    borderTop = Color.White.copy(alpha = 0.26f),
                    borderMid = Color.White.copy(alpha = 0.10f),
                    borderBottom = Color.White.copy(alpha = 0.05f),
                    innerStroke = Color.White.copy(alpha = 0.07f),
                    ambientShadow = Color.Black.copy(alpha = 0.45f),
                    spotShadow = Color.Black.copy(alpha = 0.60f)
                )
            }
        } else {
            if (emphasized) {
                LiquidGlassColors(
                    topFill = Color.White.copy(alpha = 0.90f),
                    bottomFill = Color(0xFFF2F2F7).copy(alpha = 0.86f),
                    sheenTop = Color.White.copy(alpha = 0.55f),
                    borderTop = Color.White.copy(alpha = 0.95f),
                    borderMid = Color.Black.copy(alpha = 0.07f),
                    borderBottom = Color.Black.copy(alpha = 0.11f),
                    innerStroke = Color.White.copy(alpha = 0.60f),
                    ambientShadow = Color.Black.copy(alpha = 0.12f),
                    spotShadow = Color.Black.copy(alpha = 0.18f)
                )
            } else {
                LiquidGlassColors(
                    topFill = Color(0xFFF7F7FA).copy(alpha = 0.82f),
                    bottomFill = Color(0xFFECECF1).copy(alpha = 0.78f),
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
 * 4. Vertical specular highlight outer border gradient
 * 5. Inset inner hairline stroke for crisp glass rim depth
 */
fun Modifier.liquidGlass(
    cornerRadius: Dp = 22.dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
    isDark: Boolean? = null,
    emphasized: Boolean = false,
    shadowElevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
    innerStrokeWidth: Dp = 0.75.dp,
    tintOverride: Color? = null
): Modifier = composed {
    val dark = isDark ?: isSystemInDarkTheme()
    val colors = LiquidGlassDefaults.colors(isDark = dark, emphasized = emphasized)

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
            val radiusPx = cornerRadius.toPx().coerceAtMost(size.minDimension / 2f)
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

            // Optional subtle brand tint wash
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

            // Outer vertical specular highlight border (bright top-left light reflection)
            val halfBorder = borderPx / 2f
            drawRoundRect(
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to colors.borderTop,
                        0.42f to colors.borderMid,
                        1.0f to colors.borderBottom
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width * 0.35f, size.height)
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
 * Convenience container with pure-Compose Liquid Glass chrome.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    emphasized: Boolean = false,
    shadowElevation: Dp = 10.dp,
    contentAlignment: Alignment = Alignment.CenterStart,
    tintOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.liquidGlass(
            cornerRadius = cornerRadius,
            emphasized = emphasized,
            shadowElevation = shadowElevation,
            tintOverride = tintOverride
        ),
        contentAlignment = contentAlignment,
        content = content
    )
}
