package com.thomaswiebe.jellytune

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import com.thomaswiebe.jellytune.core.LibraryStore
import com.thomaswiebe.jellytune.core.AppSettings
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.data.JellyfinClient
import com.thomaswiebe.jellytune.player.PlaybackSnapshotStore
import com.thomaswiebe.jellytune.player.PlayerService
import com.thomaswiebe.jellytune.ui.LaunchSplash
import com.thomaswiebe.jellytune.ui.LocalQueueFeedback
import com.thomaswiebe.jellytune.ui.LoginScreen
import com.thomaswiebe.jellytune.ui.HolidayGreetingDialog
import com.thomaswiebe.jellytune.ui.QueueFeedbackState
import com.thomaswiebe.jellytune.ui.QueueToastHost
import com.thomaswiebe.jellytune.ui.MainScreen
import com.thomaswiebe.jellytune.ui.SnowState
import com.thomaswiebe.jellytune.ui.SnowfallOverlay
import com.thomaswiebe.jellytune.ui.SantaGameDialog
import com.thomaswiebe.jellytune.ui.UpdateHost
import com.thomaswiebe.jellytune.ui.UpdateManager
import com.thomaswiebe.jellytune.ui.theme.MeteoraTheme
import com.thomaswiebe.jellytune.ui.theme.ThemeColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            // PlayerController attaches to the service itself in onCreate;
            // binding here keeps it alive while the UI is open.
        }

        override fun onServiceDisconnected(name: ComponentName?) = Unit
    }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        SessionStore.init(applicationContext)
        PlaybackSnapshotStore.init(applicationContext)
        bindService(
            Intent(this, PlayerService::class.java),
            serviceConnection,
            Context.BIND_AUTO_CREATE
        )

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            MeteoraTheme {
                val feedback = remember { QueueFeedbackState() }
                val context = LocalContext.current
                var showLaunch by rememberSaveable {
                    mutableStateOf(!AppSettings.shouldSkipSplash(context))
                }
                var showHolidayMessage by rememberSaveable { mutableStateOf(false) }
                var launchFlowReady by rememberSaveable { mutableStateOf(false) }

                LaunchedEffect(showLaunch) {
                    if (!showLaunch) {
                        if (!AppSettings.hasSeenHolidayMessage(context)) {
                            delay(360)
                            showHolidayMessage = true
                        } else {
                            launchFlowReady = true
                        }
                    }
                }

                // Update checks and What's New wait until the splash and (when
                // shown) the one-time holiday note have settled.
                LaunchedEffect(launchFlowReady) {
                    if (!launchFlowReady) return@LaunchedEffect
                    delay(600)
                    UpdateManager.runLaunchChecks(context)
                }

                CompositionLocalProvider(LocalQueueFeedback provides feedback) {
                    Box(Modifier.fillMaxSize()) {
                        AppRoot(debugLogin = debugLoginRequest(intent))

                        AnimatedVisibility(
                            visible = showLaunch,
                            modifier = Modifier.fillMaxSize(),
                            exit = fadeOut(tween(300))
                        ) {
                            LaunchSplash(onFinished = { showLaunch = false })
                        }

                        if (showHolidayMessage) {
                            HolidayGreetingDialog(
                                onDismiss = {
                                    AppSettings.markHolidayMessageSeen(context)
                                    showHolidayMessage = false
                                    launchFlowReady = true
                                }
                            )
                        }

                        QueueToastHost(feedback)

                        if (SnowState.enabled) {
                            SnowfallOverlay()
                        }

                        if (SnowState.showGame) {
                            SantaGameDialog(onClose = { SnowState.closeGame() })
                        }

                        UpdateHost()
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        unbindService(serviceConnection)
        super.onDestroy()
    }

    data class DebugLogin(val server: String, val user: String, val pass: String)

    /** Debug-only auto-login via intent extras, matching the iOS METEORA_* env. */
    private fun debugLoginRequest(intent: Intent?): DebugLogin? {
        if (!BuildConfig.DEBUG) return null
        val server = intent?.getStringExtra("server") ?: return null
        val user = intent?.getStringExtra("user") ?: return null
        val pass = intent?.getStringExtra("pass") ?: return null
        return DebugLogin(server, user, pass)
    }
}

@Composable
fun AppRoot(debugLogin: MainActivity.DebugLogin?) {
    val sessionStore = SessionStore.instance ?: return
    val session by sessionStore.session.collectAsState()
    val appContext = LocalContext.current.applicationContext

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ThemeColors.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val currentSession = session
            if (currentSession != null) {
                // A persisted session skips the sign-in callback, so make sure the
                // library store for this user exists before the main UI composes.
                val client = remember(currentSession) {
                    JellyfinClient(
                        baseURL = currentSession.serverURL,
                        token = currentSession.accessToken,
                        deviceID = currentSession.deviceID
                    )
                }
                val current = LibraryStore.instance
                if (current == null || current.userID != currentSession.userID) {
                    LibraryStore.create(client, currentSession.userID, appContext)
                }
                MainScreen()
            } else {
                LoginScreen(
                    debugLogin = debugLogin,
                    onSignedIn = { newSession ->
                        sessionStore.signIn(newSession)
                        LibraryStore.reset()
                        val client = JellyfinClient(
                            baseURL = newSession.serverURL,
                            token = newSession.accessToken,
                            deviceID = newSession.deviceID
                        )
                        LibraryStore.create(client, newSession.userID, appContext)
                    }
                )
            }
        }
    }
}
