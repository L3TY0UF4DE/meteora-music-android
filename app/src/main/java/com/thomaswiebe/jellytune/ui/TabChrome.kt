package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thomaswiebe.jellytune.core.LibraryStore
import com.thomaswiebe.jellytune.core.LoadState
import com.thomaswiebe.jellytune.player.PlayerController
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import kotlinx.coroutines.launch

/** Title row shared by the library tabs, with the same Settings affordance as Home. */
@Composable
fun TabHeader(
    title: String,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onOpenSettings) {
            Icon(
                Icons.Filled.Settings,
                contentDescription = "Settings",
                tint = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

/** Small "Shuffle" pill shown beside the Songs/Albums count row. */
@Composable
fun ShufflePillButton(
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(enabled = !loading, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(13.dp)
            )
        } else {
            Icon(
                Icons.Filled.Shuffle,
                contentDescription = null,
                tint = ThemeColors.accentBright,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            "Shuffle",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Loads the library's songs if necessary, starts shuffled playback across the
 * whole library and opens Now Playing with the app's usual play-from-library
 * behaviour. Returns the in-flight flag and the click action.
 */
@Composable
fun rememberLibraryShuffle(library: LibraryStore): Pair<Boolean, () -> Unit> {
    val scope = rememberCoroutineScope()
    val feedback = LocalQueueFeedback.current
    var loading by remember { mutableStateOf(false) }
    val shuffle: () -> Unit = {
        if (!loading) {
            loading = true
            scope.launch {
                try {
                    val songs = library.songsForPlayback()
                    if (songs.isEmpty()) {
                        val state = library.songsState.value
                        feedback.show(
                            if (state is LoadState.Loaded) "No songs to shuffle"
                            else "Couldn't load your songs to shuffle"
                        )
                    } else if (PlayerController.playShuffled(songs)) {
                        AppNav.openNowPlaying?.invoke()
                    }
                } finally {
                    loading = false
                }
            }
        }
    }
    return loading to shuffle
}
