package com.nexus.attendance.core.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nexus.attendance.MainActivity
import com.nexus.attendance.R

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "nexus_attendance_alerts"
        const val CHANNEL_ACTIVE_DUTY = "nexus_active_duty"
        private const val NOTIFICATION_ID_PUNCH = 1001
        private const val NOTIFICATION_ID_LEAVE = 1002
        private const val NOTIFICATION_ID_ONGOING_DUTY = 1003
        private const val NOTIFICATION_ID_CHECKOUT_PROMPT = 1004
    }

    fun ensureChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val alertsChannel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_desc)
        }
        val ongoingChannel = NotificationChannel(
            CHANNEL_ACTIVE_DUTY,
            "Active Duty Status",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Persistent notification while you are Checked In until you Check Out"
            setShowBadge(false)
        }
        manager.createNotificationChannel(alertsChannel)
        manager.createNotificationChannel(ongoingChannel)
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun openAppPendingIntent(requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun quickCheckOutPendingIntent(): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_QUICK_CHECKOUT
        }
        return PendingIntent.getBroadcast(
            context,
            201,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Persistent ongoing notification shown from Check-In until Check-Out.
     * Survives "Clear All" so the user always sees their active duty status.
     */
    fun showOngoingPunchInNotification(checkInTimeLabel: String) {
        if (!hasNotificationPermission()) return
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ACTIVE_DUTY)
            .setSmallIcon(R.drawable.ic_nexus_logo)
            .setContentTitle("NEXUS • Duty Active")
            .setContentText("Checked in at $checkInTimeLabel • Tap to Check Out")
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppPendingIntent(103))
            .addAction(R.drawable.ic_nexus_logo, "Check Out Now", quickCheckOutPendingIntent())
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_ONGOING_DUTY, notification)
        }
    }

    fun cancelOngoingPunchInNotification() {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_ONGOING_DUTY)
        }
    }

    fun sendCheckOutPrompt(title: String, message: String) {
        if (!hasNotificationPermission()) return
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nexus_logo)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(104))
            .addAction(R.drawable.ic_nexus_logo, "Check Out Now", quickCheckOutPendingIntent())
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_CHECKOUT_PROMPT, notification)
        }
    }

    fun sendPunchConfirmation(title: String, message: String) {
        if (!hasNotificationPermission()) return
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nexus_logo)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(101))
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_PUNCH, notification)
        }
    }

    fun sendLeaveUpdate(title: String, message: String) {
        if (!hasNotificationPermission()) return
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nexus_logo)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(102))
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_LEAVE, notification)
        }
    }
}
