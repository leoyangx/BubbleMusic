package com.example.data.remote

import com.example.data.local.TrackEntity

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String, val code: Int = -1) : ApiResult<Nothing>()
}

data class OnlinePlaylistCard(
    val id: Long,
    val name: String,
    val coverUrl: String,
    val playCount: Long = 0L,
    val trackCount: Int = 0,
    val creatorName: String = "",
    val description: String = "",
    val tags: List<String> = emptyList()
)

data class OnlineAlbumSummary(
    val id: Long,
    val name: String,
    val artistName: String,
    val coverUrl: String,
    val publishTime: Long = 0L,
    val trackCount: Int = 0,
    val description: String = ""
)

data class OnlineChartSummary(
    val id: Long,
    val name: String,
    val coverUrl: String,
    val updateFrequency: String = "",
    val description: String = "",
    val topTracksPreview: List<String> = emptyList()
)

data class HotSearchItem(
    val searchWord: String,
    val score: Long = 0L,
    val content: String = "",
    val iconType: Int = 0
)

data class SearchResultsBundle(
    val songs: List<TrackEntity> = emptyList(),
    val playlists: List<OnlinePlaylistCard> = emptyList(),
    val albums: List<OnlineAlbumSummary> = emptyList()
)

data class OnlineCollectionDetail(
    val id: String,
    val title: String,
    val subtitle: String,
    val coverUrl: String,
    val description: String = "",
    val badge: String = "在线歌单",
    val tracks: List<TrackEntity> = emptyList()
)

data class QrLoginSession(
    val key: String,
    val qrImageBase64: String,
    val qrUrl: String
)

sealed class QrPollState {
    data object WaitingScan : QrPollState()
    data class WaitingConfirm(val nickname: String = "", val avatarUrl: String = "") : QrPollState()
    data object Expired : QrPollState()
    data class Success(
        val cookie: String,
        val userId: Long,
        val nickname: String,
        val avatarUrl: String,
        val vipType: Int
    ) : QrPollState()

    data class Failed(val message: String) : QrPollState()
}

data class ResolvedStreamInfo(
    val songId: Long,
    val url: String,
    val level: String,
    val bitrateKbps: Int,
    val format: String,
    val sizeBytes: Long,
    val isTrial: Boolean,
    val fetchedAtMs: Long = System.currentTimeMillis()
) {
    fun isExpired(ttlMs: Long = 12 * 60 * 1000L): Boolean =
        System.currentTimeMillis() - fetchedAtMs > ttlMs
}
