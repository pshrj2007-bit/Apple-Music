package com.music.cue.org.screens.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.music.cue.org.screens.home.components.SongListItem

@Composable
fun NewScreen(
    recentlyAddedSongs: List<Song>,
    albums: List<GroupedItem>,
    selectedSongId: Long?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onSongClick: (Song, List<Song>, String) -> Unit,
    onOpenAlbum: (HomeTab, String, String) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    val context = LocalContext.current
    val musicIconPainter = rememberVectorPainter(Icons.Default.MusicNote)
    val recentAlbums = remember(recentlyAddedSongs, albums) {
        val orderedNames = recentlyAddedSongs.map { it.album }.distinct().take(12)
        val albumMap = albums.associateBy { it.name }
        orderedNames.mapNotNull { albumMap[it] }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = bottomPadding)
    ) {
        item(key = "new_header") {
            Text(
                text = "New",
                fontSize = 33.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp)
            )
        }

        if (recentAlbums.isNotEmpty()) {
            item(key = "new_albums_header") {
                Text(
                    text = "Recently Added Albums",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            item(key = "new_albums_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = recentAlbums,
                        key = { "new_album_${it.key}" },
                        contentType = { "new_album_card" }
                    ) { album ->
                        Column(
                            modifier = Modifier
                                .width(152.dp)
                                .clickable { onOpenAlbum(HomeTab.Albums, album.name, album.key) }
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
                                    model = remember(album.artworkUri) {
                                        ImageRequest.Builder(context)
                                            .data(album.artworkUri)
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
                                text = album.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = album.subtitle.ifBlank { "${album.songCount} songs" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }

        item(key = "new_songs_header") {
            Text(
                text = "Recently Added Songs",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }

        if (recentlyAddedSongs.isEmpty()) {
            item(key = "new_empty") {
                Text(
                    text = "No recently added local tracks yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        } else {
            val latest = recentlyAddedSongs.take(40)
            itemsIndexed(
                items = latest,
                key = { _, song -> "new_song_${song.id}" },
                contentType = { _, _ -> "song_item" }
            ) { index, song ->
                SongListItem(
                    index = index,
                    song = song,
                    isPlaying = song.id == selectedSongId && isPlaying,
                    musicIconPainter = musicIconPainter,
                    showDivider = index < latest.lastIndex,
                    onClick = { onSongClick(song, latest, "Recently Added") }
                )
            }
        }
    }
}
