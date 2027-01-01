package com.music.cue.org

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.core.content.ContextCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.music.cue.org.repos.SongRepos
import com.music.cue.org.screens.discover.HomeFeedScreen
import com.music.cue.org.screens.discover.NewScreen
import com.music.cue.org.screens.discover.PlaylistsHubScreen
import com.music.cue.org.screens.discover.SearchScreen
import com.music.cue.org.screens.home.HomeScreen
import com.music.cue.org.screens.home.HomeScreenViewModel
import com.music.cue.org.screens.home.HomeScreenViewModelFactory
import com.music.cue.org.screens.home.HomeTab
import com.music.cue.org.screens.home.MainTab
import com.music.cue.org.screens.home.ThemeMode
import com.music.cue.org.playback.PlaybackEngineState
import com.music.cue.org.screens.settings.SettingsScreen
import com.music.cue.org.screens.splash.SplashScreen
import com.music.cue.org.screens.splash.SplashScreenViewModel
import com.music.cue.org.ui.components.BottomChromeScrim
import com.music.cue.org.ui.components.DockLayoutDefaults
import com.music.cue.org.ui.components.ExpandingPlayer
import com.music.cue.org.ui.components.FloatingBottomNavDock
import com.music.cue.org.ui.components.LocalLiquidGlassBackdrop
import com.music.cue.org.ui.components.liquidGlassBackdropSource
import com.music.cue.org.ui.components.rememberLiquidGlassBackdrop
import com.music.cue.org.ui.theme.CueTheme
import com.music.cue.org.utils.LocalAppSettings
import com.music.cue.org.utils.Permissions
import com.music.cue.org.utils.UserPrefs

class MainActivity : ComponentActivity() {

