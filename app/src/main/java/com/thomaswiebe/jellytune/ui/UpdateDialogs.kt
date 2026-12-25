package com.thomaswiebe.jellytune.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.thomaswiebe.jellytune.update.ReleaseInfo
import com.thomaswiebe.jellytune.ui.theme.ThemeColors

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

@Composable
fun UpdateMessageDialog(message: UpdateMessage, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ThemeColors.surface,
        titleContentColor = Color.White,
        textContentColor = ThemeColors.textSecondary,
        title = { Text(message.title, fontWeight = FontWeight.Bold, fontSize = 20.sp) },
        text = { Text(message.body, fontSize = 14.sp, lineHeight = 20.sp) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK", color = ThemeColors.accentBright, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = message.linkURL?.let { url ->
            {
                TextButton(onClick = {
                    openExternalUrl(context, url)
                    onDismiss()
                }) {
                    Text(
                        message.linkLabel ?: "Open GitHub",
                        color = ThemeColors.accentBright,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    )
}

@Composable
fun UpdateAvailableDialog(
    release: ReleaseInfo,
    currentVersion: String,
    onUpdateNow: () -> Unit,
    onLater: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onLater,
        containerColor = ThemeColors.surface,
        titleContentColor = Color.White,
        textContentColor = ThemeColors.textSecondary,
        title = { Text("Update Available", fontWeight = FontWeight.Bold, fontSize = 20.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Meteora Music ${release.versionName} is available — you're on $currentVersion.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Text(
                    "Would you like to download and install it now?",
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Text(
                    "Android will download the APK and ask you to confirm the install. " +
                        "This is a debug-signed build: if Android reports a signature mismatch, " +
                        "you'll need to reinstall the app.",
                    color = ThemeColors.textTertiary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateNow,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = ThemeColors.accent)
            ) {
                Text("Update Now", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onLater) {
                Text("Later", color = ThemeColors.textSecondary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun UpdateDownloadDialog(release: ReleaseInfo, progress: Float) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        containerColor = ThemeColors.surface,
        titleContentColor = Color.White,
        title = { Text("Downloading Update", fontWeight = FontWeight.Bold, fontSize = 20.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = ThemeColors.accentBright,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "Meteora Music ${release.versionName}",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Text(
                            "Android will open the package installer when the download finishes.",
                            color = ThemeColors.textSecondary,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
                if (progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = ThemeColors.accentBright,
                        trackColor = Color.White.copy(alpha = 0.10f)
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = ThemeColors.accentBright,
                        trackColor = Color.White.copy(alpha = 0.10f)
                    )
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
fun InstallPermissionDialog(
    onOpenSettings: () -> Unit,
    onLater: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onLater,
        containerColor = ThemeColors.surface,
        titleContentColor = Color.White,
        textContentColor = ThemeColors.textSecondary,
        title = { Text("Allow App Installs", fontWeight = FontWeight.Bold, fontSize = 20.sp) },
        text = {
            Text(
                "Android needs your permission to install the downloaded update. On the next " +
                    "screen, enable “Allow from this source” for Meteora Music, then come back " +
                    "here to finish.",
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onOpenSettings,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = ThemeColors.accent)
            ) {
                Text("Open Settings", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onLater) {
                Text("Later", color = ThemeColors.textSecondary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
