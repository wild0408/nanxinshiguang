package com.wild0408.nanxinshiguang.feature.sevenma.data

import android.os.Build
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResponseParser.intOrNull
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResponseParser.str
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.header
import io.ktor.websocket.Frame
import io.ktor.websocket.readBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.koin.core.annotation.Single
import java.util.Base64

private const val TAG = "SevenMaWsClient"

internal data class SevenMaWsFrame(
    val msgId: Int,
    val actionId: Int,
    val payload: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SevenMaWsFrame) return false
        return msgId == other.msgId &&
            actionId == other.actionId &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = msgId
        result = 31 * result + actionId
        result = 31 * result + payload.contentHashCode()
        return result
    }
}

/**
 * 7MA WebSocket (`fzwss`) 二进制协议客户端，覆盖 `order_create`、`order_close_car`、`order_open_car`。
 *
 * 帧格式（12 字节大端头 + MessagePack 载荷）：
 * `msgId (4B BE) | actionId (4B BE) | payloadLength (4B BE) | msgpack(payload)`
 */
@Single
class SevenMaWsClient() {

    private val wsHttpClient: HttpClient by lazy {
        HttpClient(CIO) {
            install(WebSockets)
            install(HttpTimeout) {
                connectTimeoutMillis = CONNECT_TIMEOUT_MS
            }
        }
    }

    suspend fun createCyclingOrder(
        sharedKey: SevenMaSharedKey,
        deviceId: String,
        carNumber: String,
        isScan: Boolean = true,
        yunjiaLockStatus: String = "",
    ): SevenMaResult<SevenMaCyclingOrder> = sendWsCommand(
        sharedKey = sharedKey,
        deviceId = deviceId,
        actionId = ACTION_ORDER_CREATE,
        sceneFn = SCENE_ORDER_CREATE,
        dataMap = mapOf(
            "order_type" to 1,
            "car_number" to carNumber.trim(),
            "isScan" to isScan,
            "yunjia_lock_status" to yunjiaLockStatus,
        ),
        timeoutMs = COMMAND_TIMEOUT_MS,
        actionLabel = "下单",
        matchResponse = { frameActionId, decoded, incomingSceneFn ->
            frameActionId == ACTION_ORDER_CREATE ||
                incomingSceneFn == SCENE_ORDER_CREATE ||
                ((frameActionId == ACTION_BUSINESS_DATA || frameActionId == ACTION_BUSINESS_PUSH) &&
                    hasOrderCreateFields(decoded))
        },
        parseResponse = ::parseOrderCreateResponse,
    )

    suspend fun closeCar(
        sharedKey: SevenMaSharedKey,
        deviceId: String,
        gcjLng: Double,
        gcjLat: Double,
        actionType: Int,
        backType: Int? = null,
    ): SevenMaResult<String> {
        val dataMap = buildMap<String, Any?> {
            put("longitude", gcjLng)
            put("latitude", gcjLat)
            if (actionType == 2) {
                put("back_type", backType ?: 2)
            }
            put("action_type", actionType)
        }
        val defaultSuccess = if (actionType == 2) "还车成功" else "临时锁车成功"
        return sendWsCommand(
            sharedKey = sharedKey,
            deviceId = deviceId,
            actionId = ACTION_CLOSE_CAR,
            sceneFn = SCENE_ORDER_CLOSE_CAR,
            dataMap = dataMap,
            timeoutMs = COMMAND_TIMEOUT_MS,
            actionLabel = if (actionType == 2) "还车关锁" else "临时锁车",
            matchResponse = { frameActionId, decoded, incomingSceneFn ->
                incomingSceneFn == SCENE_ORDER_CLOSE_CAR ||
                    frameActionId == ACTION_CLOSE_CAR ||
                    ((frameActionId == ACTION_BUSINESS_PUSH || frameActionId == ACTION_BUSINESS_DATA) &&
                        hasLockControlFields(decoded))
            },
            parseResponse = { payload ->
                parseLockControlResponse(
                    payload = payload,
                    defaultSuccess = defaultSuccess,
                    defaultError = "关锁失败",
                )
            },
        )
    }

