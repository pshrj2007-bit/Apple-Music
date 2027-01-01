package com.music.cue.org.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.music.cue.org.data.Song
import com.music.cue.org.repos.SongRepos
import com.music.cue.org.screens.home.components.GroupListItem
import com.music.cue.org.screens.home.components.SongListItem
import com.music.cue.org.ui.components.DockLayoutDefaults
import com.music.cue.org.ui.components.LiquidGlassSurface
import com.music.cue.org.ui.components.NavigationBar
import com.music.cue.org.ui.theme.AppleBlueDock
import com.music.cue.org.ui.theme.CueIcons
import com.music.cue.org.ui.theme.rememberArtworkAccentTint
import com.music.cue.org.utils.LocalAppSettings
import com.music.cue.org.utils.UserPrefs
import com.music.cue.org.utils.rememberHapticsManager
import kotlinx.coroutines.launch

private enum class GroupSortMode(val label: String) {
    Name("Name"),
    SongCount("Track Count"),
    Year("Release Year")
}

private enum class ShowAllMode {
    None, Playlists, Albums
}

private val MULTI_ARTIST_SPLIT_REGEX = Regex(
    "\\s*(?:,|;|&|\\bfeat\\.?\\b|\\bft\\.?\\b)\\s*",
    RegexOption.IGNORE_CASE
)

