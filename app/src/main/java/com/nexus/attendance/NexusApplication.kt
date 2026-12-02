package com.nexus.attendance

import android.app.Application
import com.nexus.attendance.app.AppContainer
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.core.util.ShiftReminderScheduler
import com.nexus.attendance.widget.NexusPunchWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class NexusApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.ensureChannel()

        // Keep shift reminders & Home Screen widget synced after every app restart or OTA update
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val prefs = container.repository.preferencesFlow.first()
                val rules = container.repository.rulesFlow.first()
                ShiftReminderScheduler.syncReminders(this@NexusApplication, prefs.dailyReminderEnabled, rules)
                NexusPunchWidgetProvider.requestRefresh(this@NexusApplication)
                val todayRec = container.repository.observeTodayAttendance().first()
                if (todayRec != null && todayRec.checkOutMillis == null) {
                    container.notificationHelper.showOngoingPunchInNotification(
                        DateTimeUtils.formatEpochTime(todayRec.checkInMillis)
                    )
                }
            }
        }
    }
}
