package com.example.attendance.util

import com.example.attendance.model.AttendanceStatus
import java.util.Locale

/**
 * Pure attendance rules, kept free of Android APIs so they can be unit tested on the JVM.
 *
 *  - PRESENT and LATE both count as attended.
 *  - LEAVE is excused: it is removed from the denominator.
 *  - Percentage is null when there is nothing countable yet.
 *  - Anything below [LOW_THRESHOLD_PERCENT] is flagged as low attendance.
 */
object AttendanceCalculator {
    const val LOW_THRESHOLD_PERCENT = 75.0

    data class Summary(val present: Int, val absent: Int, val late: Int, val leave: Int) {
        val total: Int get() = present + absent + late + leave
        val countable: Int get() = total - leave
        val attended: Int get() = present + late
        val percent: Double? get() = if (countable == 0) null else attended * 100.0 / countable
        val isLow: Boolean get() = percent?.let { it < LOW_THRESHOLD_PERCENT } ?: false
    }

    fun summarize(statuses: Collection<AttendanceStatus>): Summary = Summary(
        present = statuses.count { it == AttendanceStatus.PRESENT },
        absent = statuses.count { it == AttendanceStatus.ABSENT },
        late = statuses.count { it == AttendanceStatus.LATE },
        leave = statuses.count { it == AttendanceStatus.LEAVE },
    )

    fun formatPercent(percent: Double?): String =
        percent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "N/A"
}
