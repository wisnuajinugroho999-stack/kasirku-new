package com.example.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.data.local.SessionPreferences
import com.example.data.remote.KasirRepository
import com.example.data.remote.SupabaseSyncClient
import com.example.util.Formatters
import com.example.util.NetworkConnectivityMonitor
import kotlinx.coroutines.flow.first
import java.io.IOException

/**
 * Daily keep-alive ping worker so free-tier Supabase projects stay active and never auto-pause.
 */
class SupabaseKeepAliveWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val sessionPrefs = SessionPreferences(applicationContext)
        val session = sessionPrefs.sessionFlow.first()
        if (!session.isCloudDatabase) {
            return Result.success()
        }

        val url = sessionPrefs.getSupabaseUrl()
            .ifBlank { session.supabaseUrl }
            .ifBlank { session.databaseId.removePrefix("SUPABASE:") }
            .trim()
            .trimEnd('/')
        val key = SupabaseSyncClient.normalizeAnonKey(sessionPrefs.getSupabaseAnonKey())
            .ifBlank { SupabaseSyncClient.normalizeAnonKey(BuildConfig.SUPABASE_ANON_KEY) }

        val nowMs = System.currentTimeMillis()
        if (url.isBlank() || !url.startsWith("https://") || key.isBlank() || SupabaseSyncClient.isManagementToken(key)) {
            return Result.success()
        }
        if (!NetworkConnectivityMonitor.isNetworkAvailable(applicationContext)) {
            sessionPrefs.recordKeepAlivePing(nowMs, false, "Menunggu koneksi internet untuk ping harian")
            return Result.retry()
        }

        val pingRes = runCatching { SupabaseSyncClient.pingProject(url, key) }
        return pingRes.fold(
            onSuccess = { latencyMs ->
                sessionPrefs.recordKeepAlivePing(
                    timestampMs = nowMs,
                    success = true,
                    message = "Ping harian aktif (${Formatters.currentTime()}, ${latencyMs}ms)"
                )
                Result.success()
            },
            onFailure = { err ->
                val readable = SupabaseSyncClient.extractReadableError(err)
                sessionPrefs.recordKeepAlivePing(
                    timestampMs = nowMs,
                    success = false,
                    message = "Ping gagal: ${readable.take(120)}"
                )
                if (err is IOException || err.cause is IOException || runAttemptCount < 3) {
                    Result.retry()
                } else {
                    Result.success()
                }
            }
        )
    }
}
