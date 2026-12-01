package com.nexus.attendance.domain.logic

import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.LeaveRequest
import com.nexus.attendance.domain.model.LeaveStatus
import com.nexus.attendance.domain.model.MonthlyReport
import com.nexus.attendance.domain.model.YearlyReport
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Pure Kotlin attendance calculation engine.
 * All thresholds, working-hour minimums, grace periods, breaks, and weekly offs
 * are driven by configurable [AttendanceRules].
 */
object AttendanceCalculator {

    /**
     * Computes net worked minutes between [checkInMillis] and [checkOutMillis].
     * Deducts [breakDurationMinutes] only when raw shift duration exceeds half a standard day
     * (at least 4 hours and strictly greater than breakDurationMinutes * 2) so short punches
     * never produce negative or distorted hours.
     */
    fun calculateWorkedMinutes(
        checkInMillis: Long,
        checkOutMillis: Long,
        breakDurationMinutes: Int = 60
    ): Long {
        if (checkOutMillis <= checkInMillis) return 0L
        val rawMinutes = (checkOutMillis - checkInMillis) / 60_000L
        val safeBreak = breakDurationMinutes.coerceAtLeast(0).toLong()
        return if (safeBreak > 0 && rawMinutes >= 240L && rawMinutes > safeBreak * 2) {
            (rawMinutes - safeBreak).coerceAtLeast(0L)
        } else {
            rawMinutes.coerceAtLeast(0L)
        }
    }

    /**
     * Checks if a check-in time exceeds officeStartTime + gracePeriod + lateThreshold.
     */
    fun isLateArrival(
        checkInTime: LocalTime,
        rules: AttendanceRules
    ): Boolean {
        val allowedMinutes = (rules.gracePeriodMinutes + rules.lateThresholdMinutes).coerceAtLeast(0).toLong()
        val cutoffTime = rules.officeStartTime.plusMinutes(allowedMinutes)
        return checkInTime.isAfter(cutoffTime)
    }

    /**
     * Determines the finalized attendance status at check-out using configurable [rules].
     */
    fun evaluateFinalStatus(
        checkInMillis: Long,
        workedMinutes: Long,
        rules: AttendanceRules,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): AttendanceStatus {
        val checkInTime = Instant.ofEpochMilli(checkInMillis).atZone(zoneId).toLocalTime()
        return evaluateFinalStatus(checkInTime, workedMinutes, rules)
    }

    fun evaluateFinalStatus(
        checkInTime: LocalTime,
        workedMinutes: Long,
        rules: AttendanceRules
    ): AttendanceStatus {
        if (workedMinutes < rules.halfDayMinutes) {
            return AttendanceStatus.ABSENT
        }
        if (workedMinutes < rules.minWorkingMinutes) {
            return AttendanceStatus.HALF_DAY
        }
        return if (isLateArrival(checkInTime, rules)) {
            AttendanceStatus.LATE
        } else {
            AttendanceStatus.PRESENT
        }
    }

    /**
     * Resolves what status applies to a single calendar date from saved records,
     * approved/pending leaves, holidays, and weekly off rules.
     */
    fun resolveDayStatus(
        date: LocalDate,
        record: AttendanceRecord?,
        leaves: List<LeaveRequest>,
        holidays: Map<LocalDate, String>,
        rules: AttendanceRules,
        today: LocalDate = LocalDate.now()
    ): AttendanceStatus? {
        if (record != null) return record.status
        if (holidays.containsKey(date)) return AttendanceStatus.HOLIDAY
        val activeLeave = leaves.firstOrNull { leave ->
            (leave.status == LeaveStatus.APPROVED || leave.status == LeaveStatus.PENDING) &&
                !date.isBefore(leave.startDate) &&
                !date.isAfter(leave.endDate)
        }
        if (activeLeave != null) return AttendanceStatus.LEAVE
        if (rules.weeklyOffDays.contains(date.dayOfWeek)) return AttendanceStatus.WEEKLY_OFF
        return if (date.isBefore(today)) AttendanceStatus.ABSENT else null
    }

