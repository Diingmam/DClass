package com.diing.helper.data.repo

import android.content.Context
import android.net.Uri
import com.diing.helper.data.db.AlbumSectionEntity
import com.diing.helper.data.db.AppDatabase
import com.diing.helper.data.db.ConflictPrefEntity
import com.diing.helper.data.db.CourseEntity
import com.diing.helper.data.db.DocFileEntity
import com.diing.helper.data.db.ExerciseEntity
import com.diing.helper.data.db.FileSectionEntity
import com.diing.helper.data.db.MemoEntity
import com.diing.helper.data.db.PeriodTimeEntity
import com.diing.helper.data.db.PhotoEntity
import com.diing.helper.data.db.SemesterEntity
import com.diing.helper.data.db.StarEntity
import com.diing.helper.data.db.TodoEntity
import com.diing.helper.data.db.WorkoutDayEntity
import com.diing.helper.data.db.WorkoutPlanEntity
import com.diing.helper.data.db.WorkoutPlanExerciseEntity
import com.diing.helper.data.db.WorkoutRecordEntity
import com.diing.helper.data.prefs.SettingsStore
import com.diing.helper.notify.ScheduleRefreshCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

const val BACKUP_FORMAT_VERSION = 1

@Serializable
data class BackupManifest(
    val formatVersion: Int = BACKUP_FORMAT_VERSION,
    val appVersion: String = "1.0",
    val exportedAt: Long = 0L,
    val totalWeeks: Int = 0,
    val firstWeekStartEpochDay: Long = 0L
)

@Serializable
data class DbDump(
    val courses: List<CourseEntity> = emptyList(),
    val periods: List<PeriodTimeEntity> = emptyList(),
    val semester: SemesterEntity? = null,
    val todos: List<TodoEntity> = emptyList(),
    val workoutDays: List<WorkoutDayEntity> = emptyList(),
    val exercises: List<ExerciseEntity> = emptyList(),
    val records: List<WorkoutRecordEntity> = emptyList(),
    val workoutPlans: List<WorkoutPlanEntity> = emptyList(),
    val workoutPlanExercises: List<WorkoutPlanExerciseEntity> = emptyList(),
    val memos: List<MemoEntity> = emptyList(),
    val stars: List<StarEntity> = emptyList(),
    val albumSections: List<AlbumSectionEntity> = emptyList(),
    val photos: List<PhotoEntity> = emptyList(),
    val fileSections: List<FileSectionEntity> = emptyList(),
    val docs: List<DocFileEntity> = emptyList(),
    val conflictPrefs: List<ConflictPrefEntity> = emptyList()
)

data class BackupSummary(val courses: Int, val photos: Int, val docs: Int, val bytes: Long)

