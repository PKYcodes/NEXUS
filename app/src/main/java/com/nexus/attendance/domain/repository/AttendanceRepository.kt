package com.nexus.attendance.domain.repository

import com.nexus.attendance.domain.model.AppPreferences
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.LeaveRequest
import com.nexus.attendance.domain.model.LeaveType
import com.nexus.attendance.domain.model.ThemeMode
import com.nexus.attendance.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface NexusRepository {
    val preferencesFlow: Flow<AppPreferences>
    val rulesFlow: Flow<AttendanceRules>
    val profileFlow: Flow<UserProfile>
    val allAttendanceFlow: Flow<List<AttendanceRecord>>
    val allLeavesFlow: Flow<List<LeaveRequest>>

    fun observeTodayAttendance(today: LocalDate = LocalDate.now()): Flow<AttendanceRecord?>

    suspend fun hasRegisteredAccount(): Boolean
    suspend fun registerAccount(
        fullName: String,
        identifier: String,
        password: String,
        rememberMe: Boolean
    ): Result<UserProfile>

    suspend fun login(identifier: String, password: String, rememberMe: Boolean): Result<UserProfile>
    suspend fun logout()

    suspend fun checkIn(
        date: LocalDate = LocalDate.now(),
        timestampMillis: Long = System.currentTimeMillis(),
        locationLabel: String? = null,
        notes: String? = null
    ): Result<AttendanceRecord>

    suspend fun checkOut(
        date: LocalDate = LocalDate.now(),
        timestampMillis: Long = System.currentTimeMillis(),
        locationLabel: String? = null,
        notes: String? = null
    ): Result<AttendanceRecord>

    suspend fun editAttendanceRecord(
        date: LocalDate,
        checkInMillis: Long?,
        checkOutMillis: Long?,
        overrideStatus: AttendanceStatus? = null,
        notes: String? = null,
        editedAtMillis: Long = System.currentTimeMillis()
    ): Result<AttendanceRecord>

    suspend fun applyLeave(
        type: LeaveType,
        startDate: LocalDate,
        endDate: LocalDate,
        reason: String
    ): Result<LeaveRequest>

    suspend fun cancelLeave(leaveId: Long): Result<Unit>

    suspend fun updateProfile(profile: UserProfile): Result<Unit>
    suspend fun updateAttendanceRules(rules: AttendanceRules): Result<Unit>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setNotificationsEnabled(enabled: Boolean)
    suspend fun setDailyReminderEnabled(enabled: Boolean)
    suspend fun setBiometricLockEnabled(enabled: Boolean)
    suspend fun setDemoModeEnabled(enabled: Boolean)
}
