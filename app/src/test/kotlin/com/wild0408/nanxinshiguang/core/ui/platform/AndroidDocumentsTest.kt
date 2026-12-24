package com.wild0408.nanxinshiguang.core.ui.platform

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AndroidDocumentsTest {
    @Test fun preservesBinaryAndUtf8AcrossChunks() {
        val data = ByteArray(16385) { it.toByte() } + "气象学课表".encodeToByteArray()
        assertContentEquals(data, data.inputStream().readDocument(limit = data.size))
        assertFailsWith<IllegalArgumentException> { data.inputStream().readDocument(limit = data.size - 1) }
        assertFailsWith<IllegalArgumentException> { byteArrayOf().inputStream().readDocument() }
    }

    @Test fun stripsDirectorySegmentsAndControlCharacters() {
        assertEquals("课表.json", documentName("../tmp/..\\课表\u0000.json"))
        assertEquals("export", documentName("../../.."))
        assertEquals("export", documentName("   "))
    }
}
