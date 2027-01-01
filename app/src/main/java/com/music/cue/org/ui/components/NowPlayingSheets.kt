package com.music.cue.org.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.music.cue.org.data.AudioQualityInfo
import com.music.cue.org.data.Song
import com.music.cue.org.ui.theme.AppleBlueDock
import com.music.cue.org.utils.LrcParser
import com.music.cue.org.utils.LyricLine
import com.music.cue.org.utils.rememberHapticsManager
import kotlinx.coroutines.launch
import java.util.Locale

private val SheetContainerColor = Color(0xFF16161B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioSpecsSheet(
    song: Song,
    qualityInfo: AudioQualityInfo?,
    onDismiss: () -> Unit,
    bitPerfectStatus: com.music.cue.org.utils.BitPerfectStatus = com.music.cue.org.utils.BitPerfectStatus(),
    outputRouteStatus: com.music.cue.org.utils.OutputRouteStatus = com.music.cue.org.utils.OutputRouteStatus(),
    telemetry: com.music.cue.org.playback.PlaybackTelemetry = com.music.cue.org.playback.PlaybackTelemetry()
) {
    LaunchedEffect(Unit) {
        com.music.cue.org.playback.PlaybackService.instance?.publishTelemetry()
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SheetContainerColor.copy(alpha = 0.94f),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = AppleBlueDock,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Stats for Nerds",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = qualityInfo?.badgeLabel ?: if (song.isLossless) "Lossless" else "Standard",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppleBlueDock,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(AppleBlueDock.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = song.title,
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            val sampleRateText = (qualityInfo?.sampleRateHz ?: telemetry.activeSampleRateHz)?.let { hz ->
                val khz = hz / 1000.0
                if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", khz)
            } ?: "Unknown"
            val bitDepthText = qualityInfo?.bitDepth?.let { "$it-bit" } ?: "Not exposed"
            val bitrateText = qualityInfo?.bitrateBps?.let { "${(it + 500) / 1000} kbps" } ?: "Unknown"
            val channelsVal = qualityInfo?.channelCount ?: telemetry.activeChannelCount
            val channelsText = when (channelsVal) {
                1 -> "Mono (1 ch)"
                2 -> "Stereo (2 ch)"
                null -> "Unknown"
                else -> "$channelsVal ch"
            }
            val rgTagDb = qualityInfo?.effectiveReplayGainDb()
            val rgTagText = rgTagDb?.let {
                val src = qualityInfo.replayGainSource?.let { s -> " ($s)" }.orEmpty()
                String.format(Locale.US, "%+.2f dB%s", it, src)
            } ?: "None"
            val activeRgText = if (telemetry.replayGainBypassReason != null) {
                "Bypassed (${telemetry.replayGainBypassReason})"
            } else {
                String.format(Locale.US, "%+.2f dB", telemetry.activeReplayGainDb)
            }

            Spacer(modifier = Modifier.height(10.dp))
            SectionHeader("FILE INFO")
            SpecRow("Codec", "${qualityInfo?.codecLabel ?: song.fileExtension.uppercase().ifBlank { "Unknown" }} · ${qualityInfo?.fileExtension?.ifBlank { song.fileExtension.uppercase() } ?: "?"}")
            SpecRow("Sample Rate", sampleRateText)
            SpecRow("Bit Depth", bitDepthText)
            SpecRow("Bitrate", bitrateText)
            SpecRow("Channels", channelsText)
            SpecRow("File Size", formatFileSize(qualityInfo?.sizeBytes ?: song.sizeBytes))
            qualityInfo?.filePathSummary?.let { path ->
                SpecRow("Path", path)
            }
            SpecRow("Track Tag Gain", rgTagText)

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
            Spacer(modifier = Modifier.height(10.dp))
            SectionHeader("PLAYBACK & OUTPUT")
            SpecRow("Output Route", outputRouteStatus.activeDeviceName)
            SpecRow("Fixed Volume", if (telemetry.isVolumeFixed) "Yes (isVolumeFixed=true)" else "No (isVolumeFixed=false)")
            SpecRow("Output Encoding", telemetry.activeEncodingLabel ?: outputRouteStatus.encodingLabel)
            SpecRow("Bit-Perfect Mixer", if (bitPerfectStatus.active) "Active (${bitPerfectStatus.formatLabel ?: "direct"})" else "Bypassed")
            if (!bitPerfectStatus.active) {
                SpecRow("Mixer Reason", bitPerfectStatus.title)
            }
            SpecRow("ReplayGain Active", activeRgText)
            telemetry.channelBalanceBypassReason?.let { reason ->
                SpecRow("L/R Balance", "Bypassed ($reason)")
            }
            val sessionLabel = if (telemetry.audioSessionId > 0) "#${telemetry.audioSessionId}" else "Unset"
            SpecRow("Buffer / Session", "${telemetry.bufferedDurationMs} ms · $sessionLabel")
        }
    }
}

