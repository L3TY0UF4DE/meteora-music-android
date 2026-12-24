package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thomaswiebe.jellytune.core.LibraryStore
import com.thomaswiebe.jellytune.core.LoadState
import com.thomaswiebe.jellytune.core.AppSettings
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.data.MediaItem
import com.thomaswiebe.jellytune.player.PlayerController
import com.thomaswiebe.jellytune.ui.components.ArtworkView
import com.thomaswiebe.jellytune.ui.components.GlassPillButton
import com.thomaswiebe.jellytune.ui.components.LoadingStateView
import com.thomaswiebe.jellytune.ui.components.PrimaryPillButton
import com.thomaswiebe.jellytune.ui.components.SongDivider
import com.thomaswiebe.jellytune.ui.components.SongListCard
import com.thomaswiebe.jellytune.ui.components.SongRow
import com.thomaswiebe.jellytune.ui.components.StateView
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import com.thomaswiebe.jellytune.util.Fmt

@Composable
fun AlbumDetailScreen() {
    val album = AppNav.selectedAlbum ?: return
    val library = LibraryStore.instance ?: return
    val client = remember { SessionStore.instance?.client() }
    val context = LocalContext.current

    var tracks by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var state by remember { mutableStateOf<LoadState>(LoadState.Idle) }
    val queue by PlayerController.queue.collectAsState()
    val index by PlayerController.index.collectAsState()

    LaunchedEffect(album.id) {
        if (tracks.isNotEmpty()) return@LaunchedEffect
        state = LoadState.Loading
        val userID = SessionStore.instance?.session?.value?.userID
        if (userID == null) {
            state = LoadState.Failed("Your Jellyfin session is no longer available.")
            return@LaunchedEffect
        }
        runCatching { client?.tracks(album.id, userID) ?: emptyList() }
            .onSuccess {
                tracks = it
                state = LoadState.Loaded
            }
            .onFailure { e ->
                state = LoadState.Failed(e.message ?: "Couldn't load tracks.")
            }
    }

    val artworkUrl = client?.imageURL(album.artworkItemID, 900) ?: ""
    val totalDuration = tracks.sumOf { it.duration }
    // Album items from the library list carry no media streams, so fall back
    // to the first track's stats for the hero fidelity pill (like iOS).
    val albumStats = if (!album.stats.isEmpty) album.stats else tracks.firstOrNull()?.stats
    val metaLine = buildList {
        album.productionYear?.let { add(it.toString()) }
        if (tracks.isNotEmpty()) {
            add(if (tracks.size == 1) "1 track" else "${tracks.size} tracks")
            add(Fmt.time(totalDuration))
        }
    }.joinToString(" · ")

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .aspectRatio(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        // Soft brand glow behind the cover — no duplicated
                        // cover art, so the hero reads as a single image.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            ThemeColors.accent.copy(alpha = 0.20f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        ArtworkView(
                            url = artworkUrl,
                            modifier = Modifier
                                .fillMaxWidth(0.80f)
                                .aspectRatio(1f),
                            cornerRadius = 16
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        album.name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        album.artistLine ?: "Unknown artist",
                        color = ThemeColors.accentBright,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (metaLine.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            metaLine,
                            color = ThemeColors.textSecondary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    }
                    if (albumStats != null && !albumStats.isEmpty) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.065f))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = ThemeColors.accentBright,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                albumStats.summary,
                                color = Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrimaryPillButton(
                            "Play",
                            icon = Icons.Filled.PlayArrow,
                            onClick = {
                                playCollection(tracks, shuffled = false) {
                                    if (AppSettings.shouldAutoOpenPlayer(context)) {
                                        AppNav.openNowPlaying?.invoke()
                                    }
                                }
                            }
                        )
                        GlassPillButton(
                            "Shuffle",
                            icon = Icons.Filled.Shuffle,
                            onClick = {
                                playCollection(tracks, shuffled = true) {
                                    if (AppSettings.shouldAutoOpenPlayer(context)) {
                                        AppNav.openNowPlaying?.invoke()
                                    }
                                }
                            }
                        )
                    }
                }
            }

            item(key = "section-title") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Tracks",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                    if (tracks.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${tracks.size}",
                            color = ThemeColors.textTertiary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            when {
                tracks.isNotEmpty() -> item(key = "tracks-card") {
                    SongListCard(
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        tracks.forEachIndexed { trackIndex, track ->
                            SongRow(
                                song = track,
                                artworkUrl = client?.imageURL(track.artworkItemID, 180) ?: "",
                                isCurrent = queue.getOrNull(index)?.id == track.id,
                                showIndex = track.indexNumber ?: (trackIndex + 1),
                                qualitySubtitle = AppSettings.shouldShowAudioDetails(context),
                                onClick = {
                                    if (PlayerController.playFromUser(
                                            tracks,
                                            trackIndex.coerceIn(0, tracks.size - 1)
                                        )
                                    ) {
                                        AppNav.openNowPlaying?.invoke()
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            if (trackIndex < tracks.size - 1) {
                                SongDivider()
                            }
                        }
                    }
                }

                state is LoadState.Loading -> item(key = "loading") {
                    LoadingStateView("Loading tracks…")
                }

                state is LoadState.Failed -> item(key = "failed") {
                    StateView(
                        symbol = Icons.Filled.Warning,
                        title = "Couldn't Load Tracks",
                        message = (state as LoadState.Failed).message,
                        actionTitle = "Try Again",
                        action = {
                            state = LoadState.Idle
                            tracks = emptyList()
                        }
                    )
                }

                else -> item(key = "empty") {
                    StateView(
                        symbol = Icons.Filled.Warning,
                        title = "No Tracks",
                        message = "This album doesn't have any playable tracks on your server."
                    )
                }
            }
        }
    }
}

private fun playCollection(
    tracks: List<MediaItem>,
    shuffled: Boolean,
    startIndex: Int = 0,
    onStart: (() -> Unit)? = null
) {
    if (tracks.isEmpty()) return
    val queue = if (shuffled) tracks.shuffled() else tracks
    PlayerController.playFromUser(queue, startIndex.coerceIn(0, queue.size - 1))
    onStart?.invoke()
}
