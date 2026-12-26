package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import com.thomaswiebe.jellytune.BuildConfig
import com.thomaswiebe.jellytune.core.AppSettings
import com.thomaswiebe.jellytune.core.LibraryStore
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.data.LyricsCache
import com.thomaswiebe.jellytune.player.PlayerController
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val sessionStore = SessionStore.instance ?: return
    val session by sessionStore.session.collectAsState()
    val scope = rememberCoroutineScope()

    var autoOpen by remember {
        mutableStateOf(AppSettings.shouldAutoOpenPlayer(context))
    }
    var audioDetails by remember {
        mutableStateOf(AppSettings.shouldShowAudioDetails(context))
    }
    var skipSplash by remember {
        mutableStateOf(AppSettings.shouldSkipSplash(context))
    }
    var automaticWhatsNew by remember {
        mutableStateOf(AppSettings.shouldShowAutomaticWhatsNew(context))
    }
    var circlePlayButton by remember {
        mutableStateOf(AppSettings.useCirclePlayPauseButton(context))
    }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var cacheCleared by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Profile
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(ThemeColors.accentGradient)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    (session?.userName ?: "?").take(1).uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    session?.userName ?: "Not signed in",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1
                )
                Text(
                    session?.displayServerName ?: "No server",
                    color = ThemeColors.textSecondary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFF1E9E4B).copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    "Connected",
                    color = Color(0xFF4CD08A),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                )
            }
        }

        // Playback
        SectionCard("Playback") {
            SettingRow(
                title = "Open player on play",
                subtitle = "Jump to Now Playing when a track starts",
                switch = { isChecked, onCheckedChange ->
                    Switch(
                        checked = isChecked,
                        onCheckedChange = {
                            AppSettings.setAutoOpenPlayer(context, it)
                            autoOpen = it
                            onCheckedChange(it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = ThemeColors.accent,
                            checkedThumbColor = Color.White
                        )
                    )
                },
                isChecked = autoOpen
            )
            Divider()
            SettingRow(
                title = "Audio details in lists",
                subtitle = "Bitrate and sample rate under album tracks",
                switch = { isChecked, onCheckedChange ->
                    Switch(
                        checked = isChecked,
                        onCheckedChange = {
                            AppSettings.setShowAudioDetails(context, it)
                            audioDetails = it
                            onCheckedChange(it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = ThemeColors.accent,
                            checkedThumbColor = Color.White
                        )
                    )
                },
                isChecked = audioDetails
            )
            Divider()
            SettingRow(
                title = "Circle play/pause button",
                subtitle = "Keep the button circular when paused too",
                switch = { isChecked, onCheckedChange ->
                    Switch(
                        checked = isChecked,
                        onCheckedChange = {
                            AppSettings.setCirclePlayPauseButton(context, it)
                            circlePlayButton = it
                            onCheckedChange(it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = ThemeColors.accent,
                            checkedThumbColor = Color.White
                        )
                    )
                },
                isChecked = circlePlayButton
            )
            Divider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Streaming quality",
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "Original file",
                    color = ThemeColors.textSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp
                )
            }
        }

        // Appearance
        SectionCard("Appearance") {
            SettingRow(
                title = "Skip launch splash",
                subtitle = "Go straight into the app — no splash animation or chime",
                switch = { isChecked, onCheckedChange ->
                    Switch(
                        checked = isChecked,
                        onCheckedChange = {
                            AppSettings.setSkipSplash(context, it)
                            skipSplash = it
                            onCheckedChange(it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = ThemeColors.accent,
                            checkedThumbColor = Color.White
                        )
                    )
                },
                isChecked = skipSplash
            )
        }

        // Library
        SectionCard("Library") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        scope.launch { LibraryStore.instance?.refreshLoaded() }
                    }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Refresh,
                    null,
                    tint = ThemeColors.accentBright,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(11.dp))
                Column {
                    Text(
                        "Refresh Library",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        "Reload library data from Jellyfin",
                        color = ThemeColors.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }
            Divider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        val loader = context.imageLoader
                        loader.memoryCache?.clear()
                        loader.diskCache?.clear()
                        cacheCleared = true
                    }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Delete,
                    null,
                    tint = ThemeColors.accentBright,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(11.dp))
                Column {
                    Text(
                        "Clear Artwork Cache",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        if (cacheCleared) "Cache cleared. Covers download again when needed."
                        else "Covers reload automatically when needed",
                        color = ThemeColors.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Updates
        val checking = UpdateManager.isChecking
        SectionCard("Updates") {
            SettingsActionRow(
                icon = Icons.Filled.Refresh,
                title = "Check for Updates",
                subtitle = if (checking) "Checking GitHub…"
                else "You're on Meteora Music ${BuildConfig.VERSION_NAME}",
                enabled = !checking,
                onClick = { UpdateManager.checkForUpdates() }
            )
            Divider()
            SettingRow(
                title = "Show release notes after updates",
                subtitle = "Automatically show the release-notes card once per new version",
                switch = { isChecked, onCheckedChange ->
                    Switch(
                        checked = isChecked,
                        onCheckedChange = {
                            AppSettings.setShowAutomaticWhatsNew(context, it)
                            automaticWhatsNew = it
                            onCheckedChange(it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = ThemeColors.accent,
                            checkedThumbColor = Color.White
                        )
                    )
                },
                isChecked = automaticWhatsNew
            )
            Divider()
            SettingsActionRow(
                icon = Icons.Filled.AutoAwesome,
                title = "What's New",
                subtitle = "Release notes from the latest GitHub release",
                enabled = !checking,
                onClick = { UpdateManager.showLatestWhatsNew() }
            )
        }

        // About
        SectionCard("About") {
            SettingValueRow(
                icon = Icons.Filled.Link,
                title = "Server address",
                value = session?.serverURL ?: "—"
            )
            Divider()
            SettingValueRow(
                icon = Icons.Filled.Storage,
                title = "Server version",
                value = session?.serverVersion ?: "—"
            )
            Divider()
            SettingValueRow(
                icon = Icons.Filled.Info,
                title = "App version",
                value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
            )
        }

        // Sign out
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(Color(0xFFE5484D).copy(alpha = 0.16f))
                .clickable { showSignOutDialog = true }
                .padding(vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Sign Out",
                color = Color(0xFFFF7A7E),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
        }

        Text(
            "Meteora Music · Made for your Jellyfin library",
            color = ThemeColors.textTertiary,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(6.dp))
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Sign out of ${session?.displayServerName ?: "Jellyfin"}?", color = Color.White) },
            text = {
                Text(
                    "Playback stops and the saved credentials are removed from this device.",
                    color = ThemeColors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSignOutDialog = false
                    PlayerController.stop()
                    LyricsCache.clear()
                    LibraryStore.reset()
                    sessionStore.signOut()
                    onBack()
                }) {
                    Text("Sign Out", color = Color(0xFFFF7A7E))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel", color = ThemeColors.textSecondary)
                }
            },
            containerColor = ThemeColors.surface
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            null,
            tint = ThemeColors.accentBright,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(11.dp))
        Column {
            Text(
                title,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Text(
                subtitle,
                color = ThemeColors.textSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            title.uppercase(),
            color = ThemeColors.textTertiary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.2.sp,
            modifier = Modifier.padding(start = 4.dp)
        )
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White.copy(alpha = 0.05f))
        ) {
            content()
        }
    }
}

@Composable
private fun SettingValueRow(icon: ImageVector, title: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            null,
            tint = ThemeColors.accentBright,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            color = Color.White,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp
        )
        Spacer(Modifier.weight(1f))
        Text(
            value,
            color = ThemeColors.textSecondary,
            fontWeight = FontWeight.Medium,
            fontSize = 13.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    isChecked: Boolean,
    switch: @Composable (Boolean, (Boolean) -> Unit) -> Unit
) {
    var checked by remember(isChecked) { mutableStateOf(isChecked) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = Color.White,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                color = ThemeColors.textSecondary,
                fontSize = 12.sp
            )
        }
        switch(checked) { checked = it }
    }
}

@Composable
private fun Divider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(ThemeColors.hairline)
    )
}
