package com.diing.helper.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.diing.helper.notify.WakeLocks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 桌面小组件入口。
 *
 * 组件本身只负责生命周期和触发；数据读取、RemoteViews 构建、下一次闹钟
 * 都放在 [WidgetUpdater] 里。所有异步更新都用 goAsync 保住广播生命周期，
 * 避免 onUpdate 返回后进程被回收，导致小组件停在旧数据。
 */
class ClassWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        // 只刷新小组件。提醒/自动模式由 App 启动、改课和开机恢复统一重排，
        // 不让系统的 30 分钟 AppWidget 周期反复取消、重建提醒闹钟。
        runAsyncUpdate(context, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == WidgetUpdater.ACTION_REFRESH) {
            runAsyncUpdate(context)
        }
    }

    override fun onEnabled(context: Context) {
        // 首次添加时 onUpdate 也会来，这里提前触发一次，保证图标刚放下就有内容。
        WidgetUpdater.refresh(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val manager = AppWidgetManager.getInstance(context)
        val deleted = appWidgetIds.toSet()
        val remaining = manager.getAppWidgetIds(
            android.content.ComponentName(context, ClassWidgetProvider::class.java)
        ).filterNot { it in deleted }
        if (remaining.isEmpty()) {
            // 最后一个实例被删掉后，必须取消下一次刷新闹钟，避免无效后台任务。
            WidgetUpdater.cancelSchedule(context)
        } else {
            WidgetUpdater.refresh(context)
        }
    }

    override fun onDisabled(context: Context) {
        WidgetUpdater.cancelSchedule(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        // 尺寸变化时重新绑定，保持现有布局的拉伸/换行行为。
        WidgetUpdater.refresh(context)
    }

    private fun runAsyncUpdate(context: Context, widgetIds: IntArray? = null) {
        val pending = goAsync()
        val wakeLock = WakeLocks.acquire(context)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WidgetUpdater.refreshNow(context.applicationContext, widgetIds)
            } catch (t: Throwable) {
                android.util.Log.e("DWidget", "refresh failed", t)
                // 保留旧 RemoteViews，不因为一次数据库异常把组件清空。
            } finally {
                wakeLock?.release()
                pending.finish()
            }
        }
    }
}
