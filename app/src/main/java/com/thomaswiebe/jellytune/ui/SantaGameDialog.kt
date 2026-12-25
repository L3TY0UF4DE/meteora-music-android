package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Santa's Present Rescue, hosted once at the app root so it can open from both
 * the Home snowflake and the Now Playing snowflake. A long press on either
 * opens it; that gesture never toggles snow.
 */
@Composable
fun SantaGameDialog(onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        SantaGameScreen(onClose = onClose)
    }
}

@Composable
private fun SantaGameScreen(onClose: () -> Unit) {
    val engine = remember { SantaGameEngine() }
    var snapshot by remember { mutableStateOf(engine.snapshot) }
    val rescuedCount by remember { derivedStateOf { snapshot.rescued.size } }
    val won by remember { derivedStateOf { snapshot.won } }
    val hint by remember {
        derivedStateOf {
            val current = snapshot
            if (current.hint.isNotEmpty() && current.hintUntil > current.time) current.hint else null
        }
    }

    // Pause ticking and clear held controls whenever the app is not resumed.
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE -> {
                    resumed = false
                    engine.clearInputs()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // One frame-driven loop: it only runs while resumed and while playing, so
    // it is suspended in the background and stops as soon as the sleigh wins.
    LaunchedEffect(resumed, won) {
        if (!resumed || won) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val frame = withFrameNanos { it }
            val dt = ((frame - last) / 1_000_000_000f).coerceIn(0.0005f, 1f / 30f)
            last = frame
            engine.tick(dt)
            snapshot = engine.snapshot
            if (engine.snapshot.won) break
        }
    }

    val restart = {
        engine.restart()
        snapshot = engine.snapshot
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF12102B), Color(0xFF090917)))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(Modifier.fillMaxSize()) {
            SantaGameHeader(rescuedCount = rescuedCount, onClose = onClose)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
            ) {
                val measurer = rememberTextMeasurer()
                val sprites = remember { SantaSpriteCache() }
                Canvas(Modifier.fillMaxSize()) {
                    drawSantaWorld(snapshot, measurer, sprites)
                }
                SnowfallOverlay(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.62f),
                    active = resumed && !won
                )
                if (hint != null) {
                    SantaHintBanner(hint.orEmpty())
                }
            }

            SantaGameControls(
                onLeft = { engine.setLeft(it) },
                onRight = { engine.setRight(it) },
                onJump = { engine.pressJump() },
                onRestart = restart
            )
        }

        if (won) {
            SantaWinOverlay(onPlayAgain = restart, onClose = onClose)
        }
    }
}

@Composable
private fun SantaGameHeader(rescuedCount: Int, onClose: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.24f))
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ThemeColors.accent.copy(alpha = 0.26f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.AcUnit,
                    contentDescription = null,
                    tint = ThemeColors.accentBright,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                "SANTA'S PRESENT RESCUE",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Close Santa's Present Rescue",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Rescue six presents, then reach the sleigh.",
                color = Color.White.copy(alpha = 0.52f),
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.7.dp, Color.White.copy(alpha = 0.13f), CircleShape)
                    .padding(horizontal = 11.dp, vertical = 5.dp)
                    .semantics {
                        contentDescription = "$rescuedCount of 6 presents rescued"
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🎁", fontSize = 14.sp)
                Spacer(Modifier.width(5.dp))
                Text(
                    "$rescuedCount / ${SantaGameLevel.TOTAL_PRESENTS}",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp
                )
            }
        }
    }
}

@Composable
private fun SantaGameControls(
    onLeft: (Boolean) -> Unit,
    onRight: (Boolean) -> Unit,
    onJump: () -> Unit,
    onRestart: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.24f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HoldButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Run left",
            width = 46.dp,
            onPress = { onLeft(true) },
            onRelease = { onLeft(false) }
        )
        HoldButton(
            icon = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = "Run right",
            width = 46.dp,
            onPress = { onRight(true) },
            onRelease = { onRight(false) }
        )
        Spacer(Modifier.weight(1f))
        HoldButton(
            icon = Icons.Filled.ArrowUpward,
            contentDescription = "Jump",
            width = 84.dp,
            label = "JUMP",
            onPress = onJump,
            onRelease = {}
        )
        TextButton(
            onClick = onRestart,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                "Restart",
                color = Color.White.copy(alpha = 0.85f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp
            )
        }
    }
}

@Composable
private fun HoldButton(
    icon: ImageVector,
    contentDescription: String,
    width: Dp,
    onPress: () -> Unit,
    onRelease: () -> Unit,
    label: String? = null
) {
    var pressed by remember { mutableStateOf(false) }
    val currentPress by rememberUpdatedState(onPress)
    val currentRelease by rememberUpdatedState(onRelease)

    Row(
        modifier = Modifier
            .width(width)
            .height(44.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Color.White.copy(alpha = if (pressed) 0.19f else 0.075f))
            .border(
                0.8.dp,
                Color.White.copy(alpha = if (pressed) 0.28f else 0.13f),
                RoundedCornerShape(13.dp)
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        currentPress()
                        try {
                            tryAwaitRelease()
                        } finally {
                            pressed = false
                            currentRelease()
                        }
                    }
                )
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                this.contentDescription = contentDescription
                onClick(label = contentDescription) {
                    currentPress()
                    currentRelease()
                    true
                }
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(17.dp)
        )
        if (label != null) {
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                letterSpacing = 0.4.sp
            )
        }
    }
}

