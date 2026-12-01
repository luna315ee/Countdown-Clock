package com.example.countdownclock

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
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
    var favorite: Boolean,
    var createdAt: Long,
    var imageUri: String? = null,
    var category: String = "General",
    var notes: String = ""
)

data class CountdownPalette(
    val background: Int,
    val card: Int,
    val border: Int,
    val accent: Int,
    val text: Int,
    val muted: Int
)

object CountdownThemes {
    fun palette(context: Context): CountdownPalette {
        val prefs = context.getSharedPreferences("countdown", Context.MODE_PRIVATE)
        val id = prefs.getString("theme_id", "oneui") ?: "oneui"
        if (id == "custom") {
            val bg = parseColor(prefs.getString("custom_background", "#111322"), Color.rgb(17, 19, 34))
            val accent = parseColor(prefs.getString("custom_accent", "#A6ABFF"), Color.rgb(166, 171, 255))
            val light = luminance(bg) > 0.52
            return CountdownPalette(
                background = bg,
                card = blend(bg, if (light) Color.WHITE else Color.WHITE, if (light) 0.72f else 0.10f),
                border = blend(bg, accent, 0.38f),
                accent = accent,
                text = if (light) Color.rgb(25, 29, 43) else Color.WHITE,
                muted = if (light) Color.rgb(83, 91, 112) else Color.rgb(177, 183, 207)
            )
        }
        return when (id) {
            "oneui" -> CountdownPalette(
                Color.rgb(243, 245, 250), Color.WHITE, Color.rgb(229, 233, 241),
                Color.rgb(69, 104, 232), Color.rgb(24, 29, 42), Color.rgb(103, 112, 129)
            )
            "amoled" -> CountdownPalette(
                Color.rgb(5, 5, 8), Color.rgb(17, 17, 22), Color.rgb(43, 43, 54),
                Color.rgb(105, 231, 194), Color.WHITE, Color.rgb(166, 177, 184)
            )
            "ocean" -> CountdownPalette(
                Color.rgb(8, 27, 42), Color.rgb(17, 45, 64), Color.rgb(35, 77, 102),
                Color.rgb(83, 205, 232), Color.WHITE, Color.rgb(166, 194, 207)
            )
            "sunset" -> CountdownPalette(
                Color.rgb(39, 21, 43), Color.rgb(58, 34, 61), Color.rgb(102, 65, 99),
                Color.rgb(255, 174, 125), Color.WHITE, Color.rgb(207, 177, 203)
            )
            "forest" -> CountdownPalette(
                Color.rgb(15, 34, 24), Color.rgb(30, 54, 39), Color.rgb(62, 96, 69),
                Color.rgb(153, 220, 155), Color.WHITE, Color.rgb(180, 202, 180)
            )
            "light" -> CountdownPalette(
                Color.rgb(242, 245, 252), Color.WHITE, Color.rgb(215, 222, 236),
                Color.rgb(78, 91, 205), Color.rgb(27, 34, 53), Color.rgb(91, 101, 123)
            )
            else -> CountdownPalette(
                Color.rgb(17, 19, 34), Color.rgb(27, 30, 50), Color.rgb(54, 59, 91),
                Color.rgb(166, 171, 255), Color.WHITE, Color.rgb(163, 168, 195)
            )
        }
    }

    fun name(id: String): String = when (id) {
        "oneui" -> "One UI"
        "amoled" -> "AMOLED"
        "ocean" -> "Ocean"
        "sunset" -> "Sunset"
        "forest" -> "Forest"
        "light" -> "Light"
        "custom" -> "Custom"
        else -> "Midnight"
    }

    private fun parseColor(value: String?, fallback: Int): Int =
        try { Color.parseColor(value ?: "") } catch (_: Exception) { fallback }

