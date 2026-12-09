package com.diing.helper.domain

data class ImportedCourse(
    val name: String,
    val weeks: Set<Int>,
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val location: String = "",
    val teacher: String = ""
)

/**
 * 抓取结果入库前的纯逻辑：过滤非法数据、按“课程名 + 周次 + 星期 + 节次”去重。
 */
object CourseImport {

    fun merge(
        existing: List<CourseSlot>,
        incoming: List<ImportedCourse>,
        colors: List<String>,
        idGen: () -> String,
        now: Long
    ): List<CourseSlot> {
        val result = mutableListOf<CourseSlot>()
        val all = existing.toMutableList()
        incoming.forEach { item ->
            val valid = item.name.isNotBlank() &&
                item.weeks.isNotEmpty() &&
                item.dayOfWeek in 1..7 &&
                item.startPeriod > 0 &&
                item.endPeriod >= item.startPeriod
            if (!valid) return@forEach
            val duplicated = all.any { course ->
                course.name == item.name &&
                    course.dayOfWeek == item.dayOfWeek &&
                    course.startPeriod == item.startPeriod &&
                    course.endPeriod == item.endPeriod &&
                    course.weeks == item.weeks
            }
            if (!duplicated) {
                val slot = CourseSlot(
                    id = idGen(),
                    name = item.name,
                    weeks = item.weeks,
                    dayOfWeek = item.dayOfWeek,
                    startPeriod = item.startPeriod,
                    endPeriod = item.endPeriod,
                    location = item.location,
                    teacher = item.teacher,
                    color = colors[result.size % colors.size],
                    createdAt = now + result.size
                )
                all.add(slot)
                result.add(slot)
            }
        }
        return result
    }
}
