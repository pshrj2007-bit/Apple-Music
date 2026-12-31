package com.music.cue.org.screens.home

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.music.cue.org.data.Song
import com.music.cue.org.playback.PlaybackService
import com.music.cue.org.repos.SongRepos
import com.music.cue.org.utils.UserPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import androidx.core.net.toUri
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class HomeTab {
    Songs, Folders, Playlists, Albums, Artists
}

@Immutable
data class GroupedItem(
    val name: String,
    val songCount: Int,
    val artworkUri: String? = null,
    val key: String = name,
    val subtitle: String = ""
)

class HomeScreenViewModel(
    private val repository: SongRepos,
    private val userPrefs: UserPrefs
) : ViewModel() {
    private val _allSongs = MutableStateFlow<List<Song>>(emptyList())

    private var rawSongsTab: List<Song> = emptyList()
    private var rawArtistsTab: List<GroupedItem> = emptyList()
    private var rawAlbumsTab: List<GroupedItem> = emptyList()
    private var rawFoldersTab: List<GroupedItem> = emptyList()
    private var rawPlaylistsTab: List<GroupedItem> = emptyList()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _songsTab = MutableStateFlow<List<Song>>(emptyList())
    val songsTab: StateFlow<List<Song>> = _songsTab.asStateFlow()

    private val _artistsTab = MutableStateFlow<List<GroupedItem>>(emptyList())
    val artistsTab: StateFlow<List<GroupedItem>> = _artistsTab.asStateFlow()

    private val _albumsTab = MutableStateFlow<List<GroupedItem>>(emptyList())
    val albumsTab: StateFlow<List<GroupedItem>> = _albumsTab.asStateFlow()

    private val _foldersTab = MutableStateFlow<List<GroupedItem>>(emptyList())
    val foldersTab: StateFlow<List<GroupedItem>> = _foldersTab.asStateFlow()

    private val _playlistsTab = MutableStateFlow<List<GroupedItem>>(emptyList())
    val playlistsTab: StateFlow<List<GroupedItem>> = _playlistsTab.asStateFlow()

    private val _playlists = MutableStateFlow<Map<String, List<Long>>>(emptyMap())
    val playlists: StateFlow<Map<String, List<Long>>> = _playlists.asStateFlow()

    private val _displaySongs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _displaySongs.asStateFlow()

    private val _playbackQueue = MutableStateFlow<List<Song>>(emptyList())
    val playbackQueue: StateFlow<List<Song>> = _playbackQueue.asStateFlow()

    private val _selectedGroup = MutableStateFlow<String?>(null)
    val selectedGroup: StateFlow<String?> = _selectedGroup.asStateFlow()

    private var selectedGroupKey: String? = null

    private val _isSelectionMode = MutableStateFlow(false)
    val isSelectionMode: StateFlow<Boolean> = _isSelectionMode.asStateFlow()

    private val _selectedSongIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedSongIds: StateFlow<Set<Long>> = _selectedSongIds.asStateFlow()

    private val _alphabetMap = MutableStateFlow<Map<Char, Int>>(emptyMap())
    val alphabetMap: StateFlow<Map<Char, Int>> = _alphabetMap.asStateFlow()

    private val _selectedTab = MutableStateFlow(HomeTab.Songs)
    val selectedTab: StateFlow<HomeTab> = _selectedTab.asStateFlow()

    private val _selectedSong = MutableStateFlow<Song?>(null)
    val selectedSong: StateFlow<Song?> = _selectedSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val alacCache = mutableMapOf<Long, Boolean>()
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var alacDetectionJob: Job? = null

    init {
        refreshSongs()
    }

    fun initController(context: Context) {
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        viewModelScope.launch {
            mediaController = MediaController.Builder(context, sessionToken).buildAsync().await()
            mediaController?.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _isPlaying.value = isPlaying
                    if (isPlaying) {
                        startProgressUpdate()
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val currentSong = _allSongs.value.find { it.contentUri == mediaItem?.mediaId }
                    if (currentSong != null) {
                        _selectedSong.value = currentSong
                        userPrefs.saveLastSongId(currentSong.id)
                    }
                    _duration.value = mediaController?.duration?.coerceAtLeast(0L) ?: 0L
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        _duration.value = mediaController?.duration?.coerceAtLeast(0L) ?: 0L
                    }
                }
            })

            _selectedSong.value?.let { song ->
                val mediaItem = MediaItem.Builder()
                    .setMediaId(song.contentUri)
                    .setUri(song.contentUri.toUri())
                    .build()
                mediaController?.setMediaItem(mediaItem)
                mediaController?.seekTo(userPrefs.getLastPosition())
                mediaController?.prepare()
            }
        }
    }

    fun startProgressUpdate() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (_isPlaying.value) {
                val position = mediaController?.currentPosition?.coerceAtLeast(0L) ?: 0L
                _currentPosition.value = position
                userPrefs.saveLastPosition(position)
                delay(500)
            }
        }
    }

    fun seekTo(position: Long) {
        mediaController?.seekTo(position)
        _currentPosition.value = position
    }

    fun refreshSongs() {
        viewModelScope.launch {
            val rawSongs = withContext(Dispatchers.IO) {
                repository.fetchSongs()
            }
            val allSongs = rawSongs.map { song ->
                val cachedAlac = alacCache[song.id]
                if (cachedAlac == true && !song.isLossless) song.copy(isLossless = true) else song
            }
            _allSongs.value = allSongs

            withContext(Dispatchers.Default) {
                val songsSorted = allSongs.sortedBy { it.title.lowercase() }
                val artists = allSongs.groupBy { it.artist }.map {
                    GroupedItem(it.key, it.value.size, it.value.firstOrNull()?.albumArtUri)
                }.sortedBy { it.name.lowercase() }
                val albums = allSongs.groupBy { it.album }.map {
                    GroupedItem(it.key, it.value.size, it.value.firstOrNull()?.albumArtUri)
                }.sortedBy { it.name.lowercase() }
                val folders = allSongs.groupBy { it.folderPath }.map { (path, groupSongs) ->
                    val name = groupSongs.firstOrNull()?.folderName ?: "Unknown"
                    val relativeSubtitle = formatRelativeFolderPath(path)
                    GroupedItem(
                        name = name,
                        songCount = groupSongs.size,
                        artworkUri = groupSongs.firstOrNull()?.albumArtUri,
                        key = path,
                        subtitle = relativeSubtitle
                    )
                }.sortedWith(compareBy({ it.name.lowercase() }, { it.subtitle.lowercase() }))

                rawSongsTab = songsSorted
                rawArtistsTab = artists
                rawAlbumsTab = albums
                rawFoldersTab = folders
            }

            loadPlaylists(allSongs)
            applySearchFilters()
            detectAlacTracksAsync(allSongs)

            val lastId = userPrefs.getLastSongId()
            if (lastId != -1L && _selectedSong.value == null) {
                val lastSong = allSongs.find { it.id == lastId }
                if (lastSong != null) {
                    _selectedSong.value = lastSong
                    _playbackQueue.value = rawSongsTab
                    _duration.value = lastSong.durationMs
                    val lastPos = userPrefs.getLastPosition()
                    _currentPosition.value = lastPos

                    val mediaItems = rawSongsTab.map { s ->
                        MediaItem.Builder()
                            .setMediaId(s.contentUri)
                            .setUri(s.contentUri.toUri())
                            .build()
                    }
                    val startIndex = rawSongsTab.indexOfFirst { it.id == lastSong.id }.coerceAtLeast(0)

                    mediaController?.let { controller ->
                        controller.setMediaItems(mediaItems, startIndex, lastPos)
                        controller.prepare()
                    }
                }
            }

            updateDisplay()
        }
    }

    private fun detectAlacTracksAsync(songs: List<Song>) {
        alacDetectionJob?.cancel()
        val m4aCandidates = songs.filter {
            it.fileExtension == "m4a" && !it.isLossless && !alacCache.containsKey(it.id)
        }
        if (m4aCandidates.isEmpty()) return

        alacDetectionJob = viewModelScope.launch(Dispatchers.IO) {
            val detectedAlacIds = mutableSetOf<Long>()
            for (song in m4aCandidates) {
                val isAlac = repository.isAlacTrack(song.contentUri)
                alacCache[song.id] = isAlac
                if (isAlac) {
                    detectedAlacIds.add(song.id)
                }
            }
            if (detectedAlacIds.isNotEmpty()) {
                val updatedAll = _allSongs.value.map { s ->
                    if (s.id in detectedAlacIds) s.copy(isLossless = true) else s
                }
                _allSongs.value = updatedAll
                rawSongsTab = rawSongsTab.map { s ->
                    if (s.id in detectedAlacIds) s.copy(isLossless = true) else s
                }
                _songsTab.value = _songsTab.value.map { s ->
                    if (s.id in detectedAlacIds) s.copy(isLossless = true) else s
                }
                _displaySongs.value = _displaySongs.value.map { s ->
                    if (s.id in detectedAlacIds) s.copy(isLossless = true) else s
                }
            }
        }
    }

    private fun formatRelativeFolderPath(path: String): String {
        val prefixes = listOf("/storage/emulated/0/", "/sdcard/")
        val stripped = prefixes.firstOrNull { path.startsWith(it) }?.let {
            path.removePrefix(it)
        } ?: path
        return stripped.trim('/')
    }

    private fun loadPlaylists(songs: List<Song> = _allSongs.value) {
        val stored = userPrefs.getPlaylists()
        _playlists.value = stored
        val songMap = songs.associateBy { it.id }
        rawPlaylistsTab = stored.entries.map { (name, ids) ->
            val existingSongs = ids.mapNotNull { songMap[it] }
            GroupedItem(
                name = name,
                songCount = existingSongs.size,
                artworkUri = existingSongs.firstOrNull()?.albumArtUri,
                key = name
            )
        }.sortedBy { it.name.lowercase() }
        applySearchFilters()
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        applySearchFilters()
        updateDisplay()
    }

    private fun applySearchFilters() {
        val q = _searchQuery.value.trim().lowercase()
        if (q.isEmpty()) {
            _songsTab.value = rawSongsTab
            _artistsTab.value = rawArtistsTab
            _albumsTab.value = rawAlbumsTab
            _foldersTab.value = rawFoldersTab
            _playlistsTab.value = rawPlaylistsTab
        } else {
            _songsTab.value = rawSongsTab.filter { song ->
                song.title.lowercase().contains(q) ||
                    song.artist.lowercase().contains(q) ||
                    song.album.lowercase().contains(q)
            }
            _foldersTab.value = rawFoldersTab.filter { item ->
                item.name.lowercase().contains(q) ||
                    item.subtitle.lowercase().contains(q)
            }
            _playlistsTab.value = rawPlaylistsTab.filter { item ->
                item.name.lowercase().contains(q)
            }
            _albumsTab.value = rawAlbumsTab.filter { item ->
                item.name.lowercase().contains(q)
            }
            _artistsTab.value = rawArtistsTab.filter { item ->
                item.name.lowercase().contains(q)
            }
        }
    }

    fun onTabSelected(tab: HomeTab) {
        clearSelection()
        _selectedTab.value = tab
        _selectedGroup.value = null
        selectedGroupKey = null
        updateDisplay()
    }

    fun onGroupSelected(groupName: String, groupKey: String = groupName) {
        clearSelection()
        _selectedGroup.value = groupName
        selectedGroupKey = groupKey
        updateDisplay()
    }

    fun navigateBack() {
        if (_isSelectionMode.value) {
            clearSelection()
            return
        }
        if (_selectedGroup.value != null) {
            _selectedGroup.value = null
            selectedGroupKey = null
            updateDisplay()
        }
    }

    fun enterSelectionMode(songId: Long) {
        _isSelectionMode.value = true
        _selectedSongIds.value = _selectedSongIds.value + songId
    }

    fun toggleSongSelection(songId: Long) {
        val updated = _selectedSongIds.value.toMutableSet()
        if (!updated.add(songId)) {
            updated.remove(songId)
        }
        _selectedSongIds.value = updated
        if (updated.isEmpty()) {
            _isSelectionMode.value = false
        }
    }

    fun selectAllDisplayed() {
        val displayedIds = _displaySongs.value.map { it.id }.toSet()
        if (displayedIds.isEmpty()) return
        if (_selectedSongIds.value.containsAll(displayedIds)) {
            clearSelection()
        } else {
            _isSelectionMode.value = true
            _selectedSongIds.value = displayedIds
        }
    }

    fun clearSelection() {
        _isSelectionMode.value = false
        _selectedSongIds.value = emptySet()
    }

    fun addSelectedToPlaylist(playlistName: String) {
        val ids = _selectedSongIds.value
        if (ids.isEmpty()) return
        if (userPrefs.addSongsToPlaylist(playlistName, ids)) {
            loadPlaylists()
            if (_selectedTab.value == HomeTab.Playlists && selectedGroupKey == playlistName) {
                updateDisplay()
            }
            clearSelection()
        }
    }

    fun createPlaylistAndAddSelected(playlistName: String): Boolean {
        val trimmed = playlistName.trim()
        if (trimmed.isEmpty()) return false
        userPrefs.createPlaylist(trimmed)
        val ids = _selectedSongIds.value
        if (ids.isNotEmpty()) {
            userPrefs.addSongsToPlaylist(trimmed, ids)
            clearSelection()
        }
        loadPlaylists()
        return true
    }

    fun deletePlaylist(playlistName: String) {
        userPrefs.deletePlaylist(playlistName)
        loadPlaylists()
        if (_selectedTab.value == HomeTab.Playlists && selectedGroupKey == playlistName) {
            _selectedGroup.value = null
            selectedGroupKey = null
        }
        updateDisplay()
    }

    private fun updateDisplay() {
        val tab = _selectedTab.value
        val group = _selectedGroup.value
        val groupKey = selectedGroupKey ?: group
        val all = _allSongs.value
        val currentPlaylists = _playlists.value
        val q = _searchQuery.value.trim().lowercase()

        viewModelScope.launch {
            if (group != null && groupKey != null) {
                val filtered = withContext(Dispatchers.Default) {
                    val base = when (tab) {
                        HomeTab.Artists -> all.filter { it.artist == group }.sortedBy { it.title.lowercase() }
                        HomeTab.Albums -> all.filter { it.album == group }.sortedBy { it.title.lowercase() }
                        HomeTab.Folders -> all.filter { it.folderPath == groupKey }.sortedBy { it.title.lowercase() }
                        HomeTab.Playlists -> {
                            val ids = currentPlaylists[groupKey].orEmpty()
                            val songMap = all.associateBy { it.id }
                            ids.mapNotNull { songMap[it] }
                        }
                        else -> all.sortedBy { it.title.lowercase() }
                    }
                    if (q.isEmpty()) {
                        base
                    } else {
                        base.filter { song ->
                            song.title.lowercase().contains(q) ||
                                song.artist.lowercase().contains(q) ||
                                song.album.lowercase().contains(q)
                        }
                    }
                }

                _displaySongs.value = filtered
                updateAlphabetMap(filtered)
            } else {
                when (tab) {
                    HomeTab.Songs -> updateAlphabetMap(_songsTab.value)
                    HomeTab.Artists -> updateAlphabetMapForGroups(_artistsTab.value)
                    HomeTab.Albums -> updateAlphabetMapForGroups(_albumsTab.value)
                    HomeTab.Folders -> updateAlphabetMapForGroups(_foldersTab.value)
                    HomeTab.Playlists -> updateAlphabetMapForGroups(_playlistsTab.value)
                }

                if (tab == HomeTab.Songs) {
                    _displaySongs.value = _songsTab.value
                } else {
                    _displaySongs.value = emptyList()
                }
            }
        }
    }

    private fun updateAlphabetMap(songs: List<Song>) {
        viewModelScope.launch {
            val map = withContext(Dispatchers.Default) {
                songs.mapIndexed { index, song ->
                    val char = song.title.firstOrNull()?.uppercaseChar() ?: '#'
                    char to index
                }.distinctBy { it.first }.toMap()
            }
            _alphabetMap.value = map
        }
    }

    private fun updateAlphabetMapForGroups(groups: List<GroupedItem>) {
        viewModelScope.launch {
            val map = withContext(Dispatchers.Default) {
                groups.mapIndexed { index, group ->
                    val char = group.name.firstOrNull()?.uppercaseChar() ?: '#'
                    char to index
                }.distinctBy { it.first }.toMap()
            }
            _alphabetMap.value = map
        }
    }

    fun onSongSelected(song: Song) {
        _selectedSong.value = song
        userPrefs.saveLastSongId(song.id)
        
        val currentQueue = _displaySongs.value
        _playbackQueue.value = currentQueue

        mediaController?.let { controller ->
            val index = currentQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
            
            // Check if the current song is already the one selected to avoid redundant loading
            val currentMediaId = controller.currentMediaItem?.mediaId
            if (currentMediaId == song.contentUri) {
                if (!controller.isPlaying) controller.play()
                return
            }

            // Check if the song is already in the current playlist
            var foundIndex = -1
            for (i in 0 until controller.mediaItemCount) {
                if (controller.getMediaItemAt(i).mediaId == song.contentUri) {
                    foundIndex = i
                    break
                }
            }

            if (foundIndex != -1) {
                controller.seekTo(foundIndex, 0L)
                controller.play()
            } else {
                val mediaItems = currentQueue.map { s ->
                    MediaItem.Builder()
                        .setMediaId(s.contentUri)
                        .setUri(s.contentUri.toUri())
                        .build()
                }
                controller.setMediaItems(mediaItems, index, 0L)
                controller.prepare()
                controller.play()
            }
        }
    }

    fun togglePlayPause() {
        mediaController?.let {
            if (it.isPlaying) it.pause() else it.play()
        }
    }

    fun next() {
        mediaController?.seekToNext()
    }

    fun previous() {
        mediaController?.seekToPrevious()
    }

    override fun onCleared() {
        super.onCleared()
        mediaController?.release()
    }
}

class HomeScreenViewModelFactory(
    private val repository: SongRepos,
    private val userPrefs: UserPrefs
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HomeScreenViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return HomeScreenViewModel(repository, userPrefs) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
