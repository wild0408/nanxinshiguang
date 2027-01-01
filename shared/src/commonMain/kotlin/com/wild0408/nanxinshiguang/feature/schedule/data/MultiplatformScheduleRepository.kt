package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.Serializable
import okio.Path
import kotlin.concurrent.Volatile
import kotlin.time.Clock

private const val SCHEDULE_TAG = "MultiplatformScheduleRepo"
private const val SCHEDULE_FILE = "schedule_kmp_v1.json"

@Serializable
data class MultiplatformCourseTable(
    val id: String,
    val name: String,
    val semesterStartDateIso: String = "",
    val totalWeeks: Int = 20,
    val firstDayOfWeek: Int = 1,
)

@Serializable
data class MultiplatformTimeSchedulePreset(
    val id: String,
    val name: String,
    val slots: List<ScheduleTimeSlotModel>,
    val isPublic: Boolean = true,
)

@Serializable
data class MultiplatformComboTimeSchedule(
    val id: String,
    val name: String,
    val basePresetId: String,
    val ruleTargetPresetIds: List<String> = emptyList(),
)

@Serializable
data class MultiplatformScheduleState(
    val tables: List<MultiplatformCourseTable> = emptyList(),
    val activeTableId: String = "",
    val coursesByTable: Map<String, List<ScheduleCourseItem>> = emptyMap(),
    val timeSlots: List<ScheduleTimeSlotModel> = defaultNuistTimeSlots(),
    val isLoaded: Boolean = false,
    val timeScheduleName: String = "默认作息",
    val timeSchedulePresets: List<MultiplatformTimeSchedulePreset> = emptyList(),
    val comboTimeSchedules: List<MultiplatformComboTimeSchedule> = emptyList(),
    val activeTimeScheduleId: String = DEFAULT_TIME_SCHEDULE_ID,
    val activeTimeScheduleType: String = "PUBLIC",
) {
    val activeTable: MultiplatformCourseTable?
        get() = tables.firstOrNull { it.id == activeTableId } ?: tables.firstOrNull()

    val activeCourses: List<ScheduleCourseItem>
        get() = activeTable?.let { coursesByTable[it.id] }.orEmpty()

    val effectivePresets: List<MultiplatformTimeSchedulePreset>
        get() = timeSchedulePresets.ifEmpty {
            listOf(
                MultiplatformTimeSchedulePreset(
                    id = DEFAULT_TIME_SCHEDULE_ID,
                    name = timeScheduleName.ifBlank { "默认作息" },
                    slots = timeSlots.ifEmpty { defaultNuistTimeSlots() },
                    isPublic = true,
                ),
            )
        }
}

const val DEFAULT_TIME_SCHEDULE_ID: String = "default_nuist"

fun defaultNuistTimeSlots(): List<ScheduleTimeSlotModel> = listOf(
    ScheduleTimeSlotModel(1, "08:00", "08:45"),
    ScheduleTimeSlotModel(2, "08:55", "09:40"),
    ScheduleTimeSlotModel(3, "10:10", "10:55"),
    ScheduleTimeSlotModel(4, "11:05", "11:50"),
    ScheduleTimeSlotModel(5, "13:45", "14:30"),
    ScheduleTimeSlotModel(6, "14:40", "15:25"),
    ScheduleTimeSlotModel(7, "15:55", "16:40"),
    ScheduleTimeSlotModel(8, "16:50", "17:35"),
    ScheduleTimeSlotModel(9, "18:45", "19:30"),
    ScheduleTimeSlotModel(10, "19:40", "20:25"),
    ScheduleTimeSlotModel(11, "20:35", "21:20"),
    ScheduleTimeSlotModel(12, "21:25", "22:10"),
)

