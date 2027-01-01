package com.wild0408.nanxinshiguang.feature.settings.data

import androidx.room3.withWriteTransaction
import com.wild0408.nanxinshiguang.data.model.schedule_style.ScheduleGridStyleProto
import com.wild0408.nanxinshiguang.core.storage.db.main.MainAppDatabase
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.common.AppStrings

import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTable
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport.CourseTableImportModel
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport.ImportCourseJsonModel
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport.SingleTablePack
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport.TotalAppBackupEnvelope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single
import kotlin.time.Clock
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseConversionRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseTableRepository

/**
 * 模块化备份定义
 */
enum class BackupModule(val key: String) {
    COURSE("course"),
    STYLE("style")
}

/**
 * 各模块的物理隔离载体
 */
data class AppBackupPackage(
    val meta: BackupMeta,
    val payloadMap: Map<String, ByteArray>
)

@Serializable
data class BackupMeta(
    val backupTimestamp: Long,
    val appVersionCode: Int,
    val appVersionName: String,
    val modules: List<ModuleInfo>
)

@Serializable
data class ModuleInfo(
    val key: String,
    val schemaVersion: Int,
    val digest: String? = null,
)

/**
 * 备份与恢复的中央总仓库（KMP 共享层）
 * 职责：调度各业务模块的原子化备份与恢复，确保全软件数据的一致性与扩展性。
 */
