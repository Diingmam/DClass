package com.diing.helper.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 一门课在某个具体日期的一次「上课实例」。
 *
 * 小组件的下一次刷新、课前提醒的触发时间、自动勿扰的开始/结束时间，
 * 都从这里取，避免三套代码各自解释课程周次和作息时间。
 */
data class CourseOccurrence(
    val course: CourseSlot,
    val date: LocalDate,
    val startMinute: Int,
    val endMinute: Int
) {
    val start: LocalDateTime
        get() = date.atTime(startMinute / 60, startMinute % 60)

    val end: LocalDateTime
        get() = date.atTime(endMinute / 60, endMinute % 60)

    fun startAt(zone: ZoneId): ZonedDateTime = start.atZone(zone)

    fun endAt(zone: ZoneId): ZonedDateTime = end.atZone(zone)
}

/**
 * 纯 Kotlin 的课程发生时间计算。这里不依赖 Android，Widget、提醒和自动模式共用。
 */
object CourseOccurrenceEngine {

    /** 某天实际要上的课，只做周次/星期判断，不要求作息表完整。 */
    fun activeCoursesOn(
        courses: List<CourseSlot>,
        semester: Semester,
        date: LocalDate
    ): List<CourseSlot> {
        val week = WeekCalculator.weekOf(date, semester.firstWeekStart)
        if (week < 1 || week > semester.totalWeeks) return emptyList()
        val day = date.dayOfWeek.value
        return courses
            .asSequence()
            .filter { it.dayOfWeek == day && week in it.weeks }
            .sortedWith(compareBy({ it.startPeriod }, { it.createdAt }))
            .toList()
    }

    /** 某天所有能算出上下课时间的课程实例，按开始时间排序。 */
    fun occurrencesOn(
        courses: List<CourseSlot>,
        periods: List<PeriodTime>,
        semester: Semester,
        date: LocalDate
    ): List<CourseOccurrence> {
        val periodMap = periods.associateBy { it.index }
        return activeCoursesOn(courses, semester, date)
            .mapNotNull { course ->
                val start = periodMap[course.startPeriod] ?: return@mapNotNull null
                val end = periodMap[course.endPeriod] ?: return@mapNotNull null
                CourseOccurrence(
                    course = course,
                    date = date,
                    startMinute = start.startMinute,
                    endMinute = end.endMinute
                )
            }
            .sortedWith(compareBy({ it.startMinute }, { it.course.createdAt }))
    }
}
