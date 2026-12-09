package com.diing.helper.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.diing.helper.MainActivity
import androidx.core.content.ContextCompat
import com.diing.helper.AppGraph
import com.diing.helper.domain.ReminderInstance
import com.diing.helper.domain.ReminderPlanner
import com.diing.helper.domain.ReminderVerifier
import com.diing.helper.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId

object ReminderScheduler {

    const val CHANNEL_ID = ReminderNotification.CHANNEL_ID
    const val ACTION_DISMISS = "com.diing.helper.action.DISMISS_REMINDER"

    private const val PREFS = "scheduled_alarms"
    private const val KEY_CODES = "codes"
    private const val TAG = "DReminder"

    /**
     * Android 16 / ColorOS 对 setExactAndAllowWhileIdle 有 allow-while-idle 配额
     *（本机 dumpsys 为 72，兼容配额 7）。14 天全量会一次排几十条，后面的提醒
     * 会被系统改成 1 小时窗口，17:30 的课 18:30 才响。只保留最近两条，
     * 每次触发后再由 ReminderReceiver 续排，效果与 WakeUp 的“排当天课程”一致。
     */
    private const val MAX_SCHEDULED_REMINDERS = 2

    private val schedulerMutex = Mutex()

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val soundUri = android.media.RingtoneManager.getDefaultUri(
                android.media.RingtoneManager.TYPE_NOTIFICATION
            )
            val attrs = android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val channel = NotificationChannel(
                CHANNEL_ID,
                ReminderNotification.CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "按课程提醒设置提前弹出，可在「课程提醒设置」里修改提前分钟数"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 220, 120, 220)
                setSound(soundUri, attrs)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    fun requestCode(courseId: String, dateEpochDay: Long, startPeriod: Int): Int {
        val raw = "$courseId|$dateEpochDay|$startPeriod"
        return raw.hashCode() and 0x7FFFFFFF
    }

    /**
     * 全量对账：先取消已记录的旧闹钟，再按当前课程数据安排新的闹钟。
     * Mutex 保证 App 启动、改课、通知触发、开机恢复同时发生时不会互相踩。
     */
    suspend fun reschedule(context: Context, refreshWidget: Boolean = true) {
        schedulerMutex.withLock {
            rescheduleLocked(context.applicationContext, refreshWidget)
        }
    }

    private suspend fun rescheduleLocked(context: Context, refreshWidget: Boolean) {
        val settings = AppGraph.settings.flow.first()
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val oldCodes = prefs.getStringSet(KEY_CODES, emptySet()) ?: emptySet()
        cancelRecordedAlarms(context, alarmManager, oldCodes)
        prefs.edit().putStringSet(KEY_CODES, emptySet()).commit()

        // 小组件刷新与提醒开关无关：课程/主题/学期变化后它也必须更新。
        if (!settings.reminderEnabled) {
            runCatching { AutoModeScheduler.scheduleNow(context) }
            if (refreshWidget) WidgetUpdater.refreshNow(context)
            return
        }

        val courses = AppGraph.courseRepo.getCoursesNow()
        val periods = AppGraph.courseRepo.getPeriodsNow()
        val semester = AppGraph.courseRepo.getSemesterNow()
        if (semester == null) {
            runCatching { AutoModeScheduler.scheduleNow(context) }
            if (refreshWidget) WidgetUpdater.refreshNow(context)
            return
        }

        val plan = ReminderPlanner.plan(
            courses = courses,
            periods = periods,
            semester = semester,
            now = java.time.ZonedDateTime.now(),
            horizonDays = ReminderPlanner.SCHEDULER_HORIZON_DAYS,
            leadMinutes = settings.reminderLeadMinutes
        ).take(MAX_SCHEDULED_REMINDERS)
        Log.d(TAG, "reschedule: ${plan.size} upcoming reminders, lead=${settings.reminderLeadMinutes}")
        val scheduled = plan.map { item ->
            item to requestCode(item.courseId, item.dateEpochDay, item.startPeriod)
        }
        val newCodes = scheduled.map { it.second.toString() }.toSet()

        // 先记录「旧 + 新」，防止在 for 循环中被系统杀进程留下无法追踪的闹钟。
        prefs.edit().putStringSet(KEY_CODES, oldCodes + newCodes).commit()
        for ((index, pair) in scheduled.withIndex()) {
            scheduleOne(context, alarmManager, pair.first, pair.second, primary = index == 0)
        }
        prefs.edit().putStringSet(KEY_CODES, newCodes).commit()

        runCatching { AutoModeScheduler.scheduleNow(context) }
        if (refreshWidget) WidgetUpdater.refreshNow(context)
    }

    private fun cancelRecordedAlarms(
        context: Context,
        alarmManager: AlarmManager?,
        oldCodes: Set<String>
    ) {
        val am = alarmManager ?: return
        oldCodes.forEach { value ->
            val code = value.toIntOrNull() ?: return@forEach
            // 不能带 action/extras，否则无法匹配旧版本已经创建的 PendingIntent。
            val intent = Intent(context, ReminderReceiver::class.java)
            val pending = PendingIntent.getBroadcast(
                context, code, intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            ) ?: return@forEach
            runCatching { am.cancel(pending) }
            pending.cancel()
        }
    }

