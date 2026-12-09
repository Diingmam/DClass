package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WidgetPlanTest {

    private val monday = LocalDate.of(2026, 12, 7) // 周一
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
        PeriodTime(3, 9 * 60 + 30, 10 * 60 + 10),
        PeriodTime(6, 15 * 60, 15 * 60 + 40)
    )

    private fun course(
        name: String,
        day: Int,
        start: Int,
        end: Int,
        weeks: Set<Int> = setOf(1),
        location: String = "综合楼302",
        teacher: String = "苏"
    ) = CourseSlot(
        id = name,
        name = name,
        weeks = weeks,
        dayOfWeek = day,
        startPeriod = start,
        endPeriod = end,
        location = location,
        teacher = teacher,
        color = "5B8DEF",
        createdAt = 1L
    )

    @Test
    fun `今天还有课没上完时显示今天`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("诊断学", 1, 1, 2)),
            periods,
            semester,
            monday,
            nowMinuteOfDay = 8 * 60
        )
        assertEquals("今日周一，共有 1 门课要上", plan.title)
        assertEquals(1, plan.rows.size)
        assertFalse(plan.empty)
    }

    @Test
    fun `今天的课上完后立即显示明天的课`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("诊断学", 1, 1, 2), course("英语", 2, 3, 3)),
            periods,
            semester,
            monday,
            nowMinuteOfDay = 12 * 60
        )
        assertEquals("明日周二，共有 1 门课要上", plan.title)
        assertTrue(plan.subtitle.contains("今日课程已结束"))
        assertEquals(1, plan.rows.size)
        assertEquals("英语", plan.rows.first().title)
        assertEquals(monday.plusDays(1).toEpochDay(), plan.rows.first().dateEpochDay)
        assertFalse(plan.empty)
    }

    @Test
    fun `今天的课上完后明天没课仍显示今日课程已结束`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("诊断学", 1, 1, 2)),
            periods,
            semester,
            monday,
            nowMinuteOfDay = 12 * 60
        )
        assertEquals("今日课程已结束", plan.title)
        assertTrue(plan.rows.isEmpty())
        assertTrue(plan.empty)
        assertTrue(plan.emptyText.contains("明天没有课"))
    }

    @Test
    fun `跨天后同一批课从明日变成今日`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("英语", 2, 3, 3)),
            periods,
            semester,
            monday.plusDays(1),
            nowMinuteOfDay = 9 * 60
        )
        assertEquals("今日周二，共有 1 门课要上", plan.title)
        assertEquals("12.8 / 第1周", plan.subtitle)
        assertEquals(1, plan.rows.size)
        assertEquals("英语", plan.rows.first().title)
    }

    @Test
    fun `今天没课显示今日无课而不是明天的课`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("英语", 2, 1, 2)),
            periods,
            semester,
            monday,
            nowMinuteOfDay = 9 * 60
        )
        assertEquals("今日周一没有课", plan.title)
        assertTrue(plan.rows.isEmpty())
        assertTrue(plan.empty)
    }

    @Test
    fun `今明都没课标记为空`() {
        val plan = WidgetPlanBuilder.build(emptyList(), periods, semester, monday, 9 * 60)
        assertTrue(plan.empty)
        assertTrue(plan.rows.isEmpty())
        assertTrue(plan.title.contains("没有课"))
    }

    @Test
    fun `不再显示上课倒计时`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("诊断学", 1, 2, 3)),
            periods,
            semester,
            monday,
            nowMinuteOfDay = 8 * 60 + 5
        )
        assertFalse(plan.warn)
        assertEquals("12.7 / 第1周", plan.subtitle)
        assertFalse(plan.subtitle.contains("还有"))
    }

    @Test
    fun `离上课还早时第一行是下一节`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("诊断学", 1, 1, 2)),
            periods,
            semester,
            monday,
            nowMinuteOfDay = 6 * 60
        )
        assertFalse(plan.warn)
        assertEquals("12.7 / 第1周", plan.subtitle)
        assertTrue(plan.rows.first().subtitle.startsWith("下一节 · "))
    }

    @Test
    fun `按上午下午分段`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("诊断学", 1, 1, 2), course("体育", 1, 6, 6)),
            periods,
            semester,
            monday,
            nowMinuteOfDay = 0
        )
        assertEquals("上午", plan.rows[0].section)
        assertEquals("下午", plan.rows[1].section)
    }

    @Test
    fun `副标题是时间段加地点`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("诊断学", 1, 1, 2)),
            periods,
            semester,
            monday,
            nowMinuteOfDay = -1
        )
        assertEquals("08:00 - 09:25 · 综合楼302 苏", plan.rows.first().subtitle)
    }

    @Test
    fun `节数按实际节次累加`() {
        assertEquals(4, WidgetPlanBuilder.lessonCount(listOf(course("A", 1, 1, 2), course("B", 1, 5, 6))))
    }

    @Test
    fun `上课开始后当前行标记正在上`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("诊断学", 1, 1, 2), course("英语", 1, 3, 3)),
            periods,
            semester,
            monday,
            nowMinuteOfDay = 8 * 60 + 10
        )
        assertTrue(plan.rows.first().subtitle.startsWith("正在上 · "))
        assertFalse(plan.rows.first().subtitle.contains("下一节"))
    }

    @Test
    fun `下课后切换到下一节`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("诊断学", 1, 1, 2), course("英语", 1, 3, 3)),
            periods,
            semester,
            monday,
            nowMinuteOfDay = 9 * 60 + 26
        )
        assertEquals(1, plan.rows.size)
        assertEquals("英语", plan.rows.first().title)
        assertTrue(plan.rows.first().subtitle.startsWith("下一节 · "))
    }

    @Test
    fun `正在上课时状态会显示在行副标题`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("诊断学", 1, 1, 2)),
            periods,
            semester,
            monday,
            nowMinuteOfDay = 8 * 60 + 10
        )
        assertFalse(plan.warn)
        assertTrue(plan.rows.first().subtitle.startsWith("正在上 · "))
    }

    @Test
    fun `不在本周周次的课程不显示`() {
        val plan = WidgetPlanBuilder.build(
            listOf(course("旧课", 1, 1, 2, weeks = setOf(8))),
            periods,
            semester,
            monday,
            8 * 60
        )
        assertTrue(plan.empty)
        assertEquals("今日周一没有课", plan.title)
    }
}
