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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.local.LrcParser
import com.example.data.local.TrackEntity
import com.example.feature.discover.DiscoverScreen
import com.example.feature.dsp.MasteringConsoleSheet
import com.example.feature.library.CollectionDetailView
import com.example.feature.library.LibraryScreen
import com.example.feature.player.AppDestination
import com.example.feature.player.FlowChannel
import com.example.feature.player.FlowPlayerScreen
import com.example.feature.player.FluidCanvasBackground
import com.example.feature.player.PlayerViewModel
import com.example.feature.sheets.AddToPlaylistSheet
import com.example.feature.sheets.QueueBottomSheet
import com.example.feature.sheets.TrackInspectorAndControlsSheet
import com.example.feature.studio.StudioProfileScreen
import com.example.ui.components.FloatingMiniPlayer
import com.example.ui.theme.GlassDark82
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.SodaCyan
import kotlinx.coroutines.delay

/**
 * Soda-Music-caliber Adaptive Root Shell:
 *  - Signature 5-slot bottom bar on phones: [发现] [曲库] (⭕ 播放/暂停) [音效] [我的]
 *  - Canonical NavigationRail on tablets/foldables
 *  - Persistent Floating Mini-Player when browsing Discover / Library / Studio
 *  - Double-back-to-exit protection (2-second window) on the home player screen
 */
