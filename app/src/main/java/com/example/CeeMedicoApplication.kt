package com.example

import android.app.Application
import com.example.core.common.NotificationsHelper
import com.example.core.network.SyncWorker
import com.example.data.di.AppContainer

class CeeMedicoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationsHelper.createChannels(this)
        SyncWorker.schedulePeriodicSync(this)
    }
}
