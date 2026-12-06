package com.wild0408.nanxinshiguang.feature.portal.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PortalNativeBinderTest {

    @Test
    fun minimalCborEncodesCoseMapHeaderCorrectly() {
        val encoded = MinimalCborEncoder.encodeMap(
            listOf(
                MinimalCborEncoder.encodeInt(1) to MinimalCborEncoder.encodeInt(2),
                MinimalCborEncoder.encodeInt(3) to MinimalCborEncoder.encodeInt(-7),
            ),
        )
        // Major type 5, length 2 => 0xA2; key 1 => 0x01; val 2 => 0x02; key 3 => 0x03; val -7 => 0x26
        assertEquals(listOf(0xA2.toByte(), 0x01, 0x02, 0x03, 0x26), encoded.toList())
    }

    @Test
    fun randomStringUsesExpectedLength() {
        val s = IdsPasswordEncryptor.randomString(64)
        assertEquals(64, s.length)
        assertTrue(s.all { it.isLetterOrDigit() })
    }
}
