package com.wild0408.nanxinshiguang.feature.servicehub.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServiceLayoutEngineTest {

    @Test
    fun packsMixedTwoByTwoAndTwoByOneWithoutGaps() {
        val items = listOf(
            ServiceLayoutItem("card", ServiceCardType.CAMPUS_CARD, ServiceCardSpan.TWO_BY_TWO),
            ServiceLayoutItem("grade", ServiceCardType.GRADE, ServiceCardSpan.TWO_BY_ONE),
            ServiceLayoutItem("exam", ServiceCardType.EXAM, ServiceCardSpan.TWO_BY_ONE),
        )
        val placement = ServiceLayoutEngine.place(items, columns = 4)

        val card = assertNotNull(placement.findById("card"))
        val grade = assertNotNull(placement.findById("grade"))
        val exam = assertNotNull(placement.findById("exam"))

        assertEquals(0, card.col)
        assertEquals(0, card.row)
        assertEquals(2, grade.col)
        assertEquals(0, grade.row)
        assertEquals(2, exam.col)
        assertEquals(1, exam.row)
        assertEquals(2, placement.totalRows)
    }

    @Test
    fun sectionHeaderCreatesHardBoundaryAcrossRows() {
        val items = listOf(
            ServiceLayoutItem("card", ServiceCardType.CAMPUS_CARD, ServiceCardSpan.TWO_BY_TWO),
            ServiceLayoutItem("grade", ServiceCardType.GRADE, ServiceCardSpan.TWO_BY_ONE),
            ServiceLayoutItem(
                id = "sec_life",
                type = ServiceCardType.SECTION_HEADER,
                span = ServiceCardSpan.FOUR_BY_ONE,
                sectionPresetKey = ServiceSectionPresets.CAMPUS_LIFE,
            ),
            ServiceLayoutItem("express", ServiceCardType.EXPRESS, ServiceCardSpan.TWO_BY_ONE),
        )

        val placement = ServiceLayoutEngine.place(items, columns = 4)
        val header = assertNotNull(placement.findById("sec_life"))
        val express = assertNotNull(placement.findById("express"))

        assertEquals(2, header.row)
        assertEquals(4, header.colSpan)
        assertTrue(2 in placement.dividerRows)
        // express 位于分隔条之后，不能倒灌到 row=1 的右侧空位
        assertEquals(3, express.row)
        assertEquals(0, express.col)
    }

    @Test
    fun resolveDragTargetIndexFindsTargetSlotCleanly() {
        val items = listOf(
            ServiceLayoutItem("a", ServiceCardType.CAMPUS_CARD, ServiceCardSpan.TWO_BY_ONE),
            ServiceLayoutItem("b", ServiceCardType.ELECTRICITY, ServiceCardSpan.TWO_BY_ONE),
            ServiceLayoutItem("c", ServiceCardType.GRADE, ServiceCardSpan.TWO_BY_ONE),
            ServiceLayoutItem("d", ServiceCardType.EXAM, ServiceCardSpan.TWO_BY_ONE),
        )
        val cell = 80f
        val gap = 10f
        val divider = 32f
        val layout = ServiceLayoutEngine.toPixelLayout(
            placement = ServiceLayoutEngine.place(items, columns = 4),
            cellSizePx = cell,
            dividerRowHeightPx = divider,
            gapPx = gap,
        )
        val dRect = assertNotNull(layout.rectsById["d"])

        val targetIdx = ServiceLayoutEngine.resolveDragTargetIndex(
            items = items,
            draggedId = "a",
            dragCenterX = dRect.centerX,
            dragCenterY = dRect.centerY,
            columns = 4,
            cellSizePx = cell,
            dividerRowHeightPx = divider,
            gapPx = gap,
        )
        assertEquals(3, targetIdx)
    }

    @Test
    fun snapSpanForTargetSizePicksClosestSupportedSpan() {
        val spans = ServiceCardType.EXPRESS.supportedSpans
        val cell = 80f
        val gap = 10f

        assertEquals(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceLayoutEngine.snapSpanForTargetSize(spans, 78f, 82f, 4, cell, gap),
        )
        assertEquals(
            ServiceCardSpan.TWO_BY_TWO,
            ServiceLayoutEngine.snapSpanForTargetSize(spans, 172f, 168f, 4, cell, gap),
        )
        assertEquals(
            ServiceCardSpan.FOUR_BY_TWO,
            ServiceLayoutEngine.snapSpanForTargetSize(spans, 350f, 175f, 4, cell, gap),
        )
    }

    @Test
    fun sanitizeConfigPreservesManualDeletionAndAppendsNewTypes() {
        val knownBeforeUpdate = ServiceCardType.functionalTypes.filterNot {
            it == ServiceCardType.EXPRESS || it == ServiceCardType.WEATHER
        }
        // 假设用户主动删掉了 LIBRARY，而 EXPRESS 和 WEATHER 是新版本新增的卡片
        val persisted = ServiceLayoutConfig(
            schemaVersion = 1,
            items = listOf(
                ServiceLayoutItem(ServiceCardType.CAMPUS_CARD.name, ServiceCardType.CAMPUS_CARD, ServiceCardSpan.FOUR_BY_THREE),
            ),
            knownFunctionalTypes = knownBeforeUpdate,
        )
        val sanitized = ServiceLayoutEngine.sanitizeConfig(persisted)
        val types = sanitized.items.map { it.type }

        // 新版本引入的 WEATHER 默认置顶
        assertEquals(ServiceCardType.WEATHER, sanitized.items.first().type)
        // 非法比例 4×3 对 CAMPUS_CARD 应自动回退到 defaultSpan (2×2)
        assertEquals(
            ServiceCardSpan.TWO_BY_TWO,
            sanitized.items.first { it.type == ServiceCardType.CAMPUS_CARD }.span,
        )
        // 用户删掉的 LIBRARY 不复活
        assertFalse(ServiceCardType.LIBRARY in types)
        // 新版本引入的 EXPRESS 自动追加
        assertTrue(ServiceCardType.EXPRESS in types)
        // 默认布局首位同样为 WEATHER
        assertEquals(ServiceCardType.WEATHER, ServiceLayoutConfig.defaultItems().first().type)
    }

    @Test
    fun repositoryPersistsMutationsAndReset() = runBlocking {
        val tempDir = Files.createTempDirectory("service_layout_repo_test").toFile()
        try {
            val dispatchers = object : AppDispatchers {
                override val io = Dispatchers.Unconfined
                override val default = Dispatchers.Unconfined
                override val main = Dispatchers.Unconfined
            }
            val repo = ServiceLayoutRepository(tempDir.toOkioPath(), dispatchers)
            repo.ensureLoaded()
            val initialSize = repo.items.value.size
            assertTrue(initialSize >= 15)

            // 删除一张卡并调整另一张卡比例
            assertNotNull(repo.removeItem(ServiceCardType.LIBRARY.name))
            assertEquals(initialSize - 1, repo.items.value.size)
            repo.resizeItem(ServiceCardType.EXPRESS.name, ServiceCardSpan.FOUR_BY_TWO)
            assertEquals(
                ServiceCardSpan.FOUR_BY_TWO,
                repo.items.value.first { it.type == ServiceCardType.EXPRESS }.span,
            )

            // 添加自定义分组并重命名
            val customSec = repo.addSectionHeader(customTitle = "每天必看")
            repo.renameSectionHeader(customSec.id, "高频服务")

            // 重新构造仓库验证磁盘持久化
            val reloaded = ServiceLayoutRepository(tempDir.toOkioPath(), dispatchers)
            reloaded.ensureLoaded()
            assertNull(reloaded.items.value.firstOrNull { it.type == ServiceCardType.LIBRARY })
            assertEquals(
                ServiceCardSpan.FOUR_BY_TWO,
                reloaded.items.value.first { it.type == ServiceCardType.EXPRESS }.span,
            )
            assertEquals(
                "高频服务",
                reloaded.items.value.first { it.id == customSec.id }.customTitle,
            )

            // 恢复默认布局
            reloaded.resetToDefault()
            assertEquals(ServiceLayoutConfig.defaultItems(), reloaded.items.value)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