@Composable
private fun SantaWinOverlay(onPlayAgain: () -> Unit, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Taps outside the card are swallowed so they cannot reach the controls.
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    }
                }
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(listOf(Color(0xFF33215C), Color(0xFF140D26)))
                )
                .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp))
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("🎄", fontSize = 46.sp)
            Text(
                "You saved Christmas!",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 25.sp,
                textAlign = TextAlign.Center
            )
            Text(
                "All six presents are back aboard the sleigh.",
                color = Color.White.copy(alpha = 0.70f),
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Button(
                    onClick = onPlayAgain,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = ThemeColors.accent)
                ) {
                    Text("Play Again", fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onClose) {
                    Text("Close", color = ThemeColors.accentBright, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SantaHintBanner(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 14.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Text(
            text,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.66f))
                .border(0.7.dp, Color.White.copy(alpha = 0.17f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 9.dp)
        )
    }
}

// MARK: - World rendering

private fun DrawScope.drawSantaWorld(
    snapshot: SantaGameSnapshot,
    measurer: TextMeasurer,
    sprites: SantaSpriteCache
) {
    val scale = max(0.1f, size.height / SantaGameLevel.HEIGHT)
    sprites.prepare(measurer, this, scale)

    val visibleWidth = size.width / scale
    val cameraX = max(
        0f,
        min(SantaGameLevel.WIDTH - visibleWidth, snapshot.santaX - visibleWidth * 0.33f)
    )
    val leftEdge = cameraX - 40f
    val rightEdge = cameraX + visibleWidth + 40f

    fun worldX(value: Float) = (value - cameraX) * scale
    fun worldY(value: Float) = size.height - value * scale

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF12102B), Color(0xFF090917)),
            startY = 0f,
            endY = size.height
        )
    )

    // Stars and moon.
    val starUnit = density
    for (index in 0 until 58) {
        val fx = ((index * 73 + 19) % 997) / 997f
        val fy = ((index * 47 + 11) % 541) / 541f
        val radius = (0.7f + (index % 4) * 0.45f) * starUnit
        drawCircle(
            color = Color.White.copy(alpha = 0.15f + (index % 3) * 0.07f),
            radius = radius,
            center = Offset(fx * size.width, fy * size.height * 0.58f)
        )
    }
    drawCircle(
        color = Color(0xFFF7EDD1).copy(alpha = 0.85f),
        radius = 39f * scale,
        center = Offset(size.width - 112f * scale, 88f * scale)
    )

    // Distant snowy mountains in two slightly parallaxed layers.
    for (layer in 0 until 2) {
        val parallax = if (layer == 0) 0.16f else 0.30f
        val spacing = if (layer == 0) 520f else 410f
        val amplitude = if (layer == 0) 210f else 150f
        val baseY = worldY(SantaGameLevel.GROUND_TOP)
        val color = if (layer == 0) {
            Color(0xFF171738).copy(alpha = 0.82f)
        } else {
            Color(0xFF172445).copy(alpha = 0.92f)
        }
        for (index in -2 until 10) {
            val peakX =
                (index * spacing + (if (layer == 0) 70f else 235f) - cameraX * parallax) * scale
            val halfWidth = spacing * 0.56f * scale
            val peakY = baseY - amplitude * scale
            if (peakX + halfWidth <= -20f || peakX - halfWidth >= size.width + 20f) continue

            val mountain = Path().apply {
                moveTo(peakX - halfWidth, baseY)
                lineTo(peakX, peakY)
                lineTo(peakX + halfWidth, baseY)
                close()
            }
            drawPath(mountain, color)

            val cap = Path().apply {
                moveTo(peakX - halfWidth * 0.29f, baseY - amplitude * 0.64f * scale)
                lineTo(peakX, peakY)
                lineTo(peakX + halfWidth * 0.29f, baseY - amplitude * 0.64f * scale)
                close()
            }
            drawPath(cap, Color.White.copy(alpha = if (layer == 0) 0.055f else 0.11f))
        }
    }

    // Ground and platform ledges, culled to the camera window.
    for (platform in SantaGameLevel.surfaces) {
        if (platform.x + platform.width <= leftEdge || platform.x >= rightEdge) continue
        val left = worldX(platform.x)
        val top = worldY(platform.top)
        val width = platform.width * scale
        val height = platform.height * scale
        val radius = (if (platform.kind == SantaPlatformKind.GROUND) 14f else 11f) * scale
        val baseColor =
            if (platform.kind == SantaPlatformKind.GROUND) Color(0xFF291A4A) else Color(0xFF3A2C6E)

        drawRoundRect(
            color = baseColor,
            topLeft = Offset(left, top),
            size = Size(width, height),
            cornerRadius = CornerRadius(radius, radius)
        )
        val capHeight = min(
            height,
            (if (platform.kind == SantaPlatformKind.GROUND) 13f else 9f) * scale
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.93f),
            topLeft = Offset(left, top),
            size = Size(width, capHeight),
            cornerRadius = CornerRadius(radius * 0.72f, radius * 0.72f)
        )
    }

    // Snowmen along the ground.
    for (hazard in SantaGameLevel.hazards) {
        if (hazard.x <= leftEdge || hazard.x >= rightEdge) continue
        drawSpriteCenteredBottom(
            sprites.snowman,
            centerX = worldX(hazard.x),
            bottomY = worldY(SantaGameLevel.GROUND_TOP) + 3f * scale
        )
    }

    // The goal sleigh, with a soft pulse once every present is aboard.
    val allPresents = snapshot.rescued.size == SantaGameLevel.TOTAL_PRESENTS
    val sleighVisible = SantaGameLevel.SLEIGH_LEFT + SantaGameLevel.SLEIGH_WIDTH > leftEdge &&
        SantaGameLevel.SLEIGH_LEFT < rightEdge
    if (sleighVisible) {
        val sleighPoint = Offset(
            worldX(SantaGameLevel.SLEIGH_X),
            worldY(SantaGameLevel.GROUND_TOP) + 4f * scale
        )
        if (allPresents) {
            val pulse = 0.62f + 0.17f * sin(snapshot.time * 4f)
            drawCircle(
                color = Color.Yellow.copy(alpha = pulse * 0.20f),
                radius = 66f * scale,
                center = Offset(sleighPoint.x, sleighPoint.y - 66f * scale * 1.3f)
            )
        }
        drawSpriteCenteredBottom(sprites.sleigh, sleighPoint.x, sleighPoint.y)
    }

    // Unrescued presents bob on their platforms; off-screen ones are skipped.
    for (present in SantaGameLevel.presents) {
        if (present.x <= leftEdge || present.x >= rightEdge) continue
        if (present.id in snapshot.rescued) continue
        val bob = sin(snapshot.time * 2.4f + present.id * 1.35f) * 3.5f
        val point = Offset(
            worldX(present.x),
            worldY(present.y) + bob * scale
        )
        drawCircle(
            color = Color.Yellow.copy(alpha = 0.075f),
            radius = 27f * scale,
            center = point
        )
        drawSpriteCentered(sprites.present, point.x, point.y)
    }

    // Santa, with a small shadow and a brief blink after a respawn.
    val santaPoint = Offset(
        worldX(snapshot.santaX + SantaGameLevel.SANTA_WIDTH / 2f),
        worldY(snapshot.santaY) + 3f * scale
    )
    drawOval(
        color = Color.Black.copy(alpha = 0.26f),
        topLeft = Offset(worldX(snapshot.santaX - 3f), worldY(snapshot.santaY) - 1f * scale),
        size = Size(40f * scale, 11f * scale)
    )
    if (snapshot.time >= snapshot.invincibleUntil || (snapshot.time * 14).toInt() % 2 == 0) {
        drawSpriteCenteredBottom(sprites.santa, santaPoint.x, santaPoint.y)
    }
}