    suspend fun openCar(
        sharedKey: SevenMaSharedKey,
        deviceId: String,
        gcjLng: Double,
        gcjLat: Double,
        actionType: Int = 1,
    ): SevenMaResult<String> = sendWsCommand(
        sharedKey = sharedKey,
        deviceId = deviceId,
        actionId = ACTION_OPEN_CAR,
        sceneFn = SCENE_ORDER_OPEN_CAR,
        dataMap = mapOf(
            "longitude" to gcjLng,
            "latitude" to gcjLat,
            "action_type" to actionType,
        ),
        timeoutMs = COMMAND_TIMEOUT_MS,
        actionLabel = "开锁",
        matchResponse = { frameActionId, decoded, incomingSceneFn ->
            incomingSceneFn == SCENE_ORDER_OPEN_CAR ||
                frameActionId == ACTION_OPEN_CAR ||
                ((frameActionId == ACTION_BUSINESS_PUSH || frameActionId == ACTION_BUSINESS_DATA) &&
                    hasLockControlFields(decoded))
        },
        parseResponse = { payload ->
            parseLockControlResponse(
                payload = payload,
                defaultSuccess = "开锁成功",
                defaultError = "开锁失败",
            )
        },
    )

    private suspend fun <T> sendWsCommand(
        sharedKey: SevenMaSharedKey,
        deviceId: String,
        actionId: Int,
        sceneFn: String,
        dataMap: Map<String, Any?>,
        timeoutMs: Long = COMMAND_TIMEOUT_MS,
        actionLabel: String,
        matchResponse: (frameActionId: Int, decoded: JsonObject?, incomingSceneFn: String?) -> Boolean,
        parseResponse: (ByteArray) -> SevenMaResult<T>,
    ): SevenMaResult<T> = withContext(Dispatchers.IO) {
        if (sharedKey.socketUrl.isBlank() || sharedKey.sessionId.isBlank() || sharedKey.socketKey.isBlank()) {
            return@withContext SevenMaResult.Error("获取${actionLabel}通道参数不完整，请重试")
        }

        val traceId = SevenMaSigner.generateTraceId()
        val authCode = try {
            calculateAuthCodeBase64(sharedKey.socketKey)
        } catch (e: Exception) {
            AppLog.w(TAG, "Invalid socket_key for WebSocket auth: ${e.message}", e)
            return@withContext SevenMaResult.Error("${actionLabel}通道密钥格式异常，请重试")
        }

        val separator = if ('?' in sharedKey.socketUrl) "&" else "?"
        val wsUrl = "${sharedKey.socketUrl}${separator}sid=${sharedKey.sessionId}"
        val expectedAckActionId = "8$actionId".toIntOrNull()
        var serverAckedCommand = false

        AppLog.d(TAG, "WS connecting for $sceneFn actionId=$actionId traceId=$traceId")

        try {
            withTimeout(timeoutMs) {
                var result: SevenMaResult<T>? = null
                wsHttpClient.webSocket(
                    urlString = wsUrl,
                    request = { header("X-Trace-Id", traceId) },
                ) {
                    val authPayload = SevenMaMsgPack.encode(
                        mapOf(
                            "data" to mapOf(
                                "auth_code" to authCode,
                                "trace_id" to traceId,
                            ),
                        ),
                    )
                    send(Frame.Binary(true, packFrame(msgId = 1, actionId = ACTION_CONNECTION, payload = authPayload)))

                    var commandSent = false
                    for (incomingFrame in incoming) {
                        if (incomingFrame !is Frame.Binary) continue
                        val frame = unpackFrame(incomingFrame.readBytes()) ?: continue
                        val frameActionId = frame.actionId

                        when {
                            frameActionId == ACTION_PING -> {
                                send(
                                    Frame.Binary(
                                        true,
                                        packFrame(msgId = frame.msgId, actionId = ACTION_PONG, payload = frame.payload),
                                    ),
                                )
                            }

                            frameActionId == ACTION_PONG || frameActionId.toString().startsWith("8") -> {
                                if (expectedAckActionId != null && frameActionId == expectedAckActionId) {
                                    serverAckedCommand = true
                                    AppLog.d(TAG, "WS recv server ACK actionId=$frameActionId msgId=${frame.msgId}")
                                }
                            }

                            frameActionId == ACTION_SYSTEM_ERROR -> {
                                val err = parseSystemError(frame.payload, actionLabel)
                                AppLog.w(TAG, "WS recv system error actionId=$frameActionId msgId=${frame.msgId}")
                                result = err
                                break
                            }

                            frameActionId == ACTION_CONNECTION -> {
                                val authError = checkConnectionAuthResponse(frame.payload)
                                if (authError != null) {
                                    AppLog.w(TAG, "WS auth failed code=${authError.code} msg=${authError.message}")
                                    result = authError
                                    break
                                }
                                AppLog.d(TAG, "WS auth succeeded scene=$sceneFn traceId=$traceId")
                                if (!commandSent) {
                                    commandSent = true
                                    val cmdPayload = buildCommandPayload(
                                        sessionId = sharedKey.sessionId,
                                        deviceId = deviceId,
                                        sceneFn = sceneFn,
                                        dataMap = dataMap,
                                        traceId = traceId,
                                    )
                                    send(
                                        Frame.Binary(
                                            true,
                                            packFrame(msgId = 2, actionId = actionId, payload = cmdPayload),
                                        ),
                                    )
                                    AppLog.d(TAG, "WS sent $sceneFn actionId=$actionId msgId=2")
                                }
                            }

                            else -> {
                                if (frameActionId !in NO_ACK_ACTION_IDS) {
                                    val ackActionId = "8$frameActionId".toIntOrNull()
                                    if (ackActionId != null) {
                                        val ackPayload = SevenMaMsgPack.encode(frame.msgId)
                                        send(
                                            Frame.Binary(
                                                true,
                                                packFrame(msgId = frame.msgId, actionId = ackActionId, payload = ackPayload),
                                            ),
                                        )
                                    }
                                }

                                val obj = runCatching {
                                    SevenMaMsgPack.decodeToJsonElement(frame.payload) as? JsonObject
                                }.getOrNull()
                                val incomingSceneFn = (obj?.get("scene") as? JsonObject)
                                    ?.get("fn")
                                    ?.jsonPrimitive
                                    ?.contentOrNull

                                AppLog.d(TAG, "WS recv actionId=$frameActionId msgId=${frame.msgId} sceneFn=$incomingSceneFn")

                                if (matchResponse(frameActionId, obj, incomingSceneFn)) {
                                    val parsed = parseResponse(frame.payload)
                                    when (parsed) {
                                        is SevenMaResult.Success -> AppLog.d(TAG, "WS $sceneFn succeeded")
                                        is SevenMaResult.Error -> AppLog.w(
                                            TAG,
                                            "WS $sceneFn error code=${parsed.code} msg=${parsed.message}",
                                        )
                                        is SevenMaResult.SessionKicked -> AppLog.w(
                                            TAG,
                                            "WS $sceneFn kicked msg=${parsed.message}",
                                        )
                                    }
                                    result = parsed
                                    break
                                }
                            }
                        }
                    }
                }
                result ?: SevenMaResult.Error("${actionLabel}连接意外关闭，请重试")
            }
        } catch (e: TimeoutCancellationException) {
            AppLog.w(TAG, "WebSocket $sceneFn timed out (serverAcked=$serverAckedCommand)", e)
            SevenMaResult.Error("${actionLabel}超时，请检查网络后重试", ERROR_CODE_TIMEOUT)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(TAG, "WebSocket $sceneFn failed: ${e.message}", e)
            SevenMaResult.Error(e.message?.takeIf { it.isNotBlank() } ?: "${actionLabel}连接失败，请重试")
        }
    }

