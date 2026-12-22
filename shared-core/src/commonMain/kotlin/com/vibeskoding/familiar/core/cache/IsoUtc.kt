package com.vibeskoding.familiar.core.cache

private const val YEAR_DIGITS = 4
private const val MS_PER_SECOND = 1000L
private const val SECONDS_PER_DAY = 86_400L
private const val SECONDS_PER_HOUR = 3600L
private const val SECONDS_PER_MINUTE = 60L
private const val MAX_HOUR = 23
private const val MAX_MINUTE_OR_SECOND = 59
private const val MONTHS = 12
private const val DAYS_IN_FEBRUARY = 28

/** Days in each month of a common year, January first. */
private val MONTH_DAYS = intArrayOf(31, DAYS_IN_FEBRUARY, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

/** Reads the timestamps of the host's transcript. */
public object IsoUtc {
    /**
     * Epoch milliseconds of an ISO 8601 UTC timestamp `YYYY-MM-DDTHH:MM:SS[.f]Z` (1 to 9 fraction digits, cut to
     * milliseconds, never rounded), else `null`. Any other shape is not a timestamp: an offset instead of `Z`, a
     * lower-case letter, a missing part, a non-ASCII digit, an impossible date or time such as February 30 or second
     * 60. O(length of [text]), O(1) space.
     */
    public fun parseMillis(text: String): Long? {
        val reader = IsoReader(text)
        val year = reader.digits(YEAR_DIGITS)
        val month = reader.after('-').digits(2)
        val day = reader.after('-').digits(2)
        val hour = reader.after('T').digits(2)
        val minute = reader.after(':').digits(2)
        val second = reader.after(':').digits(2)
        val millis = reader.fractionMillis()
        val valid = reader.after('Z').atEnd() &&
            month in 1..MONTHS && day in 1..daysIn(year, month) &&
            hour <= MAX_HOUR && minute <= MAX_MINUTE_OR_SECOND && second <= MAX_MINUTE_OR_SECOND
        val seconds = epochDay(year, month, day) * SECONDS_PER_DAY + hour * SECONDS_PER_HOUR +
            minute * SECONDS_PER_MINUTE + second
        return if (valid) seconds * MS_PER_SECOND + millis else null
    }

    private fun daysIn(year: Int, month: Int): Int {
        val leapDay = if (month == 2 && isLeap(year)) 1 else 0
        return MONTH_DAYS.getOrElse(month - 1) { 0 } + leapDay
    }

    // reason: the Gregorian leap-year rule (4, 100, 400) is the definition, not a tunable
    @Suppress("MagicNumber")
    private fun isLeap(year: Int): Boolean = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0

    /** Days from 1970-01-01 to the given date (proleptic Gregorian calendar). */
    // reason: the constants of the days-from-civil algorithm (400-year eras, March-based year) have no better names
    @Suppress("MagicNumber")
    private fun epochDay(year: Int, month: Int, day: Int): Long {
        val shiftedYear = if (month <= 2) year - 1 else year
        val era = shiftedYear.floorDiv(400)
        val yearOfEra = shiftedYear - era * 400
        val monthIndex = if (month > 2) month - 3 else month + 9
        val dayOfYear = (153 * monthIndex + 2) / 5 + day - 1
        val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
        return era.toLong() * 146_097 + dayOfEra - 719_468
    }
}
