package com.example.data.repository

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import androidx.palette.graphics.Palette
import com.example.data.local.DspPreferencesStore
import com.example.data.local.ListeningStatsEntity
import com.example.data.local.MusicDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSummary
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

data class LocalSyncResult(
    val addedCount: Int = 0,
    val removedCount: Int = 0,
    val updatedLrcCount: Int = 0,
    val hasAuthorizedFolders: Boolean = false
)

class MusicRepository(
    private val context: Context,
    private val dao: MusicDao,
    private val dspPrefs: DspPreferencesStore? = null
) {
    val allTracks: Flow<List<TrackEntity>> = dao.observeAllTracks()

    val playlists: Flow<List<PlaylistSummary>> = combine(
        dao.observeAllPlaylists(),
        dao.observeAllPlaylistRefs(),
        dao.observeAllTracks()
    ) { playlistEntities, refs, tracks ->
        val trackMap = tracks.associateBy { it.id }
        val refsByPlaylist = refs.groupBy { it.playlistId }
        playlistEntities.map { pl ->
            val plTracks = refsByPlaylist[pl.id].orEmpty().mapNotNull { trackMap[it.trackId] }
            PlaylistSummary(playlist = pl, tracks = plTracks)
        }
    }

    val listeningStats: Flow<ListeningStatsEntity> = dao.observeStats().map {
        it ?: ListeningStatsEntity()
    }

    private val coverCacheDir: File by lazy {
        File(context.filesDir, "track_covers").apply { mkdirs() }
    }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        dao.ensureStatsRow()
        // Purge any legacy built-in demo tracks & test playlists so the library stays 100% pure user music
        dao.deleteDemoPlaylistRefs()
        dao.deleteDemoPlaylists()
        dao.deleteBuiltInTracks()
    }

    suspend fun importAudioUris(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        val existingById = dao.getAllLocalTracks().associateBy { it.id }
        val imported = mutableListOf<TrackEntity>()
        for (uri in uris) {
            takePersistablePermissionSafe(uri)
            val trackId = "local_" + sha256Short(uri.toString())
            if (existingById.containsKey(trackId)) continue
            extractTrackMetadata(uri, sidecarLrc = null)?.let { imported.add(it) }
        }
        if (imported.isNotEmpty()) {
            dao.insertTracks(imported)
        }
        imported.size
    }

    suspend fun importMusicFolder(treeUri: Uri): Int = withContext(Dispatchers.IO) {
        takePersistablePermissionSafe(treeUri)
        dspPrefs?.addAuthorizedFolder(treeUri.toString())
        val existingById = dao.getAllLocalTracks().associateBy { it.id }.toMutableMap()
        val scanResult = scanSingleFolderIncremental(treeUri, existingById)
        if (scanResult.first.isNotEmpty()) {
            dao.insertTracks(scanResult.first)
        }
        scanResult.first.size
    }

    /**
     * Zero-permission local library auto-sync:
     * 1. Verifies every local track URI still exists & is readable; automatically purges deleted files
     *    along with their playlist cross-references and cached cover thumbnails.
     * 2. Incrementally rescans all previously authorized SAF music folders for newly added audio & .lrc files
     *    while preserving user favorites and play history.
     */
    suspend fun refreshLocalLibrary(): LocalSyncResult = withContext(Dispatchers.IO) {
        val existingLocal = dao.getAllLocalTracks()
        val survivingById = mutableMapOf<String, TrackEntity>()
        var removedCount = 0

        for (track in existingLocal) {
            if (isLocalTrackStillReadable(track.uriString)) {
                survivingById[track.id] = track
            } else {
                dao.deleteRefsForTrack(track.id)
                dao.deleteTrackById(track.id)
                track.artworkPath?.let { path ->
                    try { File(path).delete() } catch (_: Throwable) {}
                }
                removedCount++
            }
        }

        val folderUriStrings = linkedSetOf<String>()
        try {
            dspPrefs?.authorizedFoldersFlow?.first()?.let { folderUriStrings.addAll(it) }
        } catch (_: Throwable) {
        }
        try {
            context.contentResolver.persistedUriPermissions
                .filter { it.isReadPermission && DocumentsContract.isTreeUri(it.uri) }
                .forEach { folderUriStrings.add(it.uri.toString()) }
        } catch (_: Throwable) {
        }

        val newlyImported = mutableListOf<TrackEntity>()
        var updatedLrcCount = 0

        for (folderStr in folderUriStrings) {
            val treeUri = try { Uri.parse(folderStr) } catch (_: Throwable) { continue }
            val (added, lrcUpdated) = scanSingleFolderIncremental(treeUri, survivingById)
            newlyImported.addAll(added)
            updatedLrcCount += lrcUpdated
        }

        if (newlyImported.isNotEmpty()) {
            dao.insertTracks(newlyImported)
        }

        LocalSyncResult(
            addedCount = newlyImported.size,
            removedCount = removedCount,
            updatedLrcCount = updatedLrcCount,
            hasAuthorizedFolders = folderUriStrings.isNotEmpty()
        )
    }

    private suspend fun scanSingleFolderIncremental(
        treeUri: Uri,
        existingById: MutableMap<String, TrackEntity>
    ): Pair<List<TrackEntity>, Int> {
        val rootDoc = try {
            DocumentFile.fromTreeUri(context, treeUri)
        } catch (_: Throwable) {
            null
        } ?: return emptyList<TrackEntity>() to 0

        if (!rootDoc.exists() || !rootDoc.canRead()) {
            return emptyList<TrackEntity>() to 0
        }

        val audioFiles = mutableListOf<DocumentFile>()
        val lrcMap = mutableMapOf<String, Uri>()

        fun scan(dir: DocumentFile, depth: Int) {
            if (depth > 4) return
            val children = try { dir.listFiles() } catch (_: Throwable) { emptyArray() }
            for (file in children) {
                if (file.isDirectory) {
                    scan(file, depth + 1)
                } else {
                    val name = file.name.orEmpty()
                    val lower = name.lowercase()
                    when {
                        lower.endsWith(".lrc") -> lrcMap[name.substringBeforeLast('.').lowercase()] = file.uri
                        isSupportedAudio(file.type, lower) -> audioFiles.add(file)
                    }
                }
            }
        }
        scan(rootDoc, 0)

        val added = mutableListOf<TrackEntity>()
        var lrcUpdated = 0

        for (doc in audioFiles) {
            val uri = doc.uri
            val trackId = "local_" + sha256Short(uri.toString())
            val base = doc.name.orEmpty().substringBeforeLast('.').lowercase()
            val existing = existingById[trackId]

            if (existing != null) {
                if (existing.lrcContent.isNullOrBlank()) {
                    val lrcText = lrcMap[base]?.let { readTextSafe(it) }
                    if (!lrcText.isNullOrBlank()) {
                        dao.updateTrackLrc(existing.id, lrcText)
                        existingById[trackId] = existing.copy(lrcContent = lrcText)
                        lrcUpdated++
                    }
                }
                continue
            }

            val lrcText = lrcMap[base]?.let { readTextSafe(it) }
            extractTrackMetadata(uri, sidecarLrc = lrcText, fallbackName = doc.name)?.let { entity ->
                added.add(entity)
                existingById[entity.id] = entity
            }
        }

        return added to lrcUpdated
    }

    private fun isLocalTrackStillReadable(uriString: String): Boolean {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == ContentResolver.SCHEME_ANDROID_RESOURCE) return true
            if (uri.scheme == ContentResolver.SCHEME_FILE) {
                val path = uri.path ?: return false
                val file = File(path)
                return file.exists() && file.canRead() && file.length() > 0L
            }
            val doc = try { DocumentFile.fromSingleUri(context, uri) } catch (_: Throwable) { null }
            if (doc != null && !doc.exists()) {
                return false
            }
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length != 0L
            } ?: false
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun toggleFavorite(trackId: String, favorite: Boolean) {
        dao.setFavorite(trackId, favorite)
    }

    suspend fun removeTrack(trackId: String) {
        dao.deleteRefsForTrack(trackId)
        dao.deleteTrackById(trackId)
    }

    suspend fun createPlaylist(name: String, description: String = ""): PlaylistEntity {
        val entity = PlaylistEntity(
            id = "pl_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { "未命名歌单" },
            description = description.trim()
        )
        dao.insertPlaylist(entity)
        return entity
    }

    suspend fun deletePlaylist(playlistId: String) {
        dao.clearPlaylistRefs(playlistId)
        dao.deletePlaylistById(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: String, trackId: String) {
        dao.insertPlaylistRef(PlaylistTrackCrossRef(playlistId, trackId))
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        dao.removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun recordTrackPlay(trackId: String) {
        dao.ensureStatsRow()
        dao.incrementPlayCount(trackId, System.currentTimeMillis())
        dao.incrementTotalPlays()
    }

    val searchHistory: Flow<List<com.example.data.local.SearchHistoryEntity>> = dao.observeSearchHistory()

    suspend fun upsertTrack(track: TrackEntity) {
        dao.insertTrack(track)
    }

    suspend fun saveSearchKeyword(keyword: String) {
        val clean = keyword.trim()
        if (clean.isEmpty()) return
        dao.upsertSearchHistory(
            com.example.data.local.SearchHistoryEntity(
                keyword = clean,
                searchedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteSearchKeyword(keyword: String) {
        dao.deleteSearchKeyword(keyword)
    }

    suspend fun clearSearchHistory() {
        dao.clearSearchHistory()
    }

    suspend fun addListeningSeconds(seconds: Long) {
        if (seconds <= 0L) return
        dao.ensureStatsRow()
        dao.addListeningSeconds(seconds)
    }

    private fun takePersistablePermissionSafe(uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
        }
    }

    private fun isSupportedAudio(mime: String?, lowerName: String): Boolean {
        if (mime != null && mime.startsWith("audio/")) return true
        return lowerName.endsWith(".mp3") || lowerName.endsWith(".flac") ||
            lowerName.endsWith(".wav") || lowerName.endsWith(".m4a") ||
            lowerName.endsWith(".aac") || lowerName.endsWith(".ogg") ||
            lowerName.endsWith(".opus")
    }

    private fun readTextSafe(uri: Uri): String? = try {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
    } catch (_: Throwable) {
        null
    }

    private fun extractTrackMetadata(
        uri: Uri,
        sidecarLrc: String?,
        fallbackName: String? = null
    ): TrackEntity? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val displayName = fallbackName ?: queryDisplayName(uri) ?: "未知音轨"
            val cleanBase = displayName.substringBeforeLast('.')

            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() } ?: cleanBase
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() } ?: "本地艺人"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() } ?: "本地收藏"
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(1000L) ?: 180_000L
            val bitrateKbps = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull() ?: 320_000) / 1000
            val sampleRateHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull() ?: 44100
            } else {
                44100
            }
            val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?: context.contentResolver.getType(uri)
                ?: ""

            val codecLabel = when {
                mime.contains("flac", true) || displayName.endsWith(".flac", true) -> "FLAC"
                mime.contains("wav", true) || displayName.endsWith(".wav", true) -> "WAV"
                mime.contains("mp4", true) || mime.contains("aac", true) || displayName.endsWith(".m4a", true) -> "AAC"
                mime.contains("ogg", true) || mime.contains("opus", true) -> "OGG"
                else -> "MP3"
            }
            val qualityLabel = if (codecLabel == "FLAC" || codecLabel == "WAV") {
                "$codecLabel · ${sampleRateHz / 1000}kHz"
            } else {
                "$codecLabel · ${bitrateKbps}k"
            }

            val trackId = "local_" + sha256Short(uri.toString())
            val embeddedBytes = retriever.embeddedPicture
            var artworkPath: String? = null
            var paletteColors = fallbackPaletteForTitle(title)

            if (embeddedBytes != null && embeddedBytes.isNotEmpty()) {
                val bitmap = BitmapFactory.decodeByteArray(embeddedBytes, 0, embeddedBytes.size)
                if (bitmap != null) {
                    paletteColors = extractPaletteColors(bitmap)
                    val coverFile = File(coverCacheDir, "$trackId.jpg")
                    FileOutputStream(coverFile).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                    }
                    bitmap.recycle()
                    artworkPath = coverFile.absolutePath
                }
            }

            TrackEntity(
                id = trackId,
                uriString = uri.toString(),
                title = title,
                artist = artist,
                album = album,
                moodTag = "本地无损",
                durationMs = durationMs,
                artworkPath = artworkPath,
                bundledArtworkRes = null,
                formatBadge = qualityLabel,
                sampleRateHz = sampleRateHz,
                bitrateKbps = bitrateKbps,
                lrcContent = sidecarLrc,
                primaryColor = paletteColors.first,
                secondaryColor = paletteColors.second,
                accentColor = paletteColors.third,
                isFavorite = false,
                isBuiltIn = false,
                addedAt = System.currentTimeMillis()
            )
        } catch (_: Throwable) {
            null
        } finally {
            try { retriever.release() } catch (_: Throwable) {}
        }
    }

    private fun extractPaletteColors(bitmap: Bitmap): Triple<Int, Int, Int> {
        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val darkVibrant = palette.getDarkVibrantColor(0xFF10203B.toInt())
        val darkMuted = palette.getDarkMutedColor(0xFF181C30.toInt())
        val vibrant = palette.getVibrantColor(palette.getLightVibrantColor(0xFF47F2D9.toInt()))
        return Triple(darkVibrant, darkMuted, vibrant)
    }

    private fun fallbackPaletteForTitle(seed: String): Triple<Int, Int, Int> {
        val palettes = listOf(
            Triple(0xFF0E294B.toInt(), 0xFF1D4E68.toInt(), 0xFF47F2D9.toInt()),
            Triple(0xFF3E1D3F.toInt(), 0xFF6B2D5C.toInt(), 0xFFFF7EB6.toInt()),
            Triple(0xFF14362B.toInt(), 0xFF235D4B.toInt(), 0xFF5CF2B8.toInt()),
            Triple(0xFF452414.toInt(), 0xFF7A411B.toInt(), 0xFFFFBE6B.toInt()),
            Triple(0xFF1C1F4A.toInt(), 0xFF3C2A78.toInt(), 0xFF9C84FF.toInt())
        )
        return palettes[(seed.hashCode() and Int.MAX_VALUE) % palettes.size]
    }

    private fun queryDisplayName(uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    } catch (_: Throwable) {
        uri.lastPathSegment
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
