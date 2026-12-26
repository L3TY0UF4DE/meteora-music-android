package com.thomaswiebe.jellytune.ui

import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.sp
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.core.AppSettings
import com.thomaswiebe.jellytune.data.LyricsCache
import com.thomaswiebe.jellytune.data.LyricsDocument
import com.thomaswiebe.jellytune.data.LyricsResult
import com.thomaswiebe.jellytune.data.MediaItem
import com.thomaswiebe.jellytune.player.PlayerController
import com.thomaswiebe.jellytune.ui.components.AmbientArtwork
import com.thomaswiebe.jellytune.ui.components.ArtworkView
import com.thomaswiebe.jellytune.ui.components.AudioQualityCard
import com.thomaswiebe.jellytune.ui.components.GlassPillButton
import com.thomaswiebe.jellytune.ui.components.PlaybackErrorBanner
import com.thomaswiebe.jellytune.ui.components.PrimaryPillButton
import com.thomaswiebe.jellytune.ui.components.StateView
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import com.thomaswiebe.jellytune.util.Fmt
import kotlin.math.max
import kotlin.math.min

@Composable
fun NowPlayingScreen(onBack: () -> Unit) {
    val queue by PlayerController.queue.collectAsState()
    val index by PlayerController.index.collectAsState()
    val isPlaying by PlayerController.isPlaying.collectAsState()
    val isBuffering by PlayerController.isBuffering.collectAsState()
    val position by PlayerController.position.collectAsState()
    val duration by PlayerController.duration.collectAsState()
    val errorMessage by PlayerController.errorMessage.collectAsState()

    val track = queue.getOrNull(index)
    val client = remember { SessionStore.instance?.client() }

    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var lyricsSubtitle by remember { mutableStateOf<String?>(null) }

    if (track == null) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                TopBar(showLyrics = false, lyricsSubtitle = null, onBack = onBack)
                Box(Modifier.weight(1f)) {
                    StateView(
                        symbol = Icons.Filled.FormatQuote,
                        title = "Nothing Playing",
                        message = "Pick a track from your library to start listening.",
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }
        return
    }

    Box(Modifier.fillMaxSize()) {
        // Ambient backdrop: low-res cover blown up under a dark gradient.
        AmbientArtwork(
            url = client?.imageURL(track.artworkItemID, 128) ?: "",
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.0f),
                            Color.Black.copy(alpha = 0.16f),
                            Color.Black.copy(alpha = 0.42f),
                            Color.Black.copy(alpha = 0.60f)
                        )
                    )
                )
        )

        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            TopBar(
                showLyrics = showLyrics,
                lyricsSubtitle = lyricsSubtitle,
                onBack = onBack,
                onOpenQueue = { showQueue = true }
            )

            if (showLyrics) {
                LyricsLayout(
                    track = track,
                    client = client,
                    onLyricsSubtitle = { lyricsSubtitle = it },
                    modifier = Modifier.weight(1f)
                )
                Scrubber(
                    position = position,
                    duration = duration,
                    onSeek = { PlayerController.seek(it) }
                )
                Transport(
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    showLyrics = showLyrics,
                    onToggleLyrics = { showLyrics = !showLyrics },
                    onPrev = { PlayerController.previous() },
                    onNext = { PlayerController.next() },
                    onPlayPause = { PlayerController.togglePlayPause() }
                )
                Spacer(Modifier.height(8.dp))
                VolumeControl()
                Spacer(Modifier.height(14.dp))
            } else {
                PlayerLayout(
                    track = track,
                    client = client,
                    position = position,
                    duration = duration,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    showLyrics = showLyrics,
                    errorMessage = errorMessage,
                    onToggleLyrics = { showLyrics = !showLyrics },
                    onPrev = { PlayerController.previous() },
                    onNext = { PlayerController.next() },
                    onPlayPause = { PlayerController.togglePlayPause() },
                    onSeek = { PlayerController.seek(it) }
                )
            }
        }
    }

    if (showQueue) {
        QueueSheet(
            queue = queue,
            currentIndex = index,
            onDismiss = { showQueue = false }
        )
    }
}