    private fun scheduleOne(
        context: Context,
        alarmManager: AlarmManager?,
        item: ReminderInstance,
        code: Int,
        primary: Boolean
    ) {
        val am = alarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("courseId", item.courseId)
            putExtra("courseName", item.courseName)
            putExtra("location", item.location)
            putExtra("dateEpochDay", item.dateEpochDay)
            putExtra("startPeriod", item.startPeriod)
            putExtra("endPeriod", item.endPeriod)
            putExtra("startMinute", item.startMinute)
            putExtra("endMinute", item.endMinute)
            putExtra("leadMinutes", item.leadMinutes)
            putExtra("triggerAtMillis", item.triggerAtMillis)
            putExtra("code", code)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            am.canScheduleExactAlarms()
        if (exactAllowed && primary) {
            // ColorOS/Android 16 上 setExactAndAllowWhileIdle 会被塞进 1 小时
            // 窗口（dumpsys windowLength=3600000），课程提醒会晚到。
            // setAlarmClock 不受该窗口和 allow-while-idle 配额影响，系统保证
            // 精确触发，并能在应用被划掉后拉起广播。只给最近一条用，避免
            // 状态栏出现多个闹钟图标。
            val showIntent = PendingIntent.getActivity(
                context,
                code + 900_000,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val clock = AlarmManager.AlarmClockInfo(item.triggerAtMillis, showIntent)
            val result = runCatching { am.setAlarmClock(clock, pending) }
            if (result.isSuccess) {
                Log.d(TAG, "alarm-clock reminder ${item.courseName} at ${item.triggerAtMillis}")
                return
            }
            Log.w(TAG, "alarm-clock failed, fallback: ${item.courseName}", result.exceptionOrNull())
        }
        if (exactAllowed) {
            val result = runCatching {
                am.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    item.triggerAtMillis,
                    pending
                )
            }
            if (result.isSuccess) {
                Log.d(TAG, "exact reminder ${item.courseName} at ${item.triggerAtMillis}")
                return
            }
            Log.w(TAG, "exact reminder failed, fallback to inexact: ${item.courseName}", result.exceptionOrNull())
            // 权限可能在 canScheduleExactAlarms 之后被撤销，退回非精确闹钟。
        }
        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.triggerAtMillis, pending)
        }.onFailure {
            Log.w(TAG, "inexact reminder failed: ${item.courseName}", it)
        }
    }

    suspend fun postNotification(context: Context, item: ReminderInstance, code: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("courseId", item.courseId)
            putExtra("dateEpochDay", item.dateEpochDay)
            putExtra("startPeriod", item.startPeriod)
        }
        val contentPending = PendingIntent.getActivity(
            context, code, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = ReminderNotification.build(
            context, item, contentPending
        )
        runCatching {
            NotificationManagerCompat.from(context).notify(code, notification)
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ReminderScheduler.ACTION_DISMISS) {
            val id = intent.getIntExtra("notification_id", -1)
            if (id != -1) {
                NotificationManagerCompat.from(context).cancel(id)
            }
            return
        }

        val pending = goAsync()
        val wakeLock = WakeLocks.acquire(context)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val item = itemFrom(intent) ?: return@launch
                val code = intent.getIntExtra("code", 0)
                val settings = AppGraph.settings.flow.first()
                if (settings.reminderEnabled) {
                    val courses = AppGraph.courseRepo.getCoursesNow()
                    val periods = AppGraph.courseRepo.getPeriodsNow()
                    val semester = AppGraph.courseRepo.getSemesterNow()
                    if (semester != null) {
                        // 闹钟触发时再按当前数据校验一次，旧课程/旧时间/过期闹钟不弹。
                        val current = ReminderVerifier.resolve(
                            item = item,
                            courses = courses,
                            periods = periods,
                            semester = semester,
                            currentLeadMinutes = settings.reminderLeadMinutes,
                            nowMillis = System.currentTimeMillis(),
                            zone = ZoneId.systemDefault()
                        )
                        if (current != null) {
                            ReminderScheduler.postNotification(context, current, code)
                        }
                    }
                }
            } catch (_: Throwable) {
                // 不因为一次数据库/通知异常丢掉后续闹钟恢复。
            } finally {
                runCatching { ReminderScheduler.reschedule(context) }
                wakeLock?.release()
                pending.finish()
            }
        }
    }

    private fun itemFrom(intent: Intent): ReminderInstance? {
        val courseId = intent.getStringExtra("courseId") ?: return null
        val date = intent.getLongExtra(
            "dateEpochDay",
            LocalDate.now().toEpochDay()
        )
        return ReminderInstance(
            courseId = courseId,
            courseName = intent.getStringExtra("courseName") ?: "",
            location = intent.getStringExtra("location") ?: "",
            dateEpochDay = date,
            startPeriod = intent.getIntExtra("startPeriod", 1),
            endPeriod = intent.getIntExtra("endPeriod", 1),
            startMinute = intent.getIntExtra("startMinute", 0),
            endMinute = intent.getIntExtra("endMinute", 0),
            triggerAtMillis = intent.getLongExtra("triggerAtMillis", 0L),
            leadMinutes = intent.getIntExtra(
                "leadMinutes",
                ReminderPlanner.LEAD_MINUTES
            )
        )
    }
}

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in SUPPORTED_ACTIONS) return
        val pending = goAsync()
        val wakeLock = WakeLocks.acquire(context)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // 开机、改系统时间、换时区、跨日、改包、精确闹钟权限重新授予，
                // 都按当前时间重新对齐闹钟和小组件。
                ReminderScheduler.reschedule(context)
            } catch (_: Throwable) {
                // App 下次启动仍会再对账一次。
            } finally {
                wakeLock?.release()
                pending.finish()
            }
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        )
    }
}

