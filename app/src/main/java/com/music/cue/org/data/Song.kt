package com.music.cue.org.data

import androidx.compose.runtime.Immutable

@Immutable
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val contentUri: String,
    val albumArtUri: String? = null,
    val folderName: String = "",
    val folderPath: String = "",
    val fileExtension: String = "",
    val isLossless: Boolean = false,
    val filePath: String = "",
    val dateAdded: Long = 0L,
    val sizeBytes: Long = 0L,
    val albumArtist: String = "",
    val year: Int = 0,
    val trackNumber: Int = 0,
    val discNumber: Int = 0
)
