package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.DashboardQuickMenu
import com.example.domain.model.DevCodeConfig
import com.example.domain.model.LoyaltyConfig
import com.example.domain.model.ScannerMode
import com.example.domain.model.ScannerSettings
import com.example.domain.model.SessionState
import com.example.domain.model.SupabaseKeepAliveStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.random.Random

private val Context.kasirDataStore: DataStore<Preferences> by preferencesDataStore(name = "kasir_ku_prefs")

class SessionPreferences(private val context: Context) {

    private object Keys {
        val IS_CONNECTED = booleanPreferencesKey("is_database_connected")
        val CONNECTION_LABEL = stringPreferencesKey("connection_label")
        val ACTIVE_SUPABASE_URL = stringPreferencesKey("active_supabase_url")
        val STORAGE_BUCKET = stringPreferencesKey("storage_bucket")
        val DATABASE_ID = stringPreferencesKey("database_id")
        val LOGGED_IN_USER_ID = stringPreferencesKey("logged_in_user_id")
        val LOGGED_IN_USER_ROLE = stringPreferencesKey("logged_in_user_role")
        val IS_DEMO_MODE = booleanPreferencesKey("is_demo_mode")
        val PRINTER_ADDRESS = stringPreferencesKey("printer_address")
        val PRINTER_NAME = stringPreferencesKey("printer_name")
        val TAMPIL_LOGO = booleanPreferencesKey("tampil_logo")
        val WA_STORE_NUMBER = stringPreferencesKey("wa_store_number")
        val WA_PREFER_BUSINESS = booleanPreferencesKey("wa_prefer_business")
        val PENDING_DELETED_PRODUCTS = stringSetPreferencesKey("pending_deleted_products")
        val PENDING_DELETED_USERS = stringSetPreferencesKey("pending_deleted_users")
        val PENDING_DELETED_TRANSACTIONS = stringSetPreferencesKey("pending_deleted_transactions")
        val PENDING_DELETED_CUSTOMERS = stringSetPreferencesKey("pending_deleted_customers")
        val PENDING_DELETED_CASH_FLOWS = stringSetPreferencesKey("pending_deleted_cash_flows")
        val PENDING_RESET_SALDO = booleanPreferencesKey("pending_reset_saldo")
        val CONSECUTIVE_SYNC_FAILURES = intPreferencesKey("consecutive_sync_failures")
        val LAST_SYNC_WARNING_NOTIFIED_MS = longPreferencesKey("last_sync_warning_notified_ms")
        val SUPABASE_URL = stringPreferencesKey("supabase_url")
        val SUPABASE_ANON_KEY = stringPreferencesKey("supabase_anon_key")
        val PENDING_DELETED_SUPPLIERS = stringSetPreferencesKey("pending_deleted_suppliers")
        val HAS_COMPLETED_ROLE_ONBOARDING = booleanPreferencesKey("has_completed_role_onboarding")
        val ONBOARDED_DEVICE_ROLE = stringPreferencesKey("onboarded_device_role")
        val DEV_SETUP_CODE = stringPreferencesKey("dev_setup_code")
        val DEV_SETUP_CODE_GENERATED_MS = longPreferencesKey("dev_setup_code_generated_ms")
        val DEV_SETUP_CODE_INTERVAL_MINUTES = longPreferencesKey("dev_setup_code_interval_minutes")
        val SETUP_GUIDE_YOUTUBE_URL = stringPreferencesKey("setup_guide_youtube_url")
        val WEB_APP_URL = stringPreferencesKey("web_app_url")
        val PENDING_DELETED_DISCOUNTS = stringSetPreferencesKey("pending_deleted_discounts")
        val QUICK_ACCESS_MENU_IDS = stringPreferencesKey("quick_access_menu_ids")
        val SAVED_OWNER_NAME = stringPreferencesKey("saved_owner_name")
        val SAVED_OWNER_PHOTO = stringPreferencesKey("saved_owner_photo")
        val SAVED_STORE_NAME = stringPreferencesKey("saved_store_name")
        val SAVED_STORE_ADDRESS = stringPreferencesKey("saved_store_address")
        val SAVED_STORE_PHONE = stringPreferencesKey("saved_store_phone")
        val SAVED_STORE_NOTE = stringPreferencesKey("saved_store_note")
        val PROFILE_SETUP_COMPLETED = booleanPreferencesKey("profile_setup_completed")
        val LAST_KEEPALIVE_PING_MS = longPreferencesKey("last_keepalive_ping_ms")
        val LAST_KEEPALIVE_SUCCESS = booleanPreferencesKey("last_keepalive_success")
        val LAST_KEEPALIVE_MESSAGE = stringPreferencesKey("last_keepalive_message")
        val SCANNER_MODE = stringPreferencesKey("scanner_mode")
        val SCANNER_BEEP = booleanPreferencesKey("scanner_beep")
        val SCANNER_VIBRATE = booleanPreferencesKey("scanner_vibrate")
        val SCANNER_CONTINUOUS = booleanPreferencesKey("scanner_continuous")
        val SCANNER_AUTO_HID = booleanPreferencesKey("scanner_auto_hid")
        val PENDING_DELETED_VOUCHERS = stringSetPreferencesKey("pending_deleted_vouchers")
        val PENDING_DELETED_RETURNS = stringSetPreferencesKey("pending_deleted_returns")
        val LOYALTY_ENABLED = booleanPreferencesKey("loyalty_enabled")
        val LOYALTY_EARN_STEP_RP = longPreferencesKey("loyalty_earn_step_rp")
        val LOYALTY_POINTS_PER_STEP = intPreferencesKey("loyalty_points_per_step")
        val LOYALTY_REDEEM_VALUE_RP = longPreferencesKey("loyalty_redeem_value_rp")
        val LOYALTY_SILVER_MIN = longPreferencesKey("loyalty_silver_min")
        val LOYALTY_GOLD_MIN = longPreferencesKey("loyalty_gold_min")
        val LOYALTY_PLATINUM_MIN = longPreferencesKey("loyalty_platinum_min")
        val LOYALTY_SILVER_MULT = doublePreferencesKey("loyalty_silver_mult")
        val LOYALTY_GOLD_MULT = doublePreferencesKey("loyalty_gold_mult")
        val LOYALTY_PLATINUM_MULT = doublePreferencesKey("loyalty_platinum_mult")
        val LOYALTY_SILVER_DISC = intPreferencesKey("loyalty_silver_disc")
        val LOYALTY_GOLD_DISC = intPreferencesKey("loyalty_gold_disc")
        val LOYALTY_PLATINUM_DISC = intPreferencesKey("loyalty_platinum_disc")
    }

