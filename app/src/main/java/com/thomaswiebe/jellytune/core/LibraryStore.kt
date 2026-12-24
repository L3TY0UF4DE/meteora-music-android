package com.thomaswiebe.jellytune.core

import com.thomaswiebe.jellytune.data.JellyfinClient
import com.thomaswiebe.jellytune.data.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LoadState {
    data object Idle : LoadState
    data object Loading : LoadState
    data object Loaded : LoadState
    data class Failed(val message: String) : LoadState
}

/** Library snapshot shared by all tabs, loaded once per session. */
class LibraryStore(
    private val client: JellyfinClient,
    val userID: String
) {
    companion object {
        @Volatile
        var instance: LibraryStore? = null
            private set

        fun reset() {
            instance = null
        }

        fun create(client: JellyfinClient, userID: String): LibraryStore {
            return LibraryStore(client, userID).also { instance = it }
        }
    }

    private val _albums = MutableStateFlow<List<MediaItem>>(emptyList())
    val albums: StateFlow<List<MediaItem>> = _albums.asStateFlow()

    private val _recentAlbums = MutableStateFlow<List<MediaItem>>(emptyList())
    val recentAlbums: StateFlow<List<MediaItem>> = _recentAlbums.asStateFlow()

    private val _artists = MutableStateFlow<List<MediaItem>>(emptyList())
    val artists: StateFlow<List<MediaItem>> = _artists.asStateFlow()

    private val _songs = MutableStateFlow<List<MediaItem>>(emptyList())
    val songs: StateFlow<List<MediaItem>> = _songs.asStateFlow()

    private val _albumsState = MutableStateFlow<LoadState>(LoadState.Idle)
    val albumsState: StateFlow<LoadState> = _albumsState.asStateFlow()

    private val _recentAlbumsState = MutableStateFlow<LoadState>(LoadState.Idle)
    val recentAlbumsState: StateFlow<LoadState> = _recentAlbumsState.asStateFlow()

    private val _artistsState = MutableStateFlow<LoadState>(LoadState.Idle)
    val artistsState: StateFlow<LoadState> = _artistsState.asStateFlow()

    private val _songsState = MutableStateFlow<LoadState>(LoadState.Idle)
    val songsState: StateFlow<LoadState> = _songsState.asStateFlow()

    private val _refreshError = MutableStateFlow<String?>(null)
    val refreshError: StateFlow<String?> = _refreshError.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun loadAlbums(force: Boolean = false) = scope.launch {
        if (_albumsState.value is LoadState.Loading) return@launch
        if (_albumsState.value is LoadState.Loaded && !force) return@launch
        if (force) _refreshError.value = null
        _albumsState.value = LoadState.Loading
        runCatching { client.albums(userID) }
            .onSuccess {
                _albums.value = it
                _albumsState.value = LoadState.Loaded
            }
            .onFailure { e -> handleFailure(e, _albums.value.isNotEmpty()) { _albumsState.value = it } }
    }

    fun loadRecentAlbums(force: Boolean = false) = scope.launch {
        if (_recentAlbumsState.value is LoadState.Loading) return@launch
        if (_recentAlbumsState.value is LoadState.Loaded && !force) return@launch
        _recentAlbumsState.value = LoadState.Loading
        runCatching { client.recentAlbums(userID) }
            .onSuccess {
                _recentAlbums.value = it
                _recentAlbumsState.value = LoadState.Loaded
            }
            .onFailure { e ->
                handleFailure(e, _recentAlbums.value.isNotEmpty()) { _recentAlbumsState.value = it }
            }
    }

    fun loadArtists(force: Boolean = false) = scope.launch {
        if (_artistsState.value is LoadState.Loading) return@launch
        if (_artistsState.value is LoadState.Loaded && !force) return@launch
        _artistsState.value = LoadState.Loading
        runCatching { client.artists(userID) }
            .onSuccess {
                _artists.value = it
                _artistsState.value = LoadState.Loaded
            }
            .onFailure { e -> handleFailure(e, _artists.value.isNotEmpty()) { _artistsState.value = it } }
    }

    fun loadSongs(force: Boolean = false) = scope.launch {
        if (_songsState.value is LoadState.Loading) return@launch
        if (_songsState.value is LoadState.Loaded && !force) return@launch
        _songsState.value = LoadState.Loading
        runCatching { client.songs(userID) }
            .onSuccess {
                _songs.value = it.sortedWith(
                    compareBy(String.CASE_INSENSITIVE_ORDER) { song: MediaItem -> song.name }
                        .thenBy { song -> song.id }
                )
                _songsState.value = LoadState.Loaded
            }
            .onFailure { e -> handleFailure(e, _songs.value.isNotEmpty()) { _songsState.value = it } }
    }

    suspend fun refreshLoaded() {
        _refreshError.value = null
        coroutineScope {
            val a = async { if (_albumsState.value != LoadState.Idle) loadAlbums(force = true) }
            val r = async { if (_recentAlbumsState.value != LoadState.Idle) loadRecentAlbums(force = true) }
            val ar = async { if (_artistsState.value != LoadState.Idle) loadArtists(force = true) }
            val s = async { if (_songsState.value != LoadState.Idle) loadSongs(force = true) }
            a.await(); r.await(); ar.await(); s.await()
        }
    }

    fun albumCountsByArtist(): Map<String, Int> {
        if (_albumsState.value != LoadState.Loaded) return emptyMap()
        val counts = mutableMapOf<String, Int>()
        for (album in _albums.value) {
            val artist = album.artistLine?.lowercase()?.takeIf { it.isNotEmpty() } ?: continue
            counts[artist] = (counts[artist] ?: 0) + 1
        }
        return counts
    }

    private fun handleFailure(error: Throwable, hasData: Boolean, setState: (LoadState) -> Unit) {
        if (hasData) {
            setState(LoadState.Loaded)
            _refreshError.value = error.message
        } else {
            setState(LoadState.Failed(error.message ?: "Something went wrong."))
        }
    }
}
