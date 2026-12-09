package com.diing.helper.domain

import com.diing.helper.data.db.ExerciseEntity
import com.diing.helper.data.db.WorkoutDayEntity
import com.diing.helper.data.db.WorkoutPlanEntity
import com.diing.helper.data.db.WorkoutPlanExerciseEntity
import com.diing.helper.data.db.WorkoutRecordEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

data class WorkoutPlanExercise(
    val id: String,
    val name: String,
    val sets: Int,
    val reps: Int,
    val weight: Double,
    val orderIndex: Int
)

data class WorkoutWeek(
    val start: LocalDate,
    val dates: List<LocalDate>
) {
    val end: LocalDate get() = start.plusDays(6)
}

data class WorkoutPlanView(
    val date: LocalDate,
    val bodyParts: List<String>,
    val exercises: List<WorkoutPlanExercise>,
    val isDateSpecific: Boolean
) {
    val hasWorkout: Boolean get() = bodyParts.isNotEmpty() || exercises.isNotEmpty()
    val bodyPartText: String
        get() = bodyParts.joinToString("、").ifBlank { if (exercises.isNotEmpty()) "训练" else "" }
}

object WorkoutPlanResolver {

    fun resolve(
        date: LocalDate,
        plans: List<WorkoutPlanEntity>,
        planExercises: List<WorkoutPlanExerciseEntity>,
        weeklyDays: List<WorkoutDayEntity>,
        weeklyExercises: List<ExerciseEntity>
    ): WorkoutPlanView {
        val epochDay = date.toEpochDay()
        val plan = plans.firstOrNull { it.dateEpochDay == epochDay }
        val dateExercises = planExercises
            .filter { it.dateEpochDay == epochDay }
            .sortedBy { it.orderIndex }
        if (plan != null || dateExercises.isNotEmpty()) {
            return WorkoutPlanView(
                date = date,
                bodyParts = plan?.bodyParts.orEmpty(),
                exercises = dateExercises.map { it.toView() },
                isDateSpecific = true
            )
        }

        val dayOfWeek = date.dayOfWeek.value
        val weeklyDay = weeklyDays.firstOrNull { it.dayOfWeek == dayOfWeek }
        val templateExercises = weeklyExercises
            .filter { it.dayOfWeek == dayOfWeek }
            .sortedBy { it.orderIndex }
        return WorkoutPlanView(
            date = date,
            bodyParts = if (weeklyDay?.enabled == true && !weeklyDay.bodyPart.isBlank()) {
                listOf(weeklyDay.bodyPart)
            } else {
                emptyList()
            },
            exercises = templateExercises.map {
                WorkoutPlanExercise(it.id, it.name, it.sets, it.reps, it.weight, it.orderIndex)
            },
            isDateSpecific = false
        )
    }

    /**
     * 汇总用的锻炼日：日期计划存在（且有部位/动作）或已打卡的日期。
     * 每周模板不在这里展开，避免把没安排的未来日期算成已锻炼。
     */
    fun workoutDates(
        plans: List<WorkoutPlanEntity>,
        planExercises: List<WorkoutPlanExerciseEntity>,
        records: List<WorkoutRecordEntity>
    ): Set<LocalDate> {
        val exerciseDates = planExercises.map { it.dateEpochDay }.toSet()
        val planned = plans.filter {
            it.enabled && (it.bodyParts.isNotEmpty() || it.dateEpochDay in exerciseDates)
        }.map { LocalDate.ofEpochDay(it.dateEpochDay) }
        val completed = records.filter { it.completed }.map { LocalDate.ofEpochDay(it.dateEpochDay) }
        return (planned + completed).toSet()
    }

    fun countInWeek(dates: Set<LocalDate>, today: LocalDate): Int {
        val monday = today.with(DayOfWeek.MONDAY)
        val sunday = monday.plusDays(6)
        return dates.count { !it.isBefore(monday) && !it.isAfter(sunday) }
    }

    fun countInMonth(dates: Set<LocalDate>, today: LocalDate): Int {
        val month = YearMonth.from(today)
        return dates.count { YearMonth.from(it) == month }
    }

    /** 当月已安排/已打卡的日期，按日期升序，供汇总页逐日列出。 */
    fun datesInMonth(dates: Set<LocalDate>, today: LocalDate): List<LocalDate> {
        val month = YearMonth.from(today)
        return dates.filter { YearMonth.from(it) == month }.sorted()
    }

    /** 当月按自然周（周一到周日）分组，只保留本月日期，空周也返回。 */
    fun weeksInMonth(dates: Set<LocalDate>, today: LocalDate): List<WorkoutWeek> {
        val month = YearMonth.from(today)
        val monthStart = month.atDay(1)
        val monthEnd = month.atEndOfMonth()
        var cursor = monthStart.with(DayOfWeek.MONDAY)
        val weeks = mutableListOf<WorkoutWeek>()
        while (!cursor.isAfter(monthEnd)) {
            val weekEnd = cursor.plusDays(6)
            val weekDates = dates
                .filter { !it.isBefore(cursor) && !it.isAfter(weekEnd) && YearMonth.from(it) == month }
                .sorted()
            weeks += WorkoutWeek(cursor, weekDates)
            cursor = cursor.plusWeeks(1)
        }
        return weeks
    }
}

private fun WorkoutPlanExerciseEntity.toView() =
    WorkoutPlanExercise(id, name, sets, reps, weight, orderIndex)
