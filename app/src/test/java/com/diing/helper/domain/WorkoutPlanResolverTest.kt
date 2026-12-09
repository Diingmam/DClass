package com.diing.helper.domain

import com.diing.helper.data.db.ExerciseEntity
import com.diing.helper.data.db.WorkoutDayEntity
import com.diing.helper.data.db.WorkoutPlanEntity
import com.diing.helper.data.db.WorkoutPlanExerciseEntity
import com.diing.helper.data.db.WorkoutRecordEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WorkoutPlanResolverTest {

    private val monday = LocalDate.of(2026, 11, 30)
    private val today = LocalDate.of(2026, 12, 5)

    @Test
    fun `没有日期计划时使用每周模板`() {
        val view = WorkoutPlanResolver.resolve(
            date = monday,
            plans = emptyList(),
            planExercises = emptyList(),
            weeklyDays = listOf(WorkoutDayEntity(1, "胸部", true)),
            weeklyExercises = listOf(
                ExerciseEntity("e1", 1, "卧推", 3, 10, 50.0, 0),
                ExerciseEntity("e2", 1, "飞鸟", 3, 12, 10.0, 1)
            )
        )
        assertFalse(view.isDateSpecific)
        assertEquals(listOf("胸部"), view.bodyParts)
        assertEquals(2, view.exercises.size)
        assertEquals("卧推", view.exercises.first().name)
    }

    @Test
    fun `日期计划覆盖每周模板并支持多个部位`() {
        val date = monday.toEpochDay()
        val view = WorkoutPlanResolver.resolve(
            date = monday,
            plans = listOf(WorkoutPlanEntity(date, listOf("胸", "三头"), true, 0)),
            planExercises = listOf(
                WorkoutPlanExerciseEntity("p1", date, "卧推", 4, 8, 60.0, 0)
            ),
            weeklyDays = listOf(WorkoutDayEntity(1, "腿", true)),
            weeklyExercises = listOf(ExerciseEntity("e1", 1, "深蹲", 3, 10, 50.0, 0))
        )
        assertTrue(view.isDateSpecific)
        assertEquals(listOf("胸", "三头"), view.bodyParts)
        assertEquals("胸、三头", view.bodyPartText)
        assertEquals(1, view.exercises.size)
    }

    @Test
    fun `汇总只统计计划或已打卡的日期`() {
        val monthPlan = listOf(
            WorkoutPlanEntity(monday.toEpochDay(), listOf("胸"), true, 0),
            WorkoutPlanEntity(today.toEpochDay(), listOf("背"), true, 0)
        )
        val planExercises = listOf(
            WorkoutPlanExerciseEntity("p1", monday.toEpochDay(), "卧推", 3, 10, 50.0, 0)
        )
        val records = listOf(
            WorkoutRecordEntity("r1", LocalDate.of(2026, 12, 3).toEpochDay(), "腿", true, 0.0, "[]", 0)
        )
        val dates = WorkoutPlanResolver.workoutDates(monthPlan, planExercises, records)
        assertEquals(3, dates.size)
        assertEquals(3, WorkoutPlanResolver.countInWeek(dates, today))
        assertEquals(2, WorkoutPlanResolver.countInMonth(dates, today))
    }

    @Test
    fun `休息日计划和同一天打卡不重复计入汇总`() {
        val restDate = LocalDate.of(2026, 12, 7)
        val doneDate = LocalDate.of(2026, 12, 3)
        val plans = listOf(
            WorkoutPlanEntity(restDate.toEpochDay(), emptyList(), false, 0),
            WorkoutPlanEntity(doneDate.toEpochDay(), listOf("腿"), true, 0)
        )
        val records = listOf(
            WorkoutRecordEntity("r1", doneDate.toEpochDay(), "腿", true, 100.0, "[]", 0)
        )
        val dates = WorkoutPlanResolver.workoutDates(plans, emptyList(), records)
        assertEquals(1, dates.size)
        assertTrue(doneDate in dates)
        assertFalse(restDate in dates)
    }

    @Test
    fun `当月日期列表按升序且排除其他月份`() {
        val dates = setOf(
            LocalDate.of(2026, 12, 3),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 11, 30)
        )
        assertEquals(
            listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3)),
            WorkoutPlanResolver.datesInMonth(dates, today)
        )
    }

    @Test
    fun `当月按周分组只保留本月日期并包含空周`() {
        val dates = setOf(
            LocalDate.of(2026, 12, 3),
            LocalDate.of(2026, 12, 5),
            LocalDate.of(2026, 12, 28),
            LocalDate.of(2027, 1, 2)
        )
        val weeks = WorkoutPlanResolver.weeksInMonth(dates, today)
        assertEquals(5, weeks.size)
        assertEquals(LocalDate.of(2026, 11, 30), weeks.first().start)
        assertEquals(listOf(LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 5)), weeks.first().dates)
        assertTrue(weeks[1].dates.isEmpty())
        assertEquals(listOf(LocalDate.of(2026, 12, 28)), weeks.last().dates)
    }
}