@Composable
fun QipaoRootApp(
    viewModel: PlayerViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dspConfig by viewModel.dspConfig.collectAsStateWithLifecycle()
    val telemetry by viewModel.audioTelemetry.collectAsStateWithLifecycle()

    var showDspConsole by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var playlistTargetTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    val backExitHint = stringResource(R.string.back_exit_hint)

    // Non-blocking notification permission on Android 13+ for rich lockscreen controls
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
    val isOnPlayer = uiState.destination == AppDestination.FLOW && uiState.activeDetail == null
    val showMiniPlayer = activeTrack != null && !isOnPlayer

    val activeLyricHint = remember(activeTrack?.id, activeTrack?.lrcContent, uiState.positionMs) {
        val lines = LrcParser.parse(activeTrack?.lrcContent)
        val idx = LrcParser.activeLineIndex(lines, uiState.positionMs)
        lines.getOrNull(idx)?.text
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase)
    ) {
        val isWideScreen = maxWidth >= 680.dp

        // Full-bleed living blurred cover + audio-reactive liquid mesh backdrop
        FluidCanvasBackground(
            track = activeTrack,
            bassEnergy = telemetry.bassEnergy,
            vocalEnergy = telemetry.vocalEnergy,
            isPlaying = uiState.isPlaying,
            dimmedForBrowse = !isOnPlayer
        )

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen) {
                AdaptiveSideRail(
                    destination = uiState.destination,
                    accentColor = accentColor,
                    onSelect = viewModel::selectDestination
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val navBarHeight = if (isWideScreen) 16.dp else 64.dp
                val browseBottomClearance = navBarHeight + (if (showMiniPlayer) 78.dp else 8.dp)

                val detail = uiState.activeDetail
                if (detail != null) {
                    CollectionDetailView(
                        detail = detail,
                        currentTrackId = activeTrack?.id,
                        accentColor = accentColor,
                        bottomClearance = browseBottomClearance,
                        onBack = viewModel::closeDetail,
                        onPlayTracks = { list, idx -> viewModel.playTrackQueue(list, idx, jumpToFlow = true) },
                        onDeletePlaylist = { id -> viewModel.deletePlaylist(id) }
                    )
                } else {
                    AnimatedContent(
                        targetState = uiState.destination,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                        label = "destination_switch"
                    ) { dest ->
                        when (dest) {
                            AppDestination.FLOW -> FlowPlayerScreen(
                                uiState = uiState,
                                dspConfig = dspConfig,
                                telemetry = telemetry,
                                bottomNavClearance = navBarHeight,
                                onSelectChannel = viewModel::selectFlowChannel,
                                onCycleStageMode = viewModel::cycleStageMode,
                                onSetStageMode = viewModel::setStageMode,
                                onToggleShuffle = viewModel::toggleShuffle,
                                onToggleRepeat = viewModel::toggleRepeatMode,
                                onPageSettled = viewModel::onVerticalPageSettled,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSeekTo = viewModel::seekTo,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onDoubleTapHeart = viewModel::markFavoriteTrue,
                                onOpenDspSheet = { showDspConsole = true },
                                onOpenSearch = { viewModel.selectDestination(AppDestination.DISCOVER) },
                                onOpenAddToPlaylist = { playlistTargetTrack = it },
                                onOpenQueueSheet = { showQueueSheet = true },
                                onOpenMoreSheet = { showMoreSheet = true }
                            )

                            AppDestination.DISCOVER -> DiscoverScreen(
                                uiState = uiState,
                                dspConfig = dspConfig,
                                telemetry = telemetry,
                                accentColor = accentColor,
                                bottomClearance = browseBottomClearance,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectChannel = viewModel::selectFlowChannel,
                                onPlayTrack = { viewModel.playTrackById(it.id, jumpToFlow = true) },
                                onPlayAllShuffle = {
                                    viewModel.playTrackQueue(
                                        uiState.allTracks.shuffled(),
                                        startIndex = 0,
                                        jumpToFlow = true,
                                        channel = FlowChannel.FOR_YOU
                                    )
                                },
                                onOpenDetail = viewModel::openDetail,
                                onOpenMasteringConsole = { showDspConsole = true }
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
                                onImportFiles = { openAudioFiles.launch(arrayOf("audio/*")) },
                                onImportFolder = { openMusicFolder.launch(null) }
                            )

                            AppDestination.STUDIO -> StudioProfileScreen(
                                uiState = uiState,
                                dspConfig = dspConfig,
                                telemetry = telemetry,
                                accentColor = accentColor,
                                bottomClearance = browseBottomClearance,
                                onSelectPreset = viewModel::selectDspPreset,
                                onSelectOutputDevice = viewModel::selectOutputDevice,
                                onSelectStageMode = viewModel::setStageMode,
                                onOpenMasteringConsole = { showDspConsole = true },
                                onImportFiles = { openAudioFiles.launch(arrayOf("audio/*")) },
                                onImportFolder = { openMusicFolder.launch(null) }
                            )
                        }
                    }
                }

                // Bottom Overlay Stack: Persistent Mini-Player + Iconic Soda 5-Slot Bottom Bar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            if (isOnPlayer) Color(0xCC06080E) else Color(0xF0080A12)
                        )
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showMiniPlayer && activeTrack != null,
                        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(tween(200)),
                        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(tween(160))
                    ) {
                        if (activeTrack != null) {
                            FloatingMiniPlayer(
                                track = activeTrack,
                                isPlaying = uiState.isPlaying,
                                progressFraction = (uiState.positionMs.toFloat() / uiState.durationMs.coerceAtLeast(1L).toFloat()),
                                activeLyricHint = activeLyricHint,
                                onExpandToFlow = { viewModel.selectDestination(AppDestination.FLOW) },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSkipNext = viewModel::skipNext,
                                modifier = Modifier
                                    .widthIn(max = 560.dp)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }

                    if (!isWideScreen) {
                        SodaBottomNavBar(
                            current = uiState.destination,
                            isOnPlayer = isOnPlayer,
                            isPlaying = uiState.isPlaying,
                            isDspActive = dspConfig.isEffectivelyActive,
                            accentColor = accentColor,
                            onSelectDestination = viewModel::selectDestination,
                            onCenterAction = {
                                if (isOnPlayer) {
                                    viewModel.togglePlayPause()
                                } else {
                                    viewModel.selectDestination(AppDestination.FLOW)
                                }
                            },
                            onOpenDspConsole = { showDspConsole = true }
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
                        .padding(bottom = navBarHeight + 54.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(GlassDark82)
                            .border(1.dp, accentColor.copy(alpha = 0.50f), CircleShape)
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
    }

    // Modal Sheets
    if (showDspConsole) {
        MasteringConsoleSheet(
            dspConfig = dspConfig,
            telemetry = telemetry,
            accentColor = accentColor,
            onDismiss = { showDspConsole = false },
            onToggleEnabled = viewModel::setDspEnabled,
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
            onAddToPlaylist = { pl -> viewModel.addTrackToPlaylist(pl.playlist.id, pl.playlist.name, targetForPlaylist.id) },
            onCreateAndAdd = { name, desc -> viewModel.createPlaylist(name, desc, targetForPlaylist.id) }
        )
    }

    if (showMoreSheet) {
        TrackInspectorAndControlsSheet(
            track = activeTrack,
            dspConfig = dspConfig,
            repeatOne = uiState.repeatOne,
            playbackSpeed = uiState.playbackSpeed,
            sleepTimerRemainingSec = uiState.sleepTimerRemainingSec,
            accentColor = accentColor,
            onDismiss = { showMoreSheet = false },
            onToggleRepeat = viewModel::toggleRepeatMode,
            onSelectSpeed = viewModel::setPlaybackSpeed,
            onSelectSleepMinutes = viewModel::setSleepTimerMinutes
        )
    }
}

/**
 * Iconic Soda-Music 5-slot typographic bottom bar:
 *   [发现]  [曲库]  ( ⏸ / ▶ )  [音效]  [我的]
 */
@Composable
private fun SodaBottomNavBar(
    current: AppDestination,
    isOnPlayer: Boolean,
    isPlaying: Boolean,
    isDspActive: Boolean,
    accentColor: Color,
    onSelectDestination: (AppDestination) -> Unit,
    onCenterAction: () -> Unit,
    onOpenDspConsole: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val centerScale by animateFloatAsState(
        targetValue = if (isOnPlayer) 1.0f else 0.92f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "soda_center_play_scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .padding(horizontal = 8.dp),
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
            label = stringResource(R.string.nav_library),
            selected = !isOnPlayer && current == AppDestination.LIBRARY,
            testTagName = "bottom_nav_LIBRARY",
            onClick = { onSelectDestination(AppDestination.LIBRARY) },
            modifier = Modifier.weight(1f)
        )

        // Center iconic circular white-ring Play/Pause & Return-to-Player hero button
        Box(
            modifier = Modifier
                .weight(1.1f)
                .height(54.dp)
                .testTag("bottom_nav_FLOW")
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCenterAction()
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .scale(centerScale)
                    .clip(CircleShape)
                    .background(
                        if (isOnPlayer) Color.White.copy(alpha = 0.08f)
                        else accentColor.copy(alpha = 0.14f)
                    )
                    .border(
                        width = if (isOnPlayer) 2.dp else 1.5.dp,
                        color = if (isOnPlayer) Color.White else accentColor.copy(alpha = 0.85f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                val centerIcon = when {
                    !isOnPlayer && isPlaying -> Icons.Rounded.GraphicEq
                    !isOnPlayer -> Icons.Rounded.MusicNote
                    isPlaying -> Icons.Rounded.Pause
                    else -> Icons.Rounded.PlayArrow
                }
                Icon(
                    imageVector = centerIcon,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = if (isOnPlayer) Color.White else accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Direct Acoustic Mastering Console shortcut slot ("音效")
        Box(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .clip(CircleShape)
                .testTag("bottom_nav_DSP")
                .clickable(onClick = onOpenDspConsole),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.nav_dsp),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = if (isDspActive) InkPrimary.copy(alpha = 0.90f) else InkMuted
                )
                if (isDspActive) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
            }
        }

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
            color = if (selected) InkPrimary else InkMuted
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