// Only remove exact, unedited examples from the default table created by earlier releases.
internal fun List<ScheduleCourseItem>.withoutLegacyExamples(): List<ScheduleCourseItem> {
    if (none { it.id.startsWith("seed_c") }) return this
    val examples = setOf(
        ScheduleCourseItem("seed_c1", "大气物理学", "张教授", "气象楼 302", 1, 1, 2, colorInt = 0, weeks = (1..16).toList()),
        ScheduleCourseItem("seed_c2", "高等数学(下)", "李老师", "明德楼 N204", 1, 3, 4, colorInt = 1, weeks = (1..16).toList()),
        ScheduleCourseItem("seed_c3", "数值天气预报", "王教授", "学科一号楼 S308", 2, 1, 2, colorInt = 2, weeks = (1..16).toList()),
        ScheduleCourseItem("seed_c4", "数据结构与算法", "周老师", "文德楼 C305", 2, 5, 6, colorInt = 3, weeks = (1..16).toList()),
        ScheduleCourseItem("seed_c5", "气象卫星遥感", "赵老师", "气象楼 410", 3, 3, 4, colorInt = 4, weeks = (1..16).toList()),
        ScheduleCourseItem("seed_c6", "大学物理实验", "孙老师", "尚贤楼 512", 4, 5, 7, colorInt = 5, weeks = (1..16).toList()),
        ScheduleCourseItem("seed_c7", "计算机网络", "陈老师", "文德楼 S201", 5, 1, 2, colorInt = 6, weeks = (1..16).toList()),
    )
    return filterNot { it in examples }
}

