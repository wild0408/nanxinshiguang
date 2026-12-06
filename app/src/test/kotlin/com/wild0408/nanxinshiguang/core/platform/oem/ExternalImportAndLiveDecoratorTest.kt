package com.wild0408.nanxinshiguang.core.platform.oem

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExternalImportAndLiveDecoratorTest {

    @Test
    fun `classifies schedule JSON, portal key bundle, and unknown payloads accurately`() {
        val scheduleJson = """{"courses":[{"name":"高等数学","day":1}],"timeSlots":[]}""".toByteArray()
        assertEquals(
            IncomingFileKind.SCHEDULE_JSON,
            ExternalFileImportBus.classifyPayload(scheduleJson, "nanxinshiguang_schedule.json"),
        )

        val portalKeyJson = """{"encryptedData":"abc","iv":"def","salt":"123","iterations":100000}""".toByteArray()
        assertEquals(
            IncomingFileKind.PORTAL_CREDENTIAL,
            ExternalFileImportBus.classifyPayload(portalKeyJson, "portal_key.json"),
        )

        val unknownText = "hello world".toByteArray()
        assertEquals(
            IncomingFileKind.UNKNOWN,
            ExternalFileImportBus.classifyPayload(unknownText, "notes.txt"),
        )
    }

    @Test
    fun `builds valid HyperOS focus notification JSON with and without progress`() {
        val inClassJson = OemLiveNotificationDecorator.buildHyperOsFocusParamJson(
            courseName = "高等数学 A",
            position = "明德楼 N101",
            timeRange = "08:00-09:40",
            chipText = "剩35分",
            inClass = true,
            progressPercent = 45,
        )
        assertTrue(inClassJson.contains("\"param_v2\""))
        assertTrue(inClassJson.contains("\"高等数学 A\""))
        assertTrue(inClassJson.contains("\"progressInfo\""))
        assertTrue(inClassJson.contains("\"progress\":45"))

        val preClassJson = OemLiveNotificationDecorator.buildHyperOsFocusParamJson(
            courseName = "高等数学 A",
            position = "明德楼 N101",
            timeRange = "08:00-09:40",
            chipText = "10分后",
            inClass = false,
            progressPercent = 0,
        )
        assertTrue(preClassJson.contains("\"即将上课\""))
        assertFalse(preClassJson.contains("\"progressInfo\""))
    }
}
