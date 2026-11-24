package com.greenchoice.app.util

import android.content.Context
import android.content.SharedPreferences

/**
 * Lightweight SharedPreferences-backed store for persisting and observing
 * the running state of the Floating Assistant service across Activity restarts.
 *
 * Both the Service and the UI call this to stay in sync without a full
 * architecture component dependency.
 */
object ServiceStateManager {

    private const val PREFS_NAME = "greenchoice_service_prefs"
    private const val KEY_IS_RUNNING = "floating_assistant_running"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun setRunning(context: Context, running: Boolean) {
        prefs(context).edit().putBoolean(KEY_IS_RUNNING, running).apply()
    }

    fun isRunning(context: Context): Boolean =
        prefs(context).getBoolean(KEY_IS_RUNNING, false)
}