private fun splitDistinctArtists(rawArtist: String): List<String> {
    if (rawArtist.isBlank()) return emptyList()
    val seen = mutableSetOf<String>()
    val result = mutableListOf<String>()
    MULTI_ARTIST_SPLIT_REGEX.split(rawArtist).forEach { part ->
        val cleaned = part.trim()
        if (cleaned.isNotEmpty() && seen.add(cleaned.lowercase())) {
            result.add(cleaned)
        }
    }
    return result
}

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    context: android.content.Context = LocalContext.current,
    viewModel: HomeScreenViewModel = viewModel(
        factory = HomeScreenViewModelFactory(SongRepos(context), UserPrefs(context))
    ),
    onSongClick: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenReplay: () -> Unit = {},
    replaySnapshot: com.music.cue.org.utils.ReplaySnapshot? = null,
    isRefreshing: Boolean = false
) {
    val songs by viewModel.songs.collectAsState()
    val songsTab by viewModel.songsTab.collectAsState()
    val artistsTab by viewModel.artistsTab.collectAsState()
    val albumsTab by viewModel.albumsTab.collectAsState()
    val foldersTab by viewModel.foldersTab.collectAsState()
    val playlistsTab by viewModel.playlistsTab.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()

    val selectedGroup by viewModel.selectedGroup.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()

    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedSongIds by viewModel.selectedSongIds.collectAsState()

    val selectedSong by viewModel.selectedSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    val haptics = rememberHapticsManager()
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var showAllMode by remember { mutableStateOf(ShowAllMode.None) }
    var isGridView by remember { mutableStateOf(false) }
    var groupSortMode by remember { mutableStateOf(GroupSortMode.Name) }
    var showAllSortMenu by remember { mutableStateOf(false) }
    var showDetailSortMenu by remember { mutableStateOf(false) }
    var multiArtistPickerChoices by remember { mutableStateOf<List<String>?>(null) }

    val tabs = remember { HomeTab.entries }
    val pagerState = rememberPagerState(initialPage = tabs.indexOf(selectedTab).coerceAtLeast(0)) { tabs.size }

    val tabStates = remember { List(tabs.size) { LazyListState() } }
    val showAllListState = remember { LazyListState() }
    val showAllGridState = rememberLazyGridState()
    val detailListState = remember { LazyListState() }
    val coroutineScope = rememberCoroutineScope()

    // Scroll active Library list/grid smoothly back to top when Library tab is re-tapped
    LaunchedEffect(viewModel) {
        viewModel.scrollToTopEvents.collect { tab ->
            if (tab == MainTab.Library) {
                when {
                    selectedGroup != null -> detailListState.animateScrollToItem(0)
                    showAllMode != ShowAllMode.None -> {
                        if (isGridView) {
                            showAllGridState.animateScrollToItem(0)
                        } else {
                            showAllListState.animateScrollToItem(0)
                        }
                    }
                    else -> tabStates.getOrNull(pagerState.currentPage)?.animateScrollToItem(0)
                }
            }
        }
    }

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

    BackHandler(enabled = selectedGroup != null || isSelectionMode || showAllMode != ShowAllMode.None) {
        when {
            isSelectionMode -> viewModel.clearSelection()
            selectedGroup != null -> viewModel.navigateBack()
            showAllMode != ShowAllMode.None -> showAllMode = ShowAllMode.None
        }
    }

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

    val openArtistOrPicker: (Song) -> Unit = { song ->
        val artists = splitDistinctArtists(song.artist)
        when {
            artists.size >= 2 -> multiArtistPickerChoices = artists
            artists.size == 1 -> viewModel.openLibraryGroup(HomeTab.Artists, artists.first(), artists.first())
            else -> viewModel.openLibraryGroup(HomeTab.Artists, song.artist, song.artist)
        }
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

                showAllMode != ShowAllMode.None && selectedGroup == null -> {
                    val isPlaylistsAll = showAllMode == ShowAllMode.Playlists
                    val itemsRaw = if (isPlaylistsAll) playlistsTab else albumsTab
                    val sortedItems = remember(itemsRaw, groupSortMode, isPlaylistsAll) {
                        when (groupSortMode) {
                            GroupSortMode.Name -> itemsRaw.sortedWith(
                                if (isPlaylistsAll) {
                                    compareByDescending<GroupedItem> { it.isPinned }.thenBy { it.name.lowercase() }
                                } else {
                                    compareBy { it.name.lowercase() }
                                }
                            )
                            GroupSortMode.SongCount -> itemsRaw.sortedWith(
                                if (isPlaylistsAll) {
                                    compareByDescending<GroupedItem> { it.isPinned }.thenByDescending { it.songCount }
                                } else {
                                    compareByDescending { it.songCount }
                                }
                            )
                            GroupSortMode.Year -> itemsRaw.sortedWith(
                                compareByDescending<GroupedItem> { it.year }.thenBy { it.name.lowercase() }
                            )
                        }
                    }

                    Header(
                        title = if (isPlaylistsAll) "All Playlists" else "All Albums",
                        onBack = {
                            haptics.tap()
                            showAllMode = ShowAllMode.None
                        }
                    )
                    LiquidGlassSearchPill(
                        query = searchQuery,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    // Single row: sort picker + item count + List/Grid toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                    .clickable {
                                        haptics.tap()
                                        showAllSortMenu = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "Sort",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = groupSortMode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            DropdownMenu(
                                expanded = showAllSortMenu,
                                onDismissRequest = { showAllSortMenu = false }
                            ) {
                                val options = if (isPlaylistsAll) {
                                    listOf(GroupSortMode.Name, GroupSortMode.SongCount)
                                } else {
                                    GroupSortMode.entries
                                }
                                options.forEach { mode ->
                                    val prefix = if (groupSortMode == mode) "✓ " else ""
                                    DropdownMenuItem(
                                        text = { Text("$prefix${mode.label}") },
                                        onClick = {
                                            haptics.tap()
                                            groupSortMode = mode
                                            showAllSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${sortedItems.size} ${if (isPlaylistsAll) "playlists" else "albums"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                haptics.tap()
                                isGridView = !isGridView
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (sortedItems.isEmpty()) {
                        EmptyStateMessage(
                            message = if (searchQuery.isNotBlank()) {
                                "No results for \"${searchQuery.trim()}\""
                            } else {
                                "Nothing here yet."
                            },
                            bottomPadding = listBottomPadding
                        )
                    } else if (isGridView) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            state = showAllGridState,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = listBottomPadding
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            gridItems(
                                items = sortedItems,
                                key = { "grid_${it.key}" }
                            ) { item ->
                                GroupGridCard(
                                    item = item,
                                    isPlaylist = isPlaylistsAll,
                                    musicIconPainter = musicIconPainter,
                                    playlistIconPainter = playlistIconPainter,
                                    onTogglePin = if (isPlaylistsAll) {
                                        { viewModel.togglePinPlaylist(item.key) }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        haptics.tap()
                                        viewModel.onGroupSelected(item.name, item.key)
                                    }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = showAllListState,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(bottom = listBottomPadding)
                        ) {
                            itemsIndexed(
                                items = sortedItems,
                                key = { _, item -> "all_${item.key}" },
                                contentType = { _, _ -> "group_item" }
                            ) { index, item ->
                                GroupListItem(
                                    index = index,
                                    item = item,
                                    tab = if (isPlaylistsAll) HomeTab.Playlists else HomeTab.Albums,
                                    personIconPainter = personIconPainter,
                                    folderIconPainter = folderIconPainter,
                                    musicIconPainter = musicIconPainter,
                                    playlistIconPainter = playlistIconPainter,
                                    showDivider = index < sortedItems.lastIndex,
                                    onTogglePin = if (isPlaylistsAll) {
                                        { viewModel.togglePinPlaylist(item.key) }
                                    } else {
                                        null
                                    },
                                    onDelete = if (isPlaylistsAll) {
                                        { viewModel.deletePlaylist(item.key) }
                                    } else {
                                        null
                                    },
                                    onClick = { viewModel.onGroupSelected(item.name, item.key) }
                                )
                            }
                        }
                    }
                }

                selectedGroup == null -> {
                    val favCount = viewModel.favoriteIds.collectAsState().value.size
                    LibraryHeader(
                        onOpenSettings = onOpenSettings,
                        onOpenHistory = onOpenReplay
                    )
                    if (isRefreshing && songsTab.isEmpty()) {
                        com.music.cue.org.ui.components.SkeletonGridPlaceholder(rows = 2)
                    } else if (replaySnapshot != null) {
                        LibraryStatsCarousel(
                            snapshot = replaySnapshot,
                            onClick = {
                                haptics.tap()
                                onOpenReplay()
                            }
                        )
                    }
                    LibraryShortcutRows(
                        favoritesCount = favCount,
                        localMusicCount = songsTab.size,
                        onOpenFavorites = {
                            haptics.tap()
                            val favSongs = viewModel.allSongs.value.filter { it.id in viewModel.favoriteIds.value }
                            if (favSongs.isNotEmpty()) {
                                viewModel.onSongSelected(favSongs.first(), favSongs, "Favorites")
                            }
                        },
                        onOpenLocalMusic = {
                            haptics.tap()
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(tabs.indexOf(HomeTab.Folders))
                            }
                        }
                    )
                    // Playlists / Albums / Artists quick filter chips + Show more directly under Library title
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            LibraryFilterChip(
                                label = "Playlists",
                                selected = selectedTab == HomeTab.Playlists,
                                onClick = {
                                    haptics.tap()
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(tabs.indexOf(HomeTab.Playlists))
                                    }
                                }
                            )
                        }
                        item {
                            LibraryFilterChip(
                                label = "Albums",
                                selected = selectedTab == HomeTab.Albums,
                                onClick = {
                                    haptics.tap()
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(tabs.indexOf(HomeTab.Albums))
                                    }
                                }
                            )
                        }
                        item {
                            LibraryFilterChip(
                                label = "Artists",
                                selected = selectedTab == HomeTab.Artists,
                                onClick = {
                                    haptics.tap()
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(tabs.indexOf(HomeTab.Artists))
                                    }
                                }
                            )
                        }
                        item {
                            LibraryFilterChip(
                                label = "Show all Playlists",
                                selected = false,
                                onClick = {
                                    haptics.tap()
                                    groupSortMode = GroupSortMode.Name
                                    showAllMode = ShowAllMode.Playlists
                                }
                            )
                        }
                        item {
                            LibraryFilterChip(
                                label = "Show all Albums",
                                selected = false,
                                onClick = {
                                    haptics.tap()
                                    groupSortMode = GroupSortMode.Name
                                    showAllMode = ShowAllMode.Albums
                                }
                            )
                        }
                    }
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
                            haptics.tap()
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(tabs.indexOf(tab))
                            }
                        }
                    )
                }

                else -> {
                    val appSettings = LocalAppSettings.current
                    val groupArt = songs.firstOrNull { it.albumArtUri != null }?.albumArtUri
                    val ambientTint = rememberArtworkAccentTint(
                        artworkUri = groupArt,
                        fallback = MaterialTheme.colorScheme.primary
                    )
                    val isArtistPage = selectedTab == HomeTab.Artists

                    if (isArtistPage) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to ambientTint.copy(alpha = 0.30f),
                                        1.0f to MaterialTheme.colorScheme.background
                                    )
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Header(title = "", onBack = { viewModel.navigateBack() })
                            Box(
                                modifier = Modifier
                                    .size(116.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                if (groupArt != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(groupArt)
                                            .crossfade(true)
                                            .size(320, 320)
                                            .build(),
                                        contentDescription = selectedGroup,
                                        placeholder = personIconPainter,
                                        error = personIconPainter,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        painter = personIconPainter,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(56.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = selectedGroup.orEmpty(),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            Text(
                                text = "${songs.size} songs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    } else if (appSettings.fullScreenAlbumCover && groupArt != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        ) {
                            AsyncImage(
                                model = groupArt,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Black.copy(alpha = 0.25f),
                                            1.0f to MaterialTheme.colorScheme.background
                                        )
                                    )
                            )
                            Header(title = selectedGroup ?: "", onBack = { viewModel.navigateBack() })
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to ambientTint.copy(alpha = 0.28f),
                                        1.0f to MaterialTheme.colorScheme.background
                                    )
                                )
                        ) {
                            Header(title = selectedGroup ?: "", onBack = { viewModel.navigateBack() })
                        }
                    }
                    LiquidGlassSearchPill(
                        query = searchQuery,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    // Detail page single-row controls: sort picker + count + Add to Queue
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                    .clickable {
                                        haptics.tap()
                                        showDetailSortMenu = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "Sort",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = sortOrder.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            DropdownMenu(
                                expanded = showDetailSortMenu,
                                onDismissRequest = { showDetailSortMenu = false }
                            ) {
                                SortOrder.entries.forEach { order ->
                                    val prefix = if (sortOrder == order) "✓ " else ""
                                    DropdownMenuItem(
                                        text = { Text("$prefix${order.label}") },
                                        onClick = {
                                            haptics.tap()
                                            showDetailSortMenu = false
                                            viewModel.setSortOrder(order)
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${songs.size} tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (songs.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    haptics.tap()
                                    viewModel.addToQueue(songs)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add to Queue", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            if (showAllMode == ShowAllMode.None || selectedGroup != null) {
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
                                                    onAddToQueue = { viewModel.addToQueue(listOf(song)) },
                                                    onViewArtist = { openArtistOrPicker(song) },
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
                                                    onTogglePin = { viewModel.togglePinPlaylist(item.key) },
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
                    val isPlaylistDetail = selectedTab == HomeTab.Playlists
                    val currentPlaylistName = selectedGroup
                    if (searchQuery.isNotBlank() && songs.isEmpty()) {
                        EmptyStateMessage(
                            message = "No results for \"${searchQuery.trim()}\"",
                            bottomPadding = listBottomPadding
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            state = detailListState,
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
                                    onAddToQueue = { viewModel.addToQueue(listOf(song)) },
                                    onViewArtist = { openArtistOrPicker(song) },
                                    onRemoveFromPlaylist = if (isPlaylistDetail && currentPlaylistName != null) {
                                        { viewModel.removeSongFromPlaylist(currentPlaylistName, song.id) }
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

    multiArtistPickerChoices?.let { artists ->
        AlertDialog(
            onDismissRequest = { multiArtistPickerChoices = null },
            title = { Text("Choose Artist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    artists.forEach { artistName ->
                        TextButton(
                            onClick = {
                                haptics.tap()
                                multiArtistPickerChoices = null
                                viewModel.openLibraryGroup(HomeTab.Artists, artistName, artistName)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = artistName,
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { multiArtistPickerChoices = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun LibraryFilterChip(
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
    val textColor = if (selected) Color.White else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f)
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
            .border(0.75.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun GroupGridCard(
    item: GroupedItem,
    isPlaylist: Boolean,
    musicIconPainter: androidx.compose.ui.graphics.painter.Painter,
    playlistIconPainter: androidx.compose.ui.graphics.painter.Painter,
    onTogglePin: (() -> Unit)?,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberHapticsManager()
    val fallback = if (isPlaylist) playlistIconPainter else musicIconPainter

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (item.artworkUri != null) {
                AsyncImage(
                    model = remember(item.artworkUri) {
                        ImageRequest.Builder(context)
                            .data(item.artworkUri)
                            .crossfade(true)
                            .size(360, 360)
                            .build()
                    },
                    contentDescription = null,
                    placeholder = fallback,
                    error = fallback,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    painter = fallback,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            }

            if (isPlaylist && onTogglePin != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable {
                            haptics.tap()
                            onTogglePin()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (item.isPinned) "Unpin" else "Pin",
                        tint = if (item.isPinned) AppleBlueDock else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val sub = buildString {
            append("${item.songCount} songs")
            if (!isPlaylist && item.year > 0) {
                append(" • ${item.year}")
            }
        }
        Text(
            text = sub,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryHeader(
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit = {}
) {
    val haptics = rememberHapticsManager()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    haptics.tap()
                    onOpenHistory()
                },
                modifier = Modifier
                    .size(40.dp)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.09f))
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = "Listening history & Replay",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            IconButton(
                onClick = {
                    haptics.tap()
                    onOpenSettings()
                },
                modifier = Modifier
                    .size(40.dp)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.09f))
            ) {
                Icon(
                    imageVector = Icons.Outlined.PersonOutline,
                    contentDescription = "Settings & profile",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Library",
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun LibraryStatsCarousel(
    snapshot: com.music.cue.org.utils.ReplaySnapshot,
    onClick: () -> Unit
) {
    val cards = remember(snapshot) {
        listOf(
            Triple(
                "YOUR LISTENING EXPERIENCE",
                "${snapshot.totalMinutes} MINUTES\nLISTENED",
                Pair("${snapshot.totalPlays} plays · ${snapshot.timeframe.subtitleLabel}", snapshot.memberSinceLabel)
            ),
            Triple(
                "TOP DISCOVERY",
                "${snapshot.uniqueSongsCount} SONGS\nEXPLORED",
                Pair("${snapshot.uniqueArtistsCount} artists · ${snapshot.uniqueAlbumsCount} albums", snapshot.peakHourLabel)
            )
        )
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(
            items = cards,
            key = { idx, _ -> "stats_card_$idx" }
        ) { idx, card ->
            val gradient = if (idx == 0) {
                Brush.linearGradient(
                    colors = listOf(Color(0xFF4A4220), Color(0xFF2B2816), Color(0xFF1A1914))
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1E3A32), Color(0xFF142724), Color(0xFF10181A))
                )
            }
            Box(
                modifier = Modifier
                    .width(292.dp)
                    .height(142.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(gradient)
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                    .clickable(onClick = onClick)
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = card.first,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.0.sp,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = Color(0xFFE7C86E).copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = card.second,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 25.sp,
                        letterSpacing = (-0.4).sp,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = card.third.first,
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.74f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = card.third.second,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.6.sp,
                            color = Color.White.copy(alpha = 0.56f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryShortcutRows(
    favoritesCount: Int,
    localMusicCount: Int,
    onOpenFavorites: () -> Unit,
    onOpenLocalMusic: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
    ) {
        LibraryShortcutRow(
            icon = Icons.Default.Favorite,
            iconTint = Color(0xFFFF4D6D),
            title = "Favorites",
            subtitle = "$favoritesCount songs",
            onClick = onOpenFavorites
        )
        HorizontalDivider(
            color = Color.White.copy(alpha = 0.08f),
            modifier = Modifier.padding(start = 44.dp)
        )
        LibraryShortcutRow(
            icon = Icons.Default.Folder,
            iconTint = AppleBlueDock,
            title = "Local music",
            subtitle = "$localMusicCount tracks",
            onClick = onOpenLocalMusic
        )
    }
}

@Composable
private fun LibraryShortcutRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(9.dp))
                .background(iconTint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp)
        )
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
        shape = CircleShape,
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