    companion object {
        const val DEFAULT_DEV_CODE_INTERVAL_MINUTES = 60L
        const val DEFAULT_WEB_APP_URL = "https://ais-pre-6cq4lv4lfaeyrjoabj3oke-94195315362.asia-northeast1.run.app"
    }

    val sessionFlow: Flow<SessionState> = context.kasirDataStore.data.map { prefs ->
        val rawDbId = prefs[Keys.DATABASE_ID] ?: ""
        val validDb = rawDbId.isNotBlank() && rawDbId != "LOCAL_OFFLINE_DB"
        val isDemo = validDb && ((prefs[Keys.IS_DEMO_MODE] ?: false) || rawDbId == "DEMO_MODE_DB")
        SessionState(
            isDatabaseConnected = (prefs[Keys.IS_CONNECTED] ?: false) && validDb,
            connectionLabel = if (validDb) (prefs[Keys.CONNECTION_LABEL] ?: "") else "",
            supabaseUrl = if (validDb) (prefs[Keys.ACTIVE_SUPABASE_URL] ?: "") else "",
            storageBucket = if (validDb) (prefs[Keys.STORAGE_BUCKET] ?: "") else "",
            databaseId = if (validDb) rawDbId else "",
            loggedInUserId = if (validDb) (prefs[Keys.LOGGED_IN_USER_ID] ?: "") else "",
            loggedInUserRole = if (validDb) (prefs[Keys.LOGGED_IN_USER_ROLE] ?: "") else "",
            isDemoMode = isDemo
        )
    }.distinctUntilChanged()

    val printerConfigFlow: Flow<Triple<String, String, Boolean>> = context.kasirDataStore.data.map { prefs ->
        Triple(
            prefs[Keys.PRINTER_ADDRESS] ?: "",
            prefs[Keys.PRINTER_NAME] ?: "",
            prefs[Keys.TAMPIL_LOGO] ?: true
        )
    }.distinctUntilChanged()

    val waConfigFlow: Flow<Pair<String, Boolean>> = context.kasirDataStore.data.map { prefs ->
        Pair(
            prefs[Keys.WA_STORE_NUMBER] ?: "",
            prefs[Keys.WA_PREFER_BUSINESS] ?: false
        )
    }.distinctUntilChanged()

    val supabaseUrlFlow: Flow<String> = context.kasirDataStore.data.map { prefs ->
        prefs[Keys.SUPABASE_URL] ?: ""
    }.distinctUntilChanged()

    val supabaseAnonKeyFlow: Flow<String> = context.kasirDataStore.data.map { prefs ->
        prefs[Keys.SUPABASE_ANON_KEY] ?: ""
    }.distinctUntilChanged()

