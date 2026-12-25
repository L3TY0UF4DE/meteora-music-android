package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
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
import com.thomaswiebe.jellytune.player.PlayerController
import com.thomaswiebe.jellytune.ui.components.LoadingStateView
import com.thomaswiebe.jellytune.ui.components.SongDivider
import com.thomaswiebe.jellytune.ui.components.SongRow
import com.thomaswiebe.jellytune.ui.components.StateView
import com.thomaswiebe.jellytune.ui.theme.ThemeColors

@Composable
fun SongsScreen(onOpenSettings: () -> Unit) {
    val library = LibraryStore.instance ?: return
    val client = remember { SessionStore.instance?.client() }

    val songs by library.songs.collectAsState()
    val state by library.songsState.collectAsState()
    val queue by PlayerController.queue.collectAsState()
    val index by PlayerController.index.collectAsState()
    val (shuffling, shuffle) = rememberLibraryShuffle(library)

    LaunchedEffect(Unit) { library.loadSongs() }

    Column(Modifier.fillMaxSize()) {
        TabHeader("Songs", onOpenSettings)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.LibraryMusic,
                null,
                tint = ThemeColors.accentBright,
                modifier = Modifier.width(18.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                when (state) {
                    LoadState.Loaded ->
                        "${songs.size} ${if (songs.size == 1) "song" else "songs"} · sorted by title"
                    LoadState.Loading -> "Loading your songs…"
                    else -> "All songs in your library"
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
            songs.isNotEmpty() -> {
                val sections = songs.groupBy { firstLetter(it.name) }
                    .toSortedMap(letterComparator())

                LazyColumn(
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    sections.forEach { (letter, sectionSongs) ->
                        item(key = "header-$letter") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    letter,
                                    color = ThemeColors.accentBright,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    letterSpacing = 1.2.sp
                                )
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(1.dp)
                                        .background(ThemeColors.hairline)
                                )
                            }
                        }
                        items(sectionSongs, key = { it.id }) { song ->
                            val songIndex = songs.indexOfFirst { it.id == song.id }
                            SongRow(
                                song = song,
                                artworkUrl = client?.imageURL(song.artworkItemID, 180) ?: "",
                                isCurrent = queue.getOrNull(index)?.id == song.id,
                                onClick = {
                                    if (PlayerController.playFromUser(songs, songIndex)) {
                                        AppNav.openNowPlaying?.invoke()
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                            if (songIndex != songs.lastIndex) {
                                SongDivider(modifier = Modifier.padding(horizontal = 20.dp))
                            }
                        }
                    }
                }
            }

            state is LoadState.Loading -> Box(Modifier.fillMaxSize()) {
                LoadingStateView("Loading your songs…", Modifier.align(Alignment.Center))
            }

            state is LoadState.Failed -> Box(Modifier.fillMaxSize().padding(20.dp)) {
                StateView(
                    symbol = Icons.Filled.Warning,
                    title = "Can't Load Songs",
                    message = (state as LoadState.Failed).message,
                    actionTitle = "Try Again",
                    action = { library.loadSongs(force = true) },
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            else -> Box(Modifier.fillMaxSize().padding(20.dp)) {
                StateView(
                    symbol = Icons.Filled.LibraryMusic,
                    title = "No songs yet",
                    message = "No tracks were found in your Jellyfin library.",
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

private fun firstLetter(name: String): String {
    val first = name.trim().firstOrNull() ?: return "#"
    val upper = first.uppercaseChar().toString()
    return if (upper.matches(Regex("^[A-Z]$"))) upper else "#"
}

private fun letterComparator(): Comparator<String> = Comparator { lhs, rhs ->
    when {
        lhs == "#" && rhs != "#" -> 1
        rhs == "#" && lhs != "#" -> -1
        else -> lhs.compareTo(rhs)
    }
}
