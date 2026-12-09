package com.diing.helper.data

import com.diing.helper.data.repo.CourseRepo
import com.diing.helper.domain.CourseSlot
import org.junit.Assert.assertEquals
import org.junit.Test

class CourseRepoBackupTest {

    private fun course(id: String, name: String) = CourseSlot(
        id = id,
        name = name,
        weeks = (1..16).toSet(),
        dayOfWeek = 1,
        startPeriod = 3,
        endPeriod = 3,
        location = "",
        teacher = "",
        color = "5B8DEF",
        createdAt = 0
    )

    @Test
    fun `空备份并入新课程后保留新课程`() {
        val merged = CourseRepo.mergeDroppedBackup(emptyList(), listOf(course("a", "语文")))
        assertEquals(1, merged.size)
        assertEquals("a", merged.first().id)
    }

    @Test
    fun `不同 id 的课程合并后都保留`() {
        val merged = CourseRepo.mergeDroppedBackup(
            listOf(course("a", "语文")),
            listOf(course("b", "数学"))
        )
        assertEquals(2, merged.size)
    }

    @Test
    fun `同 id 新课程覆盖旧备份`() {
        val merged = CourseRepo.mergeDroppedBackup(
            listOf(course("a", "旧名")),
            listOf(course("a", "新名"))
        )
        assertEquals(1, merged.size)
        assertEquals("新名", merged.first().name)
    }
}
