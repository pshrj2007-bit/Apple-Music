package com.music.cue.org.screens.discover

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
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
import com.music.cue.org.screens.home.components.SongListItem
import com.music.cue.org.ui.components.LiquidGlassSurface

@Composable
fun SearchScreen(
    query: String,
    songs: List<Song>,
    folders: List<GroupedItem>,
    playlists: List<GroupedItem>,
    albums: List<GroupedItem>,
    artists: List<GroupedItem>,
    selectedSongId: Long?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onQueryChange: (String) -> Unit,
    onSongClick: (Song, List<Song>, String) -> Unit,
    onOpenGroup: (HomeTab, String, String) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    val musicIconPainter = rememberVectorPainter(Icons.Default.MusicNote)
    val personIconPainter = rememberVectorPainter(Icons.Default.Person)
    val folderIconPainter = rememberVectorPainter(Icons.Default.Folder)
    val playlistIconPainter = rememberVectorPainter(Icons.AutoMirrored.Filled.QueueMusic)

    val hasQuery = query.isNotBlank()
    val noResults = hasQuery &&
        songs.isEmpty() &&
        folders.isEmpty() &&
        playlists.isEmpty() &&
        albums.isEmpty() &&
        artists.isEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Text(
            text = "Search",
            fontSize = 33.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)
        )

        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .height(46.dp),
            cornerRadius = 23.dp,
            shadowElevation = 2.dp,
            useBackdropBlur = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Songs, Albums, Artists, Folders",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        when {
            !hasQuery -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Search your offline music library\nby song, artist, album, folder, or playlist.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
            noResults -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No results for \"${query.trim()}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding)
                ) {
                    if (songs.isNotEmpty()) {
                        val shownSongs = songs.take(25)
                        item(key = "sec_songs") { SearchSectionHeader("Songs") }
                        itemsIndexed(
                            items = shownSongs,
                            key = { _, s -> "sr_song_${s.id}" },
                            contentType = { _, _ -> "song_item" }
                        ) { idx, song ->
                            SongListItem(
                                index = idx,
                                song = song,
                                isPlaying = song.id == selectedSongId && isPlaying,
                                musicIconPainter = musicIconPainter,
                                showDivider = idx < shownSongs.lastIndex,
                                onClick = { onSongClick(song, songs, "Search") }
                            )
                        }
                    }
                    if (playlists.isNotEmpty()) {
                        item(key = "sec_playlists") { SearchSectionHeader("Playlists") }
                        itemsIndexed(
                            items = playlists,
                            key = { _, g -> "sr_pl_${g.key}" },
                            contentType = { _, _ -> "group_item" }
                        ) { idx, item ->
                            GroupListItem(
                                index = idx,
                                item = item,
                                tab = HomeTab.Playlists,
                                personIconPainter = personIconPainter,
                                folderIconPainter = folderIconPainter,
                                musicIconPainter = musicIconPainter,
                                playlistIconPainter = playlistIconPainter,
                                showDivider = idx < playlists.lastIndex,
                                onClick = { onOpenGroup(HomeTab.Playlists, item.name, item.key) }
                            )
                        }
                    }
                    if (folders.isNotEmpty()) {
                        item(key = "sec_folders") { SearchSectionHeader("Folders") }
                        itemsIndexed(
                            items = folders,
                            key = { _, g -> "sr_folder_${g.key}" },
                            contentType = { _, _ -> "group_item" }
                        ) { idx, item ->
                            GroupListItem(
                                index = idx,
                                item = item,
                                tab = HomeTab.Folders,
                                personIconPainter = personIconPainter,
                                folderIconPainter = folderIconPainter,
                                musicIconPainter = musicIconPainter,
                                showDivider = idx < folders.lastIndex,
                                onClick = { onOpenGroup(HomeTab.Folders, item.name, item.key) }
                            )
                        }
                    }
                    if (albums.isNotEmpty()) {
                        item(key = "sec_albums") { SearchSectionHeader("Albums") }
                        itemsIndexed(
                            items = albums,
                            key = { _, g -> "sr_album_${g.key}" },
                            contentType = { _, _ -> "group_item" }
                        ) { idx, item ->
                            GroupListItem(
                                index = idx,
                                item = item,
                                tab = HomeTab.Albums,
                                personIconPainter = personIconPainter,
                                folderIconPainter = folderIconPainter,
                                musicIconPainter = musicIconPainter,
                                showDivider = idx < albums.lastIndex,
                                onClick = { onOpenGroup(HomeTab.Albums, item.name, item.key) }
                            )
                        }
                    }
                    if (artists.isNotEmpty()) {
                        item(key = "sec_artists") { SearchSectionHeader("Artists") }
                        itemsIndexed(
                            items = artists,
                            key = { _, g -> "sr_artist_${g.key}" },
                            contentType = { _, _ -> "group_item" }
                        ) { idx, item ->
                            GroupListItem(
                                index = idx,
                                item = item,
                                tab = HomeTab.Artists,
                                personIconPainter = personIconPainter,
                                folderIconPainter = folderIconPainter,
                                musicIconPainter = musicIconPainter,
                                showDivider = idx < artists.lastIndex,
                                onClick = { onOpenGroup(HomeTab.Artists, item.name, item.key) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)
    )
}
