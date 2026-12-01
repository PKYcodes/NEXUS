package com.nexus.attendance

import android.app.Application
import com.nexus.attendance.app.AppContainer

class NexusApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.ensureChannel()
    }
}
