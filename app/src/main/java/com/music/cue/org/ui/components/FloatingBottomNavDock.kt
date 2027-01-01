package com.music.cue.org.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.cue.org.screens.home.MainTab
import com.music.cue.org.ui.theme.AppleBlueDock

/**
 * Shared vertical layout constants so the floating 5-tab dock, mini-player pill,
 * selection FAB, and scrollable list bottom padding stay aligned with a single
 * navigationBarsPadding() inset.
 */
object DockLayoutDefaults {
    val DockHeight: Dp = 64.dp
    val DockBottomMargin: Dp = 10.dp
    val DockHorizontalMargin: Dp = 16.dp
    val MiniPlayerHeight: Dp = 50.dp
    val MiniPlayerHorizontalMargin: Dp = 28.dp
    val MiniPlayerGapAboveDock: Dp = 8.dp
    val MiniPlayerBottomOffset: Dp = DockHeight + DockBottomMargin + MiniPlayerGapAboveDock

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
    DockItem(MainTab.New, "New", Icons.Default.GridView),
    DockItem(MainTab.Playlists, "Playlists", Icons.AutoMirrored.Filled.QueueMusic),
    DockItem(MainTab.Library, "Library", Icons.Rounded.MusicNote),
    DockItem(MainTab.Search, "Search", Icons.Default.Search)
)

@Composable
fun FloatingBottomNavDock(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = DockLayoutDefaults.DockBottomMargin)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(DockLayoutDefaults.DockHeight)
                .shadow(
                    elevation = 14.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.50f),
                    spotColor = Color.Black.copy(alpha = 0.68f)
                )
                .clip(CircleShape)
        ) {
            // Live blurred backdrop slice (API 31+, no-op on API 24–30)
            LiquidGlassBackdropLayer(
                modifier = Modifier.matchParentSize(),
                shape = CircleShape,
                blurRadius = 20.dp
            )

            // Frosted translucent tint + top-to-bottom specular rim border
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

            // Foreground tab items (never blurred)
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
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            Color.White.copy(alpha = 0.16f)
                        } else {
                            Color.Transparent
                        },
                        label = "dock_item_pill"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(pillColor)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onTabSelected(item.tab) }
                            .padding(horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier.size(22.dp)
                        )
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
