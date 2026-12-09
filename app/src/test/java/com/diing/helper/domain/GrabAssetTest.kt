package com.diing.helper.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 抓取脚本只负责取 HTML，解析在 Kotlin 里做。
 * 这里守住三件事：脚本还在、入口函数没被改名、诊断入口存在。
 */
class GrabAssetTest {

    private val script = File("src/main/assets/grab.js").readText()

    @Test
    fun `脚本存在且定义了取页面入口`() {
        assertTrue(script.length > 200)
        assertTrue(script.contains("__grabHtml"))
        assertTrue(script.contains("documentElement.outerHTML"))
    }

    @Test
    fun `脚本会连 iframe 一起取`() {
        assertTrue(script.contains("iframe,frame"))
        assertTrue(script.contains("contentDocument"))
    }

    @Test
    fun `解析不再放在脚本里`() {
        // 旧版在 JS 里硬解课表，出问题在手机上没法查；现在解析全部移到 CourseHtmlParser
        assertFalse(script.contains("expandWeeks"))
        assertFalse(script.contains("dayOfWeek"))
        // 允许查询 div.timetable_con，但只用于诊断计数，不能出现解析赋值
        assertFalse(script.contains("span.title"))
    }

    @Test
    fun `提供页面诊断入口`() {
        // 读不出来时要能区分「课表没渲染」和「渲染了但结构不同」
        assertTrue(script.contains("__grabDiag"))
        assertTrue(script.contains("kbgrid_table_"))
        assertTrue(script.contains("monday"))
    }

    @Test
    fun `脚本语法没有明显残缺`() {
        val open = script.count { it == '{' }
        val close = script.count { it == '}' }
        assertTrue("大括号不平衡：$open / $close", kotlin.math.abs(open - close) <= 2)
        assertTrue(script.trimEnd().endsWith("})()"))
    }
}
