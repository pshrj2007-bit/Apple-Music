package com.music.cue.org.screens.replay

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.music.cue.org.data.Song
import com.music.cue.org.utils.ListeningHistoryStore
import com.music.cue.org.utils.RankedReplayItem
import com.music.cue.org.utils.ReplaySnapshot
import com.music.cue.org.utils.ReplayTimeframe
import com.music.cue.org.utils.rememberHapticsManager
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream

@Composable
fun ReplayScreen(
    historyStore: ListeningHistoryStore,
    allSongs: List<Song>,
    onPlayReplay: (List<Song>, String) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticsManager()
    var selectedTimeframe by remember { mutableStateOf(ReplayTimeframe.LIFETIME) }
    var showStoryCards by remember { mutableStateOf(false) }

    val snapshot = remember(selectedTimeframe, historyStore) {
        historyStore.getSnapshot(selectedTimeframe)
    }

    BackHandler(enabled = !showStoryCards) { onClose() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 110.dp)
        ) {
            item(key = "replay_top_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            haptics.tap()
                            onClose()
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            haptics.tap()
                            onOpenSettings()
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonOutline,
                            contentDescription = "Settings",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            item(key = "replay_title") {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                    Text(
                        text = "Replay",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        color = Color.White
                    )
                    Text(
                        text = selectedTimeframe.subtitleLabel,
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.62f)
                    )
                }
            }

            item(key = "replay_timeframes") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ReplayTimeframe.entries, key = { it.key }) { tf ->
                        val active = tf == selectedTimeframe
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.White.copy(alpha = 0.10f))
                                .clickable {
                                    haptics.tap()
                                    selectedTimeframe = tf
                                }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tf.label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) Color(0xFF0A0A0D) else Color.White.copy(alpha = 0.86f)
                            )
                        }
                    }
                }
            }

            item(key = "replay_hero_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF4A4220), Color(0xFF2B2816), Color(0xFF1A1914))
                                )
                            )
                            .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                            .clickable {
                                haptics.tap()
                                showStoryCards = true
                            }
                            .padding(18.dp)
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
                                    text = "YOUR LISTENING EXPERIENCE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.0.sp,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = Color(0xFFE7C86E),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "${snapshot.totalMinutes} MINUTES\nLISTENED",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 28.sp,
                                color = Color.White
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${snapshot.totalPlays} plays · ${selectedTimeframe.subtitleLabel}",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.74f)
                                )
                                Text(
                                    text = snapshot.memberSinceLabel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.6.sp,
                                    color = Color.White.copy(alpha = 0.56f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            haptics.tap()
                            val songIds = snapshot.topSongs.mapNotNull { it.songId }.toSet()
                            val replaySongs = if (songIds.isNotEmpty()) {
                                allSongs.filter { it.id in songIds }
                            } else {
                                allSongs.take(20)
                            }
                            if (replaySongs.isNotEmpty()) {
                                onPlayReplay(replaySongs, "Replay · ${selectedTimeframe.label}")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0A0A0D)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Play your Replay",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }

            if (snapshot.topSongs.isNotEmpty()) {
                item(key = "section_top_songs") {
                    ReplayRankedSection(
                        title = "Top songs",
                        items = snapshot.topSongs,
                        isCircularArt = false,
                        isGenreMonogram = false
                    )
                }
            }

            if (snapshot.topArtists.isNotEmpty()) {
                item(key = "section_top_artists") {
                    ReplayRankedSection(
                        title = "Top artists",
                        items = snapshot.topArtists,
                        isCircularArt = true,
                        isGenreMonogram = false
                    )
                }
            }

            if (snapshot.topAlbums.isNotEmpty()) {
                item(key = "section_top_albums") {
                    ReplayRankedSection(
                        title = "Top albums",
                        items = snapshot.topAlbums,
                        isCircularArt = false,
                        isGenreMonogram = false
                    )
                }
            }

            if (snapshot.topGenres.isNotEmpty()) {
                item(key = "section_top_genres") {
                    ReplayRankedSection(
                        title = "Top genres",
                        items = snapshot.topGenres,
                        isCircularArt = false,
                        isGenreMonogram = true
                    )
                }
            }

            item(key = "listening_pattern") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                ) {
                    Text(
                        text = "Your listening pattern",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PatternMetricCard(
                            label = "Songs",
                            value = snapshot.uniqueSongsCount.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        PatternMetricCard(
                            label = "Artists",
                            value = snapshot.uniqueArtistsCount.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        PatternMetricCard(
                            label = "Albums",
                            value = snapshot.uniqueAlbumsCount.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Peak listening: ${snapshot.peakHourLabel}",
                        fontSize = 13.5.sp,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Biggest day: ${snapshot.biggestDayLabel}",
                        fontSize = 13.5.sp,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .clickable {
                                haptics.tap()
                                showStoryCards = true
                            }
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Share my Replay",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                }
            }
        }

        if (showStoryCards) {
            ReplayStoryCardsOverlay(
                snapshot = snapshot,
                onDismiss = { showStoryCards = false }
            )
        }
    }
}

@Composable
private fun ReplayRankedSection(
    title: String,
    items: List<RankedReplayItem>,
    isCircularArt: Boolean,
    isGenreMonogram: Boolean
) {
    val context = LocalContext.current
    val genrePalette = remember {
        listOf(
            Color(0xFF7B3FE4),
            Color(0xFF1F7A8C),
            Color(0xFFD96B43),
            Color(0xFF2E6F40),
            Color(0xFFC84B84)
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 22.dp, start = 16.dp, end = 16.dp)
    ) {
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(10.dp))
        items.forEachIndexed { idx, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${idx + 1}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.56f),
                    modifier = Modifier.width(24.dp)
                )
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .aspectRatio(1f)
                        .clip(if (isCircularArt) CircleShape else RoundedCornerShape(10.dp))
                        .background(
                            if (isGenreMonogram) genrePalette[idx % genrePalette.size]
                            else Color.White.copy(alpha = 0.10f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isGenreMonogram -> Text(
                            text = item.title.take(1).uppercase(),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        !item.artworkUri.isNullOrBlank() -> AsyncImage(
                            model = remember(item.artworkUri) {
                                ImageRequest.Builder(context)
                                    .data(item.artworkUri)
                                    .crossfade(true)
                                    .size(120, 120)
                                    .build()
                            },
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        else -> Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.subtitle,
                        fontSize = 12.5.sp,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (idx < items.lastIndex) {
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.06f),
                    modifier = Modifier.padding(start = 82.dp)
                )
            }
        }
    }
}

@Composable
private fun PatternMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
            .padding(vertical = 14.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            color = Color.White.copy(alpha = 0.65f)
        )
    }
}

