package com.diing.helper.data.repo

import androidx.room.withTransaction
import com.diing.helper.data.db.AppDatabase
import com.diing.helper.data.db.ConflictPrefEntity
import com.diing.helper.data.db.CourseEntity
import com.diing.helper.data.db.PeriodTimeEntity
import com.diing.helper.data.db.SemesterEntity
import com.diing.helper.data.prefs.SettingsStore
import com.diing.helper.domain.CourseSlot
import com.diing.helper.domain.PeriodRenumber
import com.diing.helper.domain.PeriodTime
import com.diing.helper.domain.Semester
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate

@Serializable
private data class PeriodDeleteSnapshot(
    val periods: List<PeriodTimeEntity>,
    val courses: List<CourseEntity>
)

class CourseRepo(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val onScheduleChanged: (() -> Unit)? = null
) {

    private val courseDao = db.courseDao()
    private val settingsDao = db.settingsDao()
    private val json = Json { ignoreUnknownKeys = true }

    private fun notifyScheduleChanged() {
        onScheduleChanged?.invoke()
    }

    val courses: Flow<List<CourseSlot>> =
        courseDao.observeAll().map { list -> list.map { it.toDomain() } }

    val semester: Flow<Semester?> =
        settingsDao.observeSemester().map { it?.toDomain() }

    val periods: Flow<List<PeriodTime>> =
        settingsDao.observePeriods().map { list -> list.map { it.toDomain() } }

    val conflictPrefs: Flow<Map<String, String>> =
        settingsDao.observeConflictPrefs().map { list -> list.associate { it.slotKey to it.courseId } }

    suspend fun ensureInitialized() {
        if (settingsDao.getSemester() == null) {
            val monday = LocalDate.now().with(DayOfWeek.MONDAY)
            settingsDao.upsertSemester(
                SemesterEntity(
                    id = 1,
                    firstWeekStartEpochDay = monday.toEpochDay(),
                    totalWeeks = 20,
                    cellHeightDp = 56,
                    manualCurrentWeek = null,
                    configured = false
                )
            )
        }
        if (settingsDao.getPeriods().isEmpty()) {
            settingsDao.upsertPeriods(PeriodRenumber.defaultPeriods().map { it.toEntity() })
        }
        // 初始化默认值时也走 App 启动后的统一刷新入口，避免这里和 App.onCreate
        // 各触发一次重排，造成重复的闹钟对账和小组件刷新。
    }

    suspend fun getSemesterNow(): Semester? = settingsDao.getSemester()?.toDomain()

    suspend fun getPeriodsNow(): List<PeriodTime> = settingsDao.getPeriods().map { it.toDomain() }

    suspend fun getCoursesNow(): List<CourseSlot> = courseDao.getAll().map { it.toDomain() }

    suspend fun getConflictPrefsNow(): Map<String, String> =
        settingsDao.getConflictPrefs().associate { it.slotKey to it.courseId }

    suspend fun saveCourse(course: CourseSlot) {
        courseDao.upsert(course.toEntity())
        notifyScheduleChanged()
    }

    suspend fun saveCourses(courses: List<CourseSlot>) {
        courseDao.upsertAll(courses.map { it.toEntity() })
        notifyScheduleChanged()
    }

    suspend fun deleteCourse(id: String) {
        courseDao.deleteById(id)
        notifyScheduleChanged()
    }

    suspend fun replaceAllCourses(courses: List<CourseSlot>) {
        db.withTransaction {
            courseDao.clear()
            courseDao.upsertAll(courses.map { it.toEntity() })
        }
        notifyScheduleChanged()
    }

    suspend fun updateSemester(semester: Semester) {
        settingsDao.upsertSemester(semester.toEntity())
        notifyScheduleChanged()
    }

    suspend fun savePeriods(periods: List<PeriodTime>) {
        db.withTransaction {
            settingsDao.clearPeriods()
            settingsDao.upsertPeriods(periods.map { it.toEntity() })
        }
        notifyScheduleChanged()
    }

    suspend fun previewDeletePeriod(index: Int): PeriodRenumber.Result {
        val periods = getPeriodsNow()
        val courses = getCoursesNow()
        return PeriodRenumber.delete(periods, courses, index)
    }

    suspend fun deletePeriod(index: Int): PeriodRenumber.Result {
        val (result, snapshot) = db.withTransaction {
            val periods = settingsDao.getPeriods().map { it.toDomain() }
            val courses = courseDao.getAll().map { it.toDomain() }
            val result = PeriodRenumber.delete(periods, courses, index)
            val snapshot = PeriodDeleteSnapshot(
                periods = periods.map { it.toEntity() },
                courses = courses.map { it.toEntity() }
            )
            settingsDao.clearPeriods()
            settingsDao.upsertPeriods(result.periods.map { it.toEntity() })
            courseDao.clear()
            courseDao.upsertAll(result.courses.map { it.toEntity() })
            result to snapshot
        }
        // 保留第一次删除前的完整快照；连续删除多节后，一次“恢复默认”可全部还原
        runCatching {
            if (readPeriodDeleteSnapshot() == null) {
                settings.savePeriodDeleteSnapshot(json.encodeToString(snapshot))
            }
        }
        // 保留被移除课程的旧备份，兼容旧版本产生的数据
        if (result.dropped.isNotEmpty()) {
            runCatching {
                val backup = mergeDroppedBackup(readDroppedBackup(), result.dropped)
                settings.saveDroppedCoursesBackup(json.encodeToString(backup.map { it.toEntity() }))
            }
        }
        notifyScheduleChanged()
        return result
    }

    /** 是否存在删除节次前的完整快照 */
    suspend fun hasPeriodDeleteSnapshot(): Boolean = readPeriodDeleteSnapshot() != null

    /** 是否存在可以恢复的删除记录 */
    suspend fun hasPeriodRestoreData(): Boolean =
        readPeriodDeleteSnapshot() != null || readDroppedBackup().isNotEmpty()

    /**
     * 恢复默认 12 节时间；如果有删除快照，则把删除前的节次和课程完整还原。
     * 返回 true 表示完整快照已还原，false 表示只恢复了默认节次（可能含旧版课程备份）。
     */
    suspend fun resetPeriodsToDefault(): Boolean {
        val snapshot = readPeriodDeleteSnapshot()
        if (snapshot != null) {
            val legacyBackup = readDroppedBackup()
            db.withTransaction {
                settingsDao.clearPeriods()
                settingsDao.upsertPeriods(snapshot.periods)
                // 旧版本只备份了被移除的课程，这里先补回，再用完整快照覆盖
                if (legacyBackup.isNotEmpty()) courseDao.upsertAll(legacyBackup.map { it.toEntity() })
                // 不删除删除后新增的课程，只按 id 覆盖回删除前的课程
                courseDao.upsertAll(snapshot.courses)
            }
            settings.clearPeriodDeleteSnapshot()
            settings.clearDroppedCoursesBackup()
            notifyScheduleChanged()
            return true
        }

        val backup = readDroppedBackup()
        db.withTransaction {
            settingsDao.clearPeriods()
            settingsDao.upsertPeriods(PeriodRenumber.defaultPeriods().map { it.toEntity() })
            if (backup.isNotEmpty()) courseDao.upsertAll(backup.map { it.toEntity() })
        }
        settings.clearPeriodDeleteSnapshot()
        settings.clearDroppedCoursesBackup()
        notifyScheduleChanged()
        return false
    }

    private suspend fun readPeriodDeleteSnapshot(): PeriodDeleteSnapshot? {
        val raw = settings.readPeriodDeleteSnapshot()
        if (raw.isBlank()) return null
        return runCatching {
            json.decodeFromString<PeriodDeleteSnapshot>(raw)
        }.getOrNull()
    }

    private suspend fun readDroppedBackup(): List<CourseSlot> {
        val raw = settings.readDroppedCoursesBackup()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<CourseEntity>>(raw).map { it.toDomain() }
        }.getOrDefault(emptyList())
    }

    internal companion object {
        /** 按课程 id 合并备份，后写入的覆盖已存在的同 id 课程 */
        fun mergeDroppedBackup(
            existing: List<CourseSlot>,
            incoming: List<CourseSlot>
        ): List<CourseSlot> {
            val merged = existing.associateBy { it.id }.toMutableMap()
            incoming.forEach { merged[it.id] = it }
            return merged.values.toList()
        }
    }

    suspend fun setConflictPref(slotKey: String, courseId: String) {
        settingsDao.upsertConflictPref(ConflictPrefEntity(slotKey, courseId))
    }

    suspend fun replaceAllPeriods(periods: List<PeriodTimeEntity>) {
        settingsDao.clearPeriods()
        settingsDao.upsertPeriods(periods)
        notifyScheduleChanged()
    }

    suspend fun replaceSemester(entity: SemesterEntity) {
        settingsDao.upsertSemester(entity)
        notifyScheduleChanged()
    }

    suspend fun replaceConflictPrefs(list: List<ConflictPrefEntity>) {
        settingsDao.clearConflictPrefs()
        list.forEach { settingsDao.upsertConflictPref(it) }
    }

    suspend fun clearAllCourses() {
        db.withTransaction {
            courseDao.clear()
            settingsDao.clearConflictPrefs()
        }
        notifyScheduleChanged()
    }

    suspend fun deleteCourseAndPrefs(id: String) {
        db.withTransaction {
            courseDao.deleteById(id)
        }
        notifyScheduleChanged()
    }
}
