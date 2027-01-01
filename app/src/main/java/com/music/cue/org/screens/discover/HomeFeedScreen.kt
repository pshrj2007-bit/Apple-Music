package com.music.cue.org.screens.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.luminance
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
import com.music.cue.org.ui.components.hazeGlassPill
import com.music.cue.org.ui.theme.AppleBlueDock
import com.music.cue.org.utils.HomeSectionId
import com.music.cue.org.utils.LocalAppSettings
import com.music.cue.org.utils.rememberHapticsManager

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

private enum class HomeCategoryChip(val label: String) {
    All("All"),
    Lossless("Lossless"),
    Playlists("Playlists"),
    Albums("Albums"),
    Folders("Folders")
}

@OptIn(ExperimentalMaterial3Api::class)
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
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    isRefreshing: Boolean = false,
    listState: LazyListState = rememberLazyListState()
) {
    val appSettings = LocalAppSettings.current
    val haptics = rememberHapticsManager()
    var showFullHistory by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var selectedChip by remember { mutableStateOf(HomeCategoryChip.All) }
    val musicIconPainter = rememberVectorPainter(Icons.Default.MusicNote)

    val filteredSongs = remember(allSongs, selectedChip) {
        when (selectedChip) {
            HomeCategoryChip.Lossless -> allSongs.filter { it.isLossless }
            else -> allSongs
        }
    }

    val displayRecent = remember(recentlyPlayed, recentlyAdded, filteredSongs, selectedChip) {
        val base = when {
            recentlyPlayed.isNotEmpty() -> recentlyPlayed
            recentlyAdded.isNotEmpty() -> recentlyAdded
            else -> allSongs
        }
        val filtered = if (selectedChip == HomeCategoryChip.Lossless) {
            base.filter { it.isLossless }
        } else {
            base
        }
        filtered.take(20)
    }
    val recentSourceLabel = if (recentlyPlayed.isNotEmpty()) "Recently Played" else "Recently Added"

    // Speed Dial ("Listen Again") driven by local recently-played history with graceful fallback to recently added
    val speedDialSongs = remember(recentlyPlayed, recentlyAdded, allSongs, selectedChip) {
        val source = when {
            recentlyPlayed.isNotEmpty() -> recentlyPlayed
            recentlyAdded.isNotEmpty() -> recentlyAdded
            else -> allSongs
        }
        val filtered = if (selectedChip == HomeCategoryChip.Lossless) {
            source.filter { it.isLossless }
        } else {
            source
        }
        filtered.take(6)
    }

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
                IconButton(
                    onClick = {
                        haptics.tap()
                        showFullHistory = false
                    }
                ) {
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
                    IconButton(
                        onClick = {
                            haptics.tap()
                            onShuffleMix(displayRecent, recentSourceLabel)
                        }
                    ) {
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
                        onClick = {
                            haptics.tap()
                            onSongClick(song, displayRecent, recentSourceLabel)
                        }
                    )
                }
            }
        }
        return
    }

    val topPicks = remember(allSongs, playlists, folders, albums, selectedChip) {
        buildList {
            if (selectedChip == HomeCategoryChip.All || selectedChip == HomeCategoryChip.Lossless) {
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
            }
            if (selectedChip == HomeCategoryChip.All && allSongs.isNotEmpty()) {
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
            if (selectedChip == HomeCategoryChip.All || selectedChip == HomeCategoryChip.Playlists) {
                playlists.take(if (selectedChip == HomeCategoryChip.Playlists) 10 else 4).forEachIndexed { idx, playlist ->
                    add(
                        TopPickCard(
                            id = "pl_${playlist.key}",
                            badge = if (playlist.isPinned) "PINNED" else "PLAYLIST",
                            subtitle = "Local Playlist",
                            title = playlist.name,
                            description = "${playlist.songCount} songs",
                            artworkUri = playlist.artworkUri,
                            gradientColors = cardGradients[(idx + 1) % cardGradients.size],
                            onClick = { onOpenGroup(HomeTab.Playlists, playlist.name, playlist.key) }
                        )
                    )
                }
            }
            if (selectedChip == HomeCategoryChip.All || selectedChip == HomeCategoryChip.Folders) {
                folders.sortedByDescending { it.songCount }
                    .take(if (selectedChip == HomeCategoryChip.Folders) 10 else 4)
                    .forEachIndexed { idx, folder ->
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
            }
            if (selectedChip == HomeCategoryChip.All || selectedChip == HomeCategoryChip.Albums) {
                albums.take(if (selectedChip == HomeCategoryChip.Albums) 10 else 4).forEachIndexed { idx, album ->
                    add(
                        TopPickCard(
                            id = "album_${album.key}",
                            badge = "ALBUM",
                            subtitle = album.subtitle.ifBlank { "Local Album" },
                            title = album.name,
                            description = if (album.year > 0) "${album.songCount} songs • ${album.year}" else "${album.songCount} songs",
                            artworkUri = album.artworkUri,
                            gradientColors = cardGradients[(idx + 3) % cardGradients.size],
                            onClick = { onOpenGroup(HomeTab.Albums, album.name, album.key) }
                        )
                    )
                }
            }
        }
    }

    val visibleSections = remember(appSettings.homeSectionOrder, appSettings.hiddenHomeSections) {
        val base = appSettings.homeSectionOrder.distinct() +
            HomeSectionId.entries.filter { it !in appSettings.homeSectionOrder }
        base.filter { it !in appSettings.hiddenHomeSections }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            haptics.tap()
            onRescanLibrary()
        },
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding)
        ) {
            item(key = "home_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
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
                                .hazeGlassPill(
                                    backdrop = com.music.cue.org.ui.components.LocalLiquidGlassBackdrop.current,
                                    cornerRadius = 19.dp,
                                    shape = CircleShape,
                                    tintColor = Color(0xFF141418).copy(alpha = 0.28f)
                                )
                                .clickable {
                                    haptics.tap()
                                    showOverflowMenu = true
                                },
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
                                    haptics.tap()
                                    showOverflowMenu = false
                                    onOpenSettings()
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Rescan Library") },
                                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                onClick = {
                                    haptics.tap()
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
                                        haptics.tap()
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
                                        haptics.tap()
                                        showOverflowMenu = false
                                        onSelectThemeMode(mode)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Pill-shaped category chips matching Library styling
            item(key = "home_chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = HomeCategoryChip.entries,
                        key = { "chip_${it.name}" }
                    ) { chip ->
                        HomePillChip(
                            label = chip.label,
                            selected = selectedChip == chip,
                            onClick = {
                                haptics.tap()
                                selectedChip = chip
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            visibleSections.forEach { section ->
                when (section) {
                    HomeSectionId.SPEED_DIAL -> {
                        if (speedDialSongs.isNotEmpty() && selectedChip != HomeCategoryChip.Playlists && selectedChip != HomeCategoryChip.Folders) {
                            item(key = "speed_dial_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (recentlyPlayed.isNotEmpty()) "Listen Again" else "Quick Play",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            item(key = "speed_dial_grid") {
                                SpeedDialGrid(
                                    songs = speedDialSongs,
                                    selectedSongId = selectedSongId,
                                    isPlaying = isPlaying,
                                    musicIconPainter = musicIconPainter,
                                    onSongClick = { song ->
                                        haptics.tap()
                                        onSongClick(song, speedDialSongs, if (recentlyPlayed.isNotEmpty()) "Listen Again" else "Quick Play")
                                    }
                                )
                                Spacer(modifier = Modifier.height(18.dp))
                            }
                        }
                    }

                    HomeSectionId.TOP_PICKS -> {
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
                                        TopPickPortraitCard(
                                            card = card,
                                            onClick = {
                                                haptics.tap()
                                                card.onClick()
                                            }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(22.dp))
                            }
                        }
                    }

                    HomeSectionId.RECENT -> {
                        item(key = "recently_played_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = displayRecent.isNotEmpty()) {
                                        haptics.tap()
                                        showFullHistory = true
                                    }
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
                                    text = "No local audio files found yet.\nPull down to rescan your library.",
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
                                            onClick = {
                                                haptics.tap()
                                                onSongClick(song, displayRecent, recentSourceLabel)
                                            }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                        }
                    }
                }
            }

            if (allSongs.isEmpty() && visibleSections.isEmpty()) {
                item(key = "empty_all_hidden") {
                    Text(
                        text = "All Home sections are hidden. Open Settings → Appearance to customize Home.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomePillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bgColor = when {
        selected -> AppleBlueDock
        isDark -> Color.White.copy(alpha = 0.09f)
        else -> Color.Black.copy(alpha = 0.06f)
    }
    val textColor = when {
        selected -> Color.White
        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f)
    }
    val borderColor = if (selected) {
        AppleBlueDock.copy(alpha = 0.5f)
    } else if (isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 0.75.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun SpeedDialGrid(
    songs: List<Song>,
    selectedSongId: Long?,
    isPlaying: Boolean,
    musicIconPainter: androidx.compose.ui.graphics.painter.Painter,
    onSongClick: (Song) -> Unit
) {
    val rows = remember(songs) { songs.chunked(2) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { rowSongs ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowSongs.forEach { song ->
                    SpeedDialTile(
                        song = song,
                        isActive = song.id == selectedSongId && isPlaying,
                        musicIconPainter = musicIconPainter,
                        onClick = { onSongClick(song) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowSongs.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SpeedDialTile(
    song: Song,
    isActive: Boolean,
    musicIconPainter: androidx.compose.ui.graphics.painter.Painter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bgColor = when {
        isActive -> AppleBlueDock.copy(alpha = 0.22f)
        isDark -> Color.White.copy(alpha = 0.08f)
        else -> Color.Black.copy(alpha = 0.05f)
    }

    Row(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = remember(song.albumArtUri) {
                    ImageRequest.Builder(context)
                        .data(song.albumArtUri)
                        .crossfade(true)
                        .size(160, 160)
                        .build()
                },
                contentDescription = null,
                placeholder = musicIconPainter,
                error = musicIconPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp
                ),
                color = if (isActive) AppleBlueDock else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TopPickPortraitCard(
    card: TopPickCard,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .width(220.dp)
            .height(286.dp)
            .clip(shape)
            .background(Brush.verticalGradient(card.gradientColors))
            .clickable(onClick = onClick)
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
