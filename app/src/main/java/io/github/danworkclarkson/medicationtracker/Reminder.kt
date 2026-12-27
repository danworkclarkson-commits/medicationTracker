package io.github.danworkclarkson.medicationtracker

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** The daily reminder setting, and the notification shown only if today's pill isn't recorded. */
class Reminder(private val context: Context) {
    private val prefs = context.getSharedPreferences("reminder", Context.MODE_PRIVATE)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    val enabled get() = prefs.getBoolean("enabled", false)
    val time: LocalTime get() = LocalTime.ofSecondOfDay(prefs.getInt("minute", 20 * 60) * 60L)

    private var lastShown: LocalDate?
        get() = prefs.getString("last_shown", null)?.let(LocalDate::parse)
        set(day) = prefs.edit().putString("last_shown", day?.toString()).apply()

    /** False if Android would silently drop the reminder. */
    fun allowed(): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            notifications.areNotificationsEnabled() &&
            notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    fun set(enabled: Boolean, time: LocalTime = this.time) {
        prefs.edit().putBoolean("enabled", enabled).putInt("minute", time.hour * 60 + time.minute).apply()
        // Choosing a time that has already gone means "from tomorrow", not "right now".
        val now = ZonedDateTime.now()
        lastShown = if (now.toLocalTime() >= time) now.toLocalDate() else null
        DayState.sync(context)
    }

    /** Shows, clears and schedules as needed. Safe to call at any time. */
    fun sync(now: ZonedDateTime, takenToday: Boolean) {
        val today = now.toLocalDate()
        if (takenToday || !enabled || (lastShown != null && lastShown != today)) notifications.cancel(ID)
        if (reminderDue(now, time, enabled, takenToday, lastShown) && allowed()) {
            lastShown = today
            show(now)
        }
        if (enabled) DayState.alarm(context, 1, nextReminder(now, time, takenToday)) else DayState.cancelAlarm(context, 1)
    }

    private fun show(now: ZonedDateTime) {
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH)
        )
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), flags)
        val take = PendingIntent.getBroadcast(
            context, 0, Intent(context, PillWidget::class.java).setAction(PillWidget.ACTION_TAKE), flags
        )
        notifications.notify(ID, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.reminder_title))
            .setContentText(context.getString(R.string.reminder_text))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            // Gone by midnight, so its button can't record a pill against the wrong day.
            .setTimeoutAfter(Duration.between(now, nextMidnight(now)).toMillis())
            .addAction(Notification.Action.Builder(null, context.getString(R.string.reminder_take), take).build())
            .build())
    }

    companion object {
        const val CHANNEL = "daily_reminder"
        const val ID = 1
    }
}

/** Brings the widget, reminder and alarms into line with what has been recorded for today. */
object DayState {
    fun sync(context: Context) {
        val now = ZonedDateTime.now()
        PillWidget.refresh(context)
        Reminder(context).sync(now, DoseStore.get(context).on(now.toLocalDate()) != null)
        alarm(context, 0, nextMidnight(now))
    }

    fun alarm(context: Context, id: Int, at: ZonedDateTime) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val millis = at.toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent(context, id))
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent(context, id))
        }
    }

    fun cancelAlarm(context: Context, id: Int) =
        context.getSystemService(AlarmManager::class.java).cancel(intent(context, id))

    private fun intent(context: Context, id: Int) = PendingIntent.getBroadcast(
        context, id, Intent(context, DayChangeReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

/** Runs at midnight, at the reminder time, and after a restart, update or clock change. */
class DayChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = DayState.sync(context)
}
