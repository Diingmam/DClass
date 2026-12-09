@file:OptIn(ExperimentalMaterial3Api::class)

package com.diing.helper.feature.schedule

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diing.helper.AppGraph
import com.diing.helper.data.prefs.AppSettings
import com.diing.helper.domain.PeriodTime
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.AppleSecondaryButton
import com.diing.helper.ui.CardWhite
import com.diing.helper.ui.ConfirmDialog
import com.diing.helper.ui.Divider
import androidx.compose.ui.graphics.Color
import com.diing.helper.ui.Primary
import com.diing.helper.ui.SimpleTopBar
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.Warn
import com.diing.helper.ui.appleCard
import com.diing.helper.ui.glassSurface
import com.diing.helper.feature.update.UpdateCenter
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private const val DEFAULT_CELL_HEIGHT_DP = 56

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenPeriodTable: () -> Unit,
    onOpenSemester: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenPermission: () -> Unit,
    onOpenReminderSettings: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val periods by AppGraph.courseRepo.periods.collectAsStateWithLifecycle(emptyList())
    val semester by AppGraph.courseRepo.semester.collectAsStateWithLifecycle(null)
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(AppSettings())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = "设置", onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            SettingsRow(
                title = "上课时间表",
                value = "共 ${periods.size} 节",
                onClick = onOpenPeriodTable
            )
            SettingsRow(
                title = "学期设置",
                value = semester?.let {
                    "第1周 " + LocalDate.ofEpochDay(it.firstWeekStartEpochDay).format(DateTimeFormatter.ofPattern("yyyy/M/d")) +
                        " · 共${it.totalWeeks}周"
                } ?: "未设置",
                onClick = onOpenSemester
            )
            val backupStale = settings.lastBackupAt == 0L ||
                System.currentTimeMillis() - settings.lastBackupAt > 30L * 24 * 60 * 60 * 1000
            SettingsRow(
                title = "外观与主题",
                value = when (settings.themeMode) {
                    "light" -> "浅色"
                    "dark" -> "深色"
                    else -> "跟随系统"
                },
                onClick = onOpenAppearance
            )
            SettingsRow(
                title = "数据备份",
                value = if (settings.lastBackupAt == 0L) "还没有备份过" else "上次备份 " +
                    LocalDateTime.ofEpochSecond(settings.lastBackupAt / 1000, 0, java.time.ZoneOffset.ofHours(8))
                        .format(DateTimeFormatter.ofPattern("M/d HH:mm")),
                warn = backupStale,
                onClick = onOpenBackup
            )
            SettingsRow(
                title = "课程提醒",
                value = if (!settings.reminderEnabled) {
                    "已关闭"
                } else {
                    "已开启 · 提前 ${settings.reminderLeadMinutes} 分钟"
                },
                onClick = onOpenReminderSettings
            )
            SettingsRow(
                title = "权限与通知",
                value = "通知 / 精确闹钟 / 后台运行",
                onClick = onOpenPermission
            )
            SettingsRow(
                title = "检查更新",
                value = "当前 v" + com.diing.helper.BuildConfig.VERSION_NAME,
                onClick = { UpdateCenter.check(context, scope) }
            )
            SettingsRow(
                title = "关于",
                value = "D课表 v" + com.diing.helper.BuildConfig.VERSION_NAME + " · 作者 Diingman",
                onClick = onOpenAbout
            )
            Spacer(Modifier.height(20.dp))
            Text(
                "所有数据只保存在这台手机上，卸载 App 会一并删除，请定期导出备份。",
                fontSize = 11.sp,
                color = TextSub
            )
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun SettingsPillAction(
    text: String,
    quiet: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .glassSurface(
                shape = RoundedCornerShape(14.dp),
                tint = if (quiet) com.diing.helper.ui.GlassFill else Primary.copy(alpha = 0.12f),
                blur = false
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (quiet) TextSub else Primary
        )
    }
}