    private fun luminance(color: Int): Double {
        fun channel(v: Int): Double {
            val x = v / 255.0
            return if (x <= 0.04045) x / 12.92 else Math.pow((x + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(Color.red(color)) +
            0.7152 * channel(Color.green(color)) +
            0.0722 * channel(Color.blue(color))
    }

    private fun blend(from: Int, to: Int, amount: Float): Int {
        val a = amount.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(from) * (1f - a) + Color.red(to) * a).toInt(),
            (Color.green(from) * (1f - a) + Color.green(to) * a).toInt(),
            (Color.blue(from) * (1f - a) + Color.blue(to) * a).toInt()
        )
    }
}

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val events = mutableListOf<CountdownEvent>()
    private val timerViews = mutableMapOf<String, TextView>()
    private val progressViews = mutableMapOf<String, ProgressBar>()
    private val progressLabels = mutableMapOf<String, TextView>()
    private val prefs by lazy { getSharedPreferences("countdown", Context.MODE_PRIVATE) }

    private var selectedWidgetId: String? = null
    private var favoritesOnly = false
    private var newestFirst = false
    private var pendingPhotoEventId: String? = null
    private var pendingBackupData: String? = null
    private lateinit var eventList: LinearLayout
    private lateinit var countSummary: TextView
    private lateinit var overview: TextView
    private lateinit var searchInput: EditText
    private lateinit var filterButton: Button
    private lateinit var sortButton: Button
    private lateinit var root: LinearLayout

