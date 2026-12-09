package com.bipul.fintrack

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.bipul.fintrack.BuildConfig
import com.bipul.fintrack.data.local.database.DatabaseInitializer
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

class DiagnosticWorkerFactory(
    private val hiltWorkerFactory: HiltWorkerFactory
) : WorkerFactory() {

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? {
        Log.d("DiagnosticWorkerFactory", ">>> createWorker requested for: $workerClassName")
        val worker = hiltWorkerFactory.createWorker(appContext, workerClassName, workerParameters)
        if (worker != null) {
            Log.d("DiagnosticWorkerFactory", ">>> SUCCESS: HiltWorkerFactory instantiated $workerClassName")
        } else {
            Log.e("DiagnosticWorkerFactory", ">>> FAILURE: HiltWorkerFactory returned NULL for $workerClassName! Worker is not registered in Hilt map.")
        }
        return worker
    }
}

@HiltAndroidApp
class FinTrackApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var databaseInitializer: DatabaseInitializer

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() {
            Log.d("FinTrackApp", "Providing WorkManager Configuration with DiagnosticWorkerFactory")
            return Configuration.Builder()
                .setWorkerFactory(DiagnosticWorkerFactory(workerFactory))
                .build()
        }

    override fun onCreate() {
        super.onCreate()
        Log.d("FinTrackApp", "FinTrackApplication onCreate starting")

        if (WorkManager.isInitialized()) {
            val errorMsg = "FATAL: WorkManager was already initialized before FinTrackApplication.onCreate()! Default WorkManagerInitializer is active."
            Log.e("FinTrackApp", errorMsg)
            if (BuildConfig.DEBUG) {
                throw IllegalStateException(errorMsg)
            }
        } else {
            WorkManager.initialize(this, workManagerConfiguration)
            Log.d("FinTrackApp", "WorkManager successfully initialized with DiagnosticWorkerFactory in onCreate()")
        }

        databaseInitializer.initialize()
        com.bipul.fintrack.util.notification.NotificationHelper.createNotificationChannel(this)
        Log.d("FinTrackApp", "FinTrackApplication onCreate finished. HiltWorkerFactory injected: ${::workerFactory.isInitialized}")
    }
}
