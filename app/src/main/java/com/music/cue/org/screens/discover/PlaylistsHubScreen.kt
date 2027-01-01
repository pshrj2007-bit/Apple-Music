package com.music.cue.org.screens.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.cue.org.data.Song
import com.music.cue.org.screens.home.GroupedItem
import com.music.cue.org.screens.home.HomeTab
import com.music.cue.org.screens.home.components.GroupListItem
import com.music.cue.org.ui.components.hazeGlassPill

@Composable
fun PlaylistsHubScreen(
    allSongs: List<Song>,
    favoriteIds: Set<Long>,
    playlists: List<GroupedItem>,
    bottomPadding: Dp,
    onShuffleMix: (List<Song>, String) -> Unit,
    onOpenPlaylist: (HomeTab, String, String) -> Unit,
    onCreatePlaylist: (String) -> Boolean,
    onDeletePlaylist: (String) -> Unit,
    modifier: Modifier = Modifier,
    onTogglePinPlaylist: ((String) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState()
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    val musicIconPainter = rememberVectorPainter(Icons.Default.MusicNote)
    val personIconPainter = rememberVectorPainter(Icons.Default.Person)
    val folderIconPainter = rememberVectorPainter(Icons.Default.Folder)
    val playlistIconPainter = rememberVectorPainter(Icons.AutoMirrored.Filled.QueueMusic)

    val losslessSongs = remember(allSongs) { allSongs.filter { it.isLossless } }
    val favoriteSongs = remember(allSongs, favoriteIds) { allSongs.filter { it.id in favoriteIds } }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = bottomPadding)
    ) {
        item(key = "pl_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Playlists",
                    fontSize = 33.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .hazeGlassPill(
                            backdrop = com.music.cue.org.ui.components.LocalLiquidGlassBackdrop.current,
                            cornerRadius = 19.dp,
                            tintColor = Color(0xFF141418).copy(alpha = 0.28f)
                        )
                        .clickable { showCreateDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "New playlist",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        item(key = "quick_mixes_header") {
            Text(
                text = "Quick Mixes",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }

        item(key = "quick_mixes_grid") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickMixTile(
                        title = "All Songs",
                        subtitle = "${allSongs.size} tracks",
                        icon = Icons.Default.Shuffle,
                        colors = listOf(Color(0xFF0A84FF), Color(0xFF003B7A)),
                        enabled = allSongs.isNotEmpty(),
                        onClick = { onShuffleMix(allSongs, "Library") },
                        modifier = Modifier.weight(1f)
                    )
                    QuickMixTile(
                        title = "Lossless",
                        subtitle = "${losslessSongs.size} tracks",
                        icon = Icons.Default.GraphicEq,
                        colors = listOf(Color(0xFF0061A4), Color(0xFF001F3F)),
                        enabled = losslessSongs.isNotEmpty(),
                        onClick = { onShuffleMix(losslessSongs, "Lossless") },
                        modifier = Modifier.weight(1f)
                    )
                }
                QuickMixTile(
                    title = "Favorites",
                    subtitle = "${favoriteSongs.size} starred tracks",
                    icon = Icons.Default.Star,
                    colors = listOf(Color(0xFFFF9F0A), Color(0xFF7A3E00)),
                    enabled = favoriteSongs.isNotEmpty(),
                    onClick = { onShuffleMix(favoriteSongs, "Favorites") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        item(key = "my_playlists_header") {
            Text(
                text = "Your Playlists",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }

        if (playlists.isEmpty()) {
            item(key = "empty_playlists") {
                Text(
                    text = "No playlists yet. Tap + above or long-press songs in Library to create one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        } else {
            itemsIndexed(
                items = playlists,
                key = { _, item -> "hub_pl_${item.key}" },
                contentType = { _, _ -> "group_item" }
            ) { index, item ->
                GroupListItem(
                    index = index,
                    item = item,
                    tab = HomeTab.Playlists,
                    personIconPainter = personIconPainter,
                    folderIconPainter = folderIconPainter,
                    musicIconPainter = musicIconPainter,
                    playlistIconPainter = playlistIconPainter,
                    showDivider = index < playlists.lastIndex,
                    onTogglePin = onTogglePinPlaylist?.let { cb -> { cb(item.key) } },
                    onDelete = { onDeletePlaylist(item.key) },
                    onClick = { onOpenPlaylist(HomeTab.Playlists, item.name, item.key) }
                )
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onCreatePlaylist(name)) {
                            showCreateDialog = false
                        }
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun QuickMixTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    colors: List<Color>,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(78.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = if (enabled) colors else colors.map { it.copy(alpha = 0.45f) }
                )
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
