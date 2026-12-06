package com.wild0408.nanxinshiguang.core.platform

import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import androidx.core.graphics.toColorInt
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.common.AppStrings
import com.wild0408.nanxinshiguang.core.common.IcsExportTool
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWithWeeks
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val TAG = "CalendarAccountManager"

/**
 * 系统日历同步后的实际写入与回读校验结果。
 */
data class CalendarSyncReport(
    val inserted: Int,
    val updated: Int,
    val deleted: Int,
    val failed: Int,
    val verified: Boolean,
    val accountName: String?,
)

object CalendarAccountManager : KoinComponent {

    private const val ACCOUNT_TYPE = CalendarContract.ACCOUNT_TYPE_LOCAL

    // 通过 Koin 动态注入全局 Application Context
    private val context: Context by inject()

    private suspend fun getOrCreateCalendarId(): Long {
        val contentResolver = context.contentResolver
        val accountName = "${context.packageName}.account"

        val projection = arrayOf(Calendars._ID)
        val selection = "${Calendars.ACCOUNT_NAME} = ? AND ${Calendars.ACCOUNT_TYPE} = ?"
        val selectionArgs = arrayOf(accountName, ACCOUNT_TYPE)

        val cursor: Cursor? = contentResolver.query(Calendars.CONTENT_URI, projection, selection, selectionArgs, null)
        cursor?.use {
            if (it.moveToFirst()) return it.getLong(0)
        }

        val calendarDisplayName = AppStrings.get(R.string.app_name)
        val values = ContentValues().apply {
            put(Calendars.ACCOUNT_NAME, accountName)
            put(Calendars.ACCOUNT_TYPE, ACCOUNT_TYPE)
            put(Calendars.NAME, accountName)
            put(Calendars.CALENDAR_DISPLAY_NAME, calendarDisplayName)
            put(Calendars.CALENDAR_COLOR, "#4285F4".toColorInt())
            put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER)
            put(Calendars.OWNER_ACCOUNT, accountName)
            put(Calendars.VISIBLE, 1)
            put(Calendars.SYNC_EVENTS, 1)
            put(Calendars.CALENDAR_TIME_ZONE, java.util.TimeZone.getDefault().id)
            put(Calendars.CAN_ORGANIZER_RESPOND, 1)
        }

        val uri: Uri = Calendars.CONTENT_URI.buildUpon()
            .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
            .appendQueryParameter(Calendars.ACCOUNT_NAME, accountName)
            .appendQueryParameter(Calendars.ACCOUNT_TYPE, ACCOUNT_TYPE)
            .build()

