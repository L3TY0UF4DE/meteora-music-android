package com.thomaswiebe.jellytune.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

// Brand tokens shared with the iOS and macOS apps.
object ThemeColors {
    val accent = Color(0xFFA361FC)
    val accentBright = Color(0xFFCAA3FF)
    val accentSoft = Color(0xFF5C3D9E)
    val cyan = Color(0xFF59D1FF)
    val pink = Color(0xFFFF6BBF)

    val background = Color(0xFF08070D)
    val surface = Color(0xFF1B1629)
    val surfaceStrong = Color(0xFF211A36)

    val textPrimary = Color.White
    val textSecondary = Color.White.copy(alpha = 0.62f)
    val textTertiary = Color.White.copy(alpha = 0.38f)

    val hairline = Color.White.copy(alpha = 0.08f)

    val accentGradient = listOf(Color(0xFFC28CFF), Color(0xFF8A52F2))
    val backgroundGradient = listOf(
        Color(0xFF20133C),
        Color(0xFF0F0A1F),
        Color(0xFF1A0F31)
    )
}

private val DarkColors = darkColorScheme(
    primary = ThemeColors.accent,
    onPrimary = Color.White,
    background = ThemeColors.background,
    onBackground = ThemeColors.textPrimary,
    surface = ThemeColors.surface,
    onSurface = ThemeColors.textPrimary,
    secondary = ThemeColors.accentBright,
    onSecondary = Color.White
)

@Composable
fun MeteoraTheme(content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current

    // Use the iPhone's point width (390 pt) as the reference, just as iOS
    // lays its screens out across available points. Narrower displays scale
    // the Compose density and type together; wider displays stay at 1x.
    // LocalConfiguration is measured with the real system density, so this
    // cannot feed back into its own scale calculation.
    val uiScale = (configuration.screenWidthDp / 390f).coerceIn(0.80f, 1f)

    CompositionLocalProvider(
        LocalDensity provides Density(
            density = density.density * uiScale,
            fontScale = density.fontScale
        )
    ) {
        MaterialTheme(
            colorScheme = DarkColors,
            typography = androidx.compose.material3.Typography(),
            content = content
        )
    }
}

/** Static ambient backdrop: deep aubergine gradient plus two soft brand glows. */
@Composable
fun AppBackground(modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val topGlowCenter = with(density) { Offset(230.dp.toPx(), 230.dp.toPx()) }
    val topGlowRadius = with(density) { 230.dp.toPx() }
    val startGlowCenter = with(density) { Offset(190.dp.toPx(), 190.dp.toPx()) }
    val startGlowRadius = with(density) { 190.dp.toPx() }
    val endGlowCenter = with(density) { Offset(215.dp.toPx(), 215.dp.toPx()) }
    val endGlowRadius = with(density) { 215.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(ThemeColors.backgroundGradient))
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 150.dp, y = (-110).dp)
                .size(460.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(ThemeColors.accent.copy(alpha = 0.22f), Color.Transparent),
                        center = topGlowCenter,
                        radius = topGlowRadius
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-120).dp, y = 120.dp)
                .size(380.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(ThemeColors.pink.copy(alpha = 0.16f), Color.Transparent),
                        center = startGlowCenter,
                        radius = startGlowRadius
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 120.dp, y = 110.dp)
                .size(430.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(ThemeColors.cyan.copy(alpha = 0.14f), Color.Transparent),
                        center = endGlowCenter,
                        radius = endGlowRadius
                    )
                )
        )
    }
}
