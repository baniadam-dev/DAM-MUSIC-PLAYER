package com.example.player

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.data.AudioRepository
import com.example.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

data class PlayerState(
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0,
    val durationMs: Long = 0,
    val isShuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val playbackSpeed: Float = 1.0f,
    val eqPresetName: String = "Hi-Fi Studio",
    val bassBoostStrength: Int = 50 // 0 to 100%
)

@OptIn(UnstableApi::class)
class AudioPlayerEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val TAG = "AudioPlayerEngine"

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val httpDataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
        .setUserAgent("DAMMusicPlayer/1.0 (Android; ExoPlayer)")

    private val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    private var exoPlayer: ExoPlayer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var currentAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    private var currentPlaylist: List<Track> = emptyList()
    private var currentIndex: Int = -1
    private var activeTrack: Track? = null
    private var hasReportedPlayForTrack: Boolean = false
    private var hasReportedDurationForTrack: Boolean = false

    private var progressJob: Job? = null
    var onTrackPlayedCallback: ((Track) -> Unit)? = null
    var onErrorCallback: ((String) -> Unit)? = null
    var onDurationResolvedCallback: ((Long, Long) -> Unit)? = null
    var onYouTubeTrackRequested: ((Track) -> Unit)? = null

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = exoPlayer ?: return
            val track = activeTrack ?: return

            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _playerState.value = _playerState.value.copy(
                        isBuffering = true,
                        isPlaying = player.playWhenReady && player.isPlaying
                    )
                }
                Player.STATE_READY -> {
                    val rawDuration = player.duration
                    val resolvedDuration = when {
                        player.isCurrentMediaItemLive -> 0L
                        rawDuration > 0L && rawDuration != C.TIME_UNSET -> rawDuration
                        track.isStream -> 0L
                        else -> track.durationMs
                    }

                    if (track.isStream && resolvedDuration > 0L && track.durationMs <= 0L && !hasReportedDurationForTrack) {
                        hasReportedDurationForTrack = true
                        onDurationResolvedCallback?.invoke(track.id, resolvedDuration)
                    }

                    val updatedTrack = if (track.isStream && resolvedDuration > 0L && track.durationMs <= 0L) {
                        track.copy(durationMs = resolvedDuration).also { activeTrack = it }
                    } else {
                        track
                    }

                    _playerState.value = _playerState.value.copy(
                        currentTrack = updatedTrack,
                        isBuffering = false,
                        isPlaying = player.isPlaying,
                        durationMs = resolvedDuration,
                        currentPositionMs = player.currentPosition.coerceAtLeast(0L)
                    )

                    if (!hasReportedPlayForTrack && player.playWhenReady) {
                        hasReportedPlayForTrack = true
                        onTrackPlayedCallback?.invoke(updatedTrack)
                    }
                }
                Player.STATE_ENDED -> {
                    handleTrackCompletion()
                }
                Player.STATE_IDLE -> {
                    _playerState.value = _playerState.value.copy(
                        isBuffering = false,
                        isPlaying = false
                    )
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playerState.value = _playerState.value.copy(isPlaying = isPlaying)
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != currentAudioSessionId) {
                currentAudioSessionId = audioSessionId
                setupAudioEffects(audioSessionId)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val track = activeTrack
            Log.e(
                TAG,
                "ExoPlayer error: code=${error.errorCodeName} (${error.errorCode}), msg=${error.message}",
                error
            )
            _playerState.value = _playerState.value.copy(
                isPlaying = false,
                isBuffering = false
            )
            onErrorCallback?.invoke(mapPlaybackError(error, track))
        }
    }

    init {
        startProgressTicker()
    }

    private fun ensurePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { player ->
                player.addListener(playerListener)
                player.setPlaybackSpeed(_playerState.value.playbackSpeed)
                exoPlayer = player
                if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    currentAudioSessionId = player.audioSessionId
                    setupAudioEffects(player.audioSessionId)
                }
            }
    }

    fun setPlaylistAndPlay(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        currentPlaylist = if (_playerState.value.isShuffle) {
            val startTrack = tracks.getOrNull(startIndex)
            val shuffled = tracks.shuffled().toMutableList()
            if (startTrack != null) {
                shuffled.remove(startTrack)
                shuffled.add(0, startTrack)
            }
            shuffled
        } else {
            tracks
        }
        val safeIndex = if (_playerState.value.isShuffle) 0 else startIndex.coerceIn(0, currentPlaylist.size - 1)
        currentIndex = safeIndex
        playTrack(currentPlaylist[safeIndex])
    }

    fun playTrack(track: Track) {
        if (track.isYouTube) {
            pause()
            onYouTubeTrackRequested?.invoke(track)
            return
        }
        try {
            hasReportedPlayForTrack = false
            hasReportedDurationForTrack = false
            activeTrack = track

            val mediaItem = buildMediaItem(track).getOrElse { err ->
                exoPlayer?.stop()
                exoPlayer?.clearMediaItems()
                _playerState.value = _playerState.value.copy(
                    currentTrack = track,
                    isPlaying = false,
                    isBuffering = false,
                    currentPositionMs = 0,
                    durationMs = 0
                )
                onErrorCallback?.invoke(err.message ?: "Sumber audio tidak valid.")
                return
            }

            _playerState.value = _playerState.value.copy(
                currentTrack = track,
                isPlaying = false,
                isBuffering = track.isStream,
                currentPositionMs = 0,
                durationMs = track.durationMs
            )

            val player = ensurePlayer()
            player.stop()
            player.clearMediaItems()
            player.setMediaItem(mediaItem)
            player.setPlaybackSpeed(_playerState.value.playbackSpeed)
            player.prepare()
            player.playWhenReady = true
        } catch (e: Exception) {
            Log.e(TAG, "Error preparing track: ${e.message}", e)
            _playerState.value = _playerState.value.copy(isPlaying = false, isBuffering = false)
            val msg = if (track.isStream) {
                "Gagal menghubungkan ke URL stream audio."
            } else {
                "Gagal memuat file audio."
            }
            onErrorCallback?.invoke(msg)
        }
    }

    private fun buildMediaItem(track: Track): Result<MediaItem> {
        return when {
            track.isStream -> {
                val safeUrl = AudioRepository.validateStreamUrl(track.uriString)
                    .getOrElse { return Result.failure(it) }
                val pathLower = runCatching { URI(safeUrl).rawPath.orEmpty().lowercase(Locale.ROOT) }
                    .getOrDefault("")
                val builder = MediaItem.Builder().setUri(Uri.parse(safeUrl))
                when {
                    pathLower.endsWith(".m3u8") -> builder.setMimeType(MimeTypes.APPLICATION_M3U8)
                    pathLower.endsWith(".mpd") -> builder.setMimeType(MimeTypes.APPLICATION_MPD)
                }
                Result.success(builder.build())
            }
            track.uriString.startsWith("content://") -> {
                Result.success(MediaItem.fromUri(Uri.parse(track.uriString)))
            }
            else -> {
                val file = File(track.uriString)
                if (file.exists()) {
                    Result.success(MediaItem.fromUri(Uri.fromFile(file)))
                } else {
                    Log.w(TAG, "File does not exist: ${track.uriString}")
                    Result.failure(IllegalArgumentException("File audio tidak ditemukan di perangkat."))
                }
            }
        }
    }

    private fun mapPlaybackError(error: PlaybackException, track: Track?): String {
        val cause = error.cause
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED ->
                "Koneksi HTTP non-terenkripsi diblokir Android. Gunakan URL stream dengan HTTPS."

            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
                val code = (cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
                when (code) {
                    401, 403 -> "Akses ke URL audio ditolak server (HTTP $code)."
                    404 -> "File atau siaran audio tidak ditemukan di URL tersebut (HTTP 404)."
                    else -> if (code != null) {
                        "Server audio mengembalikan kode error HTTP $code."
                    } else {
                        "Server audio gagal merespons dengan benar."
                    }
                }
            }

            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Gagal terhubung ke server stream. Periksa koneksi internet dan pastikan URL masih aktif."

            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                "File audio tidak ditemukan atau telah dipindahkan."

            PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                "Izin akses file audio berakhir. Silakan impor ulang file tersebut."

            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
                if (track?.isStream == true) {
                    "URL bukan file/stream audio langsung (misalnya halaman web) atau format tidak didukung."
                } else {
                    "Format file audio tidak didukung atau file rusak."
                }

            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
                "Codec audio tidak didukung oleh perangkat ini."

            else ->
                if (track?.isStream == true) {
                    "Gagal memutar stream audio. Pastikan URL langsung mengarah ke file/siaran audio yang aktif."
                } else {
                    "Terjadi kesalahan saat memutar file audio."
                }
        }
    }

    fun stopIfCurrent(trackId: Long) {
        if (_playerState.value.currentTrack?.id == trackId) {
            activeTrack = null
            exoPlayer?.stop()
            exoPlayer?.clearMediaItems()
            _playerState.value = _playerState.value.copy(
                currentTrack = null,
                isPlaying = false,
                isBuffering = false,
                currentPositionMs = 0,
                durationMs = 0
            )
        }
        currentPlaylist = currentPlaylist.filterNot { it.id == trackId }
        if (currentIndex >= currentPlaylist.size) {
            currentIndex = currentPlaylist.lastIndex
        }
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (activeTrack == null) return
        try {
            if (player.playbackState == Player.STATE_IDLE && activeTrack != null) {
                playTrack(activeTrack!!)
                return
            }
            if (player.isPlaying) {
                player.pause()
            } else {
                player.play()
            }
        } catch (e: Exception) {
            Log.e(TAG, "togglePlayPause error: ${e.message}", e)
        }
    }

    fun pause() {
        try {
            exoPlayer?.pause()
        } catch (e: Exception) {
            Log.w(TAG, "pause error: ${e.message}")
        }
    }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val maxDuration = _playerState.value.durationMs
        if (maxDuration <= 0L || player.isCurrentMediaItemLive) return
        try {
            val safePos = positionMs.coerceIn(0L, maxDuration)
            player.seekTo(safePos)
            _playerState.value = _playerState.value.copy(currentPositionMs = safePos)
        } catch (e: Exception) {
            Log.e(TAG, "seekTo error: ${e.message}", e)
        }
    }

    fun playNext() {
        if (currentPlaylist.isEmpty()) return
        val nextIdx = when {
            _playerState.value.repeatMode == RepeatMode.ONE -> currentIndex
            currentIndex + 1 < currentPlaylist.size -> currentIndex + 1
            _playerState.value.repeatMode == RepeatMode.ALL -> 0
            else -> -1
        }
        if (nextIdx in currentPlaylist.indices) {
            currentIndex = nextIdx
            playTrack(currentPlaylist[nextIdx])
        } else {
            exoPlayer?.pause()
            exoPlayer?.seekTo(0)
            _playerState.value = _playerState.value.copy(isPlaying = false, currentPositionMs = 0)
        }
    }

    fun playPrevious() {
        if (currentPlaylist.isEmpty()) return
        val player = exoPlayer
        if (player != null && !player.isCurrentMediaItemLive && player.currentPosition > 3000) {
            seekTo(0)
            return
        }

        val prevIdx = when {
            currentIndex - 1 >= 0 -> currentIndex - 1
            _playerState.value.repeatMode == RepeatMode.ALL -> currentPlaylist.size - 1
            else -> 0
        }
        if (prevIdx in currentPlaylist.indices) {
            currentIndex = prevIdx
            playTrack(currentPlaylist[prevIdx])
        }
    }

    fun toggleShuffle() {
        val newShuffle = !_playerState.value.isShuffle
        _playerState.value = _playerState.value.copy(isShuffle = newShuffle)
        val current = _playerState.value.currentTrack
        if (current != null && currentPlaylist.isNotEmpty() && newShuffle) {
            val list = currentPlaylist.toMutableList()
            list.remove(current)
            list.shuffle()
            list.add(0, current)
            currentPlaylist = list
            currentIndex = 0
        }
    }

    fun cycleRepeatMode() {
        val nextMode = when (_playerState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _playerState.value = _playerState.value.copy(repeatMode = nextMode)
    }

    fun setPlaybackSpeed(speed: Float) {
        _playerState.value = _playerState.value.copy(playbackSpeed = speed)
        try {
            exoPlayer?.setPlaybackSpeed(speed)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to apply speed: ${e.message}")
        }
    }

    fun setBassBoost(strengthPercent: Int) {
        val safe = strengthPercent.coerceIn(0, 100)
        _playerState.value = _playerState.value.copy(bassBoostStrength = safe)
        try {
            bassBoost?.apply {
                enabled = safe > 0
                setStrength((safe * 10).toShort())
            }
        } catch (e: Exception) {
            Log.w(TAG, "BassBoost apply error: ${e.message}")
        }
    }

    fun setEqPreset(presetName: String) {
        _playerState.value = _playerState.value.copy(eqPresetName = presetName)
        applyEqPreset(presetName)
    }

    private fun handleTrackCompletion() {
        when (_playerState.value.repeatMode) {
            RepeatMode.ONE -> {
                exoPlayer?.seekTo(0)
                exoPlayer?.play()
                _playerState.value = _playerState.value.copy(isPlaying = true, currentPositionMs = 0)
            }
            RepeatMode.ALL -> playNext()
            RepeatMode.OFF -> {
                if (currentIndex + 1 < currentPlaylist.size) {
                    playNext()
                } else {
                    _playerState.value = _playerState.value.copy(isPlaying = false, currentPositionMs = 0)
                }
            }
        }
    }

    private fun setupAudioEffects(audioSessionId: Int) {
        releaseAudioEffects()
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        try {
            equalizer = Equalizer(0, audioSessionId).apply {
                enabled = true
            }
            bassBoost = BassBoost(0, audioSessionId).apply {
                enabled = _playerState.value.bassBoostStrength > 0
                setStrength((_playerState.value.bassBoostStrength * 10).toShort())
            }
            applyEqPreset(_playerState.value.eqPresetName)
        } catch (e: Exception) {
            Log.w(TAG, "Audio effects not supported on this device/emulator: ${e.message}")
        }
    }

    private fun applyEqPreset(presetName: String) {
        val eq = equalizer ?: return
        try {
            val numBands = eq.numberOfBands.toInt()
            val minEQ = eq.bandLevelRange[0]
            val maxEQ = eq.bandLevelRange[1]

            val targetLevels: List<Float> = when (presetName) {
                "Hi-Fi Studio" -> listOf(0.15f, 0.05f, 0.0f, 0.1f, 0.2f)
                "Bass Master" -> listOf(0.7f, 0.5f, 0.1f, -0.1f, -0.2f)
                "Vocal Clarity" -> listOf(-0.2f, 0.1f, 0.6f, 0.5f, 0.2f)
                "Electronic" -> listOf(0.5f, 0.3f, -0.1f, 0.2f, 0.6f)
                "Jazz & Akustik" -> listOf(0.2f, 0.1f, 0.3f, 0.2f, 0.4f)
                else -> listOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f) // Flat
            }

            for (i in 0 until numBands) {
                val ratio = targetLevels.getOrElse(i) { 0f }
                val level = if (ratio >= 0) {
                    (maxEQ * ratio).toInt().toShort()
                } else {
                    (abs(minEQ.toInt()) * ratio).toInt().toShort()
                }
                eq.setBandLevel(i.toShort(), level)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error setting EQ bands: ${e.message}")
        }
    }

    private fun releaseAudioEffects() {
        try {
            equalizer?.release()
            equalizer = null
            bassBoost?.release()
            bassBoost = null
        } catch (e: Exception) {
            Log.w(TAG, "releaseAudioEffects error: ${e.message}")
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val player = exoPlayer
                if (player != null && player.playbackState == Player.STATE_READY && player.isPlaying) {
                    try {
                        val currentPos = player.currentPosition.coerceAtLeast(0L)
                        val rawDuration = player.duration
                        val duration = when {
                            player.isCurrentMediaItemLive -> 0L
                            rawDuration > 0L && rawDuration != C.TIME_UNSET -> rawDuration
                            else -> _playerState.value.durationMs
                        }

                        _playerState.value = _playerState.value.copy(
                            currentPositionMs = currentPos,
                            durationMs = duration
                        )
                    } catch (_: Exception) {
                        // ignore state race
                    }
                }
                delay(200)
            }
        }
    }

    fun release() {
        progressJob?.cancel()
        try {
            exoPlayer?.removeListener(playerListener)
            exoPlayer?.release()
            exoPlayer = null
            releaseAudioEffects()
        } catch (e: Exception) {
            Log.e(TAG, "release error: ${e.message}")
        }
    }
}
