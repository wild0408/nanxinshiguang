package com.wild0408.nanxinshiguang.feature.onboarding.data

import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummaryRepository
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseConversionRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseTableRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuoteRepository
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleRepository
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRepository
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditRepository
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.koin.core.annotation.Single
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import com.wild0408.nanxinshiguang.feature.portal.data.AcademicSummaryResult
import com.wild0408.nanxinshiguang.feature.portal.data.CourseScheduleResult
import com.wild0408.nanxinshiguang.feature.portal.data.GradeQueryResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalProfileResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyScheduleAutoSync

/**
 * 后台同步完成的业务模块标识，供引导页顶部胶囊与活体卡片实时展示就绪状态。
 */
enum class OnboardingSyncModule {
    PROFILE,
    SCHEDULE,
    CAMPUS_CARD,
    BULLETIN,
    ACADEMIC,
    GRADES,
    EXAMS,
    CAMPUS_EXTRAS,
}

/**
 * 供引导页活体课表舞台直接渲染的真实课程摘要。
 */
data class OnboardingPreviewCourse(
    val name: String,
    val position: String,
    val timeLabel: String,
    val teacher: String,
)

/**
 * 引导期间后台全量同步实时快照。
 */
data class OnboardingSyncSnapshot(
    val started: Boolean = false,
    val isRunning: Boolean = false,
    val isFinished: Boolean = false,
    val userName: String? = null,
    val semesterName: String? = null,
    val courseCount: Int = 0,
    val previewCourses: List<OnboardingPreviewCourse> = emptyList(),
    val cardBalanceText: String? = null,
    val activeLabel: String = "",
    val syncedModules: Set<OnboardingSyncModule> = emptySet(),
)

/**
 * 引导页登录成功后的全量后台预拉引擎。
 *
 * 设计要点：
 * - 运行在应用级 `Dispatchers.IO + SupervisorJob` 作用域中，用户提前跳过引导也不会中断同步；
 * - 分级并发：先确认 CAS 会话与 P0 极速组（个人资料、课表、公告、每日一言），
 *   再以有界并发（Semaphore=2）静默补全 P1 组（学业概览、成绩、考试、劳动积分、创新学分）；
 * - 单模块失败严格隔离，绝不弹出报错打断引导体验。
 */
