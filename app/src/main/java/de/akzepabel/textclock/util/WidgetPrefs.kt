package de.akzepabel.textclock.util

import android.content.Context
import android.content.SharedPreferences

object WidgetPrefs {
    private const val PREFS = "de.akzepabel.textclock.prefs"
    private const val KEY_MINUTE_COLOR = "minute_color_"
    private const val KEY_HOUR_COLOR   = "hour_color_"
    private const val KEY_DOTS_COLOR   = "dots_color_"
    private const val KEY_DATE_COLOR   = "date_color_"
    private const val KEY_TRADITIONAL  = "traditional_quarters_"
    private const val KEY_ZWANZIG      = "zwanzig_"
    private const val KEY_BACKGROUND   = "background_"
    private const val KEY_BACKGROUND_OPACITY = "background_opacity_"
    private const val KEY_SHOW_DATE    = "show_date_"
    private const val KEY_FONT         = "font_"
    private const val KEY_ALIGNMENT    = "alignment_"
    /** Was the one size of both lines; a widget saved back then gets it for the hour too. */
    private const val KEY_TEXT_SIZE    = "text_size_"
    private const val KEY_HOUR_SIZE    = "hour_size_"
    private const val KEY_DATE_SIZE    = "date_size_"
    private const val KEY_MINUTE_BOLD  = "minute_bold_"
    private const val KEY_HOUR_BOLD    = "hour_bold_"
    private const val KEY_LETTER_SPACING = "letter_spacing_"
    private const val KEY_MINUTE_X     = "minute_x_"
    private const val KEY_MINUTE_Y     = "minute_y_"
    private const val KEY_HOUR_X       = "hour_x_"
    private const val KEY_HOUR_Y       = "hour_y_"

    private val ALL_KEYS = listOf(
        KEY_MINUTE_COLOR, KEY_HOUR_COLOR, KEY_DOTS_COLOR, KEY_DATE_COLOR, KEY_TRADITIONAL,
        KEY_ZWANZIG, KEY_BACKGROUND, KEY_BACKGROUND_OPACITY, KEY_SHOW_DATE, KEY_FONT,
        KEY_ALIGNMENT, KEY_TEXT_SIZE, KEY_HOUR_SIZE, KEY_DATE_SIZE, KEY_MINUTE_BOLD, KEY_HOUR_BOLD, KEY_LETTER_SPACING,
        KEY_MINUTE_X, KEY_MINUTE_Y, KEY_HOUR_X, KEY_HOUR_Y,
    )

    fun get(ctx: Context, id: Int): WidgetSettings {
        val p = prefs(ctx)
        val d = WidgetSettings()
        return WidgetSettings(
            minuteColor = p.getInt(KEY_MINUTE_COLOR + id, d.minuteColor),
            hourColor = p.getInt(KEY_HOUR_COLOR + id, d.hourColor),
            dotsColor = p.getInt(KEY_DOTS_COLOR + id, d.dotsColor),
            dateColor = p.getInt(KEY_DATE_COLOR + id, d.dateColor),
            traditional = p.getBoolean(KEY_TRADITIONAL + id, d.traditional),
            zwanzig = p.getBoolean(KEY_ZWANZIG + id, d.zwanzig),
            background = p.getBoolean(KEY_BACKGROUND + id, d.background),
            backgroundOpacity = p.getInt(KEY_BACKGROUND_OPACITY + id, d.backgroundOpacity),
            showDate = p.getBoolean(KEY_SHOW_DATE + id, d.showDate),
            font = WidgetFont.entries.firstOrNull { it.name == p.getString(KEY_FONT + id, null) } ?: d.font,
            alignment = WidgetAlignment.entries.firstOrNull { it.name == p.getString(KEY_ALIGNMENT + id, null) }
                ?: d.alignment,
            minuteBold = p.getBoolean(KEY_MINUTE_BOLD + id, d.minuteBold),
            hourBold = p.getBoolean(KEY_HOUR_BOLD + id, d.hourBold),
            minuteSize = p.getInt(KEY_TEXT_SIZE + id, d.minuteSize).coerceTextSize(),
            hourSize = p.getInt(KEY_HOUR_SIZE + id, p.getInt(KEY_TEXT_SIZE + id, d.hourSize)).coerceTextSize(),
            // Kept as saved: a restore onto an older Android version caps it when rendering.
            dateSize = p.getInt(KEY_DATE_SIZE + id, d.dateSize).coerceIn(WidgetSettings.MIN_SIZE, 200),
            letterSpacing = p.getInt(KEY_LETTER_SPACING + id, d.letterSpacing).coerceSpacing(),
            minuteX = p.getInt(KEY_MINUTE_X + id, d.minuteX).coerceX(),
            minuteY = p.getInt(KEY_MINUTE_Y + id, d.minuteY).coerceY(),
            hourX = p.getInt(KEY_HOUR_X + id, d.hourX).coerceX(),
            hourY = p.getInt(KEY_HOUR_Y + id, d.hourY).coerceY(),
        )
    }

