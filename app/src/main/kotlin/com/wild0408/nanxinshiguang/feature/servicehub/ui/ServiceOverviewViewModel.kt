package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.core.network.CampusNetworkDetector
import com.wild0408.nanxinshiguang.core.network.CampusNetworkState
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditSummary
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniRepository
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummaryRepository
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardRepository
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityConfig
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityRepository
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleRepository
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleState
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherRepository
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherState
import com.wild0408.nanxinshiguang.feature.servicehub.data.NowCourseSlot
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardSpan
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardType
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutConfig
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutPreset
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutRepository
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOverviewState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaRepository
import com.wild0408.nanxinshiguang.widget.WidgetRepository
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

private const val NETWORK_CHANGE_DEBOUNCE_MILLIS = 450L

@Immutable
data class ServiceOverviewUiState(
    val puAuthState: PocketUniAuthState = PocketUniAuthState.Loading,
    val puCreditSummary: PocketUniCreditSummary? = null,
    val cardSummary: CampusCardSummaryCache? = null,
    val electricityConfig: ElectricityConfig? = null,
    val academicSummary: AcademicSummary? = null,
    val examState: ExamScheduleState = ExamScheduleState(),
    val networkState: CampusNetworkState = CampusNetworkState.Unknown,
    val networkProbing: Boolean = false,
    val vpnState: CampusVpnGateway.State = CampusVpnGateway.State.Disconnected,
    val sevenMaAuthState: SevenMaAuthState = SevenMaAuthState.LoggedOut,
    val sevenMaOverviewState: SevenMaOverviewState = SevenMaOverviewState(),
    val expressState: ExpressState = ExpressState(),
    val weatherState: CampusWeatherState = CampusWeatherState(),
    val todayCourses: List<NowCourseSlot> = emptyList(),
    val tomorrowCourses: List<NowCourseSlot> = emptyList(),
    val layoutItems: List<ServiceLayoutItem> = ServiceLayoutConfig.defaultItems(),
    val lastAddedCardEvent: Pair<String, Long>? = null,
)