private fun DrawScope.drawSpriteCenteredBottom(
    sprite: TextLayoutResult?,
    centerX: Float,
    bottomY: Float
) {
    if (sprite == null) return
    drawText(
        sprite,
        topLeft = Offset(centerX - sprite.size.width / 2f, bottomY - sprite.size.height)
    )
}

private fun DrawScope.drawSpriteCentered(sprite: TextLayoutResult?, centerX: Float, centerY: Float) {
    if (sprite == null) return
    drawText(
        sprite,
        topLeft = Offset(centerX - sprite.size.width / 2f, centerY - sprite.size.height / 2f)
    )
}

/**
 * Emoji text is expensive to shape. Resolving the four sprites once per draw
 * scale keeps each frame down to cached text blits, just like the macOS
 * SantaSpriteCache.
 */
private class SantaSpriteCache {
    private var scale = Float.NaN
    private var densityValue = Float.NaN
    private var fontScale = Float.NaN

    var santa: TextLayoutResult? = null
        private set
    var present: TextLayoutResult? = null
        private set
    var snowman: TextLayoutResult? = null
        private set
    var sleigh: TextLayoutResult? = null
        private set

    fun prepare(measurer: TextMeasurer, density: Density, scale: Float) {
        if (santa != null && scale == this.scale &&
            density.density == densityValue && density.fontScale == fontScale
        ) {
            return
        }
        this.scale = scale
        densityValue = density.density
        fontScale = density.fontScale

        fun measure(symbol: String, size: Float): TextLayoutResult =
            measurer.measure(
                text = symbol,
                style = TextStyle(fontSize = with(density) { (size * scale).toSp() }),
                softWrap = false,
                maxLines = 1
            )

        santa = measure("🎅", 63f)
        present = measure("🎁", 38f)
        snowman = measure("⛄️", 48f)
        sleigh = measure("🛷", 72f)
    }
}
