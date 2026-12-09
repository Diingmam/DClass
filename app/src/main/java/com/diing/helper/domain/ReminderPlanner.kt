package com.diing.helper.domain

import java.time.LocalDate
import java.time.ZonedDateTime

data class ReminderInstance(
    val courseId: String,
    val courseName: String,
    val location: String,
    val dateEpochDay: Long,
    val startPeriod: Int,
    val endPeriod: Int,
    val startMinute: Int,
    val endMinute: Int,
    val triggerAtMillis: Long,
    val leadMinutes: Int = ReminderPlanner.LEAD_MINUTES
)

object ReminderPlanner {

    /** 默认值；实际提前分钟数由课程提醒设置覆盖。 */
    const val LEAD_MINUTES = 30

    /**
     * 纯函数默认窗口保持 3 天，方便调用方显式控制范围。
     * App 实际排闹钟时使用 [SCHEDULER_HORIZON_DAYS] 的 14 天保险窗口。
     */
    const val DEFAULT_HORIZON_DAYS = 3

    /** 通知触发/开机/改课后的实际重排窗口。 */
    const val SCHEDULER_HORIZON_DAYS = 14

    fun plan(
        courses: List<CourseSlot>,
        periods: List<PeriodTime>,
        semester: Semester,
        now: ZonedDateTime,
        horizonDays: Int = DEFAULT_HORIZON_DAYS,
        leadMinutes: Int = LEAD_MINUTES
    ): List<ReminderInstance> {
        val lead = leadMinutes.coerceIn(0, 60)
        val zone = now.zone
        val nowMillis = now.toInstant().toEpochMilli()
        val result = mutableListOf<ReminderInstance>()
        var date: LocalDate = now.toLocalDate()
        val lastDate = date.plusDays((horizonDays - 1).coerceAtLeast(0).toLong())
        while (!date.isAfter(lastDate)) {
            val occurrences = CourseOccurrenceEngine.occurrencesOn(courses, periods, semester, date)
            for (occurrence in occurrences) {
                val trigger = occurrence.startAt(zone).minusMinutes(lead.toLong())
                val triggerMillis = trigger.toInstant().toEpochMilli()
                if (triggerMillis > nowMillis) {
                    result.add(
                        ReminderInstance(
                            courseId = occurrence.course.id,
                            courseName = occurrence.course.name,
                            location = occurrence.course.location,
                            dateEpochDay = date.toEpochDay(),
                            startPeriod = occurrence.course.startPeriod,
                            endPeriod = occurrence.course.endPeriod,
                            startMinute = occurrence.startMinute,
                            endMinute = occurrence.endMinute,
                            triggerAtMillis = triggerMillis,
                            leadMinutes = lead
                        )
                    )
                }
            }
            date = date.plusDays(1)
        }
        return result.sortedBy { it.triggerAtMillis }
    }
}
