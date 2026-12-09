package com.diing.helper.notify

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import com.diing.helper.AppGraph
import com.diing.helper.domain.CourseOccurrenceEngine
import com.diing.helper.domain.CourseSlot
import com.diing.helper.domain.PeriodTime
import com.diing.helper.domain.Semester
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime

/**
 * 上课自动模式（勿扰 / 静音）的下一次开始、结束时间。
 *
 * 从拾光课程表的 DndSchedulerWorker 抽出的纯计算部分：
 * 它按未来 7 天的课程找最近一次上课开始和最近一次下课结束，
 * 不依赖 Android，方便单元测试。
 */
data class AutoModeAlarmTimes(
    val nextStart: LocalDateTime?,
    val nextEnd: LocalDateTime?
)

object AutoModePlanner {

    fun next(
        courses: List<CourseSlot>,
        periods: List<PeriodTime>,
        semester: Semester,
        now: LocalDateTime,
        horizonDays: Int = 7
    ): AutoModeAlarmTimes {
        var nextStart: LocalDateTime? = null
        var nextEnd: LocalDateTime? = null
        val today = now.toLocalDate()
        for (offset in 0..horizonDays) {
            val date = today.plusDays(offset.toLong())
            for (occurrence in CourseOccurrenceEngine.occurrencesOn(
                courses, periods, semester, date
            )) {
                if (occurrence.start.isAfter(now) &&
                    (nextStart == null || occurrence.start.isBefore(nextStart))
                ) {
                    nextStart = occurrence.start
                }
                if (occurrence.end.isAfter(now) &&
                    (nextEnd == null || occurrence.end.isBefore(nextEnd))
                ) {
                    nextEnd = occurrence.end
                }
            }
        }
        return AutoModeAlarmTimes(nextStart, nextEnd)
    }
}

/**
 * 用 AlarmManager 给「上课自动模式」排开始/结束闹钟；行为与拾光的
 * DndSchedulerWorker + CourseAlarmReceiver 对齐，但不依赖 WorkManager/Koin。
 */
object AutoModeScheduler {

    const val ACTION_AUTO_MODE = "com.diing.helper.action.AUTO_MODE"
    const val EXTRA_ENABLE = "auto_mode_enable"
    const val EXTRA_MODE = "auto_mode_mode"

    private const val REQ_START = 50101
    private const val REQ_END = 50102
    private val schedulerMutex = Mutex()

    fun reschedule(context: Context) {
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { scheduleNow(app) }
        }
    }

    suspend fun scheduleNow(context: Context) {
        schedulerMutex.withLock {
            scheduleNowLocked(context.applicationContext)
        }
    }

    private suspend fun scheduleNowLocked(context: Context) {
        val settings = AppGraph.settings.flow.first()
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        cancelAlarms(context, alarmManager)

        val mode = settings.autoControlMode
        if (mode == "OFF") return

        val courses = AppGraph.courseRepo.getCoursesNow()
        val periods = AppGraph.courseRepo.getPeriodsNow()
        val semester = AppGraph.courseRepo.getSemesterNow() ?: return
        val times = AutoModePlanner.next(courses, periods, semester, LocalDateTime.now())
        times.nextStart?.let { schedule(context, alarmManager, it, true, mode) }
        times.nextEnd?.let { schedule(context, alarmManager, it, false, mode) }
    }

    /** 关闭自动模式时调用：先恢复系统状态，再取消闹钟。 */
    fun restore(context: Context, mode: String) {
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            if (mode != "OFF") applyMode(app, false, mode)
            cancelAlarms(app, app.getSystemService(AlarmManager::class.java))
        }
    }

    fun applyMode(context: Context, enable: Boolean, mode: String) {
        when (mode) {
            "DND" -> {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                if (!nm.isNotificationPolicyAccessGranted) return
                runCatching {
                    nm.setInterruptionFilter(
                        if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                        else NotificationManager.INTERRUPTION_FILTER_ALL
                    )
                }
            }
            "SILENT" -> {
                val am = context.getSystemService(AudioManager::class.java) ?: return
                runCatching {
                    am.ringerMode = if (enable) AudioManager.RINGER_MODE_SILENT
                    else AudioManager.RINGER_MODE_NORMAL
                }
            }
        }
    }

    private fun schedule(
        context: Context,
        alarmManager: AlarmManager,
        dateTime: LocalDateTime,
        isStart: Boolean,
        mode: String
    ) {
        val triggerAt = dateTime
            .atZone(java.time.ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        if (triggerAt <= System.currentTimeMillis()) return

        val intent = Intent(context, AutoModeReceiver::class.java).apply {
            action = ACTION_AUTO_MODE
            putExtra(EXTRA_ENABLE, isStart)
            putExtra(EXTRA_MODE, mode)
        }
        val requestCode = if (isStart) REQ_START else REQ_END
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        }
    }

    private fun cancelAlarms(context: Context, alarmManager: AlarmManager) {
        listOf(REQ_START, REQ_END).forEach { requestCode ->
            val intent = Intent(context, AutoModeReceiver::class.java).apply {
                action = ACTION_AUTO_MODE
            }
            val pending = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }
    }
}

class AutoModeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AutoModeScheduler.ACTION_AUTO_MODE) return
        val enable = intent.getBooleanExtra(AutoModeScheduler.EXTRA_ENABLE, false)
        val mode = intent.getStringExtra(AutoModeScheduler.EXTRA_MODE) ?: "OFF"
        AutoModeScheduler.applyMode(context, enable, mode)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { AutoModeScheduler.scheduleNow(context) }
            pending.finish()
        }
    }
}
