/*
 * 移植自拾光课程表（ShiGuangSchedule）
 * https://github.com/ShiGuangSchedule/shiguangschedule
 * Copyright (C) 2025 XingHeYuZhuan
 * Licensed under the Apache License, Version 2.0
 */
package com.diing.helper.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 拾光课程表（ShiGuangSchedule，Apache-2.0）课表导入协议的数据层。
 *
 * 只移植“适配脚本 -> JSON -> 课程”这一段：
 * - JS 侧通过 window.shiguangBridgePromise.saveImportedCourses(json) 回传；
 * - Native 侧用这里的 DTO 反序列化，再映射成本应用的 [ImportedCourse]。
 *
 * 参考：
 * shared/src/commonMain/kotlin/com/xingheyuzhuan/shiguangschedule/
 *   ui/schoolselection/web/WebBridgeProtocol.kt
 *   data/model/CourseImportExport.kt
 */
object ShiguangImport {

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    @Serializable
    data class Message(
        val action: String,
        val callbackId: String? = null,
        val payload: String? = null
    )

    @Serializable
    data class ToastPayload(val message: String)

    @Serializable
    data class AlertPayload(
        val titleText: String,
        val contentText: String,
        val confirmText: String? = null
    )

    @Serializable
    data class PromptPayload(
        val titleText: String,
        val tipText: String,
        val defaultText: String = "",
        val validatorJsFunction: String? = null
    )

    @Serializable
    data class SelectionPayload(
        val titleText: String,
        val itemsJsonString: String,
        val defaultSelectedIndex: Int = -1
    )

    @Serializable
    data class CoursesPayload(val coursesJsonString: String)

    @Serializable
    data class ConfigPayload(val configJsonString: String)

    @Serializable
    data class TimeSlotsPayload(val timeSlotsJsonString: String)

    /** 拾光适配脚本的单门课程结构，字段名与 CourseImportExport.ImportCourseJsonModel 对齐 */
    @Serializable
    data class CourseJson(
        val name: String = "",
        val teacher: String = "",
        val position: String = "",
        val day: Int = 0,
        val startSection: Int? = null,
        val endSection: Int? = null,
        val weeks: List<Int> = emptyList(),
        val isCustomTime: Boolean = false,
        val customStartTime: String? = null,
        val customEndTime: String? = null,
        val color: Int? = null,
        val remark: String? = null,
        val credit: Float? = null
    )

    @Serializable
    data class ConfigJson(
        val semesterStartDate: String? = null,
        val semesterTotalWeeks: Int = 20,
        val defaultClassDuration: Int = 45,
        val defaultBreakDuration: Int = 10,
        val firstDayOfWeek: Int = 1
    )

    @Serializable
    data class TimeSlotJson(
        val number: Int,
        val startTime: String,
        val endTime: String,
        val alias: String? = null
    )

    data class CourseParseResult(
        val courses: List<ImportedCourse>,
        val skipped: Int
    )

    /**
     * 把适配脚本的课程 JSON 转成本应用课程。
     * 无法落到固定节次网格的课（自定义时间且没有节次）会被跳过并计数。
     */
    fun parseCourses(coursesJson: String): CourseParseResult {
        val raw = runCatching {
            json.decodeFromString<List<CourseJson>>(coursesJson)
        }.getOrElse { return CourseParseResult(emptyList(), 0) }

        var skipped = 0
        val out = raw.mapNotNull { c ->
            val start = c.startSection ?: 0
            val end = c.endSection ?: start
            val weeks = c.weeks.filter { it in 1..30 }.distinct().sorted().toSet()
            val valid = c.name.isNotBlank() &&
                c.day in 1..7 &&
                start in 1..30 &&
                end >= start &&
                weeks.isNotEmpty()
            if (!valid) {
                skipped++
                null
            } else {
                ImportedCourse(
                    name = c.name.trim(),
                    weeks = weeks,
                    dayOfWeek = c.day,
                    startPeriod = start,
                    endPeriod = end,
                    location = c.position.trim(),
                    teacher = c.teacher.trim()
                )
            }
        }.distinctBy {
            "${it.name}|${it.dayOfWeek}|${it.startPeriod}|${it.endPeriod}|${it.weeks.joinToString(",")}"
        }
        return CourseParseResult(out, skipped)
    }

    data class SemesterPatch(
        val firstWeekStartEpochDay: Long?,
        val totalWeeks: Int?
    )

    /** 解析 saveCourseConfig；日期用 ISO yyyy-MM-dd，解析失败只取总周数 */
    fun parseConfig(configJson: String): SemesterPatch? {
        val raw = runCatching { json.decodeFromString<ConfigJson>(configJson) }.getOrNull() ?: return null
        val epoch = raw.semesterStartDate?.let { text ->
            val date = text.trim().take(10)
            runCatching { java.time.LocalDate.parse(date).toEpochDay() }.getOrNull()
        }
        val weeks = raw.semesterTotalWeeks.takeIf { it in 1..30 }
        if (epoch == null && weeks == null) return null
        return SemesterPatch(epoch, weeks)
    }

    /** 解析 savePresetTimeSlots；坏数据整条丢弃，不覆盖现有作息 */
    fun parseTimeSlots(timeSlotsJson: String): List<PeriodTime> {
        val raw = runCatching { json.decodeFromString<List<TimeSlotJson>>(timeSlotsJson) }.getOrDefault(emptyList())
        return raw.mapNotNull { slot ->
            val start = parseMinute(slot.startTime)
            val end = parseMinute(slot.endTime)
            if (slot.number < 1 || start == null || end == null || end <= start) null
            else PeriodTime(slot.number, start, end)
        }.distinctBy { it.index }.sortedBy { it.index }
    }

    /** "08:00" / "08:00:00" -> 480；只认 0..23:0..59 */
    fun parseMinute(text: String): Int? {
        val m = Regex("^(\\d{1,2}):(\\d{2})(?::\\d{2})?$").find(text.trim()) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || min !in 0..59) return null
        return h * 60 + min
    }
}
