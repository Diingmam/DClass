package com.diing.helper.domain

import com.diing.helper.data.db.WorkoutRecordEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.YearMonth

@Serializable
data class WorkoutActionSnapshot(
    val name: String = "",
    val sets: Int = 0,
    val reps: Int = 0,
    val weight: Double = 0.0
) {
    val volume: Double get() = sets.toDouble() * reps * weight
    val totalReps: Int get() = sets * reps
}

data class WorkoutSession(
    val date: LocalDate,
    val bodyPart: String,
    val totalVolume: Double,
    val actions: List<WorkoutActionSnapshot>
) {
    val actionCount: Int get() = actions.size
    val totalSets: Int get() = actions.sumOf { it.sets }
    val totalReps: Int get() = actions.sumOf { it.totalReps }
}

data class WorkoutMonthSummary(
    val month: YearMonth,
    val sessions: List<WorkoutSession>,
    val totalVolume: Double,
    val totalActions: Int,
    val totalSets: Int,
    val totalReps: Int
)

object WorkoutHistory {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseActions(raw: String): List<WorkoutActionSnapshot> =
        runCatching { json.decodeFromString<List<WorkoutActionSnapshot>>(raw) }.getOrDefault(emptyList())

    fun sessions(records: List<WorkoutRecordEntity>): List<WorkoutSession> =
        records.filter { it.completed }
            .map { record ->
                val actions = parseActions(record.snapshotJson)
                val computedVolume = actions.sumOf { it.volume }
                WorkoutSession(
                    date = LocalDate.ofEpochDay(record.dateEpochDay),
                    bodyPart = record.bodyPart.ifBlank { "训练" },
                    totalVolume = if (record.totalVolume > 0) record.totalVolume else computedVolume,
                    actions = actions
                )
            }
            .sortedByDescending { it.date }

    /** 历史只取本月之前的记录，避免和「当月汇总」重复。 */
    fun history(sessions: List<WorkoutSession>, today: LocalDate): List<WorkoutSession> =
        sessions.filter { YearMonth.from(it.date) < YearMonth.from(today) }

    fun currentMonth(sessions: List<WorkoutSession>, today: LocalDate): WorkoutMonthSummary {
        val month = YearMonth.from(today)
        val monthSessions = sessions.filter { YearMonth.from(it.date) == month }
        return WorkoutMonthSummary(
            month = month,
            sessions = monthSessions,
            totalVolume = monthSessions.sumOf { it.totalVolume },
            totalActions = monthSessions.sumOf { it.actionCount },
            totalSets = monthSessions.sumOf { it.totalSets },
            totalReps = monthSessions.sumOf { it.totalReps }
        )
    }
}
