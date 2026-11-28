package com.example.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.db.ImportedTrackEntity
import com.example.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

class LocalAudioScanner(private val context: Context) {

    suspend fun scanDeviceAudio(): List<AudioTrack> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<AudioTrack>()
        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DISPLAY_NAME
        )

        val selection = "${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf("3000")
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        runCatching {
            resolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val rawTitle = cursor.getString(titleCol).orEmpty()
                    val displayName = cursor.getString(nameCol).orEmpty()
                    val title = rawTitle.ifBlank {
                        displayName.substringBeforeLast('.').ifBlank { "Untitled Track" }
                    }
                    val artist = cursor.getString(artistCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Unknown Artist"
                    val album = cursor.getString(albumCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Local Audio"
                    val albumId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val mimeType = cursor.getString(mimeCol) ?: "audio/mpeg"
                    val sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val dateAdded = cursor.getLong(dateCol).coerceAtLeast(0L)
                    val formatLabel = resolveFormatLabel(mimeType, displayName)
                    val bitrateKbps = if (durationMs > 0L && sizeBytes > 0L) {
                        ((sizeBytes * 8L) / durationMs).toInt().coerceIn(32, 9999)
                    } else 0

                    val artUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId
                        ).toString()
                    } else null

                    tracks += AudioTrack(
                        id = id,
                        uriString = contentUri.toString(),
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = durationMs,
                        artworkUriString = artUri,
                        mimeType = mimeType,
                        formatLabel = formatLabel,
                        bitrateKbps = bitrateKbps,
                        sizeBytes = sizeBytes,
                        dateAddedSec = dateAdded,
                        isImportedSaf = false
                    )
                }
            }
        }
        tracks
    }

    suspend fun extractSafAudioMetadata(uris: List<Uri>): List<ImportedTrackEntity> =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            uris.mapNotNull { uri ->
                runCatching {
                    try {
                        resolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (_: SecurityException) {
                        // Some document providers return transient URIs; still attempt metadata read.
                    }

                    val (displayName, sizeBytes) = queryDisplayNameAndSize(resolver, uri)
                    val mimeType = resolver.getType(uri) ?: "audio/*"

                    val retriever = MediaMetadataRetriever()
                    var title = displayName.substringBeforeLast('.').ifBlank { "Imported Audio" }
                    var artist = "Unknown Artist"
                    var album = "Imported Files"
                    var durationMs = 0L

                    try {
                        retriever.setDataSource(context, uri)
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                            ?.takeIf { it.isNotBlank() }?.let { title = it }
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                            ?.takeIf { it.isNotBlank() }?.let { artist = it }
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                            ?.takeIf { it.isNotBlank() }?.let { album = it }
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                            ?.toLongOrNull()?.let { durationMs = it }
                    } catch (_: Exception) {
                    } finally {
                        runCatching { retriever.release() }
                    }

                    val stableId = -abs(uri.toString().hashCode().toLong()).let {
                        if (it == 0L) -1L else it
                    }
                    ImportedTrackEntity(
                        id = stableId,
                        uriString = uri.toString(),
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = durationMs,
                        mimeType = mimeType,
                        formatLabel = resolveFormatLabel(mimeType, displayName),
                        sizeBytes = sizeBytes
                    )
                }.getOrNull()
            }
        }

    private fun queryDisplayNameAndSize(resolver: ContentResolver, uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment ?: "Audio"
        var size = 0L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                        if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                    }
                }
        }
        return name to size
    }

    companion object {
        fun resolveFormatLabel(mimeType: String, fileName: String): String {
            val ext = fileName.substringAfterLast('.', "").uppercase()
            if (ext in setOf("FLAC", "WAV", "MP3", "AAC", "M4A", "OGG", "OPUS", "ALAC", "AIFF", "WMA")) {
                return ext
            }
            val lower = mimeType.lowercase()
            return when {
                "flac" in lower -> "FLAC"
                "wav" in lower || "x-wav" in lower -> "WAV"
                "opus" in lower -> "OPUS"
                "ogg" in lower || "vorbis" in lower -> "OGG"
                "aac" in lower -> "AAC"
                "mp4" in lower || "m4a" in lower -> "M4A"
                "alac" in lower -> "ALAC"
                "mpeg" in lower || "mp3" in lower -> "MP3"
                else -> "AUDIO"
            }
        }
    }
}
