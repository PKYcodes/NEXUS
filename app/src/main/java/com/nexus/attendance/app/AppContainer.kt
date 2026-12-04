package com.nexus.attendance.app

import android.content.Context
import com.nexus.attendance.core.util.AppUpdateManager
import com.nexus.attendance.core.util.BackupManager
import com.nexus.attendance.core.util.BrevoEmailService
import com.nexus.attendance.core.util.LocationHelper
import com.nexus.attendance.core.util.NotificationHelper
import com.nexus.attendance.core.util.ReportExporter
import com.nexus.attendance.data.local.datastore.PreferencesManager
import com.nexus.attendance.data.local.db.NexusDatabase
import com.nexus.attendance.data.remote.FirebaseCloudManager
import com.nexus.attendance.data.repository.NexusRepositoryImpl

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: NexusDatabase by lazy { NexusDatabase.getInstance(appContext) }
    val preferencesManager: PreferencesManager by lazy { PreferencesManager(appContext) }
    val firebaseCloudManager: FirebaseCloudManager by lazy { FirebaseCloudManager(appContext) }
    val locationHelper: LocationHelper by lazy { LocationHelper(appContext) }
    val notificationHelper: NotificationHelper by lazy { NotificationHelper(appContext) }
    val reportExporter: ReportExporter by lazy { ReportExporter(appContext) }
    val appUpdateManager: AppUpdateManager by lazy { AppUpdateManager(appContext) }
    val brevoEmailService: BrevoEmailService by lazy { BrevoEmailService() }
    val backupManager: BackupManager by lazy { BackupManager(appContext) }

    val repository: NexusRepositoryImpl by lazy {
        NexusRepositoryImpl(
            appContext = appContext,
            userDao = database.userDao(),
            attendanceDao = database.attendanceDao(),
            leaveDao = database.leaveDao(),
            salaryTransactionDao = database.salaryTransactionDao(),
            preferencesManager = preferencesManager,
            firebaseCloudManager = firebaseCloudManager,
            brevoEmailService = brevoEmailService
        )
    }
}
