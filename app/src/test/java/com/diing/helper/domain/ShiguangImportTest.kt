package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShiguangImportTest {

    @Test
    fun `拾光协议消息能解析出动作和回调`() {
        val msg = ShiguangImport.json.decodeFromString<ShiguangImport.Message>(
            """{"action":"saveImportedCourses","callbackId":"cb_1","payload":"{\"coursesJsonString\":\"[]\"}"}"""
        )
        assertEquals("saveImportedCourses", msg.action)
        assertEquals("cb_1", msg.callbackId)
        assertTrue(msg.payload!!.contains("coursesJsonString"))
    }

    @Test
    fun `正方 kbList 映射成课程`() {
        val json = """
            [
              {"name":"中西医结合骨伤科学（理论）","teacher":"车宇,易进","position":"明秀校区 时珍506",
               "day":2,"startSection":1,"endSection":3,
               "weeks":[1,2,3,4,5,11,12,13,14,15,16,17]}
            ]
        """.trimIndent()
        val result = ShiguangImport.parseCourses(json)
        assertEquals(1, result.courses.size)
        assertEquals(0, result.skipped)
        val c = result.courses.single()
        assertEquals("中西医结合骨伤科学（理论）", c.name)
        assertEquals(2, c.dayOfWeek)
        assertEquals(1, c.startPeriod)
        assertEquals(3, c.endPeriod)
        assertEquals(12, c.weeks.size)
        assertEquals("明秀校区 时珍506", c.location)
        assertEquals("车宇,易进", c.teacher)
    }

    @Test
    fun `无节次的自定义时间课和坏数据会被跳过`() {
        val json = """
            [
              {"name":"网课","day":1,"weeks":[1,2],"isCustomTime":true,"customStartTime":"08:00"},
              {"name":"坏星期","day":0,"startSection":1,"endSection":2,"weeks":[1]},
              {"name":"坏周次","day":3,"startSection":1,"endSection":2,"weeks":[]},
              {"name":"正常","day":4,"startSection":5,"endSection":6,"weeks":[3,9]}
            ]
        """.trimIndent()
        val result = ShiguangImport.parseCourses(json)
        assertEquals(1, result.courses.size)
        assertEquals("正常", result.courses.single().name)
        assertEquals(3, result.skipped)
    }

    @Test
    fun `周次越界会被裁掉并去重`() {
        val json = """[{"name":"A","day":1,"startSection":1,"endSection":2,"weeks":[0,1,1,2,31]}]"""
        val c = ShiguangImport.parseCourses(json).courses.single()
        assertEquals(setOf(1, 2), c.weeks)
    }

    @Test
    fun `课表配置解析开学日期与总周数`() {
        val patch = ShiguangImport.parseConfig(
            """{"semesterStartDate":"2025-09-01","semesterTotalWeeks":18}"""
        )
        assertEquals(18, patch!!.totalWeeks)
        assertEquals(java.time.LocalDate.parse("2025-09-01").toEpochDay(), patch.firstWeekStartEpochDay)
    }

    @Test
    fun `带时间的开学日期也能解析`() {
        val patch = ShiguangImport.parseConfig(
            """{"semesterStartDate":"2025-09-01T00:00:00","semesterTotalWeeks":18}"""
        )
        assertEquals(java.time.LocalDate.parse("2025-09-01").toEpochDay(), patch!!.firstWeekStartEpochDay)
    }

    @Test
    fun `同名同起点但不同结束节次的课不会被误去重`() {
        val json = """
            [
              {"name":"A","day":1,"startSection":1,"endSection":2,"weeks":[1,2]},
              {"name":"A","day":1,"startSection":1,"endSection":4,"weeks":[1,2]}
            ]
        """.trimIndent()
        assertEquals(2, ShiguangImport.parseCourses(json).courses.size)
    }

    @Test
    fun `坏日期只保留总周数`() {
        val patch = ShiguangImport.parseConfig(
            """{"semesterStartDate":"九月一号","semesterTotalWeeks":20}"""
        )
        assertEquals(20, patch!!.totalWeeks)
        assertNull(patch.firstWeekStartEpochDay)
    }

    @Test
    fun `作息时间解析为分钟并过滤坏数据`() {
        val slots = ShiguangImport.parseTimeSlots(
            """[
              {"number":1,"startTime":"08:00","endTime":"08:45"},
              {"number":2,"startTime":"08:50","endTime":"09:35"},
              {"number":3,"startTime":"9:99","endTime":"10:00"},
              {"number":0,"startTime":"07:00","endTime":"07:40"}
            ]"""
        )
        assertEquals(listOf(1, 2), slots.map { it.index })
        assertEquals(480, slots[0].startMinute)
        assertEquals(525, slots[0].endMinute)
    }

    @Test
    fun `空课程 JSON 不崩溃`() {
        assertTrue(ShiguangImport.parseCourses("[]").courses.isEmpty())
        assertTrue(ShiguangImport.parseCourses("not json").courses.isEmpty())
    }
}