@Composable
private fun TopBar(
    showLyrics: Boolean,
    lyricsSubtitle: String?,
    onBack: () -> Unit,
    onOpenQueue: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.11f))
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = "Back",
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (showLyrics) "LYRICS" else "NOW PLAYING",
                color = Color.White.copy(alpha = 0.62f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp,
                letterSpacing = 1.5.sp
            )
            if (showLyrics && lyricsSubtitle != null) {
                Text(
                    lyricsSubtitle,
                    color = Color.White.copy(alpha = 0.42f),
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.5.sp
                )
            }
        }
        Spacer(Modifier.weight(1f))
        if (onOpenQueue != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.11f))
                    .clickable(onClick = onOpenQueue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.QueueMusic,
                    contentDescription = "View queue",
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Spacer(Modifier.width(40.dp))
        }
    }
}

@Composable
private fun PlayerLayout(
    track: MediaItem,
    client: com.thomaswiebe.jellytune.data.JellyfinClient?,
    position: Double,
    duration: Double,
    isPlaying: Boolean,
    isBuffering: Boolean,
    showLyrics: Boolean,
    errorMessage: String?,
    onToggleLyrics: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Double) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(0.10f))
        ArtworkView(
            url = client?.imageURL(track.artworkItemID, 1200) ?: "",
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .aspectRatio(1f),
            cornerRadius = 22
        )
        Spacer(Modifier.weight(0.16f))
        Column(Modifier.fillMaxWidth()) {
            Text(
                track.name,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                listOfNotNull(track.artistLine, track.album)
                    .joinToString(" • ").ifEmpty { "Unknown artist" },
                color = Color.White.copy(alpha = 0.62f),
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.weight(0.10f))
        Scrubber(position = position, duration = duration, onSeek = onSeek)
        Spacer(Modifier.weight(0.08f))
        if (errorMessage != null) {
            PlaybackErrorBanner(
                message = errorMessage,
                onRetry = { PlayerController.retryCurrentTrack() },
                onDismiss = { PlayerController.dismissError() }
            )
        } else {
            AudioQualityCard(track.stats)
        }
        Spacer(Modifier.weight(0.10f))
        Transport(
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            showLyrics = showLyrics,
            onToggleLyrics = onToggleLyrics,
            onPrev = onPrev,
            onNext = onNext,
            onPlayPause = onPlayPause
        )
        Spacer(Modifier.height(8.dp))
        VolumeControl()
        Spacer(Modifier.weight(0.05f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Scrubber(
    position: Double,
    duration: Double,
    onSeek: (Double) -> Unit
) {
    var scrubTime by remember { mutableStateOf(0.0) }
    var isScrubbing by remember { mutableStateOf(false) }
    val displayed = if (isScrubbing) scrubTime else min(position, max(duration, 0.0))
    val sliderMax = max(duration, 1.0)
    val interactionSource = remember { MutableInteractionSource() }
    val sliderColors = SliderDefaults.colors(
        thumbColor = Color.White,
        activeTrackColor = Color.White,
        inactiveTrackColor = Color.White.copy(alpha = 0.22f)
    )

    Column(Modifier.fillMaxWidth()) {
        Slider(
            value = (if (isScrubbing) scrubTime else min(position, sliderMax)).toFloat(),
            onValueChange = { scrubTime = it.toDouble() },
            onValueChangeFinished = {
                onSeek(scrubTime)
                isScrubbing = false
            },
            valueRange = 0f..sliderMax.toFloat(),
            enabled = duration > 0,
            colors = sliderColors,
            interactionSource = interactionSource,
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    colors = sliderColors,
                    enabled = duration > 0,
                    modifier = Modifier.height(10.dp)
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth()) {
            Text(
                Fmt.time(displayed),
                color = Color.White.copy(alpha = 0.56f),
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp
            )
            Spacer(Modifier.weight(1f))
            Text(
                "-" + Fmt.time(max(duration - displayed, 0.0)),
                color = Color.White.copy(alpha = 0.56f),
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun Transport(
    isPlaying: Boolean,
    isBuffering: Boolean,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPlayPause: () -> Unit
) {
    val alwaysCircle = AppSettings.useCirclePlayPauseButton(LocalContext.current)
    val playButtonCornerRadius by animateDpAsState(
        targetValue = if (isPlaying || alwaysCircle) 36.dp else 16.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "playPauseCornerRadius"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left zone ends at the play button, so the play button is the exact
        // center of the row regardless of the lyrics button on the right.
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SnowToggleButton(size = 44.dp)
            IconButtonCircle(
                size = 44.dp,
                icon = { Icon(Icons.Filled.SkipPrevious, "Previous track", tint = Color.White) },
                enabled = PlayerController.hasPrevious,
                onClick = onPrev
            )
        }
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(playButtonCornerRadius))
                .background(Color.White)
                .clickable(onClick = onPlayPause),
            contentAlignment = Alignment.Center
        ) {
            if (isBuffering) {
                CircularProgressIndicator(
                    color = Color.Black,
                    strokeWidth = 3.dp,
                    modifier = Modifier
                        .size(26.dp)
                        .semantics { contentDescription = "Buffering" }
                )
            } else {
                Icon(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.Black,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        val lyricsCircle = if (showLyrics) {
            Modifier.background(Brush.linearGradient(ThemeColors.accentGradient))
        } else {
            Modifier.background(Color.White.copy(alpha = 0.10f))
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.Start),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButtonCircle(
                size = 44.dp,
                icon = { Icon(Icons.Filled.SkipNext, "Next track", tint = Color.White) },
                enabled = PlayerController.hasNext,
                onClick = onNext
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .then(lyricsCircle)
                    .clickable(onClick = onToggleLyrics),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.FormatQuote,
                    contentDescription = if (showLyrics) "Hide lyrics" else "Show lyrics",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

/** Styled live volume control matching the macOS Now Playing slider. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VolumeControl() {
    val volume by PlayerController.volume.collectAsState()
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val sliderColors = SliderDefaults.colors(
        thumbColor = Color.White,
        activeTrackColor = ThemeColors.accentBright,
        inactiveTrackColor = Color.White.copy(alpha = 0.20f)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.055f))
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.AutoMirrored.Filled.VolumeDown,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.45f),
            modifier = Modifier.size(16.dp)
        )
        Slider(
            value = volume,
            onValueChange = { PlayerController.setVolume(it) },
            valueRange = 0f..1f,
            colors = sliderColors,
            interactionSource = interactionSource,
            thumb = {
                SliderDefaults.Thumb(
                    interactionSource = interactionSource,
                    colors = sliderColors,
                    enabled = true,
                    thumbSize = DpSize(16.dp, 16.dp)
                )
            },
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    colors = sliderColors,
                    enabled = true,
                    modifier = Modifier.height(6.dp)
                )
            },
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
                .semantics { contentDescription = "Volume" }
        )
        Icon(
            Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(16.dp)
        )
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
                .clickable {
                    when (AudioOutputSwitcher.open(context)) {
                        AudioOutputSwitcher.Result.SYSTEM_SWITCHER -> Unit
                        AudioOutputSwitcher.Result.BLUETOOTH_SETTINGS -> Toast.makeText(
                            context,
                            "Opening Bluetooth settings to choose the audio output",
                            Toast.LENGTH_SHORT
                        ).show()
                        AudioOutputSwitcher.Result.UNAVAILABLE -> Toast.makeText(
                            context,
                            "Couldn't open the audio output picker. Open your device's " +
                                "sound settings to change the audio output.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Devices,
                contentDescription = "Change audio output",
                tint = ThemeColors.accentBright,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun IconButtonCircle(
    size: androidx.compose.ui.unit.Dp,
    icon: @Composable () -> Unit,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.28f)
            .clip(CircleShape)
            .then(
                if (enabled) Modifier.clickable(onClick = onClick)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (enabled) Modifier else Modifier.background(Color.Transparent)),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
    }
}

@Composable
private fun LyricsLayout(
    track: MediaItem,
    client: com.thomaswiebe.jellytune.data.JellyfinClient?,
    onLyricsSubtitle: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var state by remember(track.id) { mutableStateOf<LyricsResult>(LyricsResult.NotFound) }
    var loading by remember(track.id) { mutableStateOf(true) }
    var retryNonce by remember(track.id) { mutableStateOf(0) }

    LaunchedEffect(track.id, retryNonce) {
        if (client == null) {
            loading = false
            state = LyricsResult.Failed
            return@LaunchedEffect
        }
        loading = true
        state = LyricsCache.result(track, client)
        loading = false
    }

    LaunchedEffect(loading, state) {
        val current = state
        onLyricsSubtitle(
            when {
                loading -> "Jellyfin lyrics"
                current is LyricsResult.Found && current.document.isSynced -> "Live synced lyrics"
                current is LyricsResult.Found -> "Plain text"
                else -> "Jellyfin lyrics"
            }
        )
    }

    Column(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                track.name,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Text(
                listOfNotNull(track.artistLine, track.album)
                    .joinToString(" • ").ifEmpty { "Unknown artist" },
                color = Color.White.copy(alpha = 0.58f),
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading -> Column(
                    Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = Color.White.copy(alpha = 0.85f))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Loading lyrics…",
                        color = Color.White.copy(alpha = 0.56f),
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    )
                }

                state is LyricsResult.NotFound -> StateView(
                    symbol = Icons.Filled.FormatQuote,
                    title = "Lyrics not found",
                    message = "Jellyfin doesn't have lyrics for this track.",
                    modifier = Modifier.align(Alignment.Center)
                )

                state is LyricsResult.Failed -> StateView(
                    symbol = Icons.Filled.FormatQuote,
                    title = "Couldn't load lyrics",
                    message = "Check your connection and try again.",
                    actionTitle = "Try Again",
                    action = { retryNonce++ },
                    modifier = Modifier.align(Alignment.Center)
                )

                state is LyricsResult.Found -> {
                    val document = (state as LyricsResult.Found).document
                    if (document.isSynced) {
                        SyncedLyrics(document)
                    } else {
                        PlainLyrics(document)
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncedLyrics(document: LyricsDocument) {
    val position by PlayerController.position.collectAsState()
    val listState = rememberLazyListState()

    val activeIndex = document.lines.indexOfLast { it.time <= position + 0.12 }

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem(activeIndex, scrollOffset = -120)
        }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        item(key = "top-space") { Spacer(Modifier.height(96.dp)) }
        items(document.lines) { line ->
            val isActive = line.id == activeIndex ||
                (activeIndex < 0 && line.id == 0)
            Text(
                line.text,
                color = if (isActive) Color.White else Color.White.copy(alpha = 0.36f),
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 21.sp,
                lineHeight = 29.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { PlayerController.seek(line.time) }
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            )
        }
        item(key = "attribution") {
            Text(
                document.attribution,
                color = Color.White.copy(alpha = 0.32f),
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
            )
        }
        item(key = "bottom-space") { Spacer(Modifier.height(96.dp)) }
    }
}

@Composable
private fun PlainLyrics(document: LyricsDocument) {
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 20.dp,
            vertical = 18.dp
        ),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        items(document.lines) { line ->
            Text(
                line.text,
                color = Color.White.copy(alpha = 0.82f),
                fontWeight = FontWeight.Medium,
                fontSize = 19.sp,
                lineHeight = 26.sp
            )
        }
        item(key = "attribution") {
            Text(
                document.attribution,
                color = Color.White.copy(alpha = 0.32f),
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            )
        }
    }
}
