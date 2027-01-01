package com.music.cue.org.screens.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.music.cue.org.data.Song
import com.music.cue.org.screens.home.GroupedItem
import com.music.cue.org.screens.home.HomeTab
import com.music.cue.org.screens.home.SortOrder
import com.music.cue.org.screens.home.ThemeMode
import com.music.cue.org.screens.home.components.SongListItem
import com.music.cue.org.ui.components.liquidGlass
import com.music.cue.org.ui.theme.AppleBlueDock

@Immutable
private data class TopPickCard(
    val id: String,
    val badge: String,
    val subtitle: String,
    val title: String,
    val description: String,
    val artworkUri: String?,
    val gradientColors: List<Color>,
    val onClick: () -> Unit
)

@Composable
fun HomeFeedScreen(
    allSongs: List<Song>,
    playlists: List<GroupedItem>,
    folders: List<GroupedItem>,
    albums: List<GroupedItem>,
    recentlyPlayed: List<Song>,
    recentlyAdded: List<Song>,
    selectedSongId: Long?,
    isPlaying: Boolean,
    sortOrder: SortOrder,
    themeMode: ThemeMode,
    bottomPadding: Dp,
    onSongClick: (Song, List<Song>, String) -> Unit,
    onShuffleMix: (List<Song>, String) -> Unit,
    onOpenGroup: (HomeTab, String, String) -> Unit,
    onSelectSortOrder: (SortOrder) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onRescanLibrary: () -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showFullHistory by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    val musicIconPainter = rememberVectorPainter(Icons.Default.MusicNote)

    val displayRecent = remember(recentlyPlayed, recentlyAdded, allSongs) {
        when {
            recentlyPlayed.isNotEmpty() -> recentlyPlayed
            recentlyAdded.isNotEmpty() -> recentlyAdded.take(20)
            else -> allSongs.take(20)
        }
    }
    val recentSourceLabel = if (recentlyPlayed.isNotEmpty()) "Recently Played" else "Recently Added"

    if (showFullHistory) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showFullHistory = false }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = recentSourceLabel,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                if (displayRecent.isNotEmpty()) {
                    IconButton(onClick = { onShuffleMix(displayRecent, recentSourceLabel) }) {
                        Icon(Icons.Default.Shuffle, contentDescription = "Shuffle")
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                itemsIndexed(
                    items = displayRecent,
                    key = { index, song -> "${song.id}_$index" },
                    contentType = { _, _ -> "song_item" }
                ) { index, song ->
                    SongListItem(
                        index = index,
                        song = song,
                        isPlaying = song.id == selectedSongId && isPlaying,
                        musicIconPainter = musicIconPainter,
                        showDivider = index < displayRecent.lastIndex,
                        onClick = { onSongClick(song, displayRecent, recentSourceLabel) }
                    )
                }
            }
        }
        return
    }

    val topPicks = remember(allSongs, playlists, folders, albums) {
        buildList {
            if (allSongs.isNotEmpty()) {
                val lossless = allSongs.filter { it.isLossless }
                if (lossless.isNotEmpty()) {
                    add(
                        TopPickCard(
                            id = "mix_lossless",
                            badge = "MIX",
                            subtitle = "Lossless Local",
                            title = "Studio Quality Mix",
                            description = "${lossless.size} lossless tracks ready offline",
                            artworkUri = lossless.firstOrNull()?.albumArtUri,
                            gradientColors = listOf(Color(0xFF0A3D62), Color(0xFF001122)),
                            onClick = { onShuffleMix(lossless, "Studio Quality Mix") }
                        )
                    )
                }
                add(
                    TopPickCard(
                        id = "mix_all",
                        badge = "LOCAL",
                        subtitle = "Made for You",
                        title = "All Songs Shuffle",
                        description = "${allSongs.size} songs in your device library",
                        artworkUri = allSongs.firstOrNull()?.albumArtUri,
                        gradientColors = listOf(Color(0xFF1D4E89), Color(0xFF0A192F)),
                        onClick = { onShuffleMix(allSongs, "Library") }
                    )
                )
            }
            playlists.take(4).forEachIndexed { idx, playlist ->
                add(
                    TopPickCard(
                        id = "pl_${playlist.key}",
                        badge = "PLAYLIST",
                        subtitle = "Local Playlist",
                        title = playlist.name,
                        description = "${playlist.songCount} songs",
                        artworkUri = playlist.artworkUri,
                        gradientColors = cardGradients[(idx + 1) % cardGradients.size],
                        onClick = { onOpenGroup(HomeTab.Playlists, playlist.name, playlist.key) }
                    )
                )
            }
            folders.sortedByDescending { it.songCount }.take(4).forEachIndexed { idx, folder ->
                add(
                    TopPickCard(
                        id = "folder_${folder.key}",
                        badge = "FOLDER",
                        subtitle = folder.subtitle.ifBlank { "Device Folder" },
                        title = folder.name,
                        description = "${folder.songCount} tracks",
                        artworkUri = folder.artworkUri,
                        gradientColors = cardGradients[(idx + 2) % cardGradients.size],
                        onClick = { onOpenGroup(HomeTab.Folders, folder.name, folder.key) }
                    )
                )
            }
            albums.take(4).forEachIndexed { idx, album ->
                add(
                    TopPickCard(
                        id = "album_${album.key}",
                        badge = "ALBUM",
                        subtitle = album.subtitle.ifBlank { "Local Album" },
                        title = album.name,
                        description = "${album.songCount} songs",
                        artworkUri = album.artworkUri,
                        gradientColors = cardGradients[(idx + 3) % cardGradients.size],
                        onClick = { onOpenGroup(HomeTab.Albums, album.name, album.key) }
                    )
                )
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = bottomPadding)
    ) {
        item(key = "home_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Home",
                    fontSize = 33.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlass(
                                cornerRadius = 19.dp,
                                shape = CircleShape,
                                shadowElevation = 4.dp
                            )
                            .clickable { showOverflowMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Library options",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Settings") },
                            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenSettings()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Rescan Library") },
                            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onRescanLibrary()
                            }
                        )
                        HorizontalDivider()
                        SortOrder.entries.forEach { order ->
                            val marker = if (sortOrder == order) "✓ " else ""
                            DropdownMenuItem(
                                text = { Text("${marker}Sort: ${order.label}") },
                                onClick = {
                                    showOverflowMenu = false
                                    onSelectSortOrder(order)
                                }
                            )
                        }
                        HorizontalDivider()
                        ThemeMode.entries.forEach { mode ->
                            val marker = if (themeMode == mode) "✓ " else ""
                            DropdownMenuItem(
                                text = { Text("${marker}Theme: ${mode.label}") },
                                onClick = {
                                    showOverflowMenu = false
                                    onSelectThemeMode(mode)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (topPicks.isNotEmpty()) {
            item(key = "top_picks_header") {
                Text(
                    text = "Top Picks for You",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            item(key = "top_picks_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = topPicks,
                        key = { it.id },
                        contentType = { "top_pick_card" }
                    ) { card ->
                        TopPickPortraitCard(card = card)
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
            }
        }

        item(key = "recently_played_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = displayRecent.isNotEmpty()) { showFullHistory = true }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = recentSourceLabel,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "See all",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        if (displayRecent.isEmpty()) {
            item(key = "empty_home") {
                Text(
                    text = "No local audio files found yet.\nGrant storage access or tap ⋮ to rescan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        } else {
            item(key = "recently_played_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = displayRecent,
                        key = { "recent_${it.id}" },
                        contentType = { "recent_square_card" }
                    ) { song ->
                        RecentSquareCard(
                            song = song,
                            musicIconPainter = musicIconPainter,
                            onClick = { onSongClick(song, displayRecent, recentSourceLabel) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopPickPortraitCard(card: TopPickCard) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .width(220.dp)
            .height(286.dp)
            .clip(shape)
            .background(Brush.verticalGradient(card.gradientColors))
            .clickable(onClick = card.onClick)
    ) {
        if (card.artworkUri != null) {
            AsyncImage(
                model = remember(card.artworkUri) {
                    ImageRequest.Builder(context)
                        .data(card.artworkUri)
                        .crossfade(true)
                        .size(440, 560)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.25f),
                        0.45f to Color.Black.copy(alpha = 0.10f),
                        0.72f to Color.Black.copy(alpha = 0.65f),
                        1.0f to Color.Black.copy(alpha = 0.92f)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(AppleBlueDock.copy(alpha = 0.92f))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = card.badge,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = card.subtitle,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = card.title,
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 22.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = card.description,
                color = Color.White.copy(alpha = 0.70f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentSquareCard(
    song: Song,
    musicIconPainter: androidx.compose.ui.graphics.painter.Painter,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .width(148.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = remember(song.albumArtUri) {
                    ImageRequest.Builder(context)
                        .data(song.albumArtUri)
                        .crossfade(true)
                        .size(300, 300)
                        .build()
                },
                contentDescription = null,
                placeholder = musicIconPainter,
                error = musicIconPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = song.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val cardGradients = listOf(
    listOf(Color(0xFF0A3D62), Color(0xFF001122)),
    listOf(Color(0xFF3C1053), Color(0xFF1A0626)),
    listOf(Color(0xFF134E5E), Color(0xFF082026)),
    listOf(Color(0xFF8E2DE2), Color(0xFF2B0A4E))
)
