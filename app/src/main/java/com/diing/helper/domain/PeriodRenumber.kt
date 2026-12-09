package com.diing.helper.domain

/**
 * 上课时间表增删改的纯逻辑。
 * 删除第 N 节后：其后节次序号前移，绑定在其后的课程同步前移；
 * 若某门课整段就落在被删的那一节上，则该课程无法补齐时间，单独返回给 UI 提示。
 */
object PeriodRenumber {

    data class Result(
        val periods: List<PeriodTime>,
        val courses: List<CourseSlot>,
        val dropped: List<CourseSlot>
    )

    fun delete(periods: List<PeriodTime>, courses: List<CourseSlot>, deleteIndex: Int): Result {
        val newPeriods = periods
            .filter { it.index != deleteIndex }
            .map { if (it.index > deleteIndex) it.copy(index = it.index - 1) else it }

        val kept = mutableListOf<CourseSlot>()
        val dropped = mutableListOf<CourseSlot>()
        for (c in courses) {
            val s = if (c.startPeriod > deleteIndex) c.startPeriod - 1 else c.startPeriod
            val e = if (c.endPeriod >= deleteIndex) c.endPeriod - 1 else c.endPeriod
            if (e < s) dropped.add(c) else kept.add(c.copy(startPeriod = s, endPeriod = e))
        }
        return Result(newPeriods, kept, dropped)
    }

    fun append(periods: List<PeriodTime>, startMinute: Int, endMinute: Int): List<PeriodTime> {
        val nextIndex = (periods.maxOfOrNull { it.index } ?: 0) + 1
        return periods + PeriodTime(nextIndex, startMinute, endMinute)
    }

    fun updateTime(periods: List<PeriodTime>, index: Int, startMinute: Int, endMinute: Int): List<PeriodTime> =
        periods.map { if (it.index == index) it.copy(startMinute = startMinute, endMinute = endMinute) else it }

    /** 默认 12 节，来自需求文档 */
    fun defaultPeriods(): List<PeriodTime> = listOf(
        PeriodTime(1, 8 * 60, 8 * 60 + 40),
        PeriodTime(2, 8 * 60 + 45, 9 * 60 + 25),
        PeriodTime(3, 9 * 60 + 30, 10 * 60 + 10),
        PeriodTime(4, 10 * 60 + 30, 11 * 60 + 10),
        PeriodTime(5, 11 * 60 + 15, 11 * 60 + 55),
        PeriodTime(6, 15 * 60, 15 * 60 + 40),
        PeriodTime(7, 15 * 60 + 45, 16 * 60 + 25),
        PeriodTime(8, 16 * 60 + 35, 17 * 60 + 15),
        PeriodTime(9, 17 * 60 + 20, 18 * 60),
        PeriodTime(10, 19 * 60 + 30, 20 * 60 + 10),
        PeriodTime(11, 20 * 60 + 15, 20 * 60 + 55),
        PeriodTime(12, 21 * 60, 21 * 60 + 40)
    )
}
