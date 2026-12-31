package com.music.cue.org.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.music.cue.org.data.Song
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpandingPlayer(
    song: Song?,
    songs: List<Song>,
    isPlaying: Boolean,
    currentPosition: Long,
    duration: Long,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onSongSelected: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (song == null) return

    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()
    val glassColors = remember(isDark) { LiquidGlassDefaults.colors(isDark = isDark, emphasized = true) }

    val collapsedHeight = 64.dp
    val collapsedHeightPx = with(density) { collapsedHeight.toPx() }
    val bottomMargin = 12.dp
    val bottomMarginPx = with(density) { bottomMargin.toPx() }

    var containerHeightPx by remember { mutableFloatStateOf(0f) }

    val swipeLimit = remember(containerHeightPx) {
        (containerHeightPx - collapsedHeightPx - bottomMarginPx).coerceAtLeast(0f)
    }

    val offset = remember { Animatable(2000f) }
    var isExpanded by remember { mutableStateOf(false) }
    var isOffsetInitialized by remember { mutableStateOf(value = false) }

    // Initialize Pager State
    val initialPage = remember(song.id) { songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initialPage) { songs.size }

    // Sync Pager with External Song Changes
    LaunchedEffect(song.id) {
        val index = songs.indexOfFirst { it.id == song.id }
        if (index >= 0 && index != pagerState.currentPage) {
            pagerState.scrollToPage(index)
        }
    }

    // Sync External Song with Pager Changes
    LaunchedEffect(key1 = pagerState.currentPage) {
        if (songs.isNotEmpty() && (songs[pagerState.currentPage].id != song.id)) {
            onSongSelected(songs[pagerState.currentPage])
        }
    }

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
        }
    }

    // Use derivedStateOf for values that change rapidly to avoid unnecessary recompositions
    val fractionState = remember(swipeLimit) {
        derivedStateOf {
            if (swipeLimit > 0) (1f - (offset.value / swipeLimit)).coerceIn(0f, 1f) else 1f
        }
    }

    BackHandler(enabled = isExpanded) {
        isExpanded = false
        coroutineScope.launch {
            offset.animateTo(swipeLimit, spring(stiffness = Spring.StiffnessMediumLow))
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .onGloballyPositioned {
                val height = it.size.height.toFloat()
                if (containerHeightPx != height) containerHeightPx = height
            }
    ) {
        if (containerHeightPx > 0) {
            val expandedColor = MaterialTheme.colorScheme.surface
            val onCollapsedColor = MaterialTheme.colorScheme.onSurface
            val onExpandedColor = MaterialTheme.colorScheme.onSurface

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        translationY = offset.value
                        val f = fractionState.value
                        val radiusDp = lerp(22f, 0f, f).dp
                        clip = f < 0.995f
                        shape = RoundedCornerShape(radiusDp)
                        shadowElevation = if (f < 0.995f) {
                            with(density) { lerp(14f, 0f, f).dp.toPx() }
                        } else {
                            0f
                        }
                        ambientShadowColor = glassColors.ambientShadow
                        spotShadowColor = glassColors.spotShadow
                    }
                    .drawBehind {
                        val f = fractionState.value
                        val glassAlpha = (1f - (f / 0.6f)).coerceIn(0f, 1f)
                        val radiusPx = lerp(22f, 0f, f).dp.toPx()
                        val corner = CornerRadius(radiusPx, radiusPx)

                        // Opaque full-screen surface fades in smoothly as the player expands
                        drawRect(color = expandedColor.copy(alpha = f))

                        // Layered pure-Compose Liquid Glass chrome fades out cleanly during expand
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
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to glassColors.sheenTop.copy(alpha = glassColors.sheenTop.alpha * glassAlpha),
                                        0.48f to Color.Transparent
                                    )
                                ),
                                cornerRadius = corner
                            )

                            val borderPx = 1.dp.toPx()
                            val innerPx = 0.75.dp.toPx()
                            val insetInner = borderPx + innerPx / 2f
                            if (size.width > insetInner * 2f && size.height > insetInner * 2f) {
                                drawRoundRect(
                                    color = glassColors.innerStroke.copy(alpha = glassColors.innerStroke.alpha * glassAlpha),
                                    topLeft = Offset(insetInner, insetInner),
                                    size = Size(size.width - insetInner * 2f, size.height - insetInner * 2f),
                                    cornerRadius = CornerRadius(
                                        (radiusPx - insetInner).coerceAtLeast(0f),
                                        (radiusPx - insetInner).coerceAtLeast(0f)
                                    ),
                                    style = Stroke(width = innerPx)
                                )
                            }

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
                        val sideMargin = lerp(12f, 0f, f).dp.roundToPx()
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
                                if (velocity > 500 || offset.value > 20f) swipeLimit else 0f
                            } else {
                                if (velocity < -500 || offset.value < swipeLimit - 20f) 0f else swipeLimit
                            }
                            isExpanded = targetValue == 0f
                            coroutineScope.launch {
                                offset.animateTo(targetValue, spring(stiffness = Spring.StiffnessMediumLow))
                            }
                        }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        isExpanded = !isExpanded
                        coroutineScope.launch {
                            offset.animateTo(
                                if (isExpanded) 0f else swipeLimit,
                                spring(stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    }
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides Color(
                        red = lerp(onCollapsedColor.red, onExpandedColor.red, fractionState.value),
                        green = lerp(onCollapsedColor.green, onExpandedColor.green, fractionState.value),
                        blue = lerp(onCollapsedColor.blue, onExpandedColor.blue, fractionState.value),
                        alpha = lerp(onCollapsedColor.alpha, onExpandedColor.alpha, fractionState.value)
                    )
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                            userScrollEnabled = true,
                            beyondViewportPageCount = 1
                        ) { pageIndex ->
                            val currentSong = songs[pageIndex]
                            val pageOffsetLambda = remember(pagerState, pageIndex) {
                                { (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction }
                            }

                            PlayerPageContent(
                                song = currentSong,
                                pageOffset = pageOffsetLambda,
                                fraction = { fractionState.value },
                                isPlaying = isPlaying && pageIndex == pagerState.currentPage,
                                currentPosition = currentPosition,
                                duration = duration,
                                onTogglePlay = onTogglePlay,
                                onNext = onNext,
                                onPrevious = onPrevious,
                                onSeek = onSeek,
                                configuration = configuration,
                                density = density
                            )
                        }

                        val topBarAlpha by remember {
                            derivedStateOf { ((fractionState.value - 0.5f) / 0.5f).coerceIn(0f, 1f) }
                        }
                        if (fractionState.value > 0.2f) {
                            TopAppBar(
                                title = { Text("Now Playing", style = MaterialTheme.typography.titleMedium) },
                                navigationIcon = {
                                    IconButton(onClick = {
                                        isExpanded = false
                                        coroutineScope.launch {
                                            offset.animateTo(swipeLimit, spring(stiffness = Spring.StiffnessMediumLow))
                                        }
                                    }) {
                                        Icon(Icons.Default.KeyboardArrowDown, null)
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                                modifier = Modifier.graphicsLayer { alpha = topBarAlpha }
                            )
                        }

                        if (fractionState.value < 0.05f) {
                            CustomLinearProgressIndicator(
                                progress = if (duration > 0) currentPosition.toFloat() / duration else 0f,
                                progressColor = MaterialTheme.colorScheme.primary,
                                backgroundColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                                    .height(2.dp),
                                clipShape = RoundedCornerShape(1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
