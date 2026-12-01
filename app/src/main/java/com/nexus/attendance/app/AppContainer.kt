package com.nexus.attendance.app

import android.content.Context
import com.nexus.attendance.core.util.LocationHelper
import com.nexus.attendance.core.util.NotificationHelper
import com.nexus.attendance.core.util.ReportExporter
import com.nexus.attendance.data.local.datastore.PreferencesManager
import com.nexus.attendance.data.local.db.NexusDatabase
import com.nexus.attendance.data.repository.NexusRepositoryImpl

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: NexusDatabase by lazy { NexusDatabase.getInstance(appContext) }
    val preferencesManager: PreferencesManager by lazy { PreferencesManager(appContext) }
    val locationHelper: LocationHelper by lazy { LocationHelper(appContext) }
    val notificationHelper: NotificationHelper by lazy { NotificationHelper(appContext) }
    val reportExporter: ReportExporter by lazy { ReportExporter(appContext) }

    val repository: NexusRepositoryImpl by lazy {
        NexusRepositoryImpl(
            attendanceDao = database.attendanceDao(),
            leaveDao = database.leaveDao(),
            preferencesManager = preferencesManager
        )
    }
}
