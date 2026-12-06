package com.wild0408.nanxinshiguang.core.storage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JsonFileStoreTest {

    @Serializable
    private data class SamplePayload(
        val id: Int,
        val title: String,
        val tags: List<String> = emptyList(),
    )

    private fun withTempDir(block: suspend CoroutineScope.(File) -> Unit) = runBlocking {
        val dir = Files.createTempDirectory("json_file_store_test").toFile()
        try {
            block(dir)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun missingFileReturnsNull() = withTempDir { dir ->
        val file = File(dir, "missing.json")
        val store = JsonFileStore(
            file = file,
            serializer = SamplePayload.serializer(),
            ioDispatcher = Dispatchers.IO,
        )

        assertNull(store.readOrNull())
        assertFalse(file.exists())
    }

    @Test
    fun roundTripWriteAndRead() = withTempDir { dir ->
        val file = File(dir, "nested/state.json")
        val store = JsonFileStore(
            file = file,
            serializer = SamplePayload.serializer(),
            ioDispatcher = Dispatchers.IO,
        )
        val expected = SamplePayload(id = 42, title = "Bulletin", tags = listOf("a", "b"))

        store.write(expected)

        assertTrue(file.exists())
        assertFalse(File(file.parentFile, "${file.name}.tmp").exists())
        assertEquals(expected, store.readOrNull())
    }

    @Test
    fun overwriteReplacesPreviousContentAtomically() = withTempDir { dir ->
        val file = File(dir, "overwrite.json")
        val store = JsonFileStore(
            file = file,
            serializer = SamplePayload.serializer(),
            ioDispatcher = Dispatchers.IO,
        )
        val first = SamplePayload(id = 1, title = "First", tags = listOf("old"))
        val second = SamplePayload(id = 2, title = "Second", tags = listOf("new", "v2"))

        store.write(first)
        assertEquals(first, store.readOrNull())

        store.write(second)
        assertEquals(second, store.readOrNull())
        assertFalse(File(dir, "${file.name}.tmp").exists())
    }

    @Test
    fun corruptJsonReturnsNull() = withTempDir { dir ->
        val file = File(dir, "corrupt.json")
        file.writeText("{not valid json")
        val store = JsonFileStore(
            file = file,
            serializer = SamplePayload.serializer(),
            ioDispatcher = Dispatchers.IO,
        )

        assertNull(store.readOrNull())
    }

    @Test
    fun blankFileReturnsNull() = withTempDir { dir ->
        val file = File(dir, "blank.json")
        file.writeText("   \n\t  ")
        val store = JsonFileStore(
            file = file,
            serializer = SamplePayload.serializer(),
            ioDispatcher = Dispatchers.IO,
        )

        assertNull(store.readOrNull())
    }

    @Test
    fun deleteRemovesFileAndLeftoverTmp() = withTempDir { dir ->
        val file = File(dir, "state.json")
        val tmp = File(dir, "state.json.tmp")
        val store = JsonFileStore(
            file = file,
            serializer = SamplePayload.serializer(),
            ioDispatcher = Dispatchers.IO,
        )

        store.write(SamplePayload(id = 7, title = "ToDelete"))
        tmp.writeText("leftover")
        assertTrue(file.exists())
        assertTrue(tmp.exists())

        store.delete()

        assertFalse(file.exists())
        assertFalse(tmp.exists())
        assertNull(store.readOrNull())
    }

    @Test
    fun concurrentWritesStayConsistent() = withTempDir { dir ->
        val file = File(dir, "concurrent.json")
        val store = JsonFileStore(
            file = file,
            serializer = SamplePayload.serializer(),
            ioDispatcher = Dispatchers.IO,
        )
        val payloads = (1..20).map { i ->
            SamplePayload(id = i, title = "Item-$i", tags = listOf("tag-$i"))
        }

        payloads.map { payload ->
            async(Dispatchers.IO) { store.write(payload) }
        }.awaitAll()

        val finalValue = store.readOrNull()
        assertNotNull(finalValue)
        assertTrue(finalValue in payloads)
        assertFalse(File(dir, "${file.name}.tmp").exists())
    }
}
