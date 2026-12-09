package com.diing.helper.domain

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/**
 * 闹钟触发时的二次校验。
 *
 * Android 允许取消闹钟，但进程被杀、数据被清空、系统时间跳变、旧版本升级等
 * 极端情况下，旧 PendingIntent 仍可能被系统投递。这里在发通知前重新按当前
 * 课程数据和当前提前分钟数算一次；对不上就静默丢弃，只触发一次重排。
 */
object ReminderVerifier {

    /** 闹钟允许的迟到/早到窗口；超过这个窗口说明是过期闹钟。 */
    const val TOLERANCE_MILLIS = 15 * 60 * 1000L

    fun resolve(
        item: ReminderInstance,
        courses: List<CourseSlot>,
        periods: List<PeriodTime>,
        semester: Semester,
        currentLeadMinutes: Int,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): ReminderInstance? {
        val date = LocalDate.ofEpochDay(item.dateEpochDay)
        val occurrence = CourseOccurrenceEngine.occurrencesOn(courses, periods, semester, date)
            .firstOrNull { it.course.id == item.courseId }
            ?: return null

        // 课程被移到别的节次、作息时间被改、单双周被改，都视为旧提醒。
        if (item.startPeriod != occurrence.course.startPeriod ||
            item.endPeriod != occurrence.course.endPeriod ||
            item.startMinute != occurrence.startMinute ||
            item.endMinute != occurrence.endMinute
        ) {
            return null
        }

        val lead = currentLeadMinutes.coerceIn(0, 60)
        val expectedTrigger = occurrence.startAt(zone)
            .minusMinutes(lead.toLong())
            .toInstant()
            .toEpochMilli()
        if (abs(nowMillis - expectedTrigger) > TOLERANCE_MILLIS) return null

        return item.copy(
            courseName = occurrence.course.name,
            location = occurrence.course.location,
            startPeriod = occurrence.course.startPeriod,
            endPeriod = occurrence.course.endPeriod,
            startMinute = occurrence.startMinute,
            endMinute = occurrence.endMinute,
            triggerAtMillis = expectedTrigger,
            leadMinutes = lead
        )
    }
}
