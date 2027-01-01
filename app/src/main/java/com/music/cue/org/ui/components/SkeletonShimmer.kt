package com.music.cue.org.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.music.cue.org.utils.LocalAppSettings

@Composable
fun rememberSkeletonShimmerBrush(): Brush {
    val reduceAnimation = LocalAppSettings.current.reduceAnimation
    if (reduceAnimation) {
        return Brush.linearGradient(
            colors = listOf(Color(0xFF1A1A1F), Color(0xFF1A1A1F))
        )
    }
    val transition = rememberInfiniteTransition(label = "skeleton_shimmer")
    val progress by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "skeleton_shimmer_x"
    )
    return Brush.linearGradient(
        colors = listOf(
            Color(0xFF18181D),
            Color(0xFF282830),
            Color(0xFF18181D)
        ),
        start = Offset(progress, 0f),
        end = Offset(progress + 320f, 160f)
    )
}

@Composable
fun SkeletonShimmerCard(
    modifier: Modifier = Modifier
) {
    val brush = rememberSkeletonShimmerBrush()
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(brush)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(brush)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.52f)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(brush)
        )
    }
}

@Composable
fun SkeletonGridPlaceholder(
    modifier: Modifier = Modifier,
    rows: Int = 3
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SkeletonShimmerCard(modifier = Modifier.weight(1f))
                SkeletonShimmerCard(modifier = Modifier.weight(1f))
            }
        }
    }
}
