package com.nexus.attendance

import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.domain.logic.AttendanceCalculator
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.LeaveRequest
import com.nexus.attendance.domain.model.LeaveStatus
import com.nexus.attendance.domain.model.LeaveType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class AttendanceCalculatorTest {

    private val defaultRules = AttendanceRules(
        officeStartHour = 9,
        officeStartMinute = 30,
        officeEndHour = 18,
        officeEndMinute = 30,
        lateThresholdMinutes = 15,
        gracePeriodMinutes = 10,
        minWorkingMinutes = 480,
        halfDayMinutes = 240,
        breakDurationMinutes = 60,
        weeklyOffDays = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    )

    @Test
    fun calculateWorkedMinutes_deductsBreakForFullShift() {
        val checkIn = 0L
        val checkOut = 9L * 60L * 60_000L
        val netMinutes = AttendanceCalculator.calculateWorkedMinutes(checkIn, checkOut, 60)
        assertEquals(480L, netMinutes)
    }

    @Test
    fun calculateWorkedMinutes_doesNotDeductBreakForShortShift() {
        val checkIn = 0L
        val checkOut = 120L * 60_000L
        val netMinutes = AttendanceCalculator.calculateWorkedMinutes(checkIn, checkOut, 60)
        assertEquals(120L, netMinutes)
    }

    @Test
    fun calculateWorkedMinutes_returnsZeroWhenCheckOutBeforeCheckIn() {
        val netMinutes = AttendanceCalculator.calculateWorkedMinutes(100_000L, 50_000L, 60)
        assertEquals(0L, netMinutes)
    }

    @Test
    fun isLateArrival_respectsGraceAndLateThreshold() {
        assertFalse(AttendanceCalculator.isLateArrival(LocalTime.of(9, 55), defaultRules))
        assertTrue(AttendanceCalculator.isLateArrival(LocalTime.of(9, 56), defaultRules))
    }

    @Test
    fun evaluateFinalStatus_classifiesPresentLateHalfDayAndAbsent() {
        assertEquals(
            AttendanceStatus.PRESENT,
            AttendanceCalculator.evaluateFinalStatus(LocalTime.of(9, 35), 480L, defaultRules)
        )
        assertEquals(
            AttendanceStatus.LATE,
            AttendanceCalculator.evaluateFinalStatus(LocalTime.of(10, 5), 490L, defaultRules)
        )
        assertEquals(
            AttendanceStatus.HALF_DAY,
            AttendanceCalculator.evaluateFinalStatus(LocalTime.of(9, 30), 300L, defaultRules)
        )
        assertEquals(
            AttendanceStatus.ABSENT,
            AttendanceCalculator.evaluateFinalStatus(LocalTime.of(9, 30), 120L, defaultRules)
        )
    }

    @Test
    fun buildMonthlyReport_returnsZeroWhenNoRecordsExist() {
        val report = AttendanceCalculator.buildMonthlyReport(
            yearMonth = YearMonth.of(2026, 11),
            records = emptyList(),
            leaves = emptyList(),
            rules = defaultRules,
            today = LocalDate.of(2026, 11, 24)
        )
        assertEquals(0, report.presentDays)
        assertEquals(0, report.absentDays)
        assertEquals(0.0, report.attendancePercentage, 0.01)
    }

    @Test
    fun buildMonthlyReport_countsSavedRecordsEvenOnWeeklyOffDaysAndExcludesHolidaysFromDenominator() {
        val ym = YearMonth.of(2026, 11)
        // Nov 1, 2026 is Sunday (weekly off in defaultRules), Nov 2 is Monday, Nov 8 is Holiday
        val records = listOf(
            AttendanceRecord(id = 1, date = LocalDate.of(2026, 11, 1), workedMinutes = 540, status = AttendanceStatus.PRESENT),
            AttendanceRecord(id = 2, date = LocalDate.of(2026, 11, 2), workedMinutes = 600, status = AttendanceStatus.PRESENT),
            AttendanceRecord(id = 3, date = LocalDate.of(2026, 11, 3), workedMinutes = 0, status = AttendanceStatus.HOLIDAY)
        )
        val report = AttendanceCalculator.buildMonthlyReport(
            yearMonth = ym,
            records = records,
            leaves = emptyList(),
            rules = defaultRules,
            today = LocalDate.of(2026, 11, 3)
        )
        assertEquals(2, report.presentDays)
        assertEquals(1, report.holidayDays)
        assertEquals(2, report.totalWorkingDays)
        assertEquals(100.0, report.attendancePercentage, 0.01)
    }

    @Test
    fun buildMonthlyReport_aggregatesSavedRecordsAndLeavesAccurately() {
        val ym = YearMonth.of(2026, 11)
        val records = listOf(
            AttendanceRecord(id = 1, date = LocalDate.of(2026, 11, 2), workedMinutes = 480, status = AttendanceStatus.PRESENT),
            AttendanceRecord(id = 2, date = LocalDate.of(2026, 11, 3), workedMinutes = 490, status = AttendanceStatus.LATE),
            AttendanceRecord(id = 3, date = LocalDate.of(2026, 11, 4), workedMinutes = 260, status = AttendanceStatus.HALF_DAY)
        )
        val leaves = listOf(
            LeaveRequest(
                id = 1,
                type = LeaveType.CASUAL,
                startDate = LocalDate.of(2026, 11, 5),
                endDate = LocalDate.of(2026, 11, 5),
                reason = "Personal errand",
                status = LeaveStatus.APPROVED
            )
        )

        val report = AttendanceCalculator.buildMonthlyReport(
            yearMonth = ym,
            records = records,
            leaves = leaves,
            rules = defaultRules,
            today = LocalDate.of(2026, 11, 5)
        )

        assertEquals(1, report.presentDays)
        assertEquals(1, report.lateDays)
        assertEquals(1, report.halfDays)
        assertEquals(1, report.leaveDays)
        assertEquals(0, report.absentDays)
        assertEquals(1230L, report.totalWorkedMinutes)
        assertEquals(410L, report.averageWorkedMinutes)
    }

    @Test
    fun time12hConversion_roundTripsCorrectly() {
        assertEquals(0, DateTimeUtils.to24Hour(12, isPm = false))
        assertEquals(9, DateTimeUtils.to24Hour(9, isPm = false))
        assertEquals(12, DateTimeUtils.to24Hour(12, isPm = true))
        assertEquals(21, DateTimeUtils.to24Hour(9, isPm = true))

        val ninePm = DateTimeUtils.from24Hour(21, 15)
        assertEquals(9, ninePm.hour12)
        assertEquals(15, ninePm.minute)
        assertTrue(ninePm.isPm)
    }
}
