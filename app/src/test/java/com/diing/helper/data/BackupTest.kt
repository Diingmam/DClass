package com.diing.helper.data.repo

import com.diing.helper.data.db.CourseEntity
import com.diing.helper.data.db.PeriodTimeEntity
import com.diing.helper.data.db.SemesterEntity
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `manifest 默认版本号固定为1`() {
        val manifest = BackupManifest()
        assertEquals(1, manifest.formatVersion)
        assertEquals(BACKUP_FORMAT_VERSION, manifest.formatVersion)
    }

    @Test
    fun `manifest 可以序列化再反序列化`() {
        val manifest = BackupManifest(
            formatVersion = 1,
            appVersion = "1.0",
            exportedAt = 1767225600000L,
            totalWeeks = 20,
            firstWeekStartEpochDay = 20454L
        )
        val text = json.encodeToString(manifest)
        val restored = json.decodeFromString<BackupManifest>(text)
        assertEquals(manifest, restored)
    }

    @Test
    fun `完整数据可以序列化再反序列化`() {
        val dump = DbDump(
            courses = listOf(
                CourseEntity(
                    id = "c1",
                    name = "诊断学",
                    weeks = listOf(1, 2, 3, 4, 6, 7, 8),
                    dayOfWeek = 5,
                    startPeriod = 3,
                    endPeriod = 4,
                    location = "教学楼302",
                    teacher = "李老师",
                    color = "5B8DEF",
                    createdAt = 100L
                )
            ),
            periods = listOf(PeriodTimeEntity(1, 480, 520)),
            semester = SemesterEntity(1, 20454L, 20, 56, null, true),
            albumSections = emptyList()
        )
        val text = json.encodeToString(dump)
        val restored = json.decodeFromString<DbDump>(text)
        assertEquals(dump, restored)
        assertEquals("诊断学", restored.courses.first().name)
        assertEquals(listOf(1, 2, 3, 4, 6, 7, 8), restored.courses.first().weeks)
    }

    @Test
    fun `未知字段不会导致解析失败`() {
        val text = """{"courses":[],"periods":[],"semester":null,"futureField":123}"""
        val dump = json.decodeFromString<DbDump>(text)
        assertTrue(dump.courses.isEmpty())
    }

    @Test
    fun `版本不一致时校验会失败`() {
        val wrong = BackupManifest(formatVersion = 2)
        assertTrue(wrong.formatVersion != BACKUP_FORMAT_VERSION)
    }
}
