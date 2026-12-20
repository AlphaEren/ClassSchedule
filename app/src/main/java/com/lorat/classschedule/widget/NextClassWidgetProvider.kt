package com.lorat.classschedule.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.lorat.classschedule.MainActivity
import com.lorat.classschedule.R
import com.lorat.classschedule.data.todayPlan
import com.lorat.classschedule.data.model.Timetable
import com.lorat.classschedule.i18n.Lang
import com.lorat.classschedule.ui.autoColorMap
import com.lorat.classschedule.ui.courseColorFor
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 下一节课 widget: current or next class with a live countdown, or a rest-day message. */
class NextClassWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val timetable = WidgetData.load(context)
        val now = LocalDateTime.now()
        for (id in ids) manager.updateAppWidget(id, buildViews(context, timetable, now))
        scheduleNext(context, now)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        manager.cancel(refreshPending(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) refresh(context)
    }

    companion object {
        const val ACTION_REFRESH = "com.lorat.classschedule.NEXT_WIDGET_REFRESH"
        private val clockFormat = DateTimeFormatter.ofPattern("HH:mm")

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, NextClassWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val timetable = WidgetData.load(context)
            val now = LocalDateTime.now()
            for (id in ids) manager.updateAppWidget(id, buildViews(context, timetable, now))
            scheduleNext(context, now)
        }

        private fun refreshPending(context: Context): PendingIntent {
            val intent = Intent(context, NextClassWidgetProvider::class.java).setAction(ACTION_REFRESH)
            return PendingIntent.getBroadcast(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun scheduleNext(context: Context, now: LocalDateTime) {
            val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val plan = todayPlan(WidgetData.load(context), now)
            val minutes = if (plan.current != null || plan.next != null) 1L else 30L
            val at = now.plusMinutes(minutes)
            manager.set(
                AlarmManager.RTC,
                at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                refreshPending(context),
            )
        }

        private fun buildViews(context: Context, timetable: Timetable, now: LocalDateTime): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_next)
            Lang.mode = timetable.appearance.language
            val plan = todayPlan(timetable, now)
            val shown = plan.current ?: plan.next
            if (shown != null) {
                val isCurrent = plan.current != null
                val title = if (isCurrent) Lang.tr("正在上课") else Lang.tr("下一节课")
                views.setTextViewText(R.id.widget_next_title, title)
                views.setTextViewText(R.id.widget_next_name, shown.course.name)
                val time = "${shown.start.format(clockFormat)}–${shown.end.format(clockFormat)}"
                views.setTextViewText(R.id.widget_next_time, time)
                val metaParts = mutableListOf<String>()
                if (!isCurrent && !shown.start.toLocalDate().equals(now.toLocalDate())) {
                    metaParts.add(sessionLabel(shown.start))
                }
                if (!isCurrent) metaParts.add(countdown(now, shown.start))
                if (shown.course.location.isNotBlank()) metaParts.add("@${shown.course.location}")
                views.setTextViewText(R.id.widget_next_meta, metaParts.joinToString(" · "))
                val names = timetable.courses.map { it.name }
                val autoColors = autoColorMap(names)
                views.setInt(
                    R.id.widget_next_bar,
                    "setBackgroundColor",
                    courseColorFor(shown.course.colorIndex, shown.course.name, autoColors).toArgb(),
                )
                views.setViewVisibility(R.id.widget_next_content, View.VISIBLE)
                views.setViewVisibility(R.id.widget_next_empty, View.GONE)
            } else {
                views.setTextViewText(R.id.widget_next_title, Lang.tr("下一节课"))
                views.setViewVisibility(R.id.widget_next_content, View.GONE)
                views.setViewVisibility(R.id.widget_next_empty, View.VISIBLE)
                val message = if (plan.tomorrow.isNotEmpty()) {
                    val first = plan.tomorrow.first()
                    Lang.tr("今天没有课了，明天 ${first.start.format(clockFormat)} ${first.course.name}")
                } else {
                    Lang.tr("今天和明天都没有课")
                }
                views.setTextViewText(R.id.widget_next_empty, message)
            }
            val pending = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_next_root, pending)
            return views
        }

        private fun countdown(now: LocalDateTime, start: LocalDateTime): String {
            val minutes = Duration.between(now, start).toMinutes().coerceAtLeast(0)
            return when {
                minutes >= 60 -> Lang.tr("还有 ${minutes / 60} 小时 ${minutes % 60} 分")
                minutes > 0 -> Lang.tr("还有 $minutes 分钟")
                else -> Lang.tr("即将开始")
            }
        }

        private fun sessionLabel(start: LocalDateTime): String {
            val day = when (start.dayOfWeek.value) {
                1 -> "周一"; 2 -> "周二"; 3 -> "周三"; 4 -> "周四"; 5 -> "周五"; 6 -> "周六"; else -> "周日"
            }
            return Lang.tr(day)
        }
    }
}
