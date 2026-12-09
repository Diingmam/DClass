@file:OptIn(ExperimentalMaterial3Api::class)

package com.diing.helper.feature.schedule

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diing.helper.AppGraph
import com.diing.helper.domain.CourseSlot
import com.diing.helper.domain.PeriodTime
import com.diing.helper.domain.WeekCalculator
import com.diing.helper.ui.AppleDialog
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.AppleSecondaryButton
import com.diing.helper.ui.AppleTextField
import com.diing.helper.ui.CardWhite
import com.diing.helper.ui.ConfirmDialog
import com.diing.helper.ui.CourseColors
import com.diing.helper.ui.Primary
import com.diing.helper.ui.SimpleTopBar
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.Warn
import com.diing.helper.ui.appleCard
import com.diing.helper.ui.glassSurface
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun CourseEditScreen(courseId: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semester by AppGraph.courseRepo.semester.collectAsStateWithLifecycle(null)
    val periods by AppGraph.courseRepo.periods.collectAsStateWithLifecycle(emptyList())
    val totalWeeks = semester?.totalWeeks ?: 20

    var name by remember { mutableStateOf("") }
    var weeks by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var dayOfWeek by remember { mutableStateOf(1) }
    var startPeriod by remember { mutableStateOf(1) }
    var endPeriod by remember { mutableStateOf(1) }
    var location by remember { mutableStateOf("") }
    var teacher by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(CourseColors.first()) }
    var createdAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var weekDialog by remember { mutableStateOf(false) }
    var conflictDialog by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(courseId == null) }

    LaunchedEffect(courseId) {
        if (courseId != null) {
            val c = AppGraph.courseRepo.getCoursesNow().firstOrNull { it.id == courseId }
            if (c != null) {
                name = c.name
                weeks = c.weeks
                dayOfWeek = c.dayOfWeek
                startPeriod = c.startPeriod
                endPeriod = c.endPeriod
                location = c.location
                teacher = c.teacher
                color = c.color
                createdAt = c.createdAt
            }
            loaded = true
        }
    }

    suspend fun doSave() {
        val slot = CourseSlot(
            id = courseId ?: UUID.randomUUID().toString(),
            name = name.trim(),
            weeks = weeks,
            dayOfWeek = dayOfWeek,
            startPeriod = startPeriod,
            endPeriod = endPeriod,
            location = location.trim(),
            teacher = teacher.trim(),
            color = color,
            createdAt = createdAt
        )
        AppGraph.courseRepo.saveCourse(slot)
        onBack()
    }

    fun checkAndSave() {
        if (name.isBlank()) {
            Toast.makeText(context, "请填写课程名称", Toast.LENGTH_SHORT).show()
            return
        }
        if (weeks.isEmpty()) {
            Toast.makeText(context, "请至少选择一个上课周次", Toast.LENGTH_SHORT).show()
            return
        }
        if (startPeriod > endPeriod) {
            Toast.makeText(context, "起始节不能晚于结束节", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val all = AppGraph.courseRepo.getCoursesNow()
            val conflict = all.any { c ->
                c.id != courseId &&
                    c.dayOfWeek == dayOfWeek &&
                    c.weeks.intersect(weeks).isNotEmpty() &&
                    !(c.endPeriod < startPeriod || c.startPeriod > endPeriod)
            }
            if (conflict) {
                conflictDialog = true
            } else {
                doSave()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(
            title = if (courseId == null) "添加课程" else "编辑课程",
            onBack = onBack,
            actions = {
                EditPillAction(text = "保存", onClick = { checkAndSave() })
            }
        )
        if (!loaded) {
            Box(Modifier.fillMaxSize())
            return@Column
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            AppleTextField(
                value = name,
                onValueChange = { if (it.length <= 20) name = it },
                label = { Text("课程名称") },
                placeholder = { Text("例如：诊断学") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))

            SectionBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("上课周次", fontSize = 13.sp, color = TextMain)
                        Text(
                            if (weeks.isEmpty()) "未选择" else weeksSummary(weeks),
                            fontSize = 11.sp,
                            color = TextSub
                        )
                    }
                    EditPillAction(text = "选择", onClick = { weekDialog = true })
                }
            }
            Spacer(Modifier.height(12.dp))

            SectionBox {
                Text("星期", fontSize = 13.sp, color = TextMain)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { day ->
                        val selected = day == dayOfWeek
                        Box(
                            Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (selected) Primary
                                    else if (com.diing.helper.ui.IsDark) Color.White.copy(alpha = 0.07f)
                                    else Color.Black.copy(alpha = 0.045f)
                                )
                                .clickable { dayOfWeek = day },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                WeekCalculator.dayLabel(day),
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) Color.White else TextMain
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("节次", fontSize = 13.sp, color = TextMain, modifier = Modifier.width(44.dp))
                    PeriodDropdown("起始", startPeriod, periods) {
                        startPeriod = it
                        if (endPeriod < it) endPeriod = it
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("-", color = TextSub)
                    Spacer(Modifier.width(10.dp))
                    PeriodDropdown("结束", endPeriod, periods) {
                        endPeriod = it
                        if (startPeriod > it) startPeriod = it
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            AppleTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("上课地点") },
                placeholder = { Text("例如：综合楼 302") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            AppleTextField(
                value = teacher,
                onValueChange = { teacher = it },
                label = { Text("老师姓名（选填）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))

            SectionBox {
                Text("课程颜色", fontSize = 13.sp, color = TextMain)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CourseColors.forEach { hex ->
                        val selected = hex == color
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor("#$hex")))
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) TextMain else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { color = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
        }
        ApplePrimaryButton(
            text = "保存课程",
            onClick = { checkAndSave() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        )
    }

    if (weekDialog) {
        WeekSelectDialog(
            totalWeeks = totalWeeks,
            selected = weeks,
            onDismiss = { weekDialog = false },
            onConfirm = {
                weeks = it
                weekDialog = false
            }
        )
    }

    if (conflictDialog) {
        ConfirmDialog(
            title = "时间冲突",
            message = "该时间与已有课程重叠，仍要保存吗？保存后课表上会出现橙色冲突提示。",
            confirmText = "仍要保存",
            onConfirm = {
                conflictDialog = false
                scope.launch { doSave() }
            },
            onDismiss = { conflictDialog = false }
        )
    }
}

private fun weeksSummary(weeks: Set<Int>): String {
    val sorted = weeks.sorted()
    if (sorted.isEmpty()) return "未选择"
    val parts = mutableListOf<String>()
    var start = sorted.first()
    var prev = sorted.first()
    for (w in sorted.drop(1)) {
        if (w == prev + 1) {
            prev = w
        } else {
            parts.add(if (start == prev) "$start" else "$start-$prev")
            start = w
            prev = w
        }
    }
    parts.add(if (start == prev) "$start" else "$start-$prev")
    return "第" + parts.joinToString("、") + "周"
}

@Composable
private fun SectionBox(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .appleCard()
            .padding(16.dp)
    ) {
        Column { content() }
    }
}

@Composable
private fun PeriodDropdown(label: String, selected: Int, periods: List<PeriodTime>, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .glassSurface(
                    shape = RoundedCornerShape(14.dp),
                    tint = com.diing.helper.ui.GlassFill,
                    blur = false
                )
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("第${selected}节", fontSize = 12.sp, color = TextMain)
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = TextSub,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(18.dp),
            containerColor = CardWhite,
            tonalElevation = 0.dp,
            shadowElevation = 14.dp
        ) {
            periods.forEach { p ->
                DropdownMenuItem(
                    text = {
                        Text(
                            "第${p.index}节  ${p.startText}-${p.endText}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextMain
                        )
                    },
                    onClick = {
                        onSelect(p.index)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun EditPillAction(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .glassSurface(shape = RoundedCornerShape(14.dp), tint = Primary.copy(alpha = 0.12f), blur = false)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Primary)
    }
}

@Composable
private fun EditSmallPill(text: String, color: Color = Primary, onClick: () -> Unit) {
    Box(
        Modifier
            .glassSurface(shape = RoundedCornerShape(11.dp), tint = color.copy(alpha = 0.10f), blur = false)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = color)
    }
}

@Composable
private fun WeekSelectDialog(
    totalWeeks: Int,
    selected: Set<Int>,
    onDismiss: () -> Unit,
    onConfirm: (Set<Int>) -> Unit
) {
    var current by remember { mutableStateOf(selected) }
    AppleDialog(onDismiss = onDismiss) {
        Text("选择上课周次", style = MaterialTheme.typography.titleLarge, color = TextMain)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditSmallPill(text = "全选", onClick = { current = (1..totalWeeks).toSet() })
            EditSmallPill(text = "清空", color = TextSub, onClick = { current = emptySet() })
        }
        Spacer(Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val rows = (totalWeeks + 4) / 5
            for (r in 0 until rows) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in 0 until 5) {
                        val week = r * 5 + c + 1
                        if (week <= totalWeeks) {
                            val isOn = week in current
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        if (isOn) Primary
                                        else if (com.diing.helper.ui.IsDark) Color.White.copy(alpha = 0.07f)
                                        else Color.Black.copy(alpha = 0.045f)
                                    )
                                    .clickable {
                                        current = if (isOn) current - week else current + week
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "$week",
                                    fontSize = 12.sp,
                                    fontWeight = if (isOn) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isOn) Color.White else TextMain
                                )
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppleSecondaryButton(
                text = "取消",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            ApplePrimaryButton(
                text = "确定",
                onClick = { onConfirm(current) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