@Composable
private fun SettingsRow(title: String, value: String, warn: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .appleCard(shape = RoundedCornerShape(18.dp), onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            if (value.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(value, fontSize = 12.sp, color = if (warn) Warn else TextSub)
            }
        }
        Text("›", fontSize = 20.sp, color = TextSub)
    }
    Spacer(Modifier.height(9.dp))
}

@Composable
fun PeriodTableScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dbPeriods by AppGraph.courseRepo.periods.collectAsStateWithLifecycle(emptyList())
    var periods by remember { mutableStateOf<List<PeriodTime>>(emptyList()) }
    var deleteIndex by remember { mutableStateOf<Int?>(null) }
    var deleteDropCount by remember { mutableIntStateOf(0) }
    var resetConfirm by remember { mutableStateOf(false) }
    var resetHasFullSnapshot by remember { mutableStateOf(false) }
    var resetHasRestoreData by remember { mutableStateOf(false) }

    LaunchedEffect(dbPeriods) {
        periods = dbPeriods
    }

    fun pickTime(initial: Int, onPick: (Int) -> Unit) {
        TimePickerDialog(
            context,
            { _, hour, minute -> onPick(hour * 60 + minute) },
            initial / 60,
            initial % 60,
            true
        ).show()
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(
            title = "上课时间表",
            onBack = onBack,
            actions = {
                SettingsPillAction(text = "恢复默认", quiet = true, onClick = {
                    scope.launch {
                        resetHasFullSnapshot = AppGraph.courseRepo.hasPeriodDeleteSnapshot()
                        resetHasRestoreData =
                            resetHasFullSnapshot || AppGraph.courseRepo.hasPeriodRestoreData()
                        resetConfirm = true
                    }
                })
                Spacer(Modifier.width(6.dp))
                SettingsPillAction(text = "保存", onClick = {
                    scope.launch {
                        AppGraph.courseRepo.savePeriods(periods)
                        onBack()
                    }
                })
            }
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            periods.forEach { p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .appleCard(shape = RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("第${p.index}节", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextMain, modifier = Modifier.width(56.dp))
                    TimeChip(p.startText) { pickTime(p.startMinute) { minutes ->
                        periods = periods.map { if (it.index == p.index) it.copy(startMinute = minutes) else it }
                    } }
                    Text("-", color = TextSub, modifier = Modifier.padding(horizontal = 6.dp))
                    TimeChip(p.endText) { pickTime(p.endMinute) { minutes ->
                        periods = periods.map { if (it.index == p.index) it.copy(endMinute = minutes) else it }
                    } }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = {
                        scope.launch {
                            deleteDropCount = AppGraph.courseRepo.previewDeletePeriod(p.index).dropped.size
                            deleteIndex = p.index
                        }
                    }) {
                        Icon(Icons.Filled.Delete, contentDescription = "删除", tint = Warn, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            SettingsPillAction(
                text = "添加一节",
                onClick = {
                    val last = periods.maxOfOrNull { it.endMinute } ?: (8 * 60)
                    periods = periods + PeriodTime((periods.maxOfOrNull { it.index } ?: 0) + 1, last + 60, last + 100)
                }
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "删除中间某一节后，后面的节次会自动前移，已绑定在其后的课程也会跟着顺延。",
                fontSize = 11.sp,
                color = TextSub
            )
            Spacer(Modifier.height(30.dp))
        }
    }

    if (resetConfirm) {
        ConfirmDialog(
            title = when {
                resetHasFullSnapshot -> "恢复删除前的课表？"
                resetHasRestoreData -> "恢复删除记录和默认时间？"
                else -> "恢复默认上课时间？"
            },
            message = when {
                resetHasFullSnapshot ->
                    "将恢复删除前的节次和全部课程，被顺延或缩短的课程也会还原。此操作会直接更新课表主页。"
                resetHasRestoreData ->
                    "将恢复默认的 12 节课时间，并找回之前因删除节次被移除的课程。此操作会直接更新课表主页。"
                else ->
                    "将恢复为默认的 12 节课时间，不会改动现有课程。此操作会直接更新课表主页。"
            },
            confirmText = "恢复",
            onConfirm = {
                resetConfirm = false
                scope.launch {
                    val restoredSnapshot = AppGraph.courseRepo.resetPeriodsToDefault()
                    periods = AppGraph.courseRepo.getPeriodsNow()
                    val toastText = when {
                        restoredSnapshot -> "已恢复删除前的节次和课程"
                        resetHasRestoreData -> "已恢复默认 12 节时间和被移除的课程"
                        else -> "已恢复默认 12 节时间"
                    }
                    Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { resetConfirm = false }
        )
    }

    deleteIndex?.let { index ->
        val deleteMessage = if (deleteDropCount > 0) {
            "有 ${deleteDropCount} 门课正好落在这一节，删除该节，课程也会随之删除，确定要删除吗？"
        } else {
            "删除后，第${index}节之后的课程将顺延重新编号，确定删除吗？"
        }
        ConfirmDialog(
            title = "删除第${index}节",
            message = deleteMessage,
            confirmText = "删除",
            onConfirm = {
                deleteIndex = null
                scope.launch {
                    runCatching { AppGraph.courseRepo.savePeriods(periods) }
                    AppGraph.courseRepo.deletePeriod(index)
                    periods = AppGraph.courseRepo.getPeriodsNow()
                }
            },
            onDismiss = { deleteIndex = null }
        )
    }
}

@Composable
private fun TimeChip(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .glassSurface(
                shape = RoundedCornerShape(12.dp),
                tint = com.diing.helper.ui.GlassFill,
                blur = false
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    ) {
        Text(text, fontSize = 12.sp, color = TextMain)
    }
}

@Composable
fun SemesterScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semester by AppGraph.courseRepo.semester.collectAsStateWithLifecycle(null)
    var firstWeekEpoch by remember { mutableStateOf(LocalDate.now().toEpochDay()) }
    var totalWeeks by remember { mutableIntStateOf(20) }
    var cellHeight by remember { mutableIntStateOf(56) }

    LaunchedEffect(semester) {
        semester?.let {
            firstWeekEpoch = it.firstWeekStartEpochDay
            totalWeeks = it.totalWeeks
            cellHeight = it.cellHeightDp
        }
    }

    fun pickDate() {
        val date = LocalDate.ofEpochDay(firstWeekEpoch)
        DatePickerDialog(
            context,
            { _, year, month, day ->
                firstWeekEpoch = LocalDate.of(year, month + 1, day)
                    .with(DayOfWeek.MONDAY)
                    .toEpochDay()
            },
            date.year,
            date.monthValue - 1,
            date.dayOfMonth
        ).show()
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(
            title = "学期设置",
            onBack = onBack,
            actions = {
                SettingsPillAction(text = "保存", onClick = {
                    val s = semester
                    if (s != null) {
                        scope.launch {
                            AppGraph.courseRepo.updateSemester(
                                s.copy(
                                    firstWeekStartEpochDay = firstWeekEpoch,
                                    totalWeeks = totalWeeks,
                                    cellHeightDp = cellHeight,
                                    configured = true
                                )
                            )
                            onBack()
                        }
                    }
                })
            }
        )
        Column(Modifier.padding(16.dp)) {
            SettingCard(title = "第 1 周第一天") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        LocalDate.ofEpochDay(firstWeekEpoch).format(DateTimeFormatter.ofPattern("yyyy年M月d日")),
                        fontSize = 14.sp,
                        color = TextMain,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        Modifier
                            .glassSurface(
                                shape = RoundedCornerShape(14.dp),
                                tint = com.diing.helper.ui.GlassFill,
                                blur = false
                            )
                            .clickable { pickDate() }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text("选择", color = Primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(
                    "选哪天都行，统一按该日期所在周的周一计算",
                    fontSize = 11.sp,
                    color = TextSub
                )
            }
            Spacer(Modifier.height(12.dp))
            SettingCard(title = "学期总周数") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepButton("-") { if (totalWeeks > 1) totalWeeks -= 1 }
                    Text(
                        "$totalWeeks 周",
                        fontSize = 15.sp,
                        color = TextMain,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    StepButton("+") { if (totalWeeks < 30) totalWeeks += 1 }
                }
            }
            Spacer(Modifier.height(12.dp))
            SettingCard(title = "课程格子高度") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$cellHeight dp", fontSize = 14.sp, color = TextMain)
                    Spacer(Modifier.weight(1f))
                    SettingsPillAction(
                        text = "恢复默认",
                        quiet = true,
                        onClick = {
                            cellHeight = DEFAULT_CELL_HEIGHT_DP
                            Toast.makeText(context, "已恢复默认 $DEFAULT_CELL_HEIGHT_DP dp，请点击右上角保存", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
                Slider(
                    value = cellHeight.toFloat(),
                    onValueChange = { cellHeight = it.toInt() },
                    valueRange = 44f..88f,
                    steps = 43,
                    colors = SliderDefaults.colors(
                        thumbColor = Primary,
                        activeTrackColor = Primary,
                        activeTickColor = Color.Transparent,
                        inactiveTrackColor = Primary.copy(alpha = 0.16f),
                        inactiveTickColor = Color.Transparent
                    )
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height((cellHeight / 2).dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Primary.copy(alpha = 0.15f))
                )
            }
        }
    }
}

@Composable
private fun SettingCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .appleCard(shape = RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextSub)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun StepButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .glassSurface(
                shape = RoundedCornerShape(12.dp),
                tint = com.diing.helper.ui.GlassFill,
                blur = false
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 19.sp, fontWeight = FontWeight.Medium, color = TextMain)
    }
}

@Composable
fun BackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(AppSettings())
    var busy by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                runCatching { AppGraph.backupRepo.exportTo(uri) }
                    .onSuccess {
                        Toast.makeText(context, "备份完成：${it.courses} 门课程、${it.photos} 张照片、${it.docs} 个文件", Toast.LENGTH_LONG).show()
                    }
                    .onFailure { Toast.makeText(context, "备份失败：${it.message}", Toast.LENGTH_LONG).show() }
                busy = false
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingImport = uri
    }

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = "数据备份", onBack = onBack)
        Column(Modifier.padding(16.dp)) {
            Text(
                if (settings.lastBackupAt == 0L) "还没有备份过" else "上次备份：" + LocalDateTime
                    .ofEpochSecond(settings.lastBackupAt / 1000, 0, java.time.ZoneOffset.ofHours(8))
                    .format(DateTimeFormatter.ofPattern("yyyy/M/d HH:mm")),
                fontSize = 13.sp,
                color = if (settings.lastBackupAt == 0L) Warn else TextMain
            )
            Spacer(Modifier.height(16.dp))
            ApplePrimaryButton(
                text = "导出备份",
                onClick = {
                    val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
                    exportLauncher.launch("课表备份_$stamp.zip")
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            AppleSecondaryButton(
                text = "导入备份",
                onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            )
            if (busy) {
                Spacer(Modifier.height(12.dp))
                Text("正在处理…", fontSize = 12.sp, color = TextSub)
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "备份是一个 zip 文件，里面包含全部课程、计划、资料索引和照片原件。恢复时会覆盖当前全部数据，请谨慎操作。",
                fontSize = 11.sp,
                color = TextSub
            )
        }
    }

    pendingImport?.let { uri ->
        ConfirmDialog(
            title = "导入备份",
            message = "导入后将覆盖当前全部数据，且不可撤销，是否继续？",
            confirmText = "覆盖导入",
            onConfirm = {
                pendingImport = null
                scope.launch {
                    busy = true
                    runCatching { AppGraph.backupRepo.importFrom(uri) }
                        .onSuccess {
                            Toast.makeText(context, "已恢复 ${it.courses} 门课程", Toast.LENGTH_LONG).show()
                        }
                        .onFailure { Toast.makeText(context, "导入失败：${it.message}", Toast.LENGTH_LONG).show() }
                    busy = false
                    onBack()
                }
            },
            onDismiss = { pendingImport = null }
        )
    }
}
