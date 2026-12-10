package com.example.data.remote

import com.example.data.local.ActivityLogEntity
import com.example.data.local.CashFlowEntity
import com.example.data.local.CustomItemHistoryEntity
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class SyncBridgeResult(
    val syncedChanges: Int,
    val missingOptionalTables: Set<String> = emptySet()
)

/**
 * High-speed parallel bidirectional Room <-> Supabase PostgREST synchronization helper.
 * Runs independent table syncs concurrently and avoids unnecessary Room rewrites when data is unchanged,
 * providing reliable & jitter-free sync even on weak cellular connections.
 */
object SupabaseSyncBridge {

    private const val FULL_RECONCILE_INTERVAL_MS = 6L * 60L * 60L * 1000L
    private const val CLOCK_SKEW_BUFFER_MS = 5_000L

    private const val COLS_USERS = "id,nama,username,password,role,email,foto_url,no_telepon"
    private const val COLS_CUSTOMERS = "id,nama,no_telepon,alamat,catatan,total_transaksi,total_belanja,total_hutang,loyalty_points,credit_balance,tier_override,updated_at_ms"
    private const val COLS_PRODUCTS = "id,kode_barcode,nama_produk,kategori,harga_beli,harga_jual,stok,satuan,foto_url,expired_date,updated_at_ms"
    private const val COLS_TRANSACTIONS = "id_transaksi,tanggal,waktu,kasir,metode_pesanan,metode_bayar,total_harga,bayar,kembalian,status,detail_item_json,customer_id,updated_at_ms"
    private const val COLS_CASH_FLOWS = "id_kas,tanggal,waktu,jenis_transaksi,metode,nominal,keterangan,input_oleh"
    private const val COLS_STORE_SETTINGS = "id,nama_warung,alamat,no_telepon,catatan_struk,logo_url,printer_modul,printer_tipe,kertas_ukuran,tampil_alamat,tampil_telp,service_fee_enabled,service_fee_name,service_fee_type,service_fee_value,tax_enabled,tax_name,tax_percent"
    private const val COLS_SUPPLIERS = "id,nama,kontak,no_telepon,alamat,kategori_pasokan,catatan,updated_at_ms"
    private const val COLS_STOCK_MOVEMENTS = "id,product_id,nama_produk,jenis,qty_perubahan,stok_sebelum,stok_sesudah,harga_satuan,supplier_id,supplier_nama,no_referensi,catatan,tanggal,waktu,petugas,updated_at_ms"
    private const val COLS_STOCK_OPNAME = "id,tanggal,waktu,product_id,nama_produk,stok_sistem,stok_fisik,selisih,nilai_selisih,catatan,petugas"
    private const val COLS_DISCOUNTS = "product_id,product_name,discount_type,discount_value,active,updated_at_ms"
    private const val COLS_ACTIVITY_LOGS = "id,user_id,user_name,user_role,category,action_title,description,tanggal,waktu,created_at_ms"
    private const val COLS_TUTUP_KASIR = "id,tanggal,waktu,kasir,modal_awal,penjualan_tunai,penjualan_non_tunai,kas_masuk_tunai,kas_keluar_tunai,kas_seharusnya,kas_fisik,selisih,total_transaksi,catatan,created_at_ms"
    private const val COLS_VOUCHERS = "id,code,name,discount_type,discount_value,min_purchase,max_discount,quota,used_count,expiry_date,min_tier,active,updated_at_ms"
    private const val COLS_RETURNS = "id,transaction_id,customer_id,customer_name,customer_phone,tanggal,waktu,kasir,resolution_mode,payment_method,alasan,catatan,returned_items_json,exchange_items_json,total_return_value,total_exchange_value,net_adjustment_amount,stock_restored_count,created_at_ms,updated_at_ms"
    private const val COLS_CUSTOM_ITEMS = "id,nama_produk,satuan,harga_terakhir,usage_count,last_used_at_ms"

    suspend fun syncUsersOnly(
        dao: KasirDao,
        sessionPrefs: SessionPreferences,
        url: String,
        anonKey: String
    ): Int {
        var syncedChanges = 0
        val session = sessionPrefs.sessionFlow.first()
        val fallbackEmail = session.connectionLabel.ifBlank { "supabase@kasirku.app" }
        val (savedOwnerName, savedOwnerPhoto) = sessionPrefs.getSavedOwnerProfileBackup()

        val deletedUsers = sessionPrefs.getPendingDeletedUsers()
        val localUsers = dao.getUsersOnce()
        val pendingUsers = localUsers.filter { it.pendingSync }
        val pushedUserIds = pendingUsers.mapTo(HashSet()) { it.id }
        val remoteUsers = parseUsers(
            SupabaseSyncClient.fetchTable(url, anonKey, "users", columns = COLS_USERS),
            fallbackEmail
        )

        val mergedUsersMap = linkedMapOf<String, UserEntity>()
        remoteUsers.filterNot { it.id in deletedUsers }.forEach { mergedUsersMap[it.id] = it }
        pendingUsers.forEach { mergedUsersMap[it.id] = it.copy(pendingSync = false) }

        val extraPush = mutableListOf<UserEntity>()
        if (mergedUsersMap.isEmpty()) {
            val ownerEntity = UserEntity(
                id = "USR-OWNER",
                nama = savedOwnerName,
                username = "owner",
                password = "owner123",
                role = "Owner",
                email = fallbackEmail,
                fotoUrl = savedOwnerPhoto,
                pendingSync = false
            )
            mergedUsersMap[ownerEntity.id] = ownerEntity
            extraPush.add(ownerEntity)
        } else {
            val ownerEntry = mergedUsersMap["USR-OWNER"] ?: mergedUsersMap.values.firstOrNull {
                it.role.equals("Owner", ignoreCase = true)
            }
            if (ownerEntry != null) {
                val isPlaceholderName = ownerEntry.nama.isBlank() ||
                    ownerEntry.nama.equals("Owner", ignoreCase = true) ||
                    ownerEntry.nama.equals("Pengguna", ignoreCase = true)
                if (isPlaceholderName) {
                    val sanitized = ownerEntry.copy(
                        nama = savedOwnerName,
                        fotoUrl = ownerEntry.fotoUrl.ifBlank { savedOwnerPhoto },
                        pendingSync = false
                    )
                    if (sanitized != ownerEntry) {
                        mergedUsersMap[sanitized.id] = sanitized
                        extraPush.add(sanitized)
                    }
                } else {
                    sessionPrefs.saveOwnerProfileBackup(ownerEntry.nama, ownerEntry.fotoUrl)
                }
            }
        }

        val usersToPush = (pendingUsers + extraPush).distinctBy { it.id }
        if (usersToPush.isNotEmpty()) {
            SupabaseSyncClient.upsertRows(url, anonKey, "users", usersToJson(usersToPush), "id")
            syncedChanges += usersToPush.size
        }
        if (deletedUsers.isNotEmpty()) {
            SupabaseSyncClient.deleteByIds(url, anonKey, "users", "id", deletedUsers)
            sessionPrefs.removePendingDeletedUsers(deletedUsers)
            syncedChanges += deletedUsers.size
        }

        val midSyncDeletedUsers = sessionPrefs.getPendingDeletedUsers() - deletedUsers
        midSyncDeletedUsers.forEach { mergedUsersMap.remove(it) }
        dao.getUsersOnce()
            .filter { it.pendingSync && it.id !in pushedUserIds && it.id !in midSyncDeletedUsers }
            .forEach { mergedUsersMap[it.id] = it }

        val targetList = mergedUsersMap.values.toList()
        if (targetList != localUsers) {
            dao.replaceAllUsers(targetList)
        }
        return syncedChanges
    }

