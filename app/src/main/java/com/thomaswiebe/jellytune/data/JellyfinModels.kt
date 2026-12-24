package com.thomaswiebe.jellytune.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// MARK: - Session and auth

@Serializable
data class JellyfinSession(
    val serverURL: String,
    val accessToken: String,
    val userID: String,
    val userName: String,
    val serverName: String,
    val deviceID: String,
    val serverVersion: String? = null
) {
    val displayServerName: String
        get() = serverName.ifEmpty { runCatching { java.net.URI(serverURL).host }.getOrNull() ?: serverURL }
}

@Serializable
data class AuthResponse(
    @SerialName("AccessToken") val accessToken: String,
    @SerialName("ServerId") val serverId: String? = null,
    @SerialName("User") val user: User
) {
    @Serializable
    data class User(
        @SerialName("Id") val id: String,
        @SerialName("Name") val name: String
    )
}

@Serializable
data class PublicServerInfo(
    @SerialName("ServerName") val serverName: String? = null,
    @SerialName("Version") val version: String? = null
)


/// One of the account's Jellyfin views (a library). The music-only app keeps
/// entries whose collectionType is "music".
@Serializable
data class JellyfinLibrary(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("Type") val type: String? = null
) {
    val isMusic: Boolean
        get() = collectionType?.equals("music", ignoreCase = true) == true
}

@Serializable
data class UserViewsResponse(
    @SerialName("Items") val items: List<JellyfinLibrary> = emptyList()
)

// MARK: - Media items

@Serializable
data class MediaItem(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("Type") val type: String? = null,
    @SerialName("Album") val album: String? = null,
    @SerialName("AlbumId") val albumId: String? = null,
    @SerialName("AlbumArtist") val albumArtist: String? = null,
    @SerialName("Artists") val artists: List<String>? = null,
    @SerialName("IndexNumber") val indexNumber: Int? = null,
    @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("ImageTags") val imageTags: Map<String, String>? = null,
    @SerialName("MediaSources") val mediaSources: List<MediaSource>? = null,
    @SerialName("Container") val container: String? = null
) {
    val duration: Double
        get() = (runTimeTicks ?: 0L) / 10_000_000.0

    val isAlbum: Boolean
        get() = (type ?: "").equals("MusicAlbum", ignoreCase = true)

    val primaryImageTag: String?
        get() = imageTags?.get("Primary") ?: imageTags?.get("primary")

    val artistLine: String?
        get() = when {
            !albumArtist.isNullOrEmpty() -> albumArtist
            !artists.isNullOrEmpty() && !artists!!.first().isNullOrEmpty() -> artists!!.first()
            else -> null
        }

    val artistAlbumLine: String?
        get() = listOfNotNull(artistLine, album?.takeIf { it.isNotEmpty() })
            .takeIf { it.isNotEmpty() }?.joinToString(" — ")

    val subtitle: String?
        get() = if (isAlbum) artistLine else album ?: artistLine

    /** Tracks usually inherit the album's artwork id. */
    val artworkItemID: String
        get() = if (primaryImageTag != null) id else (albumId ?: id)

    val audioSource: MediaSource?
        get() = mediaSources?.firstOrNull()

    val audioStream: MediaStream?
        get() = audioSource?.mediaStreams?.firstOrNull { it.isAudio }

    val streamContainer: String?
        get() = AudioStats.preferredContainer(audioSource?.container ?: container)

    val stats: AudioStats
        get() {
            val source = audioSource
            val stream = audioStream
            var bitrate = stream?.bitRate ?: source?.bitrate
            if ((bitrate ?: 0) <= 0 && (source?.size ?: 0L) > 0 && duration > 0) {
                bitrate = (source!!.size!! * 8 / duration).toInt()
            }
            return AudioStats(
                codec = stream?.codec ?: container ?: source?.container,
                bitrate = bitrate,
                sampleRate = stream?.sampleRate,
                bitDepth = stream?.bitDepth,
                channels = stream?.channels,
                container = source?.container ?: container
            )
        }

    fun isByArtist(name: String): Boolean {
        val target = name.trim()
        if (target.isEmpty()) return false
        if (albumArtist?.equals(target, ignoreCase = true) == true) return true
        return artists?.any { it.equals(target, ignoreCase = true) } == true
    }
}

@Serializable
data class MediaSource(
    @SerialName("Id") val id: String? = null,
    @SerialName("Name") val name: String? = null,
    @SerialName("Container") val container: String? = null,
    @SerialName("Bitrate") val bitrate: Int? = null,
    @SerialName("Size") val size: Long? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("MediaStreams") val mediaStreams: List<MediaStream>? = null
)

@Serializable
data class MediaStream(
    @SerialName("Type") val type: String? = null,
    @SerialName("Index") val index: Int? = null,
    @SerialName("Codec") val codec: String? = null,
    @SerialName("BitRate") val bitRate: Int? = null,
    @SerialName("SampleRate") val sampleRate: Int? = null,
    @SerialName("Channels") val channels: Int? = null,
    @SerialName("BitDepth") val bitDepth: Int? = null,
    @SerialName("ChannelLayout") val channelLayout: String? = null,
    @SerialName("DisplayTitle") val displayTitle: String? = null
) {
    val isAudio: Boolean
        get() = (type ?: "").equals("Audio", ignoreCase = true)
}

