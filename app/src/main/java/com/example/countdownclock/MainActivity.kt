package com.example.countdownclock

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private data class CountdownEvent(
    val id: String,
    var title: String,
    var target: Long,
    var favorite: Boolean
)

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val events = mutableListOf<CountdownEvent>()
    private val timerViews = mutableMapOf<String, TextView>()
    private val prefs by lazy { getSharedPreferences("countdown", Context.MODE_PRIVATE) }

    private var selectedWidgetId: String? = null
    private lateinit var eventList: LinearLayout
    private lateinit var countSummary: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(17, 19, 34)
        window.navigationBarColor = Color.rgb(17, 19, 34)
        loadEvents()
        buildUi()
        renderEvents()
        updateCountdownTexts()
    }

    override fun onResume() {
        super.onResume()
        updateCountdownTexts()
        handler.removeCallbacks(tickRunnable)
        handler.post(tickRunnable)
    }

    override fun onPause() {
        handler.removeCallbacks(tickRunnable)
        super.onPause()
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            updateCountdownTexts()
            handler.postDelayed(this, 1_000)
        }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(17, 19, 34))
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
        }

        val eyebrow = TextView(this).apply {
            text = "PERSONAL EVENT TRACKER"
            textSize = 11f
            letterSpacing = 0.12f
            setTextColor(Color.rgb(151, 157, 197))
        }
        val heading = TextView(this).apply {
            text = "Countdown Clock"
            textSize = 29f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(0, dp(5), 0, dp(4))
        }
        val intro = TextView(this).apply {
            text = "Keep every important date in one place."
            textSize = 14f
            setTextColor(Color.rgb(174, 178, 203))
        }

        countSummary = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.rgb(151, 157, 197))
            setPadding(0, dp(22), 0, dp(10))
        }

        val addButton = styledButton("+  Add countdown", Color.rgb(91, 98, 225)).apply {
            setOnClickListener { showCreateCountdownDialog() }
        }

        eventList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(16), 0, 0)
        }

        content.addView(eyebrow)
        content.addView(heading)
        content.addView(intro)
        content.addView(countSummary)
        content.addView(addButton, matchWrap())
        content.addView(eventList, matchWrap())
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun loadEvents() {
        selectedWidgetId = prefs.getString("selected_widget_id", null)
        events.clear()

        val saved = prefs.getString("events_json", null)
        if (!saved.isNullOrBlank()) {
            try {
                val array = JSONArray(saved)
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    events.add(
                        CountdownEvent(
                            id = item.optString("id", UUID.randomUUID().toString()),
                            title = item.optString("title", "Untitled event"),
                            target = item.optLong("target", System.currentTimeMillis()),
                            favorite = item.optBoolean("favorite", false)
                        )
                    )
                }
            } catch (_: Exception) {
                events.clear()
            }
        } else if (prefs.contains("target")) {
            // Import the single countdown saved by version 1.
            events.add(
                CountdownEvent(
                    id = UUID.randomUUID().toString(),
                    title = prefs.getString("title", "My Countdown") ?: "My Countdown",
                    target = prefs.getLong("target", System.currentTimeMillis()),
                    favorite = false
                )
            )
            selectedWidgetId = events.first().id
            saveEvents()
        }
    }

    private fun saveEvents() {
        val array = JSONArray()
        events.forEach { event ->
            array.put(
                JSONObject()
                    .put("id", event.id)
                    .put("title", event.title)
                    .put("target", event.target)
                    .put("favorite", event.favorite)
            )
        }

        if (selectedWidgetId != null && events.none { it.id == selectedWidgetId }) {
            selectedWidgetId = null
        }
        if (selectedWidgetId == null && events.isNotEmpty()) {
            selectedWidgetId = events.first().id
        }

        prefs.edit()
            .putString("events_json", array.toString())
            .putString("selected_widget_id", selectedWidgetId)
            .apply()

        CountdownWidget.refresh(this)
    }

    private fun renderEvents() {
        eventList.removeAllViews()
        timerViews.clear()

        val sorted = events.sortedWith(
            compareByDescending<CountdownEvent> { it.favorite }.thenBy { it.target }
        )

        countSummary.text = when (events.size) {
            0 -> "NO COUNTDOWNS YET"
            1 -> "1 SAVED COUNTDOWN"
            else -> "${events.size} SAVED COUNTDOWNS"
        }

        if (sorted.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Nothing on the calendar yet. Add a countdown to get started."
                textSize = 15f
                setTextColor(Color.rgb(174, 178, 203))
                gravity = Gravity.CENTER
                setPadding(dp(22), dp(28), dp(22), dp(28))
                background = roundedBackground(Color.rgb(29, 32, 52), Color.rgb(48, 52, 79))
            }
            eventList.addView(empty, matchWrap())
            return
        }

        sorted.forEach { event ->
            eventList.addView(createEventCard(event), matchWrap())
        }
        updateCountdownTexts()
    }

    private fun createEventCard(event: CountdownEvent): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(14))
            background = roundedBackground(Color.rgb(27, 30, 50), Color.rgb(54, 59, 91))
        }

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = event.title
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        titleRow.addView(title, LinearLayout.LayoutParams(0, -2, 1f))

        val favoriteButton = TextView(this).apply {
            text = if (event.favorite) "★" else "☆"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(if (event.favorite) Color.rgb(255, 211, 93) else Color.rgb(172, 177, 205))
            contentDescription = if (event.favorite) "Remove favorite" else "Add favorite"
            setPadding(dp(10), 0, dp(2), 0)
            setOnClickListener {
                event.favorite = !event.favorite
                saveEvents()
                renderEvents()
            }
        }
        titleRow.addView(favoriteButton)

        val timer = TextView(this).apply {
            textSize = 25f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(166, 171, 255))
            setPadding(0, dp(13), 0, dp(4))
        }
        timerViews[event.id] = timer

        val date = TextView(this).apply {
            text = SimpleDateFormat("EEE, MMM d, yyyy  •  h:mm a", Locale.getDefault())
                .format(Date(event.target))
            textSize = 12f
            setTextColor(Color.rgb(163, 168, 195))
            setPadding(0, 0, 0, dp(10))
        }

        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val widgetButton = styledButton(
            if (event.id == selectedWidgetId) "On widget ✓" else "Show on widget",
            if (event.id == selectedWidgetId) Color.rgb(52, 116, 105) else Color.rgb(65, 71, 107)
        ).apply {
            setOnClickListener {
                selectedWidgetId = event.id
                saveEvents()
                renderEvents()
                Toast.makeText(this@MainActivity, "Widget now shows ${event.title}", Toast.LENGTH_SHORT).show()
            }
        }

        val editButton = styledButton("Edit date", Color.rgb(65, 71, 107)).apply {
            setOnClickListener {
                showDateTimePicker(event.target) { selected ->
                    event.target = selected
                    saveEvents()
                    renderEvents()
                }
            }
        }

        val deleteButton = styledButton("Delete", Color.rgb(116, 61, 76)).apply {
            setOnClickListener { confirmDelete(event) }
        }

        val actionParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply {
            marginEnd = dp(5)
        }
        actionRow.addView(widgetButton, actionParams)
        actionRow.addView(editButton, LinearLayout.LayoutParams(0, dp(42), 1f).apply {
            marginEnd = dp(5)
        })
        actionRow.addView(deleteButton, LinearLayout.LayoutParams(0, dp(42), 1f))

        card.addView(titleRow)
        card.addView(timer)
        card.addView(date)
        card.addView(actionRow)

        val cardParams = LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(12)
        }
        return card
    }

    private fun showCreateCountdownDialog() {
        val input = EditText(this).apply {
            hint = "Event name"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("New countdown")
            .setMessage("Give your event a name.")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Choose date", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = input.text.toString().trim().ifBlank { "Untitled event" }
                dialog.dismiss()
                val initial = System.currentTimeMillis() + 86_400_000L
                showDateTimePicker(initial) { selected ->
                    events.add(
                        CountdownEvent(
                            id = UUID.randomUUID().toString(),
                            title = name,
                            target = selected,
                            favorite = false
                        )
                    )
                    if (selectedWidgetId == null) selectedWidgetId = events.last().id
                    saveEvents()
                    renderEvents()
                    Toast.makeText(this, "Countdown added", Toast.LENGTH_SHORT).show()
                }
            }
        }
        dialog.show()
    }

    private fun showDateTimePicker(initialTime: Long, onSelected: (Long) -> Unit) {
        val initial = Calendar.getInstance().apply { timeInMillis = initialTime }
        DatePickerDialog(
            this,
            { _, year, month, day ->
                val chosen = Calendar.getInstance().apply {
                    timeInMillis = initialTime
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                TimePickerDialog(
                    this,
                    { _, hour, minute ->
                        chosen.set(Calendar.HOUR_OF_DAY, hour)
                        chosen.set(Calendar.MINUTE, minute)
                        chosen.set(Calendar.SECOND, 0)
                        chosen.set(Calendar.MILLISECOND, 0)
                        onSelected(chosen.timeInMillis)
                    },
                    initial.get(Calendar.HOUR_OF_DAY),
                    initial.get(Calendar.MINUTE),
                    false
                ).show()
            },
            initial.get(Calendar.YEAR),
            initial.get(Calendar.MONTH),
            initial.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun confirmDelete(event: CountdownEvent) {
        AlertDialog.Builder(this)
            .setTitle("Delete countdown?")
            .setMessage("Remove ${event.title} from your saved countdowns?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                events.removeAll { it.id == event.id }
                if (selectedWidgetId == event.id) selectedWidgetId = null
                saveEvents()
                renderEvents()
                Toast.makeText(this, "Countdown deleted", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun updateCountdownTexts() {
        events.forEach { event ->
            timerViews[event.id]?.text = formatRemaining(event.target)
        }
    }

    private fun formatRemaining(target: Long): String {
        val difference = target - System.currentTimeMillis()
        if (difference <= 0) return "TIME IS UP!"
        val days = difference / 86_400_000
        val hours = (difference / 3_600_000) % 24
        val minutes = (difference / 60_000) % 60
        val seconds = (difference / 1_000) % 60
        return String.format(
            Locale.getDefault(),
            "%d days  %02d:%02d:%02d",
            days, hours, minutes, seconds
        )
    }

    private fun styledButton(label: String, color: Int): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 11f
            setTextColor(Color.WHITE)
            backgroundTintList = ColorStateList.valueOf(color)
            minWidth = 0
            minimumWidth = 0
            minHeight = dp(42)
            minimumHeight = dp(42)
            setPadding(dp(4), 0, dp(4), 0)
        }
    }

    private fun roundedBackground(fill: Int, stroke: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(17).toFloat()
            setStroke(dp(1), stroke)
        }
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
