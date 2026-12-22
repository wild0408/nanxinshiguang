package com.wild0408.nanxinshiguang.feature.sevenma.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * 7MA 接口 JSON 响应解析器，容忍缺省/多余字段与松散类型（字符串数字、0/1 布尔）。
 */
internal object SevenMaResponseParser {

    fun parseBusinessError(root: JsonObject, code: Int, fallback: String): SevenMaResult.Error {
        val data = root["data"] as? JsonObject
        return SevenMaResult.Error(
            message = root.str("message", "msg").ifBlank { fallback },
            code = code,
            verificationLoginKey = if (code == 40301) {
                data?.str("login_key")?.takeIf { it.isNotBlank() }
                    ?: root.str("login_key").takeIf { it.isNotBlank() }
            } else null,
        )
    }

    private const val PAYMENT_ID_BALANCE = 1
    private const val PAYMENT_ID_ALIPAY = 3

    fun parseCaptchaChallenge(data: JsonElement): SevenMaCaptchaChallenge {
        val obj = data as? JsonObject ?: JsonObject(emptyMap())
        return SevenMaCaptchaChallenge(
            skipCaptcha = obj.bool("skip_captcha", "skipCaptcha"),
            type = obj.str("type", "captcha_type"),
            token = obj.str("token", "captcha_token"),
            tips = obj.str("tips", "tip", "word"),
            backgroundImageBase64 = obj.str("background_img", "background_image", "bg_image", "image", "backgroundImage"),
            sliderImageBase64 = obj.str("slider_img", "slider_image", "sliderImage"),
            sliderY = obj.int("slider_y", "sliderY", "y"),
        )
    }

    fun parseCaptchaVerifyKey(data: JsonElement): String = when (data) {
        is JsonObject -> data.str("sms_captcha_key", "captcha_key", "key", "token")
        is JsonPrimitive -> data.contentOrNull.orEmpty()
        else -> ""
    }

    fun parseLoginPayload(data: JsonElement, fallbackPhone: String): SevenMaLoginPayload {
        val obj = data as? JsonObject ?: JsonObject(emptyMap())
        val userObj = obj.obj("user") ?: obj
        return SevenMaLoginPayload(
            token = obj.str("token", "access_token"),
            userId = obj.long("user_id", "id").takeIf { it > 0L } ?: userObj.long("id", "user_id"),
            phone = userObj.str("phone", "mobile").ifBlank { fallbackPhone.trim() },
            nickname = userObj.str("nickname", "name", "username"),
            schoolName = userObj.str("school_name", "schoolName"),
        )
    }

    fun parseSharedKey(data: JsonElement): SevenMaSharedKey {
        val obj = data as? JsonObject ?: JsonObject(emptyMap())
        return SevenMaSharedKey(
            sessionId = obj.str("session_id", "sessionId", "sid"),
            socketKey = obj.str("socket_key", "socketKey", "key"),
            socketUrl = obj.str("socket_url", "socketUrl", "url", "ws_url"),
        )
    }

    fun parseUserProfile(data: JsonElement, fallbackUserId: Long): SevenMaUserProfile {
        val obj = data as? JsonObject ?: JsonObject(emptyMap())
        return SevenMaUserProfile(
            userId = obj.long("id", "user_id").takeIf { it > 0L } ?: fallbackUserId,
            phone = obj.str("phone", "mobile"),
            nickname = obj.str("nickname", "name"),
            schoolId = obj.int("school_id", "schoolId"),
            schoolName = obj.str("school_name", "schoolName"),
            balance = obj.str("balance", "money").ifBlank { "0.00" },
            points = obj.int("points", "integral", "score"),
            creditScore = obj.int("credit_score", "creditScore"),
            cert1Status = obj.int("cert1_status", "cert1Status"),
            cert2Status = obj.int("cert2_status", "cert2Status"),
        )
    }

    fun parseCreditScore(data: JsonElement): Int = when (data) {
        is JsonObject -> data.int("credit_scores", "credit_score", "score", "creditScore", "total")
        is JsonPrimitive -> data.intOrNull ?: 0
        else -> 0
    }

    fun parseCarAuthority(data: JsonElement): SevenMaCarAuthority {
        val obj = data as? JsonObject ?: JsonObject(emptyMap())
        val orderObj = obj.obj("order") ?: obj.obj("cycling_order")
        val refreshSec = obj.long("refresh_interval", "refresh_time", "interval")
        val refreshMs = when {
            refreshSec <= 0L -> 10_000L
            refreshSec < 1_000L -> refreshSec * 1_000L
            else -> refreshSec
        }
        return SevenMaCarAuthority(
            code = obj.int("code"),
            message = obj.str("message", "msg", "tips"),
            unauthorizedCode = obj.int("unauthorized_code", "unauthorizedCode"),
            noticeCode = obj.int("notice_code", "noticeCode"),
            order = orderObj?.let { parseCyclingOrder(it) },
            refreshIntervalMs = refreshMs,
        )
    }

