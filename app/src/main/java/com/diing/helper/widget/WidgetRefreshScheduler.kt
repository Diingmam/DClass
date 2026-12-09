package com.diing.helper.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.diing.helper.domain.CourseSlot
import com.diing.helper.domain.PeriodTime
import com.diing.helper.domain.Semester
import com.diing.helper.domain.WidgetBoundary
import com.diing.helper.domain.WidgetBoundaryKind
import com.diing.helper.domain.WidgetRefreshPlanner
import com.diing.helper.notify.WakeLocks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/**
 * 小组件的事件驱动刷新调度。
 *
 * 这里只登记「下一节课开始 / 下一节课结束 / 下一个午夜 / 低频兜底」四类
 * 一次性 AlarmManager 闹钟。闹钟触发后由 [WidgetRefreshReceiver] 读取本地
 * 数据库、更新 RemoteViews，再重新计算并登记下一边界。
 *
 * 不启动 Service、不做分钟级轮询、不依赖 MainActivity 常驻。
 *
 * 精确度策略：
 * - 只有在系统已经授予本应用精确闹钟权限时才用 setExactAndAllowWhileIdle；
 *   该权限本来用于课程提醒，不为小组件额外申请。
 * - 没有精确权限时退回 setAndAllowWhileIdle，非精确触发；30 分钟系统
 *   AppWidget updatePeriod 和 6 小时兜底闹钟负责补偿。
 * - ColorOS 关闭自启动/后台行为后仍可能拦截广播，这是系统限制，见说明文档。
 */
object WidgetRefreshScheduler {

    const val ACTION_COURSE_BOUNDARY = "com.diing.helper.action.WIDGET_COURSE_BOUNDARY"
    const val ACTION_MIDNIGHT = "com.diing.helper.action.WIDGET_MIDNIGHT"
    const val ACTION_FALLBACK = "com.diing.helper.action.WIDGET_FALLBACK"

    private const val TAG = "DWidgetAlarm"
    private const val REQ_COURSE_BOUNDARY = 90301
    private const val REQ_MIDNIGHT = 90302
    private const val REQ_FALLBACK = 90303

    // v1.24 之前的分钟级刷新闹钟，仅用于升级后清理。
    private const val LEGACY_ACTION = "com.diing.helper.action.WIDGET_REFRESH"
    private const val LEGACY_REQUEST_CODE = 90211

    @Synchronized
    fun reschedule(
        context: Context,
        courses: List<CourseSlot>,
        periods: List<PeriodTime>,
        semester: Semester,
        now: ZonedDateTime = ZonedDateTime.now(),
        suppliedWidgetIds: IntArray? = null
    ) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app)
        val ids = suppliedWidgetIds?.takeIf { it.isNotEmpty() }
            ?: manager.getAppWidgetIds(ComponentName(app, ClassWidgetProvider::class.java))
        if (ids.isEmpty()) {
            cancelAll(app)
            return
        }

        // 先撤掉旧边界，再按当前课表重排，避免旧课程时间继续触发。
        cancelNewAlarms(app)

        val exactAllowed = canUseExactAlarms(app)
        val boundary = WidgetRefreshPlanner.nextCourseBoundary(
            courses = courses,
            periods = periods,
            semester = semester,
            now = now
        )
        if (boundary != null) {
            schedule(app, boundary, exactAllowed = exactAllowed)
        }

        schedule(
            app,
            WidgetRefreshPlanner.nextMidnight(now),
            exactAllowed = exactAllowed
        )
        schedule(
            app,
            WidgetRefreshPlanner.fallback(now),
            exactAllowed = false
        )
    }

    /** 最后一个小组件删除/停用、或学期清空时调用。 */
    @Synchronized
    fun cancelAll(context: Context) {
        val app = context.applicationContext
        cancelNewAlarms(app)
        cancelPending(
            app,
            LEGACY_ACTION,
            LEGACY_REQUEST_CODE
        )
    }

    private fun cancelNewAlarms(context: Context) {
        cancelPending(context, ACTION_COURSE_BOUNDARY, REQ_COURSE_BOUNDARY)
        cancelPending(context, ACTION_MIDNIGHT, REQ_MIDNIGHT)
        cancelPending(context, ACTION_FALLBACK, REQ_FALLBACK)
    }

    private fun cancelPending(context: Context, action: String, requestCode: Int) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, WidgetRefreshReceiver::class.java).apply {
            this.action = action
        }
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        runCatching { alarmManager.cancel(pending) }
        pending.cancel()
    }

    private fun schedule(
        context: Context,
        boundary: WidgetBoundary,
        exactAllowed: Boolean
    ) {
        val triggerAt = boundary.triggerAtMillis()
        if (triggerAt <= System.currentTimeMillis()) return

        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val action = when (boundary.kind) {
            WidgetBoundaryKind.COURSE_START,
            WidgetBoundaryKind.COURSE_END -> ACTION_COURSE_BOUNDARY
            WidgetBoundaryKind.MIDNIGHT -> ACTION_MIDNIGHT
            WidgetBoundaryKind.FALLBACK -> ACTION_FALLBACK
        }
        val requestCode = when (boundary.kind) {
            WidgetBoundaryKind.COURSE_START,
            WidgetBoundaryKind.COURSE_END -> REQ_COURSE_BOUNDARY
            WidgetBoundaryKind.MIDNIGHT -> REQ_MIDNIGHT
            WidgetBoundaryKind.FALLBACK -> REQ_FALLBACK
        }
        val intent = Intent(context, WidgetRefreshReceiver::class.java).apply {
            this.action = action
            putExtra("boundaryKind", boundary.kind.name)
            putExtra("courseId", boundary.courseId)
            putExtra("triggerAtMillis", triggerAt)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val exact = exactAllowed && boundary.kind != WidgetBoundaryKind.FALLBACK
        runCatching {
            if (exact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAt, pending
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAt, pending
                )
            }
        }.onSuccess {
            Log.d(
                TAG,
                "armed ${boundary.kind} at $triggerAt (${WidgetRefreshPlanner.minutesBetween(ZonedDateTime.now(), boundary.at)} min, exact=$exact)"
            )
        }.onFailure {
            Log.w(TAG, "arm ${boundary.kind} failed", it)
            // 精确闹钟权限在检查后被撤销时退回非精确，不留下“以为排上了”的假象。
            if (exact) {
                runCatching {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, triggerAt, pending
                    )
                }.onFailure { fallbackError ->
                    Log.w(TAG, "inexact fallback failed", fallbackError)
                }
            }
        }
    }

    private fun canUseExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        return alarmManager.canScheduleExactAlarms()
    }
}

/**
 * 边界闹钟的轻量接收器：读完本地数据库、刷新桌面、再排下一边界后立即结束。
 * 不启动 Activity，不启动前台/常驻 Service。
 */
class WidgetRefreshReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in SUPPORTED_ACTIONS) return
        val pending = goAsync()
        val wakeLock = WakeLocks.acquire(context)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                WidgetUpdater.refreshNow(context.applicationContext)
            } catch (t: Throwable) {
                Log.e("DWidgetAlarm", "boundary refresh failed", t)
            } finally {
                wakeLock?.release()
                pending.finish()
            }
        }
    }

    private companion object {
        val SUPPORTED_ACTIONS = setOf(
            WidgetRefreshScheduler.ACTION_COURSE_BOUNDARY,
            WidgetRefreshScheduler.ACTION_MIDNIGHT,
            WidgetRefreshScheduler.ACTION_FALLBACK
        )
    }
}
