package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord

/**
 * 教务数据后台同步变动摘要（跨 Android / iOS / 鸿蒙 / 桌面端共享）。
 */
data class AcademicChangeItem(
    val categoryTitle: String,
    val summary: String,
)

data class AcademicChangeNotification(
    val title: String,
    val body: String,
)

/**
 * 课表、考试安排与成绩的纯 Kotlin 差异检测与用户可读提醒文案生成器。
 *
 * 规则：
 * - 课表与成绩在「本地尚无旧数据（首次导入）」时不触发变动通知，避免首次同步刷屏；
 * - 考试安排在已有历史快照（即便旧快照 0 场考试）后新增/变更/取消考试时均会提醒；
 * - 多项数据同时变化时自动合并为一条紧凑摘要通知。
 */
object AcademicDataChangeDetector {

    fun diffSchedule(
        previous: List<ScheduleCourseItem>,
        incoming: List<ScheduleCourseItem>,
    ): AcademicChangeItem? {
        if (previous.isEmpty() || incoming.isEmpty()) return null
        val oldByName = previous.groupBy { it.name.trim() }
            .mapValues { (_, list) -> list.map(::courseSignature).sorted() }
        val newByName = incoming.groupBy { it.name.trim() }
            .mapValues { (_, list) -> list.map(::courseSignature).sorted() }

        val added = newByName.keys.filter { it.isNotBlank() && it !in oldByName }.sorted()
        val removed = oldByName.keys.filter { it.isNotBlank() && it !in newByName }.sorted()
        val updated = newByName.keys.filter { name ->
            val oldSigs = oldByName[name] ?: return@filter false
            oldSigs != newByName[name]
        }.sorted()

        return fromScheduleDiffNames(
            previousCount = previous.size,
            addedNames = added,
            removedNames = removed,
            updatedNames = updated,
        )
    }

    fun fromScheduleDiffNames(
        previousCount: Int,
        addedNames: List<String>,
        removedNames: List<String>,
        updatedNames: List<String>,
    ): AcademicChangeItem? {
        if (previousCount <= 0) return null
        val parts = buildList {
            if (addedNames.isNotEmpty()) add("新增 ${formatNames(addedNames)}")
            if (updatedNames.isNotEmpty()) add("调整 ${formatNames(updatedNames)}")
            if (removedNames.isNotEmpty()) add("移除 ${formatNames(removedNames)}")
        }
        if (parts.isEmpty()) return null
        return AcademicChangeItem(
            categoryTitle = "课表有变动",
            summary = parts.joinToString("；"),
        )
    }

    fun diffExams(
        previous: List<ExamRecord>,
        incoming: List<ExamRecord>,
        hadPreviousSnapshot: Boolean,
    ): AcademicChangeItem? {
        if (!hadPreviousSnapshot) return null
        if (previous.isEmpty() && incoming.isEmpty()) return null

        val oldByKey = previous.associateBy(::examKey)
        val newByKey = incoming.associateBy(::examKey)

        val added = newByKey.entries
            .filter { (k, _) -> k !in oldByKey }
            .map { (_, v) -> formatExamLabel(v) }
            .sorted()
        val removed = oldByKey.entries
            .filter { (k, _) -> k !in newByKey }
            .map { (_, v) -> v.courseName.trim().ifBlank { v.courseCode } }
            .sorted()
        val updated = newByKey.entries
            .filter { (k, v) ->
                val old = oldByKey[k] ?: return@filter false
                examSignature(old) != examSignature(v)
            }
            .map { (_, v) -> formatExamLabel(v) }
            .sorted()

        val parts = buildList {
            if (added.isNotEmpty()) add("新增考试 ${formatNames(added)}")
            if (updated.isNotEmpty()) add("时间/考场变动 ${formatNames(updated)}")
            if (removed.isNotEmpty()) add("取消 ${formatNames(removed)}")
        }
        if (parts.isEmpty()) return null
        return AcademicChangeItem(
            categoryTitle = "考试安排有更新",
            summary = parts.joinToString("；"),
        )
    }

