package com.diing.helper.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "course")
data class CourseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val weeks: List<Int>,
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val location: String,
    val teacher: String,
    val color: String,
    val createdAt: Long
)

@Serializable
@Entity(tableName = "period_time")
data class PeriodTimeEntity(
    @PrimaryKey val periodIndex: Int,
    val startMinute: Int,
    val endMinute: Int
)

@Serializable
@Entity(tableName = "semester")
data class SemesterEntity(
    @PrimaryKey val id: Int = 1,
    val firstWeekStartEpochDay: Long,
    val totalWeeks: Int,
    val cellHeightDp: Int,
    val manualCurrentWeek: Int?,
    val configured: Boolean
)

@Serializable
@Entity(
    tableName = "todo",
    indices = [Index(value = ["dateEpochDay", "done"])]
)
data class TodoEntity(
    @PrimaryKey val id: String,
    val content: String,
    val dateEpochDay: Long,
    val timeMinutes: Int?,
    val done: Boolean,
    val carriedOver: Boolean,
    val sourceTodoId: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
@Entity(tableName = "workout_day")
data class WorkoutDayEntity(
    @PrimaryKey val dayOfWeek: Int,
    val bodyPart: String,
    val enabled: Boolean
)

@Serializable
@Entity(tableName = "exercise")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val dayOfWeek: Int,
    val name: String,
    val sets: Int,
    val reps: Int,
    val weight: Double,
    val orderIndex: Int
)

@Serializable
@Entity(tableName = "workout_record")
data class WorkoutRecordEntity(
    @PrimaryKey val id: String,
    val dateEpochDay: Long,
    val bodyPart: String,
    val completed: Boolean,
    val totalVolume: Double,
    val snapshotJson: String,
    val createdAt: Long
)

@Serializable
@Entity(tableName = "workout_plan")
data class WorkoutPlanEntity(
    @PrimaryKey val dateEpochDay: Long,
    val bodyParts: List<String>,
    val enabled: Boolean,
    val updatedAt: Long
)

@Serializable
@Entity(
    tableName = "workout_plan_exercise",
    indices = [Index("dateEpochDay")]
)
data class WorkoutPlanExerciseEntity(
    @PrimaryKey val id: String,
    val dateEpochDay: Long,
    val name: String,
    val sets: Int,
    val reps: Int,
    val weight: Double,
    val orderIndex: Int
)

@Serializable
@Entity(tableName = "memo")
data class MemoEntity(
    @PrimaryKey val id: String,
    val content: String,
    val tags: List<String>,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
@Entity(tableName = "star", indices = [Index(value = ["type", "targetId"], unique = true)])
data class StarEntity(
    @PrimaryKey val id: String,
    val type: String,
    val targetId: String,
    val createdAt: Long
)

@Serializable
@Entity(tableName = "album_section")
data class AlbumSectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val coverFile: String?,
    val orderIndex: Int
)

@Serializable
@Entity(tableName = "photo", indices = [Index("sectionId")])
data class PhotoEntity(
    @PrimaryKey val id: String,
    val sectionId: String,
    val fileName: String,
    val createdAt: Long
)

@Serializable
@Entity(tableName = "file_section")
data class FileSectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val orderIndex: Int
)

@Serializable
@Entity(tableName = "doc_file", indices = [Index("sectionId")])
data class DocFileEntity(
    @PrimaryKey val id: String,
    val sectionId: String,
    val originalName: String,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String,
    val source: String,
    val createdAt: Long
)

@Serializable
@Entity(tableName = "conflict_pref")
data class ConflictPrefEntity(
    @PrimaryKey val slotKey: String,
    val courseId: String
)

@Entity(
    tableName = "password_entry",
    indices = [Index(value = ["domain", "account"], unique = true)]
)
data class PasswordEntryEntity(
    @PrimaryKey val id: String,
    val siteName: String,
    val url: String,
    val domain: String,
    val account: String,
    val passwordCipher: String,
    val note: String,
    val source: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "login_memory")
data class LoginMemoryEntity(
    @PrimaryKey val scene: String,
    val enabled: Boolean,
    val siteName: String,
    val url: String,
    val domain: String,
    val account: String,
    val passwordEntryId: String?,
    val updatedAt: Long
)
