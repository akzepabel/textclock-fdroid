package de.akzepabel.textclock.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.view.View
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.util.Log
import android.util.TypedValue
import android.widget.RemoteViews
import de.akzepabel.textclock.R
import de.akzepabel.textclock.util.ClockDisplay
import de.akzepabel.textclock.util.TimeComponents
import de.akzepabel.textclock.util.TimeToText
import de.akzepabel.textclock.util.WidgetAlignment
import de.akzepabel.textclock.util.WidgetFont
import de.akzepabel.textclock.util.WidgetPrefs
import de.akzepabel.textclock.util.WidgetSettings
import java.util.Calendar
import java.util.Locale

class TextClockWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_UPDATE_CLOCK = "de.akzepabel.textclock.ACTION_UPDATE_CLOCK"
        private const val TAG = "TextClockWidget"

        private const val WORST_CASE_DATE = "Donnerstag, 30. September 2026"
        private const val ALL_DOTS = "●●●●"

        private data class SizeKey(
            val widthDp: Float, val heightDp: Float, val font: WidgetFont, val minuteBold: Boolean,
            val hourBold: Boolean, val letterSpacing: Int, val alignment: WidgetAlignment,
            val minuteX: Int, val hourX: Int, val rowScale: Float,
        )
        private val sizeCache = HashMap<Int, Pair<SizeKey, Sizing>>()

        /**
         * Boxes and paints for one widget size and style, plus the base sizes at 100 %: the largest
         * at which every possible phrase fits.
         */
        private class Sizing(
            val minutePaint: Paint, val hourPaint: Paint, val smallPaint: Paint,
            val minuteWidthPx: Float, val hourWidthPx: Float, val mainHeightPx: Float,
            val smallWidthPx: Float, val smallHeightPx: Float, val scaledDensity: Float,
            val minuteBaseSp: Float, val hourBaseSp: Float, val smallBaseSp: Float,
            /** Off for the standard font, whose sizing is tuned on real devices and must not change. */
            val checkLine: Boolean,
        ) {
            fun fitSp(text: String, paint: Paint, w: Float, h: Float, align: VAlign) =
                if (text.isEmpty()) Float.MAX_VALUE
                else computeTextSizeSp(text, w, h, paint, scaledDensity, align.takeIf { checkLine })

            /** Scaled base size; above 100 % each phrase stops where it no longer fits. */
            fun minuteSp(percent: Int, minutePart: String) = minOf(
                minuteBaseSp * percent / 100f, fitSp(minutePart, minutePaint, minuteWidthPx, mainHeightPx, VAlign.BOTTOM)
            )
            fun hourSp(percent: Int, hourWord: String) = minOf(
                hourBaseSp * percent / 100f, fitSp(hourWord, hourPaint, hourWidthPx, mainHeightPx, VAlign.TOP)
            )
            /** Height of the line box a clock word occupies at [sp] (the rows have no font padding). */
            fun lineHeightPx(paint: Paint, sp: Float): Float {
                val fm = paint.fontMetrics
                return (fm.descent - fm.ascent) / paint.textSize * sp * scaledDensity + 1f
            }
            fun dateSp(percent: Int, date: String) =
                minOf(smallBaseSp * percent / 100f, fitSp(date, smallPaint, smallWidthPx, smallHeightPx, VAlign.CENTER))
            fun dotsSp(percent: Int) =
                minOf(smallBaseSp * percent / 100f, fitSp(ALL_DOTS, smallPaint, smallWidthPx, smallHeightPx, VAlign.CENTER))
        }

        /** Never throws: a failed render must not crash the caller or break the alarm chain. */
        fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
            runCatching { renderWidget(context, manager, id) }
                .onFailure { Log.e(TAG, "Failed to update widget $id", it) }
        }

        private fun renderWidget(context: Context, manager: AppWidgetManager, id: Int) {
            val settings = WidgetPrefs.get(context, id)
            val options = manager.getAppWidgetOptions(id)
            // Nova Launcher (and similar) reports an inflated MAX_WIDTH (~1.78× actual),
            // while MIN_WIDTH equals the actual rendered dp width. Use the smaller value.
            val widthDp = minOf(
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 270),
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 270)
            ).toFloat()
            val maxWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 270).toFloat()
            val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110).toFloat()
            val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150).toFloat()
            val heightDp = if (maxH <= minH * 2f) {
                // Standard launcher: min ≈ max ≈ actual height → use maxH
                maxH
            } else {
                // EMUI/HarmonyOS or Nova Launcher: min/max are resize boundaries.
                // Estimate height from MAX_WIDTH (which is large enough to clamp to maxH
                // via coerceIn, giving the correct actual height).
                (maxWidthDp * 0.41f).coerceIn(minH, maxH)
            }

            // Text sizing — cached per widget id; only recomputed when dimensions or style change
            val sizeKey = SizeKey(
                widthDp, heightDp, settings.font, settings.minuteBold, settings.hourBold,
                settings.letterSpacing, settings.alignment, settings.minuteX, settings.hourX, rowScale(settings),
            )
            val sizing = sizeCache[id]?.takeIf { it.first == sizeKey }?.second
                ?: computeSizing(context, widthDp, heightDp, settings).also { sizeCache[id] = Pair(sizeKey, it) }

            val now = Calendar.getInstance()
            val time = TimeToText.convertToComponents(
                now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), settings.traditional, settings.zwanzig
            )
            val date = ClockDisplay.formatDate(now)
            val views = buildViews(context, settings, widthDp, heightDp, sizing, time, date)
            val spokenTime = listOf(time.minutePart, time.hourWord).filter { it.isNotEmpty() }.joinToString(" ")
            val digitalTime = String.format(Locale.GERMAN, "%02d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
            views.setContentDescription(
                R.id.widget_root,
                context.getString(R.string.widget_accessibility_time, spokenTime, digitalTime, date)
            )
            views.setOnClickPendingIntent(R.id.widget_root, alarmClockPendingIntent(context))
            manager.updateAppWidget(id, views)
        }

        /**
         * The widget as the launcher shows it, for the settings preview, at its fullest: the widest
         * minute part and hour these settings can show, all four dots and the longest date. So a
         * position that looks right here has room for every time of day.
         */
        fun buildPreviewViews(context: Context, settings: WidgetSettings, widthDp: Float, heightDp: Float): RemoteViews {
            val sizing = computeSizing(context, widthDp, heightDp, settings)
            val fullest = TimeComponents(
                TimeToText.minuteParts(settings.traditional, settings.zwanzig).maxBy { sizing.minutePaint.measureText(it) },
                TimeToText.hourWords.maxBy { sizing.hourPaint.measureText(it) },
                ALL_DOTS,
            )
            return buildViews(context, settings, widthDp, heightDp, sizing, fullest, WORST_CASE_DATE)
        }

        private fun buildViews(
            context: Context, settings: WidgetSettings, widthDp: Float, heightDp: Float,
            sizing: Sizing, c: TimeComponents, dateStr: String
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_text_clock)

            val font = settings.font
            views.setTextViewText(R.id.tv_minute_part, font.styled(c.minutePart, settings.minuteBold))
            views.setTextViewText(R.id.tv_hour, font.styled(c.hourWord, settings.hourBold))
            views.setTextViewText(R.id.tv_dots, font.styled(c.dots))
            views.setTextViewText(R.id.tv_date, font.styled(dateStr))
            views.setViewVisibility(
                R.id.widget_background_image, if (settings.background) View.VISIBLE else View.GONE
            )
            views.setInt(
                R.id.widget_background_image, "setImageAlpha",
                (settings.backgroundOpacity.coerceIn(0, 100) * 255 / 100)
            )
            views.setViewVisibility(R.id.tv_date, if (settings.showDate) View.VISIBLE else View.INVISIBLE)

            views.setTextColor(R.id.tv_minute_part, settings.minuteColor)
            views.setTextColor(R.id.tv_hour, settings.hourColor)
            views.setTextColor(R.id.tv_dots, settings.dotsColor)
            views.setTextColor(R.id.tv_date, settings.dateColor)

            val density = context.resources.displayMetrics.density
            applyAlignment(views, settings, widthDp * density)

            applyRowScale(views, rowScale(settings), heightDp)

            val minuteSp = sizing.minuteSp(settings.minuteSize, c.minutePart)
            val hourSp = sizing.hourSp(settings.hourSize, c.hourWord)
            applyVerticalShift(views, settings, heightDp * density, sizing, minuteSp, hourSp)
            val dateSize = settings.dateSize.coerceAtMost(WidgetSettings.maxDateSize)
            views.setTextViewTextSize(R.id.tv_minute_part, TypedValue.COMPLEX_UNIT_SP, minuteSp)
            views.setTextViewTextSize(R.id.tv_hour,        TypedValue.COMPLEX_UNIT_SP, hourSp)
            views.setTextViewTextSize(R.id.tv_date,        TypedValue.COMPLEX_UNIT_SP, sizing.dateSp(dateSize, dateStr))
            views.setTextViewTextSize(R.id.tv_dots,        TypedValue.COMPLEX_UNIT_SP, sizing.dotsSp(dateSize))
            val spacingEm = settings.letterSpacing / 100f
            views.setFloat(R.id.tv_minute_part, "setLetterSpacing", spacingEm)
            views.setFloat(R.id.tv_hour, "setLetterSpacing", spacingEm)
            return views
        }

        private class Row(val row: Int, val spaceStart: Int, val spaceEnd: Int)
        private val DOTS = Row(R.id.row_dots, R.id.space_start_dots, R.id.space_end_dots)
        private val MINUTE = Row(R.id.row_minute_part, R.id.space_start_minute_part, R.id.space_end_minute_part)
        private val HOUR = Row(R.id.row_hour, R.id.space_start_hour, R.id.space_end_hour)
        private val DATE = Row(R.id.row_date, R.id.space_start_date, R.id.space_end_date)

        /** Visibility and padding only: TextView.setGravity is not remotable before API 31. */
        private fun applyAlignment(views: RemoteViews, settings: WidgetSettings, widthPx: Float) {
            val alignment = settings.alignment
            val startSpacer = if (alignment == WidgetAlignment.LEFT) View.GONE else View.VISIBLE
            val endSpacer = if (alignment == WidgetAlignment.RIGHT) View.GONE else View.VISIBLE
            for (r in listOf(DOTS, MINUTE, HOUR, DATE)) {
                views.setViewVisibility(r.spaceStart, startSpacer)
                views.setViewVisibility(r.spaceEnd, endSpacer)
            }
            // Staggered: minute centre 15 % left, hour centre 15 % right; plus each part's own shift
            fun pad(r: Row, shift: Int, isHour: Boolean) {
                val (left, right) = ClockDisplay.rowPadding(alignment, shift, isHour)
                views.setViewPadding(r.row, (widthPx * left).toInt(), 0, (widthPx * right).toInt(), 0)
            }
            pad(MINUTE, settings.minuteX, isHour = false)
            pad(HOUR, settings.hourX, isHour = true)
            val marginPx = if (alignment == WidgetAlignment.STAGGERED) 0
                else (widthPx * ClockDisplay.ALIGNED_MARGIN_FRACTION).toInt()
            for (r in listOf(DOTS, DATE)) views.setViewPadding(r.row, marginPx, 0, marginPx, 0)
        }

        /**
         * Unmoved, the minute part sits on top of the centre line and the hour hangs below it:
         * each row shares its layer 1:1 with an empty half, which is exact whatever the real
         * height is. Moved, the empty half goes and the layer is padded from the edge the text
         * rests against, in px of the reported height.
         */
        private fun applyVerticalShift(
            views: RemoteViews, settings: WidgetSettings, heightPx: Float, sizing: Sizing,
            minuteSp: Float, hourSp: Float
        ) {
            fun shift(
                layer: Int, emptyHalf: Int, percent: Int, moved: Boolean, paint: Paint, sp: Float, fromBottom: Boolean
            ) {
                views.setViewVisibility(emptyHalf, if (moved) View.GONE else View.VISIBLE)
                val px = if (moved) ClockDisplay.edgePaddingPx(heightPx, percent, sizing.lineHeightPx(paint, sp)) else 0
                views.setViewPadding(layer, 0, if (fromBottom) 0 else px, 0, if (fromBottom) px else 0)
            }
            shift(
                R.id.layer_minute_part, R.id.half_below_minute_part, 50 + settings.minuteY,
                settings.minuteY != 0, sizing.minutePaint, minuteSp, fromBottom = true
            )
            shift(
                R.id.layer_hour, R.id.half_above_hour, 50 - settings.hourY,
                settings.hourY != 0, sizing.hourPaint, hourSp, fromBottom = false
            )
        }

        /** How much taller the dots and date rows are than their default 10 % of the height. */
        private fun rowScale(settings: WidgetSettings) =
            (settings.dateSize.coerceAtMost(WidgetSettings.maxDateSize) / 100f).coerceAtLeast(1f)

        /**
         * Rows are weighted 10/40/40/10. Layout weights can't be changed remotely, so taller dots
         * and date rows get a fixed height h on top of their weight share: with rows of
         * h + 0.1·(H − 2h) = 0.1·k·H, h = (k − 1)·H / 8. Needs API 31; rowScale is 1 before.
         */
        private fun applyRowScale(views: RemoteViews, rowScale: Float, heightDp: Float) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
            val extraDp = (rowScale - 1f) * heightDp / 8f
            views.setViewLayoutHeight(R.id.row_dots, extraDp, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutHeight(R.id.row_date, extraDp, TypedValue.COMPLEX_UNIT_DIP)
        }

        // Launchers render widget TextViews in system fonts and ignore app font resources, so
        // measure with the same system typeface the spans name; anything else sizes text wrongly.
        private fun measurePaint(typeface: android.graphics.Typeface?, letterSpacingEm: Float = 0f) =
            Paint().apply {
                textSize = 100f
                typeface?.let { this.typeface = it }
                letterSpacing = letterSpacingEm
            }

        private fun computeSizing(context: Context, widthDp: Float, heightDp: Float, settings: WidgetSettings): Sizing {
            val density = context.resources.displayMetrics.density
            @Suppress("DEPRECATION")
            val scaledDensity = context.resources.displayMetrics.scaledDensity
            val spacingEm = settings.letterSpacing / 100f
            val minutePaint = measurePaint(settings.font.typeface(settings.minuteBold), spacingEm)
            val hourPaint = measurePaint(settings.font.typeface(settings.hourBold), spacingEm)
            val smallPaint = measurePaint(settings.font.typeface())
            val k = rowScale(settings)

            val mainRowPx   = heightDp * (0.40f - 0.10f * (k - 1f)) * density
            val smRowPx     = heightDp * 0.10f * density
            fun rowWidthPx(shift: Int, isHour: Boolean) =
                widthDp * ClockDisplay.rowWidthFraction(settings.alignment, shift, isHour) * density
            val fullWidthPx = widthDp  *         density

            val mainHeightPx = mainRowPx * 0.95f
            val smallWidthPx = fullWidthPx * 0.90f
            val check = settings.font != WidgetFont.STANDARD
            fun fit(text: String, w: Float, h: Float, paint: Paint, align: VAlign) =
                computeTextSizeSp(text, w, h, paint, scaledDensity, align.takeIf { check })
            fun minuteFit(w: Float) = TimeToText.allMinuteParts.minOf { fit(it, w, mainHeightPx, minutePaint, VAlign.BOTTOM) }
            fun hourFit(w: Float)   = TimeToText.hourWords.minOf      { fit(it, w, mainHeightPx, hourPaint, VAlign.TOP) }
            // 100 % is one size for both lines: the largest at which every phrase fits unmoved rows.
            // A line moved sideways has a narrower row; only that line shrinks, and only if it must.
            val sharedSizeSp = minOf(minuteFit(rowWidthPx(0, false)), hourFit(rowWidthPx(0, true)))
            val minuteWidthPx = rowWidthPx(settings.minuteX, false)
            val hourWidthPx = rowWidthPx(settings.hourX, true)
            val minuteSizeSp = if (settings.minuteX == 0) sharedSizeSp else minOf(sharedSizeSp, minuteFit(minuteWidthPx))
            val hourSizeSp = if (settings.hourX == 0) sharedSizeSp else minOf(sharedSizeSp, hourFit(hourWidthPx))
            // The base date size is fitted to the default row, so 200 % really is twice as big
            // wherever the taller row and the width allow it.
            val dateSizeSp   = fit(WORST_CASE_DATE, smallWidthPx, smRowPx * 0.85f, smallPaint, VAlign.CENTER)
            return Sizing(
                minutePaint, hourPaint, smallPaint, minuteWidthPx, hourWidthPx, mainHeightPx, smallWidthPx,
                smRowPx * k * 0.85f, scaledDensity, minuteSizeSp, hourSizeSp, dateSizeSp, check,
            )
        }

        fun scheduleUpdates(context: Context) {
            val nextMinute = (System.currentTimeMillis() / 60_000 + 1) * 60_000
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = updatePendingIntent(context)
            // setExact keeps ticks on the minute. setAndAllowWhileIdle must NOT be used here:
            // it is inexact (20-40s late in practice) and capped at 72 alarms/hour, against
            // the 60/hour a minute clock needs. RTC (not RTC_WAKEUP) lets the alarm wait for
            // the next wake while the screen is off, which is fine because the widget is not
            // visible then; Doze defers it likewise.
            val canBeExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (canBeExact) {
                try {
                    am.setExact(AlarmManager.RTC, nextMinute, pi)
                    return
                } catch (_: SecurityException) {
                    // exact-alarm permission revoked at runtime - fall back below
                }
            }
            am.setWindow(AlarmManager.RTC, nextMinute, 15_000L, pi)
        }

        fun cancelUpdates(context: Context) {
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
                .cancel(updatePendingIntent(context))
        }

        // Sizing as in 1.0-20261030, which looked right on real devices: fit the ink bounds
        // (not the full line height) and apply as sp. Changing to line-height fitting and px
        // units made text visibly smaller on the user's phone; don't change without testing there.
        /** Where a TextView puts its line inside the row: minute part bottom, hour top, date/dots centre. */
        private enum class VAlign { TOP, BOTTOM, CENTER }

        private fun computeTextSizeSp(
            text: String, availWidthPx: Float, availHeightPx: Float,
            paint: Paint, scaledDensity: Float, align: VAlign? = null
        ): Float {
            val ref = paint.textSize
            val wFit = ref * availWidthPx / paint.measureText(text)
            val bounds = android.graphics.Rect()
            paint.getTextBounds(text, 0, text.length, bounds)
            val hFit = if (bounds.height() > 0) ref * availHeightPx / bounds.height() else Float.MAX_VALUE
            // The TextView positions the font's line box (ascent..descent), not the ink. Fonts with a
            // tall line box (Source Sans) then push ink out of the row, so keep the ink inside it too.
            val lineFit = if (align == null || bounds.height() == 0) Float.MAX_VALUE else {
                val fm = paint.fontMetrics
                val line = fm.descent - fm.ascent
                val needed = when (align) {
                    VAlign.BOTTOM -> fm.descent - bounds.top
                    VAlign.TOP -> bounds.bottom - fm.ascent
                    VAlign.CENTER -> maxOf(line - 2 * (bounds.top - fm.ascent), 2 * (bounds.bottom - fm.ascent) - line)
                }
                if (needed > 0) ref * availHeightPx / needed else Float.MAX_VALUE
            }
            return (minOf(wFit, hFit, lineFit) / scaledDensity).coerceAtLeast(4f)
        }

        private fun alarmClockPendingIntent(context: Context) =
            PendingIntent.getActivity(
                context, 0,
                Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

        private fun updatePendingIntent(context: Context) =
            PendingIntent.getBroadcast(
                context, 0,
                Intent(context, TextClockWidget::class.java).apply { action = ACTION_UPDATE_CLOCK },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // No widgets left (e.g. a launcher skipped onDisabled): end the chain instead of
        // re-arming it forever.
        if (ids.isEmpty()) {
            cancelUpdates(context)
            return
        }
        // Re-arm first: the alarm chain is self-perpetuating, so nothing in the update
        // must be able to break the link and stall the widget permanently.
        scheduleUpdates(context)
        ids.forEach { updateWidget(context, manager, it) }
    }

    override fun onEnabled(context: Context) = scheduleUpdates(context)
    override fun onDisabled(context: Context) = cancelUpdates(context)
    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        oldWidgetIds.indices.forEach { WidgetPrefs.move(context, oldWidgetIds[it], newWidgetIds[it]) }
    }
    override fun onDeleted(context: Context, appWidgetIds: IntArray) =
        appWidgetIds.forEach { WidgetPrefs.delete(context, it); sizeCache.remove(it) }

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) {
        sizeCache.remove(appWidgetId)
        updateWidget(context, manager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_UPDATE_CLOCK) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TextClockWidget::class.java))
            onUpdate(context, manager, ids)
        }
    }
}
