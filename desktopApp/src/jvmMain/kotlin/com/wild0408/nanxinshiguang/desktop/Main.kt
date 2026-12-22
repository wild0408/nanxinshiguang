package com.wild0408.nanxinshiguang.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitch
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.core.ui.theme.NanxinBaseTheme
import com.wild0408.nanxinshiguang.feature.booking.data.BookingVenueAvailabilityPreview
import com.wild0408.nanxinshiguang.feature.booking.ui.CampusBookingActions
import com.wild0408.nanxinshiguang.feature.booking.ui.CampusBookingContent
import com.wild0408.nanxinshiguang.feature.booking.ui.CampusBookingUiState
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BULLETIN_TAB_SUBSCRIBED
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinActions
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinContent
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinListUiState
import com.wild0408.nanxinshiguang.feature.bus.data.createBusRepository
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapContent
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapUiState
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardAccount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardBillItem
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardCategoryStat
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTrendPoint
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverCount
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardActions
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardContent
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardUiState
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapClient
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapActions
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapContent
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapUiState
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.classroom.data.ClassroomOccupancy
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomContent
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomUiState
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityLocation
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityCenterContent
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityUiState
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleSnapshot
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleState
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleStatus
import com.wild0408.nanxinshiguang.feature.exam.ui.ExamScheduleContent
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcelSource
import com.wild0408.nanxinshiguang.feature.express.data.ExpressSmsParser
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressActions
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContent
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContentUiState
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditItem
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditSnapshot
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditState
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditStatus
import com.wild0408.nanxinshiguang.feature.grade.data.LaborOfficialResult
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScore
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreState
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreStatus
import com.wild0408.nanxinshiguang.feature.grade.data.summarizeGradeRecords
import com.wild0408.nanxinshiguang.feature.grade.ui.AcademicSummaryUiState
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeCenterContent
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeCenterUiState
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeSyncUiState
import com.wild0408.nanxinshiguang.feature.library.data.LibraryBookSummary
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryContent
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryUiState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniActivityItem
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniConstants
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditSummary
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniUserProfile
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.PocketUniActions
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.PocketUniContent
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.PocketUniUiState
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherSnapshot
import com.wild0408.nanxinshiguang.feature.servicehub.data.createCampusWeatherApi
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOrderRecord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOverviewState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaRidingCard
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSurroundingCar
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaUserProfile
import com.wild0408.nanxinshiguang.feature.sevenma.ui.NUIST_CENTER_GCJ_LAT
import com.wild0408.nanxinshiguang.feature.sevenma.ui.NUIST_CENTER_GCJ_LNG
import com.wild0408.nanxinshiguang.feature.sevenma.ui.SevenMaActions
import com.wild0408.nanxinshiguang.feature.sevenma.ui.SevenMaContent
import com.wild0408.nanxinshiguang.feature.sevenma.ui.SevenMaUiState
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.app_name
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import java.util.concurrent.ConcurrentHashMap

private enum class DesktopRoute(val label: String) {
    HOME("总览"),
    CAMPUSMAP("校园地图 2.5D"),
    BUS("校园公交(实时)"),
    EXAM("考试安排"),
    CLASSROOM("空教室"),
    LIBRARY("图书馆"),
    ELECTRICITY("寝室电费"),
    GRADE("成绩中心"),
    POCKETUNI("第二课堂"),
    BOOKING("场馆预约"),
    CAMPUSCARD("校园一卡通"),
    EXPRESS("快递取件中心"),
    BULLETIN("校园公告"),
    SEVENMA("7MA 共享单车"),
}