    private fun buildCommandPayload(
        sessionId: String,
        deviceId: String,
        sceneFn: String,
        dataMap: Map<String, Any?>,
        traceId: String,
    ): ByteArray {
        val model = deviceId.ifBlank { Build.MODEL.orEmpty().ifBlank { "Android" } }
        val brand = Build.BRAND.orEmpty().ifBlank { "Android" }
        val osVersion = Build.VERSION.RELEASE.orEmpty().ifBlank { "14" }

        return SevenMaMsgPack.encode(
            mapOf(
                "user_id" to sessionId,
                "scene" to mapOf("fn" to sceneFn, "showMessage" to false),
                "headers" to mapOf(
                    "Accept" to "application/vnd.ws.v1+json",
                    "Client" to "Wechat_MiniAPP",
                    "Phone-Model" to model,
                    "Phone-Brand" to brand,
                    "Phone-System" to "Android",
                    "Phone-System-Version" to osVersion,
                    "App-Version" to SevenMaSigner.APP_VERSION,
                ),
                "data" to dataMap,
                "trace_id" to traceId,
            ),
        )
    }

    private fun checkConnectionAuthResponse(payload: ByteArray): SevenMaResult.Error? {
        val obj = runCatching { SevenMaMsgPack.decodeToJsonElement(payload) as? JsonObject }.getOrNull()
            ?: return SevenMaResult.Error("WebSocket 鉴权失败，请重试")
        val dataObj = obj["data"] as? JsonObject
        val code = dataObj?.intOrNull("code") ?: obj.intOrNull("code")
        if (code == 200) return null
        val msg = dataObj?.str("message", "msg").orEmpty()
            .ifBlank { obj.str("message", "msg") }
            .ifBlank { "WebSocket 鉴权失败，请重试" }
        return SevenMaResult.Error(msg, code)
    }

