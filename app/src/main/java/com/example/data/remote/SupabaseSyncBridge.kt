package com.example.data.remote

import com.example.data.local.ActivityLogEntity
import com.example.data.local.CashFlowEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.KasirDao
import com.example.data.local.ProductDiscountEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.StockMovementEntity
import com.example.data.local.StockOpnameEntity
import com.example.data.local.StoreSettingsEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionItemEntity
import com.example.data.local.UserEntity
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

data class SyncBridgeResult(
    val syncedChanges: Int,
    val missingOptionalTables: Set<String> = emptySet()
)

/**
 * Bidirectional Room <-> Supabase PostgREST synchronization helper for all tables:
 * users, customers, products, transactions, cash_flows, store_settings,
 * suppliers, stock_movements, stock_opname, product_discounts, activity_logs.
 */
object SupabaseSyncBridge {

    suspend fun syncUsersOnly(
        dao: KasirDao,
        sessionPrefs: SessionPreferences,
        url: String,
        anonKey: String
    ): Int {
        var syncedChanges = 0
        val session = sessionPrefs.sessionFlow.first()
        val fallbackEmail = session.connectionLabel.ifBlank { "supabase@kasirku.app" }

        val deletedUsers = sessionPrefs.getPendingDeletedUsers()
        val localUsers = dao.getUsersOnce()
        val pendingUsers = localUsers.filter { it.pendingSync }
        val pushedUserIds = pendingUsers.mapTo(HashSet()) { it.id }
        val remoteUsers = parseUsers(SupabaseSyncClient.fetchTable(url, anonKey, "users"), fallbackEmail)
        val mergedUsersMap = linkedMapOf<String, UserEntity>()
        remoteUsers.filterNot { it.id in deletedUsers }.forEach { mergedUsersMap[it.id] = it }
        pendingUsers.forEach { mergedUsersMap[it.id] = it.copy(pendingSync = false) }
        if (mergedUsersMap.isEmpty()) {
            mergedUsersMap["USR-OWNER"] = UserEntity(
                "USR-OWNER", "Owner", "owner", "owner123", "Owner", fallbackEmail, "", false
            )
            SupabaseSyncClient.upsertRows(
                url, anonKey, "users",
                usersToJson(listOf(mergedUsersMap.getValue("USR-OWNER"))),
                "id"
            )
        } else {
            if (pendingUsers.isNotEmpty()) {
                SupabaseSyncClient.upsertRows(url, anonKey, "users", usersToJson(pendingUsers), "id")
                syncedChanges += pendingUsers.size
            }
            if (deletedUsers.isNotEmpty()) {
                SupabaseSyncClient.deleteByIds(url, anonKey, "users", "id", deletedUsers)
                sessionPrefs.removePendingDeletedUsers(deletedUsers)
                syncedChanges += deletedUsers.size
            }
        }
        val midSyncDeletedUsers = sessionPrefs.getPendingDeletedUsers() - deletedUsers
        midSyncDeletedUsers.forEach { mergedUsersMap.remove(it) }
        dao.getUsersOnce().filter { it.pendingSync && it.id !in pushedUserIds && it.id !in midSyncDeletedUsers }
            .forEach { mergedUsersMap[it.id] = it }
        dao.replaceAllUsers(mergedUsersMap.values.toList())
        return syncedChanges
    }

