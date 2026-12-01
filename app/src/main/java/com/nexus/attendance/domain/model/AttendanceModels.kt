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
    val editReason: String? = null
)

data class AttendanceRules(
    val officeStartHour: Int = 9,
    val officeStartMinute: Int = 30,
    val officeEndHour: Int = 18,
    val officeEndMinute: Int = 30,
    val lateThresholdMinutes: Int = 15,
    val gracePeriodMinutes: Int = 10,
    val minWorkingMinutes: Int = 480, // 8 hours
    val halfDayMinutes: Int = 240,    // 4 hours
    val breakDurationMinutes: Int = 60,
    val weeklyOffDays: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
    val requireGpsVerification: Boolean = false
) {
    val officeStartTime: LocalTime
        get() = LocalTime.of(officeStartHour.coerceIn(0, 23), officeStartMinute.coerceIn(0, 59))

    val officeEndTime: LocalTime
        get() = LocalTime.of(officeEndHour.coerceIn(0, 23), officeEndMinute.coerceIn(0, 59))
}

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
