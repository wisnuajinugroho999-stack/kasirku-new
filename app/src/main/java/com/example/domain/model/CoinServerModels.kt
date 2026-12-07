package com.example.domain.model

import com.example.BuildConfig

data class CoinServerConfig(
    val serverCode: String = cleanEnvValue(BuildConfig.VITE_SERVER_CODE, DEFAULT_SERVER_CODE),
    val clientAccessKey: String = cleanEnvValue(BuildConfig.VITE_APP_SIGNATURE, DEFAULT_APP_SIGNATURE),
    val supabaseUrl: String = cleanEnvValue(BuildConfig.VITE_SUPABASE_URL, DEFAULT_SUPABASE_URL).trimEnd('/'),
    val supabaseAnonKey: String = cleanEnvValue(BuildConfig.VITE_SUPABASE_ANON_KEY, DEFAULT_SUPABASE_ANON_KEY)
) {
    companion object {
        const val DEFAULT_SUPABASE_URL = "https://sougwmixswttcmhmpkru.supabase.co"
        const val DEFAULT_SUPABASE_ANON_KEY =
            "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InNvdWd3bWl4c3d0dGNtaG1wa3J1Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTY2MzE3NDQsImV4cCI6MjExMjIwNzc0NH0.VeNCIUmeKbXPFnsxAKqpMKjagnJKqlrkhDMKgnhQ1yM"
        const val DEFAULT_SERVER_CODE = "SRV-CSH-2026-MAIN"
        const val DEFAULT_APP_SIGNATURE = "CS-WEB-APK-2026-SIG"

        private fun cleanEnvValue(raw: String?, fallback: String): String {
            val cleaned = raw.orEmpty().trim().removeSurrounding("\"").trim()
            return cleaned.ifBlank { fallback }
        }
    }
}

enum class CoinErrorType {
    INVALID_PHONE,
    MAINTENANCE,
    CLIENT_BLOCKED,
    NEXT_DAY_BLOCKED,
    INSUFFICIENT_COINS,
    OFFLINE_OR_TIMEOUT,
    SERVER_ERROR
}

class CoinServerException(
    val errorType: CoinErrorType,
    override val message: String
) : Exception(message)

data class CoinClientStatus(
    val noWa: String = "",
    val customerName: String = "",
    val coinFree: Int = 0,
    val coinReguler: Int = 0,
    val coinCadangan: Int = 0,
    val totalCoins: Int = 0,
    val isUnlimited: Boolean = false,
    val unlimitedUntil: String? = null,
    val freeResetMonth: String = "",
    val lowCoinWarning: Boolean = false,
    val cadanganTerpakai: Int = 0,
    val cadanganResetAt: String = "",
    val stopNextDay: Boolean = false,
    val isBlockedNextDay: Boolean = false,
    val stopTriggeredDate: String? = null,
    val usedCoinAccumulator: Int = 0,
    val serverPurchaseUnits: Int = 0
) {
    val usableCoins: Int
        get() = maxOf(totalCoins, (coinFree + coinReguler + coinCadangan).coerceAtLeast(0))

    val isLowWarning: Boolean
        get() = !isUnlimited && (lowCoinWarning || (usableCoins in 1..15))

    val isExhaustedOrBlocked: Boolean
        get() = !isUnlimited && (isBlockedNextDay || stopNextDay || usableCoins <= 0)
}

data class CoinPaymentInfo(
    val adminWa: String = "081234567890",
    val bankName: String = "BCA",
    val bankAccountNo: String = "1234567890",
    val bankAccountName: String = "PT Coin Server Nusantara",
    val qrCodeUrl: String = "",
    val defaultFreeCoins: Int = 300,
    val defaultCadanganCoins: Int = 100
)

data class CoinOrderSummary(
    val orderCode: String,
    val packageId: String = "",
    val packageName: String = "",
    val packageType: String = "",
    val amountIdr: Long = 0L,
    val status: String = "PENDING",
    val createdAt: String = "",
    val qrPayload: String = "",
    val qrCodeUrl: String = "",
    val bankName: String = "",
    val bankAccountNo: String = "",
    val bankAccountName: String = "",
    val adminWa: String = ""
)

