package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thomaswiebe.jellytune.core.LibraryStore
import com.thomaswiebe.jellytune.core.LoadState
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.data.MediaItem
import com.thomaswiebe.jellytune.player.PlaybackSnapshot
import com.thomaswiebe.jellytune.player.PlaybackSnapshotStore
import com.thomaswiebe.jellytune.player.PlayerController
import com.thomaswiebe.jellytune.ui.components.AlbumCard
import com.thomaswiebe.jellytune.ui.components.AlbumCardWithQueueMenu
import com.thomaswiebe.jellytune.ui.components.LoadingStateView
import com.thomaswiebe.jellytune.ui.components.SectionTitle
import com.thomaswiebe.jellytune.ui.components.StateView
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import com.thomaswiebe.jellytune.util.Fmt
import java.util.Calendar

@Composable
fun HomeScreen(
    onSelectTab: (Int) -> Unit,
    onOpenAlbum: (MediaItem) -> Unit,
    onOpenArtist: (MediaItem) -> Unit,
    onOpenSettings: () -> Unit
) {
    val library = LibraryStore.instance ?: return
    val sessionStore = SessionStore.instance ?: return
    val client = remember { sessionStore.client() }
    val feedback = LocalQueueFeedback.current

    val recentAlbums by library.recentAlbums.collectAsState()
    val recentState by library.recentAlbumsState.collectAsState()
    val refreshError by library.refreshError.collectAsState()
    val session by sessionStore.session.collectAsState()
    val libraries by library.libraries.collectAsState()
    val selectedLibraryID by library.selectedLibraryID.collectAsState()
    val librariesState by library.librariesState.collectAsState()
    val selectedLibrary = libraries.firstOrNull { it.id == selectedLibraryID }
    var showLibraryMenu by remember { mutableStateOf(false) }
    val queue by PlayerController.queue.collectAsState()
    val queueIndex by PlayerController.index.collectAsState()
    val restorable by PlaybackSnapshotStore.restorable.collectAsState()

    LaunchedEffect(Unit) {
        library.loadRecentAlbums()
        // Re-check the age/owner/position of the stored snapshot quietly.
        PlaybackSnapshotStore.revalidate()
    }

    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when (hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(14.dp))

        // Top bar: page title and the library switch + Settings buttons.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Home",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp
            )
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(onClick = { showLibraryMenu = true }) {
                    Icon(
                        Icons.Filled.Layers,
                        contentDescription = "Switch library",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
                DropdownMenu(
                    expanded = showLibraryMenu,
                    onDismissRequest = { showLibraryMenu = false }
                ) {
                    Text(
                        "Switch Library",
                        color = ThemeColors.textTertiary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    if (libraries.isEmpty()) {
                        if (librariesState is LoadState.Failed) {
                            DropdownMenuItem(
                                text = { Text("Couldn't load libraries · Tap to retry") },
                                onClick = {
                                    showLibraryMenu = false
                                    library.loadLibraries()
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("No music libraries found") },
                                onClick = {},
                                enabled = false
                            )
                        }
                    } else {
                        libraries.forEach { item ->
                            val isCurrent = item.id == selectedLibraryID
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        item.name,
                                        color = if (isCurrent) ThemeColors.accentBright else Color.White,
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (isCurrent) Icons.Filled.Check else Icons.Filled.LibraryMusic,
                                        contentDescription = null,
                                        tint = if (isCurrent) ThemeColors.accentBright else ThemeColors.textSecondary
                                    )
                                },
                                onClick = {
                                    showLibraryMenu = false
                                    if (!isCurrent) library.selectLibrary(item.id)
                                }
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .snowflakeGestures(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.AcUnit,
                    contentDescription = if (SnowState.enabled) "Turn off snow" else "Let it snow",
                    tint = if (SnowState.enabled) ThemeColors.accentBright else Color.White.copy(alpha = 0.85f)
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = Color.White.copy(alpha = 0.85f)
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        // Greeting hero
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF482A8B),
                            Color(0xFF1F1555),
                            Color(0xFF16112A)
                        )
                    )
                )
                .padding(horizontal = 22.dp, vertical = 24.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    "$greeting, ${session?.userName ?: "there"}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Here's what's new in ${selectedLibrary?.name ?: "your library"}.",
                    color = Color.White.copy(alpha = 0.68f),
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    session?.let {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Storage,
                                null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                it.displayServerName,
                                color = Color.White.copy(alpha = 0.92f),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        val restoreCandidate = restorable
        if (restoreCandidate != null && queue.getOrNull(queueIndex) == null) {
            Spacer(Modifier.height(16.dp))
            RestoreQueueCard(
                snapshot = restoreCandidate,
                onClick = {
                    if (PlayerController.restoreSavedQueue()) {
                        AppNav.openNowPlaying?.invoke()
                    } else {
                        feedback.show("Couldn't restore the saved queue")
                    }
                }
            )
        }

        Spacer(Modifier.height(24.dp))

        SectionTitle(
            "Recently Added",
            detail = if (recentState == LoadState.Loaded && recentAlbums.isNotEmpty()) {
                "${recentAlbums.size} " + if (recentAlbums.size == 1) "album" else "albums"
            } else null
        )

        Spacer(Modifier.height(14.dp))

        when {
            recentAlbums.isNotEmpty() -> {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(end = 18.dp)
                ) {
                    items(recentAlbums) { album ->
                        AlbumCardWithQueueMenu(
                            album = album,
                            artworkUrl = client?.imageURL(album.artworkItemID, 620) ?: "",
                            modifier = Modifier.width(154.dp),
                            onClick = { onOpenAlbum(album) }
                        )
                    }
                }
            }

            recentState is LoadState.Loading -> LoadingStateView("Loading your library…")

            recentState is LoadState.Failed -> StateView(
                symbol = Icons.Filled.Warning,
                title = "Couldn't Load Your Library",
                message = (recentState as LoadState.Failed).message,
                actionTitle = "Try Again",
                action = { library.loadRecentAlbums(force = true) }
            )

            else -> StateView(
                symbol = Icons.Filled.Album,
                title = "No Albums Yet",
                message = "Add music to your Jellyfin library and refresh to see it here.",
                actionTitle = "Refresh",
                action = { library.loadRecentAlbums(force = true) }
            )
        }

        if (refreshError != null && recentAlbums.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFFF8A3D).copy(alpha = 0.10f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Warning,
                    null,
                    tint = Color(0xFFFFB84D),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    refreshError.orEmpty(),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(26.dp))

        SectionTitle("Browse Your Library")

        Spacer(Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ShortcutTile("Albums", "Full collection", Icons.Filled.Album, listOf(Color(0xFF8552F5), Color(0xFF5A36B0)), Modifier.weight(1f)) {
                    onSelectTab(1)
                }
                ShortcutTile("Artists", "Every artist", Icons.Filled.Person, listOf(Color(0xFFE45BA9), Color(0xFF7C2E80)), Modifier.weight(1f)) {
                    onSelectTab(3)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ShortcutTile("Songs", "All tracks", Icons.Filled.LibraryMusic, listOf(Color(0xFF3B97E8), Color(0xFF1E4D9C)), Modifier.weight(1f)) {
                    onSelectTab(4)
                }
                ShortcutTile("Search", "Find anything", Icons.Filled.Search, listOf(Color(0xFFE88A3D), Color(0xFF8C452E)), Modifier.weight(1f)) {
                    onSelectTab(2)
                }
            }
        }

        Spacer(Modifier.height(26.dp))
    }
}

@Composable
private fun RestoreQueueCard(snapshot: PlaybackSnapshot, onClick: () -> Unit) {
    val item = snapshot.currentItem ?: return
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF3A256E), Color(0xFF1A1430))))
            .border(0.8.dp, ThemeColors.accentBright.copy(alpha = 0.32f), shape)
            .clickable(onClickLabel = "Restore queue", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(ThemeColors.accent.copy(alpha = 0.26f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.History,
                contentDescription = null,
                tint = ThemeColors.accentBright,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Restore queue",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                item.name,
                color = Color.White.copy(alpha = 0.86f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "Paused at ${Fmt.time(snapshot.positionSeconds)} · ${
                    if (snapshot.queue.size == 1) "1 song" else "${snapshot.queue.size} songs"
                }",
                color = ThemeColors.textSecondary,
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(ThemeColors.accent.copy(alpha = 0.88f))
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(2.dp))
            Text(
                "Restore",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(colors)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column {
            Text(
                title,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Text(
                subtitle,
                color = ThemeColors.textSecondary,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}
