package com.diing.helper.notify

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * 课程数据写入后的统一刷新入口。
 *
 * CourseRepo 在事务提交后调用这里，避免每个 UI 页面都记得手动调 reschedule。
 * CONFLATED 保证连续导入/批量改课只保留一次待处理请求；正在执行时又发生写入，
 * 会再跑一次，确保读到的是最新数据库。
 */
object ScheduleRefreshCoordinator {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val requests = Channel<Unit>(Channel.CONFLATED)

    @Volatile
    private var appContext: Context? = null

    init {
        scope.launch {
            for (ignored in requests) {
                val context = appContext ?: continue
                runCatching { ReminderScheduler.reschedule(context) }
            }
        }
    }

    fun request(context: Context) {
        appContext = context.applicationContext
        requests.trySend(Unit)
    }
}
