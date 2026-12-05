package com.wild0408.nanxinshiguang.data.api.icard

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.engine.cio.endpoint
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.Url
import io.ktor.http.contentType
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.security.cert.X509Certificate
import java.util.Locale
import javax.net.ssl.X509TrustManager
import kotlin.math.roundToLong

/**
 * Token 失效或未授权异常，供 Repository 触发一次静默 CAS 刷新重试。
 */
class IcardUnauthorizedException(message: String) : Exception(message)

/**
 * 南信大校园一卡通 REST 客户端（完全独立于现有 `ElectricityApi`）。
 * 覆盖：卡包查询、账单流水、消费统计、挂失/解挂、限额修改、安全键盘、银行卡/微信/支付宝原生充值。
 */
class CampusCardApi(
    private val client: HttpClient,
    private val noRedirectClient: HttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    companion object {
        const val BASE = "https://icard.nuist.edu.cn"
        const val RECHARGE_FEE_ITEM_ID = "488"
        const val ELECTRICITY_FEE_ITEM_ID = "448"
        private const val PAY_REDIRECT_URL = "$BASE/payment/result"
    }

    private fun HttpRequestBuilder.applyIcardHeaders(token: String) {
        header("synjones-auth", "bearer $token")
        header("synaccesssource", "pc")
        header("Origin", BASE)
        header("Referer", "$BASE/campus-card-pc/")
        // 避免 Ktor CIO 复用 icard 反代网关已半关闭的 Keep-Alive 连接触发 EOFException 或长卡顿
        header(HttpHeaders.Connection, "close")
    }

    private suspend fun parseJsonResponse(response: HttpResponse): JsonObject {
        val status = response.status.value
        val raw = response.bodyAsText()
        if (status == 401) {
            throw IcardUnauthorizedException("一卡通登录态已过期")
        }
        val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
            ?: error("一卡通接口返回格式异常 (HTTP $status)")
        val code = obj["code"]?.jsonPrimitive?.intOrNull
        if (code == 401 || code == 4011 || code == 4030) {
            throw IcardUnauthorizedException(obj.stringField("msg", "message") ?: "一卡通登录态已过期")
        }
        return obj
    }

    // ==================== 1. 卡包与账户 ====================

    suspend fun getCampusCards(token: String): List<CampusCardAccount> {
        val resp = client.get("$BASE/berserker-app/ykt/tsm/getCampusCards") {
            applyIcardHeaders(token)
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) {
            error(obj.stringField("msg", "message") ?: "获取校园卡列表失败")
        }
        val dataObj = obj["data"] as? JsonObject ?: return emptyList()
        val cards = dataObj["card"] as? JsonArray ?: return emptyList()
        return cards.mapNotNull { parseCardAccount(it as? JsonObject ?: return@mapNotNull null) }
    }

    suspend fun queryCardDetail(token: String, account: String): CampusCardAccount? {
        val resp = client.get("$BASE/berserker-app/ykt/tsm/queryCard") {
            applyIcardHeaders(token)
            parameter("account", account)
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) {
            error(obj.stringField("msg", "message") ?: "获取校园卡详情失败")
        }
        val dataObj = obj["data"] as? JsonObject ?: return null
        val cards = dataObj["card"] as? JsonArray ?: return null
        return cards.firstOrNull()?.let { parseCardAccount(it as? JsonObject ?: return null) }
    }

    // ==================== 2. 账单流水与统计 ====================

    suspend fun getTurnoverTypes(token: String): List<CampusCardTurnoverType> {
        val resp = client.get("$BASE/berserker-search/search/turnoverType") {
            applyIcardHeaders(token)
        }
        val obj = parseJsonResponse(resp)
        check(obj.intField("code") == 200) { "Unable to load transaction types" }
        val arr = obj["data"] as? JsonArray ?: error("Missing transaction types")
        return arr.mapNotNull { elem ->
            val item = elem as? JsonObject ?: return@mapNotNull null
            val id = item.stringField("id") ?: return@mapNotNull null
            val name = item.stringField("name") ?: return@mapNotNull null
            CampusCardTurnoverType(id = id, name = name)
        }
    }

    suspend fun getBillList(
        token: String,
        current: Int = 1,
        size: Int = 20,
        account: String? = null,
        timeFrom: String? = null,
        timeTo: String? = null,
        turnoverType: String? = null,
        searchKeyword: String? = null,
    ): CampusCardBillPage {
        val resp = client.get("$BASE/berserker-search/search/personal/turnover") {
            applyIcardHeaders(token)
            parameter("current", current)
            parameter("size", size)
            if (!account.isNullOrBlank()) parameter("account", account)
            if (!timeFrom.isNullOrBlank()) parameter("timeFrom", timeFrom)
            if (!timeTo.isNullOrBlank()) parameter("timeTo", timeTo)
            if (!turnoverType.isNullOrBlank()) parameter("turnoverType", turnoverType)
            if (!searchKeyword.isNullOrBlank()) {
                parameter("info", searchKeyword)
            }
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) {
            error(obj.stringField("msg", "message") ?: "获取账单流水失败")
        }
        val dataObj = obj["data"] as? JsonObject ?: return CampusCardBillPage(0, emptyList())
        val total = dataObj.intField("total") ?: 0
        val records = (dataObj["records"] as? JsonArray)?.mapNotNull { elem ->
            parseBillItem(elem as? JsonObject ?: return@mapNotNull null)
        } ?: emptyList()
        return CampusCardBillPage(total = total, records = records)
    }

    suspend fun getTurnoverCount(
        token: String,
        timeFrom: String? = null,
        timeTo: String? = null,
        turnoverType: String? = null,
    ): CampusCardTurnoverCount {
        val resp = client.get("$BASE/berserker-search/statistics/turnover/count") {
            applyIcardHeaders(token)
            if (!timeFrom.isNullOrBlank()) parameter("timeFrom", timeFrom)
            if (!timeTo.isNullOrBlank()) parameter("timeTo", timeTo)
            if (!turnoverType.isNullOrBlank()) parameter("turnoverType", turnoverType)
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) return CampusCardTurnoverCount(0L, 0L)
        val dataObj = obj["data"] as? JsonObject ?: return CampusCardTurnoverCount(0L, 0L)
        return CampusCardTurnoverCount(
            expensesFen = dataObj.longField("expenses") ?: 0L,
            incomeFen = dataObj.longField("income") ?: 0L,
        )
    }

    /**
     * 按日（月视图）或按月（年视图）拉取支出/收入趋势序列。
     * @param dateStr 月视图 `yyyy-MM`，年视图 `yyyy`
     * @param isYearly true=年统计(按月汇总)，false=月统计(按日汇总)
     */
    suspend fun getTurnoverTrend(
        token: String,
        dateStr: String,
        isYearly: Boolean,
    ): List<CampusCardTrendPoint> {
        val dateType = if (isYearly) "year" else "month"
        val statType = if (isYearly) "month" else "day"

        suspend fun fetchSeries(type: Int): Map<String, Double> {
            val resp = client.get("$BASE/berserker-search/statistics/turnover/sum/user") {
                applyIcardHeaders(token)
                parameter("dateStr", dateStr)
                parameter("dateType", dateType)
                parameter("statisticsDateStr", statType)
                parameter("type", type)
            }
            val obj = parseJsonResponse(resp)
            if (obj.intField("code") != 200) return emptyMap()
            val dataObj = obj["data"] as? JsonObject ?: return emptyMap()
            return dataObj.entries.associate { (k, v) ->
                k to ((v.jsonPrimitive.doubleOrNull ?: 0.0) / 100.0)
            }
        }

        val (expenseMap, incomeMap) = coroutineScope {
            val expenseDeferred = async { fetchSeries(2) }
            val incomeDeferred = async { fetchSeries(1) }
            expenseDeferred.await() to incomeDeferred.await()
        }
        val allKeys = (expenseMap.keys + incomeMap.keys).sorted()
        return allKeys.map { key ->
            val label = when {
                isYearly && key.length >= 7 -> key.substring(5, 7) + "月"
                !isYearly && key.length >= 10 -> key.substring(8, 10)
                else -> key
            }
            CampusCardTrendPoint(
                dateKey = key,
                label = label,
                expenseYuan = expenseMap[key] ?: 0.0,
                incomeYuan = incomeMap[key] ?: 0.0,
            )
        }
    }

    suspend fun getTurnoverCategoryStats(
        token: String,
        timeFrom: String,
        timeTo: String,
        type: Int = 2, // 2=支出, 1=收入
    ): List<CampusCardCategoryStat> {
        val resp = client.get("$BASE/berserker-search/statistics/turnover") {
            applyIcardHeaders(token)
            parameter("type", type)
            parameter("timeFrom", timeFrom)
            parameter("timeTo", timeTo)
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) return emptyList()
        val arr = obj["data"] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { elem ->
            val item = elem as? JsonObject ?: return@mapNotNull null
            val amountFen = item.doubleField("amount") ?: 0.0
            if (amountFen <= 0.0) return@mapNotNull null
            CampusCardCategoryStat(
                typeId = item.stringField("typeId").orEmpty(),
                name = item.stringField("turnoverType") ?: item.stringField("nameEn") ?: "其他",
                amountYuan = amountFen / 100.0,
            )
        }.sortedByDescending { it.amountYuan }
    }

    // ==================== 3. 安全键盘 & 卡片操作 ====================

    suspend fun getSecureNumberKeyboard(token: String? = null): SecureNumberKeyboard {
        val resp = client.get("$BASE/berserker-secure/keyboard") {
            if (!token.isNullOrBlank()) applyIcardHeaders(token) else header("synaccesssource", "pc")
            parameter("type", "Number")
            parameter("order", "1")
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) {
            error(obj.stringField("msg", "message") ?: "获取安全键盘失败")
        }
        val dataObj = obj["data"] as? JsonObject ?: error("安全键盘数据为空")
        val uuid = dataObj.stringField("uuid") ?: error("安全键盘缺少 uuid")
        val mapping = dataObj.stringField("numberKeyboard") ?: error("安全键盘缺少映射表")
        val images = (dataObj["numberKeyboardImage"] as? JsonArray)
            ?.mapNotNull { it.jsonPrimitive.contentOrNull }
            ?: error("安全键盘缺少键位图片")
        return SecureNumberKeyboard(uuid = uuid, mapping = mapping, keyImagesBase64 = images)
    }

    suspend fun lostCard(token: String, account: String): String {
        val resp = client.post("$BASE/berserker-app/ykt/tsm/lostCard") {
            applyIcardHeaders(token)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("account", account) }.toString())
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) {
            error(obj.stringField("msg", "message") ?: "挂失失败")
        }
        val dataObj = obj["data"] as? JsonObject
        val retCode = dataObj?.stringField("retcode")
        val errMsg = dataObj?.stringField("errmsg") ?: obj.stringField("msg") ?: "挂失成功"
        if (retCode != null && retCode != "0") error(errMsg)
        return errMsg
    }

    suspend fun unlostCard(
        token: String,
        account: String,
        encodedPassword: String?,
    ): String {
        val body = buildJsonObject {
            put("account", account)
            if (!encodedPassword.isNullOrBlank()) {
                put("pwd", encodedPassword)
                put("pwdType", 1)
            }
        }
        val resp = client.post("$BASE/berserker-app/ykt/tsm/unlostCard") {
            applyIcardHeaders(token)
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) {
            error(obj.stringField("msg", "message") ?: "解挂失败")
        }
        val dataObj = obj["data"] as? JsonObject
        val retCode = dataObj?.stringField("retcode")
        val errMsg = dataObj?.stringField("errmsg") ?: obj.stringField("msg") ?: "解挂成功"
        if (retCode != null && retCode != "0") error(errMsg)
        return errMsg
    }

    suspend fun modifyPayLimit(
        token: String,
        account: String,
        accType: String,
        dayCostLimitYuan: Double,
        singleLimitYuan: Double,
        nonPwdLimitYuan: Double,
    ): String {
        val body = buildJsonObject {
            put("account", account)
            put("acctype", accType)
            put("daycostlimit", yuanToFen(dayCostLimitYuan))
            put("singlelimit", yuanToFen(singleLimitYuan))
            put("nonpwdlimit", yuanToFen(nonPwdLimitYuan))
        }
        val resp = client.post("$BASE/berserker-app/ykt/tsm/payLimiteModify") {
            applyIcardHeaders(token)
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) {
            error(obj.stringField("msg", "message") ?: "修改限额失败")
        }
        val dataObj = obj["data"] as? JsonObject
        val retCode = dataObj?.stringField("retcode")
        val errMsg = dataObj?.stringField("errmsg") ?: obj.stringField("msg") ?: "修改限额成功"
        if (retCode != null && retCode != "0") error(errMsg)
        return errMsg
    }

    // ==================== 4. 原生校园卡充值 ====================

    suspend fun getRechargeFeeConfig(
        token: String,
        feeItemId: String = RECHARGE_FEE_ITEM_ID,
    ): RechargeFeeConfig {
        val resp = client.get("$BASE/charge/feeitem/singleFeeitem") {
            applyIcardHeaders(token)
            parameter("feeitemid", feeItemId)
        }
        val obj = parseJsonResponse(resp)
        val fee = obj["feeitem"] as? JsonObject
        val layout = fee?.stringField("layout")
            ?.split(",")
            ?.mapNotNull { it.trim().toDoubleOrNull() }
            ?.filter { it > 0.0 }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(10.0, 50.0, 100.0)
        val flag = fee?.stringField("flag").orEmpty()
        val flag7 = flag.getOrNull(7)
        val viewFlag = obj.stringField("view") ?: "choose"
        return RechargeFeeConfig(
            feeItemId = feeItemId,
            viewFlag = viewFlag,
            quickAmounts = layout,
            minAmount = fee?.doubleField("retain_money"),
            maxAmount = fee?.doubleField("maxmoney"),
            onlyInt = flag7 == '2',
            allowCustomInput = flag7 != '1',
        )
    }

    // ==================== 4.5 原生电费充值（复用同一收银台，零干涉 ElectricityApi） ====================

    suspend fun getElectricityLocations(
        token: String,
        level: Int,
        campusId: String? = null,
        buildingId: String? = null,
        feeItemId: String = ELECTRICITY_FEE_ITEM_ID,
    ): List<ElecLocationOption> {
        val resp = client.submitForm(
            url = "$BASE/charge/feeitem/getThirdData",
            formParameters = Parameters.build {
                append("type", "select")
                append("level", level.toString())
                append("feeitemid", feeItemId)
                if (!campusId.isNullOrBlank()) append("xiaoqu_id", campusId)
                if (!buildingId.isNullOrBlank()) append("loudong_id", buildingId)
            },
        ) {
            contentType(ContentType.Application.FormUrlEncoded)
            applyIcardHeaders(token)
            header("Referer", "$BASE/charge-pc/")
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) {
            error(obj.stringField("msg", "message") ?: "宿舍位置加载失败")
        }
        val mapObj = obj["map"] as? JsonObject ?: return emptyList()
        val arr = mapObj["data"] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { elem ->
            val item = elem as? JsonObject ?: return@mapNotNull null
            val name = item.stringField("name") ?: return@mapNotNull null
            val value = item.stringField("value") ?: return@mapNotNull null
            ElecLocationOption(name = name, value = value)
        }
    }

    suspend fun getElectricityRoomThirdData(
        token: String,
        campusId: String,
        buildingId: String,
        roomId: String,
        customInfo: String,
        feeItemId: String = ELECTRICITY_FEE_ITEM_ID,
    ): ElecRoomThirdData {
        val resp = client.submitForm(
            url = "$BASE/charge/feeitem/getThirdData",
            formParameters = Parameters.build {
                append("type", "IEC")
                append("level", "3")
                append("feeitemid", feeItemId)
                append("xiaoqu_id", campusId)
                append("loudong_id", buildingId)
                append("room_id", roomId)
            },
        ) {
            contentType(ContentType.Application.FormUrlEncoded)
            applyIcardHeaders(token)
            header("Referer", "$BASE/charge-pc/")
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) {
            error(obj.stringField("msg", "message") ?: "宿舍电控信息查询失败")
        }
        return parseElectricityRoomThirdData(obj, customInfo)
    }

    suspend fun createElectricityOrder(
        token: String,
        amountYuan: Double,
        thirdPartyJson: String,
        viewFlag: String = "choose",
        feeItemId: String = ELECTRICITY_FEE_ITEM_ID,
    ): String {
        val amountStr = formatAmountYuan(amountYuan)
        val signed = IcardRequestSigner.signParams(
            mapOf(
                "feeitemid" to feeItemId,
                "appid" to IcardRequestSigner.DEFAULT_APP_ID,
                "tranamt" to amountStr,
                "source" to "pc",
                "synjones-auth" to "bearer $token",
                "synAccessSource" to "pc",
                "flag" to viewFlag,
                "third_party" to thirdPartyJson,
            ),
        )
        val resp = noRedirectClient.submitForm(
            url = "$BASE/charge/order/thirdOrder",
            formParameters = Parameters.build {
                signed.forEach { (k, v) -> append(k, v) }
            },
        ) {
            contentType(ContentType.Application.FormUrlEncoded)
            applyIcardHeaders(token)
            header("Referer", "$BASE/charge-pc/")
        }

        val location = resp.headers[HttpHeaders.Location]
        if (!location.isNullOrBlank()) {
            extractOrderIdFromUrl(location)?.let { return it }
        }
        val body = resp.bodyAsText()
        extractOrderIdFromText(body)?.let { return it }
        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
        error(obj?.stringField("msg", "message") ?: "生成电费订单失败 (HTTP ${resp.status.value})")
    }

    /**
     * 第一步：生成充值订单，解析 302 Location（或 JSON 响应）拿到 `orderid`。
     */
    suspend fun createRechargeOrder(
        token: String,
        targetAccountId: String,
        amountYuan: Double,
        feeItemId: String = RECHARGE_FEE_ITEM_ID,
    ): String {
        val amountStr = formatAmountYuan(amountYuan)
        val signed = IcardRequestSigner.signParams(
            mapOf(
                "feeitemid" to feeItemId,
                "appid" to IcardRequestSigner.DEFAULT_APP_ID,
                "tranamt" to amountStr,
                "source" to "pc",
                "synjones-auth" to "bearer $token",
                "yktcard" to targetAccountId,
                "synAccessSource" to "pc",
            ),
        )
        val resp = noRedirectClient.submitForm(
            url = "$BASE/charge/order/thirdOrder",
            formParameters = Parameters.build {
                signed.forEach { (k, v) -> append(k, v) }
            },
        ) {
            contentType(ContentType.Application.FormUrlEncoded)
            applyIcardHeaders(token)
        }

        val location = resp.headers[HttpHeaders.Location]
        if (!location.isNullOrBlank()) {
            val extracted = extractOrderIdFromUrl(location)
            if (extracted != null) return extracted
        }

        val body = resp.bodyAsText()
        // 某些情况下后端返回 HTML 自动跳转或 JSON
        extractOrderIdFromText(body)?.let { return it }

        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
        val msg = obj?.stringField("msg", "message")
        error(msg ?: "生成充值订单失败 (HTTP ${resp.status.value})")
    }

    /**
     * 第二步：查询订单信息与可用支付方式（银行卡直充 / 微信扫码 / 支付宝扫码等）。
     */
    suspend fun getCashierPayInfo(token: String, orderId: String): CashierOrderInfo {
        val resp = client.get("$BASE/charge/pay/getpayinfo") {
            applyIcardHeaders(token)
            header("Referer", "$BASE/payment-pc/")
            parameter("orderid", orderId)
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) {
            error(obj.stringField("msg", "message") ?: "获取收银台信息失败")
        }
        return parseCashierOrderInfo(obj, orderId, json)
    }

    /**
     * 第三步（前置）：对于 `ACCOUNT / ACCOUNTTSM / CARD / CARDTSM`（电子账户/校园卡余额扣款），
     * 按官网 `/payment-pc/` 协议先调用 `paystep=2` 拿到扣款账号 `accountno` 与子账户类型 `ccctype`。
     */
    suspend fun fetchCashierDeductAccount(
        token: String,
        orderId: String,
        method: CashierPayMethod,
    ): Pair<String?, String?> {
        suspend fun postStep2(extra: Map<String, String> = emptyMap()): JsonObject {
            val raw = LinkedHashMap<String, String>()
            raw["paytypeid"] = method.payId
            raw["paytype"] = method.code
            raw["paystep"] = "2"
            raw["orderid"] = orderId
            raw.putAll(extra)
            val signed = IcardRequestSigner.signParams(raw)
            val resp = client.submitForm(
                url = "$BASE/blade-pay/pay",
                formParameters = Parameters.build {
                    signed.forEach { (k, v) -> append(k, v) }
                },
            ) {
                contentType(ContentType.Application.FormUrlEncoded)
                applyIcardHeaders(token)
                header("Referer", "$BASE/payment-pc/")
            }
            return parseJsonResponse(resp)
        }

        var accountNo: String? = null
        if (method.chooseAccount || method.baseCode.equals("CARD", true) || method.baseCode.equals("CARDTSM", true)) {
            val obj = postStep2()
            if (obj.intField("code") == 200) {
                val dataElem = obj["data"]
                accountNo = when (dataElem) {
                    is JsonArray -> dataElem.firstOrNull()?.jsonPrimitive?.contentOrNull
                    is JsonObject -> (dataElem["accountData"] as? JsonArray)
                        ?.firstOrNull()?.jsonPrimitive?.contentOrNull
                        ?: dataElem.stringField("accountno")
                    else -> null
                }
            }
        }

        var cccType: String? = null
        if (method.isAccountPay) {
            val extra = if (!accountNo.isNullOrBlank()) mapOf("accountno" to accountNo) else emptyMap()
            val obj = postStep2(extra)
            if (obj.intField("code") == 200) {
                val dataObj = obj["data"] as? JsonObject
                if (accountNo.isNullOrBlank()) {
                    accountNo = dataObj?.stringField("accountno")
                }
                cccType = (dataObj?.get("ccctype") as? JsonArray)
                    ?.firstOrNull()?.let { (it as? JsonObject)?.stringField("ccctype") }
            }
        }
        return accountNo to cccType
    }

    /**
     * 第三步：提交支付。
     * - 银行卡直充（无需跳转）：直接返回 `DirectSuccess`（若未绑卡则返回 `BankCardNotBound`）；
     * - 电子账户/校园卡余额扣款：带 `accountno`/`ccctype`/`password` 直接扣款成功；
     * - 微信/支付宝：返回 `QrCodeRequired(qrCodeUrl)` 供原生绘制二维码 + 轮询到账。
     */
    suspend fun submitCashierPay(
        token: String,
        orderId: String,
        method: CashierPayMethod,
        encodedPassword: String? = null,
        accountNo: String? = null,
        cccType: String? = null,
    ): CashierPayResult {
        val raw = LinkedHashMap<String, String>()
        raw["paytypeid"] = method.payId
        raw["paytype"] = method.code
        raw["paystep"] = "2"
        raw["orderid"] = orderId
        raw["redirect_url"] = PAY_REDIRECT_URL
        if (!accountNo.isNullOrBlank()) {
            raw["accountno"] = accountNo
        }
        if (!cccType.isNullOrBlank()) {
            raw["ccctype"] = cccType
        }
        if (!encodedPassword.isNullOrBlank()) {
            raw["password"] = encodedPassword
            raw["pwdType"] = "1"
        }

        val signed = IcardRequestSigner.signParams(raw)
        val resp = client.submitForm(
            url = "$BASE/blade-pay/pay",
            formParameters = Parameters.build {
                signed.forEach { (k, v) -> append(k, v) }
            },
        ) {
            contentType(ContentType.Application.FormUrlEncoded)
            applyIcardHeaders(token)
            header("Referer", "$BASE/payment-pc/")
        }

        val obj = parseJsonResponse(resp)
        return parseCashierPayResult(obj, orderId, method)
    }

    /**
     * 第四步：查询订单支付结果（用于微信/支付宝扫码轮询与银行卡直充最终确认）。
     */
    suspend fun queryOrderStatus(
        token: String,
        orderId: String,
        payId: String? = null,
    ): CashierOrderStatus? {
        val resp = client.get("$BASE/charge/order/personal_data") {
            applyIcardHeaders(token)
            header("Referer", "$BASE/payment-pc/")
            parameter("orderid", orderId)
            if (!payId.isNullOrBlank()) parameter("payid", payId)
        }
        val obj = parseJsonResponse(resp)
        if (obj.intField("code") != 200) return null
        val list = obj["orderList"] as? JsonArray ?: return null
        val first = list.firstOrNull() as? JsonObject ?: return null
        return CashierOrderStatus(
            orderId = first.stringField("orderid") ?: orderId,
            status = first.intField("status") ?: 0,
            actualAmtYuan = first.doubleField("actulamt") ?: first.doubleField("tranamt") ?: 0.0,
            successDate = first.stringField("successdate").orEmpty(),
            detail = first.stringField("abstracts").orEmpty(),
        )
    }

    suspend fun deleteOrder(token: String, orderId: String): Boolean {
        return runCatching {
            val resp = client.post("$BASE/charge/order/deleteOrder") {
                applyIcardHeaders(token)
                header("Referer", "$BASE/payment-pc/")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("orderid", orderId) }.toString())
            }
            val obj = parseJsonResponse(resp)
            obj.intField("code") == 200
        }.getOrDefault(false)
    }

    // ==================== 解析辅助 ====================

    internal fun parseCardAccount(obj: JsonObject): CampusCardAccount? = parseCampusCardAccount(obj)

    internal fun parseBillItem(obj: JsonObject): CampusCardBillItem? = parseCampusCardBillItem(obj)
}

