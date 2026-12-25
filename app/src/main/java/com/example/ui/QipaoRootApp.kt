package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.core.dsp.DspPreset
import com.example.data.local.TrackEntity
import com.example.feature.discover.ChartsScreen
import com.example.feature.discover.DiscoverScreen
import com.example.feature.discover.SearchScreen
import com.example.feature.dsp.MasteringConsoleSheet
import com.example.feature.library.CollectionDetailView
import com.example.feature.library.LibraryScreen
import com.example.feature.player.AppDestination
import com.example.feature.player.CollectionDetail
import com.example.feature.player.FlowPlayerScreen
import com.example.feature.player.FluidCanvasBackground
import com.example.feature.player.FullScreenLyricsScreen
import com.example.feature.player.PlayerViewModel
import com.example.feature.player.SodaLeftModeDrawer
import com.example.feature.player.StageDisplayMode
import com.example.feature.sheets.AddToPlaylistSheet
import com.example.feature.sheets.QueueBottomSheet
import com.example.feature.sheets.TrackInspectorAndControlsSheet
import com.example.feature.studio.NeteaseQrLoginSheet
import com.example.feature.studio.StudioProfileScreen
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.CanvasBase
import com.example.ui.theme.GlassDark82
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.SodaCyan
import com.example.ui.theme.SodaMint
import kotlinx.coroutines.delay

/**
 * Flagship Commercial Online + Local Adaptive Root Shell:
 *  - Clean 5-slot commercial bottom bar: [发现]  [榜单]  (⭕ / 🖼 音乐)  [曲库]  [我的]
 *    (Audio Quality / Sound Effects lives inside the player badges & Profile settings — never as a bottom tab!)
 *  - Same-level Left-to-Right swipeable Listening Mode sibling page beside Player
 *  - Smooth horizontal slide + underlying parallax scale transition for CollectionDetailView
 *  - Full-Screen Anti-Mis-Touch Lyrics with reliable auto-return + Double-back-to-exit protection
 */