    suspend fun syncAllTables(
        dao: KasirDao,
        sessionPrefs: SessionPreferences,
        url: String,
        anonKey: String,
        forceFullReconcile: Boolean = false
    ): SyncBridgeResult = coroutineScope {
        val syncedChanges = AtomicInteger(0)
        val syncStartedAtMs = System.currentTimeMillis()
        val missingOptionalTables = ConcurrentHashMap.newKeySet<String>()

        val session = sessionPrefs.sessionFlow.first()
        val dbKey = session.databaseId.ifBlank { SupabaseSyncClient.buildDatabaseTag(url) }
        val (lastDeltaMs, lastFullMs) = sessionPrefs.getDeltaSyncState(dbKey)
        val localUsersExist = dao.getUsersOnce().isNotEmpty()
        val useDelta = !forceFullReconcile &&
            localUsersExist &&
            lastDeltaMs > 0L &&
            lastFullMs > 0L &&
            (syncStartedAtMs - lastFullMs) < FULL_RECONCILE_INTERVAL_MS
        val deltaSinceMs = if (useDelta) (lastDeltaMs - CLOCK_SKEW_BUFFER_MS).coerceAtLeast(1L) else 0L

        // Handle pending reset saldo first so transactions/cash_flows fetches stay consistent
        val pendingReset = sessionPrefs.isPendingResetSaldo()
        if (pendingReset) {
            SupabaseSyncClient.deleteAllRows(url, anonKey, "transactions", "id_transaksi")
            SupabaseSyncClient.deleteAllRows(url, anonKey, "cash_flows", "id_kas")
            sessionPrefs.setPendingResetSaldo(false)
            syncedChanges.incrementAndGet()
        }

        val jobs = listOf(
            // 1. Users
            async(Dispatchers.IO) {
                syncedChanges.addAndGet(syncUsersOnly(dao, sessionPrefs, url, anonKey))
            },

            // 2. Customers (Delta-capable via updated_at_ms)
            async(Dispatchers.IO) {
                val deletedCustomers = sessionPrefs.getPendingDeletedCustomers()
                val localCustomers = dao.getCustomersOnce()
                val pendingCustomers = localCustomers.filter { it.pendingSync }
                val remoteCustomers = parseCustomers(
                    SupabaseSyncClient.fetchTable(
                        url, anonKey, "customers",
                        columns = COLS_CUSTOMERS,
                        deltaColumn = if (useDelta) "updated_at_ms" else null,
                        sinceMs = deltaSinceMs
                    )
                )
                val mergedCustomersMap = linkedMapOf<String, CustomerEntity>()
                if (useDelta) {
                    localCustomers.filterNot { it.id in deletedCustomers }.forEach { mergedCustomersMap[it.id] = it }
                }
                remoteCustomers.filterNot { it.id in deletedCustomers }.forEach { mergedCustomersMap[it.id] = it }
                val toPushCustomers = mutableListOf<CustomerEntity>()
                pendingCustomers.forEach { local ->
                    val remote = mergedCustomersMap[local.id]
                    val winner = if (remote != null && !remote.pendingSync && remote.updatedAtMs > local.updatedAtMs) {
                        remote.copy(pendingSync = false)
                    } else {
                        toPushCustomers.add(local.copy(pendingSync = false))
                        local.copy(pendingSync = false)
                    }
                    mergedCustomersMap[local.id] = winner
                }
                val pushedCustomerIds = toPushCustomers.mapTo(HashSet()) { it.id }
                if (toPushCustomers.isNotEmpty()) {
                    SupabaseSyncClient.upsertRows(url, anonKey, "customers", customersToJson(toPushCustomers), "id")
                    syncedChanges.addAndGet(toPushCustomers.size)
                }
                if (deletedCustomers.isNotEmpty()) {
                    SupabaseSyncClient.deleteByIds(url, anonKey, "customers", "id", deletedCustomers)
                    sessionPrefs.removePendingDeletedCustomers(deletedCustomers)
                    syncedChanges.addAndGet(deletedCustomers.size)
                }
                val midSyncDeletedCustomers = sessionPrefs.getPendingDeletedCustomers() - deletedCustomers
                midSyncDeletedCustomers.forEach { mergedCustomersMap.remove(it) }
                dao.getCustomersOnce().filter {
                    it.pendingSync && it.id !in midSyncDeletedCustomers &&
                        (it.id !in pushedCustomerIds || it.updatedAtMs > syncStartedAtMs)
                }.forEach { mergedCustomersMap[it.id] = it }
                val finalCustomers = mergedCustomersMap.values.toList()
                if (useDelta) {
                    val toUpsert = (remoteCustomers.filterNot { it.id in deletedCustomers } + toPushCustomers)
                        .map { mergedCustomersMap[it.id] ?: it }
                        .distinctBy { it.id }
                    if (toUpsert.isNotEmpty()) dao.insertCustomers(toUpsert)
                    if (deletedCustomers.isNotEmpty()) dao.deleteCustomersByIds(deletedCustomers.toList())
                } else if (finalCustomers != localCustomers) {
                    dao.replaceAllCustomers(finalCustomers)
                }
            },

            // 3 & 8. Stock Movements Atomic RPC + Products (sequential for stock accuracy, parallel with other tables)
            async(Dispatchers.IO) {
                val rpcAdjustedStocks = HashMap<String, Int>()
                val stockMovementsMissing = runCatching {
                    val localMovements = dao.getStockMovementsOnce()
                    val pendingMovements = localMovements.filter { it.pendingSync }
                    pendingMovements
                        .filter { it.qtyPerubahan != 0 && !it.jenis.equals("STOK_AWAL", ignoreCase = true) }
                        .groupBy { it.productId }
                        .forEach { (productId, movs) ->
                            val deltaSum = movs.sumOf { it.qtyPerubahan }
                            if (deltaSum != 0) {
                                val updatedRemote = SupabaseSyncClient.adjustProductStockRpc(
                                    url, anonKey, productId, deltaSum
                                )
                                if (updatedRemote != null) {
                                    rpcAdjustedStocks[productId] = updatedRemote
                                }
                            }
                        }
                    false
                }.getOrElse { err ->
                    if (!SupabaseSyncClient.isMissingTableError(err)) throw err
                    missingOptionalTables.add("stock_movements")
                    true
                }

                // 3. Products (Delta-capable via updated_at_ms)
                val deletedProducts = sessionPrefs.getPendingDeletedProducts()
                val localProducts = dao.getProductsOnce()
                val pendingProducts = localProducts.filter { it.pendingSync }
                val pushedProductIds = pendingProducts.mapTo(HashSet()) { it.id }
                val remoteProducts = parseProducts(
                    SupabaseSyncClient.fetchTable(
                        url, anonKey, "products",
                        columns = COLS_PRODUCTS,
                        deltaColumn = if (useDelta) "updated_at_ms" else null,
                        sinceMs = deltaSinceMs
                    )
                )
                val mergedProductsMap = linkedMapOf<String, ProductEntity>()
                if (useDelta) {
                    localProducts.filterNot { it.id in deletedProducts }.forEach { mergedProductsMap[it.id] = it }
                }
                remoteProducts.filterNot { it.id in deletedProducts }.forEach { mergedProductsMap[it.id] = it }
                val adjustedPendingProducts = pendingProducts.map { localProd ->
                    val rpcStock = rpcAdjustedStocks[localProd.id]
                    if (rpcStock != null) {
                        localProd.copy(stok = rpcStock, pendingSync = false)
                    } else {
                        localProd.copy(pendingSync = false)
                    }
                }
                adjustedPendingProducts.forEach { mergedProductsMap[it.id] = it }
                if (adjustedPendingProducts.isNotEmpty()) {
                    SupabaseSyncClient.upsertRows(url, anonKey, "products", productsToJson(adjustedPendingProducts), "id")
                    syncedChanges.addAndGet(adjustedPendingProducts.size)
                }
                if (deletedProducts.isNotEmpty()) {
                    SupabaseSyncClient.deleteByIds(url, anonKey, "products", "id", deletedProducts)
                    sessionPrefs.removePendingDeletedProducts(deletedProducts)
                    syncedChanges.addAndGet(deletedProducts.size)
                }
                val midSyncDeletedProducts = sessionPrefs.getPendingDeletedProducts() - deletedProducts
                midSyncDeletedProducts.forEach { mergedProductsMap.remove(it) }
                dao.getProductsOnce().filter {
                    it.pendingSync && it.id !in midSyncDeletedProducts &&
                        (it.id !in pushedProductIds || it.updatedAtMs > syncStartedAtMs)
                }.forEach { mergedProductsMap[it.id] = it }
                val finalProducts = mergedProductsMap.values.toList()
                if (useDelta) {
                    val toUpsert = (remoteProducts.filterNot { it.id in deletedProducts } + adjustedPendingProducts)
                        .mapNotNull { mergedProductsMap[it.id] }
                        .distinctBy { it.id }
                    if (toUpsert.isNotEmpty()) dao.insertProducts(toUpsert)
                    if (deletedProducts.isNotEmpty()) dao.deleteProductsByIds(deletedProducts.toList())
                } else if (finalProducts != localProducts) {
                    dao.replaceAllProducts(finalProducts)
                }

                // 8. Stock Movements history push/pull
                if (!stockMovementsMissing) {
                    runCatching {
                        val localMovements = dao.getStockMovementsOnce()
                        val pendingMovements = localMovements.filter { it.pendingSync }
                        val pushedMovementIds = pendingMovements.mapTo(HashSet()) { it.id }
                        val remoteMovements = parseStockMovements(
                            SupabaseSyncClient.fetchTable(
                                url, anonKey, "stock_movements",
                                columns = COLS_STOCK_MOVEMENTS,
                                deltaColumn = if (useDelta) "updated_at_ms" else null,
                                sinceMs = deltaSinceMs
                            )
                        )
                        val mergedMovementsMap = linkedMapOf<String, StockMovementEntity>()
                        if (useDelta) {
                            localMovements.forEach { mergedMovementsMap[it.id] = it }
                        }
                        remoteMovements.forEach { mergedMovementsMap[it.id] = it }
                        pendingMovements.forEach { mergedMovementsMap[it.id] = it.copy(pendingSync = false) }
                        if (pendingMovements.isNotEmpty()) {
                            SupabaseSyncClient.upsertRows(
                                url, anonKey, "stock_movements", stockMovementsToJson(pendingMovements), "id"
                            )
                            syncedChanges.addAndGet(pendingMovements.size)
                        }
                        dao.getStockMovementsOnce().filter {
                            it.pendingSync && (it.id !in pushedMovementIds || it.updatedAtMs > syncStartedAtMs)
                        }.forEach { mergedMovementsMap[it.id] = it }
                        val finalMovements = mergedMovementsMap.values.toList()
                        if (useDelta) {
                            val toUpsert = (remoteMovements + pendingMovements)
                                .mapNotNull { mergedMovementsMap[it.id] }
                                .distinctBy { it.id }
                            if (toUpsert.isNotEmpty()) dao.insertStockMovements(toUpsert)
                        } else if (finalMovements != localMovements) {
                            dao.replaceAllStockMovements(finalMovements)
                        }
                    }.onFailure { err ->
                        if (!SupabaseSyncClient.isMissingTableError(err)) throw err
                        missingOptionalTables.add("stock_movements")
                    }
                }
            },

            // 4. Transactions (Delta-capable via updated_at_ms)
            async(Dispatchers.IO) {
                val deletedTransactions = sessionPrefs.getPendingDeletedTransactions()
                val localTransactions = dao.getTransactionsOnce()
                val pendingTransactions = localTransactions.filter { it.pendingSync }
                val pushedTransactionIds = pendingTransactions.mapTo(HashSet()) { it.idTransaksi }
                val remoteTransactions = if (pendingReset) {
                    emptyList()
                } else {
                    parseTransactions(
                        SupabaseSyncClient.fetchTable(
                            url, anonKey, "transactions",
                            columns = COLS_TRANSACTIONS,
                            deltaColumn = if (useDelta) "updated_at_ms" else null,
                            sinceMs = deltaSinceMs
                        )
                    )
                }
                val mergedTrxMap = linkedMapOf<String, TransactionEntity>()
                if (useDelta) {
                    localTransactions.filterNot { it.idTransaksi in deletedTransactions }.forEach {
                        mergedTrxMap[it.idTransaksi] = it
                    }
                }
                remoteTransactions.filterNot { it.idTransaksi in deletedTransactions }.forEach {
                    mergedTrxMap[it.idTransaksi] = it
                }
                pendingTransactions.forEach { mergedTrxMap[it.idTransaksi] = it.copy(pendingSync = false) }
                if (pendingTransactions.isNotEmpty()) {
                    SupabaseSyncClient.upsertRows(
                        url, anonKey, "transactions", transactionsToJson(pendingTransactions), "id_transaksi"
                    )
                    syncedChanges.addAndGet(pendingTransactions.size)
                }
                if (deletedTransactions.isNotEmpty()) {
                    SupabaseSyncClient.deleteByIds(url, anonKey, "transactions", "id_transaksi", deletedTransactions)
                    sessionPrefs.removePendingDeletedTransactions(deletedTransactions)
                    syncedChanges.addAndGet(deletedTransactions.size)
                }
                val midSyncDeletedTrx = sessionPrefs.getPendingDeletedTransactions() - deletedTransactions
                midSyncDeletedTrx.forEach { mergedTrxMap.remove(it) }
                dao.getTransactionsOnce().filter {
                    it.pendingSync && it.idTransaksi !in midSyncDeletedTrx &&
                        (it.idTransaksi !in pushedTransactionIds || it.updatedAtMs > syncStartedAtMs)
                }.forEach { mergedTrxMap[it.idTransaksi] = it }
                val mergedTrxList = mergedTrxMap.values.toList()
                if (useDelta) {
                    val deltaRows = (remoteTransactions.filterNot { it.idTransaksi in deletedTransactions } + pendingTransactions)
                        .mapNotNull { mergedTrxMap[it.idTransaksi] }
                        .distinctBy { it.idTransaksi }
                    if (deltaRows.isNotEmpty()) {
                        val deltaItems = deltaRows.flatMap { entity ->
                            entity.toDomain().parseItems().map { item ->
                                TransactionItemEntity.fromCartItem(entity.idTransaksi, item)
                            }
                        }
                        dao.upsertDeltaTransactionsWithItems(deltaRows, deltaItems)
                    }
                    if (deletedTransactions.isNotEmpty()) {
                        dao.deleteTransactionsByIds(deletedTransactions.toList())
                    }
                } else if (mergedTrxList != localTransactions) {
                    val mergedTrxItems = mergedTrxList.flatMap { entity ->
                        entity.toDomain().parseItems().map { item ->
                            TransactionItemEntity.fromCartItem(entity.idTransaksi, item)
                        }
                    }
                    dao.replaceAllTransactionsWithItems(mergedTrxList, mergedTrxItems)
                }
            },

            // 5. Cash Flows
            async(Dispatchers.IO) {
                val deletedCashFlows = sessionPrefs.getPendingDeletedCashFlows()
                val localCashFlows = dao.getCashFlowsOnce()
                val pendingCashFlows = localCashFlows.filter { it.pendingSync }
                val pushedCashFlowIds = pendingCashFlows.mapTo(HashSet()) { it.idKas }
                val remoteCashFlows = if (pendingReset) {
                    emptyList()
                } else {
                    parseCashFlows(SupabaseSyncClient.fetchTable(url, anonKey, "cash_flows", columns = COLS_CASH_FLOWS))
                }
                val mergedKasMap = linkedMapOf<String, CashFlowEntity>()
                remoteCashFlows.filterNot { it.idKas in deletedCashFlows }.forEach { mergedKasMap[it.idKas] = it }
                pendingCashFlows.forEach { mergedKasMap[it.idKas] = it.copy(pendingSync = false) }
                if (pendingCashFlows.isNotEmpty()) {
                    SupabaseSyncClient.upsertRows(
                        url, anonKey, "cash_flows", cashFlowsToJson(pendingCashFlows), "id_kas"
                    )
                    syncedChanges.addAndGet(pendingCashFlows.size)
                }
                if (deletedCashFlows.isNotEmpty()) {
                    SupabaseSyncClient.deleteByIds(url, anonKey, "cash_flows", "id_kas", deletedCashFlows)
                    sessionPrefs.removePendingDeletedCashFlows(deletedCashFlows)
                    syncedChanges.addAndGet(deletedCashFlows.size)
                }
                val midSyncDeletedKas = sessionPrefs.getPendingDeletedCashFlows() - deletedCashFlows
                midSyncDeletedKas.forEach { mergedKasMap.remove(it) }
                dao.getCashFlowsOnce().filter {
                    it.pendingSync && it.idKas !in pushedCashFlowIds && it.idKas !in midSyncDeletedKas
                }.forEach { mergedKasMap[it.idKas] = it }
                val finalKas = mergedKasMap.values.toList()
                if (finalKas != localCashFlows) {
                    dao.replaceAllCashFlows(finalKas)
                }
            },

            // 6. Store Settings
            async(Dispatchers.IO) {
                val localSettings = dao.getStoreSettingsOnce()
                if (localSettings?.pendingSync == true) {
                    SupabaseSyncClient.upsertRows(
                        url, anonKey, "store_settings", storeSettingsToJson(localSettings), "id"
                    )
                    dao.markStoreSettingsSynced()
                    syncedChanges.incrementAndGet()
                    sessionPrefs.saveStoreProfileBackup(
                        localSettings.namaWarung,
                        localSettings.alamat,
                        localSettings.noTelepon,
                        localSettings.catatanStruk
                    )
                } else {
                    parseStoreSettings(SupabaseSyncClient.fetchTable(url, anonKey, "store_settings", columns = COLS_STORE_SETTINGS))?.let { remoteSettings ->
                        val freshSettings = dao.getStoreSettingsOnce()
                        if (freshSettings?.pendingSync != true && freshSettings != remoteSettings) {
                            dao.upsertStoreSettings(remoteSettings)
                            sessionPrefs.saveStoreProfileBackup(
                                remoteSettings.namaWarung,
                                remoteSettings.alamat,
                                remoteSettings.noTelepon,
                                remoteSettings.catatanStruk
                            )
                        }
                    }
                }
            },

            // 7. Suppliers (Gudang - opsional, Delta-capable via updated_at_ms)
            async(Dispatchers.IO) {
                runCatching {
                    val deletedSuppliers = sessionPrefs.getPendingDeletedSuppliers()
                    val localSuppliers = dao.getSuppliersOnce()
                    val pendingSuppliers = localSuppliers.filter { it.pendingSync }
                    val pushedSupplierIds = pendingSuppliers.mapTo(HashSet()) { it.id }
                    val remoteSuppliers = parseSuppliers(
                        SupabaseSyncClient.fetchTable(
                            url, anonKey, "suppliers",
                            columns = COLS_SUPPLIERS,
                            deltaColumn = if (useDelta) "updated_at_ms" else null,
                            sinceMs = deltaSinceMs
                        )
                    )
                    val mergedSuppliersMap = linkedMapOf<String, SupplierEntity>()
                    if (useDelta) {
                        localSuppliers.filterNot { it.id in deletedSuppliers }.forEach { mergedSuppliersMap[it.id] = it }
                    }
                    remoteSuppliers.filterNot { it.id in deletedSuppliers }.forEach { mergedSuppliersMap[it.id] = it }
                    pendingSuppliers.forEach { mergedSuppliersMap[it.id] = it.copy(pendingSync = false) }
                    if (pendingSuppliers.isNotEmpty()) {
                        SupabaseSyncClient.upsertRows(
                            url, anonKey, "suppliers", suppliersToJson(pendingSuppliers), "id"
                        )
                        syncedChanges.addAndGet(pendingSuppliers.size)
                    }
                    if (deletedSuppliers.isNotEmpty()) {
                        SupabaseSyncClient.deleteByIds(url, anonKey, "suppliers", "id", deletedSuppliers)
                        sessionPrefs.removePendingDeletedSuppliers(deletedSuppliers)
                        syncedChanges.addAndGet(deletedSuppliers.size)
                    }
                    val midSyncDeletedSuppliers = sessionPrefs.getPendingDeletedSuppliers() - deletedSuppliers
                    midSyncDeletedSuppliers.forEach { mergedSuppliersMap.remove(it) }
                    dao.getSuppliersOnce().filter {
                        it.pendingSync && it.id !in midSyncDeletedSuppliers &&
                            (it.id !in pushedSupplierIds || it.updatedAtMs > syncStartedAtMs)
                    }.forEach { mergedSuppliersMap[it.id] = it }
                    val finalSuppliers = mergedSuppliersMap.values.toList()
                    if (useDelta) {
                        val toUpsert = (remoteSuppliers.filterNot { it.id in deletedSuppliers } + pendingSuppliers)
                            .mapNotNull { mergedSuppliersMap[it.id] }
                            .distinctBy { it.id }
                        if (toUpsert.isNotEmpty()) dao.insertSuppliers(toUpsert)
                        deletedSuppliers.forEach { dao.deleteSupplierById(it) }
                    } else if (finalSuppliers != localSuppliers) {
                        dao.replaceAllSuppliers(finalSuppliers)
                    }
                }.onFailure { err ->
                    if (!SupabaseSyncClient.isMissingTableError(err)) throw err
                    missingOptionalTables.add("suppliers")
                }
            },

            // Stock Movements handled sequentially together with Products above

            // 9. Stock Opname (opsional)
            async(Dispatchers.IO) {
                runCatching {
                    val localOpnames = dao.getStockOpnamesOnce()
                    val pendingOpnames = localOpnames.filter { it.pendingSync }
                    val pushedOpnameIds = pendingOpnames.mapTo(HashSet()) { it.id }
                    val remoteOpnames = parseStockOpnames(
                        SupabaseSyncClient.fetchTable(url, anonKey, "stock_opname", columns = COLS_STOCK_OPNAME)
                    )
                    val mergedOpnamesMap = linkedMapOf<String, StockOpnameEntity>()
                    remoteOpnames.forEach { mergedOpnamesMap[it.id] = it }
                    pendingOpnames.forEach { mergedOpnamesMap[it.id] = it.copy(pendingSync = false) }
                    if (pendingOpnames.isNotEmpty()) {
                        SupabaseSyncClient.upsertRows(
                            url, anonKey, "stock_opname", stockOpnamesToJson(pendingOpnames), "id"
                        )
                        syncedChanges.addAndGet(pendingOpnames.size)
                    }
                    dao.getStockOpnamesOnce().filter {
                        it.pendingSync && it.id !in pushedOpnameIds
                    }.forEach { mergedOpnamesMap[it.id] = it }
                    val finalOpnames = mergedOpnamesMap.values.toList()
                    if (finalOpnames != localOpnames) {
                        dao.replaceAllStockOpnames(finalOpnames)
                    }
                }.onFailure { err ->
                    if (!SupabaseSyncClient.isMissingTableError(err)) throw err
                    missingOptionalTables.add("stock_opname")
                }
            },

            // 10. Product Discounts (opsional, Delta-capable via updated_at_ms)
            async(Dispatchers.IO) {
                runCatching {
                    val deletedDiscounts = sessionPrefs.getPendingDeletedDiscounts()
                    val localDiscounts = dao.getProductDiscountsOnce()
                    val pendingDiscounts = localDiscounts.filter { it.pendingSync }
                    val remoteDiscounts = parseProductDiscounts(
                        SupabaseSyncClient.fetchTable(
                            url, anonKey, "product_discounts",
                            columns = COLS_DISCOUNTS,
                            deltaColumn = if (useDelta) "updated_at_ms" else null,
                            sinceMs = deltaSinceMs
                        )
                    )
                    val mergedDiscountsMap = linkedMapOf<String, ProductDiscountEntity>()
                    if (useDelta) {
                        localDiscounts.filterNot { it.productId in deletedDiscounts }.forEach {
                            mergedDiscountsMap[it.productId] = it
                        }
                    }
                    remoteDiscounts.filterNot { it.productId in deletedDiscounts }.forEach {
                        mergedDiscountsMap[it.productId] = it
                    }
                    val toPushDiscounts = mutableListOf<ProductDiscountEntity>()
                    pendingDiscounts.forEach { local ->
                        val remote = mergedDiscountsMap[local.productId]
                        val winner = if (remote != null && !remote.pendingSync && remote.updatedAtMs > local.updatedAtMs) {
                            remote.copy(pendingSync = false)
                        } else {
                            toPushDiscounts.add(local.copy(pendingSync = false))
                            local.copy(pendingSync = false)
                        }
                        mergedDiscountsMap[local.productId] = winner
                    }
                    val pushedDiscountIds = toPushDiscounts.mapTo(HashSet()) { it.productId }
                    if (toPushDiscounts.isNotEmpty()) {
                        SupabaseSyncClient.upsertRows(
                            url, anonKey, "product_discounts", productDiscountsToJson(toPushDiscounts), "product_id"
                        )
                        syncedChanges.addAndGet(toPushDiscounts.size)
                    }
                    if (deletedDiscounts.isNotEmpty()) {
                        SupabaseSyncClient.deleteByIds(url, anonKey, "product_discounts", "product_id", deletedDiscounts)
                        sessionPrefs.removePendingDeletedDiscounts(deletedDiscounts)
                        syncedChanges.addAndGet(deletedDiscounts.size)
                    }
                    val midSyncDeletedDiscounts = sessionPrefs.getPendingDeletedDiscounts() - deletedDiscounts
                    midSyncDeletedDiscounts.forEach { mergedDiscountsMap.remove(it) }
                    dao.getProductDiscountsOnce().filter {
                        it.pendingSync && it.productId !in midSyncDeletedDiscounts &&
                            (it.productId !in pushedDiscountIds || it.updatedAtMs > syncStartedAtMs)
                    }.forEach { mergedDiscountsMap[it.productId] = it }
                    val finalDiscounts = mergedDiscountsMap.values.toList()
                    if (useDelta) {
                        val toUpsert = (remoteDiscounts.filterNot { it.productId in deletedDiscounts } + toPushDiscounts)
                            .mapNotNull { mergedDiscountsMap[it.productId] }
                            .distinctBy { it.productId }
                        if (toUpsert.isNotEmpty()) dao.insertProductDiscounts(toUpsert)
                        deletedDiscounts.forEach { dao.deleteProductDiscountByProductId(it) }
                    } else if (finalDiscounts != localDiscounts) {
                        dao.replaceAllProductDiscounts(finalDiscounts)
                    }
                }.onFailure { err ->
                    if (!SupabaseSyncClient.isMissingTableError(err)) throw err
                    missingOptionalTables.add("product_discounts")
                }
            },

            // 11. Employee Activity Logs (opsional, Delta-capable via created_at_ms)
            async(Dispatchers.IO) {
                runCatching {
                    val localLogs = dao.getActivityLogsOnce()
                    val pendingLogs = localLogs.filter { it.pendingSync }
                    val pushedLogIds = pendingLogs.mapTo(HashSet()) { it.id }
                    val remoteLogs = parseActivityLogs(
                        SupabaseSyncClient.fetchTable(
                            url, anonKey, "activity_logs",
                            columns = COLS_ACTIVITY_LOGS,
                            deltaColumn = if (useDelta) "created_at_ms" else null,
                            sinceMs = deltaSinceMs
                        )
                    )
                    val mergedLogsMap = linkedMapOf<String, ActivityLogEntity>()
                    if (useDelta) {
                        localLogs.forEach { mergedLogsMap[it.id] = it }
                    }
                    remoteLogs.forEach { mergedLogsMap[it.id] = it }
                    pendingLogs.forEach { mergedLogsMap[it.id] = it.copy(pendingSync = false) }
                    if (pendingLogs.isNotEmpty()) {
                        SupabaseSyncClient.upsertRows(
                            url, anonKey, "activity_logs", activityLogsToJson(pendingLogs), "id"
                        )
                        syncedChanges.addAndGet(pendingLogs.size)
                    }
                    dao.getActivityLogsOnce().filter {
                        it.pendingSync && (it.id !in pushedLogIds || it.createdAtMs > syncStartedAtMs)
                    }.forEach { mergedLogsMap[it.id] = it }
                    val finalLogs = mergedLogsMap.values.sortedByDescending { it.createdAtMs }.take(500)
                    if (useDelta) {
                        val toUpsert = (remoteLogs + pendingLogs)
                            .mapNotNull { mergedLogsMap[it.id] }
                            .distinctBy { it.id }
                        if (toUpsert.isNotEmpty()) dao.insertActivityLogs(toUpsert)
                    } else if (finalLogs != localLogs) {
                        dao.replaceAllActivityLogs(finalLogs)
                    }
                }.onFailure { err ->
                    if (!SupabaseSyncClient.isMissingTableError(err)) throw err
                    missingOptionalTables.add("activity_logs")
                }
            },

            // 12. Tutup Kasir / Shift Closing (opsional, Delta-capable via created_at_ms)
            async(Dispatchers.IO) {
                runCatching {
                    val localClosings = dao.getTutupKasirOnce()
                    val pendingClosings = localClosings.filter { it.pendingSync }
                    val pushedClosingIds = pendingClosings.mapTo(HashSet()) { it.id }
                    val remoteClosings = parseTutupKasir(
                        SupabaseSyncClient.fetchTable(
                            url, anonKey, "tutup_kasir",
                            columns = COLS_TUTUP_KASIR,
                            deltaColumn = if (useDelta) "created_at_ms" else null,
                            sinceMs = deltaSinceMs
                        )
                    )
                    val mergedMap = linkedMapOf<String, TutupKasirEntity>()
                    if (useDelta) {
                        localClosings.forEach { mergedMap[it.id] = it }
                    }
                    remoteClosings.forEach { mergedMap[it.id] = it }
                    pendingClosings.forEach { mergedMap[it.id] = it.copy(pendingSync = false) }
                    if (pendingClosings.isNotEmpty()) {
                        SupabaseSyncClient.upsertRows(
                            url, anonKey, "tutup_kasir", tutupKasirToJson(pendingClosings), "id"
                        )
                        syncedChanges.addAndGet(pendingClosings.size)
                    }
                    dao.getTutupKasirOnce().filter {
                        it.pendingSync && (it.id !in pushedClosingIds || it.createdAtMs > syncStartedAtMs)
                    }.forEach { mergedMap[it.id] = it }
                    val finalClosings = mergedMap.values.sortedByDescending { it.createdAtMs }.take(300)
                    if (useDelta) {
                        val toUpsert = (remoteClosings + pendingClosings)
                            .mapNotNull { mergedMap[it.id] }
                            .distinctBy { it.id }
                        if (toUpsert.isNotEmpty()) dao.insertTutupKasirList(toUpsert)
                    } else if (finalClosings != localClosings) {
                        dao.replaceAllTutupKasir(finalClosings)
                    }
                }.onFailure { err ->
                    if (!SupabaseSyncClient.isMissingTableError(err)) throw err
                    missingOptionalTables.add("tutup_kasir")
                }
            },

            // 13. Promo Vouchers (opsional, Delta-capable via updated_at_ms)
            async(Dispatchers.IO) {
                runCatching {
                    val deletedVouchers = sessionPrefs.getPendingDeletedVouchers()
                    val localVouchers = dao.getPromoVouchersOnce()
                    val pendingVouchers = localVouchers.filter { it.pendingSync }
                    val remoteVouchers = parsePromoVouchers(
                        SupabaseSyncClient.fetchTable(
                            url, anonKey, "promo_vouchers",
                            columns = COLS_VOUCHERS,
                            deltaColumn = if (useDelta) "updated_at_ms" else null,
                            sinceMs = deltaSinceMs
                        )
                    )
                    val mergedMap = linkedMapOf<String, PromoVoucherEntity>()
                    if (useDelta) {
                        localVouchers.filterNot { it.id in deletedVouchers }.forEach { mergedMap[it.id] = it }
                    }
                    remoteVouchers.filterNot { it.id in deletedVouchers }.forEach { mergedMap[it.id] = it }
                    val toPush = mutableListOf<PromoVoucherEntity>()
                    pendingVouchers.forEach { local ->
                        val remote = mergedMap[local.id]
                        val winner = if (remote != null && !remote.pendingSync && remote.updatedAtMs > local.updatedAtMs) {
                            remote.copy(pendingSync = false)
                        } else {
                            toPush.add(local.copy(pendingSync = false))
                            local.copy(pendingSync = false)
                        }
                        mergedMap[local.id] = winner
                    }
                    val pushedIds = toPush.mapTo(HashSet()) { it.id }
                    if (toPush.isNotEmpty()) {
                        SupabaseSyncClient.upsertRows(
                            url, anonKey, "promo_vouchers", promoVouchersToJson(toPush), "id"
                        )
                        syncedChanges.addAndGet(toPush.size)
                    }
                    if (deletedVouchers.isNotEmpty()) {
                        SupabaseSyncClient.deleteByIds(url, anonKey, "promo_vouchers", "id", deletedVouchers)
                        sessionPrefs.removePendingDeletedVouchers(deletedVouchers)
                        syncedChanges.addAndGet(deletedVouchers.size)
                    }
                    val midSyncDeleted = sessionPrefs.getPendingDeletedVouchers() - deletedVouchers
                    midSyncDeleted.forEach { mergedMap.remove(it) }
                    dao.getPromoVouchersOnce().filter {
                        it.pendingSync && it.id !in midSyncDeleted &&
                            (it.id !in pushedIds || it.updatedAtMs > syncStartedAtMs)
                    }.forEach { mergedMap[it.id] = it }
                    val finalVouchers = mergedMap.values.toList()
                    if (useDelta) {
                        val toUpsert = (remoteVouchers.filterNot { it.id in deletedVouchers } + toPush)
                            .mapNotNull { mergedMap[it.id] }
                            .distinctBy { it.id }
                        if (toUpsert.isNotEmpty()) dao.insertPromoVouchers(toUpsert)
                        deletedVouchers.forEach { dao.deletePromoVoucherById(it) }
                    } else if (finalVouchers != localVouchers) {
                        dao.replaceAllPromoVouchers(finalVouchers)
                    }
                }.onFailure { err ->
                    if (!SupabaseSyncClient.isMissingTableError(err)) throw err
                    missingOptionalTables.add("promo_vouchers")
                }
            },

            // 14. Sales Returns (opsional, Delta-capable via updated_at_ms)
            async(Dispatchers.IO) {
                runCatching {
                    val deletedReturns = sessionPrefs.getPendingDeletedReturns()
                    val localReturns = dao.getSalesReturnsOnce()
                    val pendingReturns = localReturns.filter { it.pendingSync }
                    val pushedIds = pendingReturns.mapTo(HashSet()) { it.id }
                    val remoteReturns = parseSalesReturns(
                        SupabaseSyncClient.fetchTable(
                            url, anonKey, "sales_returns",
                            columns = COLS_RETURNS,
                            deltaColumn = if (useDelta) "updated_at_ms" else null,
                            sinceMs = deltaSinceMs
                        )
                    )
                    val mergedMap = linkedMapOf<String, SalesReturnEntity>()
                    if (useDelta) {
                        localReturns.filterNot { it.id in deletedReturns }.forEach { mergedMap[it.id] = it }
                    }
                    remoteReturns.filterNot { it.id in deletedReturns }.forEach { mergedMap[it.id] = it }
                    pendingReturns.forEach { mergedMap[it.id] = it.copy(pendingSync = false) }
                    if (pendingReturns.isNotEmpty()) {
                        SupabaseSyncClient.upsertRows(
                            url, anonKey, "sales_returns", salesReturnsToJson(pendingReturns), "id"
                        )
                        syncedChanges.addAndGet(pendingReturns.size)
                    }
                    if (deletedReturns.isNotEmpty()) {
                        SupabaseSyncClient.deleteByIds(url, anonKey, "sales_returns", "id", deletedReturns)
                        sessionPrefs.removePendingDeletedReturns(deletedReturns)
                        syncedChanges.addAndGet(deletedReturns.size)
                    }
                    val midSyncDeleted = sessionPrefs.getPendingDeletedReturns() - deletedReturns
                    midSyncDeleted.forEach { mergedMap.remove(it) }
                    dao.getSalesReturnsOnce().filter {
                        it.pendingSync && it.id !in midSyncDeleted &&
                            (it.id !in pushedIds || it.updatedAtMs > syncStartedAtMs)
                    }.forEach { mergedMap[it.id] = it }
                    val finalReturns = mergedMap.values.sortedByDescending { it.createdAtMs }
                    if (useDelta) {
                        val toUpsert = (remoteReturns.filterNot { it.id in deletedReturns } + pendingReturns)
                            .mapNotNull { mergedMap[it.id] }
                            .distinctBy { it.id }
                        if (toUpsert.isNotEmpty()) dao.insertSalesReturns(toUpsert)
                        deletedReturns.forEach { dao.deleteSalesReturnById(it) }
                    } else if (finalReturns != localReturns) {
                        dao.replaceAllSalesReturns(finalReturns)
                    }
                }.onFailure { err ->
                    if (!SupabaseSyncClient.isMissingTableError(err)) throw err
                    missingOptionalTables.add("sales_returns")
                }
            },

            // 15. Custom Items History (opsional, autocomplete Mode Custom)
            async(Dispatchers.IO) {
                runCatching {
                    val localCustom = dao.getCustomItemsHistoryOnce()
                    val pendingCustom = localCustom.filter { it.pendingSync }
                    val remoteCustom = parseCustomItemsHistory(
                        SupabaseSyncClient.fetchTable(url, anonKey, "custom_items_history", columns = COLS_CUSTOM_ITEMS)
                    )
                    val mergedMap = linkedMapOf<String, CustomItemHistoryEntity>()
                    remoteCustom.forEach { mergedMap[it.id] = it }
                    val toPush = mutableListOf<CustomItemHistoryEntity>()
                    pendingCustom.forEach { local ->
                        val remote = mergedMap[local.id]
                        val winner = if (remote != null && remote.lastUsedAtMs > local.lastUsedAtMs) {
                            remote.copy(pendingSync = false)
                        } else {
                            toPush.add(local.copy(pendingSync = false))
                            local.copy(pendingSync = false)
                        }
                        mergedMap[local.id] = winner
                    }
                    if (toPush.isNotEmpty()) {
                        SupabaseSyncClient.upsertRows(url, anonKey, "custom_items_history", customItemsHistoryToJson(toPush), "id")
                        syncedChanges.addAndGet(toPush.size)
                    }
                    val finalCustom = mergedMap.values.sortedByDescending { it.usageCount }.take(200)
                    if (finalCustom != localCustom) {
                        dao.replaceAllCustomItemsHistory(finalCustom)
                    }
                }.onFailure { err ->
                    if (!SupabaseSyncClient.isMissingTableError(err)) throw err
                    missingOptionalTables.add("custom_items_history")
                }
            }
        )

        jobs.awaitAll()

        sessionPrefs.recordDeltaSyncCursor(
            databaseId = dbKey,
            cursorMs = syncStartedAtMs,
            fullReconciledAtMs = if (!useDelta) syncStartedAtMs else null
        )

        SyncBridgeResult(
            syncedChanges = syncedChanges.get(),
            missingOptionalTables = missingOptionalTables.toSet()
        )
    }