internal fun yuanToFen(yuan: Double): Long = (yuan * 100.0).roundToLong()

internal fun formatAmountYuan(yuan: Double): String {
    val fen = yuanToFen(yuan)
    return if (fen % 100L == 0L) {
        (fen / 100L).toString()
    } else {
        String.format(Locale.US, "%.2f", fen / 100.0)
    }
}

internal fun parseCampusCardAccount(obj: JsonObject): CampusCardAccount? {
    val account = obj.stringField("account") ?: return null
    val subAccs = (obj["accinfo"] as? JsonArray)?.mapNotNull { elem ->
        val sub = elem as? JsonObject ?: return@mapNotNull null
        CampusCardSubAccount(
            type = sub.stringField("type") ?: return@mapNotNull null,
            name = sub.stringField("name") ?: "电子账户",
            balanceFen = sub.longField("balance") ?: 0L,
            dayCostAmtFen = sub.longField("daycostamt") ?: 0L,
            dayCostLimitFen = sub.longField("daycostlimit") ?: 0L,
            singleLimitFen = sub.longField("singlelimit") ?: 0L,
            nonPwdLimitFen = sub.longField("nonpwdlimit") ?: 0L,
        )
    } ?: emptyList()

    return CampusCardAccount(
        account = account,
        cardName = obj.stringField("cardname") ?: "校园卡",
        dbBalanceFen = obj.longField("db_balance") ?: 0L,
        unsettleAmountFen = obj.longField("unsettle_amount") ?: 0L,
        elecAccAmtFen = obj.longField("elec_accamt") ?: 0L,
        lostFlag = obj.intField("lostflag") ?: 0,
        freezeFlag = obj.intField("freezeflag") ?: 0,
        accStatus = obj.intField("acc_status") ?: 0,
        bankAcc = obj.stringField("bankacc").orEmpty(),
        phone = obj.stringField("phone").orEmpty(),
        createDate = formatCompactDate(obj.stringField("createdate").orEmpty()),
        subAccounts = subAccs,
    )
}

