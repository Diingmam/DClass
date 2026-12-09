package com.diing.helper.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM course ORDER BY dayOfWeek, startPeriod, createdAt")
    fun observeAll(): Flow<List<CourseEntity>>

    @Query("SELECT * FROM course ORDER BY dayOfWeek, startPeriod, createdAt")
    suspend fun getAll(): List<CourseEntity>

    @Query("SELECT * FROM course WHERE id = :id")
    suspend fun getById(id: String): CourseEntity?

    @Upsert
    suspend fun upsert(course: CourseEntity)

    @Upsert
    suspend fun upsertAll(courses: List<CourseEntity>)

    @Query("DELETE FROM course WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM course")
    suspend fun clear()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM semester WHERE id = 1")
    fun observeSemester(): Flow<SemesterEntity?>

    @Query("SELECT * FROM semester WHERE id = 1")
    suspend fun getSemester(): SemesterEntity?

    @Upsert
    suspend fun upsertSemester(semester: SemesterEntity)

    @Query("SELECT * FROM period_time ORDER BY periodIndex")
    fun observePeriods(): Flow<List<PeriodTimeEntity>>

    @Query("SELECT * FROM period_time ORDER BY periodIndex")
    suspend fun getPeriods(): List<PeriodTimeEntity>

    @Upsert
    suspend fun upsertPeriods(periods: List<PeriodTimeEntity>)

    @Query("DELETE FROM period_time")
    suspend fun clearPeriods()

    @Query("SELECT * FROM conflict_pref")
    fun observeConflictPrefs(): Flow<List<ConflictPrefEntity>>

    @Query("SELECT * FROM conflict_pref")
    suspend fun getConflictPrefs(): List<ConflictPrefEntity>

    @Upsert
    suspend fun upsertConflictPref(pref: ConflictPrefEntity)

    @Query("DELETE FROM conflict_pref")
    suspend fun clearConflictPrefs()
}

@Dao
interface PlanDao {
    @Query("SELECT * FROM todo WHERE dateEpochDay = :date ORDER BY done ASC, (timeMinutes IS NULL) ASC, timeMinutes ASC, createdAt ASC")
    fun observeTodos(date: Long): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todo ORDER BY dateEpochDay DESC, done ASC, timeMinutes ASC, createdAt ASC")
    fun observeAllTodos(): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todo WHERE dateEpochDay = :date")
    suspend fun getTodos(date: Long): List<TodoEntity>

    @Query("SELECT * FROM todo ORDER BY dateEpochDay ASC, createdAt ASC")
    suspend fun getAllTodos(): List<TodoEntity>

    @Query("SELECT * FROM todo WHERE dateEpochDay = :date AND done = 0")
    suspend fun getUndoneTodos(date: Long): List<TodoEntity>

    @Query("SELECT COUNT(*) FROM todo WHERE sourceTodoId = :sourceId AND dateEpochDay = :date")
    suspend fun countCarriedFrom(sourceId: String, date: Long): Int

    @Upsert
    suspend fun upsertTodo(todo: TodoEntity)

    @Upsert
    suspend fun upsertTodos(todos: List<TodoEntity>)

    @Query("DELETE FROM todo WHERE id = :id")
    suspend fun deleteTodo(id: String)

    @Query("DELETE FROM todo")
    suspend fun clearTodos()

    @Query("SELECT * FROM workout_day ORDER BY dayOfWeek")
    fun observeWorkoutDays(): Flow<List<WorkoutDayEntity>>

    @Query("SELECT * FROM workout_day ORDER BY dayOfWeek")
    suspend fun getWorkoutDays(): List<WorkoutDayEntity>

    @Upsert
    suspend fun upsertWorkoutDays(days: List<WorkoutDayEntity>)

    @Query("SELECT * FROM exercise ORDER BY dayOfWeek, orderIndex")
    fun observeExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise ORDER BY dayOfWeek, orderIndex")
    suspend fun getExercises(): List<ExerciseEntity>

    @Upsert
    suspend fun upsertExercise(exercise: ExerciseEntity)

    @Query("DELETE FROM exercise WHERE id = :id")
    suspend fun deleteExercise(id: String)

