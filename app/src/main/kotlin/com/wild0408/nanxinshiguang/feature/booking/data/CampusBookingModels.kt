package com.wild0408.nanxinshiguang.feature.booking.data

/**
 * 场馆预约目录条目（仅保留面向学生开放的场馆与空间，均指向合法 eventId）。
 */
data class BookingVenuePreset(
    val eventId: String,
    val name: String,
    val categoryId: String,
    val badge: String = "",
    val subtitle: String = "",
    val defaultBookWay: Int = 2,
    val presetResourceId: String? = null,
    val isSecondaryCampus: Boolean = false,
)

data class BookingVenueCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val venues: List<BookingVenuePreset>,
    val collapsedByDefault: Boolean = false,
)

/**
 * 校园场馆与空间预约目录（已剔除仅教职工开放的会议室与团体场馆）。
 */
object CampusBookingCatalog {
    const val PORTAL_ENTRY_URL = "http://meeting.nuist.edu.cn/wechat/bookingPortal/portal.html"
    const val API_BASE_URL = "http://meeting.nuist.edu.cn/api/v2/appBookGeneral"

    val categories: List<BookingVenueCategory> = listOf(
        BookingVenueCategory(
            id = "sports",
            title = "体育场地预约",
            subtitle = "体育馆羽毛球、滨江网球、壁球与台球",
            venues = listOf(
                BookingVenuePreset(
                    eventId = "fc5379ac197b421940fffa4c99723e11",
                    name = "体育馆二楼羽毛球",
                    categoryId = "sports",
                    badge = "体育馆",
                    subtitle = "标准室内羽毛球场，按时段直约",
                    defaultBookWay = 2,
                ),
                BookingVenuePreset(
                    eventId = "9d286269290aa35ac0206e2a05b85075",
                    name = "滨江网球",
                    categoryId = "sports",
                    badge = "室外球场",
                    subtitle = "滨江室外网球场地，按时段直约",
                    defaultBookWay = 2,
                ),
                BookingVenuePreset(
                    eventId = "24d09c9d99f2926a0fa5a306d7a6fbaa",
                    name = "壁球（体育馆 138）",
                    categoryId = "sports",
                    badge = "体育馆 138",
                    subtitle = "体育馆 138 室专用壁球场",
                    defaultBookWay = 2,
                    presetResourceId = "3c512a935b62427ab068b960a9a47fec",
                ),
                BookingVenuePreset(
                    eventId = "806b3e855c5e50e41a072c82259bb894",
                    name = "台球房",
                    categoryId = "sports",
                    badge = "室内球房",
                    subtitle = "校内台球桌按时段直约",
                    defaultBookWay = 2,
                ),
            ),
        ),
        BookingVenueCategory(
            id = "activity_student",
            title = "教职工活动中心（学生个人）",
            subtitle = "面向学生个人开放的乒乓球与羽毛球场地",
            venues = listOf(
                BookingVenuePreset(
                    eventId = "9e70366e2360d1f729b199fe4a12c513",
                    name = "乒乓球",
                    categoryId = "activity_student",
                    badge = "活动中心",
                    subtitle = "学生个人乒乓球桌预约",
                    defaultBookWay = 2,
                ),
                BookingVenuePreset(
                    eventId = "b8d2f7e00603f0f5af4de278c0b461b8",
                    name = "羽毛球",
                    categoryId = "activity_student",
                    badge = "活动中心",
                    subtitle = "学生个人羽毛球场地预约",
                    defaultBookWay = 2,
                ),
            ),
        ),
        BookingVenueCategory(
            id = "space",
            title = "学生社区空间",
            subtitle = "一站式学生社区研讨室与活动功能室",
            venues = listOf(
                BookingVenuePreset(
                    eventId = "a3aa7308ba253b84ba309911f4d3807d",
                    name = "“一站式”学生社区功能室",
                    categoryId = "space",
                    badge = "需审核",
                    subtitle = "各社区研讨室、活动室实时空余查询",
                    defaultBookWay = 1,
                ),
            ),
        ),
        BookingVenueCategory(
            id = "jinniuhu",
            title = "金牛湖校区体育场馆",
            subtitle = "金牛湖校区羽毛球、乒乓球与台球",
            collapsedByDefault = true,
            venues = listOf(
                BookingVenuePreset(
                    eventId = "62f53d6cedb864fa1d58ae63e4e33f8e",
                    name = "金牛湖羽毛球场",
                    categoryId = "jinniuhu",
                    badge = "金牛湖",
                    subtitle = "金牛湖校区羽毛球场",
                    defaultBookWay = 2,
                    isSecondaryCampus = true,
                ),
                BookingVenuePreset(
                    eventId = "7c2ce998c296ce13f4e163ad5a51728d",
                    name = "金牛湖乒乓球台",
                    categoryId = "jinniuhu",
                    badge = "金牛湖",
                    subtitle = "金牛湖校区乒乓球台",
                    defaultBookWay = 2,
                    isSecondaryCampus = true,
                ),
                BookingVenuePreset(
                    eventId = "7f31e5e7e204d839ae8db819a1c8b83a",
                    name = "金牛湖台球房",
                    categoryId = "jinniuhu",
                    badge = "金牛湖",
                    subtitle = "金牛湖校区台球房",
                    defaultBookWay = 2,
                    isSecondaryCampus = true,
                ),
            ),
        ),
    )

