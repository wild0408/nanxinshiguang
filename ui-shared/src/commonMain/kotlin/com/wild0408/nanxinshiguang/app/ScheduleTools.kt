package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.schedule.data.*
import com.wild0408.nanxinshiguang.feature.settings.ui.*
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

private fun Set<Int>.toggle(value: Int) = if (value in this) this - value else this + value

@Composable
internal fun ScheduleTools(
    route: SharedRoute,
    state: MultiplatformScheduleState,
    repository: MultiplatformScheduleRepository,
    push: (SharedRoute) -> Unit,
    back: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    fun save(block: suspend () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            val result = request { block() }
            saving = false
            result.onSuccess {
                ToastManager.show("课表已保存")
                back()
            }.onFailure {
                ToastManager.show(if (it is IllegalArgumentException || it is IllegalStateException)
                    it.message ?: "请检查课表设置" else "课表保存失败")
            }
        }
    }
    when (route) {
        SharedRoute.QuickActions -> QuickActionsContent(
            onOpenTweakSchedule = { push(SharedRoute.Tweak) },
            onOpenQuickDelete = { push(SharedRoute.QuickDelete) },
            onOpenTimeScheduleManagement = { push(SharedRoute.TimeSlots) },
            onBack = back,
        )
        SharedRoute.TimeSlots -> {
            val original = remember(state.isLoaded) { state }
            var name by remember(original) { mutableStateOf(original.timeScheduleName) }
            SingleScheduleEditContent(
                isNew = false,
                name = name,
                initialSlots = original.timeSlots,
                isDataLoaded = original.isLoaded,
                defaultClassDuration = 45,
                defaultBreakDuration = 10,
                onNameChange = { name = it },
                onSave = { label, slots -> save { repository.updateTimeSlots(slots, label, original) } },
                onBack = back,
            )
        }
        SharedRoute.QuickDelete -> {
            val table = state.activeTable ?: return
            var days by remember(table) { mutableStateOf(emptySet<Int>()) }
            var weeks by remember(table) { mutableStateOf(emptySet<Int>()) }
            val preview = remember(state, days, weeks) {
                state.activeCourses.filter { it.day in days }.flatMap { c ->
                    c.effectiveWeeks(table.totalWeeks).filter { it in weeks }.map { week ->
                        QuickDeletePreviewItem("${c.id}:$week", c.name, week, c.day,
                            c.startSection ?: 0, c.endSection ?: 0)
                    }
                }
            }
            key(state) {
                QuickDeleteContent(
                    state = QuickDeleteContentState(days, weeks, preview, saving, table.totalWeeks),
                    actions = QuickDeleteContentActions(
                        onToggleDay = { days = days.toggle(it) },
                        onToggleWeek = { weeks = weeks.toggle(it) },
                        onSelectAllDays = { days = (1..7).toSet() },
                        onClearFilters = { days = emptySet(); weeks = emptySet() },
                        onExecuteDelete = {
                            val selectedDays = days
                            val selectedWeeks = weeks
                            save {
                                repository.applyScheduleEdit(state, table.id) {
                                    it.removeOccurrences(table.totalWeeks, selectedDays, selectedWeeks)
                                }
                            }
                        },
                    ),
                    onBack = back,
                )
            }
        }
        SharedRoute.Tweak -> {
            val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
            var tableId by remember { mutableStateOf(state.activeTableId) }
            val table = state.tables.find { it.id == tableId } ?: state.activeTable ?: return
            var from by remember { mutableStateOf(today) }
            var to by remember { mutableStateOf(today.plus(1, DateTimeUnit.DAY)) }
            var mode by remember { mutableStateOf(SharedTweakMode.MERGE) }
            val source = table.courseDay(from)
            val target = table.courseDay(to)
            fun count(date: CourseDay?) = state.coursesByTable[table.id].orEmpty().count {
                date != null && it.day == date.day && date.week in it.effectiveWeeks(table.totalWeeks)
            }
            var confirm by remember(state, table, source, target, mode) { mutableStateOf(false) }
            fun moveCourses() {
                confirm = false
                val move = CourseMove.valueOf(mode.name)
                if (source == null || target == null) {
                    ToastManager.show("请选择本学期内的日期")
                } else save {
                    repository.applyScheduleEdit(state, table.id) {
                        it.moveOccurrences(table.totalWeeks, source, target, move)
                    }
                }
            }
            NexioConfirmDialog(
                show = confirm,
                title = "确认覆盖课程",
                summary = "将移除 $to 的 ${count(target)} 节课，并把 $from 的课程移到当天。是否继续？",
                onConfirm = ::moveCourses,
                onDismiss = { confirm = false },
            )
            TweakScheduleContent(
                state = TweakScheduleContentState(
                    state.tables.map { CourseTableSummaryItem(it.id, it.name) }, table.id,
                    mode, from, to, count(source), count(target),
                ),
                actions = TweakScheduleContentActions(
                    onCourseTableSelected = { tableId = it },
                    onTweakModeChanged = { mode = it },
                    onFromDateSelected = { from = it },
                    onToDateSelected = { to = it },
                    onMoveCourses = {
                        if (mode == SharedTweakMode.OVERWRITE && count(target) > 0 &&
                            count(source) > 0 && source != target
                        ) confirm = true else moveCourses()
                    },
                ),
                onBack = back,
            )
        }
        else -> error("Unexpected schedule route")
    }
}
