package com.wild0408.nanxinshiguang.feature.sevenma.data

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.DeviceProfileProvider
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResponseParser.intOrNull
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResponseParser.str
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.request.header
import io.ktor.websocket.Frame
import io.ktor.websocket.readBytes
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.koin.core.annotation.Single
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.min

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

enum class SevenMaWsAction(val actionId: Int, val sceneFn: String? = null) {
    CONNECTION(1),
    HEARTBEAT(2),
    BUSINESS_DATA(3),
    SUBSCRIBE(4),
    UNSUBSCRIBE(5),
    PING(1001),
    PONG(1002),
    ERROR(999),
    BUSINESS_SERVICE(666),
    TEST(1111, "test"),
    CHAT(111, "chat"),
    NOTIFICATION(2001, "notification"),
    ORDER_CREATE(3001, "order_create"),
    ORDER_OPEN_CAR(3002, "order_open_car"),
    ORDER_CLOSE_CAR(3003, "order_close_car"),
    IN_FENCES(3004, "in_fences"),
    ORDER_STATE(3005, "order_state"),
    CAR_LOCATION(3006, "car_location"),
    CAR_NOTIFATION(3007, "car_notifation"),
    ORDER_LOGS(3008, "order_logs"),
    CAR_SHOW(4000, "car_show"),
    CAR_AUTH(4001, "car_auth"),
    SCH_RETURN(4002, "sch_return"),
    ORDER_RIDE(4003, "order_ride"),
    CAR_LOCK(4004, "car_lock"),
    LOCK_VOICE(4005, "lock_voice"),
    ORDER_OP(4006, "order_op"),
    ORDER_BT_LOCK(4007, "order_bt_lock"),
    ORDER_TEMP_LOCK(4008, "order_templock"),
    CAR_REUNLOCK(4009, "car_reunlock"),
    ORDER_FORCE(4010, "order_force"),
    HELMET_SWITCH(4011, "helmet_sw"),
    HELMET_STATUS(4012, "helmet_stat"),
    BEACON_CONNECTION(4013, "beacon_conn"),
    NEAR_CARS(4014, "near_cars");

    companion object {
        private val byId = entries.associateBy(SevenMaWsAction::actionId)

        fun fromActionId(actionId: Int): SevenMaWsAction? = byId[actionId]
    }
}

