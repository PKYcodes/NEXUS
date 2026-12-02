package com.nexus.attendance.core.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nexus.attendance.NexusApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Handles 1-tap "Check Out Now" directly from the persistent Active Duty notification
 * without even opening the app.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_QUICK_CHECKOUT) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? NexusApplication ?: return@launch
                val repo = app.container.repository
                val locationLabel = if (app.container.locationHelper.hasLocationPermission()) {
                    app.container.locationHelper.captureCurrentLocation().getOrNull()?.label
                } else null

                val result = repo.checkOut(
                    date = LocalDate.now(),
                    timestampMillis = System.currentTimeMillis(),
                    locationLabel = locationLabel
                )
                result.onSuccess { saved ->
                    val timeStr = DateTimeUtils.formatEpochTime(saved.checkOutMillis)
                    val worked = DateTimeUtils.formatMinutesAsDuration(saved.workedMinutes)
                    app.container.notificationHelper.sendPunchConfirmation(
                        title = "NEXUS — Checked Out ($timeStr)",
                        message = "Duty completed • Worked $worked (${saved.status.label})"
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_QUICK_CHECKOUT = "com.nexus.attendance.ACTION_QUICK_CHECKOUT"
    }
}
