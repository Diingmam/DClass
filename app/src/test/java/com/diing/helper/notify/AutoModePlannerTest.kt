package com.diing.helper.notify

import com.diing.helper.domain.CourseSlot
import com.diing.helper.domain.PeriodTime
import com.diing.helper.domain.Semester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class AutoModePlannerTest {

    private val monday = LocalDate.of(2026, 12, 7)
    private val semester = Semester(
        firstWeekStartEpochDay = monday.toEpochDay(),
        totalWeeks = 20,
        cellHeightDp = 56,
        manualCurrentWeek = null,
        configured = true
    )
    private val periods = listOf(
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

    @Test
    fun `找到最近一次上课开始和结束`() {
        val result = AutoModePlanner.next(
            listOf(course), periods, semester,
            LocalDateTime.of(2026, 12, 7, 6, 0)
        )
        assertEquals(LocalDateTime.of(2026, 12, 7, 8, 45), result.nextStart)
        assertEquals(LocalDateTime.of(2026, 12, 7, 9, 25), result.nextEnd)
    }

    @Test
    fun `正在上课时下一个开始为空且结束是本节课下课`() {
        val result = AutoModePlanner.next(
            listOf(course), periods, semester,
            LocalDateTime.of(2026, 12, 7, 8, 50)
        )
        assertNull(result.nextStart)
        assertEquals(LocalDateTime.of(2026, 12, 7, 9, 25), result.nextEnd)
    }

    @Test
    fun `不在本周的课程不参与调度`() {
        val result = AutoModePlanner.next(
            listOf(course.copy(weeks = setOf(8))), periods, semester,
            LocalDateTime.of(2026, 12, 7, 6, 0)
        )
        assertNull(result.nextStart)
        assertNull(result.nextEnd)
    }
}
