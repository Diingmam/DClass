package com.diing.helper.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderNotificationTest {

    @Test
    fun `胶囊标题突出三十分钟与课程名`() {
        val spec = ReminderNotification.spec(
            name = "诊断学",
            location = "明秀校区 302",
            startPeriod = 3,
            endPeriod = 4,
            startMinute = 10 * 60 + 30
        )
        assertEquals("30 分钟后 · 诊断学", spec.capsuleTitle)
        assertEquals("第3-4节 10:30 · 明秀校区 302", spec.capsuleBody)
    }

    @Test
    fun `通知栏文案带节次时间地点`() {
        val spec = ReminderNotification.spec(
            name = "诊断学",
            location = "明秀校区 302",
            startPeriod = 3,
            endPeriod = 4,
            startMinute = 10 * 60 + 30
        )
        assertEquals("第3-4节 诊断学 10:30", spec.title)
        assertEquals("明秀校区 302 · 30 分钟后上课", spec.body)
    }

    @Test
    fun `没填地点时不显示多余分隔符`() {
        val spec = ReminderNotification.spec(
            name = "体育",
            location = "",
            startPeriod = 1,
            endPeriod = 2,
            startMinute = 8 * 60
        )
        assertEquals("30 分钟后上课", spec.body)
        assertEquals("第1-2节 08:00", spec.capsuleBody)
        assertTrue(!spec.capsuleBody.contains("·  ")) 
    }

    @Test
    fun `单节课不写成三到三`() {
        val spec = ReminderNotification.spec(
            name = "班会",
            location = "综合楼 101",
            startPeriod = 5,
            endPeriod = 5,
            startMinute = 14 * 60
        )
        assertEquals("第5节 班会 14:00", spec.title)
        assertEquals("第5节 14:00 · 综合楼 101", spec.capsuleBody)
    }

    @Test
    fun `时间补零`() {
        val spec = ReminderNotification.spec(
            name = "早读",
            location = "",
            startPeriod = 1,
            endPeriod = 1,
            startMinute = 8 * 60 + 5
        )
        assertEquals("第1节 早读 08:05", spec.title)
    }

    @Test
    fun `提前分钟数可配置`() {
        val spec = ReminderNotification.spec(
            name = "诊断学",
            location = "302",
            startPeriod = 3,
            endPeriod = 4,
            startMinute = 10 * 60 + 30,
            leadMinutes = 15
        )
        assertEquals("15 分钟后 · 诊断学", spec.capsuleTitle)
        assertEquals("302 · 15 分钟后上课", spec.body)
    }

    @Test
    fun `零分钟显示马上上课`() {
        val spec = ReminderNotification.spec(
            name = "诊断学",
            location = "",
            startPeriod = 3,
            endPeriod = 4,
            startMinute = 10 * 60 + 30,
            leadMinutes = 0
        )
        assertEquals("马上 · 诊断学", spec.capsuleTitle)
        assertEquals("马上上课", spec.body)
    }
}
