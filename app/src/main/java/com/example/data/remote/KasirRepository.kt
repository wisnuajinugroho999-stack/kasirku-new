package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.BuildConfig
import com.example.KasirApplication
import com.example.data.local.ActivityLogEntity
import com.example.data.local.CashFlowEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.KasirDao
import com.example.data.local.ProductDiscountEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PromoVoucherEntity
import com.example.data.local.SalesReturnEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.StockMovementEntity
import com.example.data.local.StockOpnameEntity
import com.example.data.local.StoreSettingsEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionItemEntity
import com.example.data.local.TutupKasirEntity
import com.example.data.local.UserEntity
import com.example.domain.model.ActivityLog
import com.example.domain.model.CartItem
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.Customer
import com.example.domain.model.DemoAccountProfile
import com.example.domain.model.LoyaltyConfig
import com.example.domain.model.Product
import com.example.domain.model.ProductDiscount
import com.example.domain.model.PromoVoucher
import com.example.domain.model.ReturnCalculator
import com.example.domain.model.ReturnJsonCodec
import com.example.domain.model.ReturnResolutionMode
import com.example.domain.model.ReturnedLineItem
import com.example.domain.model.SalesReturnRecord
import com.example.domain.model.SessionState
import com.example.domain.model.ShiftClosingRecord
import com.example.domain.model.StockMovement
import com.example.domain.model.StockOpnameRecord
import com.example.domain.model.StoreSettings
import com.example.domain.model.Supplier
import com.example.domain.model.TransactionRecord
import com.example.domain.model.UserAccount
import com.example.domain.model.WarehouseSummary
import com.example.sync.SyncCoordinator
import com.example.util.FinancialTotalImportBundle
import com.example.util.Formatters
import com.example.util.NetworkConnectivityMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

enum class StartupDestination {
    MODE_SELECT,
    SETUP,
    LOGIN,
    OWNER_MAIN,
    KASIR_MAIN
}

data class OpnameDraftEntry(
    val product: Product,
    val stokFisik: Int,
    val catatan: String = ""
)

/**
 * Unified offline-first repository backed by Room (local SQLite),
 * Supabase PostgreSQL + Storage (cloud sync), Local Limited (20 trx/day), and Ephemeral Demo Mode.
 */
