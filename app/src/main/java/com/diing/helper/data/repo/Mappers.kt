package com.diing.helper.data.repo

import com.diing.helper.data.db.CourseEntity
import com.diing.helper.data.db.PeriodTimeEntity
import com.diing.helper.data.db.SemesterEntity
import com.diing.helper.domain.CourseSlot
import com.diing.helper.domain.PeriodTime
import com.diing.helper.domain.Semester

fun CourseEntity.toDomain(): CourseSlot = CourseSlot(
    id = id,
    name = name,
    weeks = weeks.toSet(),
    dayOfWeek = dayOfWeek,
    startPeriod = startPeriod,
    endPeriod = endPeriod,
    location = location,
    teacher = teacher,
    color = color,
    createdAt = createdAt
)

fun CourseSlot.toEntity(): CourseEntity = CourseEntity(
    id = id,
    name = name,
    weeks = weeks.sorted(),
    dayOfWeek = dayOfWeek,
    startPeriod = startPeriod,
    endPeriod = endPeriod,
    location = location,
    teacher = teacher,
    color = color,
    createdAt = createdAt
)

fun SemesterEntity.toDomain(): Semester = Semester(
    firstWeekStartEpochDay = firstWeekStartEpochDay,
    totalWeeks = totalWeeks,
    cellHeightDp = cellHeightDp,
    manualCurrentWeek = manualCurrentWeek,
    configured = configured
)

fun Semester.toEntity(): SemesterEntity = SemesterEntity(
    id = 1,
    firstWeekStartEpochDay = firstWeekStartEpochDay,
    totalWeeks = totalWeeks,
    cellHeightDp = cellHeightDp,
    manualCurrentWeek = manualCurrentWeek,
    configured = configured
)

fun PeriodTimeEntity.toDomain(): PeriodTime = PeriodTime(
    index = periodIndex,
    startMinute = startMinute,
    endMinute = endMinute
)

fun PeriodTime.toEntity(): PeriodTimeEntity = PeriodTimeEntity(
    periodIndex = index,
    startMinute = startMinute,
    endMinute = endMinute
)
