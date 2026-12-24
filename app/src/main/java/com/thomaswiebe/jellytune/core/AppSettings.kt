package com.thomaswiebe.jellytune.core

import android.content.Context

/** Shared app preferences, mirroring the iOS SettingsKeys. */
object AppSettings {
    private const val PREFS = "meteora.settings"
    const val KEY_AUTO_OPEN_PLAYER = "meteora.autoOpenNowPlaying"
    const val KEY_SHOW_AUDIO_DETAILS = "meteora.showAudioDetails"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Android mirrors the iOS default: open the full player on first play. */
    fun shouldAutoOpenPlayer(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_OPEN_PLAYER, true)

    fun setAutoOpenPlayer(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_OPEN_PLAYER, value).apply()
    }

    fun shouldShowAudioDetails(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SHOW_AUDIO_DETAILS, true)

    fun setShowAudioDetails(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_SHOW_AUDIO_DETAILS, value).apply()
    }

    // Selected music library, scoped to the signed-in account and server.
    private fun librarySelectionKey(userID: String, serverURL: String): String =
        "meteora.selectedLibrary.$userID@$serverURL"

    fun selectedLibrary(context: Context, userID: String, serverURL: String): String? =
        prefs(context).getString(librarySelectionKey(userID, serverURL), null)

    fun setSelectedLibrary(
        context: Context,
        userID: String,
        serverURL: String,
        libraryID: String?
    ) {
        val edit = prefs(context).edit()
        val key = librarySelectionKey(userID, serverURL)
        if (libraryID == null) edit.remove(key) else edit.putString(key, libraryID)
        edit.apply()
    }
}
