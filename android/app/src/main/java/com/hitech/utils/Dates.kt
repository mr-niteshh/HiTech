package com.hitech.utils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Date helpers on "yyyy-MM-dd" strings (IST, matching the server). java.time is avoided for minSdk 24. */
object Dates {
    private val IST: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private fun fmt(pattern: String) = SimpleDateFormat(pattern, Locale.US).apply { timeZone = IST; isLenient = false }

    private fun cal(date: String): Calendar = Calendar.getInstance(IST).apply {
        time = fmt("yyyy-MM-dd").parse(date) ?: java.util.Date()
    }

    fun today(): String = fmt("yyyy-MM-dd").format(Calendar.getInstance(IST).time)

    fun shiftDays(date: String, days: Int): String {
        val c = cal(date)
        c.add(Calendar.DAY_OF_MONTH, days)
        return fmt("yyyy-MM-dd").format(c.time)
    }

    /** Hour of day (0-23) in IST. */
    fun hourNow(): Int = Calendar.getInstance(IST).get(Calendar.HOUR_OF_DAY)

    fun greeting(): String = when (hourNow()) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else -> "Hello"
    }

    fun month(date: String): String = date.take(7)

    fun shiftMonth(month: String, delta: Int): String {
        val c = cal("$month-01")
        c.add(Calendar.MONTH, delta)
        return fmt("yyyy-MM").format(c.time)
    }

    /** "Mon, 01 Dec 2026" */
    fun pretty(date: String): String = runCatching { fmt("EEE, dd MMM yyyy").format(cal(date).time) }.getOrDefault(date)

    /** "01 Dec" */
    fun short(date: String): String = runCatching { fmt("dd MMM").format(cal(date).time) }.getOrDefault(date)

    /** "December 2026" */
    fun monthTitle(month: String): String = runCatching { fmt("MMMM yyyy").format(cal("$month-01").time) }.getOrDefault(month)

    fun daysInMonth(month: String): Int = cal("$month-01").getActualMaximum(Calendar.DAY_OF_MONTH)

    /** Column index (Mon = 0 .. Sun = 6) of the 1st of the month. */
    fun firstWeekdayIndex(month: String): Int = (cal("$month-01").get(Calendar.DAY_OF_WEEK) + 5) % 7

    /** "Mon", "Tue" ... for the given date */
    fun dayAbbr(date: String): String = fmt("EEE").format(cal(date).time)

    fun isValidTime(t: String): Boolean = Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(t)

    fun isValidDate(d: String): Boolean = runCatching { fmt("yyyy-MM-dd").parse(d) != null }.getOrDefault(false) &&
        Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(d)
}

fun Double.clean(): String = if (this % 1.0 == 0.0) this.toLong().toString() else String.format(Locale.US, "%.1f", this)

fun Double.rupees(): String = "₹" + String.format(Locale.US, "%,.0f", this)
