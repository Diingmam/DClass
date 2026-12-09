package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 用真实课表页（广西中医药大学，正方 jwglxt V9）做回归测试。
 * 样本 `zf_timetable.html` 是从本机 Edge 里保存下来的渲染结果，不是手写的。
 */
class CourseHtmlParserTest {

    private val realHtml: String by lazy {
        val stream = javaClass.classLoader!!.getResourceAsStream("zf_timetable.html")
            ?: error("缺少测试样本 zf_timetable.html")
        stream.bufferedReader().use { it.readText() }
    }

    @Test
    fun `真实课表页能解析出全部课程`() {
        val report = CourseHtmlParser.parse(realHtml)
        assertTrue("应该识别到表头", report.headerTables >= 1)
        assertEquals(34, report.courses.size)
    }

    @Test
    fun `抽查第一节课的每个字段`() {
        val course = CourseHtmlParser.parse(realHtml).courses.first {
            it.name.contains("中西医结合骨伤科学") && it.dayOfWeek == 1 && it.startPeriod == 1 && it.weeks == setOf(17)
        }
        assertEquals(1, course.dayOfWeek)
        assertEquals(1, course.startPeriod)
        assertEquals(2, course.endPeriod)
        assertEquals(setOf(17), course.weeks)
        assertTrue(course.location.contains("时珍506"))
        assertTrue(course.teacher.contains("车宇"))
    }

    @Test
    fun `一格多课全部保留`() {
        val report = CourseHtmlParser.parse(realHtml)
        assertTrue("课程块数应不少于课程数", report.blocks >= report.courses.size)
        // 周四第 1 节这一格里堆了多门课，不能只取第一门
        val sameCell = report.courses.filter { it.dayOfWeek == 4 && it.startPeriod == 1 }
        assertTrue("同一格应拆出多门课，实际 ${sameCell.size}", sameCell.size >= 2)
    }

    @Test
    fun `周次不会把节次数字算进去`() {
        val courses = CourseHtmlParser.parse(realHtml).courses
        // 第 1-2 周本来没有这门课，如果解析错就会出现 startPeriod=1 且 weeks 含 1、2 的重复项
        val wrong = courses.filter { it.weeks.contains(1) && it.weeks.contains(2) && it.weeks.size == 2 }
        assertTrue("不应出现只含 1、2 周的课", wrong.isEmpty())
    }

    @Test
    fun `老式表格靠节次列兜底`() {
        val html = """
            <table>
              <tr><td>节次</td><td>星期一</td><td>星期二</td><td>星期三</td><td>星期四</td></tr>
              <tr><td>1</td><td>高等数学<br>张三<br>1-16周<br>教学楼101</td><td></td><td></td><td></td></tr>
            </table>
        """.trimIndent()
        val report = CourseHtmlParser.parse(html)
        assertEquals(1, report.courses.size)
        val course = report.courses.single()
        assertEquals("高等数学", course.name)
        assertEquals(1, course.dayOfWeek)
        assertEquals(1, course.startPeriod)
        assertEquals(16, course.weeks.size)
        assertEquals("教学楼101", course.location)
        assertEquals("张三", course.teacher)
    }

    @Test
    fun `空页面与无关页面不误判`() {
        assertFalse(CourseHtmlParser.parse("").ok)
        assertFalse(CourseHtmlParser.parse("<html><body>登录</body></html>").ok)
        val noHeader = "<table><tr><td>课程</td><td>教师</td></tr><tr><td>高数</td><td>张三</td></tr></table>"
        assertFalse(CourseHtmlParser.parse(noHeader).ok)
    }
}