    private val splashScreenViewModel: SplashScreenViewModel by viewModels()
    private val homeScreenViewModel: HomeScreenViewModel by viewModels {
        val userPrefs = UserPrefs(this)
        HomeScreenViewModelFactory(SongRepos(this), userPrefs)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition {
            splashScreenViewModel.isSplashScreenVisible.value
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val requestPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted: Boolean ->
            if (isGranted) {
                homeScreenViewModel.refreshSongs()
            }
        }

        if (!Permissions.hasStoragePermission(this)) {
            requestPermissionLauncher.launch(Permissions.getStoragePermission())
        }

        homeScreenViewModel.initController(this)

        setContent {
            val themeMode by homeScreenViewModel.themeMode.collectAsState()
            val appSettings by homeScreenViewModel.appSettings.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (themeMode) {
                ThemeMode.Dark -> true
                ThemeMode.Light -> false
                ThemeMode.System -> systemDark
            }

            CueTheme(darkTheme = useDarkTheme, fontStyle = appSettings.fontStyle) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    var showSplashScreen by remember { mutableStateOf(savedInstanceState == null) }

                    if (showSplashScreen) {
                        SplashScreen(onAnimationFinished = {
                            showSplashScreen = false
                        })
                    } else {
                        val selectedMainTab by homeScreenViewModel.selectedMainTab.collectAsState()
                        val allSongs by homeScreenViewModel.allSongs.collectAsState()
                        val songsTab by homeScreenViewModel.songsTab.collectAsState()
                        val foldersTab by homeScreenViewModel.foldersTab.collectAsState()
                        val playlistsTab by homeScreenViewModel.playlistsTab.collectAsState()
                        val albumsTab by homeScreenViewModel.albumsTab.collectAsState()
                        val artistsTab by homeScreenViewModel.artistsTab.collectAsState()
                        val recentlyAdded by homeScreenViewModel.recentlyAddedSongs.collectAsState()
                        val recentlyPlayed by homeScreenViewModel.recentlyPlayedSongs.collectAsState()
                        val favoriteIds by homeScreenViewModel.favoriteIds.collectAsState()
                        val searchQuery by homeScreenViewModel.searchQuery.collectAsState()
                        val sortOrder by homeScreenViewModel.sortOrder.collectAsState()

                        val playbackQueue by homeScreenViewModel.playbackQueue.collectAsState()
                        val currentQueueIndex by homeScreenViewModel.currentQueueIndex.collectAsState()
                        val playbackSourceLabel by homeScreenViewModel.playbackSourceLabel.collectAsState()
                        val selectedSong by homeScreenViewModel.selectedSong.collectAsState()
                        val isPlaying by homeScreenViewModel.isPlaying.collectAsState()
                        val isPlayingIntended by homeScreenViewModel.isPlayingIntended.collectAsState()
                        val shuffleEnabled by homeScreenViewModel.shuffleEnabled.collectAsState()
                        val repeatMode by homeScreenViewModel.repeatMode.collectAsState()
                        val currentPosition by homeScreenViewModel.currentPosition.collectAsState()
                        val duration by homeScreenViewModel.duration.collectAsState()
                        val currentAudioQuality by homeScreenViewModel.currentAudioQuality.collectAsState()
                        val currentLyrics by homeScreenViewModel.currentLyrics.collectAsState()
                        val currentLyricsSource by homeScreenViewModel.currentLyricsSource.collectAsState()
                        val currentLyricOffsetMs by homeScreenViewModel.currentLyricOffsetMs.collectAsState()
                        val isRefreshing by homeScreenViewModel.isRefreshing.collectAsState()
                        val bitPerfectStatus by PlaybackEngineState.bitPerfectStatus.collectAsState()
                        val outputRouteStatus by PlaybackEngineState.outputRouteStatus.collectAsState()
                        val telemetry by PlaybackEngineState.telemetry.collectAsState()
                        val sleepTimerRemainingSec by PlaybackEngineState.sleepTimerRemainingSec.collectAsState()
                        val stopAfterCurrentTrack by PlaybackEngineState.stopAfterCurrentTrack.collectAsState()
                        val playbackSpeed by PlaybackEngineState.playbackSpeed.collectAsState()
                        var showSettings by remember { mutableStateOf(false) }
                        var showReplay by remember { mutableStateOf(false) }

                        val homeListState = remember { androidx.compose.foundation.lazy.LazyListState() }
                        val newListState = remember { androidx.compose.foundation.lazy.LazyListState() }
                        val playlistsHubListState = remember { androidx.compose.foundation.lazy.LazyListState() }
                        val searchListState = remember { androidx.compose.foundation.lazy.LazyListState() }

                        val context = androidx.compose.ui.platform.LocalContext.current
                        val historyStore = remember(context) { com.music.cue.org.utils.ListeningHistoryStore(context) }
                        var replaySnapshot by remember {
                            mutableStateOf(historyStore.getSnapshot(com.music.cue.org.utils.ReplayTimeframe.LIFETIME))
                        }

                        LaunchedEffect(selectedSong?.id, isPlayingIntended, currentPosition, duration) {
                            historyStore.recordPlaybackProgress(
                                song = selectedSong,
                                durationMs = duration,
                                isPlaying = isPlayingIntended
                            )
                            replaySnapshot = historyStore.getSnapshot(com.music.cue.org.utils.ReplayTimeframe.LIFETIME)
                        }

                        val isDockMorphed by remember(selectedMainTab) {
                            androidx.compose.runtime.derivedStateOf {
                                when (selectedMainTab) {
                                    MainTab.Home -> homeListState.firstVisibleItemIndex > 0 || homeListState.firstVisibleItemScrollOffset > 140
                                    MainTab.New -> newListState.firstVisibleItemIndex > 0 || newListState.firstVisibleItemScrollOffset > 140
                                    MainTab.Playlists -> playlistsHubListState.firstVisibleItemIndex > 0 || playlistsHubListState.firstVisibleItemScrollOffset > 140
                                    MainTab.Search -> searchListState.firstVisibleItemIndex > 0 || searchListState.firstVisibleItemScrollOffset > 140
                                    MainTab.Library -> false
                                }
                            }
                        }

                        LaunchedEffect(homeScreenViewModel) {
                            homeScreenViewModel.scrollToTopEvents.collect { tab ->
                                when (tab) {
                                    MainTab.Home -> homeListState.animateScrollToItem(0)
                                    MainTab.New -> newListState.animateScrollToItem(0)
                                    MainTab.Playlists -> playlistsHubListState.animateScrollToItem(0)
                                    MainTab.Search -> searchListState.animateScrollToItem(0)
                                    MainTab.Library -> Unit // Handled inside HomeScreen (supports List & Grid states)
                                }
                            }
                        }

                        val rootView = androidx.compose.ui.platform.LocalView.current
                        LaunchedEffect(rootView) {
                            rootView.isHapticFeedbackEnabled = true
                        }

                        val hasMiniPlayer = selectedSong != null
                        val sharedBottomPadding = DockLayoutDefaults.listBottomPadding(hasMiniPlayer = hasMiniPlayer)
                        val backdrop = rememberLiquidGlassBackdrop()
                        val expandFractionState = remember { mutableFloatStateOf(0f) }

                        CompositionLocalProvider(
                            LocalLiquidGlassBackdrop provides backdrop,
                            LocalAppSettings provides appSettings
                        ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                        val notifLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.RequestPermission()
                        ) { /* User decision respected silently */ }
                        LaunchedEffect(Unit) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val prefs = UserPrefs(this@MainActivity)
                                val granted = ContextCompat.checkSelfPermission(
                                    this@MainActivity,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted && !prefs.hasRequestedPostNotifications()) {
                                    prefs.markPostNotificationsRequested()
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        }

                        // ONLY the scrolling tab container is recorded into the shared backdrop layer
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .liquidGlassBackdropSource(backdrop)
                                .statusBarsPadding()
                                .navigationBarsPadding()
                        ) {
                            AnimatedContent(
                                targetState = selectedMainTab,
                                transitionSpec = {
                                    if (appSettings.reduceAnimation) {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    } else {
                                        (fadeIn(tween(175)) + scaleIn(tween(175), initialScale = 0.985f)) togetherWith
                                            fadeOut(tween(120))
                                    }
                                },
                                label = "main_tab_transition"
                            ) { tab ->
                            when (tab) {
                                MainTab.Home -> HomeFeedScreen(
                                    allSongs = allSongs,
                                    playlists = playlistsTab,
                                    folders = foldersTab,
                                    albums = albumsTab,
                                    recentlyPlayed = recentlyPlayed,
                                    recentlyAdded = recentlyAdded,
                                    selectedSongId = selectedSong?.id,
                                    isPlaying = isPlaying,
                                    sortOrder = sortOrder,
                                    themeMode = themeMode,
                                    bottomPadding = sharedBottomPadding,
                                    isRefreshing = isRefreshing,
                                    listState = homeListState,
                                    onSongClick = { song, queue, source ->
                                        homeScreenViewModel.onSongSelected(song, queue, source)
                                    },
                                    onShuffleMix = { songs, source ->
                                        homeScreenViewModel.playShuffled(songs, source)
                                    },
                                    onOpenGroup = { groupTab, name, key ->
                                        homeScreenViewModel.openLibraryGroup(groupTab, name, key)
                                    },
                                    onSelectSortOrder = { homeScreenViewModel.setSortOrder(it) },
                                    onSelectThemeMode = { homeScreenViewModel.setThemeMode(it) },
                                    onRescanLibrary = { homeScreenViewModel.refreshSongs(showIndicator = true) },
                                    onOpenSettings = { showSettings = true }
                                )

                                MainTab.New -> NewScreen(
                                    recentlyAddedSongs = recentlyAdded,
                                    albums = albumsTab,
                                    selectedSongId = selectedSong?.id,
                                    isPlaying = isPlaying,
                                    bottomPadding = sharedBottomPadding,
                                    listState = newListState,
                                    onSongClick = { song, queue, source ->
                                        homeScreenViewModel.onSongSelected(song, queue, source)
                                    },
                                    onOpenAlbum = { groupTab, name, key ->
                                        homeScreenViewModel.openLibraryGroup(groupTab, name, key)
                                    }
                                )

                                MainTab.Playlists -> PlaylistsHubScreen(
                                    allSongs = allSongs,
                                    favoriteIds = favoriteIds,
                                    playlists = playlistsTab,
                                    bottomPadding = sharedBottomPadding,
                                    listState = playlistsHubListState,
                                    onShuffleMix = { songs, source ->
                                        homeScreenViewModel.playShuffled(songs, source)
                                    },
                                    onOpenPlaylist = { groupTab, name, key ->
                                        homeScreenViewModel.openLibraryGroup(groupTab, name, key)
                                    },
                                    onCreatePlaylist = { name ->
                                        homeScreenViewModel.createPlaylistAndAddSelected(name)
                                    },
                                    onDeletePlaylist = { name ->
                                        homeScreenViewModel.deletePlaylist(name)
                                    },
                                    onTogglePinPlaylist = { name ->
                                        homeScreenViewModel.togglePinPlaylist(name)
                                    }
                                )

                                MainTab.Library -> HomeScreen(
                                    viewModel = homeScreenViewModel,
                                    onSongClick = {},
                                    onOpenSettings = { showSettings = true },
                                    onOpenReplay = { showReplay = true },
                                    replaySnapshot = replaySnapshot,
                                    isRefreshing = isRefreshing
                                )

                                MainTab.Search -> SearchScreen(
                                    query = searchQuery,
                                    songs = songsTab,
                                    folders = foldersTab,
                                    playlists = playlistsTab,
                                    albums = albumsTab,
                                    artists = artistsTab,
                                    selectedSongId = selectedSong?.id,
                                    isPlaying = isPlaying,
                                    bottomPadding = sharedBottomPadding,
                                    listState = searchListState,
                                    onQueryChange = { homeScreenViewModel.updateSearchQuery(it) },
                                    onSongClick = { song, queue, source ->
                                        homeScreenViewModel.onSongSelected(song, queue, source)
                                    },
                                    onOpenGroup = { groupTab, name, key ->
                                        homeScreenViewModel.openLibraryGroup(groupTab, name, key)
                                    }
                                )
                            }
                            }
                        }

                        // Subtle OLED bottom edge scrim behind floating dock and mini-player
                        if (appSettings.progressiveBlur) {
                            BottomChromeScrim(
                                hasMiniPlayer = hasMiniPlayer,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .graphicsLayer {
                                        alpha = (1f - expandFractionState.floatValue * 1.6f).coerceIn(0f, 1f)
                                    }
                            )
                        }

                        // Floating 4-tab capsule Liquid Glass bottom navigation dock with scroll morph
                        FloatingBottomNavDock(
                            selectedTab = selectedMainTab,
                            onTabSelected = { homeScreenViewModel.onMainTabSelected(it) },
                            isMorphed = isDockMorphed && hasMiniPlayer,
                            onOpenLibraryOrMenu = { homeScreenViewModel.onMainTabSelected(MainTab.Library) },
                            onOpenSearch = { homeScreenViewModel.onMainTabSelected(MainTab.Search) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .graphicsLayer {
                                    val f = expandFractionState.floatValue
                                    alpha = (1f - f * 2.2f).coerceIn(0f, 1f)
                                    translationY = f * 48f
                                }
                        )

                        // Expanding mini-player capsule floating above the dock & full-screen Now Playing
                        if (selectedSong != null) {
                            ExpandingPlayer(
                                song = selectedSong,
                                songs = playbackQueue,
                                sourceLabel = playbackSourceLabel,
                                isPlaying = isPlayingIntended,
                                isFavorite = selectedSong?.id in favoriteIds,
                                shuffleEnabled = shuffleEnabled,
                                repeatMode = repeatMode,
                                currentPosition = currentPosition,
                                duration = duration,
                                audioQuality = currentAudioQuality,
                                lyrics = currentLyrics,
                                playlists = playlistsTab.map { it.name },
                                expandFractionState = expandFractionState,
                                isDockMorphed = isDockMorphed,
                                onTogglePlay = { homeScreenViewModel.togglePlayPause() },
                                onNext = { homeScreenViewModel.next() },
                                onPrevious = { homeScreenViewModel.previous() },
                                onSeek = { homeScreenViewModel.seekTo(it) },
                                onSongSelected = { homeScreenViewModel.onSongSelected(it) },
                                onToggleFavorite = {
                                    selectedSong?.id?.let { homeScreenViewModel.toggleFavorite(it) }
                                },
                                onToggleShuffle = { homeScreenViewModel.toggleShuffle() },
                                onCycleRepeat = { homeScreenViewModel.cycleRepeatMode() },
                                onAddToPlaylist = { songId, name ->
                                    homeScreenViewModel.addSingleSongToPlaylist(songId, name)
                                },
                                onCreatePlaylistAndAdd = { songId, name ->
                                    homeScreenViewModel.createPlaylistAndAddSong(songId, name)
                                },
                                onGoToAlbum = { s ->
                                    homeScreenViewModel.openLibraryGroup(HomeTab.Albums, s.album, s.album)
                                },
                                onGoToArtist = { s ->
                                    homeScreenViewModel.openLibraryGroup(HomeTab.Artists, s.artist, s.artist)
                                },
                                onGoToFolder = { s ->
                                    homeScreenViewModel.openLibraryGroup(HomeTab.Folders, s.folderName, s.folderPath)
                                },
                                lyricOffsetMs = currentLyricOffsetMs,
                                onAdjustLyricOffset = { delta -> homeScreenViewModel.adjustLyricOffset(delta) },
                                onResetLyricOffset = { homeScreenViewModel.resetLyricOffset() },
                                bitPerfectStatus = bitPerfectStatus,
                                outputRouteStatus = outputRouteStatus,
                                telemetry = telemetry,
                                sleepTimerRemainingSec = sleepTimerRemainingSec,
                                stopAfterCurrentTrack = stopAfterCurrentTrack,
                                playbackSpeed = playbackSpeed,
                                onSelectQueueIndex = { idx -> homeScreenViewModel.selectQueueIndex(idx) },
                                onRemoveQueueAt = { idx -> homeScreenViewModel.removeQueueItemAt(idx) },
                                onInsertQueueAt = { idx, s -> homeScreenViewModel.insertQueueItemAt(idx, s) },
                                onMoveQueueItem = { from, to -> homeScreenViewModel.moveQueueItem(from, to) },
                                onPlayNextQueueAt = { idx -> homeScreenViewModel.moveQueueItemToNext(idx) },
                                onClearQueue = { homeScreenViewModel.clearQueue() },
                                onStartSleepTimerMinutes = { mins ->
                                    com.music.cue.org.playback.PlaybackService.instance?.startSleepTimerMinutes(mins)
                                },
                                onToggleStopAfterCurrentTrack = { enabled ->
                                    com.music.cue.org.playback.PlaybackService.instance?.setStopAfterCurrentTrack(enabled)
                                },
                                onCancelSleepTimer = {
                                    com.music.cue.org.playback.PlaybackService.instance?.cancelSleepTimer()
                                },
                                onSelectPlaybackSpeed = { speed ->
                                    com.music.cue.org.playback.PlaybackService.instance?.setPlaybackSpeed(speed)
                                    homeScreenViewModel.updateAppSettings { it.copy(playbackSpeed = speed) }
                                },
                                lyricsSourceLabel = currentLyricsSource,
                                currentQueueIndex = currentQueueIndex,
                                favoriteIds = favoriteIds,
                                onToggleFavoriteSong = { id -> homeScreenViewModel.toggleFavorite(id) },
                                onPlaySongNext = { s -> homeScreenViewModel.playSongNext(s) },
                                onAddSongToQueue = { s -> homeScreenViewModel.addToQueue(listOf(s)) }
                            )
                        }

                        if (showSettings) {
                            Surface(
                                modifier = Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.background,
                                contentColor = MaterialTheme.colorScheme.onBackground
                            ) {
                                SettingsScreen(
                                    settings = appSettings,
                                    themeMode = themeMode,
                                    bitPerfectStatus = bitPerfectStatus,
                                    outputRouteStatus = outputRouteStatus,
                                    onUpdateSettings = { homeScreenViewModel.updateAppSettings(it) },
                                    onSelectThemeMode = { homeScreenViewModel.setThemeMode(it) },
                                    onClose = { showSettings = false }
                                )
                            }
                        }

                        if (showReplay) {
                            com.music.cue.org.screens.replay.ReplayScreen(
                                historyStore = historyStore,
                                allSongs = allSongs,
                                onPlayReplay = { replaySongs, source ->
                                    homeScreenViewModel.onSongSelected(replaySongs.first(), replaySongs, source)
                                    showReplay = false
                                },
                                onOpenSettings = {
                                    showReplay = false
                                    showSettings = true
                                },
                                onClose = { showReplay = false }
                            )
                        }
                        }
                        }
                }
                }
            }
        }
    }
}

// todo: work on secret sauce
