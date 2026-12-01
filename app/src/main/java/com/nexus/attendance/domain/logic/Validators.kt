package com.nexus.attendance.domain.logic

import com.nexus.attendance.domain.model.AttendanceRules
import java.time.LocalDate

sealed class ValidationResult {
    data object Valid : ValidationResult()
    data class Invalid(val message: String) : ValidationResult()

    val isValid: Boolean get() = this is Valid
    val errorOrNull: String? get() = (this as? Invalid)?.message
}

object Validators {

    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val phoneDigitsRegex = Regex("^[+]?[0-9]{10,15}$")
    private val employeeIdRegex = Regex("^[A-Za-z0-9_-]{3,20}$")
    private val phoneRegex = Regex("^[+0-9 ()-]{7,18}$")

    fun normalizeIdentifier(input: String): String {
        val trimmed = input.trim()
        val strippedPhone = trimmed.replace(Regex("[\\s()-]"), "")
        return if (phoneDigitsRegex.matches(strippedPhone)) {
            strippedPhone
        } else {
            trimmed.lowercase()
        }
    }

    fun isPhoneNumber(input: String): Boolean {
        val stripped = input.trim().replace(Regex("[\\s()-]"), "")
        return phoneDigitsRegex.matches(stripped)
    }

    fun validateLoginIdentifier(input: String): ValidationResult {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid("Enter your Phone Number, Gmail/Email, or Employee ID.")
        }
        if (trimmed.contains("@")) {
            return if (emailRegex.matches(trimmed)) {
                ValidationResult.Valid
            } else {
                ValidationResult.Invalid("Enter a valid Gmail / email address.")
            }
        }
        if (isPhoneNumber(trimmed)) {
            return ValidationResult.Valid
        }
        return if (employeeIdRegex.matches(trimmed)) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Enter a valid 10-digit Phone, Email, or Employee ID (3–20 chars).")
        }
    }

    fun validateFullName(name: String): ValidationResult {
        return if (name.trim().length < 2) {
            ValidationResult.Invalid("Enter your full name (at least 2 characters).")
        } else {
            ValidationResult.Valid
        }
    }

    fun validatePassword(password: String): ValidationResult {
        if (password.isBlank()) {
            return ValidationResult.Invalid("Password is required.")
        }
        if (password.length < 6) {
            return ValidationResult.Invalid("Password must be at least 6 characters.")
        }
        return ValidationResult.Valid
    }

    fun validateLeaveRequest(
        startDate: LocalDate?,
        endDate: LocalDate?,
        reason: String
    ): ValidationResult {
        if (startDate == null || endDate == null) {
            return ValidationResult.Invalid("Select both start and end dates.")
        }
        if (endDate.isBefore(startDate)) {
            return ValidationResult.Invalid("End date cannot be earlier than start date.")
        }
        if (reason.trim().length < 5) {
            return ValidationResult.Invalid("Provide a brief reason (at least 5 characters).")
        }
        return ValidationResult.Valid
    }

    fun validateProfile(
        fullName: String,
        email: String,
        phone: String,
        department: String,
        designation: String
    ): ValidationResult {
        if (fullName.trim().length < 2) {
            return ValidationResult.Invalid("Full name must be at least 2 characters.")
        }
        if (email.trim().isNotEmpty() && !emailRegex.matches(email.trim())) {
            return ValidationResult.Invalid("Enter a valid email address.")
        }
        if (phone.trim().isNotEmpty() && !phoneRegex.matches(phone.trim())) {
            return ValidationResult.Invalid("Enter a valid contact number.")
        }
        if (department.trim().isEmpty()) {
            return ValidationResult.Invalid("Department cannot be empty.")
        }
        if (designation.trim().isEmpty()) {
            return ValidationResult.Invalid("Designation cannot be empty.")
        }
        return ValidationResult.Valid
    }

    fun validateAttendanceRules(rules: AttendanceRules): ValidationResult {
        if (rules.officeStartHour !in 0..23 || rules.officeStartMinute !in 0..59) {
            return ValidationResult.Invalid("Invalid office start time.")
        }
        if (rules.officeEndHour !in 0..23 || rules.officeEndMinute !in 0..59) {
            return ValidationResult.Invalid("Invalid office closing time.")
        }
        if (!rules.officeEndTime.isAfter(rules.officeStartTime)) {
            return ValidationResult.Invalid("Closing time must be after start time.")
        }
        if (rules.minWorkingMinutes < 60 || rules.minWorkingMinutes > 960) {
            return ValidationResult.Invalid("Minimum working hours must be between 1 and 16 hours.")
        }
        if (rules.halfDayMinutes < 30 || rules.halfDayMinutes >= rules.minWorkingMinutes) {
            return ValidationResult.Invalid("Half-day threshold must be less than minimum working hours.")
        }
        if (rules.breakDurationMinutes < 0 || rules.breakDurationMinutes > 180) {
            return ValidationResult.Invalid("Break duration must be between 0 and 180 minutes.")
        }
        if (rules.gracePeriodMinutes < 0 || rules.gracePeriodMinutes > 120) {
            return ValidationResult.Invalid("Grace period must be between 0 and 120 minutes.")
        }
        if (rules.lateThresholdMinutes < 0 || rules.lateThresholdMinutes > 180) {
            return ValidationResult.Invalid("Late threshold must be between 0 and 180 minutes.")
        }
        return ValidationResult.Valid
    }
}
