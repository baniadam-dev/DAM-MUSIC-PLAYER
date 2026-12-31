package com.example.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import com.example.model.Playlist
import com.example.model.PlaylistTrackCrossRef
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.TimeUnit

class AudioRepository(private val audioDao: AudioDao) {

    private val TAG = "AudioRepository"

    val allTracks: Flow<List<Track>> = audioDao.getAllTracks()
    val hiResTracks: Flow<List<Track>> = audioDao.getHiResTracks()
    val favoriteTracks: Flow<List<Track>> = audioDao.getFavoriteTracks()
    val recentlyPlayed: Flow<List<Track>> = audioDao.getRecentlyPlayedTracks()
    val streamTracks: Flow<List<Track>> = audioDao.getStreamTracks()
    val youTubeTracks: Flow<List<Track>> = audioDao.getYouTubeTracks()
    val allPlaylists: Flow<List<Playlist>> = audioDao.getAllPlaylists()

    private val oEmbedClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    fun getTracksForPlaylist(playlistId: Long): Flow<List<Track>> =
        audioDao.getTracksForPlaylist(playlistId)

    fun getTrackCountForPlaylist(playlistId: Long): Flow<Int> =
        audioDao.getTrackCountForPlaylist(playlistId)

    suspend fun getPlaylistsForTrack(trackId: Long): List<Long> =
        audioDao.getPlaylistsForTrack(trackId)

    suspend fun toggleFavorite(track: Track) = withContext(Dispatchers.IO) {
        audioDao.setFavorite(track.id, !track.isFavorite)
    }

    suspend fun recordTrackPlayed(trackId: Long) = withContext(Dispatchers.IO) {
        audioDao.recordTrackPlayed(trackId, System.currentTimeMillis())
    }

    suspend fun updateTrackDuration(trackId: Long, durationMs: Long) = withContext(Dispatchers.IO) {
        if (durationMs > 0L) {
            audioDao.updateTrackDuration(trackId, durationMs)
        }
    }

    suspend fun deleteTrack(track: Track) = withContext(Dispatchers.IO) {
        audioDao.deleteTrack(track)
    }

    suspend fun createPlaylist(
        name: String,
        description: String = "",
        accentColorHex: String = "#00E5FF",
        iconName: String = "queue_music"
    ): Long = withContext(Dispatchers.IO) {
        val playlist = Playlist(
            name = name.trim(),
            description = description.trim(),
            accentColorHex = accentColorHex,
            iconName = iconName
        )
        audioDao.insertPlaylist(playlist)
    }

    suspend fun updatePlaylist(playlist: Playlist) = withContext(Dispatchers.IO) {
        audioDao.updatePlaylist(playlist)
    }

