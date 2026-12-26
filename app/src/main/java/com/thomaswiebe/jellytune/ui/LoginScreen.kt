package com.thomaswiebe.jellytune.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thomaswiebe.jellytune.MainActivity
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.data.JellyfinClient
import com.thomaswiebe.jellytune.data.JellyfinError
import com.thomaswiebe.jellytune.data.JellyfinSession
import com.thomaswiebe.jellytune.ui.components.PrimaryPillButton
import com.thomaswiebe.jellytune.ui.theme.AppBackground
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    debugLogin: MainActivity.DebugLogin?,
    onSignedIn: (JellyfinSession) -> Unit
) {
    var server by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isConnecting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val sessionStore = SessionStore.instance

    suspend fun connect() {
        if (isConnecting) return
        val address = server.trim()
        val user = username.trim()
        if (address.isEmpty() || user.isEmpty()) return
        errorMessage = null
        val normalized = JellyfinClient.normalizeServerURL(address)
        if (normalized == null) {
            errorMessage = "That server address doesn't look like a valid URL."
            return
        }
        isConnecting = true
        try {
            val session = JellyfinClient.authenticate(
                serverURL = normalized,
                username = user,
                password = password,
                deviceID = sessionStore?.deviceID ?: ""
            )
            password = ""
            onSignedIn(session)
        } catch (e: Exception) {
            errorMessage = (e as? JellyfinError)?.message
                ?: (e.message ?: "Couldn't connect to the server.")
        } finally {
            isConnecting = false
        }
    }

    LaunchedEffect(debugLogin) {
        if (debugLogin != null) {
            server = debugLogin.server
            username = debugLogin.user
            password = debugLogin.pass
            connect()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier.size(210.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    ThemeColors.accent.copy(alpha = 0.34f),
                                    ThemeColors.accent.copy(alpha = 0.08f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Text(
                    "\uD83C\uDFB5",
                    fontSize = 84.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Text(
                "Your Jellyfin library,\nbeautifully yours.",
                color = ThemeColors.textSecondary,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(Modifier.height(26.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = server,
                    onValueChange = { server = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("http://192.168.1.10:8096") },
                    leadingIcon = { Icon(Icons.Filled.Storage, null, tint = ThemeColors.accentBright) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    ),
                    label = { Text("Server address") },
                    colors = fieldColors()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Username") },
                    leadingIcon = { Icon(Icons.Filled.Person, null, tint = ThemeColors.accentBright) },
                    singleLine = true,
                    label = { Text("Username") },
                    colors = fieldColors()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Password") },
                    leadingIcon = { Icon(Icons.Filled.Lock, null, tint = ThemeColors.accentBright) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Go
                    ),
                    label = { Text("Password") },
                    colors = fieldColors()
                )
            }

            if (errorMessage != null) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFFF8A3D).copy(alpha = 0.10f))
                        .padding(14.dp)
                ) {
                    Icon(
                        Icons.Filled.Warning,
                        null,
                        tint = Color(0xFFFFB84D),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        errorMessage.orEmpty(),
                        color = Color.White.copy(alpha = 0.88f),
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            PrimaryPillButton(
                label = if (isConnecting) "Connecting…" else "Connect",
                modifier = Modifier.fillMaxWidth(),
                onClick = { scope.launch { connect() } }
            )

            Spacer(Modifier.height(16.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "\uD83D\uDD12 Token stored securely in the Android Keystore",
                    color = ThemeColors.textTertiary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    "\uD83C\uDFB5 Streams directly from your server",
                    color = ThemeColors.textTertiary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = ThemeColors.accentBright,
    unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
    focusedLabelColor = ThemeColors.accentBright,
    unfocusedLabelColor = ThemeColors.textTertiary,
    cursorColor = ThemeColors.accentBright
)
