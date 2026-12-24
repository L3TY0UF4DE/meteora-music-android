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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thomaswiebe.jellytune.core.LibraryStore
import com.thomaswiebe.jellytune.core.LoadState
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.data.MediaItem
import com.thomaswiebe.jellytune.ui.components.ArtistCard
import com.thomaswiebe.jellytune.ui.components.LoadingStateView
import com.thomaswiebe.jellytune.ui.components.StateView
import com.thomaswiebe.jellytune.ui.theme.ThemeColors

@Composable
fun ArtistsScreen(onOpenArtist: (MediaItem) -> Unit) {
    val library = LibraryStore.instance ?: return
    val client = remember { SessionStore.instance?.client() }

    val artists by library.artists.collectAsState()
    val state by library.artistsState.collectAsState()

    LaunchedEffect(Unit) {
        library.loadArtists()
        library.loadAlbums()
    }

    val counts = library.albumCountsByArtist()

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Person,
                null,
                tint = ThemeColors.accentBright,
                modifier = Modifier.width(18.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                when (state) {
                    LoadState.Loaded ->
                        if (artists.size == 1) "1 artist in your library"
                        else "${artists.size} artists in your library"
                    LoadState.Loading -> "Loading artists…"
                    else -> "Artists in your library"
                },
                color = ThemeColors.textSecondary,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp
            )
        }

        when {
            artists.isNotEmpty() -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 150.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(artists) { artist ->
                    Box(Modifier.clickable { onOpenArtist(artist) }) {
                        ArtistCard(
                            artist = artist,
                            artworkUrl = client?.imageURL(artist.id, 400) ?: "",
                            albumCount = counts[artist.name.lowercase()]
                        )
                    }
                }
            }

            state is LoadState.Loading -> Box(Modifier.fillMaxSize()) {
                LoadingStateView("Fetching your artists…", Modifier.align(Alignment.Center))
            }

            state is LoadState.Failed -> Box(Modifier.fillMaxSize().padding(20.dp)) {
                StateView(
                    symbol = Icons.Filled.Warning,
                    title = "Couldn't Load Artists",
                    message = (state as LoadState.Failed).message,
                    actionTitle = "Try Again",
                    action = { library.loadArtists(force = true) },
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            else -> Box(Modifier.fillMaxSize().padding(20.dp)) {
                StateView(
                    symbol = Icons.Filled.Person,
                    title = "No Artists Yet",
                    message = "Artists appear here once music has been added to your Jellyfin library.",
                    actionTitle = "Refresh",
                    action = { library.loadArtists(force = true) },
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}
