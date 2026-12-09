package com.diing.helper.domain

import java.time.Duration
import java.time.ZonedDateTime

enum class WidgetBoundaryKind {
    COURSE_START,
    COURSE_END,
    MIDNIGHT,
    FALLBACK
}

/**
 * 一个需要刷新小组件的时间点。
 *
 * AlarmManager 只登记这些真正的边界，不做分钟级轮询；闹钟触发一次后
 * 由刷新器重新计算下一个边界并续排。
 */
data class WidgetBoundary(
    val kind: WidgetBoundaryKind,
    val at: ZonedDateTime,
    val courseId: String = ""
) {
    fun triggerAtMillis(): Long = at.toInstant().toEpochMilli()
}

/**
 * 课程开始/结束边界的纯计算部分。
 *
 * 课程发生时间统一从 [CourseOccurrenceEngine] 取，和课程提醒、自动模式
 * 共用同一套周次/单双周/作息表解释，避免小组件自己另算一套时间。
 */
object WidgetRefreshPlanner {

    /** 向前搜索课程边界的天数。通常第一个边界就在今天或明天。 */
    const val BOUNDARY_HORIZON_DAYS = 8

    /** 没有任何课程边界时的低频兜底间隔。 */
    const val FALLBACK_AFTER_HOURS = 6L

    fun nextCourseBoundary(
        courses: List<CourseSlot>,
        periods: List<PeriodTime>,
        semester: Semester,
        now: ZonedDateTime,
        horizonDays: Int = BOUNDARY_HORIZON_DAYS
    ): WidgetBoundary? {
        val zone = now.zone
        val today = now.toLocalDate()
        val nowMillis = now.toInstant().toEpochMilli()
        var best: WidgetBoundary? = null

        for (offset in 0..horizonDays.coerceAtLeast(0)) {
            val date = today.plusDays(offset.toLong())
            for (occurrence in CourseOccurrenceEngine.occurrencesOn(
                courses, periods, semester, date
            )) {
                val start = occurrence.startAt(zone)
                if (start.toInstant().toEpochMilli() > nowMillis &&
                    (best == null || start.toInstant() < best.at.toInstant())
                ) {
                    best = WidgetBoundary(
                        kind = WidgetBoundaryKind.COURSE_START,
                        at = start,
                        courseId = occurrence.course.id
                    )
                }

                val end = occurrence.endAt(zone)
                if (end.toInstant().toEpochMilli() > nowMillis &&
                    (best == null || end.toInstant() < best.at.toInstant())
                ) {
                    best = WidgetBoundary(
                        kind = WidgetBoundaryKind.COURSE_END,
                        at = end,
                        courseId = occurrence.course.id
                    )
                }
            }
        }
        return best
    }

    /** 下一个本地午夜，跨天后小组件必须重新取「今天」。 */
    fun nextMidnight(now: ZonedDateTime): WidgetBoundary = WidgetBoundary(
        kind = WidgetBoundaryKind.MIDNIGHT,
        at = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
    )

    /**
     * 低频补偿：即使边界闹钟被 ROM 延迟或丢失，也会在数小时后重新
     * 读取本地课表并重排边界。不是分钟级心跳。
     */
    fun fallback(now: ZonedDateTime): WidgetBoundary = WidgetBoundary(
        kind = WidgetBoundaryKind.FALLBACK,
        at = now.plus(Duration.ofHours(FALLBACK_AFTER_HOURS))
    )

    /** 测试/诊断用：两个时间点之间的分钟数。 */
    fun minutesBetween(from: ZonedDateTime, to: ZonedDateTime): Long =
        Duration.between(from, to).toMinutes()
}
