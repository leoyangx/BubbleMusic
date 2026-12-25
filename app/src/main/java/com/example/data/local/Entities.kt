package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object TrackSource {
    const val LOCAL = "LOCAL"
    const val ONLINE = "ONLINE"
}

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val uriString: String,
    val title: String,
    val artist: String,
    val album: String,
    val moodTag: String,
    val durationMs: Long,
    val artworkPath: String?,
    val bundledArtworkRes: String?,
    val formatBadge: String,
    val sampleRateHz: Int = 44100,
    val bitrateKbps: Int = 192,
    val lrcContent: String?,
    val primaryColor: Int,
    val secondaryColor: Int,
    val accentColor: Int,
    val isFavorite: Boolean = false,
    val isBuiltIn: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val sourceType: String = TrackSource.LOCAL,
    val onlineId: Long? = null,
    val coverUrl: String? = null,
    val localCachePath: String? = null,
    val isDownloaded: Boolean = false
) {
    val isOnline: Boolean get() = sourceType == TrackSource.ONLINE
    val hasLocalFile: Boolean get() = !isOnline || (isDownloaded && !localCachePath.isNullOrBlank())
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_track_refs",
    primaryKeys = ["playlistId", "trackId"]
)
data class PlaylistTrackCrossRef(
    val playlistId: String,
    val trackId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "listening_stats")
data class ListeningStatsEntity(
    @PrimaryKey val id: Int = 1,
    val totalListeningSeconds: Long = 0L,
    val totalTrackPlays: Int = 0
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val keyword: String,
    val searchedAt: Long = System.currentTimeMillis()
)

data class PlaylistSummary(
    val playlist: PlaylistEntity,
    val tracks: List<TrackEntity>
)

data class AlbumGroup(
    val name: String,
    val artist: String,
    val tracks: List<TrackEntity>
) {
    val coverTrack: TrackEntity get() = tracks.first()
}

data class ArtistGroup(
    val name: String,
    val tracks: List<TrackEntity>
) {
    val coverTrack: TrackEntity get() = tracks.first()
}

data class LyricLine(
    val timeMs: Long,
    val text: String
)

object LrcParser {
    private val timeTagRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(raw: String?): List<LyricLine> {
        if (raw.isNullOrBlank()) return emptyList()
        val result = mutableListOf<LyricLine>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val matches = timeTagRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val text = trimmed.replace(timeTagRegex, "").trim()
                if (text.isNotEmpty()) {
                    for (m in matches) {
                        val min = m.groupValues[1].toLongOrNull() ?: 0L
                        val sec = m.groupValues[2].toLongOrNull() ?: 0L
                        val frac = m.groupValues[3]
                        val ms = when (frac.length) {
                            1 -> (frac.toLongOrNull() ?: 0L) * 100L
                            2 -> (frac.toLongOrNull() ?: 0L) * 10L
                            3 -> frac.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        result.add(LyricLine(min * 60_000L + sec * 1000L + ms, text))
                    }
                }
            }
        }
        return result.sortedBy { it.timeMs }
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var idx = 0
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs + 160L) {
                idx = i
            } else {
                break
            }
        }
        return idx
    }

    fun activeLineProgress(lines: List<LyricLine>, index: Int, positionMs: Long, trackDurationMs: Long): Float {
        if (index !in lines.indices) return 0f
        val start = lines[index].timeMs
        val end = lines.getOrNull(index + 1)?.timeMs ?: trackDurationMs.coerceAtLeast(start + 3000L)
        val span = (end - start).coerceAtLeast(400L)
        return ((positionMs - start).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }
}
