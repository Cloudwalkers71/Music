package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class PlaylistWithCountRow(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val trackCount: Int,
    val coverUriString: String?
)

@Dao
interface AuraPulseDao {

    @Query(
        """
        SELECT p.id, p.name, p.createdAtMs,
               COUNT(pt.trackId) AS trackCount,
               (SELECT pt2.artworkUriString FROM playlist_tracks pt2
                WHERE pt2.playlistId = p.id AND pt2.artworkUriString IS NOT NULL
                ORDER BY pt2.position ASC LIMIT 1) AS coverUriString
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON p.id = pt.playlistId
        GROUP BY p.id
        ORDER BY p.createdAtMs DESC
        """
    )
    fun observePlaylists(): Flow<List<PlaylistWithCountRow>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    fun observePlaylist(playlistId: Long): Flow<PlaylistEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    fun observePlaylistTracks(playlistId: Long): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextPlaylistPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(item: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun updatePlaylistTrackPosition(playlistId: Long, trackId: Long, position: Int)

    @Transaction
    suspend fun reorderPlaylistTracks(playlistId: Long, orderedTrackIds: List<Long>) {
        orderedTrackIds.forEachIndexed { index, trackId ->
            updatePlaylistTrackPosition(playlistId, trackId, index)
        }
    }

    // Track stats (Favorites + Recently Played)
    @Query("SELECT trackId FROM track_stats WHERE isFavorite = 1")
    fun observeFavoriteTrackIds(): Flow<List<Long>>

    @Query("SELECT * FROM track_stats WHERE isFavorite = 1 ORDER BY lastPlayedAtMs DESC, title ASC")
    fun observeFavorites(): Flow<List<TrackStatsEntity>>

    @Query("SELECT * FROM track_stats WHERE lastPlayedAtMs > 0 ORDER BY lastPlayedAtMs DESC LIMIT 30")
    fun observeRecentlyPlayed(): Flow<List<TrackStatsEntity>>

    @Query("SELECT * FROM track_stats WHERE trackId = :trackId LIMIT 1")
    suspend fun getTrackStats(trackId: Long): TrackStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackStats(stats: TrackStatsEntity)

    // SAF Imported Tracks
    @Query("SELECT * FROM imported_tracks ORDER BY addedAtMs DESC")
    fun observeImportedTracks(): Flow<List<ImportedTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportedTracks(items: List<ImportedTrackEntity>)

    @Query("DELETE FROM imported_tracks WHERE id = :id")
    suspend fun deleteImportedTrack(id: Long)

    // Custom EQ Presets
    @Query("SELECT * FROM eq_presets ORDER BY createdAtMs DESC")
    fun observeCustomPresets(): Flow<List<EqPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEqPreset(preset: EqPresetEntity)

    @Query("DELETE FROM eq_presets WHERE name = :name")
    suspend fun deleteEqPreset(name: String)
}
