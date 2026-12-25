package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.data.MediaItem
import com.thomaswiebe.jellytune.player.PlayerController
import com.thomaswiebe.jellytune.ui.components.ArtworkView
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import com.thomaswiebe.jellytune.util.Fmt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<MediaItem>,
    currentIndex: Int,
    onDismiss: () -> Unit
) {
    val client = remember { SessionStore.instance?.client() }
    val current = queue.getOrNull(currentIndex)
    val upcoming = if (currentIndex + 1 < queue.size) {
        (currentIndex + 1 until queue.size).toList()
    } else {
        emptyList()
    }
    val trackLabel = if (queue.size == 1) "track" else "tracks"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ThemeColors.surfaceStrong,
        contentColor = Color.White
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Queue",
                            color = Color.White,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${queue.size} $trackLabel · ${upcoming.size} up next",
                            color = ThemeColors.textSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close queue",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            item(key = "now-playing-label") {
                SectionLabel("NOW PLAYING")
            }
            if (current != null) {
                item(key = "now-playing-row") {
                    QueueTrackRow(
                        item = current,
                        artworkURL = client?.imageURL(current.artworkItemID, 180),
                        isCurrent = true,
                        number = currentIndex + 1
                    )
                }
            }

            if (upcoming.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "Nothing else queued.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp),
                        color = Color.White.copy(alpha = 0.48f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                item(key = "up-next-label") {
                    SectionLabel("UP NEXT  ·  ${upcoming.size}")
                }
                itemsIndexed(upcoming, key = { _, index -> index }) { position, index ->
                    val item = queue[index]
                    QueueTrackRow(
                        item = item,
                        artworkURL = client?.imageURL(item.artworkItemID, 180),
                        isCurrent = false,
                        number = index + 1,
                        onClick = {
                            PlayerController.jumpToQueueIndex(index)
                            onDismiss()
                        }
                    )
                    if (position != upcoming.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 54.dp),
                            thickness = 0.6.dp,
                            color = Color.White.copy(alpha = 0.055f)
                        )
                    }
                }
            }

            item(key = "hint") {
                Text(
                    "Tap a track to jump to it in the queue.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    color = Color.White.copy(alpha = 0.34f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
        color = ThemeColors.accentBright.copy(alpha = 0.90f),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp
    )
}

@Composable
private fun QueueTrackRow(
    item: MediaItem,
    artworkURL: String?,
    isCurrent: Boolean,
    number: Int,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkView(
            url = artworkURL,
            modifier = Modifier.size(42.dp),
            cornerRadius = 9
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.name,
                color = if (isCurrent) ThemeColors.accentBright else Color.White,
                fontSize = 14.5.sp,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${item.artistAlbumLine ?: "Unknown artist"} · ${Fmt.time(item.duration)}",
                color = ThemeColors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (isCurrent) {
            Icon(
                Icons.Filled.GraphicEq,
                contentDescription = "Now playing",
                tint = ThemeColors.accentBright,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Text(
                "$number",
                color = Color.White.copy(alpha = 0.32f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
