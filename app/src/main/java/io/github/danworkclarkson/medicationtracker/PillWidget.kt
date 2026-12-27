package io.github.danworkclarkson.medicationtracker

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.ZonedDateTime

class PillWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TAKE) DoseStore.get(context).takeNow()
        else super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    companion object {
        const val ACTION_TAKE = "io.github.danworkclarkson.medicationtracker.TAKE"

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, PillWidget::class.java))
            if (ids.isEmpty()) return
            manager.updateAppWidget(ids, build(context))
            DayChangeReceiver.schedule(context)
        }

        fun build(context: Context): RemoteViews {
            val store = DoseStore.get(context)
            val today = LocalDate.now()
            val dose = store.on(today)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

            if (dose != null) {
                // Once taken, a tap can only open the app; it can never log another pill.
                return RemoteViews(context.packageName, R.layout.widget_taken).apply {
                    setTextViewText(
                        R.id.widget_title,
                        context.getString(R.string.widget_taken, formatTime(context, dose.takenAt))
                    )
                    setTextViewText(R.id.widget_subtitle, formatShort(today))
                    val open = Intent(context, MainActivity::class.java)
                    setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 0, open, flags))
                }
            }
            return RemoteViews(context.packageName, R.layout.widget_due).apply {
                val last = store.latest()
                setTextViewText(
                    R.id.widget_subtitle,
                    if (last == null) context.getString(R.string.widget_none)
                    else context.getString(
                        R.string.widget_last,
                        "${formatShort(last.day)}, ${formatTime(context, last.takenAt)}"
                    )
                )
                val take = Intent(context, PillWidget::class.java).setAction(ACTION_TAKE)
                setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(context, 0, take, flags))
            }
        }
    }
}

/** Redraws the widget when the day changes, so yesterday's tick never lingers. */
class DayChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) = PillWidget.refresh(context)

    companion object {
        fun schedule(context: Context) {
            val alarms = context.getSystemService(AlarmManager::class.java)
            val fire = PendingIntent.getBroadcast(
                context, 0, Intent(context, DayChangeReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val at = nextMidnight(ZonedDateTime.now()).toInstant().toEpochMilli()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
            }
        }
    }
}
