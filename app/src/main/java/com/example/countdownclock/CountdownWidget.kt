package com.example.countdownclock

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.View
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
        private data class WidgetEvent(val title: String, val target: Long, val createdAt: Long, val imageUri: String?)

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CountdownWidget::class.java))
            updateWidgets(context, manager, ids)
            scheduleMinuteRefresh(context)
        }

        private fun selectedCountdown(context: Context): WidgetEvent? {
            val prefs = context.getSharedPreferences("countdown", Context.MODE_PRIVATE)
            val saved = prefs.getString("events_json", null)
            if (!saved.isNullOrBlank()) {
                try {
                    val array = JSONArray(saved)
                    if (array.length() == 0) return null
                    val selectedId = prefs.getString("selected_widget_id", null)
                    var selected: WidgetEvent? = null
                    var first: WidgetEvent? = null
                    var firstFavorite: WidgetEvent? = null
                    for (i in 0 until array.length()) {
                        val item = array.getJSONObject(i)
                        val uri = item.optString("imageUri", "").takeIf { it.isNotBlank() && it != "null" }
                        val candidate = WidgetEvent(
                            item.optString("title", "Untitled event"),
                            item.optLong("target", System.currentTimeMillis()),
                            item.optLong("createdAt", System.currentTimeMillis()),
                            uri
                        )
                        if (first == null) first = candidate
                        if (item.optBoolean("favorite", false) && firstFavorite == null) firstFavorite = candidate
                        if (item.optString("id") == selectedId) selected = candidate
                    }
                    return selected ?: firstFavorite ?: first
                } catch (_: Exception) {
                    return null
                }
            }
            if (prefs.contains("target")) {
                return WidgetEvent(
                    prefs.getString("title", "My Countdown") ?: "My Countdown",
                    prefs.getLong("target", System.currentTimeMillis()),
                    prefs.getLong("createdAt", System.currentTimeMillis()),
                    null
                )
            }
            return null
        }

        private fun loadWidgetBitmap(context: Context, uriString: String?): Bitmap? {
            if (uriString.isNullOrBlank()) return null
            return try {
                val uri = Uri.parse(uriString)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

                var sample = 1
                while (bounds.outWidth / sample > 900 || bounds.outHeight / sample > 900) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                val source = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, options)
                } ?: return null

                val ratio = 16.0 / 9.0
                val sourceRatio = source.width.toDouble() / source.height.toDouble()
                val cropWidth: Int
                val cropHeight: Int
                if (sourceRatio > ratio) {
                    cropHeight = source.height
                    cropWidth = (source.height * ratio).toInt().coerceAtMost(source.width)
                } else {
                    cropWidth = source.width
                    cropHeight = (source.width / ratio).toInt().coerceAtMost(source.height)
                }
                val left = (source.width - cropWidth) / 2
                val top = (source.height - cropHeight) / 2
                val cropped = Bitmap.createBitmap(source, left, top, cropWidth, cropHeight)
                val output = Bitmap.createScaledBitmap(cropped, 400, 225, true)
                if (cropped !== source && cropped !== output) cropped.recycle()
                if (source !== output && source !== cropped) source.recycle()
                output
            } catch (_: Exception) {
                null
            }
        }

        private fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val selected = selectedCountdown(context)
            val palette = CountdownThemes.palette(context)
            val remaining = if (selected == null) {
                "Add an event in the app"
            } else {
                val diff = selected.target - System.currentTimeMillis()
                if (diff <= 0) "TIME IS UP!" else {
                    val days = diff / 86_400_000
                    val hours = (diff / 3_600_000) % 24
                    val minutes = (diff / 60_000) % 60
                    String.format(Locale.getDefault(), "%dd  %02dh  %02dm", days, hours, minutes)
                }
            }
            val bitmap = loadWidgetBitmap(context, selected?.imageUri)
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.countdown_widget)
                views.setInt(R.id.widgetRoot, "setBackgroundColor", palette.background)
                views.setViewVisibility(R.id.widgetBackgroundImage, if (bitmap == null) View.GONE else View.VISIBLE)
                if (bitmap != null) {
                    views.setImageViewBitmap(R.id.widgetBackgroundImage, bitmap)
                    views.setInt(R.id.widgetOverlay, "setBackgroundColor", 0x78000000)
                    views.setTextColor(R.id.widgetTitle, android.graphics.Color.WHITE)
                    views.setTextColor(R.id.widgetTime, android.graphics.Color.WHITE)
                    views.setTextColor(R.id.widgetSubtitle, android.graphics.Color.WHITE)
                } else {
                    views.setInt(R.id.widgetOverlay, "setBackgroundColor", 0x00000000)
                    views.setTextColor(R.id.widgetTitle, palette.muted)
                    views.setTextColor(R.id.widgetTime, palette.accent)
                    views.setTextColor(R.id.widgetSubtitle, palette.accent)
                }
                views.setTextViewText(R.id.widgetTitle, selected?.title ?: "Countdown Clock")
                views.setTextViewText(R.id.widgetTime, remaining)
                val now = System.currentTimeMillis()
                val elapsedPercent = if (selected == null) 0 else {
                    val span = selected.target - selected.createdAt
                    if (span <= 0L) 100 else (((now - selected.createdAt).toDouble() / span) * 100).toInt().coerceIn(0, 100)
                }
                views.setProgressBar(R.id.widgetProgress, 100, elapsedPercent, false)
                views.setTextViewText(R.id.widgetProgressLabel, if (selected == null) "No countdown selected" else "TIME ELAPSED  •  $elapsedPercent%")
                views.setTextViewText(R.id.widgetSubtitle, selected?.let {
                    val date = java.text.SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()).format(java.util.Date(it.target))
                    if (bitmap != null) "PHOTO  •  $date" else date
                } ?: "Tap to open Countdown Clock")
                val openApp = Intent(context, MainActivity::class.java)
                val pendingIntent = PendingIntent.getActivity(
                    context, id, openApp,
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
                context, 51, intent,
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
