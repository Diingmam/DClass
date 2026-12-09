package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CourseOccurrenceEngineTest {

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
        PeriodTime(2, 8 * 60 + 45, 9 * 60 + 25),
        PeriodTime(3, 9 * 60 + 30, 10 * 60 + 10)
    )

    private fun course(
        id: String = "c1",
        weeks: Set<Int> = setOf(1),
        day: Int = 1,
        start: Int = 1,
        end: Int = 2
    ) = CourseSlot(
        id = id,
        name = "诊断学",
        weeks = weeks,
        dayOfWeek = day,
        startPeriod = start,
        endPeriod = end,
        location = "302",
        teacher = "李",
        color = "5B8DEF",
        createdAt = 1L
    )

    @Test
    fun `单双周课程只在实际周次产生实例`() {
        val odd = course(id = "odd", weeks = setOf(1, 3))
        val even = course(id = "even", weeks = setOf(2, 4))

        assertEquals(listOf("odd"), CourseOccurrenceEngine
            .occurrencesOn(listOf(odd, even), periods, semester, monday)
            .map { it.course.id })
        assertEquals(listOf("even"), CourseOccurrenceEngine
            .occurrencesOn(listOf(odd, even), periods, semester, monday.plusWeeks(1))
            .map { it.course.id })
    }

    @Test
    fun `课程实例使用作息表的真实开始结束分钟`() {
        val occurrence = CourseOccurrenceEngine
            .occurrencesOn(listOf(course()), periods, semester, monday)
            .single()
        assertEquals(8 * 60, occurrence.startMinute)
        assertEquals(9 * 60 + 25, occurrence.endMinute)
        assertEquals("2026-12-07T08:00", occurrence.start.toString())
    }

    @Test
    fun `没有对应作息节次时不产生可提醒实例`() {
        val occurrences = CourseOccurrenceEngine.occurrencesOn(
            listOf(course(start = 9, end = 9)), periods, semester, monday
        )
        assertTrue(occurrences.isEmpty())
    }

    @Test
    fun `学期范围外的日期不产生实例`() {
        assertTrue(CourseOccurrenceEngine
            .occurrencesOn(listOf(course()), periods, semester, monday.minusDays(1))
            .isEmpty())
        assertTrue(CourseOccurrenceEngine
            .occurrencesOn(listOf(course()), periods, semester, monday.plusWeeks(20))
            .isEmpty())
    }
}

class ReminderVerifierTest {

    private val monday = LocalDate.of(2026, 12, 7)
    private val zone = ZoneId.of("Asia/Shanghai")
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
        startPeriod = 1,
        endPeriod = 2,
        location = "302",
        teacher = "李",
        color = "5B8DEF",
        createdAt = 1L
    )
    private val trigger = monday.atTime(7, 30).atZone(zone).toInstant().toEpochMilli()
    private val item = ReminderInstance(
        courseId = "c1",
        courseName = "诊断学",
        location = "302",
        dateEpochDay = monday.toEpochDay(),
        startPeriod = 1,
        endPeriod = 2,
        startMinute = 8 * 60,
        endMinute = 9 * 60 + 25,
        triggerAtMillis = trigger,
        leadMinutes = 30
    )

    @Test
    fun `当前数据仍然匹配时保留提醒并使用最新文案`() {
        val current = ReminderVerifier.resolve(
            item, listOf(course), periods, semester,
            currentLeadMinutes = 30,
            nowMillis = trigger + 5_000L,
            zone = zone
        )
        assertNotNull(current)
        assertEquals("诊断学", current!!.courseName)
        assertEquals("302", current.location)
    }

    @Test
    fun `课程被删除后旧闹钟不弹`() {
        assertNull(ReminderVerifier.resolve(
            item, emptyList(), periods, semester,
            currentLeadMinutes = 30,
            nowMillis = trigger,
            zone = zone
        ))
    }

    @Test
    fun `课程节次时间改掉后旧闹钟不弹`() {
        val moved = periods.map { if (it.index == 1) it.copy(startMinute = 10 * 60) else it }
        assertNull(ReminderVerifier.resolve(
            item, listOf(course), moved, semester,
            currentLeadMinutes = 30,
            nowMillis = trigger,
            zone = zone
        ))
    }

    @Test
    fun `提前分钟数改掉后旧闹钟不弹`() {
        assertNull(ReminderVerifier.resolve(
            item, listOf(course), periods, semester,
            currentLeadMinutes = 0,
            nowMillis = trigger,
            zone = zone
        ))
    }

    @Test
    fun `明显过期的闹钟不弹`() {
        assertNull(ReminderVerifier.resolve(
            item, listOf(course), periods, semester,
            currentLeadMinutes = 30,
            nowMillis = trigger + ReminderVerifier.TOLERANCE_MILLIS + 1,
            zone = zone
        ))
    }
}