@Single
class OnboardingBackgroundSyncer(
    private val appSettingsRepository: AppSettingsRepository,
    private val portalCredentialRepository: PortalCredentialRepository,
    private val portalSession: PortalSession,
    private val courseTableRepository: CourseTableRepository,
    private val courseConversionRepository: CourseConversionRepository,
    private val bulletinRepository: BulletinRepository,
    private val dailyQuoteRepository: DailyQuoteRepository,
    private val academicSummaryRepository: AcademicSummaryRepository,
    private val campusCardRepository: CampusCardRepository,
    private val gradeRepository: GradeRepository,
    private val examScheduleRepository: ExamScheduleRepository,
    private val laborScoreRepository: LaborScoreRepository,
    private val innovationCreditRepository: InnovationCreditRepository,
) {
    companion object {
        private const val TAG = "OnboardingBgSyncer"
        private val WEEKDAY_LABELS = arrayOf("", "周一", "周二", "周三", "周四", "周五", "周六", "周日")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)

    private val _snapshot = MutableStateFlow(OnboardingSyncSnapshot())
    val snapshot: StateFlow<OnboardingSyncSnapshot> = _snapshot.asStateFlow()

    /**
     * 登录后点火后台同步。重复调用安全幂等。
     */
    fun startFullSync(forceRestart: Boolean = false) {
        if (!forceRestart && _snapshot.value.isFinished) return
        if (!running.compareAndSet(false, true)) return

        _snapshot.value = OnboardingSyncSnapshot(
            started = true,
            isRunning = true,
            activeLabel = "正在同步你的课表与资料…",
        )

        scope.launch {
            try {
                portalCredentialRepository.load()
                val existingProfile = portalCredentialRepository.profile.value
                if (existingProfile != null && existingProfile.name.isNotBlank()) {
                    _snapshot.update { it.copy(userName = existingProfile.name) }
                }

                // 无登录态也可并发预拉的公开内容（公告首页 + 每日一言）
                val publicJob = async { syncPublicModules() }

                val isBound = portalCredentialRepository.state.value is PortalBindingState.Bound
                if (isBound) {
                    // P0：优先同步资料与课表，让介绍页与首页秒见真实数据
                    syncProfileAndSchedule()

                    // P1：限流并发补全一卡通与二级校园服务缓存（一卡通、学业、成绩、考试、劳动、创新）
                    _snapshot.update {
                        it.copy(
                            activeLabel = if (it.courseCount > 0) {
                                "课表已就绪 · 正在同步一卡通与成绩…"
                            } else {
                                "正在同步一卡通、成绩与考试…"
                            },
                        )
                    }
                    syncSecondaryCampusModules()
                }

                publicJob.await()

                val finalSnap = _snapshot.value
                val doneLabel = when {
                    finalSnap.courseCount > 0 -> "已同步 ${finalSnap.courseCount} 门课程与校园数据"
                    finalSnap.syncedModules.isNotEmpty() -> "校园数据已同步就绪"
                    else -> "已准备就绪"
                }
                _snapshot.update {
                    it.copy(
                        isRunning = false,
                        isFinished = true,
                        activeLabel = doneLabel,
                    )
                }
                AppLog.d(TAG, "Onboarding background sync finished: modules=${_snapshot.value.syncedModules}")
            } catch (e: Exception) {
                AppLog.d(TAG, "Onboarding background sync error: ${e.message}")
                _snapshot.update {
                    it.copy(
                        isRunning = false,
                        isFinished = true,
                        activeLabel = "已准备就绪",
                    )
                }
            } finally {
                running.set(false)
            }
        }
    }

    /**
     * 仅预拉不依赖登录态的公开内容（当用户选择“暂不登录”时也可悄然预热公告与一言）。
     */
    fun warmupPublicOnly() {
        if (_snapshot.value.started) return
        scope.launch {
            syncPublicModules()
        }
    }

    fun resetForReplay() {
        if (running.get()) return
        _snapshot.value = OnboardingSyncSnapshot()
    }

    private suspend fun syncPublicModules() = coroutineScope {
        val bulletinTask = async {
            runCatching {
                bulletinRepository.fetchCategoryPage(BulletinCategory.ALL, null)
            }.onSuccess {
                _snapshot.update { it.copy(syncedModules = it.syncedModules + OnboardingSyncModule.BULLETIN) }
            }
        }
        val quoteTask = async {
            runCatching { dailyQuoteRepository.refresh() }
        }
        bulletinTask.await()
        quoteTask.await()
    }

    private suspend fun syncProfileAndSchedule() = coroutineScope {
        // 先顺序跑一次个人资料，确保 CAS 会话就绪且第一时间拿到用户姓名
        runCatching {
            when (val profileRes = portalSession.fetchUserProfile(force = false)) {
                is PortalProfileResult.Success -> {
                    portalCredentialRepository.saveProfile(profileRes.profile)
                    _snapshot.update {
                        it.copy(
                            userName = profileRes.profile.name.takeIf { n -> n.isNotBlank() } ?: it.userName,
                            syncedModules = it.syncedModules + OnboardingSyncModule.PROFILE,
                        )
                    }
                }
                else -> Unit
            }
        }

        // 紧接着拉取当前学期课表并写入默认课表，自动触发 WidgetDataSynchronizer & 课程提醒排程
        runCatching {
            when (val scheduleRes = portalSession.fetchCurrentCourseSchedule()) {
                is CourseScheduleResult.Success -> {
                    val courses = scheduleRes.schedule.courses
                    if (courses.isNotEmpty()) {
                        val tableId = resolveActiveCourseTableId()
                        if (tableId.isNotBlank()) {
                            courseConversionRepository.importCourseTableFromJson(
                                tableId = tableId,
                                courseTableJsonModel = scheduleRes.schedule,
                                preserveCustomizations = true,
                            )
                            appSettingsRepository.updateLastScheduleAutoSyncDate(
                                DailyScheduleAutoSync.todayDateString(),
                            )
                        }
                        val preview = courses
                            .distinctBy { it.name.trim() }
                            .take(3)
                            .map { c ->
                                val dayText = WEEKDAY_LABELS.getOrElse(c.day) { "周${c.day}" }
                                val sectionText = if (c.isCustomTime && !c.customStartTime.isNullOrBlank()) {
                                    "${c.customStartTime}–${c.customEndTime.orEmpty()}"
                                } else {
                                    "第 ${c.startSection}-${c.endSection} 节"
                                }
                                OnboardingPreviewCourse(
                                    name = c.name.trim(),
                                    position = c.position.ifBlank { "南信大教学楼" },
                                    timeLabel = "$dayText · $sectionText",
                                    teacher = c.teacher.trim(),
                                )
                            }
                        val distinctCourseCount = courses.map { it.name.trim() }.distinct().size
                        _snapshot.update {
                            it.copy(
                                semesterName = scheduleRes.semesterName,
                                courseCount = distinctCourseCount,
                                previewCourses = preview,
                                syncedModules = it.syncedModules + OnboardingSyncModule.SCHEDULE,
                            )
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    private suspend fun syncSecondaryCampusModules() = coroutineScope {
        val gate = Semaphore(2)
        val tasks = listOf(
            // 优先同步校园一卡通余额与卡状态，让服务页资产卡与引导页 Bento 秒出真实余额
            async {
                gate.withPermit {
                    runCatching {
                        val account = campusCardRepository.loadCardOverview()
                        val balanceText = String.format(Locale.US, "¥%.2f", account.primaryDisplayBalanceYuan)
                        _snapshot.update {
                            it.copy(
                                cardBalanceText = balanceText,
                                syncedModules = it.syncedModules + OnboardingSyncModule.CAMPUS_CARD,
                            )
                        }
                    }
                }
            },
            async {
                gate.withPermit {
                    runCatching {
                        when (val res = portalSession.fetchAcademicSummary()) {
                            is AcademicSummaryResult.Success -> {
                                academicSummaryRepository.save(res.summary)
                                _snapshot.update { it.copy(syncedModules = it.syncedModules + OnboardingSyncModule.ACADEMIC) }
                            }
                            else -> Unit
                        }
                    }
                }
            },
            async {
                gate.withPermit {
                    runCatching {
                        when (val res = portalSession.fetchGrades()) {
                            is GradeQueryResult.Success -> {
                                if (res.records.isNotEmpty()) {
                                    gradeRepository.replaceAll(res.records)
                                }
                                _snapshot.update { it.copy(syncedModules = it.syncedModules + OnboardingSyncModule.GRADES) }
                            }
                            else -> Unit
                        }
                    }
                }
            },
            async {
                gate.withPermit {
                    runCatching {
                        examScheduleRepository.refresh()
                        _snapshot.update { it.copy(syncedModules = it.syncedModules + OnboardingSyncModule.EXAMS) }
                    }
                }
            },
            async {
                gate.withPermit {
                    runCatching {
                        laborScoreRepository.refresh()
                        innovationCreditRepository.refresh()
                        _snapshot.update { it.copy(syncedModules = it.syncedModules + OnboardingSyncModule.CAMPUS_EXTRAS) }
                    }
                }
            },
        )
        tasks.awaitAll()
    }

    private suspend fun resolveActiveCourseTableId(): String {
        val settings = appSettingsRepository.getAppSettingsOnce()
        if (settings.currentCourseTableId.isNotBlank()) {
            return settings.currentCourseTableId
        }
        val tables = courseTableRepository.getAllCourseTables().first()
        return tables.firstOrNull()?.id.orEmpty()
    }
}