    fun diffGrades(
        previous: List<GradeRecord>,
        incoming: List<GradeRecord>,
    ): AcademicChangeItem? {
        if (previous.isEmpty() || incoming.isEmpty()) return null

        val oldByKey = previous.associateBy(::gradeKey)
        val newByKey = incoming.associateBy(::gradeKey)

        val added = newByKey.entries
            .filter { (k, _) -> k !in oldByKey }
            .map { (_, v) -> formatGradeAddedLabel(v) }
            .sorted()
        val updated = newByKey.entries
            .filter { (k, v) ->
                val old = oldByKey[k] ?: return@filter false
                old.score.trim() != v.score.trim() || old.gradePoint.trim() != v.gradePoint.trim()
            }
            .map { (k, v) ->
                val oldScore = oldByKey[k]?.score?.trim().orEmpty()
                val newScore = v.score.trim()
                if (oldScore.isNotBlank() && newScore.isNotBlank() && oldScore != newScore) {
                    "${v.courseName.trim()}（$oldScore→$newScore）"
                } else {
                    v.courseName.trim()
                }
            }
            .sorted()

        val parts = buildList {
            if (added.isNotEmpty()) add("新出成绩 ${formatNames(added)}")
            if (updated.isNotEmpty()) add("成绩更新 ${formatNames(updated)}")
        }
        if (parts.isEmpty()) return null
        return AcademicChangeItem(
            categoryTitle = "成绩有更新",
            summary = parts.joinToString("；"),
        )
    }

    fun buildNotification(changes: List<AcademicChangeItem>): AcademicChangeNotification? {
        if (changes.isEmpty()) return null
        if (changes.size == 1) {
            val single = changes.first()
            return AcademicChangeNotification(
                title = single.categoryTitle,
                body = single.summary,
            )
        }
        return AcademicChangeNotification(
            title = "教务数据有更新",
            body = changes.joinToString(" · ") { "${it.categoryTitle}：${it.summary}" },
        )
    }

    private fun courseSignature(item: ScheduleCourseItem): String {
        val weeks = item.weeks.distinct().sorted().joinToString(",")
        return "${item.day}|${item.startSection}|${item.endSection}|${item.customStartTime}|${item.customEndTime}|${item.position.trim()}|${item.teacher.trim()}|$weeks"
    }

    private fun examKey(record: ExamRecord): String {
        val code = record.courseCode.trim()
        val name = record.courseName.trim()
        return if (code.isNotBlank()) "$code|$name" else record.id.ifBlank { name }
    }

    private fun examSignature(record: ExamRecord): String =
        "${record.date.trim()}|${record.startTime.trim()}|${record.endTime.trim()}|${record.location.trim()}|${record.remark.trim()}"

    private fun formatExamLabel(record: ExamRecord): String {
        val name = record.courseName.trim().ifBlank { record.courseCode.trim() }
        val dateShort = record.date.trim().removePrefix("${record.date.take(5)}")
            .ifBlank { record.date.trim() }
        val time = record.startTime.trim()
        val suffix = listOf(dateShort, time).filter(String::isNotBlank).joinToString(" ")
        return if (suffix.isNotBlank()) "$name($suffix)" else name
    }

    private fun gradeKey(record: GradeRecord): String =
        "${record.semester.trim()}|${record.courseName.trim()}|${record.examType?.trim().orEmpty()}"

    private fun formatGradeAddedLabel(record: GradeRecord): String {
        val name = record.courseName.trim()
        val score = record.score.trim()
        return if (score.isNotBlank()) "$name $score" else name
    }

    private fun formatNames(items: List<String>, maxDisplay: Int = 2): String {
        if (items.size <= maxDisplay) return items.joinToString("、")
        return "${items.take(maxDisplay).joinToString("、")} 等${items.size}项"
    }
}