internal fun parseCampusCardBillItem(obj: JsonObject): CampusCardBillItem? {
    val orderId = obj.stringField("orderId") ?: obj.stringField("id") ?: return null
    return CampusCardBillItem(
        orderId = orderId,
        resume = obj.stringField("resume") ?: obj.stringField("tranname") ?: "校园卡交易",
        tranAmtFen = obj.longField("tranamt") ?: 0L,
        isIncome = obj.stringField("typeFrom") == "1",
        payName = obj.stringField("payName").orEmpty(),
        jnDateTime = obj.stringField("jndatetimeStr").orEmpty(),
        effectDate = obj.stringField("effectdateStr").orEmpty(),
        remark = obj.stringField("remark").orEmpty(),
        fromAccount = obj.stringField("fromAccount").orEmpty(),
        toAccount = obj.stringField("toAccount").orEmpty(),
        posCode = obj.stringField("posCode").orEmpty(),
        cardBalanceFen = obj.longField("ebagamt") ?: obj.longField("cardBalance"),
    )
}

internal fun parseElectricityRoomThirdData(
    obj: JsonObject,
    customInfo: String,
): ElecRoomThirdData {
    val mapObj = obj["map"] as? JsonObject ?: error("电控信息为空")
    val dataObj = mapObj["data"] as? JsonObject
        ?: error(mapObj.stringField("tipinfo") ?: "未查询到该宿舍电控信息")
    val showObj = mapObj["showData"] as? JsonObject
    val showPairs = showObj?.entries?.mapNotNull { (k, v) ->
        val text = (v as? JsonPrimitive)?.contentOrNull?.trim()
        if (!text.isNullOrEmpty()) k to text else null
    } ?: emptyList()
    val balanceText = showPairs.firstOrNull { (k, _) ->
        k.contains("剩余") && k.contains("电量")
    }?.second

    val mergedThirdParty = buildJsonObject {
        dataObj.forEach { (k, v) -> put(k, v) }
        if (customInfo.isNotBlank()) put("myCustomInfo", customInfo)
    }
    return ElecRoomThirdData(
        thirdPartyJson = mergedThirdParty.toString(),
        balanceText = balanceText,
        showPairs = showPairs,
    )
}

