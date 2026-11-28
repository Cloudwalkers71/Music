package com.example.data

import android.net.Uri
import com.example.data.db.AuraPulseDao
import com.example.data.db.EqPresetEntity
import com.example.data.db.ImportedTrackEntity
import com.example.data.db.PlaylistEntity
import com.example.data.db.PlaylistTrackEntity
import com.example.data.db.TrackStatsEntity
import com.example.model.AudioTrack
import com.example.model.EqPreset
import com.example.model.PlaylistSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class MusicRepository(
    private val scanner: LocalAudioScanner,
    private val dao: AuraPulseDao,
    val preferences: DspPreferencesRepository
) {
    private val _mediaStoreTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    val allTracksFlow: Flow<List<AudioTrack>> = combine(
        _mediaStoreTracks,
        dao.observeImportedTracks()
    ) { deviceTracks, imported ->
        val importedTracks = imported.map { it.toAudioTrack() }
        val existingUris = deviceTracks.mapTo(HashSet()) { it.uriString }
        val uniqueImported = importedTracks.filterNot { it.uriString in existingUris }
        uniqueImported + deviceTracks
    }

    val playlistsFlow: Flow<List<PlaylistSummary>> = dao.observePlaylists().map { rows ->
        rows.map { row ->
            PlaylistSummary(
                id = row.id,
                name = row.name,
                trackCount = row.trackCount,
                coverUriString = row.coverUriString,
                createdAtMs = row.createdAtMs
            )
        }
    }

    val favoriteIdsFlow: Flow<Set<Long>> = dao.observeFavoriteTrackIds().map { it.toSet() }

    val favoriteTracksFlow: Flow<List<AudioTrack>> = dao.observeFavorites().map { list ->
        list.map { it.toAudioTrack() }
    }

    val recentTracksFlow: Flow<List<AudioTrack>> = dao.observeRecentlyPlayed().map { list ->
        list.map { it.toAudioTrack() }
    }

    val customPresetsFlow: Flow<List<EqPreset>> = dao.observeCustomPresets().map { entities ->
        entities.map { entity ->
            EqPreset(
                name = entity.name,
                bandLevelsDb = entity.bandLevelsCsv.split(",").mapNotNull { it.toFloatOrNull() }
                    .takeIf { it.size == 5 } ?: listOf(0f, 0f, 0f, 0f, 0f),
                bassStrength = entity.bassStrength,
                trebleStrength = entity.trebleStrength,
                virtualizerStrength = entity.virtualizerStrength,
                isBuiltIn = false
            )
        }
    }

    suspend fun rescanDeviceLibrary() {
        _isScanning.value = true
        try {
            _mediaStoreTracks.value = scanner.scanDeviceAudio()
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun importSafAudioUris(uris: List<Uri>): List<AudioTrack> {
        val entities = scanner.extractSafAudioMetadata(uris)
        if (entities.isNotEmpty()) {
            dao.insertImportedTracks(entities)
        }
        return entities.map { it.toAudioTrack() }
    }

    fun observePlaylist(playlistId: Long): Flow<PlaylistEntity?> = dao.observePlaylist(playlistId)

    fun observePlaylistTracks(playlistId: Long): Flow<List<AudioTrack>> =
        dao.observePlaylistTracks(playlistId).map { rows ->
            rows.map { row ->
                AudioTrack(
                    id = row.trackId,
                    uriString = row.uriString,
                    title = row.title,
                    artist = row.artist,
                    album = row.album,
                    durationMs = row.durationMs,
                    artworkUriString = row.artworkUriString,
                    mimeType = row.mimeType,
                    formatLabel = row.formatLabel
                )
            }
        }

    suspend fun createPlaylist(name: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1L
        return dao.insertPlaylist(PlaylistEntity(name = trimmed))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            dao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) = dao.deletePlaylist(playlistId)

    suspend fun addTrackToPlaylist(playlistId: Long, track: AudioTrack) {
        val nextPos = dao.nextPlaylistPosition(playlistId)
        dao.insertPlaylistTrack(
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = track.id,
                uriString = track.uriString,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                artworkUriString = track.artworkUriString,
                mimeType = track.mimeType,
                formatLabel = track.formatLabel,
                position = nextPos
            )
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        dao.removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun movePlaylistTrack(playlistId: Long, tracks: List<AudioTrack>, fromIndex: Int, toIndex: Int) {
        if (fromIndex !in tracks.indices || toIndex !in tracks.indices || fromIndex == toIndex) return
        val mutable = tracks.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        dao.reorderPlaylistTracks(playlistId, mutable.map { it.id })
    }

    suspend fun toggleFavorite(track: AudioTrack) {
        val existing = dao.getTrackStats(track.id)
        val nextFavorite = !(existing?.isFavorite ?: false)
        dao.upsertTrackStats(
            TrackStatsEntity(
                trackId = track.id,
                uriString = track.uriString,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                artworkUriString = track.artworkUriString,
                formatLabel = track.formatLabel,
                isFavorite = nextFavorite,
                playCount = existing?.playCount ?: 0,
                lastPlayedAtMs = existing?.lastPlayedAtMs ?: 0L
            )
        )
    }

    suspend fun recordTrackPlay(track: AudioTrack) {
        val existing = dao.getTrackStats(track.id)
        dao.upsertTrackStats(
            TrackStatsEntity(
                trackId = track.id,
                uriString = track.uriString,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                artworkUriString = track.artworkUriString,
                formatLabel = track.formatLabel,
                isFavorite = existing?.isFavorite ?: false,
                playCount = (existing?.playCount ?: 0) + 1,
                lastPlayedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveCustomPreset(preset: EqPreset) {
        dao.upsertEqPreset(
            EqPresetEntity(
                name = preset.name.trim(),
                bandLevelsCsv = preset.bandLevelsDb.joinToString(","),
                bassStrength = preset.bassStrength,
                trebleStrength = preset.trebleStrength,
                virtualizerStrength = preset.virtualizerStrength
            )
        )
    }

    suspend fun deleteCustomPreset(name: String) = dao.deleteEqPreset(name)

    private fun ImportedTrackEntity.toAudioTrack() = AudioTrack(
        id = id,
        uriString = uriString,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        artworkUriString = null,
        mimeType = mimeType,
        formatLabel = formatLabel,
        bitrateKbps = if (durationMs > 0L && sizeBytes > 0L) {
            ((sizeBytes * 8L) / durationMs).toInt().coerceIn(32, 9999)
        } else 0,
        sizeBytes = sizeBytes,
        dateAddedSec = addedAtMs / 1000L,
        isImportedSaf = true
    )

    private fun TrackStatsEntity.toAudioTrack() = AudioTrack(
        id = trackId,
        uriString = uriString,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        artworkUriString = artworkUriString,
        formatLabel = formatLabel
    )
}