    /**
     * Calculates a [MonthlyReport] strictly from saved attendance records and leave records.
     * Saved records ALWAYS take precedence over weekly-off or holiday rules so working on
     * a weekend/holiday is accurately counted as Present/Late/Half Day, and explicitly marked
     * Holidays/Weekly Offs never inflate the working-days denominator.
     */
    fun buildMonthlyReport(
        yearMonth: YearMonth,
        records: List<AttendanceRecord>,
        leaves: List<LeaveRequest>,
        holidays: Map<LocalDate, String> = emptyMap(),
        rules: AttendanceRules,
        today: LocalDate = LocalDate.now()
    ): MonthlyReport {
        val monthRecords = records
            .filter { YearMonth.from(it.date) == yearMonth }
            .sortedBy { it.date }
        val recordByDate = monthRecords.associateBy { it.date }

        var presentDays = 0
        var lateDays = 0
        var halfDays = 0
        var absentDays = 0
        var leaveDays = 0
        var holidayDays = 0
        var weeklyOffDays = 0
        var totalWorkingDays = 0

        val daysInMonth = yearMonth.lengthOfMonth()
        for (day in 1..daysInMonth) {
            val date = yearMonth.atDay(day)
            val isFuture = date.isAfter(today)
            val record = recordByDate[date]

            // 1. Saved attendance record ALWAYS takes precedence
            if (record != null) {
                when (record.status) {
                    AttendanceStatus.PRESENT, AttendanceStatus.CHECKED_IN -> {
                        presentDays++
                        totalWorkingDays++
                    }
                    AttendanceStatus.LATE -> {
                        lateDays++
                        totalWorkingDays++
                    }
                    AttendanceStatus.HALF_DAY -> {
                        halfDays++
                        totalWorkingDays++
                    }
                    AttendanceStatus.ABSENT -> {
                        absentDays++
                        totalWorkingDays++
                    }
                    AttendanceStatus.LEAVE -> {
                        leaveDays++
                        totalWorkingDays++
                    }
                    AttendanceStatus.HOLIDAY -> {
                        holidayDays++
                    }
                    AttendanceStatus.WEEKLY_OFF -> {
                        weeklyOffDays++
                    }
                }
                continue
            }

            // 2. No saved record: fall back to holiday, weekly off, leave, or unrecorded past workday
            if (holidays.containsKey(date)) {
                holidayDays++
                continue
            }
            if (rules.weeklyOffDays.contains(date.dayOfWeek)) {
                weeklyOffDays++
                continue
            }

            val hasLeave = leaves.any { leave ->
                (leave.status == LeaveStatus.APPROVED || leave.status == LeaveStatus.PENDING) &&
                    !date.isBefore(leave.startDate) &&
                    !date.isAfter(leave.endDate)
            }

            if (hasLeave) {
                leaveDays++
                if (!isFuture) totalWorkingDays++
            } else if (!isFuture && date.isBefore(today)) {
                if (monthRecords.isNotEmpty()) {
                    absentDays++
                    totalWorkingDays++
                }
            }
        }

        val effectiveAttended = presentDays + lateDays + (halfDays * 0.5)
        val percentage = if (totalWorkingDays > 0) {
            ((effectiveAttended / totalWorkingDays.toDouble()) * 1000.0).roundToInt() / 10.0
        } else {
            0.0
        }

        val totalWorked = monthRecords.sumOf { it.workedMinutes }
        val completedCount = monthRecords.count { it.workedMinutes > 0L }
        val avgWorked = if (completedCount > 0) totalWorked / completedCount else 0L

        return MonthlyReport(
            yearMonth = yearMonth,
            presentDays = presentDays,
            lateDays = lateDays,
            halfDays = halfDays,
            absentDays = absentDays,
            leaveDays = leaveDays,
            holidayDays = holidayDays,
            weeklyOffDays = weeklyOffDays,
            totalWorkingDays = totalWorkingDays,
            attendancePercentage = percentage.coerceIn(0.0, 100.0),
            totalWorkedMinutes = totalWorked,
            averageWorkedMinutes = avgWorked,
            records = monthRecords
        )
    }

    fun buildYearlyReport(
        year: Int,
        records: List<AttendanceRecord>,
        leaves: List<LeaveRequest>,
        holidays: Map<LocalDate, String> = emptyMap(),
        rules: AttendanceRules,
        today: LocalDate = LocalDate.now()
    ): YearlyReport {
        val monthly = (1..12).map { month ->
            buildMonthlyReport(
                yearMonth = YearMonth.of(year, month),
                records = records,
                leaves = leaves,
                holidays = holidays,
                rules = rules,
                today = today
            )
        }
        val totalPresent = monthly.sumOf { it.presentDays }
        val totalLate = monthly.sumOf { it.lateDays }
        val totalHalf = monthly.sumOf { it.halfDays }
        val totalAbsent = monthly.sumOf { it.absentDays }
        val totalLeave = monthly.sumOf { it.leaveDays }
        val totalWorkDays = monthly.sumOf { it.totalWorkingDays }
        val effective = totalPresent + totalLate + (totalHalf * 0.5)
        val overallPct = if (totalWorkDays > 0) {
            ((effective / totalWorkDays.toDouble()) * 1000.0).roundToInt() / 10.0
        } else {
            0.0
        }

        return YearlyReport(
            year = year,
            monthlyReports = monthly,
            totalPresent = totalPresent,
            totalLate = totalLate,
            totalHalfDay = totalHalf,
            totalAbsent = totalAbsent,
            totalLeave = totalLeave,
            overallPercentage = overallPct.coerceIn(0.0, 100.0),
            totalWorkedMinutes = monthly.sumOf { it.totalWorkedMinutes }
        )
    }
}
