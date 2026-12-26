package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleState
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleStatus
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditState
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditStatus
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreState
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreStatus
import com.wild0408.nanxinshiguang.feature.grade.data.latestGradeSemester
import com.wild0408.nanxinshiguang.feature.grade.data.orderedGradeSemesters
import com.wild0408.nanxinshiguang.feature.grade.data.summarizeGradeRecords
import com.wild0408.nanxinshiguang.feature.grade.ui.AcademicSummaryUiState
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeCenterUiState
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeSyncUiState
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalSession
import com.wild0408.nanxinshiguang.feature.schedule.data.AcademicChangeItem
import com.wild0408.nanxinshiguang.feature.schedule.data.AcademicDataChangeDetector
import kotlinx.coroutines.CancellationException

internal fun gradeCenterFromRecords(records: List<GradeRecord>): GradeCenterUiState {
    if (records.isEmpty()) return GradeCenterUiState()
    val semesters = orderedGradeSemesters(records.map { it.semester })
    val summaries = semesters.associateWith { semester -> summarizeGradeRecords(records, semester) }
    val selected = latestGradeSemester(semesters) ?: semesters.firstOrNull()
    return GradeCenterUiState(
        semesters = semesters,
        selectedSemester = selected,
        summary = selected?.let { summaries[it] },
        records = records,
        semesterSummaries = summaries,
    )
}

/**
 * 教务与学业域状态容器：集中管理学业概览、考试安排、成绩、劳动教育与双创学分的状态与缓存回写。
 */
