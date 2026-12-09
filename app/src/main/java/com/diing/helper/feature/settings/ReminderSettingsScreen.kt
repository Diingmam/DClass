@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.diing.helper.feature.settings

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diing.helper.AppGraph
import com.diing.helper.data.prefs.AppSettings
import com.diing.helper.notify.AutoModeScheduler
import com.diing.helper.notify.ScheduleRefreshCoordinator
import com.diing.helper.ui.AppleDialog
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.AppleRadio
import com.diing.helper.ui.AppleSecondaryButton
import com.diing.helper.ui.AppleTextField
import com.diing.helper.ui.AppleToggle
import com.diing.helper.ui.CardWhite
import com.diing.helper.ui.Divider
import com.diing.helper.ui.Primary
import com.diing.helper.ui.SimpleTopBar
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.Warn
import com.diing.helper.ui.appleCard
import kotlinx.coroutines.launch

private data class AutoModeOption(val value: String, val label: String, val desc: String)

private val AUTO_MODES = listOf(
    AutoModeOption("OFF", "关闭", "不自动切换系统模式"),
    AutoModeOption("DND", "勿扰模式", "上课时切到优先打扰，下课后恢复"),
    AutoModeOption("SILENT", "静音模式", "上课时静音，下课后恢复响铃")
)

