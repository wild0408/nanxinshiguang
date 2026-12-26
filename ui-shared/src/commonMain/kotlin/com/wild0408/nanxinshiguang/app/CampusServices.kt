package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardAccount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverType
import com.wild0408.nanxinshiguang.feature.electricity.data.DormReading
import com.wild0408.nanxinshiguang.feature.electricity.data.DormStore
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleState
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditState
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreState
import com.wild0408.nanxinshiguang.feature.grade.ui.AcademicSummaryUiState
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeCenterUiState
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeSyncUiState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.resolvedAccountId
import com.wild0408.nanxinshiguang.feature.schedule.data.AcademicChangeItem
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal suspend fun <T> request(block: suspend () -> T): Result<T> = try {
    val result = block()
    currentCoroutineContext().ensureActive()
    Result.success(result)
} catch (e: Exception) {
    if (e is CancellationException) throw e
    currentCoroutineContext().ensureActive()
    Result.failure(e)
}

/**
 * 校园服务组合门面：由 [AcademicServicesState]（教务/成绩/考试/劳动/双创）与
 * [CampusCardServicesState]（一卡通/账单/电费）组合而成，统一协调冷启动缓存水合与定时刷新。
 */
class CampusServices(val runtime: MultiplatformRuntime, val account: String?) {
    val bound = account != null
    val portal = runtime.portalSession
    val vpnState = runtime.campusVpnEngine?.stateFlow
        ?: MutableStateFlow<CampusVpnGateway.State>(CampusVpnGateway.State.Disconnected)
    internal val cache: SharedFeatureCache? =
        account?.takeIf { it.isNotBlank() }?.let { SharedFeatureCache(runtime, it) }

    internal val academicState = AcademicServicesState(bound = bound, portal = portal, cache = cache)
    internal val cardState = CampusCardServicesState(runtime = runtime, account = account, cache = cache)

    var academic: AcademicSummaryUiState
        get() = academicState.academic
        set(value) { academicState.academic = value }
    var academicUpdatedAt: Long
        get() = academicState.academicUpdatedAt
        set(value) { academicState.academicUpdatedAt = value }
    var exams: ExamScheduleState
        get() = academicState.exams
        set(value) { academicState.exams = value }
    var examsUpdatedAt: Long
        get() = academicState.examsUpdatedAt
        set(value) { academicState.examsUpdatedAt = value }
    var grades: GradeCenterUiState
        get() = academicState.grades
        set(value) { academicState.grades = value }
    var gradeSync: GradeSyncUiState
        get() = academicState.gradeSync
        set(value) { academicState.gradeSync = value }
    var gradesUpdatedAt: Long
        get() = academicState.gradesUpdatedAt
        set(value) { academicState.gradesUpdatedAt = value }
    var labor: LaborScoreState
        get() = academicState.labor
        set(value) { academicState.labor = value }
    var laborUpdatedAt: Long
        get() = academicState.laborUpdatedAt
        set(value) { academicState.laborUpdatedAt = value }
    var innovation: InnovationCreditState
        get() = academicState.innovation
        set(value) { academicState.innovation = value }
    var innovationUpdatedAt: Long
        get() = academicState.innovationUpdatedAt
        set(value) { academicState.innovationUpdatedAt = value }

    var card: CampusCardAccount?
        get() = cardState.card
        set(value) { cardState.card = value }
    var summary: CampusCardSummaryCache?
        get() = cardState.summary
        set(value) { cardState.summary = value }
    var cardUpdatedAt: Long
        get() = cardState.cardUpdatedAt
        set(value) { cardState.cardUpdatedAt = value }
    var turnoverTypes: List<CampusCardTurnoverType>
        get() = cardState.turnoverTypes
        set(value) { cardState.turnoverTypes = value }
    var turnoverTypesUpdatedAt: Long
        get() = cardState.turnoverTypesUpdatedAt
        set(value) { cardState.turnoverTypesUpdatedAt = value }
    var dorm: DormReading?
        get() = cardState.dorm
        set(value) { cardState.dorm = value }
    val dormStore: DormStore?
        get() = cardState.dormStore

    var cacheHydrated by mutableStateOf(false)
    var mapQuery = ""
    var openSubscribed = false
    private var lastRefresh: Long? = null
    private val cacheHydrateMutex = Mutex()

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
        academicState.applyHydrated(
            academicPayload = loaded.academic,
            examPayload = loaded.exam,
            gradesPayload = loaded.grades,
            laborPayload = loaded.labor,
            innovationPayload = loaded.innovation,
        )
        cardState.applyHydrated(
            cardPayload = loaded.card,
            billsPayload = loaded.bills,
            statsPayload = loaded.stats,
            dormReading = loaded.dorm,
        )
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

    suspend fun <T> withCard(block: suspend (String) -> T): T = cardState.withCard(block)
    suspend fun loadCard(force: Boolean = false) = cardState.loadCard(force)
    suspend fun loadTurnoverTypes(force: Boolean = false) = cardState.loadTurnoverTypes(force)
    internal fun cachedBillsFor(queryKey: String) = cardState.cachedBillsFor(queryKey)
    internal suspend fun saveCachedBills(entry: CachedCardBillEntry) = cardState.saveCachedBills(entry)
    internal fun cachedCardStatsFor(queryKey: String) = cardState.cachedCardStatsFor(queryKey)
    internal suspend fun saveCachedCardStats(entry: CachedCardStatsEntry) = cardState.saveCachedCardStats(entry)
    suspend fun queryDorm(room: DormReading) = cardState.queryDorm(room)

    suspend fun loadAcademic(force: Boolean = false) = academicState.loadAcademic(force)
    suspend fun loadExams(force: Boolean = false) = academicState.loadExams(force)
    suspend fun loadGrades(force: Boolean = false) = academicState.loadGrades(force)
    suspend fun syncExamsForDiff(): Pair<Boolean, AcademicChangeItem?> = academicState.syncExamsForDiff()
    suspend fun syncGradesForDiff(): Pair<Boolean, AcademicChangeItem?> = academicState.syncGradesForDiff()
    suspend fun loadLabor(force: Boolean = false) = academicState.loadLabor(force)
    suspend fun loadInnovation(force: Boolean = false) = academicState.loadInnovation(force)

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
fun rememberCampusServices(
    runtime: MultiplatformRuntime,
    state: PortalBindingState,
    active: Boolean,
    scheduleActive: Boolean,
): CampusServices {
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
