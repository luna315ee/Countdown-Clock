package com.example.countdownclock

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.Locale

class CountdownWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateWidgets(context, manager, ids)
        scheduleMinuteRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TICK) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CountdownWidget::class.java))
            updateWidgets(context, manager, ids)
            scheduleMinuteRefresh(context)
        }
    }

    companion object {
        private const val ACTION_TICK = "com.example.countdownclock.WIDGET_TICK"

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CountdownWidget::class.java))
            updateWidgets(context, manager, ids)
            scheduleMinuteRefresh(context)
        }

        private fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray
        ) {
            val prefs = context.getSharedPreferences("countdown", Context.MODE_PRIVATE)
            val title = prefs.getString("title", "My Countdown") ?: "My Countdown"
            val target = prefs.getLong("target", System.currentTimeMillis())
            val difference = target - System.currentTimeMillis()
            val display = if (difference <= 0) {
                "TIME IS UP!"
            } else {
                val days = difference / 86_400_000
                val hours = (difference / 3_600_000) % 24
                val minutes = (difference / 60_000) % 60
                String.format(Locale.getDefault(), "%dd  %02dh  %02dm", days, hours, minutes)
            }

            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.countdown_widget)
                views.setTextViewText(R.id.widgetTitle, title)
                views.setTextViewText(R.id.widgetTime, display)
                views.setTextViewText(R.id.widgetSubtitle, "Tap to open Countdown Clock")
                val openApp = Intent(context, MainActivity::class.java)
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    openApp,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widgetRoot, pendingIntent)
                manager.updateAppWidget(id, views)
            }
        }

        private fun scheduleMinuteRefresh(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, CountdownWidget::class.java).setAction(ACTION_TICK)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                51,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC,
                System.currentTimeMillis() + 60_000,
                pendingIntent
            )
        }
    }
}
