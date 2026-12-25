package com.thomaswiebe.jellytune.core

import android.content.Context
import com.thomaswiebe.jellytune.data.JellyfinClient
import com.thomaswiebe.jellytune.data.JellyfinLibrary
import com.thomaswiebe.jellytune.data.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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
    val userID: String,
    context: Context
) {
    companion object {
        @Volatile
        var instance: LibraryStore? = null
            private set

        fun reset() {
            instance = null
        }

        fun create(client: JellyfinClient, userID: String, context: Context): LibraryStore {
            return LibraryStore(client, userID, context.applicationContext).also { instance = it }
        }
    }

    private val appContext = context.applicationContext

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

    private val _libraries = MutableStateFlow<List<JellyfinLibrary>>(emptyList())
    val libraries: StateFlow<List<JellyfinLibrary>> = _libraries.asStateFlow()

    private val _librariesState = MutableStateFlow<LoadState>(LoadState.Idle)
    val librariesState: StateFlow<LoadState> = _librariesState.asStateFlow()

    private val _selectedLibraryID = MutableStateFlow<String?>(null)
    val selectedLibraryID: StateFlow<String?> = _selectedLibraryID.asStateFlow()

    private val _refreshError = MutableStateFlow<String?>(null)
    val refreshError: StateFlow<String?> = _refreshError.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var libraryGeneration = 0

    init {
        _selectedLibraryID.value = AppSettings.selectedLibrary(appContext, userID, client.baseURL)
    }

    // MARK: Libraries

    /**
     * Loads the account's Jellyfin views and keeps only music libraries. A
     * saved selection wins when it still exists; otherwise the first music
     * library is selected. The tabs should not issue their queries before this
     * has completed (MainScreen gates on [librariesState]).
     */
    fun loadLibraries(force: Boolean = false) = scope.launch {
        if (_librariesState.value is LoadState.Loading) return@launch
        if (_librariesState.value is LoadState.Loaded && !force) return@launch
        _librariesState.value = LoadState.Loading
        runCatching { client.libraries(userID) }
            .onSuccess { views ->
                val musicLibraries = views.filter { it.isMusic }
                _libraries.value = musicLibraries
                _librariesState.value = LoadState.Loaded
                reconcileLibrarySelection(musicLibraries)
            }
            .onFailure { e ->
                _librariesState.value = LoadState.Failed(
                    e.message ?: "Couldn't load your libraries."
                )
            }
    }

    private fun reconcileLibrarySelection(libraries: List<JellyfinLibrary>) {
        val current = _selectedLibraryID.value
        val chosen = libraries.firstOrNull { it.id == current }?.id ?: libraries.firstOrNull()?.id
        if (chosen != current) {
            _selectedLibraryID.value = chosen
            AppSettings.setSelectedLibrary(appContext, userID, client.baseURL, chosen)
            libraryGeneration += 1
            clearCollections()
        }
    }

    /**
     * Switch to another music library. Clears the previous library's snapshot
     * immediately and reloads Home; other tabs load on their next appearance.
     */
    fun selectLibrary(libraryID: String) {
        if (libraryID == _selectedLibraryID.value) return
        if (_libraries.value.none { it.id == libraryID }) return
        _selectedLibraryID.value = libraryID
        AppSettings.setSelectedLibrary(appContext, userID, client.baseURL, libraryID)
        libraryGeneration += 1
        clearCollections()
        loadRecentAlbums(force = true)
    }

    private fun clearCollections() {
        _albums.value = emptyList()
        _recentAlbums.value = emptyList()
        _artists.value = emptyList()
        _songs.value = emptyList()
        _albumsState.value = LoadState.Idle
        _recentAlbumsState.value = LoadState.Idle
        _artistsState.value = LoadState.Idle
        _songsState.value = LoadState.Idle
        _refreshError.value = null
    }

    // MARK: Collections

    fun loadAlbums(force: Boolean = false) = scope.launch {
        if (_albumsState.value is LoadState.Loading) return@launch
        if (_albumsState.value is LoadState.Loaded && !force) return@launch
        val generation = libraryGeneration
        if (force) _refreshError.value = null
        _albumsState.value = LoadState.Loading
        runCatching { client.albums(userID, _selectedLibraryID.value) }
            .onSuccess {
                if (generation != libraryGeneration) return@onSuccess
                _albums.value = it
                _albumsState.value = LoadState.Loaded
            }
            .onFailure { e ->
                if (generation != libraryGeneration) return@onFailure
                handleFailure(e, _albums.value.isNotEmpty()) { _albumsState.value = it }
            }
    }

    fun loadRecentAlbums(force: Boolean = false) = scope.launch {
        if (_recentAlbumsState.value is LoadState.Loading) return@launch
        if (_recentAlbumsState.value is LoadState.Loaded && !force) return@launch
        val generation = libraryGeneration
        _recentAlbumsState.value = LoadState.Loading
        runCatching { client.recentAlbums(userID, libraryID = _selectedLibraryID.value) }
            .onSuccess {
                if (generation != libraryGeneration) return@onSuccess
                _recentAlbums.value = it
                _recentAlbumsState.value = LoadState.Loaded
            }
            .onFailure { e ->
                if (generation != libraryGeneration) return@onFailure
                handleFailure(e, _recentAlbums.value.isNotEmpty()) { _recentAlbumsState.value = it }
            }
    }

    fun loadArtists(force: Boolean = false) = scope.launch {
        if (_artistsState.value is LoadState.Loading) return@launch
        if (_artistsState.value is LoadState.Loaded && !force) return@launch
        val generation = libraryGeneration
        _artistsState.value = LoadState.Loading
        runCatching { client.artists(userID, _selectedLibraryID.value) }
            .onSuccess {
                if (generation != libraryGeneration) return@onSuccess
                _artists.value = it
                _artistsState.value = LoadState.Loaded
            }
            .onFailure { e ->
                if (generation != libraryGeneration) return@onFailure
                handleFailure(e, _artists.value.isNotEmpty()) { _artistsState.value = it }
            }
    }

    fun loadSongs(force: Boolean = false) = scope.launch {
        if (_songsState.value is LoadState.Loading) return@launch
        if (_songsState.value is LoadState.Loaded && !force) return@launch
        val generation = libraryGeneration
        _songsState.value = LoadState.Loading
        runCatching { client.songs(userID, _selectedLibraryID.value) }
            .onSuccess {
                if (generation != libraryGeneration) return@onSuccess
                _songs.value = it.sortedWith(
                    compareBy(String.CASE_INSENSITIVE_ORDER) { song: MediaItem -> song.name }
                        .thenBy { song -> song.id }
                )
                _songsState.value = LoadState.Loaded
            }
            .onFailure { e ->
                if (generation != libraryGeneration) return@onFailure
                handleFailure(e, _songs.value.isNotEmpty()) { _songsState.value = it }
            }
    }

    /**
     * Songs for Shuffle: loads them on first use (or retries after a failure)
     * and waits for whichever songs request is in flight. Returns an empty list
     * when the load failed.
     */
    suspend fun songsForPlayback(): List<MediaItem> {
        if (_songsState.value is LoadState.Loaded) return _songs.value
        if (_songsState.value !is LoadState.Loading) loadSongs()
        _songsState.first { it is LoadState.Loaded || it is LoadState.Failed }
        return _songs.value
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
