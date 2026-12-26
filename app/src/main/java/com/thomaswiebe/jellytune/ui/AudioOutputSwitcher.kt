package com.thomaswiebe.jellytune.ui

import android.content.Context
import android.content.Intent
import android.media.MediaRouter2
import android.os.Build
import android.provider.Settings
import androidx.annotation.ChecksSdkIntAtLeast

/**
 * Opens the system audio-output picker when the platform has one. The SDK
 * metadata for MediaRouter2.showSystemOutputSwitcher says API 34 (not 30), so
 * older releases fall back to Bluetooth settings instead of calling a missing
 * method. No permission is required for either path.
 */
object AudioOutputSwitcher {
    const val SYSTEM_SWITCHER_MIN_SDK = 34

    enum class Result { SYSTEM_SWITCHER, BLUETOOTH_SETTINGS, UNAVAILABLE }

    @ChecksSdkIntAtLeast(api = SYSTEM_SWITCHER_MIN_SDK)
    fun usesSystemSwitcher(sdkInt: Int): Boolean = sdkInt >= SYSTEM_SWITCHER_MIN_SDK

    fun open(context: Context): Result {
        if (usesSystemSwitcher(Build.VERSION.SDK_INT)) {
            val shown = runCatching {
                MediaRouter2.getInstance(context).showSystemOutputSwitcher()
            }.getOrDefault(false)
            if (shown) return Result.SYSTEM_SWITCHER
        }

        return if (openBluetoothSettings(context)) {
            Result.BLUETOOTH_SETTINGS
        } else {
            Result.UNAVAILABLE
        }
    }

    private fun openBluetoothSettings(context: Context): Boolean = runCatching {
        context.startActivity(
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.isSuccess
}
