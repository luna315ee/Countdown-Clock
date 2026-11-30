package com.example.countdownclock

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONArray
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

        private fun selectedCountdown(context: Context): Pair<String, Long>? {
            val prefs = context.getSharedPreferences("countdown", Context.MODE_PRIVATE)
            val saved = prefs.getString("events_json", null)

            if (!saved.isNullOrBlank()) {
                try {
                    val array = JSONArray(saved)
                    if (array.length() == 0) return null
                    val selectedId = prefs.getString("selected_widget_id", null)
                    var selected: Pair<String, Long>? = null
                    var first: Pair<String, Long>? = null
                    var firstFavorite: Pair<String, Long>? = null
                    for (i in 0 until array.length()) {
                        val item = array.getJSONObject(i)
                        val candidate = Pair(
                            item.optString("title", "Untitled event"),
                            item.optLong("target", System.currentTimeMillis())
                        )
                        if (first == null) first = candidate
                        if (item.optBoolean("favorite", false) && firstFavorite == null) {
                            firstFavorite = candidate
                        }
                        if (item.optString("id") == selectedId) selected = candidate
                    }
                    return selected ?: firstFavorite ?: first
                } catch (_: Exception) {
                    return null
                }
            }

            if (prefs.contains("target")) {
                return Pair(
                    prefs.getString("title", "My Countdown") ?: "My Countdown",
                    prefs.getLong("target", System.currentTimeMillis())
                )
            }
            return null
        }

        private fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray
        ) {
            val selected = selectedCountdown(context)
            val title = selected?.first ?: "No countdown selected"
            val target = selected?.second ?: 0L
            val display = if (selected == null) {
                "Open the app to add one"
            } else {
                val difference = target - System.currentTimeMillis()
                if (difference <= 0) {
                    "TIME IS UP!"
                } else {
                    val days = difference / 86_400_000
                    val hours = (difference / 3_600_000) % 24
                    val minutes = (difference / 60_000) % 60
                    String.format(Locale.getDefault(), "%dd  %02dh  %02dm", days, hours, minutes)
                }
            }

            val theme = CountdownThemes.palette(context)
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.countdown_widget)
                views.setInt(R.id.widgetRoot, "setBackgroundColor", theme.background)
                views.setTextColor(R.id.widgetTitle, theme.muted)
                views.setTextColor(R.id.widgetTime, theme.accent)
                views.setTextColor(R.id.widgetSubtitle, theme.accent)
                views.setTextViewText(R.id.widgetTitle, title)
                views.setTextViewText(R.id.widgetTime, display)
                views.setTextViewText(R.id.widgetSubtitle, "Selected countdown • Tap to open")

                val openApp = Intent(context, MainActivity::class.java)
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    id,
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