internal fun parseCashierOrderInfo(
    obj: JsonObject,
    fallbackOrderId: String,
    json: Json = Json { ignoreUnknownKeys = true; isLenient = true },
): CashierOrderInfo {
    val orderObj = obj["order"] as? JsonObject ?: error("订单信息缺失")
    val payListArr = obj["payList"] as? JsonArray ?: JsonArray(emptyList())
    val feeNames = (orderObj["feeitemlist"] as? JsonArray)
        ?.mapNotNull { (it as? JsonObject)?.stringField("name") }
        ?.distinct()
        ?.reversed()
        ?.joinToString("，")
        ?.takeIf { it.isNotBlank() }
        ?: "校园卡充值"

    val methods = payListArr.mapNotNull { elem ->
        val m = elem as? JsonObject ?: return@mapNotNull null
        val payId = m.stringField("payid") ?: return@mapNotNull null
        val code = m.stringField("code") ?: return@mapNotNull null
        val baseCode = code.substringBefore('-')
        val name = m.stringField("name") ?: code
        val feeHint = parseHandlingFeeHint(m.stringField("expand_data"), m.stringField("noticurl"), json)
        CashierPayMethod(
            payId = payId,
            code = code,
            baseCode = baseCode,
            name = name,
            noPassword = (m.intField("nopassword") ?: 1) == 1,
            chooseAccount = (m.stringField("chooseAccount") == "true"),
            feeHint = feeHint,
        )
    }

    val thirdParty = orderObj.stringField("third_party").orEmpty()
    return CashierOrderInfo(
        orderId = orderObj.stringField("orderid") ?: fallbackOrderId,
        feeItemId = orderObj.stringField("feeitemid").orEmpty(),
        title = feeNames,
        tranAmtYuan = orderObj.doubleField("tranamt") ?: 0.0,
        status = orderObj.intField("status") ?: 0,
        commitDate = orderObj.stringField("commitdate").orEmpty(),
        targetAccount = thirdParty.substringBefore('-'),
        payMethods = methods,
    )
}

