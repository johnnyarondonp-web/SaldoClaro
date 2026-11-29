package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateUtils {

    private val spanishLocale = Locale("es", "VE")

    private val spanishMonths = listOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    )

    private val spanishShortMonths = listOf(
        "Ene", "Feb", "Mar", "Abr", "May", "Jun",
        "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
    )

    fun todayKey(): String {
        val cal = Calendar.getInstance()
        return formatDateKey(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentMonthKey(): String = todayKey().substring(0, 7)

    fun formatDateKey(year: Int, month1Based: Int, day: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month1Based, day)
    }

    fun formatMonthKey(year: Int, month1Based: Int): String {
        return String.format(Locale.US, "%04d-%02d", year, month1Based)
    }

    fun isValidDateKey(dateKey: String): Boolean {
        val regex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
        if (!regex.matches(dateKey)) return false
        val parts = dateKey.split("-")
        val year = parts[0].toIntOrNull() ?: return false
        val month = parts[1].toIntOrNull() ?: return false
        val day = parts[2].toIntOrNull() ?: return false
        if (month !in 1..12) return false
        val maxDay = daysInMonth(year, month)
        return day in 1..maxDay
    }

    fun isFutureDate(dateKey: String, todayKey: String = todayKey()): Boolean {
        return isValidDateKey(dateKey) && dateKey > todayKey
    }

    fun isValidMonthKey(monthKey: String): Boolean {
        val regex = Regex("^\\d{4}-\\d{2}$")
        if (!regex.matches(monthKey)) return false
        val parts = monthKey.split("-")
        val month = parts[1].toIntOrNull() ?: return false
        return month in 1..12
    }

    fun daysInMonth(year: Int, month1Based: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /**
     * Given a monthKey ("yyyy-MM") and preferred day (1..31), returns the actual due dateKey
     * clamping to the last day of that month if the month has fewer days.
     */
    fun resolveDueDateForMonth(monthKey: String, dueDayOfMonth: Int): String {
        val (year, month) = parseMonthKey(monthKey)
        val maxDay = daysInMonth(year, month)
        val clampedDay = dueDayOfMonth.coerceIn(1, maxDay)
        return formatDateKey(year, month, clampedDay)
    }

    fun parseMonthKey(monthKey: String): Pair<Int, Int> {
        val parts = monthKey.split("-")
        return (parts[0].toIntOrNull() ?: 2026) to (parts[1].toIntOrNull() ?: 1)
    }

    fun shiftMonth(monthKey: String, deltaMonths: Int): String {
        val (year, month) = parseMonthKey(monthKey)
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return formatMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    /**
     * Returns the last N month keys ending at [endMonthKey], ordered oldest to newest.
     */
    fun lastNMonths(endMonthKey: String, count: Int = 6): List<String> {
        return (-(count - 1)..0).map { shiftMonth(endMonthKey, it) }
    }

    /**
     * Converts "yyyy-MM-dd" to "dd/MM/yyyy"
     */
    fun formatDisplayDate(dateKey: String): String {
        if (!isValidDateKey(dateKey)) return dateKey
        val parts = dateKey.split("-")
        return "${parts[2]}/${parts[1]}/${parts[0]}"
    }

    /**
     * Parses "dd/MM/yyyy" to "yyyy-MM-dd"
     */
    fun parseDisplayDateToKey(displayDate: String): String? {
        val parts = displayDate.trim().split("/")
        if (parts.size != 3) return null
        val day = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val year = parts[2].toIntOrNull() ?: return null
        if (year < 1900 || year > 2100) return null
        val key = formatDateKey(year, month, day)
        return if (isValidDateKey(key)) key else null
    }

    /**
     * Converts "yyyy-MM" to "Noviembre 2026"
     */
    fun formatMonthLabel(monthKey: String): String {
        if (!isValidMonthKey(monthKey)) return monthKey
        val (year, month) = parseMonthKey(monthKey)
        val name = spanishMonths.getOrElse(month - 1) { "" }
        return "$name $year"
    }

    /**
     * Converts "yyyy-MM" to "Nov"
     */
    fun formatShortMonthLabel(monthKey: String): String {
        if (!isValidMonthKey(monthKey)) return monthKey
        val (_, month) = parseMonthKey(monthKey)
        return spanishShortMonths.getOrElse(month - 1) { monthKey }
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", spanishLocale)
        return sdf.format(Date(millis))
    }

    fun dateKeyToUtcMillis(dateKey: String): Long {
        val parts = dateKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val day = parts.getOrNull(2)?.toIntOrNull() ?: 1
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }
        return cal.timeInMillis
    }

    fun utcMillisToDateKey(utcMillis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return formatDateKey(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun monthKeyOf(dateKey: String): String =
        if (dateKey.length >= 7) dateKey.substring(0, 7) else currentMonthKey()
}
