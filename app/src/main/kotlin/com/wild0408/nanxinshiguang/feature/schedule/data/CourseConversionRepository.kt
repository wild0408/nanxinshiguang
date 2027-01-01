package com.wild0408.nanxinshiguang.feature.schedule.data

import androidx.room3.withWriteTransaction
import com.wild0408.nanxinshiguang.core.storage.db.main.MainAppDatabase
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.core.storage.db.main.Course
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseDao
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTableConfig
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTimeBinding
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWeek
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWeekDao
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWithWeeks
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlot
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlotDao
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeTable
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport.CourseConfigJsonModel
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport.CourseTableExportModel
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport.CourseTableImportModel
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport.ExportCourseJsonModel
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport.ImportCourseJsonModel
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport.TimeSlotJsonModel
import com.wild0408.nanxinshiguang.core.platform.CalendarAccountManager
import com.wild0408.nanxinshiguang.core.platform.CalendarSyncReport
import com.wild0408.nanxinshiguang.core.common.IcsExportTool
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.koin.core.annotation.Single
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.feature.settings.data.StyleSettingsRepository

/**
 * 课表同步后的变更摘要与自定义保留统计。
 */
data class ScheduleSyncDiff(
    val previousCount: Int,
    val currentCount: Int,
    val addedNames: List<String> = emptyList(),
    val removedNames: List<String> = emptyList(),
    val updatedNames: List<String> = emptyList(),
    val preservedColorsCount: Int = 0,
    val preservedRemarksCount: Int = 0,
) {
    val hasChanges: Boolean
        get() = addedNames.isNotEmpty() || removedNames.isNotEmpty() || updatedNames.isNotEmpty()
}

internal object ScheduleSyncHelper {
    fun slotKey(
        name: String,
        day: Int,
        startSection: Int?,
        endSection: Int?,
        customStartTime: String?,
        customEndTime: String?,
    ): String {
        val start = startSection?.toString() ?: customStartTime.orEmpty()
        val end = endSection?.toString() ?: customEndTime.orEmpty()
        return "${name.trim()}|$day|$start|$end"
    }

    fun signatureOfExisting(item: CourseWithWeeks): String {
        val c = item.course
        val weeks = item.weeks.map { it.weekNumber }.distinct().sorted().joinToString(",")
        return "${c.day}|${c.startSection}|${c.endSection}|${c.customStartTime}|${c.customEndTime}|${c.position.trim()}|${c.teacher.trim()}|$weeks"
    }

    fun signatureOfIncoming(item: ImportCourseJsonModel): String {
        val weeks = item.weeks.distinct().sorted().joinToString(",")
        return "${item.day}|${item.startSection}|${item.endSection}|${item.customStartTime}|${item.customEndTime}|${item.position.trim()}|${item.teacher.trim()}|$weeks"
    }

    fun computeDiff(
        existing: List<CourseWithWeeks>,
        incoming: List<ImportCourseJsonModel>,
        preservedColorsCount: Int,
        preservedRemarksCount: Int,
    ): ScheduleSyncDiff {
        val oldByName = existing.groupBy { it.course.name.trim() }
            .mapValues { (_, list) -> list.map(::signatureOfExisting).sorted() }
        val newByName = incoming.groupBy { it.name.trim() }
            .mapValues { (_, list) -> list.map(::signatureOfIncoming).sorted() }

        val added = newByName.keys.filter { it !in oldByName }.sorted()
        val removed = oldByName.keys.filter { it !in newByName }.sorted()
        val updated = newByName.keys.filter { name ->
            val oldSigs = oldByName[name] ?: return@filter false
            oldSigs != newByName[name]
        }.sorted()

        return ScheduleSyncDiff(
            previousCount = existing.size,
            currentCount = incoming.size,
            addedNames = added,
            removedNames = removed,
            updatedNames = updated,
            preservedColorsCount = preservedColorsCount,
            preservedRemarksCount = preservedRemarksCount,
        )
    }
}

