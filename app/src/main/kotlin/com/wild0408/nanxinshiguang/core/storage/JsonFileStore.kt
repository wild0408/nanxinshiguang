package com.wild0408.nanxinshiguang.core.storage

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import okio.Path
import java.io.File

/**
 * 协程安全、原子写入的 JSON 文件存储。
 *
 * - 写入采用 `<file>.tmp` -> `renameTo`（失败时回退 `copyTo(overwrite = true)` + 删除临时文件）保证落盘原子性；
 * - 所有读写与删除均在 [ioDispatcher] 上执行，并由内部 [Mutex] 串行化防止并发覆盖或读到半截文件；
 * - 读取时若文件缺失、空白或 JSON 损坏，记录 [AppLog.w] 并安全返回 `null`，不抛出异常。
 */
class JsonFileStore<T>(
    private val fileProvider: () -> File,
    private val serializer: KSerializer<T>,
    private val json: Json = DefaultJson,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val logTag: String = DEFAULT_TAG,
) {
    constructor(
        file: File,
        serializer: KSerializer<T>,
        json: Json = DefaultJson,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        logTag: String = DEFAULT_TAG,
    ) : this(
        fileProvider = { file },
        serializer = serializer,
        json = json,
        ioDispatcher = ioDispatcher,
        logTag = logTag,
    )

    constructor(
        fileProvider: () -> File,
        serializer: KSerializer<T>,
        dispatchers: AppDispatchers,
        json: Json = DefaultJson,
        logTag: String = DEFAULT_TAG,
    ) : this(
        fileProvider = fileProvider,
        serializer = serializer,
        json = json,
        ioDispatcher = dispatchers.io,
        logTag = logTag,
    )

    private val mutex = Mutex()

    suspend fun readOrNull(): T? = withContext(ioDispatcher) {
        mutex.withLock {
            val target = fileProvider()
            if (!target.exists()) return@withLock null
            val raw = runCatching { target.readText() }.getOrElse { err ->
                AppLog.w(logTag, "Failed to read ${target.name}: ${err.message}", err)
                return@withLock null
            }
            if (raw.isBlank()) {
                AppLog.w(logTag, "Blank JSON file ignored: ${target.name}")
                return@withLock null
            }
            runCatching {
                json.decodeFromString(serializer, raw)
            }.getOrElse { err ->
                AppLog.w(logTag, "Corrupt JSON in ${target.name}: ${err.message}", err)
                null
            }
        }
    }

    suspend fun write(value: T) {
        withContext(ioDispatcher) {
            mutex.withLock {
                val target = fileProvider()
                target.parentFile?.let { parent ->
                    if (!parent.exists()) parent.mkdirs()
                }
                val encoded = json.encodeToString(serializer, value)
                val tmp = tempFileFor(target)
                try {
                    tmp.writeText(encoded)
                    if (!tmp.renameTo(target)) {
                        tmp.copyTo(target, overwrite = true)
                        tmp.delete()
                    }
                } catch (t: Throwable) {
                    runCatching { if (tmp.exists()) tmp.delete() }
                    throw t
                }
            }
        }
    }

    suspend fun delete() {
        withContext(ioDispatcher) {
            mutex.withLock {
                val target = fileProvider()
                val tmp = tempFileFor(target)
                runCatching { if (tmp.exists()) tmp.delete() }
                runCatching { if (target.exists()) target.delete() }
            }
        }
    }

    private fun tempFileFor(target: File): File =
        File(target.parentFile, "${target.name}.tmp")

    companion object {
        const val DEFAULT_TAG = "JsonFileStore"

        val DefaultJson: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        inline fun <reified T> create(
            noinline fileProvider: () -> File,
            json: Json = DefaultJson,
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
            logTag: String = DEFAULT_TAG,
        ): JsonFileStore<T> = JsonFileStore(
            fileProvider = fileProvider,
            serializer = serializer<T>(),
            json = json,
            ioDispatcher = ioDispatcher,
            logTag = logTag,
        )

        inline fun <reified T> create(
            file: File,
            json: Json = DefaultJson,
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
            logTag: String = DEFAULT_TAG,
        ): JsonFileStore<T> = JsonFileStore(
            file = file,
            serializer = serializer<T>(),
            json = json,
            ioDispatcher = ioDispatcher,
            logTag = logTag,
        )

        /**
         * 基于跨平台 `okio.Path` 构造 [JsonFileStore]，避免 `feature/<name>/data/` 直接依赖 `java.io.File`。
         */
        fun <T> fromPath(
            path: Path,
            serializer: KSerializer<T>,
            dispatchers: AppDispatchers,
            json: Json = DefaultJson,
            logTag: String = DEFAULT_TAG,
        ): JsonFileStore<T> = JsonFileStore(
            fileProvider = { path.toFile() },
            serializer = serializer,
            dispatchers = dispatchers,
            json = json,
            logTag = logTag,
        )

        inline fun <reified T> createForPath(
            path: Path,
            json: Json = DefaultJson,
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
            logTag: String = DEFAULT_TAG,
        ): JsonFileStore<T> = JsonFileStore(
            fileProvider = { path.toFile() },
            serializer = serializer<T>(),
            json = json,
            ioDispatcher = ioDispatcher,
            logTag = logTag,
        )
    }
}
