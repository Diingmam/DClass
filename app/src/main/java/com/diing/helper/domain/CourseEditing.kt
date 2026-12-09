package com.diing.helper.domain

import java.time.DayOfWeek
import java.time.LocalDate

/** 课程编辑相关的纯逻辑：删除某一周、把今天重定为第 N 周 */
object CourseEditing {

    /** 只删某一周；删空了返回 null，表示这门课应当整门删除 */
    fun removeWeek(course: CourseSlot, week: Int): CourseSlot? {
        val rest = course.weeks - week
        return if (rest.isEmpty()) null else course.copy(weeks = rest)
    }

    /** 把 today 定为第 week 周时，学期第一周应该从哪个周一开始 */
    fun reanchorStart(today: LocalDate, week: Int): LocalDate {
        val safeWeek = week.coerceAtLeast(1)
        return today.minusWeeks((safeWeek - 1).toLong()).with(DayOfWeek.MONDAY)
    }
}
