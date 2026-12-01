package com.nexus.attendance.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nexus.attendance.domain.model.AppPreferences
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.ThemeMode
import com.nexus.attendance.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.time.DayOfWeek

private val Context.nexusDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexus_preferences")

class PreferencesManager(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val REMEMBER_ME = booleanPreferencesKey("remember_me")
        val REMEMBERED_IDENTIFIER = stringPreferencesKey("remembered_identifier")
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val DEMO_MODE_ENABLED = booleanPreferencesKey("demo_mode_enabled")

        // Local auth hash (no hardcoded credentials)
        val AUTH_IDENTIFIER = stringPreferencesKey("auth_identifier")
        val AUTH_PASSWORD_HASH = stringPreferencesKey("auth_password_hash")

        // User Profile
        val PROFILE_EMP_ID = stringPreferencesKey("profile_emp_id")
        val PROFILE_FULL_NAME = stringPreferencesKey("profile_full_name")
        val PROFILE_EMAIL = stringPreferencesKey("profile_email")
        val PROFILE_DEPARTMENT = stringPreferencesKey("profile_department")
        val PROFILE_DESIGNATION = stringPreferencesKey("profile_designation")
        val PROFILE_PHONE = stringPreferencesKey("profile_phone")
        val PROFILE_LOCATION = stringPreferencesKey("profile_location")

        // Configurable Attendance Rules
        val RULE_START_HOUR = intPreferencesKey("rule_start_hour")
        val RULE_START_MIN = intPreferencesKey("rule_start_min")
        val RULE_END_HOUR = intPreferencesKey("rule_end_hour")
        val RULE_END_MIN = intPreferencesKey("rule_end_min")
        val RULE_LATE_THRESHOLD = intPreferencesKey("rule_late_threshold")
        val RULE_GRACE_PERIOD = intPreferencesKey("rule_grace_period")
        val RULE_MIN_WORKING_MINS = intPreferencesKey("rule_min_working_mins")
        val RULE_HALF_DAY_MINS = intPreferencesKey("rule_half_day_mins")
        val RULE_BREAK_MINS = intPreferencesKey("rule_break_mins")
        val RULE_WEEKLY_OFFS = stringSetPreferencesKey("rule_weekly_offs")
        val RULE_REQUIRE_GPS = booleanPreferencesKey("rule_require_gps")
    }

    val preferencesFlow: Flow<AppPreferences> = context.nexusDataStore.data.map { prefs ->
        AppPreferences(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            dailyReminderEnabled = prefs[Keys.DAILY_REMINDER_ENABLED] ?: true,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
            rememberMe = prefs[Keys.REMEMBER_ME] ?: false,
            rememberedIdentifier = prefs[Keys.REMEMBERED_IDENTIFIER] ?: "",
            isLoggedIn = prefs[Keys.IS_LOGGED_IN] ?: false,
            demoModeEnabled = prefs[Keys.DEMO_MODE_ENABLED] ?: false
        )
    }

    val rulesFlow: Flow<AttendanceRules> = context.nexusDataStore.data.map { prefs ->
        val offSet = prefs[Keys.RULE_WEEKLY_OFFS]
            ?.mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }
            ?.toSet()
            ?: setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

        AttendanceRules(
            officeStartHour = prefs[Keys.RULE_START_HOUR] ?: 9,
            officeStartMinute = prefs[Keys.RULE_START_MIN] ?: 30,
            officeEndHour = prefs[Keys.RULE_END_HOUR] ?: 18,
            officeEndMinute = prefs[Keys.RULE_END_MIN] ?: 30,
            lateThresholdMinutes = prefs[Keys.RULE_LATE_THRESHOLD] ?: 15,
            gracePeriodMinutes = prefs[Keys.RULE_GRACE_PERIOD] ?: 10,
            minWorkingMinutes = prefs[Keys.RULE_MIN_WORKING_MINS] ?: 480,
            halfDayMinutes = prefs[Keys.RULE_HALF_DAY_MINS] ?: 240,
            breakDurationMinutes = prefs[Keys.RULE_BREAK_MINS] ?: 60,
            weeklyOffDays = offSet,
            requireGpsVerification = prefs[Keys.RULE_REQUIRE_GPS] ?: false
        )
    }

    val profileFlow: Flow<UserProfile> = context.nexusDataStore.data.map { prefs ->
        UserProfile(
            employeeId = prefs[Keys.PROFILE_EMP_ID] ?: "",
            fullName = prefs[Keys.PROFILE_FULL_NAME] ?: "",
            email = prefs[Keys.PROFILE_EMAIL] ?: "",
            department = prefs[Keys.PROFILE_DEPARTMENT] ?: "",
            designation = prefs[Keys.PROFILE_DESIGNATION] ?: "",
            phone = prefs[Keys.PROFILE_PHONE] ?: "",
            officeLocation = prefs[Keys.PROFILE_LOCATION] ?: "",
            isDemo = prefs[Keys.DEMO_MODE_ENABLED] ?: false
        )
    }

    suspend fun verifyOrRegisterLocalAccount(
        identifier: String,
        password: String,
        rememberMe: Boolean
    ): Result<UserProfile> {
        val normalizedId = identifier.trim()
        val passwordHash = sha256("$normalizedId::$password")
        val currentPrefs = context.nexusDataStore.data.first()
        val existingId = currentPrefs[Keys.AUTH_IDENTIFIER]
        val existingHash = currentPrefs[Keys.AUTH_PASSWORD_HASH]

        if (!existingId.isNullOrBlank() &&
            existingId.equals(normalizedId, ignoreCase = true) &&
            !existingHash.isNullOrBlank() &&
            existingHash != passwordHash
        ) {
            return Result.failure(IllegalArgumentException("Incorrect password for $normalizedId."))
        }

        val isEmail = normalizedId.contains("@")
        val derivedName = if (isEmail) {
            normalizedId.substringBefore("@")
                .split(".", "_", "-")
                .filter { it.isNotBlank() }
                .joinToString(" ") { part ->
                    part.replaceFirstChar { it.uppercaseChar() }
                }
        } else {
            "Employee ${normalizedId.uppercase()}"
        }

        context.nexusDataStore.edit { prefs ->
            prefs[Keys.AUTH_IDENTIFIER] = normalizedId
            prefs[Keys.AUTH_PASSWORD_HASH] = passwordHash
            prefs[Keys.IS_LOGGED_IN] = true
            prefs[Keys.REMEMBER_ME] = rememberMe
            prefs[Keys.REMEMBERED_IDENTIFIER] = if (rememberMe) normalizedId else ""

            if (prefs[Keys.PROFILE_FULL_NAME].isNullOrBlank()) {
                prefs[Keys.PROFILE_FULL_NAME] = derivedName
            }
            if (prefs[Keys.PROFILE_EMP_ID].isNullOrBlank()) {
                prefs[Keys.PROFILE_EMP_ID] = if (isEmail) "NX-${normalizedId.hashCode().and(0xFFF)}" else normalizedId.uppercase()
            }
            if (prefs[Keys.PROFILE_EMAIL].isNullOrBlank() && isEmail) {
                prefs[Keys.PROFILE_EMAIL] = normalizedId
            }
            if (prefs[Keys.PROFILE_DEPARTMENT].isNullOrBlank()) {
                prefs[Keys.PROFILE_DEPARTMENT] = "Operations"
            }
            if (prefs[Keys.PROFILE_DESIGNATION].isNullOrBlank()) {
                prefs[Keys.PROFILE_DESIGNATION] = "Team Member"
            }
        }

        return Result.success(profileFlow.first())
    }

    suspend fun resetLocalPassword(identifier: String, newPassword: String): Result<Unit> {
        val normalizedId = identifier.trim()
        val newHash = sha256("$normalizedId::$newPassword")
        context.nexusDataStore.edit { prefs ->
            prefs[Keys.AUTH_IDENTIFIER] = normalizedId
            prefs[Keys.AUTH_PASSWORD_HASH] = newHash
        }
        return Result.success(Unit)
    }

    suspend fun logout() {
        context.nexusDataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = false
        }
    }

    suspend fun saveProfile(profile: UserProfile) {
        context.nexusDataStore.edit { prefs ->
            prefs[Keys.PROFILE_EMP_ID] = profile.employeeId.trim()
            prefs[Keys.PROFILE_FULL_NAME] = profile.fullName.trim()
            prefs[Keys.PROFILE_EMAIL] = profile.email.trim()
            prefs[Keys.PROFILE_DEPARTMENT] = profile.department.trim()
            prefs[Keys.PROFILE_DESIGNATION] = profile.designation.trim()
            prefs[Keys.PROFILE_PHONE] = profile.phone.trim()
            prefs[Keys.PROFILE_LOCATION] = profile.officeLocation.trim()
        }
    }

    suspend fun saveAttendanceRules(rules: AttendanceRules) {
        context.nexusDataStore.edit { prefs ->
            prefs[Keys.RULE_START_HOUR] = rules.officeStartHour
            prefs[Keys.RULE_START_MIN] = rules.officeStartMinute
            prefs[Keys.RULE_END_HOUR] = rules.officeEndHour
            prefs[Keys.RULE_END_MIN] = rules.officeEndMinute
            prefs[Keys.RULE_LATE_THRESHOLD] = rules.lateThresholdMinutes
            prefs[Keys.RULE_GRACE_PERIOD] = rules.gracePeriodMinutes
            prefs[Keys.RULE_MIN_WORKING_MINS] = rules.minWorkingMinutes
            prefs[Keys.RULE_HALF_DAY_MINS] = rules.halfDayMinutes
            prefs[Keys.RULE_BREAK_MINS] = rules.breakDurationMinutes
            prefs[Keys.RULE_WEEKLY_OFFS] = rules.weeklyOffDays.map { it.name }.toSet()
            prefs[Keys.RULE_REQUIRE_GPS] = rules.requireGpsVerification
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.nexusDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setDailyReminderEnabled(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.DAILY_REMINDER_ENABLED] = enabled }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.BIOMETRIC_LOCK_ENABLED] = enabled }
    }

    suspend fun setDemoModeEnabled(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.DEMO_MODE_ENABLED] = enabled }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
