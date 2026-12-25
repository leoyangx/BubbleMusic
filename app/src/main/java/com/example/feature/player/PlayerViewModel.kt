package com.example.feature.player

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.QipaoApplication
import com.example.core.dsp.AudioTelemetry
import com.example.core.dsp.AudioTelemetryBus
import com.example.core.dsp.DspConfig
import com.example.core.dsp.DspEngineController
import com.example.core.dsp.DspPreset
import com.example.core.dsp.OutputDeviceProfile
import com.example.core.dsp.SoundQualityMode
import com.example.core.lyrics.LiveLyricsBus
import com.example.core.player.MediaCacheHolder
import com.example.core.player.NotificationArtworkLoader
import com.example.core.player.PlaybackRuntimeRegistry
import com.example.core.player.QipaoPlaybackService
import com.example.data.local.AlbumGroup
import com.example.data.local.ArtistGroup
import com.example.data.local.ListeningStatsEntity
import com.example.data.local.NeteaseAccountSession
import com.example.data.local.OnlineAudioQuality
import com.example.data.local.PlaylistSummary
import com.example.data.local.TrackEntity
import com.example.data.remote.ApiResult
import com.example.data.remote.HotSearchItem
import com.example.data.remote.OnlineAlbumSummary
import com.example.data.remote.OnlineChartSummary
import com.example.data.remote.OnlineCollectionDetail
import com.example.data.remote.OnlinePlaylistCard
import com.example.data.remote.QrLoginSession
import com.example.data.remote.QrPollState
import com.example.data.remote.SearchResultsBundle
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppDestination { FLOW, DISCOVER, CHARTS, LIBRARY, STUDIO }

enum class StageDisplayMode { COVER, VINYL, LYRICS }

enum class ListeningMode(val label: String) {
    DEFAULT("默认模式"),
    FAMILIAR("熟悉模式"),
    FRESH("新鲜模式")
}

enum class FlowChannel(val label: String, val filterTag: String?) {
    FOR_YOU("默认模式", null),
    LATE_NIGHT("深夜微醺", "深夜微醺"),
    PULSE("律动派对", "律动派对"),
    VOCAL("纯净人声", "纯净人声"),
    LOCAL("本地无损", "本地无损"),
    FAVORITES("红心精选", "FAVORITES")
}

enum class ListeningScene(
    val label: String,
    val searchKeyword: String?,
    val dspHint: DspPreset? = null
) {
    DRIVING("驾车", "开车 兜风 公路 节奏"),
    COMMUTE("通勤必听", "通勤 流行 热歌"),
    MORNING("起床", "清晨 元气 轻快 阳光"),
    LATE_EMO("深夜 EMO", "深夜 emo 伤感 抒情"),
    DJ_MODE("DJ模式", "DJ 舞曲 节奏 律动", DspPreset.SUPER_BASS),
    SLEEP("助眠模式", "助眠 轻音乐 晚安 钢琴", DspPreset.VINYL_RETRO),
    WORKOUT("动感健身", "健身 跑步 燃曲 动感", DspPreset.SUPER_BASS),
    HOT_ROAM("热门漫游", "热门 流行 飙升"),
    CHILL("Chill 放松", "Chill Lo-Fi 放松 爵士"),
    HAPPY("快乐时光", "快乐 治愈 甜美 流行"),
    ELECTRONIC("电音", "电音 EDM Future Bass", DspPreset.ELECTRONIC),
    VOCAL("纯净人声", "清唱 民谣 治愈 人声", DspPreset.VOCAL_PURE),
    CANTONESE("粤语", "粤语 经典 老歌"),
    WESTERN("欧美", "欧美 流行 热歌"),
    GUOFENG("国风", "国风 古风 戏腔"),
    LOCAL("本地无损", null),
    FAVORITES("红心精选", null)
}

enum class LibrarySubTab { TRACKS, PLAYLISTS, ALBUMS, ARTISTS }

sealed interface CollectionDetail {
    val title: String
    val subtitle: String
    val tracks: List<TrackEntity>

    data class PlaylistDetail(val summary: PlaylistSummary) : CollectionDetail {
        override val title: String get() = summary.playlist.name
        override val subtitle: String get() = summary.playlist.description.ifBlank { "${summary.tracks.size} 首曲目" }
        override val tracks: List<TrackEntity> get() = summary.tracks
    }

    data class AlbumDetail(val group: AlbumGroup) : CollectionDetail {
        override val title: String get() = group.name
        override val subtitle: String get() = "${group.artist} · ${group.tracks.size} 首"
        override val tracks: List<TrackEntity> get() = group.tracks
    }

    data class ArtistDetail(val group: ArtistGroup) : CollectionDetail {
        override val title: String get() = group.name
        override val subtitle: String get() = "${group.tracks.size} 首作品"
        override val tracks: List<TrackEntity> get() = group.tracks
    }

    data class OnlineDetail(val online: OnlineCollectionDetail) : CollectionDetail {
        override val title: String get() = online.title
        override val subtitle: String get() = online.subtitle
        override val tracks: List<TrackEntity> get() = online.tracks
    }
}

