package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.feature.bulletin.data.*
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.campuscard.data.*
import com.wild0408.nanxinshiguang.feature.electricity.data.*
import com.wild0408.nanxinshiguang.feature.exam.data.*
import com.wild0408.nanxinshiguang.feature.grade.data.*
import com.wild0408.nanxinshiguang.feature.grade.ui.AcademicSummaryUiState
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeCenterUiState
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeSyncUiState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.portal.data.*
import com.wild0408.nanxinshiguang.feature.schedule.data.AcademicChangeItem
import com.wild0408.nanxinshiguang.feature.schedule.data.AcademicDataChangeDetector
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

internal suspend fun <T> request(block: suspend () -> T): Result<T> = try {
    val result = block()
    currentCoroutineContext().ensureActive()
    Result.success(result)
} catch (e: Exception) {
    if (e is CancellationException) throw e
    currentCoroutineContext().ensureActive()
    Result.failure(e)
}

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

class CampusServices(val runtime: MultiplatformRuntime, val account: String?) {
    val bound = account != null
    val portal = runtime.portalSession
    val vpnState = runtime.campusVpnEngine?.stateFlow
        ?: MutableStateFlow<CampusVpnGateway.State>(CampusVpnGateway.State.Disconnected)
    internal val cache: SharedFeatureCache? =
        account?.takeIf { it.isNotBlank() }?.let { SharedFeatureCache(runtime, it) }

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
    var card by mutableStateOf<CampusCardAccount?>(null)
    var summary by mutableStateOf<CampusCardSummaryCache?>(null)
    var cardUpdatedAt by mutableStateOf(0L)
    var turnoverTypes by mutableStateOf<List<CampusCardTurnoverType>>(emptyList())
    var turnoverTypesUpdatedAt by mutableStateOf(0L)
    internal var cachedBills by mutableStateOf<List<CachedCardBillEntry>>(emptyList())
    internal var cachedCardStats by mutableStateOf<List<CachedCardStatsEntry>>(emptyList())
    var cacheHydrated by mutableStateOf(false)
    var dorm by mutableStateOf<DormReading?>(null)
    var mapQuery = ""
    var openSubscribed = false
    val dormStore = account?.let { DormStore(runtime, it) }
    private val tokenLock = Mutex()
    private var token: String? = null
    private var lastRefresh: Long? = null
    private val cacheHydrateMutex = Mutex()

