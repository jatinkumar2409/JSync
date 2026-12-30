package com.example.jsync.core.helpers

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings

object DeviceIdHelper {
    /**
     * Returns the device's SSAID (Settings.Secure.ANDROID_ID), which on Android 8.0+
     * is scoped per app signing key, user profile, and device and persists across reinstalls.
     */
    @SuppressLint("HardwareIds")
    fun getDeviceId(context: Context): String {
        return Settings.Secure.getString(
            context.applicationContext.contentResolver,
            Settings.Secure.ANDROID_ID
        )?.trim().orEmpty()
    }
}
