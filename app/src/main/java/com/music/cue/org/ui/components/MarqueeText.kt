package com.music.cue.org.ui.components

import androidx.compose.foundation.basicMarquee
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun MarqueeText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fadeEdgeWidth: Dp = 18.dp
) {
    var hasOverflow by remember(text) { mutableStateOf(false) }

    val edgeFadeModifier = if (hasOverflow && fadeEdgeWidth > 0.dp) {
        Modifier
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                if (size.width > 0f) {
                    val fadePx = fadeEdgeWidth.toPx().coerceAtMost(size.width / 3f)
                    val fraction = (fadePx / size.width).coerceIn(0.01f, 0.25f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            fraction to Color.Black,
                            (1f - fraction) to Color.Black,
                            1.0f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
            }
    } else {
        Modifier
    }

    Text(
        text = text,
        modifier = modifier
            .then(edgeFadeModifier)
            .basicMarquee(iterations = Int.MAX_VALUE),
        color = color,
        style = style,
        maxLines = 1,
        onTextLayout = { result ->
            hasOverflow = result.didOverflowWidth
        }
    )
}
