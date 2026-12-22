package com.wild0408.nanxinshiguang.core.storage

import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JsonFileStoreTest {

    private val fs = FileSystem.SYSTEM

    @Serializable
    private data class SamplePayload(
        val id: Int,
        val title: String,
        val tags: List<String> = emptyList(),
    )

    private fun withTempDir(block: suspend CoroutineScope.(Path) -> Unit) = runBlocking {
        val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "json_file_store_test_${randomUuidV4()}"
        fs.createDirectories(dir)
        try {
            block(dir)
        } finally {
            runCatching { fs.deleteRecursively(dir) }
        }
    }

    @Test
    fun missingFileReturnsNull() = withTempDir { dir ->
        val path = dir / "missing.json"
        val store = JsonFileStore(
            path = path,
            serializer = SamplePayload.serializer(),
            ioDispatcher = platformIoDispatcher,
        )

        assertNull(store.readOrNull())
        assertFalse(fs.exists(path))
    }

    @Test
    fun roundTripWriteAndRead() = withTempDir { dir ->
        val path = dir / "nested" / "state.json"
        val store = JsonFileStore(
            path = path,
            serializer = SamplePayload.serializer(),
            ioDispatcher = platformIoDispatcher,
        )
        val expected = SamplePayload(id = 42, title = "Bulletin", tags = listOf("a", "b"))

        store.write(expected)

        assertTrue(fs.exists(path))
        assertFalse(fs.exists((path.parent ?: dir) / "${path.name}.tmp"))
        assertEquals(expected, store.readOrNull())
    }

    @Test
    fun overwriteReplacesPreviousContentAtomically() = withTempDir { dir ->
        val path = dir / "overwrite.json"
        val store = JsonFileStore(
            path = path,
            serializer = SamplePayload.serializer(),
            ioDispatcher = platformIoDispatcher,
        )
        val first = SamplePayload(id = 1, title = "First", tags = listOf("old"))
        val second = SamplePayload(id = 2, title = "Second", tags = listOf("new", "v2"))

        store.write(first)
        assertEquals(first, store.readOrNull())

        store.write(second)
        assertEquals(second, store.readOrNull())
        assertFalse(fs.exists(dir / "${path.name}.tmp"))
    }

    @Test
    fun corruptJsonReturnsNull() = withTempDir { dir ->
        val path = dir / "corrupt.json"
        fs.write(path) { writeUtf8("{not valid json") }
        val store = JsonFileStore(
            path = path,
            serializer = SamplePayload.serializer(),
            ioDispatcher = platformIoDispatcher,
        )

        assertNull(store.readOrNull())
    }

    @Test
    fun blankFileReturnsNull() = withTempDir { dir ->
        val path = dir / "blank.json"
        fs.write(path) { writeUtf8("   \n\t  ") }
        val store = JsonFileStore(
            path = path,
            serializer = SamplePayload.serializer(),
            ioDispatcher = platformIoDispatcher,
        )

        assertNull(store.readOrNull())
    }

    @Test
    fun deleteRemovesFileAndLeftoverTmp() = withTempDir { dir ->
        val path = dir / "state.json"
        val tmp = dir / "state.json.tmp"
        val store = JsonFileStore(
            path = path,
            serializer = SamplePayload.serializer(),
            ioDispatcher = platformIoDispatcher,
        )

        store.write(SamplePayload(id = 7, title = "ToDelete"))
        fs.write(tmp) { writeUtf8("leftover") }
        assertTrue(fs.exists(path))
        assertTrue(fs.exists(tmp))

        store.delete()

        assertFalse(fs.exists(path))
        assertFalse(fs.exists(tmp))
        assertNull(store.readOrNull())
    }

    @Test
    fun concurrentWritesStayConsistent() = withTempDir { dir ->
        val path = dir / "concurrent.json"
        val store = JsonFileStore(
            path = path,
            serializer = SamplePayload.serializer(),
            ioDispatcher = platformIoDispatcher,
        )
        val payloads = (1..20).map { i ->
            SamplePayload(id = i, title = "Item-$i", tags = listOf("tag-$i"))
        }

        payloads.map { payload ->
            async(platformIoDispatcher) { store.write(payload) }
        }.awaitAll()

        val finalValue = store.readOrNull()
        assertNotNull(finalValue)
        assertTrue(finalValue in payloads)
        assertFalse(fs.exists(dir / "${path.name}.tmp"))
    }
}
