package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class WeekCalculatorTest {

    private val monday = LocalDate.of(2026, 3, 2) // 周一
    private val semester = Semester(
        firstWeekStartEpochDay = monday.toEpochDay(),
        totalWeeks = 20,
        cellHeightDp = 56,
        manualCurrentWeek = null,
        configured = true
    )

    @Test
    fun `开学当天是第1周`() {
        assertEquals(1, WeekCalculator.weekOf(monday, monday))
    }

    @Test
    fun `同周周日仍是第1周`() {
        assertEquals(1, WeekCalculator.weekOf(monday.plusDays(6), monday))
    }

    @Test
    fun `下一个周一是第2周`() {
        assertEquals(2, WeekCalculator.weekOf(monday.plusDays(7), monday))
    }

    @Test
    fun `开学之前返回0`() {
        assertEquals(0, WeekCalculator.weekOf(monday.minusDays(1), monday))
    }

    @Test
    fun `跨年也能正确计算周次`() {
        val start = LocalDate.of(2025, 12, 22)
        val target = LocalDate.of(2026, 1, 5)
        assertEquals(3, WeekCalculator.weekOf(target, start))
    }

    @Test
    fun `一周七天从周一开始`() {
        val dates = WeekCalculator.datesOfWeek(3, monday)
        assertEquals(7, dates.size)
        assertEquals(monday.plusDays(14), dates.first())
        assertEquals(DayOfWeek.MONDAY, dates.first().dayOfWeek)
        assertEquals(monday.plusDays(20), dates.last())
    }

    @Test
    fun `手动周次优先于日期推算`() {
        val manual = semester.copy(manualCurrentWeek = 5)
        assertEquals(5, WeekCalculator.effectiveWeek(monday, manual))
    }

    @Test
    fun `手动周次会被夹在学期范围内`() {
        val manual = semester.copy(manualCurrentWeek = 99)
        assertEquals(20, WeekCalculator.effectiveWeek(monday, manual))
    }

    @Test
    fun `自动周次不会超过总周数`() {
        val late = monday.plusWeeks(30)
        assertEquals(20, WeekCalculator.effectiveWeek(late, semester))
    }

    @Test
    fun `日期显示成月斜杠日`() {
        assertEquals("3/2", WeekCalculator.dateLabel(LocalDate.of(2026, 3, 2)))
    }

    @Test
    fun `周几显示为汉字`() {
        assertEquals("一", WeekCalculator.dayLabel(1))
        assertEquals("日", WeekCalculator.dayLabel(7))
        assertEquals("周日", WeekCalculator.dayLabelWithWeek(7))
    }
}

class ConflictResolverTest {

    private fun course(
        id: String,
        name: String,
        day: Int,
        start: Int,
        end: Int,
        weeks: Set<Int> = (1..16).toSet(),
        createdAt: Long = 1L
    ) = CourseSlot(
        id = id,
        name = name,
        weeks = weeks,
        dayOfWeek = day,
        startPeriod = start,
        endPeriod = end,
        location = "",
        teacher = "",
        color = "5B8DEF",
        createdAt = createdAt
    )

    @Test
    fun `相邻不重叠的两门课不算冲突`() {
        val list = listOf(course("a", "内科", 1, 1, 2), course("b", "外科", 1, 3, 4))
        val clusters = ConflictResolver.clustersForDay(list, 1, 1)
        assertEquals(2, clusters.size)
        assertFalse(clusters[0].hasConflict)
    }

    @Test
    fun `区间重叠会合并成一组`() {
        val list = listOf(course("a", "内科", 1, 3, 4), course("b", "外科", 1, 4, 5))
        val clusters = ConflictResolver.clustersForDay(list, 1, 1)
        assertEquals(1, clusters.size)
        assertTrue(clusters[0].hasConflict)
        assertEquals(3, clusters[0].startPeriod)
        assertEquals(5, clusters[0].endPeriod)
    }

    @Test
    fun `三重冲突也能合并`() {
        val list = listOf(
            course("a", "A", 2, 1, 2),
            course("b", "B", 2, 2, 3),
            course("c", "C", 2, 3, 4)
        )
        assertEquals(1, ConflictResolver.clustersForDay(list, 2, 1).size)
    }

    @Test
    fun `不在本周的课程不参与显示`() {
        val list = listOf(course("a", "内科", 1, 1, 2, weeks = setOf(1, 2)))
        assertTrue(ConflictResolver.clustersForDay(list, 1, 3).isEmpty())
        assertEquals(1, ConflictResolver.clustersForDay(list, 1, 2).size)
    }

    @Test
    fun `优先显示用户指定过的课程`() {
        val a = course("a", "内科", 1, 1, 2, createdAt = 1)
        val b = course("b", "外科", 1, 1, 2, createdAt = 2)
        val cluster = ConflictResolver.clustersForDay(listOf(a, b), 1, 1).first()
        assertEquals("b", ConflictResolver.displayed(cluster, "b").id)
    }

