package com.diing.helper.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.diing.helper.data.db.AlbumSectionEntity
import com.diing.helper.data.db.AppDatabase
import com.diing.helper.data.db.ConflictPrefEntity
import com.diing.helper.data.db.Converters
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** 用真实的 v2 数据库结构验证 2→3 迁移，不依赖模拟器里碰巧是新装环境。 */
@RunWith(AndroidJUnit4::class)
class PasswordBookMigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dbName = "app.db"

    @After
    fun cleanUp() {
        context.deleteDatabase(dbName)
    }

    @Test
    fun migratingFromV2KeepsExistingDataAndAddsCredentialTables() {
        context.deleteDatabase(dbName)

        val legacy = Room.databaseBuilder(context, LegacyDatabase::class.java, dbName).build()
        legacy.openHelper.writableDatabase.execSQL(
            "INSERT INTO memo (id, content, tags, createdAt, updatedAt) " +
                "VALUES ('m1', '迁移前备忘', '[]', 1, 1)"
        )
        legacy.close()

        val upgraded = AppDatabase.build(context)
        try {
            val memoContent = upgraded.openHelper.writableDatabase.query(
                "SELECT content FROM memo WHERE id = 'm1'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                cursor.getString(0)
            }
            assertEquals("迁移前备忘", memoContent)

            val tables = upgraded.openHelper.writableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type='table'"
            ).use { cursor ->
                buildSet {
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }
            assertTrue(tables.contains("password_entry"))
            assertTrue(tables.contains("login_memory"))
        } finally {
            upgraded.close()
        }
    }
}

@Database(
    entities = [
        CourseEntity::class,
        PeriodTimeEntity::class,
        SemesterEntity::class,
        TodoEntity::class,
        WorkoutDayEntity::class,
        ExerciseEntity::class,
        WorkoutRecordEntity::class,
        WorkoutPlanEntity::class,
        WorkoutPlanExerciseEntity::class,
        MemoEntity::class,
        StarEntity::class,
        AlbumSectionEntity::class,
        PhotoEntity::class,
        FileSectionEntity::class,
        DocFileEntity::class,
        ConflictPrefEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class LegacyDatabase : RoomDatabase()