    val allVenues: List<BookingVenuePreset> = categories.flatMap { it.venues }

    /** 主校区支持直约的固定体育/活动场馆，首页进入时静默预读今/明余量。 */
    val previewTargetVenues: List<BookingVenuePreset> = categories
        .filterNot { it.collapsedByDefault }
        .flatMap { it.venues }
        .filter { it.defaultBookWay == 2 }

    fun findByEventId(eventId: String): BookingVenuePreset? =
        allVenues.firstOrNull { it.eventId == eventId }
}

enum class BookingDayPeriod(val label: String) {
    ALL("全部"),
    MORNING("上午"),
    AFTERNOON("下午"),
    EVENING("晚上"),
}

enum class VenueViewMode(val label: String) {
    BY_TIME("按时段看"),
    BY_COURT("按场地看"),
}

data class BookingCourtSlotOption(
    val resourceId: String,
    val resourceName: String,
    val slot: BookingTimeSlot,
)

data class BookingTimeSlotGroup(
    val slotKey: String,
    val displayTimeRange: String,
    val startTime: String,
    val endTime: String,
    val sortOrder: Int,
    val period: BookingDayPeriod,
    val availableCourts: List<BookingCourtSlotOption>,
    val totalCourts: Int,
    val unavailableStatusLabel: String,
) {
    val hasAvailable: Boolean get() = availableCourts.isNotEmpty()
    val availableCount: Int get() = availableCourts.size
}

data class BookingVenueAvailabilityPreview(
    val eventId: String,
    val loading: Boolean = false,
    val primaryDate: String = "",
    val primaryAvailable: Int = 0,
    val secondaryDate: String = "",
    val secondaryAvailable: Int = 0,
    val isClosed: Boolean = false,
) {
    val badgeText: String
        get() = when {
            loading -> "查询中…"
            isClosed -> "暂未开放"
            primaryAvailable > 0 -> "今余 $primaryAvailable"
            secondaryAvailable > 0 -> "明余 $secondaryAvailable"
            primaryDate.isNotBlank() -> "今日约满"
            else -> ""
        }

    val hasImmediateAvailability: Boolean get() = !loading && !isClosed && primaryAvailable > 0
    val hasNextDayAvailability: Boolean get() = !loading && !isClosed && primaryAvailable == 0 && secondaryAvailable > 0
}

data class BookingUser(
    val userId: String,
    val userName: String,
    val account: String,
    val deptName: String,
    val phone: String,
    val userType: String,
)

data class BookingEventDetail(
    val id: String,
    val name: String,
    val content: String,
    val status: Int,
    val needPay: Boolean,
    val needApproval: Boolean,
    val needForm: Boolean,
    val needSign: Boolean,
    val needMeeting: Boolean,
    val bookPermissionStatus: Int,
    val bookWay: Int,
    val isOpenCancel: Boolean,
    val isOpenSign: Boolean,
) {
    val hasPermission: Boolean get() = bookPermissionStatus == 1
    val canDirectBook: Boolean get() = hasPermission && !needPay && !needApproval && !needForm

    val restrictionNotice: String?
        get() = when {
            !hasPermission -> "当前账号无该场馆预约权限，仅支持查看开放信息"
            needPay -> "该场馆需要在线支付，暂不支持端内直接下单，请前往学校微信门户预约"
            needApproval || needForm -> "该场馆需要填写附加表单或走审批流程，当前支持查看实时空余，请在学校微信门户提交预约"
            else -> null
        }
}

data class BookingRuleItem(
    val categoryCode: String,
    val definitionCode: String,
    val definitionName: String,
    val summary: String,
)

data class BookingTimeSlot(
    val scheduleId: String,
    val slotId: String,
    val slotOrder: String,
    val startTime: String,
    val endTime: String,
    val slotName: String,
    val capacity: Int,
    val status: Int,
    val reason: String,
    val bookedNums: Int,
    val reserveNums: Int,
    val price: String,
    val startDate: String,
    val endDate: String,
) {
    val displayTimeRange: String
        get() = when {
            startTime.isNotBlank() && endTime.isNotBlank() -> "$startTime-$endTime"
            slotName.isNotBlank() -> slotName
            else -> "时段 $slotOrder"
        }

    /** 服务端 status == 0 且无不可约原因时表示可预约。 */
    val isAvailable: Boolean
        get() = status == 0 && reason.isBlank()

    val unavailableLabel: String
        get() = when {
            reason.isNotBlank() -> reason
            status == 1 -> "已约"
            status == -1 -> "已过/未开放"
            else -> "不可约"
        }
}