internal fun parseCashierPayResult(
    obj: JsonObject,
    orderId: String,
    method: CashierPayMethod,
): CashierPayResult {
    val code = obj.intField("code")
    val msg = obj.stringField("msg", "message").orEmpty()

    if (code == 60035) {
        return CashierPayResult.BankCardNotBound(
            msg.ifBlank { "校园卡尚未绑定银行卡，请切换微信/支付宝或先绑定农行卡" },
        )
    }
    if (code != 200) {
        return CashierPayResult.Failure(msg.ifBlank { "发起支付失败 (code=$code)" })
    }

    val dataObj = obj["data"] as? JsonObject
    val qrCodeUrl = dataObj?.stringField("qrCodeUrl")?.takeIf { it.isNotBlank() }
    if (qrCodeUrl != null) {
        return CashierPayResult.QrCodeRequired(
            orderId = orderId,
            payId = method.payId,
            payMethodName = method.name,
            qrCodeUrl = qrCodeUrl,
        )
    }

    val extUrl = (dataObj?.stringField("qrFormUrl") ?: dataObj?.stringField("webUrl"))
        ?.takeIf { it.isNotBlank() }
    if (extUrl != null) {
        return CashierPayResult.ExternalUrl(
            orderId = orderId,
            payId = method.payId,
            url = extUrl,
        )
    }

    return CashierPayResult.DirectSuccess(
        orderId = orderId,
        payId = method.payId,
        message = msg.ifBlank { "支付已提交" },
    )
}

