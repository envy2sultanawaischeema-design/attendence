package com.example.attendance.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Attendance dates are stored as "yyyy-MM-dd" strings, which also sort correctly as text. */
object DateUtils {
    private const val PATTERN = "yyyy-MM-dd"

    fun keyFor(calendar: Calendar): String =
        SimpleDateFormat(PATTERN, Locale.US).format(calendar.time)

    fun todayKey(): String = keyFor(Calendar.getInstance())
}
