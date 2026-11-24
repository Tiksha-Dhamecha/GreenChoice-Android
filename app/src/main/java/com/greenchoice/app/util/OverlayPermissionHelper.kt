package com.greenchoice.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Helper for checking and requesting the SYSTEM_ALERT_WINDOW (draw over other apps) permission.
 * This permission is required for the floating GreenChoice assistant.
 */
object OverlayPermissionHelper {

    /**
     * Returns true if the app currently has the overlay (draw over apps) permission.
     */
    fun hasOverlayPermission(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    /**
     * Opens the Android system settings page for the overlay permission.
     * The user must manually grant the permission there and return to the app.
     */
    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
