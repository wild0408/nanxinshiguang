package com.wild0408.nanxinshiguang.core.storage

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import okio.FileSystem
import okio.Path
import okio.SYSTEM

/**
 * 跨平台协程安全、原子写入的 JSON 文件存储（基于 Okio [FileSystem] + [Path]，零 `java.io.File` 依赖）。
 *
 * - 写入采用 `<file>.tmp` → `atomicMove`（失败时回退覆写并清理临时文件）保证落盘原子性；
 * - 所有读写与删除均在 [ioDispatcher] 上执行，并由内部 [Mutex] 串行化防止并发覆盖或读到半截文件；
 * - 读取时若文件缺失、空白或 JSON 损坏，记录 [AppLog.w] 并安全返回 `null`，不抛出异常。
 */
class JsonFileStore<T>(
    private val pathProvider: () -> Path,
    private val serializer: KSerializer<T>,
    private val json: Json = DefaultJson,
    private val ioDispatcher: CoroutineDispatcher = platformIoDispatcher,
    private val logTag: String = DEFAULT_TAG,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
    constructor(
        path: Path,
        serializer: KSerializer<T>,
        json: Json = DefaultJson,
        ioDispatcher: CoroutineDispatcher = platformIoDispatcher,
        logTag: String = DEFAULT_TAG,
        fileSystem: FileSystem = FileSystem.SYSTEM,
    ) : this(
        pathProvider = { path },
        serializer = serializer,
        json = json,
        ioDispatcher = ioDispatcher,
        logTag = logTag,
        fileSystem = fileSystem,
    )

    constructor(
        pathProvider: () -> Path,
        serializer: KSerializer<T>,
        dispatchers: AppDispatchers,
        json: Json = DefaultJson,
        logTag: String = DEFAULT_TAG,
        fileSystem: FileSystem = FileSystem.SYSTEM,
    ) : this(
        pathProvider = pathProvider,
        serializer = serializer,
        json = json,
        ioDispatcher = dispatchers.io,
        logTag = logTag,
        fileSystem = fileSystem,
    )

    private val mutex = Mutex()

    suspend fun readOrNull(): T? = withContext(ioDispatcher) {
        mutex.withLock {
            val target = pathProvider()
            if (!fileSystem.exists(target)) return@withLock null
            val raw = runCatching {
                fileSystem.read(target) { readUtf8() }
            }.getOrElse { err ->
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
                val target = pathProvider()
                target.parent?.let { parent ->
                    if (!fileSystem.exists(parent)) {
                        fileSystem.createDirectories(parent)
                    }
                }
                val encoded = json.encodeToString(serializer, value)
                val tmp = tempPathFor(target)
                try {
                    fileSystem.write(tmp) { writeUtf8(encoded) }
                    val moved = runCatching {
                        fileSystem.atomicMove(tmp, target)
                        true
                    }.getOrDefault(false)
                    if (!moved) {
                        fileSystem.write(target) { writeUtf8(encoded) }
                        runCatching { fileSystem.delete(tmp) }
                    }
                } catch (t: Throwable) {
                    runCatching { if (fileSystem.exists(tmp)) fileSystem.delete(tmp) }
                    throw t
                }
            }
        }
    }

    suspend fun delete() {
        withContext(ioDispatcher) {
            mutex.withLock {
                val target = pathProvider()
                val tmp = tempPathFor(target)
                runCatching { if (fileSystem.exists(tmp)) fileSystem.delete(tmp) }
                runCatching { if (fileSystem.exists(target)) fileSystem.delete(target) }
            }
        }
    }

    private fun tempPathFor(target: Path): Path {
        val parent = target.parent
        return if (parent != null) parent / "${target.name}.tmp" else target
    }

    companion object {
        const val DEFAULT_TAG = "JsonFileStore"

        val DefaultJson: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun <T> fromPath(
            path: Path,
            serializer: KSerializer<T>,
            dispatchers: AppDispatchers,
            json: Json = DefaultJson,
            logTag: String = DEFAULT_TAG,
            fileSystem: FileSystem = FileSystem.SYSTEM,
        ): JsonFileStore<T> = JsonFileStore(
            path = path,
            serializer = serializer,
            json = json,
            ioDispatcher = dispatchers.io,
            logTag = logTag,
            fileSystem = fileSystem,
        )

        inline fun <reified T> createForPath(
            path: Path,
            json: Json = DefaultJson,
            ioDispatcher: CoroutineDispatcher = platformIoDispatcher,
            logTag: String = DEFAULT_TAG,
            fileSystem: FileSystem = FileSystem.SYSTEM,
        ): JsonFileStore<T> = JsonFileStore(
            path = path,
            serializer = serializer<T>(),
            json = json,
            ioDispatcher = ioDispatcher,
            logTag = logTag,
            fileSystem = fileSystem,
        )

        inline fun <reified T> createForPath(
            noinline pathProvider: () -> Path,
            json: Json = DefaultJson,
            ioDispatcher: CoroutineDispatcher = platformIoDispatcher,
            logTag: String = DEFAULT_TAG,
            fileSystem: FileSystem = FileSystem.SYSTEM,
        ): JsonFileStore<T> = JsonFileStore(
            pathProvider = pathProvider,
            serializer = serializer<T>(),
            json = json,
            ioDispatcher = ioDispatcher,
            logTag = logTag,
            fileSystem = fileSystem,
        )
    }
}
