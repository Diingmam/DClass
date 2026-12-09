package com.diing.helper

import android.app.Application
import android.app.NotificationManager
import android.os.Build
import com.diing.helper.notify.ReminderScheduler
import com.diing.helper.notify.ScheduleRefreshCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class App : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        instance = this
        AppGraph.init(this)
        ReminderScheduler.createChannel(this)
        // v1.28 及以前用前台服务保活小组件，升级后删除遗留通知渠道。
        // 新版改为 AlarmManager + BroadcastReceiver，不再创建任何保活通知。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java)
                ?.deleteNotificationChannel("widget_keepalive")
        }
        appScope.launch {
            AppGraph.courseRepo.ensureInitialized()
            AppGraph.planRepo.ensureWorkoutDays()
            // 启动时只投递一次统一刷新；协调器内部会串行执行提醒、自动模式和小组件，
            // 不再在 App 和 CourseRepo 初始化里各排一遍。
            ScheduleRefreshCoordinator.request(this@App)
        }
    }

    companion object {
        lateinit var instance: App
            private set
    }
}