    val consecutiveSyncFailuresFlow: Flow<Int> = context.kasirDataStore.data.map { prefs ->
        prefs[Keys.CONSECUTIVE_SYNC_FAILURES] ?: 0
    }.distinctUntilChanged()

    val setupGuideYoutubeUrlFlow: Flow<String> = context.kasirDataStore.data.map { prefs ->
        prefs[Keys.SETUP_GUIDE_YOUTUBE_URL] ?: ""
    }.distinctUntilChanged()

    val webAppUrlFlow: Flow<String> = context.kasirDataStore.data.map { prefs ->
        (prefs[Keys.WEB_APP_URL] ?: "").ifBlank { DEFAULT_WEB_APP_URL }
    }.distinctUntilChanged()

    val quickAccessMenusFlow: Flow<List<String>> = context.kasirDataStore.data.map { prefs ->
        val raw = prefs[Keys.QUICK_ACCESS_MENU_IDS].orEmpty()
        if (raw.isBlank()) {
            DashboardQuickMenu.DEFAULT_IDS
        } else {
            DashboardQuickMenu.normalizeIds(raw.split(","))
        }
    }.distinctUntilChanged()

    val devCodeConfigFlow: Flow<DevCodeConfig> = context.kasirDataStore.data.map { prefs ->
        val intervalMinutes = (prefs[Keys.DEV_SETUP_CODE_INTERVAL_MINUTES] ?: DEFAULT_DEV_CODE_INTERVAL_MINUTES)
            .coerceAtLeast(1L)
        val generatedAt = prefs[Keys.DEV_SETUP_CODE_GENERATED_MS] ?: 0L
        val code = prefs[Keys.DEV_SETUP_CODE].orEmpty()
        val expiresAt = if (generatedAt > 0L) generatedAt + intervalMinutes * 60_000L else 0L
        DevCodeConfig(
            code = code,
            intervalMinutes = intervalMinutes,
            generatedAtMs = generatedAt,
            expiresAtMs = expiresAt,
            setupYoutubeUrl = prefs[Keys.SETUP_GUIDE_YOUTUBE_URL] ?: ""
        )
    }.distinctUntilChanged()

    val profileSetupCompletedFlow: Flow<Boolean> = context.kasirDataStore.data.map { prefs ->
        prefs[Keys.PROFILE_SETUP_COMPLETED] ?: false
    }.distinctUntilChanged()

    val savedOwnerProfileFlow: Flow<Pair<String, String>> = context.kasirDataStore.data.map { prefs ->
        (prefs[Keys.SAVED_OWNER_NAME] ?: "") to (prefs[Keys.SAVED_OWNER_PHOTO] ?: "")
    }.distinctUntilChanged()

    val keepAliveStatusFlow: Flow<SupabaseKeepAliveStatus> = context.kasirDataStore.data.map { prefs ->
        SupabaseKeepAliveStatus(
            lastPingMs = prefs[Keys.LAST_KEEPALIVE_PING_MS] ?: 0L,
            lastSuccess = prefs[Keys.LAST_KEEPALIVE_SUCCESS],
            lastMessage = prefs[Keys.LAST_KEEPALIVE_MESSAGE] ?: ""
        )
    }.distinctUntilChanged()

    val scannerSettingsFlow: Flow<ScannerSettings> = context.kasirDataStore.data.map { prefs ->
        val rawMode = prefs[Keys.SCANNER_MODE].orEmpty()
        val parsedMode = ScannerMode.entries.firstOrNull { it.name == rawMode } ?: ScannerMode.ALL
        ScannerSettings(
            mode = parsedMode,
            beepSound = prefs[Keys.SCANNER_BEEP] ?: true,
            vibrateFeedback = prefs[Keys.SCANNER_VIBRATE] ?: true,
            continuousScan = prefs[Keys.SCANNER_CONTINUOUS] ?: false,
            autoSubmitHid = prefs[Keys.SCANNER_AUTO_HID] ?: true
        )
    }.distinctUntilChanged()