@Composable
fun ReminderSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(AppSettings())

    var showLeadDialog by remember { mutableStateOf(false) }
    var showAutoDialog by remember { mutableStateOf(false) }
    var permissionDialog by remember { mutableStateOf<String?>(null) }
    var permissionRefresh by remember { mutableIntStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissionRefresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRefresh++
        if (!granted) {
            permissionDialog = "notification"
        } else if (!hasExactAlarm(context)) {
            permissionDialog = "exact"
        } else {
            scope.launch {
                AppGraph.settings.setReminderEnabled(true)
                ScheduleRefreshCoordinator.request(context)
            }
        }
    }

    fun saveReminderEnabled(enabled: Boolean) {
        scope.launch {
            AppGraph.settings.setReminderEnabled(enabled)
            ScheduleRefreshCoordinator.request(context)
        }
    }

    fun tryEnableReminder() {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                permissionDialog = "notification"
            }
            return
        }
        if (!hasExactAlarm(context)) {
            permissionDialog = "exact"
            return
        }
        saveReminderEnabled(true)
    }

    fun applyAutoMode(mode: String) {
        if (mode == "OFF") {
            AutoModeScheduler.restore(context, settings.autoControlMode)
            scope.launch {
                AppGraph.settings.setAutoControlMode("OFF")
                AutoModeScheduler.reschedule(context)
            }
            return
        }
        if (!hasExactAlarm(context)) {
            permissionDialog = "exact"
            return
        }
        if (!hasDndAccess(context)) {
            permissionDialog = "dnd"
            return
        }
        scope.launch {
            AppGraph.settings.setAutoControlMode(mode)
            AutoModeScheduler.reschedule(context)
        }
    }

    val notificationOn = remember(permissionRefresh) {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val exactOn = remember(permissionRefresh) { hasExactAlarm(context) }
    val dndOn = remember(permissionRefresh) { hasDndAccess(context) }
    val batteryOn = remember(permissionRefresh) { hasBatteryIgnore(context) }
    val autoLabel = AUTO_MODES.firstOrNull { it.value == settings.autoControlMode }?.label ?: "关闭"

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = "课程提醒设置", onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(6.dp))

            SectionTitle("常规")
            Column(
                Modifier
                    .fillMaxWidth()
                    .appleCard(shape = RoundedCornerShape(20.dp))
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("课程提醒", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                        Text("课前按设定时间弹出胶囊通知", fontSize = 11.sp, color = TextSub)
                    }
                    AppleToggle(
                        checked = settings.reminderEnabled,
                        onCheckedChange = { target ->
                            if (target) tryEnableReminder() else saveReminderEnabled(false)
                        }
                    )
                }
                HorizontalDivider(color = Divider)
                ReminderRow(
                    title = "提前提醒时间",
                    value = "${settings.reminderLeadMinutes} 分钟"
                ) { showLeadDialog = true }
                HorizontalDivider(color = Divider)
                ReminderRow(
                    title = "上课自动模式",
                    value = autoLabel
                ) { showAutoDialog = true }
                HorizontalDivider(color = Divider)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("兼容穿戴设备同步通知", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                        Text(
                            "Android 16 实时通知与部分手环同步软件存在冲突；开启后更偏向兼容同步",
                            fontSize = 10.sp,
                            color = TextSub
                        )
                    }
                    AppleToggle(
                        checked = settings.compatWearableSync,
                        onCheckedChange = { checked ->
                            scope.launch {
                                AppGraph.settings.setCompatWearableSync(checked)
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            SectionTitle("权限")
            Column(
                Modifier
                    .fillMaxWidth()
                    .appleCard(shape = RoundedCornerShape(20.dp))
            ) {
                PermissionRow("通知权限", notificationOn) {
                    if (!notificationOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openAppNotificationSettings(context)
                    }
                }
                HorizontalDivider(color = Divider)
                PermissionRow("精确闹钟权限", exactOn) {
                    openExactAlarmSettings(context)
                }
                HorizontalDivider(color = Divider)
                PermissionRow("勿扰模式权限", dndOn) {
                    openDndSettings(context)
                }
                HorizontalDivider(color = Divider)
                PermissionRow("忽略电池优化", batteryOn) {
                    requestIgnoreBattery(context)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "上课自动模式需要「精确闹钟」和「勿扰模式权限」。",
                fontSize = 11.sp,
                color = TextSub
            )
            Spacer(Modifier.height(30.dp))
        }
    }

    if (showLeadDialog) {
        var text by remember { mutableStateOf(settings.reminderLeadMinutes.toString()) }
        val minutes = text.toIntOrNull()
        val valid = minutes != null && minutes in 0..60
        AppleDialog(onDismiss = { showLeadDialog = false }) {
            Text("设置提前提醒时间", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(10.dp))
            Text("范围 0~60 分钟，0 表示上课时提醒。", fontSize = 12.sp, color = TextSub)
            Spacer(Modifier.height(12.dp))
            AppleTextField(
                value = text,
                onValueChange = { input ->
                    if (input.length <= 3 && input.all { it.isDigit() }) text = input
                },
                singleLine = true,
                isError = !valid,
                label = { Text("分钟") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            if (!valid) {
                Spacer(Modifier.height(6.dp))
                Text("请输入 0~60 的整数", fontSize = 11.sp, color = Warn)
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppleSecondaryButton(
                    text = "取消",
                    onClick = { showLeadDialog = false },
                    modifier = Modifier.weight(1f)
                )
                ApplePrimaryButton(
                    text = "确定",
                    onClick = {
                        minutes?.let { value ->
                            showLeadDialog = false
                            scope.launch {
                                AppGraph.settings.setReminderLeadMinutes(value)
                                ScheduleRefreshCoordinator.request(context)
                            }
                        }
                    },
                    enabled = valid,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showAutoDialog) {
        var selected by remember { mutableStateOf(settings.autoControlMode) }
        AppleDialog(onDismiss = { showAutoDialog = false }) {
            Text("上课自动模式", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = TextMain)
            Spacer(Modifier.height(12.dp))
            AUTO_MODES.forEach { option ->
                val isSelected = selected == option.value
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) Primary.copy(alpha = 0.10f)
                            else Color.Transparent
                        )
                        .clickable { selected = option.value }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppleRadio(
                        selected = isSelected,
                        onClick = { selected = option.value }
                    )
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(option.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                        Text(option.desc, fontSize = 11.sp, color = TextSub)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppleSecondaryButton(
                    text = "取消",
                    onClick = { showAutoDialog = false },
                    modifier = Modifier.weight(1f)
                )
                ApplePrimaryButton(
                    text = "确定",
                    onClick = {
                        showAutoDialog = false
                        applyAutoMode(selected)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    permissionDialog?.let { type ->
        val title = when (type) {
            "exact" -> "需要精确闹钟权限"
            "dnd" -> "需要勿扰模式权限"
            else -> "需要通知权限"
        }
        val message = when (type) {
            "exact" -> "没有精确闹钟权限，提醒可能延迟几分钟。请在系统设置里允许本应用使用精确闹钟。"
            "dnd" -> "上课自动模式需要勿扰模式权限，请在系统设置里允许本应用修改勿扰状态。"
            else -> "没有通知权限，课前提醒弹不出来。请在系统设置里允许本应用发送通知。"
        }
        com.diing.helper.ui.AppleConfirmDialog(
            title = title,
            message = message,
            confirmText = "去设置",
            onDismiss = { permissionDialog = null },
            onConfirm = {
                permissionDialog = null
                when (type) {
                    "exact" -> openExactAlarmSettings(context)
                    "dnd" -> openDndSettings(context)
                    else -> openAppNotificationSettings(context)
                }
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextSub,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun ReminderRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 14.sp, color = TextMain, modifier = Modifier.weight(1f))
        Text(value, fontSize = 12.sp, color = TextSub)
        Spacer(Modifier.width(6.dp))
        Text("›", fontSize = 18.sp, color = TextSub)
    }
}

@Composable
private fun PermissionRow(title: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 14.sp, color = TextMain, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (granted) com.diing.helper.ui.Success.copy(alpha = 0.13f)
                    else com.diing.helper.ui.WarnSoft
                )
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                if (granted) "已授权" else "未授权",
                fontSize = 10.sp,
                color = if (granted) com.diing.helper.ui.Success else Warn,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.width(8.dp))
        Text("›", fontSize = 18.sp, color = TextSub)
    }
}

private fun hasExactAlarm(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
}

private fun hasDndAccess(context: Context): Boolean =
    context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

private fun hasBatteryIgnore(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

private fun openDndSettings(context: Context) {
    val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure { openAppDetail(context) }
}
