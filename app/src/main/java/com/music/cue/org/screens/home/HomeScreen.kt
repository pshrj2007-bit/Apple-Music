package com.music.cue.org.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.music.cue.org.repos.SongRepos
import com.music.cue.org.screens.home.components.AlphabetStrip
import com.music.cue.org.screens.home.components.GroupListItem
import com.music.cue.org.screens.home.components.LetterOverlay
import com.music.cue.org.screens.home.components.SongListItem
import com.music.cue.org.ui.components.NavigationBar
import com.music.cue.org.utils.UserPrefs
import kotlinx.coroutines.launch

import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.music.cue.org.ui.theme.CueIcons

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    context: android.content.Context = LocalContext.current,
    viewModel: HomeScreenViewModel = viewModel(
        factory = HomeScreenViewModelFactory(SongRepos(context), UserPrefs(context))
    ),
    onSongClick: () -> Unit = {}
) {
    val songs by viewModel.songs.collectAsState()
    val songsTab by viewModel.songsTab.collectAsState()
    val artistsTab by viewModel.artistsTab.collectAsState()
    val albumsTab by viewModel.albumsTab.collectAsState()
    val foldersTab by viewModel.foldersTab.collectAsState()
    val playlistsTab by viewModel.playlistsTab.collectAsState()

    val selectedGroup by viewModel.selectedGroup.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val alphabetMap by viewModel.alphabetMap.collectAsState()

    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedSongIds by viewModel.selectedSongIds.collectAsState()

    val selectedSong by viewModel.selectedSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    var showPlaylistDialog by remember { mutableStateOf(false) }

    val tabs = remember { HomeTab.entries }
    val pagerState = rememberPagerState(initialPage = tabs.indexOf(selectedTab)) { tabs.size }

    // Maintain separate scroll states for each tab
    val tabStates = remember { List(tabs.size) { androidx.compose.foundation.lazy.LazyListState() } }
    val coroutineScope = rememberCoroutineScope()

    // Sync Pager with selectedTab
    LaunchedEffect(selectedTab) {
        val index = tabs.indexOf(selectedTab)
        if (index >= 0 && index != pagerState.currentPage) {
            pagerState.animateScrollToPage(index)
        }
    }

    // Sync selectedTab with Pager
    LaunchedEffect(pagerState.currentPage) {
        val tab = tabs[pagerState.currentPage]
        if (tab != selectedTab) {
            viewModel.onTabSelected(tab)
        }
    }

    BackHandler(enabled = selectedGroup != null || isSelectionMode) {
        viewModel.navigateBack()
    }

    val selectedLetterState = remember { mutableStateOf<Char?>(null) }
    val alphabet = remember { ('A'..'Z').toList() + '#' }
    var columnHeight by remember { mutableIntStateOf(0) }

    // Optimization: Use current list state for scrolling
    val currentListState = tabStates[pagerState.currentPage]

    val updateScroll: (Float) -> Unit = remember(columnHeight, alphabet, currentListState) {
        { y ->
            if (columnHeight > 0) {
                val index = (y / columnHeight * alphabet.size).toInt().coerceIn(0, alphabet.size - 1)
                val char = alphabet[index]
                if (selectedLetterState.value != char) {
                    selectedLetterState.value = char
                    viewModel.alphabetMap.value[char]?.let { targetIndex ->
                        coroutineScope.launch {
                            currentListState.scrollToItem(targetIndex)
                        }
                    }
                }
            }
        }
    }

    // Hoist Painters to avoid per-item recreation
    val musicIconPainter = rememberVectorPainter(Icons.Default.MusicNote)
    val personIconPainter = rememberVectorPainter(Icons.Default.Person)
    val folderIconPainter = rememberVectorPainter(Icons.Default.Folder)
    val playlistIconPainter = rememberVectorPainter(Icons.AutoMirrored.Filled.QueueMusic)

    val allDisplayedSelected = songs.isNotEmpty() && selectedSongIds.containsAll(songs.map { it.id })

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            when {
                isSelectionMode -> {
                    SelectionHeader(
                        selectedCount = selectedSongIds.size,
                        allSelected = allDisplayedSelected,
                        onSelectAllToggle = { viewModel.selectAllDisplayed() },
                        onClose = { viewModel.clearSelection() }
                    )
                }
                selectedGroup == null -> {
                    NavigationBar(
                        selectedTab = selectedTab,
                        onTabSelected = { tab ->
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(tabs.indexOf(tab))
                            }
                        }
                    )
                }
                else -> {
                    Header(title = selectedGroup ?: "", onBack = { viewModel.navigateBack() })
                }
            }

            if (selectedGroup == null) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f),
                    beyondViewportPageCount = 1,
                    userScrollEnabled = !isSelectionMode
                ) { pageIndex ->
                    val currentTab = tabs[pageIndex]
                    if (currentTab == HomeTab.Playlists && playlistsTab.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No playlists yet.\nLong-press songs in Songs or Folders to create one.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = tabStates[pageIndex],
                            contentPadding = PaddingValues(
                                bottom = if (isSelectionMode) 144.dp else 0.dp
                            )
                        ) {
                            when (currentTab) {
                                HomeTab.Songs -> {
                                    itemsIndexed(
                                        items = songsTab,
                                        key = { _, song -> song.id },
                                        contentType = { _, _ -> "song_item" }
                                    ) { index, song ->
                                        SongListItem(
                                            index = index,
                                            song = song,
                                            isPlaying = song.id == selectedSong?.id && isPlaying,
                                            musicIconPainter = musicIconPainter,
                                            isSelectionMode = isSelectionMode,
                                            isSelected = song.id in selectedSongIds,
                                            onLongClick = { viewModel.enterSelectionMode(song.id) },
                                            onClick = {
                                                if (isSelectionMode) {
                                                    viewModel.toggleSongSelection(song.id)
                                                } else {
                                                    viewModel.onSongSelected(song)
                                                    onSongClick()
                                                }
                                            }
                                        )
                                    }
                                }
                                HomeTab.Artists -> {
                                    itemsIndexed(
                                        items = artistsTab,
                                        key = { _, item -> item.key },
                                        contentType = { _, _ -> "group_item" }
                                    ) { index, item ->
                                        GroupListItem(
                                            index = index,
                                            item = item,
                                            tab = currentTab,
                                            personIconPainter = personIconPainter,
                                            folderIconPainter = folderIconPainter,
                                            musicIconPainter = musicIconPainter,
                                            onClick = { viewModel.onGroupSelected(item.name, item.key) }
                                        )
                                    }
                                }
                                HomeTab.Albums -> {
                                    itemsIndexed(
                                        items = albumsTab,
                                        key = { _, item -> item.key },
                                        contentType = { _, _ -> "group_item" }
                                    ) { index, item ->
                                        GroupListItem(
                                            index = index,
                                            item = item,
                                            tab = currentTab,
                                            personIconPainter = personIconPainter,
                                            folderIconPainter = folderIconPainter,
                                            musicIconPainter = musicIconPainter,
                                            onClick = { viewModel.onGroupSelected(item.name, item.key) }
                                        )
                                    }
                                }
                                HomeTab.Folders -> {
                                    itemsIndexed(
                                        items = foldersTab,
                                        key = { _, item -> item.key },
                                        contentType = { _, _ -> "group_item" }
                                    ) { index, item ->
                                        GroupListItem(
                                            index = index,
                                            item = item,
                                            tab = currentTab,
                                            personIconPainter = personIconPainter,
                                            folderIconPainter = folderIconPainter,
                                            musicIconPainter = musicIconPainter,
                                            onClick = { viewModel.onGroupSelected(item.name, item.key) }
                                        )
                                    }
                                }
                                HomeTab.Playlists -> {
                                    itemsIndexed(
                                        items = playlistsTab,
                                        key = { _, item -> item.key },
                                        contentType = { _, _ -> "group_item" }
                                    ) { index, item ->
                                        GroupListItem(
                                            index = index,
                                            item = item,
                                            tab = currentTab,
                                            personIconPainter = personIconPainter,
                                            folderIconPainter = folderIconPainter,
                                            musicIconPainter = musicIconPainter,
                                            playlistIconPainter = playlistIconPainter,
                                            onDelete = { viewModel.deletePlaylist(item.key) },
                                            onClick = { viewModel.onGroupSelected(item.name, item.key) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val canMultiSelect = selectedTab == HomeTab.Folders
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = currentListState,
                    contentPadding = PaddingValues(
                        bottom = if (isSelectionMode) 144.dp else 0.dp
                    )
                ) {
                    itemsIndexed(
                        items = songs,
                        key = { _, song -> song.id },
                        contentType = { _, _ -> "song_item" }
                    ) { index, song ->
                        SongListItem(
                            index = index,
                            song = song,
                            isPlaying = song.id == selectedSong?.id && isPlaying,
                            musicIconPainter = musicIconPainter,
                            isSelectionMode = isSelectionMode,
                            isSelected = song.id in selectedSongIds,
                            onLongClick = if (canMultiSelect) {
                                { viewModel.enterSelectionMode(song.id) }
                            } else {
                                null
                            },
                            onClick = {
                                if (isSelectionMode) {
                                    viewModel.toggleSongSelection(song.id)
                                } else {
                                    viewModel.onSongSelected(song)
                                    onSongClick()
                                }
                            }
                        )
                    }
                }
            }
        }

        if (!isSelectionMode) {
            AlphabetStrip(
                alphabet = alphabet,
                alphabetMap = alphabetMap,
                onPositionChanged = { columnHeight = it },
                onUpdateScroll = updateScroll,
                onDragFinished = { selectedLetterState.value = null }
            )

            LetterOverlay(selectedLetterState)
        }

        if (isSelectionMode && selectedSongIds.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = { showPlaylistDialog = true },
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = null
                    )
                },
                text = { Text("Add to playlist (${selectedSongIds.size})") },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (selectedSong != null) 88.dp else 24.dp)
            )
        }
    }

    if (showPlaylistDialog) {
        AddToPlaylistDialog(
            playlists = playlistsTab.map { it.name },
            selectedCount = selectedSongIds.size,
            onDismiss = { showPlaylistDialog = false },
            onSelectPlaylist = { name ->
                viewModel.addSelectedToPlaylist(name)
                showPlaylistDialog = false
            },
            onCreatePlaylist = { name ->
                if (viewModel.createPlaylistAndAddSelected(name)) {
                    showPlaylistDialog = false
                }
            }
        )
    }
}

@Composable
private fun Header(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(CueIcons.ArrowBack, contentDescription = "Back")
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SelectionHeader(
    selectedCount: Int,
    allSelected: Boolean,
    onSelectAllToggle: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = "Cancel selection")
        }
        Text(
            text = "$selectedCount selected",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        TextButton(onClick = onSelectAllToggle) {
            Text(if (allSelected) "Clear" else "Select All")
        }
    }
}

@Composable
private fun AddToPlaylistDialog(
    playlists: List<String>,
    selectedCount: Int,
    onDismiss: () -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit
) {
    var newPlaylistName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add $selectedCount songs to playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("New playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onCreatePlaylist(newPlaylistName) },
                    enabled = newPlaylistName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Create & Add")
                }

                if (playlists.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "Existing playlists",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    playlists.forEach { name ->
                        TextButton(
                            onClick = { onSelectPlaylist(name) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = name,
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    HomeScreen()
}
