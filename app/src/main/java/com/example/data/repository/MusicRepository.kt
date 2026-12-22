package com.example.data.repository

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import androidx.palette.graphics.Palette
import com.example.R
import com.example.data.local.ListeningStatsEntity
import com.example.data.local.MusicDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSummary
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

class MusicRepository(
    private val context: Context,
    private val dao: MusicDao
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
        if (dao.countTracks() > 0) return@withContext

        val pkg = context.packageName
        val tracks = listOf(
            TrackEntity(
                id = "builtin_midnight_pulse",
                uriString = "${ContentResolver.SCHEME_ANDROID_RESOURCE}://$pkg/${R.raw.track_midnight_pulse}",
                title = "霓虹雨夜 · Midnight Pulse",
                artist = "Soda Acoustic Lab",
                album = "Midnight Neon Sessions",
                moodTag = "律动派对",
                durationMs = 16_550L,
                artworkPath = null,
                bundledArtworkRes = "img_cover_midnight_pulse_1797947009589",
                formatBadge = "MASTER · 44.1kHz",
                sampleRateHz = 44100,
                bitrateKbps = 192,
                lrcContent = """
                    [00:00.20]雨落霓虹街角 · 低频脉动渐起
                    [00:03.90]68Hz 下潜低音与二次谐波唤醒空间
                    [00:08.00]M/S 立体声场展开 · 电子粒子环绕耳畔
                    [00:12.10]点击母带图标 · 长按即刻对比原始干声
                """.trimIndent(),
                primaryColor = 0xFF0A244D.toInt(),
                secondaryColor = 0xFF0E6C85.toInt(),
                accentColor = 0xFF47F2D9.toInt(),
                isFavorite = true,
                isBuiltIn = true,
                addedAt = 4000L
            ),
            TrackEntity(
                id = "builtin_velvet_horizon",
                uriString = "${ContentResolver.SCHEME_ANDROID_RESOURCE}://$pkg/${R.raw.track_velvet_horizon}",
                title = "绯红地平线 · Velvet Horizon",
                artist = "Luna Synth Collective",
                album = "Twilight Mirage",
                moodTag = "纯净人声",
                durationMs = 17_770L,
                artworkPath = null,
                bundledArtworkRes = "img_cover_velvet_horizon_1797950850065",
                formatBadge = "MASTER · 44.1kHz",
                sampleRateHz = 44100,
                bitrateKbps = 192,
                lrcContent = """
                    [00:00.20]暮色漫过镜面湖 · 弦月浮于玫瑰云海
                    [00:04.40]1.85kHz 频段提纯 · 温暖合成器唱腔贴耳呈现
                    [00:08.80]240Hz 精确消闷 · 每一拍律动都干净通透
                    [00:13.20]上下滑动即可漫游下一段沉浸声景
                """.trimIndent(),
                primaryColor = 0xFF3A163D.toInt(),
                secondaryColor = 0xFF8B2E67.toInt(),
                accentColor = 0xFFFF7EB6.toInt(),
                isFavorite = true,
                isBuiltIn = true,
                addedAt = 3000L
            ),
            TrackEntity(
                id = "builtin_amber_velvet",
                uriString = "${ContentResolver.SCHEME_ANDROID_RESOURCE}://$pkg/${R.raw.track_amber_velvet}",
                title = "琥珀微醺 · Amber Velvet",
                artist = "Kyoto Rhodes Trio",
                album = "Golden Hour Tape",
                moodTag = "深夜微醺",
                durationMs = 16_740L,
                artworkPath = null,
                bundledArtworkRes = "img_cover_amber_velvet_1797947010846",
                formatBadge = "MASTER · 44.1kHz",
                sampleRateHz = 44100,
                bitrateKbps = 192,
                lrcContent = """
                    [00:00.20]落日穿透压花玻璃 · 温暖电钢缓慢流淌
                    [00:04.10]电子管模拟暖色染色 · 柔和抚平高频毛刺
                    [00:08.40]尝试切换黑胶唱机视图 · 感受唱针落盘瞬间
                    [00:12.60]深夜独处 · 让声音包裹整个房间
                """.trimIndent(),
                primaryColor = 0xFF4A250E.toInt(),
                secondaryColor = 0xFF9E5118.toInt(),
                accentColor = 0xFFFFBE6B.toInt(),
                isFavorite = false,
                isBuiltIn = true,
                addedAt = 2000L
            ),
            TrackEntity(
                id = "builtin_aurora_drift",
                uriString = "${ContentResolver.SCHEME_ANDROID_RESOURCE}://$pkg/${R.raw.track_aurora_drift}",
                title = "极光漫游 · Aurora Drift",
                artist = "Nordic Air Ensemble",
                album = "Twilight Mirage",
                moodTag = "空间氛围",
                durationMs = 19_200L,
                artworkPath = null,
                bundledArtworkRes = "img_cover_aurora_drift_1797947012923",
                formatBadge = "MASTER · 44.1kHz",
                sampleRateHz = 44100,
                bitrateKbps = 192,
                lrcContent = """
                    [00:00.20]极光垂落黑曜冰湖 · 晶莹竖琴左右穿梭
                    [00:04.80]12kHz 空气感高架均衡 · 点亮高频丝绸光泽
                    [00:09.60]开启全景沉浸模式 · 感受无边界立体声场
                    [00:14.40]动态响度与软限幅 · 丰沛澎湃且永不破音
                """.trimIndent(),
                primaryColor = 0xFF0E2B3B.toInt(),
                secondaryColor = 0xFF2F1E5C.toInt(),
                accentColor = 0xFF56F2C5.toInt(),
                isFavorite = false,
                isBuiltIn = true,
                addedAt = 1000L
            )
        )
        dao.insertTracks(tracks)

        if (dao.countPlaylists() == 0) {
            val pl1 = PlaylistEntity(
                id = "pl_late_night",
                name = "深夜微醺电台",
                description = "城市夜色与温暖模拟质感",
                createdAt = System.currentTimeMillis()
            )
            val pl2 = PlaylistEntity(
                id = "pl_hifi_master",
                name = "母带声学试音精选",
                description = "涵盖低频下潜、人声提纯与全景声场测试",
                createdAt = System.currentTimeMillis() - 1000L
            )
            dao.insertPlaylist(pl1)
            dao.insertPlaylist(pl2)
            dao.insertPlaylistRef(PlaylistTrackCrossRef(pl1.id, "builtin_amber_velvet", 1L))
            dao.insertPlaylistRef(PlaylistTrackCrossRef(pl1.id, "builtin_velvet_horizon", 2L))
            dao.insertPlaylistRef(PlaylistTrackCrossRef(pl2.id, "builtin_midnight_pulse", 1L))
            dao.insertPlaylistRef(PlaylistTrackCrossRef(pl2.id, "builtin_aurora_drift", 2L))
            dao.insertPlaylistRef(PlaylistTrackCrossRef(pl2.id, "builtin_velvet_horizon", 3L))
        }
    }

    suspend fun importAudioUris(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        val imported = mutableListOf<TrackEntity>()
        for (uri in uris) {
            takePersistablePermissionSafe(uri)
            extractTrackMetadata(uri, sidecarLrc = null)?.let { imported.add(it) }
        }
        if (imported.isNotEmpty()) {
            dao.insertTracks(imported)
        }
        imported.size
    }

    suspend fun importMusicFolder(treeUri: Uri): Int = withContext(Dispatchers.IO) {
        takePersistablePermissionSafe(treeUri)
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext 0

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

        val imported = mutableListOf<TrackEntity>()
        for (doc in audioFiles) {
            val base = doc.name.orEmpty().substringBeforeLast('.').lowercase()
            val lrcText = lrcMap[base]?.let { readTextSafe(it) }
            extractTrackMetadata(doc.uri, sidecarLrc = lrcText, fallbackName = doc.name)?.let {
                imported.add(it)
            }
        }
        if (imported.isNotEmpty()) {
            dao.insertTracks(imported)
        }
        imported.size
    }

    suspend fun toggleFavorite(trackId: String, favorite: Boolean) {
        dao.setFavorite(trackId, favorite)
    }

    suspend fun removeTrack(trackId: String) {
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
