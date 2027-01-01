package com.wild0408.nanxinshiguang.feature.settings.data

import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleTimeSlotModel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.ExperimentalSerializationApi
import okio.FileSystem
import okio.SYSTEM
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SharedWebDavBackupTest {

    @Test
    fun interruptedUploadOrBadReadbackDoesNotPublishManifest() = runBlocking {
        val modules = linkedMapOf("course" to byteArrayOf(1), "style" to byteArrayOf(2))
        val remote = mutableMapOf("Backup/meta.json" to "previous".encodeToByteArray())
        val uploaded = publishModules(modules, "new", { data, path ->
            if (path.contains("style-")) false else { remote[path] = data; true }
        }, remote::get)
        assertTrue(!uploaded)
        assertEquals("previous", remote.getValue("Backup/meta.json").decodeToString())
        assertTrue(!publishModules(modules, "new", { data, path -> remote[path] = data; true }, { byteArrayOf(3) }))
        assertEquals("previous", remote.getValue("Backup/meta.json").decodeToString())
        assertTrue(publishModules(modules, "new", { data, path -> remote[path] = data; true }, remote::get))
        assertEquals("new", remote.getValue("Backup/meta.json").decodeToString())
        assertEquals("Backup/course.cbor", backupModulePath("course", null))
    }

    @Test
    fun backgroundImportDoesNotSwitchOrReplaceSameNamedPersonalTable() = runBlocking {
        val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "portal_test_${Random.nextInt()}"
        FileSystem.SYSTEM.createDirectories(dir)
        try {
            val repo = MultiplatformScheduleRepository(filesDir = dir)
            val personal = repo.createTable("2026-2027-1")
            val target = repo.importPortalSchedule(personal.name, "2026-09-07", 18, emptyList(), emptyList(), activate = false)
            assertTrue(target.id != personal.id)
            assertEquals(personal.id, repo.state.value.activeTableId)
            val envelope = assertNotNull(repo.exportAllTablesBackupEnvelope())
            val before = repo.state.value
            assertTrue(repo.restoreAllTablesBackupEnvelope(envelope.copy(allTables = emptyList())).isFailure)
            assertTrue(repo.restoreAllTablesBackupEnvelope(envelope.copy(allTables = envelope.allTables + envelope.allTables)).isFailure)
            assertEquals(before, repo.state.value)
        } finally {
            FileSystem.SYSTEM.deleteRecursively(dir)
        }
    }


    @OptIn(ExperimentalSerializationApi::class)
    @Test
    fun exportAndRestoreBackupEnvelopeRoundTripsTablesAndCourses() = runBlocking {
        val dir1 = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "nanxin_webdav_test_src_${Random.nextInt(100000)}"
        val dir2 = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "nanxin_webdav_test_dst_${Random.nextInt(100000)}"
        FileSystem.SYSTEM.createDirectories(dir1)
        FileSystem.SYSTEM.createDirectories(dir2)
        try {
            val src = MultiplatformScheduleRepository(filesDir = dir1)
            src.ensureLoaded()
            val table = src.importPortalSchedule(
                semesterName = "2026-2027-1",
                semesterStartDateIso = "2026-09-07",
                totalWeeks = 18,
                timeSlots = listOf(
                    ScheduleTimeSlotModel(1, "08:00", "08:45"),
                    ScheduleTimeSlotModel(2, "08:55", "09:40"),
                ),
                courses = listOf(
                    ScheduleCourseItem(
                        id = "c1",
                        name = "大气动力学",
                        teacher = "李教授",
                        position = "气象楼 201",
                        day = 2,
                        startSection = 1,
                        endSection = 2,
                        colorInt = 3,
                        weeks = listOf(1, 2, 3, 4),
                    ),
                ),
            )
            val envelope = src.exportAllTablesBackupEnvelope()
            assertNotNull(envelope)
            assertEquals(table.id, envelope.currentCourseTableId)

            val bytes = CourseImportExport.cbor.encodeToByteArray(
                CourseImportExport.TotalAppBackupEnvelope.serializer(),
                envelope,
            )
            val decoded = CourseImportExport.cbor.decodeFromByteArray(
                CourseImportExport.TotalAppBackupEnvelope.serializer(),
                bytes,
            )

            val dst = MultiplatformScheduleRepository(filesDir = dir2)
            val restoreResult = dst.restoreAllTablesBackupEnvelope(decoded)
            assertTrue(restoreResult.isSuccess)
            assertEquals(envelope.allTables.size, restoreResult.getOrThrow())
            assertEquals(table.id, dst.state.value.activeTableId)
            assertEquals("2026-2027-1", dst.state.value.activeTable?.name)
            assertEquals(1, dst.state.value.activeCourses.size)
            assertEquals("大气动力学", dst.state.value.activeCourses.first().name)
            assertEquals(2, dst.state.value.timeSlots.size)
        } finally {
            FileSystem.SYSTEM.deleteRecursively(dir1)
            FileSystem.SYSTEM.deleteRecursively(dir2)
        }
    }
}