    @Query("DELETE FROM exercise")
    suspend fun clearExercises()

    @Query("SELECT * FROM workout_record ORDER BY dateEpochDay DESC")
    fun observeRecords(): Flow<List<WorkoutRecordEntity>>

    @Query("SELECT * FROM workout_record ORDER BY dateEpochDay DESC")
    suspend fun getRecords(): List<WorkoutRecordEntity>

    @Query("SELECT * FROM workout_record WHERE dateEpochDay = :date")
    suspend fun getRecordOfDate(date: Long): WorkoutRecordEntity?

    @Upsert
    suspend fun upsertRecord(record: WorkoutRecordEntity)

    @Upsert
    suspend fun upsertRecordList(records: List<WorkoutRecordEntity>)

    @Query("DELETE FROM workout_record")
    suspend fun clearRecords()

    @Query("SELECT * FROM workout_plan ORDER BY dateEpochDay")
    fun observeWorkoutPlans(): Flow<List<WorkoutPlanEntity>>

    @Query("SELECT * FROM workout_plan ORDER BY dateEpochDay")
    suspend fun getWorkoutPlans(): List<WorkoutPlanEntity>

    @Query("SELECT * FROM workout_plan WHERE dateEpochDay = :date")
    suspend fun getWorkoutPlan(date: Long): WorkoutPlanEntity?

    @Upsert
    suspend fun upsertWorkoutPlan(plan: WorkoutPlanEntity)

    @Upsert
    suspend fun upsertWorkoutPlans(plans: List<WorkoutPlanEntity>)

    @Query("DELETE FROM workout_plan WHERE dateEpochDay = :date")
    suspend fun deleteWorkoutPlan(date: Long)

    @Query("DELETE FROM workout_plan")
    suspend fun clearWorkoutPlans()

    @Query("SELECT * FROM workout_plan_exercise ORDER BY dateEpochDay, orderIndex")
    fun observeWorkoutPlanExercises(): Flow<List<WorkoutPlanExerciseEntity>>

    @Query("SELECT * FROM workout_plan_exercise ORDER BY dateEpochDay, orderIndex")
    suspend fun getWorkoutPlanExercises(): List<WorkoutPlanExerciseEntity>

    @Query("SELECT * FROM workout_plan_exercise WHERE dateEpochDay = :date ORDER BY orderIndex")
    suspend fun getWorkoutPlanExercises(date: Long): List<WorkoutPlanExerciseEntity>

    @Upsert
    suspend fun upsertWorkoutPlanExercise(exercise: WorkoutPlanExerciseEntity)

    @Upsert
    suspend fun upsertWorkoutPlanExercises(exercises: List<WorkoutPlanExerciseEntity>)

    @Query("DELETE FROM workout_plan_exercise WHERE id = :id")
    suspend fun deleteWorkoutPlanExercise(id: String)

    @Query("DELETE FROM workout_plan_exercise WHERE dateEpochDay = :date")
    suspend fun deleteWorkoutPlanExercises(date: Long)

    @Query("DELETE FROM workout_plan_exercise")
    suspend fun clearWorkoutPlanExercises()

    @androidx.room.Transaction
    suspend fun replaceWorkoutPlan(plan: WorkoutPlanEntity, exercises: List<WorkoutPlanExerciseEntity>) {
        upsertWorkoutPlan(plan)
        deleteWorkoutPlanExercises(plan.dateEpochDay)
        if (exercises.isNotEmpty()) upsertWorkoutPlanExercises(exercises)
    }

    @Query("SELECT * FROM memo ORDER BY updatedAt DESC")
    fun observeMemos(): Flow<List<MemoEntity>>

    @Query("SELECT * FROM memo ORDER BY updatedAt DESC")
    suspend fun getMemos(): List<MemoEntity>

    @Query("SELECT * FROM memo WHERE id = :id")
    suspend fun getMemo(id: String): MemoEntity?

    @Upsert
    suspend fun upsertMemo(memo: MemoEntity)

    @Query("DELETE FROM memo WHERE id = :id")
    suspend fun deleteMemo(id: String)

    @Query("DELETE FROM memo")
    suspend fun clearMemos()

    @Query("SELECT * FROM star")
    fun observeStars(): Flow<List<StarEntity>>

