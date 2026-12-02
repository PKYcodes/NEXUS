package com.nexus.attendance

import com.nexus.attendance.domain.logic.SalaryCalculator
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.SalaryBasis
import com.nexus.attendance.domain.model.SalaryRules
import com.nexus.attendance.domain.model.SalaryTransaction
import com.nexus.attendance.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class SalaryCalculatorTest {

    private val sundayOffRules = AttendanceRules(
        officeStartHour = 9,
        officeStartMinute = 0,
        officeEndHour = 18,
        officeEndMinute = 0,
        weeklyOffDays = setOf(DayOfWeek.SUNDAY)
    )

    @Test
    fun paidSundayAppliesEvenWhenSundayMarkedAbsent() {
        // Nov 2026 has 5 Sundays (1, 8, 15, 22, 29) and 30 days total
        val ym = YearMonth.of(2026, 11)
        val records = listOf(
            AttendanceRecord(id = 1, date = LocalDate.of(2026, 11, 2), workedMinutes = 480, status = AttendanceStatus.PRESENT),
            AttendanceRecord(id = 2, date = LocalDate.of(2026, 11, 29), workedMinutes = 0, status = AttendanceStatus.ABSENT) // Sunday marked Absent
        )
        val salaryRules = SalaryRules(
            monthlySalary = 30_000.0,
            basis = SalaryBasis.MONTH_DAYS_30,
            standardDutyHoursPerDay = 8,
            paidWeeklyOffEnabled = true,
            paidHolidaysEnabled = true,
            overtimeEnabled = true,
            overtimeMultiplier = 1.0
        )

        val breakdown = SalaryCalculator.calculateMonthlySalary(
            yearMonth = ym,
            records = records,
            attendanceRules = sundayOffRules,
            salaryRules = salaryRules,
            today = LocalDate.of(2026, 11, 30)
        )

        assertEquals(5, breakdown.sundaysInMonth)
        assertEquals(5, breakdown.paidWeeklyOffDays) // All 5 Sundays paid including the Absent one
        assertEquals(1.0, breakdown.workedPayDays, 0.01)
        assertEquals(6.0, breakdown.totalPaidDays, 0.01)
        assertEquals(6_000.0, breakdown.estimatedTotalSalary, 0.5)
    }

    @Test
    fun overtimeCalculatesExtraHoursBeyond8hDuty() {
        val ym = YearMonth.of(2026, 11)
        // 12 hours worked = 8h regular + 4h OT
        val records = listOf(
            AttendanceRecord(id = 1, date = LocalDate.of(2026, 11, 2), workedMinutes = 720, status = AttendanceStatus.PRESENT)
        )
        val salaryRules = SalaryRules(
            monthlySalary = 24_000.0, // 800/day, 100/hr
            basis = SalaryBasis.MONTH_DAYS_30,
            standardDutyHoursPerDay = 8,
            paidWeeklyOffEnabled = false,
            overtimeEnabled = true,
            overtimeMultiplier = 1.0
        )

        val breakdown = SalaryCalculator.calculateMonthlySalary(
            yearMonth = ym,
            records = records,
            attendanceRules = sundayOffRules,
            salaryRules = salaryRules,
            today = LocalDate.of(2026, 11, 2)
        )

        assertEquals(800.0, breakdown.perDayRate, 0.01)
        assertEquals(100.0, breakdown.perHourRate, 0.01)
        assertEquals(240L, breakdown.overtimeMinutes)
        assertEquals(400.0, breakdown.overtimePay, 0.01)
        assertEquals(1200.0, breakdown.estimatedTotalSalary, 0.01)
    }

    @Test
    fun autoWorkingDaysDivisorExcludesSundays() {
        // Dec 2026 has 31 days and 4 Sundays -> 27 auto working days
        val ym = YearMonth.of(2026, 12)
        val salaryRules = SalaryRules(
            monthlySalary = 27_000.0,
            basis = SalaryBasis.WORKING_DAYS_AUTO,
            standardDutyHoursPerDay = 8,
            paidWeeklyOffEnabled = true
        )
        val breakdown = SalaryCalculator.calculateMonthlySalary(
            yearMonth = ym,
            records = emptyList(),
            attendanceRules = sundayOffRules,
            salaryRules = salaryRules,
            today = LocalDate.of(2026, 12, 2)
        )
        assertEquals(27, breakdown.autoWorkingDaysInMonth)
        assertEquals(27, breakdown.divisorDays)
        assertEquals(1_000.0, breakdown.perDayRate, 0.01)
    }

    @Test
    fun customSitePayAndAdvanceExpenseComputeNetInHand() {
        val ym = YearMonth.of(2026, 11)
        val records = listOf(
            AttendanceRecord(
                id = 1,
                date = LocalDate.of(2026, 11, 2),
                workedMinutes = 480,
                status = AttendanceStatus.PRESENT,
                siteName = "Alipur Site",
                customDailyPay = 1_500.0
            )
        )
        val txns = listOf(
            SalaryTransaction(id = 1, date = LocalDate.of(2026, 11, 5), type = TransactionType.ADVANCE, amount = 500.0, note = "Advance"),
            SalaryTransaction(id = 2, date = LocalDate.of(2026, 11, 6), type = TransactionType.EXPENSE, amount = 200.0, note = "Travel")
        )
        val salaryRules = SalaryRules(
            monthlySalary = 30_000.0,
            basis = SalaryBasis.MONTH_DAYS_30,
            paidWeeklyOffEnabled = false
        )
        val breakdown = SalaryCalculator.calculateMonthlySalary(
            yearMonth = ym,
            records = records,
            attendanceRules = sundayOffRules,
            salaryRules = salaryRules,
            transactions = txns,
            today = LocalDate.of(2026, 11, 6)
        )
        assertEquals(1_500.0, breakdown.estimatedTotalSalary, 0.01)
        assertEquals(500.0, breakdown.totalAdvances, 0.01)
        assertEquals(200.0, breakdown.totalExpenses, 0.01)
        assertEquals(1_200.0, breakdown.netInHandSalary, 0.01)
    }
}