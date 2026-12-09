package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class WidgetRefreshPlannerTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val monday = LocalDate.of(2026, 12, 7)
    private val semester = Semester(
        firstWeekStartEpochDay = monday.toEpochDay(),
        totalWeeks = 20,
        cellHeightDp = 56,
        manualCurrentWeek = null,
        configured = true
    )
    private val periods = listOf(
        PeriodTime(1, 8 * 60, 8 * 60 + 40),
        PeriodTime(2, 8 * 60 + 45, 9 * 60 + 25)
    )
    private val course = CourseSlot(
        id = "c1",
        name = "诊断学",
        weeks = setOf(1),
        dayOfWeek = 1,
        startPeriod = 2,
        endPeriod = 2,
        location = "",
        teacher = "",
        color = "5B8DEF",
        createdAt = 1L
    )

    private fun at(hour: Int, minute: Int, second: Int = 0): ZonedDateTime =
        ZonedDateTime.of(monday, java.time.LocalTime.of(hour, minute, second), zone)

    @Test
    fun `上课前返回课程开始边界`() {
        val next = WidgetRefreshPlanner.nextCourseBoundary(
            listOf(course), periods, semester, at(8, 5), horizonDays = 0
        )
        requireNotNull(next)
        assertEquals(WidgetBoundaryKind.COURSE_START, next.kind)
        assertEquals(8, next.at.hour)
        assertEquals(45, next.at.minute)
        assertEquals("c1", next.courseId)
    }

    @Test
    fun `正在上课时返回课程结束边界`() {
        val next = WidgetRefreshPlanner.nextCourseBoundary(
            listOf(course), periods, semester, at(8, 50), horizonDays = 0
        )
        requireNotNull(next)
        assertEquals(WidgetBoundaryKind.COURSE_END, next.kind)
        assertEquals(9, next.at.hour)
        assertEquals(25, next.at.minute)
    }

    @Test
    fun `最后一节结束后当天没有更多边界`() {
        val next = WidgetRefreshPlanner.nextCourseBoundary(
            listOf(course), periods, semester, at(12, 0), horizonDays = 0
        )
        assertNull(next)
    }

    @Test
    fun `不在本周周次时没有课程边界`() {
        val next = WidgetRefreshPlanner.nextCourseBoundary(
            listOf(course.copy(weeks = setOf(8))),
            periods,
            semester,
            at(8, 5),
            horizonDays = 0
        )
        assertNull(next)
    }

    @Test
    fun `边界严格晚于当前时刻`() {
        val next = WidgetRefreshPlanner.nextCourseBoundary(
            listOf(course), periods, semester, at(8, 45), horizonDays = 0
        )
        requireNotNull(next)
        assertEquals(WidgetBoundaryKind.COURSE_END, next.kind)
        assertTrue(next.at.isAfter(at(8, 45)))
    }

    @Test
    fun `午夜边界是下一天零点`() {
        val midnight = WidgetRefreshPlanner.nextMidnight(at(23, 50))
        assertEquals(WidgetBoundaryKind.MIDNIGHT, midnight.kind)
        assertEquals(monday.plusDays(1), midnight.at.toLocalDate())
        assertEquals(0, midnight.at.hour)
        assertEquals(0, midnight.at.minute)
    }

    @Test
    fun `低频兜底是六小时后`() {
        val fallback = WidgetRefreshPlanner.fallback(at(10, 0))
        assertEquals(WidgetBoundaryKind.FALLBACK, fallback.kind)
        assertEquals(16, fallback.at.hour)
        assertEquals(0, fallback.at.minute)
    }
}