fun main() = application {
    AppLog.install(debugEnabled = true) { level, tag, message, throwable ->
        println("[$level][$tag] $message")
        throwable?.printStackTrace()
    }

    var toastBanner by remember { mutableStateOf<String?>(null) }
    val desktopHost = remember { DesktopPlatformUiHost(onToast = { toastBanner = it }) }
    LaunchedEffect(desktopHost) {
        ToastManager.install { toastBanner = it }
    }

    Window(
        onCloseRequest = ::exitApplication,
        title = "南信拾光 · Compose Multiplatform 桌面验收台",
        state = rememberWindowState(width = 440.dp, height = 860.dp),
    ) {
        var darkTheme by remember { mutableStateOf(false) }
        var route by remember { mutableStateOf(DesktopRoute.HOME) }

        CompositionLocalProvider(LocalPlatformUiHost provides desktopHost) {
            NanxinBaseTheme(
                darkTheme = darkTheme,
                materialLevel = NexioMaterialLevel.Soft,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (route) {
                        DesktopRoute.HOME -> DesktopHomeHub(
                            darkTheme = darkTheme,
                            onToggleDark = { darkTheme = it },
                            toastBanner = toastBanner,
                            onNavigate = { route = it },
                        )
                        DesktopRoute.CAMPUSMAP -> DesktopLiveCampusMap(
                            onOpenBus = { route = DesktopRoute.BUS },
                            onOpenClassroom = { route = DesktopRoute.CLASSROOM },
                            onOpenSevenMa = { route = DesktopRoute.SEVENMA },
                            onBack = { route = DesktopRoute.HOME },
                        )
                        DesktopRoute.BUS -> DesktopLiveBusMap(onBack = { route = DesktopRoute.HOME })
                        DesktopRoute.EXAM -> DesktopExamDemo(onBack = { route = DesktopRoute.HOME })
                        DesktopRoute.CLASSROOM -> DesktopClassroomDemo(onBack = { route = DesktopRoute.HOME })
                        DesktopRoute.LIBRARY -> DesktopLibraryDemo(onBack = { route = DesktopRoute.HOME })
                        DesktopRoute.ELECTRICITY -> DesktopElectricityDemo(onBack = { route = DesktopRoute.HOME })
                        DesktopRoute.GRADE -> DesktopGradeDemo(onBack = { route = DesktopRoute.HOME })
                        DesktopRoute.POCKETUNI -> DesktopPocketUniDemo(onBack = { route = DesktopRoute.HOME })
                        DesktopRoute.BOOKING -> DesktopBookingDemo(onBack = { route = DesktopRoute.HOME })
                        DesktopRoute.CAMPUSCARD -> DesktopCampusCardDemo(onBack = { route = DesktopRoute.HOME })
                        DesktopRoute.EXPRESS -> DesktopExpressDemo(
                            onOpenMap = { route = DesktopRoute.CAMPUSMAP },
                            onBack = { route = DesktopRoute.HOME },
                        )
                        DesktopRoute.BULLETIN -> DesktopBulletinDemo(onBack = { route = DesktopRoute.HOME })
                        DesktopRoute.SEVENMA -> DesktopSevenMaDemo(onBack = { route = DesktopRoute.HOME })
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopHomeHub(
    darkTheme: Boolean,
    onToggleDark: (Boolean) -> Unit,
    toastBanner: String?,
    onNavigate: (DesktopRoute) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val weatherApi = remember { createCampusWeatherApi() }
    var weather by remember { mutableStateOf<CampusWeatherSnapshot?>(null) }
    var weatherStatus by remember { mutableStateOf("点击拉取南信大实时天气（:shared Ktor CIO）") }
    var showConfirm by remember { mutableStateOf(false) }

    val sampleParcel = remember {
        ExpressSmsParser.parse(
            "【圆通快递】尾号3861包裹已到南信大气象谷驿站，凭213-1-7599取件",
        ).firstOrNull()
    }

    DocumentPageScaffold(
        title = stringResource(Res.string.app_name),
        onBack = { ToastManager.show("当前已在桌面验收首页") },
    ) { paddingValues, scrollBehavior, _ ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = paddingValues.calculateTopPadding() + 12.dp,
                bottom = paddingValues.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NexioText(
                            text = "Phase 3A + 3B + 3C 跨平台页面直达（:ui-shared · 13 大功能）",
                            style = NexioTheme.textStyles.headline1,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NexioTextButton(
                                text = "2.5D 校园地图",
                                primary = true,
                                onClick = { onNavigate(DesktopRoute.CAMPUSMAP) },
                                modifier = Modifier.weight(1f),
                            )
                            NexioTextButton(
                                text = "实时公交 2.5D",
                                primary = true,
                                onClick = { onNavigate(DesktopRoute.BUS) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NexioTextButton(
                                text = "快递取件",
                                onClick = { onNavigate(DesktopRoute.EXPRESS) },
                                modifier = Modifier.weight(1f),
                            )
                            NexioTextButton(
                                text = "校园公告",
                                onClick = { onNavigate(DesktopRoute.BULLETIN) },
                                modifier = Modifier.weight(1f),
                            )
                            NexioTextButton(
                                text = "7MA 骑行",
                                onClick = { onNavigate(DesktopRoute.SEVENMA) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NexioTextButton(
                                text = "考试安排",
                                onClick = { onNavigate(DesktopRoute.EXAM) },
                                modifier = Modifier.weight(1f),
                            )
                            NexioTextButton(
                                text = "空教室",
                                onClick = { onNavigate(DesktopRoute.CLASSROOM) },
                                modifier = Modifier.weight(1f),
                            )
                            NexioTextButton(
                                text = "图书馆",
                                onClick = { onNavigate(DesktopRoute.LIBRARY) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NexioTextButton(
                                text = "寝室电费",
                                onClick = { onNavigate(DesktopRoute.ELECTRICITY) },
                                modifier = Modifier.weight(1f),
                            )
                            NexioTextButton(
                                text = "成绩中心",
                                onClick = { onNavigate(DesktopRoute.GRADE) },
                                modifier = Modifier.weight(1f),
                            )
                            NexioTextButton(
                                text = "第二课堂",
                                onClick = { onNavigate(DesktopRoute.POCKETUNI) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NexioTextButton(
                                text = "场馆预约",
                                onClick = { onNavigate(DesktopRoute.BOOKING) },
                                modifier = Modifier.weight(1f),
                            )
                            NexioTextButton(
                                text = "校园一卡通",
                                onClick = { onNavigate(DesktopRoute.CAMPUSCARD) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NexioText(text = "深色模式（NexioTheme）")
                            NexioSwitch(checked = darkTheme, onCheckedChange = onToggleDark)
                        }
                        toastBanner?.let { msg ->
                            NexioText(
                                text = "Toast：$msg",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.primary,
                            )
                        }
                        NexioText(
                            text = sampleParcel?.let {
                                "快递解析：${it.carrier} · ${it.station} · ${it.pickupCode}"
                            } ?: "未匹配",
                            style = NexioTheme.textStyles.footnote1,
                        )
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NexioText(
                            text = "南信大实时天气（:shared CampusWeatherApi）",
                            style = NexioTheme.textStyles.headline1,
                        )
                        NexioText(
                            text = weather?.let {
                                "${it.temperatureC}°C · 体感 ${it.apparentTempC}°C · 湿度 ${it.humidityPercent}%"
                            } ?: weatherStatus,
                            style = NexioTheme.textStyles.body2,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NexioTextButton(
                                text = "拉取实时天气",
                                primary = true,
                                onClick = {
                                    weatherStatus = "请求中..."
                                    scope.launch {
                                        weather = runCatching { weatherApi.fetchNuistWeather() }.getOrNull()
                                        if (weather == null) weatherStatus = "拉取失败，请检查网络"
                                    }
                                },
                            )
                            NexioTextButton(
                                text = "测试弹窗",
                                onClick = { showConfirm = true },
                            )
                        }
                    }
                }
            }
        }
    }

    NexioConfirmDialog(
        show = showConfirm,
        title = "跨平台 OverlayDialog 验收",
        summary = "该弹窗、按钮与三语文案均来自 :ui-shared，可在 Android / 桌面 / iOS / 鸿蒙共用。",
        onConfirm = { ToastManager.show("确认成功") },
        onDismiss = { showConfirm = false },
    )
}

@Composable
private fun DesktopLiveBusMap(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val busRepo = remember { createBusRepository() }
    val mapClient = remember { CampusMapClient() }
    val tileCache = remember { ConcurrentHashMap<String, ImageBitmap>() }
    val missingTiles = remember { ConcurrentHashMap.newKeySet<String>() }
    var tileRevision by remember { mutableIntStateOf(0) }
    var mapState by remember { mutableStateOf(BusMapUiState(loading = true)) }

    fun requestTiles(coords: List<TileCoord>) {
        coords.forEach { coord ->
            val key = coord.cacheKey
            if (tileCache.containsKey(key) || key in missingTiles) return@forEach
            scope.launch {
                val bytes = runCatching { mapClient.fetchTileBytes(coord) }.getOrNull()
                if (bytes == null) {
                    missingTiles.add(key)
                } else {
                    decodeImageBitmap(bytes)?.let { img ->
                        tileCache[key] = img
                        tileRevision++
                    }
                }
            }
        }
    }

    suspend fun refreshBus() {
        mapState = mapState.copy(loading = true)
        runCatching { busRepo.fetchSnapshot() }
            .onSuccess { snap -> mapState = BusMapUiState(snapshot = snap, loading = false) }
            .onFailure { err -> mapState = mapState.copy(loading = false, error = err.message ?: "刷新失败") }
    }

    LaunchedEffect(Unit) {
        val overview = buildList {
            for (tx in 2..9) for (ty in 7..11) add(TileCoord(CampusMapProjection.MIN_ZOOM, tx, ty))
        }
        requestTiles(overview)
        while (isActive) {
            refreshBus()
            delay(5_000L)
        }
    }

    BusMapContent(
        mapState = mapState,
        tileRevision = tileRevision,
        peekTileImage = { coord -> tileCache[coord.cacheKey] },
        onRequestTiles = ::requestTiles,
        onRefresh = { scope.launch { refreshBus() } },
        onBack = onBack,
    )
}

@Composable
private fun DesktopExamDemo(onBack: () -> Unit) {
    val state = remember {
        ExamScheduleState(
            snapshot = ExamScheduleSnapshot(
                semesterName = "2026-2027 第一学期",
                exams = listOf(
                    ExamRecord("1", "MATH101", "高等数学（上）", "2027-01-08", "09:00", "11:00", "明德楼 N201", "座位号 18"),
                    ExamRecord("2", "CS204", "数据结构与算法", "2027-01-11", "14:00", "16:00", "学科1号楼 S305", "闭卷"),
                ),
            ),
            status = ExamScheduleStatus.Success,
        )
    }
    ExamScheduleContent(
        state = state,
        onRefresh = { ToastManager.show("桌面演示数据已刷新") },
        onOpenPortalAccount = { ToastManager.show("需在移动端或完成统一认证后同步") },
        onBack = onBack,
    )
}

@Composable
private fun DesktopClassroomDemo(onBack: () -> Unit) {
    val buildings = remember {
        listOf(CampusBuilding("MD", "明德楼"), CampusBuilding("WD", "文德楼"), CampusBuilding("SX", "尚贤楼"))
    }
    var uiState by remember {
        mutableStateOf(
            FreeClassroomUiState(
                buildings = buildings,
                selectedBuilding = buildings.first(),
                classrooms = listOf(
                    ClassroomOccupancy(name = "明德N101", floor = 1, seats = 120, roomType = "多媒体", occupiedPeriods = setOf(3, 4, 7, 8)),
                    ClassroomOccupancy(name = "明德N204", floor = 2, seats = 80, roomType = "普通教室", occupiedPeriods = setOf(1, 2, 5, 6)),
                    ClassroomOccupancy(name = "明德S302", floor = 3, seats = 60, roomType = "智慧教室", occupiedPeriods = emptySet()),
                ),
                week = 16,
            ),
        )
    }
    FreeClassroomContent(
        state = uiState,
        onSelectDate = { uiState = uiState.copy(date = it) },
        onSelectBuilding = { uiState = uiState.copy(selectedBuilding = it) },
        onTogglePeriodGroup = { idx ->
            val next = if (idx in uiState.selectedPeriodGroupIndices) {
                uiState.selectedPeriodGroupIndices - idx
            } else {
                uiState.selectedPeriodGroupIndices + idx
            }
            uiState = uiState.copy(selectedPeriodGroupIndices = next)
        },
        onSelectFloor = { uiState = uiState.copy(selectedFloor = it) },
        onRefresh = { ToastManager.show("空教室预览已刷新") },
        onOpenPortalAccount = {},
        onBack = onBack,
    )
}

@Composable
private fun DesktopLibraryDemo(onBack: () -> Unit) {
    var uiState by remember {
        mutableStateOf(
            LibraryUiState(
                query = "Kotlin",
                hasSearched = true,
                searchTotal = 2,
                searchResults = listOf(
                    LibraryBookSummary(
                        bibId = "b1",
                        title = "Kotlin 实战（第 2 版）",
                        author = "Dmitry Jemerov",
                        publisher = "人民邮电出版社",
                        pubYear = "2024",
                        callNumber = "TP312.8/K87",
                        totalCopies = 4,
                        availableCopies = 2,
                    ),
                    LibraryBookSummary(
                        bibId = "b2",
                        title = "现代操作系统",
                        author = "Andrew S. Tanenbaum",
                        publisher = "机械工业出版社",
                        pubYear = "2023",
                        callNumber = "TP316/T16",
                        totalCopies = 6,
                        availableCopies = 3,
                    ),
                ),
            ),
        )
    }
    LibraryContent(
        uiState = uiState,
        isTunnelConnecting = false,
        onSelectTab = { uiState = uiState.copy(activeTab = it) },
        onUpdateQuery = { uiState = uiState.copy(query = it) },
        onSelectField = { uiState = uiState.copy(field = it) },
        onSubmitSearch = { ToastManager.show("搜索：${uiState.query}") },
        onLoadMoreSearch = {},
        onRefreshLoans = {},
        onLoadMoreLoans = {},
        onOpenBookDetail = { _, title -> ToastManager.show("预览详情：$title") },
        onDismissBookDetail = { uiState = uiState.copy(detailSheet = null) },
        onOpenPortalBind = {},
        onBack = onBack,
    )
}

@Composable
private fun DesktopElectricityDemo(onBack: () -> Unit) {
    val now = remember { currentTimeMillis() }
    val dayMs = 24L * 3600_000L
    val state = remember {
        ElectricityUiState(
            isInitializing = false,
            isConfigured = true,
            isLoggedIn = true,
            selectedCampus = ElectricityLocation("校本部", "1"),
            selectedBuilding = ElectricityLocation("沁园 12 栋", "12"),
            selectedRoom = ElectricityLocation("408 室", "408"),
            balance = 42.65,
            lastUpdated = now,
            history = listOf(
                now - 6 * dayMs to 68.4,
                now - 5 * dayMs to 63.1,
                now - 4 * dayMs to 58.6,
                now - 3 * dayMs to 54.0,
                now - 2 * dayMs to 49.8,
                now - 1 * dayMs to 45.9,
                now to 42.65,
            ),
        )
    }
    ElectricityCenterContent(
        state = state,
        onBack = onBack,
        onEditConfiguration = { ToastManager.show("编辑宿舍配置") },
        onRefresh = { ToastManager.show("电费预览已刷新") },
        onLoginAndLoadCampuses = {},
        onSelectCampus = {},
        onSelectBuilding = {},
        onSelectRoom = {},
        onSaveAndQuery = {},
    )
}

@Composable
private fun DesktopGradeDemo(onBack: () -> Unit) {
    val now = remember { currentTimeMillis() }
    var detailsMode by remember { mutableStateOf(false) }
    val records = remember {
        listOf(
            GradeRecord("1", "数据结构与算法", "专业必修", "4.0", "94", "4.4", "2026-2027-1", teacher = "张教授"),
            GradeRecord("2", "高等数学（上）", "公共必修", "5.5", "91", "4.1", "2026-2027-1", teacher = "李教授"),
            GradeRecord("3", "大学英语（三）", "公共必修", "3.0", "88", "3.8", "2026-2027-1", teacher = "王老师"),
        )
    }
    val gradeState = remember(records) {
        val sem = "2026-2027-1"
        val summary = summarizeGradeRecords(records, sem)
        GradeCenterUiState(
            semesters = listOf(sem),
            selectedSemester = sem,
            summary = summary,
            records = records,
            semesterSummaries = mapOf(sem to summary),
        )
    }
    val academicState = remember(now) {
        AcademicSummaryUiState(
            portalBound = true,
            loading = false,
            summary = AcademicSummary(
                studentId = "202483290001",
                requiredCredits = "160",
                earnedCredits = "98.5",
                averageGradePoint = "4.12",
                gpa = "4.18",
                averageScore = "91.2",
                weightedAverageScore = "91.6",
                classRank = "3/36",
                majorRank = "12/210",
                passRate = "1.0",
                creditProgress = "61.6%",
                fetchedAt = now,
            ),
        )
    }
    val laborState = remember(now) {
        LaborScoreState(
            status = LaborScoreStatus.Success,
            score = LaborScore(
                official = LaborOfficialResult("18", "20", "15", "22", "12", "10", "85.0", "是", "2026-12-10", "是", "2026-12-12"),
                liveLife = "20",
                liveService = "15",
                liveMajor = null,
                fetchedAt = now,
            ),
        )
    }
    val innovationState = remember(now) {
        InnovationCreditState(
            status = InnovationCreditStatus.Success,
            snapshot = InnovationCreditSnapshot(
                totalScore = "4.5",
                gradeText = "合格",
                items = listOf(
                    InnovationCreditItem("全国大学生计算机设计大赛省一等奖", "2026-08", "学科竞赛", "省级", "一等奖", "2.5", "2.5", "2026秋", "已通过"),
                    InnovationCreditItem("校级大学生创新创业训练项目结题", "2026-06", "科研创新", "校级", "优秀", "2.0", "2.0", "2026春", "已通过"),
                ),
                fetchedAtMillis = now,
            ),
        )
    }
    GradeCenterContent(
        details = detailsMode,
        effectiveUiState = gradeState,
        syncState = GradeSyncUiState(),
        academicState = academicState,
        laborState = laborState,
        innovationState = innovationState,
        onRefreshAll = { ToastManager.show("成绩中心演示数据已刷新") },
        onRefreshGrades = { ToastManager.show("成绩明细已刷新") },
        onRefreshLabor = { ToastManager.show("劳动积分已刷新") },
        onOpenPortalAccount = {},
        onOpenGradeDetails = { detailsMode = true },
        onOpenLaborDetails = { ToastManager.show("可在移动端查看劳动积分详情") },
        onOpenInnovationDetails = { ToastManager.show("可在移动端查看双创学分详情") },
        onBack = { if (detailsMode) detailsMode = false else onBack() },
    )
}

@Composable
private fun DesktopPocketUniDemo(onBack: () -> Unit) {
    var uiState by remember {
        mutableStateOf(
            PocketUniUiState(
                activitiesTotal = 2,
                activities = listOf(
                    PocketUniActivityItem(101L, "南信大人工智能前沿学术讲座", "", 0.5, 0.5, 200, "2026-12-26 14:00", "2026-12-26 16:00", "进行中", "2 天后开始"),
                    PocketUniActivityItem(102L, "气象谷冬季校园志愿服务", "", 1.0, 1.0, 80, "2026-12-28 09:00", "2026-12-28 11:30", "未开始", "4 天后开始"),
                ),
            ),
        )
    }
    val profile = remember {
        PocketUniUserProfile(username = "202483290001", realname = "林拾光", degreeName = "本科生", roleAliasName = "学生")
    }
    val summary = remember {
        PocketUniCreditSummary(totalCredit = 12.5, activityCredit = 9.5, applyCredit = 3.0, rank = 128, overPercent = 91.4, level = "A")
    }
    PocketUniContent(
        authState = PocketUniAuthState.LoggedIn(
            username = "202483290001",
            sid = PocketUniConstants.NUIST_SID,
            hasPassword = true,
        ),
        profile = profile,
        creditSummary = summary,
        uiState = uiState,
        actions = PocketUniActions(
            onSelectTab = { uiState = uiState.copy(activeTab = it) },
            onSelectCreditSubTab = { uiState = uiState.copy(creditSubTab = it) },
            onUpdateActivityQuery = { uiState = uiState.copy(activityQuery = it) },
            onSelectActivitySort = { uiState = uiState.copy(activitySort = it) },
            onSelectMyActivityType = { uiState = uiState.copy(myActivityType = it) },
            onRefreshCurrentTab = { ToastManager.show("PU 第二课堂预览已刷新") },
            onOpenActivityDetail = { _, title -> ToastManager.show("活动：$title") },
        ),
        onBack = onBack,
    )
}

@Composable
private fun DesktopBookingDemo(onBack: () -> Unit) {
    var uiState by remember {
        mutableStateOf(
            CampusBookingUiState(
                portalBound = true,
                venuePreviews = mapOf(
                    "badminton" to BookingVenueAvailabilityPreview(
                        eventId = "badminton",
                        primaryDate = "2026-12-23",
                        primaryAvailable = 6,
                    ),
                ),
            ),
        )
    }
    CampusBookingContent(
        uiState = uiState,
        actions = CampusBookingActions(
            onSelectTab = { uiState = uiState.copy(activeTab = it) },
            onToggleSecondaryCampus = { uiState = uiState.copy(secondaryCampusExpanded = !uiState.secondaryCampusExpanded) },
            onSelectMyBookingFilter = { uiState = uiState.copy(myBookingFilter = it) },
            onOpenVenue = { ToastManager.show("场馆：${it.name}（需绑定统一门户拉取实时槽位）") },
            onRefreshCurrentView = { ToastManager.show("场馆预约预览已刷新") },
        ),
        onOpenPortalBind = {},
        onBack = onBack,
    )
}

@Composable
private fun DesktopCampusCardDemo(onBack: () -> Unit) {
    val now = remember { currentTimeMillis() }
    var state by remember {
        mutableStateOf(
            CampusCardUiState(
                initialized = true,
                card = CampusCardAccount(
                    account = "202483290001",
                    cardName = "南信大校园一卡通",
                    elecAccAmtFen = 12860L,
                    bankAcc = "6222021001123456",
                ),
                billLastSyncedAt = now,
                billSummary = CampusCardTurnoverCount(expensesFen = 34250L, incomeFen = 40000L),
                bills = listOf(
                    CampusCardBillItem("ord1", "中苑第一食堂二楼风味窗", 1450L, false, "校园卡消费", "2026-12-22 12:18", "2026-12-22", "午餐", "", "", "POS01", 12860L),
                    CampusCardBillItem("ord2", "西苑超市便利店", 680L, false, "校园卡消费", "2026-12-21 19:42", "2026-12-21", "饮品", "", "", "POS09", 14310L),
                    CampusCardBillItem("ord3", "电子账户银行卡直充", 10000L, true, "银行卡充值", "2026-12-20 08:30", "2026-12-20", "充值", "", "", "", 14990L),
                ),
                billsTotal = 3,
                billsNextPage = 0,
                statsSummary = CampusCardTurnoverCount(expensesFen = 34250L, incomeFen = 40000L),
                trendPoints = listOf(
                    CampusCardTrendPoint("12-17", "17日", 24.5, 0.0),
                    CampusCardTrendPoint("12-18", "18日", 31.2, 0.0),
                    CampusCardTrendPoint("12-19", "19日", 19.8, 0.0),
                    CampusCardTrendPoint("12-20", "20日", 28.0, 100.0),
                    CampusCardTrendPoint("12-21", "21日", 22.6, 0.0),
                    CampusCardTrendPoint("12-22", "22日", 14.5, 0.0),
                ),
                expenseCategories = listOf(
                    CampusCardCategoryStat("1", "食堂餐饮", 248.5),
                    CampusCardCategoryStat("2", "校园商超", 56.0),
                    CampusCardCategoryStat("3", "洗浴水电", 38.0),
                ),
            ),
        )
    }
    CampusCardContent(
        state = state,
        actions = CampusCardActions(
            onConsumeToast = { state = state.copy(toastMessage = null) },
            onRefreshAll = { ToastManager.show("一卡通演示数据已刷新") },
            onSwitchTab = { state = state.copy(activeTab = it) },
            onUpdateSearchQuery = { state = state.copy(searchQuery = it) },
            onClearSearch = { state = state.copy(searchQuery = "") },
            onToggleFilterByMonth = { state = state.copy(filterByMonth = it) },
            onSetStatsYearly = { state = state.copy(statsYearly = it) },
        ),
        onOpenPortalBind = {},
        onBack = onBack,
    )
}

@Composable
private fun DesktopLiveCampusMap(
    onOpenBus: () -> Unit,
    onOpenClassroom: () -> Unit,
    onOpenSevenMa: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val mapClient = remember { CampusMapClient() }
    val tileCache = remember { ConcurrentHashMap<String, ImageBitmap>() }
    val missingTiles = remember { ConcurrentHashMap.newKeySet<String>() }
    var tileRevision by remember { mutableIntStateOf(0) }
    var uiState by remember { mutableStateOf(CampusMapUiState(isLoadingPois = true)) }

    fun requestTiles(coords: List<TileCoord>) {
        coords.forEach { coord ->
            val key = coord.cacheKey
            if (tileCache.containsKey(key) || key in missingTiles) return@forEach
            scope.launch {
                val bytes = runCatching { mapClient.fetchTileBytes(coord) }.getOrNull()
                if (bytes == null) {
                    missingTiles.add(key)
                } else {
                    decodeImageBitmap(bytes)?.let { img ->
                        tileCache[key] = img
                        tileRevision++
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val overview = buildList {
            for (tx in 2..9) for (ty in 7..11) add(TileCoord(CampusMapProjection.MIN_ZOOM, tx, ty))
        }
        requestTiles(overview)
        val pois = runCatching { mapClient.fetchMainCampusPois() }.getOrDefault(emptyList())
        uiState = uiState.copy(allPois = pois, isLoadingPois = false)
    }

    CampusMapContent(
        uiState = uiState,
        tileRevision = tileRevision,
        peekTileImage = { coord -> tileCache[coord.cacheKey] },
        actions = CampusMapActions(
            onRequestTiles = ::requestTiles,
            onSelectPoi = { poi -> uiState = uiState.copy(selectedPoi = poi, selectedPoiPhotoBytes = null) },
            onUpdateSearchQuery = { q -> uiState = uiState.copy(searchQuery = q) },
            onClearSearch = { uiState = uiState.copy(searchQuery = "") },
            onSelectGroup = { g -> uiState = uiState.copy(selectedGroup = g) },
            onSetFollowingLocation = { f -> uiState = uiState.copy(isFollowingLocation = f) },
            onSetShowPoiMarkers = { s -> uiState = uiState.copy(showPoiMarkers = s) },
            onToggleBusLayer = { uiState = uiState.copy(showBusLayer = !uiState.showBusLayer) },
            onToggleSevenMaLayer = { uiState = uiState.copy(showSevenMaLayer = !uiState.showSevenMaLayer) },
            onToggleExpressLayer = { uiState = uiState.copy(showExpressLayer = !uiState.showExpressLayer) },
            onLocateMe = { ToastManager.show("桌面端暂不支持 GPS 硬件定位") },
            onConsumeToast = { uiState = uiState.copy(toastMessage = null) },
            onOpenBusMap = onOpenBus,
            onOpenFreeClassroom = onOpenClassroom,
            onOpenSevenMa = onOpenSevenMa,
            onOpenExternalNav = { poi -> ToastManager.show("外部导航：${poi.title}") },
        ),
        onBack = onBack,
    )
}

@Composable
private fun DesktopExpressDemo(
    onOpenMap: () -> Unit,
    onBack: () -> Unit,
) {
    val now = remember { currentTimeMillis() }
    var parcels by remember {
        mutableStateOf(
            listOf(
                ExpressParcel(
                    id = "p1",
                    pickupCode = "213-1-7599",
                    station = "南信大气象谷驿站",
                    carrier = "圆通快递",
                    trackingTail = "3861",
                    rawSms = "【圆通快递】尾号3861包裹已到南信大气象谷驿站，凭213-1-7599取件",
                    receivedAtMillis = now - 25 * 60_000L,
                    source = ExpressParcelSource.CLIPBOARD_PASTE,
                ),
                ExpressParcel(
                    id = "p2",
                    pickupCode = "626377",
                    station = "南信大气象谷驿站",
                    carrier = "韵达快递",
                    platform = "妈妈驿站",
                    rawSms = "【妈妈驿站】凭取件码626377至南信大气象谷驿站4号柜取件",
                    receivedAtMillis = now - 90 * 60_000L,
                    source = ExpressParcelSource.CLIPBOARD_PASTE,
                ),
                ExpressParcel(
                    id = "p3",
                    pickupCode = "53-5-8238",
                    station = "南信大东苑文德楼驿站",
                    carrier = "中通快递",
                    platform = "驿小哥",
                    trackingTail = "3120",
                    receivedAtMillis = now - 3 * 3600_000L,
                    source = ExpressParcelSource.MANUAL,
                ),
            ),
        )
    }
    var uiState by remember { mutableStateOf(ExpressContentUiState()) }

    ExpressContent(
        expressState = ExpressState(parcels = parcels, lastSyncMillis = now, isLoaded = true),
        uiState = uiState,
        actions = ExpressActions(
            onBack = onBack,
            onSelectTab = { tab -> uiState = uiState.copy(selectedTab = tab, selectedStation = null) },
            onSelectStation = { st -> uiState = uiState.copy(selectedStation = st) },
            onImportSmsText = { raw, onDone ->
                val parsed = ExpressSmsParser.parseBatch(raw)
                if (parsed.isEmpty()) {
                    ToastManager.show("未识别到取件码")
                    onDone(false)
                } else {
                    val t = currentTimeMillis()
                    val added = parsed.mapIndexed { idx, item ->
                        ExpressParcel(
                            id = "desk_${t}_$idx",
                            pickupCode = item.pickupCode,
                            station = item.station,
                            carrier = item.carrier,
                            platform = item.platform,
                            trackingTail = item.trackingTail,
                            rawSms = item.rawSms,
                            receivedAtMillis = t,
                            source = ExpressParcelSource.CLIPBOARD_PASTE,
                        )
                    }
                    parcels = added + parcels
                    ToastManager.show("已解析导入 ${added.size} 件快递")
                    onDone(true)
                }
            },
            onAddManualParcel = { code, station, carrier, onDone ->
                val t = currentTimeMillis()
                parcels = listOf(
                    ExpressParcel(
                        id = "manual_$t",
                        pickupCode = code.trim(),
                        station = station.trim(),
                        carrier = carrier.trim().ifBlank { "快递包裹" },
                        receivedAtMillis = t,
                        source = ExpressParcelSource.MANUAL,
                    ),
                ) + parcels
                ToastManager.show("已添加取件码 $code")
                onDone(true)
            },
            onUpdateParcel = { id, code, station, carrier ->
                parcels = parcels.map {
                    if (it.id == id) it.copy(pickupCode = code, station = station, carrier = carrier.ifBlank { it.carrier })
                    else it
                }
            },
            onTogglePickedUp = { target ->
                parcels = parcels.map {
                    if (it.id == target.id) it.copy(isPickedUp = !it.isPickedUp) else it
                }
            },
            onMarkStationPickedUp = { station ->
                parcels = parcels.map {
                    if (!it.isPickedUp && it.station == station) it.copy(isPickedUp = true) else it
                }
                ToastManager.show("已核销「$station」全部包裹")
            },
            onDeleteParcel = { id -> parcels = parcels.filterNot { it.id == id } },
            onClearPickedUp = { parcels = parcels.filterNot { it.isPickedUp } },
            onOpenCampusMap = { onOpenMap() },
        ),
    )
}

@Composable
private fun DesktopBulletinDemo(onBack: () -> Unit) {
    val allItems = remember {
        listOf(
            BulletinItem("b1", "关于开展 2026-2027 学年第一学期期末考试安排与考风考纪教育工作的通知", "https://bulletin.nuist.edu.cn/1", "教务处", "2026-12-22", BulletinCategory.TEACHING_EXAM.label),
            BulletinItem("b2", "2027 年寒假放假及学生离校安全温馨提示", "https://bulletin.nuist.edu.cn/2", "党委校长办公室", "2026-12-20", BulletinCategory.OFFICIAL_DOCUMENT.label),
            BulletinItem("b3", "关于 2026 年秋季学期本科生奖学金评审结果公示", "https://bulletin.nuist.edu.cn/3", "学生工作处", "2026-12-18", BulletinCategory.CAMPUS_ACTIVITY.label),
            BulletinItem("b4", "图书馆期末复习周延长开放时间及自习座位预约说明", "https://bulletin.nuist.edu.cn/4", "图书馆", "2026-12-16", BulletinCategory.ACADEMIC_REPORT.label),
        )
    }
    var uiState by remember {
        mutableStateOf(
            BulletinListUiState(
                items = allItems,
                totalCount = allItems.size,
            ),
        )
    }
    BulletinContent(
        uiState = uiState,
        isVpnConnecting = false,
        supportsBackgroundNotify = false,
        actions = BulletinActions(
            onBack = onBack,
            onRefreshCurrentTab = { ToastManager.show("公告演示列表已刷新") },
            onUpdateSearchQuery = { q -> uiState = uiState.copy(searchQuery = q) },
            onSetSearchScope = { s -> uiState = uiState.copy(searchScope = s) },
            onSubmitSearch = {
                val q = uiState.searchQuery.trim()
                val filtered = if (q.isEmpty()) allItems else allItems.filter {
                    it.title.contains(q, ignoreCase = true) || it.publisher.contains(q, ignoreCase = true)
                }
                uiState = uiState.copy(activeSearchQuery = q, items = filtered, totalCount = filtered.size)
            },
            onClearSearch = {
                uiState = uiState.copy(searchQuery = "", activeSearchQuery = "", items = allItems, totalCount = allItems.size)
            },
            onSelectTab = { tab ->
                val filtered = when (tab) {
                    BulletinCategory.ALL.id -> allItems
                    BULLETIN_TAB_SUBSCRIBED -> allItems.filter { item ->
                        uiState.subscription.keywords.any { kw -> item.title.contains(kw, true) }
                    }
                    else -> {
                        val cat = BulletinCategory.fromId(tab)
                        allItems.filter { it.categoryLabel == cat.label }
                    }
                }
                uiState = uiState.copy(selectedTabId = tab, items = filtered, totalCount = filtered.size)
            },
            onOpenArticle = { item ->
                uiState = uiState.copy(readIds = uiState.readIds + item.id)
                ToastManager.show("已读：${item.title}")
            },
            onSetSubscriptionSheetVisible = { v -> uiState = uiState.copy(subscriptionSheetVisible = v) },
            onToggleCategory = { catId ->
                val sub = uiState.subscription
                val next = if (catId in sub.categoryIds) sub.categoryIds - catId else sub.categoryIds + catId
                uiState = uiState.copy(subscription = sub.copy(categoryIds = next))
            },
            onAddKeyword = { kw ->
                val clean = kw.trim()
                if (clean.isNotEmpty()) {
                    val sub = uiState.subscription
                    uiState = uiState.copy(subscription = sub.copy(keywords = (sub.keywords + clean).distinct()))
                }
            },
            onRemoveKeyword = { kw ->
                val sub = uiState.subscription
                uiState = uiState.copy(subscription = sub.copy(keywords = sub.keywords - kw))
            },
        ),
    )
}

@Composable
private fun DesktopSevenMaDemo(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val mapClient = remember { CampusMapClient() }
    val tileCache = remember { ConcurrentHashMap<String, ImageBitmap>() }
    val missingTiles = remember { ConcurrentHashMap.newKeySet<String>() }
    var tileRevision by remember { mutableIntStateOf(0) }

    fun requestTiles(coords: List<TileCoord>) {
        coords.forEach { coord ->
            val key = coord.cacheKey
            if (tileCache.containsKey(key) || key in missingTiles) return@forEach
            scope.launch {
                val bytes = runCatching { mapClient.fetchTileBytes(coord) }.getOrNull()
                if (bytes == null) {
                    missingTiles.add(key)
                } else {
                    decodeImageBitmap(bytes)?.let { img ->
                        tileCache[key] = img
                        tileRevision++
                    }
                }
            }
        }
    }

    var overview by remember {
        mutableStateOf(
            SevenMaOverviewState(
                profile = SevenMaUserProfile(
                    userId = 1001L,
                    nickname = "林拾光",
                    phone = "138****0408",
                    schoolName = "南京信息工程大学",
                    balance = "28.50",
                    creditScore = 100,
                    points = 420,
                ),
                cards = listOf(
                    SevenMaRidingCard(
                        id = 1L,
                        title = "南信大校园助力车月卡（30次）",
                        carmodelId = 2,
                        remainTimes = "剩余 18 次",
                        expireTime = "2027-01-15",
                        statusText = "有效",
                    ),
                    SevenMaRidingCard(
                        id = 2L,
                        title = "11月校园骑行次卡",
                        carmodelId = 2,
                        remainTimes = "剩余 0 次",
                        expireTime = "2026-11-30",
                        statusText = "已过期",
                    ),
                ),
                orders = listOf(
                    SevenMaOrderRecord(
                        orderId = 1L,
                        orderSn = "7M2026122201",
                        orderType = 1,
                        carNumber = "882104",
                        orderAmount = "1.50",
                        orderState = 20,
                        paymentName = "次卡抵扣",
                        createdAt = "2026-12-22 08:12",
                        carStartTime = "2026-12-22 08:05",
                    ),
                    SevenMaOrderRecord(
                        orderId = 2L,
                        orderSn = "7M2026122109",
                        orderType = 1,
                        carNumber = "883422",
                        orderAmount = "2.00",
                        orderState = 20,
                        paymentName = "余额支付",
                        createdAt = "2026-12-21 17:45",
                        carStartTime = "2026-12-21 17:36",
                    ),
                ),
            ),
        )
    }
    val sampleCars = remember {
        listOf(
            SevenMaSurroundingCar(
                id = 1L,
                number = "882104",
                longitude = NUIST_CENTER_GCJ_LNG + 0.0006,
                latitude = NUIST_CENTER_GCJ_LAT + 0.0004,
                carmodelId = 2,
                electricity = "86%",
                mileage = "28km",
            ),
            SevenMaSurroundingCar(
                id = 2L,
                number = "883422",
                longitude = NUIST_CENTER_GCJ_LNG - 0.0009,
                latitude = NUIST_CENTER_GCJ_LAT + 0.0003,
                carmodelId = 2,
                electricity = "18%",
                mileage = "5km",
            ),
            SevenMaSurroundingCar(
                id = 3L,
                number = "661098",
                longitude = NUIST_CENTER_GCJ_LNG + 0.0002,
                latitude = NUIST_CENTER_GCJ_LAT - 0.0007,
                carmodelId = 1,
            ),
        )
    }
    var uiState by remember {
        mutableStateOf(
            SevenMaUiState(surroundingCars = sampleCars),
        )
    }

    SevenMaContent(
        authState = SevenMaAuthState.LoggedIn(
            userId = 1001L,
            phoneMasked = "138****0408",
            nickname = "林拾光",
            schoolName = "南京信息工程大学",
        ),
        overviewState = overview,
        uiState = uiState,
        mapTileRevision = tileRevision,
        peekTileImage = { coord -> tileCache[coord.cacheKey] },
        actions = SevenMaActions(
            onBack = onBack,
            onRefreshOverview = { ToastManager.show("7MA 演示数据已刷新") },
            onScanQr = { ToastManager.show("桌面端无摄像头，可使用「输车号」或「附近车辆」") },
            onOpenNearby = { uiState = uiState.copy(showSurroundingSheet = true) },
            onDismissSurroundingCars = { uiState = uiState.copy(showSurroundingSheet = false) },
            onRequestMapTiles = ::requestTiles,
            onSelectOrderType = { type -> overview = overview.copy(selectedOrderType = type) },
            onLookupCar = { num, _ -> ToastManager.show("查询车辆：$num") },
        ),
    )
}
