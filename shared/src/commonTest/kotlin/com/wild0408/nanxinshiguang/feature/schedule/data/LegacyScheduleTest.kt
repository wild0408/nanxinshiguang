package com.wild0408.nanxinshiguang.feature.schedule.data

import kotlin.test.Test
import kotlin.test.assertEquals

class LegacyScheduleTest {
    @Test
    fun removeOnlyUneditedExamples() {
        val original = ScheduleCourseItem("seed_c1", "大气物理学", "张教授", "气象楼 302", 1, 1, 2, colorInt = 0, weeks = (1..16).toList())
        val edited = original.copy(name = "自定义课程")
        val imported = original.copy(id = "my_course")
        assertEquals(listOf(edited, imported), listOf(original, edited, imported).withoutLegacyExamples())
    }
}
