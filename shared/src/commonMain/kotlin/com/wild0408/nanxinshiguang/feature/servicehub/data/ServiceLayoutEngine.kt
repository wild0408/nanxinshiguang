package com.wild0408.nanxinshiguang.feature.servicehub.data

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * 逻辑网格中的一个已排布卡片槽位。
 */
data class PlacedServiceItem(
    val item: ServiceLayoutItem,
    val index: Int,
    val col: Int,
    val row: Int,
    val colSpan: Int,
    val rowSpan: Int,
) {
    val isSectionHeader: Boolean
        get() = item.type.isSectionHeader
}

/**
 * 逻辑网格整体排布结果。
 */
data class ServiceGridPlacement(
    val columns: Int,
    val totalRows: Int,
    val dividerRows: Set<Int>,
    val items: List<PlacedServiceItem>,
) {
    private val byId: Map<String, PlacedServiceItem> by lazy {
        items.associateBy { it.item.id }
    }

    fun findById(id: String): PlacedServiceItem? = byId[id]
}

/**
 * 像素坐标系下的卡片矩形（供自定义 Compose Layout 与手势命中复用）。
 */
data class PixelRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
    val centerX: Float get() = left + width * 0.5f
    val centerY: Float get() = top + height * 0.5f

    fun contains(x: Float, y: Float): Boolean {
        return x in left..right && y in top..bottom
    }
}

/**
 * 像素级排布快照。
 */
data class ServicePixelLayout(
    val placement: ServiceGridPlacement,
    val cellSizePx: Float,
    val dividerRowHeightPx: Float,
    val gapPx: Float,
    val totalHeightPx: Float,
    val rectsById: Map<String, PixelRect>,
)

/**
 * 纯 Kotlin 2D Bento 网格排布与交互求解引擎（无 Compose/Android 依赖，便于纯单测验证）。
 *
 * 规则：
 * 1. 普通卡片按列表顺序执行 Row-Major First-Fit 紧凑排布，自动填补同分区内空隙，避免孤洞；
 * 2. 分区标题条（[ServiceCardType.SECTION_HEADER]）永远独占一整行且推进 `sectionStartRow`，
 *    保证位于标题条之后的卡片不会越过标题条倒灌到上一区；
 * 3. 拖拽重排采用「候选索引真实落点评分 + 迟滞防抖」，彻底消除不同比例卡片间拖拽时的反复横跳。
 */
object ServiceLayoutEngine {

    fun place(
        items: List<ServiceLayoutItem>,
        columns: Int,
    ): ServiceGridPlacement {
        val safeCols = columns.coerceAtLeast(2)
        if (items.isEmpty()) {
            return ServiceGridPlacement(
                columns = safeCols,
                totalRows = 0,
                dividerRows = emptySet(),
                items = emptyList(),
            )
        }

        val occupied = mutableListOf<BooleanArray>()
        val dividerRows = mutableSetOf<Int>()
        val placed = ArrayList<PlacedServiceItem>(items.size)

        var sectionStartRow = 0
        var maxOccupiedRow = -1

        fun ensureRow(row: Int) {
            while (occupied.size <= row) {
                occupied.add(BooleanArray(safeCols))
            }
        }

        fun canFit(startRow: Int, startCol: Int, colSpan: Int, rowSpan: Int): Boolean {
            if (startCol < 0 || startCol + colSpan > safeCols) return false
            for (r in startRow until startRow + rowSpan) {
                if (r in dividerRows) return false
                ensureRow(r)
                val rowArr = occupied[r]
                for (c in startCol until startCol + colSpan) {
                    if (rowArr[c]) return false
                }
            }
            return true
        }

        fun occupy(startRow: Int, startCol: Int, colSpan: Int, rowSpan: Int) {
            for (r in startRow until startRow + rowSpan) {
                ensureRow(r)
                val rowArr = occupied[r]
                for (c in startCol until startCol + colSpan) {
                    rowArr[c] = true
                }
                if (r > maxOccupiedRow) maxOccupiedRow = r
            }
        }

        items.forEachIndexed { index, item ->
            if (item.type.isSectionHeader) {
                val targetRow = max(sectionStartRow, maxOccupiedRow + 1)
                ensureRow(targetRow)
                dividerRows.add(targetRow)
                occupy(startRow = targetRow, startCol = 0, colSpan = safeCols, rowSpan = 1)
                placed.add(
                    PlacedServiceItem(
                        item = item,
                        index = index,
                        col = 0,
                        row = targetRow,
                        colSpan = safeCols,
                        rowSpan = 1,
                    ),
                )
                sectionStartRow = targetRow + 1
            } else {
                val span = item.normalizedSpan
                val colSpan = min(span.cols, safeCols)
                val rowSpan = span.rows.coerceAtLeast(1)

                var chosenRow = sectionStartRow
                var chosenCol = 0
                var found = false
                var r = sectionStartRow
                while (!found) {
                    if (r !in dividerRows) {
                        for (c in 0..(safeCols - colSpan)) {
                            if (canFit(r, c, colSpan, rowSpan)) {
                                chosenRow = r
                                chosenCol = c
                                found = true
                                break
                            }
                        }
                    }
                    if (!found) r++
                }

                occupy(startRow = chosenRow, startCol = chosenCol, colSpan = colSpan, rowSpan = rowSpan)
                placed.add(
                    PlacedServiceItem(
                        item = item,
                        index = index,
                        col = chosenCol,
                        row = chosenRow,
                        colSpan = colSpan,
                        rowSpan = rowSpan,
                    ),
                )
            }
        }

        return ServiceGridPlacement(
            columns = safeCols,
            totalRows = if (maxOccupiedRow < 0) 0 else maxOccupiedRow + 1,
            dividerRows = dividerRows,
            items = placed,
        )
    }

