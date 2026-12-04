package com.nexus.attendance.data.repository

import android.app.Activity
import android.content.Context
import com.nexus.attendance.core.util.BackupManager
import com.nexus.attendance.core.util.BackupSnapshot
import com.nexus.attendance.core.util.BrevoEmailService
import java.io.File
import java.time.ZoneId
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.core.util.NotificationHelper
import com.nexus.attendance.core.util.ShiftReminderScheduler
import com.nexus.attendance.widget.NexusPunchWidgetProvider
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.nexus.attendance.data.local.DemoDataSeeder
import com.nexus.attendance.data.local.datastore.PreferencesManager
import com.nexus.attendance.data.local.db.AttendanceDao
import com.nexus.attendance.data.local.db.AttendanceEntity
import com.nexus.attendance.data.local.db.LeaveDao
import com.nexus.attendance.data.local.db.LeaveEntity
import com.nexus.attendance.data.local.db.UserDao
import com.nexus.attendance.data.local.db.SalaryTransactionDao
import com.nexus.attendance.data.local.db.SalaryTransactionEntity
import com.nexus.attendance.data.local.db.UserEntity
import com.nexus.attendance.data.remote.FirebaseCloudManager
import com.nexus.attendance.domain.logic.AttendanceCalculator
import com.nexus.attendance.domain.logic.Validators
import com.nexus.attendance.domain.model.AppPreferences
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.EmailAlertSettings
import com.nexus.attendance.domain.model.LeaveRequest
import com.nexus.attendance.domain.model.LeaveStatus
import com.nexus.attendance.domain.model.LeaveType
import com.nexus.attendance.domain.model.SalaryRules
import com.nexus.attendance.domain.model.SalaryTransaction
import com.nexus.attendance.domain.model.TransactionType
import com.nexus.attendance.domain.model.ThemeMode
import com.nexus.attendance.domain.model.UserProfile
import com.nexus.attendance.domain.repository.NexusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class NexusRepositoryImpl(
    private val appContext: Context,
    private val userDao: UserDao,
    private val attendanceDao: AttendanceDao,
    private val leaveDao: LeaveDao,
    private val salaryTransactionDao: SalaryTransactionDao,
    private val preferencesManager: PreferencesManager,
    private val firebaseCloudManager: FirebaseCloudManager,
    private val brevoEmailService: BrevoEmailService
) : NexusRepository {

    override val preferencesFlow: Flow<AppPreferences> = preferencesManager.preferencesFlow
    override val rulesFlow: Flow<AttendanceRules> = preferencesManager.rulesFlow
    override val salaryRulesFlow: Flow<SalaryRules> = preferencesManager.salaryRulesFlow
    val emailAlertSettingsFlow: Flow<EmailAlertSettings> = preferencesManager.emailAlertSettingsFlow
    override val profileFlow: Flow<UserProfile> = preferencesManager.profileFlow

    override val allAttendanceFlow: Flow<List<AttendanceRecord>> =
        attendanceDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override val allLeavesFlow: Flow<List<LeaveRequest>> =
        leaveDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override val allTransactionsFlow: Flow<List<SalaryTransaction>> =
        salaryTransactionDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeTodayAttendance(today: LocalDate): Flow<AttendanceRecord?> =
        attendanceDao.observeByDate(today.toString()).map { it?.toDomain() }

    fun isFirebaseSignedIn(): Boolean = firebaseCloudManager.isSignedIn()

    fun firebaseUserSummary(): String? {
        val u = firebaseCloudManager.currentUser ?: return null
        return u.email?.takeIf { it.isNotBlank() }
            ?: u.phoneNumber?.takeIf { it.isNotBlank() }
            ?: u.displayName?.takeIf { it.isNotBlank() }
            ?: u.uid.take(8)
    }

    override suspend fun hasRegisteredAccount(): Boolean =
        firebaseCloudManager.isSignedIn() || userDao.countUsers() > 0

    override suspend fun registerAccount(
        fullName: String,
        identifier: String,
        password: String,
        rememberMe: Boolean
    ): Result<UserProfile> = runCatching {
        val nameCheck = Validators.validateFullName(fullName)
        if (!nameCheck.isValid) throw IllegalArgumentException(nameCheck.errorOrNull)
        val idCheck = Validators.validateLoginIdentifier(identifier)
        if (!idCheck.isValid) throw IllegalArgumentException(idCheck.errorOrNull)
        val pwCheck = Validators.validatePassword(password)
        if (!pwCheck.isValid) throw IllegalArgumentException(pwCheck.errorOrNull)

        val normalized = Validators.normalizeIdentifier(identifier)
        val isEmail = normalized.contains("@")
        val isPhone = Validators.isPhoneNumber(normalized)

        // If registering with Gmail/Email, create real Firebase Auth account
        if (isEmail) {
            firebaseCloudManager.registerWithEmail(fullName.trim(), normalized, password)
                .getOrElse { throw it }
        } else if (userDao.findByIdentifier(normalized) != null) {
            throw IllegalStateException("An account with this Phone/ID already exists. Please Sign In.")
        }

        val empId = if (!isEmail && !isPhone) {
            identifier.trim().uppercase()
        } else {
            "NX-${(normalized.hashCode() and 0xFFF).toString().padStart(3, '0')}"
        }

        val hash = preferencesManager.hashPassword(normalized, password)
        if (userDao.findByIdentifier(normalized) == null) {
            userDao.insert(
                UserEntity(
                    identifier = normalized,
                    fullName = fullName.trim(),
                    email = if (isEmail) normalized else "",
                    phone = if (isPhone) normalized else "",
                    employeeId = empId,
                    passwordHash = hash
                )
            )
        } else {
            userDao.updatePassword(normalized, hash)
        }

        val profile = preferencesManager.setSessionActive(
            identifier = identifier.trim(),
            fullName = fullName.trim(),
            email = if (isEmail) normalized else "",
            phone = if (isPhone) normalized else "",
            employeeId = empId,
            rememberMe = rememberMe
        )
        if (firebaseCloudManager.isSignedIn()) {
            syncAllToCloud()
        }
        profile
    }

    override suspend fun login(
        identifier: String,
        password: String,
        rememberMe: Boolean
    ): Result<UserProfile> = runCatching {
        val idCheck = Validators.validateLoginIdentifier(identifier)
        if (!idCheck.isValid) throw IllegalArgumentException(idCheck.errorOrNull)
        val pwCheck = Validators.validatePassword(password)
        if (!pwCheck.isValid) throw IllegalArgumentException(pwCheck.errorOrNull)

        val normalized = Validators.normalizeIdentifier(identifier)
        val isEmail = normalized.contains("@")

        // 1. Try Firebase Auth for Gmail/Email accounts
        if (isEmail) {
            val fbResult = firebaseCloudManager.signInWithEmail(normalized, password)
            if (fbResult.isSuccess) {
                val fbUser = fbResult.getOrThrow()
                return@runCatching activateFirebaseSession(fbUser, rememberMe)
            } else {
                // If local user exists with matching hash (offline fallback), allow offline sign-in
                val localUser = userDao.findByIdentifier(normalized)
                val expectedHash = preferencesManager.hashPassword(normalized, password)
                if (localUser != null && localUser.passwordHash == expectedHash) {
                    return@runCatching preferencesManager.setSessionActive(
                        identifier = identifier.trim(),
                        fullName = localUser.fullName,
                        email = localUser.email,
                        phone = localUser.phone,
                        employeeId = localUser.employeeId,
                        rememberMe = rememberMe
                    )
                }
                throw fbResult.exceptionOrNull()
                    ?: IllegalArgumentException("Sign in failed. Check your email and password.")
            }
        }

        // 2. Local Room strict verification for Phone/Employee ID
        val user = userDao.findByIdentifier(normalized)
            ?: throw IllegalArgumentException("No account found for \"$identifier\". Tap Create Account to register first.")

        val expectedHash = preferencesManager.hashPassword(normalized, password)
        if (user.passwordHash != expectedHash) {
            throw IllegalArgumentException("Incorrect password. Please try again.")
        }

        preferencesManager.setSessionActive(
            identifier = identifier.trim(),
            fullName = user.fullName,
            email = user.email,
            phone = user.phone,
            employeeId = user.employeeId,
            rememberMe = rememberMe
        )
    }

    suspend fun signInWithGoogle(activity: Activity, rememberMe: Boolean = true): Result<UserProfile> = runCatching {
        val fbUser = firebaseCloudManager.signInWithGoogle(activity).getOrThrow()
        activateFirebaseSession(fbUser, rememberMe)
    }

    fun sendPhoneOtp(
        activity: Activity,
        phoneNumber: String,
        onCodeSent: (verificationId: String) -> Unit,
        onAutoVerified: (PhoneAuthCredential) -> Unit,
        onError: (String) -> Unit
    ) {
        firebaseCloudManager.sendPhoneOtp(activity, phoneNumber, onCodeSent, onAutoVerified, onError)
    }

    suspend fun verifyPhoneOtp(
        verificationId: String,
        smsCode: String,
        rememberMe: Boolean = true
    ): Result<UserProfile> = runCatching {
        val fbUser = firebaseCloudManager.verifyPhoneOtp(verificationId, smsCode).getOrThrow()
        activateFirebaseSession(fbUser, rememberMe)
    }

    suspend fun signInWithPhoneCredential(
        credential: PhoneAuthCredential,
        rememberMe: Boolean = true
    ): Result<UserProfile> = runCatching {
        val fbUser = firebaseCloudManager.signInWithPhoneCredential(credential).getOrThrow()
        activateFirebaseSession(fbUser, rememberMe)
    }

    private suspend fun activateFirebaseSession(
        fbUser: FirebaseUser,
        rememberMe: Boolean
    ): UserProfile {
        val email = fbUser.email.orEmpty()
        val phone = fbUser.phoneNumber.orEmpty()
        val identifier = email.ifBlank { phone.ifBlank { fbUser.uid } }
        val displayName = fbUser.displayName?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").takeIf { it.isNotBlank() }
            ?: "NEXUS Member"
        val empId = "NX-${(fbUser.uid.hashCode() and 0xFFF).toString().padStart(3, '0')}"
        val rawPhoto = fbUser.photoUrl?.toString().orEmpty()
        val highResPhoto = rawPhoto.replace("=s96-c", "=s256-c")

        val profile = preferencesManager.setSessionActive(
            identifier = identifier,
            fullName = displayName,
            email = email,
            phone = phone,
            employeeId = empId,
            photoUrl = highResPhoto,
            rememberMe = rememberMe
        )
        // Bidirectional cloud sync: restore cloud records first, then push any unsynced local records
        syncBidirectional()
        return profileFlow.first().takeIf { it.fullName.isNotBlank() } ?: profile
    }

    suspend fun syncBidirectional(): Result<Int> = runCatching {
        if (!firebaseCloudManager.isSignedIn()) {
            throw IllegalStateException("Sign in with Gmail, Google, or Phone OTP to sync with Firebase Cloud.")
        }
        val snapshot = firebaseCloudManager.pullAllUserData().getOrThrow()

        // Merge cloud attendance into Room (only insert missing or newer edited records)
        for (cloudRec in snapshot.attendance) {
            val local = attendanceDao.getByDate(cloudRec.date.toString())
            if (local == null) {
                attendanceDao.insert(AttendanceEntity.fromDomain(cloudRec))
            } else {
                val cloudEditTime = cloudRec.editedAtMillis ?: 0L
                val localEditTime = local.editedAtMillis ?: 0L
                val cloudCompletedWhileLocalOpen = local.checkOutMillis == null && cloudRec.checkOutMillis != null
                if (cloudEditTime > localEditTime || (cloudCompletedWhileLocalOpen && localEditTime == 0L)) {
                    attendanceDao.update(AttendanceEntity.fromDomain(cloudRec.copy(id = local.id)))
                }
            }
        }

        snapshot.profile?.let { cloudProfile ->
            if (cloudProfile.fullName.isNotBlank()) {
                preferencesManager.saveProfile(cloudProfile)
            }
        }
        snapshot.rules?.let { cloudRules ->
            preferencesManager.saveAttendanceRules(cloudRules)
        }
        snapshot.salaryRules?.let { cloudSalary ->
            preferencesManager.saveSalaryRules(cloudSalary)
        }

        // Push all local non-demo records up to Firestore
        syncAllToCloud()
    }

    private suspend fun syncAllToCloud(): Int {
        if (!firebaseCloudManager.isSignedIn()) return 0
        val localRecords = allAttendanceFlow.first().filterNot { it.isDemo }
        localRecords.forEach { firebaseCloudManager.pushAttendanceRecord(it) }
        val localLeaves = allLeavesFlow.first().filterNot { it.isDemo }
        localLeaves.forEach { firebaseCloudManager.pushLeaveRequest(it) }
        firebaseCloudManager.pushProfile(profileFlow.first())
        firebaseCloudManager.pushRules(rulesFlow.first())
        firebaseCloudManager.pushSalaryRules(salaryRulesFlow.first())
        allTransactionsFlow.first().forEach { firebaseCloudManager.pushSalaryTransaction(it) }
        return localRecords.size
    }

    suspend fun resetPassword(identifier: String, newPassword: String): Result<Unit> = runCatching {
        val idCheck = Validators.validateLoginIdentifier(identifier)
        if (!idCheck.isValid) throw IllegalArgumentException(idCheck.errorOrNull)
        val normalized = Validators.normalizeIdentifier(identifier)

        if (normalized.contains("@")) {
            firebaseCloudManager.sendPasswordResetEmail(normalized).getOrThrow()
            return@runCatching
        }

        val pwCheck = Validators.validatePassword(newPassword)
        if (!pwCheck.isValid) throw IllegalArgumentException(pwCheck.errorOrNull)

        userDao.findByIdentifier(normalized)
            ?: throw IllegalArgumentException("No registered account found for \"$identifier\".")
        val newHash = preferencesManager.hashPassword(normalized, newPassword)
        userDao.updatePassword(normalized, newHash)
    }

    override suspend fun logout() {
        firebaseCloudManager.signOut()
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
        val saved = entity.copy(id = newId).toDomain()
        firebaseCloudManager.pushAttendanceRecord(saved)
        NexusPunchWidgetProvider.requestRefresh(appContext)
        NotificationHelper(appContext).showOngoingPunchInNotification(
            DateTimeUtils.formatEpochTime(saved.checkInMillis)
        )
        ShiftReminderScheduler.scheduleActiveDutyFollowUps(appContext, rulesFlow.first())
        runCatching {
            val emailSettings = emailAlertSettingsFlow.first()
            if (emailSettings.enabled) {
                brevoEmailService.sendPunchAlert(emailSettings, profileFlow.first(), saved, isCheckIn = true)
            }
        }
        saved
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
        val saved = updated.toDomain()
        firebaseCloudManager.pushAttendanceRecord(saved)
        NexusPunchWidgetProvider.requestRefresh(appContext)
        NotificationHelper(appContext).cancelOngoingPunchInNotification()
        ShiftReminderScheduler.cancelActiveDutyFollowUps(appContext)
        runCatching {
            val emailSettings = emailAlertSettingsFlow.first()
            if (emailSettings.enabled) {
                brevoEmailService.sendPunchAlert(emailSettings, profileFlow.first(), saved, isCheckIn = false)
            }
        }
        saved
    }

    override suspend fun editAttendanceRecord(
        date: LocalDate,
        checkInMillis: Long?,
        checkOutMillis: Long?,
        overrideStatus: AttendanceStatus?,
        notes: String?,
        siteName: String?,
        customDailyPay: Double?,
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
        val cleanedSite = siteName?.trim()?.takeIf { it.isNotEmpty() }
        val validCustomPay = customDailyPay?.takeIf { it > 0.0 }
        val dateIso = date.toString()
        val existing = attendanceDao.getByDate(dateIso)

        val saved = if (existing != null) {
            val updated = existing.copy(
                checkInMillis = checkInMillis,
                checkOutMillis = checkOutMillis,
                workedMinutes = workedMinutes,
                status = computedStatus.name,
                notes = cleanedNote,
                isEdited = true,
                editedAtMillis = editedAtMillis,
                editReason = cleanedNote,
                siteName = cleanedSite,
                customDailyPay = validCustomPay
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
                locationLabel = cleanedSite ?: "Manual Edit",
                notes = cleanedNote,
                isDemo = false,
                isEdited = true,
                editedAtMillis = editedAtMillis,
                editReason = cleanedNote,
                siteName = cleanedSite,
                customDailyPay = validCustomPay
            )
            val newId = attendanceDao.insert(created)
            created.copy(id = newId).toDomain()
        }
        firebaseCloudManager.pushAttendanceRecord(saved)
        NexusPunchWidgetProvider.requestRefresh(appContext)
        saved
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
        val saved = entity.copy(id = id).toDomain()
        firebaseCloudManager.pushLeaveRequest(saved)
        saved
    }

    override suspend fun cancelLeave(leaveId: Long): Result<Unit> = runCatching {
        val leave = leaveDao.getById(leaveId)
            ?: throw IllegalArgumentException("Leave request not found.")
        if (leave.status != LeaveStatus.PENDING.name) {
            throw IllegalStateException("Only pending leave requests can be cancelled.")
        }
        leaveDao.updateStatus(leaveId, LeaveStatus.CANCELLED.name)
        firebaseCloudManager.pushLeaveRequest(leave.copy(status = LeaveStatus.CANCELLED.name).toDomain())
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
        firebaseCloudManager.pushProfile(profile)
    }

    override suspend fun addSalaryTransaction(
        type: TransactionType,
        amount: Double,
        note: String,
        date: LocalDate
    ): Result<SalaryTransaction> = runCatching {
        if (amount <= 0.0) throw IllegalArgumentException("Amount must be greater than zero.")
        val entity = SalaryTransactionEntity(
            dateIso = date.toString(),
            type = type.name,
            amount = amount,
            note = note.trim().ifBlank { type.label }
        )
        val id = salaryTransactionDao.insert(entity)
        val saved = entity.copy(id = id).toDomain()
        firebaseCloudManager.pushSalaryTransaction(saved)
        saved
    }

    override suspend fun deleteSalaryTransaction(id: Long): Result<Unit> = runCatching {
        salaryTransactionDao.deleteById(id)
    }

    override suspend fun updateAttendanceRules(rules: AttendanceRules): Result<Unit> = runCatching {
        val check = Validators.validateAttendanceRules(rules)
        if (!check.isValid) {
            throw IllegalArgumentException(check.errorOrNull)
        }
        preferencesManager.saveAttendanceRules(rules)
        firebaseCloudManager.pushRules(rules)
        val prefs = preferencesFlow.first()
        ShiftReminderScheduler.syncReminders(appContext, prefs.dailyReminderEnabled, rules)
    }

    override suspend fun updateSalaryRules(rules: SalaryRules): Result<Unit> = runCatching {
        if (rules.monthlySalary <= 0.0) throw IllegalArgumentException("Monthly salary must be greater than zero.")
        if (rules.standardDutyHoursPerDay !in 1..24) throw IllegalArgumentException("Daily duty hours must be between 1 and 24.")
        preferencesManager.saveSalaryRules(rules)
        firebaseCloudManager.pushSalaryRules(rules)
    }

    suspend fun saveEmailAlertSettings(settings: EmailAlertSettings) {
        preferencesManager.saveEmailAlertSettings(settings)
    }

    suspend fun sendTestBrevoEmail(settings: EmailAlertSettings): Result<Unit> {
        preferencesManager.saveEmailAlertSettings(settings)
        return brevoEmailService.sendTestEmail(settings, profileFlow.first())
    }

    override suspend fun setThemeMode(mode: ThemeMode) = preferencesManager.setThemeMode(mode)

    override suspend fun setNotificationsEnabled(enabled: Boolean) =
        preferencesManager.setNotificationsEnabled(enabled)

    override suspend fun setDailyReminderEnabled(enabled: Boolean) {
        preferencesManager.setDailyReminderEnabled(enabled)
        ShiftReminderScheduler.syncReminders(appContext, enabled, rulesFlow.first())
    }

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

    suspend fun bulkFillAttendance(
        startDate: LocalDate,
        endDate: LocalDate,
        status: AttendanceStatus,
        siteName: String?,
        notes: String?,
        skipWeeklyOffs: Boolean,
        skipExisting: Boolean
    ): Result<Int> = runCatching {
        val today = LocalDate.now()
        val effectiveEnd = if (endDate.isAfter(today)) today else endDate
        if (startDate.isAfter(effectiveEnd)) {
            throw IllegalArgumentException("Start date cannot be after end date or in the future.")
        }
        val rules = rulesFlow.first()
        val zone = ZoneId.systemDefault()
        val cleanSite = siteName?.trim()?.ifBlank { null }
        val cleanNotes = notes?.trim()?.ifBlank { null }
        val nowMillis = System.currentTimeMillis()

        var filledCount = 0
        var cursor = startDate
        while (!cursor.isAfter(effectiveEnd)) {
            val isWeeklyOff = cursor.dayOfWeek in rules.weeklyOffDays
            val existing = attendanceDao.getByDate(cursor.toString())
            val shouldSkip = (skipWeeklyOffs && isWeeklyOff) || (skipExisting && existing != null && !existing.isDemo)
            if (!shouldSkip) {
                val (inMillis, outMillis, workedMin) = when (status) {
                    AttendanceStatus.PRESENT, AttendanceStatus.LATE -> {
                        val inMs = cursor.atTime(rules.officeStartTime).atZone(zone).toInstant().toEpochMilli()
                        val outMs = cursor.atTime(rules.officeEndTime).atZone(zone).toInstant().toEpochMilli()
                        val rawMins = ((outMs - inMs) / 60_000L).coerceAtLeast(0L)
                        val netMins = if (rawMins > rules.breakDurationMinutes) rawMins - rules.breakDurationMinutes else rawMins
                        Triple(inMs, outMs, netMins)
                    }
                    AttendanceStatus.HALF_DAY -> {
                        val inMs = cursor.atTime(rules.officeStartTime).atZone(zone).toInstant().toEpochMilli()
                        val halfMins = rules.halfDayMinutes.toLong().coerceAtLeast(240L)
                        val outMs = inMs + halfMins * 60_000L
                        Triple(inMs, outMs, halfMins)
                    }
                    else -> Triple(null, null, 0L)
                }

                val record = AttendanceRecord(
                    id = existing?.id ?: 0L,
                    date = cursor,
                    checkInMillis = inMillis,
                    checkOutMillis = outMillis,
                    workedMinutes = workedMin,
                    status = status,
                    locationLabel = cleanSite ?: existing?.locationLabel,
                    notes = cleanNotes ?: existing?.notes,
                    isDemo = false,
                    isEdited = true,
                    editedAtMillis = nowMillis,
                    editReason = "Bulk Fill",
                    siteName = cleanSite ?: existing?.siteName,
                    customDailyPay = existing?.customDailyPay
                )
                if (existing == null) {
                    attendanceDao.insert(AttendanceEntity.fromDomain(record))
                } else {
                    attendanceDao.update(AttendanceEntity.fromDomain(record))
                }
                firebaseCloudManager.pushAttendanceRecord(record)
                filledCount++
            }
            cursor = cursor.plusDays(1)
        }
        filledCount
    }

    suspend fun exportBackupJson(backupManager: BackupManager): Result<File> =
        backupManager.exportToJsonFile(
            profile = profileFlow.first(),
            rules = rulesFlow.first(),
            salaryRules = salaryRulesFlow.first(),
            attendance = allAttendanceFlow.first(),
            transactions = allTransactionsFlow.first(),
            leaves = allLeavesFlow.first()
        )

    suspend fun restoreBackupSnapshot(snapshot: BackupSnapshot): Result<String> = runCatching {
        var attRestored = 0
        for (rec in snapshot.attendance) {
            val local = attendanceDao.getByDate(rec.date.toString())
            if (local == null || local.isDemo) {
                attendanceDao.insert(AttendanceEntity.fromDomain(rec.copy(id = 0L, isDemo = false)))
                attRestored++
            } else {
                val backupEdit = rec.editedAtMillis ?: 0L
                val localEdit = local.editedAtMillis ?: 0L
                if (backupEdit > localEdit) {
                    attendanceDao.update(AttendanceEntity.fromDomain(rec.copy(id = local.id, isDemo = false)))
                    attRestored++
                }
            }
        }

        val existingTxns = allTransactionsFlow.first()
        var txnRestored = 0
        for (txn in snapshot.transactions) {
            val duplicate = existingTxns.any {
                it.date == txn.date && it.type == txn.type && it.amount == txn.amount && it.note == txn.note
            }
            if (!duplicate) {
                salaryTransactionDao.insert(SalaryTransactionEntity.fromDomain(txn.copy(id = 0L)))
                txnRestored++
            }
        }

        val existingLeaves = allLeavesFlow.first().filterNot { it.isDemo }
        var leaveRestored = 0
        for (leave in snapshot.leaves) {
            val duplicate = existingLeaves.any {
                it.startDate == leave.startDate && it.endDate == leave.endDate && it.type == leave.type
            }
            if (!duplicate) {
                leaveDao.insert(LeaveEntity.fromDomain(leave.copy(id = 0L, isDemo = false)))
                leaveRestored++
            }
        }

        snapshot.profile?.takeIf { it.fullName.isNotBlank() }?.let { preferencesManager.saveProfile(it) }
        snapshot.rules?.let { preferencesManager.saveAttendanceRules(it) }
        snapshot.salaryRules?.let { preferencesManager.saveSalaryRules(it) }

        if (firebaseCloudManager.isSignedIn()) {
            runCatching { syncAllToCloud() }
        }

        "Restored $attRestored duty logs, $txnRestored advance/kharcha entries & $leaveRestored leaves."
    }
}
