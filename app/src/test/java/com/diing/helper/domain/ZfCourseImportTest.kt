package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 正方 jwglxt 课表抓取后的数据形状：一格一课的整段文本会解析成
 * 课程名 / 周次（1-5,11-17）/ 星期 / 起止节次 / 地点 / 教师。
 * 这里锁定入库前的清洗与去重规则。
 */
class ZfCourseImportTest {

    private val colors = listOf("#111111", "#222222")
    private var seq = 0

    private fun merge(existing: List<CourseSlot>, incoming: List<ImportedCourse>): List<CourseSlot> =
        CourseImport.merge(existing, incoming, colors, idGen = { "id-${seq++}" }, now = 1000L)

    @Test
    fun `正方单门课完整入库`() {
        val item = ImportedCourse(
            name = "中西医结合骨伤科学（理论）",
            weeks = setOf(1, 2, 3, 4, 5, 11, 12, 13, 14, 15, 16, 17),
            dayOfWeek = 2,
            startPeriod = 1,
            endPeriod = 3,
            location = "明秀校区 时珍506",
            teacher = "车宇,易进"
        )
        val added = merge(emptyList(), listOf(item))
        assertEquals(1, added.size)
        val slot = added.single()
        assertEquals(item.name, slot.name)
        assertEquals(2, slot.dayOfWeek)
        assertEquals(1, slot.startPeriod)
        assertEquals(3, slot.endPeriod)
        assertEquals(12, slot.weeks.size)
        assertTrue(slot.weeks.containsAll(listOf(1, 5, 11, 17)))
    }

    @Test
    fun `同一门课重复抓取不会重复入库`() {
        val item = ImportedCourse("高等数学", setOf(1, 2, 3), 1, 1, 2)
        val first = merge(emptyList(), listOf(item))
        val second = merge(first, listOf(item))
        assertEquals(1, first.size)
        assertEquals(0, second.size)
    }

    @Test
    fun `非法星期与空周次被过滤`() {
        val bad = listOf(
            ImportedCourse("坏星期", setOf(1, 2), 0, 1, 2),
            ImportedCourse("坏周次", emptySet(), 3, 1, 2),
            ImportedCourse("坏节次", setOf(1), 4, 5, 3),
            ImportedCourse("", setOf(1), 5, 1, 2)
        )
        assertTrue(merge(emptyList(), bad).isEmpty())
    }

    @Test
    fun `不同周次分段的同一门课会保留为两条`() {
        val a = ImportedCourse("针灸学", setOf(1, 2, 3, 4), 3, 5, 6)
        val b = ImportedCourse("针灸学", setOf(9, 10, 11), 3, 5, 6)
        assertEquals(2, merge(emptyList(), listOf(a, b)).size)
    }
}
