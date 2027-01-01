package com.music.cue.org.screens.home.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.music.cue.org.data.Song
import com.music.cue.org.lottie.NowPlayingAnimation
import com.music.cue.org.ui.theme.BluePrimary
import com.music.cue.org.utils.rememberHapticsManager

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongListItem(
    index: Int,
    song: Song,
    isPlaying: Boolean,
    musicIconPainter: Painter,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    showDivider: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onViewArtist: (() -> Unit)? = null,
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
    var showMenu by remember { mutableStateOf(false) }
    val hasMenuActions = onAddToQueue != null || onRemoveFromPlaylist != null || onViewArtist != null

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    else Color.Transparent
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                    modifier = Modifier.size(28.dp)
                )
            } else {
                Text(
                    text = (index + 1).toString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(28.dp),
                    textAlign = TextAlign.End
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            val imageRequest = remember(song.albumArtUri, thumbPx) {
                ImageRequest.Builder(context)
                    .data(song.albumArtUri)
                    .crossfade(true)
                    .size(thumbPx, thumbPx)
                    .build()
            }

            AsyncImage(
                model = imageRequest,
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop,
                placeholder = musicIconPainter,
                error = musicIconPainter
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (song.isLossless) {
                        Spacer(modifier = Modifier.width(6.dp))
                        SqBadge()
                    }
                }
                val subtitle = if (song.year > 0) "${song.artist} • ${song.year}" else song.artist
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPlaying) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isPlaying && !isSelectionMode) {
                NowPlayingAnimation()
            }

            if (!isSelectionMode && hasMenuActions) {
                Box {
                    IconButton(
                        onClick = {
                            haptics.tap()
                            showMenu = true
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Song options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        if (onAddToQueue != null) {
                            DropdownMenuItem(
                                text = { Text("Add to Queue") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                                onClick = {
                                    haptics.tap()
                                    showMenu = false
                                    onAddToQueue()
                                }
                            )
                        }
                        if (onViewArtist != null) {
                            DropdownMenuItem(
                                text = { Text("View Artist") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                onClick = {
                                    haptics.tap()
                                    showMenu = false
                                    onViewArtist()
                                }
                            )
                        }
                        if (onRemoveFromPlaylist != null) {
                            DropdownMenuItem(
                                text = { Text("Remove from Playlist") },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                onClick = {
                                    haptics.tap()
                                    showMenu = false
                                    onRemoveFromPlaylist()
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showDivider) {
            // Indented past padding (16) + index/checkbox (28) + gap (12) + artwork (48) + gap (12)
            HorizontalDivider(
                modifier = Modifier.padding(start = 116.dp),
                thickness = Dp.Hairline,
                color = dividerColor
            )
        }
    }
}

@Composable
private fun SqBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(BluePrimary.copy(alpha = 0.16f))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "SQ",
            color = BluePrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 12.sp
        )
    }
}
