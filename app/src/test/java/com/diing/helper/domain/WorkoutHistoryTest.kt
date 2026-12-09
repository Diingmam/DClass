package com.diing.helper.domain

import com.diing.helper.data.db.WorkoutRecordEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WorkoutHistoryTest {

    private fun record(date: LocalDate, bodyPart: String, json: String, volume: Double = 0.0) =
        WorkoutRecordEntity(
            id = "$date-$bodyPart",
            dateEpochDay = date.toEpochDay(),
            bodyPart = bodyPart,
            completed = true,
            totalVolume = volume,
            snapshotJson = json,
            createdAt = 0L
        )

    @Test
    fun `当月汇总统计次数容量动作组次`() {
        val today = LocalDate.of(2026, 12, 5)
        val records = listOf(
            record(
                LocalDate.of(2026, 12, 3),
                "胸部",
                """[{"name":"卧推","sets":3,"reps":10,"weight":50},{"name":"飞鸟","sets":2,"reps":12,"weight":10}]"""
            ),
            record(
                LocalDate.of(2026, 11, 28),
                "背部",
                """[{"name":"划船","sets":4,"reps":8,"weight":40}]""",
                1280.0
            )
        )

        val sessions = WorkoutHistory.sessions(records)
        val month = WorkoutHistory.currentMonth(sessions, today)

        assertEquals(1, month.sessions.size)
        assertEquals(2, month.totalActions)
        assertEquals(5, month.totalSets)
        assertEquals(54, month.totalReps)
        assertEquals(3 * 10 * 50.0 + 2 * 12 * 10.0, month.totalVolume, 0.01)
    }

    @Test
    fun `历史计划排除当月`() {
        val today = LocalDate.of(2026, 12, 5)
        val sessions = WorkoutHistory.sessions(
            listOf(
                record(LocalDate.of(2026, 12, 1), "腿部", "[]"),
                record(LocalDate.of(2026, 11, 1), "肩部", "[]")
            )
        )
        val history = WorkoutHistory.history(sessions, today)
        assertEquals(1, history.size)
        assertEquals("肩部", history.single().bodyPart)
    }

    @Test
    fun `快照损坏时按空动作处理而不是崩溃`() {
        val record = record(LocalDate.of(2026, 12, 1), "胸部", "not json", 120.0)
        val session = WorkoutHistory.sessions(listOf(record)).single()
        assertTrue(session.actions.isEmpty())
        assertEquals(120.0, session.totalVolume, 0.01)
    }

    @Test
    fun `训练记录包含今天不会把当天记录筛掉`() {
        val today = LocalDate.of(2026, 12, 5)
        val sessions = WorkoutHistory.sessions(
            listOf(
                record(today, "胸部", "[]"),
                record(LocalDate.of(2026, 12, 1), "腿部", "[]")
            )
        )
        assertEquals(2, sessions.size)
        assertEquals(today, sessions.first().date)
    }
}