@Serializable
data class ItemQueryResult(
    @SerialName("Items") val items: List<MediaItem> = emptyList(),
    @SerialName("TotalRecordCount") val totalRecordCount: Int? = null
)

// MARK: - Search

data class SearchResults(
    val artists: List<MediaItem> = emptyList(),
    val albums: List<MediaItem> = emptyList(),
    val songs: List<MediaItem> = emptyList()
) {
    val isEmpty: Boolean
        get() = artists.isEmpty() && albums.isEmpty() && songs.isEmpty()
}

// MARK: - Lyrics

@Serializable
data class JellyfinLyricsResponse(
    @SerialName("Metadata") val metadata: Metadata? = null,
    @SerialName("Lyrics") val lyrics: List<Line>? = null
) {
    @Serializable
    data class Metadata(@SerialName("IsSynced") val isSynced: Boolean? = null)

    @Serializable
    data class Line(
        @SerialName("Text") val text: String? = null,
        @SerialName("Start") val start: Long? = null
    )
}

data class LyricLine(val id: Int, val time: Double, val text: String)

data class LyricsDocument(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val attribution: String
)

sealed interface LyricsResult {
    data class Found(val document: LyricsDocument) : LyricsResult
    data object NotFound : LyricsResult
    data object Failed : LyricsResult
}

// MARK: - Playback reporting payloads (PascalCase, matching Jellyfin)

@Serializable
data class JellyfinPlaybackStartInfo(
    @SerialName("CanSeek") val canSeek: Boolean,
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String?,
    @SerialName("PlaySessionId") val playSessionId: String,
    @SerialName("AudioStreamIndex") val audioStreamIndex: Int?,
    @SerialName("IsPaused") val isPaused: Boolean,
    @SerialName("IsMuted") val isMuted: Boolean,
    @SerialName("PositionTicks") val positionTicks: Long,
    @SerialName("PlayMethod") val playMethod: String,
    @SerialName("RepeatMode") val repeatMode: String,
    @SerialName("PlaybackOrder") val playbackOrder: String
)

@Serializable
data class JellyfinPlaybackProgressInfo(
    @SerialName("CanSeek") val canSeek: Boolean,
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String?,
    @SerialName("PlaySessionId") val playSessionId: String,
    @SerialName("AudioStreamIndex") val audioStreamIndex: Int?,
    @SerialName("IsPaused") val isPaused: Boolean,
    @SerialName("IsMuted") val isMuted: Boolean,
    @SerialName("PositionTicks") val positionTicks: Long,
    @SerialName("PlayMethod") val playMethod: String,
    @SerialName("RepeatMode") val repeatMode: String,
    @SerialName("PlaybackOrder") val playbackOrder: String
)

@Serializable
data class JellyfinPlaybackStopInfo(
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String?,
    @SerialName("PlaySessionId") val playSessionId: String,
    @SerialName("PositionTicks") val positionTicks: Long,
    @SerialName("Failed") val failed: Boolean? = null
)

// MARK: - Audio stats

data class AudioStats(
    val codec: String?,
    val bitrate: Int?,
    val sampleRate: Int?,
    val bitDepth: Int?,
    val channels: Int?,
    val container: String?
) {
    val isEmpty: Boolean
        get() = bitrate == null && sampleRate == null && codec == null

    val bitrateText: String?
        get() {
            val value = bitrate ?: return null
            if (value <= 0) return null
            val kbps = value / 1000.0
            val text = if (kbps < 100) {
                String.format(java.util.Locale.US, "%,.1f kbps", kbps)
            } else {
                String.format(java.util.Locale.US, "%,.0f kbps", kbps)
            }
            return text
        }

    val sampleRateText: String?
        get() {
            val value = sampleRate ?: return null
            if (value <= 0) return null
            val text = String.format(java.util.Locale.US, "%,.2f", value / 1000.0)
            return text.trimEnd('0').trimEnd('.') + " kHz"
        }

    val bitDepthText: String?
        get() = bitDepth?.takeIf { it > 0 }?.let { "$it-bit" }

    val channelsText: String?
        get() = when (channels) {
            1 -> "Mono"
            2 -> "Stereo"
            else -> channels?.takeIf { it > 0 }?.let { "$it channels" }
        }

    val codecText: String?
        get() = codec?.takeIf { it.isNotEmpty() }?.uppercase()

    val containerText: String?
        get() = preferredContainer(container)?.uppercase()

    /** "FLAC · 24-bit · 96 kHz · Stereo · 2,304 kbps" */
    val summary: String
        get() = listOfNotNull(codecText, bitDepthText, sampleRateText, channelsText, bitrateText)
            .joinToString(" · ")

    companion object {
        private val audioFormats = setOf(
            "mp3", "flac", "m4a", "aac", "ogg", "oga", "opus", "wav",
            "alac", "wma", "aiff", "aif", "ape", "wv", "dsf", "webm"
        )

        fun preferredContainer(raw: String?): String? {
            if (raw == null) return null
            val tokens = raw.split(",")
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() && it != "unknown" }
            if (tokens.isEmpty()) return null
            return tokens.firstOrNull { audioFormats.contains(it) } ?: tokens.first()
        }
    }
}
