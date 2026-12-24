package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thomaswiebe.jellytune.core.LibraryStore
import com.thomaswiebe.jellytune.core.LoadState
import com.thomaswiebe.jellytune.core.AppSettings
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.data.MediaItem
import com.thomaswiebe.jellytune.player.PlayerController
import com.thomaswiebe.jellytune.ui.components.AlbumCard
import com.thomaswiebe.jellytune.ui.components.ArtworkView
import com.thomaswiebe.jellytune.ui.components.LoadingStateView
import com.thomaswiebe.jellytune.ui.components.PrimaryPillButton
import com.thomaswiebe.jellytune.ui.components.SongDivider
import com.thomaswiebe.jellytune.ui.components.SongListCard
import com.thomaswiebe.jellytune.ui.components.SongRow
import com.thomaswiebe.jellytune.ui.components.StateView
import com.thomaswiebe.jellytune.ui.theme.ThemeColors

@Composable
fun ArtistDetailScreen() {
    val artist = AppNav.selectedArtist ?: return
    val library = LibraryStore.instance ?: return
    val client = remember { SessionStore.instance?.client() }
    val context = LocalContext.current

    val albumsAll by library.albums.collectAsState()
    val albumsState by library.albumsState.collectAsState()
    val songsAll by library.songs.collectAsState()
    val songsState by library.songsState.collectAsState()
    val queue by PlayerController.queue.collectAsState()
    val index by PlayerController.index.collectAsState()

    val albums = albumsAll.filter {
        it.artistLine?.equals(artist.name, ignoreCase = true) == true
    }
    val songs = songsAll.filter { it.isByArtist(artist.name) }

    LaunchedEffect(Unit) {
        library.loadAlbums()
        library.loadSongs()
    }

    val isLoading = albums.isEmpty() && songs.isEmpty() &&
        (albumsState is LoadState.Loading || songsState is LoadState.Loading ||
            albumsState is LoadState.Idle || songsState is LoadState.Idle)

    val failedMessage: String? = if (albums.isEmpty() && songs.isEmpty()) {
        when {
            songsState is LoadState.Failed -> (songsState as LoadState.Failed).message
            albumsState is LoadState.Failed -> (albumsState as LoadState.Failed).message
            else -> null
        }
    } else null

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item(key = "hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(170.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(150.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            ThemeColors.accent.copy(alpha = 0.34f),
                                            ThemeColors.accent.copy(alpha = 0.08f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        ArtworkView(
                            url = client?.imageURL(artist.id, 480) ?: "",
                            modifier = Modifier.size(120.dp),
                            cornerRadius = 60,
                            placeholderIcon = Icons.Filled.MusicNote
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        artist.name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 2
                    )
                    if (albums.isNotEmpty() || songs.isNotEmpty()) {
                        Spacer(Modifier.height(5.dp))
                        Text(
                            "${albums.size} ${if (albums.size == 1) "album" else "albums"}" +
                                " · ${songs.size} ${if (songs.size == 1) "song" else "songs"}",
                            color = ThemeColors.textSecondary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    }
                    if (songs.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        PrimaryPillButton(
                            "Play",
                            icon = Icons.Filled.PlayArrow,
                            onClick = {
                                if (PlayerController.playFromUser(songs, 0) &&
                                    AppSettings.shouldAutoOpenPlayer(context)
                                ) {
                                    AppNav.openNowPlaying?.invoke()
                                }
                            }
                        )
                    }
                }
            }

            when {
                isLoading -> item(key = "loading") {
                    LoadingStateView("Loading ${artist.name}…")
                }

                failedMessage != null -> item(key = "failed") {
                    StateView(
                        symbol = Icons.Filled.Warning,
                        title = "Couldn't Load Artist",
                        message = failedMessage,
                        actionTitle = "Try Again",
                        action = {
                            library.loadAlbums(force = true)
                            library.loadSongs(force = true)
                        }
                    )
                }

                else -> {
                    if (albums.isNotEmpty()) {
                        item(key = "albums-title") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Albums",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${albums.size}",
                                    color = ThemeColors.textTertiary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        item(key = "albums") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(horizontal = 20.dp)
                            ) {
                                items(albums) { album ->
                                    Box(
                                        Modifier
                                            .width(150.dp)
                                            .clickable { AppNav.openAlbum?.invoke(album) }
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

                    if (songs.isNotEmpty()) {
                        item(key = "songs-title") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Songs",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${songs.size}",
                                    color = ThemeColors.textTertiary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        item(key = "songs-card") {
                            SongListCard(
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                songs.forEachIndexed { songIndex, song ->
                                    SongRow(
                                        song = song,
                                        artworkUrl = client?.imageURL(song.artworkItemID, 180) ?: "",
                                        isCurrent = queue.getOrNull(index)?.id == song.id,
                                        showIndex = songIndex + 1,
                                        qualitySubtitle = AppSettings.shouldShowAudioDetails(context),
                                        onClick = {
                                            if (PlayerController.playFromUser(songs, songIndex)) {
                                                AppNav.openNowPlaying?.invoke()
                                            }
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                    if (songIndex < songs.size - 1) {
                                        SongDivider()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
