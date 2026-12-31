package com.music.cue.org.repos

import android.content.ContentUris
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import android.provider.MediaStore
import androidx.core.net.toUri
import com.music.cue.org.data.Song
import java.io.File

class SongRepos(private val context: Context) {
    fun fetchSongs(): List<Song> {
        val songs = mutableListOf<Song>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DATA)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.SIZE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.Audio.Media.TITLE} ASC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val dataColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val displayNameColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val dateAddedColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val sizeColumn = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val relativePathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val title = cursor.getString(titleColumn) ?: "Unknown"
                val artist = cursor.getString(artistColumn) ?: "Unknown Artist"
                val album = cursor.getString(albumColumn) ?: "Unknown Album"
                val duration = cursor.getLong(durationColumn)
                val albumId = cursor.getLong(albumIdColumn)
                val data = if (dataColumn >= 0) cursor.getString(dataColumn) else null
                val displayName = if (displayNameColumn >= 0) cursor.getString(displayNameColumn) else null
                val dateAdded = if (dateAddedColumn >= 0) cursor.getLong(dateAddedColumn) else 0L
                val sizeBytes = if (sizeColumn >= 0) cursor.getLong(sizeColumn) else 0L
                val relativePath = if (relativePathColumn >= 0) cursor.getString(relativePathColumn) else null

                val rawFolderPath = if (!data.isNullOrBlank()) {
                    File(data).parent?.trimEnd('/') ?: ""
                } else {
                    relativePath?.trimEnd('/') ?: ""
                }
                val folderPath = rawFolderPath.ifBlank { "Unknown" }
                val folderName = File(folderPath).name.ifBlank { "Unknown" }

                val extensionSource = displayName?.takeIf { it.isNotBlank() } ?: data.orEmpty()
                val fileExtension = extensionSource.substringAfterLast('.', "").lowercase()
                val isLossless = fileExtension in LOSSLESS_EXTENSIONS

                val contentUri = ContentUris.withAppendedId(collection, id).toString()
                val albumArtUri = ContentUris.withAppendedId(
                    "content://media/external/audio/albumart".toUri(),
                    albumId
                ).toString()

                songs.add(
                    Song(
                        id = id,
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = duration,
                        contentUri = contentUri,
                        albumArtUri = albumArtUri,
                        folderName = folderName,
                        folderPath = folderPath,
                        fileExtension = fileExtension,
                        isLossless = isLossless,
                        filePath = data.orEmpty(),
                        dateAdded = dateAdded,
                        sizeBytes = sizeBytes
                    )
                )
            }
        }
        return songs
    }

    fun isAlacTrack(contentUri: String): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, contentUri.toUri(), null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME)
                if (mime.equals(ALAC_MIME_TYPE, ignoreCase = true)) {
                    return true
                }
            }
            false
        } catch (_: Exception) {
            false
        } finally {
            extractor.release()
        }
    }

    companion object {
        private val LOSSLESS_EXTENSIONS = setOf("flac", "wav", "alac")
        private const val ALAC_MIME_TYPE = "audio/alac"
    }
}
