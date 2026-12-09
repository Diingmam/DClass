package com.diing.helper.notify

import android.content.Context
import android.os.PowerManager

/**
 * BroadcastReceiver 里用 goAsync 做数据库读取/RemoteViews 更新时，
 * 用短时 PARTIAL_WAKE_LOCK 防止 CPU 在协程完成前休眠。
 *
 * 只持有十几秒，不启动前台服务，不做常驻后台任务。
 */
object WakeLocks {

    fun acquire(context: Context, timeoutMillis: Long = 15_000L): PowerManager.WakeLock? {
        return runCatching {
            val power = context.getSystemService(PowerManager::class.java) ?: return null
            power.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "D课表:ScheduleRefresh"
            ).apply {
                setReferenceCounted(false)
                acquire(timeoutMillis)
            }
        }.getOrNull()
    }
}
