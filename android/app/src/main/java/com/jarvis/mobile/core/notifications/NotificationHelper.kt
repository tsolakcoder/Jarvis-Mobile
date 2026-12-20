package com.jarvis.mobile.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class NotificationHelper(private val context: Context) {

    fun ensureChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(CHANNEL_REMINDERS, "Reminders & Timers", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_AGENTS, "Agents & Workflows", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_SYSTEM, "System Alerts", NotificationManager.IMPORTANCE_LOW)
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun show(channelId: String, title: String, message: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify((System.currentTimeMillis() and 0xFFFF).toInt(), notification)
        return true
    }

    companion object {
        const val CHANNEL_REMINDERS = "jarvis_reminders"
        const val CHANNEL_AGENTS = "jarvis_agents"
        const val CHANNEL_SYSTEM = "jarvis_system"
    }
}
