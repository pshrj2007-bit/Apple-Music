package com.music.cue.org.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.music.cue.org.repos.SongRepos
import com.music.cue.org.screens.home.components.GroupListItem
import com.music.cue.org.screens.home.components.SongListItem
import com.music.cue.org.ui.components.DockLayoutDefaults
import com.music.cue.org.ui.components.LiquidGlassSurface
import com.music.cue.org.ui.components.NavigationBar
import com.music.cue.org.ui.theme.CueIcons
import com.music.cue.org.utils.UserPrefs
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    context: android.content.Context = LocalContext.current,
    viewModel: HomeScreenViewModel = viewModel(
        factory = HomeScreenViewModelFactory(SongRepos(context), UserPrefs(context))
    ),
    onSongClick: () -> Unit = {},
    onOpenSettings: () -> Unit
) {
    val songs by viewModel.songs.collectAsState()
    val songsTab by viewModel.songsTab.collectAsState()
    val artistsTab by viewModel.artistsTab.collectAsState()
    val albumsTab by viewModel.albumsTab.collectAsState()
    val foldersTab by viewModel.foldersTab.collectAsState()
    val playlistsTab by viewModel.playlistsTab.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    val selectedGroup by viewModel.selectedGroup.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()

    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedSongIds by viewModel.selectedSongIds.collectAsState()

    val selectedSong by viewModel.selectedSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    var showPlaylistDialog by remember { mutableStateOf(false) }

    val tabs = remember { HomeTab.entries }
    val pagerState = rememberPagerState(initialPage = tabs.indexOf(selectedTab).coerceAtLeast(0)) { tabs.size }

    val tabStates = remember { List(tabs.size) { androidx.compose.foundation.lazy.LazyListState() } }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(selectedTab) {
        val index = tabs.indexOf(selectedTab)
        if (index >= 0 && index != pagerState.currentPage) {
            pagerState.animateScrollToPage(index)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        val tab = tabs[pagerState.currentPage]
        if (tab != selectedTab) {
            viewModel.onTabSelected(tab)
        }
    }

    BackHandler(enabled = selectedGroup != null || isSelectionMode) {
        viewModel.navigateBack()
    }

    val currentListState = tabStates[pagerState.currentPage]

    val musicIconPainter = rememberVectorPainter(Icons.Default.MusicNote)
    val personIconPainter = rememberVectorPainter(Icons.Default.Person)
    val folderIconPainter = rememberVectorPainter(Icons.Default.Folder)
    val playlistIconPainter = rememberVectorPainter(Icons.AutoMirrored.Filled.QueueMusic)

    val allDisplayedSelected = songs.isNotEmpty() && selectedSongIds.containsAll(songs.map { it.id })

    val hasMiniPlayer = selectedSong != null
    val listBottomPadding = DockLayoutDefaults.listBottomPadding(
        hasMiniPlayer = hasMiniPlayer,
        isSelectionMode = isSelectionMode
    )
    val fabBottomPadding = if (hasMiniPlayer) {
        DockLayoutDefaults.MiniPlayerBottomOffset + DockLayoutDefaults.MiniPlayerHeight + 12.dp
    } else {
        DockLayoutDefaults.DockHeight + DockLayoutDefaults.DockBottomMargin + 12.dp
    }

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
                    LibraryHeader(onOpenSettings = onOpenSettings)
                    LiquidGlassSearchPill(
                        query = searchQuery,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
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
                    val appSettings = com.music.cue.org.utils.LocalAppSettings.current
                    val groupArt = songs.firstOrNull { it.albumArtUri != null }?.albumArtUri
                    if (appSettings.fullScreenAlbumCover && groupArt != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        ) {
                            coil.compose.AsyncImage(
                                model = groupArt,
                                contentDescription = null,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            0.0f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.25f),
                                            1.0f to MaterialTheme.colorScheme.background
                                        )
                                    )
                            )
                            Header(title = selectedGroup ?: "", onBack = { viewModel.navigateBack() })
                        }
                    } else {
                        Header(title = selectedGroup ?: "", onBack = { viewModel.navigateBack() })
                    }
                    LiquidGlassSearchPill(
                        query = searchQuery,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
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
                    val pageIsEmpty = when (currentTab) {
                        HomeTab.Songs -> songsTab.isEmpty()
                        HomeTab.Folders -> foldersTab.isEmpty()
                        HomeTab.Playlists -> playlistsTab.isEmpty()
                        HomeTab.Albums -> albumsTab.isEmpty()
                        HomeTab.Artists -> artistsTab.isEmpty()
                    }

                    when {
                        searchQuery.isNotBlank() && pageIsEmpty -> {
                            EmptyStateMessage(
                                message = "No results for \"${searchQuery.trim()}\"",
                                bottomPadding = listBottomPadding
                            )
                        }
                        currentTab == HomeTab.Playlists && playlistsTab.isEmpty() -> {
                            EmptyStateMessage(
                                message = "No playlists yet.\nLong-press songs in Songs or Folders to create one.",
                                bottomPadding = listBottomPadding
                            )
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                state = tabStates[pageIndex],
                                contentPadding = PaddingValues(bottom = listBottomPadding)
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
                                                showDivider = index < songsTab.lastIndex,
                                                onLongClick = { viewModel.enterSelectionMode(song.id) },
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        viewModel.toggleSongSelection(song.id)
                                                    } else {
                                                        viewModel.onSongSelected(song, customQueue = songsTab, sourceLabel = "Library")
                                                        onSongClick()
                                                    }
                                                }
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
                                                showDivider = index < foldersTab.lastIndex,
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
                                                showDivider = index < playlistsTab.lastIndex,
                                                onDelete = { viewModel.deletePlaylist(item.key) },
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
                                                showDivider = index < albumsTab.lastIndex,
                                                onClick = { viewModel.onGroupSelected(item.name, item.key) }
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
                                                showDivider = index < artistsTab.lastIndex,
                                                onClick = { viewModel.onGroupSelected(item.name, item.key) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val canMultiSelect = selectedTab == HomeTab.Folders
                if (searchQuery.isNotBlank() && songs.isEmpty()) {
                    EmptyStateMessage(
                        message = "No results for \"${searchQuery.trim()}\"",
                        bottomPadding = listBottomPadding
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = currentListState,
                        contentPadding = PaddingValues(bottom = listBottomPadding)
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
                                showDivider = index < songs.lastIndex,
                                onLongClick = if (canMultiSelect) {
                                    { viewModel.enterSelectionMode(song.id) }
                                } else {
                                    null
                                },
                                onClick = {
                                    if (isSelectionMode) {
                                        viewModel.toggleSongSelection(song.id)
                                    } else {
                                        viewModel.onSongSelected(
                                            song,
                                            customQueue = songs,
                                            sourceLabel = selectedGroup ?: "Library"
                                        )
                                        onSongClick()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (isSelectionMode && selectedSongIds.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = { showPlaylistDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = null
                    )
                },
                text = { Text("Add to playlist (${selectedSongIds.size})") },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = fabBottomPadding)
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
private fun LibraryHeader(onOpenSettings: () -> Unit) {
    var showMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Library",
            fontSize = 33.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Library menu",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Settings") },
                    leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onOpenSettings()
                    }
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassSearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        modifier = modifier.height(44.dp),
        shape = androidx.compose.foundation.shape.CircleShape,
        shadowElevation = 2.dp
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
                        text = "Search songs, folders, playlists",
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
}

@Composable
private fun EmptyStateMessage(
    message: String,
    bottomPadding: androidx.compose.ui.unit.Dp
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(24.dp)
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
            Icon(
                CueIcons.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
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
            Icon(
                Icons.Default.Close,
                contentDescription = "Cancel selection",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            text = "$selectedCount selected",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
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
    HomeScreen(onOpenSettings = {})
}
