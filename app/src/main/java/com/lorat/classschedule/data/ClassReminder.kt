package com.lorat.classschedule.data

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import com.lorat.classschedule.MainActivity
import com.lorat.classschedule.i18n.Lang
import com.lorat.classschedule.widget.WidgetData
import java.time.LocalDateTime
import java.time.ZoneId

/** Local class-start reminder: schedules the next class with AlarmManager and posts a notification. */
object ClassReminderScheduler {
    const val ACTION_REMINDER = "com.lorat.classschedule.CLASS_REMINDER"
    const val EXTRA_NAME = "name"
    const val EXTRA_START = "start"
    const val EXTRA_END = "end"
    const val EXTRA_LOCATION = "location"
    const val EXTRA_TEACHER = "teacher"
    private const val REQUEST_CODE = 4101
    private const val PREFS = "class_reminders"
    private const val KEY_LAST_NOTIFIED = "last_notified"

    fun reschedule(context: Context) {
        runCatching { schedule(context, WidgetData.load(context)) }
    }

    fun schedule(context: Context, timetable: com.lorat.classschedule.data.model.Timetable) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = alarmIntent(context, null)
        manager.cancel(pending)
        if (!timetable.appearance.classReminder) return
        val lead = timetable.appearance.reminderMinutes.coerceIn(0, 120)
        val now = LocalDateTime.now()
        notifyDueNow(context, timetable, now, lead)
        val slot = nextReminder(timetable, now, lead) ?: return
        val intent = alarmIntent(context, slot.occurrence)
        val triggerAt = slot.triggerAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        runCatching {
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
            if (exact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, intent)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, intent)
            }
        }
    }

    private fun notifyDueNow(context: Context, timetable: com.lorat.classschedule.data.model.Timetable, now: LocalDateTime, leadMinutes: Int) {
        val today = agendaForDate(timetable, now.toLocalDate())
        val due = today.firstOrNull { slot ->
            slot.start.isAfter(now) && !slot.start.isAfter(now.plusMinutes(leadMinutes.toLong()))
        } ?: return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_NOTIFIED, "") == due.key) return
        if (ClassReminders.postReminder(context, due)) {
            prefs.edit().putString(KEY_LAST_NOTIFIED, due.key).apply()
        }
    }

    private fun alarmIntent(context: Context, occurrence: AgendaClass?): PendingIntent {
        val intent = Intent(context, ClassReminderReceiver::class.java).setAction(ACTION_REMINDER)
        if (occurrence != null) {
            intent.putExtra(EXTRA_NAME, occurrence.course.name)
            intent.putExtra(EXTRA_START, occurrence.start.toLocalTime().toString())
            intent.putExtra(EXTRA_END, occurrence.end.toLocalTime().toString())
            intent.putExtra(EXTRA_LOCATION, occurrence.course.location)
            intent.putExtra(EXTRA_TEACHER, occurrence.course.teacher)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

object ClassReminders {
    const val CHANNEL_ID = "class_reminder"

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    /** 系统通知总开关 + 提醒渠道是否都可用。 */
    fun notificationsEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        if (!manager.areNotificationsEnabled()) return false
        ensureChannel(context)
        val channel = manager.getNotificationChannel(CHANNEL_ID)
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            Lang.tr("上课提醒"),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = Lang.tr("上课前提醒你即将开始的课程") }
        manager.createNotificationChannel(channel)
    }

    fun postReminder(context: Context, occurrence: AgendaClass): Boolean {
        val start = occurrence.start.toLocalTime().toString()
        val end = occurrence.end.toLocalTime().toString()
        return post(context, occurrence.course.name, start, end, occurrence.course.location, occurrence.course.teacher)
    }

    fun postTest(context: Context): Boolean {
        ensureChannel(context)
        return post(context, Lang.tr("示例课程"), "08:00", "08:45", Lang.tr("示例地点"), Lang.tr("张老师"))
    }

    fun post(context: Context, name: String, start: String, end: String, location: String, teacher: String): Boolean {
        if (!canPost(context) || !notificationsEnabled(context)) return false
        ensureChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        val body = buildString {
            append(start).append("–").append(end)
            if (location.isNotBlank()) append(" · ").append(location)
            if (teacher.isNotBlank()) append(" · ").append(teacher)
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(name)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
        return runCatching {
            manager.notify((name + start).hashCode(), builder.build())
            true
        }.getOrDefault(false)
    }
}

class ClassReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ClassReminderScheduler.ACTION_REMINDER) return
        val timetable = WidgetData.load(context)
        if (!timetable.appearance.classReminder) return
        val name = intent.getStringExtra(ClassReminderScheduler.EXTRA_NAME).orEmpty()
        if (name.isNotBlank()) {
            ClassReminders.post(
                context,
                name,
                intent.getStringExtra(ClassReminderScheduler.EXTRA_START).orEmpty(),
                intent.getStringExtra(ClassReminderScheduler.EXTRA_END).orEmpty(),
                intent.getStringExtra(ClassReminderScheduler.EXTRA_LOCATION).orEmpty(),
                intent.getStringExtra(ClassReminderScheduler.EXTRA_TEACHER).orEmpty(),
            )
        }
        ClassReminderScheduler.reschedule(context)
    }
}

class ClassReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ClassReminderScheduler.reschedule(context)
    }
}
