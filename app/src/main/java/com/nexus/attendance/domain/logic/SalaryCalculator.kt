package com.nexus.attendance.domain.logic

import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.SalaryBasis
import com.nexus.attendance.domain.model.SalaryBreakdown
import com.nexus.attendance.domain.model.SalaryRules
import com.nexus.attendance.domain.model.SalaryTransaction
import com.nexus.attendance.domain.model.TransactionType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToLong

object SalaryCalculator {

    fun calculateMonthlySalary(
        yearMonth: YearMonth,
        records: List<AttendanceRecord>,
        attendanceRules: AttendanceRules,
        salaryRules: SalaryRules,
        transactions: List<SalaryTransaction> = emptyList(),
        today: LocalDate = LocalDate.now()
    ): SalaryBreakdown {
        val monthRecords = records.filter { YearMonth.from(it.date) == yearMonth }
        val recordByDate = monthRecords.associateBy { it.date }
        val daysInMonth = yearMonth.lengthOfMonth()
        val offDays = attendanceRules.weeklyOffDays.ifEmpty { setOf(DayOfWeek.SUNDAY) }

        var sundaysInMonth = 0
        var weeklyOffsInMonth = 0
        for (d in 1..daysInMonth) {
            val dow = yearMonth.atDay(d).dayOfWeek
            if (dow == DayOfWeek.SUNDAY) sundaysInMonth++
            if (offDays.contains(dow)) weeklyOffsInMonth++
        }
        val autoWorkingDays = (daysInMonth - weeklyOffsInMonth).coerceAtLeast(1)

        val divisorDays = when (salaryRules.basis) {
            SalaryBasis.MONTH_DAYS_30 -> 30
            SalaryBasis.CALENDAR_DAYS -> daysInMonth
            SalaryBasis.WORKING_DAYS_AUTO -> autoWorkingDays
        }.coerceAtLeast(1)

        val safeHoursPerDay = salaryRules.standardDutyHoursPerDay.coerceIn(1, 24)
        val standardMinutesPerDay = safeHoursPerDay * 60L
        val perDayRate = salaryRules.monthlySalary / divisorDays.toDouble()
        val perHourRate = perDayRate / safeHoursPerDay.toDouble()

        var workedPayDays = 0.0
        var paidWeeklyOffDays = 0
        var paidHolidayDays = 0
        var unpaidAbsentDays = 0
        var overtimeMinutes = 0L
        var baseEarned = 0.0

        val hasAnyMonthData = monthRecords.isNotEmpty()

        for (d in 1..daysInMonth) {
            val date = yearMonth.atDay(d)
            val isFuture = date.isAfter(today)
            val isWeeklyOff = offDays.contains(date.dayOfWeek)
            val rec = recordByDate[date]

            if (rec != null) {
                val dayPayRate = rec.customDailyPay?.takeIf { it > 0.0 } ?: perDayRate
                when (rec.status) {
                    AttendanceStatus.PRESENT, AttendanceStatus.CHECKED_IN, AttendanceStatus.LATE -> {
                        workedPayDays += 1.0
                        baseEarned += dayPayRate
                        if (rec.workedMinutes > standardMinutesPerDay) {
                            overtimeMinutes += (rec.workedMinutes - standardMinutesPerDay)
                        }
                    }
                    AttendanceStatus.HALF_DAY -> {
                        workedPayDays += 0.5
                        baseEarned += (dayPayRate * 0.5)
                    }
                    AttendanceStatus.HOLIDAY -> {
                        if (salaryRules.paidHolidaysEnabled) {
                            paidHolidayDays++
                            baseEarned += perDayRate
                        }
                    }
                    AttendanceStatus.WEEKLY_OFF -> {
                        if (salaryRules.paidWeeklyOffEnabled && salaryRules.basis != SalaryBasis.WORKING_DAYS_AUTO) {
                            paidWeeklyOffDays++
                            baseEarned += perDayRate
                        }
                    }
                    AttendanceStatus.ABSENT -> {
                        if (isWeeklyOff && salaryRules.paidWeeklyOffEnabled && salaryRules.basis != SalaryBasis.WORKING_DAYS_AUTO) {
                            paidWeeklyOffDays++
                            baseEarned += perDayRate
                        } else {
                            unpaidAbsentDays++
                        }
                    }
                    AttendanceStatus.LEAVE -> Unit
                }
            } else if (!isFuture && hasAnyMonthData) {
                if (isWeeklyOff) {
                    if (salaryRules.paidWeeklyOffEnabled && salaryRules.basis != SalaryBasis.WORKING_DAYS_AUTO) {
                        paidWeeklyOffDays++
                        baseEarned += perDayRate
                    }
                } else if (date.isBefore(today)) {
                    unpaidAbsentDays++
                }
            }
        }

        val totalPaidDays = workedPayDays + paidWeeklyOffDays + paidHolidayDays
        val otPay = if (salaryRules.overtimeEnabled && overtimeMinutes > 0L) {
            (overtimeMinutes / 60.0) * perHourRate * salaryRules.overtimeMultiplier.coerceAtLeast(0.0)
        } else {
            0.0
        }
        val estimatedTotal = baseEarned + otPay

        val monthTxns = transactions.filter { YearMonth.from(it.date) == yearMonth }
        val totalAdvances = monthTxns.filter { it.type == TransactionType.ADVANCE }.sumOf { it.amount }
        val totalExpenses = monthTxns.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val netInHand = estimatedTotal - totalAdvances + totalExpenses

        return SalaryBreakdown(
            yearMonth = yearMonth,
            currencySymbol = salaryRules.currencySymbol.ifBlank { "₹" },
            monthlySalary = salaryRules.monthlySalary,
            basis = salaryRules.basis,
            divisorDays = divisorDays,
            autoWorkingDaysInMonth = autoWorkingDays,
            sundaysInMonth = sundaysInMonth,
            perDayRate = perDayRate,
            perHourRate = perHourRate,
            workedPayDays = workedPayDays,
            paidWeeklyOffDays = paidWeeklyOffDays,
            paidHolidayDays = paidHolidayDays,
            unpaidAbsentDays = unpaidAbsentDays,
            totalPaidDays = totalPaidDays,
            baseEarnedSalary = baseEarned,
            overtimeMinutes = overtimeMinutes,
            overtimePay = otPay,
            estimatedTotalSalary = estimatedTotal,
            totalAdvances = totalAdvances,
            totalExpenses = totalExpenses,
            netInHandSalary = netInHand
        )
    }

    fun formatCurrency(amount: Double, symbol: String = "₹"): String {
        val rounded = amount.roundToLong()
        return if (rounded < 0) {
            "-$symbol${String.format(Locale.US, "%,d", -rounded)}"
        } else {
            "$symbol${String.format(Locale.US, "%,d", rounded)}"
        }
    }
}