class KasirRepository(
    private val context: Context,
    private val dao: KasirDao,
    private val sessionPrefs: SessionPreferences,
    private val networkMonitor: NetworkConnectivityMonitor = NetworkConnectivityMonitor(context)
) {
    companion object {
        private val syncMutex = Mutex()

        const val DEMO_DB_ID = "DEMO_MODE_DB"
        const val LOCAL_LIMITED_DB_ID = "LOCAL_LIMITED_DB"
        const val DEMO_OWNER_ID = "USR-OWNER"
        const val DEMO_KASIR_ID = "USR-KASIR-DEMO"
        const val MAX_DEMO_PRODUCTS = Int.MAX_VALUE
        const val MAX_DEMO_CATEGORIES = Int.MAX_VALUE
        const val MAX_DEMO_TRANSACTIONS = 10
        const val MAX_LOCAL_DAILY_TRANSACTIONS = 20

        val DEMO_ACCOUNTS = listOf(
            DemoAccountProfile(
                id = DEMO_OWNER_ID,
                role = "Owner",
                displayName = "Owner Demo",
                subtitle = "Pemilik Usaha & Manajemen Penuh",
                username = "owner",
                accessBadge = "Akses Penuh",
                highlights = listOf(
                    "Dashboard omzet, profit & grafik arus kas",
                    "Manajemen produk, gudang, diskon & AI",
                    "Riwayat penjualan, laporan Excel/PDF & loyalitas",
                    "Kelola karyawan, layanan & seluruh pengaturan"
                )
            ),
            DemoAccountProfile(
                id = DEMO_KASIR_ID,
                role = "Karyawan",
                displayName = "Karyawan Demo",
                subtitle = "Kasir POS & Operasional Harian",
                username = "karyawan",
                accessBadge = "Operasional POS",
                highlights = listOf(
                    "Transaksi POS cepat + scan barcode/QR",
                    "Bayar terpisah (1 struk) & gabung pesanan",
                    "Data pelanggan, retur penjualan & tutup kasir",
                    "Cetak struk thermal & kirim nota WhatsApp"
                )
            )
        )

        fun countDistinctCategories(products: List<Product>): Int =
            products.map { it.kategori.trim().ifBlank { "Umum" }.lowercase() }.toSet().size

        fun validateDemoProductSave(
            @Suppress("UNUSED_PARAMETER") existingProducts: List<Product>,
            @Suppress("UNUSED_PARAMETER") editingProductId: String?,
            @Suppress("UNUSED_PARAMETER") category: String
        ): String? = null // Mode Demo memiliki akses penuh untuk produk; data terhapus saat keluar aplikasi

        fun validateDemoBatchProducts(
            @Suppress("UNUSED_PARAMETER") existingProducts: List<Product>,
            @Suppress("UNUSED_PARAMETER") incomingProducts: List<Product>
        ): String? = null

        fun validateDemoNewTransaction(existingTransactionsCount: Int): String? {
            return if (existingTransactionsCount >= MAX_DEMO_TRANSACTIONS) {
                "Mode Demo dibatasi maksimal $MAX_DEMO_TRANSACTIONS transaksi. Hubungkan database Supabase untuk transaksi tanpa batas."
            } else {
                null
            }
        }

        fun validateLocalDailyQuota(todayCount: Int): String? {
            return if (todayCount >= MAX_LOCAL_DAILY_TRANSACTIONS) {
                "Kuota Database Lokal hari ini ($MAX_LOCAL_DAILY_TRANSACTIONS transaksi/hari) sudah habis. Gunakan Database Cloud Supabase untuk transaksi tanpa batas."
            } else {
                null
            }
        }

        fun computeWarehouseSummary(
            products: List<Product>,
            lowStockThreshold: Int = 5
        ): WarehouseSummary {
            val trackedProducts = products.filter { !it.isUnlimitedStock }
            val totalUnit = trackedProducts.sumOf { it.stok.coerceAtLeast(0) }
            val totalAssetModal = trackedProducts.sumOf { it.hargaBeli * it.stok.coerceAtLeast(0) }
            val totalAssetJual = trackedProducts.sumOf { it.hargaJual * it.stok.coerceAtLeast(0) }
            val outOfStock = trackedProducts.count { it.stok <= 0 }
            val lowStock = trackedProducts.count { it.stok in 1..lowStockThreshold }
            return WarehouseSummary(
                totalSku = products.size,
                totalUnit = totalUnit,
                totalAssetModal = totalAssetModal,
                totalAssetJual = totalAssetJual,
                outOfStockCount = outOfStock,
                lowStockCount = lowStock
            )
        }
    }

    val sessionFlow: Flow<SessionState> = sessionPrefs.sessionFlow
    val usersFlow: Flow<List<UserAccount>> = dao.observeUsers().map { list -> list.map { it.toDomain() } }
    val customersFlow: Flow<List<Customer>> = dao.observeCustomers().map { list -> list.map { it.toDomain() } }
    val productsFlow: Flow<List<Product>> = dao.observeProducts().map { list -> list.map { it.toDomain() } }
    val transactionsFlow: Flow<List<TransactionRecord>> = dao.observeTransactions().map { list -> list.map { it.toDomain() } }
    val cashFlowsFlow: Flow<List<CashFlowRecord>> = dao.observeCashFlows().map { list -> list.map { it.toDomain() } }
    val suppliersFlow: Flow<List<Supplier>> = dao.observeSuppliers().map { list -> list.map { it.toDomain() } }
    val stockMovementsFlow: Flow<List<StockMovement>> = dao.observeStockMovements().map { list -> list.map { it.toDomain() } }
    val stockOpnamesFlow: Flow<List<StockOpnameRecord>> = dao.observeStockOpnames().map { list -> list.map { it.toDomain() } }
    val productDiscountsFlow: Flow<List<ProductDiscount>> = dao.observeProductDiscounts().map { list -> list.map { it.toDomain() } }
    val activityLogsFlow: Flow<List<ActivityLog>> = dao.observeActivityLogs().map { list -> list.map { it.toDomain() } }
    val tutupKasirFlow: Flow<List<ShiftClosingRecord>> = dao.observeTutupKasir().map { list -> list.map { it.toDomain() } }
    val promoVouchersFlow: Flow<List<PromoVoucher>> = dao.observePromoVouchers().map { list -> list.map { it.toDomain() } }
    val salesReturnsFlow: Flow<List<SalesReturnRecord>> = dao.observeSalesReturns().map { list -> list.map { it.toDomain() } }
    val loyaltyConfigFlow: Flow<LoyaltyConfig> = sessionPrefs.loyaltyConfigFlow

    val pendingSyncCountFlow: Flow<Int> = combine(
        listOf(
            dao.observePendingSyncProducts().map { "products" to it.size },
            dao.observePendingSyncTransactions().map { "transactions" to it.size },
            dao.observePendingSyncCustomers().map { "customers" to it.size },
            dao.observePendingSyncCashFlows().map { "cash_flows" to it.size },
            dao.observePendingSyncUsers().map { "users" to it.size },
            dao.observePendingSyncSuppliers().map { "suppliers" to it.size },
            dao.observePendingSyncStockMovements().map { "stock_movements" to it.size },
            dao.observePendingSyncStockOpnames().map { "stock_opname" to it.size },
            dao.observePendingSyncProductDiscounts().map { "product_discounts" to it.size },
            dao.observePendingSyncActivityLogs().map { "activity_logs" to it.size },
            dao.observePendingSyncTutupKasir().map { "tutup_kasir" to it.size },
            dao.observePendingSyncPromoVouchers().map { "promo_vouchers" to it.size },
            dao.observePendingSyncSalesReturns().map { "sales_returns" to it.size }
        )
    ) { pairs ->
        pairs.toList()
    }.combine(SyncCoordinator.unavailableOptionalTables) { pairs, unavailable ->
        pairs to unavailable
    }.combine(networkMonitor.isOnline) { (pairs, unavailable), online ->
        pairs.sumOf { (table, count) ->
            if (online && table in unavailable) 0 else count
        }
    }.distinctUntilChanged()

    fun searchProductsFlow(query: String): Flow<List<Product>> =
        dao.searchProducts(query).map { list -> list.map { it.toDomain() } }

    fun searchCustomersFlow(query: String): Flow<List<Customer>> =
        dao.searchCustomers(query).map { list -> list.map { it.toDomain() } }

    val storeSettingsFlow: Flow<StoreSettings> = combine(
        dao.observeStoreSettings(),
        sessionPrefs.printerConfigFlow,
        sessionPrefs.waConfigFlow
    ) { entity, printerCfg, waCfg ->
        val (printerAddr, printerName, showLogo) = printerCfg
        val (waNumber, waBusiness) = waCfg
        entity?.toDomain(showLogo, printerAddr, printerName)?.copy(
            waStoreNumber = waNumber,
            waPreferBusiness = waBusiness
        ) ?: StoreSettings(
            tampilLogo = showLogo,
            printerAddress = printerAddr,
            printerName = printerName,
            waStoreNumber = waNumber,
            waPreferBusiness = waBusiness
        )
    }

    /**
     * Validates and immediately persists manual Supabase URL + Anon Key credentials locally,
     * ensuring the Owner can copy/share them to Kasir devices and enter login right away.
     */
    suspend fun saveSupabaseManualCredentials(
        rawUrl: String,
        rawAnonKey: String
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = rawUrl.trim().trimEnd('/').ifBlank { SupabaseSyncClient.DEFAULT_SUPABASE_URL }
            if (!cleanUrl.startsWith("https://")) {
                throw IllegalArgumentException("URL Supabase harus diawali https:// (contoh: ${SupabaseSyncClient.DEFAULT_SUPABASE_URL})")
            }
            val cleanKey = SupabaseSyncClient.normalizeAnonKey(rawAnonKey)
            if (cleanKey.isBlank()) {
                throw IllegalArgumentException("Supabase Anon / Publishable Key wajib diisi terlebih dahulu.")
            }
            if (SupabaseSyncClient.isManagementToken(cleanKey)) {
                throw IllegalArgumentException("Kode berawalan 'sbp_' adalah Access Token. Gunakan tombol 'Konfig & Hubungkan 1 Klik' untuk mengubahnya menjadi Anon Key.")
            }

            sessionPrefs.saveSupabaseConfig(cleanUrl, cleanKey)
            sessionPrefs.saveDatabaseConnection(
                connectionLabel = "supabase@kasirku.app",
                supabaseUrl = cleanUrl,
                storageBucket = SupabaseSyncClient.STORAGE_BUCKET_IMAGES,
                databaseId = SupabaseSyncClient.buildDatabaseTag(cleanUrl),
                isDemoMode = false
            )
            KasirApplication.isActiveProcessDemoSession = false
            ensureLocalOwnerUserIfEmpty("supabase@kasirku.app")
            cleanUrl to cleanKey
        }
    }

    suspend fun connectSupabaseDatabase(
        rawUrl: String,
        rawAnonKey: String,
        connectionLabel: String = "supabase@kasirku.app",
        onProgress: (String) -> Unit
    ): Result<SessionState> = withContext(Dispatchers.IO) {
        runCatching {
            val resolvedLabel = connectionLabel.trim().ifBlank { "supabase@kasirku.app" }
            var cleanUrl = rawUrl.trim().trimEnd('/').ifBlank { SupabaseSyncClient.DEFAULT_SUPABASE_URL }
            var cleanKey = SupabaseSyncClient.normalizeAnonKey(rawAnonKey)
                .ifBlank { SupabaseSyncClient.normalizeAnonKey(BuildConfig.SUPABASE_ANON_KEY) }
            if (cleanKey.isBlank()) {
                throw IllegalStateException("Token Akun Supabase (sbp_...) atau Anon Key belum diisi. Gunakan One-Click Setup atau Pengaturan Manual.")
            }

            if (SupabaseSyncClient.isManagementToken(cleanKey)) {
                onProgress("Mengambil Supabase URL & Anon Key otomatis dari akun Supabase...")
                val explicitCustomUrl = rawUrl.trim().trimEnd('/')
                val preferredRef = if (explicitCustomUrl.isNotBlank() &&
                    explicitCustomUrl != SupabaseSyncClient.DEFAULT_SUPABASE_URL
                ) {
                    Regex("https://([a-zA-Z0-9-]+)\\.supabase\\.co")
                        .find(explicitCustomUrl)
                        ?.groupValues
                        ?.getOrNull(1)
                        .orEmpty()
                } else {
                    ""
                }
                val (resolvedUrl, resolvedKey) = SupabaseSyncClient.fetchProjectCredentials(
                    managementToken = cleanKey,
                    preferredRef = preferredRef
                )
                cleanUrl = resolvedUrl
                cleanKey = resolvedKey
                // Save resolved URL & Anon Key immediately (never store sbp_ management token!)
                sessionPrefs.saveSupabaseConfig(cleanUrl, cleanKey)
            } else if (cleanUrl.startsWith("https://")) {
                sessionPrefs.saveSupabaseConfig(cleanUrl, cleanKey)
            }

            onProgress("Menguji koneksi & verifikasi database Supabase...")
            SupabaseSyncClient.testConnection(cleanUrl, cleanKey)

            sessionPrefs.saveSupabaseConfig(cleanUrl, cleanKey)
            sessionPrefs.saveDatabaseConnection(
                connectionLabel = resolvedLabel,
                supabaseUrl = cleanUrl,
                storageBucket = SupabaseSyncClient.STORAGE_BUCKET_IMAGES,
                databaseId = SupabaseSyncClient.buildDatabaseTag(cleanUrl),
                isDemoMode = false
            )
            KasirApplication.isActiveProcessDemoSession = false
            ensureLocalOwnerUserIfEmpty(resolvedLabel)

            onProgress("Menyinkronkan data Supabase dengan database lokal...")
            SyncCoordinator.clearUnavailableOptionalTablesCache()
            val bridgeRes = syncMutex.withLock {
                SupabaseSyncBridge.syncAllTables(dao, sessionPrefs, cleanUrl, cleanKey, forceFullReconcile = true)
            }
            SyncCoordinator.updateUnavailableOptionalTables(bridgeRes.missingOptionalTables)
            sessionPrefs.sessionFlow.first()
        }
    }

    private suspend fun ensureLocalOwnerUserIfEmpty(emailLabel: String) {
        val isCloud = isCloudSyncEnabled()
        val (savedOwnerName, savedOwnerPhoto) = sessionPrefs.getSavedOwnerProfileBackup()
        if (dao.getUsersOnce().isEmpty()) {
            dao.upsertUser(
                UserEntity(
                    id = "USR-OWNER",
                    nama = savedOwnerName,
                    username = "owner",
                    password = "owner123",
                    role = "Owner",
                    email = emailLabel.ifBlank { "supabase@kasirku.app" },
                    fotoUrl = savedOwnerPhoto,
                    pendingSync = isCloud
                )
            )
        }
        val currentSettings = dao.getStoreSettingsOnce()
        val storeBackup = sessionPrefs.getSavedStoreProfileBackup()
        if (currentSettings == null && storeBackup.namaWarung.isNotBlank()) {
            dao.upsertStoreSettings(
                StoreSettingsEntity(
                    id = 1,
                    namaWarung = storeBackup.namaWarung,
                    alamat = storeBackup.alamat,
                    noTelepon = storeBackup.noTelepon,
                    catatanStruk = storeBackup.catatanStruk.ifBlank { "Terima kasih telah berbelanja!" },
                    logoUrl = "",
                    printerModul = "v1",
                    printerTipe = "Bluetooth",
                    kertasUkuran = "58mm",
                    tampilAlamat = true,
                    tampilTelp = true,
                    pendingSync = isCloud
                )
            )
        }
    }

    suspend fun syncAll(): Result<Unit> = withContext(Dispatchers.IO) {
        syncBidirectional().map { Unit }
    }

    suspend fun syncUsersOnly(): Result<Unit> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCatching {
                val session = sessionPrefs.sessionFlow.first()
                if (!session.isCloudDatabase) {
                    return@runCatching
                }
                if (!networkMonitor.isCurrentlyOnline()) {
                    throw IOException("Tidak ada koneksi internet.")
                }
                val url = sessionPrefs.getSupabaseUrl()
                    .ifBlank { session.supabaseUrl }
                    .ifBlank { session.databaseId.removePrefix("SUPABASE:") }
                    .ifBlank { SupabaseSyncClient.DEFAULT_SUPABASE_URL }
                val key = sessionPrefs.getSupabaseAnonKey()
                    .ifBlank { SupabaseSyncClient.normalizeAnonKey(BuildConfig.SUPABASE_ANON_KEY) }
                if (key.isBlank()) {
                    throw IllegalStateException("Supabase Anon Key belum dikonfigurasi.")
                }
                SupabaseSyncBridge.syncUsersOnly(dao, sessionPrefs, url, key)
                Unit
            }
        }
    }

    suspend fun syncPendingOfflineData(): Result<Int> = withContext(Dispatchers.IO) {
        syncBidirectional()
    }

    suspend fun hasPendingLocalChanges(): Boolean =
        hasRetryablePendingLocalChanges(emptySet())

    suspend fun hasRetryablePendingLocalChanges(
        ignoredOptionalTables: Set<String> = emptySet()
    ): Boolean = withContext(Dispatchers.IO) {
        val coreCount = dao.observePendingSyncProducts().first().size +
            dao.observePendingSyncTransactions().first().size +
            dao.observePendingSyncCustomers().first().size +
            dao.observePendingSyncCashFlows().first().size +
            dao.observePendingSyncUsers().first().size
        val optionalCount =
            (if ("suppliers" in ignoredOptionalTables) 0 else dao.observePendingSyncSuppliers().first().size) +
            (if ("stock_movements" in ignoredOptionalTables) 0 else dao.observePendingSyncStockMovements().first().size) +
            (if ("stock_opname" in ignoredOptionalTables) 0 else dao.observePendingSyncStockOpnames().first().size) +
            (if ("product_discounts" in ignoredOptionalTables) 0 else dao.observePendingSyncProductDiscounts().first().size) +
            (if ("activity_logs" in ignoredOptionalTables) 0 else dao.observePendingSyncActivityLogs().first().size) +
            (if ("tutup_kasir" in ignoredOptionalTables) 0 else dao.observePendingSyncTutupKasir().first().size) +
            (if ("promo_vouchers" in ignoredOptionalTables) 0 else dao.observePendingSyncPromoVouchers().first().size) +
            (if ("sales_returns" in ignoredOptionalTables) 0 else dao.observePendingSyncSalesReturns().first().size)

        coreCount > 0 ||
            optionalCount > 0 ||
            sessionPrefs.getPendingDeletedProducts().isNotEmpty() ||
            sessionPrefs.getPendingDeletedUsers().isNotEmpty() ||
            sessionPrefs.getPendingDeletedTransactions().isNotEmpty() ||
            sessionPrefs.getPendingDeletedCustomers().isNotEmpty() ||
            sessionPrefs.getPendingDeletedCashFlows().isNotEmpty() ||
            ("suppliers" !in ignoredOptionalTables && sessionPrefs.getPendingDeletedSuppliers().isNotEmpty()) ||
            ("product_discounts" !in ignoredOptionalTables && sessionPrefs.getPendingDeletedDiscounts().isNotEmpty()) ||
            ("promo_vouchers" !in ignoredOptionalTables && sessionPrefs.getPendingDeletedVouchers().isNotEmpty()) ||
            ("sales_returns" !in ignoredOptionalTables && sessionPrefs.getPendingDeletedReturns().isNotEmpty()) ||
            sessionPrefs.isPendingResetSaldo()
    }

    /**
     * Bidirectional sync between local Room storage and Supabase PostgreSQL.
     * Local offline changes (pendingSync = true, pending deletions, pending reset) are merged
     * cleanly so neither local offline work nor remote updates are lost.
     */
    suspend fun syncBidirectional(forceFullReconcile: Boolean = false): Result<Int> =
        syncBidirectionalDetailed(forceFullReconcile).map { it.syncedChanges }

    suspend fun syncBidirectionalDetailed(forceFullReconcile: Boolean = false): Result<SyncBridgeResult> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCatching {
                val session = sessionPrefs.sessionFlow.first()
                if (session.isDemoMode || session.databaseId == DEMO_DB_ID || session.isLocalLimitedMode || session.databaseId == LOCAL_LIMITED_DB_ID) {
                    return@runCatching SyncBridgeResult(0)
                }
                if (!session.isDatabaseConnected || session.databaseId.isBlank()) {
                    throw IllegalStateException("Database Supabase belum terhubung.")
                }
                if (!networkMonitor.isCurrentlyOnline()) {
                    throw IOException("Tidak ada koneksi internet.")
                }

                val url = sessionPrefs.getSupabaseUrl()
                    .ifBlank { session.supabaseUrl }
                    .ifBlank { session.databaseId.removePrefix("SUPABASE:") }
                    .ifBlank { SupabaseSyncClient.DEFAULT_SUPABASE_URL }
                val key = sessionPrefs.getSupabaseAnonKey()
                    .ifBlank { SupabaseSyncClient.normalizeAnonKey(BuildConfig.SUPABASE_ANON_KEY) }
                if (key.isBlank()) {
                    throw IllegalStateException("Supabase Anon Key belum dikonfigurasi.")
                }

                SupabaseSyncBridge.syncAllTables(dao, sessionPrefs, url, key, forceFullReconcile)
            }
        }
    }

    // --- Image Upload to Supabase Storage ("kasir-images") with local offline fallback ---

    suspend fun uploadProductImage(uri: Uri, prefix: String = "img"): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = sessionPrefs.sessionFlow.first()
                val bytes = compressUriToJpeg(uri)
                val fileName = "${prefix}_${System.currentTimeMillis()}.jpg"

                if (!session.isCloudDatabase || !networkMonitor.isCurrentlyOnline()) {
                    return@runCatching saveBytesLocally(fileName, bytes)
                }

                val url = sessionPrefs.getSupabaseUrl()
                    .ifBlank { session.supabaseUrl }
                    .ifBlank { session.databaseId.removePrefix("SUPABASE:") }
                    .ifBlank { SupabaseSyncClient.DEFAULT_SUPABASE_URL }
                val key = sessionPrefs.getSupabaseAnonKey()
                    .ifBlank { SupabaseSyncClient.normalizeAnonKey(BuildConfig.SUPABASE_ANON_KEY) }
                if (key.isBlank()) {
                    return@runCatching saveBytesLocally(fileName, bytes)
                }

                runCatching {
                    SupabaseSyncClient.uploadImage(url, key, fileName, bytes)
                }.getOrElse {
                    saveBytesLocally(fileName, bytes)
                }
            }
        }

    private fun saveBytesLocally(fileName: String, bytes: ByteArray): String {
        val dir = File(context.filesDir, "local_images").apply { mkdirs() }
        val dest = File(dir, fileName)
        dest.writeBytes(bytes)
        return Uri.fromFile(dest).toString()
    }

    private fun compressUriToJpeg(uri: Uri): ByteArray {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Gagal membaca gambar yang dipilih.")
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            return rawBytes
        }
        val maxSide = 800
        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > maxSide * 2 || boundsOpts.outHeight / sampleSize > maxSide * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return rawBytes
        val scale = minOf(1f, maxSide.toFloat() / maxOf(decoded.width, decoded.height))
        val target = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            decoded
        }
        val out = ByteArrayOutputStream()
        target.compress(Bitmap.CompressFormat.JPEG, 82, out)
        if (target !== decoded) {
            target.recycle()
        }
        decoded.recycle()
        return out.toByteArray()
    }

    // --- CRUD Sync Helpers (Offline-first Room + Background Supabase Sync) ---

    suspend fun upsertUser(user: UserAccount): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = sessionPrefs.sessionFlow.first()
            val isCloud = isCloudSyncEnabled()
            if (user.isOwner && !session.isDemoMode && session.databaseId != DEMO_DB_ID) {
                sessionPrefs.saveOwnerProfileBackup(user.nama, user.fotoUrl)
            }
            dao.upsertUser(UserEntity.fromDomain(user, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteUser(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteUserById(userId)
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedUser(userId)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun upsertCustomer(customer: Customer): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertCustomer(CustomerEntity.fromDomain(customer, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteCustomer(customerId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteCustomerById(customerId)
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedCustomer(customerId)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteCustomersBatch(customerIds: Collection<String>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (customerIds.isEmpty()) return@runCatching
            dao.deleteCustomersByIds(customerIds.toList())
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedCustomers(customerIds)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    private suspend fun resolveOrUpsertCustomerFromTransaction(
        existingCustomerId: String?,
        customerName: String,
        customerPhone: String,
        totalHarga: Long,
        status: String,
        pendingSync: Boolean,
        saveNewCustomer: Boolean,
        pointsEarned: Int = 0,
        pointsRedeemed: Int = 0,
        creditUsed: Long = 0L
    ): CustomerEntity? {
        val cleanName = customerName.trim()
        val cleanPhone = customerPhone.trim()
        val existing = when {
            !existingCustomerId.isNullOrBlank() -> dao.getCustomerById(existingCustomerId)
            cleanPhone.isNotBlank() -> dao.getCustomerByPhone(cleanPhone)
            cleanName.isNotBlank() -> dao.getCustomerByName(cleanName)
            else -> null
        }

        if (existing == null && (!saveNewCustomer || (cleanName.isBlank() && cleanPhone.isBlank()))) {
            return null
        }

        val now = System.currentTimeMillis()
        val isHutang = status.equals("Hutang", ignoreCase = true)
        val updatedEntity = if (existing != null) {
            existing.copy(
                nama = cleanName.ifBlank { existing.nama },
                noTelepon = cleanPhone.ifBlank { existing.noTelepon },
                totalTransaksi = existing.totalTransaksi + 1,
                totalBelanja = existing.totalBelanja + totalHarga,
                totalHutang = if (isHutang) existing.totalHutang + totalHarga else existing.totalHutang,
                loyaltyPoints = (existing.loyaltyPoints - pointsRedeemed.coerceAtLeast(0) + pointsEarned.coerceAtLeast(0))
                    .coerceAtLeast(0),
                creditBalance = (existing.creditBalance - creditUsed.coerceAtLeast(0L)).coerceAtLeast(0L),
                updatedAtMs = now,
                pendingSync = pendingSync
            )
        } else {
            CustomerEntity(
                id = Formatters.generateId("CST"),
                nama = cleanName.ifBlank { cleanPhone },
                noTelepon = cleanPhone,
                totalTransaksi = 1,
                totalBelanja = totalHarga,
                totalHutang = if (isHutang) totalHarga else 0L,
                loyaltyPoints = pointsEarned.coerceAtLeast(0),
                creditBalance = 0L,
                updatedAtMs = now,
                pendingSync = pendingSync
            )
        }
        dao.upsertCustomer(updatedEntity)
        return updatedEntity
    }

    private suspend fun isCloudSyncEnabled(): Boolean =
        sessionPrefs.sessionFlow.first().isCloudDatabase

    private suspend fun triggerAutomaticSyncIfCloudEnabled() {
        if (isCloudSyncEnabled()) {
            SyncCoordinator.triggerBackgroundSync(context)
        }
    }

    suspend fun upsertProduct(product: Product): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertProduct(ProductEntity.fromDomain(product, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun insertProductsBatch(products: List<Product>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.insertProducts(products.map { ProductEntity.fromDomain(it, pendingSync = isCloud) })
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteProductById(productId)
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedProduct(productId)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteProductsBatch(productIds: Collection<String>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (productIds.isEmpty()) return@runCatching
            dao.deleteProductsByIds(productIds.toList())
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedProducts(productIds)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun saveTransaction(
        transaction: TransactionRecord,
        deductStock: Boolean = true,
        saveNewCustomer: Boolean = true,
        appliedVoucherCode: String = "",
        pointsEarned: Int = transaction.parsePointsEarned(),
        pointsRedeemed: Int = transaction.parsePointsRedeemed(),
        creditUsed: Long = transaction.parseCreditUsed()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = sessionPrefs.sessionFlow.first()
            val existingTx = dao.getTransactionById(transaction.idTransaksi)
            val isLocalLimited = session.isLocalLimitedMode || session.databaseId == LOCAL_LIMITED_DB_ID
            val todayStr = Formatters.todayDate()
            if (session.isDemoMode || session.databaseId == DEMO_DB_ID) {
                if (existingTx == null) {
                    val count = dao.getTransactionsOnce().size
                    validateDemoNewTransaction(count)?.let { errMsg ->
                        throw IllegalStateException(errMsg)
                    }
                }
            } else if (isLocalLimited && existingTx == null) {
                val todayCount = sessionPrefs.getLocalDailyTransactionCount(todayStr)
                validateLocalDailyQuota(todayCount)?.let { errMsg ->
                    throw IllegalStateException(errMsg)
                }
            }
            val isCloud = isCloudSyncEnabled()
            val resolvedCustomer = if (existingTx == null) {
                resolveOrUpsertCustomerFromTransaction(
                    existingCustomerId = transaction.customerId,
                    customerName = transaction.parseCustomerName(),
                    customerPhone = transaction.parseCustomerPhone(),
                    totalHarga = transaction.totalHarga,
                    status = transaction.status,
                    pendingSync = isCloud,
                    saveNewCustomer = saveNewCustomer,
                    pointsEarned = pointsEarned,
                    pointsRedeemed = pointsRedeemed,
                    creditUsed = creditUsed
                )
            } else null

            val txWithCustomer = transaction.copy(
                customerId = resolvedCustomer?.id ?: transaction.customerId
            )
            val txEntity = TransactionEntity.fromDomain(txWithCustomer, pendingSync = isCloud)
            val items = txWithCustomer.parseItems()
            val itemEntities = items.map { TransactionItemEntity.fromCartItem(txWithCustomer.idTransaksi, it) }

            dao.saveTransactionWithItems(txEntity, itemEntities)
            if (isLocalLimited && existingTx == null) {
                sessionPrefs.incrementLocalDailyTransactionCount(todayStr)
            }

            val cleanCode = appliedVoucherCode.ifBlank { txWithCustomer.parseVoucherCode() }.trim().uppercase()
            if (existingTx == null && cleanCode.isNotBlank()) {
                dao.getPromoVoucherByCode(cleanCode)?.let { v ->
                    dao.upsertPromoVoucher(
                        v.copy(
                            usedCount = v.usedCount + 1,
                            updatedAtMs = System.currentTimeMillis(),
                            pendingSync = isCloud
                        )
                    )
                }
            }

            if (deductStock && items.isNotEmpty()) {
                val currentProducts = dao.getProductsOnce().associateBy { it.id }
                items.forEach { item ->
                    val existing = currentProducts[item.productId]
                    if (existing != null && existing.stok >= 0) {
                        val newStock = (existing.stok - item.qty).coerceAtLeast(0)
                        dao.updateProductStock(
                            productId = existing.id,
                            newStock = newStock,
                            pendingSync = isCloud
                        )
                        dao.upsertStockMovement(
                            StockMovementEntity(
                                id = Formatters.generateId("MOV"),
                                productId = existing.id,
                                namaProduk = existing.namaProduk,
                                jenis = "PENJUALAN",
                                qtyPerubahan = -item.qty,
                                stokSebelum = existing.stok,
                                stokSesudah = newStock,
                                hargaSatuan = item.hargaJual,
                                supplierId = "",
                                supplierNama = "",
                                noReferensi = txWithCustomer.idTransaksi,
                                catatan = "Penjualan POS (${txWithCustomer.metodePesanan})",
                                tanggal = txWithCustomer.tanggal,
                                waktu = txWithCustomer.waktu,
                                petugas = txWithCustomer.kasir,
                                pendingSync = isCloud
                            )
                        )
                    }
                }
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    // --- Warehouse (Gudang) CRUD & Stock Audit Operations ---

    suspend fun upsertSupplier(supplier: Supplier): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertSupplier(SupplierEntity.fromDomain(supplier, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteSupplier(supplierId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteSupplierById(supplierId)
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedSupplier(supplierId)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun recordStockInbound(
        product: Product,
        qtyMasuk: Int,
        hargaBeliBaru: Long?,
        supplier: Supplier?,
        noReferensi: String,
        catatan: String,
        petugas: String,
        catatKasKeluar: Boolean,
        metodeKas: String = "Tunai"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (qtyMasuk <= 0) throw IllegalArgumentException("Jumlah barang masuk harus > 0.")
            val isCloud = isCloudSyncEnabled()
            val current = dao.getProductById(product.id) ?: ProductEntity.fromDomain(product, pendingSync = isCloud)
            if (current.stok < 0) {
                throw IllegalStateException("Produk '${current.namaProduk}' menggunakan Stok Tak Terbatas.")
            }
            val newStock = current.stok + qtyMasuk
            val effectiveBuyPrice = hargaBeliBaru?.takeIf { it > 0L } ?: current.hargaBeli
            val nowDate = Formatters.todayDate()
            val nowTime = Formatters.currentTime()

            dao.upsertProduct(
                current.copy(
                    stok = newStock,
                    hargaBeli = effectiveBuyPrice,
                    updatedAtMs = System.currentTimeMillis(),
                    pendingSync = isCloud
                )
            )
            dao.upsertStockMovement(
                StockMovementEntity(
                    id = Formatters.generateId("MOV"),
                    productId = current.id,
                    namaProduk = current.namaProduk,
                    jenis = "MASUK",
                    qtyPerubahan = qtyMasuk,
                    stokSebelum = current.stok,
                    stokSesudah = newStock,
                    hargaSatuan = effectiveBuyPrice,
                    supplierId = supplier?.id.orEmpty(),
                    supplierNama = supplier?.nama.orEmpty(),
                    noReferensi = noReferensi.trim(),
                    catatan = catatan.trim().ifBlank { "Barang masuk gudang" },
                    tanggal = nowDate,
                    waktu = nowTime,
                    petugas = petugas,
                    pendingSync = isCloud
                )
            )
            if (catatKasKeluar && effectiveBuyPrice > 0L) {
                val totalCost = effectiveBuyPrice * qtyMasuk
                dao.upsertCashFlow(
                    CashFlowEntity(
                        idKas = Formatters.generateId("KAS"),
                        tanggal = nowDate,
                        waktu = nowTime,
                        jenisTransaksi = "Keluar",
                        metode = metodeKas,
                        nominal = totalCost,
                        keterangan = "Pembelian Stok ${current.namaProduk} ($qtyMasuk ${current.satuan})${if (supplier != null) " - ${supplier.nama}" else ""}",
                        inputOleh = petugas,
                        pendingSync = isCloud
                    )
                )
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun recordStockOutbound(
        product: Product,
        qtyKeluar: Int,
        alasan: String,
        catatan: String,
        petugas: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (qtyKeluar <= 0) throw IllegalArgumentException("Jumlah stok keluar harus > 0.")
            val isCloud = isCloudSyncEnabled()
            val current = dao.getProductById(product.id) ?: ProductEntity.fromDomain(product, pendingSync = isCloud)
            if (current.stok < 0) {
                throw IllegalStateException("Produk '${current.namaProduk}' menggunakan Stok Tak Terbatas.")
            }
            val newStock = (current.stok - qtyKeluar).coerceAtLeast(0)
            val actualDelta = newStock - current.stok
            val nowDate = Formatters.todayDate()
            val nowTime = Formatters.currentTime()

            dao.updateProductStock(
                productId = current.id,
                newStock = newStock,
                pendingSync = isCloud
            )
            dao.upsertStockMovement(
                StockMovementEntity(
                    id = Formatters.generateId("MOV"),
                    productId = current.id,
                    namaProduk = current.namaProduk,
                    jenis = "KELUAR",
                    qtyPerubahan = actualDelta,
                    stokSebelum = current.stok,
                    stokSesudah = newStock,
                    hargaSatuan = current.hargaBeli,
                    supplierId = "",
                    supplierNama = "",
                    noReferensi = alasan,
                    catatan = catatan.trim().ifBlank { alasan },
                    tanggal = nowDate,
                    waktu = nowTime,
                    petugas = petugas,
                    pendingSync = isCloud
                )
            )
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun applyStockOpname(
        entries: List<OpnameDraftEntry>,
        catatanUmum: String,
        petugas: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            if (entries.isEmpty()) return@runCatching 0
            val isCloud = isCloudSyncEnabled()
            val nowDate = Formatters.todayDate()
            val nowTime = Formatters.currentTime()
            var adjustedCount = 0

            entries.forEach { entry ->
                val current = dao.getProductById(entry.product.id) ?: return@forEach
                if (current.stok < 0) return@forEach
                val sistem = current.stok
                val fisik = entry.stokFisik.coerceAtLeast(0)
                val selisih = fisik - sistem
                val nilaiSelisih = selisih.toLong() * current.hargaBeli
                val note = entry.catatan.ifBlank { catatanUmum }.ifBlank { "Stock Opname Gudang" }

                dao.upsertStockOpname(
                    StockOpnameEntity(
                        id = Formatters.generateId("OPN"),
                        tanggal = nowDate,
                        waktu = nowTime,
                        productId = current.id,
                        namaProduk = current.namaProduk,
                        stokSistem = sistem,
                        stokFisik = fisik,
                        selisih = selisih,
                        nilaiSelisih = nilaiSelisih,
                        catatan = note,
                        petugas = petugas,
                        pendingSync = isCloud
                    )
                )

                if (selisih != 0) {
                    dao.updateProductStock(
                        productId = current.id,
                        newStock = fisik,
                        pendingSync = isCloud
                    )
                    dao.upsertStockMovement(
                        StockMovementEntity(
                            id = Formatters.generateId("MOV"),
                            productId = current.id,
                            namaProduk = current.namaProduk,
                            jenis = "OPNAME",
                            qtyPerubahan = selisih,
                            stokSebelum = sistem,
                            stokSesudah = fisik,
                            hargaSatuan = current.hargaBeli,
                            supplierId = "",
                            supplierNama = "",
                            noReferensi = "OPN-$nowDate",
                            catatan = note,
                            tanggal = nowDate,
                            waktu = nowTime,
                            petugas = petugas,
                            pendingSync = isCloud
                        )
                    )
                    adjustedCount++
                }
            }
            triggerAutomaticSyncIfCloudEnabled()
            adjustedCount
        }
    }

    suspend fun deleteTransactionsBatch(transactionIds: Collection<String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (transactionIds.isEmpty()) return@runCatching
                dao.deleteTransactionsByIds(transactionIds.toList())
                if (isCloudSyncEnabled()) {
                    sessionPrefs.addPendingDeletedTransactions(transactionIds)
                }
                triggerAutomaticSyncIfCloudEnabled()
            }
        }

    suspend fun updateTransactionsBatch(updated: List<TransactionRecord>): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = sessionPrefs.sessionFlow.first()
                val isLocalLimited = session.isLocalLimitedMode || session.databaseId == LOCAL_LIMITED_DB_ID
                val todayStr = Formatters.todayDate()
                val isCloud = isCloudSyncEnabled()
                updated.forEach { tx ->
                    val previous = dao.getTransactionById(tx.idTransaksi)
                    if (isLocalLimited && previous == null) {
                        val todayCount = sessionPrefs.getLocalDailyTransactionCount(todayStr)
                        validateLocalDailyQuota(todayCount)?.let { errMsg ->
                            throw IllegalStateException(errMsg)
                        }
                    }
                    val customerId = tx.customerId ?: previous?.customerId
                    val wasDebt = previous?.status.equals("Hutang", ignoreCase = true)
                    val isNowPaid = tx.status.equals("Selesai", ignoreCase = true) ||
                        tx.status.equals("Lunas", ignoreCase = true)
                    if (wasDebt && isNowPaid && !customerId.isNullOrBlank()) {
                        dao.getCustomerById(customerId)?.let { customer ->
                            dao.upsertCustomer(
                                customer.copy(
                                    totalHutang = (customer.totalHutang - tx.totalHarga).coerceAtLeast(0L),
                                    updatedAtMs = System.currentTimeMillis(),
                                    pendingSync = isCloud
                                )
                            )
                        }
                    }
                    val resolvedTx = tx.copy(customerId = customerId)
                    val txEntity = TransactionEntity.fromDomain(resolvedTx, pendingSync = isCloud)
                    val items = resolvedTx.parseItems().map {
                        TransactionItemEntity.fromCartItem(resolvedTx.idTransaksi, it)
                    }
                    dao.saveTransactionWithItems(txEntity, items)
                    if (isLocalLimited && previous == null) {
                        sessionPrefs.incrementLocalDailyTransactionCount(todayStr)
                    }
                }
                triggerAutomaticSyncIfCloudEnabled()
            }
        }

    suspend fun appendCashFlow(record: CashFlowRecord): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertCashFlow(CashFlowEntity.fromDomain(record, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun updateCashFlow(record: CashFlowRecord): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertCashFlow(CashFlowEntity.fromDomain(record, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteCashFlowsBatch(cashFlowIds: Collection<String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (cashFlowIds.isEmpty()) return@runCatching
                dao.deleteCashFlowsByIds(cashFlowIds.toList())
                if (isCloudSyncEnabled()) {
                    sessionPrefs.addPendingDeletedCashFlows(cashFlowIds)
                }
                triggerAutomaticSyncIfCloudEnabled()
            }
        }

    suspend fun saveStoreSettings(settings: StoreSettings): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = sessionPrefs.sessionFlow.first()
            val isCloud = isCloudSyncEnabled()
            if (!session.isDemoMode && session.databaseId != DEMO_DB_ID) {
                sessionPrefs.saveStoreProfileBackup(
                    settings.namaWarung,
                    settings.alamat,
                    settings.noTelepon,
                    settings.catatanStruk
                )
            }
            dao.upsertStoreSettings(StoreSettingsEntity.fromDomain(settings, pendingSync = isCloud))
            sessionPrefs.savePrinterDevice(settings.printerAddress, settings.printerName)
            sessionPrefs.saveShowLogo(settings.tampilLogo)
            sessionPrefs.saveWhatsAppConfig(settings.waStoreNumber, settings.waPreferBusiness)
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun upsertProductDiscount(discount: ProductDiscount): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertProductDiscount(ProductDiscountEntity.fromDomain(discount, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteProductDiscount(productId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteProductDiscountByProductId(productId)
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedDiscount(productId)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun recordActivityLog(log: ActivityLog): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertActivityLog(ActivityLogEntity.fromDomain(log, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun saveShiftClosing(record: ShiftClosingRecord): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertTutupKasir(TutupKasirEntity.fromDomain(record, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    // --- Loyalty, Promo Voucher, & Sales Return (Retur Penjualan) ---

    suspend fun saveLoyaltyConfig(config: LoyaltyConfig): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            sessionPrefs.saveLoyaltyConfig(config)
        }
    }

    suspend fun upsertPromoVoucher(voucher: PromoVoucher): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanCode = voucher.normalizedCode
            if (cleanCode.isBlank()) throw IllegalArgumentException("Kode voucher tidak boleh kosong.")
            val duplicate = dao.getPromoVoucherByCode(cleanCode)
            if (duplicate != null && duplicate.id != voucher.id) {
                throw IllegalStateException("Kode voucher '$cleanCode' sudah digunakan.")
            }
            val isCloud = isCloudSyncEnabled()
            val updated = voucher.copy(code = cleanCode, updatedAtMs = System.currentTimeMillis())
            dao.upsertPromoVoucher(PromoVoucherEntity.fromDomain(updated, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deletePromoVoucher(voucherId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deletePromoVoucherById(voucherId)
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedVoucher(voucherId)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun adjustCustomerLoyalty(
        customerId: String,
        pointsDelta: Int,
        creditDelta: Long,
        tierOverride: String? = null
    ): Result<Customer> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = dao.getCustomerById(customerId)
                ?: throw IllegalArgumentException("Pelanggan tidak ditemukan.")
            val isCloud = isCloudSyncEnabled()
            val updated = existing.copy(
                loyaltyPoints = (existing.loyaltyPoints + pointsDelta).coerceAtLeast(0),
                creditBalance = (existing.creditBalance + creditDelta).coerceAtLeast(0L),
                tierOverride = tierOverride ?: existing.tierOverride,
                updatedAtMs = System.currentTimeMillis(),
                pendingSync = isCloud
            )
            dao.upsertCustomer(updated)
            triggerAutomaticSyncIfCloudEnabled()
            updated.toDomain()
        }
    }

    suspend fun processSalesReturn(
        transactionId: String,
        returnedItems: List<ReturnedLineItem>,
        resolutionMode: ReturnResolutionMode,
        paymentMethod: String,
        exchangeItems: List<CartItem> = emptyList(),
        exchangeDifferenceSettlement: String = "Tunai",
        alasan: String,
        catatan: String,
        petugas: String
    ): Result<SalesReturnRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val txEntity = dao.getTransactionById(transactionId)
                ?: throw IllegalArgumentException("Nota transaksi '$transactionId' tidak ditemukan.")
            val txDomain = txEntity.toDomain()
            val validReturned = returnedItems.filter { it.qty > 0 }
            if (validReturned.isEmpty()) {
                throw IllegalArgumentException("Pilih minimal 1 barang yang akan diretur.")
            }

            // Validate remaining returnable quantity per product against previous returns
            val priorReturns = dao.getSalesReturnsByTransactionId(transactionId)
                .flatMap { it.toDomain().parseReturnedItems() }
            val remainingMap = ReturnCalculator.computeRemainingReturnableByProduct(
                purchasedItems = txDomain.parseItems(),
                previousReturnedItems = priorReturns
            )
            validReturned.forEach { item ->
                val allowed = remainingMap[item.productId] ?: 0
                if (item.qty > allowed) {
                    throw IllegalStateException(
                        "Jumlah retur '${item.namaProduk}' (${item.qty}) melebihi sisa yang bisa diretur ($allowed)."
                    )
                }
            }

            if (resolutionMode == ReturnResolutionMode.EXCHANGE_GOODS && exchangeItems.none { it.qty > 0 }) {
                throw IllegalArgumentException("Pilih minimal 1 barang pengganti untuk mode Tukar Barang.")
            }

            val totalReturnValue = validReturned.sumOf { it.subtotal }.coerceAtLeast(0L)
            val validExchange = if (resolutionMode == ReturnResolutionMode.EXCHANGE_GOODS) {
                exchangeItems.filter { it.qty > 0 }
            } else {
                emptyList()
            }
            val totalExchangeValue = validExchange.sumOf { it.subtotal }.coerceAtLeast(0L)
            val netDifference = if (resolutionMode == ReturnResolutionMode.EXCHANGE_GOODS) {
                ReturnCalculator.computeExchangeNetDifference(totalReturnValue, totalExchangeValue)
            } else {
                0L
            }

            val custName = txDomain.parseCustomerName()
            val custPhone = txDomain.parseCustomerPhone()
            var targetCustomer = when {
                !txEntity.customerId.isNullOrBlank() -> dao.getCustomerById(txEntity.customerId)
                custPhone.isNotBlank() -> dao.getCustomerByPhone(custPhone)
                custName.isNotBlank() -> dao.getCustomerByName(custName)
                else -> null
            }

            val needsCustomerCredit = resolutionMode == ReturnResolutionMode.STORE_CREDIT ||
                (resolutionMode == ReturnResolutionMode.EXCHANGE_GOODS && netDifference < 0L && exchangeDifferenceSettlement.equals("Saldo", ignoreCase = true))

            if (needsCustomerCredit && targetCustomer == null && custName.isBlank() && custPhone.isBlank()) {
                throw IllegalStateException("Transaksi ini tidak memiliki data pelanggan. Pilih Refund Tunai/Non-Tunai atau Tukar Barang.")
            }

            val isCloud = isCloudSyncEnabled()
            val nowDate = Formatters.todayDate()
            val nowTime = Formatters.currentTime()
            val returnId = Formatters.generateId("RTR")
            val cleanReason = alasan.trim().ifBlank { "Retur Pelanggan" }
            val cleanNote = catatan.trim()
            val effectiveMethod = when (resolutionMode) {
                ReturnResolutionMode.REFUND_CASH -> if (paymentMethod == "Non-Tunai") "Non-Tunai" else "Tunai"
                ReturnResolutionMode.STORE_CREDIT -> "Saldo Pelanggan"
                ReturnResolutionMode.EXCHANGE_GOODS -> if (netDifference == 0L) "Tukar Setara" else exchangeDifferenceSettlement
            }

            // 1. Auto-restore warehouse stock for returned items marked restoreStock = true
            var restoredUnits = 0
            validReturned.forEach { retItem ->
                if (retItem.restoreStock) {
                    val prod = dao.getProductById(retItem.productId)
                    if (prod != null && prod.stok >= 0) {
                        val newStock = prod.stok + retItem.qty
                        dao.updateProductStock(
                            productId = prod.id,
                            newStock = newStock,
                            pendingSync = isCloud
                        )
                        dao.upsertStockMovement(
                            StockMovementEntity(
                                id = Formatters.generateId("MOV"),
                                productId = prod.id,
                                namaProduk = prod.namaProduk,
                                jenis = "RETUR",
                                qtyPerubahan = retItem.qty,
                                stokSebelum = prod.stok,
                                stokSesudah = newStock,
                                hargaSatuan = retItem.hargaSatuan,
                                supplierId = "",
                                supplierNama = custName,
                                noReferensi = returnId,
                                catatan = "Pemulihan stok retur ${txEntity.idTransaksi}: $cleanReason",
                                tanggal = nowDate,
                                waktu = nowTime,
                                petugas = petugas,
                                pendingSync = isCloud
                            )
                        )
                    }
                    restoredUnits += retItem.qty
                }
            }

            // 2. Deduct stock for exchange replacement items
            validExchange.forEach { exItem ->
                val prod = dao.getProductById(exItem.productId)
                if (prod != null && prod.stok >= 0) {
                    val newStock = (prod.stok - exItem.qty).coerceAtLeast(0)
                    dao.updateProductStock(
                        productId = prod.id,
                        newStock = newStock,
                        pendingSync = isCloud
                    )
                    dao.upsertStockMovement(
                        StockMovementEntity(
                            id = Formatters.generateId("MOV"),
                            productId = prod.id,
                            namaProduk = prod.namaProduk,
                            jenis = "TUKAR_KELUAR",
                            qtyPerubahan = -exItem.qty,
                            stokSebelum = prod.stok,
                            stokSesudah = newStock,
                            hargaSatuan = exItem.hargaJual,
                            supplierId = "",
                            supplierNama = custName,
                            noReferensi = returnId,
                            catatan = "Barang pengganti retur ${txEntity.idTransaksi}",
                            tanggal = nowDate,
                            waktu = nowTime,
                            petugas = petugas,
                            pendingSync = isCloud
                        )
                    )
                }
            }

            // 3. Apply financial settlement (CashFlow Keluar/Masuk or Customer Credit Balance)
            if (needsCustomerCredit) {
                val creditGain = if (resolutionMode == ReturnResolutionMode.STORE_CREDIT) totalReturnValue else (-netDifference)
                val nowMs = System.currentTimeMillis()
                val updatedCust = if (targetCustomer != null) {
                    targetCustomer.copy(
                        creditBalance = (targetCustomer.creditBalance + creditGain).coerceAtLeast(0L),
                        updatedAtMs = nowMs,
                        pendingSync = isCloud
                    )
                } else {
                    CustomerEntity(
                        id = Formatters.generateId("CST"),
                        nama = custName.ifBlank { custPhone },
                        noTelepon = custPhone,
                        creditBalance = creditGain.coerceAtLeast(0L),
                        updatedAtMs = nowMs,
                        pendingSync = isCloud
                    )
                }
                dao.upsertCustomer(updatedCust)
                targetCustomer = updatedCust
            }

            if (resolutionMode == ReturnResolutionMode.REFUND_CASH && totalReturnValue > 0L) {
                dao.upsertCashFlow(
                    CashFlowEntity(
                        idKas = Formatters.generateId("KAS"),
                        tanggal = nowDate,
                        waktu = nowTime,
                        jenisTransaksi = "Keluar",
                        metode = if (paymentMethod == "Non-Tunai") "Non-Tunai" else "Tunai",
                        nominal = totalReturnValue,
                        keterangan = "Refund Retur $returnId (${txEntity.idTransaksi}): $cleanReason",
                        inputOleh = petugas,
                        pendingSync = isCloud
                    )
                )
            } else if (resolutionMode == ReturnResolutionMode.EXCHANGE_GOODS && netDifference != 0L) {
                if (netDifference > 0L) {
                    dao.upsertCashFlow(
                        CashFlowEntity(
                            idKas = Formatters.generateId("KAS"),
                            tanggal = nowDate,
                            waktu = nowTime,
                            jenisTransaksi = "Masuk",
                            metode = if (exchangeDifferenceSettlement == "Non-Tunai") "Non-Tunai" else "Tunai",
                            nominal = netDifference,
                            keterangan = "Tambah Bayar Tukar Barang $returnId (${txEntity.idTransaksi})",
                            inputOleh = petugas,
                            pendingSync = isCloud
                        )
                    )
                } else if (!exchangeDifferenceSettlement.equals("Saldo", ignoreCase = true)) {
                    dao.upsertCashFlow(
                        CashFlowEntity(
                            idKas = Formatters.generateId("KAS"),
                            tanggal = nowDate,
                            waktu = nowTime,
                            jenisTransaksi = "Keluar",
                            metode = if (exchangeDifferenceSettlement == "Non-Tunai") "Non-Tunai" else "Tunai",
                            nominal = -netDifference,
                            keterangan = "Selisih Refund Tukar Barang $returnId (${txEntity.idTransaksi})",
                            inputOleh = petugas,
                            pendingSync = isCloud
                        )
                    )
                }
            }

            // 4. Persist SalesReturnEntity
            val nowMs = System.currentTimeMillis()
            val domainRecord = SalesReturnRecord(
                id = returnId,
                transactionId = txEntity.idTransaksi,
                customerId = targetCustomer?.id ?: txEntity.customerId,
                customerName = targetCustomer?.nama ?: custName,
                customerPhone = targetCustomer?.noTelepon ?: custPhone,
                tanggal = nowDate,
                waktu = nowTime,
                kasir = petugas,
                resolutionMode = resolutionMode.name,
                paymentMethod = effectiveMethod,
                alasan = cleanReason,
                catatan = cleanNote,
                returnedItemsJson = ReturnJsonCodec.encodeReturnedItems(validReturned),
                exchangeItemsJson = ReturnJsonCodec.encodeExchangeItems(validExchange),
                totalReturnValue = totalReturnValue,
                totalExchangeValue = totalExchangeValue,
                netAdjustmentAmount = netDifference,
                stockRestoredCount = restoredUnits,
                createdAtMs = nowMs,
                updatedAtMs = nowMs
            )
            dao.upsertSalesReturn(SalesReturnEntity.fromDomain(domainRecord, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
            domainRecord
        }
    }

    // --- Report Batch Import Helpers (Offline-First Room + Sync Queue) ---

    suspend fun importTransactionsBatch(records: List<TransactionRecord>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (records.isEmpty()) return@runCatching 0
                val isCloud = isCloudSyncEnabled()
                val existingTxIds = dao.getTransactionsOnce().mapTo(HashSet()) { it.idTransaksi }
                var savedCount = 0
                records.forEach { trx ->
                    val isNew = trx.idTransaksi !in existingTxIds
                    val customerName = trx.parseCustomerName()
                    val customerPhone = trx.parseCustomerPhone()
                    val resolvedCustomer = if (isNew && (customerName.isNotBlank() || customerPhone.isNotBlank())) {
                        resolveOrUpsertCustomerFromTransaction(
                            existingCustomerId = trx.customerId,
                            customerName = customerName,
                            customerPhone = customerPhone,
                            totalHarga = trx.totalHarga,
                            status = trx.status,
                            pendingSync = isCloud,
                            saveNewCustomer = true
                        )
                    } else null
                    val finalTrx = trx.copy(customerId = resolvedCustomer?.id ?: trx.customerId)
                    val txEntity = TransactionEntity.fromDomain(finalTrx, pendingSync = isCloud)
                    val items = finalTrx.parseItems().map {
                        TransactionItemEntity.fromCartItem(finalTrx.idTransaksi, it)
                    }
                    dao.saveTransactionWithItems(txEntity, items)
                    existingTxIds.add(finalTrx.idTransaksi)
                    savedCount++
                }
                triggerAutomaticSyncIfCloudEnabled()
                savedCount
            }
        }

    suspend fun importProductsAndWarehouseBatch(
        incoming: List<Product>,
        petugas: String = "Owner"
    ): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            if (incoming.isEmpty()) return@runCatching 0 to 0
            val isCloud = isCloudSyncEnabled()
            val existing = dao.getProductsOnce().map { it.toDomain() }
            val byBarcode = existing.filter { it.kodeBarcode.isNotBlank() }
                .associateBy { it.kodeBarcode.trim().lowercase() }
            val byName = existing.associateBy { it.namaProduk.trim().lowercase() }
            val today = Formatters.todayDate()
            val time = Formatters.currentTime()

            val toUpsert = mutableListOf<ProductEntity>()
            val movements = mutableListOf<StockMovementEntity>()
            var updated = 0
            var inserted = 0

            incoming.forEach { raw ->
                val match = byBarcode[raw.kodeBarcode.trim().lowercase()]
                    ?: byName[raw.namaProduk.trim().lowercase()]
                if (match != null) {
                    val merged = match.copy(
                        kodeBarcode = raw.kodeBarcode.ifBlank { match.kodeBarcode },
                        namaProduk = raw.namaProduk.ifBlank { match.namaProduk },
                        kategori = raw.kategori.ifBlank { match.kategori },
                        hargaBeli = if (raw.hargaBeli > 0L) raw.hargaBeli else match.hargaBeli,
                        hargaJual = if (raw.hargaJual > 0L) raw.hargaJual else match.hargaJual,
                        stok = raw.stok,
                        satuan = raw.satuan.ifBlank { match.satuan },
                        expiredDate = raw.expiredDate.ifBlank { match.expiredDate }
                    )
                    toUpsert.add(ProductEntity.fromDomain(merged, pendingSync = isCloud))
                    if (merged.stok != match.stok && merged.stok >= 0 && match.stok >= 0) {
                        val delta = merged.stok - match.stok
                        movements.add(
                            StockMovementEntity(
                                id = Formatters.generateId("MOV"),
                                productId = merged.id,
                                namaProduk = merged.namaProduk,
                                jenis = if (delta > 0) "MASUK" else "KOREKSI",
                                qtyPerubahan = delta,
                                stokSebelum = match.stok,
                                stokSesudah = merged.stok,
                                hargaSatuan = merged.hargaBeli,
                                supplierId = "",
                                supplierNama = "",
                                noReferensi = "IMPORT-GDG",
                                catatan = "Impor Excel Gudang",
                                tanggal = today,
                                waktu = time,
                                petugas = petugas,
                                pendingSync = isCloud
                            )
                        )
                    }
                    updated++
                } else {
                    toUpsert.add(ProductEntity.fromDomain(raw, pendingSync = isCloud))
                    inserted++
                }
            }
            if (toUpsert.isNotEmpty()) dao.insertProducts(toUpsert)
            if (movements.isNotEmpty()) dao.insertStockMovements(movements)
            triggerAutomaticSyncIfCloudEnabled()
            updated to inserted
        }
    }

    suspend fun importStockMovementsBatch(movements: List<StockMovement>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (movements.isEmpty()) return@runCatching 0
                val isCloud = isCloudSyncEnabled()
                dao.insertStockMovements(movements.map { StockMovementEntity.fromDomain(it, pendingSync = isCloud) })
                triggerAutomaticSyncIfCloudEnabled()
                movements.size
            }
        }

    suspend fun importProductExpiryBatch(updates: List<Product>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (updates.isEmpty()) return@runCatching 0
                val isCloud = isCloudSyncEnabled()
                dao.insertProducts(updates.map { ProductEntity.fromDomain(it, pendingSync = isCloud) })
                triggerAutomaticSyncIfCloudEnabled()
                updates.size
            }
        }

    suspend fun importCashFlowsBatch(cashFlows: List<CashFlowRecord>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (cashFlows.isEmpty()) return@runCatching 0
                val isCloud = isCloudSyncEnabled()
                dao.insertCashFlows(cashFlows.map { CashFlowEntity.fromDomain(it, pendingSync = isCloud) })
                triggerAutomaticSyncIfCloudEnabled()
                cashFlows.size
            }
        }

    suspend fun importShiftClosingsBatch(records: List<ShiftClosingRecord>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (records.isEmpty()) return@runCatching 0
                val isCloud = isCloudSyncEnabled()
                dao.insertTutupKasirList(records.map { TutupKasirEntity.fromDomain(it, pendingSync = isCloud) })
                triggerAutomaticSyncIfCloudEnabled()
                records.size
            }
        }

    suspend fun importFinancialTotalBatch(bundle: FinancialTotalImportBundle): Result<Pair<Int, Int>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val txCount = if (bundle.transactions.isNotEmpty()) {
                    importTransactionsBatch(bundle.transactions).getOrThrow()
                } else 0
                val kasCount = if (bundle.cashFlows.isNotEmpty()) {
                    val isCloud = isCloudSyncEnabled()
                    dao.insertCashFlows(bundle.cashFlows.map { CashFlowEntity.fromDomain(it, pendingSync = isCloud) })
                    bundle.cashFlows.size
                } else 0
                if (kasCount > 0 && txCount == 0) {
                    triggerAutomaticSyncIfCloudEnabled()
                }
                txCount to kasCount
            }
        }

    suspend fun verifySavedSupabaseReachable(): Boolean = withContext(Dispatchers.IO) {
        val url = sessionPrefs.getSupabaseUrl().trim().trimEnd('/')
        val key = SupabaseSyncClient.normalizeAnonKey(sessionPrefs.getSupabaseAnonKey())
        if (url.isBlank() || key.isBlank()) return@withContext false
        if (!networkMonitor.isCurrentlyOnline()) return@withContext false
        runCatching {
            SupabaseSyncClient.testConnection(url, key)
            true
        }.getOrDefault(false)
    }

    suspend fun resetSaldo(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.clearTransactions()
            dao.clearCashFlows()
            if (isCloudSyncEnabled()) {
                sessionPrefs.clearPendingDeletedTransactions()
                sessionPrefs.clearPendingDeletedCashFlows()
                sessionPrefs.setPendingResetSaldo(true)
                SyncCoordinator.triggerBackgroundSync(context)
            }
        }
    }

    suspend fun resolveStartupDestination(): StartupDestination = withContext(Dispatchers.IO) {
        val session = sessionPrefs.sessionFlow.first()
        if (!session.isDatabaseConnected || session.databaseId.isBlank()) {
            return@withContext StartupDestination.MODE_SELECT
        }
        val isDemo = session.isDemoMode || session.databaseId == DEMO_DB_ID
        // Ephemeral Demo lifecycle: wipe local demo database automatically on fresh cold start after exit
        if (isDemo && !KasirApplication.isActiveProcessDemoSession) {
            clearAllLocalTables()
            clearAllPendingDeletionFlags()
            sessionPrefs.disconnectDatabase()
            return@withContext StartupDestination.MODE_SELECT
        }

        val userId = session.loggedInUserId
        if (userId.isBlank()) {
            return@withContext StartupDestination.LOGIN
        }
        var users = dao.getUsersOnce()
        if (users.isEmpty() && isDemo) {
            seedDemoDataInternal()
            users = dao.getUsersOnce()
        } else if (users.isEmpty() && (session.isLocalLimitedMode || session.databaseId == LOCAL_LIMITED_DB_ID)) {
            ensureLocalOwnerUserIfEmpty("lokal@kasirku.app")
            users = dao.getUsersOnce()
        }
        val matched = users.firstOrNull { it.id == userId }
        if (matched != null) {
            if (matched.role != session.loggedInUserRole) {
                sessionPrefs.setLoggedInUserId(matched.id, matched.role)
            }
            return@withContext if (matched.role.equals("Owner", ignoreCase = true)) {
                StartupDestination.OWNER_MAIN
            } else {
                StartupDestination.KASIR_MAIN
            }
        }
        if (users.isEmpty() && session.loggedInUserRole.isNotBlank()) {
            return@withContext if (session.loggedInUserRole.equals("Owner", ignoreCase = true)) {
                StartupDestination.OWNER_MAIN
            } else {
                StartupDestination.KASIR_MAIN
            }
        }
        sessionPrefs.clearUserSession()
        StartupDestination.LOGIN
    }

    suspend fun startLocalLimitedDatabase(): Result<StartupDestination> = withContext(Dispatchers.IO) {
        runCatching {
            val current = sessionPrefs.sessionFlow.first()
            if (current.isDemoMode || current.databaseId == DEMO_DB_ID || KasirApplication.isActiveProcessDemoSession) {
                KasirApplication.isActiveProcessDemoSession = false
                clearAllLocalTables()
                clearAllPendingDeletionFlags()
            }
            sessionPrefs.saveDatabaseConnection(
                connectionLabel = "Database Lokal (Maks 20 Trx/Hari)",
                supabaseUrl = "",
                storageBucket = "",
                databaseId = LOCAL_LIMITED_DB_ID,
                isDemoMode = false
            )
            ensureLocalOwnerUserIfEmpty("lokal@kasirku.app")
            val ownerUser = dao.getUsersOnce().firstOrNull {
                it.id == "USR-OWNER" || it.role.equals("Owner", ignoreCase = true)
            }
            if (ownerUser != null) {
                sessionPrefs.setLoggedInUserId(ownerUser.id, ownerUser.role)
                if (ownerUser.role.equals("Owner", ignoreCase = true)) {
                    StartupDestination.OWNER_MAIN
                } else {
                    StartupDestination.KASIR_MAIN
                }
            } else {
                StartupDestination.LOGIN
            }
        }
    }

    suspend fun startDemoDatabase(
        autoLoginRole: String? = null,
        freshSession: Boolean = false
    ): Result<StartupDestination> = withContext(Dispatchers.IO) {
        runCatching {
            val current = sessionPrefs.sessionFlow.first()
            val alreadyInDemo = current.isDatabaseConnected &&
                (current.isDemoMode || current.databaseId == DEMO_DB_ID) &&
                KasirApplication.isActiveProcessDemoSession

            if (freshSession || !alreadyInDemo) {
                resetDemoInternal()
                sessionPrefs.saveDatabaseConnection(
                    connectionLabel = "demo@kasirku.local",
                    supabaseUrl = "DEMO_ROOT",
                    storageBucket = "",
                    databaseId = DEMO_DB_ID,
                    isDemoMode = true
                )
                KasirApplication.isActiveProcessDemoSession = true
            }

            when {
                autoLoginRole.equals("Owner", ignoreCase = true) -> {
                    sessionPrefs.setLoggedInUserId(DEMO_OWNER_ID, "Owner")
                    StartupDestination.OWNER_MAIN
                }
                autoLoginRole.equals("Karyawan", ignoreCase = true) ||
                    autoLoginRole.equals("Kasir", ignoreCase = true) -> {
                    sessionPrefs.setLoggedInUserId(DEMO_KASIR_ID, "Karyawan")
                    StartupDestination.KASIR_MAIN
                }
                else -> {
                    sessionPrefs.clearUserSession()
                    StartupDestination.LOGIN
                }
            }
        }
    }

    suspend fun resetDemoData(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val currentSession = sessionPrefs.sessionFlow.first()
            resetDemoInternal()
            sessionPrefs.saveDatabaseConnection(
                connectionLabel = "demo@kasirku.local",
                supabaseUrl = "DEMO_ROOT",
                storageBucket = "",
                databaseId = DEMO_DB_ID,
                isDemoMode = true
            )
            KasirApplication.isActiveProcessDemoSession = true
            if (currentSession.loggedInUserId.isNotBlank()) {
                val keepAsOwner = currentSession.loggedInUserRole.equals("Owner", ignoreCase = true) ||
                    currentSession.loggedInUserId == DEMO_OWNER_ID
                if (keepAsOwner) {
                    sessionPrefs.setLoggedInUserId(DEMO_OWNER_ID, "Owner")
                } else {
                    sessionPrefs.setLoggedInUserId(DEMO_KASIR_ID, "Karyawan")
                }
            } else {
                sessionPrefs.clearUserSession()
            }
        }
    }

    suspend fun exitDemoMode(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            KasirApplication.isActiveProcessDemoSession = false
            clearAllLocalTables()
            clearAllPendingDeletionFlags()
            sessionPrefs.disconnectDatabase()
        }
    }

    suspend fun disconnectDatabase(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = sessionPrefs.sessionFlow.first()
            if (!session.isDemoMode && session.databaseId != DEMO_DB_ID) {
                dao.getUsersOnce().firstOrNull {
                    it.id == "USR-OWNER" || it.role.equals("Owner", ignoreCase = true)
                }?.let { owner ->
                    sessionPrefs.saveOwnerProfileBackup(owner.nama, owner.fotoUrl)
                }
                dao.getStoreSettingsOnce()?.let { st ->
                    sessionPrefs.saveStoreProfileBackup(st.namaWarung, st.alamat, st.noTelepon, st.catatanStruk)
                }
            }
            KasirApplication.isActiveProcessDemoSession = false
            clearAllLocalTables()
            clearAllPendingDeletionFlags()
            sessionPrefs.disconnectDatabase()
        }
    }

    private suspend fun clearAllPendingDeletionFlags() {
        sessionPrefs.clearPendingDeletedProducts()
        sessionPrefs.clearPendingDeletedUsers()
        sessionPrefs.clearPendingDeletedTransactions()
        sessionPrefs.clearPendingDeletedCustomers()
        sessionPrefs.clearPendingDeletedCashFlows()
        sessionPrefs.clearPendingDeletedSuppliers()
        sessionPrefs.clearPendingDeletedDiscounts()
        sessionPrefs.clearPendingDeletedVouchers()
        sessionPrefs.clearPendingDeletedReturns()
        sessionPrefs.setPendingResetSaldo(false)
    }

    private suspend fun resetDemoInternal() {
        clearAllLocalTables()
        clearAllPendingDeletionFlags()
        seedDemoDataInternal()
    }

    private suspend fun clearAllLocalTables() {
        dao.clearSalesReturns()
        dao.clearPromoVouchers()
        dao.clearTransactions()
        dao.clearCashFlows()
        dao.clearTutupKasir()
        dao.clearStockMovements()
        dao.clearStockOpnames()
        dao.clearSuppliers()
        dao.clearProductDiscounts()
        dao.clearActivityLogs()
        dao.clearProducts()
        dao.clearCustomers()
        dao.clearUsers()
    }

    private suspend fun seedDemoDataInternal() {
        dao.insertUsers(
            listOf(
                UserEntity(
                    id = DEMO_OWNER_ID,
                    nama = "Owner Demo",
                    username = "owner",
                    password = "owner123",
                    role = "Owner",
                    email = "demo@kasirku.local",
                    fotoUrl = "",
                    pendingSync = false
                ),
                UserEntity(
                    id = DEMO_KASIR_ID,
                    nama = "Karyawan Demo",
                    username = "karyawan",
                    password = "karyawan123",
                    role = "Karyawan",
                    email = "demo@kasirku.local",
                    fotoUrl = "",
                    pendingSync = false
                )
            )
        )
        dao.upsertStoreSettings(
            StoreSettingsEntity(
                id = 1,
                namaWarung = "Toko Demo Kasir KU",
                alamat = "Jl. Contoh Demo No. 1",
                noTelepon = "081234567890",
                catatanStruk = "Struk Mode Demo - Terima kasih!",
                logoUrl = "",
                printerModul = "v1",
                printerTipe = "Bluetooth",
                kertasUkuran = "58mm",
                tampilAlamat = true,
                tampilTelp = true,
                pendingSync = false
            )
        )
        dao.insertPromoVouchers(
            listOf(
                PromoVoucherEntity(
                    id = "VCR-DEMO-1",
                    code = "HEMAT10",
                    name = "Diskon Hemat 10%",
                    discountType = PromoVoucher.TYPE_PERCENT,
                    discountValue = 10L,
                    minPurchase = 30_000L,
                    maxDiscount = 20_000L,
                    quota = 100,
                    usedCount = 0,
                    expiryDate = "",
                    minTier = "REGULER",
                    active = true,
                    pendingSync = false
                ),
                PromoVoucherEntity(
                    id = "VCR-DEMO-2",
                    code = "VIP5000",
                    name = "Potongan Member Silver+",
                    discountType = PromoVoucher.TYPE_NOMINAL,
                    discountValue = 5_000L,
                    minPurchase = 50_000L,
                    maxDiscount = 0L,
                    quota = 50,
                    usedCount = 0,
                    expiryDate = "",
                    minTier = "SILVER",
                    active = true,
                    pendingSync = false
                )
            )
        )
    }
}
