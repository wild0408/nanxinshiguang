package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.bulletin.data.*
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinPreviewUiState
import com.wild0408.nanxinshiguang.feature.campuscard.data.*
import com.wild0408.nanxinshiguang.feature.electricity.data.*
import com.wild0408.nanxinshiguang.feature.exam.data.*
import com.wild0408.nanxinshiguang.feature.grade.ui.AcademicSummaryUiState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.portal.data.*
import com.wild0408.nanxinshiguang.feature.servicehub.ui.UpcomingExamBrief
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

fun upcoming(snapshot: ExamScheduleSnapshot?, today: LocalDate) =
    snapshot?.exams.orEmpty().mapNotNull { exam ->
        val day = runCatching { LocalDate.parse(exam.date) }.getOrNull() ?: return@mapNotNull null
        if (day < today) null else UpcomingExamBrief(exam, today.daysUntil(day))
    }.sortedWith(compareBy({ it.daysUntil }, { it.record.startTime }))

class CampusServices(val runtime: MultiplatformRuntime, val account: String?) {
    val bound = account != null
    val portal = runtime.portalSession
    val vpnState = runtime.campusVpnEngine?.stateFlow
        ?: MutableStateFlow<CampusVpnGateway.State>(CampusVpnGateway.State.Disconnected)
    var academic by mutableStateOf(AcademicSummaryUiState(portalBound = bound, loading = false))
    var exams by mutableStateOf(ExamScheduleState(status = if (bound) ExamScheduleStatus.Idle else ExamScheduleStatus.NotLoggedIn))
    var card by mutableStateOf<CampusCardAccount?>(null)
    var summary by mutableStateOf<CampusCardSummaryCache?>(null)
    var dorm by mutableStateOf<DormReading?>(null)
    var mapQuery = ""
    var openSubscribed = false
    var bulletin by mutableStateOf(BulletinPreviewUiState())
    var subscription by mutableStateOf(BulletinSubscriptionConfig())
    val subscriptions = JsonFileStore(runtime.filesDir / "bulletin_subscriptions.json", BulletinSubscriptionConfig.serializer())

    fun markRead(id: String) {
        bulletin = bulletin.copy(readIds = bulletin.readIds + id)
    }

    val dormStore = account?.let { DormStore(runtime, it) }
    private val tokenLock = Mutex()
    private var token: String? = null
    private var lastRefresh: Long? = null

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

    suspend fun loadCard() = withCard { t ->
        val api = runtime.campusCardApi
        val first = api.getCampusCards(t).firstOrNull() ?: error("未找到校园卡")
        val c = api.queryCardDetail(t, first.account) ?: first
        card = c
        summary = CampusCardSummaryCache(account.orEmpty(), c.account, c.cardName, c.totalCardBalanceYuan,
            c.elecBalanceYuan, c.isLost, c.isFrozen, c.maskedBankAcc, currentTimeMillis())
    }

    suspend fun queryDorm(room: DormReading) {
        val amount = withCard { runtime.electricityApi.balance(it, room.campus.value, room.building.value, room.room.value) }
        val next = room.record(currentTimeMillis(), amount)
        dormStore?.save(next)
        dorm = next
    }

    suspend fun loadAcademic() {
        academic = academic.copy(loading = true, errorMessage = null)
        val data = portal.fetchAcademicSummary()
        academic = academic.copy(loading = false, summary = data.getOrNull() ?: academic.summary,
            errorMessage = data.exceptionOrNull()?.message)
    }

    suspend fun loadExams() {
        exams = exams.copy(loading = true, status = ExamScheduleStatus.Loading, error = null)
        exams = portal.fetchExamSchedule().fold(
            { ExamScheduleState(it, status = if (it.exams.isEmpty()) ExamScheduleStatus.Empty else ExamScheduleStatus.Success) },
            { exams.copy(loading = false, status = ExamScheduleStatus.Error, error = it.message ?: "查询考试失败") },
        )
    }

    suspend fun loadBulletin() {
        if (bulletin.isLoading) return
        bulletin = bulletin.copy(isLoading = true, errorMessage = null)
        try {
            request { runtime.bulletinClient.fetch() }
                .onSuccess { bulletin = bulletin.copy(items = it.items) }
                .onFailure { bulletin = bulletin.copy(errorMessage = "公告加载失败，请检查校园网连接") }
        } finally {
            bulletin = bulletin.copy(isLoading = false)
        }
    }

    suspend fun refresh() = supervisorScope {
        if (lastRefresh?.let { currentTimeMillis() - it in 0..60000L } == true) return@supervisorScope
        lastRefresh = currentTimeMillis()
        launch { loadBulletin() }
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
            dorm?.let { request { queryDorm(it) } }
        }
    }
}

@Composable
fun rememberCampusServices(runtime: MultiplatformRuntime, state: PortalBindingState, active: Boolean): CampusServices {
    val account = (state as? PortalBindingState.Bound)?.bundle?.resolvedAccountId()
    val services = remember(runtime, account) { CampusServices(runtime, account) }
    val scope = rememberCoroutineScope()
    var job by remember(services) { mutableStateOf<Job?>(null) }
    LaunchedEffect(services) {
        val initial = services.subscriptions.readOrNull() ?: BulletinSubscriptionConfig()
        if (!services.subscription.hasRules) services.subscription = initial
        snapshotFlow { services.subscription }.collect {
            if (it != initial || services.subscriptions.readOrNull() != it) {
                request { services.subscriptions.write(it) }
            }
        }
    }
    DisposableEffect(services) { onDispose { job?.cancel() } }
    LaunchedEffect(services, active, state) {
        if (active && state !is PortalBindingState.Loading && job?.isActive != true)
            job = scope.launch { services.refresh() }
    }
    return services
}