@Composable
fun QipaoRootApp(
    viewModel: PlayerViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dspConfig by viewModel.dspConfig.collectAsStateWithLifecycle()
    val telemetry by viewModel.audioTelemetry.collectAsStateWithLifecycle()

    var isModePageOpen by remember { mutableStateOf(false) }
    var showDspConsole by remember { mutableStateOf(false) }
    var dspSheetInitialTab by remember { mutableIntStateOf(1) } // 0 = 音质, 1 = 音效
    var showQueueSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var playlistTargetTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    var lastRenderedDetail by remember { mutableStateOf<CollectionDetail?>(null) }

    LaunchedEffect(uiState.activeDetail) {
        if (uiState.activeDetail != null) {
            lastRenderedDetail = uiState.activeDetail
        }
    }

    val backExitHint = stringResource(R.string.back_exit_hint)
    val lifecycleOwner = LocalLifecycleOwner.current

    // Auto-sync local folders silently on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshLocalLibraryIfStale()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Non-blocking notification permission on Android 13+ for rich lockscreen controls + 「词」 toggle
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Zero-permission SAF local audio launchers
    val openAudioFiles = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris -> viewModel.importAudioFiles(uris) }
    )
    val openMusicFolder = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri -> viewModel.importMusicFolder(uri) }
    )

    // System back hierarchy with double-back-to-exit protection on the home player
    BackHandler(enabled = true) {
        when {
            uiState.isQrSheetOpen -> viewModel.closeQrLoginSheet()
            uiState.isSearchScreenOpen -> viewModel.closeSearchScreen()
            isModePageOpen -> isModePageOpen = false
            uiState.isFullLyricsOpen -> viewModel.closeFullLyrics()
            uiState.activeDetail != null -> viewModel.closeDetail()
            uiState.destination != AppDestination.FLOW -> viewModel.selectDestination(AppDestination.FLOW)
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs <= 2000L) {
                    (context as? Activity)?.finish()
                } else {
                    lastBackPressMs = now
                    viewModel.showToast(backExitHint)
                }
            }
        }
    }

    LaunchedEffect(uiState.toastMessage) {
        if (uiState.toastMessage != null) {
            delay(2100L)
            viewModel.clearToast()
        }
    }

    val activeTrack = uiState.currentTrack
    val accentColor = activeTrack?.let { Color(it.accentColor) } ?: SodaCyan
    val isOnPlayer = uiState.destination == AppDestination.FLOW &&
        uiState.activeDetail == null &&
        !uiState.isSearchScreenOpen
    val isVelvetBackdrop = isOnPlayer || uiState.isFullLyricsOpen

    // Close Listening Mode cleanly if navigating away from Flow player
    LaunchedEffect(isOnPlayer, uiState.isFullLyricsOpen) {
        if (!isOnPlayer || uiState.isFullLyricsOpen) {
            isModePageOpen = false
        }
    }

    // Underlying parallax scale when CollectionDetailView slides in
    val detailOpenProgress by animateFloatAsState(
        targetValue = if (uiState.activeDetail != null) 1f else 0f,
        animationSpec = tween(260),
        label = "detail_parallax_scale"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBase)
    ) {
        val density = LocalDensity.current
        val isWideScreen = maxWidth >= 680.dp
        val drawerWidth = (maxWidth * 0.85f).coerceAtMost(360.dp)
        val drawerWidthPx = with(density) { drawerWidth.toPx().coerceAtLeast(1f) }
        val bottomGestureGuardPx = with(density) { 156.dp.toPx() }

        // Real-time bidirectional horizontal finger tracking for 85% push-aside 「听歌模式」 drawer
        var isDraggingModePager by remember { mutableStateOf(false) }
        var dragBaseProgress by remember { mutableFloatStateOf(0f) }
        var dragDeltaPx by remember { mutableFloatStateOf(0f) }

        val targetModeProgress = when {
            !isOnPlayer || uiState.isFullLyricsOpen -> 0f
            isDraggingModePager -> (dragBaseProgress + dragDeltaPx / drawerWidthPx).coerceIn(0f, 1f)
            isModePageOpen -> 1f
            else -> 0f
        }
        val modeProgress by animateFloatAsState(
            targetValue = targetModeProgress,
            animationSpec = if (isDraggingModePager) {
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 2200f)
            } else {
                spring(dampingRatio = 0.88f, stiffness = 360f)
            },
            label = "soda_push_drawer_mode_progress"
        )

        val playerSwipeOpenModifier = Modifier.pointerInput(
            drawerWidthPx,
            isOnPlayer,
            uiState.isFullLyricsOpen,
            isModePageOpen
        ) {
            if (!isOnPlayer || uiState.isFullLyricsOpen || isModePageOpen) return@pointerInput
            detectHorizontalDragGestures(
                onDragStart = { startOffset ->
                    if (startOffset.y < size.height - bottomGestureGuardPx) {
                        isDraggingModePager = true
                        dragBaseProgress = 0f
                        dragDeltaPx = 0f
                    }
                },
                onDragEnd = {
                    if (isDraggingModePager) {
                        val shouldOpen = dragDeltaPx > drawerWidthPx * 0.20f
                        isDraggingModePager = false
                        dragDeltaPx = 0f
                        if (shouldOpen) {
                            isModePageOpen = true
                        }
                    }
                },
                onDragCancel = {
                    isDraggingModePager = false
                    dragDeltaPx = 0f
                },
                onHorizontalDrag = { change, dragAmount ->
                    if (isDraggingModePager) {
                        val next = (dragDeltaPx + dragAmount).coerceIn(0f, drawerWidthPx)
                        if (next != dragDeltaPx) {
                            change.consume()
                            dragDeltaPx = next
                        }
                    }
                }
            )
        }

        val modePageSwipeCloseModifier = Modifier.pointerInput(drawerWidthPx, isModePageOpen) {
            if (!isModePageOpen) return@pointerInput
            detectHorizontalDragGestures(
                onDragStart = {
                    isDraggingModePager = true
                    dragBaseProgress = 1f
                    dragDeltaPx = 0f
                },
                onDragEnd = {
                    if (isDraggingModePager) {
                        val shouldClose = dragDeltaPx < -(drawerWidthPx * 0.18f)
                        isDraggingModePager = false
                        dragDeltaPx = 0f
                        if (shouldClose) {
                            isModePageOpen = false
                        }
                    }
                },
                onDragCancel = {
                    isDraggingModePager = false
                    dragDeltaPx = 0f
                },
                onHorizontalDrag = { change, dragAmount ->
                    if (isDraggingModePager) {
                        val next = (dragDeltaPx + dragAmount).coerceIn(-drawerWidthPx, 0f)
                        if (next != dragDeltaPx) {
                            change.consume()
                            dragDeltaPx = next
                        }
                    }
                }
            )
        }

        // 85% Push-Aside Left Drawer: 「听歌模式」 (exact Soda reference — pushes Player right so ~15% peeks cleanly!)
        if (modeProgress > 0.004f) {
            SodaLeftModeDrawer(
                track = activeTrack,
                listeningMode = uiState.listeningMode,
                activeChannel = uiState.activeChannel,
                activeSceneLabel = uiState.activeSceneLabel,
                stageMode = uiState.stageMode,
                onSelectListeningMode = { mode ->
                    viewModel.selectListeningMode(mode)
                    isModePageOpen = false
                },
                onSelectScene = { scene ->
                    viewModel.selectListeningScene(scene)
                    isModePageOpen = false
                },
                onToggleVinyl = {
                    val next = if (uiState.stageMode == StageDisplayMode.VINYL) {
                        StageDisplayMode.COVER
                    } else {
                        StageDisplayMode.VINYL
                    }
                    viewModel.setStageMode(next)
                    isModePageOpen = false
                },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(drawerWidth)
                    .fillMaxHeight()
                    .clipToBounds()
                    .then(modePageSwipeCloseModifier)
                    .graphicsLayer {
                        translationX = -drawerWidthPx * 0.16f * (1f - modeProgress)
                        alpha = (0.35f + 0.65f * modeProgress).coerceIn(0f, 1f)
                    }
            )
        }

        // Main App Container (pushed right by drawerWidthPx * modeProgress so ~15% of live Player peeks on the right!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = drawerWidthPx * modeProgress
                    clip = true
                }
                .clipToBounds()
                .then(playerSwipeOpenModifier)
        ) {
            FluidCanvasBackground(
                track = activeTrack,
                bassEnergy = telemetry.bassEnergy,
                vocalEnergy = telemetry.vocalEnergy,
                isPlaying = uiState.isPlaying,
                dimmedForBrowse = !isVelvetBackdrop
            )

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWideScreen && !uiState.isFullLyricsOpen && !uiState.isSearchScreenOpen) {
                    AdaptiveSideRail(
                        destination = uiState.destination,
                        accentColor = accentColor,
                        onSelect = viewModel::selectDestination
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val navBarHeight = if (isWideScreen) 16.dp else 64.dp
                    val browseBottomClearance = navBarHeight + 8.dp

                    // Primary Tab Layer (subtly scales & dims while Detail screen slides in over it!)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val s = 1f - 0.035f * detailOpenProgress
                                scaleX = s
                                scaleY = s
                                alpha = 1f - 0.25f * detailOpenProgress
                            }
                    ) {
                        AnimatedContent(
                            targetState = uiState.destination,
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                            label = "destination_switch"
                        ) { dest ->
                            when (dest) {
                                AppDestination.FLOW -> FlowPlayerScreen(
                                    uiState = uiState,
                                    dspConfig = dspConfig,
                                    telemetry = telemetry,
                                    bottomNavClearance = navBarHeight,
                                    onOpenModeDrawer = { isModePageOpen = true },
                                    onOpenFullLyrics = viewModel::openFullLyrics,
                                    onPageSettled = viewModel::onVerticalPageSettled,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSeekTo = viewModel::seekTo,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onDoubleTapHeart = viewModel::markFavoriteTrue,
                                    onOpenDspSheet = { tab ->
                                        dspSheetInitialTab = tab
                                        showDspConsole = true
                                    },
                                    onOpenSearch = viewModel::openSearchScreen,
                                    onOpenAddToPlaylist = { playlistTargetTrack = it },
                                    onOpenQueueSheet = { showQueueSheet = true },
                                    onOpenMoreSheet = { showMoreSheet = true },
                                    onDownloadTrack = viewModel::downloadTrack,
                                    onRetryBootstrap = { viewModel.loadDiscoverFeed(forceRefresh = true) },
                                    onImportFolder = { openMusicFolder.launch(null) },
                                    onImportFiles = { openAudioFiles.launch(arrayOf("audio/*")) }
                                )

                                AppDestination.DISCOVER -> DiscoverScreen(
                                    uiState = uiState,
                                    dspConfig = dspConfig,
                                    telemetry = telemetry,
                                    accentColor = accentColor,
                                    bottomClearance = browseBottomClearance,
                                    onOpenSearch = viewModel::openSearchScreen,
                                    onRefreshDiscover = { viewModel.loadDiscoverFeed(forceRefresh = true) },
                                    onOpenDailyRecommend = viewModel::openDailyRecommendDetail,
                                    onSelectChannel = viewModel::selectFlowChannel,
                                    onOpenOnlinePlaylist = { pl ->
                                        viewModel.openOnlinePlaylist(pl.id, pl.name, pl.coverUrl)
                                    },
                                    onOpenChart = { chart ->
                                        viewModel.openOnlinePlaylist(chart.id, chart.name, chart.coverUrl)
                                    },
                                    onOpenChartsTab = { viewModel.selectDestination(AppDestination.CHARTS) },
                                    onPlayOnlineSongs = { songs, idx ->
                                        viewModel.playTrackQueue(songs, startIndex = idx, jumpToFlow = true)
                                    },
                                    onDownloadTrack = viewModel::downloadTrack
                                )

                                AppDestination.CHARTS -> ChartsScreen(
                                    uiState = uiState,
                                    bottomClearance = browseBottomClearance,
                                    onOpenSearch = viewModel::openSearchScreen,
                                    onRefreshCharts = { viewModel.loadDiscoverFeed(forceRefresh = true) },
                                    onOpenChart = { chart ->
                                        viewModel.openOnlinePlaylist(chart.id, chart.name, chart.coverUrl)
                                    }
                                )

                                AppDestination.LIBRARY -> LibraryScreen(
                                    uiState = uiState,
                                    accentColor = accentColor,
                                    bottomClearance = browseBottomClearance,
                                    onSelectSubTab = viewModel::selectLibraryTab,
                                    onPlayTrack = { viewModel.playTrackById(it.id, jumpToFlow = true) },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onOpenDetail = viewModel::openDetail,
                                    onCreatePlaylist = { name, desc -> viewModel.createPlaylist(name, desc) },
                                    onRefreshLocal = {
                                        viewModel.refreshLocalLibrary(
                                            silent = false,
                                            onNeedFolderPicker = { openMusicFolder.launch(null) }
                                        )
                                    },
                                    onImportFolder = { openMusicFolder.launch(null) },
                                    onImportFiles = { openAudioFiles.launch(arrayOf("audio/*")) }
                                )

                                AppDestination.STUDIO -> StudioProfileScreen(
                                    uiState = uiState,
                                    dspConfig = dspConfig,
                                    telemetry = telemetry,
                                    accentColor = accentColor,
                                    bottomClearance = browseBottomClearance,
                                    onPlayTrack = { viewModel.playTrackById(it.id, jumpToFlow = true) },
                                    onOpenDetail = viewModel::openDetail,
                                    onOpenOnlinePlaylist = { pl ->
                                        viewModel.openOnlinePlaylist(pl.id, pl.name, pl.coverUrl)
                                    },
                                    onCreatePlaylist = { name, desc -> viewModel.createPlaylist(name, desc) },
                                    onOpenMasteringConsole = { initialTab ->
                                        dspSheetInitialTab = initialTab
                                        showDspConsole = true
                                    },
                                    onOpenQrLogin = viewModel::openQrLoginSheet,
                                    onLogoutAccount = viewModel::logoutNeteaseAccount,
                                    onClearAudioCache = viewModel::clearAudioStreamCache,
                                    onImportFiles = { openAudioFiles.launch(arrayOf("audio/*")) },
                                    onImportFolder = { openMusicFolder.launch(null) }
                                )
                            }
                        }
                    }

                    // Smooth Horizontal Slide-In Collection Detail Layer
                    androidx.compose.animation.AnimatedVisibility(
                        visible = uiState.activeDetail != null,
                        enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(260)) + fadeIn(tween(180)),
                        exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(220)) + fadeOut(tween(160))
                    ) {
                        val activeDetail = uiState.activeDetail ?: lastRenderedDetail
                        if (activeDetail != null) {
                            CollectionDetailView(
                                detail = activeDetail,
                                currentTrackId = activeTrack?.id,
                                isPlaying = uiState.isPlaying,
                                accentColor = accentColor,
                                bottomClearance = browseBottomClearance,
                                isLoading = uiState.isDetailLoading,
                                downloadingProgress = uiState.downloadingProgress,
                                onBack = viewModel::closeDetail,
                                onPlayTracks = { list, idx -> viewModel.playTrackQueue(list, idx, jumpToFlow = true) },
                                onDownloadTrack = viewModel::downloadTrack,
                                onDeletePlaylist = { id -> viewModel.deletePlaylist(id) }
                            )
                        }
                    }

                    // Commercial 5-Slot Soda Bottom Navigation Bar: [发现] [榜单] (⭕/音乐) [曲库] [我的]
                    if (!isWideScreen && !uiState.isFullLyricsOpen && !uiState.isSearchScreenOpen) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    if (isOnPlayer) Color.Transparent else Color(0xF50A0B0E)
                                )
                                .navigationBarsPadding()
                        ) {
                            SodaBottomNavBar(
                                current = uiState.destination,
                                isOnPlayer = isOnPlayer,
                                activeTrack = activeTrack,
                                isPlaying = uiState.isPlaying,
                                onSelectDestination = viewModel::selectDestination,
                                onCenterAction = {
                                    if (isOnPlayer) {
                                        viewModel.togglePlayPause()
                                    } else {
                                        viewModel.selectDestination(AppDestination.FLOW)
                                    }
                                }
                            )
                        }
                    }

                    // Full-Screen Online Search Overlay
                    androidx.compose.animation.AnimatedVisibility(
                        visible = uiState.isSearchScreenOpen,
                        enter = slideInVertically(initialOffsetY = { it / 10 }, animationSpec = tween(220)) + fadeIn(tween(180)),
                        exit = slideOutVertically(targetOffsetY = { it / 10 }, animationSpec = tween(180)) + fadeOut(tween(160))
                    ) {
                        SearchScreen(
                            uiState = uiState,
                            accentColor = accentColor,
                            onBack = viewModel::closeSearchScreen,
                            onQueryChange = viewModel::updateSearchQuery,
                            onSubmitSearch = { viewModel.submitOnlineSearch(it) },
                            onDeleteHistory = viewModel::deleteSearchHistoryItem,
                            onClearHistory = viewModel::clearSearchHistory,
                            onPlaySong = { songs, idx ->
                                viewModel.closeSearchScreen()
                                viewModel.playTrackQueue(songs, startIndex = idx, jumpToFlow = true)
                            },
                            onDownloadTrack = viewModel::downloadTrack,
                            onOpenPlaylist = { playlist ->
                                viewModel.closeSearchScreen()
                                viewModel.openOnlinePlaylist(playlist.id, playlist.name, playlist.coverUrl)
                            },
                            onOpenAlbum = { album ->
                                viewModel.closeSearchScreen()
                                viewModel.openOnlineAlbum(album)
                            }
                        )
                    }

                    // Dedicated Full-Screen Lyrics View Overlay
                    androidx.compose.animation.AnimatedVisibility(
                        visible = uiState.isFullLyricsOpen && activeTrack != null,
                        enter = slideInVertically(initialOffsetY = { it / 6 }, animationSpec = tween(240)) + fadeIn(tween(220)),
                        exit = slideOutVertically(targetOffsetY = { it / 6 }, animationSpec = tween(190)) + fadeOut(tween(180))
                    ) {
                        if (activeTrack != null) {
                            FullScreenLyricsScreen(
                                track = activeTrack,
                                isPlaying = uiState.isPlaying,
                                positionMs = uiState.positionMs,
                                telemetry = telemetry,
                                onBack = viewModel::closeFullLyrics,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSeekTo = viewModel::seekTo,
                                onToggleFavorite = { viewModel.toggleFavorite(activeTrack) },
                                onOpenDspSheet = {
                                    dspSheetInitialTab = 1
                                    showDspConsole = true
                                },
                                onOpenAddToPlaylist = { playlistTargetTrack = activeTrack },
                                onOpenQueueSheet = { showQueueSheet = true },
                                onOpenMoreSheet = { showMoreSheet = true }
                            )
                        }
                    }

                    // Floating Transient Status / Double-Back Exit Toast Pill
                    androidx.compose.animation.AnimatedVisibility(
                        visible = uiState.toastMessage != null,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(240)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = navBarHeight + 52.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(GlassDark82)
                                .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = uiState.toastMessage.orEmpty(),
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary
                            )
                        }
                    }
                }
            }

            // When push-aside Listening Mode is open, tapping or swiping left on the ~15% peeking Player returns cleanly
            if (modeProgress > 0.02f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.08f * modeProgress))
                        .then(modePageSwipeCloseModifier)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { isModePageOpen = false }
                        )
                        .testTag("mode_drawer_peek_close_overlay")
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(Color.White.copy(alpha = 0.14f * modeProgress))
                )
            }
        }
    }

    // NetEase Cloud Music QR Login Sheet
    if (uiState.isQrSheetOpen) {
        NeteaseQrLoginSheet(
            qrSession = uiState.qrSession,
            pollState = uiState.qrPollState,
            isLoading = uiState.isQrLoading,
            onRefreshQr = viewModel::refreshQrCode,
            onDismiss = viewModel::closeQrLoginSheet
        )
    }

    // Dual-Tab Quality & Sound Effects Bottom Sheet (accessed from Player badges, Full Lyrics, & Profile Settings)
    if (showDspConsole) {
        MasteringConsoleSheet(
            dspConfig = dspConfig,
            telemetry = telemetry,
            onlineQuality = uiState.onlineQuality,
            accentColor = accentColor,
            initialTab = dspSheetInitialTab,
            onDismiss = { showDspConsole = false },
            onSelectOnlineQuality = viewModel::selectOnlineQuality,
            onSelectQualityMode = viewModel::selectQualityMode,
            onSelectPreset = viewModel::selectDspPreset,
            onSelectOutputDevice = viewModel::selectOutputDevice,
            onTemporaryBypass = viewModel::setTemporaryBypass,
            onUpdateSliders = viewModel::updateDspSliders
        )
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            tracks = uiState.queueTracks,
            currentTrackId = activeTrack?.id,
            shuffleEnabled = uiState.shuffleEnabled,
            accentColor = accentColor,
            onDismiss = { showQueueSheet = false },
            onToggleShuffle = viewModel::toggleShuffle,
            onSelectTrack = { viewModel.playTrackById(it.id, jumpToFlow = true) },
            onRemoveTrack = { viewModel.removeTrack(it.id) },
            onImportFiles = { openAudioFiles.launch(arrayOf("audio/*")) }
        )
    }

    val targetForPlaylist = playlistTargetTrack
    if (targetForPlaylist != null) {
        AddToPlaylistSheet(
            track = targetForPlaylist,
            playlists = uiState.playlists,
            accentColor = accentColor,
            onDismiss = { playlistTargetTrack = null },
            onAddToPlaylist = { pl -> viewModel.addTrackToPlaylist(pl.playlist.id, pl.playlist.name, targetForPlaylist) },
            onCreateAndAdd = { name, desc -> viewModel.createPlaylist(name, desc, targetForPlaylist) }
        )
    }

    if (showMoreSheet) {
        TrackInspectorAndControlsSheet(
            track = activeTrack,
            dspConfig = dspConfig,
            repeatOne = uiState.repeatOne,
            playbackSpeed = uiState.playbackSpeed,
            sleepTimerRemainingSec = uiState.sleepTimerRemainingSec,
            downloadProgress = activeTrack?.let { uiState.downloadingProgress[it.id] },
            accentColor = accentColor,
            onDismiss = { showMoreSheet = false },
            onToggleRepeat = viewModel::toggleRepeatMode,
            onDownloadTrack = viewModel::downloadTrack,
            onSelectSpeed = viewModel::setPlaybackSpeed,
            onSelectSleepMinutes = viewModel::setSleepTimerMinutes
        )
    }
}

