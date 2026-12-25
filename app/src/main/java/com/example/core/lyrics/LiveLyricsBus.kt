package com.example.core.lyrics

import com.example.data.local.LrcParser
import com.example.data.local.LyricLine
import com.example.data.local.TrackEntity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

data class TrackLyricSnapshot(
    val trackId: String,
    val title: String,
    val artist: String,
    val isFavorite: Boolean,
    val lines: List<LyricLine>
)

data class FloatingLyricsState(
    val enabled: Boolean = false,
    val locked: Boolean = false,
    val yOffsetPx: Int = -1
)

sealed interface FloatingLyricsOverlayEvent {
    data object ClosedFromOverlay : FloatingLyricsOverlayEvent
    data class LockChanged(val locked: Boolean) : FloatingLyricsOverlayEvent
    data class PositionChanged(val yOffsetPx: Int) : FloatingLyricsOverlayEvent
    data object PlayPauseRequested : FloatingLyricsOverlayEvent
    data object PreviousRequested : FloatingLyricsOverlayEvent
    data object NextRequested : FloatingLyricsOverlayEvent
    data object ToggleFavoriteRequested : FloatingLyricsOverlayEvent
}

/**
 * Process-wide reactive bridge between Application lifecycle, PlayerViewModel, and QipaoPlaybackService
 * so the desktop floating lyrics overlay:
 *  - Never appears inside the app (strictly hidden whenever appInForeground == true)
 *  - Automatically appears over the Home screen / other apps once enabled
 *  - Syncs single-line lyrics, play/pause, previous/next, and favorite state in real time
 */
object LiveLyricsBus {

    private val trackCache = ConcurrentHashMap<String, TrackLyricSnapshot>()

    private val _settings = MutableStateFlow(FloatingLyricsState())
    val settings: StateFlow<FloatingLyricsState> = _settings.asStateFlow()

    private val _appInForeground = MutableStateFlow(true)
    val appInForeground: StateFlow<Boolean> = _appInForeground.asStateFlow()

    private val _overlayEvents = MutableSharedFlow<FloatingLyricsOverlayEvent>(extraBufferCapacity = 32)
    val overlayEvents: SharedFlow<FloatingLyricsOverlayEvent> = _overlayEvents.asSharedFlow()

    @Volatile
    var onOverlayClosedByUser: (() -> Unit)? = null

    @Volatile
    var onOverlayLockToggledByUser: ((Boolean) -> Unit)? = null

    @Volatile
    var onOverlayPositionChangedByUser: ((Int) -> Unit)? = null

    fun setAppInForeground(inForeground: Boolean) {
        if (_appInForeground.value != inForeground) {
            _appInForeground.value = inForeground
        }
    }

    fun publishCatalog(tracks: List<TrackEntity>) {
        for (track in tracks) {
            publishTrack(track)
        }
    }

    fun publishTrack(track: TrackEntity) {
        val existing = trackCache[track.id]
        val parsed = LrcParser.parse(track.lrcContent)
        if (
            existing == null ||
            existing.title != track.title ||
            existing.isFavorite != track.isFavorite ||
            existing.lines.size != parsed.size
        ) {
            trackCache[track.id] = TrackLyricSnapshot(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                isFavorite = track.isFavorite,
                lines = parsed
            )
        }
    }

    fun snapshotFor(trackId: String?): TrackLyricSnapshot? {
        if (trackId.isNullOrBlank()) return null
        return trackCache[trackId]
    }

    fun updateSettings(state: FloatingLyricsState) {
        _settings.value = state
    }

    fun updateSettings(enabled: Boolean, locked: Boolean, yOffsetPx: Int) {
        _settings.value = FloatingLyricsState(
            enabled = enabled,
            locked = locked,
            yOffsetPx = yOffsetPx
        )
    }

    fun notifyClosedFromOverlay() {
        _settings.value = _settings.value.copy(enabled = false, locked = false)
        _overlayEvents.tryEmit(FloatingLyricsOverlayEvent.ClosedFromOverlay)
        onOverlayClosedByUser?.invoke()
    }

    fun notifyLockFromOverlay(locked: Boolean) {
        _settings.value = _settings.value.copy(locked = locked)
        _overlayEvents.tryEmit(FloatingLyricsOverlayEvent.LockChanged(locked))
        onOverlayLockToggledByUser?.invoke(locked)
    }

    fun notifyPositionFromOverlay(yOffsetPx: Int) {
        _settings.value = _settings.value.copy(yOffsetPx = yOffsetPx)
        _overlayEvents.tryEmit(FloatingLyricsOverlayEvent.PositionChanged(yOffsetPx))
        onOverlayPositionChangedByUser?.invoke(yOffsetPx)
    }

    fun notifyPlayPauseFromOverlay() {
        _overlayEvents.tryEmit(FloatingLyricsOverlayEvent.PlayPauseRequested)
    }

    fun notifyPreviousFromOverlay() {
        _overlayEvents.tryEmit(FloatingLyricsOverlayEvent.PreviousRequested)
    }

    fun notifyNextFromOverlay() {
        _overlayEvents.tryEmit(FloatingLyricsOverlayEvent.NextRequested)
    }

    fun notifyToggleFavoriteFromOverlay() {
        _overlayEvents.tryEmit(FloatingLyricsOverlayEvent.ToggleFavoriteRequested)
    }
}
