package com.diing.helper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CourseTextRulesTest {

    @Test
    fun `课表格子里带节次括号时不把节次当周次`() {
        // 真实页面里就是 "(1-2节)17周" 这种写法，剥不干净会多出第 1、2 周
        assertEquals(setOf(17), CourseTextRules.weeks("(1-2节)17周"))
        assertEquals(
            setOf(1, 2, 3, 4, 5, 11, 12, 13, 14, 15, 16, 17),
            CourseTextRules.weeks("(1-3节)1-5周,11-17周")
        )
        assertEquals(setOf(10, 14, 17), CourseTextRules.weeks("(4-5节)10周,14周,17周"))
        assertEquals(setOf(3, 5, 9, 11, 13, 15), CourseTextRules.weeks("(1-3节)3-5周(单),9-15周(单)"))
    }

    @Test
    fun `单双周只留对应奇偶`() {
        assertEquals(setOf(1, 3, 5, 7, 9), CourseTextRules.weeks("1-9周(单)"))
        assertEquals(setOf(2, 4, 6, 8, 10), CourseTextRules.weeks("2-10周（双）"))
    }

    @Test
    fun `单个周次与多段周次`() {
        assertEquals(setOf(7), CourseTextRules.weeks("7周"))
        assertEquals(setOf(3, 4, 5), CourseTextRules.weeks("3-5周"))
        assertEquals(setOf(2, 7, 8), CourseTextRules.weeks("2周,7-8周"))
    }

    @Test
    fun `节次支持括号与各种连接符`() {
        assertEquals(1 to 2, CourseTextRules.periods("(1-2节)17周"))
        assertEquals(6 to 9, CourseTextRules.periods("(6-9节)7-8周,10-11周"))
        assertEquals(5 to 5, CourseTextRules.periods("5节"))
        assertEquals(3 to 4, CourseTextRules.periods("第3—4节"))
        assertEquals(1 to 2, CourseTextRules.periods("1~2节"))
    }

    @Test
    fun `非法节次返回空`() {
        assertNull(CourseTextRules.periods(""))
        assertNull(CourseTextRules.periods("上午"))
        assertNull(CourseTextRules.periods("3-1节"))
    }

    @Test
    fun `空周次返回空集合`() {
        assertEquals(emptySet<Int>(), CourseTextRules.weeks(""))
        assertEquals(emptySet<Int>(), CourseTextRules.weeks("考试"))
    }
}
