package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.thomaswiebe.jellytune.core.LibraryStore
import com.thomaswiebe.jellytune.core.LoadState
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.player.PlayerController
import com.thomaswiebe.jellytune.ui.components.ArtworkView
import com.thomaswiebe.jellytune.ui.components.LoadingStateView
import com.thomaswiebe.jellytune.ui.components.MiniPlayerProgressBar
import com.thomaswiebe.jellytune.ui.theme.AppBackground
import com.thomaswiebe.jellytune.ui.theme.ThemeColors

private enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    ALBUMS("Albums", Icons.Filled.Album),
    SEARCH("Search", Icons.Filled.Search),
    ARTISTS("Artists", Icons.Filled.Person),
    SONGS("Songs", Icons.Filled.LibraryMusic)
}

@Composable
fun MainScreen() {
    val navController = rememberNavController()
    val library = LibraryStore.instance
    val sessionStore = SessionStore.instance
    if (library == null || sessionStore == null) return

    val client = remember { sessionStore.client() }
    if (client == null) return

    // Load the server's music libraries before any tab issues its first query,
    // so the persisted/default library is applied from the very first request.
    val librariesState by library.librariesState.collectAsState()
    LaunchedEffect(library) { library.loadLibraries() }
    if (librariesState is LoadState.Idle || librariesState is LoadState.Loading) {
        Box(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            LoadingStateView("Loading your libraries…")
        }
        return
    }

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val showBottomBar = currentRoute == Routes.MAIN

    SideEffect {
        AppNav.openAlbum = { album ->
            AppNav.selectedAlbum = album
            navController.navigate(Routes.ALBUM_DETAIL)
        }
        AppNav.openNowPlaying = {
            navController.navigate(Routes.NOW_PLAYING)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val applySafeInsets = currentRoute != Routes.NOW_PLAYING
        Column(
            Modifier
                .fillMaxSize()
                .then(
                    if (applySafeInsets) Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    else Modifier
                )
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.MAIN,
                modifier = Modifier.weight(1f)
            ) {
                composable(Routes.MAIN) {
                    TabHost(
                        selectedTab = selectedTabIndex,
                        onSelectTab = { selectedTabIndex = it },
                        onOpenAlbum = { album ->
                            AppNav.selectedAlbum = album
                            navController.navigate(Routes.ALBUM_DETAIL)
                        },
                        onOpenArtist = { artist ->
                            AppNav.selectedArtist = artist
                            navController.navigate(Routes.ARTIST_DETAIL)
                        },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenNowPlaying = { navController.navigate(Routes.NOW_PLAYING) }
                    )
                }
                composable(Routes.ALBUM_DETAIL) {
                    DetailScaffold(title = AppNav.selectedAlbum?.name.orEmpty(), onBack = { navController.popBackStack() }) {
                        AlbumDetailScreen()
                    }
                }
                composable(Routes.ARTIST_DETAIL) {
                    DetailScaffold(title = AppNav.selectedArtist?.name.orEmpty(), onBack = { navController.popBackStack() }) {
                        ArtistDetailScreen()
                    }
                }
                composable(Routes.NOW_PLAYING) {
                    NowPlayingScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.SETTINGS) {
                    DetailScaffold(title = "Settings", onBack = { navController.popBackStack() }) {
                        SettingsScreen(onBack = { navController.popBackStack() })
                    }
                }
            }

            if (currentRoute != Routes.NOW_PLAYING) {
                MiniPlayer(onOpen = { navController.navigate(Routes.NOW_PLAYING) })
            }
            if (showBottomBar) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(ThemeColors.surface.copy(alpha = 0.94f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(30.dp))
                        .padding(4.dp)
                ) {
                    Row(Modifier.fillMaxWidth()) {
                        Tab.entries.forEachIndexed { index, tab ->
                            val selected = selectedTabIndex == index
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(
                                        if (selected) ThemeColors.accent.copy(alpha = 0.28f)
                                        else Color.Transparent
                                    )
                                    .clickable { selectedTabIndex = index }
                                    .padding(vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) Color.White else ThemeColors.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    tab.label,
                                    color = if (selected) Color.White else ThemeColors.textSecondary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabHost(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenAlbum: (com.thomaswiebe.jellytune.data.MediaItem) -> Unit,
    onOpenArtist: (com.thomaswiebe.jellytune.data.MediaItem) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNowPlaying: () -> Unit
) {
    when (Tab.entries[selectedTab]) {
        Tab.HOME -> HomeScreen(
            onSelectTab = onSelectTab,
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist,
            onOpenSettings = onOpenSettings
        )
        Tab.ALBUMS -> AlbumsScreen(onOpenAlbum = onOpenAlbum, onOpenSettings = onOpenSettings)
        Tab.SEARCH -> SearchScreen(
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist,
            onOpenSettings = onOpenSettings
        )
        Tab.ARTISTS -> ArtistsScreen(onOpenArtist = onOpenArtist, onOpenSettings = onOpenSettings)
        Tab.SONGS -> SongsScreen(onOpenSettings = onOpenSettings)
    }
}

@Composable
private fun DetailScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Text(
                title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(Modifier.weight(1f)) {
            content()
        }
    }
}

@Composable
private fun MiniPlayer(onOpen: () -> Unit) {
    val queue by PlayerController.queue.collectAsState()
    val index by PlayerController.index.collectAsState()
    val isPlaying by PlayerController.isPlaying.collectAsState()
    val isBuffering by PlayerController.isBuffering.collectAsState()
    val position by PlayerController.position.collectAsState()
    val duration by PlayerController.duration.collectAsState()
    val item = queue.getOrNull(index) ?: return

    val client = SessionStore.instance?.client()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(Color(0xFF2D204A), Color(0xFF141124))
                    )
                )
                .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                .pointerInput(Unit) {
                    // Swipe right -> next track, swipe left -> previous track.
                    // Read on the Initial pass so a drag that starts on the
                    // title or a button still belongs to the whole bar.
                    val threshold = 56.dp.toPx()
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial
                            )
                            var totalX = 0f
                            var totalY = 0f
                            var tracking = true
                            while (tracking) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    tracking = false
                                    break
                                }
                                totalX += change.position.x - change.previousPosition.x
                                totalY += change.position.y - change.previousPosition.y
                                if (!change.pressed) {
                                    if (abs(totalX) >= threshold && abs(totalX) > abs(totalY) * 1.2f) {
                                        if (totalX >= 0f) PlayerController.next()
                                        else PlayerController.previous()
                                    }
                                    tracking = false
                                } else if (abs(totalX) >= threshold) {
                                    // A real swipe, not a tap or press-and-hold.
                                    change.consume()
                                }
                            }
                        }
                    }
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen)
                    .padding(start = 12.dp, end = 5.dp, top = 9.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkView(
                    url = client?.imageURL(item.artworkItemID, 180),
                    modifier = Modifier.size(42.dp),
                    cornerRadius = 10
                )
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        item.name,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.artistLine ?: "Unknown artist",
                        color = Color.White.copy(alpha = 0.56f),
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clickable { PlayerController.togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(17.dp)
                        )
                    } else {
                        Icon(
                            if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clickable(enabled = PlayerController.hasNext) { PlayerController.next() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.SkipNext,
                        contentDescription = "Next track",
                        tint = Color.White.copy(alpha = if (PlayerController.hasNext) 0.88f else 0.28f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            val progress = if (duration > 0) (position / duration).toFloat() else 0f
            MiniPlayerProgressBar(
                progress = progress,
                modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 5.dp)
            )
        }
    }
}
