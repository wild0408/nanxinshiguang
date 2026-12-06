package com.wild0408.nanxinshiguang.feature.booking.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * 南信大 `appBookGeneral` 接口响应解析器（纯 Kotlin，便于离线单元测试）。
 */
object CampusBookingParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val htmlTagRegex = Regex("<[^>]+>")
    private val multiSpaceRegex = Regex("[ \\t\\u00A0]+")
    private val multiNewlineRegex = Regex("\\n{3,}")
    private val idQueryRegex = Regex("[?&]id=([^&#]+)")

    data class ApiEnvelope(
        val status: Int,
        val message: String,
        val data: JsonElement?,
        val extdata: JsonElement?,
    ) {
        val isSuccess: Boolean get() = status == 0
    }

    fun parseEnvelope(raw: String): ApiEnvelope? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return null
        val root = runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrNull() ?: return null
        val status = root["status"].asIntOrNull() ?: return null
        val message = root["message"].asStringOrEmpty()
        return ApiEnvelope(
            status = status,
            message = message,
            data = root["data"],
            extdata = root["extdata"],
        )
    }

    fun parseLoginUser(envelope: ApiEnvelope): BookingUser? {
        val obj = envelope.data as? JsonObject ?: return null
        val userId = obj["userId"].asStringOrEmpty()
        val userName = obj["userName"].asStringOrEmpty()
        val account = obj["account"].asStringOrEmpty()
        if (userId.isBlank() && userName.isBlank() && account.isBlank()) return null
        return BookingUser(
            userId = userId,
            userName = userName,
            account = account,
            deptName = obj["deptName"].asStringOrEmpty(),
            phone = obj["phone"].asStringOrEmpty(),
            userType = obj["userType"].asStringOrEmpty(),
        )
    }

    fun parseEventDetail(envelope: ApiEnvelope, fallbackBookWay: Int = 2): BookingEventDetail? {
        val obj = envelope.data as? JsonObject ?: return null
        val ext = envelope.extdata as? JsonObject
        val typeObj = obj["type"] as? JsonObject
        val id = obj["id"].asStringOrEmpty()
        val name = obj["name"].asStringOrEmpty()
        if (id.isBlank() && name.isBlank()) return null

        val bookWay = typeObj?.get("bookWay").asIntOrNull()
            ?: obj["bookWay"].asIntOrNull()
            ?: fallbackBookWay

        return BookingEventDetail(
            id = id,
            name = name,
            content = stripHtml(obj["content"].asStringOrEmpty()),
            status = obj["status"].asIntOrNull() ?: 1,
            needPay = obj["needPay"].asBoolFlag(),
            needApproval = obj["needApproval"].asBoolFlag(),
            needForm = obj["needForm"].asBoolFlag(),
            needSign = obj["needSign"].asBoolFlag(),
            needMeeting = obj["needMeeting"].asBoolFlag(),
            bookPermissionStatus = obj["bookPermissionStatus"].asIntOrNull() ?: 1,
            bookWay = bookWay,
            isOpenCancel = ext?.get("isOpenCancel").asBoolFlag(default = true),
            isOpenSign = ext?.get("isOpensSign").asBoolFlag(default = false),
        )
    }

    fun parseRuleList(envelope: ApiEnvelope): List<BookingRuleItem> {
        val array = envelope.data as? JsonArray ?: return emptyList()
        return array.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val categoryCode = obj["categoryCode"].asStringOrEmpty()
            val definitionCode = obj["definitionCode"].asStringOrEmpty()
            val definitionName = obj["definitionName"].asStringOrEmpty()
            val itemCode = obj["itemCode"].asStringOrEmpty()
            val formObj = obj["formData"].asJsonObjectOrNull()
            val summary = formatRuleSummary(
                definitionCode = definitionCode,
                definitionName = definitionName,
                itemCode = itemCode,
                formObj = formObj,
            )
            if (summary.isNullOrBlank()) return@mapNotNull null
            BookingRuleItem(
                categoryCode = categoryCode,
                definitionCode = definitionCode,
                definitionName = definitionName,
                summary = summary,
            )
        }
    }

    fun parseVisibleDates(envelope: ApiEnvelope): List<String> {
        val data = envelope.data ?: return emptyList()
        val arr = when (data) {
            is JsonObject -> data["dateList"] as? JsonArray
            is JsonArray -> data
            else -> null
        } ?: return emptyList()
        return arr.mapNotNull { it.asStringOrEmpty().takeIf(String::isNotBlank) }.distinct()
    }

    fun parseCourtSlots(envelope: ApiEnvelope): List<BookingResourceSlots> {
        val data = envelope.data ?: return emptyList()
        val list = when (data) {
            is JsonObject -> (data["list"] as? JsonArray) ?: (data["records"] as? JsonArray)
            is JsonArray -> data
            else -> null
        } ?: return emptyList()

        return list.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = obj["id"].asStringOrEmpty()
            val name = obj["name"].asStringOrEmpty()
            if (id.isBlank() && name.isBlank()) return@mapNotNull null
            val slotArray = (obj["slotInfo"] as? JsonArray)
                ?: (obj["bookSlotList"] as? JsonArray)
                ?: JsonArray(emptyList())
            BookingResourceSlots(
                id = id,
                name = name.ifBlank { "场地" },
                status = obj["status"].asIntOrNull() ?: 1,
                slots = slotArray.mapNotNull { parseTimeSlot(it) },
            )
        }
    }

    fun parseSpaceResources(envelope: ApiEnvelope): List<BookingSpaceResource> {
        val data = envelope.data ?: return emptyList()
        val list = when (data) {
            is JsonObject -> (data["list"] as? JsonArray) ?: (data["records"] as? JsonArray)
            is JsonArray -> data
            else -> null
        } ?: return emptyList()

        return list.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = obj["id"].asStringOrEmpty()
            val name = obj["name"].asStringOrEmpty()
            if (id.isBlank() && name.isBlank()) return@mapNotNull null
            val properties = (obj["propertyList"] as? JsonArray).orEmpty().mapNotNull { prop ->
                when (prop) {
                    is JsonObject -> prop["name"].asStringOrEmpty().ifBlank { prop["propertyName"].asStringOrEmpty() }
                    else -> prop.asStringOrEmpty()
                }.takeIf(String::isNotBlank)
            }
            val slotArray = (obj["bookSlotList"] as? JsonArray)
                ?: (obj["slotInfo"] as? JsonArray)
                ?: JsonArray(emptyList())
            BookingSpaceResource(
                id = id,
                name = name.ifBlank { "未命名空间" },
                capacity = obj["capacity"].asIntOrNull() ?: 0,
                address = obj["address"].asStringOrEmpty(),
                owner = obj["owner"].asStringOrEmpty(),
                contacts = obj["contacts"].asStringOrEmpty(),
                properties = properties,
                slots = slotArray.mapNotNull { parseTimeSlot(it) },
            )
        }
    }

    fun parseSubmitResult(envelope: ApiEnvelope): BookingSubmitResult {
        val dataStr = envelope.data.asStringOrEmpty()
        val extObj = envelope.extdata as? JsonObject
        val idFromExt = extObj?.get("id").asStringOrEmpty()
        val idFromUrl = idQueryRegex.find(dataStr)?.groupValues?.getOrNull(1).orEmpty()
        val bookMineId = idFromExt.ifBlank { idFromUrl }
        return BookingSubmitResult(
            bookMineId = bookMineId,
            message = envelope.message.ifBlank { "预约成功" },
            redirectUrl = dataStr,
        )
    }

    fun parseMineList(envelope: ApiEnvelope): List<BookingMineItem> {
        val data = envelope.data ?: return emptyList()
        val list = when (data) {
            is JsonArray -> data
            is JsonObject -> (data["list"] as? JsonArray) ?: (data["records"] as? JsonArray)
            else -> null
        } ?: return emptyList()

        return list.mapNotNull { parseMineItem(it) }
    }

    fun parseMineDetail(envelope: ApiEnvelope): BookingMineDetail? {
        val obj = envelope.data as? JsonObject ?: return null
        val ext = envelope.extdata as? JsonObject
        val mineObj = (obj["mine"] as? JsonObject) ?: obj
        val mine = parseMineItem(mineObj) ?: return null

        val qrRecords = mutableListOf<BookingQrCodeRecord>()
        val resRecords = obj["resRecords"] as? JsonArray
        resRecords?.forEach { resElem ->
            val resObj = resElem as? JsonObject ?: return@forEach
            val resName = resObj["resourceName"].asStringOrEmpty()
                .ifBlank { resObj["name"].asStringOrEmpty() }
            val dateRecords = resObj["dateRecords"] as? JsonArray
            dateRecords?.forEach { dateElem ->
                val dateObj = dateElem as? JsonObject ?: return@forEach
                val bookDate = dateObj["bookDate"].asStringOrEmpty()
                    .ifBlank { dateObj["date"].asStringOrEmpty() }
                val slotRecords = dateObj["slotRecords"] as? JsonArray
                slotRecords?.forEach { slotElem ->
                    val slotObj = slotElem as? JsonObject ?: return@forEach
                    val qrCode = slotObj["qrCode"].asStringOrEmpty()
                    val recordNum = slotObj["recordNum"].asStringOrEmpty()
                    val slotText = slotObj["bookSlot"].asStringOrEmpty()
                        .ifBlank {
                            val s = slotObj["startTime"].asStringOrEmpty()
                            val e = slotObj["endTime"].asStringOrEmpty()
                            if (s.isNotBlank() && e.isNotBlank()) "$s-$e" else slotObj["slotName"].asStringOrEmpty()
                        }
                    if (qrCode.isNotBlank() || recordNum.isNotBlank() || slotText.isNotBlank()) {
                        qrRecords += BookingQrCodeRecord(
                            resourceName = resName.ifBlank { mine.displayResourceSummary },
                            bookDate = bookDate,
                            slotText = slotText,
                            recordNum = recordNum,
                            qrCode = qrCode,
                        )
                    }
                }
            }
        }

        val isOpenCancel = ext?.get("isOpenCancel").asBoolFlag(default = mine.canCancel)
        return BookingMineDetail(
            mine = mine,
            qrRecords = qrRecords,
            isOpenCancel = isOpenCancel,
        )
    }

    private fun parseMineItem(elem: JsonElement): BookingMineItem? {
        val obj = elem as? JsonObject ?: return null
        val id = obj["id"].asStringOrEmpty()
        if (id.isBlank()) return null
        val bookDates = obj["bookDates"].asStringList()
        val bookDateSlots = obj["bookDateSlots"].asStringList()
        val resourceNames = obj["resourceNames"].asStringList()
        val statusDesc = obj["statusDesc"].asStringOrEmpty()
            .ifBlank { obj["bookStatusDesc"].asStringOrEmpty() }
        return BookingMineItem(
            id = id,
            eventId = obj["eventId"].asStringOrEmpty(),
            eventName = obj["eventName"].asStringOrEmpty().ifBlank { "场馆预约" },
            bookCode = obj["bookCode"].asStringOrEmpty(),
            userName = obj["userName"].asStringOrEmpty(),
            status = obj["status"].asIntOrNull() ?: 0,
            statusDesc = statusDesc.ifBlank { "已提交" },
            signStatus = obj["signStatus"].asIntOrNull() ?: 0,
            bookStatus = obj["bookStatus"].asIntOrNull() ?: 0,
            approvalStatus = obj["approvalStatus"].asIntOrNull() ?: 0,
            createTime = obj["createTime"].asStringOrEmpty(),
            bookDates = bookDates,
            bookDateSlots = bookDateSlots,
            resourceNames = resourceNames,
            payAmount = obj["payAmount"].asStringOrEmpty(),
        )
    }

    private fun parseTimeSlot(elem: JsonElement): BookingTimeSlot? {
        val obj = elem as? JsonObject ?: return null
        val slotId = obj["slotId"].asStringOrEmpty().ifBlank { obj["id"].asStringOrEmpty() }
        val startTime = obj["startTime"].asStringOrEmpty()
        val endTime = obj["endTime"].asStringOrEmpty()
        val slotName = obj["slotName"].asStringOrEmpty()
        if (slotId.isBlank() && startTime.isBlank() && slotName.isBlank()) return null
        return BookingTimeSlot(
            scheduleId = obj["scheduleId"].asStringOrEmpty(),
            slotId = slotId,
            slotOrder = obj["slotOrder"].asStringOrEmpty(),
            startTime = startTime,
            endTime = endTime,
            slotName = slotName,
            capacity = obj["capacity"].asIntOrNull() ?: 1,
            status = obj["status"].asIntOrNull() ?: 1,
            reason = obj["reason"].asStringOrEmpty(),
            bookedNums = obj["bookedNums"].asIntOrNull() ?: 0,
            reserveNums = obj["reserveNums"].asIntOrNull() ?: 0,
            price = obj["price"].asStringOrEmpty(),
            startDate = obj["startDate"].asStringOrEmpty(),
            endDate = obj["endDate"].asStringOrEmpty(),
        )
    }

    private fun formatRuleSummary(
        definitionCode: String,
        definitionName: String,
        itemCode: String,
        formObj: JsonObject?,
    ): String? {
        // 显式标为「不限制」的规则项直接省略，避免噪音刷屏
        if (itemCode.startsWith("no_limit", ignoreCase = true)) {
            return null
        }

        when (definitionCode) {
            "openDate" -> {
                val days = formObj?.get("days").asStringOrEmpty()
                    .ifBlank { formObj?.get("openDays").asStringOrEmpty() }
                    .ifBlank { formObj?.get("advanceDays").asStringOrEmpty() }
                val releaseTime = formObj?.get("time").asStringOrEmpty()
                val openStart = formObj?.get("openStartTime").asStringOrEmpty()
                    .ifBlank { formObj?.get("startDate").asStringOrEmpty() }
                val openEnd = formObj?.get("openEndTime").asStringOrEmpty()
                    .ifBlank { formObj?.get("endDate").asStringOrEmpty() }
                if (days.isNotBlank()) {
                    val timeHint = if (releaseTime.isNotBlank()) "（每日 $releaseTime 放号）" else ""
                    return "提前 $days 天开放预约$timeHint"
                }
                if (openStart.isNotBlank() && openEnd.isNotBlank()) {
                    return "开放日期：$openStart 至 $openEnd"
                }
            }
            "openStartTime" -> {
                if (itemCode.equals("publish_is_open", ignoreCase = true)) {
                    return "开放开始：发布即开放"
                }
                val start = formObj?.let { firstNonEmptyValue(it, listOf("startTime", "openStartTime", "time", "date")) }.orEmpty()
                if (start.isNotBlank()) return "开放开始：$start"
            }
            "opentEndTime", "openEndTime" -> {
                if (itemCode.equals("no_end", ignoreCase = true)) {
                    return "开放截止：长期有效（无截止）"
                }
                val end = formObj?.let { firstNonEmptyValue(it, listOf("endTime", "openEndTime", "time", "date")) }.orEmpty()
                if (end.isNotBlank()) return "开放截止：$end"
            }
            "openTimeEveryDay" -> {
                if (itemCode.equals("all_day", ignoreCase = true)) {
                    return "每天开放时间：全天 24 小时"
                }
                val start = formObj?.get("startTime").asStringOrEmpty()
                    .ifBlank { formObj?.get("beginTime").asStringOrEmpty() }
                val end = formObj?.get("endTime").asStringOrEmpty()
                if (start.isNotBlank() && end.isNotBlank()) return "每天开放时间：$start - $end"
            }
            "oneResBookSlotsLimit" -> {
                val num = formObj?.let { firstPositiveNumber(it, listOf("oneResBookSlots")) }.orEmpty()
                if (num.isNotBlank()) return "单次单场地最多预约 $num 个时段"
            }
            "oneSlotResNumsLimit" -> {
                val num = formObj?.let { firstPositiveNumber(it, listOf("oneSlotResNums")) }.orEmpty()
                if (num.isNotBlank()) return "单个时段最多预约 $num 个场地"
            }
            "onceBookSlotsLimit" -> {
                val num = formObj?.let { firstPositiveNumber(it, listOf("onceSlots", "onceBookSlots")) }.orEmpty()
                if (num.isNotBlank()) return "单次最多预约 $num 个时段"
            }
            "onceBookNumsLimit" -> {
                val num = formObj?.let { firstPositiveNumber(it, listOf("onceNums")) }.orEmpty()
                if (num.isNotBlank()) return "单次单时段最多预约 $num 个"
            }
            "dayBookTimes", "dayBookTimesLimit" -> {
                val num = formObj?.let { firstPositiveNumber(it, listOf("dayTimes", "dayBookTimes")) }.orEmpty()
                if (num.isNotBlank()) return "每日最多预约 $num 次"
            }
            "oneResBookTimesLimit" -> {
                val num = formObj?.let { firstPositiveNumber(it, listOf("oneResBookTimes")) }.orEmpty()
                if (num.isNotBlank()) return "单个场地最多预约 $num 次"
            }
            "totalBookTimesLimit" -> {
                val num = formObj?.let { firstPositiveNumber(it, listOf("totalTimes", "totalBookTimes")) }.orEmpty()
                if (num.isNotBlank()) return "总计最多预约 $num 次"
            }
            "unUsedNums", "unUsedNumsLimit" -> {
                val num = formObj?.let { firstPositiveNumber(it, listOf("unUsedNums")) }.orEmpty()
                if (num.isNotBlank()) return "待使用预约上限 $num 条"
            }
            "cancelBefore" -> {
                val mins = formObj?.get("minutes").asStringOrEmpty()
                    .ifBlank { formObj?.get("hours").asStringOrEmpty().takeIf(String::isNotBlank)?.let { "${it}小时" }.orEmpty() }
                if (mins.isNotBlank()) return "开场前 $mins 可取消"
            }
        }
        return definitionName.ifBlank { definitionCode }.takeIf(String::isNotBlank)
    }

    private fun firstNonEmptyValue(obj: JsonObject, keys: List<String>): String {
        for (key in keys) {
            val value = obj[key].asStringOrEmpty()
            if (value.isNotBlank()) return value
        }
        return ""
    }

    private fun firstPositiveNumber(obj: JsonObject, extraKeys: List<String> = emptyList()): String {
        val preferredKeys = extraKeys + listOf("limit", "num", "nums", "count", "max", "times", "slots", "value")
        for (key in preferredKeys) {
            val value = obj[key].asStringOrEmpty()
            if (value.isNotBlank() && value != "0") return value
        }
        return obj.entries.firstNotNullOfOrNull { (k, elem) ->
            if (k.equals("whether", ignoreCase = true) || k.equals("type", ignoreCase = true)) return@firstNotNullOfOrNull null
            val v = elem.asStringOrEmpty()
            v.takeIf { it.isNotBlank() && it.all(Char::isDigit) && it != "0" }
        }.orEmpty()
    }

    private fun JsonElement?.asJsonObjectOrNull(): JsonObject? = when (this) {
        is JsonObject -> this
        is JsonPrimitive -> {
            val raw = contentOrNull?.trim().orEmpty()
            if (raw.startsWith("{")) {
                runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
            } else {
                null
            }
        }
        else -> null
    }

    private fun stripHtml(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>"), "\n")
            .replace(htmlTagRegex, "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(multiSpaceRegex, " ")
            .lines()
            .joinToString("\n") { it.trim() }
            .replace(multiNewlineRegex, "\n\n")
            .trim()
    }

    private fun JsonElement?.asStringOrEmpty(): String = when (this) {
        null, is JsonNull -> ""
        is JsonPrimitive -> contentOrNull.orEmpty().trim()
        else -> ""
    }

    private fun JsonElement?.asIntOrNull(): Int? = when (this) {
        null, is JsonNull -> null
        is JsonPrimitive -> intOrNull ?: contentOrNull?.trim()?.toIntOrNull()
        else -> null
    }

    private fun JsonElement?.asBoolFlag(default: Boolean = false): Boolean = when (this) {
        null, is JsonNull -> default
        is JsonPrimitive -> {
            val content = contentOrNull?.trim()?.lowercase()
            when (content) {
                "1", "true", "yes" -> true
                "0", "false", "no", "" -> false
                else -> default
            }
        }
        else -> default
    }

    private fun JsonElement?.asStringList(): List<String> = when (this) {
        is JsonArray -> mapNotNull { it.asStringOrEmpty().takeIf(String::isNotBlank) }
        is JsonPrimitive -> asStringOrEmpty().takeIf(String::isNotBlank)?.let(::listOf).orEmpty()
        else -> emptyList()
    }
}
