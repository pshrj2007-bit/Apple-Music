package com.music.cue.org.screens.home

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.music.cue.org.data.AudioQualityInfo
import com.music.cue.org.data.Song
import com.music.cue.org.playback.PlaybackService
import com.music.cue.org.repos.SongRepos
import com.music.cue.org.utils.AppSettings
import com.music.cue.org.utils.AudioMetadataInspector
import com.music.cue.org.utils.EmbeddedLyricsReader
import com.music.cue.org.utils.LrcParser
import com.music.cue.org.utils.LyricLine
import com.music.cue.org.utils.UserPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainTab {
    Home, New, Playlists, Library, Search
}

enum class HomeTab {
    Songs, Folders, Playlists, Albums, Artists
}

enum class ThemeMode(val key: String, val label: String) {
    Dark("dark", "OLED Dark"),
    Light("light", "Light"),
    System("system", "System");

    companion object {
        fun fromKey(key: String): ThemeMode = entries.firstOrNull { it.key == key } ?: Dark
    }
}

enum class SortOrder(val key: String, val label: String) {
    Title("title", "Title"),
    Artist("artist", "Artist"),
    DateAdded("date_added", "Recently Added");

    companion object {
        fun fromKey(key: String): SortOrder = entries.firstOrNull { it.key == key } ?: Title
    }
}

@Immutable
data class GroupedItem(
    val name: String,
    val songCount: Int,
    val artworkUri: String? = null,
    val key: String = name,
    val subtitle: String = "",
    val isPinned: Boolean = false,
    val year: Int = 0
)

