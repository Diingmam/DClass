package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CourseEditingTest {

    private fun course(weeks: Set<Int>) = CourseSlot(
        id = "c1",
        name = "诊断学",
        weeks = weeks,
        dayOfWeek = 1,
        startPeriod = 1,
        endPeriod = 3,
        location = "综合楼302",
        teacher = "苏",
        color = "5B8DEF",
        createdAt = 1L
    )

    @Test
    fun `只删某一周其余周保留`() {
        val updated = CourseEditing.removeWeek(course(setOf(1, 2, 3, 4)), 2)
        assertEquals(setOf(1, 3, 4), updated?.weeks)
        assertEquals("诊断学", updated?.name)
    }

    @Test
    fun `删到没有周时返回null表示整门课删除`() {
        assertNull(CourseEditing.removeWeek(course(setOf(5)), 5))
    }

    @Test
    fun `删一个本来就没有的周不会改变课程`() {
        val origin = course(setOf(1, 2))
        val updated = CourseEditing.removeWeek(origin, 9)
        assertEquals(origin, updated)
    }

    @Test
    fun `把今天定为第九周后今天确实落在第九周`() {
        val today = LocalDate.of(2026, 12, 5) // 周六
        val start = CourseEditing.reanchorStart(today, 9)
        assertEquals(java.time.DayOfWeek.MONDAY, start.dayOfWeek)
        assertEquals(9, WeekCalculator.weekOf(today, start))
    }

    @Test
    fun `定为第一周时起点就是本周周一`() {
        val today = LocalDate.of(2026, 12, 5)
        val start = CourseEditing.reanchorStart(today, 1)
        assertEquals(1, WeekCalculator.weekOf(today, start))
        assertEquals(java.time.DayOfWeek.MONDAY, start.dayOfWeek)
        val offset = java.time.temporal.ChronoUnit.DAYS.between(start, today).toInt()
        assertTrue(offset in 0..6)
    }

    @Test
    fun `周数小于1时按第一周处理`() {
        val today = LocalDate.of(2026, 12, 5)
        val start = CourseEditing.reanchorStart(today, 0)
        assertEquals(1, WeekCalculator.weekOf(today, start))
        assertTrue(start.isBefore(today))
    }
}
