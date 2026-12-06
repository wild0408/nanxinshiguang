package com.wild0408.nanxinshiguang.feature.campusmap.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CampusMapQueryMatchTest {

    private val samplePois = listOf(
        CampusPoi(id = 1, title = "滨江学院超市", x = 1000f, y = 1000f, category = "010002"),
        CampusPoi(id = 2, title = "滨江楼", x = 12000f, y = 14000f, category = "002002"),
        CampusPoi(id = 3, title = "明德楼", x = 14000f, y = 15000f, category = "002002"),
        CampusPoi(id = 4, title = "文德楼", x = 16000f, y = 15000f, category = "002002"),
        CampusPoi(id = 5, title = "学科1号楼", x = 18000f, y = 16000f, category = "002002"),
        CampusPoi(id = 6, title = "气象楼", x = 20000f, y = 16000f, category = "002002"),
        CampusPoi(id = 7, title = "尚贤楼", x = 22000f, y = 17000f, category = "002002"),
        CampusPoi(id = 8, title = "北辰楼", x = 24000f, y = 18000f, category = "002002"),
        CampusPoi(id = 9, title = "藕舫楼", x = 26000f, y = 19000f, category = "002002"),
        CampusPoi(id = 10, title = "临江楼", x = 28000f, y = 20000f, category = "002002"),
        CampusPoi(id = 11, title = "中苑老操场", x = 30000f, y = 21000f, category = "010016"),
    )

    @Test
    fun extractCampusBuildingQuery_handlesNuistClassroomFormats() {
        assertEquals("滨江", CampusMapQueryMatcher.extractCampusBuildingQuery("滨江BN204"))
        assertEquals("明德楼", CampusMapQueryMatcher.extractCampusBuildingQuery("明德楼N201"))
        assertEquals("明德", CampusMapQueryMatcher.extractCampusBuildingQuery("明德N201"))
        assertEquals("文德", CampusMapQueryMatcher.extractCampusBuildingQuery("文德S302"))
        assertEquals("文德楼", CampusMapQueryMatcher.extractCampusBuildingQuery("文德楼S302"))
        assertEquals("学科1号楼", CampusMapQueryMatcher.extractCampusBuildingQuery("学科1号楼S201"))
        assertEquals("学科一号楼", CampusMapQueryMatcher.extractCampusBuildingQuery("学科一号楼201"))
        assertEquals("气象楼", CampusMapQueryMatcher.extractCampusBuildingQuery("气象楼305"))
        assertEquals("尚贤", CampusMapQueryMatcher.extractCampusBuildingQuery("尚贤A102"))
        assertEquals("北辰楼", CampusMapQueryMatcher.extractCampusBuildingQuery("北辰楼B203"))
        assertEquals("中苑老操场", CampusMapQueryMatcher.extractCampusBuildingQuery("中苑老操场"))
    }

    @Test
    fun matchPoi_resolvesAllNuistClassroomQueriesToExpectedBuildings() {
        val cases = listOf(
            "滨江BN204" to "滨江楼",
            "明德楼N201" to "明德楼",
            "明德N201" to "明德楼",
            "文德S302" to "文德楼",
            "文德楼S302" to "文德楼",
            "学科1号楼S201" to "学科1号楼",
            "学科一号楼201" to "学科1号楼",
            "气象楼305" to "气象楼",
            "尚贤A102" to "尚贤楼",
            "尚贤楼S101" to "尚贤楼",
            "北辰楼B203" to "北辰楼",
            "藕舫楼A201" to "藕舫楼",
            "临江楼101" to "临江楼",
            "中苑老操场" to "中苑老操场",
        )

        cases.forEach { (rawInput, expectedTitle) ->
            val extracted = CampusMapQueryMatcher.extractCampusBuildingQuery(rawInput)
            val fromExtracted = CampusMapQueryMatcher.matchPoi(extracted, samplePois)
            assertNotNull("Expected match for extracted '$extracted' (from '$rawInput')", fromExtracted)
            assertEquals("Wrong match for extracted '$extracted'", expectedTitle, fromExtracted!!.title)

            val fromRaw = CampusMapQueryMatcher.matchPoi(rawInput, samplePois)
            assertNotNull("Expected match for raw '$rawInput'", fromRaw)
            assertEquals("Wrong match for raw '$rawInput'", expectedTitle, fromRaw!!.title)
        }
    }
}
