package de.akzepabel.textclock.ui

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.graphics.Typeface
import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.math.roundToInt
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.skydoves.colorpickerview.ColorPickerDialog
import com.skydoves.colorpickerview.listeners.ColorEnvelopeListener
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.color.DynamicColors
import com.google.android.material.slider.Slider
import de.akzepabel.textclock.R
import de.akzepabel.textclock.util.WidgetAlignment
import de.akzepabel.textclock.util.WidgetFont
import de.akzepabel.textclock.util.WidgetPrefs
import de.akzepabel.textclock.util.WidgetSettings
import de.akzepabel.textclock.widget.TextClockWidget

class SettingsActivity : AppCompatActivity() {

    companion object {
        private const val STATE_MINUTE_COLOR = "minute_color"
        private const val STATE_HOUR_COLOR = "hour_color"
        private const val STATE_DOTS_COLOR = "dots_color"
        private const val STATE_DATE_COLOR = "date_color"
        private const val STATE_WIDGET_ID = "widget_id"
        private const val STATE_FONT = "font"
        private const val STATE_ALIGNMENT = "alignment"
    }

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var lastExactOk: Boolean? = null

    private lateinit var swatchMinute: View
    private lateinit var swatchHour: View
    private lateinit var swatchDots: View
    private lateinit var swatchDate: View
    private lateinit var toggleQuarters: MaterialButtonToggleGroup
    private lateinit var toggleTwenty: MaterialButtonToggleGroup
    private lateinit var toggleAlignment: MaterialButtonToggleGroup
    private lateinit var btnMoreFonts: MaterialButton
    private lateinit var switchBackground: MaterialSwitch
    private lateinit var switchDate: MaterialSwitch
    private lateinit var sliderBackgroundOpacity: Slider
    private lateinit var sliderMinuteSize: Slider
    private lateinit var sliderHourSize: Slider
    private lateinit var sliderDateSize: Slider
    private lateinit var sliderLetterSpacing: Slider
    private lateinit var sliderMinuteX: Slider
    private lateinit var sliderMinuteY: Slider
    private lateinit var sliderHourX: Slider
    private lateinit var sliderHourY: Slider
    private lateinit var switchMinuteBold: MaterialSwitch
    private lateinit var switchHourBold: MaterialSwitch
    private lateinit var chipsFont: ChipGroup
    private lateinit var previewSection: FrameLayout

    private var minuteColor = WidgetSettings.DEFAULT_MINUTE_COLOR
    private var hourColor   = WidgetSettings.DEFAULT_SECONDARY_COLOR
    private var dotsColor   = WidgetSettings.DEFAULT_SECONDARY_COLOR
    private var dateColor   = WidgetSettings.DEFAULT_SECONDARY_COLOR
    private var font = WidgetFont.STANDARD
    private var alignment = WidgetAlignment.STAGGERED
    private var fontsExpanded = false
    private val alignmentButtons = mapOf(
        R.id.btn_align_staggered to WidgetAlignment.STAGGERED, R.id.btn_align_center to WidgetAlignment.CENTER,
        R.id.btn_align_left to WidgetAlignment.LEFT, R.id.btn_align_right to WidgetAlignment.RIGHT,
    )


    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivityIfAvailable(this)
        super.onCreate(savedInstanceState)

        // Always set RESULT_CANCELED first (Android requirement)
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val manager = AppWidgetManager.getInstance(this)
        // Opened from the app drawer: edit the placed widgets instead of only showing the
        // reliability checks. A passed id is always trusted (launchers differ in when they bind).
        val placedIds = manager.getAppWidgetIds(ComponentName(this, TextClockWidget::class.java)).sorted()
        val fromDrawer = appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID
        if (fromDrawer && placedIds.isNotEmpty()) {
            appWidgetId = savedInstanceState?.getInt(STATE_WIDGET_ID)?.takeIf { it in placedIds }
                ?: placedIds.last()
        }

        setContentView(R.layout.activity_settings)

