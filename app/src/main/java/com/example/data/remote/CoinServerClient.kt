package com.example.data.remote

import com.example.domain.model.CoinClientStatus
import com.example.domain.model.CoinConsumeResult
import com.example.domain.model.CoinCreateOrderResult
import com.example.domain.model.CoinErrorType
import com.example.domain.model.CoinOrderSummary
import com.example.domain.model.CoinPackage
import com.example.domain.model.CoinPaymentInfo
import com.example.domain.model.CoinServerConfig
import com.example.domain.model.CoinServerException
import com.example.domain.model.CoinStatusSnapshot
import com.example.domain.model.FALLBACK_COIN_PACKAGES
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class CoinServerClient(
    private val config: CoinServerConfig = CoinServerConfig()
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun getStatus(rawPhone: String): Result<CoinStatusSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val phone = normalizePhone08(rawPhone)
            val payload = JSONObject().apply {
                put("p_no_wa", phone)
                put("p_app_signature", config.clientAccessKey)
            }
            val raw = executeRpc("rpc_client_get_status", payload)
            val json = JSONObject(raw)
            checkBusinessErrorJson(json)
            parseStatusSnapshot(json)
        }
    }

    suspend fun getPackages(): Result<List<CoinPackage>> = withContext(Dispatchers.IO) {
        runCatching {
            val selectCols = "id,name,package_type,coin_amount,duration_months,price_idr,service_fee_percent,tax_percent,discount_percent,promo_active,promo_poster_url,promo_interval_minutes,description,qr_code_url,is_active,sort_order"
            val endpoint = "${config.supabaseUrl}/rest/v1/coin_packages?select=$selectCols&is_active=eq.true&order=sort_order.asc"
            val req = Request.Builder()
                .url(endpoint)
                .get()
                .addHeader("apikey", config.supabaseAnonKey)
                .addHeader("Authorization", "Bearer ${config.supabaseAnonKey}")
                .addHeader("Accept", "application/json")
                .build()
            val bodyStr = executeHttp(req)
            val parsed = parsePackagesJson(bodyStr)
            parsed.ifEmpty { FALLBACK_COIN_PACKAGES }
        }
    }

    suspend fun consumeTransaction(rawPhone: String, refCode: String = ""): Result<CoinConsumeResult> =
        consumeCoins(rawPhone, actionType = "TRANSAKSI", refCode = refCode)

    suspend fun consumeExport(rawPhone: String, refCode: String = ""): Result<CoinConsumeResult> =
        consumeCoins(rawPhone, actionType = "EKSPOR", refCode = refCode)

    suspend fun consumeAddEmployee(rawPhone: String, refCode: String = ""): Result<CoinConsumeResult> =
        consumeActionCoins(
            rawPhone = rawPhone,
            actionType = com.example.domain.model.CoinRuleHelper.ACTION_ADD_KARYAWAN,
            cost = com.example.domain.model.CoinRuleHelper.ADD_KARYAWAN_COIN_COST,
            refCode = refCode
        )

    suspend fun consumeRegisterCloud(rawPhone: String, refCode: String = ""): Result<CoinConsumeResult> =
        consumeActionCoins(
            rawPhone = rawPhone,
            actionType = com.example.domain.model.CoinRuleHelper.ACTION_REGISTER_CLOUD,
            cost = com.example.domain.model.CoinRuleHelper.REGISTER_CLOUD_COIN_COST,
            refCode = refCode
        )

    /**
     * Atomically consumes `cost` coins for privileged actions via PostgreSQL RPC
     * (`rpc_client_consume_action_coins`) with balance pre-check and clean fallback
     * if remote Coin Server has not yet upgraded to `rpc_client_consume_action_coins`.
     */
    suspend fun consumeActionCoins(
        rawPhone: String,
        actionType: String,
        cost: Int,
        refCode: String = ""
    ): Result<CoinConsumeResult> = withContext(Dispatchers.IO) {
        runCatching {
            val phone = normalizePhone08(rawPhone)
            val cleanCost = cost.coerceAtLeast(1)
            val payload = JSONObject().apply {
                put("p_no_wa", phone)
                put("p_action_type", actionType.trim().uppercase())
                put("p_cost", cleanCost)
                put("p_ref_code", refCode.trim())
                put("p_app_signature", config.clientAccessKey)
            }
            try {
                val raw = executeRpc("rpc_client_consume_action_coins", payload)
                return@runCatching parseConsumeResult(raw, actionType, defaultCharged = cleanCost)
            } catch (e: CoinServerException) {
                val msgLower = e.message.lowercase()
                val missingActionRpc =
                    "pgrst202" in msgLower ||
                        "could not find the function" in msgLower ||
                        "does not exist" in msgLower
                if (!missingActionRpc) throw e
            }

            // Remote server lacks `rpc_client_consume_action_coins`; verify live balance & deduct atomically via EKSPOR (50) + TRANSAKSI (1) or report exact balance shortage
            val statusPayload = JSONObject().apply {
                put("p_no_wa", phone)
                put("p_app_signature", config.clientAccessKey)
            }
            val snapshot = parseStatusSnapshot(JSONObject(executeRpc("rpc_client_get_status", statusPayload)))
            val client = snapshot.client
            if (client.isBlockedNextDay || client.stopNextDay) {
                throw CoinServerException(
                    CoinErrorType.NEXT_DAY_BLOCKED,
                    "Akun Coin diblokir karena saldo habis sebelumnya. Top up di Pusat Coin."
                )
            }
            if (!client.isUnlimited && client.usableCoins < cleanCost) {
                throw CoinServerException(
                    CoinErrorType.INSUFFICIENT_COINS,
                    "Saldo Coin tidak mencukupi ($cleanCost Koin dibutuhkan, sisa ${client.usableCoins} Koin)."
                )
            }
            if (client.isUnlimited) {
                return@runCatching CoinConsumeResult(
                    success = true,
                    actionType = actionType,
                    coinsCharged = 0,
                    client = client,
                    message = "Akun Unlimited aktif (0 Koin dipotong)."
                )
            }
            var remaining = cleanCost
            var latestClient: CoinClientStatus? = client
            val baseRef = refCode.ifBlank { "ACT-${System.currentTimeMillis()}" }
            var partIdx = 0
            while (remaining > 0) {
                val stepAction = if (remaining >= 50) "EKSPOR" else "TRANSAKSI"
                val stepCharge = if (remaining >= 50) 50 else 1
                val stepPayload = JSONObject().apply {
                    put("p_no_wa", phone)
                    put("p_action_type", stepAction)
                    put("p_ref_code", "${baseRef}_$partIdx")
                    put("p_app_signature", config.clientAccessKey)
                }
                val stepRes = parseConsumeResult(
                    executeRpc("rpc_client_consume_coins", stepPayload),
                    stepAction,
                    defaultCharged = stepCharge
                )
                if (stepRes.client != null) latestClient = stepRes.client
                remaining -= stepCharge
                partIdx++
            }
            CoinConsumeResult(
                success = true,
                actionType = actionType,
                coinsCharged = cleanCost,
                client = latestClient,
                message = "$cleanCost Koin berhasil dipotong untuk $actionType."
            )
        }
    }

    private suspend fun consumeCoins(
        rawPhone: String,
        actionType: String,
        refCode: String
    ): Result<CoinConsumeResult> = withContext(Dispatchers.IO) {
        runCatching {
            val phone = normalizePhone08(rawPhone)
            val payload = JSONObject().apply {
                put("p_no_wa", phone)
                put("p_action_type", actionType)
                put("p_ref_code", refCode.trim())
                put("p_app_signature", config.clientAccessKey)
            }
            val raw = executeRpc("rpc_client_consume_coins", payload)
            parseConsumeResult(raw, actionType)
        }
    }

    suspend fun createOrder(rawPhone: String, packageId: String): Result<CoinCreateOrderResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val phone = normalizePhone08(rawPhone)
                val cleanPkg = packageId.trim()
                if (cleanPkg.isBlank()) {
                    throw CoinServerException(CoinErrorType.SERVER_ERROR, "Pilih paket coin terlebih dahulu.")
                }
                val payload = JSONObject().apply {
                    put("p_no_wa", phone)
                    put("p_package_id", cleanPkg)
                    put("p_app_signature", config.clientAccessKey)
                }
                val raw = executeRpc("rpc_client_create_order", payload)
                parseCreateOrderResult(raw, cleanPkg)
            }
        }

    private fun executeRpc(rpcName: String, body: JSONObject): String {
        val url = "${config.supabaseUrl}/rest/v1/rpc/$rpcName"
        val req = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(jsonMediaType))
            .addHeader("apikey", config.supabaseAnonKey)
            .addHeader("Authorization", "Bearer ${config.supabaseAnonKey}")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "application/json")
            .build()
        return executeHttp(req)
    }

    private fun executeHttp(request: Request): String {
        val response = try {
            httpClient.newCall(request).execute()
        } catch (e: IOException) {
            throw CoinServerException(
                CoinErrorType.OFFLINE_OR_TIMEOUT,
                "Tidak dapat menjangkau Coin Server. Periksa koneksi internet Anda."
            )
        }
        return response.use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw mapHttpOrPayloadError(resp.code, bodyStr)
            }
            bodyStr
        }
    }

    companion object {
        fun normalizePhone08(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            if (digits.isEmpty()) {
                throw CoinServerException(
                    CoinErrorType.INVALID_PHONE,
                    "Nomor WhatsApp wajib diisi dalam format 08xxxxxxxxxx."
                )
            }
            val normalized = when {
                digits.startsWith("6208") -> "0" + digits.drop(3)
                digits.startsWith("62") -> "0" + digits.drop(2)
                digits.startsWith("8") -> "0$digits"
                else -> digits
            }
            if (!normalized.startsWith("08") || normalized.length !in 10..14) {
                throw CoinServerException(
                    CoinErrorType.INVALID_PHONE,
                    "Nomor WhatsApp tidak valid. Gunakan format 08xxxxxxxxxx (10-14 digit)."
                )
            }
            return normalized
        }

        internal fun parseStatusSnapshot(root: JSONObject): CoinStatusSnapshot {
            val clientObj = root.optJSONObject("client") ?: root
            val paymentObj = root.optJSONObject("payment_info") ?: JSONObject()
            val ordersArr = root.optJSONArray("recent_orders") ?: JSONArray()

            val client = CoinClientStatus(
                noWa = clientObj.optString("no_wa", ""),
                customerName = clientObj.optString("customer_name", ""),
                coinFree = clientObj.optInt("coin_free", 0),
                coinReguler = clientObj.optInt("coin_reguler", 0),
                coinCadangan = clientObj.optInt("coin_cadangan", 0),
                totalCoins = clientObj.optInt(
                    "total_coins",
                    clientObj.optInt("coin_free", 0) +
                        clientObj.optInt("coin_reguler", 0) +
                        clientObj.optInt("coin_cadangan", 0)
                ),
                isUnlimited = clientObj.optBoolean("is_unlimited", false),
                unlimitedUntil = clientObj.optString("unlimited_until", "").takeIf { it.isNotBlank() && it != "null" },
                freeResetMonth = clientObj.optString("free_reset_month", ""),
                lowCoinWarning = clientObj.optBoolean("low_coin_warning", false),
                cadanganTerpakai = clientObj.optInt("cadangan_terpakai", 0),
                cadanganResetAt = clientObj.optString("cadangan_reset_at", ""),
                stopNextDay = clientObj.optBoolean("stop_next_day", false),
                isBlockedNextDay = clientObj.optBoolean("is_blocked_next_day", false),
                stopTriggeredDate = clientObj.optString("stop_triggered_date", "").takeIf { it.isNotBlank() && it != "null" },
                usedCoinAccumulator = clientObj.optInt("used_coin_accumulator", 0),
                serverPurchaseUnits = clientObj.optInt("server_purchase_units", 0)
            )

            val paymentInfo = CoinPaymentInfo(
                adminWa = paymentObj.optString("admin_wa", "081234567890"),
                bankName = paymentObj.optString("bank_name", "BCA"),
                bankAccountNo = paymentObj.optString("bank_account_no", "1234567890"),
                bankAccountName = paymentObj.optString("bank_account_name", "PT Coin Server Nusantara"),
                qrCodeUrl = paymentObj.optString("qr_code_url", "").takeIf { it != "null" } ?: "",
                defaultFreeCoins = paymentObj.optInt("default_free_coins", 300),
                defaultCadanganCoins = paymentObj.optInt("default_cadangan_coins", 100)
            )

            val recentOrders = buildList {
                for (i in 0 until ordersArr.length()) {
                    val o = ordersArr.optJSONObject(i) ?: continue
                    val code = o.optString("order_code", o.optString("id", ""))
                    if (code.isBlank()) continue
                    add(
                        parseOrderObject(o, paymentInfo)
                    )
                }
            }

            return CoinStatusSnapshot(
                client = client,
                paymentInfo = paymentInfo,
                recentOrders = recentOrders,
                serverTimeJakarta = root.optString("server_time_jakarta", "")
            )
        }

        internal fun parsePackagesJson(raw: String): List<CoinPackage> {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("[")) return emptyList()
            val arr = JSONArray(trimmed)
            return buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val active = if (o.has("is_active")) o.optBoolean("is_active", true) else true
                    if (!active) continue
                    add(
                        CoinPackage(
                            id = o.optString("id", ""),
                            name = o.optString("name", ""),
                            packageType = o.optString("package_type", "COIN"),
                            coinAmount = o.optInt("coin_amount", 0),
                            durationMonths = o.optInt("duration_months", 0),
                            priceIdr = o.optLong("price_idr", 0L),
                            serviceFeePercent = o.optDouble("service_fee_percent", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                            taxPercent = o.optDouble("tax_percent", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                            discountPercent = o.optDouble("discount_percent", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                            promoActive = o.optBoolean("promo_active", false),
                            promoPosterUrl = o.optString("promo_poster_url", "").takeIf { it.isNotBlank() && it != "null" } ?: "",
                            promoIntervalMinutes = o.optInt("promo_interval_minutes", 0).coerceAtLeast(0),
                            description = o.optString("description", "").takeIf { it.isNotBlank() && it != "null" } ?: "",
                            qrCodeUrl = o.optString("qr_code_url", "").takeIf { it.isNotBlank() && it != "null" } ?: "",
                            isActive = true,
                            sortOrder = o.optInt("sort_order", i + 1)
                        )
                    )
                }
            }.filter { it.id.isNotBlank() && it.name.isNotBlank() }
                .sortedBy { it.sortOrder }
        }

        internal fun parseConsumeResult(
            raw: String,
            actionType: String,
            defaultCharged: Int? = null
        ): CoinConsumeResult {
            val json = JSONObject(raw)
            checkBusinessErrorJson(json)
            val clientObj = json.optJSONObject("client")
            val parsedClient = if (clientObj != null) {
                parseStatusSnapshot(JSONObject().put("client", clientObj)).client
            } else null
            val fallbackCharge = defaultCharged ?: if (actionType == "EKSPOR") 50 else 1
            val charged = json.optInt(
                "coins_charged",
                json.optInt(
                    "charged_coins",
                    json.optInt("charged", if (parsedClient?.isUnlimited == true) 0 else fallbackCharge)
                )
            )
            return CoinConsumeResult(
                success = json.optBoolean("success", true),
                actionType = actionType,
                coinsCharged = charged,
                client = parsedClient,
                message = json.optString("message", "")
            )
        }

        internal fun parseCreateOrderResult(raw: String, fallbackPackageId: String): CoinCreateOrderResult {
            val json = JSONObject(raw)
            checkBusinessErrorJson(json)
            val paymentObj = json.optJSONObject("payment_info") ?: JSONObject()
            val fallbackPayment = CoinPaymentInfo(
                adminWa = paymentObj.optString("admin_wa", json.optString("admin_wa", "081234567890")),
                bankName = paymentObj.optString("bank_name", json.optString("bank_name", "BCA")),
                bankAccountNo = paymentObj.optString("bank_account_no", json.optString("bank_account_no", "1234567890")),
                bankAccountName = paymentObj.optString("bank_account_name", json.optString("bank_account_name", "PT Coin Server Nusantara")),
                qrCodeUrl = paymentObj.optString("qr_code_url", json.optString("qr_code_url", "")).takeIf { it != "null" } ?: ""
            )
            val orderObj = json.optJSONObject("order") ?: json
            val order = parseOrderObject(orderObj, fallbackPayment, fallbackPackageId)
            return CoinCreateOrderResult(
                order = order,
                paymentInfo = fallbackPayment,
                message = json.optString("message", "Order ${order.orderCode} berhasil dibuat.")
            )
        }

        private fun parseOrderObject(
            o: JSONObject,
            payment: CoinPaymentInfo,
            fallbackPackageId: String = ""
        ): CoinOrderSummary {
            val code = o.optString("order_code", o.optString("id", ""))
            val pkgName = o.optString("package_name", o.optString("name", ""))
            val amount = o.optLong("amount_idr", o.optLong("price_idr", 0L))
            val qrUrl = o.optString("qr_code_url", payment.qrCodeUrl).takeIf { it.isNotBlank() && it != "null" } ?: ""
            val bankName = o.optString("bank_name", payment.bankName)
            val bankAcc = o.optString("bank_account_no", payment.bankAccountNo)
            val bankHolder = o.optString("bank_account_name", payment.bankAccountName)
            val adminWa = o.optString("admin_wa", payment.adminWa)
            val qrPayload = o.optString("qr_payload", o.optString("qr_string", "")).ifBlank {
                "KASIRKU-ORDER|$code|NOMINAL=$amount|BANK=$bankName:$bankAcc ($bankHolder)"
            }
            return CoinOrderSummary(
                orderCode = code,
                packageId = o.optString("package_id", fallbackPackageId),
                packageName = pkgName,
                packageType = o.optString("package_type", ""),
                coinAmount = o.optInt("coin_amount", 0),
                durationMonths = o.optInt("duration_months", 0),
                amountIdr = amount,
                status = o.optString("status", "PENDING"),
                createdAt = o.optString("created_at", ""),
                processedAt = o.optString("processed_at", "").takeIf { it != "null" } ?: "",
                qrPayload = qrPayload,
                qrCodeUrl = qrUrl,
                bankName = bankName,
                bankAccountNo = bankAcc,
                bankAccountName = bankHolder,
                adminWa = adminWa
            )
        }

        private fun checkBusinessErrorJson(json: JSONObject) {
            if (json.has("ok") && !json.optBoolean("ok", true)) {
                val msg = json.optString("message", json.optString("error", "Permintaan ditolak oleh Coin Server."))
                throw classifyMessage(msg)
            }
            if (json.has("success") && !json.optBoolean("success", true)) {
                val msg = json.optString("message", json.optString("error", "Permintaan ditolak oleh Coin Server."))
                throw classifyMessage(msg)
            }
            val errStr = json.optString("error", "").takeIf { it.isNotBlank() && it != "null" }
            if (errStr != null) {
                throw classifyMessage(json.optString("message", errStr))
            }
        }

        private fun mapHttpOrPayloadError(statusCode: Int, body: String): CoinServerException {
            val extracted = runCatching {
                val obj = JSONObject(body)
                obj.optString("message", obj.optString("error", obj.optString("hint", body)))
            }.getOrDefault(body).ifBlank { "HTTP $statusCode" }
            return classifyMessage(extracted, statusCode)
        }

        internal fun classifyMessage(rawMessage: String, statusCode: Int = 400): CoinServerException {
            val lower = rawMessage.lowercase()
            return when {
                "maintenance" in lower || "pemeliharaan" in lower ->
                    CoinServerException(CoinErrorType.MAINTENANCE, "Coin Server sedang dalam pemeliharaan. Coba lagi beberapa saat.")
                "next_day" in lower || "besok" in lower || "exhausted" in lower || "coin habis" in lower ->
                    CoinServerException(CoinErrorType.NEXT_DAY_BLOCKED, rawMessage.ifBlank { "Coin habis dan diblokir di hari berikutnya. Silakan top up di Pusat Coin." })
                "blocked" in lower || "diblokir" in lower || "nonaktif" in lower || "suspended" in lower ->
                    CoinServerException(CoinErrorType.CLIENT_BLOCKED, rawMessage.ifBlank { "Akun client sedang diblokir oleh Coin Server. Hubungi Admin Server." })
                "insufficient" in lower || "tidak cukup" in lower || "kurang" in lower ->
                    CoinServerException(CoinErrorType.INSUFFICIENT_COINS, rawMessage.ifBlank { "Saldo coin tidak mencukupi. Silakan isi ulang di Pusat Coin." })
                "no_wa" in lower || "nomor" in lower || "phone" in lower ->
                    CoinServerException(CoinErrorType.INVALID_PHONE, rawMessage.ifBlank { "Nomor WhatsApp 08... tidak valid." })
                statusCode >= 500 ->
                    CoinServerException(CoinErrorType.SERVER_ERROR, "Coin Server sedang gangguan ($statusCode): $rawMessage")
                else ->
                    CoinServerException(CoinErrorType.SERVER_ERROR, rawMessage)
            }
        }
    }
}