    fun save(ctx: Context, id: Int, s: WidgetSettings) = prefs(ctx).edit().put(id, s).apply()

    fun delete(ctx: Context, id: Int) = prefs(ctx).edit().remove(id).apply()

    fun move(ctx: Context, oldId: Int, newId: Int) {
        if (oldId == newId) return
        val s = get(ctx, oldId)
        prefs(ctx).edit().remove(oldId).put(newId, s).apply()
    }

    private fun SharedPreferences.Editor.put(id: Int, s: WidgetSettings) = this
        .putInt(KEY_MINUTE_COLOR + id, s.minuteColor)
        .putInt(KEY_HOUR_COLOR + id, s.hourColor)
        .putInt(KEY_DOTS_COLOR + id, s.dotsColor)
        .putInt(KEY_DATE_COLOR + id, s.dateColor)
        .putBoolean(KEY_TRADITIONAL + id, s.traditional)
        .putBoolean(KEY_ZWANZIG + id, s.zwanzig)
        .putBoolean(KEY_BACKGROUND + id, s.background)
        .putInt(KEY_BACKGROUND_OPACITY + id, s.backgroundOpacity.coerceIn(0, 100))
        .putBoolean(KEY_SHOW_DATE + id, s.showDate)
        .putString(KEY_FONT + id, s.font.name)
        .putString(KEY_ALIGNMENT + id, s.alignment.name)
        .putBoolean(KEY_MINUTE_BOLD + id, s.minuteBold)
        .putBoolean(KEY_HOUR_BOLD + id, s.hourBold)
        .putInt(KEY_TEXT_SIZE + id, s.minuteSize.coerceTextSize())
        .putInt(KEY_HOUR_SIZE + id, s.hourSize.coerceTextSize())
        .putInt(KEY_DATE_SIZE + id, s.dateSize.coerceIn(WidgetSettings.MIN_SIZE, 200))
        .putInt(KEY_LETTER_SPACING + id, s.letterSpacing.coerceSpacing())
        .putInt(KEY_MINUTE_X + id, s.minuteX.coerceX())
        .putInt(KEY_MINUTE_Y + id, s.minuteY.coerceY())
        .putInt(KEY_HOUR_X + id, s.hourX.coerceX())
        .putInt(KEY_HOUR_Y + id, s.hourY.coerceY())

    private fun SharedPreferences.Editor.remove(id: Int) = apply { ALL_KEYS.forEach { remove(it + id) } }

    private fun Int.coerceTextSize() = coerceIn(WidgetSettings.MIN_SIZE, WidgetSettings.MAX_TEXT_SIZE)
    private fun Int.coerceSpacing() =
        coerceIn(WidgetSettings.MIN_LETTER_SPACING, WidgetSettings.MAX_LETTER_SPACING)

    private fun Int.coerceX() = coerceIn(-WidgetSettings.MAX_SHIFT_X, WidgetSettings.MAX_SHIFT_X)
    private fun Int.coerceY() = coerceIn(-WidgetSettings.MAX_SHIFT_Y, WidgetSettings.MAX_SHIFT_Y)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