/**
 * Commercial 5-Slot Soda Bottom Navigation Bar:
 *  - On Player: [发现]  [榜单]  (⭕ ⏸ / ▶)  [曲库]  [我的]
 *  - On Browse: [发现]  [榜单]  [🖼 音乐]   [曲库]  [我的]
 */
@Composable
private fun SodaBottomNavBar(
    current: AppDestination,
    isOnPlayer: Boolean,
    activeTrack: TrackEntity?,
    isPlaying: Boolean,
    onSelectDestination: (AppDestination) -> Unit,
    onCenterAction: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val centerScale by animateFloatAsState(
        targetValue = if (isOnPlayer) 1.0f else 0.96f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "soda_center_scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        SodaTextNavItem(
            label = stringResource(R.string.nav_discover),
            selected = !isOnPlayer && current == AppDestination.DISCOVER,
            testTagName = "bottom_nav_DISCOVER",
            onClick = { onSelectDestination(AppDestination.DISCOVER) },
            modifier = Modifier.weight(1f)
        )

        SodaTextNavItem(
            label = stringResource(R.string.nav_charts),
            selected = !isOnPlayer && current == AppDestination.CHARTS,
            testTagName = "bottom_nav_CHARTS",
            onClick = { onSelectDestination(AppDestination.CHARTS) },
            modifier = Modifier.weight(1f)
        )

        // Center Hero Slot: Circular White-Ring Play/Pause on Player, Mini Cover + "音乐" on Browse
        Box(
            modifier = Modifier
                .weight(1.2f)
                .height(54.dp)
                .testTag("bottom_nav_FLOW")
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCenterAction()
                },
            contentAlignment = Alignment.Center
        ) {
            if (isOnPlayer) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .scale(centerScale)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(width = 1.8.dp, color = Color.White, shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (activeTrack != null) {
                        TrackArtworkImage(
                            track = activeTrack,
                            contentDescription = null,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(5.dp))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = stringResource(R.string.nav_flow),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = InkMuted
                    )
                }
            }
        }

        SodaTextNavItem(
            label = stringResource(R.string.nav_library),
            selected = !isOnPlayer && current == AppDestination.LIBRARY,
            testTagName = "bottom_nav_LIBRARY",
            onClick = { onSelectDestination(AppDestination.LIBRARY) },
            modifier = Modifier.weight(1f)
        )

        SodaTextNavItem(
            label = stringResource(R.string.nav_studio),
            selected = !isOnPlayer && current == AppDestination.STUDIO,
            testTagName = "bottom_nav_STUDIO",
            onClick = { onSelectDestination(AppDestination.STUDIO) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SodaTextNavItem(
    label: String,
    selected: Boolean,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(CircleShape)
            .testTag(testTagName)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) InkPrimary else InkPrimary.copy(alpha = 0.52f)
        )
    }
}

