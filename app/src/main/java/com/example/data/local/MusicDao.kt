package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    @Query("SELECT * FROM tracks ORDER BY isBuiltIn ASC, addedAt DESC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id = :trackId LIMIT 1")
    suspend fun getTrackById(trackId: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE sourceType = 'LOCAL' AND isBuiltIn = 0")
    suspend fun getAllLocalTracks(): List<TrackEntity>

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun countTracks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTracks(tracks: List<TrackEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: TrackEntity)

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id = :trackId")
    suspend fun setFavorite(trackId: String, favorite: Boolean)

    @Query("UPDATE tracks SET lrcContent = :lrcContent WHERE id = :trackId")
    suspend fun updateTrackLrc(trackId: String, lrcContent: String)

    @Query("UPDATE tracks SET primaryColor = :primary, secondaryColor = :secondary, accentColor = :accent WHERE id = :trackId")
    suspend fun updateTrackColors(trackId: String, primary: Int, secondary: Int, accent: Int)

    @Query(
        """
        UPDATE tracks
        SET isDownloaded = :downloaded, localCachePath = :localPath, formatBadge = :formatBadge, uriString = :uriString
        WHERE id = :trackId
        """
    )
    suspend fun markTrackDownloaded(
        trackId: String,
        downloaded: Boolean,
        localPath: String,
        formatBadge: String,
        uriString: String
    )

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedAt = :timestamp WHERE id = :trackId")
    suspend fun incrementPlayCount(trackId: String, timestamp: Long)

    @Query("DELETE FROM tracks WHERE id = :trackId")
    suspend fun deleteTrackById(trackId: String)

    @Query("DELETE FROM tracks WHERE isBuiltIn = 1")
    suspend fun deleteBuiltInTracks()

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observeAllPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_track_refs ORDER BY addedAt ASC")
    fun observeAllPlaylistRefs(): Flow<List<PlaylistTrackCrossRef>>

    @Query("SELECT COUNT(*) FROM playlists")
    suspend fun countPlaylists(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistRef(ref: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_track_refs WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String)

    @Query("DELETE FROM playlist_track_refs WHERE trackId = :trackId")
    suspend fun deleteRefsForTrack(trackId: String)

    @Query("DELETE FROM playlist_track_refs WHERE playlistId = :playlistId")
    suspend fun clearPlaylistRefs(playlistId: String)

    @Query("DELETE FROM playlist_track_refs WHERE playlistId IN ('pl_late_night', 'pl_hifi_master') OR trackId LIKE 'builtin_%'")
    suspend fun deleteDemoPlaylistRefs()

    @Query("DELETE FROM playlists WHERE id IN ('pl_late_night', 'pl_hifi_master')")
    suspend fun deleteDemoPlaylists()

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylistById(playlistId: String)

    // Listening Statistics
    @Query("SELECT * FROM listening_stats WHERE id = 1")
    fun observeStats(): Flow<ListeningStatsEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun ensureStatsRow(stats: ListeningStatsEntity = ListeningStatsEntity())

    @Query("UPDATE listening_stats SET totalListeningSeconds = totalListeningSeconds + :deltaSec WHERE id = 1")
    suspend fun addListeningSeconds(deltaSec: Long)

    @Query("UPDATE listening_stats SET totalTrackPlays = totalTrackPlays + 1 WHERE id = 1")
    suspend fun incrementTotalPlays()

    // Search History
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 16")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchHistory(item: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE keyword = :keyword")
    suspend fun deleteSearchKeyword(keyword: String)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()
}