    suspend fun syncAllTables(
        dao: KasirDao,
        sessionPrefs: SessionPreferences,
        url: String,
        anonKey: String
    ): SyncBridgeResult {
        var syncedChanges = 0
        val syncStartedAtMs = System.currentTimeMillis()
        val missingOptionalTables = linkedSetOf<String>()

        // 1. Users
        syncedChanges += syncUsersOnly(dao, sessionPrefs, url, anonKey)

        // 2. Customers
        val deletedCustomers = sessionPrefs.getPendingDeletedCustomers()
        val localCustomers = dao.getCustomersOnce()
        val pendingCustomers = localCustomers.filter { it.pendingSync }
        val remoteCustomers = parseCustomers(SupabaseSyncClient.fetchTable(url, anonKey, "customers"))
        val mergedCustomersMap = linkedMapOf<String, CustomerEntity>()
        remoteCustomers.filterNot { it.id in deletedCustomers }.forEach { mergedCustomersMap[it.id] = it }
        val toPushCustomers = mutableListOf<CustomerEntity>()
        pendingCustomers.forEach { local ->
            val remote = mergedCustomersMap[local.id]
            val winner = if (remote != null && remote.updatedAtMs > local.updatedAtMs) {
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
            syncedChanges += toPushCustomers.size
        }
        if (deletedCustomers.isNotEmpty()) {
            SupabaseSyncClient.deleteByIds(url, anonKey, "customers", "id", deletedCustomers)
            sessionPrefs.removePendingDeletedCustomers(deletedCustomers)
            syncedChanges += deletedCustomers.size
        }
        val midSyncDeletedCustomers = sessionPrefs.getPendingDeletedCustomers() - deletedCustomers
        midSyncDeletedCustomers.forEach { mergedCustomersMap.remove(it) }
        dao.getCustomersOnce().filter {
            it.pendingSync && it.id !in midSyncDeletedCustomers &&
                (it.id !in pushedCustomerIds || it.updatedAtMs > syncStartedAtMs)
        }.forEach { mergedCustomersMap[it.id] = it }
        dao.replaceAllCustomers(mergedCustomersMap.values.toList())

        // 3. Products
        val deletedProducts = sessionPrefs.getPendingDeletedProducts()
        val localProducts = dao.getProductsOnce()
        val pendingProducts = localProducts.filter { it.pendingSync }
        val pushedProductIds = pendingProducts.mapTo(HashSet()) { it.id }
        val remoteProducts = parseProducts(SupabaseSyncClient.fetchTable(url, anonKey, "products"))
        val mergedProductsMap = linkedMapOf<String, ProductEntity>()
        remoteProducts.filterNot { it.id in deletedProducts }.forEach { mergedProductsMap[it.id] = it }
        pendingProducts.forEach { mergedProductsMap[it.id] = it.copy(pendingSync = false) }
        if (pendingProducts.isNotEmpty()) {
            SupabaseSyncClient.upsertRows(url, anonKey, "products", productsToJson(pendingProducts), "id")
            syncedChanges += pendingProducts.size
        }
        if (deletedProducts.isNotEmpty()) {
            SupabaseSyncClient.deleteByIds(url, anonKey, "products", "id", deletedProducts)
            sessionPrefs.removePendingDeletedProducts(deletedProducts)
            syncedChanges += deletedProducts.size
        }
        val midSyncDeletedProducts = sessionPrefs.getPendingDeletedProducts() - deletedProducts
        midSyncDeletedProducts.forEach { mergedProductsMap.remove(it) }
        dao.getProductsOnce().filter {
            it.pendingSync && it.id !in midSyncDeletedProducts &&
                (it.id !in pushedProductIds || it.updatedAtMs > syncStartedAtMs)
        }.forEach { mergedProductsMap[it.id] = it }
        dao.replaceAllProducts(mergedProductsMap.values.toList())

        // 4. Offline Reset Saldo
        val pendingReset = sessionPrefs.isPendingResetSaldo()
        if (pendingReset) {
            SupabaseSyncClient.deleteAllRows(url, anonKey, "transactions", "id_transaksi")
            SupabaseSyncClient.deleteAllRows(url, anonKey, "cash_flows", "id_kas")
            sessionPrefs.setPendingResetSaldo(false)
            syncedChanges += 1
        }

        // 5. Transactions
        val deletedTransactions = sessionPrefs.getPendingDeletedTransactions()
        val localTransactions = dao.getTransactionsOnce()
        val pendingTransactions = localTransactions.filter { it.pendingSync }
        val pushedTransactionIds = pendingTransactions.mapTo(HashSet()) { it.idTransaksi }
        val remoteTransactions = if (pendingReset) {
            emptyList()
        } else {
            parseTransactions(SupabaseSyncClient.fetchTable(url, anonKey, "transactions"))
        }
        val mergedTrxMap = linkedMapOf<String, TransactionEntity>()
        remoteTransactions.filterNot { it.idTransaksi in deletedTransactions }.forEach {
            mergedTrxMap[it.idTransaksi] = it
        }
        pendingTransactions.forEach { mergedTrxMap[it.idTransaksi] = it.copy(pendingSync = false) }
        if (pendingTransactions.isNotEmpty()) {
            SupabaseSyncClient.upsertRows(
                url, anonKey, "transactions", transactionsToJson(pendingTransactions), "id_transaksi"
            )
            syncedChanges += pendingTransactions.size
        }
        if (deletedTransactions.isNotEmpty()) {
            SupabaseSyncClient.deleteByIds(url, anonKey, "transactions", "id_transaksi", deletedTransactions)
            sessionPrefs.removePendingDeletedTransactions(deletedTransactions)
            syncedChanges += deletedTransactions.size
        }
        val midSyncDeletedTrx = sessionPrefs.getPendingDeletedTransactions() - deletedTransactions
        midSyncDeletedTrx.forEach { mergedTrxMap.remove(it) }
        dao.getTransactionsOnce().filter {
            it.pendingSync && it.idTransaksi !in midSyncDeletedTrx &&
                (it.idTransaksi !in pushedTransactionIds || it.updatedAtMs > syncStartedAtMs)
        }.forEach { mergedTrxMap[it.idTransaksi] = it }
        val mergedTrxList = mergedTrxMap.values.toList()
        val mergedTrxItems = mergedTrxList.flatMap { entity ->
            entity.toDomain().parseItems().map { item ->
                TransactionItemEntity.fromCartItem(entity.idTransaksi, item)
            }
        }
        dao.replaceAllTransactionsWithItems(mergedTrxList, mergedTrxItems)

        // 6. Cash Flows
        val deletedCashFlows = sessionPrefs.getPendingDeletedCashFlows()
        val localCashFlows = dao.getCashFlowsOnce()
        val pendingCashFlows = localCashFlows.filter { it.pendingSync }
        val pushedCashFlowIds = pendingCashFlows.mapTo(HashSet()) { it.idKas }
        val remoteCashFlows = if (pendingReset) {
            emptyList()
        } else {
            parseCashFlows(SupabaseSyncClient.fetchTable(url, anonKey, "cash_flows"))
        }
        val mergedKasMap = linkedMapOf<String, CashFlowEntity>()
        remoteCashFlows.filterNot { it.idKas in deletedCashFlows }.forEach { mergedKasMap[it.idKas] = it }
        pendingCashFlows.forEach { mergedKasMap[it.idKas] = it.copy(pendingSync = false) }
        if (pendingCashFlows.isNotEmpty()) {
            SupabaseSyncClient.upsertRows(
                url, anonKey, "cash_flows", cashFlowsToJson(pendingCashFlows), "id_kas"
            )
            syncedChanges += pendingCashFlows.size
        }
        if (deletedCashFlows.isNotEmpty()) {
            SupabaseSyncClient.deleteByIds(url, anonKey, "cash_flows", "id_kas", deletedCashFlows)
            sessionPrefs.removePendingDeletedCashFlows(deletedCashFlows)
            syncedChanges += deletedCashFlows.size
        }
        val midSyncDeletedKas = sessionPrefs.getPendingDeletedCashFlows() - deletedCashFlows
        midSyncDeletedKas.forEach { mergedKasMap.remove(it) }
        dao.getCashFlowsOnce().filter {
            it.pendingSync && it.idKas !in pushedCashFlowIds && it.idKas !in midSyncDeletedKas
        }.forEach { mergedKasMap[it.idKas] = it }
        dao.replaceAllCashFlows(mergedKasMap.values.toList())

        // 7. Store Settings
        val localSettings = dao.getStoreSettingsOnce()
        if (localSettings?.pendingSync == true) {
            SupabaseSyncClient.upsertRows(
                url, anonKey, "store_settings", storeSettingsToJson(localSettings), "id"
            )
            dao.markStoreSettingsSynced()
            syncedChanges += 1
        } else {
            parseStoreSettings(SupabaseSyncClient.fetchTable(url, anonKey, "store_settings"))?.let { remoteSettings ->
                val freshSettings = dao.getStoreSettingsOnce()
                if (freshSettings?.pendingSync != true) {
                    dao.upsertStoreSettings(remoteSettings)
                }
            }
        }

        // 8. Suppliers (Gudang - opsional jika tabel belum dibuat di Supabase)
        runCatching {
            val deletedSuppliers = sessionPrefs.getPendingDeletedSuppliers()
            val localSuppliers = dao.getSuppliersOnce()
            val pendingSuppliers = localSuppliers.filter { it.pendingSync }
            val pushedSupplierIds = pendingSuppliers.mapTo(HashSet()) { it.id }
            val remoteSuppliers = parseSuppliers(SupabaseSyncClient.fetchTable(url, anonKey, "suppliers"))
            val mergedSuppliersMap = linkedMapOf<String, SupplierEntity>()
            remoteSuppliers.filterNot { it.id in deletedSuppliers }.forEach { mergedSuppliersMap[it.id] = it }
            pendingSuppliers.forEach { mergedSuppliersMap[it.id] = it.copy(pendingSync = false) }
            if (pendingSuppliers.isNotEmpty()) {
                SupabaseSyncClient.upsertRows(
                    url, anonKey, "suppliers", suppliersToJson(pendingSuppliers), "id"
                )
                syncedChanges += pendingSuppliers.size
            }
            if (deletedSuppliers.isNotEmpty()) {
                SupabaseSyncClient.deleteByIds(url, anonKey, "suppliers", "id", deletedSuppliers)
                sessionPrefs.removePendingDeletedSuppliers(deletedSuppliers)
                syncedChanges += deletedSuppliers.size
            }
            val midSyncDeletedSuppliers = sessionPrefs.getPendingDeletedSuppliers() - deletedSuppliers
            midSyncDeletedSuppliers.forEach { mergedSuppliersMap.remove(it) }
            dao.getSuppliersOnce().filter {
                it.pendingSync && it.id !in midSyncDeletedSuppliers &&
                    (it.id !in pushedSupplierIds || it.updatedAtMs > syncStartedAtMs)
            }.forEach { mergedSuppliersMap[it.id] = it }
            dao.replaceAllSuppliers(mergedSuppliersMap.values.toList())
        }.onFailure { err ->
            if (!SupabaseSyncClient.isMissingTableError(err)) throw err
            missingOptionalTables.add("suppliers")
        }

        // 9. Stock Movements (Kartu Stok Gudang - opsional)
        runCatching {
            val localMovements = dao.getStockMovementsOnce()
            val pendingMovements = localMovements.filter { it.pendingSync }
            val pushedMovementIds = pendingMovements.mapTo(HashSet()) { it.id }
            val remoteMovements = parseStockMovements(SupabaseSyncClient.fetchTable(url, anonKey, "stock_movements"))
            val mergedMovementsMap = linkedMapOf<String, StockMovementEntity>()
            remoteMovements.forEach { mergedMovementsMap[it.id] = it }
            pendingMovements.forEach { mergedMovementsMap[it.id] = it.copy(pendingSync = false) }
            if (pendingMovements.isNotEmpty()) {
                SupabaseSyncClient.upsertRows(
                    url, anonKey, "stock_movements", stockMovementsToJson(pendingMovements), "id"
                )
                syncedChanges += pendingMovements.size
            }
            dao.getStockMovementsOnce().filter {
                it.pendingSync && (it.id !in pushedMovementIds || it.updatedAtMs > syncStartedAtMs)
            }.forEach { mergedMovementsMap[it.id] = it }
            dao.replaceAllStockMovements(mergedMovementsMap.values.toList())
        }.onFailure { err ->
            if (!SupabaseSyncClient.isMissingTableError(err)) throw err
            missingOptionalTables.add("stock_movements")
        }

        // 10. Stock Opname (opsional)
        runCatching {
            val localOpnames = dao.getStockOpnamesOnce()
            val pendingOpnames = localOpnames.filter { it.pendingSync }
            val pushedOpnameIds = pendingOpnames.mapTo(HashSet()) { it.id }
            val remoteOpnames = parseStockOpnames(SupabaseSyncClient.fetchTable(url, anonKey, "stock_opname"))
            val mergedOpnamesMap = linkedMapOf<String, StockOpnameEntity>()
            remoteOpnames.forEach { mergedOpnamesMap[it.id] = it }
            pendingOpnames.forEach { mergedOpnamesMap[it.id] = it.copy(pendingSync = false) }
            if (pendingOpnames.isNotEmpty()) {
                SupabaseSyncClient.upsertRows(
                    url, anonKey, "stock_opname", stockOpnamesToJson(pendingOpnames), "id"
                )
                syncedChanges += pendingOpnames.size
            }
            dao.getStockOpnamesOnce().filter {
                it.pendingSync && it.id !in pushedOpnameIds
            }.forEach { mergedOpnamesMap[it.id] = it }
            dao.replaceAllStockOpnames(mergedOpnamesMap.values.toList())
        }.onFailure { err ->
            if (!SupabaseSyncClient.isMissingTableError(err)) throw err
            missingOptionalTables.add("stock_opname")
        }

        // 11. Product Discounts (opsional)
        runCatching {
            val deletedDiscounts = sessionPrefs.getPendingDeletedDiscounts()
            val localDiscounts = dao.getProductDiscountsOnce()
            val pendingDiscounts = localDiscounts.filter { it.pendingSync }
            val remoteDiscounts = parseProductDiscounts(
                SupabaseSyncClient.fetchTable(url, anonKey, "product_discounts")
            )
            val mergedDiscountsMap = linkedMapOf<String, ProductDiscountEntity>()
            remoteDiscounts.filterNot { it.productId in deletedDiscounts }.forEach {
                mergedDiscountsMap[it.productId] = it
            }
            val toPushDiscounts = mutableListOf<ProductDiscountEntity>()
            pendingDiscounts.forEach { local ->
                val remote = mergedDiscountsMap[local.productId]
                val winner = if (remote != null && remote.updatedAtMs > local.updatedAtMs) {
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
                syncedChanges += toPushDiscounts.size
            }
            if (deletedDiscounts.isNotEmpty()) {
                SupabaseSyncClient.deleteByIds(url, anonKey, "product_discounts", "product_id", deletedDiscounts)
                sessionPrefs.removePendingDeletedDiscounts(deletedDiscounts)
                syncedChanges += deletedDiscounts.size
            }
            val midSyncDeletedDiscounts = sessionPrefs.getPendingDeletedDiscounts() - deletedDiscounts
            midSyncDeletedDiscounts.forEach { mergedDiscountsMap.remove(it) }
            dao.getProductDiscountsOnce().filter {
                it.pendingSync && it.productId !in midSyncDeletedDiscounts &&
                    (it.productId !in pushedDiscountIds || it.updatedAtMs > syncStartedAtMs)
            }.forEach { mergedDiscountsMap[it.productId] = it }
            dao.replaceAllProductDiscounts(mergedDiscountsMap.values.toList())
        }.onFailure { err ->
            if (!SupabaseSyncClient.isMissingTableError(err)) throw err
            missingOptionalTables.add("product_discounts")
        }

        // 12. Employee Activity Logs (opsional)
        runCatching {
            val localLogs = dao.getActivityLogsOnce()
            val pendingLogs = localLogs.filter { it.pendingSync }
            val pushedLogIds = pendingLogs.mapTo(HashSet()) { it.id }
            val remoteLogs = parseActivityLogs(
                SupabaseSyncClient.fetchTable(url, anonKey, "activity_logs")
            )
            val mergedLogsMap = linkedMapOf<String, ActivityLogEntity>()
            remoteLogs.forEach { mergedLogsMap[it.id] = it }
            pendingLogs.forEach { mergedLogsMap[it.id] = it.copy(pendingSync = false) }
            if (pendingLogs.isNotEmpty()) {
                SupabaseSyncClient.upsertRows(
                    url, anonKey, "activity_logs", activityLogsToJson(pendingLogs), "id"
                )
                syncedChanges += pendingLogs.size
            }
            dao.getActivityLogsOnce().filter {
                it.pendingSync && (it.id !in pushedLogIds || it.createdAtMs > syncStartedAtMs)
            }.forEach { mergedLogsMap[it.id] = it }
            dao.replaceAllActivityLogs(mergedLogsMap.values.sortedByDescending { it.createdAtMs }.take(500))
        }.onFailure { err ->
            if (!SupabaseSyncClient.isMissingTableError(err)) throw err
            missingOptionalTables.add("activity_logs")
        }

        return SyncBridgeResult(
            syncedChanges = syncedChanges,
            missingOptionalTables = missingOptionalTables
        )
    }

    private fun parseUsers(arr: JSONArray, fallbackEmail: String): List<UserEntity> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            UserEntity(
                id = id,
                nama = o.optString("nama", "Pengguna"),
                username = o.optString("username", ""),
                password = o.optString("password", ""),
                role = o.optString("role", "Kasir"),
                email = o.optString("email", fallbackEmail).ifBlank { fallbackEmail },
                fotoUrl = o.optString("foto_url", ""),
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
}
