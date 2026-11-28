package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.components.DynamicIslandOverlay
import com.example.ui.components.FluidAuroraBackground
import com.example.ui.components.rememberRhythmFrameTick
import com.example.ui.haptics.LocalHapticController
import com.example.ui.haptics.rememberHapticController
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.OpeningSplashScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AuraPulseViewModel
import kotlinx.serialization.Serializable

@Serializable
data object LibraryRoute

@Serializable
data object PlaylistsRoute

@Serializable
data class PlaylistDetailRoute(val playlistId: Long)

@Serializable
data object DspStudioRoute

@Serializable
data object NowPlayingRoute

@Composable
fun AuraPulseApp(viewModel: AuraPulseViewModel) {
    val context = LocalContext.current
    val haptics = rememberHapticController()

    CompositionLocalProvider(LocalHapticController provides haptics) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination

        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
        val dspState by viewModel.dspState.collectAsStateWithLifecycle()
        val presets by viewModel.allPresets.collectAsStateWithLifecycle()
        val filteredTracks by viewModel.filteredTracks.collectAsStateWithLifecycle()
        val playlists by viewModel.playlists.collectAsStateWithLifecycle()
        val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
        val favoriteTracks by viewModel.favoriteTracks.collectAsStateWithLifecycle()
        val recentTracks by viewModel.recentTracks.collectAsStateWithLifecycle()
        val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
        val formatFilter by viewModel.formatFilter.collectAsStateWithLifecycle()
        val libraryTab by viewModel.libraryTab.collectAsStateWithLifecycle()
        val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()

        var showOpeningSplash by rememberSaveable { mutableStateOf(true) }

        val storagePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        var hasStoragePermission by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(context, storagePermission) == PackageManager.PERMISSION_GRANTED
            )
        }
        var hasRecordAudioPermission by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            )
        }

        val storagePermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
            val granted = results[storagePermission] == true
            hasStoragePermission = granted
            if (granted) {
                viewModel.rescanLibrary()
            }
        }

        val recordAudioLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            hasRecordAudioPermission = granted
            viewModel.onRecordAudioPermissionChanged(granted)
        }

        val safImportLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            if (uris.isNotEmpty()) {
                viewModel.importAudioFiles(uris, autoPlayFirst = playbackState.currentTrack == null)
            }
        }

        LaunchedEffect(showOpeningSplash) {
            viewModel.onRecordAudioPermissionChanged(hasRecordAudioPermission)
            if (hasStoragePermission) {
                viewModel.rescanLibrary()
            } else if (!showOpeningSplash) {
                val initialPermissions = buildList {
                    add(storagePermission)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }.toTypedArray()
                storagePermissionLauncher.launch(initialPermissions)
            }
        }

        val frameTick = rememberRhythmFrameTick(
            analyzer = viewModel.visualizerAnalyzer,
            isPlaying = playbackState.isPlaying,
            bassGainHint = dspState.bassStrength,
            trebleGainHint = dspState.trebleStrength
        )

        var islandExpanded by remember { mutableStateOf(false) }
        val isOnNowPlaying = currentDestination?.hasRoute<NowPlayingRoute>() == true

        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                FluidAuroraBackground(
                    snapshot = viewModel.visualizerAnalyzer.snapshot,
                    frameTick = frameTick,
                    isPlaying = playbackState.isPlaying,
                    intensityMultiplier = if (isOnNowPlaying) 1.0f else 0.55f,
                    modifier = Modifier.fillMaxSize()
                )

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (!useNavigationRail && !isOnNowPlaying) {
                            NavigationBar(
                                containerColor = ObsidianSurface.copy(alpha = 0.92f),
                                contentColor = TextPrimary,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                val isLib = currentDestination?.hasRoute<LibraryRoute>() == true
                                val isPl = currentDestination?.hasRoute<PlaylistsRoute>() == true ||
                                    currentDestination?.hasRoute<PlaylistDetailRoute>() == true
                                val isDsp = currentDestination?.hasRoute<DspStudioRoute>() == true

                                NavigationBarItem(
                                    selected = isLib,
                                    onClick = {
                                        haptics.lightClick()
                                        navController.navigate(LibraryRoute) {
                                            popUpTo(LibraryRoute) { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = "Library") },
                                    label = { Text("Library") },
                                    colors = auraNavItemColors(),
                                    modifier = Modifier.testTag("nav_library")
                                )
                                NavigationBarItem(
                                    selected = isPl,
                                    onClick = {
                                        haptics.lightClick()
                                        navController.navigate(PlaylistsRoute) {
                                            popUpTo(LibraryRoute)
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = { Icon(Icons.Rounded.QueueMusic, contentDescription = "Playlists") },
                                    label = { Text("Playlists") },
                                    colors = auraNavItemColors(),
                                    modifier = Modifier.testTag("nav_playlists")
                                )
                                NavigationBarItem(
                                    selected = isDsp,
                                    onClick = {
                                        haptics.lightClick()
                                        navController.navigate(DspStudioRoute) {
                                            popUpTo(LibraryRoute)
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = { Icon(Icons.Rounded.GraphicEq, contentDescription = "DSP Studio") },
                                    label = { Text("DSP EQ") },
                                    colors = auraNavItemColors(),
                                    modifier = Modifier.testTag("nav_dsp")
                                )
                                NavigationBarItem(
                                    selected = false,
                                    onClick = {
                                        haptics.lightClick()
                                        navController.navigate(NowPlayingRoute) {
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = { Icon(Icons.Rounded.PlayCircle, contentDescription = "Now Playing") },
                                    label = { Text("Player") },
                                    colors = auraNavItemColors(),
                                    modifier = Modifier.testTag("nav_player")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useNavigationRail && !isOnNowPlaying) {
                            NavigationRail(
                                containerColor = ObsidianSurface.copy(alpha = 0.92f),
                                contentColor = TextPrimary,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .statusBarsPadding()
                            ) {
                                val isLib = currentDestination?.hasRoute<LibraryRoute>() == true
                                val isPl = currentDestination?.hasRoute<PlaylistsRoute>() == true ||
                                    currentDestination?.hasRoute<PlaylistDetailRoute>() == true
                                val isDsp = currentDestination?.hasRoute<DspStudioRoute>() == true

                                NavigationRailItem(
                                    selected = isLib,
                                    onClick = {
                                        haptics.lightClick()
                                        navController.navigate(LibraryRoute) {
                                            popUpTo(LibraryRoute) { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = "Library") },
                                    label = { Text("Library") },
                                    colors = auraRailItemColors()
                                )
                                NavigationRailItem(
                                    selected = isPl,
                                    onClick = {
                                        haptics.lightClick()
                                        navController.navigate(PlaylistsRoute) {
                                            popUpTo(LibraryRoute)
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = { Icon(Icons.Rounded.QueueMusic, contentDescription = "Playlists") },
                                    label = { Text("Playlists") },
                                    colors = auraRailItemColors()
                                )
                                NavigationRailItem(
                                    selected = isDsp,
                                    onClick = {
                                        haptics.lightClick()
                                        navController.navigate(DspStudioRoute) {
                                            popUpTo(LibraryRoute)
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = { Icon(Icons.Rounded.GraphicEq, contentDescription = "DSP Studio") },
                                    label = { Text("DSP EQ") },
                                    colors = auraRailItemColors()
                                )
                                NavigationRailItem(
                                    selected = false,
                                    onClick = {
                                        haptics.lightClick()
                                        navController.navigate(NowPlayingRoute) {
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = { Icon(Icons.Rounded.PlayCircle, contentDescription = "Now Playing") },
                                    label = { Text("Player") },
                                    colors = auraRailItemColors()
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            val topClearance = 104.dp
                            val bottomClearance = innerPadding.calculateBottomPadding() + 20.dp

                            NavHost(
                                navController = navController,
                                startDestination = LibraryRoute,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                composable<LibraryRoute> {
                                    LibraryScreen(
                                        tracks = filteredTracks,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        favoriteIds = favoriteIds,
                                        playlists = playlists,
                                        searchQuery = searchQuery,
                                        formatFilter = formatFilter,
                                        libraryTab = libraryTab,
                                        isScanning = isScanning,
                                        hasStoragePermission = hasStoragePermission,
                                        hasRecordAudioPermission = hasRecordAudioPermission,
                                        onRequestStoragePermission = {
                                            storagePermissionLauncher.launch(arrayOf(storagePermission))
                                        },
                                        onRequestRecordAudioPermission = {
                                            recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        },
                                        onImportAudioFiles = {
                                            safImportLauncher.launch(arrayOf("audio/*"))
                                        },
                                        onRescan = { viewModel.rescanLibrary() },
                                        onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                        onFormatFilterChange = { viewModel.setFormatFilter(it) },
                                        onLibraryTabChange = { viewModel.setLibraryTab(it) },
                                        onPlayTrackList = { list, index ->
                                            viewModel.playQueue(list, index)
                                            navController.navigate(NowPlayingRoute) { launchSingleTop = true }
                                        },
                                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                                        onPlayNext = { viewModel.playNext(it) },
                                        onAddTrackToPlaylist = { playlistId, track ->
                                            viewModel.addTrackToPlaylist(playlistId, track)
                                        },
                                        onCreatePlaylistAndAdd = { name, track ->
                                            viewModel.createPlaylistAndAddTrack(name, track)
                                        },
                                        contentTopPadding = topClearance,
                                        contentBottomPadding = bottomClearance
                                    )
                                }

                                composable<PlaylistsRoute> {
                                    PlaylistsScreen(
                                        playlists = playlists,
                                        favoriteTracks = favoriteTracks,
                                        recentTracks = recentTracks,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        favoriteIds = favoriteIds,
                                        onCreatePlaylist = { viewModel.createPlaylist(it) },
                                        onRenamePlaylist = { id, name -> viewModel.renamePlaylist(id, name) },
                                        onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                        onOpenPlaylist = { id ->
                                            navController.navigate(PlaylistDetailRoute(id))
                                        },
                                        onPlayTrackList = { list, index ->
                                            viewModel.playQueue(list, index)
                                            navController.navigate(NowPlayingRoute) { launchSingleTop = true }
                                        },
                                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                                        onPlayNext = { viewModel.playNext(it) },
                                        contentTopPadding = topClearance,
                                        contentBottomPadding = bottomClearance
                                    )
                                }

                                composable<PlaylistDetailRoute> { entry ->
                                    val route = entry.toRoute<PlaylistDetailRoute>()
                                    val playlistName by viewModel.observePlaylistName(route.playlistId)
                                        .collectAsStateWithLifecycle(initialValue = "Playlist")
                                    val playlistTracks by viewModel.observePlaylistTracks(route.playlistId)
                                        .collectAsStateWithLifecycle(initialValue = emptyList())

                                    PlaylistDetailScreen(
                                        playlistName = playlistName ?: "Playlist",
                                        tracks = playlistTracks,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        onBack = { navController.popBackStack() },
                                        onPlayFromIndex = { index ->
                                            viewModel.playQueue(playlistTracks, index)
                                            navController.navigate(NowPlayingRoute) { launchSingleTop = true }
                                        },
                                        onMoveTrack = { from, to ->
                                            viewModel.movePlaylistTrack(route.playlistId, playlistTracks, from, to)
                                        },
                                        onRemoveTrack = { trackId ->
                                            viewModel.removeTrackFromPlaylist(route.playlistId, trackId)
                                        },
                                        contentTopPadding = topClearance,
                                        contentBottomPadding = bottomClearance
                                    )
                                }

                                composable<DspStudioRoute> {
                                    EqualizerScreen(
                                        dspState = dspState,
                                        presets = presets,
                                        onToggleEnabled = { viewModel.setDspEnabled(it) },
                                        onBandChange = { idx, db -> viewModel.setEqBand(idx, db) },
                                        onBassChange = { viewModel.setBassStrength(it) },
                                        onTrebleChange = { viewModel.setTrebleStrength(it) },
                                        onVirtualizerChange = { viewModel.setVirtualizerStrength(it) },
                                        onApplyPreset = { viewModel.applyPreset(it) },
                                        onSavePreset = { viewModel.saveCustomPreset(it) },
                                        onDeletePreset = { viewModel.deleteCustomPreset(it) },
                                        contentTopPadding = topClearance,
                                        contentBottomPadding = bottomClearance
                                    )
                                }

                                composable<NowPlayingRoute>(
                                    enterTransition = { slideInVertically { it / 2 } + fadeIn() },
                                    exitTransition = { slideOutVertically { it / 2 } + fadeOut() }
                                ) {
                                    val activeTrack = playbackState.currentTrack
                                    val isFav = activeTrack?.id?.let { it in favoriteIds } ?: false
                                    NowPlayingScreen(
                                        playbackState = playbackState,
                                        progressFlow = viewModel.playbackProgress,
                                        dspState = dspState,
                                        presets = presets,
                                        snapshot = viewModel.visualizerAnalyzer.snapshot,
                                        frameTick = frameTick,
                                        isFavorite = isFav,
                                        onCollapse = { navController.popBackStack() },
                                        onTogglePlayPause = { viewModel.togglePlayPause() },
                                        onSkipNext = { viewModel.skipNext() },
                                        onSkipPrevious = { viewModel.skipPrevious() },
                                        onSeekTo = { viewModel.seekTo(it) },
                                        onCycleRepeat = { viewModel.cycleRepeatMode() },
                                        onToggleShuffle = { viewModel.toggleShuffle() },
                                        onToggleFavorite = { activeTrack?.let { viewModel.toggleFavorite(it) } },
                                        onJumpToQueueIndex = { viewModel.jumpToQueueIndex(it) },
                                        onRemoveFromQueue = { viewModel.removeFromQueue(it) },
                                        onToggleDspEnabled = { viewModel.setDspEnabled(it) },
                                        onApplyPreset = { viewModel.applyPreset(it) },
                                        onBassChange = { viewModel.setBassStrength(it) },
                                        onTrebleChange = { viewModel.setTrebleStrength(it) },
                                        onVirtualizerChange = { viewModel.setVirtualizerStrength(it) },
                                        contentTopPadding = topClearance
                                    )
                                }
                            }

                            DynamicIslandOverlay(
                                playbackState = playbackState,
                                progressFlow = viewModel.playbackProgress,
                                snapshot = viewModel.visualizerAnalyzer.snapshot,
                                frameTick = frameTick,
                                expanded = islandExpanded,
                                onToggleExpanded = { islandExpanded = !islandExpanded },
                                onTogglePlayPause = { viewModel.togglePlayPause() },
                                onSkipPrevious = { viewModel.skipPrevious() },
                                onSkipNext = { viewModel.skipNext() },
                                onCycleRepeat = { viewModel.cycleRepeatMode() },
                                onOpenNowPlaying = {
                                    navController.navigate(NowPlayingRoute) { launchSingleTop = true }
                                },
                                onOpenDsp = {
                                    navController.navigate(DspStudioRoute) {
                                        popUpTo(LibraryRoute)
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Full-screen Video Opening Splash Screen
            AnimatedVisibility(
                visible = showOpeningSplash,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(420))
            ) {
                OpeningSplashScreen(
                    onFinished = { showOpeningSplash = false },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun auraNavItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = HyperCyan,
    selectedTextColor = TextPrimary,
    indicatorColor = ElectricViolet.copy(alpha = 0.25f),
    unselectedIconColor = TextSecondary,
    unselectedTextColor = TextSecondary
)

@Composable
private fun auraRailItemColors() = NavigationRailItemDefaults.colors(
    selectedIconColor = HyperCyan,
    selectedTextColor = TextPrimary,
    indicatorColor = ElectricViolet.copy(alpha = 0.25f),
    unselectedIconColor = TextSecondary,
    unselectedTextColor = TextSecondary
)
