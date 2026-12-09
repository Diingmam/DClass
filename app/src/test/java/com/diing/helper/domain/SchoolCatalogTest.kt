package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SchoolCatalogTest {

    @Test
    fun `只保留两所可用入口`() {
        assertEquals(2, SchoolCatalog.schools.size)
        assertEquals(
            listOf("广西中医药大学（教务系统）", "湖南大学（教务系统）"),
            SchoolCatalog.schools.map { it.name }
        )
    }

    @Test
    fun `融合门户入口已删除`() {
        assertTrue(SchoolCatalog.schools.none { it.name.contains("融合门户") })
        assertTrue(SchoolCatalog.schools.none { it.url.contains("ehall") })
    }

    @Test
    fun `广西入口直达教务系统`() {
        val gx = SchoolCatalog.schools.first { it.name.startsWith("广西") }
        assertTrue(gx.url.startsWith("https://authserver.gxtcmu.edu.cn/"))
        assertTrue(gx.url.contains("jwxt.gxtcmu.edu.cn"))
    }

    @Test
    fun `广西有课表页直达地址`() {
        val gx = SchoolCatalog.schools.first { it.name.startsWith("广西") }
        assertTrue(gx.kbUrl.contains("/jwglxt/kbcx/xskbcx_cxXskbcxIndex.html"))
        assertTrue(gx.kbUrl.contains("gnmkdm=N2151"))
        assertEquals("gxtcmu.js", gx.adapterAsset)
    }

    @Test
    fun `没适配的学校不显示课表直达按钮`() {
        val hn = SchoolCatalog.schools.first { it.name.startsWith("湖南") }
        assertTrue(hn.kbUrl.isBlank())
        assertTrue(hn.adapterAsset.isBlank())
    }

    @Test
    fun `湖南入口是教务系统而不是门户`() {
        val hn = SchoolCatalog.schools.first { it.name.startsWith("湖南") }
        assertTrue(hn.url.contains("hdjw.hnu.edu.cn"))
        assertFalse(hn.url.contains("iportal"))
        assertFalse(hn.url.contains("cas.hnu.edu.cn"))
    }

    @Test
    fun `入口地址都带协议且不重复`() {
        SchoolCatalog.schools.forEach {
            assertTrue(it.url.startsWith("http://") || it.url.startsWith("https://"))
        }
        assertEquals(
            SchoolCatalog.schools.size,
            SchoolCatalog.schools.map { ImportUrl.hostOf(it.url) }.distinct().size
        )
    }
}
