package de.akzepabel.textclock.util

data class TimeComponents(val minutePart: String, val hourWord: String, val dots: String) {
    val full: String get() {
        val base = if (minutePart.isEmpty()) hourWord else "$minutePart $hourWord"
        return if (dots.isEmpty()) base else "$base$dots"
    }
}

object TimeToText {
    internal val hourWords = arrayOf(
        "zwölf", "eins", "zwei", "drei", "vier", "fünf",
        "sechs", "sieben", "acht", "neun", "zehn", "elf"
    )
    internal val allMinuteParts = listOf(
        "fünf nach", "zehn nach", "viertel", "viertel nach",
        "zehn vor halb", "fünf vor halb", "halb",
        "fünf nach halb", "zehn nach halb",
        "dreiviertel", "viertel vor",
        "zehn vor", "fünf vor",
        "zwanzig nach", "zwanzig vor"
    )

    /** The minute parts that can appear with these options. */
    fun minuteParts(useTraditionalQuarters: Boolean, useZwanzig: Boolean): List<String> =
        (5 until 60 step 5).map { convertToComponents(0, it, useTraditionalQuarters, useZwanzig).minutePart }.distinct()

    fun convertToComponents(
        hour: Int, minute: Int,
        useTraditionalQuarters: Boolean = true,
        useZwanzig: Boolean = false
    ): TimeComponents {
        val minutePart = when {
            minute < 5  -> ""
            minute < 10 -> "fünf nach"
            minute < 15 -> "zehn nach"
            minute < 20 -> if (useTraditionalQuarters) "viertel" else "viertel nach"
            minute < 25 -> if (useZwanzig) "zwanzig nach" else "zehn vor halb"
            minute < 30 -> "fünf vor halb"
            minute < 35 -> "halb"
            minute < 40 -> "fünf nach halb"
            minute < 45 -> if (useZwanzig) "zwanzig vor" else "zehn nach halb"
            minute < 50 -> if (useTraditionalQuarters) "dreiviertel" else "viertel vor"
            minute < 55 -> "zehn vor"
            else        -> "fünf vor"
        }
        val useNextHour = when {
            minute < 15 -> false
            minute < 20 -> useTraditionalQuarters
            minute < 25 -> !useZwanzig
            else        -> true
        }
        val hourWord = if (useNextHour) hourWords[(hour % 12 + 1) % 12] else hourWords[hour % 12]
        val dots = when (minute % 5) { 1 -> "●"; 2 -> "●●"; 3 -> "●●●"; 4 -> "●●●●"; else -> "" }
        return TimeComponents(minutePart, hourWord, dots)
    }

    fun convert(
        hour: Int, minute: Int,
        useTraditionalQuarters: Boolean = true,
        useZwanzig: Boolean = false
    ): String = convertToComponents(hour, minute, useTraditionalQuarters, useZwanzig).full
}
