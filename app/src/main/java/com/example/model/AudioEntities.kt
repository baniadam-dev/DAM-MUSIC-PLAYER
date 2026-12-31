package com.example.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tracks")
data class Track(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uriString: String,
    val formatTag: String, // "FLAC", "WAV", "ALAC", "AAC", "MP3", "DSD"
    val bitDepth: Int = 16, // 16, 24, 32
    val sampleRate: Int = 44100, // 44100, 48000, 96000, 192000
    val bitrateKbps: Int = 1411,
    val isHiRes: Boolean = false,
    val coverResName: String? = null,
    val customCoverUri: String? = null,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedTimestamp: Long = 0,
    val dateAdded: Long = System.currentTimeMillis()
) {
    val isYouTube: Boolean
        get() = formatTag.equals("YOUTUBE", ignoreCase = true) || youTubeVideoId != null

    val youTubeVideoId: String?
        get() = extractYouTubeIdFromUri(uriString)

    val isStream: Boolean
        get() = !isYouTube && (
            uriString.startsWith("http://", ignoreCase = true) ||
                uriString.startsWith("https://", ignoreCase = true)
            )

    val formattedDuration: String
        get() {
            if (isYouTube && durationMs <= 0L) return "YOUTUBE"
            if (isStream && durationMs <= 0L) return "STREAM"
            val totalSeconds = (durationMs / 1000).coerceAtLeast(0L)
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            return String.format("%02d:%02d", minutes, seconds)
        }

    val audioQualityDescription: String
        get() = when {
            isYouTube -> "YOUTUBE • Pemutar Resmi"
            isStream -> "STREAM ONLINE • $formatTag"
            else -> "$formatTag • ${bitDepth}-bit / ${sampleRate / 1000.0}kHz • $bitrateKbps kbps"
        }

    companion object {
        private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
        private val ALLOWED_YT_HOSTS = setOf(
            "youtube.com",
            "www.youtube.com",
            "m.youtube.com",
            "music.youtube.com",
            "youtu.be",
            "youtube-nocookie.com",
            "www.youtube-nocookie.com"
        )

        fun extractYouTubeIdFromUri(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty() || trimmed.length > 2048 || trimmed.any { it.isWhitespace() || it.code < 0x20 }) {
                return null
            }
            return try {
                val uri = java.net.URI(trimmed)
                val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT)
                if (scheme != "https" && scheme != "http") return null
                val host = uri.host?.lowercase(java.util.Locale.ROOT) ?: return null
                if (host !in ALLOWED_YT_HOSTS) return null

                val candidate = if (host == "youtu.be") {
                    uri.rawPath?.trim('/')?.substringBefore('/')
                } else {
                    val path = uri.rawPath.orEmpty()
                    when {
                        path.startsWith("/watch") -> {
                            uri.rawQuery?.split('&')
                                ?.firstOrNull { it.startsWith("v=") }
                                ?.substringAfter("v=")
                        }
                        path.startsWith("/embed/") -> path.removePrefix("/embed/").substringBefore('/')
                        path.startsWith("/shorts/") -> path.removePrefix("/shorts/").substringBefore('/')
                        path.startsWith("/live/") -> path.removePrefix("/live/").substringBefore('/')
                        else -> null
                    }
                }
                candidate?.takeIf { VIDEO_ID_REGEX.matches(it) }
            } catch (_: Exception) {
                null
            }
        }
    }
}

@Entity(tableName = "playlists")
data class Playlist(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val description: String = "",
    val accentColorHex: String = "#00E5FF",
    val iconName: String = "queue_music",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = Playlist::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Track::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["trackId"])
    ]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: Long,
    val orderIndex: Int = 0
)

data class PlaylistWithTracks(
    val playlist: Playlist,
    val tracks: List<Track>
)
