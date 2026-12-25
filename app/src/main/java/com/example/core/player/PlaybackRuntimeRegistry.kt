package com.example.core.player

import com.example.data.local.TrackEntity

/**
 * Process-scoped playback runtime registry so that recreating MainActivity / PlayerViewModel
 * (e.g. tapping the desktop launcher icon while audio is already playing in QipaoPlaybackService)
 * seamlessly re-hydrates the active queue & listening channel without ever resetting ExoPlayer,
 * and bridges desktop floating-lyric overlay actions back into PlayerViewModel.
 */
object PlaybackRuntimeRegistry {
    @Volatile
    var activeQueue: List<TrackEntity> = emptyList()

    @Volatile
    var activeChannelName: String = "默认模式"

    @Volatile
    var activeTrackId: String? = null

    @Volatile
    var onOverlayPrevious: (() -> Unit)? = null

    @Volatile
    var onOverlayNext: (() -> Unit)? = null

    @Volatile
    var onOverlayToggleFavorite: (() -> Unit)? = null
}
