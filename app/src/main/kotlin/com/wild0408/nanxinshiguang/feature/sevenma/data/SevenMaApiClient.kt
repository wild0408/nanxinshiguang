package com.wild0408.nanxinshiguang.feature.sevenma.data

import android.os.Build
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResponseParser.intOrNull
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResponseParser.str
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.koin.core.annotation.Single

private const val TAG = "SevenMaApiClient"

/**
 * 7MA（七马校园出行）直连 HTTPS 客户端（基于 Ktor CIO）。
 *
 * - `/auth/` 与 `/api/v1/` 默认使用 `Client: Wechat_MiniAPP`（已与 `App-Version: 1.3.253` 实测对齐）；
 * - `getPayments` 与 `payOrder` 显式使用 `Client: Android_APP`，以支持支付宝 App 支付（`payment_id = 3`）。
 */
@Single
class SevenMaApiClient() {

    private val httpClient: HttpClient = HttpClientFactory.createDirectClient(
        connectTimeoutMs = 10_000L,
        requestTimeoutMs = 15_000L,
        socketTimeoutMs = 15_000L,
        installJson = false,
        followRedirects = true,
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    // ───────────────────────────── Auth ─────────────────────────────

    suspend fun generateCaptcha(deviceId: String): SevenMaResult<SevenMaCaptchaChallenge> {
        val bodyObj = buildJsonObject {
            put("scene", "sms_send")
            put("device_id", deviceId)
            put(
                "client_info",
                buildJsonObject {
                    put("user_agent", "WeChat/MiniProgram (android; Android ${Build.VERSION.RELEASE ?: "14"})")
                    put("screen", "1080x2400")
                    put("language", "zh_CN")
                },
            )
        }
        return executePost(
            prefix = AUTH_PREFIX,
            path = "/sms/captcha/generate",
            clientType = CLIENT_WECHAT_MINIAPP,
            deviceId = deviceId,
            bodyJson = json.encodeToString(JsonObject.serializer(), bodyObj),
        ).mapData(SevenMaResponseParser::parseCaptchaChallenge)
    }

    suspend fun verifyCaptcha(
        deviceId: String,
        token: String,
        track: List<SevenMaCaptchaPoint>,
        durationMs: Long,
    ): SevenMaResult<String> {
        val last = track.lastOrNull() ?: SevenMaCaptchaPoint(0, 0, 0L)
        val bodyObj = buildJsonObject {
            put("token", token)
            put(
                "position",
                buildJsonObject {
                    put("x", last.x)
                    put("y", last.y)
                },
            )
            put(
                "track",
                buildJsonArray {
                    for (pt in track) {
                        add(
                            buildJsonObject {
                                put("x", pt.x)
                                put("y", pt.y)
                                put("t", pt.t)
                            },
                        )
                    }
                },
            )
            put("device_id", deviceId)
            put("duration", durationMs)
        }
        val bodyStr = json.encodeToString(JsonObject.serializer(), bodyObj)
        val ts = System.currentTimeMillis() / 1000L
        val nonce = SevenMaSigner.generateSmsNonce()
        val sign = SevenMaSigner.signAuthRequest(
            path = "/sms/captcha/verify",
            body = bodyStr,
            method = "POST",
            query = "",
            timestampSec = ts,
            nonce = nonce,
        )
        return executePost(
            prefix = AUTH_PREFIX,
            path = "/sms/captcha/verify",
            clientType = CLIENT_WECHAT_MINIAPP,
            deviceId = deviceId,
            bodyJson = bodyStr,
            extraHeaders = mapOf(
                "X-Timestamp" to ts.toString(),
                "X-Nonce" to nonce,
                "X-Signature" to sign,
            ),
        ).mapData(SevenMaResponseParser::parseCaptchaVerifyKey)
    }

    suspend fun sendSms(
        deviceId: String,
        phone: String,
        smsCaptchaKey: String,
    ): SevenMaResult<String> {
        val bodyObj = buildJsonObject {
            put("phone", phone.trim())
            put("type", "login")
            put("device_id", deviceId)
            if (smsCaptchaKey.isNotBlank()) {
                put("sms_captcha_key", smsCaptchaKey)
            }
        }
        val bodyStr = json.encodeToString(JsonObject.serializer(), bodyObj)
        val ts = System.currentTimeMillis() / 1000L
        val nonce = SevenMaSigner.generateSmsNonce()
        val sign = SevenMaSigner.signAuthRequest(
            path = "/sms/send",
            body = bodyStr,
            method = "POST",
            query = "",
            timestampSec = ts,
            nonce = nonce,
        )
        return executePost(
            prefix = AUTH_PREFIX,
            path = "/sms/send",
            clientType = CLIENT_WECHAT_MINIAPP,
            deviceId = deviceId,
            bodyJson = bodyStr,
            extraHeaders = mapOf(
                "X-Timestamp" to ts.toString(),
                "X-Nonce" to nonce,
                "X-Signature" to sign,
            ),
        ).mapData { SevenMaResponseParser.extractMessage(it, "验证码已发送") }
    }

    suspend fun loginWithSms(
        deviceId: String,
        phone: String,
        code: String,
    ): SevenMaResult<SevenMaLoginPayload> {
        val bodyObj = buildJsonObject {
            put("phone", phone.trim())
            put("code", code.trim())
            put("login_type", "sms_code")
            put("device_id", deviceId)
        }
        return executePost(
            prefix = AUTH_PREFIX,
            path = "/login",
            clientType = CLIENT_WECHAT_MINIAPP,
            deviceId = deviceId,
            bodyJson = json.encodeToString(JsonObject.serializer(), bodyObj),
        ).mapData { SevenMaResponseParser.parseLoginPayload(it, phone) }
    }

    suspend fun getSharedKey(token: String, userId: Long, deviceId: String): SevenMaResult<SevenMaSharedKey> =
        executeGet(
            path = "/shared_key",
            prefix = AUTH_PREFIX,
            clientType = CLIENT_WECHAT_MINIAPP,
            token = token,
            userId = userId,
            deviceId = deviceId,
        ).mapData(SevenMaResponseParser::parseSharedKey)

    // ───────────────────────────── Read ─────────────────────────────

    suspend fun getUser(token: String, userId: Long, deviceId: String): SevenMaResult<SevenMaUserProfile> =
        executeGet(path = "/user", token = token, userId = userId, deviceId = deviceId)
            .mapData { SevenMaResponseParser.parseUserProfile(it, userId) }

    suspend fun getCreditScores(token: String, userId: Long, deviceId: String): SevenMaResult<Int> =
        executeGet(path = "/user/credit_scores", token = token, userId = userId, deviceId = deviceId)
            .mapData(SevenMaResponseParser::parseCreditScore)

    suspend fun getCarAuthority(token: String, userId: Long, deviceId: String): SevenMaResult<SevenMaCarAuthority> =
        executeGetEnvelope(path = "/user/car_authority", token = token, userId = userId, deviceId = deviceId)
            .mapData { env ->
                val parsed = SevenMaResponseParser.parseCarAuthority(env.data)
                parsed.copy(message = parsed.message.ifBlank { env.topLevelMessage })
            }

    suspend fun getCyclingOrder(token: String, userId: Long, deviceId: String): SevenMaResult<SevenMaCyclingOrder?> =
        executeGet(path = "/order/cycling", token = token, userId = userId, deviceId = deviceId)
            .mapData(SevenMaResponseParser::parseOptionalCyclingOrder)

    suspend fun getMyCards(token: String, userId: Long, deviceId: String): SevenMaResult<List<SevenMaRidingCard>> =
        executeGet(path = "/user/cycling_card/lists", token = token, userId = userId, deviceId = deviceId)
            .mapData(SevenMaResponseParser::parseRidingCards)

    suspend fun getOrders(
        token: String,
        userId: Long,
        deviceId: String,
        orderType: Int = 0,
    ): SevenMaResult<List<SevenMaOrderRecord>> = getOrdersPage(
        token = token,
        userId = userId,
        deviceId = deviceId,
        orderType = orderType,
        page = 1,
    ).mapData { it.orders }

    suspend fun getOrdersPage(
        token: String,
        userId: Long,
        deviceId: String,
        orderType: Int = 0,
        page: Int = 1,
    ): SevenMaResult<SevenMaOrderPage> = executeGetEnvelope(
        path = "/orders",
        queryParams = buildMap {
            if (orderType > 0) put("order_type", orderType.toString())
            put("page", page.coerceAtLeast(1).toString())
        },
        token = token,
        userId = userId,
        deviceId = deviceId,
    ).mapData { envelope -> SevenMaResponseParser.parseOrderPage(envelope.root) }

    suspend fun getAllOrders(
        token: String,
        userId: Long,
        deviceId: String,
        orderType: Int = 0,
    ): SevenMaResult<List<SevenMaOrderRecord>> {
        val orders = mutableListOf<SevenMaOrderRecord>()
        var page = 1
        while (page <= MAX_ORDER_PAGES) {
            when (val result = getOrdersPage(token, userId, deviceId, orderType, page)) {
                is SevenMaResult.Success -> {
                    orders += result.data.orders
                    if (page >= result.data.totalPages || result.data.orders.isEmpty()) {
                        return SevenMaResult.Success(orders)
                    }
                    page += 1
                }
                is SevenMaResult.SessionKicked -> return result
                is SevenMaResult.Error -> return result
            }
        }
        return SevenMaResult.Success(orders)
    }

    suspend fun getCarDetail(
        token: String,
        userId: Long,
        deviceId: String,
        carNumber: String,
    ): SevenMaResult<SevenMaCarDetail> = executeGet(
        path = "/car/${carNumber.trim()}",
        token = token,
        userId = userId,
        deviceId = deviceId,
    ).mapData { SevenMaResponseParser.parseCarDetail(it, carNumber) }

    suspend fun getSurroundingCars(
        token: String,
        userId: Long,
        deviceId: String,
        gcjLng: Double,
        gcjLat: Double,
    ): SevenMaResult<List<SevenMaSurroundingCar>> = executeGet(
        path = "/surrounding/car",
        queryParams = mapOf(
            "longitude" to gcjLng.toString(),
            "latitude" to gcjLat.toString(),
        ),
        token = token,
        userId = userId,
        deviceId = deviceId,
    ).mapData(SevenMaResponseParser::parseSurroundingCars)

    suspend fun getPayments(
        token: String,
        userId: Long,
        deviceId: String,
        orderType: Int,
        carNumber: String = "",
    ): SevenMaResult<List<SevenMaPaymentMethod>> = executeGet(
        path = "/payments",
        queryParams = buildMap {
            put("order_type", orderType.toString())
            if (carNumber.isNotBlank()) put("number", carNumber.trim())
        },
        clientType = CLIENT_ANDROID_APP,
        token = token,
        userId = userId,
        deviceId = deviceId,
    ).mapData(SevenMaResponseParser::parsePayments)

    suspend fun getRechargePrices(
        token: String,
        userId: Long,
        deviceId: String,
    ): SevenMaResult<List<SevenMaRechargePrice>> = executeGet(
        path = "/recharge_prices",
        token = token,
        userId = userId,
        deviceId = deviceId,
    ).mapData(SevenMaResponseParser::parseRechargePrices)

    // ───────────────────────────── Write ─────────────────────────────

    suspend fun checkOrderAuthority(
        token: String,
        userId: Long,
        deviceId: String,
        carNumber: String,
        gcjLng: Double,
        gcjLat: Double,
    ): SevenMaResult<SevenMaCarAuthority> = executeGetEnvelope(
        path = "/order/authority",
        queryParams = mapOf(
            "car_number" to carNumber.trim(),
            "longitude" to gcjLng.toString(),
            "latitude" to gcjLat.toString(),
        ),
        token = token,
        userId = userId,
        deviceId = deviceId,
    ).mapData { env ->
        val parsed = SevenMaResponseParser.parseCarAuthority(env.data)
        parsed.copy(message = parsed.message.ifBlank { env.topLevelMessage })
    }

    suspend fun finishOrder(
        token: String,
        userId: Long,
        deviceId: String,
        orderId: Long,
        createdAt: String,
    ): SevenMaResult<String> {
        val body = buildJsonObject {
            put("created_at", createdAt)
        }
        return executePost(
            prefix = API_V1_PREFIX,
            path = "/order/order_finish/$orderId",
            clientType = CLIENT_WECHAT_MINIAPP,
            token = token,
            userId = userId,
            deviceId = deviceId,
            bodyJson = json.encodeToString(JsonObject.serializer(), body),
        ).mapData { SevenMaResponseParser.extractMessage(it, "订单已结束") }
    }

    suspend fun unlockCar(
        token: String,
        userId: Long,
        deviceId: String,
        carmodelId: Int,
        gcjLng: Double,
        gcjLat: Double,
    ): SevenMaResult<String> {
        val body = buildJsonObject {
            put("longitude", gcjLng)
            put("latitude", gcjLat)
            put("action_type", if (carmodelId == 2) 1 else 2)
        }
        return executePost(
            prefix = API_V1_PREFIX,
            path = "/car/unlock",
            clientType = CLIENT_WECHAT_MINIAPP,
            token = token,
            userId = userId,
            deviceId = deviceId,
            bodyJson = json.encodeToString(JsonObject.serializer(), body),
        ).mapData { SevenMaResponseParser.extractMessage(it, "开锁指令已发送") }
    }

    suspend fun lockCar(
        token: String,
        userId: Long,
        deviceId: String,
        gcjLng: Double,
        gcjLat: Double,
        actionType: Int,
        backType: Int? = null,
    ): SevenMaResult<String> {
        val body = buildJsonObject {
            put("longitude", gcjLng)
            put("latitude", gcjLat)
            put("action_type", actionType)
            if (backType != null) {
                put("back_type", backType)
            }
        }
        return executePost(
            prefix = API_V1_PREFIX,
            path = "/car/lock",
            clientType = CLIENT_WECHAT_MINIAPP,
            token = token,
            userId = userId,
            deviceId = deviceId,
            bodyJson = json.encodeToString(JsonObject.serializer(), body),
        ).mapData { SevenMaResponseParser.extractMessage(it, "关锁指令已发送") }
    }

    suspend fun reportCarNotification(
        token: String,
        userId: Long,
        deviceId: String,
        orderSn: String,
        actionType: Int,
        lockStatus: Int,
        backType: Int,
        gcjLng: Double,
        gcjLat: Double,
    ): SevenMaResult<String> {
        val (signedAction, signedLock, signedBack) = SevenMaSigner.signCarNotificationParams(
            orderSn = orderSn,
            actionType = actionType,
            lockStatus = lockStatus,
            backType = backType,
        )
        val body = buildJsonObject {
            put("order_sn", orderSn)
            put("action_type", signedAction)
            put("lock_status", signedLock)
            put("back_type", signedBack)
            put("longitude", gcjLng)
            put("latitude", gcjLat)
        }
        return executePost(
            prefix = API_V1_PREFIX,
            path = "/order/car_notification",
            clientType = CLIENT_WECHAT_MINIAPP,
            token = token,
            userId = userId,
            deviceId = deviceId,
            bodyJson = json.encodeToString(JsonObject.serializer(), body),
        ).mapData { SevenMaResponseParser.extractMessage(it, "状态已同步") }
    }

    suspend fun tempLock(
        token: String,
        userId: Long,
        deviceId: String,
        gcjLng: Double,
        gcjLat: Double,
        status: Int = 0,
    ): SevenMaResult<String> {
        val body = buildJsonObject {
            put("longitude", gcjLng)
            put("latitude", gcjLat)
            put("status", status)
        }
        return executePost(
            prefix = API_V1_PREFIX,
            path = "/order/temp_lock",
            clientType = CLIENT_WECHAT_MINIAPP,
            token = token,
            userId = userId,
            deviceId = deviceId,
            bodyJson = json.encodeToString(JsonObject.serializer(), body),
        ).mapData { SevenMaResponseParser.extractMessage(it, "临时锁车状态已更新") }
    }

    suspend fun toggleHelmetLock(
        token: String,
        userId: Long,
        deviceId: String,
        carNumber: String,
        open: Boolean = true,
    ): SevenMaResult<String> {
        val body = buildJsonObject {
            put("type", if (open) 1 else 0)
        }
        return executePost(
            prefix = API_V1_PREFIX,
            path = "/openCloseHelmet/${carNumber.trim()}",
            clientType = CLIENT_WECHAT_MINIAPP,
            token = token,
            userId = userId,
            deviceId = deviceId,
            bodyJson = json.encodeToString(JsonObject.serializer(), body),
        ).mapData { SevenMaResponseParser.extractMessage(it, if (open) "头盔锁开启指令已发送" else "头盔锁关闭指令已发送") }
    }

    suspend fun ringCarVoice(
        token: String,
        userId: Long,
        deviceId: String,
        carNumber: String,
    ): SevenMaResult<String> = executePost(
        prefix = API_V1_PREFIX,
        path = "/car/notLockVoice/${carNumber.trim()}",
        clientType = CLIENT_WECHAT_MINIAPP,
        token = token,
        userId = userId,
        deviceId = deviceId,
        bodyJson = "{}",
    ).mapData { SevenMaResponseParser.extractMessage(it, "寻车响铃指令已发送") }

    suspend fun payOrder(
        token: String,
        userId: Long,
        deviceId: String,
        paymentId: Int,
        orderId: Long,
        orderType: Int,
        createdAt: String,
    ): SevenMaResult<SevenMaPayResult> {
        val body = buildJsonObject {
            put("payment_id", paymentId)
            put("order_id", orderId)
            put("order_type", orderType)
            put("created_at", createdAt)
        }
        return executePost(
            prefix = API_V1_PREFIX,
            path = "/payment/pay",
            clientType = CLIENT_ANDROID_APP,
            token = token,
            userId = userId,
            deviceId = deviceId,
            bodyJson = json.encodeToString(JsonObject.serializer(), body),
        ).mapData { SevenMaResponseParser.parsePayResult(it, paymentId) }
    }

    // ───────────────────────────── HTTP Core ─────────────────────────────

    private data class ParsedEnvelope(
        val data: JsonElement,
        val topLevelMessage: String,
        val root: JsonObject,
    )

    private suspend fun executeGet(
        path: String,
        queryParams: Map<String, String> = emptyMap(),
        prefix: String = API_V1_PREFIX,
        clientType: String = CLIENT_WECHAT_MINIAPP,
        token: String = "",
        userId: Long = 0L,
        deviceId: String = "",
    ): SevenMaResult<JsonElement> = executeGetEnvelope(
        path = path,
        queryParams = queryParams,
        prefix = prefix,
        clientType = clientType,
        token = token,
        userId = userId,
        deviceId = deviceId,
    ).mapData { it.data }

    private suspend fun executeGetEnvelope(
        path: String,
        queryParams: Map<String, String> = emptyMap(),
        prefix: String = API_V1_PREFIX,
        clientType: String = CLIENT_WECHAT_MINIAPP,
        token: String = "",
        userId: Long = 0L,
        deviceId: String = "",
    ): SevenMaResult<ParsedEnvelope> = withContext(Dispatchers.IO) {
        try {
            val response = httpClient.get("${SevenMaSigner.BASE_URL}$prefix$path") {
                applyCommonHeaders(clientType, deviceId, token, userId)
                queryParams.forEach { (k, v) -> parameter(k, v) }
            }
            parseEnvelope("GET", "$prefix$path", response)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(TAG, "GET $prefix$path failed: ${e.message}", e)
            SevenMaResult.Error(e.message ?: "网络连接失败")
        }
    }

    private suspend fun executePost(
        prefix: String,
        path: String,
        clientType: String,
        deviceId: String,
        bodyJson: String,
        token: String = "",
        userId: Long = 0L,
        extraHeaders: Map<String, String> = emptyMap(),
    ): SevenMaResult<JsonElement> = withContext(Dispatchers.IO) {
        try {
            val response = httpClient.post("${SevenMaSigner.BASE_URL}$prefix$path") {
                applyCommonHeaders(clientType, deviceId, token, userId)
                extraHeaders.forEach { (k, v) -> header(k, v) }
                contentType(ContentType.Application.Json)
                setBody(bodyJson)
            }
            parseEnvelope("POST", "$prefix$path", response).mapData { it.data }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(TAG, "POST $prefix$path failed: ${e.message}", e)
            SevenMaResult.Error(e.message ?: "网络连接失败")
        }
    }

    private fun HttpRequestBuilder.applyCommonHeaders(
        clientType: String,
        deviceId: String,
        token: String,
        userId: Long,
    ) {
        val model = deviceId.ifBlank { Build.MODEL.orEmpty().ifBlank { "Android" } }
        val brand = Build.BRAND.orEmpty().ifBlank { "Android" }
        val osVersion = Build.VERSION.RELEASE.orEmpty().ifBlank { "14" }

        header("Accept", ACCEPT_HEADER)
        header("Client", clientType)
        header("Phone-Model", model)
        header("Phone-Brand", brand)
        header("Phone-System", "Android")
        header("Phone-System-Version", osVersion)
        header("App-Version", SevenMaSigner.APP_VERSION)
        header("X-App-ID", "default")
        header("X-Trace-Id", SevenMaSigner.generateTraceId())
        if (userId > 0L) {
            header("U-User-Id", userId.toString())
        }
        if (token.isNotBlank()) {
            header("Authorization", "Bearer $token")
        }
    }

    private suspend fun parseEnvelope(
        method: String,
        endpoint: String,
        response: HttpResponse,
    ): SevenMaResult<ParsedEnvelope> {
        val httpStatus = response.status.value
        val rawText = response.bodyAsText()
        val parsed = runCatching { json.parseToJsonElement(rawText) }.getOrNull()
        val root = parsed as? JsonObject
        val businessCode = root?.intOrNull("status_code") ?: root?.intOrNull("code")
        if (businessCode == 40301 && root != null) {
            return SevenMaResponseParser.parseBusinessError(root, businessCode, "请完成人工验证")
        }

        if (httpStatus == 401) {
            val msg = root?.str("message", "msg").orEmpty().ifBlank { SESSION_KICKED_DEFAULT }
            AppLog.w(TAG, "$method $endpoint -> http=$httpStatus code=401 msg=$msg")
            return SevenMaResult.SessionKicked(msg)
        }
        if (root == null) {
            AppLog.w(TAG, "$method $endpoint -> http=$httpStatus code=null msg=non-json")
            return if (httpStatus in 200..299) {
                SevenMaResult.Error("响应格式异常", httpStatus)
            } else {
                SevenMaResult.Error("请求失败 (HTTP $httpStatus)", httpStatus)
            }
        }

        val statusCode = root.intOrNull("status_code") ?: root.intOrNull("code")
        val message = root.str("message", "msg")
        AppLog.d(TAG, "$method $endpoint -> http=$httpStatus code=$statusCode msg=$message")

        if (statusCode == 401) {
            return SevenMaResult.SessionKicked(message.ifBlank { SESSION_KICKED_DEFAULT })
        }
        if (statusCode != null && statusCode != 200 && statusCode != 0) {
            return SevenMaResponseParser.parseBusinessError(root, statusCode, "请求失败 ($statusCode)")
        }
        if (httpStatus !in 200..299) {
            return SevenMaResult.Error(message.ifBlank { "请求失败 (HTTP $httpStatus)" }, httpStatus)
        }

        val dataElement = root["data"]?.takeUnless { it is JsonNull } ?: root
        return SevenMaResult.Success(ParsedEnvelope(data = dataElement, topLevelMessage = message, root = root))
    }

    private inline fun <T, R> SevenMaResult<T>.mapData(
        transform: (T) -> R,
    ): SevenMaResult<R> = when (this) {
        is SevenMaResult.Success -> SevenMaResult.Success(transform(data))
        is SevenMaResult.SessionKicked -> this
        is SevenMaResult.Error -> this
    }

    companion object {
        private const val AUTH_PREFIX = "/auth"
        private const val API_V1_PREFIX = "/api/v1"
        private const val ACCEPT_HEADER = "application/vnd.ws.v1+json"
        private const val CLIENT_WECHAT_MINIAPP = "Wechat_MiniAPP"
        private const val CLIENT_ANDROID_APP = "Android_APP"
        private const val SESSION_KICKED_DEFAULT = "登录已失效，请重新登录"
        private const val MAX_ORDER_PAGES = 50
    }
}