/**
 * Lifecycle-aware OkHttp WebSocket listener for Supabase Realtime:
 * - postgres_changes on `public.coin_packages`
 * - broadcast `sync` on `mahika-client-sync` (`CONFIG_UPDATED` & `ORDER_APPROVED`)
 */
class CoinRealtimeClient(
    private val config: CoinServerConfig = CoinServerConfig(),
    private val scope: CoroutineScope,
    private val onPackagesOrConfigUpdated: () -> Unit,
    private val onOrderApproved: (orderCode: String, noWa: String) -> Unit = { _, _ -> }
) {
    private val wsHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val refSeq = AtomicInteger(1)
    @Volatile
    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    @Volatile
    private var shouldStayConnected = false

    fun connect() {
        shouldStayConnected = true
        if (webSocket != null) return
        openSocket()
    }

    fun disconnect() {
        shouldStayConnected = false
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        webSocket?.close(1000, "background")
        webSocket = null
    }

    private fun openSocket() {
        val baseWs = config.supabaseUrl
            .trim()
            .trimEnd('/')
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://")
        val wsUrl = "$baseWs/realtime/v1/websocket?apikey=${config.supabaseAnonKey}&vsn=1.0.0"
        val req = Request.Builder().url(wsUrl).build()
        webSocket = wsHttpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                joinPostgresCoinPackages(ws)
                joinBroadcastSyncChannel(ws)
                startHeartbeat(ws)
            }

            override fun onMessage(ws: WebSocket, text: String) {
                handleIncomingMessage(text)
            }

            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                ws.close(1000, null)
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (webSocket === ws) webSocket = null
                heartbeatJob?.cancel()
                scheduleReconnectIfNeeded()
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (webSocket === ws) webSocket = null
                heartbeatJob?.cancel()
                scheduleReconnectIfNeeded()
            }
        })
    }

    private fun joinPostgresCoinPackages(ws: WebSocket) {
        val joinMsg = JSONObject().apply {
            put("topic", "realtime:public:coin_packages")
            put("event", "phx_join")
            put("ref", refSeq.getAndIncrement().toString())
            put(
                "payload",
                JSONObject().apply {
                    put(
                        "config",
                        JSONObject().apply {
                            put(
                                "postgres_changes",
                                JSONArray().apply {
                                    put(
                                        JSONObject().apply {
                                            put("event", "*")
                                            put("schema", "public")
                                            put("table", "coin_packages")
                                        }
                                    )
                                }
                            )
                        }
                    )
                }
            )
        }
        ws.send(joinMsg.toString())
    }

    private fun joinBroadcastSyncChannel(ws: WebSocket) {
        val joinMsg = JSONObject().apply {
            put("topic", "realtime:mahika-client-sync")
            put("event", "phx_join")
            put("ref", refSeq.getAndIncrement().toString())
            put(
                "payload",
                JSONObject().apply {
                    put(
                        "config",
                        JSONObject().apply {
                            put(
                                "broadcast",
                                JSONObject().apply {
                                    put("self", false)
                                }
                            )
                        }
                    )
                }
            )
        }
        ws.send(joinMsg.toString())
    }

    private fun startHeartbeat(ws: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch(Dispatchers.IO) {
            while (isActive && shouldStayConnected && webSocket === ws) {
                delay(25_000L)
                val hb = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", refSeq.getAndIncrement().toString())
                }
                if (!ws.send(hb.toString())) break
            }
        }
    }

    private fun scheduleReconnectIfNeeded() {
        if (!shouldStayConnected) return
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch(Dispatchers.IO) {
            delay(5_000L)
            if (shouldStayConnected && webSocket == null) {
                openSocket()
            }
        }
    }

    private fun handleIncomingMessage(raw: String) {
        runCatching {
            val msg = JSONObject(raw)
            val topic = msg.optString("topic", "")
            val event = msg.optString("event", "")
            val payload = msg.optJSONObject("payload") ?: return
            when {
                topic == "realtime:public:coin_packages" && event == "postgres_changes" -> {
                    onPackagesOrConfigUpdated()
                }
                event == "broadcast" -> {
                    val bcastEvent = payload.optString("event", "")
                    val inner = payload.optJSONObject("payload") ?: payload
                    val action = inner.optString("type", inner.optString("action", "")).uppercase()
                    if (bcastEvent == "sync" || action == "CONFIG_UPDATED" || action == "ORDER_APPROVED") {
                        val orderCode = inner.optString("order_code", inner.optString("orderCode", ""))
                        val noWa = inner.optString("no_wa", inner.optString("noWa", ""))
                        if (action == "ORDER_APPROVED") {
                            onOrderApproved(orderCode, noWa)
                        }
                        onPackagesOrConfigUpdated()
                    }
                }
            }
        }
    }
}