data class CoinPackage(
    val id: String,
    val name: String,
    val packageType: String, // "COIN", "UNLIMITED", "NEGO"
    val coinAmount: Int = 0,
    val durationMonths: Int = 0,
    val priceIdr: Long = 0L,
    val description: String = "",
    val sortOrder: Int = 0
) {
    val isNego: Boolean
        get() = packageType.equals("NEGO", ignoreCase = true) || priceIdr <= 0L
}

data class CoinStatusSnapshot(
    val client: CoinClientStatus = CoinClientStatus(),
    val paymentInfo: CoinPaymentInfo = CoinPaymentInfo(),
    val recentOrders: List<CoinOrderSummary> = emptyList(),
    val serverTimeJakarta: String = "",
    val fetchedAtMs: Long = System.currentTimeMillis()
)

data class CoinConsumeResult(
    val success: Boolean,
    val actionType: String,
    val coinsCharged: Int,
    val client: CoinClientStatus? = null,
    val message: String = ""
)

data class CoinCreateOrderResult(
    val order: CoinOrderSummary,
    val paymentInfo: CoinPaymentInfo,
    val message: String = ""
)

data class CoinUiState(
    val phone08: String = "",
    val isLoadingStatus: Boolean = false,
    val isCoinActionBusy: Boolean = false,
    val isCreatingOrder: Boolean = false,
    val statusSnapshot: CoinStatusSnapshot? = null,
    val packages: List<CoinPackage> = FALLBACK_COIN_PACKAGES,
    val activeOrder: CoinOrderSummary? = null,
    val lastError: String? = null,
    val lastErrorType: CoinErrorType? = null,
    val lastUpdatedLabel: String = ""
) {
    val isPhoneConfirmed: Boolean get() = phone08.isNotBlank()
}

val FALLBACK_COIN_PACKAGES = listOf(
    CoinPackage(
        id = "pkg-300",
        name = "Paket 300 Coin",
        packageType = "COIN",
        coinAmount = 300,
        durationMonths = 0,
        priceIdr = 29_000L,
        description = "Tambahan 300 Coin Reguler untuk transaksi dan ekspor laporan.",
        sortOrder = 1
    ),
    CoinPackage(
        id = "pkg-600",
        name = "Paket 600 Coin",
        packageType = "COIN",
        coinAmount = 600,
        durationMonths = 0,
        priceIdr = 49_000L,
        description = "Tambahan 600 Coin Reguler lebih hemat untuk operasional toko aktif.",
        sortOrder = 2
    ),
    CoinPackage(
        id = "pkg-1200",
        name = "Paket 1.200 Coin",
        packageType = "COIN",
        coinAmount = 1200,
        durationMonths = 0,
        priceIdr = 99_000L,
        description = "Tambahan 1.200 Coin Reguler untuk usaha dengan volume transaksi tinggi.",
        sortOrder = 3
    ),
    CoinPackage(
        id = "pkg-unl-1m",
        name = "Paket 1 Bulan Unlimited Coin",
        packageType = "UNLIMITED",
        coinAmount = 0,
        durationMonths = 1,
        priceIdr = 43_000L,
        description = "Bebas transaksi & ekspor tanpa potongan coin selama 1 bulan penuh.",
        sortOrder = 4
    ),
    CoinPackage(
        id = "pkg-unl-3m",
        name = "Paket 3 Bulan Unlimited Coin",
        packageType = "UNLIMITED",
        coinAmount = 0,
        durationMonths = 3,
        priceIdr = 149_000L,
        description = "Bebas transaksi & ekspor tanpa potongan coin selama 3 bulan.",
        sortOrder = 5
    ),
    CoinPackage(
        id = "pkg-unl-1y",
        name = "Paket 1 Tahun Unlimited Coin",
        packageType = "NEGO",
        coinAmount = 0,
        durationMonths = 12,
        priceIdr = 0L,
        description = "Nego langsung via WhatsApp Admin Server. Harga pasti lebih terjangkau dibanding langganan jangka pendek berulang.",
        sortOrder = 6
    )
)
