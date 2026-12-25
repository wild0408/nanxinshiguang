package com.wild0408.nanxinshiguang.feature.schedule.data

import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.SYSTEM
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class MultiplatformTimeScheduleTest {

    @Test
    fun createSwitchAndCombineTimeSchedulesPersistsAcrossReload() = runBlocking {
        val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "nanxin_timeslots_${Random.nextInt(100000)}"
        FileSystem.SYSTEM.createDirectories(dir)
        try {
            val repo = MultiplatformScheduleRepository(filesDir = dir)
            repo.ensureLoaded()

            val winterSlots = listOf(
                ScheduleTimeSlotModel(1, "08:30", "09:15"),
                ScheduleTimeSlotModel(2, "09:25", "10:10"),
            )
            val winter = repo.saveTimeSchedulePreset(
                id = null,
                name = "冬季作息",
                slots = winterSlots,
                isPublic = true,
            )
            repo.selectTimeSchedule(winter.id, "PUBLIC")
            assertEquals("冬季作息", repo.state.value.timeScheduleName)
            assertEquals("08:30", repo.state.value.timeSlots.first().startTime)

            val combo = repo.saveComboTimeSchedule(
                id = null,
                name = "冬夏组合",
                basePresetId = winter.id,
                ruleTargetPresetIds = listOf(DEFAULT_TIME_SCHEDULE_ID),
            )
            repo.selectTimeSchedule(combo.id, "COMBO")
            assertEquals("COMBO", repo.state.value.activeTimeScheduleType)
            assertEquals("冬夏组合", repo.state.value.timeScheduleName)

            val reloaded = MultiplatformScheduleRepository(filesDir = dir)
            reloaded.ensureLoaded()
            assertEquals(2, reloaded.state.value.effectivePresets.size)
            assertEquals(1, reloaded.state.value.comboTimeSchedules.size)
            assertEquals(combo.id, reloaded.state.value.activeTimeScheduleId)
            assertEquals("08:30", reloaded.state.value.timeSlots.first().startTime)
        } finally {
            FileSystem.SYSTEM.deleteRecursively(dir)
        }
    }
}
