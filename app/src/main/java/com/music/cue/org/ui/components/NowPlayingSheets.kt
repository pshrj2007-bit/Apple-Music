package com.music.cue.org.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

private val SheetContainerColor = Color(0xFF1A1A1E)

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
                if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format(java.util.Locale.US, "%.1f kHz", khz)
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
                String.format(java.util.Locale.US, "%+.2f dB%s", it, src)
            } ?: "None"
            val activeRgText = if (telemetry.replayGainBypassReason != null) {
                "Bypassed (${telemetry.replayGainBypassReason})"
            } else {
                String.format(java.util.Locale.US, "%+.2f dB", telemetry.activeReplayGainDb)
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
            maxLines = 1,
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
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val density = LocalDensity.current
    val thumbPx = with(density) { 42.dp.roundToPx() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetContainerColor,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Playing Next",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                val shuffleBg = if (shuffleEnabled) AppleBlueDock else Color.White.copy(alpha = 0.12f)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(shuffleBg)
                        .clickable(onClick = onToggleShuffle)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                val repeatActive = repeatMode != Player.REPEAT_MODE_OFF
                val repeatBg = if (repeatActive) AppleBlueDock else Color.White.copy(alpha = 0.12f)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(repeatBg)
                        .clickable(onClick = onCycleRepeat)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) {
                            Icons.Default.RepeatOne
                        } else {
                            Icons.Default.Repeat
                        },
                        contentDescription = "Repeat",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(
                color = Color.White.copy(alpha = 0.10f),
                modifier = Modifier.padding(vertical = 6.dp)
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
                    ) { _, item ->
                        val isCurrent = item.id == currentSongId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isCurrent) Color.White.copy(alpha = 0.10f) else Color.Transparent
                                )
                                .clickable {
                                    onSongClick(item)
                                    onDismiss()
                                }
                                .padding(horizontal = 20.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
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
                        }
                    }
                }
            }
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
    onDismiss: () -> Unit
) {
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
                showPlaylistDialog = true
            }
            SheetActionRow(Icons.Default.Album, "Go to Album") {
                onDismiss()
                onGoToAlbum()
            }
            SheetActionRow(Icons.Default.Person, "Go to Artist") {
                onDismiss()
                onGoToArtist()
            }
            SheetActionRow(Icons.Default.Folder, "Go to Folder") {
                onDismiss()
                onGoToFolder()
            }
            SheetActionRow(Icons.Default.Info, "Audio File Specs") {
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
                        Text(
                            text = line.text,
                            fontSize = if (isActive) 22.sp else 17.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (isActive) Color.White else Color.White.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeek(line.timestampMs) }
                        )
                    }
                }
            }
        }
    }
}
