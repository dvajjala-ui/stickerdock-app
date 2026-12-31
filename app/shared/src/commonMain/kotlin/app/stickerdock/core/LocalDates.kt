package app.stickerdock.core

/** How far this phone's clock is ahead of UTC at [epochMillis], in milliseconds. */
internal expect fun utcOffsetMillis(epochMillis: Long): Long

/** Calendar days in the phone's own time zone, for lists by day and month. The app has no calendar library. */
object LocalDates {
    private val MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September",
        "October", "November", "December")

    data class Day(val year: Int, val month: Int, val day: Int) {
        /** "23 Dec 2026" */
        val label: String get() = "$day ${MONTHS[month - 1].take(3)} $year"
        /** "December 2026" */
        val monthLabel: String get() = "${MONTHS[month - 1]} $year"
        /** 20261223, which sorts by date */
        val number: Int get() = (year * 100 + month) * 100 + day
    }

    /** The day behind a [Day.number]; a month (202612) with [day] 1 is `of(202612 * 100 + 1)`. */
    fun of(number: Int): Day = Day(number / 10_000, number / 100 % 100, number % 100)

    /** Days from 1 January 1970 to the first of [month]. */
    fun epochDay(year: Int, month: Int): Long = Formats.daysFromCivil(year, month, 1)

    /** "2:30 pm" */
    fun time(epochMillis: Long, offsetMillis: Long = utcOffsetMillis(epochMillis)): String {
        val minutes = ((epochMillis + offsetMillis).mod(86_400_000L) / 60_000).toInt()
        val hour = minutes / 60
        return "${if (hour % 12 == 0) 12 else hour % 12}:${(minutes % 60).toString().padStart(2, '0')} ${if (hour < 12) "am" else "pm"}"
    }

    fun day(epochMillis: Long, offsetMillis: Long = utcOffsetMillis(epochMillis)): Day {
        // Days to a Gregorian date (Howard Hinnant's algorithm), the reverse of the one in Formats.
        val z = (epochMillis + offsetMillis).floorDiv(86_400_000L) + 719_468
        val era = z.floorDiv(146_097L)
        val doe = z - era * 146_097
        val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val month = (if (mp < 10) mp + 3 else mp - 9).toInt()
        val year = (yoe + era * 400).toInt() + if (month <= 2) 1 else 0
        return Day(year, month, (doy - (153 * mp + 2) / 5 + 1).toInt())
    }
}