/**
 * Offline Song Info / Credits sheet showing embedded tags and file details
 * with one-tap copy. Complementary to Stats for Nerds.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongInfoSheet(
    song: Song,
    qualityInfo: AudioQualityInfo?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = rememberHapticsManager()
    var copiedBanner by remember { mutableStateOf(false) }

    val infoRows = remember(song, qualityInfo) {
        buildList {
            add("Title" to song.title)
            add("Artist" to song.artist)
            if (song.albumArtist.isNotBlank()) add("Album Artist" to song.albumArtist)
            add("Album" to song.album)
            if (song.year > 0) add("Year" to song.year.toString())
            if (song.trackNumber > 0) {
                val trackLabel = if (song.discNumber > 0) {
                    "Disc ${song.discNumber} · Track ${song.trackNumber}"
                } else {
                    song.trackNumber.toString()
                }
                add("Track #" to trackLabel)
            }
            qualityInfo?.genre?.let { add("Genre" to it) }
            qualityInfo?.composer?.let { add("Composer" to it) }
            qualityInfo?.lyricist?.let { add("Lyricist" to it) }
            qualityInfo?.comment?.let { add("Comment" to it) }
            val fileName = qualityInfo?.fileName ?: song.filePath.substringAfterLast('/').takeIf { it.isNotBlank() }
            if (fileName != null) add("Filename" to fileName)
            if (song.filePath.isNotBlank()) add("Path" to song.filePath)
            add("Size" to formatFileSize(qualityInfo?.sizeBytes ?: song.sizeBytes))
            val fmt = qualityInfo?.codecLabel ?: song.fileExtension.uppercase().ifBlank { "Audio" }
            add("Format" to "$fmt (${song.fileExtension.uppercase().ifBlank { "?" }})")
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SheetContainerColor.copy(alpha = 0.95f),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = AppleBlueDock,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Song Info & Credits",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        haptics.tap()
                        val text = infoRows.joinToString("\n") { (k, v) -> "$k: $v" }
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Song Info", text))
                        copiedBanner = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy all",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (copiedBanner) "Copied" else "Copy")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Spacer(modifier = Modifier.height(8.dp))
            infoRows.forEach { (label, value) ->
                SpecRow(label, value)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
    remainingSeconds: Int?,
    stopAfterTrack: Boolean,
    onStartMinutes: (Int) -> Unit,
    onToggleStopAfterTrack: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberHapticsManager()
    var customMinutesText by remember { mutableStateOf("") }
    val presets = listOf(15, 30, 45, 60)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SheetContainerColor.copy(alpha = 0.95f),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Bedtime, contentDescription = null, tint = AppleBlueDock, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sleep Timer", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                if (remainingSeconds != null || stopAfterTrack) {
                    TextButton(
                        onClick = {
                            haptics.tap()
                            onCancel()
                        }
                    ) {
                        Text("Turn Off", color = Color(0xFFFF6961))
                    }
                }
            }
            if (remainingSeconds != null) {
                val mins = remainingSeconds / 60
                val secs = remainingSeconds % 60
                Text(
                    text = String.format(Locale.US, "Pausing in %d:%02d (with 30s fade-out)", mins, secs),
                    fontSize = 13.sp,
                    color = AppleBlueDock,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else if (stopAfterTrack) {
                Text(
                    text = "Will pause when the current track ends",
                    fontSize = 13.sp,
                    color = AppleBlueDock,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { min ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable {
                                haptics.tap()
                                onStartMinutes(min)
                                onDismiss()
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text("$min min", color = Color.White, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { txt -> customMinutesText = txt.filter { it.isDigit() }.take(3) },
                    label = { Text("Custom minutes") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    enabled = (customMinutesText.toIntOrNull() ?: 0) in 1..240,
                    onClick = {
                        val mins = customMinutesText.toIntOrNull() ?: return@Button
                        haptics.tap()
                        onStartMinutes(mins)
                        onDismiss()
                    }
                ) {
                    Text("Set")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
            SheetActionRow(
                icon = Icons.Default.MusicNote,
                label = if (stopAfterTrack) "✓ Stop after this track" else "Stop after this track"
            ) {
                haptics.tap()
                onToggleStopAfterTrack(!stopAfterTrack)
                onDismiss()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaybackSpeedSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberHapticsManager()
    var sliderValue by remember(currentSpeed) { mutableFloatStateOf(currentSpeed.coerceIn(0.5f, 2.0f)) }
    val presets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SheetContainerColor.copy(alpha = 0.95f),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Speed, contentDescription = null, tint = AppleBlueDock, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Playback Speed", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = {
                        haptics.tap()
                        sliderValue = 1.0f
                        onSelectSpeed(1.0f)
                    }
                ) {
                    Text("Reset 1.0×")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = String.format(Locale.US, "%.2f×", sliderValue),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = AppleBlueDock
            )
            Slider(
                value = sliderValue,
                onValueChange = { raw ->
                    val snapped = kotlin.math.round(raw * 20f) / 20f
                    sliderValue = snapped.coerceIn(0.5f, 2.0f)
                },
                onValueChangeFinished = {
                    haptics.tap()
                    onSelectSpeed(sliderValue)
                },
                valueRange = 0.5f..2.0f,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = AppleBlueDock,
                    inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                )
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { preset ->
                    val selected = kotlin.math.abs(sliderValue - preset) < 0.02f
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) AppleBlueDock else Color.White.copy(alpha = 0.12f))
                            .clickable {
                                haptics.tap()
                                sliderValue = preset
                                onSelectSpeed(preset)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${preset}×",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        color = AppleBlueDock.copy(alpha = 0.90f),
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 13.sp,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    queue: List<Song>,
    currentSongId: Long,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSongClick: (Song) -> Unit,
    onDismiss: () -> Unit,
    sourceLabel: String = "Library",
    onSelectQueueIndex: ((Int) -> Unit)? = null,
    onRemoveAt: ((Int) -> Song?)? = null,
    onInsertAt: ((Int, Song) -> Unit)? = null,
    onMoveItem: ((Int, Int) -> Unit)? = null,
    onPlayNextAt: ((Int) -> Unit)? = null,
    onClearQueue: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = rememberHapticsManager()
    val thumbPx = with(density) { 42.dp.roundToPx() }
    val backdrop = LocalLiquidGlassBackdrop.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetContainerColor.copy(alpha = 0.90f),
        contentColor = Color.White
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .hazeBlurSurface(
                    backdrop = backdrop,
                    blurRadius = 26.dp,
                    tintColor = SheetContainerColor.copy(alpha = 0.62f),
                    backgroundColor = SheetContainerColor
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (multiSelectMode) "${selectedIndices.size} selected" else "Continue Playing",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (!multiSelectMode) {
                            Text(
                                text = "From $sourceLabel",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (multiSelectMode) {
                        IconButton(
                            enabled = selectedIndices.isNotEmpty() && onRemoveAt != null,
                            onClick = {
                                haptics.tap()
                                selectedIndices.sortedDescending().forEach { idx ->
                                    onRemoveAt?.invoke(idx)
                                }
                                selectedIndices = emptySet()
                                multiSelectMode = false
                            },
                            modifier = Modifier.size(36.dp).aspectRatio(1f)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove selected", tint = Color(0xFFFF6961))
                        }
                        IconButton(
                            onClick = {
                                haptics.tap()
                                selectedIndices = emptySet()
                                multiSelectMode = false
                            },
                            modifier = Modifier.size(36.dp).aspectRatio(1f)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Exit multi-select", tint = Color.White)
                        }
                    } else {
                        if (onRemoveAt != null && queue.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable {
                                        haptics.tap()
                                        multiSelectMode = true
                                    }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Select", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (onClearQueue != null && queue.size > 1) {
                            TextButton(
                                onClick = {
                                    haptics.tap()
                                    onClearQueue()
                                }
                            ) {
                                Text("Clear", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp)
                            }
                        }
                    }
                }

                // 4-button playback-mode pill bar: Shuffle, Repeat, Infinite/Autoplay, Mix/Crossfade
                if (!multiSelectMode) {
                    val repeatActive = repeatMode != Player.REPEAT_MODE_OFF
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (shuffleEnabled) AppleBlueDock else Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    haptics.tap()
                                    onToggleShuffle()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = "Shuffle", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (repeatActive) AppleBlueDock else Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    haptics.tap()
                                    onCycleRepeat()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                contentDescription = "Repeat",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    haptics.tap()
                                    onCycleRepeat()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("∞", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    haptics.tap()
                                    onToggleShuffle()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Mix", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.10f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                if (queue.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Queue is empty", color = Color.White.copy(alpha = 0.6f))
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        itemsIndexed(
                            items = queue,
                            key = { idx, s -> "q_${s.id}_$idx" },
                            contentType = { _, _ -> "queue_song" }
                        ) { idx, item ->
                            val isCurrent = item.id == currentSongId
                            val isSelected = idx in selectedIndices

                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = { value ->
                                    when (value) {
                                        SwipeToDismissBoxValue.EndToStart -> {
                                            if (onRemoveAt != null) {
                                                haptics.tap()
                                                val removed = onRemoveAt(idx)
                                                if (removed != null && onInsertAt != null) {
                                                    scope.launch {
                                                        val res = snackbarHostState.showSnackbar(
                                                            message = "Removed ${removed.title}",
                                                            actionLabel = "Undo"
                                                        )
                                                        if (res == SnackbarResult.ActionPerformed) {
                                                            onInsertAt(idx, removed)
                                                        }
                                                    }
                                                }
                                            }
                                            false
                                        }
                                        SwipeToDismissBoxValue.StartToEnd -> {
                                            if (onPlayNextAt != null) {
                                                haptics.tap()
                                                onPlayNextAt(idx)
                                            }
                                            false
                                        }
                                        SwipeToDismissBoxValue.Settled -> false
                                    }
                                }
                            )

                            SwipeToDismissBox(
                                state = dismissState,
                                enableDismissFromStartToEnd = !multiSelectMode && onPlayNextAt != null,
                                enableDismissFromEndToStart = !multiSelectMode && onRemoveAt != null,
                                backgroundContent = {
                                    val dir = dismissState.dismissDirection
                                    val bgColor by animateColorAsState(
                                        targetValue = when (dir) {
                                            SwipeToDismissBoxValue.StartToEnd -> AppleBlueDock.copy(alpha = 0.45f)
                                            SwipeToDismissBoxValue.EndToStart -> Color(0xFFFF453A).copy(alpha = 0.45f)
                                            else -> Color.Transparent
                                        },
                                        label = "queue_swipe_bg"
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(bgColor)
                                            .padding(horizontal = 20.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = if (dir == SwipeToDismissBoxValue.EndToStart) Arrangement.End else Arrangement.Start
                                    ) {
                                        if (dir == SwipeToDismissBoxValue.StartToEnd) {
                                            Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = "Play Next", tint = Color.White)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Play Next", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        } else if (dir == SwipeToDismissBoxValue.EndToStart) {
                                            Text("Remove", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color.White)
                                        }
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            when {
                                                isSelected -> AppleBlueDock.copy(alpha = 0.22f)
                                                isCurrent -> Color.White.copy(alpha = 0.10f)
                                                else -> SheetContainerColor.copy(alpha = 0.96f)
                                            }
                                        )
                                        .clickable {
                                            haptics.tap()
                                            if (multiSelectMode) {
                                                selectedIndices = if (isSelected) selectedIndices - idx else selectedIndices + idx
                                            } else {
                                                if (onSelectQueueIndex != null) {
                                                    onSelectQueueIndex(idx)
                                                } else {
                                                    onSongClick(item)
                                                }
                                                onDismiss()
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (multiSelectMode) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                            contentDescription = null,
                                            tint = if (isSelected) AppleBlueDock else Color.White.copy(alpha = 0.6f),
                                            modifier = Modifier
                                                .padding(end = 10.dp)
                                                .size(20.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White.copy(alpha = 0.08f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (item.albumArtUri != null) {
                                            val queueArtRequest = remember(item.albumArtUri, thumbPx) {
                                                ImageRequest.Builder(context)
                                                    .data(item.albumArtUri)
                                                    .size(thumbPx, thumbPx)
                                                    .build()
                                            }
                                            AsyncImage(
                                                model = queueArtRequest,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.matchParentSize()
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.MusicNote,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.6f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            color = if (isCurrent) AppleBlueDock else Color.White,
                                            fontSize = 15.sp,
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.artist,
                                            color = Color.White.copy(alpha = 0.62f),
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!multiSelectMode && onMoveItem != null) {
                                        IconButton(
                                            enabled = idx > 0,
                                            onClick = {
                                                haptics.tap()
                                                onMoveItem(idx, idx - 1)
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ArrowUpward,
                                                contentDescription = "Move up",
                                                tint = Color.White.copy(alpha = if (idx > 0) 0.72f else 0.2f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            enabled = idx < queue.lastIndex,
                                            onClick = {
                                                haptics.tap()
                                                onMoveItem(idx, idx + 1)
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ArrowDownward,
                                                contentDescription = "Move down",
                                                tint = Color.White.copy(alpha = if (idx < queue.lastIndex) 0.72f else 0.2f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreActionsSheet(
    song: Song,
    playlists: List<String>,
    onAddToPlaylist: (Long, String) -> Unit,
    onCreatePlaylistAndAdd: (Long, String) -> Boolean,
    onGoToAlbum: () -> Unit,
    onGoToArtist: () -> Unit,
    onGoToFolder: () -> Unit,
    onOpenSpecs: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSongInfo: (() -> Unit)? = null,
    onOpenSleepTimer: (() -> Unit)? = null,
    onOpenPlaybackSpeed: (() -> Unit)? = null
) {
    val haptics = rememberHapticsManager()
    var showPlaylistDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SheetContainerColor,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                Text(
                    text = song.title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${song.artist} — ${song.album}",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(
                color = Color.White.copy(alpha = 0.10f),
                modifier = Modifier.padding(vertical = 8.dp)
            )
            SheetActionRow(Icons.AutoMirrored.Filled.PlaylistAdd, "Add to Playlist") {
                haptics.tap()
                showPlaylistDialog = true
            }
            if (onOpenSleepTimer != null) {
                SheetActionRow(Icons.Default.Bedtime, "Sleep Timer") {
                    haptics.tap()
                    onDismiss()
                    onOpenSleepTimer()
                }
            }
            if (onOpenPlaybackSpeed != null) {
                SheetActionRow(Icons.Default.Speed, "Playback Speed") {
                    haptics.tap()
                    onDismiss()
                    onOpenPlaybackSpeed()
                }
            }
            if (onOpenSongInfo != null) {
                SheetActionRow(Icons.Default.Info, "Song Info & Credits") {
                    haptics.tap()
                    onDismiss()
                    onOpenSongInfo()
                }
            }
            SheetActionRow(Icons.Default.Album, "Go to Album") {
                haptics.tap()
                onDismiss()
                onGoToAlbum()
            }
            SheetActionRow(Icons.Default.Person, "Go to Artist") {
                haptics.tap()
                onDismiss()
                onGoToArtist()
            }
            SheetActionRow(Icons.Default.Folder, "Go to Folder") {
                haptics.tap()
                onDismiss()
                onGoToFolder()
            }
            SheetActionRow(Icons.Default.GraphicEq, "Stats for Nerds") {
                haptics.tap()
                onDismiss()
                onOpenSpecs()
            }
        }
    }

    if (showPlaylistDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPlaylistDialog = false },
            title = { Text("Add to playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("New playlist name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (onCreatePlaylistAndAdd(song.id, newName)) {
                                showPlaylistDialog = false
                                onDismiss()
                            }
                        },
                        enabled = newName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Create & Add")
                    }
                    if (playlists.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        playlists.forEach { name ->
                            TextButton(
                                onClick = {
                                    onAddToPlaylist(song.id, name)
                                    showPlaylistDialog = false
                                    onDismiss()
                                },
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
                TextButton(onClick = { showPlaylistDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            fontSize = 16.sp,
            color = Color.White,
            fontWeight = FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsBottomSheet(
    song: Song,
    lyrics: List<LyricLine>,
    currentPositionMs: Long,
    onSeek: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val activeIndex = remember(lyrics, currentPositionMs) {
        LrcParser.findActiveIndex(lyrics, currentPositionMs)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0 && activeIndex < lyrics.size) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetContainerColor,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 260.dp, max = 560.dp)
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "Lyrics",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = song.title,
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (lyrics.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No local lyrics file found",
                        fontSize = 15.sp,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(
                        items = lyrics,
                        key = { idx, line -> "sheet_lyr_${idx}_${line.timestampMs}" },
                        contentType = { _, _ -> "lyric_line" }
                    ) { idx, line ->
                        val isActive = idx == activeIndex
                        if (line.isInstrumental) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSeek(line.timestampMs) }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(3) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (isActive) 9.dp else 7.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = if (isActive) 0.9f else 0.35f))
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = line.text,
                                fontSize = if (isActive) 22.sp else if (line.isBackgroundVocal) 15.sp else 17.sp,
                                lineHeight = if (isActive) 32.sp else 26.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                color = Color.White.copy(
                                    alpha = when {
                                        isActive -> 1f
                                        line.isBackgroundVocal -> 0.36f
                                        else -> 0.48f
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSeek(line.timestampMs) }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
