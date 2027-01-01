package com.music.cue.org.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.cue.org.screens.home.MainTab
import com.music.cue.org.ui.theme.AppleBlueDock
import com.music.cue.org.utils.LocalAppSettings
import com.music.cue.org.utils.rememberHapticsManager
import kotlin.math.abs

/**
 * Shared vertical layout constants so the floating 4-tab dock, mini-player pill,
 * morphing scroll buttons, selection FAB, and scrollable list bottom padding stay
 * aligned with a single navigationBarsPadding() inset.
 */
object DockLayoutDefaults {
    val DockHeight: Dp = 62.dp
    val DockBottomMargin: Dp = 10.dp
    val DockHorizontalMargin: Dp = 16.dp
    val MiniPlayerHeight: Dp = 50.dp
    val MiniPlayerHorizontalMargin: Dp = 28.dp
    val MiniPlayerGapAboveDock: Dp = 8.dp
    val MiniPlayerBottomOffset: Dp = DockHeight + DockBottomMargin + MiniPlayerGapAboveDock
    val MorphedButtonSize: Dp = 50.dp
    val MorphedHorizontalSideInset: Dp = 74.dp

    fun listBottomPadding(hasMiniPlayer: Boolean, isSelectionMode: Boolean = false): Dp {
        val base = if (hasMiniPlayer) {
            MiniPlayerBottomOffset + MiniPlayerHeight + 16.dp
        } else {
            DockHeight + DockBottomMargin + 16.dp
        }
        return if (isSelectionMode) base + 68.dp else base
    }
}

private data class DockItem(
    val tab: MainTab,
    val label: String,
    val icon: ImageVector
)

private val DockItems = listOf(
    DockItem(MainTab.Home, "Home", Icons.Default.Home),
    DockItem(MainTab.Library, "Library", Icons.Rounded.MusicNote),
    DockItem(MainTab.Playlists, "Playlists", Icons.AutoMirrored.Filled.QueueMusic),
    DockItem(MainTab.Search, "Search", Icons.Default.Search)
)

@Composable
fun FloatingBottomNavDock(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    isMorphed: Boolean = false,
    onOpenLibraryOrMenu: () -> Unit = { onTabSelected(MainTab.Library) },
    onOpenSearch: () -> Unit = { onTabSelected(MainTab.Search) }
) {
    val appSettings = LocalAppSettings.current
    val haptics = rememberHapticsManager()
    val selectedIndex = DockItems.indexOfFirst { it.tab == selectedTab }.coerceAtLeast(0)

    val springSpecFloat = remember(appSettings.reduceAnimation) {
        if (appSettings.reduceAnimation) snap<Float>()
        else spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow)
    }
    val animatedIndex = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = springSpecFloat,
        label = "dock_sliding_pill_index"
    )
    val morphFraction by animateFloatAsState(
        targetValue = if (isMorphed) 1f else 0f,
        animationSpec = springSpecFloat,
        label = "dock_morph_fraction"
    )
    val morphBottomMargin by animateDpAsState(
        targetValue = if (isMorphed) 14.dp else DockLayoutDefaults.DockBottomMargin,
        animationSpec = if (appSettings.reduceAnimation) snap() else spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
        label = "dock_bottom_margin"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .hazeGlassCluster(spacing = 8.dp)
            .padding(horizontal = DockLayoutDefaults.DockHorizontalMargin)
            .padding(bottom = morphBottomMargin),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Full floating 4-tab dock
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(DockLayoutDefaults.DockHeight)
                .graphicsLayer {
                    alpha = (1f - morphFraction * 1.45f).coerceIn(0f, 1f)
                    scaleX = 1f - morphFraction * 0.14f
                    scaleY = 1f - morphFraction * 0.16f
                    translationY = morphFraction * 26f
                }
                .shadow(
                    elevation = 14.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.50f),
                    spotColor = Color.Black.copy(alpha = 0.68f)
                )
                .clip(CircleShape)
        ) {
            LiquidGlassBackdropLayer(
                modifier = Modifier.matchParentSize(),
                shape = CircleShape,
                blurRadius = 20.dp
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .liquidGlass(
                        shape = CircleShape,
                        isDark = true,
                        emphasized = true,
                        shadowElevation = 0.dp,
                        borderWidth = 0.75.dp,
                        innerStrokeWidth = 0.5.dp,
                        tintOverride = Color(0xFF0A0A0D).copy(alpha = 0.36f)
                    )
            )

            // Sliding inner capsule around the active tab
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 5.dp)
            ) {
                val tabWidthDp = maxWidth / DockItems.size
                val tabWidthPx = with(LocalDensity.current) { tabWidthDp.toPx() }
                Box(
                    modifier = Modifier
                        .width(tabWidthDp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val current = animatedIndex.value
                            val distance = abs(current - selectedIndex.toFloat()).coerceIn(0f, 1f)
                            translationX = current * tabWidthPx
                            scaleX = 1f + (distance * 0.12f)
                            scaleY = 1f - (distance * 0.04f)
                        }
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DockItems.forEach { item ->
                    val isSelected = selectedTab == item.tab
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) AppleBlueDock else Color.White.copy(alpha = 0.90f),
                        label = "dock_item_tint"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = morphFraction < 0.6f
                            ) {
                                haptics.tap()
                                onTabSelected(item.tab)
                            }
                            .padding(horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = item.label,
                            color = tint,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 12.sp
                        )
                    }
                }
            }
        }

        // Morphed flanking circular buttons (Library/Menu left, Search right)
        if (morphFraction > 0.04f) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = ((morphFraction - 0.12f) / 0.88f).coerceIn(0f, 1f)
                        val s = 0.82f + (0.18f * morphFraction)
                        scaleX = s
                        scaleY = s
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MorphedDockCircleButton(
                    icon = Icons.Rounded.LibraryMusic,
                    contentDescription = "Library",
                    onClick = {
                        haptics.tap()
                        onOpenLibraryOrMenu()
                    }
                )
                MorphedDockCircleButton(
                    icon = Icons.Default.Search,
                    contentDescription = "Search",
                    onClick = {
                        haptics.tap()
                        onOpenSearch()
                    }
                )
            }
        }
    }
}

@Composable
private fun MorphedDockCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    LiquidGlassSurface(
        modifier = Modifier
            .size(DockLayoutDefaults.MorphedButtonSize)
            .aspectRatio(1f)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        emphasized = true,
        shadowElevation = 10.dp,
        useBackdropBlur = true,
        blurRadius = 18.dp,
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * Subtle bottom edge scrim drawn behind the floating dock and mini-player pill
 * so scrolled rows stay legible and the glass chrome has strong OLED contrast.
 */
@Composable
fun BottomChromeScrim(
    hasMiniPlayer: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = MaterialTheme.colorScheme.background
    val height = if (hasMiniPlayer) 180.dp else 110.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.55f to bgColor.copy(alpha = 0.56f),
                    1.0f to bgColor.copy(alpha = 0.88f)
                )
            )
    )
}
