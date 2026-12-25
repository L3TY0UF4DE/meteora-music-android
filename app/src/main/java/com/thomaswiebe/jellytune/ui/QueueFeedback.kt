package com.thomaswiebe.jellytune.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import kotlinx.coroutines.delay

data class QueueToast(val id: Long, val message: String)

/**
 * App-wide transient queue confirmation. Kept in a composition local so the
 * context menus (album cards and song rows) can report success no matter which
 * screen hosts them.
 */
@Stable
class QueueFeedbackState {
    var toast by mutableStateOf<QueueToast?>(null)
        private set

    private var nextID = 0L

    fun show(message: String) {
        nextID += 1
        toast = QueueToast(nextID, message)
    }

    fun dismiss(id: Long) {
        if (toast?.id == id) toast = null
    }
}

val LocalQueueFeedback = compositionLocalOf { QueueFeedbackState() }

@Composable
fun QueueToastHost(state: QueueFeedbackState, modifier: Modifier = Modifier) {
    val toast = state.toast
    val view = LocalView.current

    LaunchedEffect(toast?.id) {
        val current = toast ?: return@LaunchedEffect
        val haptic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(haptic)
        view.announceForAccessibility(current.message)
        delay(1_900)
        state.dismiss(current.id)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        if (toast != null) {
            val shape = RoundedCornerShape(50)
            Row(
                modifier = Modifier
                    .shadow(18.dp, shape, clip = false)
                    .clip(shape)
                    .background(ThemeColors.surfaceStrong.copy(alpha = 0.97f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), shape)
                    .padding(horizontal = 17.dp, vertical = 12.dp)
                    .alpha(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF99F5C4),
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    toast?.message.orEmpty(),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
