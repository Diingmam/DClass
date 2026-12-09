package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentSchoolsTest {

    @Test
    fun `最近访问按最近优先去重`() {
        assertEquals(listOf("b", "a"), updateRecentKeys(listOf("a"), "b"))
        assertEquals(listOf("a", "b"), updateRecentKeys(listOf("a", "b"), "a"))
    }

    @Test
    fun `最近访问最多保留八条`() {
        val existing = (1..8).map { "k$it" }
        val next = updateRecentKeys(existing, "new", 8)
        assertEquals(8, next.size)
        assertEquals("new", next.first())
        assertEquals("k7", next.last())
    }

    @Test
    fun `学校标识优先用 adapterId`() {
        val shiguang = School(
            name = "测试入口",
            url = "https://example.com",
            adapterId = "TEST_01",
            source = "shiguang"
        )
        assertEquals("shiguang:TEST_01", shiguang.recentKey())

        val builtIn = School("某大学（教务系统）", "https://example.com")
        assertEquals("builtin:某大学（教务系统）", builtIn.recentKey())
    }
}
