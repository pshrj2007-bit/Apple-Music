package com.music.cue.org.ui.components

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.music.cue.org.data.AudioQualityInfo
import com.music.cue.org.data.Song
import com.music.cue.org.ui.theme.AppleBlueDock
import com.music.cue.org.utils.LocalAppSettings
import com.music.cue.org.utils.LyricLine
import com.music.cue.org.utils.PlayerTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ExpandingPlayer(
    song: Song?,
    songs: List<Song>,
    sourceLabel: String,
    isPlaying: Boolean,
    isFavorite: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    currentPosition: Long,
    duration: Long,
    audioQuality: AudioQualityInfo?,
    lyrics: List<LyricLine>,
    playlists: List<String>,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onSongSelected: (Song) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onAddToPlaylist: (Long, String) -> Unit,
    onCreatePlaylistAndAdd: (Long, String) -> Boolean,
    onGoToAlbum: (Song) -> Unit,
    onGoToArtist: (Song) -> Unit,
    onGoToFolder: (Song) -> Unit,
    modifier: Modifier = Modifier,
    expandFractionState: MutableFloatState? = null,
    lyricOffsetMs: Long = 0L,
    onAdjustLyricOffset: (Long) -> Unit = {},
    onResetLyricOffset: () -> Unit = {},
    bitPerfectStatus: com.music.cue.org.utils.BitPerfectStatus = com.music.cue.org.utils.BitPerfectStatus(),
    outputRouteStatus: com.music.cue.org.utils.OutputRouteStatus = com.music.cue.org.utils.OutputRouteStatus(),
    telemetry: com.music.cue.org.playback.PlaybackTelemetry = com.music.cue.org.playback.PlaybackTelemetry(),
    sleepTimerRemainingSec: Int? = null,
    stopAfterCurrentTrack: Boolean = false,
    playbackSpeed: Float = 1.0f,
    onSelectQueueIndex: ((Int) -> Unit)? = null,
    onRemoveQueueAt: ((Int) -> Song?)? = null,
    onInsertQueueAt: ((Int, Song) -> Unit)? = null,
    onMoveQueueItem: ((Int, Int) -> Unit)? = null,
    onPlayNextQueueAt: ((Int) -> Unit)? = null,
    onClearQueue: (() -> Unit)? = null,
    onStartSleepTimerMinutes: (Int) -> Unit = {},
    onToggleStopAfterCurrentTrack: (Boolean) -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    onSelectPlaybackSpeed: (Float) -> Unit = {},
    isDockMorphed: Boolean = false,
    lyricsSourceLabel: String? = null,
    currentQueueIndex: Int = -1,
    favoriteIds: Set<Long> = emptySet(),
    onToggleFavoriteSong: ((Long) -> Unit)? = null,
    onPlaySongNext: ((Song) -> Unit)? = null,
    onAddSongToQueue: ((Song) -> Unit)? = null
) {
    if (song == null) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val appSettings = LocalAppSettings.current
    val haptics = com.music.cue.org.utils.rememberHapticsManager()
    val coroutineScope = rememberCoroutineScope()
    val glassColors = remember { LiquidGlassDefaults.colors(isDark = true, emphasized = true) }
    val playerBackdrop = rememberLiquidGlassBackdrop()

    val collapsedHeightPx = with(density) { DockLayoutDefaults.MiniPlayerHeight.toPx() }
    val morphFrac by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isDockMorphed) 1f else 0f,
        animationSpec = if (appSettings.reduceAnimation) {
            androidx.compose.animation.core.snap()
        } else {
            androidx.compose.animation.core.spring(
                dampingRatio = 0.80f,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
            )
        },
        label = "mini_player_morph_frac"
    )
    val bottomMarginPx = with(density) {
        lerp(DockLayoutDefaults.MiniPlayerBottomOffset.value, 14f, morphFrac).dp.toPx()
    }
    val navInsetBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val bgArtSizePx = with(density) { 128.dp.roundToPx() }

    var containerHeightPx by remember { mutableFloatStateOf(0f) }

    val swipeLimit = remember(containerHeightPx, navInsetBottomPx, bottomMarginPx) {
        (containerHeightPx - collapsedHeightPx - bottomMarginPx - navInsetBottomPx).coerceAtLeast(0f)
    }

    val offset = remember { Animatable(2000f) }
    var isExpanded by remember { mutableStateOf(false) }
    var isOffsetInitialized by remember { mutableStateOf(false) }

    var isLyricsMode by remember { mutableStateOf(false) }
    var showLyricOffsetBar by remember(song.id) { mutableStateOf(false) }
    var showSpecsSheet by remember { mutableStateOf(false) }
    var showSongInfoSheet by remember { mutableStateOf(false) }
    var songInfoTarget by remember { mutableStateOf<Song?>(null) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showOutputDialog by remember { mutableStateOf(false) }

    // Reset inline lyrics mode cleanly when switching tracks
    LaunchedEffect(song.id) {
        isLyricsMode = false
    }

    LaunchedEffect(swipeLimit) {
        if (swipeLimit > 0 && !isOffsetInitialized) {
            isOffsetInitialized = true
            offset.animateTo(
                swipeLimit,
                tween(durationMillis = 260, easing = FastOutSlowInEasing)
            )
        } else if (isOffsetInitialized && !isExpanded) {
            offset.snapTo(swipeLimit)
        }
    }

    val fractionState = remember(swipeLimit) {
        derivedStateOf {
            if (swipeLimit > 0) (1f - (offset.value / swipeLimit)).coerceIn(0f, 1f) else 1f
        }
    }

    // Drive dock fade without triggering recomposition per frame in MainActivity
    LaunchedEffect(fractionState, expandFractionState) {
        if (expandFractionState != null) {
            snapshotFlow { fractionState.value }.collect { value ->
                expandFractionState.floatValue = value
            }
        }
    }

    val collapsePlayer: () -> Unit = {
        isExpanded = false
        isLyricsMode = false
        coroutineScope.launch {
            if (appSettings.reduceAnimation) {
                offset.snapTo(swipeLimit)
            } else {
                offset.animateTo(
                    swipeLimit,
                    androidx.compose.animation.core.spring(
                        dampingRatio = 0.82f,
                        stiffness = 350f
                    )
                )
            }
        }
    }

    val expandPlayer: () -> Unit = {
        isExpanded = true
        coroutineScope.launch {
            if (appSettings.reduceAnimation) {
                offset.snapTo(0f)
            } else {
                offset.animateTo(
                    0f,
                    androidx.compose.animation.core.spring(
                        dampingRatio = 0.82f,
                        stiffness = 350f
                    )
                )
            }
        }
    }

    BackHandler(enabled = isExpanded) {
        if (isLyricsMode) {
            isLyricsMode = false
        } else {
            collapsePlayer()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned {
                val height = it.size.height.toFloat()
                if (containerHeightPx != height) containerHeightPx = height
            }
    ) {
        if (containerHeightPx > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        val f = fractionState.value
                        translationY = offset.value
                        val radiusDp = lerp(32f, 0f, f).dp
                        clip = f < 0.995f
                        shape = RoundedCornerShape(radiusDp)
                        shadowElevation = if (f < 0.995f) {
                            with(density) { lerp(16f, 0f, f).dp.toPx() }
                        } else {
                            0f
                        }
                        ambientShadowColor = glassColors.ambientShadow
                        spotShadowColor = glassColors.spotShadow
                    }
                    .layout { measurable, constraints ->
                        val f = fractionState.value
                        val collapsedSideDp = lerp(
                            DockLayoutDefaults.DockHorizontalMargin.value,
                            DockLayoutDefaults.MorphedHorizontalSideInset.value,
                            morphFrac
                        )
                        val sideMargin = lerp(collapsedSideDp, 0f, f).dp.roundToPx()
                        val w = (constraints.maxWidth - 2 * sideMargin).coerceAtLeast(0)
                        val h = lerp(collapsedHeightPx, containerHeightPx, f).roundToInt()
                        val placeable = measurable.measure(
                            androidx.compose.ui.unit.Constraints.fixed(w, h)
                        )
                        layout(constraints.maxWidth, h) {
                            placeable.place(sideMargin, 0)
                        }
                    }
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { delta ->
                            coroutineScope.launch {
                                offset.snapTo((offset.value + delta).coerceIn(0f, swipeLimit))
                            }
                        },
                        onDragStopped = { velocity ->
                            val targetValue = if (isExpanded) {
                                if (velocity > 500 || offset.value > 28f) swipeLimit else 0f
                            } else {
                                if (velocity < -500 || offset.value < swipeLimit - 28f) 0f else swipeLimit
                            }
                            val willExpand = targetValue == 0f
                            isExpanded = willExpand
                            if (!willExpand) {
                                isLyricsMode = false
                            }
                            coroutineScope.launch {
                                if (appSettings.reduceAnimation) {
                                    offset.snapTo(targetValue)
                                } else {
                                    offset.animateTo(
                                        targetValue = targetValue,
                                        animationSpec = androidx.compose.animation.core.spring(
                                            dampingRatio = 0.82f,
                                            stiffness = 350f
                                        ),
                                        initialVelocity = velocity
                                    )
                                }
                            }
                        }
                    )
                    .clickable(
                        enabled = !isExpanded,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = expandPlayer
                    )
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val f = fractionState.value

                    // Live blurred backdrop slice for collapsed mini-player capsule (API 31+)
                    if (f < 0.55f) {
                        LiquidGlassBackdropLayer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(DockLayoutDefaults.MiniPlayerHeight)
                                .graphicsLayer {
                                    alpha = (1f - (f / 0.50f)).coerceIn(0f, 1f)
                                },
                            shape = CircleShape,
                            blurRadius = 20.dp
                        )
                    }

                    // Surface chrome: dark OLED sheet fades in; capsule glass rim fades out
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val frac = fractionState.value
                                val glassAlpha = (1f - (frac / 0.52f)).coerceIn(0f, 1f)
                                val radiusPx = lerp(32f, 0f, frac).dp.toPx()
                                val corner = CornerRadius(radiusPx, radiusPx)

                                // Deep OLED base fades in smoothly as the sheet expands
                                drawRect(color = Color(0xFF0A0A0D).copy(alpha = frac))

                                // Translucent capsule glass tint + top-to-bottom specular rim
                                if (glassAlpha > 0.005f) {
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                glassColors.topFill.copy(alpha = glassColors.topFill.alpha * glassAlpha),
                                                glassColors.bottomFill.copy(alpha = glassColors.bottomFill.alpha * glassAlpha)
                                            )
                                        ),
                                        cornerRadius = corner
                                    )
                                    drawRoundRect(
                                        color = Color(0xFF0A0A0D).copy(alpha = 0.28f * glassAlpha),
                                        cornerRadius = corner
                                    )
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0.0f to glassColors.sheenTop.copy(alpha = glassColors.sheenTop.alpha * glassAlpha),
                                                0.48f to Color.Transparent
                                            )
                                        ),
                                        cornerRadius = corner
                                    )
                                    val borderPx = 0.75.dp.toPx()
                                    val halfBorder = borderPx / 2f
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0.0f to glassColors.borderTop.copy(alpha = glassColors.borderTop.alpha * glassAlpha),
                                                0.45f to glassColors.borderMid.copy(alpha = glassColors.borderMid.alpha * glassAlpha),
                                                1.0f to glassColors.borderBottom.copy(alpha = glassColors.borderBottom.alpha * glassAlpha)
                                            )
                                        ),
                                        topLeft = Offset(halfBorder, halfBorder),
                                        size = Size(
                                            (size.width - borderPx).coerceAtLeast(0f),
                                            (size.height - borderPx).coerceAtLeast(0f)
                                        ),
                                        cornerRadius = CornerRadius(
                                            (radiusPx - halfBorder).coerceAtLeast(0f),
                                            (radiusPx - halfBorder).coerceAtLeast(0f)
                                        ),
                                        style = Stroke(width = borderPx)
                                    )
                                }
                            }
                    )

                    // Dedicated full-bleed blurred background artwork / Glassy mesh layer (Haze 2 source)
                    if (f > 0.04f) {
                        val rawAccentColor = com.music.cue.org.ui.theme.rememberArtworkAccentTint(
                            artworkUri = song.albumArtUri,
                            fallback = AppleBlueDock
                        )
                        val accentColor by androidx.compose.animation.animateColorAsState(
                            targetValue = rawAccentColor,
                            animationSpec = tween(
                                durationMillis = if (appSettings.reduceAnimation) 0 else 350,
                                easing = FastOutSlowInEasing
                            ),
                            label = "player_bg_accent_crossfade"
                        )
                        val isGlassy = appSettings.playerTheme == PlayerTheme.GLASSY
                        val isSimple = appSettings.playerTheme == PlayerTheme.SIMPLE

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .liquidGlassBackdropSource(playerBackdrop)
                                .graphicsLayer { alpha = ((f - 0.04f) / 0.56f).coerceIn(0f, 1f) }
                        ) {
                            if (song.albumArtUri != null && !isSimple) {
                                val useLiveBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                    !appSettings.reduceDynamicBlur &&
                                    !appSettings.fullScreenCoverArt
                                val bgModifier = if (useLiveBlur) {
                                    Modifier
                                        .fillMaxSize()
                                        .blur(
                                            when {
                                                isGlassy -> 68.dp
                                                appSettings.playerTheme == PlayerTheme.LEGACY -> 72.dp
                                                else -> 58.dp
                                            }
                                        )
                                } else {
                                    Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            alpha = if (appSettings.fullScreenCoverArt) 0.72f else 0.42f
                                        }
                                }
                                AsyncImage(
                                    model = remember(song.albumArtUri, bgArtSizePx) {
                                        ImageRequest.Builder(context)
                                            .data(song.albumArtUri)
                                            .crossfade(!appSettings.reduceAnimation)
                                            .size(bgArtSizePx, bgArtSizePx)
                                            .build()
                                    },
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = bgModifier
                                )
                            }

                            if (isGlassy && !appSettings.disableBlendEffects) {
                                GlassyMeshBackdrop(
                                    accent = accentColor,
                                    animate = !appSettings.reduceAnimation && isExpanded,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Black.copy(alpha = if (isSimple) 0.92f else if (isGlassy) 0.34f else 0.48f),
                                            0.45f to Color.Black.copy(alpha = if (isSimple) 0.94f else if (isGlassy) 0.28f else 0.36f),
                                            0.78f to Color.Black.copy(alpha = if (isSimple) 0.96f else if (isGlassy) 0.56f else 0.64f),
                                            1.0f to Color.Black.copy(alpha = if (isGlassy) 0.84f else 0.90f)
                                        )
                                    )
                            )
                        }
                    }

                    // Collapsed mini-player capsule (no bottom progress bar)
                    if (f < 0.72f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(DockLayoutDefaults.MiniPlayerHeight)
                                .graphicsLayer {
                                    alpha = (1f - (f / 0.52f)).coerceIn(0f, 1f)
                                }
                        ) {
                            MiniPlayerContent(
                                song = song,
                                isPlaying = isPlaying,
                                onTogglePlay = {
                                    haptics.tap()
                                    onTogglePlay()
                                },
                                onNext = {
                                    haptics.tap()
                                    onNext()
                                },
                                onPrevious = {
                                    haptics.tap()
                                    onPrevious()
                                }
                            )
                        }
                    }

                    // Full expanded Now Playing screen (razor sharp, never blurred)
                    if (f > 0.18f) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            LocalLiquidGlassBackdrop provides playerBackdrop
                        ) {
                            PlayerPageContent(
                                song = song,
                                sourceLabel = sourceLabel,
                                isPlaying = isPlaying,
                                isFavorite = isFavorite,
                                currentPosition = currentPosition,
                                duration = duration,
                                audioQuality = audioQuality,
                                lyrics = lyrics,
                                isLyricsMode = isLyricsMode,
                                onCollapse = collapsePlayer,
                                onTogglePlay = onTogglePlay,
                                onNext = onNext,
                                onPrevious = onPrevious,
                                onSeek = onSeek,
                                onToggleFavorite = onToggleFavorite,
                                onOpenMore = { showMoreSheet = true },
                                onOpenSpecs = { showSpecsSheet = true },
                                onToggleLyrics = { isLyricsMode = !isLyricsMode },
                                onOpenOutput = { showOutputDialog = true },
                                onOpenQueue = { showQueueSheet = true },
                                lyricOffsetMs = lyricOffsetMs,
                                onAdjustLyricOffset = onAdjustLyricOffset,
                                onResetLyricOffset = onResetLyricOffset,
                                lyricsSourceLabel = lyricsSourceLabel,
                                showLyricOffsetBar = showLyricOffsetBar,
                                playbackSpeed = playbackSpeed,
                                outputDeviceName = if (outputRouteStatus.isUsbDevice && outputRouteStatus.activeDeviceName.isNotBlank()) {
                                    outputRouteStatus.activeDeviceName
                                } else {
                                    "This phone"
                                },
                                modifier = Modifier
                                    .navigationBarsPadding()
                                    .graphicsLayer {
                                        val enterAlpha = ((f - 0.18f) / 0.68f).coerceIn(0f, 1f)
                                        alpha = enterAlpha
                                        val s = lerp(0.96f, 1f, enterAlpha)
                                        scaleX = s
                                        scaleY = s
                                    }
                            )

                            if (showMoreSheet) {
                                NowPlayingMorePopover(
                                    song = song,
                                    isFavorite = isFavorite,
                                    playlists = playlists,
                                    qualityInfo = audioQuality,
                                    telemetry = telemetry,
                                    outputRouteStatus = outputRouteStatus,
                                    bitPerfectStatus = bitPerfectStatus,
                                    lyricOffsetMs = lyricOffsetMs,
                                    onToggleFavorite = onToggleFavorite,
                                    onAddToPlaylist = onAddToPlaylist,
                                    onCreatePlaylistAndAdd = onCreatePlaylistAndAdd,
                                    onPlayNext = { onPlaySongNext?.invoke(song) },
                                    onAddToQueue = { onAddSongToQueue?.invoke(song) },
                                    onOpenSongInfo = {
                                        songInfoTarget = song
                                        showSongInfoSheet = true
                                    },
                                    onOpenSleepTimer = { showSleepTimerSheet = true },
                                    onOpenLyricsOffset = {
                                        isLyricsMode = true
                                        showLyricOffsetBar = true
                                    },
                                    onDismiss = { showMoreSheet = false }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSpecsSheet) {
        AudioSpecsSheet(
            song = song,
            qualityInfo = audioQuality,
            onDismiss = { showSpecsSheet = false },
            bitPerfectStatus = bitPerfectStatus,
            outputRouteStatus = outputRouteStatus,
            telemetry = telemetry
        )
    }

    if (showSongInfoSheet) {
        val targetInfoSong = songInfoTarget ?: song
        SongInfoSheet(
            song = targetInfoSong,
            qualityInfo = if (targetInfoSong.id == song.id) audioQuality else null,
            onDismiss = {
                showSongInfoSheet = false
                songInfoTarget = null
            }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            remainingSeconds = sleepTimerRemainingSec,
            stopAfterTrack = stopAfterCurrentTrack,
            onStartMinutes = onStartSleepTimerMinutes,
            onToggleStopAfterTrack = onToggleStopAfterCurrentTrack,
            onCancel = onCancelSleepTimer,
            onDismiss = { showSleepTimerSheet = false }
        )
    }

    if (showSpeedSheet) {
        PlaybackSpeedSheet(
            currentSpeed = playbackSpeed,
            onSelectSpeed = onSelectPlaybackSpeed,
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            queue = songs,
            currentSongId = song.id,
            currentQueueIndex = currentQueueIndex,
            favoriteIds = favoriteIds,
            playlists = playlists,
            onToggleFavoriteSong = onToggleFavoriteSong,
            onAddSongToPlaylist = onAddToPlaylist,
            onCreatePlaylistAndAddSong = onCreatePlaylistAndAdd,
            onOpenSongInfoFor = { target ->
                songInfoTarget = target
                showSongInfoSheet = true
            },
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            sourceLabel = sourceLabel,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onSongClick = onSongSelected,
            onSelectQueueIndex = onSelectQueueIndex,
            onRemoveAt = onRemoveQueueAt,
            onInsertAt = onInsertQueueAt,
            onMoveItem = onMoveQueueItem,
            onPlayNextAt = onPlayNextQueueAt,
            onClearQueue = onClearQueue,
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showOutputDialog) {
        AudioOutputDialog(
            context = context,
            onDismiss = { showOutputDialog = false }
        )
    }
}

@Composable
private fun GlassyMeshBackdrop(
    accent: Color,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "glassy_mesh")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 6.2831855f,
            animationSpec = infiniteRepeatable(
                animation = tween<Float>(durationMillis = 18_000, easing = LinearEasing)
            ),
            label = "mesh_phase"
        ).value
    } else {
        0f
    }

    val blob2 = remember(accent) {
        Color(
            red = (accent.red * 0.72f + 0.14f).coerceIn(0f, 1f),
            green = (accent.green * 0.56f + 0.22f).coerceIn(0f, 1f),
            blue = (accent.blue * 0.85f + 0.18f).coerceIn(0f, 1f),
            alpha = 0.55f
        )
    }
    val blob3 = remember(accent) {
        Color(
            red = (accent.red * 0.52f + 0.08f).coerceIn(0f, 1f),
            green = (accent.green * 0.74f + 0.16f).coerceIn(0f, 1f),
            blue = (accent.blue * 0.62f + 0.24f).coerceIn(0f, 1f),
            alpha = 0.48f
        )
    }

    Box(
        modifier = modifier.drawBehind {
            val w = size.width
            val h = size.height
            val sinP = kotlin.math.sin(phase)
            val cosP = kotlin.math.cos(phase)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.62f), Color.Transparent),
                    center = Offset(w * (0.24f + 0.10f * sinP), h * (0.22f + 0.08f * cosP)),
                    radius = maxOf(w, h) * 0.68f
                ),
                center = Offset(w * (0.24f + 0.10f * sinP), h * (0.22f + 0.08f * cosP)),
                radius = maxOf(w, h) * 0.68f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(blob2, Color.Transparent),
                    center = Offset(w * (0.78f - 0.10f * cosP), h * (0.42f + 0.10f * sinP)),
                    radius = maxOf(w, h) * 0.64f
                ),
                center = Offset(w * (0.78f - 0.10f * cosP), h * (0.42f + 0.10f * sinP)),
                radius = maxOf(w, h) * 0.64f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(blob3, Color.Transparent),
                    center = Offset(w * (0.46f + 0.12f * cosP), h * (0.82f - 0.08f * sinP)),
                    radius = maxOf(w, h) * 0.72f
                ),
                center = Offset(w * (0.46f + 0.12f * cosP), h * (0.82f - 0.08f * sinP)),
                radius = maxOf(w, h) * 0.72f
            )
        }
    )
}

@Composable
private fun AudioOutputDialog(
    context: Context,
    onDismiss: () -> Unit
) {
    val outputs = remember(context) {
        runCatching {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val labels = devices.mapNotNull { info ->
                val raw = info.productName?.toString()?.trim().orEmpty()
                when (info.type) {
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO ->
                        raw.ifBlank { "Bluetooth Audio" }
                    AudioDeviceInfo.TYPE_USB_HEADSET,
                    AudioDeviceInfo.TYPE_USB_DEVICE ->
                        raw.ifBlank { "USB Audio" }
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES ->
                        raw.ifBlank { "Wired Headphones" }
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ->
                        "This phone speaker"
                    else -> null
                }
            }.distinct()
            if (labels.isEmpty()) listOf("This phone speaker") else labels
        }.getOrDefault(listOf("This phone speaker"))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Cast,
                    contentDescription = null,
                    tint = AppleBlueDock,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Audio Output", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column {
                outputs.forEachIndexed { idx, name ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speaker,
                            contentDescription = null,
                            tint = if (idx == 0) AppleBlueDock else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = name,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        if (idx == 0) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Active output",
                                tint = AppleBlueDock,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = AppleBlueDock)
            }
        }
    )
}
