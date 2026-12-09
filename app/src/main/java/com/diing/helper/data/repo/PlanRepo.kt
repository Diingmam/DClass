package com.diing.helper.data.repo

import com.diing.helper.data.db.AppDatabase
import com.diing.helper.data.db.ExerciseEntity
import com.diing.helper.data.db.MemoEntity
import com.diing.helper.data.db.StarEntity
import com.diing.helper.data.db.TodoEntity
import com.diing.helper.data.db.WorkoutDayEntity
import com.diing.helper.data.db.WorkoutPlanEntity
import com.diing.helper.data.db.WorkoutPlanExerciseEntity
import com.diing.helper.data.db.WorkoutRecordEntity
import com.diing.helper.data.prefs.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.UUID

@Serializable
data class ExerciseSnapshot(
    val name: String,
    val sets: Int,
    val reps: Int,
    val weight: Double
)

class PlanRepo(private val db: AppDatabase, private val settings: SettingsStore) {

    private val dao = db.planDao()
    private val json = Json { ignoreUnknownKeys = true }

    fun todosOf(date: LocalDate): Flow<List<TodoEntity>> = dao.observeTodos(date.toEpochDay())

    fun allTodos(): Flow<List<TodoEntity>> = dao.observeAllTodos()

    suspend fun addTodo(content: String, date: LocalDate, timeMinutes: Int?) {
        val now = System.currentTimeMillis()
        dao.upsertTodo(
            TodoEntity(
                id = UUID.randomUUID().toString(),
                content = content,
                dateEpochDay = date.toEpochDay(),
                timeMinutes = timeMinutes,
                done = false,
                carriedOver = false,
                sourceTodoId = null,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateTodo(todo: TodoEntity) {
        dao.upsertTodo(todo.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun toggleTodo(todo: TodoEntity) {
        dao.upsertTodo(todo.copy(done = !todo.done, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteTodo(id: String) = dao.deleteTodo(id)

    suspend fun getTodo(id: String): TodoEntity? = db.planDao().getAllTodos().firstOrNull { it.id == id }

    /**
     * 把 lastCarryOverDate 到今天之间每一天的未完成项顺延到次日。
     * 用 sourceTodoId + 日期 判重，重复启动不会产生重复条目。
     */
    suspend fun carryOverIfNeeded(today: LocalDate) {
        val current = settings.flow.first()
        val last = current.lastCarryOverDate
        if (last == 0L) {
            settings.setLastCarryOverDate(today.toEpochDay())
            return
        }
        var date = LocalDate.ofEpochDay(last)
        if (date.isAfter(today)) {
            settings.setLastCarryOverDate(today.toEpochDay())
            return
        }
        while (date.isBefore(today)) {
            carryOneDay(date)
            date = date.plusDays(1)
        }
        settings.setLastCarryOverDate(today.toEpochDay())
    }

    private suspend fun carryOneDay(date: LocalDate) {
        val next = date.plusDays(1)
        val undone = dao.getUndoneTodos(date.toEpochDay())
        for (todo in undone) {
            if (dao.countCarriedFrom(todo.id, next.toEpochDay()) > 0) continue
            val now = System.currentTimeMillis()
            dao.upsertTodo(
                todo.copy(
                    id = UUID.randomUUID().toString(),
                    dateEpochDay = next.toEpochDay(),
                    carriedOver = true,
                    sourceTodoId = todo.id,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    // ---------------- 健身 ----------------

    fun workoutDays(): Flow<List<WorkoutDayEntity>> = dao.observeWorkoutDays()

    fun exercises(): Flow<List<ExerciseEntity>> = dao.observeExercises()

    fun records(): Flow<List<WorkoutRecordEntity>> = dao.observeRecords()

    fun workoutPlans(): Flow<List<WorkoutPlanEntity>> = dao.observeWorkoutPlans()

    fun workoutPlanExercises(): Flow<List<WorkoutPlanExerciseEntity>> = dao.observeWorkoutPlanExercises()

    suspend fun ensureWorkoutDays() {
        if (dao.getWorkoutDays().isEmpty()) {
            dao.upsertWorkoutDays((1..7).map { WorkoutDayEntity(it, "", false) })
        }
    }

    suspend fun setWorkoutDay(dayOfWeek: Int, bodyPart: String, enabled: Boolean) {
        dao.upsertWorkoutDays(listOf(WorkoutDayEntity(dayOfWeek, bodyPart, enabled)))
    }

    suspend fun saveExercise(exercise: ExerciseEntity) = dao.upsertExercise(exercise)

    suspend fun deleteExercise(id: String) = dao.deleteExercise(id)

    /**
     * 日期计划是完整覆盖：保存后，这一天的部位和动作都以传入内容为准。
     * 如果这一天已经打过卡，同时刷新打卡快照，保证历史/汇总跟编辑后的计划一致。
     */
    suspend fun saveWorkoutPlan(
        date: LocalDate,
        bodyParts: List<String>,
        exercises: List<WorkoutPlanExerciseEntity>
    ) {
        val epochDay = date.toEpochDay()
        val now = System.currentTimeMillis()
        val normalizedExercises = exercises.mapIndexed { index, exercise ->
            exercise.copy(dateEpochDay = epochDay, orderIndex = index)
        }
        dao.replaceWorkoutPlan(
            WorkoutPlanEntity(
                dateEpochDay = epochDay,
                bodyParts = bodyParts.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
                enabled = bodyParts.any { it.isNotBlank() } || normalizedExercises.isNotEmpty(),
                updatedAt = now
            ),
            normalizedExercises
        )
        val existing = dao.getRecordOfDate(epochDay) ?: return
        if (!existing.completed) return
        val snapshot = normalizedExercises.map { ExerciseSnapshot(it.name, it.sets, it.reps, it.weight) }
        dao.upsertRecord(
            existing.copy(
                bodyPart = bodyParts.joinToString("、").ifBlank { "训练" },
                totalVolume = snapshot.sumOf { it.sets * it.reps * it.weight },
                snapshotJson = json.encodeToString(snapshot)
            )
        )
    }

    suspend fun completeTraining(date: LocalDate) {
        val epochDay = date.toEpochDay()
        val dayOfWeek = date.dayOfWeek.value
        val datePlan = dao.getWorkoutPlan(epochDay)
        val dateExercises = dao.getWorkoutPlanExercises(epochDay)
        val weeklyDay = dao.getWorkoutDays().firstOrNull { it.dayOfWeek == dayOfWeek }
        val weeklyExercises = dao.getExercises().filter { it.dayOfWeek == dayOfWeek }

        val useDatePlan = datePlan != null || dateExercises.isNotEmpty()
        val bodyParts = when {
            useDatePlan -> datePlan?.bodyParts.orEmpty()
            weeklyDay?.enabled == true -> listOf(weeklyDay.bodyPart).filter { it.isNotBlank() }
            else -> emptyList()
        }
        val snapshot = if (useDatePlan) {
            dateExercises.map { ExerciseSnapshot(it.name, it.sets, it.reps, it.weight) }
        } else {
            weeklyExercises.map { ExerciseSnapshot(it.name, it.sets, it.reps, it.weight) }
        }
        val volume = snapshot.sumOf { it.sets * it.reps * it.weight }
        val now = System.currentTimeMillis()
        val existing = dao.getRecordOfDate(epochDay)
        dao.upsertRecord(
            WorkoutRecordEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                dateEpochDay = epochDay,
                bodyPart = bodyParts.joinToString("、").ifBlank { "训练" },
                completed = true,
                totalVolume = volume,
                snapshotJson = json.encodeToString(snapshot),
                createdAt = existing?.createdAt ?: now
            )
        )
    }

    suspend fun getWorkoutPlanNow(date: LocalDate): WorkoutPlanEntity? =
        dao.getWorkoutPlan(date.toEpochDay())

    suspend fun getWorkoutPlanExercisesNow(date: LocalDate): List<WorkoutPlanExerciseEntity> =
        dao.getWorkoutPlanExercises(date.toEpochDay())

    // ---------------- 备忘录 ----------------

    fun memos(): Flow<List<MemoEntity>> = dao.observeMemos()

    suspend fun getMemo(id: String): MemoEntity? = dao.getMemo(id)

    suspend fun saveMemo(id: String?, content: String, tags: List<String>): String {
        val now = System.currentTimeMillis()
        val memoId = id ?: UUID.randomUUID().toString()
        val old = id?.let { dao.getMemo(it) }
        dao.upsertMemo(
            MemoEntity(
                id = memoId,
                content = content,
                tags = tags,
                createdAt = old?.createdAt ?: now,
                updatedAt = now
            )
        )
        return memoId
    }

    suspend fun deleteMemo(id: String) {
        dao.deleteMemo(id)
        dao.deleteStar("memo", id)
    }

    // ---------------- 星标 ----------------

    fun stars(): Flow<List<StarEntity>> = dao.observeStars()

    suspend fun isStarred(type: String, targetId: String): Boolean = dao.isStarred(type, targetId)

    suspend fun toggleStar(type: String, targetId: String): Boolean {
        return if (dao.isStarred(type, targetId)) {
            dao.deleteStar(type, targetId)
            false
        } else {
            dao.upsertStar(StarEntity(UUID.randomUUID().toString(), type, targetId, System.currentTimeMillis()))
            true
        }
    }

    suspend fun getStarsNow(): List<StarEntity> = dao.getStars()
}
