package de.akzepabel.textclock.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeToTextTest {
    @Test fun minutePartsFollowTheOptions() {
        val default = TimeToText.minuteParts(useTraditionalQuarters = true, useZwanzig = false)
        assertEquals(11, default.size)
        assertTrue("dreiviertel" in default && "zehn vor halb" in default && "zwanzig vor" !in default)
        val other = TimeToText.minuteParts(useTraditionalQuarters = false, useZwanzig = true)
        assertTrue("viertel vor" in other && "zwanzig nach" in other && "dreiviertel" !in other)
        assertTrue(TimeToText.allMinuteParts.containsAll(default + other))
    }


    @Test fun hourOnly_three() = assertEquals("drei", TimeToText.convert(3, 0))
    @Test fun dotsOnly_sevenOhThree() = assertEquals("sieben●●●", TimeToText.convert(7, 3))
    @Test fun fünfNach_sevenOhSeven() = assertEquals("fünf nach sieben●●", TimeToText.convert(7, 7))
    @Test fun viertel_seven15() = assertEquals("viertel acht", TimeToText.convert(7, 15))
    @Test fun fünfNachHalb_six35() = assertEquals("fünf nach halb sieben", TimeToText.convert(6, 35))
    @Test fun dreiviertel_two47() = assertEquals("dreiviertel drei●●", TimeToText.convert(2, 47))
    @Test fun midnight() = assertEquals("zwölf", TimeToText.convert(0, 0))
    @Test fun noon() = assertEquals("zwölf", TimeToText.convert(12, 0))
    @Test fun midnight_viertel() = assertEquals("viertel eins", TimeToText.convert(0, 15))
    @Test fun noon_viertel() = assertEquals("viertel eins", TimeToText.convert(12, 15))
    @Test fun elevenFünfVor() = assertEquals("fünf vor zwölf", TimeToText.convert(11, 55))
    @Test fun one() = assertEquals("eins", TimeToText.convert(1, 0))
    @Test fun thirteen() = assertEquals("eins", TimeToText.convert(13, 0))
    @Test fun convertAlternativeQuarters() =
        assertEquals("viertel nach sieben", TimeToText.convert(7, 15, false))
    @Test fun convertZwanzigStyle() =
        assertEquals("zwanzig vor acht", TimeToText.convert(7, 40, true, true))
    @Test fun convertBothAlternativeStyles() =
        assertEquals("zwanzig nach sieben", TimeToText.convert(7, 20, false, true))

    // TimeComponents tests
    @Test fun components_threeOhClock() =
        assertEquals(TimeComponents("", "drei", ""), TimeToText.convertToComponents(3, 0))

    @Test fun components_sevenOhSeven() =
        assertEquals(TimeComponents("fünf nach", "sieben", "●●"), TimeToText.convertToComponents(7, 7))

    @Test fun components_twelve15() =
        assertEquals(TimeComponents("viertel", "eins", ""), TimeToText.convertToComponents(12, 15))

    @Test fun components_two47() =
        assertEquals(TimeComponents("dreiviertel", "drei", "●●"), TimeToText.convertToComponents(2, 47))

    // Alternative quarters (useTraditionalQuarters = false)
    @Test fun alt_viertelNach_seven15() =
        assertEquals(TimeComponents("viertel nach", "sieben", ""), TimeToText.convertToComponents(7, 15, false))

    @Test fun alt_zehnVorHalb_seven20() =
        assertEquals(TimeComponents("zehn vor halb", "acht", ""), TimeToText.convertToComponents(7, 20, false))

    @Test fun alt_viertelVor_two45() =
        assertEquals(TimeComponents("viertel vor", "drei", ""), TimeToText.convertToComponents(2, 45, false))

    // zwanzig mode (traditional quarters)
    @Test fun zwanzig_seven20_traditional() =
        assertEquals(TimeComponents("zwanzig nach", "sieben", ""), TimeToText.convertToComponents(7, 20, true, true))

    @Test fun zwanzig_seven40_traditional() =
        assertEquals(TimeComponents("zwanzig vor", "acht", ""), TimeToText.convertToComponents(7, 40, true, true))

    // zwanzig mode (viertel nach)
    @Test fun zwanzig_seven20_viertelNach() =
        assertEquals(TimeComponents("zwanzig nach", "sieben", ""), TimeToText.convertToComponents(7, 20, false, true))

    @Test fun zwanzig_seven40_viertelNach() =
        assertEquals(TimeComponents("zwanzig vor", "acht", ""), TimeToText.convertToComponents(7, 40, false, true))

    // ensure zehn-vor-halb still works with non-traditional quarters (regression)
    @Test fun alt_zehnVorHalb_seven20_viertelNach() =
        assertEquals(TimeComponents("zehn vor halb", "acht", ""), TimeToText.convertToComponents(7, 20, false, false))
}