@Composable
fun ReplayStoryCardsOverlay(
    snapshot: ReplaySnapshot,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberHapticsManager()
    val slideCount = 5
    var currentSlide by remember { mutableIntStateOf(0) }

    BackHandler { onDismiss() }

    LaunchedEffect(currentSlide) {
        delay(6_000L)
        if (currentSlide < slideCount - 1) {
            currentSlide++
        }
    }

    val slideBrush = remember(currentSlide) {
        when (currentSlide) {
            0 -> Brush.verticalGradient(listOf(Color(0xFF3E351A), Color(0xFF1A170D), Color(0xFF0A0A0D)))
            1 -> Brush.verticalGradient(listOf(Color(0xFF23324A), Color(0xFF111824), Color(0xFF0A0A0D)))
            2 -> Brush.verticalGradient(listOf(Color(0xFF43216E), Color(0xFF1D0E33), Color(0xFF0A0A0D)))
            3 -> Brush.verticalGradient(listOf(Color(0xFF143E29), Color(0xFF0A2016), Color(0xFF0A0A0D)))
            else -> Brush.verticalGradient(listOf(Color(0xFF0F4C4A), Color(0xFF0B2729), Color(0xFF0A0A0D)))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(slideBrush)
            .pointerInput(currentSlide) {
                detectTapGestures { offset ->
                    haptics.tap()
                    if (offset.x < size.width * 0.35f) {
                        if (currentSlide > 0) currentSlide--
                    } else {
                        if (currentSlide < slideCount - 1) currentSlide++ else onDismiss()
                    }
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Segmented progress bars along top
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (i in 0 until slideCount) {
                    val fillTarget = when {
                        i < currentSlide -> 1f
                        i == currentSlide -> 1f
                        else -> 0f
                    }
                    val animFill by animateFloatAsState(
                        targetValue = fillTarget,
                        animationSpec = if (i == currentSlide) tween(6000) else spring(stiffness = Spring.StiffnessMedium),
                        label = "story_prog_$i"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (i < currentSlide) 1f else if (i == currentSlide) animFill else 0f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Replay · ${snapshot.timeframe.subtitleLabel}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.88f)
                )
                IconButton(
                    onClick = {
                        haptics.tap()
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(34.dp)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            AnimatedContent(
                targetState = currentSlide,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                modifier = Modifier.weight(1f),
                label = "replay_story_slide"
            ) { slide ->
                when (slide) {
                    0 -> StorySlideMinutes(snapshot)
                    1 -> StorySlideTopSongs(snapshot)
                    2 -> StorySlideTopGenre(snapshot)
                    3 -> StorySlideExploration(snapshot)
                    else -> StorySlideSummary(snapshot)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = {
                        haptics.confirm()
                        shareReplayCardBitmap(context, snapshot, currentSlide)
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(Color.White)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share Replay card",
                        tint = Color(0xFF0A0A0D),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StorySlideMinutes(snapshot: ReplaySnapshot) {
    Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
        Text(
            text = "You spent\n${snapshot.totalMinutes} minutes\nwith music.",
            fontSize = 36.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 40.sp,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "${snapshot.totalPlays} plays · ${snapshot.peakHourLabel}",
            fontSize = 15.sp,
            color = Color.White.copy(alpha = 0.74f)
        )
        Spacer(modifier = Modifier.height(24.dp))
        val topSongArt = snapshot.topSongs.firstOrNull()?.artworkUri
        if (!topSongArt.isNullOrBlank()) {
            AsyncImage(
                model = topSongArt,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(168.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
            )
        }
    }
}

@Composable
private fun StorySlideTopSongs(snapshot: ReplaySnapshot) {
    Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
        Text(
            text = "In total, ${snapshot.uniqueSongsCount} songs\nfilled your ${snapshot.timeframe.label.lowercase()}.",
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 35.sp,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(22.dp))
        snapshot.topSongs.take(5).forEachIndexed { idx, song ->
            Row(
                modifier = Modifier.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${idx + 1}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.width(28.dp)
                )
                Column {
                    Text(
                        text = song.title,
                        fontSize = if (idx == 0) 20.sp else 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.subtitle,
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun StorySlideTopGenre(snapshot: ReplaySnapshot) {
    val topGenre = snapshot.topGenres.firstOrNull()
    Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Together, your genres\nshaped your sound.",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 31.sp,
            color = Color.White.copy(alpha = 0.86f)
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = topGenre?.title ?: "Music",
            fontSize = 48.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        if (topGenre != null) {
            Text(
                text = "${topGenre.totalMinutes} minutes listened",
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.72f)
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        snapshot.topGenres.drop(1).take(4).forEachIndexed { idx, genre ->
            Text(
                text = "${idx + 2}. ${genre.title} · ${genre.subtitle}",
                fontSize = 15.sp,
                color = Color.White.copy(alpha = 0.78f),
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun StorySlideExploration(snapshot: ReplaySnapshot) {
    Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
        Text(
            text = "You explored\n${snapshot.uniqueSongsCount} songs from\n${snapshot.uniqueArtistsCount} artists.",
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 37.sp,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(28.dp))
        Text("Different albums", fontSize = 13.sp, color = Color.White.copy(alpha = 0.62f))
        Text("${snapshot.uniqueAlbumsCount}", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(modifier = Modifier.height(16.dp))
        Text("Your biggest day", fontSize = 13.sp, color = Color.White.copy(alpha = 0.62f))
        Text(snapshot.biggestDayLabel, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(modifier = Modifier.height(16.dp))
        Text("When you listen the most", fontSize = 13.sp, color = Color.White.copy(alpha = 0.62f))
        Text(snapshot.peakHourLabel, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
private fun StorySlideSummary(snapshot: ReplaySnapshot) {
    Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Your ${snapshot.timeframe.subtitleLabel}\nin music.",
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 38.sp,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(26.dp))
        SummaryLine("Minutes", "${snapshot.totalMinutes}")
        SummaryLine("Top song", snapshot.topSongs.firstOrNull()?.title ?: "—")
        SummaryLine("Top artist", snapshot.topArtists.firstOrNull()?.title ?: "—")
        SummaryLine("Top album", snapshot.topAlbums.firstOrNull()?.title ?: "—")
        SummaryLine("Top genre", snapshot.topGenres.firstOrNull()?.title ?: "—")
        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = "Tap Share to create a picture.",
            fontSize = 14.sp,
            color = Color.White.copy(alpha = 0.72f)
        )
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 5.dp)) {
        Text(
            text = label.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.0.sp,
            color = Color.White.copy(alpha = 0.56f)
        )
        Text(
            text = value,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun shareReplayCardBitmap(
    context: Context,
    snapshot: ReplaySnapshot,
    slideIndex: Int
) {
    runCatching {
        val width = 1080
        val height = 1350
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgColors = when (slideIndex) {
            0 -> intArrayOf(0xFF4A4220.toInt(), 0xFF1A170D.toInt(), 0xFF0A0A0D.toInt())
            1 -> intArrayOf(0xFF23324A.toInt(), 0xFF111824.toInt(), 0xFF0A0A0D.toInt())
            2 -> intArrayOf(0xFF43216E.toInt(), 0xFF1D0E33.toInt(), 0xFF0A0A0D.toInt())
            3 -> intArrayOf(0xFF143E29.toInt(), 0xFF0A2016.toInt(), 0xFF0A0A0D.toInt())
            else -> intArrayOf(0xFF0F4C4A.toInt(), 0xFF0B2729.toInt(), 0xFF0A0A0D.toInt())
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, height.toFloat(), bgColors, null, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 72f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 40f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99FFFFFF.toInt()
            textSize = 28f
            letterSpacing = 0.08f
        }

        canvas.drawText("REPLAY · ${snapshot.timeframe.subtitleLabel.uppercase()}", 84f, 128f, labelPaint)
        canvas.drawText("${snapshot.totalMinutes} minutes", 84f, 340f, titlePaint)
        canvas.drawText("with music.", 84f, 428f, titlePaint)

        var y = 560f
        val lines = listOf(
            "Top song: ${snapshot.topSongs.firstOrNull()?.title ?: "—"}",
            "Top artist: ${snapshot.topArtists.firstOrNull()?.title ?: "—"}",
            "Top album: ${snapshot.topAlbums.firstOrNull()?.title ?: "—"}",
            "Top genre: ${snapshot.topGenres.firstOrNull()?.title ?: "—"}",
            "Plays: ${snapshot.totalPlays} · Peak: ${snapshot.peakHourLabel}"
        )
        lines.forEach { line ->
            canvas.drawText(line, 84f, y, bodyPaint)
            y += 76f
        }

        canvas.drawText(snapshot.memberSinceLabel, 84f, 1240f, labelPaint)

        val outDir = File(context.cacheDir, "replay_cards").apply { mkdirs() }
        val outFile = File(outDir, "replay_${snapshot.timeframe.key}_$slideIndex.png")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Replay card"))
    }
}
