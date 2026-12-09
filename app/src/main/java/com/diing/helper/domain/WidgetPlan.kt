package com.diing.helper.domain

import java.time.LocalDate

/**
 * 小组件里的一行课。
 * section 只在「上午/下午/晚上」切换的第一行填，界面据此插一条小标题。
 */
data class WidgetRow(
    val title: String,
    val subtitle: String,
    val section: String = "",
    val courseId: String = "",
    val dateEpochDay: Long = 0L
)

data class WidgetPlan(
    val title: String,
    val subtitle: String,
    val warn: Boolean,
    val rows: List<WidgetRow>,
    val empty: Boolean,
    /** 无课程行时显示在 widget_empty 上的文案。 */
    val emptyText: String = "今天没有课，好好休息"
)

/**
 * 桌面小组件默认显示「今天」；今天最后一节结束后，如果明天有课，
 * 立即切到「明日」课程，而不是一直停在「今日课程已结束」等到零点。
 *
 * 状态：
 * - 今天还有没结束的课程：列出剩余课程；正在上的行标「正在上」，
 *   没有正在上的课时第一行标「下一节」。
 * - 今天最后一节已结束且明天有课：标题「明日周X，共有 N 门课要上」，
 *   副标题保留「今日课程已结束」。
 * - 今天最后一节已结束且明天无课：标题「今日课程已结束」。
 * - 今天完全没有课：标题「今日周X没有课」。
 *
 * 这样课程开始、结束、最后一节结束和跨午夜都会产生可见变化。具体触发由
 * WidgetRefreshScheduler 的 AlarmManager 边界闹钟负责。
 */
object WidgetPlanBuilder {

    fun build(
        courses: List<CourseSlot>,
        periods: List<PeriodTime>,
        semester: Semester,
        today: LocalDate,
        nowMinuteOfDay: Int = -1
    ): WidgetPlan {
        val occurrences = CourseOccurrenceEngine.occurrencesOn(
            courses, periods, semester, today
        )
        val dayWord = WeekCalculator.dayLabel(today.dayOfWeek.value)
        val dateWeek = dateWeekText(today, semester)

        if (occurrences.isEmpty()) {
            return WidgetPlan(
                title = "今日周${dayWord}没有课",
                subtitle = dateWeek,
                warn = false,
                rows = emptyList(),
                empty = true,
                emptyText = "今天没有课，好好休息"
            )
        }

        // nowMinuteOfDay < 0 只用于测试/预览，表示按当天完整课程显示，不做时间状态。
        val timed = nowMinuteOfDay >= 0
        val remaining = if (timed) {
            occurrences.filter { it.endMinute > nowMinuteOfDay }
        } else {
            occurrences
        }

        if (remaining.isEmpty()) {
            // 今天的课上完了。不要停在这一状态等到 00:00：如果明天有课，
            // 立即把明天的课程铺到小组件里；到零点只是把标题从「明日」换成「今日」。
            val tomorrow = today.plusDays(1)
            val tomorrowOccurrences = CourseOccurrenceEngine.occurrencesOn(
                courses, periods, semester, tomorrow
            )
            if (tomorrowOccurrences.isNotEmpty()) {
                val tomorrowWord = WeekCalculator.dayLabel(tomorrow.dayOfWeek.value)
                var lastSection = ""
                val rows = tomorrowOccurrences.map { occurrence ->
                    val section = sectionOf(occurrence)
                    val showSection = if (section != lastSection) section else ""
                    lastSection = section
                    rowOf(
                        occurrence = occurrence,
                        periods = periods,
                        dateEpochDay = tomorrow.toEpochDay(),
                        status = "",
                        section = showSection
                    )
                }
                return WidgetPlan(
                    title = "明日周${tomorrowWord}，共有 ${tomorrowOccurrences.size} 门课要上",
                    subtitle = "今日课程已结束 · ${dateWeekText(tomorrow, semester)}",
                    warn = false,
                    rows = rows,
                    empty = false
                )
            }
            return WidgetPlan(
                title = "今日课程已结束",
                subtitle = dateWeek,
                warn = false,
                rows = emptyList(),
                empty = true,
                emptyText = "今天的课已全部结束，明天没有课"
            )
        }

        val active = if (timed) {
            remaining.filter {
                it.startMinute <= nowMinuteOfDay && it.endMinute > nowMinuteOfDay
            }
        } else {
            emptyList()
        }
        val firstUpcoming = if (timed) {
            remaining.firstOrNull { it.startMinute > nowMinuteOfDay }
        } else {
            null
        }

        var lastSection = ""
        val rows = remaining.map { occurrence ->
            val status = when {
                !timed -> ""
                active.any { it == occurrence } -> "正在上"
                active.isEmpty() && occurrence == firstUpcoming -> "下一节"
                else -> ""
            }
            val section = sectionOf(occurrence)
            val showSection = if (section != lastSection) section else ""
            lastSection = section
            rowOf(occurrence, periods, today.toEpochDay(), status, showSection)
        }

        return WidgetPlan(
            title = "今日周$dayWord，共有 ${remaining.size} 门课要上",
            subtitle = dateWeek,
            warn = false,
            rows = rows,
            empty = false
        )
    }

