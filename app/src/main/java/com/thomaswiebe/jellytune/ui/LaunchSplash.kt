package com.thomaswiebe.jellytune.ui

import android.media.MediaPlayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thomaswiebe.jellytune.R
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import kotlinx.coroutines.delay

/**
 * The 3.62-second Android launch moment: purple aurora, breathing glow, a
 * single orbiting dot and the Meteora logo blooming out of a soft scale. The
 * system launch screen uses the same purple (via the launch theme), so there
 * is no white flash before this draws. Plays the synthesized chime once.
 */
@Composable
fun LaunchSplash(onFinished: () -> Unit) {
    val context = LocalContext.current
    val reveal = remember { Animatable(0f) }
    val transition = rememberInfiniteTransition(label = "launch")

    val breathe by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )
    val orbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3620, easing = LinearEasing)
        ),
        label = "orbit"
    )

    DisposableEffect(Unit) {
        val player = runCatching {
            MediaPlayer.create(context, R.raw.meteora_startup)
        }.getOrNull()
        runCatching {
            player?.setVolume(0.84f, 0.84f)
            player?.start()
        }
        onDispose {
            runCatching { player?.release() }
        }
    }

    LaunchedEffect(Unit) {
        reveal.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        delay(3_620)
        onFinished()
    }

    val shown = reveal.value
    val scale = 0.86f + 0.14f * shown

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF20133C),
                        Color(0xFF0F0A1F),
                        Color(0xFF1A0F31)
                    )
                )
            )
            // A launch overlay must not let taps reach the app underneath.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(430.dp)
                .scale(breathe)
                .alpha(shown)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ThemeColors.accent.copy(alpha = 0.34f),
                            ThemeColors.accent.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        // Invisible orbit path: only the bright travelling satellite is drawn.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(272.dp)
                .rotate(orbit)
                .alpha(shown)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-9).dp)
                    .size(18.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                ThemeColors.accentBright.copy(alpha = 0.42f),
                                Color.Transparent
                            )
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-6).dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.meteora_logo),
                contentDescription = null,
                modifier = Modifier
                    .height(190.dp)
                    .scale(scale)
                    .alpha(shown)
            )
            Spacer(Modifier.height(18.dp))
            Text(
                "METEORA MUSIC",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.2.sp,
                color = Color.White.copy(alpha = shown * 0.56f)
            )
        }

        Text(
            "Your Jellyfin library, beautifully yours.",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 30.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = shown * 0.42f)
        )

        SnowfallOverlay()
    }
}
