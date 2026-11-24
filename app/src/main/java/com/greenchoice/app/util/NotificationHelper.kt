package com.greenchoice.app.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.greenchoice.app.MainActivity

/**
 * Creates and manages the notification channel and persistent foreground notification
 * for the GreenChoice Floating Assistant service.
 */
object NotificationHelper {

    const val CHANNEL_ID = "greenchoice_floating_assistant"
    const val NOTIFICATION_ID = 1001
    private const val CHANNEL_NAME = "GreenChoice Floating Assistant"
    private const val CHANNEL_DESCRIPTION =
        "Shows when the GreenChoice shopping assistant is active"

    /**
     * Creates the notification channel (safe to call multiple times – no-op if exists).
     * Must be called before showing any notification on Android 8+.
     */
    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW  // LOW = silent, no sound
        ).apply {
            description = CHANNEL_DESCRIPTION
            setShowBadge(false)
        }
        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    /**
     * Builds the persistent foreground notification shown while the assistant is active.
     */
    fun buildForegroundNotification(context: Context): Notification {
        // Tapping the notification brings the user back to MainActivity
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // "Stop" action lets the user dismiss the assistant from the notification shade
        val stopIntent = Intent(context, com.greenchoice.app.service.FloatingAssistantService::class.java).apply {
            action = com.greenchoice.app.service.FloatingAssistantService.ACTION_STOP
        }
        val pendingStop = PendingIntent.getService(
            context,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("GreenChoice Assistant is active")
            .setContentText("Floating assistant is running. Tap to open the app.")
            .setSmallIcon(android.R.drawable.ic_menu_compass)   // built-in icon (no custom asset needed)
            .setContentIntent(pendingOpen)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", pendingStop)
            .setOngoing(true)       // persistent – user cannot swipe away
            .setSilent(true)
            .build()
    }
}