    val loyaltyConfigFlow: Flow<LoyaltyConfig> = context.kasirDataStore.data.map { prefs ->
        LoyaltyConfig(
            enabled = prefs[Keys.LOYALTY_ENABLED] ?: true,
            earnStepRp = (prefs[Keys.LOYALTY_EARN_STEP_RP] ?: 10_000L).coerceAtLeast(100L),
            pointsPerStep = (prefs[Keys.LOYALTY_POINTS_PER_STEP] ?: 1).coerceAtLeast(1),
            redeemValuePerPointRp = (prefs[Keys.LOYALTY_REDEEM_VALUE_RP] ?: 100L).coerceAtLeast(1L),
            silverMinSpendRp = (prefs[Keys.LOYALTY_SILVER_MIN] ?: 500_000L).coerceAtLeast(1L),
            goldMinSpendRp = (prefs[Keys.LOYALTY_GOLD_MIN] ?: 2_000_000L).coerceAtLeast(1L),
            platinumMinSpendRp = (prefs[Keys.LOYALTY_PLATINUM_MIN] ?: 5_000_000L).coerceAtLeast(1L),
            silverMultiplier = (prefs[Keys.LOYALTY_SILVER_MULT] ?: 1.25).coerceAtLeast(1.0),
            goldMultiplier = (prefs[Keys.LOYALTY_GOLD_MULT] ?: 1.5).coerceAtLeast(1.0),
            platinumMultiplier = (prefs[Keys.LOYALTY_PLATINUM_MULT] ?: 2.0).coerceAtLeast(1.0),
            silverDiscountPercent = (prefs[Keys.LOYALTY_SILVER_DISC] ?: 2).coerceIn(0, 50),
            goldDiscountPercent = (prefs[Keys.LOYALTY_GOLD_DISC] ?: 5).coerceIn(0, 50),
            platinumDiscountPercent = (prefs[Keys.LOYALTY_PLATINUM_DISC] ?: 10).coerceIn(0, 50)
        )
    }.distinctUntilChanged()

