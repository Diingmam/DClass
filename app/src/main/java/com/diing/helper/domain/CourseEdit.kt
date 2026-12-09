package com.diing.helper.domain

import java.time.LocalDate

/** 「仅删除本周」时把这一周从课程里去掉；去掉后没有周次了返回 null，表示整门课都该删掉 */
object CourseEdit {

    fun withoutWeek(course: CourseSlot, week: Int): CourseSlot? {
        if (week !in course.weeks) return course
        val left = course.weeks - week
        return if (left.isEmpty()) null else course.copy(weeks = left)
    }
}
