package com.thomaswiebe.jellytune.data

import com.thomaswiebe.jellytune.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

sealed class JellyfinError(message: String) : Exception(message) {
    data object InvalidServerURL : JellyfinError("That server address doesn't look like a valid URL.")
    data object Unauthorized : JellyfinError("Wrong username or password.")
    data class Http(val status: Int) : JellyfinError("The server returned an error (HTTP $status).")
    data class Decode(val detail: String) : JellyfinError("Couldn't read the server response.")
    data class Network(val detail: String) : JellyfinError(detail)
}

class JellyfinClient(
    val baseURL: String,
    val token: String?,
    val deviceID: String
) {
    companion object {
        const val appName = "Meteora Music"
        val appVersion: String = BuildConfig.VERSION_NAME

        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        private val sharedClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()

        private suspend fun send(request: Request): Pair<String, Int> =
            withContext(Dispatchers.IO) {
                try {
                    sharedClient.newCall(request).execute().use { response ->
                        val body = response.body?.string() ?: ""
                        body to response.code
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    throw JellyfinError.Network(e.message ?: "Couldn't reach the server.")
                }
            }

        suspend fun authenticate(
            serverURL: String,
            username: String,
            password: String,
            deviceID: String
        ): JellyfinSession {
            val base = normalizeServerURL(serverURL)
                ?: throw JellyfinError.InvalidServerURL
            val client = JellyfinClient(base, token = null, deviceID = deviceID)

            val request = Request.Builder()
                .url("$base/Users/AuthenticateByName")
                .header("Authorization", client.authorizationHeader)
                .post(
                    json.encodeToString(
                        AuthPayload(username.trim(), password)
                    ).toRequestBody("application/json".toMediaType())
                )
                .build()

            val (data, status) = send(request)
            if (status == 401 || status == 400) throw JellyfinError.Unauthorized
            if (status !in 200..299) throw JellyfinError.Http(status)

            val auth: AuthResponse = try {
                json.decodeFromString(data)
            } catch (e: Exception) {
                throw JellyfinError.Decode(e.message ?: "auth")
            }

            var serverName = runCatching { java.net.URI(base).host }.getOrNull() ?: ""
            var serverVersion: String? = null
            runCatching { client.serverInfo() }.getOrNull()?.let {
                serverName = it.serverName ?: serverName
                serverVersion = it.version
            }

            return JellyfinSession(
                serverURL = base,
                accessToken = auth.accessToken,
                userID = auth.user.id,
                userName = auth.user.name,
                serverName = serverName,
                deviceID = deviceID,
                serverVersion = serverVersion
            )
        }

        fun normalizeServerURL(raw: String): String? {
            var address = raw.trim()
            if (address.isEmpty()) return null
            if (!address.startsWith("http://") && !address.startsWith("https://")) {
                address = "http://$address"
            }
            while (address.endsWith("/")) address = address.dropLast(1)
            return runCatching {
                val uri = java.net.URI(address)
                if (uri.host == null) null else address
            }.getOrNull()
        }

        @Serializable
        private data class AuthPayload(
            @SerialName("Username") val username: String,
            @SerialName("Pw") val password: String
        )
    }

    private val http = sharedClient

    val authorizationHeader: String
        get() {
            val fields = mutableListOf(
                "Client=\"$appName\"",
                "Device=\"Android\"",
                "DeviceId=\"$deviceID\"",
                "Version=\"$appVersion\""
            )
            if (token != null) fields += "Token=\"$token\""
            return "MediaBrowser " + fields.joinToString(", ")
        }

    // MARK: - Endpoints

    suspend fun serverInfo(): PublicServerInfo =
        get("System/Info/Public")

    /** The user's libraries (Jellyfin "views"). Filter with [JellyfinLibrary.isMusic]. */
    suspend fun libraries(userID: String): List<JellyfinLibrary> =
        get<UserViewsResponse>("Users/$userID/Views").items

    suspend fun albums(userID: String, libraryID: String? = null): List<MediaItem> =
        allItems(userID, "MusicAlbum", "SortName", "ProductionYear,AlbumArtist", libraryID)

    suspend fun recentAlbums(
        userID: String,
        limit: Int = 12,
        libraryID: String? = null
    ): List<MediaItem> {
        val query = mutableListOf(
            "userId" to userID,
            "IncludeItemTypes" to "MusicAlbum",
            "Recursive" to "true",
            "SortBy" to "DateCreated,SortName",
            "SortOrder" to "Descending",
            "Fields" to "ProductionYear,AlbumArtist",
            "ImageTypeLimit" to "1",
            "EnableImageTypes" to "Primary",
            "Limit" to limit.toString()
        )
        if (!libraryID.isNullOrEmpty()) query += "ParentId" to libraryID
        val result: ItemQueryResult = get("Items", query)
        return result.items
    }

    suspend fun artists(userID: String, libraryID: String? = null): List<MediaItem> =
        allItems(userID, "MusicArtist", "SortName", null, libraryID)

    suspend fun songs(userID: String, libraryID: String? = null): List<MediaItem> =
        allItems(userID, "Audio", "SortName", "MediaSources,MediaStreams,AlbumArtist,ProductionYear", libraryID)

    suspend fun tracks(albumID: String, userID: String): List<MediaItem> {
        val result: ItemQueryResult = get(
            "Items",
            listOf(
                "userId" to userID,
                "ParentId" to albumID,
                "IncludeItemTypes" to "Audio",
                "SortBy" to "ParentIndexNumber,IndexNumber,SortName",
                "Fields" to "MediaSources,MediaStreams,RunTimeTicks,AlbumArtist,ProductionYear",
                "ImageTypeLimit" to "1",
                "EnableImageTypes" to "Primary",
                "Limit" to "500"
            )
        )
        return result.items
    }

    /** Jellyfin 10.10+ lyrics endpoint. 404/503 simply means no lyrics. */
    suspend fun lyrics(itemID: String): JellyfinLyricsResponse? {
        return try {
            get("Audio/$itemID/Lyrics")
        } catch (e: JellyfinError.Http) {
            if (e.status == 404 || e.status == 503) null else throw e
        }
    }

    suspend fun search(term: String, userID: String, libraryID: String? = null): SearchResults = coroutineScope {
        val artistsDeferred = async {
            searchItems(term, userID, "MusicArtist", null, 8, libraryID)
        }
        val albumsDeferred = async {
            searchItems(term, userID, "MusicAlbum", "ProductionYear,AlbumArtist", 12, libraryID)
        }
        val songsDeferred = async {
            searchItems(term, userID, "Audio", "MediaSources,MediaStreams,AlbumArtist,ProductionYear", 20, libraryID)
        }
        SearchResults(
            artists = artistsDeferred.await(),
            albums = albumsDeferred.await(),
            songs = songsDeferred.await()
        )
    }

    private suspend fun searchItems(
        term: String,
        userID: String,
        types: String,
        fields: String?,
        limit: Int,
        libraryID: String? = null
    ): List<MediaItem> {
        val query = mutableListOf(
            "userId" to userID,
            "IncludeItemTypes" to types,
            "Recursive" to "true",
            "SearchTerm" to term,
            "SortBy" to "SortName",
            "SortOrder" to "Ascending",
            "ImageTypeLimit" to "1",
            "EnableImageTypes" to "Primary",
            "Limit" to limit.toString()
        )
        if (fields != null) query += "Fields" to fields
        if (!libraryID.isNullOrEmpty()) query += "ParentId" to libraryID
        val result: ItemQueryResult = get("Items", query)
        return result.items
    }

    private suspend fun allItems(
        userID: String,
        types: String,
        sortBy: String,
        fields: String?,
        libraryID: String? = null
    ): List<MediaItem> {
        val pageSize = 500
        val items = mutableListOf<MediaItem>()
        while (true) {
            val query = mutableListOf(
                "userId" to userID,
                "IncludeItemTypes" to types,
                "Recursive" to "true",
                "SortBy" to sortBy,
                "SortOrder" to "Ascending",
                "ImageTypeLimit" to "1",
                "EnableImageTypes" to "Primary",
                "StartIndex" to items.size.toString(),
                "Limit" to pageSize.toString()
            )
            if (fields != null) query += "Fields" to fields
            if (!libraryID.isNullOrEmpty()) query += "ParentId" to libraryID
            val result: ItemQueryResult = get("Items", query)
            if (result.items.isEmpty()) break
            items += result.items
            val total = result.totalRecordCount
            if (total != null) {
                if (items.size >= total) break
            } else if (result.items.size < pageSize) {
                break
            }
        }
        return items
    }

    // MARK: - URL building

    fun imageURL(itemID: String, maxHeight: Int): String {
        val query = mutableListOf("maxHeight=$maxHeight", "quality=85")
        if (token != null) query += "api_key=${URLEncoder.encode(token, "UTF-8")}"
        return "$baseURL/Items/${URLEncoder.encode(itemID, "UTF-8")}/Images/Primary?${query.joinToString("&")}"
    }

    /** Original file, no transcoding — reported stats describe what plays. */
    fun streamURL(item: MediaItem): String {
        var path = "Audio/${URLEncoder.encode(item.id, "UTF-8")}/stream"
        item.streamContainer?.let { path += ".$it" }
        val query = mutableListOf("static=true")
        if (token != null) query += "api_key=${URLEncoder.encode(token, "UTF-8")}"
        return "$baseURL/$path?${query.joinToString("&")}"
    }

    // MARK: - Playback reporting

    suspend fun reportPlaybackStart(info: JellyfinPlaybackStartInfo) {
        post("Sessions/Playing", json.encodeToString(info))
    }

    suspend fun reportPlaybackProgress(info: JellyfinPlaybackProgressInfo) {
        post("Sessions/Playing/Progress", json.encodeToString(info))
    }

    suspend fun reportPlaybackStopped(info: JellyfinPlaybackStopInfo) {
        post("Sessions/Playing/Stopped", json.encodeToString(info))
    }

    // MARK: - Transport

    private suspend fun getRaw(path: String, query: List<Pair<String, String>> = emptyList()): String {
        val url = if (query.isEmpty()) "$baseURL/$path"
        else "$baseURL/$path?" + query.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        val request = Request.Builder()
            .url(url)
            .header("Authorization", authorizationHeader)
            .get()
            .build()
        return decode(send(request))
    }

    private suspend inline fun <reified T : Any> get(path: String, query: List<Pair<String, String>> = emptyList()): T {
        val data = getRaw(path, query)
        return try {
            json.decodeFromString(data)
        } catch (e: Exception) {
            throw JellyfinError.Decode(e.message ?: "decode")
        }
    }

    private suspend fun post(path: String, body: String) {
        val request = Request.Builder()
            .url("$baseURL/$path")
            .header("Authorization", authorizationHeader)
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        val (_, status) = send(request)
        if (status !in 200..299) throw JellyfinError.Http(status)
    }

    private fun decode(pair: Pair<String, Int>): String {
        val (data, status) = pair
        if (status !in 200..299) throw JellyfinError.Http(status)
        return data
    }

}