data class PlayerUiState(
    val allTracks: List<TrackEntity> = emptyList(),
    val queueTracks: List<TrackEntity> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val stats: ListeningStatsEntity = ListeningStatsEntity(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isResolvingStream: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 1L,
    val repeatOne: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingSec: Int? = null,
    val destination: AppDestination = AppDestination.FLOW,
    val listeningMode: ListeningMode = ListeningMode.DEFAULT,
    val activeChannel: FlowChannel = FlowChannel.FOR_YOU,
    val activeSceneLabel: String? = null,
    val stageMode: StageDisplayMode = StageDisplayMode.COVER,
    val isFullLyricsOpen: Boolean = false,
    val libraryTab: LibrarySubTab = LibrarySubTab.TRACKS,
    val searchQuery: String = "",
    val activeDetail: CollectionDetail? = null,
    val isDetailLoading: Boolean = false,
    val isImporting: Boolean = false,
    val toastMessage: String? = null,
    // Online music, search, account & cache state
    val onlineQuality: OnlineAudioQuality = OnlineAudioQuality.LOSSLESS,
    val accountSession: NeteaseAccountSession = NeteaseAccountSession(),
    val discoverPlaylists: List<OnlinePlaylistCard> = emptyList(),
    val discoverNewSongs: List<TrackEntity> = emptyList(),
    val discoverCharts: List<OnlineChartSummary> = emptyList(),
    val dailyRecommendTracks: List<TrackEntity> = emptyList(),
    val userCloudPlaylists: List<OnlinePlaylistCard> = emptyList(),
    val isDiscoverLoading: Boolean = true,
    val discoverError: String? = null,
    val isSearchScreenOpen: Boolean = false,
    val hotSearches: List<HotSearchItem> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val searchResults: SearchResultsBundle = SearchResultsBundle(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val downloadingProgress: Map<String, Float> = emptyMap(),
    val audioCacheSizeBytes: Long = 0L,
    val isQrSheetOpen: Boolean = false,
    val qrSession: QrLoginSession? = null,
    val qrPollState: QrPollState = QrPollState.WaitingScan,
    val isQrLoading: Boolean = false
) {
    val currentTrack: TrackEntity? get() = queueTracks.getOrNull(currentIndex) ?: allTracks.firstOrNull()

    val albums: List<AlbumGroup>
        get() = allTracks.groupBy { it.album }.map { (album, list) ->
            AlbumGroup(name = album, artist = list.first().artist, tracks = list)
        }

    val artists: List<ArtistGroup>
        get() = allTracks.groupBy { it.artist }.map { (artist, list) ->
            ArtistGroup(name = artist, tracks = list)
        }

    val recentlyPlayed: List<TrackEntity>
        get() {
            val played = allTracks.filter { it.lastPlayedAt > 0L }.sortedByDescending { it.lastPlayedAt }
            return if (played.isNotEmpty()) played else allTracks
        }
}

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as QipaoApplication).container
    private val repository = container.musicRepository
    private val neteaseRepo = container.neteaseRepository
    private val dspPrefs = container.dspPreferences

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val dspConfig: StateFlow<DspConfig> = DspEngineController.config
    val audioTelemetry: StateFlow<AudioTelemetry> = AudioTelemetryBus.telemetry
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(3000), AudioTelemetry())

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var lastSyncedQueueIds: List<String> = emptyList()
    private var queueSyncJob: Job? = null
    private var prefetchNextJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var qrPollingJob: Job? = null
    private var searchJob: Job? = null
    private var pendingPlayAfterSync: Boolean = false
    private var hasHydratedController: Boolean = false
    private var hasAutoStartedColdLaunch: Boolean = false
    private var isFetchingDiscover: Boolean = false
    private var sceneFetchJob: Job? = null
    private var accumulatedPlayMs: Long = 0L
    private var lastRecordedTrackId: String? = null
    private var isSyncingLocal: Boolean = false
    private var lastAutoSyncMs: Long = 0L
    private var isFetchingSimilar: Boolean = false
    private var consecutiveOnlineErrors: Int = 0

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                consecutiveOnlineErrors = 0
                recordCurrentTrackPlayIfNeeded()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController ?: return
            val queue = _uiState.value.queueTracks
            val mediaId = mediaItem?.mediaId
            val resolvedIdx = if (mediaId != null) {
                queue.indexOfFirst { it.id == mediaId }.takeIf { it >= 0 }
                    ?: controller.currentMediaItemIndex
            } else {
                controller.currentMediaItemIndex
            }

            if (resolvedIdx in queue.indices) {
                val track = queue[resolvedIdx]
                PlaybackRuntimeRegistry.activeTrackId = track.id
                val dur = controller.duration.takeIf { it > 0L } ?: track.durationMs
                _uiState.update {
                    it.copy(
                        currentIndex = resolvedIdx,
                        positionMs = 0L,
                        durationMs = dur
                    )
                }
                if (controller.isPlaying) {
                    recordCurrentTrackPlayIfNeeded()
                }
                ensureTrackLyricsLoaded(track)
                prefetchNextOnlineTrackIfNeeded(resolvedIdx)
                appendSimilarOnlineTracksIfNearEnd(resolvedIdx)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val controller = mediaController ?: return
            if (playbackState == Player.STATE_READY) {
                consecutiveOnlineErrors = 0
            }
            val dur = controller.duration.takeIf { it > 0L }
                ?: _uiState.value.currentTrack?.durationMs
                ?: 1L
            _uiState.update {
                it.copy(
                    durationMs = dur,
                    isPlaying = controller.isPlaying,
                    isResolvingStream = if (playbackState == Player.STATE_READY) false else it.isResolvingStream
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val track = _uiState.value.currentTrack
            _uiState.update { it.copy(isResolvingStream = false, isPlaying = false) }
            if (track?.isOnline == true) {
                if (consecutiveOnlineErrors < 2 && _uiState.value.queueTracks.size > 1) {
                    consecutiveOnlineErrors++
                    showToast("音频流加载失败，正在切换下一首…")
                    skipNext()
                } else {
                    consecutiveOnlineErrors = 0
                    showToast("音频流暂不可用，请检查网络后重试")
                }
            } else {
                showToast("音频解码失败，请检查文件是否完整")
            }
        }
    }

    init {
        PlaybackRuntimeRegistry.onOverlayPrevious = { viewModelScope.launch { skipPrevious() } }
        PlaybackRuntimeRegistry.onOverlayNext = { viewModelScope.launch { skipNext() } }
        PlaybackRuntimeRegistry.onOverlayToggleFavorite = {
            viewModelScope.launch {
                _uiState.value.currentTrack?.let { toggleFavorite(it) }
            }
        }

        viewModelScope.launch {
            val savedDsp = dspPrefs.dspConfigFlow.first()
            DspEngineController.applyConfig(savedDsp)
            val savedStage = dspPrefs.stageModeNameFlow.first()
            val stageEnum = StageDisplayMode.entries.firstOrNull { it.name == savedStage } ?: StageDisplayMode.COVER
            _uiState.update { it.copy(stageMode = stageEnum) }

            repository.ensureSeeded()
            refreshLocalLibrary(silent = true)
            refreshAudioCacheSize()
        }

        // Observe online audio quality preference
        viewModelScope.launch {
            dspPrefs.onlineQualityFlow.collect { quality ->
                _uiState.update { it.copy(onlineQuality = quality) }
            }
        }

        // Observe NetEase account session (user cookie or guest fallback)
        viewModelScope.launch {
            dspPrefs.accountSessionFlow.collect { session ->
                val wasLoggedIn = _uiState.value.accountSession.isLoggedIn
                _uiState.update { it.copy(accountSession = session) }
                if (session.isLoggedIn && (!wasLoggedIn || _uiState.value.userCloudPlaylists.isEmpty())) {
                    loadUserCloudData(session.userId)
                }
            }
        }

        // Observe persisted search history
        viewModelScope.launch {
            repository.searchHistory.collect { items ->
                _uiState.update { it.copy(searchHistory = items.map { h -> h.keyword }) }
            }
        }

        // Observe local & downloaded Room track catalog
        viewModelScope.launch {
            repository.allTracks.collect { catalog ->
                LiveLyricsBus.publishCatalog(catalog)
                _uiState.update { state ->
                    val currentQueue = state.queueTracks
                    val hasOnlineInQueue = currentQueue.any { it.isOnline }
                    val updatedQueue = when {
                        hasOnlineInQueue -> {
                            // Never wipe an active online queue when Room updates; merge favorite/download/lrc flags!
                            val map = catalog.associateBy { it.id }
                            currentQueue.map { q ->
                                map[q.id]?.let { saved ->
                                    q.copy(
                                        isFavorite = saved.isFavorite,
                                        isDownloaded = saved.isDownloaded,
                                        localCachePath = saved.localCachePath,
                                        uriString = saved.localCachePath?.takeIf { saved.isDownloaded } ?: q.uriString,
                                        lrcContent = saved.lrcContent ?: q.lrcContent,
                                        formatBadge = if (saved.isDownloaded) saved.formatBadge else q.formatBadge
                                    )
                                } ?: q
                            }
                        }
                        catalog.isEmpty() -> emptyList()
                        currentQueue.isEmpty() -> catalog
                        else -> {
                            val map = catalog.associateBy { it.id }
                            val refreshed = currentQueue.mapNotNull { map[it.id] }
                            val existingIds = refreshed.map { it.id }.toSet()
                            if (state.activeChannel == FlowChannel.FOR_YOU) {
                                catalog.filter { it.id !in existingIds } + refreshed
                            } else {
                                refreshed.ifEmpty { catalog }
                            }
                        }
                    }

                    val curId = state.currentTrack?.id
                    val newIdx = if (curId != null) {
                        updatedQueue.indexOfFirst { it.id == curId }.takeIf { it >= 0 } ?: 0
                    } else 0
                    val refreshedDetail = refreshCollectionDetail(state.activeDetail, catalog, state.playlists)
                    PlaybackRuntimeRegistry.activeQueue = updatedQueue

                    state.copy(
                        allTracks = catalog,
                        queueTracks = updatedQueue,
                        currentIndex = newIdx.coerceIn(0, (updatedQueue.size - 1).coerceAtLeast(0)),
                        durationMs = if (state.isPlaying) state.durationMs else (updatedQueue.getOrNull(newIdx)?.durationMs ?: state.durationMs),
                        isFullLyricsOpen = if (updatedQueue.isEmpty()) false else state.isFullLyricsOpen,
                        activeDetail = refreshedDetail
                    )
                }

                // Auto-start playback once on cold launch if tracks are ready and service is empty.
                // Crucial: route online tracks through playOnlineTrackAt (fresh URL resolution) instead of raw local sync!
                val ctrl = mediaController
                val latest = _uiState.value
                if (hasHydratedController && ctrl != null && ctrl.mediaItemCount == 0 && latest.queueTracks.isNotEmpty()) {
                    val autoStart = !hasAutoStartedColdLaunch
                    if (autoStart) hasAutoStartedColdLaunch = true
                    if (latest.queueTracks.all { it.hasLocalFile }) {
                        syncLocalQueueToController(latest.queueTracks, latest.currentIndex, forcePlay = autoStart)
                    } else if (autoStart) {
                        playOnlineTrackAt(latest.queueTracks, latest.currentIndex)
                    }
                }
            }
        }

        viewModelScope.launch {
            repository.playlists.collect { list ->
                _uiState.update { state ->
                    state.copy(
                        playlists = list,
                        activeDetail = refreshCollectionDetail(state.activeDetail, state.allTracks, list)
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.listeningStats.collect { stats ->
                _uiState.update { it.copy(stats = stats) }
            }
        }

        connectToPlaybackService()
        startPositionAndStatsTicker()

        // Bootstrap NetEase guest cookie & initial discovery feed asynchronously
        viewModelScope.launch {
            neteaseRepo.ensureSessionCookie()
            val session = neteaseRepo.getAccountSession()
            if (session.isLoggedIn) {
                neteaseRepo.refreshLoggedInProfile()
            }
            loadDiscoverFeed(forceRefresh = false)
            loadHotSearches()
        }
    }

    private fun refreshCollectionDetail(
        detail: CollectionDetail?,
        catalog: List<TrackEntity>,
        playlists: List<PlaylistSummary>
    ): CollectionDetail? = when (detail) {
        null -> null
        is CollectionDetail.PlaylistDetail -> {
            if (detail.summary.playlist.id == "virtual_favorites") {
                CollectionDetail.PlaylistDetail(
                    detail.summary.copy(tracks = catalog.filter { it.isFavorite })
                )
            } else {
                playlists.firstOrNull { it.playlist.id == detail.summary.playlist.id }
                    ?.let { CollectionDetail.PlaylistDetail(it) }
            }
        }
        is CollectionDetail.AlbumDetail -> {
            val matching = catalog.filter { it.album == detail.group.name }
            if (matching.isNotEmpty()) {
                CollectionDetail.AlbumDetail(AlbumGroup(detail.group.name, matching.first().artist, matching))
            } else null
        }
        is CollectionDetail.ArtistDetail -> {
            val matching = catalog.filter { it.artist == detail.group.name }
            if (matching.isNotEmpty()) {
                CollectionDetail.ArtistDetail(ArtistGroup(detail.group.name, matching))
            } else null
        }
        is CollectionDetail.OnlineDetail -> {
            val map = catalog.associateBy { it.id }
            val merged = detail.online.tracks.map { t ->
                map[t.id]?.let { saved ->
                    t.copy(
                        isFavorite = saved.isFavorite,
                        isDownloaded = saved.isDownloaded,
                        localCachePath = saved.localCachePath,
                        uriString = saved.localCachePath?.takeIf { saved.isDownloaded } ?: t.uriString,
                        formatBadge = if (saved.isDownloaded) saved.formatBadge else t.formatBadge
                    )
                } ?: t
            }
            CollectionDetail.OnlineDetail(detail.online.copy(tracks = merged))
        }
    }

    /**
     * Connects to QipaoPlaybackService and HYDRATES from any already-running MediaController
     * without ever calling setMediaItems/prepare/play — completely eliminating the bug where
     * tapping the launcher icon restarted the currently playing track from 00:00!
     */
    private fun connectToPlaybackService() {
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, QipaoPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val controller = future.get()
                mediaController = controller
                controller.addListener(playerListener)
                hasHydratedController = true

                if (controller.mediaItemCount > 0) {
                    // Hydrate seamlessly from live service without restarting!
                    hasAutoStartedColdLaunch = true
                    val liveMediaIds = (0 until controller.mediaItemCount).map {
                        controller.getMediaItemAt(it).mediaId
                    }
                    lastSyncedQueueIds = liveMediaIds

                    val currentMediaId = controller.currentMediaItem?.mediaId
                    val runtimeQueue = PlaybackRuntimeRegistry.activeQueue
                    val hydratedQueue = when {
                        runtimeQueue.isNotEmpty() && (currentMediaId == null || runtimeQueue.any { it.id == currentMediaId }) -> runtimeQueue
                        _uiState.value.queueTracks.isNotEmpty() -> _uiState.value.queueTracks
                        else -> {
                            val byId = _uiState.value.allTracks.associateBy { it.id }
                            liveMediaIds.mapNotNull { byId[it] }
                        }
                    }

                    val hydratedIdx = if (currentMediaId != null) {
                        hydratedQueue.indexOfFirst { it.id == currentMediaId }.takeIf { it >= 0 } ?: 0
                    } else {
                        controller.currentMediaItemIndex.coerceIn(0, (hydratedQueue.size - 1).coerceAtLeast(0))
                    }

                    val curDur = controller.duration.takeIf { it > 0L }
                        ?: hydratedQueue.getOrNull(hydratedIdx)?.durationMs
                        ?: 1L

                    _uiState.update {
                        it.copy(
                            queueTracks = hydratedQueue,
                            currentIndex = hydratedIdx,
                            isPlaying = controller.isPlaying,
                            positionMs = controller.currentPosition.coerceAtLeast(0L),
                            durationMs = curDur,
                            repeatOne = controller.repeatMode == Player.REPEAT_MODE_ONE,
                            shuffleEnabled = controller.shuffleModeEnabled
                        )
                    }
                    LiveLyricsBus.publishCatalog(hydratedQueue)
                    return@addListener
                }

                // Fresh cold start with empty service: auto-start playback immediately like Soda Music
                controller.repeatMode = if (_uiState.value.repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
                val state = _uiState.value
                if (state.queueTracks.isNotEmpty()) {
                    val shouldPlay = pendingPlayAfterSync || !hasAutoStartedColdLaunch
                    if (shouldPlay) hasAutoStartedColdLaunch = true
                    if (state.queueTracks.all { it.hasLocalFile }) {
                        syncLocalQueueToController(state.queueTracks, state.currentIndex, forcePlay = shouldPlay)
                    } else if (shouldPlay) {
                        playOnlineTrackAt(state.queueTracks, state.currentIndex)
                    }
                }
            } catch (_: Throwable) {
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun syncLocalQueueToController(queue: List<TrackEntity>, targetIndex: Int, forcePlay: Boolean) {
        val controller = mediaController ?: run {
            if (forcePlay) pendingPlayAfterSync = true
            return
        }
        if (queue.isEmpty()) {
            queueSyncJob?.cancel()
            lastSyncedQueueIds = emptyList()
            PlaybackRuntimeRegistry.activeQueue = emptyList()
            controller.stop()
            controller.clearMediaItems()
            _uiState.update { it.copy(isPlaying = false, positionMs = 0L, durationMs = 1L) }
            return
        }

        val ids = queue.map { it.id }
        val safeIdx = targetIndex.coerceIn(0, queue.lastIndex)

        if (ids == lastSyncedQueueIds && controller.mediaItemCount == queue.size) {
            if (forcePlay) {
                if (controller.currentMediaItemIndex != safeIdx) {
                    controller.seekToDefaultPosition(safeIdx)
                }
                controller.play()
            }
            return
        }

        val wasPlaying = controller.isPlaying || forcePlay || pendingPlayAfterSync
        val curId = controller.currentMediaItem?.mediaId
        val curPos = if (curId == queue[safeIdx].id && !forcePlay) controller.currentPosition else 0L

        queueSyncJob?.cancel()
        prefetchNextJob?.cancel()
        queueSyncJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val mediaItems = withContext(Dispatchers.IO) {
                queue.map { track ->
                    buildMediaItem(app, track, track.localCachePath?.takeIf { track.isDownloaded } ?: track.uriString)
                }
            }

            val latestController = mediaController ?: return@launch
            lastSyncedQueueIds = ids
            PlaybackRuntimeRegistry.activeQueue = queue
            PlaybackRuntimeRegistry.activeTrackId = queue[safeIdx].id
            latestController.setMediaItems(mediaItems, safeIdx, curPos)
            latestController.prepare()
            if (wasPlaying) {
                latestController.play()
                pendingPlayAfterSync = false
            }
        }
    }

    /**
     * Plays a track from a queue containing online tracks:
     * 1. Immediately resolves stream URL (with quality fallback) or uses downloaded MediaStore file.
     * 2. Fetches synced LRC lyrics in parallel and publishes to LiveLyricsBus (for full-screen + notification overlay).
     * 3. Pre-resolves and appends the next track to MediaController so background auto-advance is seamless.
     */
    private fun playOnlineTrackAt(queue: List<TrackEntity>, targetIndex: Int) {
        if (queue.isEmpty()) return
        val safeIdx = targetIndex.coerceIn(0, queue.lastIndex)
        val track = queue[safeIdx]
        val controller = mediaController ?: run {
            pendingPlayAfterSync = true
            return
        }

        queueSyncJob?.cancel()
        prefetchNextJob?.cancel()
        PlaybackRuntimeRegistry.activeQueue = queue
        PlaybackRuntimeRegistry.activeTrackId = track.id
        LiveLyricsBus.publishCatalog(queue)

        _uiState.update {
            it.copy(
                isResolvingStream = !track.hasLocalFile,
                positionMs = 0L,
                durationMs = track.durationMs
            )
        }

        queueSyncJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val preferredQuality = _uiState.value.onlineQuality

            // Fetch lyrics concurrently so they appear right as music begins
            val lyricDeferred = async(Dispatchers.IO) {
                if (!track.lrcContent.isNullOrBlank()) track.lrcContent
                else track.onlineId?.let { neteaseRepo.fetchLyric(it) }
            }

            val playableUri: String
            var updatedTrack = track

            if (track.hasLocalFile) {
                playableUri = track.localCachePath?.takeIf { track.isDownloaded } ?: track.uriString
            } else {
                val onlineId = track.onlineId ?: return@launch
                when (val resolved = neteaseRepo.resolveSongUrl(onlineId, preferredQuality)) {
                    is ApiResult.Success -> {
                        val info = resolved.data
                        playableUri = info.url
                        val badge = when {
                            info.format.equals("FLAC", true) -> "FLAC · ${info.bitrateKbps}k"
                            info.level == "hires" -> "Hi-Res · ${info.bitrateKbps}k"
                            info.isTrial -> "试听版 · ${info.bitrateKbps}k"
                            else -> "${info.format} · ${info.bitrateKbps}k"
                        }
                        updatedTrack = track.copy(
                            formatBadge = badge,
                            bitrateKbps = info.bitrateKbps
                        )
                        if (info.isTrial) {
                            showToast("该曲目当前为试听片段 · 扫码登录网易云黑胶可解锁完整无损")
                        }
                    }
                    is ApiResult.Error -> {
                        _uiState.update { it.copy(isResolvingStream = false) }
                        if (consecutiveOnlineErrors < 2 && queue.size > 1) {
                            consecutiveOnlineErrors++
                            showToast("「${track.title}」暂不可播放，自动切换下一首…")
                            val nextIdx = (safeIdx + 1) % queue.size
                            onVerticalPageSettled(nextIdx)
                        } else {
                            consecutiveOnlineErrors = 0
                            showToast("「${track.title}」暂不可播放：${resolved.message}")
                        }
                        return@launch
                    }
                }
            }

            val fetchedLrc = lyricDeferred.await()
            if (!fetchedLrc.isNullOrBlank() && fetchedLrc != updatedTrack.lrcContent) {
                updatedTrack = updatedTrack.copy(lrcContent = fetchedLrc)
            }

            // Update queue item with live bitrate badge & lyrics
            _uiState.update { state ->
                val newQueue = state.queueTracks.map { if (it.id == updatedTrack.id) updatedTrack else it }
                PlaybackRuntimeRegistry.activeQueue = newQueue
                LiveLyricsBus.publishCatalog(newQueue)
                state.copy(queueTracks = newQueue)
            }

            val mediaItem = withContext(Dispatchers.IO) {
                buildMediaItem(app, updatedTrack, playableUri)
            }

            val latestController = mediaController ?: return@launch
            lastSyncedQueueIds = listOf(updatedTrack.id)
            latestController.setMediaItems(listOf(mediaItem), 0, 0L)
            latestController.prepare()
            latestController.play()
            pendingPlayAfterSync = false
            _uiState.update { it.copy(isResolvingStream = false) }

            // Pre-resolve the next track in queue & append to controller for gapless background transitions
            prefetchNextOnlineTrackIfNeeded(safeIdx)
            appendSimilarOnlineTracksIfNearEnd(safeIdx)
            refreshAudioCacheSize()
        }
    }

    private fun prefetchNextOnlineTrackIfNeeded(currentIdx: Int) {
        val queue = _uiState.value.queueTracks
        if (queue.size <= 1) return
        val nextIdx = (currentIdx + 1) % queue.size
        val nextTrack = queue[nextIdx]
        val controller = mediaController ?: return

        // If controller already has nextTrack queued right after current, skip
        val nextControllerIdx = controller.currentMediaItemIndex + 1
        if (nextControllerIdx < controller.mediaItemCount &&
            controller.getMediaItemAt(nextControllerIdx).mediaId == nextTrack.id
        ) {
            return
        }

        prefetchNextJob?.cancel()
        prefetchNextJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val preferredQuality = _uiState.value.onlineQuality

            val uri: String = if (nextTrack.hasLocalFile) {
                nextTrack.localCachePath?.takeIf { nextTrack.isDownloaded } ?: nextTrack.uriString
            } else {
                val oid = nextTrack.onlineId ?: return@launch
                when (val res = neteaseRepo.resolveSongUrl(oid, preferredQuality)) {
                    is ApiResult.Success -> res.data.url
                    is ApiResult.Error -> return@launch
                }
            }

            // Pre-fetch next track's lyrics silently
            if (nextTrack.lrcContent.isNullOrBlank() && nextTrack.onlineId != null) {
                val lrc = neteaseRepo.fetchLyric(nextTrack.onlineId)
                if (!lrc.isNullOrBlank()) {
                    _uiState.update { state ->
                        val updated = state.queueTracks.map {
                            if (it.id == nextTrack.id) it.copy(lrcContent = lrc) else it
                        }
                        LiveLyricsBus.publishCatalog(updated)
                        PlaybackRuntimeRegistry.activeQueue = updated
                        state.copy(queueTracks = updated)
                    }
                }
            }

            val nextItem = withContext(Dispatchers.IO) { buildMediaItem(app, nextTrack, uri) }
            val latestCtrl = mediaController ?: return@launch
            val insertPos = latestCtrl.currentMediaItemIndex + 1
            if (insertPos >= latestCtrl.mediaItemCount ||
                latestCtrl.getMediaItemAt(insertPos).mediaId != nextTrack.id
            ) {
                if (insertPos < latestCtrl.mediaItemCount) {
                    latestCtrl.removeMediaItems(insertPos, latestCtrl.mediaItemCount)
                }
                latestCtrl.addMediaItem(nextItem)
            }
        }
    }

    private fun appendSimilarOnlineTracksIfNearEnd(currentIdx: Int) {
        val queue = _uiState.value.queueTracks
        val current = queue.getOrNull(currentIdx) ?: return
        val onlineId = current.onlineId ?: return
        if (isFetchingSimilar || queue.size - 1 - currentIdx > 2 || queue.size >= 80) return

        isFetchingSimilar = true
        viewModelScope.launch {
            try {
                val similar = neteaseRepo.fetchSimilarSongs(onlineId)
                if (similar.isNotEmpty()) {
                    _uiState.update { state ->
                        val existingIds = state.queueTracks.map { it.id }.toSet()
                        val additions = similar.filter { it.id !in existingIds }
                        if (additions.isEmpty()) state
                        else {
                            val extended = state.queueTracks + additions
                            PlaybackRuntimeRegistry.activeQueue = extended
                            LiveLyricsBus.publishCatalog(extended)
                            state.copy(queueTracks = extended)
                        }
                    }
                }
            } finally {
                isFetchingSimilar = false
            }
        }
    }

    private fun ensureTrackLyricsLoaded(track: TrackEntity) {
        if (!track.lrcContent.isNullOrBlank() || track.onlineId == null) return
        viewModelScope.launch {
            val lrc = neteaseRepo.fetchLyric(track.onlineId)
            if (!lrc.isNullOrBlank()) {
                _uiState.update { state ->
                    val updated = state.queueTracks.map {
                        if (it.id == track.id) it.copy(lrcContent = lrc) else it
                    }
                    PlaybackRuntimeRegistry.activeQueue = updated
                    LiveLyricsBus.publishCatalog(updated)
                    state.copy(queueTracks = updated)
                }
            }
        }
    }

    private fun buildMediaItem(context: Application, track: TrackEntity, playableUri: String): MediaItem {
        val artBytes = NotificationArtworkLoader.loadArtworkBytes(context, track)
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setDisplayTitle(track.title)
            .setArtist(track.artist)
            .setSubtitle(track.artist)
            .setAlbumTitle(track.album)
        if (artBytes != null && artBytes.isNotEmpty()) {
            metaBuilder.setArtworkData(artBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(playableUri))
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    private fun startPositionAndStatsTicker() {
        viewModelScope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && controller.mediaItemCount > 0) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L }
                        ?: _uiState.value.currentTrack?.durationMs
                        ?: 1L
                    _uiState.update { state ->
                        if (state.positionMs != pos || state.durationMs != dur) {
                            state.copy(positionMs = pos, durationMs = dur)
                        } else state
                    }
                    if (controller.isPlaying) {
                        accumulatedPlayMs += 120L
                        if (accumulatedPlayMs >= 5000L) {
                            val sec = accumulatedPlayMs / 1000L
                            accumulatedPlayMs %= 1000L
                            repository.addListeningSeconds(sec)
                        }
                    }
                }
                delay(120L)
            }
        }
    }

    private fun recordCurrentTrackPlayIfNeeded() {
        val track = _uiState.value.currentTrack ?: return
        if (track.id == lastRecordedTrackId) return
        lastRecordedTrackId = track.id
        viewModelScope.launch {
            if (track.isOnline) {
                repository.upsertTrack(track)
            }
            repository.recordTrackPlay(track.id)
        }
    }

    // ---- Online Discovery, Charts, Search & Account ----

    fun loadDiscoverFeed(forceRefresh: Boolean = true) {
        if (isFetchingDiscover && !forceRefresh) return
        isFetchingDiscover = true
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isDiscoverLoading = true, discoverError = null) }
                val plDef = async { neteaseRepo.fetchPersonalizedPlaylists(18) }
                val newSongDef = async { neteaseRepo.fetchPersonalizedNewSongs(18) }
                val chartDef = async { neteaseRepo.fetchTopLists() }

                val plRes = plDef.await()
                val songRes = newSongDef.await()
                val chartRes = chartDef.await()

                val playlists = (plRes as? ApiResult.Success)?.data.orEmpty()
                var newSongs = (songRes as? ApiResult.Success)?.data.orEmpty()
                val charts = (chartRes as? ApiResult.Success)?.data.orEmpty()

                // Fallback: if personalized/newsong returns empty, fetch hot popular tracks so cold launch still plays immediately
                if (newSongs.isEmpty()) {
                    val fallbackRes = neteaseRepo.searchSongsForScene("热门 流行", "推荐", limit = 20)
                    if (fallbackRes is ApiResult.Success && fallbackRes.data.isNotEmpty()) {
                        newSongs = fallbackRes.data
                    }
                }

                val err = if (playlists.isEmpty() && newSongs.isEmpty() && charts.isEmpty()) {
                    (plRes as? ApiResult.Error)?.message ?: "在线音乐加载失败，请检查网络"
                } else null

                val shouldAutoStartOnline = _uiState.value.queueTracks.isEmpty() &&
                    !hasAutoStartedColdLaunch &&
                    newSongs.isNotEmpty()

                _uiState.update { state ->
                    state.copy(
                        discoverPlaylists = playlists.ifEmpty { state.discoverPlaylists },
                        discoverNewSongs = newSongs.ifEmpty { state.discoverNewSongs },
                        discoverCharts = charts.ifEmpty { state.discoverCharts },
                        isDiscoverLoading = false,
                        discoverError = err
                    )
                }

                if (shouldAutoStartOnline) {
                    hasAutoStartedColdLaunch = true
                    playTrackQueue(newSongs, startIndex = 0, jumpToFlow = false)
                }

                val session = _uiState.value.accountSession
                if (session.isLoggedIn) {
                    loadUserCloudData(session.userId)
                }
            } finally {
                isFetchingDiscover = false
            }
        }
    }

    fun loadUserCloudData(uid: Long) {
        if (uid <= 0L) return
        viewModelScope.launch {
            val plDef = async { neteaseRepo.fetchUserPlaylists(uid) }
            val dailyDef = async { neteaseRepo.fetchDailyRecommendSongs() }
            val pls = (plDef.await() as? ApiResult.Success)?.data.orEmpty()
            val daily = (dailyDef.await() as? ApiResult.Success)?.data.orEmpty()
            _uiState.update {
                it.copy(
                    userCloudPlaylists = pls.ifEmpty { it.userCloudPlaylists },
                    dailyRecommendTracks = daily.ifEmpty { it.dailyRecommendTracks }
                )
            }
        }
    }

    fun loadHotSearches() {
        viewModelScope.launch {
            when (val res = neteaseRepo.fetchHotSearch()) {
                is ApiResult.Success -> _uiState.update { it.copy(hotSearches = res.data) }
                is ApiResult.Error -> Unit
            }
        }
    }

    fun openSearchScreen() {
        _uiState.update { it.copy(isSearchScreenOpen = true) }
        if (_uiState.value.hotSearches.isEmpty()) {
            loadHotSearches()
        }
    }

    fun closeSearchScreen() {
        _uiState.update { it.copy(isSearchScreenOpen = false) }
    }

    fun submitOnlineSearch(keyword: String) {
        val clean = keyword.trim()
        _uiState.update { it.copy(searchQuery = clean) }
        if (clean.isEmpty()) {
            _uiState.update { it.copy(searchResults = SearchResultsBundle(), searchError = null, isSearching = false) }
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            repository.saveSearchKeyword(clean)
            _uiState.update { it.copy(isSearching = true, searchError = null) }
            when (val res = neteaseRepo.searchAll(clean)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(searchResults = res.data, isSearching = false, searchError = null)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isSearching = false, searchError = res.message)
                }
            }
        }
    }

    fun deleteSearchHistoryItem(keyword: String) {
        viewModelScope.launch { repository.deleteSearchKeyword(keyword) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { repository.clearSearchHistory() }
    }

    fun openOnlinePlaylist(playlistId: Long, fallbackTitle: String = "在线歌单", fallbackCover: String = "") {
        _uiState.update {
            it.copy(
                isDetailLoading = true,
                isSearchScreenOpen = false,
                activeDetail = CollectionDetail.OnlineDetail(
                    OnlineCollectionDetail(
                        id = "online_pl_$playlistId",
                        title = fallbackTitle,
                        subtitle = "正在加载歌单…",
                        coverUrl = fallbackCover,
                        badge = "在线歌单"
                    )
                )
            )
        }
        viewModelScope.launch {
            when (val res = neteaseRepo.fetchPlaylistDetail(playlistId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(activeDetail = CollectionDetail.OnlineDetail(res.data), isDetailLoading = false)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isDetailLoading = false) }
                    showToast(res.message)
                }
            }
        }
    }

    fun openOnlineAlbum(album: OnlineAlbumSummary) {
        _uiState.update {
            it.copy(
                isDetailLoading = true,
                isSearchScreenOpen = false,
                activeDetail = CollectionDetail.OnlineDetail(
                    OnlineCollectionDetail(
                        id = "online_al_${album.id}",
                        title = album.name,
                        subtitle = album.artistName,
                        coverUrl = album.coverUrl,
                        badge = "在线专辑"
                    )
                )
            )
        }
        viewModelScope.launch {
            when (val res = neteaseRepo.fetchAlbumDetail(album.id)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(activeDetail = CollectionDetail.OnlineDetail(res.data), isDetailLoading = false)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isDetailLoading = false) }
                    showToast(res.message)
                }
            }
        }
    }

    fun openDailyRecommendDetail() {
        val tracks = _uiState.value.dailyRecommendTracks
        if (tracks.isEmpty()) {
            if (!_uiState.value.accountSession.isLoggedIn) {
                openQrLoginSheet()
                showToast("扫码登录网易云后解锁每日私人推荐")
            } else {
                showToast("正在同步每日推荐…")
                loadUserCloudData(_uiState.value.accountSession.userId)
            }
            return
        }
        _uiState.update {
            it.copy(
                activeDetail = CollectionDetail.OnlineDetail(
                    OnlineCollectionDetail(
                        id = "online_daily_recommend",
                        title = "网易云每日推荐",
                        subtitle = "根据你的听歌口味每日 6:00 更新 · ${tracks.size} 首",
                        coverUrl = tracks.firstOrNull()?.coverUrl.orEmpty(),
                        badge = "每日推荐",
                        tracks = tracks
                    )
                )
            )
        }
    }

    // ---- NetEase QR Login Flow ----

    fun openQrLoginSheet() {
        _uiState.update {
            it.copy(
                isQrSheetOpen = true,
                qrSession = null,
                qrPollState = QrPollState.WaitingScan,
                isQrLoading = true
            )
        }
        refreshQrCode()
    }

    fun refreshQrCode() {
        qrPollingJob?.cancel()
        qrPollingJob = viewModelScope.launch {
            _uiState.update { it.copy(isQrLoading = true, qrPollState = QrPollState.WaitingScan) }
            when (val res = neteaseRepo.createQrLogin()) {
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(isQrLoading = false, qrPollState = QrPollState.Failed(res.message))
                    }
                    return@launch
                }
                is ApiResult.Success -> {
                    val session = res.data
                    _uiState.update {
                        it.copy(isQrLoading = false, qrSession = session, qrPollState = QrPollState.WaitingScan)
                    }
                    while (isActive && _uiState.value.isQrSheetOpen) {
                        delay(2200L)
                        when (val status = neteaseRepo.pollQrLogin(session.key)) {
                            is QrPollState.WaitingScan -> {
                                _uiState.update { it.copy(qrPollState = status) }
                            }
                            is QrPollState.WaitingConfirm -> {
                                _uiState.update { it.copy(qrPollState = status) }
                            }
                            is QrPollState.Expired -> {
                                _uiState.update { it.copy(qrPollState = status) }
                                break
                            }
                            is QrPollState.Success -> {
                                _uiState.update {
                                    it.copy(
                                        qrPollState = status,
                                        isQrSheetOpen = false
                                    )
                                }
                                val vipTip = if (status.vipType > 0) " · 已解锁黑胶无损音质" else ""
                                showToast("欢迎回来，${status.nickname}$vipTip")
                                loadUserCloudData(status.userId)
                                break
                            }
                            is QrPollState.Failed -> {
                                _uiState.update { it.copy(qrPollState = status) }
                            }
                        }
                    }
                }
            }
        }
    }

    fun closeQrLoginSheet() {
        qrPollingJob?.cancel()
        _uiState.update { it.copy(isQrSheetOpen = false) }
    }

    fun logoutNeteaseAccount() {
        viewModelScope.launch {
            neteaseRepo.logout()
            _uiState.update {
                it.copy(
                    userCloudPlaylists = emptyList(),
                    dailyRecommendTracks = emptyList()
                )
            }
            showToast("已退出网易云账号，已切换为游客模式")
        }
    }

    // ---- Online Audio Quality, Offline MediaStore Download & Cache ----

    fun selectOnlineQuality(quality: OnlineAudioQuality) {
        viewModelScope.launch {
            dspPrefs.saveOnlineQuality(quality)
            showToast("在线音质已设为「${quality.label}」")
        }
    }

    fun downloadTrack(track: TrackEntity) {
        if (!track.isOnline) {
            showToast("该曲目已在本地曲库中")
            return
        }
        if (track.isDownloaded) {
            showToast("已离线下载至 Music/汽泡音乐/")
            return
        }
        if (_uiState.value.downloadingProgress.containsKey(track.id)) {
            showToast("正在下载「${track.title}」…")
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(downloadingProgress = it.downloadingProgress + (track.id to 0.05f))
            }
            val result = neteaseRepo.downloadTrackToMediaStore(
                track = track,
                preferredQuality = _uiState.value.onlineQuality
            ) { progress ->
                _uiState.update {
                    it.copy(downloadingProgress = it.downloadingProgress + (track.id to progress))
                }
            }

            _uiState.update {
                it.copy(downloadingProgress = it.downloadingProgress - track.id)
            }

            when (result) {
                is ApiResult.Success -> {
                    val saved = result.data
                    _uiState.update { state ->
                        val updatedQueue = state.queueTracks.map { if (it.id == saved.id) saved else it }
                        PlaybackRuntimeRegistry.activeQueue = updatedQueue
                        state.copy(queueTracks = updatedQueue)
                    }
                    showToast("已下载「${saved.title}」至 Music/汽泡音乐/")
                }
                is ApiResult.Error -> showToast(result.message)
            }
        }
    }

    fun refreshAudioCacheSize() {
        viewModelScope.launch {
            val bytes = MediaCacheHolder.getCacheSizeBytes(getApplication())
            _uiState.update { it.copy(audioCacheSizeBytes = bytes) }
        }
    }

    fun clearAudioStreamCache() {
        viewModelScope.launch {
            MediaCacheHolder.clearCache(getApplication())
            refreshAudioCacheSize()
            showToast("已清理在线试听缓存，不影响已下载歌曲")
        }
    }

    // ---- Navigation & Flow Channels ----

    fun selectDestination(dest: AppDestination) {
        _uiState.update { it.copy(destination = dest, activeDetail = null, isSearchScreenOpen = false) }
        if (dest == AppDestination.STUDIO) {
            refreshAudioCacheSize()
        } else if (dest == AppDestination.CHARTS && _uiState.value.discoverCharts.isEmpty()) {
            loadDiscoverFeed(forceRefresh = false)
        }
    }

    fun selectLibraryTab(tab: LibrarySubTab) {
        _uiState.update { it.copy(libraryTab = tab) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun openDetail(detail: CollectionDetail) {
        _uiState.update { it.copy(activeDetail = detail, isDetailLoading = false) }
    }

    fun closeDetail() {
        _uiState.update { it.copy(activeDetail = null, isDetailLoading = false) }
    }

    fun selectListeningMode(mode: ListeningMode) {
        val basePool = _uiState.value.allTracks.ifEmpty { _uiState.value.discoverNewSongs }
        if (basePool.isEmpty()) {
            showToast("请先导入本地音乐或等待在线曲库加载")
            return
        }
        val ordered = when (mode) {
            ListeningMode.DEFAULT -> basePool
            ListeningMode.FAMILIAR -> basePool.sortedWith(
                compareByDescending<TrackEntity> { it.isFavorite }
                    .thenByDescending { it.playCount }
                    .thenByDescending { it.lastPlayedAt }
            )
            ListeningMode.FRESH -> basePool.sortedBy { it.playCount }.shuffled()
        }
        _uiState.update { it.copy(listeningMode = mode, activeSceneLabel = null) }
        playTrackQueue(ordered, startIndex = 0, jumpToFlow = true, channel = FlowChannel.FOR_YOU)
        showToast("已切换「${mode.label}」")
    }

    fun selectListeningScene(scene: ListeningScene) {
        when (scene) {
            ListeningScene.LOCAL -> {
                _uiState.update { it.copy(activeSceneLabel = scene.label) }
                selectFlowChannel(FlowChannel.LOCAL)
                return
            }
            ListeningScene.FAVORITES -> {
                _uiState.update { it.copy(activeSceneLabel = scene.label) }
                selectFlowChannel(FlowChannel.FAVORITES)
                return
            }
            else -> Unit
        }

        if (scene == ListeningScene.SLEEP) {
            setSleepTimerMinutes(30)
        }
        scene.dspHint?.let { selectDspPreset(it) }

        if (scene == ListeningScene.HOT_ROAM && _uiState.value.discoverNewSongs.isNotEmpty()) {
            _uiState.update { it.copy(activeSceneLabel = scene.label) }
            playTrackQueue(
                _uiState.value.discoverNewSongs.shuffled(),
                startIndex = 0,
                jumpToFlow = true,
                channel = FlowChannel.FOR_YOU
            )
            showToast("已进入「${scene.label}」")
            return
        }

        val keyword = scene.searchKeyword ?: return
        _uiState.update { it.copy(activeSceneLabel = scene.label) }
        showToast(
            if (scene == ListeningScene.SLEEP) "已开启助眠模式 · 30分钟定时，正在调配助眠歌单…"
            else "正在为你调配「${scene.label}」…"
        )
        sceneFetchJob?.cancel()
        sceneFetchJob = viewModelScope.launch {
            when (val res = neteaseRepo.searchSongsForScene(keyword, scene.label, limit = 25)) {
                is ApiResult.Success -> {
                    val tracks = res.data
                    if (tracks.isNotEmpty()) {
                        playTrackQueue(
                            tracks.shuffled(),
                            startIndex = 0,
                            jumpToFlow = true,
                            channel = FlowChannel.FOR_YOU
                        )
                    } else {
                        val fallback = _uiState.value.discoverNewSongs.ifEmpty { _uiState.value.allTracks }
                        if (fallback.isNotEmpty()) {
                            playTrackQueue(fallback.shuffled(), startIndex = 0, jumpToFlow = true)
                        } else {
                            showToast("暂未找到「${scene.label}」匹配曲目")
                        }
                    }
                }
                is ApiResult.Error -> {
                    showToast("「${scene.label}」加载失败：${res.message}")
                }
            }
        }
    }

    fun openFullLyrics() {
        if (_uiState.value.currentTrack == null) return
        _uiState.update { it.copy(isFullLyricsOpen = true) }
    }

    fun closeFullLyrics() {
        _uiState.update { it.copy(isFullLyricsOpen = false) }
    }

    fun selectFlowChannel(channel: FlowChannel) {
        val catalog = _uiState.value.allTracks
        val filtered = when (channel) {
            FlowChannel.FOR_YOU -> catalog.ifEmpty { _uiState.value.discoverNewSongs }
            FlowChannel.LOCAL -> catalog.filter { it.hasLocalFile }
            FlowChannel.FAVORITES -> catalog.filter { it.isFavorite }
            else -> catalog.filter { it.moodTag == channel.filterTag }
                .ifEmpty { _uiState.value.discoverNewSongs.shuffled() }
        }
        if (filtered.isEmpty()) {
            val msg = when (channel) {
                FlowChannel.LOCAL -> "暂未导入本地音乐，可在曲库一键导入或下载在线歌曲"
                FlowChannel.FAVORITES -> "还没有红心收藏歌曲，双击封面即可收藏"
                else -> "当前暂无匹配曲目"
            }
            showToast(msg)
            return
        }
        _uiState.update {
            it.copy(activeSceneLabel = if (channel == FlowChannel.FOR_YOU) null else channel.label)
        }
        playTrackQueue(filtered, startIndex = 0, jumpToFlow = true, channel = channel)
    }

    fun playTrackQueue(
        tracks: List<TrackEntity>,
        startIndex: Int = 0,
        jumpToFlow: Boolean = true,
        channel: FlowChannel = _uiState.value.activeChannel
    ) {
        if (tracks.isEmpty()) {
            showToast("暂无可播放曲目")
            return
        }
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        lastRecordedTrackId = null
        PlaybackRuntimeRegistry.activeQueue = tracks
        PlaybackRuntimeRegistry.activeTrackId = tracks[safeIdx].id
        LiveLyricsBus.publishCatalog(tracks)

        _uiState.update {
            it.copy(
                queueTracks = tracks,
                currentIndex = safeIdx,
                positionMs = 0L,
                durationMs = tracks[safeIdx].durationMs,
                activeChannel = channel,
                destination = if (jumpToFlow) AppDestination.FLOW else it.destination,
                activeDetail = if (jumpToFlow) null else it.activeDetail,
                isSearchScreenOpen = if (jumpToFlow) false else it.isSearchScreenOpen
            )
        }

        if (tracks.all { it.hasLocalFile }) {
            syncLocalQueueToController(tracks, safeIdx, forcePlay = true)
        } else {
            playOnlineTrackAt(tracks, safeIdx)
        }
    }

    fun playTrackById(trackId: String, jumpToFlow: Boolean = true) {
        val state = _uiState.value
        val inQueue = state.queueTracks.indexOfFirst { it.id == trackId }
        if (inQueue >= 0) {
            playTrackQueue(state.queueTracks, inQueue, jumpToFlow)
        } else {
            val inAll = state.allTracks.indexOfFirst { it.id == trackId }
            if (inAll >= 0) {
                playTrackQueue(state.allTracks, inAll, jumpToFlow, FlowChannel.FOR_YOU)
            }
        }
    }

    fun setStageMode(mode: StageDisplayMode) {
        _uiState.update { it.copy(stageMode = mode) }
        viewModelScope.launch { dspPrefs.saveStageMode(mode.name) }
    }

    fun cycleStageMode() {
        val next = when (_uiState.value.stageMode) {
            StageDisplayMode.COVER -> StageDisplayMode.VINYL
            StageDisplayMode.VINYL -> StageDisplayMode.LYRICS
            StageDisplayMode.LYRICS -> StageDisplayMode.COVER
        }
        setStageMode(next)
    }

    // ---- Playback Controls ----

    fun togglePlayPause() {
        val state = _uiState.value
        if (state.queueTracks.isEmpty()) {
            if (state.discoverNewSongs.isNotEmpty()) {
                playTrackQueue(state.discoverNewSongs, 0, jumpToFlow = true)
            } else {
                showToast("请先搜索在线歌曲或导入本地音乐")
            }
            return
        }
        val controller = mediaController ?: run {
            pendingPlayAfterSync = true
            return
        }
        if (controller.mediaItemCount == 0 && state.queueTracks.isNotEmpty()) {
            if (state.queueTracks.all { it.hasLocalFile }) {
                syncLocalQueueToController(state.queueTracks, state.currentIndex, forcePlay = true)
            } else {
                playOnlineTrackAt(state.queueTracks, state.currentIndex)
            }
            return
        }
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun skipNext() {
        val queue = _uiState.value.queueTracks
        if (queue.isEmpty()) return
        val nextIdx = (_uiState.value.currentIndex + 1) % queue.size
        onVerticalPageSettled(nextIdx)
    }

    fun skipPrevious() {
        val queue = _uiState.value.queueTracks
        if (queue.isEmpty()) return
        val prevIdx = if (_uiState.value.currentIndex - 1 < 0) queue.lastIndex else _uiState.value.currentIndex - 1
        onVerticalPageSettled(prevIdx)
    }

    fun onVerticalPageSettled(pageIndex: Int) {
        val queue = _uiState.value.queueTracks
        if (pageIndex !in queue.indices || pageIndex == _uiState.value.currentIndex) return
        lastRecordedTrackId = null
        val target = queue[pageIndex]
        PlaybackRuntimeRegistry.activeTrackId = target.id

        _uiState.update {
            it.copy(
                currentIndex = pageIndex,
                positionMs = 0L,
                durationMs = target.durationMs
            )
        }

        if (queue.all { it.hasLocalFile }) {
            val controller = mediaController
            if (controller != null && pageIndex < controller.mediaItemCount) {
                controller.seekToDefaultPosition(pageIndex)
                controller.play()
            } else {
                syncLocalQueueToController(queue, pageIndex, forcePlay = true)
            }
        } else {
            // Check if controller already pre-loaded this exact track next!
            val controller = mediaController
            val matchIdx = if (controller != null) {
                (0 until controller.mediaItemCount).firstOrNull {
                    controller.getMediaItemAt(it).mediaId == target.id
                }
            } else null

            if (controller != null && matchIdx != null) {
                controller.seekToDefaultPosition(matchIdx)
                controller.play()
                ensureTrackLyricsLoaded(target)
                prefetchNextOnlineTrackIfNeeded(pageIndex)
                appendSimilarOnlineTracksIfNearEnd(pageIndex)
            } else {
                playOnlineTrackAt(queue, pageIndex)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(1L))
        mediaController?.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    fun toggleRepeatMode() {
        val next = !_uiState.value.repeatOne
        mediaController?.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
        _uiState.update { it.copy(repeatOne = next) }
    }

    fun toggleShuffle() {
        val next = !_uiState.value.shuffleEnabled
        mediaController?.shuffleModeEnabled = next
        _uiState.update { it.copy(shuffleEnabled = next) }
        showToast(if (next) "已开启随机切歌" else "已切换顺序播放")
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 1.5f)
        mediaController?.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingSec = null) }
            return
        }
        var remaining = minutes * 60
        _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
        sleepTimerJob = viewModelScope.launch {
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            mediaController?.pause()
            _uiState.update { it.copy(sleepTimerRemainingSec = null) }
        }
    }

    // ---- Favorites & Playlists (works seamlessly for BOTH online & local tracks) ----

    fun toggleFavorite(track: TrackEntity) {
        val nextFav = !track.isFavorite
        LiveLyricsBus.publishTrack(track.copy(isFavorite = nextFav))
        viewModelScope.launch {
            if (track.isOnline) {
                repository.upsertTrack(track.copy(isFavorite = nextFav))
            } else {
                repository.toggleFavorite(track.id, nextFav)
            }
        }
    }

    fun markFavoriteTrue(track: TrackEntity) {
        if (track.isFavorite) return
        LiveLyricsBus.publishTrack(track.copy(isFavorite = true))
        viewModelScope.launch {
            if (track.isOnline) {
                repository.upsertTrack(track.copy(isFavorite = true))
            } else {
                repository.toggleFavorite(track.id, true)
            }
        }
    }

    fun removeTrack(trackId: String) {
        viewModelScope.launch { repository.removeTrack(trackId) }
    }

    fun createPlaylist(name: String, description: String = "", initialTrack: TrackEntity? = null) {
        viewModelScope.launch {
            val pl = repository.createPlaylist(name, description)
            if (initialTrack != null) {
                if (initialTrack.isOnline) repository.upsertTrack(initialTrack)
                repository.addTrackToPlaylist(pl.id, initialTrack.id)
            }
            showToast("已创建歌单「${pl.name}」")
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            _uiState.update { it.copy(activeDetail = null) }
            showToast("已删除歌单")
        }
    }

    fun addTrackToPlaylist(playlistId: String, playlistName: String, track: TrackEntity) {
        viewModelScope.launch {
            if (track.isOnline) repository.upsertTrack(track)
            repository.addTrackToPlaylist(playlistId, track.id)
            showToast("已收藏至「$playlistName」")
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch { repository.removeTrackFromPlaylist(playlistId, trackId) }
    }

    // ---- Studio DSP Mastering Controls ----

    fun selectQualityMode(mode: SoundQualityMode) {
        val updated = DspEngineController.config.value.withQualityMode(mode)
        DspEngineController.applyConfig(updated)
        viewModelScope.launch { dspPrefs.saveConfig(updated) }
    }

    fun selectDspPreset(preset: DspPreset) {
        val updated = DspEngineController.config.value.withPreset(preset)
        DspEngineController.applyConfig(updated)
        viewModelScope.launch { dspPrefs.saveConfig(updated) }
    }

    fun selectOutputDevice(device: OutputDeviceProfile) {
        val updated = DspEngineController.config.value.copy(outputDevice = device)
        DspEngineController.applyConfig(updated)
        viewModelScope.launch { dspPrefs.saveConfig(updated) }
    }

    fun setDspEnabled(enabled: Boolean) {
        val cur = DspEngineController.config.value
        val updated = if (enabled && cur.preset == DspPreset.ORIGINAL) {
            cur.withPreset(DspPreset.SMART_MASTER)
        } else {
            cur.copy(enabled = enabled)
        }
        DspEngineController.applyConfig(updated)
        viewModelScope.launch { dspPrefs.saveConfig(updated) }
    }

    fun setTemporaryBypass(bypass: Boolean) {
        DspEngineController.applyConfig(DspEngineController.config.value.copy(temporaryBypass = bypass))
    }

    fun updateDspSliders(
        bassBoost: Float? = null,
        vocalClarity: Float? = null,
        spatialWidth: Float? = null,
        airDetail: Float? = null,
        loudnessLevel: Float? = null
    ) {
        val cur = DspEngineController.config.value
        val updated = cur.copy(
            enabled = true,
            preset = if (cur.preset == DspPreset.ORIGINAL) DspPreset.SMART_MASTER else cur.preset,
            bassBoost = bassBoost ?: cur.bassBoost,
            vocalClarity = vocalClarity ?: cur.vocalClarity,
            spatialWidth = spatialWidth ?: cur.spatialWidth,
            airDetail = airDetail ?: cur.airDetail,
            loudnessLevel = loudnessLevel ?: cur.loudnessLevel
        )
        DspEngineController.applyConfig(updated)
        viewModelScope.launch { dspPrefs.saveConfig(updated) }
    }

    // ---- Zero-Permission SAF Local Import & Auto-Refresh ----

    fun importAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val count = repository.importAudioUris(uris)
            _uiState.update { it.copy(isImporting = false) }
            showToast(if (count > 0) "已导入 $count 首本地曲目" else "所选曲目已在曲库中或无法解析")
        }
    }

    fun importMusicFolder(treeUri: Uri?) {
        if (treeUri == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val count = repository.importMusicFolder(treeUri)
            val sync = repository.refreshLocalLibrary()
            lastAutoSyncMs = System.currentTimeMillis()
            _uiState.update { it.copy(isImporting = false) }
            val addedTotal = count + sync.addedCount
            val msg = when {
                addedTotal > 0 && sync.removedCount > 0 -> "已新增 $addedTotal 首，并清理 ${sync.removedCount} 首失效文件"
                addedTotal > 0 -> "已关联目录并导入 $addedTotal 首曲目，后续将自动刷新"
                sync.removedCount > 0 -> "已关联目录，并清理 ${sync.removedCount} 首失效文件"
                else -> "目录已关联，当前无新增音频文件"
            }
            showToast(msg)
        }
    }

    fun refreshLocalLibraryIfStale() {
        val now = System.currentTimeMillis()
        if (now - lastAutoSyncMs < 8_000L) return
        refreshLocalLibrary(silent = true)
    }

    fun refreshLocalLibrary(
        silent: Boolean = false,
        onNeedFolderPicker: (() -> Unit)? = null
    ) {
        if (isSyncingLocal) return
        isSyncingLocal = true
        viewModelScope.launch {
            if (!silent) _uiState.update { it.copy(isImporting = true) }
            try {
                val result = repository.refreshLocalLibrary()
                lastAutoSyncMs = System.currentTimeMillis()
                if (!silent) {
                    if (!result.hasAuthorizedFolders && result.removedCount == 0 && result.addedCount == 0) {
                        showToast("请先选择音乐文件夹，后续即可一键自动刷新")
                        onNeedFolderPicker?.invoke()
                    } else {
                        val parts = buildList {
                            if (result.addedCount > 0) add("新增 ${result.addedCount} 首")
                            if (result.removedCount > 0) add("清理 ${result.removedCount} 首失效文件")
                            if (result.updatedLrcCount > 0) add("补全 ${result.updatedLrcCount} 份歌词")
                        }
                        showToast(if (parts.isEmpty()) "本地曲库已是最新" else "刷新完成 · ${parts.joinToString("，")}")
                    }
                } else if (result.addedCount > 0 || result.removedCount > 0) {
                    val parts = buildList {
                        if (result.addedCount > 0) add("同步 ${result.addedCount} 首新歌")
                        if (result.removedCount > 0) add("清理 ${result.removedCount} 首已删除文件")
                    }
                    showToast("曲库已自动更新 · ${parts.joinToString("，")}")
                }
            } finally {
                isSyncingLocal = false
                if (!silent) _uiState.update { it.copy(isImporting = false) }
            }
        }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    override fun onCleared() {
        PlaybackRuntimeRegistry.onOverlayPrevious = null
        PlaybackRuntimeRegistry.onOverlayNext = null
        PlaybackRuntimeRegistry.onOverlayToggleFavorite = null
        sceneFetchJob?.cancel()
        queueSyncJob?.cancel()
        prefetchNextJob?.cancel()
        sleepTimerJob?.cancel()
        qrPollingJob?.cancel()
        searchJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