    private fun parseSystemError(payload: ByteArray, actionLabel: String): SevenMaResult<Nothing> {
        val obj = runCatching { SevenMaMsgPack.decodeToJsonElement(payload) as? JsonObject }.getOrNull()
        val dataObj = obj?.get("data") as? JsonObject
        val err = dataObj?.str("error").orEmpty().ifBlank { obj?.str("error").orEmpty() }
        if (err.equals("replaced", ignoreCase = true)) {
            return SevenMaResult.SessionKicked("账号已在其他设备登录，请重新登录")
        }
        val msg = dataObj?.str("message", "msg").orEmpty()
            .ifBlank { obj?.str("message", "msg").orEmpty() }
            .ifBlank { err.ifBlank { "${actionLabel}通道异常断开，请重试" } }
        return SevenMaResult.Error(msg)
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000L
        private const val COMMAND_TIMEOUT_MS = 25_000L
        private const val HEADER_SIZE = 12

        internal const val ERROR_CODE_TIMEOUT = -408

        private const val ACTION_CONNECTION = 1
        private const val ACTION_BUSINESS_DATA = 3
        private const val ACTION_BUSINESS_PUSH = 666
        private const val ACTION_SYSTEM_ERROR = 999
        private const val ACTION_PING = 1001
        private const val ACTION_PONG = 1002
        private const val ACTION_ORDER_CREATE = 3001
        private const val ACTION_OPEN_CAR = 3002
        private const val ACTION_CLOSE_CAR = 3003

        private const val SCENE_ORDER_CREATE = "order_create"
        private const val SCENE_ORDER_OPEN_CAR = "order_open_car"
        private const val SCENE_ORDER_CLOSE_CAR = "order_close_car"

        private val NO_ACK_ACTION_IDS = setOf(1, 2, 3, 4, 5, 1001, 1002, 999)

        private fun hasOrderCreateFields(obj: JsonObject?): Boolean {
            val dataObj = obj?.get("data") as? JsonObject ?: return false
            return dataObj.containsKey("order_id") ||
                dataObj.containsKey("order_sn") ||
                dataObj.containsKey("status_code")
        }

        private fun hasLockControlFields(obj: JsonObject?): Boolean {
            if (obj == null) return false
            if (obj.containsKey("ret") || obj.containsKey("status_code")) return true
            val dataObj = obj["data"] as? JsonObject ?: return false
            if (dataObj.containsKey("ret") || dataObj.containsKey("status_code")) return true
            val innerData = dataObj["data"] as? JsonObject ?: return false
            return innerData.containsKey("ret") || innerData.containsKey("status_code")
        }

        internal fun parseOrderCreateResponse(payload: ByteArray): SevenMaResult<SevenMaCyclingOrder> {
            val outer = runCatching { SevenMaMsgPack.decodeToJsonElement(payload) as? JsonObject }.getOrNull()
                ?: return SevenMaResult.Error("下单响应解析失败，请重试")

            val dataObj = outer["data"] as? JsonObject
            val envelope = when {
                outer.intOrNull("status_code") != null || outer.intOrNull("code") != null -> outer
                dataObj != null -> dataObj
                else -> outer
            }

            val statusCode = envelope.intOrNull("status_code") ?: envelope.intOrNull("code") ?: 200
            val message = envelope.str("message", "msg").ifBlank { outer.str("message", "msg") }

            if (statusCode == 401) {
                return SevenMaResult.SessionKicked(message.ifBlank { "登录已失效，请重新登录" })
            }
            if (statusCode != 200) {
                return SevenMaResult.Error(message.ifBlank { "下单失败" }, statusCode)
            }

            val orderElement = envelope["data"]?.takeUnless { it is JsonNull } ?: envelope
            val order = SevenMaResponseParser.parseCyclingOrder(orderElement)
            return SevenMaResult.Success(order)
        }

        internal fun parseLockControlResponse(
            payload: ByteArray,
            defaultSuccess: String,
            defaultError: String,
        ): SevenMaResult<String> {
            val outer = runCatching { SevenMaMsgPack.decodeToJsonElement(payload) as? JsonObject }.getOrNull()
                ?: return SevenMaResult.Error(defaultError)

            val dataObj = outer["data"] as? JsonObject
            val envelope = when {
                outer.intOrNull("status_code") != null || outer.intOrNull("code") != null -> outer
                dataObj != null -> dataObj
                else -> outer
            }

            val statusCode = envelope.intOrNull("status_code") ?: envelope.intOrNull("code") ?: 200
            val innerData = envelope["data"] as? JsonObject
            val message = envelope.str("message", "msg")
                .ifBlank { innerData?.str("message", "msg").orEmpty() }
                .ifBlank { outer.str("message", "msg") }

            if (statusCode == 401) {
                return SevenMaResult.SessionKicked(message.ifBlank { "登录已失效，请重新登录" })
            }
            if (statusCode != 200) {
                return SevenMaResult.Error(message.ifBlank { defaultError }, statusCode)
            }

            val ret = innerData?.intOrNull("ret") ?: envelope.intOrNull("ret")
            if (ret != null && ret < 0) {
                val retErrorFallback = when {
                    defaultError.contains("开锁") -> "开锁异常，请重试"
                    defaultError.contains("关锁") -> "关锁异常，请重试"
                    else -> defaultError
                }
                return SevenMaResult.Error(message.ifBlank { retErrorFallback })
            }

            return SevenMaResult.Success(defaultSuccess)
        }

        /**
         * 按 `app-service.js` 源码计算 WebSocket 鉴权 `auth_code`：
         * - 解析 32 位十六进制 `socketKeyHex` 为 16 字节数组 `t`；
         * - `n[i] = t[i] xor t[i + 1]` (`0 <= i < 15`)；
         * - `n[15] = t[15] xor n[0]`；
         * - 返回 `n` 的标准 Base64 编码。
         */
        internal fun calculateAuthCodeBase64(socketKeyHex: String): String {
            val hex = socketKeyHex.trim()
            require(hex.length == 32) { "socket_key must be 32 hex characters, got ${hex.length}" }
            val t = ByteArray(16)
            for (i in 0 until 16) {
                val hi = Character.digit(hex[i * 2], 16)
                val lo = Character.digit(hex[i * 2 + 1], 16)
                require(hi >= 0 && lo >= 0) { "socket_key contains non-hex character at index ${i * 2}" }
                t[i] = ((hi shl 4) or lo).toByte()
            }
            val n = ByteArray(16)
            for (i in 0 until 15) {
                n[i] = (t[i].toInt() xor t[i + 1].toInt()).toByte()
            }
            n[15] = (t[15].toInt() xor n[0].toInt()).toByte()
            return Base64.getEncoder().encodeToString(n)
        }

        internal fun packFrame(msgId: Int, actionId: Int, payload: ByteArray): ByteArray {
            val out = ByteArray(HEADER_SIZE + payload.size)
            writeInt32BE(out, 0, msgId)
            writeInt32BE(out, 4, actionId)
            writeInt32BE(out, 8, payload.size)
            System.arraycopy(payload, 0, out, HEADER_SIZE, payload.size)
            return out
        }

        internal fun unpackFrame(bytes: ByteArray): SevenMaWsFrame? {
            if (bytes.size < HEADER_SIZE) return null
            val msgId = readInt32BE(bytes, 0)
            val actionId = readInt32BE(bytes, 4)
            val length = readInt32BE(bytes, 8)
            if (length < 0 || bytes.size < HEADER_SIZE + length) return null
            val payload = bytes.copyOfRange(HEADER_SIZE, HEADER_SIZE + length)
            return SevenMaWsFrame(msgId = msgId, actionId = actionId, payload = payload)
        }

        private fun writeInt32BE(dst: ByteArray, offset: Int, value: Int) {
            dst[offset] = ((value ushr 24) and 0xFF).toByte()
            dst[offset + 1] = ((value ushr 16) and 0xFF).toByte()
            dst[offset + 2] = ((value ushr 8) and 0xFF).toByte()
            dst[offset + 3] = (value and 0xFF).toByte()
        }

        private fun readInt32BE(src: ByteArray, offset: Int): Int {
            val b0 = src[offset].toInt() and 0xFF
            val b1 = src[offset + 1].toInt() and 0xFF
            val b2 = src[offset + 2].toInt() and 0xFF
            val b3 = src[offset + 3].toInt() and 0xFF
            return (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        }
    }
}
