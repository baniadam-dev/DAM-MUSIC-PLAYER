package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AddYouTubeUrlDialog
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.EqualizerDialog
import com.example.ui.components.FullPlayerSheet
import com.example.ui.components.MiniPlayer
import com.example.ui.components.ThemeSelectionDialog
import com.example.ui.components.TrackDetailDialog
import com.example.ui.components.YouTubePlayerSheet
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.theme.AuraAudioTheme
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.ObsidianBg
import com.example.ui.viewmodel.MusicPlayerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MusicPlayerViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsState()
            AuraAudioTheme(themeMode = themeMode) {
                AuraAudioApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun AuraAudioApp(viewModel: MusicPlayerViewModel) {
    val colors = LocalAppColors.current
    val currentScreen by viewModel.currentScreen.collectAsState()
    val playerState by viewModel.playerState.collectAsState()
    val isPlayerSheetExpanded by viewModel.isPlayerSheetExpanded.collectAsState()
    val showCreatePlaylistDialog by viewModel.showCreatePlaylistDialog.collectAsState()
    val trackToAddToPlaylist by viewModel.trackToAddToPlaylist.collectAsState()
    val showEqualizerDialog by viewModel.showEqualizerDialog.collectAsState()
    val showTrackDetails by viewModel.showTrackDetails.collectAsState()
    val showAddYouTubeDialog by viewModel.showAddYouTubeDialog.collectAsState()
    val isAddingYouTube by viewModel.isAddingYouTube.collectAsState()
    val activeYouTubeTrack by viewModel.activeYouTubeTrack.collectAsState()
    val showThemeDialog by viewModel.showThemeDialog.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val allPlaylists by viewModel.allPlaylists.collectAsState()
    val notification by viewModel.notification.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(notification) {
        notification?.let {
            snackbarHostState.showSnackbar(it.message)
            viewModel.clearNotification()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column(
                modifier = Modifier
                    .background(colors.background)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                // Docked MiniPlayer
                AnimatedVisibility(
                    visible = playerState.currentTrack != null,
                    enter = slideInVertically { it },
                    exit = slideOutVertically { it }
                ) {
                    MiniPlayer(
                        track = playerState.currentTrack,
                        isPlaying = playerState.isPlaying,
                        currentPositionMs = playerState.currentPositionMs,
                        durationMs = playerState.durationMs,
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onPlayNext = { viewModel.playNext() },
                        onClick = { viewModel.setPlayerSheetExpanded(true) },
                        isBuffering = playerState.isBuffering
                    )
                }

                // Standard Material 3 Navigation Bar
                NavigationBar(
                    containerColor = colors.card,
                    tonalElevation = 8.dp
                ) {
                    val activeNav = when (currentScreen) {
                        "playlist_detail" -> "playlists"
                        else -> currentScreen
                    }

                    NavigationBarItem(
                        selected = activeNav == "library",
                        onClick = { viewModel.navigateTo("library") },
                        icon = {
                            Icon(
                                imageVector = if (activeNav == "library") Icons.Default.LibraryMusic else Icons.Outlined.LibraryMusic,
                                contentDescription = "Pustaka"
                            )
                        },
                        label = {
                            Text(
                                text = "Pustaka",
                                fontSize = 11.sp,
                                fontWeight = if (activeNav == "library") FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = if (colors.isDark) ObsidianBg else Color.White,
                            selectedTextColor = colors.primary,
                            indicatorColor = colors.primary,
                            unselectedIconColor = colors.textMuted,
                            unselectedTextColor = colors.textMuted
                        ),
                        modifier = Modifier.testTag("nav_tab_library")
                    )

                    NavigationBarItem(
                        selected = activeNav == "playlists",
                        onClick = { viewModel.navigateTo("playlists") },
                        icon = {
                            Icon(
                                imageVector = if (activeNav == "playlists") Icons.Default.QueueMusic else Icons.Outlined.QueueMusic,
                                contentDescription = "Daftar Putar"
                            )
                        },
                        label = {
                            Text(
                                text = "Daftar Putar",
                                fontSize = 11.sp,
                                fontWeight = if (activeNav == "playlists") FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = if (colors.isDark) ObsidianBg else Color.White,
                            selectedTextColor = colors.primary,
                            indicatorColor = colors.primary,
                            unselectedIconColor = colors.textMuted,
                            unselectedTextColor = colors.textMuted
                        ),
                        modifier = Modifier.testTag("nav_tab_playlists")
                    )

                    NavigationBarItem(
                        selected = false,
                        onClick = { viewModel.setShowEqualizerDialog(true) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "Equalizer"
                            )
                        },
                        label = {
                            Text(
                                text = "Equalizer",
                                fontSize = 11.sp
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            unselectedIconColor = colors.textMuted,
                            unselectedTextColor = colors.textMuted
                        ),
                        modifier = Modifier.testTag("nav_tab_equalizer")
                    )

                    NavigationBarItem(
                        selected = activeNav == "about",
                        onClick = { viewModel.navigateTo("about") },
                        icon = {
                            Icon(
                                imageVector = if (activeNav == "about") Icons.Default.Info else Icons.Outlined.Info,
                                contentDescription = stringResource(id = R.string.about_nav_label)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(id = R.string.about_nav_label),
                                fontSize = 11.sp,
                                fontWeight = if (activeNav == "about") FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = if (colors.isDark) ObsidianBg else Color.White,
                            selectedTextColor = colors.primary,
                            indicatorColor = colors.primary,
                            unselectedIconColor = colors.textMuted,
                            unselectedTextColor = colors.textMuted
                        ),
                        modifier = Modifier.testTag("nav_tab_about")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                "library" -> LibraryScreen(viewModel = viewModel)
                "playlists" -> PlaylistsScreen(viewModel = viewModel)
                "playlist_detail" -> PlaylistDetailScreen(viewModel = viewModel)
                "about" -> AboutScreen(onBack = { viewModel.navigateTo("library") })
                else -> LibraryScreen(viewModel = viewModel)
            }
        }
    }

    // Full Screen Player Sheet
    if (isPlayerSheetExpanded && playerState.currentTrack != null) {
        FullPlayerSheet(
            playerState = playerState,
            onDismiss = { viewModel.setPlayerSheetExpanded(false) },
            onTogglePlayPause = { viewModel.togglePlayPause() },
            onSeekTo = { viewModel.seekTo(it) },
            onPlayNext = { viewModel.playNext() },
            onPlayPrevious = { viewModel.playPrevious() },
            onToggleShuffle = { viewModel.toggleShuffle() },
            onCycleRepeatMode = { viewModel.cycleRepeatMode() },
            onSetPlaybackSpeed = { viewModel.setPlaybackSpeed(it) },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            onOpenAddToPlaylist = { viewModel.openAddToPlaylist(it) },
            onOpenEqualizer = { viewModel.setShowEqualizerDialog(true) },
            onOpenTrackSpecs = { viewModel.setShowTrackDetails(it) }
        )
    }

    // Create Custom Playlist Dialog
    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { viewModel.setShowCreatePlaylistDialog(false) },
            onConfirm = { name, description, colorHex, iconName ->
                viewModel.createPlaylist(name, description, colorHex, iconName)
            }
        )
    }

    // Add To Playlist Dialog
    trackToAddToPlaylist?.let { track ->
        AddToPlaylistDialog(
            track = track,
            playlists = allPlaylists,
            onDismiss = { viewModel.closeAddToPlaylist() },
            onSelectPlaylist = { playlist ->
                viewModel.addTrackToPlaylist(playlist.id, track.id, playlist.name)
            },
            onCreateNewPlaylist = {
                viewModel.closeAddToPlaylist()
                viewModel.setShowCreatePlaylistDialog(true)
            }
        )
    }

    // Equalizer & Audio FX Dialog
    if (showEqualizerDialog) {
        EqualizerDialog(
            currentPreset = playerState.eqPresetName,
            bassBoostStrength = playerState.bassBoostStrength,
            onSelectPreset = { viewModel.setEqPreset(it) },
            onSetBassBoost = { viewModel.setBassBoost(it) },
            onDismiss = { viewModel.setShowEqualizerDialog(false) }
        )
    }

    // Detailed Audiophile Technical Specs Dialog
    showTrackDetails?.let { track ->
        TrackDetailDialog(
            track = track,
            onDismiss = { viewModel.setShowTrackDetails(null) }
        )
    }

    // Add YouTube URL Dialog
    if (showAddYouTubeDialog) {
        AddYouTubeUrlDialog(
            isLoading = isAddingYouTube,
            onDismiss = { viewModel.setShowAddYouTubeDialog(false) },
            onAddYouTube = { url, title, artist, playNow ->
                viewModel.addYouTubeTrack(url, title, artist, playNow)
            }
        )
    }

    // Official YouTube Embedded Player Sheet
    activeYouTubeTrack?.let { ytTrack ->
        YouTubePlayerSheet(
            track = ytTrack,
            onDismiss = { viewModel.closeYouTubePlayer() },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            onOpenAddToPlaylist = { viewModel.openAddToPlaylist(it) },
            onOpenExternalError = { viewModel.showErrorMessage(it) }
        )
    }

    // Theme Selection Dialog (Dark, Light, System)
    if (showThemeDialog) {
        ThemeSelectionDialog(
            currentTheme = themeMode,
            onSelectTheme = { mode ->
                viewModel.setThemeMode(mode)
                viewModel.setShowThemeDialog(false)
            },
            onDismiss = { viewModel.setShowThemeDialog(false) }
        )
    }
}