class BackupRepo(
    private val context: Context,
    private val db: AppDatabase,
    private val courseRepo: CourseRepo,
    private val planRepo: PlanRepo,
    private val materialRepo: MaterialRepo,
    private val settings: SettingsStore
) {
    private val json = Json { prettyPrint = false; ignoreUnknownKeys = true }
    private val courseDao = db.courseDao()
    private val settingsDao = db.settingsDao()
    private val planDao = db.planDao()
    private val materialDao = db.materialDao()

    suspend fun buildDump(): DbDump = DbDump(
        courses = courseDao.getAll(),
        periods = settingsDao.getPeriods(),
        semester = settingsDao.getSemester(),
        todos = planDao.getAllTodos(),
        workoutDays = planDao.getWorkoutDays(),
        exercises = planDao.getExercises(),
        records = planDao.getRecords(),
        workoutPlans = planDao.getWorkoutPlans(),
        workoutPlanExercises = planDao.getWorkoutPlanExercises(),
        memos = planDao.getMemos(),
        stars = planDao.getStars(),
        albumSections = materialDao.getAlbumSections(),
        photos = materialDao.getAllPhotos(),
        fileSections = materialDao.getFileSections(),
        docs = materialDao.getAllDocs(),
        conflictPrefs = settingsDao.getConflictPrefs()
    )

    suspend fun exportTo(uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val dump = buildDump()
        val semester = dump.semester
        val manifest = BackupManifest(
            formatVersion = BACKUP_FORMAT_VERSION,
            appVersion = "1.0",
            exportedAt = System.currentTimeMillis(),
            totalWeeks = semester?.totalWeeks ?: 0,
            firstWeekStartEpochDay = semester?.firstWeekStartEpochDay ?: 0L
        )
        var bytes = 0L
        val out: OutputStream = context.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("无法写入备份文件")
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("data.json"))
            zip.write(json.encodeToString(dump).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            val photosDir = materialRepo.photoFile("x").parentFile
            val docsDir = materialRepo.docFile("x").parentFile
            photosDir?.listFiles()?.forEach { file ->
                if (file.isFile) {
                    zip.putNextEntry(ZipEntry("media/photos/${file.name}"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    bytes += file.length()
                }
            }
            docsDir?.listFiles()?.forEach { file ->
                if (file.isFile) {
                    zip.putNextEntry(ZipEntry("media/files/${file.name}"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    bytes += file.length()
                }
            }
        }
        settings.setLastBackupAt(System.currentTimeMillis())
        BackupSummary(dump.courses.size, dump.photos.size, dump.docs.size, bytes)
    }

    suspend fun importFrom(uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "backup_import").apply {
            deleteRecursively()
            mkdirs()
        }
        val input: InputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("无法读取备份文件")
        var manifest: BackupManifest? = null
        var dump: DbDump? = null
        ZipInputStream(input.buffered()).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                if (name.contains("..")) throw IllegalStateException("备份文件内容非法")
                when {
                    name == "manifest.json" -> {
                        manifest = json.decodeFromString<BackupManifest>(zip.readBytes().toString(Charsets.UTF_8))
                    }
                    name == "data.json" -> {
                        dump = json.decodeFromString<DbDump>(zip.readBytes().toString(Charsets.UTF_8))
                    }
                    name.startsWith("media/") && !entry.isDirectory -> {
                        val target = File(tempDir, name)
                        target.parentFile?.mkdirs()
                        target.outputStream().use { zip.copyTo(it) }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val m = manifest ?: throw IllegalStateException("备份文件已损坏：缺少 manifest.json")
        if (m.formatVersion != BACKUP_FORMAT_VERSION) {
            throw IllegalStateException("备份版本不兼容（v${m.formatVersion}）")
        }
        val d = dump ?: throw IllegalStateException("备份文件已损坏：缺少 data.json")

        // 校验通过后再清空现有数据
        clearAll()

        courseDao.upsertAll(d.courses)
        settingsDao.upsertPeriods(d.periods)
        d.semester?.let { settingsDao.upsertSemester(it) }
        planDao.upsertTodos(d.todos)
        planDao.upsertWorkoutDays(d.workoutDays)
        d.exercises.forEach { planDao.upsertExercise(it) }
        planDao.upsertRecordList(d.records)
        planDao.upsertWorkoutPlans(d.workoutPlans)
        planDao.upsertWorkoutPlanExercises(d.workoutPlanExercises)
        d.memos.forEach { planDao.upsertMemo(it) }
        d.stars.forEach { planDao.upsertStar(it) }
        d.albumSections.forEach { materialDao.upsertAlbumSection(it) }
        materialDao.upsertPhotos(d.photos)
        d.fileSections.forEach { materialDao.upsertFileSection(it) }
        materialDao.upsertDocs(d.docs)
        d.conflictPrefs.forEach { settingsDao.upsertConflictPref(it) }

        // 还原媒体文件
        val photosTarget = materialRepo.photoFile("x").parentFile
        val docsTarget = materialRepo.docFile("x").parentFile
        photosTarget?.deleteRecursively()
        docsTarget?.deleteRecursively()
        photosTarget?.mkdirs()
        docsTarget?.mkdirs()
        File(tempDir, "media/photos").listFiles()?.forEach { it.copyTo(File(photosTarget, it.name), overwrite = true) }
        File(tempDir, "media/files").listFiles()?.forEach { it.copyTo(File(docsTarget, it.name), overwrite = true) }
        tempDir.deleteRecursively()

        // 备份恢复绕过了 CourseRepo，这里显式触发同一套对账，避免旧闹钟/旧小组件。
        ScheduleRefreshCoordinator.request(context)
        settings.setLastBackupAt(System.currentTimeMillis())
        BackupSummary(d.courses.size, d.photos.size, d.docs.size, 0L)
    }

    private suspend fun clearAll() {
        courseDao.clear()
        settingsDao.clearPeriods()
        settingsDao.clearConflictPrefs()
        planDao.clearTodos()
        planDao.clearExercises()
        planDao.clearRecords()
        planDao.clearWorkoutPlans()
        planDao.clearWorkoutPlanExercises()
        planDao.clearMemos()
        planDao.clearStars()
        materialDao.clearPhotos()
        materialDao.clearDocs()
        materialDao.clearAlbumSections()
        materialDao.clearFileSections()
    }
}
