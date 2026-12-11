package de.akzepabel.textclock.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ClockDisplayTest {
    @Test fun dateHasNoLeadingZero() {
        val date = Calendar.getInstance(TimeZone.getTimeZone("Europe/Berlin")).apply {
            set(2026, Calendar.NOVEMBER, 6, 12, 0, 0)
        }
        assertEquals("Freitag, 6. November 2026", ClockDisplay.formatDate(date))
    }

    @Test fun defaultRowsKeepTheOriginalPaddingAndWidth() {
        assertEquals(Pair(0f, 0.15f), ClockDisplay.rowPadding(WidgetAlignment.STAGGERED, 0, isHour = false))
        assertEquals(Pair(0.15f, 0f), ClockDisplay.rowPadding(WidgetAlignment.STAGGERED, 0, isHour = true))
        assertEquals(Pair(0.04f, 0.04f), ClockDisplay.rowPadding(WidgetAlignment.CENTER, 0, isHour = true))
        assertEquals(1f - 0.15f, ClockDisplay.rowWidthFraction(WidgetAlignment.STAGGERED, 0, isHour = false), 0f)
        assertEquals(1f - 0.15f, ClockDisplay.rowWidthFraction(WidgetAlignment.STAGGERED, 0, isHour = true), 0f)
        assertEquals(1f - 2 * 0.04f, ClockDisplay.rowWidthFraction(WidgetAlignment.LEFT, 0, isHour = true), 0f)
    }

    @Test fun shiftPadsTheSideTheRowMovesAwayFrom() {
        val (left, right) = ClockDisplay.rowPadding(WidgetAlignment.CENTER, 20, isHour = false)
        assertEquals(0.24f, left, 1e-6f)
        assertEquals(0.04f, right, 1e-6f)
        // Staggered minute row starts 15 % to the left; 25 % to the right leaves it 10 % right.
        val staggered = ClockDisplay.rowPadding(WidgetAlignment.STAGGERED, 25, isHour = false)
        assertEquals(0.10f, staggered.first, 1e-6f)
        assertEquals(0f, staggered.second, 1e-6f)
    }

    @Test fun alignedRowsCannotMovePastTheirEdge() {
        assertEquals(Pair(0.04f, 0.04f), ClockDisplay.rowPadding(WidgetAlignment.LEFT, -30, isHour = false))
        assertEquals(Pair(0.04f, 0.04f), ClockDisplay.rowPadding(WidgetAlignment.RIGHT, 30, isHour = true))
    }

    @Test fun eachRowNarrowsByItsOwnShiftOnly() {
        assertEquals(1f - 0.08f - 0.10f, ClockDisplay.rowWidthFraction(WidgetAlignment.CENTER, -10, isHour = false), 1e-6f)
        assertEquals(1f - 0.08f - 0.30f, ClockDisplay.rowWidthFraction(WidgetAlignment.CENTER, 30, isHour = true), 1e-6f)
    }

    @Test fun verticalPaddingKeepsTheLineInside() {
        assertEquals(250, ClockDisplay.edgePaddingPx(500f, 50, 100f))
        assertEquals(400, ClockDisplay.edgePaddingPx(500f, 100, 100f))
        assertEquals(0, ClockDisplay.edgePaddingPx(500f, -10, 100f))
        assertEquals(0, ClockDisplay.edgePaddingPx(80f, 50, 100f))
    }
}
