package com.diing.helper.feature.importweb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 失败弹窗里的诊断文案。
 * 目的：用户把弹窗发过来，就能一眼看出是「课表没渲染」还是「渲染了但结构不同」。
 */
class ImportDiagTest {

    @Test
    fun `空输入不产生诊断`() {
        assertEquals("", describeDiag(""))
        assertEquals("", describeDiag("{}"))
        assertEquals("", describeDiag("not json"))
    }

    @Test
    fun `有课程块时提示按结构校准`() {
        val json = """{"main":{"tables":3,"timetableCon":12,"kbTable":true,"monday":true,"title":"个人课表查询"}}"""
        val text = describeDiag(json)
        assertTrue(text.startsWith("当前页："))
        assertTrue(text.contains("课程块 12 个"))
        assertTrue(text.contains("解析规则要按这个结构校"))
        assertTrue(text.contains("个人课表查询"))
    }

    @Test
    fun `有课表表格但没课程块说明没渲染完`() {
        val json = """{"main":{"tables":1,"timetableCon":0,"kbTable":true,"monday":false,"title":"课表"}}"""
        val text = describeDiag(json)
        assertTrue(text.contains("课表表格有"))
        assertTrue(text.contains("还没渲染完"))
    }

    @Test
    fun `停在登录页时说清楚`() {
        val json = """{"main":{"tables":0,"timetableCon":0,"kbTable":false,"monday":false,"title":"统一身份认证"}}"""
        val text = describeDiag(json)
        assertTrue(text.contains("没有表格"))
        assertTrue(text.contains("登录页"))
    }

    @Test
    fun `有星期一无标准课表说明结构不同`() {
        val json = """{"main":{"tables":2,"timetableCon":0,"kbTable":false,"monday":true,"title":""}}"""
        assertTrue(describeDiag(json).contains("结构不是正方标准课表"))
    }

    @Test
    fun `内嵌页最多列三条`() {
        val frames = (1..5).joinToString(",") {
            """{"tables":1,"timetableCon":0,"kbTable":false,"monday":false,"title":"f$it"}"""
        }
        val text = describeDiag("""{"main":{"tables":0},"frames":[$frames]}""")
        assertTrue(text.contains("内嵌页 1"))
        assertTrue(text.contains("内嵌页 3"))
        assertTrue(!text.contains("内嵌页 4"))
    }
}