private fun initialScheduleState(): MultiplatformScheduleState {
    val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    val monday = today.minus(today.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
    val semesterStart = monday.toString()
    val defaultTable = MultiplatformCourseTable(
        id = "table_default",
        name = "当前学期课表",
        semesterStartDateIso = semesterStart,
        totalWeeks = 20,
        firstDayOfWeek = 1,
    )
    return MultiplatformScheduleState(
        tables = listOf(defaultTable),
        activeTableId = defaultTable.id,
        coursesByTable = mapOf(defaultTable.id to emptyList()),
        timeSlots = defaultNuistTimeSlots(),
        isLoaded = true,
    )
}

/**
 * 跨平台课表与课程持久化仓库（Desktop / iOS / HarmonyOS 共用，基于 Okio [JsonFileStore] 落盘）。
 */
class MultiplatformScheduleRepository(
    filesDir: Path,
    dispatchers: AppDispatchers = DefaultAppDispatchers,
) {
    private val store = JsonFileStore.fromPath(
        path = filesDir / SCHEDULE_FILE,
        serializer = MultiplatformScheduleState.serializer(),
        dispatchers = dispatchers,
        logTag = SCHEDULE_TAG,
    )

    private val mutex = Mutex()

    @Volatile
    private var loaded = false

    private val _state = MutableStateFlow(initialScheduleState().copy(isLoaded = false))
    val state: StateFlow<MultiplatformScheduleState> = _state.asStateFlow()

    suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            val persisted = store.readOrNull()
            val resolved = if (persisted != null && persisted.tables.isNotEmpty()) {
                val activeId = persisted.activeTableId.takeIf { id ->
                    persisted.tables.any { it.id == id }
                } ?: persisted.tables.first().id
                persisted.copy(
                    activeTableId = activeId,
                    coursesByTable = persisted.coursesByTable.mapValues { (id, items) ->
                        if (id == "table_default") items.withoutLegacyExamples() else items
                    },
                    timeSlots = persisted.timeSlots.ifEmpty { defaultNuistTimeSlots() },
                    isLoaded = true,
                )
            } else {
                initialScheduleState()
            }
            _state.value = resolved
            loaded = true
        }
    }

    suspend fun switchTable(tableId: String) {
        ensureLoaded()
        mutex.withLock {
            val cur = _state.value
            if (cur.activeTableId == tableId || cur.tables.none { it.id == tableId }) return
            val next = cur.copy(activeTableId = tableId)
            _state.value = next
            store.write(next)
        }
    }

    suspend fun createTable(name: String): MultiplatformCourseTable {
        ensureLoaded()
        val cleanName = name.trim().ifBlank { "新课表" }
        lateinit var created: MultiplatformCourseTable
        mutex.withLock {
            val cur = _state.value
            val template = cur.activeTable
            created = MultiplatformCourseTable(
                id = "table_${randomUuidV4().take(8)}",
                name = cleanName,
                semesterStartDateIso = template?.semesterStartDateIso.orEmpty(),
                totalWeeks = template?.totalWeeks ?: 20,
                firstDayOfWeek = template?.firstDayOfWeek ?: 1,
            )
            val next = cur.copy(
                tables = cur.tables + created,
                activeTableId = created.id,
                coursesByTable = cur.coursesByTable + (created.id to emptyList()),
            )
            _state.value = next
            store.write(next)
        }
        return created
    }

    suspend fun renameTable(tableId: String, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) return
        ensureLoaded()
        mutex.withLock {
            val cur = _state.value
            val next = cur.copy(
                tables = cur.tables.map { if (it.id == tableId) it.copy(name = cleanName) else it },
            )
            if (next == cur) return
            _state.value = next
            store.write(next)
        }
    }

    suspend fun deleteTable(tableId: String) {
        ensureLoaded()
        mutex.withLock {
            val cur = _state.value
            if (cur.tables.size <= 1) return
            val remaining = cur.tables.filterNot { it.id == tableId }
            val nextActive = if (cur.activeTableId == tableId) remaining.first().id else cur.activeTableId
            val next = cur.copy(
                tables = remaining,
                activeTableId = nextActive,
                coursesByTable = cur.coursesByTable - tableId,
            )
            _state.value = next
            store.write(next)
        }
    }

    suspend fun saveCourseInstances(
        originalCourseName: String?,
        newCourseName: String,
        instances: List<ScheduleCourseItem>,
    ) {
        val cleanName = newCourseName.trim()
        if (cleanName.isEmpty()) return
        ensureLoaded()
        mutex.withLock {
            val cur = _state.value
            val tableId = cur.activeTable?.id ?: return
            val existing = cur.coursesByTable[tableId].orEmpty()
            val filtered = if (!originalCourseName.isNullOrBlank()) {
                existing.filterNot { it.name == originalCourseName }
            } else {
                existing
            }
            val normalized = instances.map { item ->
                item.copy(
                    id = item.id.ifBlank { "course_${randomUuidV4().take(8)}" },
                    name = cleanName,
                )
            }
            val next = cur.copy(
                coursesByTable = cur.coursesByTable + (tableId to (filtered + normalized)),
            )
            _state.value = next
            store.write(next)
        }
    }

    suspend fun deleteCoursesByName(courseName: String) {
        ensureLoaded()
        mutex.withLock {
            val cur = _state.value
            val tableId = cur.activeTable?.id ?: return
            val existing = cur.coursesByTable[tableId].orEmpty()
            val updated = existing.filterNot { it.name == courseName }
            if (updated.size == existing.size) return
            val next = cur.copy(
                coursesByTable = cur.coursesByTable + (tableId to updated),
            )
            _state.value = next
            store.write(next)
        }
    }

    suspend fun deleteCourseById(courseId: String) {
        ensureLoaded()
        mutex.withLock {
            val cur = _state.value
            val tableId = cur.activeTable?.id ?: return
            val existing = cur.coursesByTable[tableId].orEmpty()
            val updated = existing.filterNot { it.id == courseId }
            if (updated.size == existing.size) return
            val next = cur.copy(
                coursesByTable = cur.coursesByTable + (tableId to updated),
            )
            _state.value = next
            store.write(next)
        }
    }

    suspend fun exportCurrentTableJson(): String {
        ensureLoaded()
        val cur = _state.value
        val table = cur.activeTable
            ?: MultiplatformCourseTable(id = "table_default", name = "当前学期课表")
        val courses = cur.activeCourses.map { c ->
            CourseImportExport.ExportCourseJsonModel(
                id = c.id,
                name = c.name,
                teacher = c.teacher,
                position = c.position,
                day = c.day,
                startSection = c.startSection,
                endSection = c.endSection,
                color = c.colorInt,
                weeks = c.weeks,
                isCustomTime = c.isCustomTime,
                customStartTime = c.customStartTime,
                customEndTime = c.customEndTime,
                remark = c.remark,
            )
        }
        val slots = cur.timeSlots.map { slot ->
            CourseImportExport.TimeSlotJsonModel(
                number = slot.number,
                startTime = slot.startTime,
                endTime = slot.endTime,
            )
        }
        val model = CourseImportExport.CourseTableExportModel(
            courses = courses,
            timeSlots = slots,
            config = CourseImportExport.CourseConfigJsonModel(
                semesterStartDate = table.semesterStartDateIso.takeIf { it.isNotBlank() },
                semesterTotalWeeks = table.totalWeeks.coerceAtLeast(1),
                firstDayOfWeek = table.firstDayOfWeek.coerceIn(1, 7),
            ),
        )
        return CourseImportExport.json.encodeToString(
            CourseImportExport.CourseTableExportModel.serializer(),
            model,
        )
    }

    suspend fun importTableJson(
        raw: String,
        preferredName: String = "导入的课表",
    ): Result<MultiplatformCourseTable> = runCatching {
        val model = CourseImportExport.json.decodeFromString(
            CourseImportExport.CourseTableImportModel.serializer(),
            raw,
        )
        if (model.courses.isEmpty()) error("导入文件中没有课程")
        ensureLoaded()
        lateinit var created: MultiplatformCourseTable
        mutex.withLock {
            val cur = _state.value
            val template = cur.activeTable
            val baseName = preferredName.trim().ifBlank { "导入的课表" }
            var candidate = baseName
            var suffix = 2
            while (cur.tables.any { it.name == candidate }) {
                candidate = "$baseName ${suffix++}"
            }
            val config = model.config
            created = MultiplatformCourseTable(
                id = "import_${randomUuidV4().take(8)}",
                name = candidate,
                semesterStartDateIso = config?.semesterStartDate?.takeIf { it.isNotBlank() }
                    ?: template?.semesterStartDateIso.orEmpty(),
                totalWeeks = (config?.semesterTotalWeeks ?: template?.totalWeeks ?: 20).coerceAtLeast(1),
                firstDayOfWeek = (config?.firstDayOfWeek ?: template?.firstDayOfWeek ?: 1).coerceIn(1, 7),
            )
            val courses = model.courses.mapIndexed { index, c ->
                ScheduleCourseItem(
                    id = c.id?.takeIf { it.isNotBlank() } ?: "course_${randomUuidV4().take(8)}",
                    name = c.name,
                    teacher = c.teacher,
                    position = c.position,
                    day = c.day.coerceIn(1, 7),
                    startSection = c.startSection,
                    endSection = c.endSection,
                    isCustomTime = c.isCustomTime,
                    customStartTime = c.customStartTime,
                    customEndTime = c.customEndTime,
                    colorInt = (c.color ?: index).let { if (it < 0) 0 else it },
                    remark = c.remark,
                    weeks = c.weeks.filter { it > 0 },
                )
            }
            val importedSlots = model.timeSlots.orEmpty()
                .map { ScheduleTimeSlotModel(it.number, it.startTime, it.endTime) }
                .sortedBy { it.number }
            val next = cur.copy(
                tables = cur.tables + created,
                activeTableId = created.id,
                coursesByTable = cur.coursesByTable + (created.id to courses),
                timeSlots = importedSlots.ifEmpty { cur.timeSlots },
                isLoaded = true,
            )
            _state.value = next
            store.write(next)
        }
        created
    }

    /** Reject an edit if the table or its contents changed since the preview. */
    suspend fun applyScheduleEdit(
        snapshot: MultiplatformScheduleState,
        tableId: String,
        edit: (List<ScheduleCourseItem>) -> List<ScheduleCourseItem>,
    ) {
        ensureLoaded()
        mutex.withLock {
            val cur = _state.value
            check(cur == snapshot && cur.tables.any { it.id == tableId }) { "课表已变化，请重新确认" }
            val courses = edit(cur.coursesByTable[tableId].orEmpty())
            val next = cur.copy(coursesByTable = cur.coursesByTable + (tableId to courses))
            store.write(next)
            _state.value = next
        }
    }

    suspend fun updateTimeSlots(
        slots: List<ScheduleTimeSlotModel>,
        name: String? = null,
        snapshot: MultiplatformScheduleState? = null,
    ) {
        ensureLoaded()
        mutex.withLock {
            val cur = _state.value
            check(snapshot == null || cur == snapshot) { "课表已变化，请重新打开作息编辑器" }
            val ordered = slots.sortedBy { it.number }
            require(ordered.isNotEmpty() && ordered.all { it.startTime < it.endTime } &&
                ordered.zipWithNext().all { (a, b) -> a.number < b.number && a.endTime <= b.startTime }
            ) { "请检查节次时间，课程不能重叠" }
            val numbers = ordered.map { it.number }.toSet()
            require(cur.coursesByTable.values.flatten().none {
                !it.isCustomTime && (it.startSection?.let { n -> n !in numbers } == true ||
                    it.endSection?.let { n -> n !in numbers } == true)
            }) { "仍有课程使用被移除的节次" }
            val next = cur.copy(timeSlots = ordered, timeScheduleName = name?.trim()?.ifBlank { null } ?: cur.timeScheduleName)
            store.write(next)
            _state.value = next
        }
    }

    suspend fun selectTimeSchedule(id: String, type: String) {
        ensureLoaded()
        mutex.withLock {
            val cur = _state.value
            val presets = cur.effectivePresets
            val (resolvedName, resolvedSlots) = when (type) {
                "COMBO" -> {
                    val combo = cur.comboTimeSchedules.firstOrNull { it.id == id }
                        ?: throw IllegalArgumentException("未找到对应的组合作息")
                    val base = presets.firstOrNull { it.id == combo.basePresetId } ?: presets.first()
                    combo.name to base.slots
                }
                else -> {
                    val preset = presets.firstOrNull { it.id == id }
                        ?: throw IllegalArgumentException("未找到对应的作息方案")
                    preset.name to preset.slots
                }
            }
            val next = cur.copy(
                timeSchedulePresets = presets,
                activeTimeScheduleId = id,
                activeTimeScheduleType = type,
                timeScheduleName = resolvedName,
                timeSlots = resolvedSlots.ifEmpty { defaultNuistTimeSlots() },
            )
            store.write(next)
            _state.value = next
        }
    }

    suspend fun saveTimeSchedulePreset(
        id: String?,
        name: String,
        slots: List<ScheduleTimeSlotModel>,
        isPublic: Boolean = true,
    ): MultiplatformTimeSchedulePreset {
        ensureLoaded()
        val ordered = slots.sortedBy { it.number }
        require(
            ordered.isNotEmpty() &&
                ordered.all { it.startTime < it.endTime } &&
                ordered.zipWithNext().all { (a, b) -> a.number < b.number && a.endTime <= b.startTime },
        ) { "请检查节次时间，课程不能重叠" }
        val cleanName = name.trim().ifBlank { "自定义作息" }
        return mutex.withLock {
            val cur = _state.value
            val existingPresets = cur.effectivePresets
            val targetId = id?.takeIf { it.isNotBlank() } ?: "preset_${randomUuidV4().take(8)}"
            val isEditingActive = cur.activeTimeScheduleId == targetId ||
                (cur.activeTimeScheduleType == "COMBO" &&
                    cur.comboTimeSchedules.firstOrNull { it.id == cur.activeTimeScheduleId }?.basePresetId == targetId)
            if (isEditingActive) {
                val numbers = ordered.map { it.number }.toSet()
                require(
                    cur.coursesByTable.values.flatten().none {
                        !it.isCustomTime && (
                            it.startSection?.let { n -> n !in numbers } == true ||
                                it.endSection?.let { n -> n !in numbers } == true
                            )
                    },
                ) { "仍有课程使用被移除的节次" }
            }
            val saved = MultiplatformTimeSchedulePreset(
                id = targetId,
                name = cleanName,
                slots = ordered,
                isPublic = isPublic,
            )
            val updatedPresets = if (existingPresets.any { it.id == targetId }) {
                existingPresets.map { if (it.id == targetId) saved else it }
            } else {
                existingPresets + saved
            }
            val next = if (cur.activeTimeScheduleId == targetId) {
                cur.copy(
                    timeSchedulePresets = updatedPresets,
                    timeScheduleName = saved.name,
                    timeSlots = saved.slots,
                )
            } else if (isEditingActive) {
                cur.copy(
                    timeSchedulePresets = updatedPresets,
                    timeSlots = saved.slots,
                )
            } else {
                cur.copy(timeSchedulePresets = updatedPresets)
            }
            store.write(next)
            _state.value = next
            saved
        }
    }

    suspend fun saveComboTimeSchedule(
        id: String?,
        name: String,
        basePresetId: String,
        ruleTargetPresetIds: List<String>,
    ): MultiplatformComboTimeSchedule {
        ensureLoaded()
        val cleanName = name.trim().ifBlank { "组合作息" }
        return mutex.withLock {
            val cur = _state.value
            val presets = cur.effectivePresets
            val resolvedBaseId = basePresetId.takeIf { bid -> presets.any { it.id == bid } }
                ?: presets.first().id
            val targetId = id?.takeIf { it.isNotBlank() } ?: "combo_${randomUuidV4().take(8)}"
            val saved = MultiplatformComboTimeSchedule(
                id = targetId,
                name = cleanName,
                basePresetId = resolvedBaseId,
                ruleTargetPresetIds = ruleTargetPresetIds.filter { rid -> presets.any { it.id == rid } },
            )
            val updatedCombos = if (cur.comboTimeSchedules.any { it.id == targetId }) {
                cur.comboTimeSchedules.map { if (it.id == targetId) saved else it }
            } else {
                cur.comboTimeSchedules + saved
            }
            val baseSlots = presets.firstOrNull { it.id == resolvedBaseId }?.slots ?: cur.timeSlots
            val next = if (cur.activeTimeScheduleType == "COMBO" && cur.activeTimeScheduleId == targetId) {
                cur.copy(
                    timeSchedulePresets = presets,
                    comboTimeSchedules = updatedCombos,
                    timeScheduleName = saved.name,
                    timeSlots = baseSlots,
                )
            } else {
                cur.copy(
                    timeSchedulePresets = presets,
                    comboTimeSchedules = updatedCombos,
                )
            }
            store.write(next)
            _state.value = next
            saved
        }
    }

    /** 仅更新同学期的教务课表。后台同步保留当前选择和其他课表的作息。 */
    suspend fun importPortalSchedule(
        semesterName: String,
        semesterStartDateIso: String,
        totalWeeks: Int,
        timeSlots: List<ScheduleTimeSlotModel>,
        courses: List<ScheduleCourseItem>,
        activate: Boolean = true,
    ): MultiplatformCourseTable {
        ensureLoaded()
        val cleanName = semesterName.trim().ifBlank { "教务同步课表" }
        lateinit var target: MultiplatformCourseTable
        mutex.withLock {
            val cur = _state.value
            val existing = cur.tables.firstOrNull {
                it.id.startsWith("portal_") && it.name == cleanName &&
                    (semesterStartDateIso.isBlank() || it.semesterStartDateIso == semesterStartDateIso)
            }
            val effectiveStart = semesterStartDateIso.ifBlank {
                existing?.semesterStartDateIso ?: cur.activeTable?.semesterStartDateIso.orEmpty()
            }
            target = if (existing != null) {
                existing.copy(
                    semesterStartDateIso = effectiveStart,
                    totalWeeks = totalWeeks.coerceAtLeast(1),
                )
            } else {
                MultiplatformCourseTable(
                    id = "portal_${randomUuidV4().take(8)}",
                    name = cleanName,
                    semesterStartDateIso = effectiveStart,
                    totalWeeks = totalWeeks.coerceAtLeast(1),
                    firstDayOfWeek = 1,
                )
            }
            val nextTables = if (existing != null) {
                cur.tables.map { if (it.id == existing.id) target else it }
            } else {
                cur.tables + target
            }
            val next = cur.copy(
                tables = nextTables,
                activeTableId = if (activate || cur.activeTable == null) target.id else cur.activeTableId,
                coursesByTable = cur.coursesByTable + (target.id to courses),
                timeSlots = if (activate || cur.activeTableId == target.id || cur.activeTable == null) {
                    timeSlots.ifEmpty { cur.timeSlots }
                } else cur.timeSlots,
                isLoaded = true,
            )
            store.write(next)
            _state.value = next
        }
        return target
    }

    /**
     * 导出全部课表为与 Android `BackupRepository` 完全兼容的 [CourseImportExport.TotalAppBackupEnvelope]。
     */
    suspend fun exportAllTablesBackupEnvelope(): CourseImportExport.TotalAppBackupEnvelope? {
        ensureLoaded()
        return mutex.withLock {
            val cur = _state.value
            if (cur.tables.isEmpty()) return@withLock null
            val now = Clock.System.now().toEpochMilliseconds()
            val slotModels = cur.timeSlots.map {
                CourseImportExport.TimeSlotJsonModel(
                    number = it.number,
                    startTime = it.startTime,
                    endTime = it.endTime,
                )
            }
            val packs = cur.tables.mapIndexed { idx, table ->
                val courses = cur.coursesByTable[table.id].orEmpty().map { c ->
                    CourseImportExport.ExportCourseJsonModel(
                        id = c.id.ifBlank { "course_${randomUuidV4().take(8)}" },
                        name = c.name,
                        teacher = c.teacher,
                        position = c.position,
                        day = c.day.coerceIn(1, 7),
                        startSection = c.startSection,
                        endSection = c.endSection,
                        color = c.colorInt.coerceAtLeast(0),
                        weeks = c.weeks.filter { it > 0 },
                        isCustomTime = c.isCustomTime,
                        customStartTime = c.customStartTime,
                        customEndTime = c.customEndTime,
                        remark = c.remark,
                    )
                }
                CourseImportExport.SingleTablePack(
                    tableId = table.id,
                    tableName = table.name,
                    createdAt = now + idx,
                    tableData = CourseImportExport.CourseTableExportModel(
                        courses = courses,
                        timeSlots = slotModels,
                        config = CourseImportExport.CourseConfigJsonModel(
                            semesterStartDate = table.semesterStartDateIso.ifBlank { null },
                            semesterTotalWeeks = table.totalWeeks.coerceAtLeast(1),
                            firstDayOfWeek = table.firstDayOfWeek.coerceIn(1, 7),
                        ),
                    ),
                )
            }
            CourseImportExport.TotalAppBackupEnvelope(
                backupTimestamp = now,
                appVersionCode = CourseImportExport.COURSE_SCHEMA_VERSION,
                currentCourseTableId = cur.activeTableId.ifBlank { cur.tables.first().id },
                allTables = packs,
            )
        }
    }

    /**
     * 从 Android / 跨端统一的 [CourseImportExport.TotalAppBackupEnvelope] 原子恢复全部课表。
     */
    suspend fun restoreAllTablesBackupEnvelope(
        envelope: CourseImportExport.TotalAppBackupEnvelope,
    ): Result<Int> {
        ensureLoaded()
        if (envelope.appVersionCode > CourseImportExport.COURSE_SCHEMA_VERSION) {
            return Result.failure(IllegalStateException("备份文件版本高于当前应用，请先升级应用"))
        }
        val ids = envelope.allTables.map { it.tableId }
        if (ids.any { it.isBlank() } || ids.distinct().size != ids.size) {
            return Result.failure(IllegalStateException("备份课表标识无效或重复"))
        }
        if (envelope.allTables.isEmpty()) {
            return Result.failure(IllegalStateException("备份中不包含任何课表数据"))
        }
        return mutex.withLock {
            val sortedPacks = envelope.allTables.sortedBy { it.createdAt }
            val tables = mutableListOf<MultiplatformCourseTable>()
            val coursesByTable = linkedMapOf<String, List<ScheduleCourseItem>>()
            var restoredSlots: List<ScheduleTimeSlotModel> = emptyList()

            sortedPacks.forEach { pack ->
                val tableId = pack.tableId.ifBlank { "table_${randomUuidV4().take(8)}" }
                val cfg = pack.tableData.config
                tables += MultiplatformCourseTable(
                    id = tableId,
                    name = pack.tableName.ifBlank { "恢复的课表" },
                    semesterStartDateIso = cfg.semesterStartDate.orEmpty(),
                    totalWeeks = cfg.semesterTotalWeeks.coerceAtLeast(1),
                    firstDayOfWeek = cfg.firstDayOfWeek.coerceIn(1, 7),
                )
                coursesByTable[tableId] = pack.tableData.courses.mapIndexed { idx, c ->
                    ScheduleCourseItem(
                        id = c.id.ifBlank { "course_${randomUuidV4().take(8)}" },
                        name = c.name,
                        teacher = c.teacher,
                        position = c.position,
                        day = c.day.coerceIn(1, 7),
                        startSection = c.startSection,
                        endSection = c.endSection,
                        isCustomTime = c.isCustomTime,
                        customStartTime = c.customStartTime,
                        customEndTime = c.customEndTime,
                        colorInt = c.color.coerceAtLeast(0).let { if (it == 0 && c.color < 0) idx else it },
                        remark = c.remark,
                        weeks = c.weeks.filter { it > 0 },
                    )
                }
                if (restoredSlots.isEmpty() && pack.tableData.timeSlots.isNotEmpty()) {
                    restoredSlots = pack.tableData.timeSlots
                        .map { ScheduleTimeSlotModel(it.number, it.startTime, it.endTime) }
                        .sortedBy { it.number }
                }
            }

            val activeId = envelope.currentCourseTableId.takeIf { id -> tables.any { it.id == id } }
                ?: tables.first().id
            val cur = _state.value
            val next = cur.copy(
                tables = tables,
                activeTableId = activeId,
                coursesByTable = coursesByTable,
                timeSlots = restoredSlots.ifEmpty { cur.timeSlots },
                isLoaded = true,
            )
            store.write(next)
            _state.value = next
            Result.success(tables.size)
        }
    }
}