    fun parseOptionalCyclingOrder(data: JsonElement): SevenMaCyclingOrder? {
        val obj = data as? JsonObject ?: return null
        if (obj.isEmpty()) return null
        val parsed = parseCyclingOrder(obj.obj("order") ?: obj)
        return if (parsed.orderId == 0L && parsed.orderSn.isBlank() && parsed.carNumber.isBlank()) {
            null
        } else {
            parsed
        }
    }

    fun parseCyclingOrder(data: JsonElement): SevenMaCyclingOrder {
        val obj = data as? JsonObject ?: JsonObject(emptyMap())
        return parseCyclingOrder(obj.obj("order") ?: obj)
    }

    fun parseCyclingOrder(obj: JsonObject): SevenMaCyclingOrder = SevenMaCyclingOrder(
        orderId = obj.long("id", "order_id", "orderId"),
        orderSn = obj.str("order_sn", "orderSn"),
        carNumber = obj.str("car_number", "carNumber", "number"),
        carmodelId = obj.int("carmodel_id", "carmodelId"),
        lockId = obj.int("lock_id", "lockId"),
        carLockStatus = obj.int("car_lock_status", "lock_status", "carLockStatus"),
        carStartTime = obj.str("car_start_time", "start_time", "carStartTime"),
        carEndTime = obj.str("car_end_time", "end_time", "carEndTime"),
        createdAt = obj.str("created_at", "createdAt"),
        orderAmount = obj.str("order_amount", "amount", "orderAmount").ifBlank { "0.00" },
        orderState = obj.int("order_state", "orderState", "state"),
        estimatedCost = obj.str("estimated_cost", "estimatedCost", "estimated_amount").ifBlank { "0.00" },
        electricity = obj.str("electricity", "battery"),
        mileage = obj.str("mileage", "remain_mileage"),
        helmetStatus = obj.int("helmet_status", "helmetStatus"),
        isOverArea = obj.int("is_over_area", "isOverArea"),
        temporaryLock = obj.int("temporary_lock", "temporaryLock"),
        allowTemporaryLock = obj.int("allow_temporary_lock", "allowTemporaryLock"),
        backCarMode = obj.int("back_car_mode", "backCarMode"),
        actionMode = obj.int("action_mode", "actionMode"),
        showOpenCloseHelmetBtn = obj.bool(
            "show_open_close_helmet_bth",
            "show_open_close_helmet_btn",
            "showOpenCloseHelmetBtn",
        ),
        firstPrice = obj.str("cycling_price_first_price", "first_price", "firstPrice"),
        firstTime = obj.int("cycling_price_first_time", "first_time", "firstTime"),
        continuedPrice = obj.str("cycling_price_continued_price", "continued_price", "continuedPrice"),
        continuedTime = obj.int("cycling_price_continued_time", "continued_time", "continuedTime"),
        remark = obj.str("remark"),
        temporaryContent = obj.str("temporary_content", "temporaryContent"),
    )

