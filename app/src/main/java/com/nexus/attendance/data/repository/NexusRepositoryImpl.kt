package com.nexus.attendance.data.repository

import com.nexus.attendance.data.local.DemoDataSeeder
import com.nexus.attendance.data.local.datastore.PreferencesManager
import com.nexus.attendance.data.local.db.AttendanceDao
import com.nexus.attendance.data.local.db.AttendanceEntity
import com.nexus.attendance.data.local.db.LeaveDao
import com.nexus.attendance.data.local.db.LeaveEntity
import com.nexus.attendance.domain.logic.AttendanceCalculator
import com.nexus.attendance.domain.logic.Validators
import com.nexus.attendance.domain.model.AppPreferences
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.LeaveRequest
import com.nexus.attendance.domain.model.LeaveStatus
import com.nexus.attendance.domain.model.LeaveType
import com.nexus.attendance.domain.model.ThemeMode
import com.nexus.attendance.domain.model.UserProfile
import com.nexus.attendance.domain.repository.NexusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class NexusRepositoryImpl(
    private val attendanceDao: AttendanceDao,
    private val leaveDao: LeaveDao,
    private val preferencesManager: PreferencesManager
) : NexusRepository {

    override val preferencesFlow: Flow<AppPreferences> = preferencesManager.preferencesFlow
    override val rulesFlow: Flow<AttendanceRules> = preferencesManager.rulesFlow
    override val profileFlow: Flow<UserProfile> = preferencesManager.profileFlow

    override val allAttendanceFlow: Flow<List<AttendanceRecord>> =
        attendanceDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override val allLeavesFlow: Flow<List<LeaveRequest>> =
        leaveDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeTodayAttendance(today: LocalDate): Flow<AttendanceRecord?> =
        attendanceDao.observeByDate(today.toString()).map { it?.toDomain() }

    override suspend fun login(
        identifier: String,
        password: String,
        rememberMe: Boolean
    ): Result<UserProfile> {
        val idCheck = Validators.validateLoginIdentifier(identifier)
        if (!idCheck.isValid) {
            return Result.failure(IllegalArgumentException(idCheck.errorOrNull))
        }
        val pwCheck = Validators.validatePassword(password)
        if (!pwCheck.isValid) {
            return Result.failure(IllegalArgumentException(pwCheck.errorOrNull))
        }
        return preferencesManager.verifyOrRegisterLocalAccount(identifier, password, rememberMe)
    }

    suspend fun resetPassword(identifier: String, newPassword: String): Result<Unit> {
        val idCheck = Validators.validateLoginIdentifier(identifier)
        if (!idCheck.isValid) return Result.failure(IllegalArgumentException(idCheck.errorOrNull))
        val pwCheck = Validators.validatePassword(newPassword)
        if (!pwCheck.isValid) return Result.failure(IllegalArgumentException(pwCheck.errorOrNull))
        return preferencesManager.resetLocalPassword(identifier, newPassword)
    }

    override suspend fun logout() {
        preferencesManager.logout()
    }

    override suspend fun checkIn(
        date: LocalDate,
        timestampMillis: Long,
        locationLabel: String?,
        notes: String?
    ): Result<AttendanceRecord> = runCatching {
        val dateIso = date.toString()
        val existing = attendanceDao.getByDate(dateIso)
        if (existing != null) {
            if (existing.checkOutMillis != null) {
                throw IllegalStateException("Attendance for today is already completed. Use Edit Today's Duty to update it.")
            } else {
                throw IllegalStateException("You have already checked in today.")
            }
        }

        val cleanedNote = notes?.trim()?.takeIf { it.isNotEmpty() }
        val entity = AttendanceEntity(
            dateIso = dateIso,
            checkInMillis = timestampMillis,
            checkOutMillis = null,
            workedMinutes = 0L,
            status = AttendanceStatus.CHECKED_IN.name,
            locationLabel = locationLabel,
            notes = cleanedNote,
            isDemo = false,
            isEdited = false,
            editedAtMillis = null,
            editReason = null
        )
        val newId = attendanceDao.insert(entity)
        entity.copy(id = newId).toDomain()
    }

    override suspend fun checkOut(
        date: LocalDate,
        timestampMillis: Long,
        locationLabel: String?,
        notes: String?
    ): Result<AttendanceRecord> = runCatching {
        val dateIso = date.toString()
        val existing = attendanceDao.getByDate(dateIso)
            ?: throw IllegalStateException("Cannot check out before checking in.")
        if (existing.checkOutMillis != null) {
            throw IllegalStateException("You have already checked out for today. Use Edit Today's Duty to update it.")
        }
        val checkInMillis = existing.checkInMillis
            ?: throw IllegalStateException("Invalid check-in timestamp.")
        if (timestampMillis <= checkInMillis) {
            throw IllegalStateException("Check-out time must be after check-in time.")
        }

        val rules = rulesFlow.first()
        val workedMinutes = AttendanceCalculator.calculateWorkedMinutes(
            checkInMillis = checkInMillis,
            checkOutMillis = timestampMillis,
            breakDurationMinutes = rules.breakDurationMinutes
        )
        val finalStatus = AttendanceCalculator.evaluateFinalStatus(
            checkInMillis = checkInMillis,
            workedMinutes = workedMinutes,
            rules = rules
        )

        val cleanedNote = notes?.trim()?.takeIf { it.isNotEmpty() }
        val mergedNote = when {
            cleanedNote == null -> existing.notes
            existing.notes.isNullOrBlank() -> cleanedNote
            existing.notes == cleanedNote -> cleanedNote
            else -> "${existing.notes} • $cleanedNote"
        }

        val updated = existing.copy(
            checkOutMillis = timestampMillis,
            workedMinutes = workedMinutes,
            status = finalStatus.name,
            locationLabel = locationLabel ?: existing.locationLabel,
            notes = mergedNote
        )
        attendanceDao.update(updated)
        updated.toDomain()
    }

    /**
     * Allows editing today's completed/active duty or any past date's attendance record
     * (including inserting a corrected record for a past date with no punch) along with an
     * optional duty note. Marks [isEdited] = true and records the exact [editedAtMillis] timestamp.
     */
    override suspend fun editAttendanceRecord(
        date: LocalDate,
        checkInMillis: Long?,
        checkOutMillis: Long?,
        overrideStatus: AttendanceStatus?,
        notes: String?,
        editedAtMillis: Long
    ): Result<AttendanceRecord> = runCatching {
        if (date.isAfter(LocalDate.now())) {
            throw IllegalArgumentException("Cannot edit or log duty for a future date.")
        }
        if (checkInMillis != null && checkOutMillis != null && checkOutMillis <= checkInMillis) {
            throw IllegalArgumentException("Check-out time must be after check-in time.")
        }
        if (checkInMillis == null && checkOutMillis != null) {
            throw IllegalArgumentException("Provide a check-in time when setting a check-out time.")
        }

        val rules = rulesFlow.first()
        val workedMinutes = if (checkInMillis != null && checkOutMillis != null) {
            AttendanceCalculator.calculateWorkedMinutes(
                checkInMillis = checkInMillis,
                checkOutMillis = checkOutMillis,
                breakDurationMinutes = rules.breakDurationMinutes
            )
        } else {
            0L
        }

        val computedStatus = overrideStatus ?: when {
            checkInMillis != null && checkOutMillis != null ->
                AttendanceCalculator.evaluateFinalStatus(checkInMillis, workedMinutes, rules)
            checkInMillis != null -> AttendanceStatus.CHECKED_IN
            else -> AttendanceStatus.ABSENT
        }

        val cleanedNote = notes?.trim()?.takeIf { it.isNotEmpty() }
        val dateIso = date.toString()
        val existing = attendanceDao.getByDate(dateIso)

        if (existing != null) {
            val updated = existing.copy(
                checkInMillis = checkInMillis,
                checkOutMillis = checkOutMillis,
                workedMinutes = workedMinutes,
                status = computedStatus.name,
                notes = cleanedNote,
                isEdited = true,
                editedAtMillis = editedAtMillis,
                editReason = cleanedNote
            )
            attendanceDao.update(updated)
            updated.toDomain()
        } else {
            val created = AttendanceEntity(
                dateIso = dateIso,
                checkInMillis = checkInMillis,
                checkOutMillis = checkOutMillis,
                workedMinutes = workedMinutes,
                status = computedStatus.name,
                locationLabel = "Manual Edit",
                notes = cleanedNote,
                isDemo = false,
                isEdited = true,
                editedAtMillis = editedAtMillis,
                editReason = cleanedNote
            )
            val newId = attendanceDao.insert(created)
            created.copy(id = newId).toDomain()
        }
    }

    override suspend fun applyLeave(
        type: LeaveType,
        startDate: LocalDate,
        endDate: LocalDate,
        reason: String
    ): Result<LeaveRequest> = runCatching {
        val validation = Validators.validateLeaveRequest(startDate, endDate, reason)
        if (!validation.isValid) {
            throw IllegalArgumentException(validation.errorOrNull)
        }
        val entity = LeaveEntity(
            type = type.name,
            startDateIso = startDate.toString(),
            endDateIso = endDate.toString(),
            reason = reason.trim(),
            status = LeaveStatus.PENDING.name,
            appliedAtMillis = System.currentTimeMillis(),
            isDemo = false
        )
        val id = leaveDao.insert(entity)
        entity.copy(id = id).toDomain()
    }

    override suspend fun cancelLeave(leaveId: Long): Result<Unit> = runCatching {
        val leave = leaveDao.getById(leaveId)
            ?: throw IllegalArgumentException("Leave request not found.")
        if (leave.status != LeaveStatus.PENDING.name) {
            throw IllegalStateException("Only pending leave requests can be cancelled.")
        }
        leaveDao.updateStatus(leaveId, LeaveStatus.CANCELLED.name)
    }

    override suspend fun updateProfile(profile: UserProfile): Result<Unit> = runCatching {
        val check = Validators.validateProfile(
            fullName = profile.fullName,
            email = profile.email,
            phone = profile.phone,
            department = profile.department,
            designation = profile.designation
        )
        if (!check.isValid) {
            throw IllegalArgumentException(check.errorOrNull)
        }
        preferencesManager.saveProfile(profile)
    }

    override suspend fun updateAttendanceRules(rules: AttendanceRules): Result<Unit> = runCatching {
        val check = Validators.validateAttendanceRules(rules)
        if (!check.isValid) {
            throw IllegalArgumentException(check.errorOrNull)
        }
        preferencesManager.saveAttendanceRules(rules)
    }

    override suspend fun setThemeMode(mode: ThemeMode) = preferencesManager.setThemeMode(mode)

    override suspend fun setNotificationsEnabled(enabled: Boolean) =
        preferencesManager.setNotificationsEnabled(enabled)

    override suspend fun setDailyReminderEnabled(enabled: Boolean) =
        preferencesManager.setDailyReminderEnabled(enabled)

    override suspend fun setBiometricLockEnabled(enabled: Boolean) =
        preferencesManager.setBiometricLockEnabled(enabled)

    override suspend fun setDemoModeEnabled(enabled: Boolean) {
        preferencesManager.setDemoModeEnabled(enabled)
        if (enabled) {
            val rules = rulesFlow.first()
            attendanceDao.insertAllIgnore(DemoDataSeeder.generateSampleAttendance(rules))
            leaveDao.deleteDemoLeaves()
            leaveDao.insertAll(DemoDataSeeder.generateSampleLeaves())
        } else {
            attendanceDao.deleteDemoRecords()
            leaveDao.deleteDemoLeaves()
        }
    }
}