/**
 * 课表转换仓库，负责处理课程数据的导入、导出以及 ICS 生成等逻辑。
 */
@OptIn(ExperimentalUuidApi::class)
@Single
class CourseConversionRepository(
    private val database: MainAppDatabase,
    private val credentials: PortalCredentialRepository,
    private val courseDao: CourseDao,
    private val courseWeekDao: CourseWeekDao,
    private val timeSlotDao: TimeSlotDao,
    private val appSettingsRepository: AppSettingsRepository,
    private val styleSettingsRepository: StyleSettingsRepository,
    private val timeScheduleRepository: TimeScheduleRepository
) {
    private val timeRegex = Regex("^(0[0-9]|1[0-9]|2[0-3]):[0-5][0-9]$")

    private fun parseToMinutes(timeStr: String): Int {
        val time = LocalTime.parse(timeStr)
        return time.hour * 60 + time.minute
    }

    private fun validateTimeSlotsOrThrow(timeSlots: List<TimeSlotJsonModel>) {
        if (timeSlots.isEmpty()) return

        val sortedSlots = timeSlots.sortedBy { it.number }
        var lastEndTimeInMinutes = -1

        sortedSlots.forEachIndexed { index, slot ->
            val expectedNumber = index + 1
            if (slot.number != expectedNumber) {
                throw IllegalArgumentException("时间段编号不连续或未从1开始")
            }

            if (!timeRegex.matches(slot.startTime) || !timeRegex.matches(slot.endTime)) {
                throw IllegalArgumentException("时间格式错误")
            }

            val startMinutes = parseToMinutes(slot.startTime)
            val endMinutes = parseToMinutes(slot.endTime)

            if (startMinutes >= endMinutes) {
                throw IllegalArgumentException("开始时间必须早于结束时间")
            }

            if (lastEndTimeInMinutes != -1 && startMinutes < lastEndTimeInMinutes) {
                throw IllegalArgumentException("时间段配置存在重叠")
            }

            lastEndTimeInMinutes = endMinutes
        }
    }

    private fun validateCustomCourseTimeOrThrow(course: ImportCourseJsonModel) {
        if (!course.isCustomTime) return

        val startTime = course.customStartTime
        val endTime = course.customEndTime

        if (startTime.isNullOrBlank() || endTime.isNullOrBlank()) {
            throw IllegalArgumentException("自定义时间不能为空")
        }

        if (!timeRegex.matches(startTime) || !timeRegex.matches(endTime)) {
            throw IllegalArgumentException("自定义时间格式错误")
        }

        val startMinutes = parseToMinutes(startTime)
        val endMinutes = parseToMinutes(endTime)

        if (startMinutes >= endMinutes) {
            throw IllegalArgumentException("自定义开始时间必须早于结束时间")
        }
    }

    private fun getOrAssignColorByName(
        jsonCourse: ImportCourseJsonModel,
        colorSize: Int,
        nameToColorMap: MutableMap<String, Int>,
        getNextAutoColor: () -> Int
    ): Int {
        val trimmedName = jsonCourse.name.trim()
        val existingColor = nameToColorMap[trimmedName]

        if (existingColor != null) return existingColor

        val importedColor = jsonCourse.color
        val finalColor = if (importedColor != null && importedColor in 0 until colorSize) {
            importedColor
        } else {
            getNextAutoColor()
        }

        nameToColorMap[trimmedName] = finalColor
        return finalColor
    }

    suspend fun importCoursesFromList(
        tableId: String,
        coursesJsonModel: List<ImportCourseJsonModel>
    ): Unit = database.withWriteTransaction {
        coursesJsonModel.forEach { validateCustomCourseTimeOrThrow(it) }

        val currentStyle = styleSettingsRepository.styleFlow.first()
        val colorSize = currentStyle.courseColorMaps.size

        courseDao.deleteCoursesByTableId(tableId)

        val courseEntities = ArrayList<Course>(coursesJsonModel.size)
        val courseWeekEntities = mutableListOf<CourseWeek>()

        val nameToColorMap = mutableMapOf<String, Int>()
        var colorOffset = if (colorSize > 0) Random.nextInt(colorSize) else 0

        coursesJsonModel.forEach { jsonCourse ->
            val courseId = Uuid.random().toString()

            val courseIndex = getOrAssignColorByName(
                jsonCourse = jsonCourse,
                colorSize = colorSize,
                nameToColorMap = nameToColorMap,
                getNextAutoColor = {
                    val next = if (colorSize > 0) colorOffset % colorSize else 0
                    colorOffset++
                    next
                }
            )

            courseEntities.add(
                Course(
                    id = courseId,
                    courseTableId = tableId,
                    name = jsonCourse.name,
                    teacher = jsonCourse.teacher,
                    position = jsonCourse.position,
                    day = jsonCourse.day,
                    startSection = jsonCourse.startSection,
                    endSection = jsonCourse.endSection,
                    isCustomTime = jsonCourse.isCustomTime,
                    customStartTime = jsonCourse.customStartTime,
                    customEndTime = jsonCourse.customEndTime,
                    colorInt = courseIndex,
                    remark = null
                )
            )

            jsonCourse.weeks.forEach { week ->
                courseWeekEntities.add(
                    CourseWeek(courseId = courseId, weekNumber = week)
                )
            }
        }

        if (courseEntities.isNotEmpty()) courseDao.insertAll(courseEntities)
        if (courseWeekEntities.isNotEmpty()) courseWeekDao.insertAll(courseWeekEntities)

        // 导入时将当前课表的绑定作息重置为基础的（专属作息）
        timeScheduleRepository.bindCourseTableToTimeSchedule(
            courseTableId = tableId,
            targetType = CourseTimeBinding.TargetType.SINGLE,
            targetId = tableId
        )
    }

    /**
     * 从一个完整的 JSON 模型导入课表数据。
     * 逻辑说明：
     * 1. 课程数据（courses）：先快照旧课表的自定义配色与备注，覆盖导入时自动回填，并计算变更摘要。
     * 2. 时间段数据（timeSlots）：仅在 JSON 包含有效数据时覆盖专属作息（timeTableId = tableId），否则保留本地现状。
     * 3. 配置信息（config）：仅在 JSON 包含有效数据时覆盖，且会保留本地的 showWeekends 设置。
     */
    suspend fun importCourseTableFromJson(
        tableId: String,
        courseTableJsonModel: CourseTableImportModel,
        preserveCustomizations: Boolean = true,
    ): ScheduleSyncDiff = database.withWriteTransaction {
        replaceTable(tableId, courseTableJsonModel, preserveCustomizations)
    }

    // 后台写入必须仍匹配上次教务导入的账号、学期及课程集合。
    suspend fun importPortalTable(
        tableId: String,
        model: CourseTableImportModel,
        automatic: Boolean,
        allowEmptyTable: Boolean = false,
    ): ScheduleSyncDiff? {
        require(model.courses.isNotEmpty()) { "教务课表为空" }
        val user = (credentials.state.value as? PortalBindingState.Bound)?.bundle?.userId.orEmpty()
        val term = model.config?.semesterStartDate.orEmpty()
        val binding = appSettingsRepository.portalBinding()
        val incoming = model.copy(courses = model.courses.map { it.copy(id = Uuid.random().toString()) })
        val diff = database.withWriteTransaction<ScheduleSyncDiff?> {
            if (database.courseTableDao().getCourseTableById(tableId) == null) return@withWriteTransaction null
            val old = courseDao.coursesWithWeeksOnce(tableId)
            if (automatic && !(allowEmptyTable && old.isEmpty())) {
                if (!matchesPortalBinding(binding, tableId, user, term, old.map { it.course.id }) ||
                    appSettingsRepository.getCourseConfigOnce(tableId)?.semesterStartDate != term
                ) return@withWriteTransaction null
            }
            replaceTable(tableId, incoming, true, keepIds = true)
        } ?: return null
        appSettingsRepository.bindPortalTable(
            setOf("table=$tableId", "user=$user", "term=$term") + incoming.courses.map { "course=${it.id}" }
        )
        return diff
    }

    internal fun validateImport(model: CourseTableImportModel) {
        model.courses.forEach { validateCustomCourseTimeOrThrow(it) }
        model.timeSlots?.let { validateTimeSlotsOrThrow(it) }
    }

    private suspend fun replaceTable(
        tableId: String,
        courseTableJsonModel: CourseTableImportModel,
        preserveCustomizations: Boolean,
        keepIds: Boolean = false,
    ): ScheduleSyncDiff {
        validateImport(courseTableJsonModel)

        val currentStyle = styleSettingsRepository.styleFlow.first()
        val colorSize = currentStyle.courseColorMaps.size

        // 快照旧课表：用于保留手动调整的配色/备注以及生成变更摘要
        val existingCourses = courseDao.coursesWithWeeksOnce(tableId)
        val existingColorByName = if (preserveCustomizations) {
            existingCourses
                .mapNotNull { item ->
                    val name = item.course.name.trim()
                    val color = item.course.colorInt
                    if (name.isNotEmpty() && color in 0 until colorSize) name to color else null
                }
                .toMap()
        } else {
            emptyMap()
        }
        val existingRemarkBySlot = if (preserveCustomizations) {
            existingCourses
                .mapNotNull { item ->
                    val c = item.course
                    val remark = c.remark?.trim().orEmpty()
                    if (remark.isEmpty()) return@mapNotNull null
                    val key = ScheduleSyncHelper.slotKey(
                        name = c.name,
                        day = c.day,
                        startSection = c.startSection,
                        endSection = c.endSection,
                        customStartTime = c.customStartTime,
                        customEndTime = c.customEndTime,
                    )
                    key to remark
                }
                .toMap()
        } else {
            emptyMap()
        }
        val existingRemarkByName = if (preserveCustomizations) {
            existingCourses
                .groupBy { it.course.name.trim() }
                .mapNotNull { (name, items) ->
                    val uniqueRemarks = items.mapNotNull { it.course.remark?.trim()?.takeIf(String::isNotEmpty) }.distinct()
                    if (name.isNotEmpty() && uniqueRemarks.size == 1) name to uniqueRemarks.first() else null
                }
                .toMap()
        } else {
            emptyMap()
        }

        // 处理课程数据（始终清空原有课程）
        courseDao.deleteCoursesByTableId(tableId)

        val courseEntities = ArrayList<Course>(courseTableJsonModel.courses.size)
        val courseWeekEntities = mutableListOf<CourseWeek>()

        val nameToColorMap = mutableMapOf<String, Int>()
        val preservedColorNames = mutableSetOf<String>()
        var preservedRemarksCount = 0
        var colorOffset = if (colorSize > 0) Random.nextInt(colorSize) else 0

        courseTableJsonModel.courses.forEach { jsonCourse ->
            val courseId = if (keepIds) requireNotNull(jsonCourse.id) else Uuid.random().toString()
            val trimmedName = jsonCourse.name.trim()

            // 若导入源未指定颜色，优先沿用旧课表中同名课程的配色
            val preservedColor = if (jsonCourse.color == null) existingColorByName[trimmedName] else null
            val courseIndex = if (preservedColor != null) {
                nameToColorMap[trimmedName] = preservedColor
                preservedColorNames.add(trimmedName)
                preservedColor
            } else {
                getOrAssignColorByName(
                    jsonCourse = jsonCourse,
                    colorSize = colorSize,
                    nameToColorMap = nameToColorMap,
                    getNextAutoColor = {
                        val next = if (colorSize > 0) colorOffset % colorSize else 0
                        colorOffset++
                        next
                    }
                )
            }

            // 若导入源无备注，优先回填旧课表同时间段（或同名课程唯一备注）的用户备注
            val incomingRemark = jsonCourse.remark?.trim()?.takeIf { it.isNotEmpty() }
            val resolvedRemark = if (incomingRemark != null) {
                incomingRemark.take(300)
            } else {
                val slotKey = ScheduleSyncHelper.slotKey(
                    name = jsonCourse.name,
                    day = jsonCourse.day,
                    startSection = jsonCourse.startSection,
                    endSection = jsonCourse.endSection,
                    customStartTime = jsonCourse.customStartTime,
                    customEndTime = jsonCourse.customEndTime,
                )
                val restored = existingRemarkBySlot[slotKey] ?: existingRemarkByName[trimmedName]
                if (restored != null) {
                    preservedRemarksCount++
                    restored.take(300)
                } else {
                    null
                }
            }

            courseEntities.add(
                Course(
                    id = courseId,
                    courseTableId = tableId,
                    name = jsonCourse.name,
                    teacher = jsonCourse.teacher,
                    position = jsonCourse.position,
                    day = jsonCourse.day,
                    startSection = jsonCourse.startSection,
                    endSection = jsonCourse.endSection,
                    isCustomTime = jsonCourse.isCustomTime,
                    customStartTime = jsonCourse.customStartTime,
                    customEndTime = jsonCourse.customEndTime,
                    colorInt = courseIndex,
                    remark = resolvedRemark,
                )
            )

            jsonCourse.weeks.forEach { week ->
                courseWeekEntities.add(
                    CourseWeek(courseId = courseId, weekNumber = week)
                )
            }
        }

        // 统一执行课程数据插入
        if (courseEntities.isNotEmpty()) courseDao.insertAll(courseEntities)
        if (courseWeekEntities.isNotEmpty()) courseWeekDao.insertAll(courseWeekEntities)

        // 处理时间段数据与基础作息时长配置交互
        val existingTimeTable = database.timeTableDao().getTimeTableById(tableId)
        val configJson = courseTableJsonModel.config

        val newClassDuration = configJson?.defaultClassDuration ?: existingTimeTable?.defaultClassDuration ?: 45
        val newBreakDuration = configJson?.defaultBreakDuration ?: existingTimeTable?.defaultBreakDuration ?: 10

        val timeTableToSave = TimeTable(
            id = tableId,
            name = null,
            createdAt = existingTimeTable?.createdAt ?: Clock.System.now().toEpochMilliseconds(),
            defaultClassDuration = newClassDuration,
            defaultBreakDuration = newBreakDuration
        )

        val jsonTimeSlots = courseTableJsonModel.timeSlots
        if (!jsonTimeSlots.isNullOrEmpty()) {
            val timeSlotEntities = jsonTimeSlots.map { jsonTimeSlot ->
                TimeSlot(
                    number = jsonTimeSlot.number,
                    startTime = jsonTimeSlot.startTime,
                    endTime = jsonTimeSlot.endTime,
                    timeTableId = tableId,
                    alias = jsonTimeSlot.alias?.take(5)
                )
            }
            timeScheduleRepository.saveExclusiveTimeTable(timeTableToSave, timeSlotEntities)
        } else {
            val currentSlots = timeSlotDao.getTimeSlotsOnceByTimeTableId(tableId)
            timeScheduleRepository.saveExclusiveTimeTable(timeTableToSave, currentSlots)
        }

        // 处理配置数据
        if (configJson != null) {
            val currentConfig = appSettingsRepository.getCourseConfigOnce(tableId)
            val updatedConfig = CourseTableConfig(
                courseTableId = tableId,
                showWeekends = currentConfig?.showWeekends ?: false,
                semesterStartDate = configJson.semesterStartDate,
                semesterTotalWeeks = configJson.semesterTotalWeeks,
                firstDayOfWeek = configJson.firstDayOfWeek
            )
            appSettingsRepository.insertOrUpdateCourseConfig(updatedConfig)
        }

        // 导入时将当前课表的绑定作息重置为基础的（专属作息）
        timeScheduleRepository.bindCourseTableToTimeSchedule(
            courseTableId = tableId,
            targetType = CourseTimeBinding.TargetType.SINGLE,
            targetId = tableId
        )

        return ScheduleSyncHelper.computeDiff(
            existing = existingCourses,
            incoming = courseTableJsonModel.courses,
            preservedColorsCount = preservedColorNames.size,
            preservedRemarksCount = preservedRemarksCount,
        )
    }

    /**
     * 导入预设时间段（直接存入专属作息）
     */
    suspend fun importTimeSlots(
        tableId: String,
        timeSlots: List<TimeSlotJsonModel>
    ): Unit = database.withWriteTransaction {
        validateTimeSlotsOrThrow(timeSlots)

        val timeSlotEntities = timeSlots.map { jsonModel ->
            TimeSlot(
                number = jsonModel.number,
                startTime = jsonModel.startTime,
                endTime = jsonModel.endTime,
                timeTableId = tableId
            )
        }
        timeSlotDao.deleteAllTimeSlotsByTimeTableId(tableId)
        if (timeSlotEntities.isNotEmpty()) {
            timeSlotDao.insertAll(timeSlotEntities)
        }
    }

    /**
     * 从 JSON 模型更新指定课表的配置。
     */
    suspend fun importCourseConfig(
        tableId: String,
        configJsonModel: CourseConfigJsonModel
    ): Unit = database.withWriteTransaction {
        val currentConfig = appSettingsRepository.getCourseConfigOnce(tableId)

        val updatedConfig = CourseTableConfig(
            courseTableId = tableId,
            showWeekends = currentConfig?.showWeekends ?: false,
            semesterStartDate = configJsonModel.semesterStartDate,
            semesterTotalWeeks = configJsonModel.semesterTotalWeeks,
            firstDayOfWeek = configJsonModel.firstDayOfWeek
        )

        appSettingsRepository.insertOrUpdateCourseConfig(updatedConfig)
    }

    /**
     * 将指定课表下的所有数据导出为一个完整的 JSON 模型。
     */
    suspend fun exportCourseTableToJson(tableId: String): CourseTableExportModel? {
        val coursesWithWeeks = courseDao.getCoursesWithWeeksByTableId(tableId).first()
        if (coursesWithWeeks.isEmpty() && appSettingsRepository.getCourseConfigOnce(tableId) == null) {
            return null
        }

        val exportCourses = coursesWithWeeks.map { courseWithWeeks ->
            val course = courseWithWeeks.course
            val weeks = courseWithWeeks.weeks.map { it.weekNumber }
            val colorIndex = course.colorInt

            ExportCourseJsonModel(
                id = course.id,
                name = course.name,
                teacher = course.teacher,
                position = course.position,
                day = course.day,
                startSection = course.startSection,
                endSection = course.endSection,
                color = colorIndex,
                weeks = weeks,
                isCustomTime = course.isCustomTime,
                customStartTime = course.customStartTime,
                customEndTime = course.customEndTime,
                remark = course.remark
            )
        }

        // 读取当前专属作息的时间段
        val timeSlots = timeSlotDao.getTimeSlotsByTimeTableId(tableId).first()
        val exportTimeSlots = timeSlots.map { timeSlot ->
            TimeSlotJsonModel(
                number = timeSlot.number,
                startTime = timeSlot.startTime,
                endTime = timeSlot.endTime,
                alias = timeSlot.alias?.take(5)
            )
        }

        val courseConfig = appSettingsRepository.getCourseConfigOnce(tableId)
        val configToExport = courseConfig ?: CourseTableConfig(courseTableId = tableId)

        // 读取当前专属作息（基准时间）的时长配置
        val exclusiveTimeTable = timeScheduleRepository.getTimeTableById(tableId).first()

        val exportConfig = CourseConfigJsonModel(
            semesterStartDate = configToExport.semesterStartDate,
            semesterTotalWeeks = configToExport.semesterTotalWeeks,
            defaultClassDuration = exclusiveTimeTable?.defaultClassDuration ?: 45,
            defaultBreakDuration = exclusiveTimeTable?.defaultBreakDuration ?: 10,
            firstDayOfWeek = configToExport.firstDayOfWeek
        )

        return CourseTableExportModel(
            courses = exportCourses,
            timeSlots = exportTimeSlots,
            config = exportConfig
        )
    }

    /**
     * 将指定课表下的所有课程数据导出为 ICS 日历文件的内容字符串。
     */
    suspend fun exportToIcsString(tableId: String, alarmMinutes: Int?): String? {
        val courses = courseDao.getCoursesWithWeeksByTableId(tableId).first()

        val appSettings = appSettingsRepository.getAppSettingsOnce()
        val courseConfig = appSettingsRepository.getCourseConfigOnce(tableId)
        val semesterStartDate = courseConfig?.semesterStartDate?.let {
            try { LocalDate.parse(it) } catch (_: Exception) { null }
        }

        if (semesterStartDate == null || courseConfig.semesterTotalWeeks <= 0) {
            return null
        }

        return IcsExportTool.generateIcsFileContent(
            courses = courses,
            getTimeSlotsForDate = { date ->
                timeScheduleRepository.getEffectiveTimeSlotsOnce(tableId, date)
            },
            semesterStartDate = semesterStartDate,
            semesterTotalWeeks = courseConfig.semesterTotalWeeks,
            firstDayOfWeekInt = courseConfig.firstDayOfWeek,
            alarmMinutes = alarmMinutes,
            skippedDates = appSettings.skippedDates
        )
    }

    /**
     * 一键同步当前课表到系统日历，保留 Boolean 兼容入口。
     */
    suspend fun syncCurrentTableToSystemCalendar(): Boolean {
        return syncCurrentTableToSystemCalendarReport().verified
    }

    suspend fun syncCurrentTableToSystemCalendarReport(): CalendarSyncReport {
        val appSettings = appSettingsRepository.getAppSettingsOnce()
        val currentTableId = appSettings.currentCourseTableId
        if (currentTableId.isEmpty()) {
            return CalendarSyncReport(0, 0, 0, 0, true, null)
        }

        val courses = courseDao.getCoursesWithWeeksByTableId(currentTableId).first()
        val alarmMinutes = appSettings.remindBeforeMinutes
        val courseConfig = appSettingsRepository.getCourseConfigOnce(currentTableId)
        val semesterStartDate = courseConfig?.semesterStartDate?.let {
            try {
                LocalDate.parse(it)
            } catch (_: Exception) {
                null
            }
        } ?: return CalendarSyncReport(0, 0, 0, 0, true, null)

        if (courseConfig.semesterTotalWeeks <= 0 || courses.isEmpty()) {
            return CalendarSyncReport(0, 0, 0, 0, true, null)
        }

        return CalendarAccountManager.syncCurrentTableToSystemCalendarReport(
            courses = courses,
            getTimeSlotsForDate = { date ->
                timeScheduleRepository.getEffectiveTimeSlotsOnce(currentTableId, date)
            },
            semesterStartDate = semesterStartDate,
            semesterTotalWeeks = courseConfig.semesterTotalWeeks,
            firstDayOfWeekInt = courseConfig.firstDayOfWeek,
            alarmMinutes = alarmMinutes,
            skippedDates = appSettings.skippedDates,
        )
    }
}
internal fun matchesPortalBinding(
    binding: Set<String>, tableId: String, user: String, term: String, ids: List<String>,
): Boolean = user.isNotBlank() && term.isNotBlank() && ids.isNotEmpty() &&
    binding == setOf("table=$tableId", "user=$user", "term=$term") + ids.map { "course=$it" }