data class BookingResourceSlots(
    val id: String,
    val name: String,
    val status: Int,
    val slots: List<BookingTimeSlot>,
) {
    val availableCount: Int get() = slots.count { it.isAvailable }
}

data class BookingSpaceResource(
    val id: String,
    val name: String,
    val capacity: Int,
    val address: String,
    val owner: String,
    val contacts: String,
    val properties: List<String>,
    val slots: List<BookingTimeSlot>,
) {
    val availableCount: Int get() = slots.count { it.isAvailable }
}

data class BookingDayData(
    val date: String,
    val bookWay: Int,
    val courtResources: List<BookingResourceSlots> = emptyList(),
    val spaceResources: List<BookingSpaceResource> = emptyList(),
) {
    val totalAvailableCount: Int
        get() = if (bookWay == 1) {
            spaceResources.sumOf { it.availableCount }
        } else {
            courtResources.sumOf { it.availableCount }
        }
}

data class BookingVenueSnapshot(
    val preset: BookingVenuePreset,
    val detail: BookingEventDetail,
    val rules: List<BookingRuleItem>,
    val visibleDates: List<String>,
    val selectedDate: String?,
    val dayData: BookingDayData?,
) {
    /** 提炼最关键的 1-2 条规则做单行摘要（放号规则 + 每日开放时间），完整规则折叠进弹窗。 */
    val compactRuleSummary: String
        get() {
            val openDate = rules.firstOrNull { it.definitionCode == "openDate" }?.summary
            val daily = rules.firstOrNull { it.definitionCode == "openTimeEveryDay" }?.summary
            val picked = listOfNotNull(openDate, daily)
            return when {
                picked.isNotEmpty() -> picked.joinToString(" · ")
                rules.isNotEmpty() -> rules.take(2).joinToString(" · ") { it.summary }
                else -> "查看开放规则与入场须知"
            }
        }
}

data class BookingSlotSelection(
    val eventId: String,
    val eventName: String,
    val resourceId: String,
    val resourceName: String,
    val date: String,
    val slot: BookingTimeSlot,
)

data class BookingSubmitResult(
    val bookMineId: String,
    val message: String,
    val redirectUrl: String,
)

data class BookingMineItem(
    val id: String,
    val eventId: String,
    val eventName: String,
    val bookCode: String,
    val userName: String,
    val status: Int,
    val statusDesc: String,
    val signStatus: Int,
    val bookStatus: Int,
    val approvalStatus: Int,
    val createTime: String,
    val bookDates: List<String>,
    val bookDateSlots: List<String>,
    val resourceNames: List<String>,
    val payAmount: String,
) {
    val displayTimeSummary: String
        get() = when {
            bookDateSlots.isNotEmpty() -> bookDateSlots.joinToString(" / ")
            bookDates.isNotEmpty() -> bookDates.joinToString(" / ")
            else -> createTime
        }

    val displayResourceSummary: String
        get() = resourceNames.filter { it.isNotBlank() }.distinct().joinToString("、")

    val isCancelledOrFinished: Boolean
        get() = statusDesc.contains("取消") ||
            statusDesc.contains("完成") ||
            statusDesc.contains("结束") ||
            statusDesc.contains("过期") ||
            statusDesc.contains("失效") ||
            statusDesc.contains("驳回") ||
            statusDesc.contains("违约")

    val isPendingUse: Boolean
        get() = !isCancelledOrFinished && (
            statusDesc.contains("待使用") ||
                statusDesc.contains("已预约") ||
                statusDesc.contains("预约成功") ||
                statusDesc.contains("待签到") ||
                statusDesc.contains("审核中") ||
                statusDesc.contains("待审批") ||
                bookStatus == 0 ||
                bookStatus == 1
            )

    val canCancel: Boolean
        get() = !isCancelledOrFinished && !statusDesc.contains("使用中") && !statusDesc.contains("已签到")
}

data class BookingQrCodeRecord(
    val resourceName: String,
    val bookDate: String,
    val slotText: String,
    val recordNum: String,
    val qrCode: String,
)

data class BookingMineDetail(
    val mine: BookingMineItem,
    val qrRecords: List<BookingQrCodeRecord>,
    val isOpenCancel: Boolean,
)

sealed interface BookingResult<out T> {
    data class Success<T>(val data: T) : BookingResult<T>
    data class NotLoggedIn(val message: String) : BookingResult<Nothing>
    data class NetworkError(val message: String) : BookingResult<Nothing>
    data class Error(val message: String) : BookingResult<Nothing>
}
