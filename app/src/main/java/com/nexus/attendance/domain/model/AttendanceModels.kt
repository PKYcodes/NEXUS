package com.nexus.attendance.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class AttendanceStatus(val label: String) {
    CHECKED_IN("Checked In"),
    PRESENT("Present"),
    LATE("Late"),
    HALF_DAY("Half Day"),
    ABSENT("Absent"),
    LEAVE("On Leave"),
    HOLIDAY("Holiday"),
    WEEKLY_OFF("Weekly Off")
}

data class AttendanceRecord(
    val id: Long = 0L,
    val date: LocalDate,
    val checkInMillis: Long? = null,
    val checkOutMillis: Long? = null,
    val workedMinutes: Long = 0L,
    val status: AttendanceStatus,
    val locationLabel: String? = null,
    val notes: String? = null,
    val isDemo: Boolean = false,
    val isEdited: Boolean = false,
    val editedAtMillis: Long? = null,
    val editReason: String? = null,
    val siteName: String? = null,
    val customDailyPay: Double? = null
)

data class AttendanceRules(
    val officeStartHour: Int = 9,
    val officeStartMinute: Int = 0,
    val officeEndHour: Int = 18,
    val officeEndMinute: Int = 0,
    val lateThresholdMinutes: Int = 15,
    val gracePeriodMinutes: Int = 10,
    val minWorkingMinutes: Int = 480,
    val halfDayMinutes: Int = 240,
    val breakDurationMinutes: Int = 60,
    val weeklyOffDays: Set<DayOfWeek> = setOf(DayOfWeek.SUNDAY),
    val requireGpsVerification: Boolean = false
) {
    val officeStartTime: LocalTime
        get() = LocalTime.of(officeStartHour.coerceIn(0, 23), officeStartMinute.coerceIn(0, 59))

    val officeEndTime: LocalTime
        get() = LocalTime.of(officeEndHour.coerceIn(0, 23), officeEndMinute.coerceIn(0, 59))
}

enum class SalaryBasis(val label: String, val description: String) {
    MONTH_DAYS_30("30 Days Fixed", "Monthly ÷ 30 days"),
    CALENDAR_DAYS("Calendar Days", "Monthly ÷ 28/30/31 days"),
    WORKING_DAYS_AUTO("Auto Working (26/27d)", "Monthly ÷ auto working days (excl. Sundays)")
}

data class SalaryRules(
    val monthlySalary: Double = 20_000.0,
    val basis: SalaryBasis = SalaryBasis.MONTH_DAYS_30,
    val standardDutyHoursPerDay: Int = 8,
    val paidWeeklyOffEnabled: Boolean = true,
    val paidHolidaysEnabled: Boolean = true,
    val overtimeEnabled: Boolean = true,
    val overtimeMultiplier: Double = 1.0,
    val currencySymbol: String = "₹"
)

enum class TransactionType(val label: String) {
    ADVANCE("Advance / Udhaar"),
    EXPENSE("Expense / Kharcha")
}

data class SalaryTransaction(
    val id: Long = 0L,
    val date: LocalDate,
    val type: TransactionType,
    val amount: Double,
    val note: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class SalaryBreakdown(
    val yearMonth: YearMonth,
    val currencySymbol: String,
    val monthlySalary: Double,
    val basis: SalaryBasis,
    val divisorDays: Int,
    val autoWorkingDaysInMonth: Int,
    val sundaysInMonth: Int,
    val perDayRate: Double,
    val perHourRate: Double,
    val workedPayDays: Double,
    val paidWeeklyOffDays: Int,
    val paidHolidayDays: Int,
    val unpaidAbsentDays: Int,
    val totalPaidDays: Double,
    val baseEarnedSalary: Double,
    val overtimeMinutes: Long,
    val overtimePay: Double,
    val estimatedTotalSalary: Double,
    val totalAdvances: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val netInHandSalary: Double = estimatedTotalSalary
)

enum class LeaveType(val label: String) {
    CASUAL("Casual Leave"),
    SICK("Sick Leave"),
    ANNUAL("Annual Leave"),
    EMERGENCY("Emergency Leave"),
    UNPAID("Unpaid Leave")
}

enum class LeaveStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    CANCELLED("Cancelled")
}

data class LeaveRequest(
    val id: Long = 0L,
    val type: LeaveType,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val reason: String,
    val status: LeaveStatus = LeaveStatus.PENDING,
    val appliedAtMillis: Long = System.currentTimeMillis(),
    val isDemo: Boolean = false
)

data class UserProfile(
    val employeeId: String = "",
    val fullName: String = "",
    val email: String = "",
    val department: String = "",
    val designation: String = "",
    val phone: String = "",
    val officeLocation: String = "",
    val photoUrl: String = "",
    val isDemo: Boolean = false
) {
    val initials: String
        get() = fullName
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { employeeId.take(2).uppercase().ifEmpty { "NX" } }
}

data class MonthlyReport(
    val yearMonth: YearMonth,
    val presentDays: Int,
    val lateDays: Int,
    val halfDays: Int,
    val absentDays: Int,
    val leaveDays: Int,
    val holidayDays: Int,
    val weeklyOffDays: Int,
    val totalWorkingDays: Int,
    val attendancePercentage: Double,
    val totalWorkedMinutes: Long,
    val averageWorkedMinutes: Long,
    val records: List<AttendanceRecord>
)

data class YearlyReport(
    val year: Int,
    val monthlyReports: List<MonthlyReport>,
    val totalPresent: Int,
    val totalLate: Int,
    val totalHalfDay: Int,
    val totalAbsent: Int,
    val totalLeave: Int,
    val overallPercentage: Double,
    val totalWorkedMinutes: Long
)

data class CalendarDayCell(
    val date: LocalDate,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val status: AttendanceStatus?,
    val record: AttendanceRecord? = null,
    val leaveRequest: LeaveRequest? = null,
    val holidayName: String? = null
)

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val notificationsEnabled: Boolean = true,
    val dailyReminderEnabled: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val rememberMe: Boolean = false,
    val rememberedIdentifier: String = "",
    val isLoggedIn: Boolean = false,
    val demoModeEnabled: Boolean = false
)

data class EmailAlertSettings(
    val enabled: Boolean = false,
    val brevoApiKey: String = "",
    val senderEmail: String = "",
    val bossEmail: String = "",
    val sendCopyToSelf: Boolean = true
)
