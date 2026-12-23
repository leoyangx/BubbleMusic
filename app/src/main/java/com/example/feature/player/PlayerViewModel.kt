package com.example.feature.player

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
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
import com.example.core.player.QipaoPlaybackService
import com.example.data.local.AlbumGroup
import com.example.data.local.ArtistGroup
import com.example.data.local.ListeningStatsEntity
import com.example.data.local.PlaylistSummary
import com.example.data.local.TrackEntity
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Job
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

enum class AppDestination { FLOW, DISCOVER, LIBRARY, STUDIO }

enum class StageDisplayMode { COVER, VINYL, LYRICS }

enum class FlowChannel(val label: String, val filterTag: String?) {
    FOR_YOU("全部推荐", null),
    LATE_NIGHT("深夜微醺", "深夜微醺"),
    PULSE("律动派对", "律动派对"),
    VOCAL("纯净人声", "纯净人声"),
    LOCAL("本地无损", "本地无损")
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
}

data class PlayerUiState(
    val allTracks: List<TrackEntity> = emptyList(),
    val queueTracks: List<TrackEntity> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val stats: ListeningStatsEntity = ListeningStatsEntity(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 1L,
    val repeatOne: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingSec: Int? = null,
    val destination: AppDestination = AppDestination.FLOW,
    val activeChannel: FlowChannel = FlowChannel.FOR_YOU,
    val stageMode: StageDisplayMode = StageDisplayMode.COVER,
    val libraryTab: LibrarySubTab = LibrarySubTab.TRACKS,
    val searchQuery: String = "",
    val activeDetail: CollectionDetail? = null,
    val isImporting: Boolean = false,
    val toastMessage: String? = null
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
    private val dspPrefs = container.dspPreferences

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val dspConfig: StateFlow<DspConfig> = DspEngineController.config
    val audioTelemetry: StateFlow<AudioTelemetry> = AudioTelemetryBus.telemetry
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(3000), AudioTelemetry())

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var lastSyncedQueueIds: List<String> = emptyList()
    private var sleepTimerJob: Job? = null
    private var pendingPlayAfterSync: Boolean = false
    private var accumulatedPlayMs: Long = 0L
    private var lastRecordedTrackId: String? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                recordCurrentTrackPlayIfNeeded()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController ?: return
            val idx = controller.currentMediaItemIndex
            val queue = _uiState.value.queueTracks
            if (idx in queue.indices) {
                val dur = controller.duration.takeIf { it > 0L } ?: queue[idx].durationMs
                _uiState.update {
                    it.copy(
                        currentIndex = idx,
                        positionMs = 0L,
                        durationMs = dur
                    )
                }
                if (controller.isPlaying) {
                    recordCurrentTrackPlayIfNeeded()
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val controller = mediaController ?: return
            val dur = controller.duration.takeIf { it > 0L }
                ?: _uiState.value.currentTrack?.durationMs
                ?: 1L
            _uiState.update {
                it.copy(durationMs = dur, isPlaying = controller.isPlaying)
            }
        }
    }

    init {
        viewModelScope.launch {
            val savedDsp = dspPrefs.dspConfigFlow.first()
            DspEngineController.applyConfig(savedDsp)
            val savedStage = dspPrefs.stageModeNameFlow.first()
            val stageEnum = StageDisplayMode.entries.firstOrNull { it.name == savedStage } ?: StageDisplayMode.COVER
            _uiState.update { it.copy(stageMode = stageEnum) }
            repository.ensureSeeded()
        }

        viewModelScope.launch {
            repository.allTracks.collect { catalog ->
                _uiState.update { state ->
                    val updatedQueue = if (state.queueTracks.isEmpty()) {
                        catalog
                    } else {
                        val map = catalog.associateBy { it.id }
                        val refreshed = state.queueTracks.mapNotNull { map[it.id] }
                        val existingIds = refreshed.map { it.id }.toSet()
                        // Append newly imported tracks seamlessly if viewing default For You channel
                        if (state.activeChannel == FlowChannel.FOR_YOU) {
                            val additions = catalog.filter { it.id !in existingIds }
                            additions + refreshed
                        } else {
                            refreshed.ifEmpty { catalog }
                        }
                    }
                    val curId = state.currentTrack?.id
                    val newIdx = if (curId != null) {
                        updatedQueue.indexOfFirst { it.id == curId }.takeIf { it >= 0 } ?: 0
                    } else {
                        0
                    }
                    val refreshedDetail = refreshCollectionDetail(state.activeDetail, catalog, state.playlists)
                    state.copy(
                        allTracks = catalog,
                        queueTracks = updatedQueue,
                        currentIndex = newIdx.coerceIn(0, (updatedQueue.size - 1).coerceAtLeast(0)),
                        durationMs = updatedQueue.getOrNull(newIdx)?.durationMs ?: state.durationMs,
                        activeDetail = refreshedDetail
                    )
                }
                val latest = _uiState.value
                syncQueueToController(latest.queueTracks, latest.currentIndex, forcePlay = false)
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
    }

    private fun refreshCollectionDetail(
        detail: CollectionDetail?,
        catalog: List<TrackEntity>,
        playlists: List<PlaylistSummary>
    ): CollectionDetail? = when (detail) {
        null -> null
        is CollectionDetail.PlaylistDetail -> {
            playlists.firstOrNull { it.playlist.id == detail.summary.playlist.id }
                ?.let { CollectionDetail.PlaylistDetail(it) }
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
    }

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
                controller.repeatMode = if (_uiState.value.repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
                val state = _uiState.value
                if (state.queueTracks.isNotEmpty()) {
                    syncQueueToController(state.queueTracks, state.currentIndex, forcePlay = pendingPlayAfterSync)
                }
            } catch (_: Throwable) {
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun syncQueueToController(queue: List<TrackEntity>, targetIndex: Int, forcePlay: Boolean) {
        val controller = mediaController ?: run {
            if (forcePlay) pendingPlayAfterSync = true
            return
        }
        if (queue.isEmpty()) return
        val ids = queue.map { it.id }
        val safeIdx = targetIndex.coerceIn(0, queue.lastIndex)

        if (ids == lastSyncedQueueIds) {
            if (forcePlay) {
                if (controller.currentMediaItemIndex != safeIdx) {
                    controller.seekToDefaultPosition(safeIdx)
                }
                controller.play()
            }
            return
        }

        val wasPlaying = controller.isPlaying || forcePlay || pendingPlayAfterSync
        val curId = lastSyncedQueueIds.getOrNull(controller.currentMediaItemIndex)
        val curPos = if (curId == queue[safeIdx].id && !forcePlay) controller.currentPosition else 0L

        val mediaItems = queue.map { track ->
            MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(Uri.parse(track.uriString))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .build()
                )
                .build()
        }

        lastSyncedQueueIds = ids
        controller.setMediaItems(mediaItems, safeIdx, curPos)
        controller.prepare()
        if (wasPlaying) {
            controller.play()
            pendingPlayAfterSync = false
        }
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
        viewModelScope.launch { repository.recordTrackPlay(track.id) }
    }

    // ---- Navigation & Flow Channels ----

    fun selectDestination(dest: AppDestination) {
        _uiState.update { it.copy(destination = dest, activeDetail = null) }
    }

    fun selectLibraryTab(tab: LibrarySubTab) {
        _uiState.update { it.copy(libraryTab = tab) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun openDetail(detail: CollectionDetail) {
        _uiState.update { it.copy(activeDetail = detail) }
    }

    fun closeDetail() {
        _uiState.update { it.copy(activeDetail = null) }
    }

    fun selectFlowChannel(channel: FlowChannel) {
        val catalog = _uiState.value.allTracks
        val filtered = when (channel) {
            FlowChannel.FOR_YOU -> catalog
            FlowChannel.LOCAL -> catalog.filter { !it.isBuiltIn }
            else -> catalog.filter { it.moodTag == channel.filterTag }
        }
        if (filtered.isEmpty()) {
            showToast(if (channel == FlowChannel.LOCAL) "暂未导入本机文件，可在曲库一键导入" else "该频道暂无匹配曲目")
            return
        }
        playTrackQueue(filtered, startIndex = 0, jumpToFlow = true, channel = channel)
    }

    fun playTrackQueue(
        tracks: List<TrackEntity>,
        startIndex: Int = 0,
        jumpToFlow: Boolean = true,
        channel: FlowChannel = _uiState.value.activeChannel
    ) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        lastRecordedTrackId = null
        _uiState.update {
            it.copy(
                queueTracks = tracks,
                currentIndex = safeIdx,
                positionMs = 0L,
                durationMs = tracks[safeIdx].durationMs,
                activeChannel = channel,
                destination = if (jumpToFlow) AppDestination.FLOW else it.destination,
                activeDetail = if (jumpToFlow) null else it.activeDetail
            )
        }
        syncQueueToController(tracks, safeIdx, forcePlay = true)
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
        val controller = mediaController ?: run {
            pendingPlayAfterSync = true
            return
        }
        if (controller.mediaItemCount == 0 && _uiState.value.queueTracks.isNotEmpty()) {
            syncQueueToController(_uiState.value.queueTracks, _uiState.value.currentIndex, forcePlay = true)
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

    fun onVerticalPageSettled(pageIndex: Int) {
        val queue = _uiState.value.queueTracks
        if (pageIndex !in queue.indices || pageIndex == _uiState.value.currentIndex) return
        lastRecordedTrackId = null
        _uiState.update {
            it.copy(
                currentIndex = pageIndex,
                positionMs = 0L,
                durationMs = queue[pageIndex].durationMs
            )
        }
        val controller = mediaController
        if (controller != null && pageIndex < controller.mediaItemCount) {
            controller.seekToDefaultPosition(pageIndex)
            controller.play()
        } else {
            pendingPlayAfterSync = true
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

    // ---- Favorites & Playlists ----

    fun toggleFavorite(track: TrackEntity) {
        viewModelScope.launch { repository.toggleFavorite(track.id, !track.isFavorite) }
    }

    fun markFavoriteTrue(track: TrackEntity) {
        if (track.isFavorite) return
        viewModelScope.launch { repository.toggleFavorite(track.id, true) }
    }

    fun removeTrack(trackId: String) {
        viewModelScope.launch { repository.removeTrack(trackId) }
    }

    fun createPlaylist(name: String, description: String = "", initialTrackId: String? = null) {
        viewModelScope.launch {
            val pl = repository.createPlaylist(name, description)
            if (initialTrackId != null) {
                repository.addTrackToPlaylist(pl.id, initialTrackId)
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

    fun addTrackToPlaylist(playlistId: String, playlistName: String, trackId: String) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, trackId)
            showToast("已收藏至「$playlistName」")
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch { repository.removeTrackFromPlaylist(playlistId, trackId) }
    }

    // ---- Studio DSP Mastering Controls ----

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
            cur.withPreset(DspPreset.SODA_MASTER)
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
            preset = if (cur.preset == DspPreset.ORIGINAL) DspPreset.SODA_MASTER else cur.preset,
            bassBoost = bassBoost ?: cur.bassBoost,
            vocalClarity = vocalClarity ?: cur.vocalClarity,
            spatialWidth = spatialWidth ?: cur.spatialWidth,
            airDetail = airDetail ?: cur.airDetail,
            loudnessLevel = loudnessLevel ?: cur.loudnessLevel
        )
        DspEngineController.applyConfig(updated)
        viewModelScope.launch { dspPrefs.saveConfig(updated) }
    }

    // ---- Zero-Permission SAF Local Import ----

    fun importAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val count = repository.importAudioUris(uris)
            _uiState.update { it.copy(isImporting = false) }
            showToast(if (count > 0) "已导入 $count 首本地曲目" else "未解析到可用音频")
        }
    }

    fun importMusicFolder(treeUri: Uri?) {
        if (treeUri == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val count = repository.importMusicFolder(treeUri)
            _uiState.update { it.copy(isImporting = false) }
            showToast(if (count > 0) "已从文件夹导入 $count 首曲目" else "该目录未发现音频文件")
        }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    override fun onCleared() {
        sleepTimerJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
