package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiRulesTest {

    @Test
    fun `深色模式强制深色`() {
        assertTrue(ThemeModeResolver.isDark("dark", systemDark = false))
    }

    @Test
    fun `浅色模式强制浅色`() {
        assertFalse(ThemeModeResolver.isDark("light", systemDark = true))
    }

    @Test
    fun `跟随系统时用系统值`() {
        assertTrue(ThemeModeResolver.isDark("system", systemDark = true))
        assertFalse(ThemeModeResolver.isDark("system", systemDark = false))
    }

    @Test
    fun `未知模式按跟随系统处理`() {
        assertTrue(ThemeModeResolver.isDark("", systemDark = true))
    }

    @Test
    fun `主题文案`() {
        assertEquals("深色", ThemeModeResolver.label("dark"))
        assertEquals("浅色", ThemeModeResolver.label("light"))
        assertEquals("跟随系统", ThemeModeResolver.label("system"))
    }

    @Test
    fun `地址缺协议时补 https`() {
        assertEquals("https://ehall.gxtcmu.edu.cn/index.html#/", ImportUrl.normalize("ehall.gxtcmu.edu.cn/index.html#/"))
    }

    @Test
    fun `已有协议不重复加`() {
        assertEquals("http://a.cn/x", ImportUrl.normalize("http://a.cn/x"))
        assertEquals("https://a.cn/x", ImportUrl.normalize("  https://a.cn/x  "))
    }

    @Test
    fun `空地址返回空串`() {
        assertEquals("", ImportUrl.normalize("   "))
    }

    @Test
    fun `换学校时丢掉上一所学校的地址`() {
        // v1.5 的 bug：进过广西中医药大学，再进湖南大学，加载的还是广西的页面
        val gx = "https://authserver.gxtcmu.edu.cn/authserver/login?service=x"
        val hn = "https://cas.hnu.edu.cn/cas/login?service=y"
        assertEquals(hn, ImportUrl.initialAddress(hn, gx))
    }

    @Test
    fun `同一所学校保留当前浏览位置`() {
        val school = "https://jwxt.gxtcmu.edu.cn/jwglxt/xtgl/index_initMenu.html"
        val deep = "https://jwxt.gxtcmu.edu.cn/jwglxt/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N2151"
        assertEquals(deep, ImportUrl.initialAddress(school, deep))
    }

    @Test
    fun `地址栏为空时用学校入口`() {
        val school = "https://jwxt.gxtcmu.edu.cn/"
        assertEquals(school, ImportUrl.initialAddress(school, ""))
        assertEquals("", ImportUrl.initialAddress("", "https://a.cn/x"))
    }

    @Test
    fun `主机名比较忽略协议与路径`() {
        assertEquals("jwxt.gxtcmu.edu.cn", ImportUrl.hostOf("http://JWXT.gxtcmu.edu.cn/jwglxt/x"))
        assertEquals("", ImportUrl.hostOf("  "))
    }

    @Test
    fun `只有课程表页用自定义背景图`() {
        assertTrue(BackgroundRules.useScheduleImage("schedule", hasImage = true))
        assertFalse(BackgroundRules.useScheduleImage("plan", hasImage = true))
        assertFalse(BackgroundRules.useScheduleImage("schedule", hasImage = false))
    }

    @Test
    fun `深色主题下不用浅色预设背景`() {
        assertTrue(BackgroundRules.useScheduleColor("schedule", dark = false))
        assertFalse(BackgroundRules.useScheduleColor("schedule", dark = true))
        assertFalse(BackgroundRules.useScheduleColor("settings", dark = false))
    }
}