        return try {
            val resultUri = contentResolver.insert(uri, values)
            resultUri?.let { ContentUris.parseId(it) } ?: -1L
        } catch (e: Exception) {
            AppLog.e(TAG, "创建或获取日历账户失败", e)
            -1L
        }
    }

    suspend fun syncCurrentTableToSystemCalendar(
        courses: List<CourseWithWeeks>,
        getTimeSlotsForDate: suspend (LocalDate) -> List<TimeSlot>,
        semesterStartDate: LocalDate,
        semesterTotalWeeks: Int,
        firstDayOfWeekInt: Int,
        alarmMinutes: Int?,
        skippedDates: Set<String>?,
    ): Boolean = syncCurrentTableToSystemCalendarReport(
        courses = courses,
        getTimeSlotsForDate = getTimeSlotsForDate,
        semesterStartDate = semesterStartDate,
        semesterTotalWeeks = semesterTotalWeeks,
        firstDayOfWeekInt = firstDayOfWeekInt,
        alarmMinutes = alarmMinutes,
        skippedDates = skippedDates,
    ).verified

    /**
     * 同步系统日历并回读校验写入结果。
     */
    suspend fun syncCurrentTableToSystemCalendarReport(
        courses: List<CourseWithWeeks>,
        getTimeSlotsForDate: suspend (LocalDate) -> List<TimeSlot>,
        semesterStartDate: LocalDate,
        semesterTotalWeeks: Int,
        firstDayOfWeekInt: Int,
        alarmMinutes: Int?,
        skippedDates: Set<String>?,
    ): CalendarSyncReport {
        return withContext(Dispatchers.IO) {
            try {
                val calendarId = getOrCreateCalendarId()
                if (calendarId == -1L) {
                    return@withContext CalendarSyncReport(0, 0, 0, 1, false, null)
                }

                val resolver = context.contentResolver
                val accountName = "${context.packageName}.account"
                val deleted = resolver.delete(
                    CalendarContract.Events.CONTENT_URI,
                    "${CalendarContract.Events.CALENDAR_ID} = ?",
                    arrayOf(calendarId.toString()),
                )

                if (semesterTotalWeeks <= 0 || courses.isEmpty()) {
                    return@withContext CalendarSyncReport(
                        inserted = 0,
                        updated = 0,
                        deleted = deleted,
                        failed = 0,
                        verified = verifyEventCount(calendarId, 0),
                        accountName = accountName,
                    )
                }

                val ops = ArrayList<ContentProviderOperation>()
                val timeZone = TimeZone.currentSystemDefault()

                IcsExportTool.processCourseInstances(
                    courses = courses,
                    getTimeSlotsForDate = getTimeSlotsForDate,
                    semesterStartDate = semesterStartDate,
                    semesterTotalWeeks = semesterTotalWeeks,
                    firstDayOfWeekInt = firstDayOfWeekInt,
                    skippedDates = skippedDates,
                ) { course, start, end, _ ->
                    val startMillis = start.toInstant(timeZone).toEpochMilliseconds()
                    val endMillis = end.toInstant(timeZone).toEpochMilliseconds()
                    val eventOpIndex = ops.size
                    val teacherDescription = if (course.teacher.isNotBlank()) {
                        AppStrings.get(R.string.course_teacher_prefix, course.teacher)
                    } else ""

                    ops.add(ContentProviderOperation.newInsert(CalendarContract.Events.CONTENT_URI)
                        .withValue(CalendarContract.Events.CALENDAR_ID, calendarId)
                        .withValue(CalendarContract.Events.TITLE, course.name)
                        .withValue(CalendarContract.Events.EVENT_LOCATION, course.position)
                        .withValue(CalendarContract.Events.DESCRIPTION, teacherDescription)
                        .withValue(CalendarContract.Events.DTSTART, startMillis)
                        .withValue(CalendarContract.Events.DTEND, endMillis)
                        .withValue(CalendarContract.Events.EVENT_TIMEZONE, timeZone.id)
                        .withValue(CalendarContract.Events.HAS_ALARM, if (alarmMinutes != null) 1 else 0)
                        .build())

                    if (alarmMinutes != null && alarmMinutes in 0..60) {
                        ops.add(ContentProviderOperation.newInsert(CalendarContract.Reminders.CONTENT_URI)
                            .withValueBackReference(CalendarContract.Reminders.EVENT_ID, eventOpIndex)
                            .withValue(CalendarContract.Reminders.MINUTES, alarmMinutes)
                            .withValue(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                            .build())
                    }
                }

                val expectedEvents = ops.count { it.uri == CalendarContract.Events.CONTENT_URI }
                if (ops.isNotEmpty()) {
                    resolver.applyBatch(CalendarContract.AUTHORITY, ops)
                }
                val verified = verifyEventCount(calendarId, expectedEvents)
                CalendarSyncReport(
                    inserted = expectedEvents,
                    updated = 0,
                    deleted = deleted,
                    failed = if (verified) 0 else expectedEvents,
                    verified = verified,
                    accountName = accountName,
                )
            } catch (e: Exception) {
                AppLog.e(TAG, "同步系统日历失败", e)
                CalendarSyncReport(0, 0, 0, 1, false, null)
            }
        }
    }

    private fun verifyEventCount(calendarId: Long, expectedCount: Int): Boolean {
        val projection = arrayOf(CalendarContract.Events._ID)
        val selection = "${CalendarContract.Events.CALENDAR_ID} = ?"
        val args = arrayOf(calendarId.toString())
        val cursor = context.contentResolver.query(
            CalendarContract.Events.CONTENT_URI,
            projection,
            selection,
            args,
            null,
        ) ?: return false
        cursor.use {
            var actualCount = 0
            while (it.moveToNext()) actualCount++
            return actualCount == expectedCount
        }
    }
}
