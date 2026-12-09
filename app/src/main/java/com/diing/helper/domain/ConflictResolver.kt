package com.diing.helper.domain

/** 同一天、时间区间相接或重叠的课程聚成一组 */
data class CourseCluster(
    val dayOfWeek: Int,
    val courses: List<CourseSlot>,
    val startPeriod: Int,
    val endPeriod: Int
) {
    val key: String get() = "$dayOfWeek-$startPeriod-$endPeriod"
    val hasConflict: Boolean get() = courses.size > 1
}

object ConflictResolver {

    fun clustersForDay(courses: List<CourseSlot>, dayOfWeek: Int, week: Int): List<CourseCluster> {
        val active = courses
            .filter { it.dayOfWeek == dayOfWeek && week in it.weeks }
            .sortedWith(compareBy({ it.startPeriod }, { it.createdAt }))
        val groups = mutableListOf<MutableList<CourseSlot>>()
        var currentEnd = -1
        for (c in active) {
            if (groups.isEmpty() || c.startPeriod > currentEnd) {
                groups.add(mutableListOf(c))
                currentEnd = c.endPeriod
            } else {
                groups.last().add(c)
                currentEnd = maxOf(currentEnd, c.endPeriod)
            }
        }
        return groups.map { g ->
            CourseCluster(
                dayOfWeek = dayOfWeek,
                courses = g.sortedBy { it.createdAt },
                startPeriod = g.minOf { it.startPeriod },
                endPeriod = g.maxOf { it.endPeriod }
            )
        }
    }

    /** 优先显示用户指定过的课程，其次显示最早创建的课程 */
    fun displayed(cluster: CourseCluster, preferredCourseId: String?): CourseSlot {
        if (preferredCourseId != null) {
            cluster.courses.firstOrNull { it.id == preferredCourseId }?.let { return it }
        }
        return cluster.courses.first()
    }

    fun hasConflict(courses: List<CourseSlot>, dayOfWeek: Int, week: Int): Boolean =
        clustersForDay(courses, dayOfWeek, week).any { it.hasConflict }
}