@KoinViewModel
class ServiceOverviewViewModel(
    private val pocketUniRepository: PocketUniRepository,
    private val campusCardRepository: CampusCardRepository,
    private val electricityRepository: ElectricityRepository,
    private val academicSummaryRepository: AcademicSummaryRepository,
    private val examScheduleRepository: ExamScheduleRepository,
    private val campusNetworkDetector: CampusNetworkDetector,
    private val campusVpnGateway: CampusVpnGateway,
    private val sevenMaRepository: SevenMaRepository,
    private val expressRepository: ExpressRepository,
    private val serviceLayoutRepository: ServiceLayoutRepository,
    private val campusWeatherRepository: CampusWeatherRepository,
    private val widgetRepository: WidgetRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ServiceOverviewUiState(
            puAuthState = pocketUniRepository.authState.value,
            puCreditSummary = pocketUniRepository.creditSummary.value,
            academicSummary = academicSummaryRepository.summary.value,
            examState = examScheduleRepository.state.value,
            vpnState = campusVpnGateway.stateFlow.value,
            sevenMaAuthState = sevenMaRepository.authState.value,
            sevenMaOverviewState = sevenMaRepository.overviewState.value,
            expressState = expressRepository.state.value,
            weatherState = campusWeatherRepository.state.value,
            layoutItems = serviceLayoutRepository.items.value,
        ),
    )
    val uiState: StateFlow<ServiceOverviewUiState> = _uiState.asStateFlow()

    private var networkProbeJob: Job? = null

    init {
        viewModelScope.launch {
            pocketUniRepository.authState.collect { auth ->
                _uiState.update { it.copy(puAuthState = auth) }
            }
        }
        viewModelScope.launch {
            pocketUniRepository.creditSummary.collect { summary ->
                _uiState.update { it.copy(puCreditSummary = summary) }
            }
        }
        viewModelScope.launch {
            campusCardRepository.summaryCacheFlow.collect { summary ->
                _uiState.update { it.copy(cardSummary = summary) }
            }
        }
        viewModelScope.launch {
            electricityRepository.configFlow.collect { config ->
                _uiState.update { it.copy(electricityConfig = config) }
            }
        }
        viewModelScope.launch {
            academicSummaryRepository.summary.collect { summary ->
                _uiState.update { it.copy(academicSummary = summary) }
            }
        }
        viewModelScope.launch {
            examScheduleRepository.state.collect { examState ->
                _uiState.update { it.copy(examState = examState) }
            }
        }
        viewModelScope.launch {
            campusVpnGateway.stateFlow.collect { vpnState ->
                _uiState.update { it.copy(vpnState = vpnState) }
            }
        }
        viewModelScope.launch {
            sevenMaRepository.authState.collect { auth ->
                _uiState.update { it.copy(sevenMaAuthState = auth) }
            }
        }
        viewModelScope.launch {
            sevenMaRepository.overviewState.collect { overview ->
                _uiState.update { it.copy(sevenMaOverviewState = overview) }
            }
        }
        viewModelScope.launch {
            expressRepository.state.collect { express ->
                _uiState.update { it.copy(expressState = express) }
            }
        }
        viewModelScope.launch {
            serviceLayoutRepository.items.collect { items ->
                _uiState.update { it.copy(layoutItems = items) }
            }
        }
        viewModelScope.launch {
            campusWeatherRepository.state.collect { weather ->
                _uiState.update { it.copy(weatherState = weather) }
            }
        }
        viewModelScope.launch {
            val today = LocalDate.now()
            val todayStr = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
            val tomorrowStr = today.plusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE)
            widgetRepository.getWidgetCoursesByDateRange(todayStr, tomorrowStr).collect { rawCourses ->
                val valid = rawCourses.filter { !it.isSkipped && it.startTime.isNotBlank() && it.endTime.isNotBlank() }
                val todaySlots = valid.filter { it.date == todayStr }.mapNotNull(::toNowCourseSlot).sortedBy { it.startMinuteOfDay }
                val tomorrowSlots = valid.filter { it.date == tomorrowStr }.mapNotNull(::toNowCourseSlot).sortedBy { it.startMinuteOfDay }
                _uiState.update {
                    it.copy(
                        todayCourses = todaySlots,
                        tomorrowCourses = tomorrowSlots,
                    )
                }
            }
        }
        viewModelScope.launch {
            campusNetworkDetector.networkChangeVersion.collect { version ->
                // 随系统默认网络切换（Wi-Fi ⇄ 流量）实时重探校园网状态；等待新路由与 DNS 稳定并自动取消旧探测
                launchNetworkProbe(
                    force = version > 0L,
                    debounceMillis = if (version > 0L) NETWORK_CHANGE_DEBOUNCE_MILLIS else 0L,
                )
            }
        }
        loadLocalCaches()
    }

    /** 仅加载本地缓存，不触发额外业务网络请求（天气仅在缓存过期后静默拉取）。 */
    fun loadLocalCaches() {
        viewModelScope.launch {
            serviceLayoutRepository.ensureLoaded()
            pocketUniRepository.ensureLoaded()
            sevenMaRepository.ensureLoaded()
            expressRepository.ensureLoaded()
            academicSummaryRepository.load()
        }
        viewModelScope.launch {
            campusWeatherRepository.ensureLoaded()
        }
    }

    fun refreshWeather() {
        viewModelScope.launch {
            campusWeatherRepository.refresh(force = true)
            campusWeatherRepository.ensureRadarLoaded(force = true)
        }
    }

    fun ensureWeatherRadarLoaded() {
        viewModelScope.launch {
            campusWeatherRepository.ensureRadarLoaded(force = false)
        }
    }

    suspend fun fetchRadarTileBytes(url: String): ByteArray? =
        campusWeatherRepository.fetchCachedTileBytes(url)

    fun applyLayoutPreset(preset: ServiceLayoutPreset) {
        viewModelScope.launch {
            serviceLayoutRepository.applyPreset(preset)
        }
    }

    fun exportLayoutShareCode(): String = serviceLayoutRepository.exportShareCode()

    fun importLayoutShareCode(rawCode: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = serviceLayoutRepository.importShareCode(rawCode)
            onResult(ok)
        }
    }

    fun saveLayoutOrder(newItems: List<ServiceLayoutItem>) {
        _uiState.update { it.copy(layoutItems = newItems) }
        viewModelScope.launch {
            serviceLayoutRepository.saveOrder(newItems)
        }
    }

    fun resizeLayoutItem(id: String, span: ServiceCardSpan) {
        _uiState.update { state ->
            state.copy(
                layoutItems = state.layoutItems.map { item ->
                    if (item.id == id) item.copy(span = item.type.normalizeSpan(span)) else item
                },
            )
        }
        viewModelScope.launch {
            serviceLayoutRepository.resizeItem(id, span)
        }
    }

    fun removeLayoutItem(id: String) {
        _uiState.update { state ->
            state.copy(layoutItems = state.layoutItems.filterNot { it.id == id })
        }
        viewModelScope.launch {
            serviceLayoutRepository.removeItem(id)
        }
    }

    fun addFunctionalCard(type: ServiceCardType, span: ServiceCardSpan = type.defaultSpan) {
        viewModelScope.launch {
            val created = serviceLayoutRepository.addFunctionalCard(type, span) ?: return@launch
            _uiState.update {
                it.copy(lastAddedCardEvent = created.id to System.nanoTime())
            }
        }
    }

    fun addSectionHeader(presetKey: String? = null, customTitle: String? = null) {
        viewModelScope.launch {
            val created = serviceLayoutRepository.addSectionHeader(presetKey, customTitle)
            _uiState.update {
                it.copy(lastAddedCardEvent = created.id to System.nanoTime())
            }
        }
    }

    fun renameSectionHeader(id: String, newTitle: String) {
        viewModelScope.launch {
            serviceLayoutRepository.renameSectionHeader(id, newTitle)
        }
    }

    fun resetLayoutToDefault() {
        viewModelScope.launch {
            serviceLayoutRepository.resetToDefault()
        }
    }

    fun consumeLastAddedCardEvent() {
        _uiState.update { it.copy(lastAddedCardEvent = null) }
    }

    fun markExpressParcelPickedUp(parcelId: String) {
        viewModelScope.launch {
            expressRepository.markParcelPickedUp(parcelId)
        }
    }

    /** 手动或按需重探校园网状态。 */
    fun refreshNetworkProbe(force: Boolean = true) {
        launchNetworkProbe(force = force, debounceMillis = 0L)
    }

    private fun launchNetworkProbe(force: Boolean, debounceMillis: Long) {
        networkProbeJob?.cancel()
        networkProbeJob = viewModelScope.launch {
            _uiState.update { it.copy(networkProbing = true) }
            try {
                if (debounceMillis > 0L) {
                    delay(debounceMillis)
                }
                val detected = try {
                    if (force) campusNetworkDetector.refresh()
                    else campusNetworkDetector.detect()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    CampusNetworkState.Unknown
                }
                _uiState.update { it.copy(networkState = detected, networkProbing = false) }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }
}

private fun toNowCourseSlot(
    course: com.wild0408.nanxinshiguang.core.storage.db.widget.WidgetCourse,
): NowCourseSlot? {
    val startMin = parseHhMmMinutes(course.startTime) ?: return null
    val endMin = parseHhMmMinutes(course.endTime) ?: return null
    return NowCourseSlot(
        name = course.name.trim(),
        location = course.position.trim(),
        startMinuteOfDay = startMin,
        endMinuteOfDay = endMin,
        startTimeText = course.startTime.trim().take(5),
        endTimeText = course.endTime.trim().take(5),
    )
}

private fun parseHhMmMinutes(raw: String): Int? {
    val parts = raw.trim().split(":")
    if (parts.size < 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}
