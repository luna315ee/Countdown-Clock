package com.example.countdownclock

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private var target = System.currentTimeMillis() + 24L * 60 * 60 * 1000
    private var eventTitle = "My Countdown"
    private lateinit var titleView: TextView
    private lateinit var timerView: TextView
    private lateinit var targetView: TextView
    private lateinit var titleInput: EditText
    private lateinit var dateButton: Button
    private lateinit var timeButton: Button
    private lateinit var saveButton: Button
    private val prefs by lazy { getSharedPreferences("countdown", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        target = prefs.getLong("target", target)
        eventTitle = prefs.getString("title", eventTitle) ?: eventTitle
        buildUi()
        refreshLabels()
        tick()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 26, 24, 24)
            setBackgroundColor(Color.rgb(17, 19, 34))
        }
        titleView = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.rgb(164, 168, 202))
            gravity = Gravity.CENTER
            text = "COUNTDOWN CLOCK"
        }
        timerView = TextView(this).apply {
            textSize = 38f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, 20, 0, 20)
        }
        targetView = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.rgb(125, 133, 255))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 28)
        }
        titleInput = EditText(this).apply {
            setText(eventTitle)
            setSingleLine()
            hint = "Event name"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        dateButton = Button(this).apply { text = "Choose date" }
        timeButton = Button(this).apply { text = "Choose time" }
        saveButton = Button(this).apply { text = "Save countdown" }

        root.addView(titleView)
        root.addView(timerView)
        root.addView(targetView)
        root.addView(titleInput, LinearLayout.LayoutParams(-1, -2))
        root.addView(dateButton)
        root.addView(timeButton)
        root.addView(saveButton)

        dateButton.setOnClickListener { chooseDate() }
        timeButton.setOnClickListener { chooseTime() }
        saveButton.setOnClickListener {
            eventTitle = titleInput.text.toString().trim().ifBlank { "My Countdown" }
            prefs.edit().putString("title", eventTitle).putLong("target", target).apply()
            CountdownWidget.refresh(this)
            Toast.makeText(this, "Countdown saved and widget refreshed", Toast.LENGTH_SHORT).show()
            refreshLabels()
        }
        setContentView(root)
    }

    private fun chooseDate() {
        val c = Calendar.getInstance().apply { timeInMillis = target }
        DatePickerDialog(this, { _, year, month, day ->
            val newC = Calendar.getInstance().apply {
                timeInMillis = target
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
            }
            target = newC.timeInMillis
            refreshLabels()
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun chooseTime() {
        val c = Calendar.getInstance().apply { timeInMillis = target }
        TimePickerDialog(this, { _, hour, minute ->
            val newC = Calendar.getInstance().apply {
                timeInMillis = target
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
            }
            target = newC.timeInMillis
            refreshLabels()
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show()
    }

    private fun refreshLabels() {
        titleView.text = eventTitle.uppercase(Locale.getDefault())
        targetView.text = SimpleDateFormat("EEE, MMM d yyyy • h:mm a", Locale.getDefault())
            .format(Date(target))
    }

    private fun tick() {
        val left = target - System.currentTimeMillis()
        if (left <= 0) {
            timerView.text = "00 : 00 : 00 : 00"
        } else {
            val days = left / 86_400_000
            val hours = (left / 3_600_000) % 24
            val mins = (left / 60_000) % 60
            val secs = (left / 1_000) % 60
            timerView.text = String.format(
                Locale.getDefault(), "%02d : %02d : %02d : %02d",
                days, hours, mins, secs
            )
        }
        handler.postDelayed({ tick() }, 1_000)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