    private fun parseUsers(arr: JSONArray, fallbackEmail: String): List<UserEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            val rawNama = if (o.isNull("nama")) "" else o.optString("nama", "").trim().let {
                if (it.equals("Owner", ignoreCase = true) || it.equals("Pengguna", ignoreCase = true)) "" else it
            }
            UserEntity(
                id = id,
                nama = rawNama,
                username = o.optString("username", ""),
                password = o.optString("password", ""),
                role = o.optString("role", "Kasir"),
                email = o.optString("email", fallbackEmail).ifBlank { fallbackEmail },
                fotoUrl = o.optString("foto_url", ""),
                noTelepon = o.optString("no_telepon", ""),
                pendingSync = false
            )
        }

    private fun usersToJson(list: List<UserEntity>): JSONArray = JSONArray().apply {
        list.forEach { u ->
            put(JSONObject().apply {
                put("id", u.id)
                put("nama", u.nama)
                put("username", u.username)
                put("password", u.password)
                put("role", u.role)
                put("email", u.email)
                put("foto_url", u.fotoUrl)
                put("no_telepon", u.noTelepon)
            })
        }
    }

    private fun parseCustomers(arr: JSONArray): List<CustomerEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            CustomerEntity(
                id = id,
                nama = o.optString("nama", "Pelanggan"),
                noTelepon = o.optString("no_telepon", ""),
                alamat = o.optString("alamat", ""),
                catatan = o.optString("catatan", ""),
                totalTransaksi = o.optInt("total_transaksi", 0),
                totalBelanja = o.optLong("total_belanja", 0L),
                totalHutang = o.optLong("total_hutang", 0L),
                loyaltyPoints = o.optInt("loyalty_points", 0),
                creditBalance = o.optLong("credit_balance", 0L),
                tierOverride = o.optString("tier_override", ""),
                updatedAtMs = o.optLong("updated_at_ms", System.currentTimeMillis()),
                pendingSync = false
            )
        }

    private fun customersToJson(list: List<CustomerEntity>): JSONArray = JSONArray().apply {
        list.forEach { c ->
            put(JSONObject().apply {
                put("id", c.id)
                put("nama", c.nama)
                put("no_telepon", c.noTelepon)
                put("alamat", c.alamat)
                put("catatan", c.catatan)
                put("total_transaksi", c.totalTransaksi)
                put("total_belanja", c.totalBelanja)
                put("total_hutang", c.totalHutang)
                put("loyalty_points", c.loyaltyPoints)
                put("credit_balance", c.creditBalance)
                put("tier_override", c.tierOverride)
                put("updated_at_ms", c.updatedAtMs)
            })
        }
    }

    private fun parseProducts(arr: JSONArray): List<ProductEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            ProductEntity(
                id = id,
                kodeBarcode = o.optString("kode_barcode", ""),
                namaProduk = o.optString("nama_produk", ""),
                kategori = o.optString("kategori", "Umum").ifBlank { "Umum" },
                hargaBeli = o.optLong("harga_beli", 0L),
                hargaJual = o.optLong("harga_jual", 0L),
                stok = o.optInt("stok", 0),
                satuan = o.optString("satuan", "pcs").ifBlank { "pcs" },
                fotoUrl = o.optString("foto_url", ""),
                expiredDate = o.optString("expired_date", "").takeIf { it != "null" }.orEmpty(),
                updatedAtMs = o.optLong("updated_at_ms", System.currentTimeMillis()),
                pendingSync = false
            )
        }

    private fun productsToJson(list: List<ProductEntity>): JSONArray = JSONArray().apply {
        list.forEach { p ->
            put(JSONObject().apply {
                put("id", p.id)
                put("kode_barcode", p.kodeBarcode)
                put("nama_produk", p.namaProduk)
                put("kategori", p.kategori)
                put("harga_beli", p.hargaBeli)
                put("harga_jual", p.hargaJual)
                put("stok", p.stok)
                put("satuan", p.satuan)
                put("foto_url", p.fotoUrl)
                put("expired_date", p.expiredDate)
                put("updated_at_ms", p.updatedAtMs)
            })
        }
    }

    private fun parseTransactions(arr: JSONArray): List<TransactionEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id_transaksi", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            TransactionEntity(
                idTransaksi = id,
                tanggal = o.optString("tanggal", ""),
                waktu = o.optString("waktu", ""),
                kasir = o.optString("kasir", ""),
                metodePesanan = o.optString("metode_pesanan", ""),
                metodeBayar = o.optString("metode_bayar", "-"),
                totalHarga = o.optLong("total_harga", 0L),
                bayar = o.optLong("bayar", 0L),
                kembalian = o.optLong("kembalian", 0L),
                status = o.optString("status", "Selesai"),
                detailItemJson = o.optString("detail_item_json", "{}"),
                customerId = o.optString("customer_id", "").takeIf { it.isNotBlank() && it != "null" },
                updatedAtMs = o.optLong("updated_at_ms", System.currentTimeMillis()),
                pendingSync = false
            )
        }

    private fun transactionsToJson(list: List<TransactionEntity>): JSONArray = JSONArray().apply {
        list.forEach { t ->
            put(JSONObject().apply {
                put("id_transaksi", t.idTransaksi)
                put("tanggal", t.tanggal)
                put("waktu", t.waktu)
                put("kasir", t.kasir)
                put("metode_pesanan", t.metodePesanan)
                put("metode_bayar", t.metodeBayar)
                put("total_harga", t.totalHarga)
                put("bayar", t.bayar)
                put("kembalian", t.kembalian)
                put("status", t.status)
                put("detail_item_json", t.detailItemJson)
                put("customer_id", t.customerId ?: JSONObject.NULL)
                put("updated_at_ms", t.updatedAtMs)
            })
        }
    }

    private fun parseCashFlows(arr: JSONArray): List<CashFlowEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id_kas", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            CashFlowEntity(
                idKas = id,
                tanggal = o.optString("tanggal", ""),
                waktu = o.optString("waktu", ""),
                jenisTransaksi = o.optString("jenis_transaksi", "Masuk"),
                metode = o.optString("metode", "Tunai"),
                nominal = o.optLong("nominal", 0L),
                keterangan = o.optString("keterangan", ""),
                inputOleh = o.optString("input_oleh", ""),
                pendingSync = false
            )
        }

    private fun cashFlowsToJson(list: List<CashFlowEntity>): JSONArray = JSONArray().apply {
        list.forEach { c ->
            put(JSONObject().apply {
                put("id_kas", c.idKas)
                put("tanggal", c.tanggal)
                put("waktu", c.waktu)
                put("jenis_transaksi", c.jenisTransaksi)
                put("metode", c.metode)
                put("nominal", c.nominal)
                put("keterangan", c.keterangan)
                put("input_oleh", c.inputOleh)
            })
        }
    }

    private fun parseStoreSettings(arr: JSONArray): StoreSettingsEntity? {
        val o = arr.optJSONObject(0) ?: return null
        return StoreSettingsEntity(
            id = 1,
            namaWarung = o.optString("nama_warung", "Warung Kasir KU"),
            alamat = o.optString("alamat", ""),
            noTelepon = o.optString("no_telepon", ""),
            catatanStruk = o.optString("catatan_struk", "Terima kasih telah berbelanja!"),
            logoUrl = o.optString("logo_url", ""),
            printerModul = o.optString("printer_modul", "v1"),
            printerTipe = o.optString("printer_tipe", "Bluetooth"),
            kertasUkuran = o.optString("kertas_ukuran", "58mm"),
            tampilAlamat = o.optBoolean("tampil_alamat", true),
            tampilTelp = o.optBoolean("tampil_telp", true),
            serviceFeeEnabled = o.optBoolean("service_fee_enabled", false),
            serviceFeeName = o.optString("service_fee_name", "Biaya Layanan").ifBlank { "Biaya Layanan" },
            serviceFeeType = o.optString("service_fee_type", "NOMINAL").ifBlank { "NOMINAL" },
            serviceFeeValue = o.optLong("service_fee_value", 0L).coerceAtLeast(0L),
            taxEnabled = o.optBoolean("tax_enabled", false),
            taxName = o.optString("tax_name", "Pajak").ifBlank { "Pajak" },
            taxPercent = o.optDouble("tax_percent", 0.0).coerceIn(0.0, 100.0),
            pendingSync = false
        )
    }

    private fun storeSettingsToJson(s: StoreSettingsEntity): JSONArray = JSONArray().apply {
        put(JSONObject().apply {
            put("id", 1)
            put("nama_warung", s.namaWarung)
            put("alamat", s.alamat)
            put("no_telepon", s.noTelepon)
            put("catatan_struk", s.catatanStruk)
            put("logo_url", s.logoUrl)
            put("printer_modul", s.printerModul)
            put("printer_tipe", s.printerTipe)
            put("kertas_ukuran", s.kertasUkuran)
            put("tampil_alamat", s.tampilAlamat)
            put("tampil_telp", s.tampilTelp)
            put("service_fee_enabled", s.serviceFeeEnabled)
            put("service_fee_name", s.serviceFeeName)
            put("service_fee_type", s.serviceFeeType)
            put("service_fee_value", s.serviceFeeValue)
            put("tax_enabled", s.taxEnabled)
            put("tax_name", s.taxName)
            put("tax_percent", s.taxPercent)
        })
    }

    private fun parseSuppliers(arr: JSONArray): List<SupplierEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            SupplierEntity(
                id = id,
                nama = o.optString("nama", ""),
                kontak = o.optString("kontak", ""),
                noTelepon = o.optString("no_telepon", ""),
                alamat = o.optString("alamat", ""),
                kategoriPasokan = o.optString("kategori_pasokan", ""),
                catatan = o.optString("catatan", ""),
                updatedAtMs = o.optLong("updated_at_ms", System.currentTimeMillis()),
                pendingSync = false
            )
        }

    private fun suppliersToJson(list: List<SupplierEntity>): JSONArray = JSONArray().apply {
        list.forEach { s ->
            put(JSONObject().apply {
                put("id", s.id)
                put("nama", s.nama)
                put("kontak", s.kontak)
                put("no_telepon", s.noTelepon)
                put("alamat", s.alamat)
                put("kategori_pasokan", s.kategoriPasokan)
                put("catatan", s.catatan)
                put("updated_at_ms", s.updatedAtMs)
            })
        }
    }

    private fun parseStockMovements(arr: JSONArray): List<StockMovementEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            StockMovementEntity(
                id = id,
                productId = o.optString("product_id", ""),
                namaProduk = o.optString("nama_produk", ""),
                jenis = o.optString("jenis", "MASUK"),
                qtyPerubahan = o.optInt("qty_perubahan", 0),
                stokSebelum = o.optInt("stok_sebelum", 0),
                stokSesudah = o.optInt("stok_sesudah", 0),
                hargaSatuan = o.optLong("harga_satuan", 0L),
                supplierId = o.optString("supplier_id", ""),
                supplierNama = o.optString("supplier_nama", ""),
                noReferensi = o.optString("no_referensi", ""),
                catatan = o.optString("catatan", ""),
                tanggal = o.optString("tanggal", ""),
                waktu = o.optString("waktu", ""),
                petugas = o.optString("petugas", ""),
                updatedAtMs = o.optLong("updated_at_ms", System.currentTimeMillis()),
                pendingSync = false
            )
        }

    private fun stockMovementsToJson(list: List<StockMovementEntity>): JSONArray = JSONArray().apply {
        list.forEach { m ->
            put(JSONObject().apply {
                put("id", m.id)
                put("product_id", m.productId)
                put("nama_produk", m.namaProduk)
                put("jenis", m.jenis)
                put("qty_perubahan", m.qtyPerubahan)
                put("stok_sebelum", m.stokSebelum)
                put("stok_sesudah", m.stokSesudah)
                put("harga_satuan", m.hargaSatuan)
                put("supplier_id", m.supplierId)
                put("supplier_nama", m.supplierNama)
                put("no_referensi", m.noReferensi)
                put("catatan", m.catatan)
                put("tanggal", m.tanggal)
                put("waktu", m.waktu)
                put("petugas", m.petugas)
                put("updated_at_ms", m.updatedAtMs)
            })
        }
    }

    private fun parseStockOpnames(arr: JSONArray): List<StockOpnameEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            StockOpnameEntity(
                id = id,
                tanggal = o.optString("tanggal", ""),
                waktu = o.optString("waktu", ""),
                productId = o.optString("product_id", ""),
                namaProduk = o.optString("nama_produk", ""),
                stokSistem = o.optInt("stok_sistem", 0),
                stokFisik = o.optInt("stok_fisik", 0),
                selisih = o.optInt("selisih", 0),
                nilaiSelisih = o.optLong("nilai_selisih", 0L),
                catatan = o.optString("catatan", ""),
                petugas = o.optString("petugas", ""),
                pendingSync = false
            )
        }

    private fun stockOpnamesToJson(list: List<StockOpnameEntity>): JSONArray = JSONArray().apply {
        list.forEach { r ->
            put(JSONObject().apply {
                put("id", r.id)
                put("tanggal", r.tanggal)
                put("waktu", r.waktu)
                put("product_id", r.productId)
                put("nama_produk", r.namaProduk)
                put("stok_sistem", r.stokSistem)
                put("stok_fisik", r.stokFisik)
                put("selisih", r.selisih)
                put("nilai_selisih", r.nilaiSelisih)
                put("catatan", r.catatan)
                put("petugas", r.petugas)
            })
        }
    }

    private fun parseProductDiscounts(arr: JSONArray): List<ProductDiscountEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val productId = o.optString("product_id", "").trim()
            if (productId.isEmpty()) return@mapNotNull null
            ProductDiscountEntity(
                productId = productId,
                productName = o.optString("product_name", ""),
                discountType = o.optString("discount_type", "PERCENT"),
                discountValue = o.optLong("discount_value", 0L),
                active = o.optBoolean("active", true),
                updatedAtMs = o.optLong("updated_at_ms", System.currentTimeMillis()),
                pendingSync = false
            )
        }

    private fun productDiscountsToJson(list: List<ProductDiscountEntity>): JSONArray = JSONArray().apply {
        list.forEach { d ->
            put(JSONObject().apply {
                put("product_id", d.productId)
                put("product_name", d.productName)
                put("discount_type", d.discountType)
                put("discount_value", d.discountValue)
                put("active", d.active)
                put("updated_at_ms", d.updatedAtMs)
            })
        }
    }

    private fun parseActivityLogs(arr: JSONArray): List<ActivityLogEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            ActivityLogEntity(
                id = id,
                userId = o.optString("user_id", ""),
                userName = o.optString("user_name", ""),
                userRole = o.optString("user_role", ""),
                category = o.optString("category", ""),
                actionTitle = o.optString("action_title", ""),
                description = o.optString("description", ""),
                tanggal = o.optString("tanggal", ""),
                waktu = o.optString("waktu", ""),
                createdAtMs = o.optLong("created_at_ms", System.currentTimeMillis()),
                pendingSync = false
            )
        }

    private fun activityLogsToJson(list: List<ActivityLogEntity>): JSONArray = JSONArray().apply {
        list.forEach { a ->
            put(JSONObject().apply {
                put("id", a.id)
                put("user_id", a.userId)
                put("user_name", a.userName)
                put("user_role", a.userRole)
                put("category", a.category)
                put("action_title", a.actionTitle)
                put("description", a.description)
                put("tanggal", a.tanggal)
                put("waktu", a.waktu)
                put("created_at_ms", a.createdAtMs)
            })
        }
    }

    private fun parseTutupKasir(arr: JSONArray): List<TutupKasirEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            TutupKasirEntity(
                id = id,
                tanggal = o.optString("tanggal", ""),
                waktu = o.optString("waktu", ""),
                kasir = o.optString("kasir", ""),
                modalAwal = o.optLong("modal_awal", 0L),
                penjualanTunai = o.optLong("penjualan_tunai", 0L),
                penjualanNonTunai = o.optLong("penjualan_non_tunai", 0L),
                kasMasukTunai = o.optLong("kas_masuk_tunai", 0L),
                kasKeluarTunai = o.optLong("kas_keluar_tunai", 0L),
                kasSeharusnya = o.optLong("kas_seharusnya", 0L),
                kasFisik = o.optLong("kas_fisik", 0L),
                selisih = o.optLong("selisih", 0L),
                totalTransaksi = o.optInt("total_transaksi", 0),
                catatan = o.optString("catatan", ""),
                createdAtMs = o.optLong("created_at_ms", System.currentTimeMillis()),
                pendingSync = false
            )
        }

    private fun tutupKasirToJson(list: List<TutupKasirEntity>): JSONArray = JSONArray().apply {
        list.forEach { r ->
            put(JSONObject().apply {
                put("id", r.id)
                put("tanggal", r.tanggal)
                put("waktu", r.waktu)
                put("kasir", r.kasir)
                put("modal_awal", r.modalAwal)
                put("penjualan_tunai", r.penjualanTunai)
                put("penjualan_non_tunai", r.penjualanNonTunai)
                put("kas_masuk_tunai", r.kasMasukTunai)
                put("kas_keluar_tunai", r.kasKeluarTunai)
                put("kas_seharusnya", r.kasSeharusnya)
                put("kas_fisik", r.kasFisik)
                put("selisih", r.selisih)
                put("total_transaksi", r.totalTransaksi)
                put("catatan", r.catatan)
                put("created_at_ms", r.createdAtMs)
            })
        }
    }

    private fun parsePromoVouchers(arr: JSONArray): List<PromoVoucherEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            PromoVoucherEntity(
                id = id,
                code = o.optString("code", "").trim().uppercase(),
                name = o.optString("name", ""),
                discountType = o.optString("discount_type", "PERCENT"),
                discountValue = o.optLong("discount_value", 0L),
                minPurchase = o.optLong("min_purchase", 0L),
                maxDiscount = o.optLong("max_discount", 0L),
                quota = o.optInt("quota", 0),
                usedCount = o.optInt("used_count", 0),
                expiryDate = o.optString("expiry_date", "").takeIf { it != "null" }.orEmpty(),
                minTier = o.optString("min_tier", "REGULER").ifBlank { "REGULER" },
                active = o.optBoolean("active", true),
                updatedAtMs = o.optLong("updated_at_ms", System.currentTimeMillis()),
                pendingSync = false
            )
        }

    private fun promoVouchersToJson(list: List<PromoVoucherEntity>): JSONArray = JSONArray().apply {
        list.forEach { v ->
            put(JSONObject().apply {
                put("id", v.id)
                put("code", v.code)
                put("name", v.name)
                put("discount_type", v.discountType)
                put("discount_value", v.discountValue)
                put("min_purchase", v.minPurchase)
                put("max_discount", v.maxDiscount)
                put("quota", v.quota)
                put("used_count", v.usedCount)
                put("expiry_date", v.expiryDate)
                put("min_tier", v.minTier)
                put("active", v.active)
                put("updated_at_ms", v.updatedAtMs)
            })
        }
    }

    private fun parseSalesReturns(arr: JSONArray): List<SalesReturnEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            SalesReturnEntity(
                id = id,
                transactionId = o.optString("transaction_id", ""),
                customerId = o.optString("customer_id", "").takeIf { it.isNotBlank() && it != "null" },
                customerName = o.optString("customer_name", ""),
                customerPhone = o.optString("customer_phone", ""),
                tanggal = o.optString("tanggal", ""),
                waktu = o.optString("waktu", ""),
                kasir = o.optString("kasir", ""),
                resolutionMode = o.optString("resolution_mode", "REFUND_CASH"),
                paymentMethod = o.optString("payment_method", "Tunai"),
                alasan = o.optString("alasan", ""),
                catatan = o.optString("catatan", ""),
                returnedItemsJson = o.optString("returned_items_json", "[]"),
                exchangeItemsJson = o.optString("exchange_items_json", "[]"),
                totalReturnValue = o.optLong("total_return_value", 0L),
                totalExchangeValue = o.optLong("total_exchange_value", 0L),
                netAdjustmentAmount = o.optLong("net_adjustment_amount", 0L),
                stockRestoredCount = o.optInt("stock_restored_count", 0),
                createdAtMs = o.optLong("created_at_ms", System.currentTimeMillis()),
                updatedAtMs = o.optLong("updated_at_ms", System.currentTimeMillis()),
                pendingSync = false
            )
        }

    private fun salesReturnsToJson(list: List<SalesReturnEntity>): JSONArray = JSONArray().apply {
        list.forEach { r ->
            put(JSONObject().apply {
                put("id", r.id)
                put("transaction_id", r.transactionId)
                put("customer_id", r.customerId ?: JSONObject.NULL)
                put("customer_name", r.customerName)
                put("customer_phone", r.customerPhone)
                put("tanggal", r.tanggal)
                put("waktu", r.waktu)
                put("kasir", r.kasir)
                put("resolution_mode", r.resolutionMode)
                put("payment_method", r.paymentMethod)
                put("alasan", r.alasan)
                put("catatan", r.catatan)
                put("returned_items_json", r.returnedItemsJson)
                put("exchange_items_json", r.exchangeItemsJson)
                put("total_return_value", r.totalReturnValue)
                put("total_exchange_value", r.totalExchangeValue)
                put("net_adjustment_amount", r.netAdjustmentAmount)
                put("stock_restored_count", r.stockRestoredCount)
                put("created_at_ms", r.createdAtMs)
                put("updated_at_ms", r.updatedAtMs)
            })
        }
    }

    private fun parseCustomItemsHistory(arr: JSONArray): List<CustomItemHistoryEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").trim()
            val nama = o.optString("nama_produk", "").trim()
            if (id.isEmpty() || nama.isEmpty()) return@mapNotNull null
            CustomItemHistoryEntity(
                id = id,
                namaProduk = nama,
                satuan = o.optString("satuan", "pcs").ifBlank { "pcs" },
                hargaTerakhir = o.optLong("harga_terakhir", 0L).coerceAtLeast(0L),
                usageCount = o.optInt("usage_count", 1).coerceAtLeast(1),
                lastUsedAtMs = o.optLong("last_used_at_ms", System.currentTimeMillis()),
                pendingSync = false
            )
        }

    private fun customItemsHistoryToJson(list: List<CustomItemHistoryEntity>): JSONArray = JSONArray().apply {
        list.forEach { c ->
            put(JSONObject().apply {
                put("id", c.id)
                put("nama_produk", c.namaProduk)
                put("satuan", c.satuan)
                put("harga_terakhir", c.hargaTerakhir)
                put("usage_count", c.usageCount)
                put("last_used_at_ms", c.lastUsedAtMs)
            })
        }
    }
}
