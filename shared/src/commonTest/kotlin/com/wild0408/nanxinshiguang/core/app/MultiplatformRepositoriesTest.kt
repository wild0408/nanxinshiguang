package com.wild0408.nanxinshiguang.core.app

import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleRepository
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherApi
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherRepository
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherSnapshot
import com.wild0408.nanxinshiguang.feature.servicehub.data.RainRadarFrame
import com.wild0408.nanxinshiguang.feature.servicehub.data.RainRadarSnapshot
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardSpan
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardType
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutPreset
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutRepository
import com.wild0408.nanxinshiguang.feature.servicehub.data.WEATHER_CACHE_TTL_MS
import com.wild0408.nanxinshiguang.feature.settings.data.MultiplatformAppPrefsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MultiplatformRepositoriesTest {

    private val fs = FileSystem.SYSTEM

    private fun withTempDir(block: suspend CoroutineScope.(Path) -> Unit) = runBlocking {
        val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "nanxin_mp_repo_test_${randomUuidV4()}"
        fs.createDirectories(dir)
        try {
            block(dir)
        } finally {
            runCatching { fs.deleteRecursively(dir) }
        }
    }

    @Test
    fun appPrefsRoundTripAndResetStyle() = withTempDir { dir ->
        val repo1 = MultiplatformAppPrefsRepository(filesDir = dir)
        repo1.ensureLoaded()
        repo1.update {
            it.copy(
                themeModeName = "DARK",
                materialLevelName = "Liquid",
                trueProgressiveBlur = false,
                showWeekends = true,
                sectionHeightDp = 82f,
                hideGridLines = true,
            )
        }

        val repo2 = MultiplatformAppPrefsRepository(filesDir = dir)
        repo2.ensureLoaded()
        val reloaded = repo2.state.value
        assertEquals("DARK", reloaded.themeModeName)
        assertEquals("Liquid", reloaded.materialLevelName)
        assertFalse(reloaded.trueProgressiveBlur)
        assertTrue(reloaded.showWeekends)
        assertEquals(82f, reloaded.sectionHeightDp)
        assertTrue(reloaded.hideGridLines)

        repo2.resetStyle()
        assertEquals(66f, repo2.state.value.sectionHeightDp)
        assertFalse(repo2.state.value.hideGridLines)
        // 外观设置不应被课表样式重置清除
        assertEquals("DARK", repo2.state.value.themeModeName)
    }

    @Test
    fun scheduleRepositoryPersistsTablesAndCourses() = withTempDir { dir ->
        val repo1 = MultiplatformScheduleRepository(filesDir = dir)
        repo1.ensureLoaded()
        assertTrue(repo1.state.value.tables.isNotEmpty())
        assertTrue(repo1.state.value.activeCourses.isEmpty())

        val created = repo1.createTable("2026 秋季课表")
        assertEquals(created.id, repo1.state.value.activeTableId)
        assertTrue(repo1.state.value.activeCourses.isEmpty())

        repo1.saveCourseInstances(
            originalCourseName = null,
            newCourseName = "气象雷达原理",
            instances = listOf(
                ScheduleCourseItem(
                    id = "c_radar_1",
                    name = "气象雷达原理",
                    teacher = "林教授",
                    position = "气象楼 401",
                    day = 2,
                    startSection = 3,
                    endSection = 4,
                    colorInt = 2,
                    weeks = (1..12).toList(),
                ),
            ),
        )
        repo1.renameTable(created.id, "2026 秋季主课表")

        val repo2 = MultiplatformScheduleRepository(filesDir = dir)
        repo2.ensureLoaded()
        assertEquals(created.id, repo2.state.value.activeTableId)
        assertEquals("2026 秋季主课表", repo2.state.value.activeTable?.name)
        assertEquals(1, repo2.state.value.activeCourses.size)
        assertEquals("气象雷达原理", repo2.state.value.activeCourses.first().name)

        repo2.deleteCourseById("c_radar_1")
        assertTrue(repo2.state.value.activeCourses.isEmpty())

        repo2.deleteTable(created.id)
        assertEquals(1, repo2.state.value.tables.size)
    }

    @Test
    fun scheduleRepositoryExportsAndImportsCourseTableJson() = withTempDir { dir ->
        val repo = MultiplatformScheduleRepository(filesDir = dir)
        repo.ensureLoaded()
        repo.saveCourseInstances(
            originalCourseName = null,
            newCourseName = "数值天气预报",
            instances = listOf(
                ScheduleCourseItem(
                    id = "c_nwp_1",
                    name = "数值天气预报",
                    teacher = "王教授",
                    position = "学科一号楼",
                    day = 2,
                    startSection = 3,
                    endSection = 4,
                    colorInt = 3,
                    weeks = listOf(1, 2, 3, 4),
                    remark = "实验课",
                ),
            ),
        )
        val exported = repo.exportCurrentTableJson()
        assertTrue(exported.contains("数值天气预报"))

        val imported = repo.importTableJson(exported, preferredName = "导入课表").getOrThrow()
        assertEquals("导入课表", imported.name)
        assertEquals(imported.id, repo.state.value.activeTableId)
        assertEquals(1, repo.state.value.activeCourses.size)
        assertEquals("数值天气预报", repo.state.value.activeCourses.first().name)
        assertEquals(3, repo.state.value.activeCourses.first().colorInt)

        repo.updateTimeSlots(
            repo.state.value.timeSlots.mapIndexed { index, slot ->
                if (index == 0) slot.copy(startTime = "08:05") else slot
            },
        )
        assertEquals("08:05", repo.state.value.timeSlots.first().startTime)
        val snapshot = repo.state.value
        val tableId = snapshot.activeTable!!.id
        repo.updateTimeSlots(snapshot.timeSlots, "夏季作息", snapshot)
        kotlin.test.assertFailsWith<IllegalStateException> {
            repo.applyScheduleEdit(snapshot, tableId) { emptyList() }
        }
        assertEquals(snapshot.activeCourses, repo.state.value.activeCourses)
        repo.applyScheduleEdit(repo.state.value, tableId) { emptyList() }
        val reopened = MultiplatformScheduleRepository(filesDir = dir)
        reopened.ensureLoaded()
        assertEquals("夏季作息", reopened.state.value.timeScheduleName)
        assertEquals(emptyList(), reopened.state.value.activeCourses)
    }

    @Test
    fun serviceLayoutRepositoryPersistsEditsAndShareCodes() = withTempDir { dir ->
        val repo1 = ServiceLayoutRepository(filesDir = dir)
        repo1.ensureLoaded()
        val initialCount = repo1.items.value.size
        assertTrue(initialCount > 0)

        val header = repo1.addSectionHeader(presetKey = null, customTitle = "常用工具")
        repo1.renameSectionHeader(header.id, "高频校园")
        val weatherItem = repo1.items.value.firstOrNull { it.type == ServiceCardType.WEATHER }
        assertNotNull(weatherItem)
        repo1.resizeItem(weatherItem.id, ServiceCardSpan.FOUR_BY_TWO)

        val shareCode = repo1.exportShareCode()
        assertTrue(shareCode.isNotBlank())

        val repo2 = ServiceLayoutRepository(filesDir = dir)
        repo2.ensureLoaded()
        assertEquals("高频校园", repo2.items.value.firstOrNull { it.id == header.id }?.customTitle)
        assertEquals(
            ServiceCardSpan.FOUR_BY_TWO,
            repo2.items.value.firstOrNull { it.type == ServiceCardType.WEATHER }?.span,
        )

        repo2.applyPreset(ServiceLayoutPreset.MINIMAL_ICONS)
        assertTrue(repo2.importShareCode(shareCode))
        assertEquals(
            ServiceCardSpan.FOUR_BY_TWO,
            repo2.items.value.firstOrNull { it.type == ServiceCardType.WEATHER }?.span,
        )
    }

    @Test
    fun expressRepositoryPersistsImportManualAndPickup() = withTempDir { dir ->
        val repo1 = ExpressRepository(filesDir = dir)
        repo1.clockMillis = { 1_700_000_000_000L }
        repo1.ensureLoaded()

        val imported = repo1.importFromSmsText(
            "【圆通快递】尾号3861包裹已到南信大气象谷驿站，凭213-1-7599取件",
        )
        assertEquals(1, imported.matchedCount)
        assertEquals(1, imported.addedCount)

        val manual = repo1.addManualParcel("626377", "南信大气象谷驿站", "韵达快递")
        assertNotNull(manual)

        val repo2 = ExpressRepository(filesDir = dir)
        repo2.clockMillis = { 1_700_000_060_000L }
        repo2.ensureLoaded()
        assertEquals(2, repo2.state.value.parcels.size)

        val markedCount = repo2.markStationPickedUp("南信大气象谷驿站")
        assertEquals(2, markedCount)
        assertTrue(repo2.state.value.parcels.all { it.isPickedUp })

        repo2.clearPickedUp()
        assertTrue(repo2.state.value.parcels.isEmpty())
    }

    @Test
    fun weatherRepositoryCachesDiskAndRadarTiles() = withTempDir { dir ->
        var fetchCount = 0
        var tileFetchCount = 0
        var now = 1_700_000_000_000L

        val fakeApi = object : CampusWeatherApi {
            override suspend fun fetchNuistWeather(): CampusWeatherSnapshot {
                fetchCount++
                return CampusWeatherSnapshot(
                    temperatureC = 22.5,
                    apparentTempC = 21.8,
                    humidityPercent = 55,
                    windSpeedKmh = 9.0,
                    windDirectionDeg = 120,
                    pressureHpa = 1014.2,
                    dewPointC = 13.0,
                    weatherCode = 1,
                    isDay = true,
                    todayMaxC = 25.0,
                    todayMinC = 15.0,
                    todayPrecipProb = 10,
                    todaySunriseIso = "2026-12-23T06:55",
                    todaySunsetIso = "2026-12-23T17:02",
                    todayUvIndexMax = 4.2,
                    fetchedAtMillis = now,
                )
            }

            override suspend fun fetchRainRadar(): RainRadarSnapshot = RainRadarSnapshot(
                host = "https://tilecache.rainviewer.com",
                frames = listOf(RainRadarFrame(timeEpochSec = 1700000000L, path = "/v2/radar/1", isForecast = false)),
                fetchedAtMillis = now,
            )

            override suspend fun fetchTileBytes(url: String): ByteArray {
                tileFetchCount++
                return byteArrayOf(1, 2, 3, 4)
            }
        }

        val repo1 = CampusWeatherRepository(api = fakeApi, filesDir = dir).apply {
            clockMillis = { now }
        }
        repo1.ensureLoaded()
        assertEquals(1, fetchCount)
        assertEquals(22.5, repo1.state.value.snapshot?.temperatureC)

        // 重建仓库且未超过 TTL 时，直接复用磁盘缓存不触发网络请求
        now += 60_000L
        val repo2 = CampusWeatherRepository(api = fakeApi, filesDir = dir).apply {
            clockMillis = { now }
        }
        repo2.ensureLoaded()
        assertEquals(1, fetchCount)
        assertEquals(22.5, repo2.state.value.snapshot?.temperatureC)

        // 超过 TTL 后自动刷新
        now += WEATHER_CACHE_TTL_MS + 1_000L
        assertTrue(repo2.refresh(force = false))
        assertEquals(2, fetchCount)

        // 雷达与瓦片 LRU 缓存验证
        repo2.ensureRadarLoaded()
        assertNotNull(repo2.state.value.radarSnapshot)
        val tile1 = repo2.fetchCachedTileBytes("https://example.com/t1.png")
        val tile2 = repo2.fetchCachedTileBytes("https://example.com/t1.png")
        assertNotNull(tile1)
        assertContentEquals(tile1, tile2)
        assertEquals(1, tileFetchCount)
    }
}
