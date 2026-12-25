package com.thomaswiebe.jellytune.ui.components

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.data.MediaItem
import com.thomaswiebe.jellytune.player.PlayerController
import com.thomaswiebe.jellytune.ui.AppNav
import com.thomaswiebe.jellytune.ui.LocalQueueFeedback
import kotlinx.coroutines.launch

private enum class QueuePlacement { PlayNext, AfterCurrentAlbum, AddToQueue }

/**
 * The ⋮ menu used on album cards and song rows.
 *
 * - [items] is used for songs (immediate).
 * - [album] is used for albums: its tracks are fetched from Jellyfin before
 *   the queue change, so "Play Next" on an album inserts the whole album.
 */
@Composable
fun QueueMenuButton(
    album: MediaItem? = null,
    items: List<MediaItem>? = null,
    modifier: Modifier = Modifier,
    tint: Color = Color.White.copy(alpha = 0.60f)
) {
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feedback = LocalQueueFeedback.current

    fun act(placement: QueuePlacement) {
        expanded = false
        scope.launch {
            val resolved: List<MediaItem> = items ?: run {
                val selectedAlbum = album ?: return@launch
                val store = SessionStore.instance ?: return@launch
                val userID = store.session.value?.userID ?: return@launch
                val client = store.client() ?: return@launch
                runCatching { client.tracks(selectedAlbum.id, userID) }.getOrNull().orEmpty()
            }
            if (resolved.isEmpty()) {
                Toast.makeText(context, "Couldn't load album tracks", Toast.LENGTH_SHORT).show()
                return@launch
            }

            val wasIdle = PlayerController.currentItem == null
            val openNowPlaying = when (placement) {
                QueuePlacement.PlayNext -> PlayerController.playNext(resolved)
                QueuePlacement.AfterCurrentAlbum -> PlayerController.playAfterCurrentAlbum(resolved)
                QueuePlacement.AddToQueue -> PlayerController.addToQueue(resolved)
            }
            val message = when (placement) {
                QueuePlacement.PlayNext ->
                    if (wasIdle) "Playing now" else "Playing next"
                QueuePlacement.AfterCurrentAlbum ->
                    if (wasIdle) "Playing now" else "Playing after this album"
                QueuePlacement.AddToQueue -> when {
                    wasIdle -> "Added — playing now"
                    resolved.size == 1 -> "Added to queue"
                    else -> "Added ${resolved.size} tracks to queue"
                }
            }
            feedback.show(message)
            if (openNowPlaying) AppNav.openNowPlaying?.invoke()
        }
    }

    Box(modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = "Queue options",
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Play Next") },
                onClick = { act(QueuePlacement.PlayNext) }
            )
            DropdownMenuItem(
                text = { Text("Play After Current Album") },
                onClick = { act(QueuePlacement.AfterCurrentAlbum) }
            )
            DropdownMenuItem(
                text = { Text("Add to Queue") },
                onClick = { act(QueuePlacement.AddToQueue) }
            )
        }
    }
}

/** Album card plus its ⋮ queue menu overlaid at the top-right corner. */
@Composable
fun AlbumCardWithQueueMenu(
    album: MediaItem,
    artworkUrl: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        AlbumCard(
            album = album,
            artworkUrl = artworkUrl,
            modifier = Modifier.fillMaxWidth()
        )
        QueueMenuButton(
            album = album,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 2.dp, end = 2.dp),
            tint = Color.White.copy(alpha = 0.92f)
        )
    }
}
