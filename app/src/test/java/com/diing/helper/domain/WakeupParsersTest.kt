package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 移植自 WakeupSchedule_Kotlin 的三套页面解析。
 * 真实 V9 页面由 CourseHtmlParserTest 覆盖；这里锁定 #table1 / #kbtable / #Table1。
 */
class WakeupParsersTest {

    @Test
    fun `新版正方 table1 能解析课程`() {
        val html = """
            <table id="table1">
              <tr>
                <td><span class="festival">1</span></td>
                <td id="1-1">
                  <div class="title">高等数学</div>
                  <p><span title="教师"></span><font>张三</font></p>
                  <p><span title="上课地点"></span><font>教学楼101</font></p>
                  <p><span title="节/周"></span><font>(1-2节)1-16周</font></p>
                </td>
              </tr>
            </table>
        """.trimIndent()
        val courses = WakeupParsers.parse(html)
        assertEquals(1, courses.size)
        val c = courses.single()
        assertEquals("高等数学", c.name)
        assertEquals(1, c.dayOfWeek)
        assertEquals(1, c.startPeriod)
        assertEquals(2, c.endPeriod)
        assertEquals((1..16).toSet(), c.weeks)
        assertEquals("张三", c.teacher)
        assertEquals("教学楼101", c.location)
    }

    @Test
    fun `强智 kbtable 按星期表头定位而不是顺序数格子`() {
        val html = """
            <table id="kbtable">
              <tr><td>时间段</td><td>节次</td><td>星期一</td><td>星期二</td><td>星期三</td><td>星期四</td><td>星期五</td><td>星期六</td><td>星期日</td></tr>
              <tr>
                <td>上午</td><td><span class="festival">1</span></td>
                <td><div class="kbcontent">大学英语<br><span title="老师">李四</span><span title="教室">A201</span><span title="周次(节次)">1-8周(1-2节)</span></div></td>
                <td></td><td></td><td></td><td></td><td></td><td></td>
              </tr>
            </table>
        """.trimIndent()
        val c = WakeupParsers.parse(html).single()
        assertEquals("大学英语", c.name)
        assertEquals(1, c.dayOfWeek)
        assertEquals(1, c.startPeriod)
        assertEquals(2, c.endPeriod)
        assertEquals((1..8).toSet(), c.weeks)
        assertEquals("李四", c.teacher)
        assertEquals("A201", c.location)
    }

    @Test
    fun `老正方 Table1 的文本格能解析`() {
        val html = """
            <table id="Table1">
              <tr><td>第1节</td><td>高等数学 {周一第1-2节|1-16周} 张三 教101</td></tr>
            </table>
        """.trimIndent()
        val c = WakeupParsers.parse(html).single()
        assertEquals("高等数学", c.name)
        assertEquals(1, c.dayOfWeek)
        assertEquals(1, c.startPeriod)
        assertEquals(2, c.endPeriod)
        assertEquals((1..16).toSet(), c.weeks)
        assertEquals("张三", c.teacher)
        assertEquals("教101", c.location)
    }

    @Test
    fun `CourseHtmlParser 在没有 V9 结构时走移植解析`() {
        val html = """
            <table id="table1">
              <tr>
                <td><span class="festival">1</span></td>
                <td id="2-1">
                  <div class="title">大学物理</div>
                  <p><span title="教师"></span><font>王五</font></p>
                  <p><span title="节/周"></span><font>(1-2节)3-10周</font></p>
                </td>
              </tr>
            </table>
        """.trimIndent()
        val report = CourseHtmlParser.parse(html)
        assertEquals(1, report.courses.size)
        assertEquals("大学物理", report.courses.single().name)
        assertEquals(2, report.courses.single().dayOfWeek)
    }

    @Test
    fun `真实 V9 页面不会被移植解析器误接`() {
        val stream = javaClass.classLoader!!.getResourceAsStream("zf_timetable.html")
            ?: error("缺少测试样本")
        val html = stream.bufferedReader().use { it.readText() }
        assertTrue(WakeupParsers.parse(html).isEmpty())
        val report = CourseHtmlParser.parse(html)
        assertEquals(34, report.courses.size)
    }
}
