package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AudioRepository
import com.example.model.Playlist
import com.example.model.Track
import com.example.player.AudioPlayerEngine
import com.example.player.PlayerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryTab {
    ALL,
    HI_RES,
    YOUTUBE,
    FAVORITES,
    RECENT
}

data class UiNotification(
    val message: String,
    val isError: Boolean = false
)

class MusicPlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    val repository = AudioRepository(database.audioDao())
    val playerEngine = AudioPlayerEngine(application, viewModelScope)

    val playerState: StateFlow<PlayerState> = playerEngine.playerState

    val allTracks: StateFlow<List<Track>> = repository.allTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hiResTracks: StateFlow<List<Track>> = repository.hiResTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteTracks: StateFlow<List<Track>> = repository.favoriteTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayed: StateFlow<List<Track>> = repository.recentlyPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val youTubeTracks: StateFlow<List<Track>> = repository.youTubeTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPlaylists: StateFlow<List<Playlist>> = repository.allPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Selected playlist detail state
    private val _selectedPlaylist = MutableStateFlow<Playlist?>(null)
    val selectedPlaylist: StateFlow<Playlist?> = _selectedPlaylist.asStateFlow()

    private val _selectedPlaylistTracks = MutableStateFlow<List<Track>>(emptyList())
    val selectedPlaylistTracks: StateFlow<List<Track>> = _selectedPlaylistTracks.asStateFlow()

    // Navigation state
    private val _currentScreen = MutableStateFlow("library") // "library", "playlists", "playlist_detail", "about"
    val currentScreen: StateFlow<String> = _currentScreen.asStateFlow()

    // UI sheet & dialog states
    private val _isPlayerSheetExpanded = MutableStateFlow(false)
    val isPlayerSheetExpanded: StateFlow<Boolean> = _isPlayerSheetExpanded.asStateFlow()

    private val _showCreatePlaylistDialog = MutableStateFlow(false)
    val showCreatePlaylistDialog: StateFlow<Boolean> = _showCreatePlaylistDialog.asStateFlow()

    private val _trackToAddToPlaylist = MutableStateFlow<Track?>(null)
    val trackToAddToPlaylist: StateFlow<Track?> = _trackToAddToPlaylist.asStateFlow()

    private val _showEqualizerDialog = MutableStateFlow(false)
    val showEqualizerDialog: StateFlow<Boolean> = _showEqualizerDialog.asStateFlow()

    private val _showTrackDetails = MutableStateFlow<Track?>(null)
    val showTrackDetails: StateFlow<Track?> = _showTrackDetails.asStateFlow()

    private val _showAddYouTubeDialog = MutableStateFlow(false)
    val showAddYouTubeDialog: StateFlow<Boolean> = _showAddYouTubeDialog.asStateFlow()

    private val _isAddingYouTube = MutableStateFlow(false)
    val isAddingYouTube: StateFlow<Boolean> = _isAddingYouTube.asStateFlow()

    private val _activeYouTubeTrack = MutableStateFlow<Track?>(null)
    val activeYouTubeTrack: StateFlow<Track?> = _activeYouTubeTrack.asStateFlow()

    // Theme Mode (Dark, Light, System)
    private val prefs = application.getSharedPreferences("adam_dev_music_prefs", android.content.Context.MODE_PRIVATE)
    private val _themeMode = MutableStateFlow(
        runCatching {
            com.example.ui.theme.AppThemeMode.valueOf(
                prefs.getString("app_theme_mode", com.example.ui.theme.AppThemeMode.DARK.name)
                    ?: com.example.ui.theme.AppThemeMode.DARK.name
            )
        }.getOrDefault(com.example.ui.theme.AppThemeMode.DARK)
    )
    val themeMode: StateFlow<com.example.ui.theme.AppThemeMode> = _themeMode.asStateFlow()

    private val _showThemeDialog = MutableStateFlow(false)
    val showThemeDialog: StateFlow<Boolean> = _showThemeDialog.asStateFlow()

    // Search and tab filter
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTab = MutableStateFlow(LibraryTab.ALL)
    val selectedTab: StateFlow<LibraryTab> = _selectedTab.asStateFlow()

    private val _notification = MutableStateFlow<UiNotification?>(null)
    val notification: StateFlow<UiNotification?> = _notification.asStateFlow()

    init {
        playerEngine.onTrackPlayedCallback = { track ->
            viewModelScope.launch {
                repository.recordTrackPlayed(track.id)
            }
        }

        playerEngine.onErrorCallback = { errorMsg ->
            _notification.value = UiNotification(errorMsg, isError = true)
        }

        playerEngine.onDurationResolvedCallback = { trackId, durationMs ->
            viewModelScope.launch {
                repository.updateTrackDuration(trackId, durationMs)
            }
        }

        playerEngine.onYouTubeTrackRequested = { track ->
            _isPlayerSheetExpanded.value = false
            _activeYouTubeTrack.value = track
            viewModelScope.launch {
                repository.recordTrackPlayed(track.id)
            }
        }

        // Remove any previously bundled demo tracks on startup
        viewModelScope.launch {
            repository.removeDemoTracks(getApplication())
        }
    }

    fun navigateTo(screen: String) {
        _currentScreen.value = screen
    }

    fun openPlaylist(playlist: Playlist) {
        _selectedPlaylist.value = playlist
        _currentScreen.value = "playlist_detail"
        viewModelScope.launch {
            repository.getTracksForPlaylist(playlist.id).collect { tracks ->
                _selectedPlaylistTracks.value = tracks
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedTab(tab: LibraryTab) {
        _selectedTab.value = tab
    }

    fun setPlayerSheetExpanded(expanded: Boolean) {
        _isPlayerSheetExpanded.value = expanded
    }

    fun setShowCreatePlaylistDialog(show: Boolean) {
        _showCreatePlaylistDialog.value = show
    }

    fun openAddToPlaylist(track: Track) {
        _trackToAddToPlaylist.value = track
    }

    fun closeAddToPlaylist() {
        _trackToAddToPlaylist.value = null
    }

    fun setShowEqualizerDialog(show: Boolean) {
        _showEqualizerDialog.value = show
    }

    fun setShowTrackDetails(track: Track?) {
        _showTrackDetails.value = track
    }

    fun setShowThemeDialog(show: Boolean) {
        _showThemeDialog.value = show
    }

    fun setShowAddYouTubeDialog(show: Boolean) {
        _showAddYouTubeDialog.value = show
    }

    fun closeYouTubePlayer() {
        _activeYouTubeTrack.value = null
    }

    fun showErrorMessage(message: String) {
        _notification.value = UiNotification(message, isError = true)
    }

    fun setThemeMode(mode: com.example.ui.theme.AppThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString("app_theme_mode", mode.name).apply()
        _notification.value = UiNotification(
            when (mode) {
                com.example.ui.theme.AppThemeMode.DARK -> "Mode Gelap (Onyx) aktif"
                com.example.ui.theme.AppThemeMode.LIGHT -> "Mode Terang (Studio) aktif"
                com.example.ui.theme.AppThemeMode.SYSTEM -> "Mengikuti tema sistem perangkat"
            }
        )
    }

    fun toggleThemeMode() {
        val next = when (_themeMode.value) {
            com.example.ui.theme.AppThemeMode.DARK -> com.example.ui.theme.AppThemeMode.LIGHT
            com.example.ui.theme.AppThemeMode.LIGHT -> com.example.ui.theme.AppThemeMode.DARK
            com.example.ui.theme.AppThemeMode.SYSTEM -> com.example.ui.theme.AppThemeMode.DARK
        }
        setThemeMode(next)
    }

    fun clearNotification() {
        _notification.value = null
    }

    fun playTrack(track: Track, contextList: List<Track>) {
        if (track.isYouTube) {
            playerEngine.pause()
            _isPlayerSheetExpanded.value = false
            _activeYouTubeTrack.value = track
            viewModelScope.launch {
                repository.recordTrackPlayed(track.id)
            }
        } else {
            _activeYouTubeTrack.value = null
            val index = contextList.indexOfFirst { it.id == track.id }.takeIf { it >= 0 } ?: 0
            playerEngine.setPlaylistAndPlay(contextList, index)
        }
    }

    fun togglePlayPause() = playerEngine.togglePlayPause()

    fun seekTo(positionMs: Long) = playerEngine.seekTo(positionMs)

    fun playNext() = playerEngine.playNext()

    fun playPrevious() = playerEngine.playPrevious()

    fun toggleShuffle() = playerEngine.toggleShuffle()

    fun cycleRepeatMode() = playerEngine.cycleRepeatMode()

    fun setPlaybackSpeed(speed: Float) = playerEngine.setPlaybackSpeed(speed)

    fun setBassBoost(percent: Int) = playerEngine.setBassBoost(percent)

    fun setEqPreset(preset: String) = playerEngine.setEqPreset(preset)

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            repository.toggleFavorite(track)
            val updated = track.copy(isFavorite = !track.isFavorite)
            if (_activeYouTubeTrack.value?.id == track.id) {
                _activeYouTubeTrack.value = updated
            }
        }
    }

    fun createPlaylist(name: String, description: String, colorHex: String, iconName: String) {
        viewModelScope.launch {
            if (name.isBlank()) {
                _notification.value = UiNotification("Nama daftar putar tidak boleh kosong", isError = true)
                return@launch
            }
            val id = repository.createPlaylist(name, description, colorHex, iconName)
            _showCreatePlaylistDialog.value = false
            _notification.value = UiNotification("Daftar putar '$name' berhasil dibuat!")
        }
    }

    fun deletePlaylist(playlist: Playlist) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist)
            if (_selectedPlaylist.value?.id == playlist.id) {
                _selectedPlaylist.value = null
                _currentScreen.value = "playlists"
            }
            _notification.value = UiNotification("Daftar putar '${playlist.name}' dihapus")
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: Long, playlistName: String) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, trackId)
            _trackToAddToPlaylist.value = null
            _notification.value = UiNotification("Lagu ditambahkan ke '$playlistName'")
        }
    }

    fun removeTrackFromCurrentPlaylist(track: Track) {
        val playlist = _selectedPlaylist.value ?: return
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlist.id, track.id)
            _notification.value = UiNotification("Lagu dihapus dari daftar putar")
        }
    }

    fun importAudioFile(uri: Uri) {
        viewModelScope.launch {
            val result = repository.importAudioUri(getApplication(), uri)
            result.onSuccess { track ->
                _notification.value = UiNotification("Berhasil mengimpor: ${track.title} (${track.formatTag})")
            }.onFailure { err ->
                _notification.value = UiNotification("Gagal mengimpor file: ${err.message}", isError = true)
            }
        }
    }

    fun scanDeviceAudio() {
        viewModelScope.launch {
            val count = repository.scanDeviceAudio(getApplication())
            if (count > 0) {
                _notification.value = UiNotification("Berhasil menemukan $count lagu di perangkat!")
            } else {
                _notification.value = UiNotification("Tidak ada file audio baru ditemukan.")
            }
        }
    }

    fun addYouTubeTrack(url: String, title: String, artist: String, playNow: Boolean) {
        if (_isAddingYouTube.value) return
        viewModelScope.launch {
            _isAddingYouTube.value = true
            try {
                val result = repository.addYouTubeTrack(url, title, artist)
                result.onSuccess { track ->
                    _showAddYouTubeDialog.value = false
                    if (playNow) {
                        playTrack(track, listOf(track))
                        _notification.value = UiNotification("Memutar dari YouTube: ${track.title}")
                    } else {
                        _notification.value = UiNotification("Lagu YouTube '${track.title}' disimpan ke pustaka")
                    }
                }.onFailure { err ->
                    _notification.value = UiNotification(
                        err.message ?: "URL YouTube tidak valid.",
                        isError = true
                    )
                }
            } finally {
                _isAddingYouTube.value = false
            }
        }
    }

    fun deleteTrack(track: Track) {
        viewModelScope.launch {
            if (_activeYouTubeTrack.value?.id == track.id) {
                _activeYouTubeTrack.value = null
            }
            playerEngine.stopIfCurrent(track.id)
            repository.deleteTrack(track)
            _notification.value = UiNotification("Lagu '${track.title}' dihapus")
        }
    }

    override fun onCleared() {
        super.onCleared()
        playerEngine.release()
    }
}