private fun parseHandlingFeeHint(
    expandData: String?,
    noticeUrl: String?,
    json: Json,
): String? {
    for (raw in listOfNotNull(expandData, noticeUrl)) {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) continue
        val fees = runCatching {
            json.parseToJsonElement(trimmed).jsonObject.stringField("handlingFees")
        }.getOrNull()
        if (!fees.isNullOrBlank()) return "费率 $fees"
    }
    return null
}

private fun formatCompactDate(raw: String): String {
    val digits = raw.filter(Char::isDigit)
    return if (digits.length >= 8) {
        "${digits.substring(0, 4)}-${digits.substring(4, 6)}-${digits.substring(6, 8)}"
    } else {
        raw
    }
}

internal fun extractOrderIdFromUrl(url: String): String? {
    runCatching {
        val parsed = Url(url)
        parsed.parameters["orderid"]?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        parsed.parameters["orderId"]?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    }
    return ORDER_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
}

internal fun extractOrderIdFromText(text: String): String? =
    ORDER_ID_REGEX.find(text)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
        ?: ORDER_ID_JSON_REGEX.find(text)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }

private val ORDER_ID_REGEX = Regex("""[?&#](?:orderid|orderId)=([A-Za-z0-9_-]{6,64})""")
private val ORDER_ID_JSON_REGEX = Regex(""""(?:orderid|orderId)"\s*:\s*"([A-Za-z0-9_-]{6,64})"""")

private fun JsonObject.stringField(vararg keys: String): String? {
    for (key in keys) {
        val elem: JsonElement = this[key] ?: continue
        val prim = elem as? JsonPrimitive ?: continue
        val value = prim.contentOrNull?.trim()
        if (!value.isNullOrEmpty() && !value.equals("null", ignoreCase = true)) {
            return value
        }
    }
    return null
}

private fun JsonObject.intField(key: String): Int? =
    (this[key] as? JsonPrimitive)?.let { it.intOrNull ?: it.contentOrNull?.toIntOrNull() }

private fun JsonObject.longField(key: String): Long? =
    (this[key] as? JsonPrimitive)?.let { it.longOrNull ?: it.doubleOrNull?.toLong() ?: it.contentOrNull?.toLongOrNull() }

private fun JsonObject.doubleField(key: String): Double? =
    (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }

private val icardTrustAll = object : X509TrustManager {
    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
}

fun createCampusCardApi(): CampusCardApi {
    val standardClient = HttpClient(CIO) {
        install(HttpTimeout) {
            requestTimeoutMillis = 12_000
            connectTimeoutMillis = 8_000
            socketTimeoutMillis = 12_000
        }
        engine {
            endpoint {
                keepAliveTime = 1_000
                connectAttempts = 2
            }
            https { trustManager = icardTrustAll }
        }
    }
    // 复用同一 CIO 引擎，避免创建两套独立的连接池与线程池
    val noRedirectClient = standardClient.config {
        followRedirects = false
    }
    return CampusCardApi(standardClient, noRedirectClient)
}