        setupHealthButtons()
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            findViewById<View>(R.id.preview_panel).visibility = View.GONE
            findViewById<View>(R.id.config_options).visibility = View.GONE
            findViewById<View>(R.id.save_bar).visibility = View.GONE
            findViewById<View>(R.id.settings_add_hint).visibility = View.VISIBLE
            if (manager.isRequestPinAppWidgetSupported) {
                findViewById<MaterialButton>(R.id.btn_pin_widget).apply {
                    visibility = View.VISIBLE
                    setOnClickListener {
                        manager.requestPinAppWidget(
                            ComponentName(this@SettingsActivity, TextClockWidget::class.java), null, null
                        )
                    }
                }
            }
            return
        }

        previewSection = findViewById(R.id.preview_section)
        previewSection.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 12 * resources.displayMetrics.density
            setColor(ContextCompat.getColor(this@SettingsActivity, R.color.slate))
        }
        // The preview is sized like the widget, so it can only be built once its width is known.
        previewSection.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) previewSection.post { updatePreview() }
        }

        swatchMinute = findViewById(R.id.swatch_minute)
        swatchHour   = findViewById(R.id.swatch_hour)
        swatchDots   = findViewById(R.id.swatch_dots)
        swatchDate   = findViewById(R.id.swatch_date)
        toggleQuarters = findViewById(R.id.toggle_quarters)
        toggleTwenty = findViewById(R.id.toggle_twenty)
        toggleAlignment = findViewById(R.id.toggle_alignment)
        btnMoreFonts = findViewById(R.id.btn_more_fonts)
        switchBackground = findViewById(R.id.switch_background)
        switchDate = findViewById(R.id.switch_date)
        sliderBackgroundOpacity = findViewById(R.id.slider_background_opacity)
        sliderMinuteSize = findViewById(R.id.slider_minute_size)
        sliderHourSize = findViewById(R.id.slider_hour_size)
        sliderDateSize = findViewById(R.id.slider_date_size)
        sliderDateSize.valueTo = WidgetSettings.maxDateSize.toFloat()
        sliderLetterSpacing = findViewById(R.id.slider_letter_spacing)
        sliderMinuteX = findViewById(R.id.slider_minute_x)
        sliderMinuteY = findViewById(R.id.slider_minute_y)
        sliderHourX = findViewById(R.id.slider_hour_x)
        sliderHourY = findViewById(R.id.slider_hour_y)
        switchMinuteBold = findViewById(R.id.switch_minute_bold)
        switchHourBold = findViewById(R.id.switch_hour_bold)
        chipsFont = findViewById(R.id.chips_font)
        setupChips(chipsFont, WidgetFont.entries.filter { it.isAvailable }, { it.label }, { font = it; updateFontChips() },
            { chip, f -> chip.typeface = f.typeface() ?: Typeface.DEFAULT })
        btnMoreFonts.setOnClickListener { fontsExpanded = !fontsExpanded; updateFontChips() }

        loadWidget(savedInstanceState)
        if (fromDrawer && placedIds.size > 1) setupWidgetChooser(placedIds)

        toggleQuarters.addOnButtonCheckedListener { _, _, checked -> if (checked) updatePreview() }
        toggleTwenty.addOnButtonCheckedListener { _, _, checked -> if (checked) updatePreview() }
        toggleAlignment.addOnButtonCheckedListener { _, id, checked ->
            if (checked) { alignment = alignmentButtons.getValue(id); updatePreview() }
        }
        switchBackground.setOnCheckedChangeListener { _, _ -> updatePreview() }
        switchDate.setOnCheckedChangeListener { _, _ -> updatePreview() }
        sliderBackgroundOpacity.addOnChangeListener { _, _, _ -> updatePreview() }
        sliderMinuteSize.addOnChangeListener { _, _, _ -> updatePreview() }
        sliderHourSize.addOnChangeListener { _, _, _ -> updatePreview() }
        sliderDateSize.addOnChangeListener { _, _, _ -> updatePreview() }
        sliderLetterSpacing.addOnChangeListener { _, _, _ -> updatePreview() }
        positionSliders().forEach { it.addOnChangeListener { _, _, _ -> updatePreview() } }
        findViewById<MaterialButton>(R.id.btn_minute_reset).setOnClickListener {
            sliderMinuteX.value = 0f; sliderMinuteY.value = 0f
        }
        findViewById<MaterialButton>(R.id.btn_hour_reset).setOnClickListener {
            sliderHourX.value = 0f; sliderHourY.value = 0f
        }
        switchMinuteBold.setOnCheckedChangeListener { _, _ -> updatePreview() }
        switchHourBold.setOnCheckedChangeListener { _, _ -> updatePreview() }

        swatchMinute.setOnClickListener { pickColor(minuteColor) { minuteColor = it; applySwatchColor(swatchMinute, it); updatePreview() } }
        swatchHour.setOnClickListener   { pickColor(hourColor)   { hourColor   = it; applySwatchColor(swatchHour,   it); updatePreview() } }
        swatchDots.setOnClickListener   { pickColor(dotsColor)   { dotsColor   = it; applySwatchColor(swatchDots,   it); updatePreview() } }
        swatchDate.setOnClickListener   { pickColor(dateColor)   { dateColor   = it; applySwatchColor(swatchDate,   it); updatePreview() } }

        setupPreviewDrag()
        updatePreview()

        findViewById<MaterialButton>(R.id.btn_save).setOnClickListener { save() }
    }

    /** Fills the controls from [appWidgetId]'s prefs; [state] restores unsaved choices after rotation. */
    private fun loadWidget(state: Bundle?) {
        val saved = WidgetPrefs.get(this, appWidgetId)
        minuteColor = state?.getInt(STATE_MINUTE_COLOR, saved.minuteColor) ?: saved.minuteColor
        hourColor   = state?.getInt(STATE_HOUR_COLOR, saved.hourColor) ?: saved.hourColor
        dotsColor   = state?.getInt(STATE_DOTS_COLOR, saved.dotsColor) ?: saved.dotsColor
        dateColor   = state?.getInt(STATE_DATE_COLOR, saved.dateColor) ?: saved.dateColor
        // A font this device lacks (e.g. after a restore) is drawn in the default font anyway.
        font = (state?.getString(STATE_FONT)?.let { n -> WidgetFont.entries.firstOrNull { it.name == n } } ?: saved.font)
            .takeIf { it.isAvailable } ?: WidgetFont.STANDARD
        alignment = state?.getString(STATE_ALIGNMENT)?.let { n -> WidgetAlignment.entries.firstOrNull { it.name == n } }
            ?: saved.alignment

        applySwatchColor(swatchMinute, minuteColor)
        applySwatchColor(swatchHour, hourColor)
        applySwatchColor(swatchDots, dotsColor)
        applySwatchColor(swatchDate, dateColor)
        toggleQuarters.check(if (saved.traditional) R.id.btn_quarters_traditional else R.id.btn_quarters_nach)
        toggleTwenty.check(if (saved.zwanzig) R.id.btn_twenty_zwanzig else R.id.btn_twenty_halb)
        switchBackground.isChecked = saved.background
        sliderBackgroundOpacity.value = saved.backgroundOpacity.toFloat()
        switchDate.isChecked = saved.showDate
        sliderMinuteSize.value = saved.minuteSize.toFloat()
        sliderHourSize.value = saved.hourSize.toFloat()
        sliderDateSize.value = saved.dateSize.coerceAtMost(WidgetSettings.maxDateSize).toFloat()
        sliderLetterSpacing.value = saved.letterSpacing.toFloat()
        sliderMinuteX.value = saved.minuteX.toFloat()
        sliderMinuteY.value = saved.minuteY.toFloat()
        sliderHourX.value = saved.hourX.toFloat()
        sliderHourY.value = saved.hourY.toFloat()
        switchMinuteBold.isChecked = saved.minuteBold
        switchHourBold.isChecked = saved.hourBold
        chipsFont.check(chipsFont.findViewWithTag<Chip>(font).id)
        toggleAlignment.check(alignmentButtons.entries.first { it.value == alignment }.key)
        fontsExpanded = false
        updateFontChips()
        updatePreview()
    }

    /** Shows the first fonts and the chosen one; the rest wait behind "n weitere". */
    private fun updateFontChips() {
        val shownWhenCollapsed = 7
        var hidden = 0
        for (i in 0 until chipsFont.childCount) {
            val chip = chipsFont.getChildAt(i)
            val show = fontsExpanded || i < shownWhenCollapsed || chip.tag == font
            chip.visibility = if (show) View.VISIBLE else View.GONE
            if (!show) hidden++
        }
        btnMoreFonts.visibility =
            if (chipsFont.childCount > shownWhenCollapsed && (fontsExpanded || hidden > 0)) View.VISIBLE else View.GONE
        btnMoreFonts.text =
            if (fontsExpanded) getString(R.string.settings_fewer_fonts) else getString(R.string.settings_more_fonts, hidden)
    }

    /** One single-select chip per option, tagged with the option itself. */
    private fun <T : Any> setupChips(
        group: ChipGroup, options: List<T>, label: (T) -> Int, onPicked: (T) -> Unit,
        style: (Chip, T) -> Unit = { _, _ -> }
    ) {
        options.forEach { option ->
            group.addView((layoutInflater.inflate(R.layout.settings_chip, group, false) as Chip).apply {
                id = View.generateViewId()
                text = getString(label(option))
                tag = option
                // Chip ids are generated, so their state is restored from STATE_* instead.
                isSaveEnabled = false
                style(this, option)
            })
        }
        group.setOnCheckedStateChangeListener { g, checkedIds ->
            @Suppress("UNCHECKED_CAST")
            checkedIds.firstOrNull()?.let { onPicked(g.findViewById<Chip>(it).tag as T); updatePreview() }
        }
    }

    /** Several widgets placed and opened from the app drawer: one button per widget. */
    private fun setupWidgetChooser(ids: List<Int>) {
        val group = findViewById<MaterialButtonToggleGroup>(R.id.widget_chooser)
        group.visibility = View.VISIBLE
        ids.forEachIndexed { i, id ->
            val button = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                this.id = View.generateViewId()
                text = getString(R.string.settings_widget_n, i + 1)
                tag = id
            }
            group.addView(button)
            if (id == appWidgetId) group.check(button.id)
        }
        group.addOnButtonCheckedListener { _, buttonId, checked ->
            if (!checked) return@addOnButtonCheckedListener
            appWidgetId = group.findViewById<View>(buttonId).tag as Int
            loadWidget(null)
        }
    }

    private fun setupHealthButtons() {
        findViewById<MaterialButton>(R.id.btn_health_exact).setOnClickListener {
            // The row is only shown on API 31+, but never leave the button as a no-op.
            openSettings(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appUri())
                else
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri())
            )
        }
        findViewById<MaterialButton>(R.id.btn_health_battery).setOnClickListener {
            openSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        findViewById<MaterialButton>(R.id.btn_health_autostart).setOnClickListener {
            openSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri()))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(STATE_MINUTE_COLOR, minuteColor)
        outState.putInt(STATE_HOUR_COLOR, hourColor)
        outState.putInt(STATE_DOTS_COLOR, dotsColor)
        outState.putInt(STATE_DATE_COLOR, dateColor)
        outState.putInt(STATE_WIDGET_ID, appWidgetId)
        outState.putString(STATE_FONT, font.name)
        outState.putString(STATE_ALIGNMENT, alignment.name)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        val exactOk = refreshHealth()
        // Returning from the exact-alarm settings screen with the permission newly granted
        // is when the chain can be upgraded to an exact alarm. Only re-arm on that change,
        // so opening (or cancelling) the config never starts an orphaned chain.
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            if (exactOk && lastExactOk == false) TextClockWidget.scheduleUpdates(this)
        }
        lastExactOk = exactOk
    }

    private fun currentSettings() = WidgetSettings(
        minuteColor = minuteColor, hourColor = hourColor, dotsColor = dotsColor, dateColor = dateColor,
        traditional = toggleQuarters.checkedButtonId == R.id.btn_quarters_traditional,
        zwanzig = toggleTwenty.checkedButtonId == R.id.btn_twenty_zwanzig,
        background = switchBackground.isChecked, backgroundOpacity = sliderBackgroundOpacity.value.toInt(),
        showDate = switchDate.isChecked, font = font, alignment = alignment,
        minuteSize = sliderMinuteSize.value.toInt(), hourSize = sliderHourSize.value.toInt(), dateSize = sliderDateSize.value.toInt(),
        minuteBold = switchMinuteBold.isChecked, hourBold = switchHourBold.isChecked,
        letterSpacing = sliderLetterSpacing.value.toInt(),
        minuteX = sliderMinuteX.value.toInt(), minuteY = sliderMinuteY.value.toInt(),
        hourX = sliderHourX.value.toInt(), hourY = sliderHourY.value.toInt(),
    )

    private fun positionSliders() = listOf(sliderMinuteX, sliderMinuteY, sliderHourX, sliderHourY)

    /** "12 % nach links" for a shift along one axis; [negative] and [positive] name its two directions. */
    private fun shiftText(value: Int, negative: Int, positive: Int) = when {
        value == 0 -> getString(R.string.shift_none)
        value < 0 -> getString(negative, -value)
        else -> getString(positive, value)
    }

    private fun updatePreview() {
        val settings = currentSettings()
        fun value(id: Int, text: String) { findViewById<TextView>(id).text = text }
        fun percent(n: Int) = getString(R.string.settings_percent, n)
        value(R.id.minute_size_value, percent(settings.minuteSize))
        value(R.id.hour_size_value, percent(settings.hourSize))
        value(R.id.date_size_value, percent(settings.dateSize))
        value(R.id.background_opacity_value, percent(settings.backgroundOpacity))
        value(
            R.id.letter_spacing_value,
            if (settings.letterSpacing == 0) getString(R.string.settings_letter_spacing_normal)
            else "%+d %%".format(settings.letterSpacing)
        )
        value(R.id.minute_x_value, shiftText(settings.minuteX, R.string.shift_left, R.string.shift_right))
        value(R.id.minute_y_value, shiftText(settings.minuteY, R.string.shift_down, R.string.shift_up))
        value(R.id.hour_x_value, shiftText(settings.hourX, R.string.shift_left, R.string.shift_right))
        value(R.id.hour_y_value, shiftText(settings.hourY, R.string.shift_down, R.string.shift_up))
        findViewById<View>(R.id.btn_minute_reset).isEnabled = settings.minuteX != 0 || settings.minuteY != 0
        findViewById<View>(R.id.btn_hour_reset).isEnabled = settings.hourX != 0 || settings.hourY != 0
        for (id in intArrayOf(R.id.background_opacity_label, R.id.background_opacity_value)) {
            findViewById<View>(id).isEnabled = settings.background
        }
        sliderBackgroundOpacity.isEnabled = settings.background

        // Inflate the same RemoteViews the launcher gets, at the preview's size.
        val density = resources.displayMetrics.density
        if (previewSection.width == 0) return
        val views = TextClockWidget.buildPreviewViews(
            this, settings, previewSection.width / density, previewSection.height / density
        )
        runCatching { views.apply(this, previewSection) }
            .onSuccess { previewSection.removeAllViews(); previewSection.addView(it) }
    }

    /**
     * Dragging in the preview moves the clock word nearest to where the finger went down, by
     * setting that word's position sliders (which stay as the accessible, exact way to do it).
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun setupPreviewDrag() {
        var sliderX: Slider? = null
        var sliderY: Slider? = null
        var downX = 0f; var downY = 0f; var startX = 0f; var startY = 0f
        previewSection.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val origin = IntArray(2).also { v.getLocationOnScreen(it) }
                    fun distance(id: Int): Float {
                        val word = v.findViewById<View>(id) ?: return Float.MAX_VALUE
                        val at = IntArray(2).also { word.getLocationOnScreen(it) }
                        return hypot(at[0] - origin[0] + word.width / 2f - e.x, at[1] - origin[1] + word.height / 2f - e.y)
                    }
                    val hour = distance(R.id.tv_hour) < distance(R.id.tv_minute_part)
                    sliderX = if (hour) sliderHourX else sliderMinuteX
                    sliderY = if (hour) sliderHourY else sliderMinuteY
                    downX = e.x; downY = e.y; startX = sliderX!!.value; startY = sliderY!!.value
                    v.parent.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_MOVE -> if (v.width > 0 && v.height > 0) {
                    // A centred row moves by half the padding the slider adds; an aligned row by all
                    // of it, and only away from its edge.
                    val (perPercent, range) = when (alignment) {
                        WidgetAlignment.LEFT -> 1f to 0f..sliderX!!.valueTo
                        WidgetAlignment.RIGHT -> 1f to sliderX!!.valueFrom..0f
                        else -> 2f to sliderX!!.valueFrom..sliderX!!.valueTo
                    }
                    val x = startX + (e.x - downX) / v.width * 100f * perPercent
                    val y = startY - (e.y - downY) / v.height * 100f
                    sliderX?.let { it.value = x.roundToInt().toFloat().coerceIn(range) }
                    sliderY?.let { it.value = y.roundToInt().toFloat().coerceIn(it.valueFrom, it.valueTo) }
                }
            }
            true
        }
    }

    private fun appUri() = Uri.fromParts("package", packageName, null)

    private fun openSettings(intent: Intent) {
        // Not every OEM ships every settings screen; never crash the config activity.
        runCatching { startActivity(intent) }
    }

    private fun canScheduleExact(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    private fun isBatteryExempt(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    /** Updates the health rows and returns whether exact alarms are available. */
    private fun refreshHealth(): Boolean {
        val exactOk = canScheduleExact()
        val batteryOk = isBatteryExempt()
        findViewById<View>(R.id.health_row_exact).visibility =
            if (exactOk) View.GONE else View.VISIBLE
        findViewById<View>(R.id.health_row_battery).visibility =
            if (batteryOk) View.GONE else View.VISIBLE
        findViewById<View>(R.id.health_attention).visibility =
            if (exactOk && batteryOk) View.GONE else View.VISIBLE
        findViewById<View>(R.id.health_ok).visibility =
            if (exactOk && batteryOk) View.VISIBLE else View.GONE
        return exactOk
    }

    private fun applySwatchColor(view: View, color: Int) {
        val stroke = (2 * resources.displayMetrics.density).toInt()
        view.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setStroke(stroke, 0xFF888888.toInt())
        }
    }

    private fun pickColor(current: Int, onPicked: (Int) -> Unit) {
        val builder = ColorPickerDialog.Builder(this)
            .setTitle(getString(R.string.settings_pick_color))
            .setPositiveButton(getString(android.R.string.ok),
                ColorEnvelopeListener { envelope, _ -> onPicked(envelope.color) })
            .setNegativeButton(getString(android.R.string.cancel)) { d, _ -> d.dismiss() }
            .attachAlphaSlideBar(true)
            .attachBrightnessSlideBar(true)
        builder.colorPickerView.setInitialColor(current)
        builder.show()
    }

    private fun save() {
        WidgetPrefs.save(this, appWidgetId, currentSettings())

        val manager = AppWidgetManager.getInstance(this)
        TextClockWidget.updateWidget(this, manager, appWidgetId)

        val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(RESULT_OK, resultValue)
        finish()
    }
}
