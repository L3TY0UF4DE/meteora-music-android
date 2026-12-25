package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Session-only switch for the Christmas snowfall. Off by default. */
object SnowState {
    var enabled by mutableStateOf(false)
        private set

    /** The Christmas game is hosted globally so Home and Now Playing can both open it. */
    var showGame by mutableStateOf(false)
        private set

    fun toggle() {
        enabled = !enabled
    }

    fun openGame() {
        showGame = true
    }

    fun closeGame() {
        showGame = false
    }
}

/**
 * Snowflake button gesture shared by Home and Now Playing: a normal tap toggles
 * snow, and a long press opens Santa's Present Rescue without toggling snow.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.snowflakeGestures(): Modifier =
    combinedClickable(
        onClick = { SnowState.toggle() },
        onClickLabel = if (SnowState.enabled) "Turn off snow" else "Let it snow",
        role = Role.Button,
        onLongClick = { SnowState.openGame() },
        onLongClickLabel = "Open Santa's Present Rescue"
    )

private data class SnowParticle(
    val x: Float,
    val y: Float,
    val radius: Float,
    val fallSpeed: Float,
    val swayAmplitude: Float,
    val swayFrequency: Float,
    val phase: Float,
    val opacity: Float,
    val spin: Float,
    val isFlake: Boolean,
)

private val snowParticles: List<SnowParticle> = List(64) { index ->
    val random = Random(20261225 + index * 977)
    val isFlake = index % 6 == 0
    val baseRadius = 0.9f + random.nextFloat().pow(1.6f) * 2.0f
    SnowParticle(
        x = random.nextFloat(),
        y = random.nextFloat(),
        radius = if (isFlake) baseRadius + 1f else baseRadius,
        fallSpeed = 15f + random.nextFloat() * 30f,
        swayAmplitude = 8f + random.nextFloat() * 22f,
        swayFrequency = 0.35f + random.nextFloat() * 0.75f,
        phase = random.nextFloat() * PI.toFloat() * 2f,
        opacity = 0.38f + random.nextFloat() * 0.5f,
        spin = (random.nextFloat() - 0.5f) * 0.5f,
        isFlake = isFlake,
    )
}

/** Lightweight, self-contained snowfall: one Canvas, no assets, no views per flake. */
@Composable
fun SnowfallOverlay(modifier: Modifier = Modifier, active: Boolean = true) {
    var time by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        val base = time
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameTime ->
                time = base + (frameTime - start) / 1_000_000_000f
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val scale = size.width / 393f
        val travel = size.height + 96f * scale
        val now = time

        for (particle in snowParticles) {
            val rawY = particle.y * travel + now * particle.fallSpeed * scale
            val y = rawY % travel - 48f * scale
            val sway = sin(now * particle.swayFrequency + particle.phase)
            val x = particle.x * size.width + sway * particle.swayAmplitude * scale
            val radius = particle.radius * scale

            if (particle.isFlake) {
                val rotation = now * particle.spin + particle.phase
                for (arm in 0..2) {
                    val angle = rotation + arm * PI.toFloat() / 3f
                    val dx = cos(angle) * radius
                    val dy = sin(angle) * radius
                    drawLine(
                        color = Color.White.copy(alpha = particle.opacity),
                        start = Offset(x - dx, y - dy),
                        end = Offset(x + dx, y + dy),
                        strokeWidth = 1.05f * scale,
                        cap = StrokeCap.Round,
                    )
                }
                drawCircle(
                    color = Color.White.copy(alpha = particle.opacity),
                    radius = radius * 0.24f,
                    center = Offset(x, y),
                )
            } else {
                drawCircle(
                    color = Color.White.copy(alpha = particle.opacity * 0.15f),
                    radius = radius * 1.25f,
                    center = Offset(x, y),
                )
                drawCircle(
                    color = Color.White.copy(alpha = particle.opacity),
                    radius = radius,
                    center = Offset(x, y),
                )
            }
        }
    }
}

/** Shared snowflake button for Home and the Now Playing transport. */
@Composable
fun SnowToggleButton(size: Dp = 44.dp) {
    val active = SnowState.enabled
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .then(
                if (active) {
                    Modifier.background(Brush.linearGradient(ThemeColors.accentGradient))
                } else {
                    Modifier.background(Color.White.copy(alpha = 0.10f))
                }
            )
            .snowflakeGestures(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.AcUnit,
            contentDescription = if (active) "Turn off snow" else "Let it snow",
            tint = Color.White,
            modifier = Modifier.size(size * 0.43f),
        )
    }
}
