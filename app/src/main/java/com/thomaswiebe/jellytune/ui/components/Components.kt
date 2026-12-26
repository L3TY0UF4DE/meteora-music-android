package com.thomaswiebe.jellytune.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.thomaswiebe.jellytune.data.AudioStats
import com.thomaswiebe.jellytune.data.MediaItem
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import com.thomaswiebe.jellytune.util.Fmt

// MARK: - Surfaces

fun Modifier.cardSurface(radius: Int = 22): Modifier =
    this
        .clip(RoundedCornerShape(radius.dp))
        .background(Color.White.copy(alpha = 0.05f))

fun Modifier.hairlineBorder(radius: Int = 22, color: Color = ThemeColors.hairline): Modifier =
    this.then(
        Modifier
            .clip(RoundedCornerShape(radius.dp))
            .background(Color.Transparent)
    )

// MARK: - Buttons

@Composable
fun PrimaryPillButton(
    label: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier = modifier
            .scale(if (pressed) 0.97f else 1f)
            .clip(CircleShape)
            .background(Brush.linearGradient(ThemeColors.accentGradient))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
fun GlassPillButton(
    label: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier = modifier
            .scale(if (pressed) 0.97f else 1f)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (pressed) 0.14f else 0.075f))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(label, color = Color.White.copy(alpha = 0.92f), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

// MARK: - States

@Composable
fun StateView(
    symbol: ImageVector,
    title: String,
    message: String = "",
    actionTitle: String? = null,
    action: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.055f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                symbol,
                contentDescription = null,
                tint = ThemeColors.accentBright,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            title,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (message.isNotEmpty()) {
            Spacer(Modifier.height(7.dp))
            Text(
                message,
                color = ThemeColors.textSecondary,
                fontSize = 14.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        if (actionTitle != null && action != null) {
            Spacer(Modifier.height(16.dp))
            PrimaryPillButton(label = actionTitle, onClick = action)
        }
    }
}

@Composable
fun LoadingStateView(title: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = ThemeColors.accentBright)
        Spacer(Modifier.height(14.dp))
        Text(title, color = ThemeColors.textSecondary, fontSize = 14.sp)
    }
}

// MARK: - Artwork

@Composable
fun ArtworkView(
    url: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Int = 10,
    placeholderIcon: ImageVector = Icons.Filled.MusicNote
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF3D2656), Color(0xFF130F24))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            placeholderIcon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.20f)
        )
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

/** Low-resolution cover art blown up — the ambient backdrop of Now Playing. */
@Composable
fun AmbientArtwork(url: String?, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(0.dp))
            .background(Color(0xFF291A45))
    ) {
        if (url != null) {
            // Slow independent horizontal and vertical drift. Reading the animated value
            // inside graphicsLayer keeps the motion off the recomposition path.
            val transition = rememberInfiniteTransition(label = "ambient-artwork")
            val driftX by transition.animateFloat(
                initialValue = -1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 24_000, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "ambient-artwork-x"
            )
            val driftY by transition.animateFloat(
                initialValue = -1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 18_000, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "ambient-artwork-y"
            )
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .blur(16.dp)
                    .scale(1.55f)
                    .graphicsLayer {
                        // The 1.55 scale leaves plenty of bleed, so this tiny
                        // diagonal pan never reveals an edge.
                        translationX = driftX * 18.dp.toPx()
                        translationY = driftY * 14.dp.toPx()
                    },
                alpha = 0.75f
            )
        }
    }
}

// MARK: - Cards and rows

