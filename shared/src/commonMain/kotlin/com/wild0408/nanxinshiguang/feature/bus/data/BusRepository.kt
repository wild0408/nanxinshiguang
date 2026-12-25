package com.wild0408.nanxinshiguang.feature.bus.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class BusVehicle(
    val id: String,
    val online: Boolean,
    val longitude: Double,
    val latitude: Double,
    val heading: Double,
    val speed: Double?,
    val gpsTime: String?,
)

data class BusSnapshot(
    val vehicles: List<BusVehicle>,
    val fetchedAtMillis: Long,
)

/**
 * 经纬度投影到校园底图后的归一化坐标。
 * [inBounds] 为 false 表示该点落在底图范围外，调用方应跳过而不是把它钉在边缘。
 */
data class BusMapPoint(
    val x: Float,
    val y: Float,
    val inBounds: Boolean,
)

internal data class BusPageConfig(
    val apiBase: String,
    val directSession: String? = null,
    val loginAccount: String? = null,
    val loginPassword: String? = null,
    val vehicleIds: List<String>? = null,
)

class BusRepository(private val client: HttpClient) {
    companion object {
        private val PAGE_URLS = listOf(
            "http://www.ns-res.cn/hydxflat/indexelct.html",
            "http://www.ns-res.cn:8080/NanXinDa/indexelct.html",
            "http://47.96.16.23:8080/NanXinDa/indexelct.html",
        )
        private const val API_BASE = "http://www.ns-res.cn:8080"
        private const val IP_API_BASE = "http://47.96.16.23:8080"
        private val DIRECT_SESSION_REGEX = Regex(
            """(https?://[^/"'\s]+)/StandardApiAction_getDeviceStatus\.action\?jsession=(?:["']\s*\+\s*["'])?([0-9a-fA-F]{16,64})""",
        )
        private val LOGIN_REGEX = Regex(
            """(https?://[^/"'\s]+)?/?StandardApiAction_login\.action\?account=([^&"']+)&password=([^"']+)""",
        )
        // Keep this list synchronized with the public campus page. The page
        // currently monitors NXD5 and NXD6; the previous list omitted both,
        // which made active buses appear as zero online in the app.
        private val DEFAULT_VEHICLES = listOf(
            "NXD1", "NXD2", "NXD3", "NXD5", "NXD6", "NXD7", "NXD8",
            "NXD9", "NXD10", "NXD11", "NXD12", "NXD13",
        )

        internal fun parsePageConfig(page: String, pageUrl: String): BusPageConfig? {
            val defaultBase = if (pageUrl.contains("47.96.16.23")) IP_API_BASE else API_BASE
            val vehicles = Regex("vehiIdno=([A-Za-z0-9_,-]+)").find(page)?.groupValues?.getOrNull(1)
                ?.split(',')?.filter(String::isNotBlank)?.distinct()
                ?.takeIf { it.isNotEmpty() }

            DIRECT_SESSION_REGEX.find(page)?.let { direct ->
                return BusPageConfig(
                    apiBase = direct.groupValues[1].ifBlank { defaultBase },
                    directSession = direct.groupValues[2],
                    vehicleIds = vehicles,
                )
            }

            LOGIN_REGEX.find(page)?.let { login ->
                return BusPageConfig(
                    apiBase = login.groupValues[1].ifBlank { defaultBase },
                    loginAccount = login.groupValues[2],
                    loginPassword = login.groupValues[3],
                    vehicleIds = vehicles,
                )
            }

            return null
        }
    }

    private var session: String? = null
    private var vehicleIds: List<String> = DEFAULT_VEHICLES
    private var apiBase: String = API_BASE

    /** 轮询与手动刷新可能同时触发，这里串行化，避免同一接口被并发请求、会话被互相覆盖。 */
    private val fetchMutex = Mutex()

    suspend fun fetchSnapshot(): BusSnapshot = fetchMutex.withLock { fetchSnapshotLocked() }

