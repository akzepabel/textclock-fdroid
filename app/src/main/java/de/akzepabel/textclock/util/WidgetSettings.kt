package de.akzepabel.textclock.util

import android.graphics.Typeface
import android.os.Build
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import androidx.annotation.StringRes
import de.akzepabel.textclock.R

/**
 * System font families only: launchers ignore app font resources in widget layouts. RemoteViews
 * can't set a typeface, so the font travels as a span in the text ([styled]).
 */
enum class WidgetFont(val family: String?, @StringRes val label: Int) {
    STANDARD(null, R.string.font_standard),
    THIN("sans-serif-thin", R.string.font_thin),
    LIGHT("sans-serif-light", R.string.font_light),
    MEDIUM("sans-serif-medium", R.string.font_medium),
    BLACK("sans-serif-black", R.string.font_black),
    CONDENSED("sans-serif-condensed", R.string.font_condensed),
    CONDENSED_LIGHT("sans-serif-condensed-light", R.string.font_condensed_light),
    SMALLCAPS("sans-serif-smallcaps", R.string.font_smallcaps),
    SOURCE_SANS("source-sans-pro", R.string.font_source_sans),
    SERIF("serif", R.string.font_serif),
    MONO("monospace", R.string.font_mono),
    TYPEWRITER("serif-monospace", R.string.font_typewriter),
    CASUAL("casual", R.string.font_casual),
    CURSIVE("cursive", R.string.font_cursive);

    /**
     * Whether this system has the family. An unknown name silently falls back to the default
     * font (in the launcher too, so sizing stays right), but then the option would do nothing.
     */
    val isAvailable: Boolean get() =
        family == null || Typeface.create(family, Typeface.NORMAL) !== Typeface.DEFAULT

    /** What [styled] text is drawn in. Null for plain STANDARD, so it measures exactly as before. */
    fun typeface(bold: Boolean = false): Typeface? =
        if (family == null && !bold) null
        else Typeface.create(family, if (bold) Typeface.BOLD else Typeface.NORMAL)

    fun styled(text: String, bold: Boolean = false): CharSequence {
        if (text.isEmpty() || (family == null && !bold)) return text
        return SpannableString(text).apply {
            family?.let { setSpan(TypefaceSpan(it), 0, text.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE) }
            if (bold) setSpan(StyleSpan(Typeface.BOLD), 0, text.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
        }
    }
}

enum class WidgetAlignment(@StringRes val label: Int) {
    /** Minute part left of centre, hour right of centre (the original look). */
    STAGGERED(R.string.align_staggered),
    CENTER(R.string.align_center),
    LEFT(R.string.align_left),
    RIGHT(R.string.align_right),
}

data class WidgetSettings(
    val minuteColor: Int = DEFAULT_MINUTE_COLOR,
    val hourColor: Int = DEFAULT_SECONDARY_COLOR,
    val dotsColor: Int = DEFAULT_SECONDARY_COLOR,
    val dateColor: Int = DEFAULT_SECONDARY_COLOR,
    val traditional: Boolean = true,
    val zwanzig: Boolean = false,
    val background: Boolean = false,
    val backgroundOpacity: Int = DEFAULT_BACKGROUND_OPACITY,
    val showDate: Boolean = true,
    val font: WidgetFont = WidgetFont.STANDARD,
    val minuteBold: Boolean = false,
    val hourBold: Boolean = false,
    val alignment: WidgetAlignment = WidgetAlignment.STAGGERED,
    /**
     * Percent of the size at which every minute part and hour fits an unmoved row (100 = the size
     * before this was adjustable), separately for the two lines. A line stops growing where its
     * current phrase no longer fits its row, so short phrases get bigger than long ones.
     */
    val minuteSize: Int = 100,
    val hourSize: Int = 100,
    /** Same for date and dots; above 100 their rows also get taller (API 31+ only). */
    val dateSize: Int = 100,
    /** Letter spacing of the clock words in hundredths of an em. */
    val letterSpacing: Int = 0,
    /**
     * Minute part and hour moved from where the alignment puts them. X in percent of the width,
     * positive to the right; the row narrows by as much, so a far-moved line can get smaller.
     * Y in percent of the height, positive upwards; the text stops at the widget's edge.
     */
    val minuteX: Int = 0,
    val minuteY: Int = 0,
    val hourX: Int = 0,
    val hourY: Int = 0,
) {
    companion object {
        const val DEFAULT_MINUTE_COLOR = -1 // 0xFFFFFFFF, opaque white
        const val DEFAULT_SECONDARY_COLOR = 0x7AFFFFFF
        const val DEFAULT_BACKGROUND_OPACITY = 60
        const val MIN_SIZE = 50
        const val MAX_TEXT_SIZE = 200
        const val MIN_LETTER_SPACING = -5
        const val MAX_LETTER_SPACING = 30
        const val MAX_SHIFT_X = 40
        const val MAX_SHIFT_Y = 50

        /** Taller date rows need RemoteViews.setViewLayoutHeight (API 31); before, 100 % is the cap. */
        val maxDateSize get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 200 else 100
    }
}
