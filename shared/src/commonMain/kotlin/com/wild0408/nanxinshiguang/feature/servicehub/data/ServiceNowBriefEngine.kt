package com.wild0408.nanxinshiguang.feature.servicehub.data

import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import kotlin.math.roundToInt

/**
 * 轻量化的单节课程快照，供「此刻行动卡」在数据层做无 UI 依赖的场景决策。
 */
data class NowCourseSlot(
    val name: String,
    val location: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val startTimeText: String,
    val endTimeText: String,
)

enum class NowActionTarget {
    TODAY_SCHEDULE,
    CAMPUS_MAP_LOCATION,
    SEVEN_MA_SCAN,
    SEVEN_MA_HOME,
    BUS_MAP,
    EXPRESS_DELIVERY,
    ELECTRICITY_CENTER,
    EXAM_SCHEDULE,
}

enum class NowBriefTone {
    URGENT,     // 7MA 骑行中 / 待支付 / 紧急提醒
    RAIN_ALERT, // 即将有雨，建议带伞或改乘公交
    ACTIVE,     // 上课中 / 即将上课
    EXPRESS,    // 顺路取快递 / 待取包裹
    CALM,       // 晚间明日预告 / 轻松日程
}

data class NowQuickChip(
    val label: String,
    val target: NowActionTarget,
    val locationQuery: String? = null,
)

data class ServiceNowBrief(
    val badge: String,
    val headline: String,
    val detail: String,
    val secondaryHint: String? = null,
    val tone: NowBriefTone = NowBriefTone.CALM,
    val primaryAction: NowQuickChip,
    val secondaryAction: NowQuickChip? = null,
    val expressBannerCode: String? = null,
    val expressBannerStation: String? = null,
    val expressPendingCount: Int = 0,
)

data class NowBriefInput(
    val nowMinuteOfDay: Int,
    val todayCourses: List<NowCourseSlot>,
    val tomorrowCourses: List<NowCourseSlot>,
    val weather: CampusWeatherSnapshot?,
    val pendingParcels: List<ExpressParcel>,
    val sevenMaRiding: Boolean,
    val sevenMaRidingCar: String?,
    val sevenMaUnpaidAmount: String?,
    val electricityBalance: Double?,
)

/**
 * 课表 × 天气 × 出行（7MA/公交）× 快递四联动纯决策引擎。
 */
object ServiceNowBriefEngine {

