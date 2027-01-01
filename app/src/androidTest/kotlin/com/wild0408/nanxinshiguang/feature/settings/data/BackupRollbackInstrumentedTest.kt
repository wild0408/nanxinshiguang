package com.wild0408.nanxinshiguang.feature.settings.data

import androidx.room3.Room
import androidx.room3.withWriteTransaction
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wild0408.nanxinshiguang.core.storage.db.main.Course
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTable
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWeek
import com.wild0408.nanxinshiguang.core.storage.db.main.MainAppDatabase
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport.CourseTableImportModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupRollbackInstrumentedTest {
    @Test
    fun secondTableFailureRollsBackCascadeAndFirstTable() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder<MainAppDatabase>(
            context = InstrumentationRegistry.getInstrumentation().targetContext,
        ).setDriver(AndroidSQLiteDriver()).build()
        try {
            val original = CourseTable("original", "本地课表", 1L)
            db.courseTableDao().insert(original)
            val course = Course("old", original.id, "物理", "", "", 1, 1, 2, false, null, null, 0)
            db.courseDao().insertAll(listOf(course))
            db.courseWeekDao().insertAll(listOf(CourseWeek(course.id, 1)))
            val tables = listOf("first", "second").map {
                CourseTable(it, it, 2L) to CourseTableImportModel(emptyList())
            }
            val result = runCatching {
                db.replaceAllCourseTables(tables) { id, _ ->
                    db.withWriteTransaction {
                        if (id == "second") error("模拟第二张课表失败")
                        db.courseDao().insertAll(listOf(course.copy(courseTableId = id)))
                    }
                }
            }
            assertEquals("模拟第二张课表失败", result.exceptionOrNull()?.message)
            assertNull(db.courseTableDao().getCourseTableById("first"))
            assertEquals(original, db.courseTableDao().getCourseTableById(original.id))
            val restored = db.courseDao().coursesWithWeeksOnce(original.id).single()
            assertEquals(course, restored.course)
            assertEquals(1, restored.weeks.single().weekNumber)
        } finally {
            db.close()
        }
    }
}
