package com.example

import android.app.Application
import androidx.work.Configuration
import androidx.work.WorkManager
import com.example.core.network.SyncWorker
import com.example.di.AppContainer

class DapurBumbuJawaApp : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        runCatching {
            if (!WorkManager.isInitialized()) {
                WorkManager.initialize(this, workManagerConfiguration)
            }
            SyncWorker.schedulePeriodicSync(this)
        }
    }
}