    @Query("SELECT * FROM star")
    suspend fun getStars(): List<StarEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM star WHERE type = :type AND targetId = :targetId)")
    suspend fun isStarred(type: String, targetId: String): Boolean

    @Upsert
    suspend fun upsertStar(star: StarEntity)

    @Query("DELETE FROM star WHERE type = :type AND targetId = :targetId")
    suspend fun deleteStar(type: String, targetId: String)

    @Query("DELETE FROM star")
    suspend fun clearStars()
}

@Dao
interface MaterialDao {
    @Query("SELECT * FROM album_section ORDER BY orderIndex, name")
    fun observeAlbumSections(): Flow<List<AlbumSectionEntity>>

    @Query("SELECT * FROM album_section ORDER BY orderIndex, name")
    suspend fun getAlbumSections(): List<AlbumSectionEntity>

    @Query("SELECT * FROM album_section WHERE id = :id")
    suspend fun getAlbumSection(id: String): AlbumSectionEntity?

    @Upsert
    suspend fun upsertAlbumSection(section: AlbumSectionEntity)

    @Query("DELETE FROM album_section WHERE id = :id")
    suspend fun deleteAlbumSection(id: String)

    @Query("DELETE FROM album_section")
    suspend fun clearAlbumSections()

    @Query("SELECT * FROM photo WHERE sectionId = :sectionId ORDER BY createdAt DESC")
    fun observePhotos(sectionId: String): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photo ORDER BY createdAt DESC")
    fun observeAllPhotos(): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photo WHERE sectionId = :sectionId ORDER BY createdAt DESC")
    suspend fun getPhotos(sectionId: String): List<PhotoEntity>

    @Query("SELECT * FROM photo ORDER BY createdAt DESC")
    suspend fun getAllPhotos(): List<PhotoEntity>

    @Query("SELECT * FROM photo WHERE id = :id")
    suspend fun getPhoto(id: String): PhotoEntity?

    @Upsert
    suspend fun upsertPhoto(photo: PhotoEntity)

    @Upsert
    suspend fun upsertPhotos(photos: List<PhotoEntity>)

    @Query("DELETE FROM photo WHERE id = :id")
    suspend fun deletePhoto(id: String)

    @Query("DELETE FROM photo")
    suspend fun clearPhotos()

    @Query("SELECT * FROM file_section ORDER BY orderIndex, name")
    fun observeFileSections(): Flow<List<FileSectionEntity>>

    @Query("SELECT * FROM file_section ORDER BY orderIndex, name")
    suspend fun getFileSections(): List<FileSectionEntity>

    @Query("SELECT * FROM file_section WHERE id = :id")
    suspend fun getFileSection(id: String): FileSectionEntity?

    @Upsert
    suspend fun upsertFileSection(section: FileSectionEntity)

    @Query("DELETE FROM file_section WHERE id = :id")
    suspend fun deleteFileSection(id: String)

    @Query("DELETE FROM file_section")
    suspend fun clearFileSections()

    @Query("SELECT * FROM doc_file WHERE sectionId = :sectionId ORDER BY createdAt DESC")
    fun observeDocs(sectionId: String): Flow<List<DocFileEntity>>

    @Query("SELECT * FROM doc_file ORDER BY createdAt DESC")
    fun observeAllDocs(): Flow<List<DocFileEntity>>

    @Query("SELECT * FROM doc_file WHERE sectionId = :sectionId ORDER BY createdAt DESC")
    suspend fun getDocs(sectionId: String): List<DocFileEntity>

    @Query("SELECT * FROM doc_file ORDER BY createdAt DESC")
    suspend fun getAllDocs(): List<DocFileEntity>

    @Query("SELECT * FROM doc_file WHERE id = :id")
    suspend fun getDoc(id: String): DocFileEntity?

    @Upsert
    suspend fun upsertDoc(doc: DocFileEntity)

    @Upsert
    suspend fun upsertDocs(docs: List<DocFileEntity>)

    @Query("DELETE FROM doc_file WHERE id = :id")
    suspend fun deleteDoc(id: String)

    @Query("DELETE FROM doc_file")
    suspend fun clearDocs()
}
