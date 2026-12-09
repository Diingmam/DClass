package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SchoolCatalogShiguangTest {

    @Test
    fun `解析拾光学校目录并保留入口与脚本路径`() {
        val json = """
            [
              {
                "adapterId": "TEST_01",
                "schoolName": "测试大学",
                "name": "测试大学教务（校外）",
                "initial": "T",
                "category": "BACHELOR_AND_ASSOCIATE",
                "url": "https://jw.test.edu.cn/",
                "adapterAsset": "warehouse/TEST/test.js",
                "description": "测试入口",
                "needsUrl": false,
                "source": "shiguang"
              }
            ]
        """.trimIndent()

        val list = SchoolCatalog.parseShiguangCatalog(json)
        assertEquals(1, list.size)
        val school = list.single()
        assertEquals("测试大学教务（校外）", school.name)
        assertEquals("测试大学", school.schoolName)
        assertEquals("TEST_01", school.adapterId)
        assertEquals("https://jw.test.edu.cn/", school.url)
        assertEquals("warehouse/TEST/test.js", school.adapterAsset)
        assertEquals("shiguang", school.source)
    }

    @Test
    fun `目录损坏时返回空列表而不是崩溃`() {
        assertTrue(SchoolCatalog.parseShiguangCatalog("not json").isEmpty())
        assertTrue(SchoolCatalog.parseShiguangCatalog("").isEmpty())
    }

    @Test
    fun `原有两所学校保持不变`() {
        assertEquals(2, SchoolCatalog.schools.size)
        assertEquals("广西中医药大学（教务系统）", SchoolCatalog.schools[0].name)
        assertEquals("湖南大学（教务系统）", SchoolCatalog.schools[1].name)
        assertEquals("广西中医药大学", SchoolCatalog.schools[0].schoolName)
        assertEquals("湖南大学", SchoolCatalog.schools[1].schoolName)
        assertEquals("BACHELOR_AND_ASSOCIATE", SchoolCatalog.schools[0].category)
        assertEquals("G", SchoolCatalog.schools[0].initial)
        assertEquals("H", SchoolCatalog.schools[1].initial)
    }
}
