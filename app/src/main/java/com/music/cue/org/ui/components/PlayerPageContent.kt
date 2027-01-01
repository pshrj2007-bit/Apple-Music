package com.music.cue.org.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import android.content.Intent
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import android.os.Build
import androidx.compose.ui.draw.blur
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.music.cue.org.R
import com.music.cue.org.data.AudioQualityInfo
import com.music.cue.org.data.AudioQualityTier
import com.music.cue.org.data.Song
import com.music.cue.org.utils.LocalAppSettings
import com.music.cue.org.utils.LrcParser
import com.music.cue.org.utils.LyricLine
import com.music.cue.org.utils.PlayerTheme
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import kotlinx.coroutines.delay

@Composable
fun MiniPlayerContent(
    song: Song,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    onPrevious: () -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val appSettings = LocalAppSettings.current
    val haptics = com.music.cue.org.utils.rememberHapticsManager()
    val thumbPx = with(density) { 34.dp.roundToPx() }
    val swipeThresholdPx = with(density) { 54.dp.toPx() }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var lastSwipeDirection by remember { mutableStateOf(1) }
    val animatedDragX by animateFloatAsState(
        targetValue = dragOffsetX,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "mini_player_drag_x"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(DockLayoutDefaults.MiniPlayerHeight)
            .clipToBounds()
            .pointerInput(song.id) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onDragCancel = {
                        totalDrag = 0f
                        dragOffsetX = 0f
                    },
                    onDragEnd = {
                        when {
                            totalDrag <= -swipeThresholdPx -> {
                                lastSwipeDirection = 1
                                haptics.tap()
                                onNext()
                            }
                            totalDrag >= swipeThresholdPx -> {
                                lastSwipeDirection = -1
                                haptics.tap()
                                onPrevious()
                            }
                        }
                        totalDrag = 0f
                        dragOffsetX = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        totalDrag += dragAmount
                        dragOffsetX = (totalDrag * 0.42f).coerceIn(-68f, 68f)
                    }
                )
            }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedContent(
            targetState = song,
            transitionSpec = {
                if (appSettings.reduceAnimation) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val dir = if (lastSwipeDirection >= 0) 1 else -1
                    (slideInHorizontally(
                        animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                        initialOffsetX = { fullWidth -> dir * (fullWidth / 3) }
                    ) + fadeIn(tween(170))) togetherWith (slideOutHorizontally(
                        animationSpec = tween(150),
                        targetOffsetX = { fullWidth -> -dir * (fullWidth / 3) }
                    ) + fadeOut(tween(130)))
                }
            },
            modifier = Modifier
                .weight(1f)
                .graphicsLayer { translationX = animatedDragX },
            label = "mini_player_track_transition"
        ) { targetSong ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (targetSong.albumArtUri != null) {
                        AsyncImage(
                            model = remember(targetSong.albumArtUri, thumbPx) {
                                ImageRequest.Builder(context)
                                    .data(targetSong.albumArtUri)
                                    .crossfade(true)
                                    .size(thumbPx, thumbPx)
                                    .build()
                            },
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clipToBounds()
                ) {
                    Text(
                        text = targetSong.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            lineHeight = 15.sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = targetSong.artist,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.sp,
                            lineHeight = 13.sp
                        ),
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        IconButton(
            onClick = {
                haptics.tap()
                onTogglePlay()
            },
            modifier = Modifier
                .size(34.dp)
                .aspectRatio(1f)
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        IconButton(
            onClick = {
                lastSwipeDirection = 1
                haptics.tap()
                onNext()
            },
            modifier = Modifier
                .size(34.dp)
                .aspectRatio(1f)
        ) {
            Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Next",
                tint = Color.White,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
fun PlayerPageContent(
    song: Song,
    sourceLabel: String,
    isPlaying: Boolean,
    isFavorite: Boolean,
    currentPosition: Long,
    duration: Long,
    audioQuality: AudioQualityInfo?,
    lyrics: List<LyricLine>,
    isLyricsMode: Boolean,
    onCollapse: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenSpecs: () -> Unit,
    onToggleLyrics: () -> Unit,
    onOpenOutput: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
    lyricOffsetMs: Long = 0L,
    onAdjustLyricOffset: (Long) -> Unit = {},
    onResetLyricOffset: () -> Unit = {},
    outputDeviceName: String = "This phone",
    lyricsSourceLabel: String? = null,
    showLyricOffsetBar: Boolean = false,
    playbackSpeed: Float = 1f
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val appSettings = LocalAppSettings.current
    val haptics = com.music.cue.org.utils.rememberHapticsManager()
    val maybeHaptic: () -> Unit = { haptics.tap() }
    val rawArtworkAccent = if (appSettings.reduceAnimation) {
        com.music.cue.org.ui.theme.AppleBlueDock
    } else {
        com.music.cue.org.ui.theme.rememberArtworkAccentTint(
            artworkUri = song.albumArtUri,
            fallback = com.music.cue.org.ui.theme.AppleBlueDock
        )
    }
    val artworkAccent by animateColorAsState(
        targetValue = rawArtworkAccent,
        animationSpec = tween(durationMillis = if (appSettings.reduceAnimation) 0 else 350, easing = FastOutSlowInEasing),
        label = "artwork_accent_crossfade"
    )

    // AudioManager volume sync (respects isVolumeFixed)
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val isVolumeFixed = remember(audioManager) {
        runCatching { audioManager?.isVolumeFixed ?: false }.getOrDefault(false)
    }
    val maxStreamVolume = remember(audioManager) {
        runCatching { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15 }
            .getOrDefault(15)
            .coerceAtLeast(1)
    }
    var volumeFraction by remember(audioManager, outputDeviceName) {
        val current = runCatching { audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxStreamVolume / 2) }
            .getOrDefault(maxStreamVolume / 2)
        mutableFloatStateOf((current.toFloat() / maxStreamVolume.toFloat()).coerceIn(0f, 1f))
    }

    // Auto-immersive full-screen lyrics idle state
    var immersiveControlsHidden by remember(song.id) { mutableStateOf(false) }
    var lastLyricsInteractionMs by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isLyricsMode, isPlaying, lastLyricsInteractionMs) {
        if (!isLyricsMode) {
            immersiveControlsHidden = false
            return@LaunchedEffect
        }
        if (isPlaying) {
            delay(4_000L)
            immersiveControlsHidden = true
        }
    }

    // Horizontal swipe-to-skip on Now Playing cover
    var coverSwipeOffsetX by remember(song.id) { mutableFloatStateOf(0f) }
    val animatedCoverSwipeX by animateFloatAsState(
        targetValue = coverSwipeOffsetX,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
        label = "cover_swipe_x"
    )
    val coverSwipeThresholdPx = with(density) { 82.dp.toPx() }

    val artPauseScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.90f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "album_art_pause_scale"
    )

    // Smooth ~310ms morph between Hero artwork view (0f) and Inline Lyrics view (1f)
    val lyricsMorph by animateFloatAsState(
        targetValue = if (isLyricsMode) 1f else 0f,
        animationSpec = tween(durationMillis = if (appSettings.reduceAnimation) 0 else 310, easing = FastOutSlowInEasing),
        label = "lyrics_morph"
    )

    // Speed-aware live position anchored strictly to Media3's currentPosition (zero drift at 0.5x–2.0x)
    val safeSpeed = playbackSpeed.coerceIn(0.5f, 2.0f)
    var anchorPositionMs by remember(song.id) {
        androidx.compose.runtime.mutableLongStateOf(currentPosition)
    }
    var anchorElapsedMs by remember(song.id) {
        androidx.compose.runtime.mutableLongStateOf(android.os.SystemClock.elapsedRealtime())
    }
    var liveLyricsPositionMs by remember(song.id) {
        androidx.compose.runtime.mutableLongStateOf(currentPosition)
    }
    var pendingSeekTargetMs by remember(song.id) {
        androidx.compose.runtime.mutableStateOf<Long?>(null)
    }
    var pendingSeekUntilMs by remember(song.id) {
        androidx.compose.runtime.mutableLongStateOf(0L)
    }
    var autoScrollPausedUntilMs by remember(song.id) { androidx.compose.runtime.mutableLongStateOf(0L) }
    var seekScrollTrigger by remember(song.id) { androidx.compose.runtime.mutableIntStateOf(0) }

    val seekOptimistic: (Long) -> Unit = { targetMs ->
        val safe = targetMs.coerceAtLeast(0L)
        val now = android.os.SystemClock.elapsedRealtime()
        pendingSeekTargetMs = safe
        pendingSeekUntilMs = System.currentTimeMillis() + 900L
        anchorPositionMs = safe
        anchorElapsedMs = now
        liveLyricsPositionMs = safe
        autoScrollPausedUntilMs = 0L
        seekScrollTrigger++
        onSeek(safe)
    }
    LaunchedEffect(currentPosition, song.id, isPlaying, safeSpeed) {
        val now = android.os.SystemClock.elapsedRealtime()
        val target = pendingSeekTargetMs
        if (target != null && System.currentTimeMillis() < pendingSeekUntilMs) {
            if (kotlin.math.abs(currentPosition - target) <= 750L) {
                pendingSeekTargetMs = null
                anchorPositionMs = currentPosition
                anchorElapsedMs = now
                liveLyricsPositionMs = currentPosition
            }
        } else {
            pendingSeekTargetMs = null
            anchorPositionMs = currentPosition
            anchorElapsedMs = now
            liveLyricsPositionMs = currentPosition
        }
    }
    LaunchedEffect(isLyricsMode, isPlaying, song.id, safeSpeed) {
        if (isLyricsMode && isPlaying) {
            while (true) {
                delay(50L)
                val deltaWallMs = (android.os.SystemClock.elapsedRealtime() - anchorElapsedMs).coerceAtLeast(0L)
                liveLyricsPositionMs = (anchorPositionMs + (deltaWallMs * safeSpeed).toLong()).coerceAtLeast(0L)
            }
        } else {
            liveLyricsPositionMs = anchorPositionMs
        }
    }

    val isSyncedLyrics = remember(lyrics) { LrcParser.isSynced(lyrics) }
    val activeLyricIndex = remember(lyrics, liveLyricsPositionMs, isSyncedLyrics, lyricOffsetMs, song.id) {
        if (isSyncedLyrics) LrcParser.findActiveIndex(lyrics, (liveLyricsPositionMs + lyricOffsetMs).coerceAtLeast(0L)) else -1
    }
    val lyricsListState = rememberLazyListState()
    var lyricsViewportHeightPx by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(lyricsListState.isScrollInProgress) {
        if (lyricsListState.isScrollInProgress) {
            autoScrollPausedUntilMs = System.currentTimeMillis() + 3500L
            immersiveControlsHidden = false
            lastLyricsInteractionMs = System.currentTimeMillis()
        }
    }
    LaunchedEffect(activeLyricIndex, isLyricsMode, lyricsViewportHeightPx, seekScrollTrigger, song.id) {
        if (isLyricsMode && isSyncedLyrics && activeLyricIndex in lyrics.indices) {
            val isExplicitSeek = seekScrollTrigger > 0 && System.currentTimeMillis() < pendingSeekUntilMs
            if (isExplicitSeek || System.currentTimeMillis() >= autoScrollPausedUntilMs) {
                // Glide active line into the upper-third focal area
                val upperThirdOffset = -(lyricsViewportHeightPx * 0.24f).toInt()
                if (appSettings.reduceAnimation || isExplicitSeek) {
                    lyricsListState.scrollToItem(index = activeLyricIndex, scrollOffset = upperThirdOffset)
                } else {
                    lyricsListState.animateScrollToItem(index = activeLyricIndex, scrollOffset = upperThirdOffset)
                }
            }
        }
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    val safeDuration = duration.coerceAtLeast(1L)
    val displayPosition = if (isScrubbing) {
        (scrubFraction * safeDuration).toLong().coerceIn(0L, safeDuration)
    } else {
        currentPosition.coerceIn(0L, safeDuration)
    }
    val progressFraction = (displayPosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val remainingMs = (duration - displayPosition).coerceAtLeast(0L)

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 10.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top drag handle + Playing from [Source]
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.34f))
                .clickable(onClick = onCollapse)
        )
        if (!isLyricsMode && sourceLabel.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Playing from $sourceLabel",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        // Upper morphing region: Hero Artwork + Metadata OR Compact Header + Synced Lyrics
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val containerW = maxWidth
            val containerH = maxHeight
            val compactArtSize = 52.dp
            val metadataRowHeight = 72.dp
            val heroArtSize = minOf(containerW, (containerH - metadataRowHeight - 28.dp).coerceAtLeast(140.dp))
            val heroArtTop = ((containerH - metadataRowHeight - heroArtSize) / 2f).coerceAtLeast(0.dp)
            val heroArtLeft = (containerW - heroArtSize) / 2f

            val heroArtSizePx = with(density) { heroArtSize.roundToPx().coerceAtLeast(128) }
            val heroArtTopPx = with(density) { heroArtTop.toPx() }
            val heroArtLeftPx = with(density) { heroArtLeft.toPx() }
            val compactScale = (compactArtSize.value / heroArtSize.value).coerceIn(0.05f, 1f)

            // Synced lyrics pane fading into freed center space when Lyrics mode is active
            if (lyricsMorph > 0.02f) {
                lyricsViewportHeightPx = with(density) { (containerH - compactArtSize - 28.dp).coerceAtLeast(100.dp).toPx() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = compactArtSize + 18.dp, bottom = 10.dp)
                        .graphicsLayer {
                            alpha = ((lyricsMorph - 0.12f) / 0.88f).coerceIn(0f, 1f)
                            translationY = lerp(26f, 0f, lyricsMorph)
                        }
                        .pointerInput(isLyricsMode) {
                            detectTapGestures {
                                haptics.tap()
                                immersiveControlsHidden = !immersiveControlsHidden
                                lastLyricsInteractionMs = System.currentTimeMillis()
                            }
                        }
                ) {
                    if (lyrics.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No embedded lyrics found",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.60f)
                            )
                        }
                    } else {
                        val effectiveLyricsPosMs = (liveLyricsPositionMs + lyricOffsetMs).coerceAtLeast(0L)
                        Column(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = lyricsListState,
                                contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                itemsIndexed(
                                    items = lyrics,
                                    key = { idx, line -> "lyr_${idx}_${line.timestampMs}" },
                                    contentType = { _, _ -> "lyric_line" }
                                ) { idx, line ->
                                    val isActive = isSyncedLyrics && idx == activeLyricIndex
                                    val distance = if (isSyncedLyrics && activeLyricIndex >= 0) {
                                        kotlin.math.abs(idx - activeLyricIndex)
                                    } else 0
                                    val isBelowActive = isSyncedLyrics && activeLyricIndex >= 0 && idx > activeLyricIndex
                                    val lineAlpha by animateFloatAsState(
                                        targetValue = when {
                                            !isSyncedLyrics -> 0.88f
                                            isActive -> 1f
                                            line.isBackgroundVocal -> 0.34f
                                            distance == 1 -> if (isBelowActive) 0.42f else 0.38f
                                            distance == 2 -> if (isBelowActive) 0.36f else 0.28f
                                            else -> 0.24f
                                        },
                                        animationSpec = tween(
                                            durationMillis = if (appSettings.reduceAnimation) 0 else 360,
                                            easing = FastOutSlowInEasing
                                        ),
                                        label = "lyric_line_alpha"
                                    )
                                    val lineOffsetY by animateFloatAsState(
                                        targetValue = if (appSettings.reduceAnimation || !isSyncedLyrics) {
                                            0f
                                        } else {
                                            when {
                                                isActive -> 0f
                                                isBelowActive -> (distance.coerceAtMost(4) * 5f)
                                                else -> -(distance.coerceAtMost(2) * 3f)
                                            }
                                        },
                                        animationSpec = if (appSettings.reduceAnimation) {
                                            tween(0)
                                        } else {
                                            spring(dampingRatio = 0.85f, stiffness = 300f)
                                        },
                                        label = "lyric_line_offset"
                                    )
                                    val canBlur = isSyncedLyrics &&
                                        !isActive &&
                                        appSettings.blurUnfocusedLyrics &&
                                        !appSettings.reduceDynamicBlur &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                                    val blurRadius = when {
                                        !canBlur -> 0.dp
                                        distance == 1 -> 0.8.dp
                                        distance == 2 -> 1.8.dp
                                        else -> 2.6.dp
                                    }

                                    if (line.isInstrumental) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    alpha = lineAlpha
                                                    translationY = lineOffsetY
                                                }
                                                .then(
                                                    if (line.timestampMs >= 0L) {
                                                        Modifier.clickable {
                                                            haptics.contextClick()
                                                            lastLyricsInteractionMs = System.currentTimeMillis()
                                                            immersiveControlsHidden = false
                                                            seekOptimistic((line.timestampMs - lyricOffsetMs).coerceAtLeast(0L))
                                                        }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .padding(vertical = 10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            repeat(3) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(if (isActive) 10.dp else 7.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isActive && !appSettings.disableBlendEffects) {
                                                                androidx.compose.ui.graphics.lerp(Color.White, artworkAccent, 0.14f)
                                                            } else {
                                                                Color.White
                                                            }
                                                        )
                                                )
                                            }
                                        }
                                    } else {
                                        val activeWordColor = Color.White
                                        val upcomingWordColor = Color.White.copy(alpha = 0.42f)
                                        val hasWordTimings = isActive && line.words.size >= 2 && !appSettings.reduceAnimation
                                        val lineNextTimestampMs = lyrics.getOrNull(idx + 1)?.timestampMs

                                        val annotatedText = if (hasWordTimings) {
                                            buildAnnotatedString {
                                                line.words.forEachIndexed { wIdx, word ->
                                                    val nextWordMs = line.words.getOrNull(wIdx + 1)?.timestampMs
                                                        ?: lineNextTimestampMs
                                                        ?: (word.timestampMs + 600L)
                                                    val spanDuration = (nextWordMs - word.timestampMs).coerceAtLeast(120L)
                                                    val wordColor = when {
                                                        effectiveLyricsPosMs >= nextWordMs -> activeWordColor
                                                        effectiveLyricsPosMs <= word.timestampMs -> upcomingWordColor
                                                        else -> {
                                                            val progress = ((effectiveLyricsPosMs - word.timestampMs).toFloat() / spanDuration.toFloat())
                                                                .coerceIn(0f, 1f)
                                                            androidx.compose.ui.graphics.lerp(upcomingWordColor, activeWordColor, progress)
                                                        }
                                                    }
                                                    withStyle(SpanStyle(color = wordColor)) {
                                                        append(word.text)
                                                    }
                                                }
                                            }
                                        } else {
                                            null
                                        }

                                        val lineTextModifier = Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier
                                            )
                                            .graphicsLayer {
                                                alpha = if (hasWordTimings) 1f else lineAlpha
                                                translationY = lineOffsetY
                                            }
                                            .then(
                                                if (line.timestampMs >= 0L) {
                                                    Modifier.clickable {
                                                        haptics.contextClick()
                                                        lastLyricsInteractionMs = System.currentTimeMillis()
                                                        immersiveControlsHidden = false
                                                        seekOptimistic((line.timestampMs - lyricOffsetMs).coerceAtLeast(0L))
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .padding(vertical = 4.dp)

                                        val lineStyle = MaterialTheme.typography.titleLarge.copy(
                                            textDirection = TextDirection.Content,
                                            textAlign = TextAlign.Start
                                        )
                                        val lineFontSize = when {
                                            isActive -> 28.sp
                                            line.isBackgroundVocal -> 20.sp
                                            else -> 26.sp
                                        }
                                        val lineHeightSp = when {
                                            isActive -> 38.sp
                                            line.isBackgroundVocal -> 30.sp
                                            else -> 34.sp
                                        }
                                        val lineWeight = if (line.isBackgroundVocal) FontWeight.SemiBold else FontWeight.ExtraBold

                                        if (annotatedText != null) {
                                            Text(
                                                text = annotatedText,
                                                fontSize = lineFontSize,
                                                fontWeight = lineWeight,
                                                lineHeight = lineHeightSp,
                                                style = lineStyle,
                                                modifier = lineTextModifier
                                            )
                                        } else {
                                            Text(
                                                text = line.text,
                                                fontSize = lineFontSize,
                                                fontWeight = lineWeight,
                                                lineHeight = lineHeightSp,
                                                style = lineStyle,
                                                color = activeWordColor,
                                                modifier = lineTextModifier
                                            )
                                        }
                                    }
                                }
                            }
                            if (isSyncedLyrics && (showLyricOffsetBar || lyricOffsetMs != 0L)) {
                                Spacer(modifier = Modifier.height(6.dp))
                                val playerBackdrop = LocalLiquidGlassBackdrop.current
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .hazeGlassPill(
                                            backdrop = playerBackdrop,
                                            cornerRadius = 16.dp,
                                            tintColor = Color.White.copy(alpha = 0.08f),
                                            fallbackColor = Color.White.copy(alpha = 0.12f)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "-0.1s",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                haptics.segmentTick()
                                                lastLyricsInteractionMs = System.currentTimeMillis()
                                                onAdjustLyricOffset(-100L)
                                            }
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                    Text(
                                        text = String.format(java.util.Locale.US, "%+.1fs", lyricOffsetMs / 1000.0),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (lyricOffsetMs != 0L) artworkAccent else Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                haptics.confirm()
                                                lastLyricsInteractionMs = System.currentTimeMillis()
                                                onResetLyricOffset()
                                            }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                    Text(
                                        text = "+0.1s",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                haptics.segmentTick()
                                                lastLyricsInteractionMs = System.currentTimeMillis()
                                                onAdjustLyricOffset(100L)
                                            }
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Compact top-left header metadata (beside morphed thumbnail) in Lyrics mode
            if (lyricsMorph > 0.02f) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(compactArtSize)
                        .padding(start = compactArtSize + 12.dp)
                        .graphicsLayer {
                            alpha = ((lyricsMorph - 0.18f) / 0.82f).coerceIn(0f, 1f)
                            translationY = lerp(12f, 0f, lyricsMorph)
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                            .clipToBounds()
                    ) {
                        MarqueeText(
                            text = song.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                        Text(
                            text = song.artist,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ActionCircleButton(
                        onClick = {
                            haptics.tap()
                            lastLyricsInteractionMs = System.currentTimeMillis()
                            onToggleFavorite()
                        },
                        contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
                        icon = {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarOutline,
                                contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    ActionCircleButton(
                        onClick = {
                            haptics.tap()
                            lastLyricsInteractionMs = System.currentTimeMillis()
                            val shareText = buildString {
                                append("${song.title} — ${song.artist}")
                                if (activeLyricIndex in lyrics.indices && !lyrics[activeLyricIndex].isInstrumental) {
                                    append("\n\n“${lyrics[activeLyricIndex].text}”")
                                }
                            }
                            runCatching {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share lyrics"))
                            }
                        },
                        contentDescription = "Share lyrics",
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share lyrics",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }

            // Middle metadata row (fades out cleanly in Lyrics mode)
            if (lyricsMorph < 0.98f) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .graphicsLayer {
                            alpha = (1f - lyricsMorph * 1.8f).coerceIn(0f, 1f)
                            translationY = -lyricsMorph * 24f
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                            .clipToBounds()
                    ) {
                        MarqueeText(
                            text = song.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = song.artist,
                            fontSize = 17.sp,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ActionCircleButton(
                        onClick = onToggleFavorite,
                        contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
                        icon = {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarOutline,
                                contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    ActionCircleButton(
                        onClick = onOpenMore,
                        contentDescription = "More options",
                        icon = {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More options",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                }
            }

            // Shared Hero Artwork (glides cleanly in Draw phase to top-left header slot)
            val heroArtWidth = heroArtSize
            val heroArtHeight = if (appSettings.coverArt4x3 && !isLyricsMode) {
                (heroArtSize * 0.75f).coerceAtLeast(120.dp)
            } else {
                heroArtSize
            }
            val heroArtShape = remember { ContinuousRoundedCornerShape(18.dp) }
            Box(
                modifier = Modifier
                    .size(width = heroArtWidth, height = heroArtHeight)
                    .then(
                        if (!isLyricsMode) {
                            Modifier.pointerInput(song.id) {
                                var totalDrag = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { totalDrag = 0f },
                                    onDragCancel = {
                                        totalDrag = 0f
                                        coverSwipeOffsetX = 0f
                                    },
                                    onDragEnd = {
                                        when {
                                            totalDrag <= -coverSwipeThresholdPx -> {
                                                haptics.tap()
                                                onNext()
                                            }
                                            totalDrag >= coverSwipeThresholdPx -> {
                                                haptics.tap()
                                                onPrevious()
                                            }
                                        }
                                        totalDrag = 0f
                                        coverSwipeOffsetX = 0f
                                    },
                                    onHorizontalDrag = { _, dragAmount ->
                                        totalDrag += dragAmount
                                        coverSwipeOffsetX = (totalDrag * 0.52f).coerceIn(-120f, 120f)
                                    }
                                )
                            }
                        } else {
                            Modifier
                        }
                    )
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        val pauseScale = lerp(artPauseScale, 1f, lyricsMorph)
                        val morphScale = lerp(pauseScale, compactScale, lyricsMorph)
                        val pauseOffsetX = (1f - pauseScale) * size.width * 0.5f * (1f - lyricsMorph)
                        val pauseOffsetY = (1f - pauseScale) * size.height * 0.5f * (1f - lyricsMorph)
                        translationX = lerp(heroArtLeftPx + pauseOffsetX + animatedCoverSwipeX, 0f, lyricsMorph)
                        translationY = lerp(heroArtTopPx + pauseOffsetY, 0f, lyricsMorph)
                        scaleX = morphScale
                        scaleY = morphScale
                    }
                    .shadow(
                        elevation = lerp(if (isPlaying) 22f else 10f, 6f, lyricsMorph).dp,
                        shape = heroArtShape,
                        ambientColor = Color.Black.copy(alpha = 0.65f),
                        spotColor = Color.Black.copy(alpha = 0.80f)
                    )
                    .clip(heroArtShape)
                    .background(Color(0xFF1F1F24))
                    .clickable(enabled = isLyricsMode, onClick = {
                        immersiveControlsHidden = false
                        lastLyricsInteractionMs = System.currentTimeMillis()
                        onToggleLyrics()
                    }),
                contentAlignment = Alignment.Center
            ) {
                if (song.albumArtUri != null) {
                    AsyncImage(
                        model = remember(song.albumArtUri, heroArtSizePx) {
                            ImageRequest.Builder(context)
                                .data(song.albumArtUri)
                                .crossfade(true)
                                .size(heroArtSizePx, heroArtSizePx)
                                .build()
                        },
                        contentDescription = "Album artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(92.dp)
                    )
                }
            }
        }

        // ---- BOTTOM CONTROLS (auto-collapse smoothly during idle Lyrics mode) ----
        val showBottomControls = !isLyricsMode || !immersiveControlsHidden
        if (isLyricsMode && immersiveControlsHidden) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clickable {
                        haptics.tap()
                        immersiveControlsHidden = false
                        lastLyricsInteractionMs = System.currentTimeMillis()
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.32f))
                )
            }
        }

        AnimatedVisibility(
            visible = showBottomControls,
            enter = if (appSettings.reduceAnimation) {
                EnterTransition.None
            } else {
                expandVertically(spring(dampingRatio = 0.85f, stiffness = 300f)) + fadeIn(tween(340, easing = FastOutSlowInEasing))
            },
            exit = if (appSettings.reduceAnimation) {
                ExitTransition.None
            } else {
                shrinkVertically(spring(dampingRatio = 0.88f, stiffness = 300f)) + fadeOut(tween(300, easing = FastOutSlowInEasing))
            }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                // Interactive lyrics preview strip with live line or subtle instrumental cue
                if (!appSettings.hideLyricsPreview && !isLyricsMode) {
                    val previewLine = when {
                        isSyncedLyrics && activeLyricIndex in lyrics.indices -> lyrics[activeLyricIndex]
                        else -> lyrics.firstOrNull()
                    }
                    val cueList = remember {
                        listOf(
                            "♪ The beat is landing >",
                            "♪ Bass first, words later >",
                            "♪ Setting the mood >",
                            "♪ Let it breathe >",
                            "♪ Cue the vocals >"
                        )
                    }
                    val fallbackCue = remember(song.id) {
                        cueList[(kotlin.math.abs(song.id.toInt()) % cueList.size)]
                    }
                    val previewText = when {
                        previewLine == null -> fallbackCue
                        previewLine.isInstrumental -> fallbackCue
                        previewLine.text.isNotBlank() -> previewLine.text
                        else -> fallbackCue
                    }
                    Text(
                        text = previewText,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.bodySmall.copy(
                            textDirection = TextDirection.Content
                        ),
                        color = if (appSettings.disableBlendEffects) Color.White else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                maybeHaptic()
                                onToggleLyrics()
                            }
                            .padding(bottom = 8.dp)
                    )
                }

                val controlSecondaryColor = if (appSettings.disableBlendEffects) {
                    Color.White.copy(alpha = 0.92f)
                } else {
                    Color.White.copy(alpha = 0.58f)
                }

                // Brief offline lyrics status line left-aligned above the scrubber
                if (isLyricsMode && !lyricsSourceLabel.isNullOrBlank() && lyrics.isNotEmpty()) {
                    Text(
                        text = lyricsSourceLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.56f),
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.Start)
                            .padding(bottom = 6.dp)
                    )
                }

                // Sleek capsule scrubber with ExoPlayer scrubbing mode
                CapsuleBarSlider(
                    value = progressFraction,
                    onValueChange = { fraction ->
                        if (!isScrubbing) {
                            com.music.cue.org.playback.PlaybackService.instance?.setScrubbingModeEnabled(true)
                        }
                        isScrubbing = true
                        scrubFraction = fraction
                        lastLyricsInteractionMs = System.currentTimeMillis()
                    },
                    onValueChangeFinished = {
                        maybeHaptic()
                        com.music.cue.org.playback.PlaybackService.instance?.setScrubbingModeEnabled(false)
                        if (duration > 0) {
                            seekOptimistic((scrubFraction * duration).toLong())
                        }
                        isScrubbing = false
                    },
                    activeColor = if (appSettings.disableBlendEffects) Color.White else Color.White.copy(alpha = 0.92f),
                    trackColor = Color.White.copy(alpha = if (appSettings.disableBlendEffects) 0.34f else 0.24f)
                )

                Spacer(modifier = Modifier.height(6.dp))

                // 3-part row: Elapsed | Flat [ic_lossless_wave] Lossless label | Remaining
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatTimeCompact(displayPosition),
                        fontSize = 11.sp,
                        color = controlSecondaryColor,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                    )

                    val isLosslessTier = audioQuality?.tier == AudioQualityTier.HI_RES_LOSSLESS ||
                        audioQuality?.tier == AudioQualityTier.LOSSLESS ||
                        (audioQuality == null && song.isLossless)
                    val badgeText = audioQuality?.badgeLabel ?: if (song.isLossless) "Lossless" else "High quality"
                    val labelContentColor = if (appSettings.disableBlendEffects) Color.White else Color.White.copy(alpha = 0.80f)

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                haptics.tap()
                                onOpenSpecs()
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isLosslessTier) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_lossless_wave),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                colorFilter = ColorFilter.tint(labelContentColor),
                                modifier = Modifier.size(width = 19.dp, height = 11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = badgeText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = labelContentColor,
                            maxLines = 1
                        )
                    }

                    Text(
                        text = if (appSettings.showTotalDuration) {
                            formatTimeCompact(duration.coerceAtLeast(0L))
                        } else {
                            "-${formatTimeCompact(remainingMs)}"
                        },
                        fontSize = 11.sp,
                        color = controlSecondaryColor,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Oversized balanced rounded transport controls with aspectRatio(1f) & spring press-pop
                val prevInteraction = remember { MutableInteractionSource() }
                val prevPressed by prevInteraction.collectIsPressedAsState()
                val prevScale by animateFloatAsState(
                    targetValue = if (prevPressed && !appSettings.reduceAnimation) 0.88f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
                    label = "prev_press_scale"
                )
                val playInteraction = remember { MutableInteractionSource() }
                val playPressed by playInteraction.collectIsPressedAsState()
                val playScale by animateFloatAsState(
                    targetValue = if (playPressed && !appSettings.reduceAnimation) 0.88f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
                    label = "play_press_scale"
                )
                val nextInteraction = remember { MutableInteractionSource() }
                val nextPressed by nextInteraction.collectIsPressedAsState()
                val nextScale by animateFloatAsState(
                    targetValue = if (nextPressed && !appSettings.reduceAnimation) 0.88f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
                    label = "next_press_scale"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            maybeHaptic()
                            onPrevious()
                        },
                        interactionSource = prevInteraction,
                        modifier = Modifier
                            .size(64.dp)
                            .aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = prevScale
                                scaleY = prevScale
                            }
                    ) {
                        RoundedSkipIcon(
                            isNext = false,
                            color = Color.White,
                            modifier = Modifier
                                .size(38.dp)
                                .aspectRatio(1f)
                        )
                    }
                    IconButton(
                        onClick = {
                            maybeHaptic()
                            onTogglePlay()
                        },
                        interactionSource = playInteraction,
                        modifier = Modifier
                            .size(76.dp)
                            .aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = playScale
                                scaleY = playScale
                            }
                    ) {
                        if (isPlaying) {
                            RoundedPauseIcon(
                                color = Color.White,
                                modifier = Modifier
                                    .size(44.dp)
                                    .aspectRatio(1f)
                            )
                        } else {
                            RoundedPlayIcon(
                                color = Color.White,
                                modifier = Modifier
                                    .size(44.dp)
                                    .aspectRatio(1f)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            maybeHaptic()
                            onNext()
                        },
                        interactionSource = nextInteraction,
                        modifier = Modifier
                            .size(64.dp)
                            .aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = nextScale
                                scaleY = nextScale
                            }
                    ) {
                        RoundedSkipIcon(
                            isNext = true,
                            color = Color.White,
                            modifier = Modifier
                                .size(38.dp)
                                .aspectRatio(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Built-in Volume Slider (syncs with device/USB DAC volume, respects isVolumeFixed)
                if (!isVolumeFixed && audioManager != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                            contentDescription = "Quiet",
                            tint = Color.White.copy(alpha = 0.62f),
                            modifier = Modifier.size(18.dp)
                        )
                        CapsuleBarSlider(
                            value = volumeFraction,
                            onValueChange = { frac ->
                                volumeFraction = frac
                                val target = (frac * maxStreamVolume).toInt().coerceIn(0, maxStreamVolume)
                                runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
                            },
                            onValueChangeFinished = { haptics.segmentTick() },
                            activeColor = Color.White.copy(alpha = 0.90f),
                            trackColor = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Loud",
                            tint = Color.White.copy(alpha = 0.62f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Bottom 3-icon toolbar: Lyrics bubble | Audio Output (+ device name) | Queue
                val footerBackdrop = LocalLiquidGlassBackdrop.current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (appSettings.playerTheme == PlayerTheme.GLASSY && footerBackdrop != null) {
                                Modifier.hazeGlassCluster(spacing = 12.dp)
                            } else {
                                Modifier
                            }
                        ),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isLyricsMode) Color.White.copy(alpha = 0.86f) else Color.Transparent
                            )
                            .clickable {
                                maybeHaptic()
                                lastLyricsInteractionMs = System.currentTimeMillis()
                                onToggleLyrics()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        LyricsQuoteBubbleIcon(
                            color = when {
                                isLyricsMode -> Color(0xFF1A1A20)
                                appSettings.disableBlendEffects -> Color.White
                                else -> Color.White.copy(alpha = 0.82f)
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                maybeHaptic()
                                onOpenOutput()
                            }
                            .padding(horizontal = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cast,
                                contentDescription = "Audio output",
                                tint = Color.White.copy(alpha = 0.84f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = outputDeviceName.ifBlank { "This phone" },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.68f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                maybeHaptic()
                                onOpenQueue()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                            contentDescription = "Playing Next",
                            tint = Color.White.copy(alpha = 0.82f),
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionCircleButton(
    onClick: () -> Unit,
    contentDescription: String,
    icon: @Composable () -> Unit
) {
    val appSettings = LocalAppSettings.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !appSettings.reduceAnimation) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "action_circle_press_scale"
    )
    Box(
        modifier = Modifier
            .size(36.dp)
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(Color(0xFF3A3A3C).copy(alpha = 0.52f))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}

/**
 * Apple Music-style rounded speech bubble containing subtle double quotes.
 */
@Composable
private fun LyricsQuoteBubbleIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = w * 0.085f
        val bubbleBottom = h * 0.78f

        // Rounded speech bubble outline
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.08f, h * 0.10f),
            size = Size(w * 0.84f, bubbleBottom - h * 0.10f),
            cornerRadius = CornerRadius(w * 0.22f, w * 0.22f),
            style = Stroke(width = strokeW)
        )

        // Speech tail triangle filled cleanly at bottom-left
        val tail = Path().apply {
            moveTo(w * 0.28f, bubbleBottom - strokeW * 0.3f)
            lineTo(w * 0.22f, h * 0.94f)
            lineTo(w * 0.44f, bubbleBottom - strokeW * 0.3f)
            close()
        }
        drawPath(path = tail, color = color)

        // Double quote marks inside bubble
        val qRadius = w * 0.075f
        drawCircle(color = color, radius = qRadius, center = Offset(w * 0.38f, h * 0.44f))
        drawCircle(color = color, radius = qRadius, center = Offset(w * 0.62f, h * 0.44f))
        drawLine(
            color = color,
            start = Offset(w * 0.42f, h * 0.46f),
            end = Offset(w * 0.37f, h * 0.59f),
            strokeWidth = strokeW * 0.85f
        )
        drawLine(
            color = color,
            start = Offset(w * 0.66f, h * 0.46f),
            end = Offset(w * 0.61f, h * 0.59f),
            strokeWidth = strokeW * 0.85f
        )
    }
}

@Composable
private fun CapsuleBarSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    activeColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 9.dp else 5.5.dp,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 350f),
        label = "capsule_track_height"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(fraction)
                    onValueChangeFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange(fraction)
                    },
                    onDragEnd = {
                        isDragging = false
                        onValueChangeFinished()
                    },
                    onDragCancel = {
                        isDragging = false
                        onValueChangeFinished()
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange(fraction)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(value.coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(activeColor)
            )
        }
    }
}