@Composable
private fun AdaptiveSideRail(
    destination: AppDestination,
    accentColor: Color,
    onSelect: (AppDestination) -> Unit
) {
    val items = listOf(
        Triple(AppDestination.FLOW, Icons.Rounded.MusicNote, stringResource(R.string.nav_flow)),
        Triple(AppDestination.DISCOVER, Icons.Rounded.Explore, stringResource(R.string.nav_discover)),
        Triple(AppDestination.CHARTS, Icons.Rounded.Leaderboard, stringResource(R.string.nav_charts)),
        Triple(AppDestination.LIBRARY, Icons.Rounded.LibraryMusic, stringResource(R.string.nav_library)),
        Triple(AppDestination.STUDIO, Icons.Rounded.Person, stringResource(R.string.nav_studio))
    )
    NavigationRail(
        containerColor = GlassDark82,
        contentColor = InkPrimary,
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Spacer(modifier = Modifier.height(20.dp))
        items.forEach { (dest, icon, label) ->
            NavigationRailItem(
                selected = destination == dest,
                onClick = { onSelect(dest) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = ObsidianBase,
                    selectedTextColor = InkPrimary,
                    indicatorColor = accentColor,
                    unselectedIconColor = InkMuted,
                    unselectedTextColor = InkMuted
                ),
                modifier = Modifier.testTag("side_rail_${dest.name}")
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
