package com.diing.helper.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object WeekCalculator {

    /** 返回 date 属于第几周；早于开学日期返回 0 */
    fun weekOf(date: LocalDate, firstWeekStart: LocalDate): Int {
        val days = ChronoUnit.DAYS.between(firstWeekStart, date)
        if (days < 0) return 0
        return (days / 7).toInt() + 1
    }

    /**
     * 已知「某一天是第 N 周」，反推这学期第 1 周的周一。
     * 用于「把 12/5 设为第 9 周」这种设置。
     */
    fun firstWeekStartFor(date: LocalDate, week: Int): LocalDate {
        val monday = date.with(DayOfWeek.MONDAY)
        return monday.minusWeeks((week - 1).coerceAtLeast(0).toLong())
    }

    fun mondayOfWeek(week: Int, firstWeekStart: LocalDate): LocalDate =
        firstWeekStart.plusWeeks((week - 1).toLong())

    fun datesOfWeek(week: Int, firstWeekStart: LocalDate): List<LocalDate> {
        val monday = mondayOfWeek(week, firstWeekStart)
        return (0..6).map { monday.plusDays(it.toLong()) }
    }

    /** 当前周：有手动覆盖用覆盖值，否则按日期推算，并夹在 1..总周数 */
    fun effectiveWeek(today: LocalDate, semester: Semester): Int {
        val total = semester.totalWeeks.coerceAtLeast(1)
        val manual = semester.manualCurrentWeek
        if (manual != null) return manual.coerceIn(1, total)
        val auto = weekOf(today, semester.firstWeekStart)
        return auto.coerceIn(1, total)
    }

    fun dateLabel(date: LocalDate): String = "${date.monthValue}/${date.dayOfMonth}"

    fun dayLabel(dayOfWeek: Int): String = listOf("一", "二", "三", "四", "五", "六", "日")[(dayOfWeek - 1).coerceIn(0, 6)]

    fun dayLabelWithWeek(dayOfWeek: Int): String = "周" + dayLabel(dayOfWeek)

    fun fullDateLabel(date: LocalDate): String =
        "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
}