@Single
class BackupRepository(
    private val database: MainAppDatabase,
    @Named("AppVersionCode") private val appVersionCode: Int,
    @Named("AppVersionName") private val appVersionName: String,
    private val courseTableRepository: CourseTableRepository,
    private val courseConversionRepository: CourseConversionRepository,
    private val appSettingsRepository: AppSettingsRepository,
    private val styleSettingsRepository: StyleSettingsRepository
) {

    /**
     * 构建全软件多模块统一内存备份包
     */
    suspend fun createFullSoftwareBackup(modules: List<BackupModule>): AppBackupPackage? = withContext(Dispatchers.IO) {
        try {
            val payloadMap = mutableMapOf<String, ByteArray>()
            val moduleInfos = mutableListOf<ModuleInfo>()

            modules.forEach { module ->
                when (module) {
                    BackupModule.COURSE -> {
                        exportAllCourseTablesCbor()?.let {
                            payloadMap[module.key] = it
                            moduleInfos.add(ModuleInfo(module.key, CourseImportExport.COURSE_SCHEMA_VERSION))
                        }
                    }
                    BackupModule.STYLE -> {
                        exportAppStyleBytes()?.let {
                            payloadMap[module.key] = it
                            moduleInfos.add(ModuleInfo(module.key, StyleSettingsRepository.STYLE_SCHEMA_VERSION))
                        }
                    }
                }
            }

            if (payloadMap.isEmpty() || payloadMap.size != modules.size) return@withContext null

            AppBackupPackage(
                meta = BackupMeta(
                    backupTimestamp = Clock.System.now().toEpochMilliseconds(),
                    appVersionCode = appVersionCode,
                    appVersionName = appVersionName,
                    modules = moduleInfos
                ),
                payloadMap = payloadMap
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 原子化分发恢复网关
     */
    @OptIn(ExperimentalSerializationApi::class)
    suspend fun restoreFullSoftwareBackup(backupPackage: AppBackupPackage): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(backupPackage.isComplete()) { "备份模块缺失、重复或不受支持" }
            backupPackage.meta.modules.forEach { info ->
                when (info.key) {
                    BackupModule.COURSE.key -> {
                        if (info.schemaVersion > CourseImportExport.COURSE_SCHEMA_VERSION) {
                            return@withContext Result.failure(IllegalStateException(AppStrings.get(R.string.backup_err_version_too_new)))
                        }
                    }
                    BackupModule.STYLE.key -> {
                        if (info.schemaVersion > StyleSettingsRepository.STYLE_SCHEMA_VERSION) {
                            return@withContext Result.failure(IllegalStateException(AppStrings.get(R.string.backup_err_version_too_new)))
                        }
                    }
                }
            }
            // 在执行任何数据库写入之前，先验证独立的样式数据。
            if (backupPackage.meta.modules.any { it.key == BackupModule.STYLE.key }) {
                val style = CourseImportExport.cbor.decodeFromByteArray(
                    StyleBackupEnvelope.serializer(), backupPackage.payloadMap.getValue(BackupModule.STYLE.key),
                )
                require(style.appVersionCode <= StyleSettingsRepository.STYLE_SCHEMA_VERSION)
                ScheduleGridStyleProto.ADAPTER.decode(style.styleProtoBytes)
            }
            backupPackage.meta.modules.sortedBy { it.key != BackupModule.COURSE.key }.forEach { info ->
                val data = backupPackage.payloadMap.getValue(info.key)
                val result = when (info.key) {
                    BackupModule.COURSE.key -> restoreAllCourseTablesCbor(data)
                    BackupModule.STYLE.key -> restoreAppStyleBytes(data)
                    else -> Result.success(Unit)
                }
                if (result.isFailure) return@withContext result
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 1. 课表核心业务通道

    @OptIn(ExperimentalSerializationApi::class)
    suspend fun exportAllCourseTablesCbor(): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val allTablesFromDb = courseTableRepository.getAllCourseTables().first()
            if (allTablesFromDb.isEmpty()) return@withContext null
            val appSettings = appSettingsRepository.getAppSettingsOnce()

            val tablePacks = allTablesFromDb.map { table ->
                val exportModel = courseConversionRepository.exportCourseTableToJson(table.id) ?: return@withContext null
                SingleTablePack(table.id, table.name, table.createdAt, exportModel)
            }

            val envelope = TotalAppBackupEnvelope(
                backupTimestamp = Clock.System.now().toEpochMilliseconds(),
                appVersionCode = CourseImportExport.COURSE_SCHEMA_VERSION,
                currentCourseTableId = appSettings.currentCourseTableId,
                allTables = tablePacks
            )

            CourseImportExport.cbor.encodeToByteArray(TotalAppBackupEnvelope.serializer(), envelope)
        } catch (e: Exception) {
            null
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    suspend fun restoreAllCourseTablesCbor(cborBytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (cborBytes.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException(AppStrings.get(R.string.backup_err_empty)))
            }

            val envelope = try {
                CourseImportExport.cbor.decodeFromByteArray(TotalAppBackupEnvelope.serializer(), cborBytes)
            } catch (_: Exception) {
                return@withContext Result.failure(IllegalStateException(AppStrings.get(R.string.backup_err_corrupted)))
            }

            if (envelope.appVersionCode > CourseImportExport.COURSE_SCHEMA_VERSION) {
                return@withContext Result.failure(IllegalStateException(AppStrings.get(R.string.backup_err_version_too_new)))
            }

            val ids = envelope.allTables.map { it.tableId }
            require(ids.isNotEmpty() && ids.none { it.isBlank() } && ids.distinct().size == ids.size) {
                "备份课表为空或标识重复"
            }
            val tables = envelope.allTables.map { pack ->
                val model = CourseTableImportModel(
                    courses = pack.tableData.courses.map {
                        ImportCourseJsonModel(it.id, it.name, it.teacher, it.position, it.day, it.startSection, it.endSection, it.weeks, it.isCustomTime, it.customStartTime, it.customEndTime, it.color, it.remark)
                    },
                    timeSlots = pack.tableData.timeSlots,
                    config = pack.tableData.config,
                )
                courseConversionRepository.validateImport(model)
                CourseTable(pack.tableId, pack.tableName, pack.createdAt) to model
            }
            database.replaceAllCourseTables(tables) { id, model ->
                courseConversionRepository.importCourseTableFromJson(id, model, preserveCustomizations = false)
            }

            val backupTargetTableId = envelope.currentCourseTableId
            val finalTableId = if (envelope.allTables.any { it.tableId == backupTargetTableId }) {
                backupTargetTableId
            } else {
                envelope.allTables.firstOrNull()?.tableId ?: ""
            }

            appSettingsRepository.restoredTable(finalTableId)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 2. 个性化样式核心业务通道

    /**
     * 导出样式独立通道
     */
    @OptIn(ExperimentalSerializationApi::class)
    suspend fun exportAppStyleBytes(): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val rawProtoBytes = styleSettingsRepository.exportRawStyleBytes()
            val envelope = StyleBackupEnvelope(
                backupTimestamp = Clock.System.now().toEpochMilliseconds(),
                appVersionCode = StyleSettingsRepository.STYLE_SCHEMA_VERSION,
                styleProtoBytes = rawProtoBytes
            )
            CourseImportExport.cbor.encodeToByteArray(StyleBackupEnvelope.serializer(), envelope)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 样式恢复独立通道
     */
    @OptIn(ExperimentalSerializationApi::class)
    suspend fun restoreAppStyleBytes(styleBytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (styleBytes.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException(AppStrings.get(R.string.backup_err_empty)))
            }

            val envelope = try {
                CourseImportExport.cbor.decodeFromByteArray(StyleBackupEnvelope.serializer(), styleBytes)
            } catch (_: Exception) {
                return@withContext Result.failure(IllegalStateException(AppStrings.get(R.string.backup_err_corrupted)))
            }

            if (envelope.appVersionCode > StyleSettingsRepository.STYLE_SCHEMA_VERSION) {
                return@withContext Result.failure(IllegalStateException(AppStrings.get(R.string.backup_err_version_too_new)))
            }

            val migratedProtoBytes = if (envelope.appVersionCode < StyleSettingsRepository.STYLE_SCHEMA_VERSION) {
                envelope.styleProtoBytes
            } else {
                envelope.styleProtoBytes
            }
            styleSettingsRepository.restoreRawStyleBytes(migratedProtoBytes)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
internal fun AppBackupPackage.isComplete(): Boolean {
    val keys = meta.modules.map { it.key }
    return keys.isNotEmpty() && keys.distinct().size == keys.size &&
        keys.all { key -> BackupModule.entries.any { it.key == key } && payloadMap[key]?.isNotEmpty() == true }
}

internal suspend fun MainAppDatabase.replaceAllCourseTables(
    tables: List<Pair<CourseTable, CourseTableImportModel>>,
    importTable: suspend (String, CourseTableImportModel) -> Unit,
) {
    require(tables.isNotEmpty())
    withWriteTransaction {
        courseTableDao().deleteAll()
        tables.forEach { (table, model) ->
            courseTableDao().insert(table)
            importTable(table.id, model)
        }
    }
}