    @Test
    fun `没有指定时显示最早创建的课程`() {
        val a = course("a", "内科", 1, 1, 2, createdAt = 10)
        val b = course("b", "外科", 1, 1, 2, createdAt = 5)
        val cluster = ConflictResolver.clustersForDay(listOf(a, b), 1, 1).first()
        assertEquals("b", ConflictResolver.displayed(cluster, null).id)
    }

    @Test
    fun `指定课程在本周没有课时回退到默认`() {
        val a = course("a", "内科", 1, 1, 2, weeks = setOf(1), createdAt = 1)
        val b = course("b", "外科", 1, 1, 2, weeks = setOf(2), createdAt = 2)
        val cluster = ConflictResolver.clustersForDay(listOf(a, b), 1, 1).first()
        assertEquals("a", ConflictResolver.displayed(cluster, "b").id)
    }

    @Test
    fun `hasConflict 能识别冲突`() {
        val list = listOf(course("a", "内科", 1, 1, 2), course("b", "外科", 1, 2, 3))
        assertTrue(ConflictResolver.hasConflict(list, 1, 1))
        assertFalse(ConflictResolver.hasConflict(list, 3, 1))
    }
}

class PeriodRenumberTest {

    private fun periods(count: Int = 12) = (1..count).map {
        PeriodTime(it, 8 * 60 + (it - 1) * 45, 8 * 60 + (it - 1) * 45 + 40)
    }

    private fun course(id: String, start: Int, end: Int) = CourseSlot(
        id = id,
        name = id,
        weeks = (1..16).toSet(),
        dayOfWeek = 1,
        startPeriod = start,
        endPeriod = end,
        location = "",
        teacher = "",
        color = "5B8DEF",
        createdAt = 0
    )

    @Test
    fun `删除中间一节后节次重新编号`() {
        val result = PeriodRenumber.delete(periods(), emptyList(), 3)
        assertEquals(11, result.periods.size)
        assertEquals(1, result.periods.first().index)
        assertEquals(11, result.periods.last().index)
    }

    @Test
    fun `删除后其后的课程整体前移`() {
        val result = PeriodRenumber.delete(periods(), listOf(course("a", 5, 6)), 3)
        assertEquals(4, result.courses.first().startPeriod)
        assertEquals(5, result.courses.first().endPeriod)
    }

    @Test
    fun `课程起始节正好是被删的节时仍保留剩余节次`() {
        val result = PeriodRenumber.delete(periods(), listOf(course("a", 3, 4)), 3)
        assertEquals(1, result.courses.size)
        assertEquals(3, result.courses.first().startPeriod)
        assertEquals(3, result.courses.first().endPeriod)
    }

    @Test
    fun `只占一节且正好被删的课程会被单独返回`() {
        val result = PeriodRenumber.delete(periods(), listOf(course("a", 3, 3)), 3)
        assertTrue(result.courses.isEmpty())
        assertEquals(1, result.dropped.size)
        assertEquals("a", result.dropped.first().id)
    }

    @Test
    fun `删除最后一节不影响前面的课程`() {
        val result = PeriodRenumber.delete(periods(), listOf(course("a", 1, 2)), 12)
        assertEquals(11, result.periods.size)
        assertEquals(1, result.courses.first().startPeriod)
        assertEquals(2, result.courses.first().endPeriod)
    }

    @Test
    fun `追加一节时序号自动接在末尾`() {
        val result = PeriodRenumber.append(periods(), 22 * 60, 22 * 60 + 40)
        assertEquals(13, result.size)
        assertEquals(13, result.last().index)
    }

    @Test
    fun `修改某一节时间只影响该节`() {
        val result = PeriodRenumber.updateTime(periods(), 2, 9 * 60, 9 * 60 + 30)
        assertEquals(9 * 60, result.first { it.index == 2 }.startMinute)
        assertEquals(8 * 60, result.first { it.index == 1 }.startMinute)
    }

    @Test
    fun `默认 12 节与需求一致`() {
        val list = PeriodRenumber.defaultPeriods()
        assertEquals(12, list.size)
        assertEquals("08:00", list.first().startText)
        assertEquals("21:40", list.last().endText)
        assertEquals("17:20", list.first { it.index == 9 }.startText)
    }
}

class ReminderPlannerTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val monday = LocalDate.of(2026, 3, 2)
    private val semester = Semester(
        firstWeekStartEpochDay = monday.toEpochDay(),
        totalWeeks = 20,
        cellHeightDp = 56,
        manualCurrentWeek = null,
        configured = true
    )
    private val periods = PeriodRenumber.defaultPeriods()

    private fun course(weeks: Set<Int> = setOf(1), day: Int = 1) = CourseSlot(
        id = "c1",
        name = "诊断学",
        weeks = weeks,
        dayOfWeek = day,
        startPeriod = 1,
        endPeriod = 2,
        location = "教学楼302",
        teacher = "李老师",
        color = "5B8DEF",
        createdAt = 0
    )

    @Test
    fun `提前30分钟生成提醒`() {
        val now = monday.atTime(7, 0).atZone(zone)
        val plan = ReminderPlanner.plan(listOf(course()), periods, semester, now)
        assertEquals(1, plan.size)
        val expected = monday.atTime(7, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected, plan.first().triggerAtMillis)
        assertEquals("诊断学", plan.first().courseName)
    }

    @Test
    fun `已经过了提醒时间就不再安排`() {
        val now = monday.atTime(7, 40).atZone(zone)
        val plan = ReminderPlanner.plan(listOf(course()), periods, semester, now)
        assertTrue(plan.isEmpty())
    }

    @Test
    fun `不在开课周次内不提醒`() {
        val now = monday.minusWeeks(1).atTime(7, 0).atZone(zone)
        val plan = ReminderPlanner.plan(listOf(course(weeks = setOf(2))), periods, semester, now)
        assertTrue(plan.isEmpty())
    }

    @Test
    fun `整周课程会生成多条并按时间排序`() {
        val now = monday.atTime(7, 0).atZone(zone)
        val courses = listOf(course(weeks = (1..2).toSet(), day = 1), course(weeks = (1..2).toSet(), day = 2))
        val plan = ReminderPlanner.plan(courses, periods, semester, now, horizonDays = 14)
        assertEquals(4, plan.size)
        assertEquals(plan.sortedBy { it.triggerAtMillis }, plan)
    }

    @Test
    fun `超过总周数的日期不提醒`() {
        val now = monday.plusWeeks(25).atTime(7, 0).atZone(zone)
        val plan = ReminderPlanner.plan(listOf(course(weeks = (1..30).toSet())), periods, semester, now)
        assertTrue(plan.isEmpty())
    }

    @Test
    fun `用自定义时间表时按该节开始时间计算`() {
        val custom = PeriodRenumber.updateTime(periods, 1, 10 * 60, 10 * 60 + 40)
        val now = monday.atTime(9, 0).atZone(zone)
        val plan = ReminderPlanner.plan(listOf(course()), custom, semester, now)
        assertEquals(monday.atTime(9, 30).atZone(zone).toInstant().toEpochMilli(), plan.first().triggerAtMillis)
    }
}

class CourseImportTest {

    private fun existing(name: String, weeks: Set<Int> = setOf(1, 2), day: Int = 1, start: Int = 1, end: Int = 2) =
        CourseSlot("e1", name, weeks, day, start, end, "", "", "5B8DEF", 0)

    private fun incoming(name: String, weeks: Set<Int> = setOf(1, 2), day: Int = 1, start: Int = 1, end: Int = 2) =
        ImportedCourse(name, weeks, day, start, end)

    @Test
    fun `完全相同的课程不会重复导入`() {
        val result = CourseImport.merge(
            existing = listOf(existing("诊断学")),
            incoming = listOf(incoming("诊断学")),
            colors = listOf("5B8DEF"),
            idGen = { "new" },
            now = 0
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun `周次不同视为不同课程`() {
        val result = CourseImport.merge(
            existing = listOf(existing("诊断学", weeks = setOf(1, 2))),
            incoming = listOf(incoming("诊断学", weeks = setOf(3, 4))),
            colors = listOf("5B8DEF"),
            idGen = { "new" },
            now = 0
        )
        assertEquals(1, result.size)
    }

    @Test
    fun `非法数据会被过滤`() {
        val result = CourseImport.merge(
            existing = emptyList(),
            incoming = listOf(
                incoming("", weeks = setOf(1)),
                incoming("无周次", weeks = emptySet()),
                incoming("星期越界", day = 8),
                incoming("节次非法", start = 5, end = 3),
                incoming("正常课程")
            ),
            colors = listOf("5B8DEF", "4FB8A8"),
            idGen = { "new" },
            now = 0
        )
        assertEquals(1, result.size)
        assertEquals("正常课程", result.first().name)
    }

    @Test
    fun `导入课程按顺序分配颜色`() {
        val result = CourseImport.merge(
            existing = emptyList(),
            incoming = listOf(incoming("A"), incoming("B"), incoming("C")),
            colors = listOf("c1", "c2"),
            idGen = { "id" },
            now = 0
        )
        assertEquals(listOf("c1", "c2", "c1"), result.map { it.color })
    }
}

class WeeksSummaryTest {

    @Test
    fun `不连续的周次会合并成区间`() {
        assertEquals("第1-4、6-8周", buildWeeksSummary(setOf(1, 2, 3, 4, 6, 7, 8)))
    }

    @Test
    fun `单周显示为单个数字`() {
        assertEquals("第3周", buildWeeksSummary(setOf(3)))
    }

    @Test
    fun `空周次给出提示`() {
        assertEquals("未设置周次", buildWeeksSummary(emptySet()))
    }
}
