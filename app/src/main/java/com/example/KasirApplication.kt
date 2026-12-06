package com.example

import android.app.Application
import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.example.sync.SupabaseKeepAliveWorker
import com.example.sync.SupabaseSyncWorker
import com.example.sync.SyncCoordinator
import com.example.sync.SyncNotificationHelper

class KasirApplication : Application(), Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(KasirWorkerFactory())
            .build()

    override fun onCreate() {
        super.onCreate()
        SyncNotificationHelper.ensureChannel(applicationContext)
        SyncCoordinator.ensurePeriodicBackgroundSync(applicationContext)
        SyncCoordinator.ensureDailyKeepAlivePing(applicationContext)

        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    SyncCoordinator.onAppForeground(applicationContext)
                }

                override fun onStop(owner: LifecycleOwner) {
                    SyncCoordinator.onAppBackground(applicationContext)
                }
            }
        )
    }

    companion object {
        @Volatile
        var isActiveProcessDemoSession: Boolean = false
    }
}

class KasirWorkerFactory : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? {
        return when (workerClassName) {
            LEGACY_SHEETS_WORKER_CLASS -> LegacySheetsRetirementWorker(appContext, workerParameters)
            SupabaseSyncWorker::class.java.name -> SupabaseSyncWorker(appContext, workerParameters)
            SupabaseKeepAliveWorker::class.java.name -> SupabaseKeepAliveWorker(appContext, workerParameters)
            else -> null
        }
    }

    internal class LegacySheetsRetirementWorker(
        appContext: Context,
        workerParams: WorkerParameters
    ) : CoroutineWorker(appContext, workerParams) {
        override suspend fun doWork(): Result {
            runCatching {
                WorkManager.getInstance(applicationContext).cancelWorkById(id)
            }
            return Result.success()
        }
    }

    companion object {
        const val LEGACY_SHEETS_WORKER_CLASS = "com.example.sync.SheetsSyncWorker"
    }
}
