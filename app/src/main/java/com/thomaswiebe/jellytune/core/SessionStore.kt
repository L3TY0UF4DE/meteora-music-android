package com.thomaswiebe.jellytune.core

import android.content.Context
import com.thomaswiebe.jellytune.data.JellyfinClient
import com.thomaswiebe.jellytune.data.JellyfinSession
import com.thomaswiebe.jellytune.player.PlaybackSnapshotStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class SessionStore(context: Context) {
    companion object {
        private const val PREFS = "meteora.general"
        private const val DEVICE_ID_KEY = "meteora.music.deviceID"

        @Volatile
        var instance: SessionStore? = null
            private set

        fun init(context: Context): SessionStore =
            instance ?: synchronized(this) {
                instance ?: SessionStore(context.applicationContext).also { instance = it }
            }
    }

    private val appContext = context.applicationContext
    private val _session = MutableStateFlow<JellyfinSession?>(null)
    val session: StateFlow<JellyfinSession?> = _session.asStateFlow()

    val deviceID: String

    init {
        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        deviceID = prefs.getString(DEVICE_ID_KEY, null) ?: run {
            val generated = UUID.randomUUID().toString()
            prefs.edit().putString(DEVICE_ID_KEY, generated).apply()
            generated
        }
        _session.value = CredentialStore.load(appContext)?.let { raw ->
            runCatching { Json { ignoreUnknownKeys = true }.decodeFromString<JellyfinSession>(raw) }.getOrNull()
        }
    }

    val isAuthenticated: Boolean
        get() = _session.value != null

    fun signIn(newSession: JellyfinSession) {
        _session.value = newSession
        CredentialStore.save(appContext, Json.encodeToString(newSession))
    }

    fun signOut() {
        _session.value = null
        CredentialStore.delete(appContext)
        PlaybackSnapshotStore.clear(appContext)
    }

    suspend fun refreshServerInfo() {
        val current = _session.value ?: return
        val client = client() ?: return
        val info = runCatching { client.serverInfo() }.getOrNull() ?: return
        var updated = current
        if (!info.serverName.isNullOrEmpty()) {
            updated = updated.copy(serverName = info.serverName)
        }
        if (!info.version.isNullOrEmpty()) {
            updated = updated.copy(serverVersion = info.version)
        }
        if (updated != current) signIn(updated)
    }

    fun client(): JellyfinClient? {
        val current = _session.value ?: return null
        return JellyfinClient(
            baseURL = current.serverURL,
            token = current.accessToken,
            deviceID = current.deviceID
        )
    }
}
