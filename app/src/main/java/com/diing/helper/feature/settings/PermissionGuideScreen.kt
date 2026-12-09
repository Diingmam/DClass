
package com.diing.helper.feature.settings

import android.Manifest
import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.core.app.NotificationManagerCompat
import com.diing.helper.AppGraph
import com.diing.helper.ui.ApplePrimaryButton
import com.diing.helper.ui.CardWhite
import com.diing.helper.ui.Primary
import com.diing.helper.ui.SimpleTopBar
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub
import com.diing.helper.ui.Warn
import com.diing.helper.ui.appleCard
import com.diing.helper.ui.glassSurface
import kotlinx.coroutines.launch

private data class PermissionItem(
    val title: String,
    val desc: String,
    val granted: Boolean,
    val action: () -> Unit,
    val actionLabel: String = "去设置"
)

@Composable
fun PermissionGuideScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshKey by remember { mutableStateOf(0) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refreshKey++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshKey++ }

    val items = buildList {
        add(
            PermissionItem(
                title = "通知权限",
                desc = "没有通知权限，课前提醒弹不出来",
                granted = NotificationManagerCompat.from(context).areNotificationsEnabled(),
                action = {
                    // 已经开启时再调 RequestPermission 系统不会弹窗，launcher 立即返回，
                    // 看起来就像「点查看没反应」。已开启就直接进系统通知设置。
                    if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                        openAppNotificationSettings(context)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openAppNotificationSettings(context)
                    }
                }
            )
        )
        add(
            PermissionItem(
                title = "精确闹钟",
                desc = "允许按时触发提醒，不然可能延迟几分钟",
                granted = exactAlarmGranted(context),
                action = { openExactAlarmSettings(context) }
            )
        )
        add(
            PermissionItem(
                title = "后台运行（耗电管理）",
                desc = "ColorOS 禁止第三方直达。打开应用详情后点『耗电管理』，选『完全允许后台行为』。",
                granted = batteryIgnored(context),
                action = { requestIgnoreBattery(context) },
                actionLabel = "应用详情"
            )
        )
        add(
            PermissionItem(
                title = "自启动",
                desc = "ColorOS 自启动页受系统保护。设置 → 应用 → 自启动 → 打开 D课表。",
                granted = false,
                action = { openAutoStart(context) },
                actionLabel = "打开设置"
            )
        )
    }

    // 读取一次以触发重组
    val key = refreshKey

    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = "权限与通知", onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Text(
                "下面四项不设置好，课前提醒可能收不到。点每一项右边的按钮去系统里打开。",
                fontSize = 12.sp,
                color = TextSub
            )
            Spacer(Modifier.height(14.dp))
            items.forEach { item ->
                PermissionRow(item = item, refreshKey = key)
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "设置完之后回到这个页面，状态会自动刷新。",
                fontSize = 11.sp,
                color = TextSub
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "（若要使用上课提醒及桌面小组件自动更新课程进度，则4项设置均需打开，其中后台运行怕耗电可选系统推荐的智能优化后台运行，总之不禁后台即可，本应用参考OPPO进行设置。）",
                fontSize = 11.sp,
                lineHeight = 17.sp,
                color = TextSub
            )
            Spacer(Modifier.height(30.dp))
        }
        ApplePrimaryButton(
            text = "完成，进入 App",
            onClick = {
                scope.launch {
                    AppGraph.settings.setPermissionGuideDone(true)
                }
                onBack()
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        )
    }
}

