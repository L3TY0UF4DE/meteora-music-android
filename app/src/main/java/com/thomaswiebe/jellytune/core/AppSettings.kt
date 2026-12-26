package com.thomaswiebe.jellytune.core

import android.content.Context

/** Shared app preferences, mirroring the iOS SettingsKeys. */
object AppSettings {
    private const val PREFS = "meteora.settings"
    const val KEY_AUTO_OPEN_PLAYER = "meteora.autoOpenNowPlaying"
    const val KEY_SHOW_AUDIO_DETAILS = "meteora.showAudioDetails"
    const val KEY_HAS_SEEN_HOLIDAY_MESSAGE = "meteora.hasSeenHolidayMessage2026"
    const val KEY_SKIP_SPLASH = "meteora.skipLaunchSplash"
    const val KEY_AUTOMATIC_WHATS_NEW = "meteora.automaticWhatsNew"
    const val KEY_CIRCLE_PLAY_BUTTON = "meteora.circlePlayPauseButton"
    const val KEY_LAST_SEEN_VERSION = "meteora.lastSeenVersion"
    const val KEY_LAST_UPDATE_CHECK = "meteora.lastAutomaticUpdateCheck"
    const val KEY_SKIPPED_UPDATE_TAG = "meteora.skippedUpdateTag"
    const val KEY_PLAYER_VOLUME = "meteora.playerVolume"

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

    fun hasSeenHolidayMessage(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HAS_SEEN_HOLIDAY_MESSAGE, false)

    fun markHolidayMessageSeen(context: Context) {
        prefs(context).edit().putBoolean(KEY_HAS_SEEN_HOLIDAY_MESSAGE, true).apply()
    }

    /** When on, MainActivity skips LaunchSplash (and its chime) entirely. */
    fun shouldSkipSplash(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SKIP_SPLASH, false)

    fun setSkipSplash(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_SKIP_SPLASH, value).apply()
    }

    /** When on, a new version's release-notes card appears once automatically. */
    fun shouldShowAutomaticWhatsNew(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTOMATIC_WHATS_NEW, true)

    fun setShowAutomaticWhatsNew(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTOMATIC_WHATS_NEW, value).apply()
    }

    fun useCirclePlayPauseButton(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CIRCLE_PLAY_BUTTON, false)

    fun setCirclePlayPauseButton(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_CIRCLE_PLAY_BUTTON, value).apply()
    }


    fun playerVolume(context: Context): Float =
        prefs(context).getFloat(KEY_PLAYER_VOLUME, 1f).coerceIn(0f, 1f)

    fun setPlayerVolume(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_PLAYER_VOLUME, value.coerceIn(0f, 1f)).apply()
    }

    // Release notes / update checking.
    fun lastSeenVersion(context: Context): String? =
        prefs(context).getString(KEY_LAST_SEEN_VERSION, null)

    fun setLastSeenVersion(context: Context, version: String) {
        prefs(context).edit().putString(KEY_LAST_SEEN_VERSION, version).apply()
    }

    fun lastAutomaticUpdateCheck(context: Context): Long =
        prefs(context).getLong(KEY_LAST_UPDATE_CHECK, 0L)

    fun setLastAutomaticUpdateCheck(context: Context, atMillis: Long) {
        prefs(context).edit().putLong(KEY_LAST_UPDATE_CHECK, atMillis).apply()
    }

    fun skippedUpdateTag(context: Context): String? =
        prefs(context).getString(KEY_SKIPPED_UPDATE_TAG, null)

    fun setSkippedUpdateTag(context: Context, tag: String) {
        prefs(context).edit().putString(KEY_SKIPPED_UPDATE_TAG, tag).apply()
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