    /** 今天还没结束的课；nowMinuteOfDay 小于 0 表示不看时间，返回整天 */
    fun remainingToday(
        courses: List<CourseSlot>,
        periods: List<PeriodTime>,
        semester: Semester,
        today: LocalDate,
        nowMinuteOfDay: Int
    ): List<CourseSlot> {
        val list = active(courses, semester, today)
        if (nowMinuteOfDay < 0) return list
        return list.filter { c ->
            val endMinute = periods.firstOrNull { it.index == c.endPeriod }?.endMinute
            endMinute == null || endMinute > nowMinuteOfDay
        }
    }

    fun active(courses: List<CourseSlot>, semester: Semester, date: LocalDate): List<CourseSlot> =
        CourseOccurrenceEngine.activeCoursesOn(courses, semester, date)

    fun lessonCount(list: List<CourseSlot>): Int =
        list.sumOf { (it.endPeriod - it.startPeriod + 1).coerceAtLeast(1) }

    /** 学期或作息还没配置好时，不能继续显示上一学期的旧课程。 */
    fun placeholder(): WidgetPlan = WidgetPlan(
        title = "打开 D课表完成设置",
        subtitle = "设置学期和作息时间后显示课程",
        warn = false,
        rows = emptyList(),
        empty = true,
        emptyText = "先完成学期和作息设置"
    )

    private fun dateWeekText(date: LocalDate, semester: Semester): String {
        val week = WeekCalculator.weekOf(date, semester.firstWeekStart)
            .coerceIn(1, semester.totalWeeks.coerceAtLeast(1))
        return "${date.monthValue}.${date.dayOfMonth} / 第${week}周"
    }

    /** 兼容旧的调用方式：只生成普通行，不标记正在上/下一节。 */
    fun rows(
        list: List<CourseSlot>,
        periods: List<PeriodTime>,
        dateEpochDay: Long = 0L
    ): List<WidgetRow> {
        var lastSection = ""
        return list.map { c ->
            val start = periods.firstOrNull { it.index == c.startPeriod }
            val end = periods.firstOrNull { it.index == c.endPeriod }
            val timeText = if (start != null && end != null) {
                "${start.startText} - ${end.endText}"
            } else {
                "第${c.startPeriod}-${c.endPeriod}节"
            }
            val place = listOf(c.location, c.teacher).filter { it.isNotBlank() }.joinToString(" ")
            val section = when {
                start == null -> ""
                start.startMinute < 12 * 60 -> "上午"
                start.startMinute < 18 * 60 -> "下午"
                else -> "晚上"
            }
            val showSection = if (section != lastSection) section else ""
            lastSection = section
            WidgetRow(
                title = c.name,
                subtitle = if (place.isBlank()) timeText else "$timeText · $place",
                section = showSection,
                courseId = c.id,
                dateEpochDay = dateEpochDay
            )
        }
    }

    private fun rowOf(
        occurrence: CourseOccurrence,
        periods: List<PeriodTime>,
        dateEpochDay: Long,
        status: String,
        section: String
    ): WidgetRow {
        val c = occurrence.course
        val start = periods.firstOrNull { it.index == c.startPeriod }
        val end = periods.firstOrNull { it.index == c.endPeriod }
        val timeText = if (start != null && end != null) {
            "${start.startText} - ${end.endText}"
        } else {
            "第${c.startPeriod}-${c.endPeriod}节"
        }
        val place = listOf(c.location, c.teacher).filter { it.isNotBlank() }.joinToString(" ")
        val base = if (place.isBlank()) timeText else "$timeText · $place"
        return WidgetRow(
            title = c.name,
            subtitle = if (status.isBlank()) base else "$status · $base",
            section = section,
            courseId = c.id,
            dateEpochDay = dateEpochDay
        )
    }

    private fun sectionOf(occurrence: CourseOccurrence): String = when {
        occurrence.startMinute < 12 * 60 -> "上午"
        occurrence.startMinute < 18 * 60 -> "下午"
        else -> "晚上"
    }
}
