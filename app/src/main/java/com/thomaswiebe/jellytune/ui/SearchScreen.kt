package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.core.LibraryStore
import com.thomaswiebe.jellytune.data.MediaItem
import com.thomaswiebe.jellytune.data.SearchResults
import com.thomaswiebe.jellytune.player.PlayerController
import com.thomaswiebe.jellytune.ui.components.AlbumCard
import com.thomaswiebe.jellytune.ui.components.ArtistCard
import com.thomaswiebe.jellytune.ui.components.LoadingStateView
import com.thomaswiebe.jellytune.ui.components.SectionTitle
import com.thomaswiebe.jellytune.ui.components.SongDivider
import com.thomaswiebe.jellytune.ui.components.SongListCard
import com.thomaswiebe.jellytune.ui.components.SongRow
import com.thomaswiebe.jellytune.ui.components.StateView
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    onOpenAlbum: (MediaItem) -> Unit,
    onOpenArtist: (MediaItem) -> Unit
) {
    val sessionStore = SessionStore.instance ?: return
    val library = LibraryStore.instance ?: return
    val client = remember { sessionStore.client() }
    val selectedLibraryID by library.selectedLibraryID.collectAsState()

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(SearchResults()) }
    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryNonce by remember { mutableIntStateOf(0) }

    val trimmed = query.trim()

    LaunchedEffect(trimmed, retryNonce, selectedLibraryID) {
        if (trimmed.length < 2) {
            results = SearchResults()
            isSearching = false
            hasSearched = false
            errorMessage = null
            return@LaunchedEffect
        }
        val userID = sessionStore.session.value?.userID ?: return@LaunchedEffect
        isSearching = true
        hasSearched = false
        errorMessage = null
        results = SearchResults()
        try {
            delay(280)
            val found = client?.search(trimmed, userID, selectedLibraryID) ?: SearchResults()
            results = found
            hasSearched = true
            isSearching = false
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            errorMessage = e.message
            hasSearched = true
            isSearching = false
        }
    }

    val queue by PlayerController.queue.collectAsState()
    val index by PlayerController.index.collectAsState()

    Column(Modifier.fillMaxSize()) {
        Text(
            "Search",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp)
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            placeholder = { Text("Artists, albums, songs") },
            leadingIcon = {
                Icon(Icons.Filled.Search, null, tint = ThemeColors.accentBright)
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = ThemeColors.accentBright,
                unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
                cursorColor = ThemeColors.accentBright
            )
        )

        when {
            trimmed.length < 2 -> Box(Modifier.fillMaxSize()) {
                StateView(
                    symbol = Icons.Filled.Search,
                    title = "Find your next favorite",
                    message = if (trimmed.isEmpty())
                        "Find artists, albums, and songs on ${
                            sessionStore.session.value?.displayServerName ?: "your server"
                        }."
                    else
                        "Keep typing to search…",
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            isSearching && !hasSearched -> Box(Modifier.fillMaxSize()) {
                LoadingStateView("Searching your library…", Modifier.align(Alignment.Center))
            }

            errorMessage != null -> Box(Modifier.fillMaxSize().padding(20.dp)) {
                StateView(
                    symbol = Icons.Filled.Warning,
                    title = "Search failed",
                    message = errorMessage.orEmpty(),
                    actionTitle = "Try Again",
                    action = { retryNonce++ },
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            hasSearched && results.isEmpty -> Box(Modifier.fillMaxSize().padding(20.dp)) {
                StateView(
                    symbol = Icons.Filled.Search,
                    title = "No results for \u201C$trimmed\u201D",
                    message = "Try a different spelling, or search for another artist, album, or song.",
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            else -> LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                if (results.artists.isNotEmpty()) {
                    item(key = "artists") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitle("Artists", "${results.artists.size}")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(results.artists) { artist ->
                                    Box(
                                        Modifier
                                            .width(140.dp)
                                            .clickable { onOpenArtist(artist) }
                                    ) {
                                        ArtistCard(
                                            artist = artist,
                                            artworkUrl = client?.imageURL(artist.id, 400) ?: "",
                                            albumCount = null
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (results.albums.isNotEmpty()) {
                    item(key = "albums") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitle("Albums", "${results.albums.size}")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                items(results.albums) { album ->
                                    Box(
                                        Modifier
                                            .width(150.dp)
                                            .clickable { onOpenAlbum(album) }
                                    ) {
                                        AlbumCard(
                                            album = album,
                                            artworkUrl = client?.imageURL(album.artworkItemID, 620) ?: ""
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (results.songs.isNotEmpty()) {
                    item(key = "songs") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitle("Songs", "${results.songs.size}")
                            SongListCard {
                                results.songs.forEachIndexed { songIndex, song ->
                                    SongRow(
                                        song = song,
                                        artworkUrl = client?.imageURL(song.artworkItemID, 180) ?: "",
                                        isCurrent = queue.getOrNull(index)?.id == song.id,
                                        onClick = {
                                            if (PlayerController.playFromUser(results.songs, songIndex)) {
                                                AppNav.openNowPlaying?.invoke()
                                            }
                                        },
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                    if (songIndex != results.songs.lastIndex) SongDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
