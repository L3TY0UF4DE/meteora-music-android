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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thomaswiebe.jellytune.core.LibraryStore
import com.thomaswiebe.jellytune.core.LoadState
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.data.MediaItem
import com.thomaswiebe.jellytune.ui.components.AlbumCard
import com.thomaswiebe.jellytune.ui.components.AlbumCardWithQueueMenu
import com.thomaswiebe.jellytune.ui.components.LoadingStateView
import com.thomaswiebe.jellytune.ui.components.StateView
import com.thomaswiebe.jellytune.ui.theme.ThemeColors

@Composable
fun AlbumsScreen(onOpenAlbum: (MediaItem) -> Unit, onOpenSettings: () -> Unit) {
    val library = LibraryStore.instance ?: return
    val client = remember { SessionStore.instance?.client() }

    val albums by library.albums.collectAsState()
    val state by library.albumsState.collectAsState()
    val (shuffling, shuffle) = rememberLibraryShuffle(library)

    LaunchedEffect(Unit) { library.loadAlbums() }

    Column(Modifier.fillMaxSize()) {
        TabHeader("Albums", onOpenSettings)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Album,
                null,
                tint = ThemeColors.accentBright,
                modifier = Modifier.width(18.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                when (state) {
                    LoadState.Loaded ->
                        if (albums.size == 1) "1 album in your collection"
                        else "${albums.size} albums in your collection"
                    LoadState.Loading -> "Loading albums…"
                    else -> "Your album collection"
                },
                color = ThemeColors.textSecondary,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            ShufflePillButton(loading = shuffling, onClick = shuffle)
        }

        when {
            albums.isNotEmpty() -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 30.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(26.dp)
            ) {
                items(albums) { album ->
                    AlbumCardWithQueueMenu(
                        album = album,
                        artworkUrl = client?.imageURL(album.artworkItemID, 620) ?: "",
                        onClick = { onOpenAlbum(album) }
                    )
                }
            }

            state is LoadState.Loading -> Box(Modifier.fillMaxSize()) {
                LoadingStateView("Loading your album collection…", Modifier.align(Alignment.Center))
            }

            state is LoadState.Failed -> Box(Modifier.fillMaxSize().padding(20.dp)) {
                StateView(
                    symbol = Icons.Filled.Warning,
                    title = "Can't Load Albums",
                    message = (state as LoadState.Failed).message,
                    actionTitle = "Try Again",
                    action = { library.loadAlbums(force = true) },
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            else -> Box(Modifier.fillMaxSize().padding(20.dp)) {
                StateView(
                    symbol = Icons.Filled.Album,
                    title = "No albums yet",
                    message = "This Jellyfin server doesn't have any albums in its music library.",
                    actionTitle = "Refresh",
                    action = { library.loadAlbums(force = true) },
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}
