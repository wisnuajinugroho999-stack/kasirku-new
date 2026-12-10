package com.example.sync

import com.example.data.local.SessionPreferences
import com.example.data.remote.CoinServerClient
import com.example.domain.model.CoinCacheCodec
import com.example.domain.model.CoinClientStatus
import com.example.domain.model.CoinErrorType
import com.example.domain.model.CoinPackage
import com.example.domain.model.CoinServerException
import com.example.domain.model.FALLBACK_COIN_PACKAGES
import com.example.domain.model.PendingCoinTransactionEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ResilientLayerState(
    val pendingOfflineCoinEvents: Int = 0,
    val lastRecoveryMessage: String = "",
    val lastRecoveryTimestampMs: Long = 0L,
    val isOfflineFallbackActive: Boolean = false
)

data class CoinPackagesSyncResult(
    val packages: List<CoinPackage>,
    val lastSyncMs: Long,
    val refreshedFromServer: Boolean
)

/**
 * Special Resilient Sync Layer:
 * 1) Keeps POS checkout uninterrupted during Cloud Supabase / Coin Server outages
 *    by queuing failed network operations safely in persistent storage.
 * 2) Automatically flushes queued operations idempotently once connection returns.
 * 3) Handles once-daily (24h) auto price synchronization for coin packages with safe local cache fallback.
 */
object ResilientCloudSyncLayer {

    private val coinQueueMutex = Mutex()
    private val _state = MutableStateFlow(ResilientLayerState())
    val state: StateFlow<ResilientLayerState> = _state.asStateFlow()

    fun isTransientOutage(errorType: CoinErrorType): Boolean {
        return errorType == CoinErrorType.OFFLINE_OR_TIMEOUT || errorType == CoinErrorType.SERVER_ERROR
    }

    fun isPackageSyncStale(
        lastSyncMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        intervalMs: Long = CoinCacheCodec.PACKAGE_SYNC_INTERVAL_MS
    ): Boolean {
        return lastSyncMs <= 0L || (nowMs - lastSyncMs) >= intervalMs
    }

    suspend fun loadCachedPackages(sessionPrefs: SessionPreferences): Pair<List<CoinPackage>, Long> {
        val (lastSyncMs, rawJson) = sessionPrefs.getCoinPackagesCache()
        val decoded = CoinCacheCodec.decodePackages(rawJson)
        val packages = if (decoded.isNotEmpty()) decoded else FALLBACK_COIN_PACKAGES
        return packages to lastSyncMs
    }

    suspend fun syncCoinPackagesIfStale(
        sessionPrefs: SessionPreferences,
        coinClient: CoinServerClient,
        force: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): CoinPackagesSyncResult {
        val (lastSyncMs, rawJson) = sessionPrefs.getCoinPackagesCache()
        val cached = CoinCacheCodec.decodePackages(rawJson).ifEmpty { FALLBACK_COIN_PACKAGES }
        if (!force && !isPackageSyncStale(lastSyncMs, nowMs)) {
            return CoinPackagesSyncResult(
                packages = cached,
                lastSyncMs = lastSyncMs,
                refreshedFromServer = false
            )
        }

        val remote = coinClient.getPackages().getOrNull()
        return if (!remote.isNullOrEmpty()) {
            val encoded = CoinCacheCodec.encodePackages(remote)
            sessionPrefs.saveCoinPackagesCache(nowMs, encoded)
            CoinPackagesSyncResult(
                packages = remote,
                lastSyncMs = nowMs,
                refreshedFromServer = true
            )
        } else {
            CoinPackagesSyncResult(
                packages = cached,
                lastSyncMs = lastSyncMs,
                refreshedFromServer = false
            )
        }
    }

    suspend fun enqueueOfflineCoinEvent(
        sessionPrefs: SessionPreferences,
        phone08: String,
        refCode: String,
        actionType: String = "TRANSAKSI"
    ): Int = coinQueueMutex.withLock {
        val existing = CoinCacheCodec.decodePendingEvents(sessionPrefs.getPendingCoinEventsJson())
        if (existing.any { it.refCode == refCode }) {
            _state.value = _state.value.copy(
                pendingOfflineCoinEvents = existing.size,
                isOfflineFallbackActive = true,
                lastRecoveryMessage = "Transaksi disimpan lokal. Akan disinkronkan otomatis saat online."
            )
            return@withLock existing.size
        }
        val updated = existing + PendingCoinTransactionEvent(
            refCode = refCode,
            phone08 = phone08,
            actionType = actionType,
            createdAtMs = System.currentTimeMillis()
        )
        sessionPrefs.savePendingCoinEventsJson(CoinCacheCodec.encodePendingEvents(updated))
        _state.value = _state.value.copy(
            pendingOfflineCoinEvents = updated.size,
            isOfflineFallbackActive = true,
            lastRecoveryMessage = "Transaksi disimpan lokal (${updated.size} antrean). Sinkron otomatis saat koneksi pulih."
        )
        updated.size
    }

    suspend fun flushPendingCoinEvents(
        sessionPrefs: SessionPreferences,
        coinClient: CoinServerClient
    ): Pair<Int, CoinClientStatus?> = coinQueueMutex.withLock {
        val events = CoinCacheCodec.decodePendingEvents(sessionPrefs.getPendingCoinEventsJson())
        if (events.isEmpty()) {
            _state.value = _state.value.copy(
                pendingOfflineCoinEvents = 0,
                isOfflineFallbackActive = false
            )
            return@withLock 0 to null
        }

        val remaining = mutableListOf<PendingCoinTransactionEvent>()
        var syncedCount = 0
        var latestClient: CoinClientStatus? = null

        for (idx in events.indices) {
            val ev = events[idx]
            val result = coinClient.consumeTransaction(ev.phone08, ev.refCode)
            if (result.isSuccess) {
                syncedCount++
                result.getOrNull()?.client?.let { latestClient = it }
            } else {
                val coinErr = result.exceptionOrNull() as? CoinServerException
                if (coinErr == null || isTransientOutage(coinErr.errorType)) {
                    remaining.addAll(events.subList(idx, events.size))
                    break
                } else {
                    sessionPrefs.appendOfflineCoinFailure(
                        com.example.domain.model.OfflineCoinFailureRecord(
                            id = "FAIL-${ev.refCode}-${System.currentTimeMillis()}",
                            refCode = ev.refCode,
                            actionType = ev.actionType,
                            phone08 = ev.phone08,
                            errorMessage = coinErr.message.ifBlank { "Event koin offline ditolak oleh server." },
                            failedAtMs = System.currentTimeMillis()
                        )
                    )
                    continue
                }
            }
        }

        val encodedRemaining = if (remaining.isEmpty()) "" else CoinCacheCodec.encodePendingEvents(remaining)
        sessionPrefs.savePendingCoinEventsJson(encodedRemaining)
        val nowMs = System.currentTimeMillis()
        _state.value = _state.value.copy(
            pendingOfflineCoinEvents = remaining.size,
            isOfflineFallbackActive = remaining.isNotEmpty(),
            lastRecoveryTimestampMs = if (syncedCount > 0) nowMs else _state.value.lastRecoveryTimestampMs,
            lastRecoveryMessage = when {
                syncedCount > 0 && remaining.isEmpty() ->
                    "Pulih & sinkron: $syncedCount antrean transaksi selesai dikirim ke cloud."
                remaining.isNotEmpty() ->
                    "${remaining.size} antrean transaksi lokal menunggu koneksi stabil."
                else -> _state.value.lastRecoveryMessage
            }
        )
        syncedCount to latestClient
    }
}