@Composable
private fun PermissionRow(item: PermissionItem, refreshKey: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .appleCard(shape = RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (item.granted) com.diing.helper.ui.Success.copy(alpha = 0.13f)
                            else com.diing.helper.ui.WarnSoft
                        )
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        if (item.granted) "已开启" else "未开启",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (item.granted) com.diing.helper.ui.Success else Warn
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(item.desc, fontSize = 11.5.sp, lineHeight = 17.sp, color = TextSub)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .glassSurface(
                    shape = RoundedCornerShape(14.dp),
                    tint = com.diing.helper.ui.GlassFill,
                    blur = false
                )
                .clickable(onClick = item.action)
                .padding(horizontal = 14.dp, vertical = 9.dp)
        ) {
            Text(
                if (item.granted) "查看" else item.actionLabel,
                color = Primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

internal fun exactAlarmGranted(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val am = context.getSystemService(AlarmManager::class.java)
    return am.canScheduleExactAlarms()
}

internal fun batteryIgnored(context: Context): Boolean {
    val pm = context.getSystemService(PowerManager::class.java)
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

internal fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { openAppDetail(context) }
}

internal fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            .setData(Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure { openAppDetail(context) }
    } else {
        openAppDetail(context)
    }
}

internal fun requestIgnoreBattery(context: Context) {
    val isOppo = Build.MANUFACTURER.equals("OPPO", true) ||
        Build.MANUFACTURER.equals("realme", true) ||
        Build.MANUFACTURER.equals("OnePlus", true)
    if (isOppo) {
        // 实测 ColorOS 16 的 PowerControlActivity 需要 com.oplus.permission.safe.SETTINGS
        // （signature|privileged），第三方 App 和 adb shell 都进不去。这里不再尝试
        // 一串会落到错误页面的 Intent，只打开应用详情并明确告诉下一步点哪里。
        Toast.makeText(
            context,
            "打开后点『耗电管理』，选择『完全允许后台行为』",
            Toast.LENGTH_LONG
        ).show()
        openAppDetail(context)
        return
    }
    val pm = context.getSystemService(PowerManager::class.java)
    if (pm.isIgnoringBatteryOptimizations(context.packageName)) {
        openBatteryOptimizationSettings(context)
        return
    }
    val request = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        .setData(Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(request) }.onFailure {
        openBatteryOptimizationSettings(context)
    }
}

private fun openBatteryOptimizationPage(context: Context): Boolean {
    val packageUri = Uri.parse("package:${context.packageName}")
    val candidates = listOf(
        ComponentName(
            "com.android.settings",
            "com.android.settings.Settings\$BatteryOptimizationActivity"
        ),
        ComponentName(
            "com.android.settings",
            "com.android.settings.Settings\$HighPowerApplicationsActivity"
        )
    )
    for (component in candidates) {
        val intent = Intent().setComponent(component)
            .setData(packageUri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isSuccess) return true
    }
    return false
}

private fun tryOppoBatteryPage(context: Context): Boolean {
    val candidates = listOf(
        ComponentName(
            "com.coloros.oppoguardelf",
            "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"
        ),
        ComponentName(
            "com.oplus.battery",
            "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"
        )
    )
    for (component in candidates) {
        val intent = Intent().setComponent(component)
            .putExtra("pkgName", context.packageName)
            .putExtra("packageName", context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isSuccess) return true
    }
    return false
}

internal fun openBatteryOptimizationSettings(context: Context) {
    if (openBatteryOptimizationPage(context)) return
    if (tryOppoBatteryPage(context)) return
    val isOppo = Build.MANUFACTURER.equals("OPPO", true) ||
        Build.MANUFACTURER.equals("realme", true) ||
        Build.MANUFACTURER.equals("OnePlus", true)
    if (isOppo) {
        // 不再回退到 ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS：
        // ColorOS 16 会把它路由成「应用的电池使用情况」。
        openAppDetail(context)
        return
    }
    val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(fallback) }.onFailure { openAppDetail(context) }
}

private fun openAutoStart(context: Context) {
    val isOppo = Build.MANUFACTURER.equals("OPPO", true) ||
        Build.MANUFACTURER.equals("realme", true) ||
        Build.MANUFACTURER.equals("OnePlus", true)
    if (isOppo) {
        // ColorOS 16 的 StartupAppListActivity 需要 oplus.permission.OPLUS_COMPONENT_SAFE
        // （signature），第三方 App 无法启动，连系统设置搜索也不接受 query 预填。
        // 不再盲目试十几个组件，直接打开设置首页并给出最短路径。
        Toast.makeText(
            context,
            "设置 → 应用 → 自启动 → 打开 D课表",
            Toast.LENGTH_LONG
        ).show()
        val settings = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(settings) }.onFailure { openAppDetail(context) }
        return
    }
    val candidates = listOf(
        ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        ComponentName("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
        ComponentName("com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity"),
        ComponentName("com.oplus.safecenter", "com.oplus.safecenter.startupapp.view.StartupAppListActivity"),
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivityForExternal"),
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivityForLauncher"),
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivityForIcon"),
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivityForOneKey"),
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivityForOneKeyForExternal"),
        ComponentName("com.oplus.battery", "com.oplus.startupapp.view.StartupAppListActivity"),
        ComponentName("com.oplus.battery", "com.oplus.startupapp.StartupAppListActivity"),
        ComponentName("com.oplus.battery", "com.oplus.powermanager.fuelgaue.StartupAppListActivity"),
        ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        ComponentName("com.meizu.safe", "com.meizu.safe.permission.SmartBGActivity")
    )
    for (component in candidates) {
        val intent = Intent().setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // 不要先用 resolveActivity 过滤：Android 11+ 的包可见性会让
        // 明确组件明明能启动却解析为 null。直接 start，失败再试下一个。
        if (runCatching { context.startActivity(intent) }.isSuccess) return
    }
    // 部分 ColorOS 版本把自启动收进系统设置搜索；带 query 直接落到搜索结果。
    val search = Intent("com.android.settings.action.SETTINGS_SEARCH")
        .putExtra("query", "自启动")
        .putExtra(Intent.EXTRA_TEXT, "自启动")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (search.resolveActivity(context.packageManager) != null &&
        runCatching { context.startActivity(search) }.isSuccess
    ) return
    // 最后退回应用信息页，至少能直接看到自启动/耗电管理入口，而不是停在应用列表。
    openAppDetail(context)
}

internal fun openAppDetail(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData(Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