    private val palette: CountdownPalette
        get() = CountdownThemes.palette(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadEvents()
        applySystemBars()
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

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == EXPORT_REQUEST && resultCode == RESULT_OK) {
            val uri = data?.data
            val backup = pendingBackupData
            if (uri != null && backup != null) try { contentResolver.openOutputStream(uri)?.use { it.write(backup.toByteArray(Charsets.UTF_8)) }; Toast.makeText(this, "Backup exported", Toast.LENGTH_SHORT).show() } catch (_: Exception) { Toast.makeText(this, "Export failed", Toast.LENGTH_LONG).show() }
            pendingBackupData = null
            return
        }
        if (requestCode == IMPORT_REQUEST && resultCode == RESULT_OK && data?.data != null) { restoreBackup(data.data!!); return }
        if (requestCode == IMAGE_PICK_REQUEST && resultCode == RESULT_OK) {
            val uri = data?.data
            val event = events.firstOrNull { it.id == pendingPhotoEventId }
            if (uri != null && event != null) {
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {
                    // Some photo providers grant temporary access only.
                }
                val previousUri = event.imageUri
                event.imageUri = uri.toString()
                if (!previousUri.isNullOrBlank() && previousUri != event.imageUri) {
                    try {
                        contentResolver.releasePersistableUriPermission(
                            android.net.Uri.parse(previousUri),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (_: Exception) {}
                }
                saveEvents()
                renderEvents()
                Toast.makeText(this, "Widget photo updated", Toast.LENGTH_SHORT).show()
            }
        }
        pendingPhotoEventId = null
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            updateCountdownTexts()
            handler.postDelayed(this, 1_000)
        }
    }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.background)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(28))
        }

        val eyebrow = TextView(this).apply {
            text = "COUNTDOWN CLOCK  •  VERSION 8"
            textSize = 10f
            letterSpacing = 0.12f
            setTextColor(palette.muted)
        }
        val heading = TextView(this).apply {
            text = "Countdowns"
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.text)
            setPadding(0, dp(5), 0, dp(4))
        }
        val intro = TextView(this).apply {
            text = "Your important dates, all in one place."
            textSize = 14f
            setTextColor(palette.muted)
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(17), 0, dp(8))
        }
        countSummary = TextView(this).apply {
            textSize = 11f
            setTextColor(palette.muted)
        }
        topRow.addView(countSummary, LinearLayout.LayoutParams(0, -2, 1f))
        val themeButton = styledButton("Theme: ${CountdownThemes.name(prefs.getString("theme_id", "oneui") ?: "oneui")}", palette.card, palette.accent).apply {
            setOnClickListener { showThemeChooser() }
        }
        topRow.addView(themeButton, LinearLayout.LayoutParams(-2, dp(40)))

        val addButton = styledButton("+  Add countdown", palette.accent, contrastText(palette.accent)).apply {
            textSize = 14f
            setOnClickListener { showCreateCountdownDialog() }
        }
        val quickLabel = TextView(this).apply {
            text = "QUICK ADD"
            textSize = 11f
            letterSpacing = 0.08f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.muted)
            setPadding(0, dp(10), 0, dp(8))
        }
        val quickRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val presets = listOf(Pair("1 hour", 3_600_000L), Pair("Tomorrow", 86_400_000L), Pair("7 days", 604_800_000L), Pair("30 days", 2_592_000_000L))
        presets.forEachIndexed { i, preset ->
            val b = styledButton(preset.first, palette.card, palette.text).apply { textSize = 10f; setOnClickListener { quickAddCountdown(preset.first, preset.second) } }
            quickRow.addView(b, LinearLayout.LayoutParams(0, dp(40), 1f).apply { if (i < presets.lastIndex) marginEnd = dp(5) })
        }

        searchInput = EditText(this).apply {
            hint = "Search countdowns"
            textSize = 14f
            setSingleLine(true)
            setTextColor(palette.text)
            setHintTextColor(palette.muted)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = roundedBackground(palette.card, palette.border, 14)
        }
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderEvents()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        filterButton = styledButton("All events", palette.card, palette.text).apply {
            setOnClickListener {
                favoritesOnly = !favoritesOnly
                updateControlLabels()
                renderEvents()
            }
        }
        sortButton = styledButton("Sort: Soonest", palette.card, palette.text).apply {
            setOnClickListener {
                newestFirst = !newestFirst
                updateControlLabels()
                renderEvents()
            }
        }
        controls.addView(filterButton, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(7) })
        controls.addView(sortButton, LinearLayout.LayoutParams(0, dp(42), 1f))

        eventList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(16), 0, 0)
        }

        content.addView(eyebrow)
        content.addView(heading)
        content.addView(intro)
        overview = TextView(this).apply {
            textSize = 13f
            setTextColor(palette.text)
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = roundedBackground(palette.card, palette.border, 20)
        }
        content.addView(overview, matchWrap().apply { topMargin = dp(14); bottomMargin = dp(4) })
        content.addView(topRow)
        val backupRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(4), 0, dp(12)) }
        val backupButton = styledButton("Export backup", palette.card, palette.text).apply { setOnClickListener { exportBackup() } }
        val restoreButton = styledButton("Import backup", palette.card, palette.text).apply { setOnClickListener { importBackup() } }
        backupRow.addView(backupButton, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(6) })
        backupRow.addView(restoreButton, LinearLayout.LayoutParams(0, dp(40), 1f))
        content.addView(backupRow)
        content.addView(addButton, matchWrap().apply { bottomMargin = dp(8) })
        content.addView(quickLabel)
        content.addView(quickRow, matchWrap().apply { bottomMargin = dp(13) })
        content.addView(searchInput, matchWrap())
        content.addView(controls, matchWrap())
        content.addView(eventList, matchWrap())
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            }
            insets
        }
        setContentView(root)
        root.requestApplyInsets()
        updateControlLabels()
    }

    private fun applySystemBars() {
        val p = palette
        window.statusBarColor = p.background
        window.navigationBarColor = p.background
    }

    private fun applyTheme() {
        val query = if (::searchInput.isInitialized) searchInput.text.toString() else ""
        applySystemBars()
        buildUi()
        if (query.isNotEmpty()) searchInput.setText(query)
        renderEvents()
        CountdownWidget.refresh(this)
    }

    private fun updateControlLabels() {
        if (::filterButton.isInitialized) {
            filterButton.text = if (favoritesOnly) "★ Favorites" else "All events"
            filterButton.backgroundTintList = ColorStateList.valueOf(palette.card)
            filterButton.setTextColor(palette.text)
        }
        if (::sortButton.isInitialized) {
            sortButton.text = if (newestFirst) "Sort: Newest" else "Sort: Soonest"
            sortButton.backgroundTintList = ColorStateList.valueOf(palette.card)
            sortButton.setTextColor(palette.text)
        }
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
                    val now = System.currentTimeMillis()
                    events.add(
                        CountdownEvent(
                            id = item.optString("id", UUID.randomUUID().toString()),
                            title = item.optString("title", "Untitled event"),
                            target = item.optLong("target", now),
                            favorite = item.optBoolean("favorite", false),
                            createdAt = item.optLong("createdAt", now),
                            imageUri = item.optString("imageUri", "").takeIf { it.isNotBlank() && it != "null" },
                            category = item.optString("category", "General"),
                            notes = item.optString("notes", "")
                        )
                    )
                }
            } catch (_: Exception) {
                events.clear()
            }
        } else if (prefs.contains("target")) {
            val now = System.currentTimeMillis()
            events.add(
                CountdownEvent(
                    id = UUID.randomUUID().toString(),
                    title = prefs.getString("title", "My Countdown") ?: "My Countdown",
                    target = prefs.getLong("target", now),
                    favorite = false,
                    createdAt = now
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
                    .put("createdAt", event.createdAt)
                    .put("imageUri", event.imageUri ?: JSONObject.NULL)
                    .put("category", event.category)
                    .put("notes", event.notes)
            )
        }
        if (selectedWidgetId != null && events.none { it.id == selectedWidgetId }) {
            selectedWidgetId = null
        }
        if (selectedWidgetId == null && events.isNotEmpty()) selectedWidgetId = events.first().id

        prefs.edit()
            .putString("events_json", array.toString())
            .putString("selected_widget_id", selectedWidgetId)
            .apply()
        CountdownWidget.refresh(this)
    }

    private fun visibleEvents(): List<CountdownEvent> {
        val query = if (::searchInput.isInitialized) searchInput.text.toString().trim() else ""
        return events
            .filter { !favoritesOnly || it.favorite }
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true) || it.notes.contains(query, ignoreCase = true) }
            .sortedWith(
                if (newestFirst) {
                    compareByDescending<CountdownEvent> { it.favorite }
                        .thenByDescending { it.createdAt }
                } else {
                    compareByDescending<CountdownEvent> { it.favorite }
                        .thenBy { it.target }
                }
            )
    }

    private fun renderEvents() {
        if (!::eventList.isInitialized) return
        eventList.removeAllViews()
        timerViews.clear()
        progressViews.clear()
        progressLabels.clear()

        val shown = visibleEvents()
        val favorites = events.count { it.favorite }
        countSummary.text = "${events.size} SAVED  •  $favorites FAVORITES"
        val nowSummary = System.currentTimeMillis()
        val nextEvent = events.filter { it.target > nowSummary }.minByOrNull { it.target }
        val pastCount = events.count { it.target <= nowSummary }
        overview.text = if (nextEvent == null) "✨  No upcoming countdowns\n\n${events.size} saved  •  $pastCount finished" else "⏳  NEXT UP\n${nextEvent.title}\n${formatRemaining(nextEvent.target)}\n\n${events.size} saved  •  $favorites favorites  •  $pastCount finished"

        if (shown.isEmpty()) {
            val emptyText = when {
                events.isEmpty() -> "Nothing on the calendar yet. Add a countdown to get started."
                favoritesOnly && searchInput.text.isNotBlank() -> "No favorite countdowns match that search."
                favoritesOnly -> "No favorites yet. Tap the star on an event to save it here."
                else -> "No countdowns match that search."
            }
            val empty = TextView(this).apply {
                text = emptyText
                textSize = 14f
                setTextColor(palette.muted)
                gravity = Gravity.CENTER
                setPadding(dp(22), dp(28), dp(22), dp(28))
                background = roundedBackground(palette.card, palette.border, 17)
            }
            eventList.addView(empty, matchWrap())
            return
        }

        shown.forEachIndexed { index, event ->
            val item = createEventCard(event)
            eventList.addView(item, matchWrap())
            item.alpha = 0f
            item.translationY = dp(18).toFloat()
            item.scaleX = 0.985f
            item.scaleY = 0.985f
            item.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay((index * 55L).coerceAtMost(330L))
                .setDuration(280L)
                .setInterpolator(android.view.animation.DecelerateInterpolator())
                .start()
        }
        updateCountdownTexts()
    }

    private fun createEventCard(event: CountdownEvent): View {
        val p = palette
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(14))
            background = roundedBackground(p.card, p.border, 21)
        }

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = event.title
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(p.text)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        titleRow.addView(title, LinearLayout.LayoutParams(0, -2, 1f))

        val favoriteButton = TextView(this).apply {
            text = if (event.favorite) "★" else "☆"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(if (event.favorite) Color.rgb(255, 195, 75) else p.muted)
            contentDescription = if (event.favorite) "Remove favorite" else "Add favorite"
            setPadding(dp(10), 0, dp(2), 0)
            setOnClickListener {
                event.favorite = !event.favorite
                this.animate().cancel()
                this.scaleX = 0.75f
                this.scaleY = 0.75f
                this.animate().scaleX(1f).scaleY(1f).setDuration(220L)
                    .setInterpolator(android.view.animation.OvershootInterpolator(2.2f)).start()
                saveEvents()
                renderEvents()
            }
        }
        titleRow.addView(favoriteButton)
        val categoryTag = TextView(this).apply {
            text = "${categoryEmoji(event.category)}  ${event.category}  ▾"
            textSize = 11f
            setTextColor(p.accent)
            setPadding(dp(9), dp(5), dp(9), dp(5))
            background = roundedBackground(p.border, p.border, 12)
            setOnClickListener { chooseCategory(event) }
        }

        val timer = TextView(this).apply {
            textSize = 23f
            typeface = Typeface.MONOSPACE
            setTextColor(p.accent)
            setPadding(0, dp(12), 0, dp(4))
        }
        timerViews[event.id] = timer

        val date = TextView(this).apply {
            text = SimpleDateFormat("EEE, MMM d, yyyy  •  h:mm a", Locale.getDefault())
                .format(Date(event.target))
            textSize = 12f
            setTextColor(p.muted)
            setPadding(0, 0, 0, dp(7))
        }

        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = progressPercent(event)
            progressTintList = ColorStateList.valueOf(p.accent)
            progressBackgroundTintList = ColorStateList.valueOf(p.border)
            minHeight = dp(6)
            maxHeight = dp(6)
        }
        progressViews[event.id] = progress

        val progressLabel = TextView(this).apply {
            textSize = 10f
            setTextColor(p.muted)
            setPadding(0, dp(4), 0, dp(10))
        }
        progressLabels[event.id] = progressLabel

        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val extraRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(7), 0, 0) }
        val notesButton = styledButton(if (event.notes.isBlank()) "Notes" else "Notes ✓", p.card, p.text).apply { setOnClickListener { showNotes(event) } }
        val duplicateButton = styledButton("Duplicate", p.card, p.text).apply { setOnClickListener { duplicateEvent(event) } }
        extraRow.addView(notesButton, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(5) })
        extraRow.addView(duplicateButton, LinearLayout.LayoutParams(0, dp(40), 1f))
        val photoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(7), 0, 0)
        }
        val widgetButton = styledButton(
            if (event.id == selectedWidgetId) "Widget ✓" else "Widget",
            if (event.id == selectedWidgetId) p.accent else p.card,
            if (event.id == selectedWidgetId) contrastText(p.accent) else p.text
        ).apply {
            setOnClickListener {
                selectedWidgetId = event.id
                saveEvents()
                renderEvents()
                Toast.makeText(this@MainActivity, "Widget now shows ${event.title}", Toast.LENGTH_SHORT).show()
            }
        }
        val editButton = styledButton("Edit", p.card, p.text).apply {
            setOnClickListener { showEditCountdownDialog(event) }
        }
        val photoButton = styledButton(
            if (event.imageUri == null) "Add widget photo" else "Change photo ✓",
            p.card,
            p.text
        ).apply {
            setOnClickListener { showPhotoOptions(event) }
        }
        val shareButton = styledButton("Share", p.card, p.text).apply {
            setOnClickListener { shareCountdown(event) }
        }
        val deleteButton = styledButton("Delete", p.card, Color.rgb(203, 74, 88)).apply {
            setOnClickListener { confirmDelete(event) }
        }

        actionRow.addView(widgetButton, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(7) })
        actionRow.addView(editButton, LinearLayout.LayoutParams(0, dp(42), 1f))
        photoRow.addView(photoButton, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(5) })
        photoRow.addView(shareButton, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(5) })
        photoRow.addView(deleteButton, LinearLayout.LayoutParams(0, dp(42), 1f))

        card.addView(titleRow)
        card.addView(categoryTag, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        card.addView(timer)
        card.addView(date)
        card.addView(progress, LinearLayout.LayoutParams(-1, dp(6)))
        card.addView(progressLabel)
        card.addView(actionRow)
        card.addView(extraRow)
        card.addView(photoRow)

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(card, matchWrap())
            setPadding(0, 0, 0, dp(12))
        }
    }

    private fun categoryEmoji(category: String): String = when (category) {
        "Birthday" -> "🎂"
        "Holiday" -> "🎉"
        "School" -> "📚"
        "Travel" -> "✈️"
        "Personal" -> "💫"
        "Work" -> "💼"
        "Event" -> "🎟️"
        else -> "📅"
    }

    private fun chooseCategory(event: CountdownEvent) {
        val categories = arrayOf("General", "Birthday", "Holiday", "School", "Travel", "Personal", "Work", "Event")
        AlertDialog.Builder(this).setTitle("Choose category")
            .setSingleChoiceItems(categories, categories.indexOf(event.category).coerceAtLeast(0)) { dialog, which ->
                event.category = categories[which]; saveEvents(); renderEvents(); dialog.dismiss()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun showNotes(event: CountdownEvent) {
        val input = EditText(this).apply { setText(event.notes); hint = "Add notes…"; minLines = 3; maxLines = 7; gravity = Gravity.TOP; setTextColor(palette.text); setHintTextColor(palette.muted) }
        AlertDialog.Builder(this).setTitle("Notes · ${event.title}").setView(input)
            .setNegativeButton("Cancel", null).setPositiveButton("Save") { _, _ ->
                event.notes = input.text.toString().trim(); saveEvents(); renderEvents(); Toast.makeText(this, "Notes saved", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private fun duplicateEvent(event: CountdownEvent) {
        val copy = CountdownEvent(UUID.randomUUID().toString(), "${event.title} (copy)", event.target, false, System.currentTimeMillis(), event.imageUri, event.category, event.notes)
        events.add(copy); if (selectedWidgetId == null) selectedWidgetId = copy.id
        saveEvents(); renderEvents(); Toast.makeText(this, "Countdown duplicated", Toast.LENGTH_SHORT).show()
    }

    private fun exportBackup() {
        val data = JSONObject().put("app", "CountdownClock").put("version", 8).put("exportedAt", System.currentTimeMillis()).put("events", JSONArray().also { arr ->
            events.forEach { e -> arr.put(JSONObject().put("id", e.id).put("title", e.title).put("target", e.target).put("favorite", e.favorite).put("createdAt", e.createdAt).put("category", e.category).put("notes", e.notes)) }
        })
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"; putExtra(Intent.EXTRA_TITLE, "countdown-backup.json") }
        pendingBackupData = data.toString(2); startActivityForResult(intent, EXPORT_REQUEST)
    }

    private fun importBackup() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }
        startActivityForResult(intent, IMPORT_REQUEST)
    }

    private fun restoreBackup(uri: android.net.Uri) {
        try {
            val json = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: throw IllegalStateException("Unable to open file")
            val array = JSONObject(json).getJSONArray("events")
            val imported = mutableListOf<CountdownEvent>()
            for (i in 0 until array.length()) {
                val e = array.getJSONObject(i); val now = System.currentTimeMillis()
                imported.add(CountdownEvent(UUID.randomUUID().toString(), e.optString("title", "Countdown"), e.optLong("target", now), e.optBoolean("favorite", false), e.optLong("createdAt", now), null, e.optString("category", "General"), e.optString("notes", "")))
            }
            AlertDialog.Builder(this).setTitle("Import ${imported.size} countdowns?").setMessage("Choose whether to replace your saved countdowns or merge them in.")
                .setNegativeButton("Cancel", null).setNeutralButton("Merge") { _, _ -> events.addAll(imported); saveEvents(); renderEvents(); Toast.makeText(this, "Backup merged", Toast.LENGTH_SHORT).show() }
                .setPositiveButton("Replace") { _, _ -> events.clear(); events.addAll(imported); selectedWidgetId = events.firstOrNull()?.id; saveEvents(); renderEvents(); Toast.makeText(this, "Backup restored", Toast.LENGTH_SHORT).show() }.show()
        } catch (e: Exception) { Toast.makeText(this, "Could not read backup. Choose a Countdown Clock JSON backup.", Toast.LENGTH_LONG).show() }
    }

    private fun quickAddCountdown(label: String, durationMs: Long) {
        val now = System.currentTimeMillis()
        val target = if (label == "Tomorrow") {
            Calendar.getInstance().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
        } else now + durationMs
        val event = CountdownEvent(UUID.randomUUID().toString(), label, target, false, now)
        events.add(event)
        if (selectedWidgetId == null) selectedWidgetId = event.id
        saveEvents()
        renderEvents()
        Toast.makeText(this, "Quick countdown added", Toast.LENGTH_SHORT).show()
    }

    private fun shareCountdown(event: CountdownEvent) {
        val dateText = SimpleDateFormat("EEE, MMM d, yyyy 'at' h:mm a", Locale.getDefault()).format(Date(event.target))
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, event.title + " — " + dateText + "\n" + formatRemaining(event.target) + " remaining")
        }
        startActivity(Intent.createChooser(intent, "Share countdown"))
    }

    private fun showCreateCountdownDialog() {
        val input = EditText(this).apply {
            hint = "Event name"
            setSingleLine(true)
            setTextColor(palette.text)
            setHintTextColor(palette.muted)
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
                val now = System.currentTimeMillis()
                showDateTimePicker(now + 86_400_000L) { selected ->
                    events.add(
                        CountdownEvent(UUID.randomUUID().toString(), name, selected, false, now)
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

    private fun showEditCountdownDialog(event: CountdownEvent) {
        val input = EditText(this).apply {
            setText(event.title)
            setSingleLine(true)
            setTextColor(palette.text)
            setHintTextColor(palette.muted)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Edit countdown")
            .setMessage("Change the event name, then choose its date and time.")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Choose date and time", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val newTitle = input.text.toString().trim().ifBlank { "Untitled event" }
                dialog.dismiss()
                showDateTimePicker(event.target) { selected ->
                    event.title = newTitle
                    event.target = selected
                    saveEvents()
                    renderEvents()
                    Toast.makeText(this, "Countdown updated", Toast.LENGTH_SHORT).show()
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

    private fun showPhotoOptions(event: CountdownEvent) {
        val options = if (event.imageUri == null) arrayOf("Choose photo") else arrayOf("Change photo", "Remove photo")
        AlertDialog.Builder(this)
            .setTitle("Widget photo")
            .setItems(options) { _, which ->
                if (event.imageUri != null && which == 1) {
                    try {
                        contentResolver.releasePersistableUriPermission(
                            android.net.Uri.parse(event.imageUri),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (_: Exception) {}
                    event.imageUri = null
                    saveEvents()
                    renderEvents()
                } else {
                    pendingPhotoEventId = event.id
                    val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "image/*"
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                    }
                    try {
                        startActivityForResult(picker, IMAGE_PICK_REQUEST)
                    } catch (_: Exception) {
                        Toast.makeText(this, "No photo picker is available on this device", Toast.LENGTH_LONG).show()
                    }
                }
            }
            .show()
    }

    private fun confirmDelete(event: CountdownEvent) {
        AlertDialog.Builder(this)
            .setTitle("Delete countdown?")
            .setMessage("Remove ${event.title} from your saved countdowns?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                events.removeAll { it.id == event.id }
                if (!event.imageUri.isNullOrBlank()) {
                    try {
                        contentResolver.releasePersistableUriPermission(
                            android.net.Uri.parse(event.imageUri),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (_: Exception) {}
                }
                if (selectedWidgetId == event.id) selectedWidgetId = null
                saveEvents()
                renderEvents()
                Toast.makeText(this, "Countdown deleted", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun showThemeChooser() {
        val options = arrayOf(
            "One UI", "Midnight", "AMOLED", "Ocean", "Sunset", "Forest", "Light", "Custom colors…"
        )
        AlertDialog.Builder(this)
            .setTitle("Choose your theme")
            .setItems(options) { _, which ->
                val ids = arrayOf("oneui", "midnight", "amoled", "ocean", "sunset", "forest", "light")
                if (which < ids.size) {
                    prefs.edit().putString("theme_id", ids[which]).apply()
                    applyTheme()
                    updateControlLabels()
                } else {
                    showCustomColorsDialog()
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showCustomColorsDialog() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), dp(4))
        }
        val accentInput = EditText(this).apply {
            hint = "Accent color, e.g. #8B7CFF"
            setSingleLine(true)
            setText(prefs.getString("custom_accent", "#A6ABFF"))
            setTextColor(palette.text)
        }
        val backgroundInput = EditText(this).apply {
            hint = "Background color, e.g. #111322"
            setSingleLine(true)
            setText(prefs.getString("custom_background", "#111322"))
            setTextColor(palette.text)
        }
        panel.addView(TextView(this).apply {
            text = "Accent color (hex)"
            setTextColor(palette.text)
            textSize = 12f
        })
        panel.addView(accentInput)
        panel.addView(TextView(this).apply {
            text = "Background color (hex)"
            setTextColor(palette.text)
            textSize = 12f
            setPadding(0, dp(8), 0, 0)
        })
        panel.addView(backgroundInput)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Make your own theme")
            .setView(panel)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Apply", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                try {
                    val accent = Color.parseColor(accentInput.text.toString().trim())
                    val background = Color.parseColor(backgroundInput.text.toString().trim())
                    prefs.edit()
                        .putString("theme_id", "custom")
                        .putString("custom_accent", String.format("#%06X", 0xFFFFFF and accent))
                        .putString("custom_background", String.format("#%06X", 0xFFFFFF and background))
                        .apply()
                    dialog.dismiss()
                    applyTheme()
                    updateControlLabels()
                    Toast.makeText(this, "Custom theme applied", Toast.LENGTH_SHORT).show()
                } catch (_: IllegalArgumentException) {
                    Toast.makeText(this, "Enter valid hex colors such as #8B7CFF", Toast.LENGTH_LONG).show()
                }
            }
        }
        dialog.show()
    }

    private fun updateCountdownTexts() {
        val now = System.currentTimeMillis()
        events.forEach { event ->
            timerViews[event.id]?.text = formatRemaining(event.target, now)
            progressViews[event.id]?.setProgress(progressPercent(event, now), true)
            progressLabels[event.id]?.text = "TIME ELAPSED  •  ${progressPercent(event, now)}%"
        }
    }

    private fun progressPercent(event: CountdownEvent, now: Long = System.currentTimeMillis()): Int {
        val total = event.target - event.createdAt
        if (total <= 0L || now >= event.target) return 100
        if (now <= event.createdAt) return 0
        return (((now - event.createdAt).toDouble() / total.toDouble()) * 100.0)
            .toInt().coerceIn(0, 100)
    }

    private fun formatRemaining(target: Long, now: Long = System.currentTimeMillis()): String {
        val difference = target - now
        if (difference <= 0) return "TIME IS UP!"
        val days = difference / 86_400_000
        val hours = (difference / 3_600_000) % 24
        val minutes = (difference / 60_000) % 60
        val seconds = (difference / 1_000) % 60
        return String.format(Locale.getDefault(), "%d days  %02d:%02d:%02d", days, hours, minutes, seconds)
    }

    private fun styledButton(label: String, fill: Int, foreground: Int): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 11f
            setTextColor(foreground)
            backgroundTintList = ColorStateList.valueOf(fill)
            minWidth = 0
            minimumWidth = 0
            minHeight = dp(42)
            minimumHeight = dp(42)
            setPadding(dp(5), 0, dp(5), 0)
            background = roundedBackground(fill, fill, 24)
        }
    }

    private fun roundedBackground(fill: Int, stroke: Int, radius: Int = 17): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), stroke)
        }
    }

    private fun contrastText(color: Int): Int {
        val brightness = (Color.red(color) * 299 + Color.green(color) * 587 + Color.blue(color) * 114) / 1000
        return if (brightness > 150) Color.rgb(22, 25, 40) else Color.WHITE
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val IMAGE_PICK_REQUEST = 7402
        private const val EXPORT_REQUEST = 7403
        private const val IMPORT_REQUEST = 7404
    }
}