    fun toPixelLayout(
        placement: ServiceGridPlacement,
        cellSizePx: Float,
        dividerRowHeightPx: Float,
        gapPx: Float,
    ): ServicePixelLayout {
        if (placement.totalRows == 0 || placement.items.isEmpty()) {
            return ServicePixelLayout(
                placement = placement,
                cellSizePx = cellSizePx,
                dividerRowHeightPx = dividerRowHeightPx,
                gapPx = gapPx,
                totalHeightPx = 0f,
                rectsById = emptyMap(),
            )
        }

        val rowTop = FloatArray(placement.totalRows)
        val rowHeight = FloatArray(placement.totalRows)
        var y = 0f
        for (r in 0 until placement.totalRows) {
            rowTop[r] = y
            val h = if (r in placement.dividerRows) dividerRowHeightPx else cellSizePx
            rowHeight[r] = h
            y += h
            if (r < placement.totalRows - 1) {
                y += gapPx
            }
        }

        val rects = LinkedHashMap<String, PixelRect>(placement.items.size)
        for (placed in placement.items) {
            val left = placed.col * (cellSizePx + gapPx)
            val width = placed.colSpan * cellSizePx + (placed.colSpan - 1) * gapPx
            val top = rowTop[placed.row]
            val endRow = (placed.row + placed.rowSpan - 1).coerceAtMost(placement.totalRows - 1)
            val bottom = rowTop[endRow] + rowHeight[endRow]
            rects[placed.item.id] = PixelRect(
                left = left,
                top = top,
                width = width,
                height = (bottom - top).coerceAtLeast(1f),
            )
        }

        return ServicePixelLayout(
            placement = placement,
            cellSizePx = cellSizePx,
            dividerRowHeightPx = dividerRowHeightPx,
            gapPx = gapPx,
            totalHeightPx = y,
            rectsById = rects,
        )
    }