    private suspend fun cacheWrite(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // 缓存写失败不影响主流程。
        }
    }

    /**
     * 从本地缓存恢复历史数据（账号隔离），供页面秒开与离线回显。
     * 只加载一次；账号切换时 [rememberCampusServices] 会创建新的 CampusServices。
     */
    suspend fun hydrateCache() = cacheHydrateMutex.withLock {
        if (cacheHydrated) return@withLock
        val store = cache
        if (store == null || !bound) {
            cacheHydrated = true
            return@withLock
        }
        val loaded = coroutineScope {
            val academicDeferred = async { runCatching { store.readAcademic() }.getOrNull() }
            val examDeferred = async { runCatching { store.readExam() }.getOrNull() }
            val gradesDeferred = async { runCatching { store.readGrades() }.getOrNull() }
            val laborDeferred = async { runCatching { store.readLabor() }.getOrNull() }
            val innovationDeferred = async { runCatching { store.readInnovation() }.getOrNull() }
            val cardDeferred = async { runCatching { store.readCampusCard() }.getOrNull() }
            val billsDeferred = async { runCatching { store.readBills() }.getOrNull() }
            val statsDeferred = async { runCatching { store.readCardStats() }.getOrNull() }
            val dormDeferred = async { runCatching { dormStore?.read() }.getOrNull() }
            HydratedCache(
                academic = academicDeferred.await(),
                exam = examDeferred.await(),
                grades = gradesDeferred.await(),
                labor = laborDeferred.await(),
                innovation = innovationDeferred.await(),
                card = cardDeferred.await(),
                bills = billsDeferred.await(),
                stats = statsDeferred.await(),
                dorm = dormDeferred.await(),
            )
        }
        loaded.academic?.let { payload ->
            academic = academic.copy(summary = payload.summary, loading = false, errorMessage = null, portalBound = true)
            academicUpdatedAt = payload.updatedAt
        }
        loaded.exam?.let { payload ->
            exams = ExamScheduleState(
                snapshot = payload.snapshot,
                loading = false,
                status = if (payload.snapshot.exams.isEmpty()) ExamScheduleStatus.Empty else ExamScheduleStatus.Success,
            )
            examsUpdatedAt = payload.updatedAt
        }
        loaded.grades?.let { payload ->
            grades = gradeCenterFromRecords(payload.records)
            gradesUpdatedAt = payload.updatedAt
            gradeSync = GradeSyncUiState()
        }
        loaded.labor?.let { payload ->
            labor = LaborScoreState(
                score = payload.score,
                loading = false,
                status = if (payload.score.hasData) LaborScoreStatus.Success else LaborScoreStatus.Empty,
            )
            laborUpdatedAt = payload.updatedAt
        }
        loaded.innovation?.let { payload ->
            innovation = InnovationCreditState(
                snapshot = payload.snapshot,
                loading = false,
                status = if (payload.snapshot.items.isEmpty()) InnovationCreditStatus.Empty else InnovationCreditStatus.Success,
            )
            innovationUpdatedAt = payload.updatedAt
        }
        loaded.card?.let { payload ->
            payload.card?.let { card = it }
            payload.summary?.let { summary = it }
            cardUpdatedAt = payload.updatedAt
            if (payload.turnoverTypes.isNotEmpty()) {
                turnoverTypes = payload.turnoverTypes
                turnoverTypesUpdatedAt = payload.turnoverTypesUpdatedAt
            }
        }
        cachedBills = loaded.bills?.entries.orEmpty()
        cachedCardStats = loaded.stats?.entries.orEmpty()
        loaded.dorm?.let { dorm = it }
        cacheHydrated = true
    }

    private data class HydratedCache(
        val academic: CachedAcademicPayload?,
        val exam: CachedExamPayload?,
        val grades: CachedGradesPayload?,
        val labor: CachedLaborPayload?,
        val innovation: CachedInnovationPayload?,
        val card: CachedCampusCardPayload?,
        val bills: CachedCardBillsPayload?,
        val stats: CachedCardStatsPayload?,
        val dorm: DormReading?,
    )

    suspend fun <T> withCard(block: suspend (String) -> T): T {
        check(bound) { "请先绑定统一门户" }
        suspend fun ticket() = tokenLock.withLock {
            token ?: portal.icardToken().also { token = it }
        }
        val current = ticket()
        return try {
            block(current)
        } catch (e: IcardUnauthorizedException) {
            tokenLock.withLock { if (token == current) token = null }
            block(ticket())
        }
    }

    suspend fun loadCard(force: Boolean = false) {
        if (!force && card != null && currentTimeMillis() - cardUpdatedAt < FEATURE_CACHE_FRESH_MS) return
        val c = withCard { t ->
            val api = runtime.campusCardApi
            val first = api.getCampusCards(t).firstOrNull() ?: error("未找到校园卡")
            api.queryCardDetail(t, first.account) ?: first
        }
        val now = currentTimeMillis()
        val cachedSummary = CampusCardSummaryCache(
            studentId = account.orEmpty(),
            account = c.account,
            cardName = c.cardName,
            totalCardBalanceYuan = c.totalCardBalanceYuan,
            elecBalanceYuan = c.elecBalanceYuan,
            isLost = c.isLost,
            isFrozen = c.isFrozen,
            maskedBankAcc = c.maskedBankAcc,
            updatedAt = now,
        )
        card = c
        summary = cachedSummary
        cardUpdatedAt = now
        cacheWrite {
            cache?.writeCampusCard(
                CachedCampusCardPayload(
                    updatedAt = now,
                    card = c,
                    summary = cachedSummary,
                    turnoverTypes = turnoverTypes,
                    turnoverTypesUpdatedAt = turnoverTypesUpdatedAt,
                ),
            )
        }
    }

    suspend fun loadTurnoverTypes(force: Boolean = false): Result<List<CampusCardTurnoverType>> {
        if (!force &&
            turnoverTypes.isNotEmpty() &&
            currentTimeMillis() - turnoverTypesUpdatedAt < TURNOVER_TYPES_CACHE_FRESH_MS
        ) {
            return Result.success(turnoverTypes)
        }
        return request { withCard { t -> runtime.campusCardApi.getTurnoverTypes(t) } }
            .onSuccess { types ->
                val now = currentTimeMillis()
                turnoverTypes = types
                turnoverTypesUpdatedAt = now
                cacheWrite {
                    cache?.writeCampusCard(
                        CachedCampusCardPayload(
                            updatedAt = cardUpdatedAt,
                            card = card,
                            summary = summary,
                            turnoverTypes = types,
                            turnoverTypesUpdatedAt = now,
                        ),
                    )
                }
            }
    }

    internal fun cachedBillsFor(queryKey: String): CachedCardBillEntry? =
        cachedBills.firstOrNull { it.queryKey == queryKey }

    internal suspend fun saveCachedBills(entry: CachedCardBillEntry) {
        val next = (cachedBills.filterNot { it.queryKey == entry.queryKey } + entry)
            .sortedByDescending { it.updatedAt }
            .take(8)
        cachedBills = next
        cacheWrite { cache?.writeBills(CachedCardBillsPayload(next)) }
    }

    internal fun cachedCardStatsFor(queryKey: String): CachedCardStatsEntry? =
        cachedCardStats.firstOrNull { it.queryKey == queryKey }

    internal suspend fun saveCachedCardStats(entry: CachedCardStatsEntry) {
        val next = (cachedCardStats.filterNot { it.queryKey == entry.queryKey } + entry)
            .sortedByDescending { it.updatedAt }
            .take(8)
        cachedCardStats = next
        cacheWrite { cache?.writeCardStats(CachedCardStatsPayload(next)) }
    }

    suspend fun queryDorm(room: DormReading) {
        val amount = withCard { runtime.electricityApi.balance(it, room.campus.value, room.building.value, room.room.value) }
        val next = room.record(currentTimeMillis(), amount)
        dormStore?.save(next)
        dorm = next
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

    suspend fun refresh() = supervisorScope {
        hydrateCache()
        if (lastRefresh?.let { currentTimeMillis() - it in 0..60000L } == true) return@supervisorScope
        lastRefresh = currentTimeMillis()
        launch { runtime.bulletinRepository.refreshPreview() }
        launch { request { runtime.sevenSession.refresh() } }
        launch {
            if (runtime.pocketSession.auth.value is PocketUniAuthState.LoggedIn)
                request { runtime.pocketSession.refreshProfileAndCredit() }
        }
        if (bound) {
            request { dorm = dormStore?.read() }
            loadExams()
            loadAcademic()
            request { loadCard() }
            dorm?.let { room ->
                val lastRecordedAt = room.history.lastOrNull()?.first ?: 0L
                if (currentTimeMillis() - lastRecordedAt > FEATURE_CACHE_FRESH_MS) {
                    request { queryDorm(room) }
                }
            }
        }
    }
}

@Composable
fun rememberCampusServices(runtime: MultiplatformRuntime, state: PortalBindingState, active: Boolean, scheduleActive: Boolean): CampusServices {
    val account = (state as? PortalBindingState.Bound)?.bundle?.resolvedAccountId()
    val services = remember(runtime, account) { CampusServices(runtime, account) }
    val scope = rememberCoroutineScope()
    var job by remember(services) { mutableStateOf<Job?>(null) }
    LaunchedEffect(services) {
        services.runtime.bulletinRepository.ensureLoaded()
    }
    DisposableEffect(services) { onDispose { job?.cancel() } }
    LaunchedEffect(services, active, state, scheduleActive) {
        if (state is PortalBindingState.Loading) return@LaunchedEffect
        services.hydrateCache()
        if (scheduleActive && services.bound) scope.launch { services.loadExams() }
        if (active && job?.isActive != true) {
            job = scope.launch { services.refresh() }
        }
    }
    return services
}
