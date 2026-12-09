package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderPlannerLeadTest {

    private val monday = LocalDate.of(2026, 12, 7)
    private val semester = Semester(
        firstWeekStartEpochDay = monday.toEpochDay(),
        totalWeeks = 20,
        cellHeightDp = 56,
        manualCurrentWeek = null,
        configured = true
    )
    private val periods = listOf(PeriodTime(1, 8 * 60, 8 * 60 + 40))
    private val course = CourseSlot(
        id = "c1",
        name = "诊断学",
        weeks = setOf(1),
        dayOfWeek = 1,
        startPeriod = 1,
        endPeriod = 1,
        location = "302",
        teacher = "",
        color = "5B8DEF",
        createdAt = 1L
    )
    private val now = ZonedDateTime.of(2026, 12, 7, 6, 0, 0, 0, ZoneId.of("Asia/Shanghai"))

    @Test
    fun `提前分钟数按设置计算`() {
        val plan = ReminderPlanner.plan(
            listOf(course), periods, semester, now, leadMinutes = 15
        )
        assertEquals(1, plan.size)
        val trigger = java.time.Instant.ofEpochMilli(plan.single().triggerAtMillis)
            .atZone(ZoneId.of("Asia/Shanghai"))
        assertEquals(7, trigger.hour)
        assertEquals(45, trigger.minute)
        assertEquals(15, plan.single().leadMinutes)
    }

    @Test
    fun `提前零分钟在正点触发`() {
        val plan = ReminderPlanner.plan(
            listOf(course), periods, semester, now, leadMinutes = 0
        )
        val trigger = java.time.Instant.ofEpochMilli(plan.single().triggerAtMillis)
            .atZone(ZoneId.of("Asia/Shanghai"))
        assertEquals(8, trigger.hour)
        assertEquals(0, trigger.minute)
    }

    @Test
    fun `提前时间超过范围会被夹到 60 分钟`() {
        val plan = ReminderPlanner.plan(
            listOf(course), periods, semester, now, leadMinutes = 90
        )
        val trigger = java.time.Instant.ofEpochMilli(plan.single().triggerAtMillis)
            .atZone(ZoneId.of("Asia/Shanghai"))
        assertEquals(7, trigger.hour)
        assertEquals(0, trigger.minute)
    }
}