/**
 * Softly rounded solid filled Play triangle matching Apple Music's transport aesthetic.
 */
@Composable
private fun RoundedPlayIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = minOf(w, h) * 0.14f
        val path = Path().apply {
            moveTo(w * 0.28f, h * 0.20f)
            lineTo(w * 0.80f, h * 0.50f)
            lineTo(w * 0.28f, h * 0.80f)
            close()
        }
        drawPath(path = path, color = color, style = Fill)
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Softly rounded twin solid vertical Pause bars matching Apple Music's transport aesthetic.
 */
@Composable
private fun RoundedPauseIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val barW = w * 0.24f
        val barH = h * 0.72f
        val topY = (h - barH) / 2f
        val radius = CornerRadius(barW * 0.36f, barW * 0.36f)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, topY),
            size = Size(barW, barH),
            cornerRadius = radius
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.58f, topY),
            size = Size(barW, barH),
            cornerRadius = radius
        )
    }
}

/**
 * Softly rounded twin solid double-triangle Previous / Next icons.
 */
@Composable
private fun RoundedSkipIcon(
    isNext: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = minOf(w, h) * 0.11f
        val tri1 = Path()
        val tri2 = Path()
        if (isNext) {
            tri1.apply {
                moveTo(w * 0.14f, h * 0.29f)
                lineTo(w * 0.48f, h * 0.50f)
                lineTo(w * 0.14f, h * 0.71f)
                close()
            }
            tri2.apply {
                moveTo(w * 0.50f, h * 0.29f)
                lineTo(w * 0.84f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.71f)
                close()
            }
        } else {
            tri1.apply {
                moveTo(w * 0.50f, h * 0.29f)
                lineTo(w * 0.16f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.71f)
                close()
            }
            tri2.apply {
                moveTo(w * 0.86f, h * 0.29f)
                lineTo(w * 0.52f, h * 0.50f)
                lineTo(w * 0.86f, h * 0.71f)
                close()
            }
        }
        listOf(tri1, tri2).forEach { p ->
            drawPath(path = p, color = color, style = Fill)
            drawPath(
                path = p,
                color = color,
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