data class SevenMaWsEvent(
    val epoch: Long,
    val messageId: Int,
    val actionId: Int,
    val action: SevenMaWsAction?,
    val sceneFn: String,
    val sceneType: String,
    val payload: JsonElement?,
)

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
            if (actionType == 2 && backType != null) {
                put("back_type", backType)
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
        parseResponse = { payload ->
            parseLockControlResponse(
                payload = payload,
                defaultSuccess = "开锁成功",
                defaultError = "开锁失败",
            )
        },
    )

    private val connectionEpoch = SevenMaConnectionEpoch()
    internal data class OrderUpdate(val epoch: Long, val result: SevenMaResult<SevenMaCarAuthority>)
    internal fun acceptsEpoch(epoch: Long): Boolean = connectionEpoch.accepts(epoch)

    private val connectionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectionMutex = Mutex()
    private val commandMutex = Mutex()
    @Volatile private var session: DefaultClientWebSocketSession? = null
    private var readerJob: Job? = null
    private val heartbeatJob = AtomicReference<Job?>(null)
    private var reconnectJob: Job? = null
    @Volatile private var connectedKey: SevenMaSharedKey? = null
    @Volatile private var desiredSharedKey: SevenMaSharedKey? = null
    @Volatile private var desiredDeviceId: String = ""
    private var authReply: CompletableDeferred<SevenMaResult<Unit>>? = null
    @Volatile private var pending: PendingCommand? = null
    private val nextMessageId = AtomicInteger(2)
    private val _orderUpdates = MutableSharedFlow<OrderUpdate>(extraBufferCapacity = 16)
    internal val orderUpdates = _orderUpdates.asSharedFlow()
    private val _lockChanges = MutableSharedFlow<Long>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val lockChanges = _lockChanges.asSharedFlow()
    private val _events = MutableSharedFlow<SevenMaWsEvent>(extraBufferCapacity = 32)
    val events = _events.asSharedFlow()

    private data class PendingCommand(
        val actionId: Int,
        val sceneFn: String,
        val result: CompletableDeferred<SevenMaResult<ByteArray>>,
    )

    fun reusableSharedKey(): SevenMaSharedKey? = connectedKey

    fun disconnect() {
        desiredSharedKey = null
        desiredDeviceId = ""
        reconnectJob?.cancel()
        reconnectJob = null
        closeActiveConnection()
    }

    private fun closeActiveConnection() {
        connectionEpoch.invalidate()
        connectedKey = null
        pending?.result?.complete(SevenMaResult.Error("连接已关闭，请刷新状态"))
        pending = null
        authReply?.complete(SevenMaResult.Error("连接已关闭"))
        readerJob?.cancel()
        readerJob = null
        heartbeatJob.getAndSet(null)?.cancel()
        session?.cancel()
        session = null
    }

    suspend fun getOrderState(sharedKey: SevenMaSharedKey, deviceId: String): SevenMaResult<SevenMaCarAuthority> =
        sendWsCommand(
            sharedKey = sharedKey,
            deviceId = deviceId,
            actionId = SevenMaWsAction.ORDER_STATE.actionId,
            sceneFn = SevenMaWsAction.ORDER_STATE.sceneFn.orEmpty(),
            sceneType = "order_state",
            dataMap = emptyMap(),
            actionLabel = "订单状态",
            parseResponse = ::parseOrderStateResponse,
        )

    suspend fun sendBusinessAction(
        sharedKey: SevenMaSharedKey,
        deviceId: String,
        action: SevenMaWsAction,
        dataMap: Map<String, Any?> = emptyMap(),
        sceneType: String? = null,
        timeoutMs: Long = COMMAND_TIMEOUT_MS,
        actionLabel: String = action.sceneFn ?: action.name,
    ): SevenMaResult<JsonElement> = sendWsCommand(
        sharedKey = sharedKey,
        deviceId = deviceId,
        actionId = action.actionId,
        sceneFn = action.sceneFn.orEmpty(),
        sceneType = sceneType,
        dataMap = dataMap,
        timeoutMs = timeoutMs,
        actionLabel = actionLabel,
        parseResponse = { payload -> parseJsonPayload(payload, actionLabel) },
    )

    suspend fun reportCarNotification(
        sharedKey: SevenMaSharedKey,
        deviceId: String,
        orderSn: String,
        actionType: Int,
        lockStatus: Int,
        backType: Int,
        gcjLng: Double,
        gcjLat: Double,
        remark: String = "",
    ): SevenMaResult<JsonElement> {
        val (signedAction, signedLock, signedBack) = SevenMaSigner.signCarNotificationParams(
            orderSn = orderSn,
            actionType = actionType,
            lockStatus = lockStatus,
            backType = backType,
        )
        return sendBusinessAction(
            sharedKey = sharedKey,
            deviceId = deviceId,
            action = SevenMaWsAction.CAR_NOTIFATION,
            dataMap = mapOf(
                "action_type" to signedAction,
                "lock_status" to signedLock,
                "longitude" to gcjLng,
                "latitude" to gcjLat,
                "back_type" to signedBack,
                "remark" to remark,
            ),
            actionLabel = "车辆状态上报",
        )
    }

    private suspend fun connect(sharedKey: SevenMaSharedKey): SevenMaResult<Unit> = connectionMutex.withLock {
        if (connectedKey == sharedKey && readerJob?.isActive == true) {
            return@withLock SevenMaResult.Success(Unit)
        }
        desiredSharedKey = sharedKey
        closeActiveConnection()
        val epoch = connectionEpoch.current()
        if (sharedKey.socketUrl.isBlank() || sharedKey.sessionId.isBlank() || sharedKey.socketKey.isBlank()) {
            desiredSharedKey = null
            return@withLock SevenMaResult.Error("连接参数不完整，请刷新")
        }
        val traceId = SevenMaSigner.generateTraceId()
        val separator = if ('?' in sharedKey.socketUrl) "&" else "?"
        val socket = wsHttpClient.webSocketSession(
            urlString = "${sharedKey.socketUrl}${separator}sid=${sharedKey.sessionId}",
            block = { header("X-Trace-Id", traceId) },
        )
        if (!connectionEpoch.accepts(epoch)) {
            socket.cancel()
            return@withLock SevenMaResult.Error("连接请求已取消")
        }
        session = socket
        val authenticated = CompletableDeferred<SevenMaResult<Unit>>()
        authReply = authenticated
        val lastInboundAt = AtomicLong(System.currentTimeMillis())
        var authenticatedSuccessfully = false
        val connectionHeartbeat = connectionScope.launch(start = CoroutineStart.LAZY) {
            try {
                while (isActive && connectionEpoch.accepts(epoch) && session === socket) {
                    delay(HEARTBEAT_CHECK_INTERVAL_MS)
                    if (System.currentTimeMillis() - lastInboundAt.get() >= HEARTBEAT_IDLE_MS) {
                        val payload = SevenMaMsgPack.encode(mapOf("data" to mapOf("seq" to "ping")))
                        socket.send(Frame.Binary(true, packFrame(
                            msgId = nextMessageId.getAndIncrement(),
                            actionId = ACTION_PING,
                            payload = payload,
                        )))
                        lastInboundAt.set(System.currentTimeMillis())
                    }
                }
            } catch (_: CancellationException) {
                // The reader owns the connection lifecycle.
            } catch (_: Exception) {
                // The reader reports the disconnect and schedules recovery.
            }
        }
        heartbeatJob.set(connectionHeartbeat)
        connectionHeartbeat.start()
        readerJob = connectionScope.launch {
            try {
                for (incoming in socket.incoming) {
                    if (!connectionEpoch.accepts(epoch) || session !== socket) break
                    if (incoming !is Frame.Binary) continue
                    val frame = unpackFrame(incoming.readBytes()) ?: continue
                    lastInboundAt.set(System.currentTimeMillis())
                    when {
                        frame.actionId == ACTION_PING -> socket.send(Frame.Binary(true,
                            packFrame(frame.msgId, ACTION_PONG, frame.payload)))
                        frame.actionId == ACTION_PONG || frame.actionId.toString().startsWith("8") -> Unit
                        frame.actionId == ACTION_CONNECTION -> {
                            val error = checkConnectionAuthResponse(frame.payload)
                            val authResult = if (error?.code == 401) {
                                SevenMaResult.SessionKicked(error.message)
                            } else {
                                error ?: SevenMaResult.Success(Unit)
                            }
                            if (authResult is SevenMaResult.Success) {
                                authenticatedSuccessfully = true
                            }
                            authenticated.complete(
                                authResult,
                            )
                        }
                        frame.actionId == ACTION_SYSTEM_ERROR -> {
                            val error = parseSystemError(frame.payload, "实时状态")
                            authenticated.complete(error)
                            pending?.result?.complete(error)
                            _orderUpdates.emit(OrderUpdate(epoch, error))
                            break
                        }
                        else -> {
                            if (frame.actionId !in NO_ACK_ACTION_IDS) {
                                "8${frame.actionId}".toIntOrNull()?.let { ack ->
                                    socket.send(Frame.Binary(true, packFrame(frame.msgId, ack,
                                        SevenMaMsgPack.encode(frame.msgId))))
                                }
                            }
                            val root = runCatching { SevenMaMsgPack.decodeToJsonElement(frame.payload) as? JsonObject }.getOrNull()
                            val scene = root?.get("scene") as? JsonObject
                            val fn = scene?.str("fn").orEmpty()
                            val type = scene?.str("type").orEmpty()
                            _events.tryEmit(SevenMaWsEvent(
                                epoch = epoch,
                                messageId = frame.msgId,
                                actionId = frame.actionId,
                                action = SevenMaWsAction.fromActionId(frame.actionId),
                                sceneFn = fn,
                                sceneType = type,
                                payload = root,
                            ))
                            val isOrder = frame.actionId == ACTION_ORDER_STATE || fn == "order_state" || type == "order_state"
                            if (isOrder) _orderUpdates.emit(OrderUpdate(epoch, parseOrderStateResponse(frame.payload)))
                            if (type == "lock_state") {
                                _lockChanges.tryEmit(epoch)
                            }
                            // A lock-state notification is not the response to a pending lock command.
                            val command = pending
                            if (command != null && matchesCommand(frame.actionId, fn, type, command.actionId, command.sceneFn)) {
                                command.result.complete(SevenMaResult.Success(frame.payload))
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Do not log connection URLs or authentication payloads.
            } finally {
                cancelHeartbeatIfOwned(heartbeatJob, connectionHeartbeat)
                if (session === socket) {
                    connectedKey = null
                    authenticated.complete(SevenMaResult.Error("实时连接已断开"))
                    pending?.result?.complete(SevenMaResult.Error("实时连接已断开，操作结果未确认"))
                    _orderUpdates.tryEmit(OrderUpdate(epoch, SevenMaResult.Error("实时连接已断开，请刷新订单状态")))
                    session = null
                    if (authenticatedSuccessfully && desiredSharedKey == sharedKey) {
                        scheduleReconnect(sharedKey)
                    }
                }
                socket.cancel()
            }
        }
        val authPayload = SevenMaMsgPack.encode(mapOf("data" to mapOf(
            "auth_code" to calculateAuthCodeBase64(sharedKey.socketKey), "trace_id" to traceId)))
        val result = try {
            socket.send(Frame.Binary(true, packFrame(1, ACTION_CONNECTION, authPayload)))
            withTimeout(CONNECT_TIMEOUT_MS) { authenticated.await() }
        } catch (t: Throwable) {
            desiredSharedKey = null
            closeActiveConnection()
            throw t
        }
        if (!connectionEpoch.accepts(epoch) || session !== socket || readerJob?.isActive != true) {
            socket.cancel()
            return@withLock SevenMaResult.Error("连接已失效，请刷新状态")
        }
        if (result is SevenMaResult.Success) {
            authenticatedSuccessfully = true
            connectedKey = sharedKey
        } else {
            desiredSharedKey = null
            closeActiveConnection()
        }
        result
    }

    private fun scheduleReconnect(sharedKey: SevenMaSharedKey) {
        if (desiredSharedKey != sharedKey || reconnectJob?.isActive == true) return
        val deviceId = desiredDeviceId
        reconnectJob = connectionScope.launch {
            var backoffMs = RECONNECT_INITIAL_DELAY_MS
            while (isActive && desiredSharedKey == sharedKey) {
                delay(backoffMs)
                if (!isActive || desiredSharedKey != sharedKey) return@launch
                val result = runCatching { connect(sharedKey) }
                    .getOrElse { SevenMaResult.Error("实时连接恢复失败") }
                if (result is SevenMaResult.Success) {
                    if (deviceId.isNotBlank()) {
                        val state = getOrderState(sharedKey, deviceId)
                        if (state !is SevenMaResult.Success) {
                            _orderUpdates.tryEmit(OrderUpdate(connectionEpoch.current(), state))
                        }
                    }
                    return@launch
                }
                backoffMs = min(backoffMs * 2, RECONNECT_MAX_DELAY_MS)
            }
        }
    }

    private suspend fun <T> sendWsCommand(
        sharedKey: SevenMaSharedKey,
        deviceId: String,
        actionId: Int,
        sceneFn: String,
        sceneType: String? = null,
        dataMap: Map<String, Any?>,
        timeoutMs: Long = COMMAND_TIMEOUT_MS,
        actionLabel: String,
        parseResponse: (ByteArray) -> SevenMaResult<T>,
    ): SevenMaResult<T> = commandMutex.withLock {
        desiredSharedKey = sharedKey
        desiredDeviceId = deviceId
        try {
            withTimeout(timeoutMs) {
                when (val connection = connect(sharedKey)) {
                    is SevenMaResult.Error -> return@withTimeout connection
                    is SevenMaResult.SessionKicked -> return@withTimeout connection
                    is SevenMaResult.Success -> Unit
                }
                val socket = session ?: return@withTimeout SevenMaResult.Error("实时连接不可用")
                val waiter = CompletableDeferred<SevenMaResult<ByteArray>>()
                pending = PendingCommand(actionId, sceneFn, waiter)
                val payload = buildCommandPayload(
                    sessionId = sharedKey.sessionId,
                    deviceId = deviceId,
                    sceneFn = sceneFn,
                    sceneType = sceneType,
                    dataMap = dataMap,
                    traceId = SevenMaSigner.generateTraceId(),
                )
                socket.send(Frame.Binary(true, packFrame(nextMessageId.getAndIncrement(), actionId, payload)))
                when (val response = waiter.await()) {
                    is SevenMaResult.Success -> parseResponse(response.data)
                    is SevenMaResult.Error -> response
                    is SevenMaResult.SessionKicked -> response
                }
            }
        } catch (_: TimeoutCancellationException) {
            // Never retry a write; close to prevent late responses matching a subsequent command.
            disconnect()
            SevenMaResult.Error("${actionLabel}超时，结果未确认，请刷新状态", ERROR_CODE_TIMEOUT)
        } catch (e: CancellationException) {
            disconnect()
            throw e
        } catch (_: Exception) {
            disconnect()
            SevenMaResult.Error("${actionLabel}连接失败，结果未确认，请刷新状态")
        } finally {
            pending = null
        }
    }

    internal fun buildCommandPayload(
        sessionId: String,
        deviceId: String,
        sceneFn: String,
        sceneType: String? = null,
        dataMap: Map<String, Any?>,
        traceId: String,
    ): ByteArray {
        val device = DeviceProfileProvider.current()
        val model = deviceId.ifBlank { device.model.ifBlank { "Android" } }
        val brand = device.brand.ifBlank { "Android" }
        val osVersion = device.osVersion.ifBlank { "14" }

        return SevenMaMsgPack.encode(
            mapOf(
                "user_id" to sessionId,
                "scene" to when {
                    sceneType != null -> mapOf("type" to sceneType)
                    sceneFn.isNotBlank() -> mapOf("fn" to sceneFn, "showMessage" to false)
                    else -> mapOf("showMessage" to false)
                },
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
        val code = dataObj?.intOrNull("status_code") ?: dataObj?.intOrNull("code")
            ?: obj.intOrNull("status_code") ?: obj.intOrNull("code")
        if (code == 200) return null
        val msg = dataObj?.str("message", "msg").orEmpty()
            .ifBlank { obj.str("message", "msg") }
            .ifBlank { "WebSocket 鉴权失败，请重试" }
        val envelope = if (obj.intOrNull("status_code") != null || obj.intOrNull("code") != null) obj else dataObj ?: obj
        return if (code != null) SevenMaResponseParser.parseBusinessError(envelope, code, msg)
        else SevenMaResult.Error(msg)
    }

    private fun parseSystemError(payload: ByteArray, actionLabel: String): SevenMaResult<Nothing> {
        val root = runCatching { SevenMaMsgPack.decodeToJsonElement(payload) as? JsonObject }.getOrNull()
            ?: return SevenMaResult.Error("实时错误响应格式异常")
        val obj = root
        val dataObj = obj["data"] as? JsonObject
        val err = dataObj?.str("error").orEmpty().ifBlank { obj.str("error") }
        if (err.equals("replaced", ignoreCase = true)) {
            return SevenMaResult.SessionKicked("账号已在其他设备登录，请重新登录")
        }
        val msg = dataObj?.str("message", "msg").orEmpty()
            .ifBlank { obj.str("message", "msg") }
            .ifBlank { err.ifBlank { "${actionLabel}通道异常断开，请重试" } }
        val envelope = if (obj.intOrNull("status_code") != null || obj.intOrNull("code") != null) obj else dataObj ?: obj
        val code = envelope.intOrNull("status_code") ?: envelope.intOrNull("code")
        if (code == 401) return SevenMaResult.SessionKicked(msg)
        return if (code != null) {
            SevenMaResponseParser.parseBusinessError(envelope, code, msg)
        } else {
            SevenMaResult.Error(msg)
        }
    }

    companion object {
        internal fun cancelHeartbeatIfOwned(
            activeHeartbeat: AtomicReference<Job?>,
            connectionHeartbeat: Job,
        ) {
            connectionHeartbeat.cancel()
            activeHeartbeat.compareAndSet(connectionHeartbeat, null)
        }

        internal fun matchesCommand(action: Int, fn: String, type: String, expectedAction: Int, expectedFn: String): Boolean {
            if (type == "lock_state") return false
            if (fn.isNotBlank()) return fn == expectedFn
            if (type.isNotBlank()) return type == expectedFn
            return action == expectedAction
        }

        internal fun parseOrderStateResponse(payload: ByteArray): SevenMaResult<SevenMaCarAuthority> {
            val root = runCatching { SevenMaMsgPack.decodeToJsonElement(payload) as? JsonObject }.getOrNull()
                ?: return SevenMaResult.Error("订单状态响应格式错误")
            val data = root["data"] as? JsonObject
            val envelope = if (root.containsKey("scene") && data != null) data else root
            val code = envelope.intOrNull("status_code") ?: envelope.intOrNull("code") ?: 200
            if (code == 401) return SevenMaResult.SessionKicked(envelope.str("message").ifBlank { "登录已失效" })
            if (code != 200 && code != 0) return SevenMaResponseParser.parseBusinessError(envelope, code, "订单状态获取失败")
            val authority = envelope["data"] as? JsonObject ?: envelope
            if (!authority.containsKey("unauthorized_code") && !authority.containsKey("unauthorizedCode")) {
                return SevenMaResult.Error("订单状态响应缺少权限字段")
            }
            return SevenMaResult.Success(SevenMaResponseParser.parseCarAuthority(authority))
        }

        private fun parseJsonPayload(payload: ByteArray, actionLabel: String): SevenMaResult<JsonElement> {
            val element = runCatching { SevenMaMsgPack.decodeToJsonElement(payload) }.getOrNull()
                ?: return SevenMaResult.Error("${actionLabel}响应格式错误")
            val root = element as? JsonObject
            val dataObj = root?.get("data") as? JsonObject
            val statusCode = root?.intOrNull("status_code") ?: root?.intOrNull("code")
                ?: dataObj?.intOrNull("status_code") ?: dataObj?.intOrNull("code")
            if (statusCode == 401) {
                return SevenMaResult.SessionKicked(
                    dataObj?.str("message", "msg").orEmpty()
                        .ifBlank { root?.str("message", "msg").orEmpty() }
                        .ifBlank { "登录已失效，请重新登录" },
                )
            }
            if (statusCode != null && statusCode != 0 && statusCode != 200 && root != null) {
                val errorEnvelope = if (root.intOrNull("status_code") != null || root.intOrNull("code") != null) {
                    root
                } else {
                    dataObj ?: root
                }
                return SevenMaResponseParser.parseBusinessError(errorEnvelope, statusCode, "${actionLabel}失败")
            }
            return SevenMaResult.Success(element)
        }

        private const val CONNECT_TIMEOUT_MS = 10_000L
        private const val COMMAND_TIMEOUT_MS = 25_000L
        private const val HEARTBEAT_IDLE_MS = 10_000L
        private const val HEARTBEAT_CHECK_INTERVAL_MS = 1_000L
        private const val RECONNECT_INITIAL_DELAY_MS = 1_000L
        private const val RECONNECT_MAX_DELAY_MS = 30_000L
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
        private const val ACTION_ORDER_STATE = 3005

        private const val SCENE_ORDER_CREATE = "order_create"
        private const val SCENE_ORDER_OPEN_CAR = "order_open_car"
        private const val SCENE_ORDER_CLOSE_CAR = "order_close_car"

        private val NO_ACK_ACTION_IDS = setOf(1, 2, 3, 4, 5, 1001, 1002, 999)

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
                return SevenMaResponseParser.parseBusinessError(envelope, statusCode, "下单失败")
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
                return SevenMaResponseParser.parseBusinessError(envelope, statusCode, defaultError)
            }

            val ret = innerData?.intOrNull("ret") ?: envelope.intOrNull("ret")
            if (ret != 1 && ret != 2) {
                if (ret == 3) return SevenMaResult.Error("车辆离线，请刷新车辆状态")
                if (ret == 4) return SevenMaResult.Error(defaultError)
                if (ret == null || ret >= 0) {
                    return SevenMaResult.Error("未确认车锁操作结果，请刷新车辆状态")
                }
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
