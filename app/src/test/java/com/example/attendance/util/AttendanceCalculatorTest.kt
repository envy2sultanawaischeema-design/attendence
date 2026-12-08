package com.example.attendance.util

import com.example.attendance.model.AttendanceStatus.ABSENT
import com.example.attendance.model.AttendanceStatus.LATE
import com.example.attendance.model.AttendanceStatus.LEAVE
import com.example.attendance.model.AttendanceStatus.PRESENT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceCalculatorTest {

    @Test
    fun presentAndLateCountAsAttended() {
        val s = AttendanceCalculator.summarize(listOf(PRESENT, LATE, ABSENT, PRESENT))
        assertEquals(3, s.attended)
        assertEquals(75.0, s.percent!!, 0.0001)
    }

    @Test
    fun leaveIsExcusedAndNotCounted() {
        // 3 attended out of 4 countable days; the leave day is ignored.
        val s = AttendanceCalculator.summarize(listOf(PRESENT, PRESENT, PRESENT, ABSENT, LEAVE, LEAVE))
        assertEquals(4, s.countable)
        assertEquals(75.0, s.percent!!, 0.0001)
    }

    @Test
    fun percentIsNullWhenNothingCountable() {
        assertNull(AttendanceCalculator.summarize(emptyList()).percent)
        assertNull(AttendanceCalculator.summarize(listOf(LEAVE, LEAVE)).percent)
        assertEquals("N/A", AttendanceCalculator.formatPercent(null))
    }

    @Test
    fun lowAttendanceIsFlaggedBelowThreshold() {
        val low = AttendanceCalculator.summarize(listOf(PRESENT, ABSENT, ABSENT, PRESENT)) // 50%
        assertTrue(low.isLow)
        val ok = AttendanceCalculator.summarize(listOf(PRESENT, PRESENT, PRESENT, PRESENT)) // 100%
        assertFalse(ok.isLow)
    }

    @Test
    fun exactlyThresholdIsNotLow() {
        val atThreshold = AttendanceCalculator.summarize(
            listOf(PRESENT, PRESENT, PRESENT, ABSENT), // 75%
        )
        assertFalse(atThreshold.isLow)
    }

    @Test
    fun formatPercentUsesOneDecimal() {
        assertEquals("66.7%", AttendanceCalculator.formatPercent(200.0 / 3.0))
        assertEquals("100.0%", AttendanceCalculator.formatPercent(100.0))
    }
}