    private suspend fun fetchSnapshotLocked(): BusSnapshot {
        val jsession = session ?: login()
        val response = client.get("$apiBase/StandardApiAction_getDeviceStatus.action") {
            parameter("jsession", jsession)
            parameter("vehiIdno", vehicleIds.joinToString(","))
            parameter("toMap", "1")
        }
        val root = Json.parseToJsonElement(response.bodyAsText()).jsonObject
        if (root["result"]?.jsonPrimitive?.content?.toIntOrNull() != 0) {
            session = null
            error(root["resultTip"]?.jsonPrimitive?.content ?: "公交接口会话失效")
        }
        val vehicles = root["status"]?.jsonArray.orEmpty().mapNotNull { element ->
            val item = element.jsonObject
            val lon = item["mlng"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
            val lat = item["mlat"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
            BusVehicle(
                id = item["vid"]?.jsonPrimitive?.content ?: return@mapNotNull null,
                online = item["ol"]?.jsonPrimitive?.content?.toIntOrNull() == 1,
                longitude = lon,
                latitude = lat,
                heading = item["hx"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0,
                speed = item["sp"]?.jsonPrimitive?.content?.toDoubleOrNull(),
                gpsTime = item["gt"]?.jsonPrimitive?.content,
            )
        }
        return BusSnapshot(vehicles, currentTimeMillis())
    }

    private suspend fun login(): String {
        var lastError: Throwable? = null
        for (pageUrl in PAGE_URLS) {
            val page = runCatching { client.get(pageUrl).bodyAsText() }.getOrElse {
                lastError = it
                continue
            }
            val config = parsePageConfig(page, pageUrl) ?: continue
            config.vehicleIds?.let { vehicleIds = it }
            apiBase = config.apiBase

            config.directSession?.let { token ->
                session = token
                return token
            }

            val account = config.loginAccount ?: continue
            val password = config.loginPassword ?: continue
            val tokenResult = runCatching {
                val root = Json.parseToJsonElement(client.get("$apiBase/StandardApiAction_login.action") {
                    parameter("account", account)
                    parameter("password", password)
                }.bodyAsText()).jsonObject
                root["jsession"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    ?: error(
                        root["resultTip"]?.jsonPrimitive?.content
                            ?: root["message"]?.jsonPrimitive?.content
                            ?: "公交接口登录失败",
                    )
            }
            tokenResult.getOrNull()?.let { token ->
                session = token
                return token
            }
            lastError = tokenResult.exceptionOrNull()
        }
        throw lastError ?: IllegalStateException("公交页面未提供登录配置")
    }
}

/**
 * 将校园公交请求异常压缩成简短的中文用户提示，避免把底层异常（ATS / 网络 / 登录失败等）直接铺在界面上。
 */
fun busErrorMessage(throwable: Throwable?): String {
    val detail = generateSequence(throwable) { it.cause }
        .mapNotNull { it.message }
        .joinToString(" ")
        .lowercase()
    return when {
        detail.isBlank() -> BUS_ERROR_FALLBACK
        "-1022" in detail ||
            "app transport security" in detail ||
            "nsurlerror" in detail ||
            "cleartext" in detail ||
            "timeout" in detail ||
            "timed out" in detail ||
            "connect" in detail ||
            "unresolved" in detail ||
            "network" in detail ||
            "offline" in detail ||
            "socket" in detail ||
            "网络" in detail -> "校园公交暂时无法连接，请检查网络后重试"
        "登录" in detail ||
            "会话" in detail ||
            "密码" in detail ||
            "账号" in detail ||
            "鉴权" in detail ||
            "login" in detail ||
            "session" in detail ||
            "unauthorized" in detail -> "校园公交登录失败，请稍后重试"
        else -> BUS_ERROR_FALLBACK
    }
}

private const val BUS_ERROR_FALLBACK = "校园公交刷新失败，请稍后重试"

fun projectBusCoordinate(longitude: Double, latitude: Double): BusMapPoint {
    val rawX = (longitude - LONGITUDE_MIN) / (LONGITUDE_MAX - LONGITUDE_MIN)
    val rawY = 1.0 - (latitude - LATITUDE_MIN) / (LATITUDE_MAX - LATITUDE_MIN)
    val inBounds = rawX in 0.0..1.0 && rawY in 0.0..1.0
    return BusMapPoint(
        x = rawX.coerceIn(0.0, 1.0).toFloat(),
        y = rawY.coerceIn(0.0, 1.0).toFloat(),
        inBounds = inBounds,
    )
}

/** 校园底图覆盖的经纬度范围（与底图四角一致）。 */
const val LONGITUDE_MIN: Double = 118.704857
const val LONGITUDE_MAX: Double = 118.728726
const val LATITUDE_MIN: Double = 32.197464
const val LATITUDE_MAX: Double = 32.208535

fun createBusRepository(): BusRepository = BusRepository(
    HttpClientFactory.createDirectClient(
        connectTimeoutMs = 10_000L,
        requestTimeoutMs = 15_000L,
        socketTimeoutMs = 15_000L,
    ),
)