@Composable
fun AlbumCard(
    album: MediaItem,
    artworkUrl: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(10.dp, RoundedCornerShape(16.dp), clip = false)
                .clip(RoundedCornerShape(16.dp))
        ) {
            ArtworkView(
                url = artworkUrl,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                cornerRadius = 16,
                placeholderIcon = Icons.Filled.Album
            )
            album.productionYear?.let { year ->
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(9.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        year.toString(),
                        color = Color.White.copy(alpha = 0.94f),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            album.name,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 18.sp
        )
        Spacer(Modifier.height(3.dp))
        Text(
            album.artistLine ?: "Unknown artist",
            color = ThemeColors.textSecondary,
            fontWeight = FontWeight.Medium,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ArtistCard(
    artist: MediaItem,
    artworkUrl: String,
    albumCount: Int?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .cardSurface(24)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(108.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(108.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                ThemeColors.accent.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        )
                    )
            )
            ArtworkView(
                url = artworkUrl,
                modifier = Modifier.size(92.dp),
                cornerRadius = 46,
                placeholderIcon = Icons.Filled.MusicNote
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            artist.name,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            when (albumCount) {
                1 -> "1 album"
                null -> "Artist"
                else -> "$albumCount albums"
            },
            color = ThemeColors.textTertiary,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
            maxLines = 1
        )
    }
}

@Composable
fun SongRow(
    song: MediaItem,
    artworkUrl: String,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkView(
            url = artworkUrl,
            modifier = Modifier.size(48.dp),
            cornerRadius = 10,
            placeholderIcon = Icons.Filled.MusicNote
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.name,
                color = if (isCurrent) ThemeColors.accentBright else Color.White,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                song.artistAlbumLine ?: "Unknown artist",
                color = ThemeColors.textSecondary,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (isCurrent) {
            Icon(
                Icons.Filled.GraphicEq,
                contentDescription = "Playing",
                tint = ThemeColors.accentBright,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            Fmt.time(song.duration),
            color = ThemeColors.textTertiary,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp
        )
        Spacer(Modifier.width(2.dp))
        QueueMenuButton(
            items = listOf(song),
            tint = Color.White.copy(alpha = 0.48f)
        )
    }
}

/** The iOS AlbumDetail `TrackRow`: number, title, audio stats, duration. */
@Composable
fun AlbumTrackRow(
    track: MediaItem,
    number: Int,
    isCurrent: Boolean,
    showAudioDetails: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(if (isCurrent) ThemeColors.accent.copy(alpha = 0.11f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(24.dp), contentAlignment = Alignment.CenterEnd) {
            if (isCurrent) {
                Icon(
                    Icons.Filled.GraphicEq,
                    contentDescription = "Playing",
                    tint = ThemeColors.accentBright,
                    modifier = Modifier.size(14.dp)
                )
            } else {
                Text(
                    (track.indexNumber ?: number).toString(),
                    color = ThemeColors.textTertiary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.name,
                color = if (isCurrent) ThemeColors.accentBright else Color.White,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showAudioDetails) {
                Spacer(Modifier.height(3.dp))
                val badge = listOfNotNull(track.stats.bitrateText, track.stats.sampleRateText)
                    .joinToString(" · ")
                if (badge.isNotEmpty()) {
                    Text(
                        badge,
                        color = ThemeColors.textSecondary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            Fmt.time(track.duration),
            color = ThemeColors.textTertiary,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp
        )
        Spacer(Modifier.width(2.dp))
        QueueMenuButton(
            items = listOf(track),
            tint = Color.White.copy(alpha = 0.48f)
        )
    }
}

/**
 * The iOS-style glass box that wraps a track list, with hairline dividers
 * between rows (the "box on the song names").
 */
@Composable
fun SongListCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .cardSurface(22)
            .padding(vertical = 6.dp)
    ) {
        content()
    }
}

@Composable
fun SongDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = 66.dp, end = 12.dp)
            .height(1.dp)
            .background(ThemeColors.hairline)
    )
}

@Composable
fun SectionTitle(title: String, detail: String? = null, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp
        )
        if (detail != null) {
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(
                detail,
                color = ThemeColors.textTertiary,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                maxLines = 1
            )
        }
    }
}

// MARK: - Audio quality

@Composable
fun AudioQualityCard(stats: AudioStats, modifier: Modifier = Modifier) {
    val resolution = listOfNotNull(stats.bitDepthText, stats.sampleRateText)
        .joinToString(" / ")
    val headline = listOfNotNull(stats.codecText ?: stats.containerText, resolution)
        .joinToString(" · ").ifEmpty { "Audio quality" }
    val detail = listOfNotNull(stats.bitrateText, stats.channelsText)
        .joinToString(" · ").ifEmpty { "Details unavailable" }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .cardSurface(18)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            ThemeColors.accent.copy(alpha = 0.45f),
                            ThemeColors.accentSoft.copy(alpha = 0.28f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.GraphicEq,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "AUDIO QUALITY",
                color = Color.White.copy(alpha = 0.48f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.5.sp,
                letterSpacing = 0.9.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                headline,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                detail,
                color = Color.White.copy(alpha = 0.58f),
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// MARK: - Player bits

@Composable
fun MiniPlayerProgressBar(progress: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp),
        color = ThemeColors.accentBright,
        trackColor = Color.White.copy(alpha = 0.10f)
    )
}

@Composable
fun PlaybackErrorBanner(message: String, onRetry: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF3A2410).copy(alpha = 0.6f))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.Warning,
                contentDescription = null,
                tint = Color(0xFFFFB84D),
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "Couldn't Play This Track",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            message,
            color = Color.White.copy(alpha = 0.60f),
            fontSize = 13.sp
        )
        Spacer(Modifier.height(12.dp))
        Row {
            PrimaryPillButton("Try Again", onClick = onRetry)
            Spacer(Modifier.width(10.dp))
            GlassPillButton("Dismiss", onClick = onDismiss)
        }
    }
}
