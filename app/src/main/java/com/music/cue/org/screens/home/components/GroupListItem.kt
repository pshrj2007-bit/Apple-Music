package com.music.cue.org.screens.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.music.cue.org.screens.home.GroupedItem
import com.music.cue.org.screens.home.HomeTab
import com.music.cue.org.ui.theme.AppleBlueDock
import com.music.cue.org.utils.rememberHapticsManager

@Composable
fun GroupListItem(
    index: Int,
    item: GroupedItem,
    tab: HomeTab,
    personIconPainter: Painter,
    folderIconPainter: Painter,
    musicIconPainter: Painter,
    playlistIconPainter: Painter? = null,
    showDivider: Boolean = true,
    onTogglePin: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = rememberHapticsManager()
    val thumbPx = with(density) { 48.dp.roundToPx() }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dividerColor = if (isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    haptics.tap()
                    onClick()
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = (index + 1).toString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(28.dp),
                textAlign = TextAlign.End
            )

            Spacer(modifier = Modifier.width(12.dp))

            val iconPainter = when (tab) {
                HomeTab.Artists -> personIconPainter
                HomeTab.Folders -> folderIconPainter
                HomeTab.Playlists -> playlistIconPainter ?: musicIconPainter
                else -> musicIconPainter
            }

            val artShape = if (tab == HomeTab.Artists) CircleShape else RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(artShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (item.artworkUri != null && (tab == HomeTab.Albums || tab == HomeTab.Playlists || tab == HomeTab.Artists)) {
                    val imageRequest = remember(item.artworkUri, thumbPx) {
                        ImageRequest.Builder(context)
                            .data(item.artworkUri)
                            .crossfade(true)
                            .size(thumbPx, thumbPx)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = null,
                        placeholder = iconPainter,
                        error = iconPainter,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        painter = iconPainter,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.isPinned && tab == HomeTab.Playlists) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = AppleBlueDock,
                            modifier = Modifier
                                .size(14.dp)
                                .padding(end = 4.dp)
                        )
                    }
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                val subtitleText = buildString {
                    append("${item.songCount} songs")
                    if (tab == HomeTab.Albums && item.year > 0) {
                        append(" • ${item.year}")
                    }
                    if (item.subtitle.isNotBlank()) {
                        append(" • ${item.subtitle}")
                    }
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (onTogglePin != null) {
                IconButton(
                    onClick = {
                        haptics.tap()
                        onTogglePin()
                    }
                ) {
                    Icon(
                        imageVector = if (item.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (item.isPinned) "Unpin playlist" else "Pin playlist",
                        tint = if (item.isPinned) AppleBlueDock else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (onDelete != null) {
                IconButton(
                    onClick = {
                        haptics.tap()
                        onDelete()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete playlist",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (showDivider) {
            // Indented past padding (16) + index (28) + gap (12) + icon box (48) + gap (16), ending at right padding
            HorizontalDivider(
                modifier = Modifier.padding(start = 120.dp, end = 16.dp),
                thickness = Dp.Hairline,
                color = dividerColor
            )
        }
    }
}
