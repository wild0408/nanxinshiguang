package com.wild0408.nanxinshiguang.feature.booking.data

/**
 * 面向「时间与空余场地优先」视角的数据聚合与排序工具（纯 Kotlin，可离线单测）。
 */
object CampusBookingAggregator {

    private val numberRegex = Regex("\\d+")

    /**
     * 将后端 `场地[] -> 时段[]` 矩阵反转为 `时段 -> 可约场地列表`，按时间先后排序。
     */
    fun groupByTimeSlot(courts: List<BookingResourceSlots>): List<BookingTimeSlotGroup> {
        if (courts.isEmpty()) return emptyList()

        data class MutableGroup(
            val key: String,
            val displayTimeRange: String,
            val startTime: String,
            val endTime: String,
            var minOrder: Int,
            val available: MutableList<BookingCourtSlotOption> = mutableListOf(),
            var totalCount: Int = 0,
            val reasons: MutableSet<String> = linkedSetOf(),
            var bookedCount: Int = 0,
            var closedCount: Int = 0,
        )

        val map = linkedMapOf<String, MutableGroup>()

        for (court in courts) {
            for (slot in court.slots) {
                val key = slot.displayTimeRange
                val order = slot.slotOrder.toIntOrNull() ?: Int.MAX_VALUE
                val group = map.getOrPut(key) {
                    MutableGroup(
                        key = key,
                        displayTimeRange = slot.displayTimeRange,
                        startTime = slot.startTime,
                        endTime = slot.endTime,
                        minOrder = order,
                    )
                }
                if (order < group.minOrder) group.minOrder = order
                group.totalCount++
                if (slot.isAvailable) {
                    group.available += BookingCourtSlotOption(
                        resourceId = court.id,
                        resourceName = court.name,
                        slot = slot,
                    )
                } else {
                    if (slot.reason.isNotBlank()) {
                        group.reasons += slot.reason
                    } else if (slot.status == 1) {
                        group.bookedCount++
                    } else if (slot.status == -1) {
                        group.closedCount++
                    }
                }
            }
        }

        return map.values
            .sortedWith(
                compareBy<MutableGroup>(
                    { parseStartMinutes(it.startTime) },
                    { it.minOrder },
                    { it.displayTimeRange },
                ),
            )
            .map { g ->
                val sortedAvailable = g.available.sortedWith { a, b ->
                    naturalNameCompare(a.resourceName, b.resourceName)
                }
                val unavailableLabel = when {
                    g.reasons.isNotEmpty() -> g.reasons.first()
                    g.bookedCount > 0 && g.closedCount == 0 -> "已约满"
                    g.closedCount > 0 && g.bookedCount == 0 -> "已过/未开放"
                    g.bookedCount > 0 -> "已约满"
                    else -> "不可约"
                }
                BookingTimeSlotGroup(
                    slotKey = g.key,
                    displayTimeRange = g.displayTimeRange,
                    startTime = g.startTime,
                    endTime = g.endTime,
                    sortOrder = g.minOrder,
                    period = classifyPeriod(g.startTime),
                    availableCourts = sortedAvailable,
                    totalCourts = g.totalCount,
                    unavailableStatusLabel = unavailableLabel,
                )
            }
    }

    /**
     * 按「有空余优先 → 场地编号自然序」排序场地列表。
     */
    fun sortCourtsByAvailability(courts: List<BookingResourceSlots>): List<BookingResourceSlots> =
        courts.sortedWith(
            compareByDescending<BookingResourceSlots> { it.availableCount > 0 }
                .thenComparator { a, b -> naturalNameCompare(a.name, b.name) },
        )

    /**
     * 过滤某时段分类下的场地时段。
     */
    fun filterSlotsByPeriod(
        slots: List<BookingTimeSlot>,
        period: BookingDayPeriod,
    ): List<BookingTimeSlot> {
        if (period == BookingDayPeriod.ALL) return slots
        return slots.filter { classifyPeriod(it.startTime) == period }
    }

    /**
     * 按「当前时间段有空余优先 → 房间名自然序」排序空间资源。
     */
    fun sortSpacesByAvailability(
        spaces: List<BookingSpaceResource>,
        period: BookingDayPeriod,
    ): List<BookingSpaceResource> =
        spaces.sortedWith(
            compareByDescending<BookingSpaceResource> { space ->
                filterSlotsByPeriod(space.slots, period).any { it.isAvailable }
            }.thenComparator { a, b -> naturalNameCompare(a.name, b.name) },
        )

    fun classifyPeriod(startTime: String): BookingDayPeriod {
        val hour = parseStartHour(startTime) ?: return BookingDayPeriod.ALL
        return when {
            hour < 12 -> BookingDayPeriod.MORNING
            hour < 18 -> BookingDayPeriod.AFTERNOON
            else -> BookingDayPeriod.EVENING
        }
    }

    /**
     * 自然序比较（如 "场地2" < "场地10"）。
     */
    fun naturalNameCompare(a: String, b: String): Int {
        val aNum = numberRegex.find(a)?.value?.toIntOrNull()
        val bNum = numberRegex.find(b)?.value?.toIntOrNull()
        if (aNum != null && bNum != null) {
            val aPrefix = a.substringBefore(aNum.toString())
            val bPrefix = b.substringBefore(bNum.toString())
            val prefixCmp = aPrefix.compareTo(bPrefix)
            if (prefixCmp != 0) return prefixCmp
            val numCmp = aNum.compareTo(bNum)
            if (numCmp != 0) return numCmp
        }
        return a.compareTo(b)
    }

    private fun parseStartHour(startTime: String): Int? =
        startTime.trim().substringBefore(':').toIntOrNull()

    private fun parseStartMinutes(startTime: String): Int {
        val parts = startTime.trim().split(':')
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return Int.MAX_VALUE
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return h * 60 + m
    }
}
