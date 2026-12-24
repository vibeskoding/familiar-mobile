package com.vibeskoding.familiar.core.format

private const val MILLIS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L
private const val MINUTES_PER_DAY = 1_440L
private const val TWO_DIGITS = 2
private const val YEAR_DIGITS = 4

/** How many minutes the clock of the phone is ahead of UTC at a moment; it changes with daylight saving time. */
public fun interface ZoneOffset {
    public fun minutesAt(epochMillis: Long): Int
}

/** A moment as the person's clock shows it: `YYYY-MM-DD`, 24 hours, and the offset from UTC. */
public class LocalTimes(private val zone: ZoneOffset) {
    /** "05:08". */
    public fun time(epochMillis: Long): String {
        val minutes = localMinutes(epochMillis).mod(MINUTES_PER_DAY)
        return clock(minutes)
    }

    /** "2026-11-28". */
    public fun date(epochMillis: Long): String = civilDate(localMinutes(epochMillis).floorDiv(MINUTES_PER_DAY))

    /** "2026-11-28 05:08 +07:00". */
    public fun dateTime(epochMillis: Long): String =
        "${date(epochMillis)} ${time(epochMillis)} ${offset(zone.minutesAt(epochMillis))}"

    private fun localMinutes(epochMillis: Long): Long =
        epochMillis.floorDiv(MILLIS_PER_MINUTE) + zone.minutesAt(epochMillis)

    private fun offset(minutes: Int): String {
        val sign = if (minutes < 0) "-" else "+"
        return sign + clock(if (minutes < 0) -minutes.toLong() else minutes.toLong())
    }

    private fun clock(minutes: Long): String =
        "${padded(minutes / MINUTES_PER_HOUR, TWO_DIGITS)}:${padded(minutes % MINUTES_PER_HOUR, TWO_DIGITS)}"
}

private const val DAYS_PER_ERA = 146_097L
private const val DAYS_PER_CENTURY = 36_524L
private const val DAYS_PER_FOUR_YEARS = 1_460L
private const val DAYS_PER_YEAR = 365L
private const val YEARS_PER_ERA = 400L
private const val YEARS_PER_CENTURY = 100L
private const val YEARS_PER_LEAP = 4L

/** Days from 0000-03-01 to 1970-01-01. */
private const val EPOCH_SHIFT_DAYS = 719_468L

/** March to December are the months 0 to 9 of the shifted year; January and February follow as 10 and 11. */
private const val MONTHS_BEFORE_JANUARY = 10L
private const val DAYS_PER_FIVE_MONTHS = 153L
private const val FIVE_MONTHS = 5L
private const val MONTH_ROUNDING = 2L

/**
 * The Gregorian date of a day counted from 1970-01-01. The year starts on 1 March here, so that the leap day is its
 * last day and every 400 years ("era") repeat exactly. O(1).
 */
private fun civilDate(epochDay: Long): String {
    val shifted = epochDay + EPOCH_SHIFT_DAYS
    val era = shifted.floorDiv(DAYS_PER_ERA)
    val dayOfEra = shifted.mod(DAYS_PER_ERA)
    val leapDays = dayOfEra / DAYS_PER_FOUR_YEARS - dayOfEra / DAYS_PER_CENTURY + dayOfEra / (DAYS_PER_ERA - 1)
    val yearOfEra = (dayOfEra - leapDays) / DAYS_PER_YEAR
    val daysBefore = DAYS_PER_YEAR * yearOfEra + yearOfEra / YEARS_PER_LEAP - yearOfEra / YEARS_PER_CENTURY
    val dayOfYear = dayOfEra - daysBefore
    val month = (FIVE_MONTHS * dayOfYear + MONTH_ROUNDING) / DAYS_PER_FIVE_MONTHS
    val day = dayOfYear - (DAYS_PER_FIVE_MONTHS * month + MONTH_ROUNDING) / FIVE_MONTHS + 1
    val afterNewYear = month >= MONTHS_BEFORE_JANUARY
    val year = era * YEARS_PER_ERA + yearOfEra + if (afterNewYear) 1 else 0
    val calendarMonth = if (afterNewYear) month - MONTHS_BEFORE_JANUARY + 1 else month + FIRST_SHIFTED_MONTH
    return "${padded(year, YEAR_DIGITS)}-${padded(calendarMonth, TWO_DIGITS)}-${padded(day, TWO_DIGITS)}"
}

private const val FIRST_SHIFTED_MONTH = 3L

private fun padded(number: Long, digits: Int): String = number.toString().padStart(digits, '0')