internal class AcademicServicesState(
    private val bound: Boolean,
    private val portal: KtorPortalSession,
    private val cache: SharedFeatureCache?,
) {
    var academic by mutableStateOf(AcademicSummaryUiState(portalBound = bound, loading = false))
    var academicUpdatedAt by mutableStateOf(0L)
    var exams by mutableStateOf(ExamScheduleState(status = if (bound) ExamScheduleStatus.Idle else ExamScheduleStatus.NotLoggedIn))
    var examsUpdatedAt by mutableStateOf(0L)
    var grades by mutableStateOf(GradeCenterUiState())
    var gradeSync by mutableStateOf(GradeSyncUiState())
    var gradesUpdatedAt by mutableStateOf(0L)
    var labor by mutableStateOf(LaborScoreState(status = if (bound) LaborScoreStatus.Idle else LaborScoreStatus.NotLoggedIn))
    var laborUpdatedAt by mutableStateOf(0L)
    var innovation by mutableStateOf(InnovationCreditState(status = if (bound) InnovationCreditStatus.Idle else InnovationCreditStatus.NotLoggedIn))
    var innovationUpdatedAt by mutableStateOf(0L)

    private suspend fun cacheWrite(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // 缓存写失败不影响主流程。
        }
    }

    fun applyHydrated(
        academicPayload: CachedAcademicPayload?,
        examPayload: CachedExamPayload?,
        gradesPayload: CachedGradesPayload?,
        laborPayload: CachedLaborPayload?,
        innovationPayload: CachedInnovationPayload?,
    ) {
        academicPayload?.let { payload ->
            academic = academic.copy(summary = payload.summary, loading = false, errorMessage = null, portalBound = true)
            academicUpdatedAt = payload.updatedAt
        }
        examPayload?.let { payload ->
            exams = ExamScheduleState(
                snapshot = payload.snapshot,
                loading = false,
                status = if (payload.snapshot.exams.isEmpty()) ExamScheduleStatus.Empty else ExamScheduleStatus.Success,
            )
            examsUpdatedAt = payload.updatedAt
        }
        gradesPayload?.let { payload ->
            grades = gradeCenterFromRecords(payload.records)
            gradesUpdatedAt = payload.updatedAt
            gradeSync = GradeSyncUiState()
        }
        laborPayload?.let { payload ->
            labor = LaborScoreState(
                score = payload.score,
                loading = false,
                status = if (payload.score.hasData) LaborScoreStatus.Success else LaborScoreStatus.Empty,
            )
            laborUpdatedAt = payload.updatedAt
        }
        innovationPayload?.let { payload ->
            innovation = InnovationCreditState(
                snapshot = payload.snapshot,
                loading = false,
                status = if (payload.snapshot.items.isEmpty()) InnovationCreditStatus.Empty else InnovationCreditStatus.Success,
            )
            innovationUpdatedAt = payload.updatedAt
        }
    }

    suspend fun loadAcademic(force: Boolean = false) {
        if (!force &&
            academic.summary != null &&
            currentTimeMillis() - academicUpdatedAt < FEATURE_CACHE_FRESH_MS
        ) {
            return
        }
        academic = academic.copy(loading = true, errorMessage = null, portalBound = bound)
        val data = portal.fetchAcademicSummary()
        val now = currentTimeMillis()
        data.onSuccess { summaryData ->
            academic = academic.copy(
                loading = false,
                summary = summaryData,
                errorMessage = null,
                portalBound = true,
            )
            academicUpdatedAt = now
            cacheWrite { cache?.writeAcademic(CachedAcademicPayload(now, summaryData)) }
        }.onFailure { error ->
            val hasCache = academic.summary != null
            academic = academic.copy(
                loading = false,
                errorMessage = if (hasCache) null else friendlyErrorMessage(error, "学业概览查询失败"),
                portalBound = bound,
            )
        }
    }

    suspend fun loadExams(force: Boolean = false) {
        if (!force &&
            exams.snapshot != null &&
            currentTimeMillis() - examsUpdatedAt < FEATURE_CACHE_FRESH_MS
        ) {
            return
        }
        if (exams.loading) return
        val previous = exams
        exams = exams.copy(
            loading = true,
            error = null,
            status = if (previous.snapshot != null) ExamScheduleStatus.Success else ExamScheduleStatus.Loading,
        )
        val result = portal.fetchExamSchedule()
        val now = currentTimeMillis()
        result.onSuccess { snapshot ->
            val useSnapshot = if (snapshot.exams.isEmpty() && previous.snapshot?.exams?.isNotEmpty() == true) {
                previous.snapshot ?: snapshot
            } else {
                snapshot
            }
            exams = ExamScheduleState(
                snapshot = useSnapshot,
                loading = false,
                status = if (useSnapshot.exams.isEmpty()) ExamScheduleStatus.Empty else ExamScheduleStatus.Success,
            )
            examsUpdatedAt = now
            cacheWrite { cache?.writeExam(CachedExamPayload(now, useSnapshot)) }
        }.onFailure { error ->
            exams = previous.copy(
                loading = false,
                status = if (previous.snapshot != null) ExamScheduleStatus.Success else ExamScheduleStatus.Error,
                error = if (previous.snapshot != null) null else friendlyErrorMessage(error, "查询考试失败"),
            )
        }
    }

    suspend fun loadGrades(force: Boolean = false) {
        if (!force &&
            grades.records.isNotEmpty() &&
            currentTimeMillis() - gradesUpdatedAt < FEATURE_CACHE_FRESH_MS
        ) {
            return
        }
        if (gradeSync.loading) return
        gradeSync = GradeSyncUiState(loading = true)
        val result = portal.fetchGrades()
        val now = currentTimeMillis()
        result.onSuccess { records ->
            grades = gradeCenterFromRecords(records)
            gradesUpdatedAt = now
            gradeSync = GradeSyncUiState()
            cacheWrite { cache?.writeGrades(CachedGradesPayload(now, records)) }
        }.onFailure { error ->
            gradeSync = GradeSyncUiState(
                loading = false,
                errorMessage = if (grades.records.isNotEmpty()) null else friendlyErrorMessage(error, "成绩同步失败"),
            )
        }
    }

    /** 每日静默同步考试安排并返回与本地缓存的变动摘要。 */
    suspend fun syncExamsForDiff(): Pair<Boolean, AcademicChangeItem?> {
        val prevSnapshot = exams.snapshot ?: cache?.readExam()?.snapshot
        val result = portal.fetchExamSchedule()
        val now = currentTimeMillis()
        var succeeded = false
        var change: AcademicChangeItem? = null
        result.onSuccess { snapshot ->
            val keepPrevious = snapshot.exams.isEmpty() && prevSnapshot?.exams?.isNotEmpty() == true
            val nextSnapshot = if (keepPrevious) prevSnapshot ?: snapshot else snapshot
            exams = ExamScheduleState(
                snapshot = nextSnapshot,
                loading = false,
                status = if (nextSnapshot.exams.isEmpty()) ExamScheduleStatus.Empty else ExamScheduleStatus.Success,
            )
            examsUpdatedAt = now
            cacheWrite { cache?.writeExam(CachedExamPayload(now, nextSnapshot)) }
            succeeded = true
            change = AcademicDataChangeDetector.diffExams(
                previous = prevSnapshot?.exams.orEmpty(),
                incoming = nextSnapshot.exams,
                hadPreviousSnapshot = prevSnapshot != null,
            )
        }
        return succeeded to change
    }

    /** 每日静默同步成绩并返回与本地缓存的变动摘要。 */
    suspend fun syncGradesForDiff(): Pair<Boolean, AcademicChangeItem?> {
        val prevRecords = grades.records.ifEmpty { cache?.readGrades()?.records.orEmpty() }
        val result = portal.fetchGrades()
        val now = currentTimeMillis()
        var succeeded = false
        var change: AcademicChangeItem? = null
        result.onSuccess { records ->
            if (records.isNotEmpty()) {
                grades = gradeCenterFromRecords(records)
                gradesUpdatedAt = now
                gradeSync = GradeSyncUiState()
                cacheWrite { cache?.writeGrades(CachedGradesPayload(now, records)) }
                succeeded = true
                change = AcademicDataChangeDetector.diffGrades(
                    previous = prevRecords,
                    incoming = records,
                )
            }
        }
        return succeeded to change
    }

    suspend fun loadLabor(force: Boolean = false) {
        if (!force &&
            labor.score != null &&
            currentTimeMillis() - laborUpdatedAt < FEATURE_CACHE_FRESH_MS
        ) {
            return
        }
        if (labor.loading) return
        val previous = labor
        labor = labor.copy(
            loading = true,
            error = null,
            status = if (previous.score != null) LaborScoreStatus.Success else LaborScoreStatus.Loading,
        )
        val result = request { portal.laborScore() }
        val now = currentTimeMillis()
        result.onSuccess { score ->
            labor = LaborScoreState(
                score = score,
                loading = false,
                status = if (score.hasData) LaborScoreStatus.Success else LaborScoreStatus.Empty,
            )
            laborUpdatedAt = now
            cacheWrite { cache?.writeLabor(CachedLaborPayload(now, score)) }
        }.onFailure { error ->
            labor = previous.copy(
                loading = false,
                status = if (previous.score != null) LaborScoreStatus.Success else LaborScoreStatus.Error,
                error = if (previous.score != null) null else friendlyErrorMessage(error, "劳动教育成绩查询失败"),
            )
        }
    }

    suspend fun loadInnovation(force: Boolean = false) {
        if (!force &&
            innovation.snapshot != null &&
            currentTimeMillis() - innovationUpdatedAt < FEATURE_CACHE_FRESH_MS
        ) {
            return
        }
        if (innovation.loading) return
        val previous = innovation
        innovation = innovation.copy(
            loading = true,
            error = null,
            status = if (previous.snapshot != null) InnovationCreditStatus.Success else InnovationCreditStatus.Loading,
        )
        val result = request { portal.innovationCredits() }
        val now = currentTimeMillis()
        result.onSuccess { snapshot ->
            innovation = InnovationCreditState(
                snapshot = snapshot,
                loading = false,
                status = if (snapshot.items.isEmpty()) InnovationCreditStatus.Empty else InnovationCreditStatus.Success,
            )
            innovationUpdatedAt = now
            cacheWrite { cache?.writeInnovation(CachedInnovationPayload(now, snapshot)) }
        }.onFailure { error ->
            innovation = previous.copy(
                loading = false,
                status = if (previous.snapshot != null) InnovationCreditStatus.Success else InnovationCreditStatus.Error,
                error = if (previous.snapshot != null) null else friendlyErrorMessage(error, "双创学分查询失败"),
            )
        }
    }
}
