package de.akzepabel.textclock.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object ClockDisplay {
    const val ROW_OFFSET_FRACTION = 0.15f
    /** Side margin of each row when the rows aren't staggered, as a fraction of the width. */
    const val ALIGNED_MARGIN_FRACTION = 0.04f

    /**
     * Left and right padding of the minute or hour row as fractions of the width. Staggered rows
     * start 15 % off centre; [shiftPercent] moves the row further by padding the side it moves
     * away from. A left- or right-aligned row can't move past its own edge.
     */
    fun rowPadding(alignment: WidgetAlignment, shiftPercent: Int, isHour: Boolean): Pair<Float, Float> {
        val staggered = alignment == WidgetAlignment.STAGGERED
        val base = if (!staggered) 0f else if (isHour) ROW_OFFSET_FRACTION else -ROW_OFFSET_FRACTION
        val shift = (base + shiftPercent / 100f).let {
            when (alignment) {
                WidgetAlignment.LEFT -> it.coerceAtLeast(0f)
                WidgetAlignment.RIGHT -> it.coerceAtMost(0f)
                else -> it
            }
        }
        val margin = if (staggered) 0f else ALIGNED_MARGIN_FRACTION
        return Pair(margin + maxOf(shift, 0f), margin + maxOf(-shift, 0f))
    }

    /** Width left for the minute or hour row's text, as a fraction of the widget width. */
    fun rowWidthFraction(alignment: WidgetAlignment, shiftPercent: Int, isHour: Boolean): Float =
        rowPadding(alignment, shiftPercent, isHour).let { 1f - (it.first + it.second) }

    /**
     * Padding that puts a text's edge [percent] of the height away from the widget's edge, while
     * keeping a whole line of [lineHeightPx] inside the widget.
     */
    fun edgePaddingPx(heightPx: Float, percent: Int, lineHeightPx: Float): Int =
        (heightPx * percent / 100f).coerceIn(0f, maxOf(0f, heightPx - lineHeightPx)).toInt()

    fun formatDate(now: Calendar): String =
        SimpleDateFormat("EEEE, d. MMMM yyyy", Locale.GERMAN).apply {
            timeZone = now.timeZone
        }.format(now.time)
}