    /**
     * 将列表中 [fromIndex] 位置的卡片移动到 [toIndex]，返回新列表（越界时安全返回原列表）。
     */
    fun moveItem(
        items: List<ServiceLayoutItem>,
        fromIndex: Int,
        toIndex: Int,
    ): List<ServiceLayoutItem> {
        if (fromIndex == toIndex) return items
        if (fromIndex !in items.indices || toIndex !in items.indices) return items
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    /**
     * 基于「候选索引真实落点」求解拖拽目标索引。
     *
     * 对每个候选插入位计算移动后被拖卡片的实际像素槽位，选出距离手指中心最近的槽位，
     * 并引入 [hysteresisPx] 迟滞阈值防止相邻不同比例卡片之间反复抖动切换。
     */
    fun resolveDragTargetIndex(
        items: List<ServiceLayoutItem>,
        draggedId: String,
        dragCenterX: Float,
        dragCenterY: Float,
        columns: Int,
        cellSizePx: Float,
        dividerRowHeightPx: Float,
        gapPx: Float,
        hysteresisPx: Float = cellSizePx * 0.16f,
    ): Int {
        val currentIndex = items.indexOfFirst { it.id == draggedId }
        if (currentIndex < 0 || items.size <= 1) return currentIndex

        fun slotScore(candidateIndex: Int): Pair<Float, Boolean> {
            val candidateList = moveItem(items, currentIndex, candidateIndex)
            val pixelLayout = toPixelLayout(
                placement = place(candidateList, columns),
                cellSizePx = cellSizePx,
                dividerRowHeightPx = dividerRowHeightPx,
                gapPx = gapPx,
            )
            val rect = pixelLayout.rectsById[draggedId] ?: return Float.MAX_VALUE to false
            val dist = hypot(dragCenterX - rect.centerX, dragCenterY - rect.centerY)
            return dist to rect.contains(dragCenterX, dragCenterY)
        }

        val (currentDist, currentContains) = slotScore(currentIndex)
        var bestIndex = currentIndex
        var bestEffectiveScore = currentDist - if (currentContains) cellSizePx * 0.12f else 0f
        var bestRawDist = currentDist

        for (candidateIdx in items.indices) {
            if (candidateIdx == currentIndex) continue
            val (dist, contains) = slotScore(candidateIdx)
            val effectiveScore = dist - if (contains) cellSizePx * 0.12f else 0f
            if (effectiveScore < bestEffectiveScore) {
                bestEffectiveScore = effectiveScore
                bestRawDist = dist
                bestIndex = candidateIdx
            }
        }

        if (bestIndex == currentIndex) return currentIndex
        val improvement = currentDist - bestRawDist
        return if (improvement > hysteresisPx || (!currentContains && bestRawDist < currentDist)) {
            bestIndex
        } else {
            currentIndex
        }
    }

    /**
     * 根据右下角缩放手柄的实时目标宽高，从 [supportedSpans] 中吸附最接近的合法比例。
     */
    fun snapSpanForTargetSize(
        supportedSpans: List<ServiceCardSpan>,
        targetWidthPx: Float,
        targetHeightPx: Float,
        columns: Int,
        cellSizePx: Float,
        gapPx: Float,
    ): ServiceCardSpan {
        require(supportedSpans.isNotEmpty()) { "supportedSpans must not be empty" }
        val safeCols = columns.coerceAtLeast(2)
        return supportedSpans.minBy { span ->
            val effectiveCols = min(span.cols, safeCols)
            val w = effectiveCols * cellSizePx + (effectiveCols - 1) * gapPx
            val h = span.rows * cellSizePx + (span.rows - 1) * gapPx
            val dx = abs(targetWidthPx - w)
            val dy = abs(targetHeightPx - h)
            // 对垂直和水平偏差等权计算欧氏距离
            hypot(dx, dy)
        }
    }

    /**
     * 规范化持久化布局：
     * - 去重非多实例卡片；
     * - 校验比例合法性；
     * - 自动追加应用新版本引入的未见过业务卡片（不复活用户手动删掉的旧卡片）。
     */
    fun sanitizeConfig(raw: ServiceLayoutConfig?): ServiceLayoutConfig {
        if (raw == null) return ServiceLayoutConfig.defaultConfig()

        val seenIds = mutableSetOf<String>()
        val seenSingleTypes = mutableSetOf<ServiceCardType>()
        val cleaned = mutableListOf<ServiceLayoutItem>()

        for (item in raw.items) {
            if (item.id.isBlank() || item.id in seenIds) continue
            if (!item.type.allowMultiple && item.type in seenSingleTypes) continue
            seenIds.add(item.id)
            if (!item.type.allowMultiple) seenSingleTypes.add(item.type)
            cleaned.add(
                item.copy(
                    span = item.type.normalizeSpan(item.span),
                    customTitle = item.customTitle?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
        }

        val knownSet = raw.knownFunctionalTypes.toMutableSet()
        for (type in ServiceCardType.functionalTypes) {
            if (type !in knownSet) {
                knownSet.add(type)
                if (type !in seenSingleTypes) {
                    seenSingleTypes.add(type)
                    val newItem = ServiceLayoutItem(
                        id = type.name,
                        type = type,
                        span = type.defaultSpan,
                    )
                    when (type) {
                        ServiceCardType.WEATHER -> cleaned.add(0, newItem)
                        ServiceCardType.NOW_ACTION -> {
                            val insertAt = if (cleaned.firstOrNull()?.type == ServiceCardType.WEATHER) 1 else 0
                            cleaned.add(insertAt, newItem)
                        }
                        else -> cleaned.add(newItem)
                    }
                }
            }
        }

        // v1 -> v2 迁移：将默认新加入的天气卡片置顶到最上方
        if (raw.schemaVersion < 2) {
            val weatherIdx = cleaned.indexOfFirst { it.type == ServiceCardType.WEATHER }
            if (weatherIdx > 0) {
                val weatherItem = cleaned.removeAt(weatherIdx)
                cleaned.add(0, weatherItem)
            }
        }

        return ServiceLayoutConfig(
            schemaVersion = ServiceLayoutConfig.CURRENT_SCHEMA_VERSION,
            items = cleaned,
            knownFunctionalTypes = ServiceCardType.functionalTypes,
        )
    }
}