class HomeScreenViewModel(
    private val repository: SongRepos,
    private val userPrefs: UserPrefs
) : ViewModel() {
    private val _allSongs = MutableStateFlow<List<Song>>(emptyList())
    val allSongs: StateFlow<List<Song>> = _allSongs.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _scrollToTopEvents = MutableSharedFlow<MainTab>(extraBufferCapacity = 1)
    val scrollToTopEvents: SharedFlow<MainTab> = _scrollToTopEvents.asSharedFlow()

    private var rawSongsTab: List<Song> = emptyList()
    private var rawArtistsTab: List<GroupedItem> = emptyList()
    private var rawAlbumsTab: List<GroupedItem> = emptyList()
    private var rawFoldersTab: List<GroupedItem> = emptyList()
    private var rawPlaylistsTab: List<GroupedItem> = emptyList()

    private val _selectedMainTab = MutableStateFlow(MainTab.Home)
    val selectedMainTab: StateFlow<MainTab> = _selectedMainTab.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.fromKey(userPrefs.getThemeMode()))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _appSettings = MutableStateFlow(userPrefs.getAppSettings())
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.fromKey(userPrefs.getSortOrder()))
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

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

    private val _recentlyAddedSongs = MutableStateFlow<List<Song>>(emptyList())
    val recentlyAddedSongs: StateFlow<List<Song>> = _recentlyAddedSongs.asStateFlow()

    private val _recentlyPlayedSongs = MutableStateFlow<List<Song>>(emptyList())
    val recentlyPlayedSongs: StateFlow<List<Song>> = _recentlyPlayedSongs.asStateFlow()

    private val _favoriteIds = MutableStateFlow<Set<Long>>(userPrefs.getFavoriteIds())
    val favoriteIds: StateFlow<Set<Long>> = _favoriteIds.asStateFlow()

    private val _pinnedPlaylists = MutableStateFlow<Set<String>>(userPrefs.getPinnedPlaylists())
    val pinnedPlaylists: StateFlow<Set<String>> = _pinnedPlaylists.asStateFlow()

    private val _playlists = MutableStateFlow<Map<String, List<Long>>>(emptyMap())
    val playlists: StateFlow<Map<String, List<Long>>> = _playlists.asStateFlow()

    private val _displaySongs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _displaySongs.asStateFlow()

    private val _playbackQueue = MutableStateFlow<List<Song>>(emptyList())
    val playbackQueue: StateFlow<List<Song>> = _playbackQueue.asStateFlow()

    private val _currentQueueIndex = MutableStateFlow(0)
    val currentQueueIndex: StateFlow<Int> = _currentQueueIndex.asStateFlow()

    private val _playbackSourceLabel = MutableStateFlow("Library")
    val playbackSourceLabel: StateFlow<String> = _playbackSourceLabel.asStateFlow()

    private val _selectedGroup = MutableStateFlow<String?>(null)
    val selectedGroup: StateFlow<String?> = _selectedGroup.asStateFlow()

    private var selectedGroupKey: String? = null

    private val _isSelectionMode = MutableStateFlow(false)
    val isSelectionMode: StateFlow<Boolean> = _isSelectionMode.asStateFlow()

    private val _selectedSongIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedSongIds: StateFlow<Set<Long>> = _selectedSongIds.asStateFlow()

    private val _selectedTab = MutableStateFlow(HomeTab.Songs)
    val selectedTab: StateFlow<HomeTab> = _selectedTab.asStateFlow()

    private val _selectedSong = MutableStateFlow<Song?>(null)
    val selectedSong: StateFlow<Song?> = _selectedSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isPlayingIntended = MutableStateFlow(false)
    val isPlayingIntended: StateFlow<Boolean> = _isPlayingIntended.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _currentAudioQuality = MutableStateFlow<AudioQualityInfo?>(null)
    val currentAudioQuality: StateFlow<AudioQualityInfo?> = _currentAudioQuality.asStateFlow()

    private val _currentLyrics = MutableStateFlow<List<LyricLine>>(emptyList())
    val currentLyrics: StateFlow<List<LyricLine>> = _currentLyrics.asStateFlow()

    private val _currentLyricsSource = MutableStateFlow<String?>(null)
    val currentLyricsSource: StateFlow<String?> = _currentLyricsSource.asStateFlow()

    private val _currentLyricOffsetMs = MutableStateFlow(0L)
    val currentLyricOffsetMs: StateFlow<Long> = _currentLyricOffsetMs.asStateFlow()

    private val alacCache = mutableMapOf<Long, Boolean>()
    private val qualityCache = mutableMapOf<Long, AudioQualityInfo>()
    private val lyricsCache = mutableMapOf<Long, List<LyricLine>>()
    private var appContext: Context? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var alacDetectionJob: Job? = null
    private var inspectSongJob: Job? = null

    init {
        refreshSongs()
    }

    private fun updatePlayingIntended(controller: Player) {
        _isPlayingIntended.value = controller.playWhenReady &&
            controller.playbackState != Player.STATE_ENDED &&
            controller.playbackState != Player.STATE_IDLE
    }

    fun initController(context: Context) {
        appContext = context.applicationContext
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        viewModelScope.launch {
            mediaController = MediaController.Builder(context, sessionToken).buildAsync().await()
            mediaController?.let { controller ->
                _shuffleEnabled.value = controller.shuffleModeEnabled
                _repeatMode.value = controller.repeatMode
                _isPlaying.value = controller.isPlaying
                updatePlayingIntended(controller)
                controller.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _isPlaying.value = isPlaying
                        updatePlayingIntended(controller)
                        if (isPlaying) {
                            startProgressUpdate()
                        }
                    }

                    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                        updatePlayingIntended(controller)
                    }

                    override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
                        updatePlayingIntended(controller)
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        val queue = _playbackQueue.value
                        val ctrlIdx = controller.currentMediaItemIndex
                        val currentSong = if (ctrlIdx in queue.indices && queue[ctrlIdx].contentUri == mediaItem?.mediaId) {
                            _currentQueueIndex.value = ctrlIdx
                            queue[ctrlIdx]
                        } else {
                            val fallback = _allSongs.value.find { it.contentUri == mediaItem?.mediaId }
                            if (ctrlIdx in queue.indices) _currentQueueIndex.value = ctrlIdx
                            fallback
                        }
                        if (currentSong != null) {
                            _selectedSong.value = currentSong
                            userPrefs.saveLastSongId(currentSong.id)
                            recordRecentlyPlayed(currentSong.id)
                            inspectTrackAsync(currentSong)
                        }
                        _duration.value = controller.duration.coerceAtLeast(0L)
                        updatePlayingIntended(controller)
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            _duration.value = controller.duration.coerceAtLeast(0L)
                        }
                        updatePlayingIntended(controller)
                    }

                    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                        _shuffleEnabled.value = shuffleModeEnabled
                    }

                    override fun onRepeatModeChanged(repeatMode: Int) {
                        _repeatMode.value = repeatMode
                    }
                })
            }

            _selectedSong.value?.let { song ->
                val queue = _playbackQueue.value.ifEmpty { listOf(song) }
                val mediaItems = queue.map { s -> buildMediaItem(s) }
                val startIndex = queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                mediaController?.setMediaItems(mediaItems, startIndex, userPrefs.getLastPosition())
                mediaController?.prepare()
                inspectTrackAsync(song)
            }
        }
    }

    private fun buildMediaItem(song: Song): MediaItem {
        val metaBuilder = androidx.media3.common.MediaMetadata.Builder()
            .setTitle(song.title)
            .setDisplayTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
        val art = song.albumArtUri?.trim()
        if (!art.isNullOrEmpty()) {
            runCatching { art.toUri() }.getOrNull()?.let { metaBuilder.setArtworkUri(it) }
        }
        return MediaItem.Builder()
            .setMediaId(song.contentUri)
            .setUri(song.contentUri.toUri())
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    private var pendingSeekTargetMs: Long? = null
    private var pendingSeekUntilMs: Long = 0L

    fun startProgressUpdate() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (_isPlaying.value) {
                val position = mediaController?.currentPosition?.coerceAtLeast(0L) ?: 0L
                val target = pendingSeekTargetMs
                if (target != null && System.currentTimeMillis() < pendingSeekUntilMs) {
                    if (kotlin.math.abs(position - target) <= 750L) {
                        pendingSeekTargetMs = null
                        _currentPosition.value = position
                        userPrefs.saveLastPosition(position)
                    }
                } else {
                    pendingSeekTargetMs = null
                    _currentPosition.value = position
                    userPrefs.saveLastPosition(position)
                }
                delay(500)
            }
        }
    }

    fun seekTo(position: Long) {
        val safePos = position.coerceAtLeast(0L)
        pendingSeekTargetMs = safePos
        pendingSeekUntilMs = System.currentTimeMillis() + 900L
        _currentPosition.value = safePos
        mediaController?.seekTo(safePos)
    }

    fun onMainTabSelected(tab: MainTab) {
        if (tab == _selectedMainTab.value) {
            _scrollToTopEvents.tryEmit(tab)
            return
        }
        if (tab != MainTab.Library) {
            clearSelection()
        }
        _selectedMainTab.value = tab
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        userPrefs.saveThemeMode(mode.key)
    }

    fun updateAppSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_appSettings.value)
        _appSettings.value = updated
        userPrefs.saveAppSettings(updated)
        PlaybackService.instance?.applySettingsLive(updated)
    }

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
        userPrefs.saveSortOrder(order.key)
        viewModelScope.launch {
            val all = _allSongs.value
            val sorted = withContext(Dispatchers.Default) {
                sortSongs(all, order)
            }
            rawSongsTab = sorted
            applySearchFilters()
            updateDisplay()
        }
    }

    private fun sortSongs(songs: List<Song>, order: SortOrder): List<Song> {
        return when (order) {
            SortOrder.Title -> songs.sortedBy { it.title.lowercase() }
            SortOrder.Artist -> songs.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
            SortOrder.DateAdded -> songs.sortedByDescending { it.dateAdded }
        }
    }

    fun toggleFavorite(songId: Long) {
        _favoriteIds.value = userPrefs.toggleFavorite(songId)
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val target = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = target
        _shuffleEnabled.value = target
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val next = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = next
        _repeatMode.value = next
    }

    fun playShuffled(songs: List<Song>, sourceLabel: String) {
        if (songs.isEmpty()) return
        val first = songs.random()
        _playbackSourceLabel.value = sourceLabel
        mediaController?.shuffleModeEnabled = true
        _shuffleEnabled.value = true
        onSongSelected(first, customQueue = songs, sourceLabel = sourceLabel)
    }

    fun openLibraryGroup(tab: HomeTab, groupName: String, groupKey: String = groupName) {
        _selectedMainTab.value = MainTab.Library
        _selectedTab.value = tab
        _selectedGroup.value = groupName
        selectedGroupKey = groupKey
        clearSelection()
        updateDisplay()
    }

    fun addSingleSongToPlaylist(songId: Long, playlistName: String) {
        if (userPrefs.addSongsToPlaylist(playlistName, listOf(songId))) {
            loadPlaylists()
            if (_selectedTab.value == HomeTab.Playlists && selectedGroupKey == playlistName) {
                updateDisplay()
            }
        }
    }

    fun createPlaylistAndAddSong(songId: Long, playlistName: String): Boolean {
        val trimmed = playlistName.trim()
        if (trimmed.isEmpty()) return false
        userPrefs.createPlaylist(trimmed)
        userPrefs.addSongsToPlaylist(trimmed, listOf(songId))
        loadPlaylists()
        return true
    }

    fun togglePinPlaylist(name: String) {
        _pinnedPlaylists.value = userPrefs.togglePinPlaylist(name)
        loadPlaylists()
    }

    fun removeSongFromPlaylist(playlistName: String, songId: Long) {
        if (userPrefs.removeSongFromPlaylist(playlistName, songId)) {
            loadPlaylists()
            if (_selectedTab.value == HomeTab.Playlists && selectedGroupKey == playlistName) {
                updateDisplay()
            }
        }
    }

    fun addToQueue(songs: List<Song>) {
        if (songs.isEmpty()) return
        val controller = mediaController
        val existingQueue = _playbackQueue.value
        val updatedQueue = existingQueue + songs
        _playbackQueue.value = updatedQueue
        if (controller != null) {
            val mediaItems = songs.map { s -> buildMediaItem(s) }
            if (controller.mediaItemCount == 0) {
                val first = songs.first()
                _selectedSong.value = first
                _playbackSourceLabel.value = "Queue"
                userPrefs.saveLastSongId(first.id)
                recordRecentlyPlayed(first.id)
                inspectTrackAsync(first)
                controller.setMediaItems(mediaItems, 0, 0L)
                controller.prepare()
            } else {
                controller.addMediaItems(mediaItems)
            }
        }
    }

    fun playSongNext(song: Song) {
        val current = _playbackQueue.value
        val activeIdx = mediaController?.currentMediaItemIndex?.takeIf { it in current.indices }
            ?: _currentQueueIndex.value.takeIf { it in current.indices }
            ?: current.indexOfFirst { it.id == _selectedSong.value?.id }.coerceAtLeast(-1)
        val insertIdx = (activeIdx + 1).coerceIn(0, current.size)
        insertQueueItemAt(insertIdx, song)
    }

    fun selectQueueIndex(index: Int) {
        val queue = _playbackQueue.value
        if (index !in queue.indices) return
        val song = queue[index]
        _currentQueueIndex.value = index
        _selectedSong.value = song
        userPrefs.saveLastSongId(song.id)
        recordRecentlyPlayed(song.id)
        inspectTrackAsync(song)
        mediaController?.let { controller ->
            if (index in 0 until controller.mediaItemCount) {
                controller.seekTo(index, 0L)
                controller.play()
            }
        }
    }

    fun removeQueueItemAt(index: Int): Song? {
        val current = _playbackQueue.value.toMutableList()
        if (index !in current.indices) return null
        val removed = current.removeAt(index)
        _playbackQueue.value = current
        val activeIdx = _currentQueueIndex.value
        if (index < activeIdx) {
            _currentQueueIndex.value = (activeIdx - 1).coerceAtLeast(0)
        } else if (activeIdx >= current.size) {
            _currentQueueIndex.value = current.lastIndex.coerceAtLeast(0)
        }
        mediaController?.let { controller ->
            if (index in 0 until controller.mediaItemCount) {
                controller.removeMediaItem(index)
            }
        }
        return removed
    }

    fun insertQueueItemAt(index: Int, song: Song) {
        val current = _playbackQueue.value.toMutableList()
        val safeIndex = index.coerceIn(0, current.size)
        current.add(safeIndex, song)
        _playbackQueue.value = current
        val activeIdx = _currentQueueIndex.value
        if (safeIndex <= activeIdx && current.size > 1) {
            _currentQueueIndex.value = (activeIdx + 1).coerceAtMost(current.lastIndex)
        }
        mediaController?.let { controller ->
            val ctrlIndex = safeIndex.coerceIn(0, controller.mediaItemCount)
            controller.addMediaItem(ctrlIndex, buildMediaItem(song))
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val current = _playbackQueue.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        _playbackQueue.value = current
        val activeIdx = _currentQueueIndex.value
        _currentQueueIndex.value = when {
            activeIdx == fromIndex -> toIndex
            fromIndex < activeIdx && toIndex >= activeIdx -> activeIdx - 1
            fromIndex > activeIdx && toIndex <= activeIdx -> activeIdx + 1
            else -> activeIdx
        }
        mediaController?.let { controller ->
            if (fromIndex in 0 until controller.mediaItemCount && toIndex in 0 until controller.mediaItemCount) {
                controller.moveMediaItem(fromIndex, toIndex)
            }
        }
    }

    fun moveQueueItemToNext(index: Int) {
        val current = _playbackQueue.value
        if (index !in current.indices) return
        val controller = mediaController
        val activeIdx = controller?.currentMediaItemIndex?.takeIf { it in current.indices }
            ?: _currentQueueIndex.value.takeIf { it in current.indices }
            ?: current.indexOfFirst { it.id == _selectedSong.value?.id }.coerceAtLeast(0)
        val targetIdx = if (index < activeIdx) activeIdx else (activeIdx + 1).coerceAtMost(current.lastIndex)
        if (targetIdx != index) {
            moveQueueItem(index, targetIdx)
        }
    }

    fun clearQueue() {
        val current = _playbackQueue.value
        val activeSong = _selectedSong.value
        if (activeSong != null) {
            val activeIdx = mediaController?.currentMediaItemIndex?.takeIf { it in current.indices }
                ?: _currentQueueIndex.value.takeIf { it in current.indices }
                ?: current.indexOfFirst { it.id == activeSong.id }
            _playbackQueue.value = listOf(activeSong)
            _currentQueueIndex.value = 0
            mediaController?.let { controller ->
                if (activeIdx in 0 until controller.mediaItemCount) {
                    if (activeIdx + 1 < controller.mediaItemCount) {
                        controller.removeMediaItems(activeIdx + 1, controller.mediaItemCount)
                    }
                    if (activeIdx > 0) {
                        controller.removeMediaItems(0, activeIdx)
                    }
                }
            }
        } else {
            _playbackQueue.value = emptyList()
            _currentQueueIndex.value = 0
            mediaController?.clearMediaItems()
        }
    }

    fun refreshSongs(showIndicator: Boolean = false) {
        viewModelScope.launch {
            if (showIndicator) {
                _isRefreshing.value = true
            }
            val startMs = if (showIndicator) System.currentTimeMillis() else 0L
            try {
                val rawSongs = withContext(Dispatchers.IO) {
                    repository.fetchSongs()
                }
                val allSongs = rawSongs.map { song ->
                    val cachedAlac = alacCache[song.id]
                    if (cachedAlac == true && !song.isLossless) song.copy(isLossless = true) else song
                }
                _allSongs.value = allSongs

                val order = _sortOrder.value
                withContext(Dispatchers.Default) {
                    val songsSorted = sortSongs(allSongs, order)
                    val recentlyAdded = allSongs.sortedByDescending { it.dateAdded }
                    val artists = allSongs.groupBy { it.artist }.map {
                        GroupedItem(it.key, it.value.size, it.value.firstOrNull()?.albumArtUri)
                    }.sortedBy { it.name.lowercase() }
                    val albums = allSongs.groupBy { it.album }.map { (_, groupSongs) ->
                        val first = groupSongs.firstOrNull()
                        val albumYear = groupSongs.maxOfOrNull { it.year } ?: 0
                        val artistLabel = first?.albumArtist?.takeIf { it.isNotBlank() }
                            ?: first?.artist.orEmpty()
                        GroupedItem(
                            name = first?.album.orEmpty(),
                            songCount = groupSongs.size,
                            artworkUri = first?.albumArtUri,
                            subtitle = artistLabel,
                            year = albumYear
                        )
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
                    _recentlyAddedSongs.value = recentlyAdded
                }

                updateRecentlyPlayed(allSongs)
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
                        inspectTrackAsync(lastSong)

                        val mediaItems = rawSongsTab.map { s -> buildMediaItem(s) }
                        val startIndex = rawSongsTab.indexOfFirst { it.id == lastSong.id }.coerceAtLeast(0)

                        mediaController?.let { controller ->
                            controller.setMediaItems(mediaItems, startIndex, lastPos)
                            controller.prepare()
                        }
                    }
                }

                updateDisplay()
            } finally {
                if (showIndicator) {
                    val elapsed = System.currentTimeMillis() - startMs
                    if (elapsed < 350L) {
                        delay(350L - elapsed)
                    }
                    _isRefreshing.value = false
                }
            }
        }
    }

    private fun recordRecentlyPlayed(songId: Long) {
        val ids = userPrefs.addRecentlyPlayed(songId)
        val songMap = _allSongs.value.associateBy { it.id }
        val resolved = ids.mapNotNull { songMap[it] }
        _recentlyPlayedSongs.value = resolved
    }

    private fun updateRecentlyPlayed(songs: List<Song>) {
        val ids = userPrefs.getRecentlyPlayed()
        val songMap = songs.associateBy { it.id }
        _recentlyPlayedSongs.value = ids.mapNotNull { songMap[it] }
    }

    fun adjustLyricOffset(deltaMs: Long) {
        val song = _selectedSong.value ?: return
        val next = (_currentLyricOffsetMs.value + deltaMs).coerceIn(-10_000L, 10_000L)
        _currentLyricOffsetMs.value = next
        userPrefs.setLyricOffsetMs(song.id.toString(), next)
    }

    fun resetLyricOffset() {
        val song = _selectedSong.value ?: return
        _currentLyricOffsetMs.value = 0L
        userPrefs.setLyricOffsetMs(song.id.toString(), 0L)
    }

    private fun inspectTrackAsync(song: Song) {
        inspectSongJob?.cancel()
        _currentLyricOffsetMs.value = userPrefs.getLyricOffsetMs(song.id.toString())
        val cachedQuality = qualityCache[song.id]
        val cachedLyrics = lyricsCache[song.id]
        if (cachedQuality != null) {
            _currentAudioQuality.value = cachedQuality
            PlaybackService.instance?.updateTrackReplayGain(
                gainDb = cachedQuality.effectiveReplayGainDb(),
                peak = cachedQuality.replayGainTrackPeak,
                source = cachedQuality.replayGainSource
            )
        }
        if (cachedLyrics != null) {
            _currentLyrics.value = cachedLyrics
            _currentLyricsSource.value = EmbeddedLyricsReader.getLyricsSource(song)
        } else {
            _currentLyrics.value = emptyList()
            _currentLyricsSource.value = null
        }

        val ctx = appContext ?: return
        val mediaMetaLyrics = runCatching {
            val extras = mediaController?.mediaMetadata?.extras
            extras?.getString("lyrics") ?: extras?.getString("LYRICS")
        }.getOrNull()

        inspectSongJob = viewModelScope.launch(Dispatchers.IO) {
            val quality = cachedQuality ?: AudioMetadataInspector.inspect(ctx, song).also {
                qualityCache[song.id] = it
            }
            val lyrics = cachedLyrics ?: EmbeddedLyricsReader.loadLyrics(ctx, song, mediaMetaLyrics).also {
                if (it.isNotEmpty()) {
                    lyricsCache[song.id] = it
                }
            }
            val lyricsSource = if (lyrics.isNotEmpty()) EmbeddedLyricsReader.getLyricsSource(song) else null
            if (_selectedSong.value?.id == song.id) {
                _currentAudioQuality.value = quality
                _currentLyrics.value = lyrics
                _currentLyricsSource.value = lyricsSource
                withContext(Dispatchers.Main) {
                    PlaybackService.instance?.updateTrackReplayGain(
                        gainDb = quality.effectiveReplayGainDb(),
                        peak = quality.replayGainTrackPeak,
                        source = quality.replayGainSource
                    )
                }
            }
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
                _allSongs.value = _allSongs.value.map { s ->
                    if (s.id in detectedAlacIds) s.copy(isLossless = true) else s
                }
                rawSongsTab = rawSongsTab.map { s ->
                    if (s.id in detectedAlacIds) s.copy(isLossless = true) else s
                }
                _songsTab.value = _songsTab.value.map { s ->
                    if (s.id in detectedAlacIds) s.copy(isLossless = true) else s
                }
                _displaySongs.value = _displaySongs.value.map { s ->
                    if (s.id in detectedAlacIds) s.copy(isLossless = true) else s
                }
                _recentlyAddedSongs.value = _recentlyAddedSongs.value.map { s ->
                    if (s.id in detectedAlacIds) s.copy(isLossless = true) else s
                }
                _recentlyPlayedSongs.value = _recentlyPlayedSongs.value.map { s ->
                    if (s.id in detectedAlacIds) s.copy(isLossless = true) else s
                }
                _selectedSong.value?.let { current ->
                    if (current.id in detectedAlacIds) {
                        val updated = current.copy(isLossless = true)
                        _selectedSong.value = updated
                        qualityCache.remove(updated.id)
                        inspectTrackAsync(updated)
                    }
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
        val pinned = userPrefs.getPinnedPlaylists()
        _playlists.value = stored
        _pinnedPlaylists.value = pinned
        val songMap = songs.associateBy { it.id }
        rawPlaylistsTab = stored.entries.map { (name, ids) ->
            val existingSongs = ids.mapNotNull { songMap[it] }
            GroupedItem(
                name = name,
                songCount = existingSongs.size,
                artworkUri = existingSongs.firstOrNull()?.albumArtUri,
                key = name,
                isPinned = name in pinned
            )
        }.sortedWith(compareByDescending<GroupedItem> { it.isPinned }.thenBy { it.name.lowercase() })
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
                item.name.lowercase().contains(q) ||
                    item.subtitle.lowercase().contains(q)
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
        val order = _sortOrder.value

        viewModelScope.launch {
            if (group != null && groupKey != null) {
                val filtered = withContext(Dispatchers.Default) {
                    val base = when (tab) {
                        HomeTab.Artists -> sortSongs(all.filter { it.artist == group }, order)
                        HomeTab.Albums -> sortSongs(all.filter { it.album == group }, order)
                        HomeTab.Folders -> sortSongs(all.filter { it.folderPath == groupKey }, order)
                        HomeTab.Playlists -> {
                            val ids = currentPlaylists[groupKey].orEmpty()
                            val songMap = all.associateBy { it.id }
                            ids.mapNotNull { songMap[it] }
                        }
                        else -> sortSongs(all, order)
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
            } else {
                _displaySongs.value = if (tab == HomeTab.Songs) _songsTab.value else emptyList()
            }
        }
    }

    fun onSongSelected(
        song: Song,
        customQueue: List<Song>? = null,
        sourceLabel: String? = null
    ) {
        _selectedSong.value = song
        userPrefs.saveLastSongId(song.id)
        recordRecentlyPlayed(song.id)
        inspectTrackAsync(song)

        val resolvedSource = sourceLabel ?: _selectedGroup.value ?: "Library"
        _playbackSourceLabel.value = resolvedSource

        val currentQueue = (customQueue ?: _displaySongs.value).ifEmpty { _allSongs.value.ifEmpty { listOf(song) } }
        _playbackQueue.value = currentQueue

        mediaController?.let { controller ->
            val index = currentQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
            _currentQueueIndex.value = index

            val currentMediaId = controller.currentMediaItem?.mediaId
            if (currentMediaId == song.contentUri && customQueue == null) {
                if (!controller.isPlaying) controller.play()
                return
            }

            var foundIndex = -1
            if (customQueue == null) {
                for (i in 0 until controller.mediaItemCount) {
                    if (controller.getMediaItemAt(i).mediaId == song.contentUri) {
                        foundIndex = i
                        break
                    }
                }
            }

            if (foundIndex != -1) {
                controller.seekTo(foundIndex, 0L)
                controller.play()
            } else {
                val mediaItems = currentQueue.map { s -> buildMediaItem(s) }
                controller.setMediaItems(mediaItems, index, 0L)
                controller.prepare()
                controller.play()
            }
        }
    }

    fun togglePlayPause() {
        val service = PlaybackService.instance
        mediaController?.let {
            if (it.playWhenReady && it.playbackState != Player.STATE_ENDED && it.playbackState != Player.STATE_IDLE) {
                _isPlayingIntended.value = false
                if (service != null) service.pauseWithOptionalFade() else it.pause()
            } else {
                _isPlayingIntended.value = true
                if (service != null) service.resumeImmediately() else it.play()
            }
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