    fun compute(input: NowBriefInput): ServiceNowBrief {
        val pendingCount = input.pendingParcels.size
        val latestParcel = input.pendingParcels.firstOrNull()
        val rainLikelySoon = isRainLikelySoon(input.weather)
        val rainProbSoon = maxRainProbNext2Hours(input.weather)

        // 1. 最高优先级：7MA 正在骑行或有未支付订单
        if (input.sevenMaRiding) {
            val car = input.sevenMaRidingCar?.takeIf { it.isNotBlank() }
            return ServiceNowBrief(
                badge = "骑行中",
                headline = if (car != null) "7MA 车辆 $car 正在骑行" else "7MA 正在骑行中",
                detail = "到达停车点后记得及时关锁结算",
                tone = NowBriefTone.URGENT,
                primaryAction = NowQuickChip("控车 / 还车", NowActionTarget.SEVEN_MA_HOME),
                secondaryAction = latestParcel?.let {
                    NowQuickChip("顺路快递 ($pendingCount)", NowActionTarget.EXPRESS_DELIVERY)
                },
                expressBannerCode = latestParcel?.pickupCode,
                expressBannerStation = latestParcel?.station,
                expressPendingCount = pendingCount,
            )
        }
        if (!input.sevenMaUnpaidAmount.isNullOrBlank()) {
            return ServiceNowBrief(
                badge = "待支付",
                headline = "7MA 待结算 ¥${input.sevenMaUnpaidAmount}",
                detail = "请先结清行程费用，以免影响下次扫码用车",
                tone = NowBriefTone.URGENT,
                primaryAction = NowQuickChip("立即支付", NowActionTarget.SEVEN_MA_HOME),
                expressBannerCode = latestParcel?.pickupCode,
                expressBannerStation = latestParcel?.station,
                expressPendingCount = pendingCount,
            )
        }

        // 2. 正在上课中
        val inProgress = input.todayCourses.firstOrNull {
            input.nowMinuteOfDay in it.startMinuteOfDay until it.endMinuteOfDay
        }
        if (inProgress != null) {
            val remainMin = (inProgress.endMinuteOfDay - input.nowMinuteOfDay).coerceAtLeast(1)
            val loc = inProgress.location.ifBlank { "查看教室" }
            val secondary = when {
                latestParcel != null -> "下课顺路去 ${latestParcel.station} 取 $pendingCount 件快递"
                rainLikelySoon -> "未来 2 小时降水概率 $rainProbSoon%，下课注意防雨"
                else -> "${inProgress.startTimeText}-${inProgress.endTimeText} · 距下课 $remainMin 分钟"
            }
            return ServiceNowBrief(
                badge = "上课中 · 剩 ${remainMin}m",
                headline = inProgress.name,
                detail = "$loc · ${inProgress.endTimeText} 下课",
                secondaryHint = secondary,
                tone = if (rainLikelySoon) NowBriefTone.RAIN_ALERT else NowBriefTone.ACTIVE,
                primaryAction = if (latestParcel != null) {
                    NowQuickChip("查取件码 ($pendingCount)", NowActionTarget.EXPRESS_DELIVERY)
                } else {
                    NowQuickChip("今日课表", NowActionTarget.TODAY_SCHEDULE)
                },
                secondaryAction = if (rainLikelySoon) {
                    NowQuickChip("校园公交", NowActionTarget.BUS_MAP)
                } else {
                    NowQuickChip("7MA 扫码", NowActionTarget.SEVEN_MA_SCAN)
                },
                expressBannerCode = latestParcel?.pickupCode,
                expressBannerStation = latestParcel?.station,
                expressPendingCount = pendingCount,
            )
        }

        // 3. 今日下一节课（课前出行 × 天气 × 快递联动）
        val nextToday = input.todayCourses.firstOrNull { it.startMinuteOfDay > input.nowMinuteOfDay }
        if (nextToday != null) {
            val waitMin = nextToday.startMinuteOfDay - input.nowMinuteOfDay
            val waitLabel = if (waitMin < 60) "${waitMin}分钟后" else "${waitMin / 60}h${waitMin % 60}m后"
            val loc = nextToday.location.ifBlank { "教学楼" }
            val weatherHint = when {
                rainLikelySoon -> "近期降水概率 $rainProbSoon%，记得带伞，建议改乘校园公交"
                input.weather != null && input.weather.apparentTempC <= 5.0 ->
                    "校园体感 ${input.weather.apparentTempC.roundToInt()}° 偏冷，出门记得多穿"
                latestParcel != null && waitMin >= 25 ->
                    "时间充裕，可顺路去 ${latestParcel.station} 取 $pendingCount 件快递"
                else -> "${nextToday.startTimeText} 开课 · 提前规划校内出行"
            }
            val mapChip = if (nextToday.location.isNotBlank()) {
                NowQuickChip("导航教室", NowActionTarget.CAMPUS_MAP_LOCATION, locationQuery = nextToday.location)
            } else {
                NowQuickChip("今日课表", NowActionTarget.TODAY_SCHEDULE)
            }
            val transportChip = if (rainLikelySoon) {
                NowQuickChip("校园公交", NowActionTarget.BUS_MAP)
            } else {
                NowQuickChip("7MA 扫码", NowActionTarget.SEVEN_MA_SCAN)
            }
            return ServiceNowBrief(
                badge = "下节课 · $waitLabel",
                headline = "${nextToday.name} · $loc",
                detail = "${nextToday.startTimeText}-${nextToday.endTimeText} · $weatherHint",
                secondaryHint = if (latestParcel != null) {
                    "待取快递：$pendingCount 件 · ${latestParcel.pickupCode}"
                } else {
                    null
                },
                tone = if (rainLikelySoon) NowBriefTone.RAIN_ALERT else NowBriefTone.ACTIVE,
                primaryAction = mapChip,
                secondaryAction = transportChip,
                expressBannerCode = latestParcel?.pickupCode,
                expressBannerStation = latestParcel?.station,
                expressPendingCount = pendingCount,
            )
        }

        // 4. 今日已结课 / 今日无课：优先提醒待取快递
        if (latestParcel != null) {
            val extra = if (pendingCount > 1) "等 $pendingCount 件待取" else "1 件待取"
            val rainTip = if (rainLikelySoon) " · 外面可能有雨记得带伞" else ""
            return ServiceNowBrief(
                badge = "待取快递 · $pendingCount 件",
                headline = "${latestParcel.pickupCode} · ${latestParcel.station}",
                detail = "今日课程已结束，可顺手前往驿站取件（$extra）$rainTip",
                tone = if (rainLikelySoon) NowBriefTone.RAIN_ALERT else NowBriefTone.EXPRESS,
                primaryAction = NowQuickChip("去取快递", NowActionTarget.EXPRESS_DELIVERY),
                secondaryAction = NowQuickChip(
                    "地图定位",
                    NowActionTarget.CAMPUS_MAP_LOCATION,
                    locationQuery = latestParcel.station,
                ),
                expressBannerCode = latestParcel.pickupCode,
                expressBannerStation = latestParcel.station,
                expressPendingCount = pendingCount,
            )
        }

        // 5. 低电费提醒
        val elec = input.electricityBalance
        if (elec != null && elec < 15.0) {
            return ServiceNowBrief(
                badge = "寝室电费偏低",
                headline = "剩余电量 ${formatOneDecimal(elec)} 度",
                detail = "当前电量低于 15 度，建议及时充值避免寝室断电",
                tone = NowBriefTone.URGENT,
                primaryAction = NowQuickChip("去充电费", NowActionTarget.ELECTRICITY_CENTER),
                secondaryAction = NowQuickChip("查看课表", NowActionTarget.TODAY_SCHEDULE),
            )
        }

        // 6. 晚间明日首节课 + 明日天气预告
        val firstTomorrow = input.tomorrowCourses.firstOrNull()
        val tomorrowDaily = input.weather?.daily?.getOrNull(1)
        val tomorrowWeatherText = tomorrowDaily?.let {
            "明日 ${it.minTempC.roundToInt()}°~${it.maxTempC.roundToInt()}°" +
                if (it.precipProbMax >= 40) "，有雨备伞" else if (it.minTempC <= 4.0) "，明晨偏冷加衣" else ""
        }

        return if (firstTomorrow != null) {
            val earlyMorning = firstTomorrow.startMinuteOfDay <= 8 * 60 + 30
            val loc = firstTomorrow.location.ifBlank { "查看课表" }
            ServiceNowBrief(
                badge = if (earlyMorning) "明日早八预告" else "明日首节课",
                headline = "${firstTomorrow.startTimeText} ${firstTomorrow.name}",
                detail = listOfNotNull(loc, tomorrowWeatherText).joinToString(" · "),
                tone = NowBriefTone.CALM,
                primaryAction = NowQuickChip("查看课表", NowActionTarget.TODAY_SCHEDULE),
                secondaryAction = NowQuickChip("7MA 扫码", NowActionTarget.SEVEN_MA_SCAN),
            )
        } else {
            val suffix = tomorrowWeatherText ?: "放松安排自己的节奏吧"
            ServiceNowBrief(
                badge = "今日已结课",
                headline = if (input.todayCourses.isEmpty()) "今天没有课程安排" else "今日课程已全部完成",
                detail = "明日暂无课程 · $suffix",
                tone = NowBriefTone.CALM,
                primaryAction = NowQuickChip("查看课表", NowActionTarget.TODAY_SCHEDULE),
                secondaryAction = NowQuickChip("校园地图", NowActionTarget.CAMPUS_MAP_LOCATION),
            )
        }
    }

    private fun maxRainProbNext2Hours(weather: CampusWeatherSnapshot?): Int {
        if (weather == null) return 0
        val hourlyMax = weather.hourly.take(3).maxOfOrNull { it.precipProb } ?: 0
        return maxOf(hourlyMax, if (weather.condition.isRainy) 80 else 0)
    }

    private fun isRainLikelySoon(weather: CampusWeatherSnapshot?): Boolean {
        if (weather == null) return false
        return weather.condition.isRainy || maxRainProbNext2Hours(weather) >= 40
    }

    private fun formatOneDecimal(value: Double): String {
        val tenths = (value * 10.0).roundToInt()
        val sign = if (tenths < 0) "-" else ""
        val absTenths = if (tenths < 0) -tenths else tenths
        return "$sign${absTenths / 10}.${absTenths % 10}"
    }
}