    fun parseRidingCards(data: JsonElement): List<SevenMaRidingCard> {
        val rawItems: List<JsonElement> = if (data is JsonObject && ("carmodel2" in data || "carmodel1" in data)) {
            buildList {
                (data["carmodel2"] as? JsonArray)?.let { addAll(it) }
                (data["carmodel1"] as? JsonArray)?.let { addAll(it) }
            }
        } else {
            extractArray(data, "list", "cards", "data")
        }
        return rawItems.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val type = obj.int("type")
            val days = if (type == 1) {
                obj.intOrNull("remaining_valid_days")
                    ?: obj.intOrNull("remaining_free_days")
            } else {
                null
            }
            val times = if (type == 2) {
                obj.intOrNull("remaining_free_times")
                    ?: obj.intOrNull("total_remaining_free_times")
            } else {
                null
            }
            val isExhausted = (type == 2 && times != null && times <= 0) ||
                (type == 1 && days != null && days <= 0)
            val remainTimes = when (type) {
                1 -> if (days != null) "剩余 $days 天" else obj.str("remain_times", "remain", "surplus_times")
                2 -> if (times != null) "剩余 $times 次" else obj.str("remain_times", "remain", "surplus_times")
                else -> obj.str("remain_times", "remain", "surplus_times")
            }
            val statusText = when (obj.intOrNull("state")) {
                1 -> if (isExhausted) "已用完" else "生效中"
                2 -> "已过期"
                3 -> "已用完"
                else -> if (isExhausted) {
                    "已用完"
                } else {
                    obj.str("status_text", "type_name", "status_name", "status")
                }
            }
            SevenMaRidingCard(
                id = obj.long("id", "card_id"),
                cardCode = obj.str("code", "card_code"),
                title = obj.str("name", "title", "card_name"),
                carmodelId = obj.int("carmodel_id", "carmodelId"),
                remainTimes = remainTimes,
                expireTime = obj.str("valid_end_time", "expire_time", "end_time", "expired_at"),
                statusText = statusText,
            )
        }
    }

    fun parseOrders(data: JsonElement): List<SevenMaOrderRecord> =
        extractArray(data, "data", "list", "orders").mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            SevenMaOrderRecord(
                orderId = obj.long("id", "order_id"),
                orderSn = obj.str("order_sn", "orderSn"),
                orderType = obj.int("order_type", "orderType"),
                carNumber = obj.str("car_number", "carNumber"),
                carType = obj.int("car_type", "carmodel_id", "carType"),
                orderAmount = obj.str("order_amount", "amount", "price").ifBlank { "0.00" },
                orderState = obj.int("order_state", "state", "status"),
                paymentName = obj.str("payment_name", "pay_name", "paymentName"),
                createdAt = obj.str("created_at", "createdAt"),
                carStartTime = obj.str("car_start_time", "start_time"),
                carEndTime = obj.str("car_end_time", "end_time"),
            )
        }

    fun parseOrderPage(data: JsonElement): SevenMaOrderPage {
        val obj = data as? JsonObject
        val payload = obj?.get("data")?.takeUnless { it is JsonNull } ?: data
        val payloadObject = payload as? JsonObject
        val pagination = (obj?.get("meta") as? JsonObject)?.get("pagination") as? JsonObject
            ?: obj?.get("pagination") as? JsonObject
            ?: (payloadObject?.get("meta") as? JsonObject)?.get("pagination") as? JsonObject
            ?: payloadObject?.get("pagination") as? JsonObject
        val currentPage = pagination?.int("current_page", "currentPage", "page")
            ?: obj?.int("current_page", "currentPage", "page")
            ?: 1
        val totalPages = pagination?.int("total_pages", "totalPages", "pages")
            ?: obj?.int("total_pages", "totalPages", "pages")
            ?: 1
        return SevenMaOrderPage(
            orders = parseOrders(payload),
            currentPage = currentPage.coerceAtLeast(1),
            totalPages = totalPages.coerceAtLeast(1),
        )
    }

    fun parseCarDetail(data: JsonElement, fallbackCarNumber: String): SevenMaCarDetail {
        val obj = data as? JsonObject ?: JsonObject(emptyMap())
        return SevenMaCarDetail(
            number = obj.str("number", "car_number").ifBlank { fallbackCarNumber.trim() },
            qrcode = obj.str("qrcode", "qr_code"),
            schoolId = obj.int("school_id", "schoolId"),
            carmodelId = obj.int("carmodel_id", "carmodelId"),
            carmodelName = obj.str("carmodel_name", "carmodelName"),
            lockId = obj.int("lock_id", "lockId"),
            lockName = obj.str("lock_name", "lockName"),
            lockTitle = obj.str("lock_title", "lockTitle"),
            lockStatus = obj.int("lock_status", "lockStatus"),
            electricity = obj.str("electricity", "battery"),
            mileage = obj.str("mileage", "remain_mileage"),
            firstTime = obj.int("first_time", "firstTime"),
            firstPrice = obj.double("first_price", "firstPrice"),
            continuedTime = obj.int("continued_time", "continuedTime"),
            continuedPrice = obj.double("continued_price", "continuedPrice"),
            allowTemporaryLock = obj.bool("allow_temporary_lock", "allowTemporaryLock"),
            bluetoothUnlockSwitch = obj.int("bluetooth_unlock_switch", "bluetoothUnlockSwitch"),
            networkUnlockSwitch = obj.int("network_unlock_switch", "networkUnlockSwitch"),
            backCarMode = obj.int("back_car_mode", "backCarMode"),
            actionMode = obj.int("action_mode", "actionMode"),
            showOpenCloseHelmetBtn = obj.bool(
                "show_open_close_helmet_bth",
                "show_open_close_helmet_btn",
                "showOpenCloseHelmetBtn",
            ),
            lowPowerThreshold = obj.int("low_power", "low_power_threshold", "lowPowerThreshold"),
            remark = obj.str("remark"),
        )
    }

    fun parseSurroundingCars(
        data: JsonElement,
        convertWgs84ToGcj02: Boolean = false,
    ): List<SevenMaSurroundingCar> =
        extractArray(data, "cars", "list", "data").mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val rawLng = obj.double("longitude", "lng")
            val rawLat = obj.double("latitude", "lat")
            val hasValidCoord = rawLng in -180.0..180.0 && rawLat in -90.0..90.0 &&
                (rawLng != 0.0 || rawLat != 0.0)
            val (lng, lat) = if (convertWgs84ToGcj02 && hasValidCoord) {
                SevenMaSigner.wgs84ToGcj02(rawLng, rawLat)
            } else if (hasValidCoord) {
                rawLng to rawLat
            } else {
                0.0 to 0.0
            }
            val modelId = obj.int("carmodel_id", "carmodelId", "car_model_id", "car_type").takeIf { it > 0 } ?: 1
            SevenMaSurroundingCar(
                id = obj.long("id", "car_id"),
                number = obj.str("number", "car_number", "carNumber"),
                longitude = lng,
                latitude = lat,
                carmodelId = modelId,
                electricity = obj.str("electricity", "battery", "electric", "soc"),
                mileage = obj.str("mileage", "remain_mileage", "remainMileage", "range"),
            )
        }

    fun parsePayments(data: JsonElement): List<SevenMaPaymentMethod> =
        extractArray(data, "payments", "list", "data").mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            SevenMaPaymentMethod(
                id = obj.int("id", "payment_id"),
                name = obj.str("name", "title"),
                shortName = obj.str("short_name", "shortName"),
            )
        }

    fun parseRechargePrices(data: JsonElement): List<SevenMaRechargePrice> =
        extractArray(data, "list", "prices", "data").mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            SevenMaRechargePrice(
                id = obj.long("id"),
                title = obj.str("title", "name"),
                price = obj.str("price", "amount").ifBlank { "0.00" },
                giftAmount = obj.str("gift_amount", "give_price", "gift").ifBlank { "0.00" },
            )
        }

    fun parsePayResult(data: JsonElement, paymentId: Int): SevenMaPayResult {
        val obj = data as? JsonObject
        val payInfo = obj?.str("payinfo", "pay_info", "order_info", "cashier_url")?.takeIf { it.isNotBlank() }
        val paidDirectly = paymentId == PAYMENT_ID_BALANCE || (paymentId != PAYMENT_ID_ALIPAY && payInfo == null)
        return SevenMaPayResult(
            paymentId = paymentId,
            alipayOrderInfo = if (paymentId == PAYMENT_ID_ALIPAY) payInfo else null,
            paidDirectly = paidDirectly,
            message = obj?.str("message", "msg").orEmpty().ifBlank {
                if (paidDirectly) "余额支付成功" else "已获取支付参数"
            },
        )
    }

    fun extractMessage(data: JsonElement, fallback: String): String =
        (data as? JsonObject)?.str("message", "msg").orEmpty().ifBlank { fallback }

    fun JsonObject.str(vararg keys: String): String {
        for (key in keys) {
            val el = this[key] ?: continue
            if (el is JsonPrimitive && el !is JsonNull) {
                val value = el.contentOrNull?.trim()
                if (!value.isNullOrEmpty() && !value.equals("null", ignoreCase = true)) {
                    return value
                }
            }
        }
        return ""
    }

    fun JsonObject.intOrNull(key: String): Int? {
        val el = this[key] as? JsonPrimitive ?: return null
        return el.intOrNull ?: el.contentOrNull?.trim()?.toIntOrNull()
    }

    private fun extractArray(data: JsonElement, vararg keys: String): List<JsonElement> = when (data) {
        is JsonArray -> data
        is JsonObject -> keys.firstNotNullOfOrNull { k -> data[k] as? JsonArray } ?: emptyList()
        else -> emptyList()
    }

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.int(vararg keys: String): Int {
        for (key in keys) {
            intOrNull(key)?.let { return it }
        }
        return 0
    }

    private fun JsonObject.long(vararg keys: String): Long {
        for (key in keys) {
            val el = this[key] as? JsonPrimitive ?: continue
            el.longOrNull?.let { return it }
            el.contentOrNull?.trim()?.toLongOrNull()?.let { return it }
        }
        return 0L
    }

    private fun JsonObject.double(vararg keys: String): Double {
        for (key in keys) {
            val el = this[key] as? JsonPrimitive ?: continue
            el.doubleOrNull?.let { return it }
            el.contentOrNull?.trim()?.toDoubleOrNull()?.let { return it }
        }
        return 0.0
    }

    private fun JsonObject.bool(vararg keys: String): Boolean {
        for (key in keys) {
            val el = this[key] as? JsonPrimitive ?: continue
            el.booleanOrNull?.let { return it }
            val text = el.contentOrNull?.trim()?.lowercase()
            if (text == "1" || text == "true") return true
            if (text == "0" || text == "false") return false
        }
        return false
    }
}
