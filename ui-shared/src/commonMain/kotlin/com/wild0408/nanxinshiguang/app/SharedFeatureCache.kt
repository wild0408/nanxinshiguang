package com.wild0408.nanxinshiguang.app

import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.security.sha256
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardAccount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardBillItem
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardCategoryStat
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTrendPoint
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverCount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverType
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleSnapshot
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditSnapshot
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScore
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val FEATURE_CACHE_FRESH_MS = 10 * 60 * 1000L
internal const val CARD_BILL_CACHE_FRESH_MS = 5 * 60 * 1000L
internal const val TURNOVER_TYPES_CACHE_FRESH_MS = 7 * 24 * 60 * 60 * 1000L

@Serializable
internal data class CachedAcademicPayload(
    val updatedAt: Long = 0L,
    val summary: AcademicSummary,
)

@Serializable
internal data class CachedExamPayload(
    val updatedAt: Long = 0L,
    val snapshot: ExamScheduleSnapshot,
)

@Serializable
internal data class CachedGradesPayload(
    val updatedAt: Long = 0L,
    val records: List<GradeRecord> = emptyList(),
)

@Serializable
internal data class CachedLaborPayload(
    val updatedAt: Long = 0L,
    val score: LaborScore,
)

@Serializable
internal data class CachedInnovationPayload(
    val updatedAt: Long = 0L,
    val snapshot: InnovationCreditSnapshot,
)

@Serializable
internal data class CachedCampusCardPayload(
    val updatedAt: Long = 0L,
    val card: CampusCardAccount? = null,
    val summary: CampusCardSummaryCache? = null,
    val turnoverTypes: List<CampusCardTurnoverType> = emptyList(),
    val turnoverTypesUpdatedAt: Long = 0L,
)

@Serializable
internal data class CachedCardBillEntry(
    val queryKey: String,
    val bills: List<CampusCardBillItem> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val nextPage: Int = 2,
    val summary: CampusCardTurnoverCount = CampusCardTurnoverCount(0L, 0L),
    val updatedAt: Long = 0L,
)

@Serializable
internal data class CachedCardBillsPayload(
    val entries: List<CachedCardBillEntry> = emptyList(),
)

@Serializable
internal data class CachedCardStatsEntry(
    val queryKey: String,
    val periodOverview: CampusCardTurnoverCount = CampusCardTurnoverCount(0L, 0L),
    val trend: List<CampusCardTrendPoint> = emptyList(),
    val categories: List<CampusCardCategoryStat> = emptyList(),
    val updatedAt: Long = 0L,
)

@Serializable
internal data class CachedCardStatsPayload(
    val entries: List<CachedCardStatsEntry> = emptyList(),
)

internal fun buildCardBillQueryKey(
    filterByMonth: Boolean,
    yearMonth: String,
    typeId: String?,
    keyword: String?,
): String = listOf(
    if (filterByMonth) "month:$yearMonth" else "all",
    "type=${typeId.orEmpty()}",
    "kw=${keyword.orEmpty().trim()}",
).joinToString("|")

internal fun buildCardStatsQueryKey(yearly: Boolean, year: Int, month: Int): String =
    if (yearly) "year:$year" else "month:$year-${month.toString().padStart(2, '0')}"

/**
 * 共享宿主按账号隔离的本地特性缓存（成绩/考试/一卡通/学业概览/劳动教育/双创学分）。
 * 文件位于应用私有数据目录，重新打开页面或重启应用后可直接回显缓存，再按 TTL 后台刷新。
 */
internal class SharedFeatureCache(
    runtime: MultiplatformRuntime,
    account: String,
) {
    private val dir = runtime.filesDir /
        "shared_feature_cache_v1" /
        sha256(account.encodeToByteArray()).toHexString()
    private val dispatchers = runtime.dispatchers
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun <T> store(name: String, serializer: kotlinx.serialization.KSerializer<T>) =
        JsonFileStore.fromPath(
            path = dir / name,
            serializer = serializer,
            dispatchers = dispatchers,
            json = json,
            logTag = "SharedFeatureCache",
        )

    private val academicStore by lazy {
        store("academic.json", CachedAcademicPayload.serializer())
    }
    private val examStore by lazy {
        store("exam_schedule.json", CachedExamPayload.serializer())
    }
    private val gradesStore by lazy {
        store("grades.json", CachedGradesPayload.serializer())
    }
    private val laborStore by lazy {
        store("labor_score.json", CachedLaborPayload.serializer())
    }
    private val innovationStore by lazy {
        store("innovation_credit.json", CachedInnovationPayload.serializer())
    }
    private val campusCardStore by lazy {
        store("campus_card.json", CachedCampusCardPayload.serializer())
    }
    private val billsStore by lazy {
        store("campus_card_bills.json", CachedCardBillsPayload.serializer())
    }
    private val statsStore by lazy {
        store("campus_card_stats.json", CachedCardStatsPayload.serializer())
    }

    suspend fun readAcademic(): CachedAcademicPayload? = academicStore.readOrNull()
    suspend fun writeAcademic(payload: CachedAcademicPayload) = academicStore.write(payload)

    suspend fun readExam(): CachedExamPayload? = examStore.readOrNull()
    suspend fun writeExam(payload: CachedExamPayload) = examStore.write(payload)

    suspend fun readGrades(): CachedGradesPayload? = gradesStore.readOrNull()
    suspend fun writeGrades(payload: CachedGradesPayload) = gradesStore.write(payload)

    suspend fun readLabor(): CachedLaborPayload? = laborStore.readOrNull()
    suspend fun writeLabor(payload: CachedLaborPayload) = laborStore.write(payload)

    suspend fun readInnovation(): CachedInnovationPayload? = innovationStore.readOrNull()
    suspend fun writeInnovation(payload: CachedInnovationPayload) = innovationStore.write(payload)

    suspend fun readCampusCard(): CachedCampusCardPayload? = campusCardStore.readOrNull()
    suspend fun writeCampusCard(payload: CachedCampusCardPayload) = campusCardStore.write(payload)

    suspend fun readBills(): CachedCardBillsPayload? = billsStore.readOrNull()
    suspend fun writeBills(payload: CachedCardBillsPayload) = billsStore.write(payload)

    suspend fun readCardStats(): CachedCardStatsPayload? = statsStore.readOrNull()
    suspend fun writeCardStats(payload: CachedCardStatsPayload) = statsStore.write(payload)
}