    suspend fun saveDatabaseConnection(
        connectionLabel: String,
        supabaseUrl: String,
        storageBucket: String,
        databaseId: String,
        isDemoMode: Boolean = false
    ) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.IS_CONNECTED] = databaseId.isNotBlank()
            prefs[Keys.CONNECTION_LABEL] = connectionLabel
            prefs[Keys.ACTIVE_SUPABASE_URL] = supabaseUrl
            prefs[Keys.STORAGE_BUCKET] = storageBucket
            prefs[Keys.DATABASE_ID] = databaseId
            prefs[Keys.IS_DEMO_MODE] = isDemoMode
        }
    }

    suspend fun setLoggedInUserId(userId: String, userRole: String = "") {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.LOGGED_IN_USER_ID] = userId
            prefs[Keys.LOGGED_IN_USER_ROLE] = userRole
        }
    }

    suspend fun clearUserSession() {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.LOGGED_IN_USER_ID] = ""
            prefs[Keys.LOGGED_IN_USER_ROLE] = ""
        }
    }

    suspend fun disconnectDatabase() {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.IS_CONNECTED] = false
            prefs[Keys.CONNECTION_LABEL] = ""
            prefs[Keys.ACTIVE_SUPABASE_URL] = ""
            prefs[Keys.STORAGE_BUCKET] = ""
            prefs[Keys.DATABASE_ID] = ""
            prefs[Keys.LOGGED_IN_USER_ID] = ""
            prefs[Keys.LOGGED_IN_USER_ROLE] = ""
            prefs[Keys.IS_DEMO_MODE] = false
            prefs.remove(Keys.PENDING_DELETED_PRODUCTS)
            prefs.remove(Keys.PENDING_DELETED_USERS)
            prefs.remove(Keys.PENDING_DELETED_TRANSACTIONS)
            prefs.remove(Keys.PENDING_DELETED_CUSTOMERS)
            prefs.remove(Keys.PENDING_DELETED_CASH_FLOWS)
            prefs.remove(Keys.PENDING_DELETED_SUPPLIERS)
            prefs.remove(Keys.PENDING_DELETED_DISCOUNTS)
            prefs.remove(Keys.PENDING_RESET_SALDO)
            prefs.remove(Keys.CONSECUTIVE_SYNC_FAILURES)
            prefs.remove(Keys.LAST_SYNC_WARNING_NOTIFIED_MS)
        }
    }

    suspend fun savePrinterDevice(address: String, name: String) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.PRINTER_ADDRESS] = address
            prefs[Keys.PRINTER_NAME] = name
        }
    }

    suspend fun saveShowLogo(showLogo: Boolean) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.TAMPIL_LOGO] = showLogo
        }
    }

    suspend fun saveWhatsAppConfig(storeNumber: String, preferBusiness: Boolean) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.WA_STORE_NUMBER] = storeNumber.trim()
            prefs[Keys.WA_PREFER_BUSINESS] = preferBusiness
        }
    }

    suspend fun addPendingDeletedProduct(productId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_PRODUCTS].orEmpty().toMutableSet()
            current.add(productId)
            prefs[Keys.PENDING_DELETED_PRODUCTS] = current
        }
    }

    suspend fun addPendingDeletedProducts(productIds: Collection<String>) {
        if (productIds.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_PRODUCTS].orEmpty().toMutableSet()
            current.addAll(productIds)
            prefs[Keys.PENDING_DELETED_PRODUCTS] = current
        }
    }

    suspend fun getPendingDeletedProducts(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_PRODUCTS].orEmpty()

    suspend fun clearPendingDeletedProducts() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_PRODUCTS) }
    }

    suspend fun removePendingDeletedProducts(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_PRODUCTS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_PRODUCTS)
            else prefs[Keys.PENDING_DELETED_PRODUCTS] = remaining
        }
    }

    suspend fun addPendingDeletedUser(userId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_USERS].orEmpty().toMutableSet()
            current.add(userId)
            prefs[Keys.PENDING_DELETED_USERS] = current
        }
    }

    suspend fun getPendingDeletedUsers(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_USERS].orEmpty()

    suspend fun clearPendingDeletedUsers() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_USERS) }
    }

    suspend fun removePendingDeletedUsers(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_USERS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_USERS)
            else prefs[Keys.PENDING_DELETED_USERS] = remaining
        }
    }

    suspend fun setPendingResetSaldo(pending: Boolean) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.PENDING_RESET_SALDO] = pending
        }
    }

    suspend fun isPendingResetSaldo(): Boolean =
        context.kasirDataStore.data.first()[Keys.PENDING_RESET_SALDO] ?: false

    suspend fun addPendingDeletedTransaction(transactionId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_TRANSACTIONS].orEmpty().toMutableSet()
            current.add(transactionId)
            prefs[Keys.PENDING_DELETED_TRANSACTIONS] = current
        }
    }

    suspend fun addPendingDeletedTransactions(transactionIds: Collection<String>) {
        if (transactionIds.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_TRANSACTIONS].orEmpty().toMutableSet()
            current.addAll(transactionIds)
            prefs[Keys.PENDING_DELETED_TRANSACTIONS] = current
        }
    }

    suspend fun getPendingDeletedTransactions(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_TRANSACTIONS].orEmpty()

    suspend fun clearPendingDeletedTransactions() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_TRANSACTIONS) }
    }

    suspend fun removePendingDeletedTransactions(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_TRANSACTIONS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_TRANSACTIONS)
            else prefs[Keys.PENDING_DELETED_TRANSACTIONS] = remaining
        }
    }

    suspend fun addPendingDeletedCustomer(customerId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_CUSTOMERS].orEmpty().toMutableSet()
            current.add(customerId)
            prefs[Keys.PENDING_DELETED_CUSTOMERS] = current
        }
    }

    suspend fun addPendingDeletedCustomers(customerIds: Collection<String>) {
        if (customerIds.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_CUSTOMERS].orEmpty().toMutableSet()
            current.addAll(customerIds)
            prefs[Keys.PENDING_DELETED_CUSTOMERS] = current
        }
    }

    suspend fun getPendingDeletedCustomers(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_CUSTOMERS].orEmpty()

    suspend fun clearPendingDeletedCustomers() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_CUSTOMERS) }
    }

    suspend fun removePendingDeletedCustomers(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_CUSTOMERS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_CUSTOMERS)
            else prefs[Keys.PENDING_DELETED_CUSTOMERS] = remaining
        }
    }

    suspend fun addPendingDeletedCashFlow(cashFlowId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_CASH_FLOWS].orEmpty().toMutableSet()
            current.add(cashFlowId)
            prefs[Keys.PENDING_DELETED_CASH_FLOWS] = current
        }
    }

    suspend fun addPendingDeletedCashFlows(cashFlowIds: Collection<String>) {
        if (cashFlowIds.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_CASH_FLOWS].orEmpty().toMutableSet()
            current.addAll(cashFlowIds)
            prefs[Keys.PENDING_DELETED_CASH_FLOWS] = current
        }
    }

    suspend fun getPendingDeletedCashFlows(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_CASH_FLOWS].orEmpty()

    suspend fun clearPendingDeletedCashFlows() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_CASH_FLOWS) }
    }

    suspend fun removePendingDeletedCashFlows(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_CASH_FLOWS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_CASH_FLOWS)
            else prefs[Keys.PENDING_DELETED_CASH_FLOWS] = remaining
        }
    }


    suspend fun getConsecutiveSyncFailures(): Int =
        context.kasirDataStore.data.first()[Keys.CONSECUTIVE_SYNC_FAILURES] ?: 0

    suspend fun incrementConsecutiveSyncFailures(): Int {
        var newValue = 0
        context.kasirDataStore.edit { prefs ->
            newValue = (prefs[Keys.CONSECUTIVE_SYNC_FAILURES] ?: 0) + 1
            prefs[Keys.CONSECUTIVE_SYNC_FAILURES] = newValue
        }
        return newValue
    }

    suspend fun resetConsecutiveSyncFailures() {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.CONSECUTIVE_SYNC_FAILURES] = 0
            prefs[Keys.LAST_SYNC_WARNING_NOTIFIED_MS] = 0L
        }
    }

    suspend fun getLastSyncWarningNotifiedMs(): Long =
        context.kasirDataStore.data.first()[Keys.LAST_SYNC_WARNING_NOTIFIED_MS] ?: 0L

    suspend fun setLastSyncWarningNotifiedMs(timestampMs: Long) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_WARNING_NOTIFIED_MS] = timestampMs
        }
    }

    suspend fun saveSupabaseConfig(url: String, anonKey: String) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.SUPABASE_URL] = url.trim().trimEnd('/')
            prefs[Keys.SUPABASE_ANON_KEY] = anonKey.trim()
        }
    }

    suspend fun getSupabaseUrl(): String =
        context.kasirDataStore.data.first()[Keys.SUPABASE_URL] ?: ""

    suspend fun getSupabaseAnonKey(): String =
        context.kasirDataStore.data.first()[Keys.SUPABASE_ANON_KEY] ?: ""

    suspend fun addPendingDeletedSupplier(supplierId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_SUPPLIERS].orEmpty().toMutableSet()
            current.add(supplierId)
            prefs[Keys.PENDING_DELETED_SUPPLIERS] = current
        }
    }

    suspend fun getPendingDeletedSuppliers(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_SUPPLIERS].orEmpty()

    suspend fun clearPendingDeletedSuppliers() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_SUPPLIERS) }
    }

    suspend fun removePendingDeletedSuppliers(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_SUPPLIERS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_SUPPLIERS)
            else prefs[Keys.PENDING_DELETED_SUPPLIERS] = remaining
        }
    }

    suspend fun isRoleOnboardingCompleted(): Boolean =
        context.kasirDataStore.data.first()[Keys.HAS_COMPLETED_ROLE_ONBOARDING] ?: false

    suspend fun getOnboardedDeviceRole(): String =
        context.kasirDataStore.data.first()[Keys.ONBOARDED_DEVICE_ROLE] ?: ""

    suspend fun completeRoleOnboarding(role: String) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_ROLE_ONBOARDING] = true
            prefs[Keys.ONBOARDED_DEVICE_ROLE] = role.trim().uppercase()
        }
    }

    @androidx.annotation.VisibleForTesting
    internal suspend fun resetOnboardingForTest() {
        context.kasirDataStore.edit { prefs ->
            prefs.remove(Keys.HAS_COMPLETED_ROLE_ONBOARDING)
            prefs.remove(Keys.ONBOARDED_DEVICE_ROLE)
        }
    }

    suspend fun getOrRotateSetupActivationCode(nowMs: Long = System.currentTimeMillis()): DevCodeConfig {
        var result = DevCodeConfig()
        context.kasirDataStore.edit { prefs ->
            val intervalMinutes = (prefs[Keys.DEV_SETUP_CODE_INTERVAL_MINUTES] ?: DEFAULT_DEV_CODE_INTERVAL_MINUTES)
                .coerceAtLeast(1L)
            val intervalMs = intervalMinutes * 60_000L
            val currentCode = prefs[Keys.DEV_SETUP_CODE].orEmpty()
            val generatedAt = prefs[Keys.DEV_SETUP_CODE_GENERATED_MS] ?: 0L
            val isExpired = currentCode.length != 6 ||
                generatedAt <= 0L ||
                (nowMs - generatedAt) >= intervalMs

            val activeCode: String
            val activeGeneratedAt: Long
            if (isExpired) {
                activeCode = Random.nextInt(100_000, 1_000_000).toString()
                activeGeneratedAt = nowMs
                prefs[Keys.DEV_SETUP_CODE] = activeCode
                prefs[Keys.DEV_SETUP_CODE_GENERATED_MS] = activeGeneratedAt
            } else {
                activeCode = currentCode
                activeGeneratedAt = generatedAt
            }
            result = DevCodeConfig(
                code = activeCode,
                intervalMinutes = intervalMinutes,
                generatedAtMs = activeGeneratedAt,
                expiresAtMs = activeGeneratedAt + intervalMs,
                setupYoutubeUrl = prefs[Keys.SETUP_GUIDE_YOUTUBE_URL] ?: ""
            )
        }
        return result
    }

    suspend fun regenerateSetupActivationCode(nowMs: Long = System.currentTimeMillis()): DevCodeConfig {
        var result = DevCodeConfig()
        context.kasirDataStore.edit { prefs ->
            val intervalMinutes = (prefs[Keys.DEV_SETUP_CODE_INTERVAL_MINUTES] ?: DEFAULT_DEV_CODE_INTERVAL_MINUTES)
                .coerceAtLeast(1L)
            val intervalMs = intervalMinutes * 60_000L
            val newCode = Random.nextInt(100_000, 1_000_000).toString()
            prefs[Keys.DEV_SETUP_CODE] = newCode
            prefs[Keys.DEV_SETUP_CODE_GENERATED_MS] = nowMs
            result = DevCodeConfig(
                code = newCode,
                intervalMinutes = intervalMinutes,
                generatedAtMs = nowMs,
                expiresAtMs = nowMs + intervalMs,
                setupYoutubeUrl = prefs[Keys.SETUP_GUIDE_YOUTUBE_URL] ?: ""
            )
        }
        return result
    }

    suspend fun setDevCodeIntervalMinutes(
        minutes: Long,
        nowMs: Long = System.currentTimeMillis()
    ): DevCodeConfig {
        val safeMinutes = minutes.coerceAtLeast(1L)
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.DEV_SETUP_CODE_INTERVAL_MINUTES] = safeMinutes
        }
        return getOrRotateSetupActivationCode(nowMs)
    }

    suspend fun saveSetupGuideYoutubeUrl(url: String) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.SETUP_GUIDE_YOUTUBE_URL] = url.trim()
        }
    }

    suspend fun getSetupGuideYoutubeUrl(): String =
        context.kasirDataStore.data.first()[Keys.SETUP_GUIDE_YOUTUBE_URL] ?: ""

    suspend fun saveWebAppUrl(url: String) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.WEB_APP_URL] = url.trim().ifBlank { DEFAULT_WEB_APP_URL }
        }
    }

    suspend fun getWebAppUrl(): String =
        (context.kasirDataStore.data.first()[Keys.WEB_APP_URL] ?: "").ifBlank { DEFAULT_WEB_APP_URL }

    suspend fun addPendingDeletedDiscount(productId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_DISCOUNTS].orEmpty().toMutableSet()
            current.add(productId)
            prefs[Keys.PENDING_DELETED_DISCOUNTS] = current
        }
    }

    suspend fun getPendingDeletedDiscounts(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_DISCOUNTS].orEmpty()

    suspend fun clearPendingDeletedDiscounts() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_DISCOUNTS) }
    }

    suspend fun removePendingDeletedDiscounts(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_DISCOUNTS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_DISCOUNTS)
            else prefs[Keys.PENDING_DELETED_DISCOUNTS] = remaining
        }
    }

    suspend fun saveQuickAccessMenus(menuIds: List<String>) {
        val normalized = DashboardQuickMenu.normalizeIds(menuIds)
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.QUICK_ACCESS_MENU_IDS] = normalized.joinToString(",")
        }
    }

    suspend fun getTotalPendingDeletesCount(): Int {
        val prefs = context.kasirDataStore.data.first()
        return prefs[Keys.PENDING_DELETED_PRODUCTS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_USERS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_TRANSACTIONS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_CUSTOMERS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_CASH_FLOWS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_SUPPLIERS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_DISCOUNTS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_VOUCHERS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_RETURNS].orEmpty().size +
            (if (prefs[Keys.PENDING_RESET_SALDO] == true) 1 else 0)
    }

    suspend fun saveOwnerProfileBackup(name: String, photoUrl: String = "") {
        val cleanName = name.trim()
        context.kasirDataStore.edit { prefs ->
            if (cleanName.isNotBlank() && !cleanName.equals("Owner", ignoreCase = true) && !cleanName.equals("Owner Demo", ignoreCase = true)) {
                prefs[Keys.SAVED_OWNER_NAME] = cleanName
            }
            if (photoUrl.isNotBlank()) {
                prefs[Keys.SAVED_OWNER_PHOTO] = photoUrl.trim()
            }
        }
    }

    suspend fun getSavedOwnerProfileBackup(): Pair<String, String> {
        val prefs = context.kasirDataStore.data.first()
        return (prefs[Keys.SAVED_OWNER_NAME] ?: "") to (prefs[Keys.SAVED_OWNER_PHOTO] ?: "")
    }

    suspend fun saveStoreProfileBackup(namaWarung: String, alamat: String, noTelepon: String, catatanStruk: String) {
        context.kasirDataStore.edit { prefs ->
            if (namaWarung.isNotBlank()) prefs[Keys.SAVED_STORE_NAME] = namaWarung.trim()
            prefs[Keys.SAVED_STORE_ADDRESS] = alamat.trim()
            prefs[Keys.SAVED_STORE_PHONE] = noTelepon.trim()
            if (catatanStruk.isNotBlank()) prefs[Keys.SAVED_STORE_NOTE] = catatanStruk.trim()
        }
    }

    suspend fun getSavedStoreProfileBackup(): StoreProfileBackup {
        val prefs = context.kasirDataStore.data.first()
        return StoreProfileBackup(
            namaWarung = prefs[Keys.SAVED_STORE_NAME] ?: "",
            alamat = prefs[Keys.SAVED_STORE_ADDRESS] ?: "",
            noTelepon = prefs[Keys.SAVED_STORE_PHONE] ?: "",
            catatanStruk = prefs[Keys.SAVED_STORE_NOTE] ?: ""
        )
    }

    suspend fun setProfileSetupCompleted(completed: Boolean) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.PROFILE_SETUP_COMPLETED] = completed
        }
    }

    suspend fun isProfileSetupCompleted(): Boolean =
        context.kasirDataStore.data.first()[Keys.PROFILE_SETUP_COMPLETED] ?: false

    suspend fun recordKeepAlivePing(timestampMs: Long, success: Boolean, message: String) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.LAST_KEEPALIVE_PING_MS] = timestampMs
            prefs[Keys.LAST_KEEPALIVE_SUCCESS] = success
            prefs[Keys.LAST_KEEPALIVE_MESSAGE] = message
        }
    }

    suspend fun saveScannerSettings(settings: ScannerSettings) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.SCANNER_MODE] = settings.mode.name
            prefs[Keys.SCANNER_BEEP] = settings.beepSound
            prefs[Keys.SCANNER_VIBRATE] = settings.vibrateFeedback
            prefs[Keys.SCANNER_CONTINUOUS] = settings.continuousScan
            prefs[Keys.SCANNER_AUTO_HID] = settings.autoSubmitHid
        }
    }

    suspend fun saveLoyaltyConfig(config: LoyaltyConfig) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.LOYALTY_ENABLED] = config.enabled
            prefs[Keys.LOYALTY_EARN_STEP_RP] = config.earnStepRp.coerceAtLeast(100L)
            prefs[Keys.LOYALTY_POINTS_PER_STEP] = config.pointsPerStep.coerceAtLeast(1)
            prefs[Keys.LOYALTY_REDEEM_VALUE_RP] = config.redeemValuePerPointRp.coerceAtLeast(1L)
            prefs[Keys.LOYALTY_SILVER_MIN] = config.silverMinSpendRp.coerceAtLeast(1L)
            prefs[Keys.LOYALTY_GOLD_MIN] = config.goldMinSpendRp.coerceAtLeast(config.silverMinSpendRp + 1L)
            prefs[Keys.LOYALTY_PLATINUM_MIN] = config.platinumMinSpendRp.coerceAtLeast(config.goldMinSpendRp + 1L)
            prefs[Keys.LOYALTY_SILVER_MULT] = config.silverMultiplier.coerceAtLeast(1.0)
            prefs[Keys.LOYALTY_GOLD_MULT] = config.goldMultiplier.coerceAtLeast(1.0)
            prefs[Keys.LOYALTY_PLATINUM_MULT] = config.platinumMultiplier.coerceAtLeast(1.0)
            prefs[Keys.LOYALTY_SILVER_DISC] = config.silverDiscountPercent.coerceIn(0, 50)
            prefs[Keys.LOYALTY_GOLD_DISC] = config.goldDiscountPercent.coerceIn(0, 50)
            prefs[Keys.LOYALTY_PLATINUM_DISC] = config.platinumDiscountPercent.coerceIn(0, 50)
        }
    }

    suspend fun addPendingDeletedVoucher(id: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_VOUCHERS].orEmpty().toMutableSet()
            current.add(id)
            prefs[Keys.PENDING_DELETED_VOUCHERS] = current
        }
    }

    suspend fun getPendingDeletedVouchers(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_VOUCHERS].orEmpty()

    suspend fun clearPendingDeletedVouchers() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_VOUCHERS) }
    }

    suspend fun removePendingDeletedVouchers(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_VOUCHERS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_VOUCHERS)
            else prefs[Keys.PENDING_DELETED_VOUCHERS] = remaining
        }
    }

    suspend fun addPendingDeletedReturn(id: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_RETURNS].orEmpty().toMutableSet()
            current.add(id)
            prefs[Keys.PENDING_DELETED_RETURNS] = current
        }
    }

    suspend fun getPendingDeletedReturns(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_RETURNS].orEmpty()

    suspend fun clearPendingDeletedReturns() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_RETURNS) }
    }

    suspend fun removePendingDeletedReturns(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_RETURNS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_RETURNS)
            else prefs[Keys.PENDING_DELETED_RETURNS] = remaining
        }
    }
}

data class StoreProfileBackup(
    val namaWarung: String = "",
    val alamat: String = "",
    val noTelepon: String = "",
    val catatanStruk: String = ""
)
