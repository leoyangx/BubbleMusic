package com.example.core.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.QipaoApplication
import com.example.R
import com.example.core.dsp.AudioTelemetryBus
import com.example.core.dsp.DspEngineController
import com.example.core.lyrics.FloatingLyricsOverlayEvent
import com.example.core.lyrics.FloatingLyricsOverlayManager
import com.example.core.lyrics.FloatingLyricsState
import com.example.core.lyrics.LiveLyricsBus
import com.example.data.local.LrcParser
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class QipaoPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var floatingOverlay: FloatingLyricsOverlayManager? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lyricTickerRunning = false

    private val lyricTickerRunnable = object : Runnable {
        override fun run() {
            val state = LiveLyricsBus.settings.value
            val inForeground = LiveLyricsBus.appInForeground.value
            val currentPlayer = player
            if (!state.enabled || inForeground || currentPlayer == null) {
                lyricTickerRunning = false
                return
            }
            pushCurrentLyricToOverlay(currentPlayer)
            mainHandler.postDelayed(this, 180L)
        }
    }

    override fun onCreate() {
        super.onCreate()

        // Custom branded MediaStyle notification provider with clean monochrome small icon
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification_music)
            }
        setMediaNotificationProvider(notificationProvider)

        // Universal 16-bit TPDF-dithered AudioTrack output while internal DSP runs at 64-bit Double
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(DspEngineController.pcmProcessor))
                    .build()
            }
        }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)

        // Generous 16MB audio buffer for both online Hi-Res/FLAC streams and large local SAF FLAC files
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                20_000,
                60_000,
                1_200,
                2_500
            )
            .setTargetBufferBytes(16 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)

        // Stream-while-caching (512 MB SimpleCache) for HTTP/HTTPS; direct pass-through for local files
        val routingDataSourceFactory = MediaCacheHolder.buildRoutingDataSourceFactory(this)
        val mediaSourceFactory = DefaultMediaSourceFactory(routingDataSourceFactory, extractorsFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        exoPlayer.repeatMode = Player.REPEAT_MODE_ALL

        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                    DspEngineController.attachAudioSession(audioSessionId)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) {
                    AudioTelemetryBus.reset()
                }
                pushCurrentLyricToOverlay(exoPlayer)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                pushCurrentLyricToOverlay(exoPlayer)
            }
        })

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val sessionCallback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(TOGGLE_LYRICS_COMMAND)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                if (customCommand.customAction == ACTION_TOGGLE_FLOATING_LYRICS) {
                    handleNotificationLyricToggle()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        player = exoPlayer
        val session = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivityIntent)
            .setCallback(sessionCallback)
            .build()
        mediaSession = session

        val overlay = FloatingLyricsOverlayManager(this)
        floatingOverlay = overlay

        // Restore persisted floating lyrics preferences in case service started directly
        serviceScope.launch {
            runCatching {
                val prefs = (application as? QipaoApplication)?.container?.dspPreferences
                    ?.floatingLyricsPrefsFlow?.first()
                if (prefs != null) {
                    val canOverlay = overlay.canDrawOverlays()
                    LiveLyricsBus.updateSettings(
                        FloatingLyricsState(
                            enabled = prefs.enabled && canOverlay,
                            locked = prefs.locked,
                            yOffsetPx = prefs.yOffsetPx
                        )
                    )
                }
            }
        }

        // Sync custom notification 「词」 button and floating overlay visibility:
        // Strictly NEVER show overlay while app is in the foreground; show immediately when backgrounded!
        serviceScope.launch {
            combine(LiveLyricsBus.settings, LiveLyricsBus.appInForeground) { state, inForeground ->
                state to inForeground
            }.collect { (state, inForeground) ->
                val isFeatureOn = state.enabled && overlay.canDrawOverlays()
                session.setCustomLayout(listOf(buildNotificationLyricButton(isFeatureOn)))
                overlay.applyVisibility(state, appInForeground = inForeground)

                if (isFeatureOn && !inForeground) {
                    pushCurrentLyricToOverlay(exoPlayer)
                    startLyricTickerIfNeeded()
                } else {
                    stopLyricTicker()
                }
            }
        }

        // Handle overlay button actions & keep overlay state persisted even when UI is backgrounded
        serviceScope.launch {
            LiveLyricsBus.overlayEvents.collect { event ->
                val container = (application as? QipaoApplication)?.container
                val prefs = container?.dspPreferences
                when (event) {
                    is FloatingLyricsOverlayEvent.ClosedFromOverlay -> {
                        val cur = LiveLyricsBus.settings.value
                        LiveLyricsBus.updateSettings(cur.copy(enabled = false, locked = false))
                        prefs?.saveFloatingLyricsEnabled(false)
                    }
                    is FloatingLyricsOverlayEvent.LockChanged -> {
                        val cur = LiveLyricsBus.settings.value
                        LiveLyricsBus.updateSettings(cur.copy(locked = event.locked))
                        prefs?.saveFloatingLyricsLocked(event.locked)
                    }
                    is FloatingLyricsOverlayEvent.PositionChanged -> {
                        val cur = LiveLyricsBus.settings.value
                        LiveLyricsBus.updateSettings(cur.copy(yOffsetPx = event.yOffsetPx))
                        prefs?.saveFloatingLyricsY(event.yOffsetPx)
                    }
                    is FloatingLyricsOverlayEvent.PlayPauseRequested -> {
                        if (exoPlayer.isPlaying) {
                            exoPlayer.pause()
                        } else {
                            exoPlayer.play()
                        }
                        pushCurrentLyricToOverlay(exoPlayer)
                    }
                    is FloatingLyricsOverlayEvent.PreviousRequested -> {
                        // PlayerViewModel handles full online/local queue; fallback directly if ViewModel isn't active
                        if (PlaybackRuntimeRegistry.onOverlayPrevious == null) {
                            if (exoPlayer.hasPreviousMediaItem()) {
                                exoPlayer.seekToPreviousMediaItem()
                                exoPlayer.play()
                            } else {
                                exoPlayer.seekTo(0L)
                            }
                        } else {
                            PlaybackRuntimeRegistry.onOverlayPrevious?.invoke()
                        }
                    }
                    is FloatingLyricsOverlayEvent.NextRequested -> {
                        if (PlaybackRuntimeRegistry.onOverlayNext == null) {
                            if (exoPlayer.hasNextMediaItem()) {
                                exoPlayer.seekToNextMediaItem()
                                exoPlayer.play()
                            }
                        } else {
                            PlaybackRuntimeRegistry.onOverlayNext?.invoke()
                        }
                    }
                    is FloatingLyricsOverlayEvent.ToggleFavoriteRequested -> {
                        if (PlaybackRuntimeRegistry.onOverlayToggleFavorite != null) {
                            PlaybackRuntimeRegistry.onOverlayToggleFavorite?.invoke()
                        } else {
                            val trackId = exoPlayer.currentMediaItem?.mediaId ?: return@collect
                            val snap = LiveLyricsBus.snapshotFor(trackId) ?: return@collect
                            val targetFav = !snap.isFavorite
                            runCatching {
                                container?.musicRepository?.toggleFavorite(trackId, targetFav)
                            }
                            overlay.updateLyricAndPlayback(
                                line = currentSingleLineText(exoPlayer),
                                isPlaying = exoPlayer.isPlaying,
                                isFavorite = targetFav
                            )
                        }
                    }
                }
            }
        }
    }

    private fun buildNotificationLyricButton(enabled: Boolean): CommandButton {
        val iconRes = if (enabled) R.drawable.ic_notif_lyric_on else R.drawable.ic_notif_lyric_off
        return CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(iconRes)
            .setDisplayName("词")
            .setSessionCommand(TOGGLE_LYRICS_COMMAND)
            .build()
    }

    private fun handleNotificationLyricToggle() {
        val overlay = floatingOverlay ?: return
        val current = LiveLyricsBus.settings.value
        val prefs = (application as? QipaoApplication)?.container?.dspPreferences

        if (current.enabled) {
            val next = current.copy(enabled = false, locked = false)
            LiveLyricsBus.updateSettings(next)
            serviceScope.launch { prefs?.saveFloatingLyricsEnabled(false) }
        } else {
            if (!overlay.canDrawOverlays()) {
                runCatching {
                    Toast.makeText(this, "请授予「显示在其他应用上层」权限以开启桌面歌词", Toast.LENGTH_LONG).show()
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(intent)
                }
                return
            }
            val next = current.copy(enabled = true, locked = false)
            LiveLyricsBus.updateSettings(next)
            serviceScope.launch { prefs?.saveFloatingLyricsEnabled(true) }
            if (LiveLyricsBus.appInForeground.value) {
                runCatching {
                    Toast.makeText(this, "桌面歌词已开启，切换至桌面或其他应用时自动显示", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun startLyricTickerIfNeeded() {
        if (lyricTickerRunning) return
        lyricTickerRunning = true
        mainHandler.post(lyricTickerRunnable)
    }

    private fun stopLyricTicker() {
        lyricTickerRunning = false
        mainHandler.removeCallbacks(lyricTickerRunnable)
    }

    private fun currentSingleLineText(exoPlayer: ExoPlayer): String {
        val item = exoPlayer.currentMediaItem
        val trackId = item?.mediaId
        val snapshot = LiveLyricsBus.snapshotFor(trackId)
        val fallbackTitle = item?.mediaMetadata?.title?.toString().orEmpty()
        val fallbackArtist = item?.mediaMetadata?.artist?.toString().orEmpty()

        return if (snapshot != null && snapshot.lines.isNotEmpty()) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val activeIdx = LrcParser.activeLineIndex(snapshot.lines, pos)
            if (activeIdx >= 0) {
                snapshot.lines[activeIdx].text
            } else {
                snapshot.lines.firstOrNull()?.text ?: snapshot.title
            }
        } else {
            val title = snapshot?.title?.ifBlank { fallbackTitle } ?: fallbackTitle
            val artist = snapshot?.artist?.ifBlank { fallbackArtist } ?: fallbackArtist
            when {
                title.isNotBlank() && artist.isNotBlank() -> "$title - $artist"
                title.isNotBlank() -> title
                else -> "汽泡音乐 · 聆听此刻"
            }
        }
    }

    private fun pushCurrentLyricToOverlay(exoPlayer: ExoPlayer) {
        val overlay = floatingOverlay ?: return
        if (!LiveLyricsBus.settings.value.enabled || LiveLyricsBus.appInForeground.value) return
        val trackId = exoPlayer.currentMediaItem?.mediaId
        val snapshot = LiveLyricsBus.snapshotFor(trackId)
        val line = currentSingleLineText(exoPlayer)
        overlay.updateLyricAndPlayback(
            line = line,
            isPlaying = exoPlayer.isPlaying,
            isFavorite = snapshot?.isFavorite == true
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        stopLyricTicker()
        floatingOverlay?.destroy()
        floatingOverlay = null
        serviceScope.cancel()
        DspEngineController.releaseSession()
        AudioTelemetryBus.reset()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        player = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_TOGGLE_FLOATING_LYRICS = "com.example.ACTION_TOGGLE_FLOATING_LYRICS"
        private val TOGGLE_LYRICS_COMMAND = SessionCommand(ACTION_TOGGLE_FLOATING_LYRICS, Bundle.EMPTY)
    }
}
