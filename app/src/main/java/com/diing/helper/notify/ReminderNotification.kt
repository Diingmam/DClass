package com.diing.helper.notify

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import com.diing.helper.R
import com.diing.helper.domain.ReminderInstance

/**
 * 课前提醒的样式与文案。
 *
 * 使用标准 Android 通知（类似微信消息通知）：应用图标、标题、正文、时间、
 * 高优先级 heads-up 和通知栏条目；不再使用占满通知宽度的自定义胶囊布局。
 */
object ReminderNotification {

    /** 换了新 id：老 channel 一旦被系统降级，改样式也弹不出来，新 id 保证是 HIGH */
    const val CHANNEL_ID = "class_reminder_v2"
    const val CHANNEL_NAME = "上课提醒"

    data class Spec(
        val title: String,
        val body: String,
        val capsuleTitle: String,
        val capsuleBody: String
    )

    fun spec(
        name: String,
        location: String,
        startPeriod: Int,
        endPeriod: Int,
        startMinute: Int,
        leadMinutes: Int = com.diing.helper.domain.ReminderPlanner.LEAD_MINUTES
    ): Spec {
        val time = "%02d:%02d".format(startMinute / 60, startMinute % 60)
        val periodText = if (endPeriod > startPeriod) {
            "第${startPeriod}-${endPeriod}节"
        } else {
            "第${startPeriod}节"
        }
        val lead = leadMinutes.coerceAtLeast(0)
        val leadWord = if (lead <= 0) "马上" else "$lead 分钟后"
        val bodyText = if (lead <= 0) "马上上课" else "$lead 分钟后上课"
        val title = "$periodText $name $time"
        val body = if (location.isBlank()) bodyText else "$location · $bodyText"
        val capsuleTitle = "$leadWord · $name"
        val capsuleBody = if (location.isBlank()) {
            "$periodText $time"
        } else {
            "$periodText $time · $location"
        }
        return Spec(title, body, capsuleTitle, capsuleBody)
    }

    fun build(
        context: Context,
        item: ReminderInstance,
        contentIntent: PendingIntent
    ): Notification {
        val spec = spec(
            name = item.courseName,
            location = item.location,
            startPeriod = item.startPeriod,
            endPeriod = item.endPeriod,
            startMinute = item.startMinute,
            leadMinutes = item.leadMinutes
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_class)
            .setContentTitle(spec.title)
            .setContentText(spec.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(spec.body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setColor(0xFF3D6BFF.toInt())
            // 上课时间到了就自己消失，不留一条过期提醒
            .setTimeoutAfter(30 * 60 * 1000L)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
    }
}
