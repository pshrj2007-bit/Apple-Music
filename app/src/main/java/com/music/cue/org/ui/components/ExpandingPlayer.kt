package com.music.cue.org.ui.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.music.cue.org.data.AudioQualityInfo
import com.music.cue.org.data.Song
import com.music.cue.org.utils.LyricLine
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
) {
    if (song == null) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val glassColors = remember { LiquidGlassDefaults.colors(isDark = true, emphasized = true) }

    val collapsedHeightPx = with(density) { DockLayoutDefaults.MiniPlayerHeight.toPx() }
    val bottomMarginPx = with(density) { DockLayoutDefaults.MiniPlayerBottomOffset.toPx() }
    val navInsetBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()

    var containerHeightPx by remember { mutableFloatStateOf(0f) }

    val swipeLimit = remember(containerHeightPx, navInsetBottomPx) {
        (containerHeightPx - collapsedHeightPx - bottomMarginPx - navInsetBottomPx).coerceAtLeast(0f)
    }

    val offset = remember { Animatable(2000f) }
    var isExpanded by remember { mutableStateOf(false) }
    var isOffsetInitialized by remember { mutableStateOf(false) }

    var showSpecsSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(swipeLimit) {
        if (swipeLimit > 0 && !isOffsetInitialized) {
            isOffsetInitialized = true
            offset.animateTo(
                swipeLimit,
                spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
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

    val collapsePlayer: () -> Unit = {
        isExpanded = false
        coroutineScope.launch {
            offset.animateTo(swipeLimit, spring(stiffness = Spring.StiffnessMediumLow))
        }
    }

    BackHandler(enabled = isExpanded) {
        collapsePlayer()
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
                        translationY = offset.value
                        val f = fractionState.value
                        val radiusDp = lerp(24f, 0f, f).dp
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
                    .drawBehind {
                        val f = fractionState.value
                        val glassAlpha = (1f - (f / 0.55f)).coerceIn(0f, 1f)
                        val radiusPx = lerp(24f, 0f, f).dp.toPx()
                        val corner = CornerRadius(radiusPx, radiusPx)

                        // Deep OLED base fades in smoothly as the sheet expands
                        drawRect(color = Color(0xFF0A0A0D).copy(alpha = f))

                        // Darker translucent OLED Liquid Glass chrome for collapsed mini-player pill
                        if (glassAlpha > 0.005f) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF1C1C22).copy(alpha = 0.88f * glassAlpha),
                                        Color(0xFF101014).copy(alpha = 0.92f * glassAlpha)
                                    )
                                ),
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
                            val borderPx = 1.dp.toPx()
                            val halfBorder = borderPx / 2f
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colorStops = arrayOf(
                                        0.0f to glassColors.borderTop.copy(alpha = glassColors.borderTop.alpha * glassAlpha),
                                        0.42f to glassColors.borderMid.copy(alpha = glassColors.borderMid.alpha * glassAlpha),
                                        1.0f to glassColors.borderBottom.copy(alpha = glassColors.borderBottom.alpha * glassAlpha)
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(size.width * 0.35f, size.height)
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
                    .layout { measurable, constraints ->
                        val f = fractionState.value
                        val sideMargin = lerp(16f, 0f, f).dp.roundToPx()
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
                            coroutineScope.launch { offset.snapTo((offset.value + delta).coerceIn(0f, swipeLimit)) }
                        },
                        onDragStopped = { velocity ->
                            val targetValue = if (isExpanded) {
                                if (velocity > 500 || offset.value > 24f) swipeLimit else 0f
                            } else {
                                if (velocity < -500 || offset.value < swipeLimit - 24f) 0f else swipeLimit
                            }
                            isExpanded = targetValue == 0f
                            coroutineScope.launch {
                                offset.animateTo(targetValue, spring(stiffness = Spring.StiffnessMediumLow))
                            }
                        }
                    )
                    .clickable(
                        enabled = !isExpanded,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        isExpanded = true
                        coroutineScope.launch {
                            offset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                        }
                    }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val f = fractionState.value

                    // Dedicated full-bleed blurred background artwork layer (API 31+ blur only here)
                    if (f > 0.04f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = ((f - 0.04f) / 0.6f).coerceIn(0f, 1f) }
                        ) {
                            if (song.albumArtUri != null) {
                                val bgModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    Modifier
                                        .fillMaxSize()
                                        .blur(56.dp)
                                } else {
                                    Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = 0.45f }
                                }
                                AsyncImage(
                                    model = remember(song.albumArtUri) {
                                        ImageRequest.Builder(context)
                                            .data(song.albumArtUri)
                                            .crossfade(true)
                                            .size(256, 256)
                                            .build()
                                    },
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = bgModifier
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Black.copy(alpha = 0.46f),
                                            0.45f to Color.Black.copy(alpha = 0.34f),
                                            0.78f to Color.Black.copy(alpha = 0.62f),
                                            1.0f to Color.Black.copy(alpha = 0.86f)
                                        )
                                    )
                            )
                        }
                    }

                    // Collapsed mini-player pill
                    if (f < 0.72f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(DockLayoutDefaults.MiniPlayerHeight)
                                .graphicsLayer {
                                    alpha = (1f - (f / 0.55f)).coerceIn(0f, 1f)
                                }
                        ) {
                            MiniPlayerContent(
                                song = song,
                                isPlaying = isPlaying,
                                onTogglePlay = onTogglePlay,
                                onNext = onNext
                            )
                            CustomLinearProgressIndicator(
                                progress = if (duration > 0) currentPosition.toFloat() / duration else 0f,
                                progressColor = Color.White.copy(alpha = 0.88f),
                                backgroundColor = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp)
                                    .padding(bottom = 1.dp)
                                    .height(2.dp),
                                clipShape = RoundedCornerShape(1.dp)
                            )
                        }
                    }

                    // Full expanded Now Playing screen (razor sharp, never blurred)
                    if (f > 0.25f) {
                        PlayerPageContent(
                            song = song,
                            sourceLabel = sourceLabel,
                            isPlaying = isPlaying,
                            isFavorite = isFavorite,
                            currentPosition = currentPosition,
                            duration = duration,
                            audioQuality = audioQuality,
                            lyrics = lyrics,
                            isLyricsSheetOpen = showLyricsSheet,
                            onCollapse = collapsePlayer,
                            onTogglePlay = onTogglePlay,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onSeek = onSeek,
                            onToggleFavorite = onToggleFavorite,
                            onOpenMore = { showMoreSheet = true },
                            onOpenSpecs = { showSpecsSheet = true },
                            onOpenLyrics = { showLyricsSheet = true },
                            onOpenQueue = { showQueueSheet = true },
                            modifier = Modifier
                                .navigationBarsPadding()
                                .graphicsLayer {
                                    alpha = ((f - 0.25f) / 0.65f).coerceIn(0f, 1f)
                                }
                        )
                    }
                }
            }
        }
    }

    if (showSpecsSheet) {
        AudioSpecsSheet(
            song = song,
            qualityInfo = audioQuality,
            onDismiss = { showSpecsSheet = false }
        )
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            queue = songs,
            currentSongId = song.id,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onSongClick = onSongSelected,
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showMoreSheet) {
        MoreActionsSheet(
            song = song,
            playlists = playlists,
            onAddToPlaylist = onAddToPlaylist,
            onCreatePlaylistAndAdd = onCreatePlaylistAndAdd,
            onGoToAlbum = {
                collapsePlayer()
                onGoToAlbum(song)
            },
            onGoToArtist = {
                collapsePlayer()
                onGoToArtist(song)
            },
            onGoToFolder = {
                collapsePlayer()
                onGoToFolder(song)
            },
            onOpenSpecs = { showSpecsSheet = true },
            onDismiss = { showMoreSheet = false }
        )
    }

    if (showLyricsSheet) {
        LyricsBottomSheet(
            song = song,
            lyrics = lyrics,
            currentPositionMs = currentPosition,
            onSeek = onSeek,
            onDismiss = { showLyricsSheet = false }
        )
    }
}
