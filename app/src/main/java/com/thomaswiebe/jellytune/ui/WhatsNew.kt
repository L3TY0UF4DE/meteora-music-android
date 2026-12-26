package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.thomaswiebe.jellytune.update.ReleaseInfo
import com.thomaswiebe.jellytune.ui.theme.ThemeColors

data class WhatsNewInfo(
    val version: String,
    val notes: String,
    val releaseURL: String?
) {
    /** Computed once: the digest keeps only the short "What's new" bullets. */
    val bullets: List<String> = WhatsNewDigest.bullets(notes).let { digested ->
        if (notes.contains("christmas", ignoreCase = true) &&
            digested.none { it.contains("easter egg", ignoreCase = true) }
        ) {
            digested + WhatsNewDigest.CHRISTMAS_EGG_HINT
        } else {
            digested
        }
    }
}

fun whatsNewInfo(release: ReleaseInfo): WhatsNewInfo =
    WhatsNewInfo(
        version = release.versionName,
        notes = release.notes,
        releaseURL = release.releaseURL
    )

/**
 * The full release body carries install notes and a checksum. The in-app card
 * keeps only the short "What's new" bullets plus the Christmas hint as its own
 * bullet; the GitHub button carries the rest.
 */
object WhatsNewDigest {
    const val CHRISTMAS_EGG_HINT =
        "There's a Christmas easter egg hidden in this release. Hint: hold the snowflake button. 🎄"

    private val metadataMarkers = listOf(
        "sha-256",
        "version ",
        "build ",
        "android 8",
        "android 9",
        "android 10",
        "android 11",
        "android 12",
        "android 13",
        "android 14",
        "android 15",
        "debug-signed",
        "signed with",
        "sideload",
        "universal build",
        "install:",
        "minimum android",
        "requires android"
    )

    private fun bulletText(line: String): String? = when {
        line.startsWith("- ") -> line.drop(2)
        line.startsWith("* ") -> line.drop(2)
        else -> null
    }

    private fun looksLikeReleaseMetadata(text: String): Boolean {
        val lower = text.lowercase()
        return metadataMarkers.any { lower.contains(it) }
    }

    fun bullets(notes: String): List<String> {
        val lines = notes.lines().map { it.trim() }
        val bullets = mutableListOf<String>()
        var inWhatsNewSection = false

        for (line in lines) {
            val lower = line.lowercase().replace('’', '\'')

            if (lower.contains("what's new") || lower.contains("whats new")) {
                inWhatsNewSection = true
                continue
            }

            if (!inWhatsNewSection) continue
            if (line.isEmpty()) continue

            val text = bulletText(line)
            if (text != null) {
                // Full install notes often follow the What's new bullets as a
                // second bullet list. Stop before those reach the short card.
                if (looksLikeReleaseMetadata(text)) break
                bullets += text
            } else if (bullets.isNotEmpty()) {
                break
            }
        }

        val eggLine = lines.firstOrNull { it.lowercase().contains("easter egg") }
        if (eggLine != null && bullets.none { it.lowercase().contains("easter egg") }) {
            bullets += (bulletText(eggLine) ?: eggLine).trim()
        }

        if (bullets.isEmpty()) {
            for (line in lines) {
                val text = bulletText(line) ?: continue
                if (looksLikeReleaseMetadata(text)) continue
                bullets += text
            }
        }

        if (bullets.isEmpty()) {
            lines.firstOrNull { it.isNotEmpty() }?.let { bullets += it.replace("**", "") }
        }

        return bullets
    }
}

private fun inlineMarkdown(text: String): String {
    val links = Regex("\\[([^\\]]+)]\\([^)]+\\)")
    return links.replace(text, "$1")
        .replace("**", "")
        .replace("`", "")
}

/** Modal post-update release notes card, also opened from Settings → What's New. */
@Composable
fun WhatsNewDialog(info: WhatsNewInfo, onDismiss: () -> Unit, onDisable: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            val cardHeight = minOf(maxHeight * 0.88f, 560.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(cardHeight)
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF33215C), Color(0xFF160E29)))
                    )
                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 14.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(ThemeColors.accent.copy(alpha = 0.26f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = ThemeColors.accentBright,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "WHAT'S NEW",
                            color = Color.White.copy(alpha = 0.50f),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            "Meteora Music ${info.version}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close What's New",
                            tint = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.10f))
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 16.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(11.dp)
                ) {
                    if (info.bullets.isEmpty()) {
                        Text(
                            "The latest release doesn't list any notes in the app. Open GitHub for the full details.",
                            color = Color.White.copy(alpha = 0.82f),
                            fontSize = 14.sp
                        )
                    } else {
                        info.bullets.forEach { bullet ->
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    "•",
                                    color = ThemeColors.accentBright,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Spacer(Modifier.width(9.dp))
                                Text(
                                    inlineMarkdown(bullet),
                                    color = Color.White.copy(alpha = 0.82f),
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                )
                            }
                        }
                    }
                }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.10f))
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (info.releaseURL != null) {
                        TextButton(
                            onClick = {
                                runCatching { uriHandler.openUri(info.releaseURL) }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                "View more details on GitHub",
                                color = ThemeColors.accentBright,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp
                            )
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Button(
                        onClick = onDismiss,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = ThemeColors.accent)
                    ) {
                        Text("Continue", fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(onClick = onDisable) {
                        Text(
                            "Don't show again",
                            color = Color.White.copy(alpha = 0.48f),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        }
    }
}