    suspend fun deletePlaylist(playlist: Playlist) = withContext(Dispatchers.IO) {
        audioDao.deletePlaylist(playlist)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) = withContext(Dispatchers.IO) {
        audioDao.insertPlaylistCrossRef(
            PlaylistTrackCrossRef(
                playlistId = playlistId,
                trackId = trackId,
                orderIndex = System.currentTimeMillis().toInt()
            )
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) = withContext(Dispatchers.IO) {
        audioDao.removeTrackFromPlaylist(playlistId, trackId)
    }

    /**
     * Removes any previously generated demo tracks from the database and internal storage.
     */
    suspend fun removeDemoTracks(context: Context) = withContext(Dispatchers.IO) {
        try {
            audioDao.deleteDemoTracks()
            val audioDir = File(context.filesDir, "audio_tracks")
            if (audioDir.exists()) {
                audioDir.deleteRecursively()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error removing demo tracks: ${e.message}", e)
        }
    }

    /**
     * Imports an external audio file picked by user via SAF.
     */
    suspend fun importAudioUri(context: Context, uri: Uri): Result<Track> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            retriever.setDataSource(context, uri)

            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?: getFileNameFromUri(context, uri) ?: "Lagu Baru"
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: "Artis Tidak Dikenal"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: "Album Kustom"
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val duration = durationStr?.toLongOrNull() ?: 180_000L
            val bitrateStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            val bitrateKbps = (bitrateStr?.toIntOrNull()?.div(1000)) ?: 1411
            val mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: ""

            val format = detectFormat(title, mimeType)
            val isHiResFormat = format in listOf("FLAC", "WAV", "ALAC", "DSD") || bitrateKbps >= 1411

            val track = Track(
                title = title,
                artist = artist,
                album = album,
                durationMs = duration,
                uriString = uri.toString(),
                formatTag = format,
                bitDepth = if (isHiResFormat) 24 else 16,
                sampleRate = if (isHiResFormat) 96000 else 44100,
                bitrateKbps = bitrateKbps,
                isHiRes = isHiResFormat,
                coverResName = null
            )

            val id = audioDao.insertTrack(track)
            Result.success(track.copy(id = id))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import audio uri: ${e.message}", e)
            Result.failure(e)
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Validates and adds an HTTP/HTTPS audio stream URL to the library.
     */
    suspend fun addStreamTrack(
        rawUrl: String,
        titleInput: String,
        artistInput: String
    ): Result<Track> = withContext(Dispatchers.IO) {
        val validated = validateStreamUrl(rawUrl)
        val cleanUrl = validated.getOrElse { return@withContext Result.failure(it) }

        try {
            val parsed = URI(cleanUrl)
            val host = parsed.host?.lowercase(Locale.ROOT).orEmpty()
            val rawPath = parsed.rawPath.orEmpty()
            val lastSegment = rawPath.substringAfterLast('/').takeIf { it.isNotBlank() }?.let { seg ->
                runCatching { URLDecoder.decode(seg, "UTF-8") }.getOrDefault(seg)
            }

            val inferredTitle = lastSegment
                ?.substringBeforeLast('.')
                ?.replace('_', ' ')
                ?.replace('-', ' ')
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: host.ifBlank { "Stream Audio" }

            val title = titleInput.trim().take(120).ifBlank { inferredTitle }
            val artist = artistInput.trim().take(100).ifBlank { host.ifBlank { "Stream Online" } }
            val format = detectStreamFormat(rawPath)
            val isLossless = format in listOf("FLAC", "WAV", "ALAC")

            val track = Track(
                title = title,
                artist = artist,
                album = "Stream Online",
                durationMs = 0L,
                uriString = cleanUrl,
                formatTag = format,
                bitDepth = if (isLossless) 24 else 16,
                sampleRate = if (isLossless) 48000 else 44100,
                bitrateKbps = if (isLossless) 1411 else 128,
                isHiRes = isLossless,
                coverResName = null
            )

            val id = audioDao.insertTrack(track)
            Result.success(track.copy(id = id))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add stream URL: ${e.message}", e)
            Result.failure(IllegalArgumentException("URL audio tidak dapat diproses."))
        }
    }

    private fun detectStreamFormat(path: String): String {
        val lower = path.lowercase(Locale.ROOT)
        return when {
            lower.endsWith(".flac") -> "FLAC"
            lower.endsWith(".wav") -> "WAV"
            lower.endsWith(".alac") || lower.endsWith(".m4a") -> "ALAC"
            lower.endsWith(".aac") -> "AAC"
            lower.endsWith(".ogg") || lower.endsWith(".opus") -> "OGG"
            lower.endsWith(".mp3") -> "MP3"
            lower.endsWith(".m3u8") -> "HLS"
            else -> "STREAM"
        }
    }

    /**
     * Validates a YouTube URL, fetches title/channel from the official public YouTube oEmbed
     * endpoint (using only the validated 11-char video ID), and saves it to the library.
     */
    suspend fun addYouTubeTrack(
        rawUrl: String,
        titleInput: String,
        artistInput: String
    ): Result<Track> = withContext(Dispatchers.IO) {
        val validated = validateYouTubeUrl(rawUrl)
        val (videoId, canonicalUrl) = validated.getOrElse { return@withContext Result.failure(it) }

        val needsLookup = titleInput.isBlank() || artistInput.isBlank()
        val (fetchedTitle, fetchedAuthor) = if (needsLookup) {
            fetchYouTubeOEmbed(videoId)
        } else {
            null to null
        }

        val title = titleInput.trim().take(120)
            .ifBlank { fetchedTitle?.trim()?.take(120).orEmpty() }
            .ifBlank { "Video YouTube ($videoId)" }

        val artist = artistInput.trim().take(100)
            .ifBlank { fetchedAuthor?.trim()?.take(100).orEmpty() }
            .ifBlank { "YouTube" }

        val track = Track(
            title = title,
            artist = artist,
            album = "YouTube",
            durationMs = 0L,
            uriString = canonicalUrl,
            formatTag = "YOUTUBE",
            bitDepth = 16,
            sampleRate = 48000,
            bitrateKbps = 0,
            isHiRes = false,
            coverResName = null
        )

        val id = audioDao.insertTrack(track)
        Result.success(track.copy(id = id))
    }

    private fun fetchYouTubeOEmbed(videoId: String): Pair<String?, String?> {
        // Double-check strict videoId pattern before constructing fixed YouTube oEmbed URL
        if (!Regex("^[A-Za-z0-9_-]{11}$").matches(videoId)) return null to null
        return try {
            val oEmbedUrl =
                "https://www.youtube.com/oembed?url=https%3A%2F%2Fwww.youtube.com%2Fwatch%3Fv%3D$videoId&format=json"
            val request = Request.Builder()
                .url(oEmbedUrl)
                .header("User-Agent", "DAMMusicPlayer/1.0")
                .build()
            oEmbedClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null to null
                val body = response.body?.string() ?: return null to null
                val json = JSONObject(body)
                val title = json.optString("title").takeIf { it.isNotBlank() }
                val author = json.optString("author_name").takeIf { it.isNotBlank() }
                title to author
            }
        } catch (e: Exception) {
            Log.w(TAG, "YouTube oEmbed lookup skipped: ${e.message}")
            null to null
        }
    }

    companion object {
        private const val MAX_STREAM_URL_LENGTH = 2048

        fun validateYouTubeUrl(rawUrl: String): Result<Pair<String, String>> {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) {
                return Result.failure(IllegalArgumentException("Masukkan URL YouTube terlebih dahulu."))
            }
            val videoId = Track.extractYouTubeIdFromUri(trimmed)
                ?: return Result.failure(
                    IllegalArgumentException(
                        "URL YouTube tidak valid. Contoh: https://youtu.be/VIDEO_ID atau https://www.youtube.com/watch?v=VIDEO_ID"
                    )
                )
            val canonicalUrl = "https://www.youtube.com/watch?v=$videoId"
            return Result.success(videoId to canonicalUrl)
        }

        fun validateStreamUrl(rawUrl: String): Result<String> {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) {
                return Result.failure(IllegalArgumentException("Masukkan URL audio terlebih dahulu."))
            }
            if (trimmed.length > MAX_STREAM_URL_LENGTH || trimmed.any { it.isWhitespace() || it.code < 0x20 }) {
                return Result.failure(IllegalArgumentException("URL tidak valid. Pastikan tidak ada spasi atau karakter terlarang."))
            }
            return try {
                val uri = URI(trimmed)
                val scheme = uri.scheme?.lowercase(Locale.ROOT)
                val host = uri.host
                if (scheme != "https" && scheme != "http") {
                    Result.failure(IllegalArgumentException("Hanya protokol https:// atau http:// yang didukung."))
                } else if (host.isNullOrBlank() || !host.contains('.')) {
                    Result.failure(IllegalArgumentException("Nama domain pada URL tidak valid."))
                } else {
                    Result.success(trimmed)
                }
            } catch (_: Exception) {
                Result.failure(IllegalArgumentException("Format URL tidak valid. Contoh: https://contoh.com/lagu.mp3"))
            }
        }
    }

    /**
     * Scans device MediaStore for audio files.
     */
    suspend fun scanDeviceAudio(context: Context): Int = withContext(Dispatchers.IO) {
        var addedCount = 0
        try {
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.MIME_TYPE
            )
            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
            val cursor = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )

            cursor?.use {
                val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)

                while (it.moveToNext()) {
                    val mediaId = it.getLong(idCol)
                    val title = it.getString(titleCol) ?: "Audio Track"
                    val artist = it.getString(artistCol) ?: "Artis"
                    val album = it.getString(albumCol) ?: "Album"
                    val duration = it.getLong(durationCol)
                    val mime = it.getString(mimeCol) ?: ""

                    if (duration > 5000) { // filter out ringtones/notification short sounds
                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            mediaId
                        )
                        val format = detectFormat(title, mime)
                        val isHiRes = format in listOf("FLAC", "WAV", "ALAC")

                        val track = Track(
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = duration,
                            uriString = contentUri.toString(),
                            formatTag = format,
                            bitDepth = if (isHiRes) 24 else 16,
                            sampleRate = if (isHiRes) 96000 else 44100,
                            bitrateKbps = if (isHiRes) 2304 else 320,
                            isHiRes = isHiRes
                        )
                        audioDao.insertTrack(track)
                        addedCount++
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error scanning MediaStore: ${e.message}")
        }
        addedCount
    }

    private fun detectFormat(title: String, mime: String): String {
        val lower = title.lowercase()
        return when {
            lower.endsWith(".flac") || mime.contains("flac") -> "FLAC"
            lower.endsWith(".wav") || mime.contains("wav") -> "WAV"
            lower.endsWith(".alac") -> "ALAC"
            lower.endsWith(".dsd") || lower.endsWith(".dsf") -> "DSD"
            lower.endsWith(".aac") || mime.contains("aac") -> "AAC"
            lower.endsWith(".m4a") -> "ALAC"
            lower.endsWith(".ogg") || mime.contains("ogg") -> "OGG"
            else -> "MP3"
        }
    }

    private fun getFileNameFromUri(context: Context, uri: Uri): String? {
        var name: String? = null
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val index = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index != -1) {
                    name = it.getString(index)
                }
            }
        }
        return name
    }
}
