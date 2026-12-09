package com.diing.helper.domain

import java.time.LocalDate

/** 一节课的时间设置，分钟数从 00:00 起算，避免时区问题 */
data class PeriodTime(
    val index: Int,
    val startMinute: Int,
    val endMinute: Int
) {
    val startText: String
        get() = "%02d:%02d".format(startMinute / 60, startMinute % 60)

    val endText: String
        get() = "%02d:%02d".format(endMinute / 60, endMinute % 60)
}

data class Semester(
    val firstWeekStartEpochDay: Long,
    val totalWeeks: Int,
    val cellHeightDp: Int,
    val manualCurrentWeek: Int?,
    val configured: Boolean
) {
    val firstWeekStart: LocalDate
        get() = LocalDate.ofEpochDay(firstWeekStartEpochDay)
}

/** 课表里的一门课，纯领域模型，不含任何 Android 依赖 */
data class CourseSlot(
    val id: String,
    val name: String,
    val weeks: Set<Int>,
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val location: String,
    val teacher: String,
    val color: String,
    val createdAt: Long
) {
    fun weeksSummary(): String = buildWeeksSummary(weeks)
}

/** 把 {1,2,3,4,6,7,8} 拼成 "第1-4、6-8周" */
fun buildWeeksSummary(weeks: Set<Int>): String {
    if (weeks.isEmpty()) return "未设置周次"
    val sorted = weeks.sorted()
    val ranges = mutableListOf<IntRange>()
    var start = sorted.first()
    var prev = sorted.first()
    for (w in sorted.drop(1)) {
        if (w == prev + 1) {
            prev = w
        } else {
            ranges.add(start..prev)
            start = w
            prev = w
        }
    }
    ranges.add(start..prev)
    val body = ranges.joinToString("、") { r ->
        if (r.first == r.last) "${r.first}" else "${r.first}-${r.last}"
    }
    return "第${body}周"
}
