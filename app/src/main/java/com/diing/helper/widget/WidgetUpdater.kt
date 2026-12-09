package com.diing.helper.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.diing.helper.AppGraph
import com.diing.helper.MainActivity
import com.diing.helper.R
import com.diing.helper.domain.WidgetPlan
import com.diing.helper.domain.WidgetPlanBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZonedDateTime

/**
 * 小组件的数据刷新和 RemoteViews 绑定。
 *
 * 设计要点：
 * 1. 所有更新串行化，避免两次数据库读取乱序覆盖；
 * 2. UI/数据变化只投递一个合并请求，不创建无限协程；
 * 3. 每次刷新后由 WidgetRefreshScheduler 续排课程开始/结束/午夜边界；
 * 4. 沿用应用现有 RemoteViews 布局，不替换成参考项目的 RemoteViewsService 样式。
 */
object WidgetUpdater {

    const val ACTION_REFRESH = "com.diing.helper.action.WIDGET_REFRESH"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val updateMutex = Mutex()

    // CONFLATED：连续改课/切主题只保留一个待处理刷新，执行时统一读最新数据库。
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)

    @Volatile
    private var appContext: Context? = null

    init {
        scope.launch {
            for (ignored in refreshRequests) {
                val context = appContext ?: continue
                updateMutex.withLock {
                    runCatching { updateNow(context) }
                }
            }
        }
    }

    /** App 内数据变化时调用；不阻塞调用方。 */
    fun refresh(context: Context) {
        appContext = context.applicationContext
        refreshRequests.trySend(Unit)
    }

    /** 广播接收器/测试里需要等更新完成时调用。 */
    suspend fun refreshNow(context: Context, widgetIds: IntArray? = null) {
        appContext = context.applicationContext
        updateMutex.withLock {
            updateNow(context.applicationContext, widgetIds)
        }
    }

    /**
     * 旧版本遗留的分钟级闹钟（如有）统一清掉，同时取消当前所有边界闹钟。
     * 新闹钟由 [WidgetRefreshScheduler] 在每次刷新完成后重排。
     */
    fun cancelSchedule(context: Context) {
        WidgetRefreshScheduler.cancelAll(context)
    }

    private suspend fun updateNow(context: Context, suppliedIds: IntArray? = null) {
        AppGraph.init(context)
        val manager = AppWidgetManager.getInstance(context)
        val registeredIds = manager.getAppWidgetIds(
            ComponentName(context, ClassWidgetProvider::class.java)
        )
        // onUpdate 已经把当前实例 ID 传进来；优先使用它，避免 Launcher 重建
        // 或 AppWidgetManager 短暂返回空数组时误判“没有小组件”并取消刷新闹钟。
        val ids = suppliedIds?.takeIf { it.isNotEmpty() } ?: registeredIds
        if (ids.isEmpty()) {
            cancelSchedule(context)
            return
        }

        val semester = AppGraph.courseRepo.getSemesterNow()
        if (semester == null) {
            // 不能让小组件继续显示上一学期/旧配置的课程。
            val views = buildViews(context, WidgetPlanBuilder.placeholder())
            ids.forEach { manager.updateAppWidget(it, views) }
            cancelSchedule(context)
            return
        }

        val periods = AppGraph.courseRepo.getPeriodsNow()
        val courses = AppGraph.courseRepo.getCoursesNow()
        val now = ZonedDateTime.now()
        val plan = WidgetPlanBuilder.build(
            courses = courses,
            periods = periods,
            semester = semester,
            today = now.toLocalDate(),
            nowMinuteOfDay = now.hour * 60 + now.minute
        )
        val views = buildViews(context, plan)
        // 多个实例统一绑定同一份最新数据；没有实例级配置，因此不需要逐实例查询。
        ids.forEach { id ->
            runCatching { manager.updateAppWidget(id, views) }
        }
        // 更新完成后立刻续排下一节课开始/结束、午夜和 6 小时兜底。
        // 这样即使 App 进程随后被回收，下一次边界仍能拉起轻量 Receiver。
        WidgetRefreshScheduler.reschedule(
            context = context,
            courses = courses,
            periods = periods,
            semester = semester,
            now = now,
            suppliedWidgetIds = ids
        )
    }

    internal fun isDark(context: Context): Boolean {
        val mode = context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)
            .getString("theme_mode", "system") ?: "system"
        return when (mode) {
            "dark" -> true
            "light" -> false
            else -> (context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
    }

    private fun appPendingIntent(
        context: Context,
        mutable: Boolean = false,
        openSchedule: Boolean = false
    ): PendingIntent {
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (openSchedule) putExtra("openSchedule", true)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or when {
            mutable && android.os.Build.VERSION.SDK_INT >= 31 -> PendingIntent.FLAG_MUTABLE
            mutable -> 0 // Android 12 以下 PendingIntent 默认可变
            else -> PendingIntent.FLAG_IMMUTABLE
        }
        val requestCode = if (mutable) 1 else 0
        return PendingIntent.getActivity(context, requestCode, open, flags)
    }

    private fun buildViews(context: Context, plan: WidgetPlan): RemoteViews {
        val dark = isDark(context)
        val views = RemoteViews(
            context.packageName,
            if (dark) R.layout.widget_class_v2 else R.layout.widget_class_light_v2
        )
        views.setTextViewText(R.id.widget_title, plan.title)
        views.setTextViewText(R.id.widget_sub, plan.subtitle)
        val subColor = when {
            plan.warn -> if (dark) 0xFFFFB74D.toInt() else 0xFFE8590C.toInt()
            dark -> 0xFFB9BEC7.toInt()
            else -> 0xFF8A8F99.toInt()
        }
        views.setTextColor(R.id.widget_sub, subColor)
        // 课程行直接塞进 LinearLayout，每一行一个独立 PendingIntent。
        // 不再用 ListView + setOnClickFillInIntent：ColorOS 桌面会把
        // RemoteViews 的 ListView 置为 clickable=false，导致课程行永远点不动。
        // AppWidgetHostView 更新时会复用旧视图，必须先清空，否则每刷新一次
        // 就会在旧行后面再追加一遍，出现重复课程。
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            views.removeAllViews(R.id.widget_rows)
        }
        val rowLayout = if (dark) R.layout.widget_class_row else R.layout.widget_class_row_light
        // 小组件任何区域都只打开课表主页，不再按课程行跳到编辑页。
        val openApp = appPendingIntent(context, openSchedule = true)
        plan.rows.forEach { row ->
            val rowView = RemoteViews(context.packageName, rowLayout)
            rowView.setTextViewText(R.id.row_title, row.title)
            rowView.setTextViewText(R.id.row_sub, row.subtitle)
            rowView.setViewVisibility(
                R.id.row_sub,
                if (row.subtitle.isBlank()) android.view.View.GONE else android.view.View.VISIBLE
            )
            if (row.section.isBlank()) {
                rowView.setViewVisibility(R.id.row_section, android.view.View.GONE)
            } else {
                rowView.setViewVisibility(R.id.row_section, android.view.View.VISIBLE)
                rowView.setTextViewText(R.id.row_section, row.section)
            }
            rowView.setOnClickPendingIntent(R.id.row_root, openApp)
            views.addView(R.id.widget_rows, rowView)
        }

        val hasRows = plan.rows.isNotEmpty()
        views.setTextViewText(R.id.widget_empty, plan.emptyText)
        views.setViewVisibility(
            R.id.widget_empty,
            if (hasRows) android.view.View.GONE else android.view.View.VISIBLE
        )

        views.setOnClickPendingIntent(R.id.widget_root, openApp)
        views.setOnClickPendingIntent(R.id.widget_title, openApp)
        views.setOnClickPendingIntent(R.id.widget_sub, openApp)
        // ListView 只占课程行高度，下面由 widget_blank 吃掉剩余空白，
        // 这样点课程行下方的整块空白也会打开课表，不会被 ListView 吞掉。
        views.setOnClickPendingIntent(R.id.widget_blank, openApp)
        views.setOnClickPendingIntent(R.id.widget_empty, openApp)
        return views
    }
}

