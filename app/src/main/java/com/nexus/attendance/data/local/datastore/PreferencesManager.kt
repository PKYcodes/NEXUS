package com.nexus.attendance.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nexus.attendance.domain.model.AppPreferences
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.EmailAlertSettings
import com.nexus.attendance.domain.model.SalaryBasis
import com.nexus.attendance.domain.model.SalaryRules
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

        // User Profile
        val PROFILE_EMP_ID = stringPreferencesKey("profile_emp_id")
        val PROFILE_FULL_NAME = stringPreferencesKey("profile_full_name")
        val PROFILE_EMAIL = stringPreferencesKey("profile_email")
        val PROFILE_DEPARTMENT = stringPreferencesKey("profile_department")
        val PROFILE_DESIGNATION = stringPreferencesKey("profile_designation")
        val PROFILE_PHONE = stringPreferencesKey("profile_phone")
        val PROFILE_LOCATION = stringPreferencesKey("profile_location")
        val PROFILE_PHOTO_URL = stringPreferencesKey("profile_photo_url")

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

        // Configurable Salary Rules
        val SALARY_MONTHLY = doublePreferencesKey("salary_monthly")
        val SALARY_BASIS = stringPreferencesKey("salary_basis")
        val SALARY_DUTY_HOURS = intPreferencesKey("salary_duty_hours")
        val SALARY_PAID_WEEKLY_OFF = booleanPreferencesKey("salary_paid_weekly_off")
        val SALARY_PAID_HOLIDAYS = booleanPreferencesKey("salary_paid_holidays")
        val SALARY_OVERTIME_ENABLED = booleanPreferencesKey("salary_overtime_enabled")
        val SALARY_OVERTIME_MULT = doublePreferencesKey("salary_overtime_mult")
        val SALARY_CURRENCY = stringPreferencesKey("salary_currency")

        // Brevo Auto Email Alerts
        val EMAIL_ALERT_ENABLED = booleanPreferencesKey("email_alert_enabled")
        val EMAIL_BREVO_API_KEY = stringPreferencesKey("email_brevo_api_key")
        val EMAIL_SENDER = stringPreferencesKey("email_sender")
        val EMAIL_BOSS = stringPreferencesKey("email_boss")
        val EMAIL_COPY_SELF = booleanPreferencesKey("email_copy_self")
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
            ?: setOf(DayOfWeek.SUNDAY)

        AttendanceRules(
            officeStartHour = prefs[Keys.RULE_START_HOUR] ?: 9,
            officeStartMinute = prefs[Keys.RULE_START_MIN] ?: 0,
            officeEndHour = prefs[Keys.RULE_END_HOUR] ?: 18,
            officeEndMinute = prefs[Keys.RULE_END_MIN] ?: 0,
            lateThresholdMinutes = prefs[Keys.RULE_LATE_THRESHOLD] ?: 15,
            gracePeriodMinutes = prefs[Keys.RULE_GRACE_PERIOD] ?: 10,
            minWorkingMinutes = prefs[Keys.RULE_MIN_WORKING_MINS] ?: 480,
            halfDayMinutes = prefs[Keys.RULE_HALF_DAY_MINS] ?: 240,
            breakDurationMinutes = prefs[Keys.RULE_BREAK_MINS] ?: 60,
            weeklyOffDays = offSet,
            requireGpsVerification = prefs[Keys.RULE_REQUIRE_GPS] ?: false
        )
    }

    val salaryRulesFlow: Flow<SalaryRules> = context.nexusDataStore.data.map { prefs ->
        SalaryRules(
            monthlySalary = prefs[Keys.SALARY_MONTHLY] ?: 20_000.0,
            basis = runCatching {
                SalaryBasis.valueOf(prefs[Keys.SALARY_BASIS] ?: SalaryBasis.MONTH_DAYS_30.name)
            }.getOrDefault(SalaryBasis.MONTH_DAYS_30),
            standardDutyHoursPerDay = prefs[Keys.SALARY_DUTY_HOURS] ?: 8,
            paidWeeklyOffEnabled = prefs[Keys.SALARY_PAID_WEEKLY_OFF] ?: true,
            paidHolidaysEnabled = prefs[Keys.SALARY_PAID_HOLIDAYS] ?: true,
            overtimeEnabled = prefs[Keys.SALARY_OVERTIME_ENABLED] ?: true,
            overtimeMultiplier = prefs[Keys.SALARY_OVERTIME_MULT] ?: 1.0,
            currencySymbol = prefs[Keys.SALARY_CURRENCY] ?: "₹"
        )
    }

    val emailAlertSettingsFlow: Flow<EmailAlertSettings> = context.nexusDataStore.data.map { prefs ->
        EmailAlertSettings(
            enabled = prefs[Keys.EMAIL_ALERT_ENABLED] ?: false,
            brevoApiKey = prefs[Keys.EMAIL_BREVO_API_KEY] ?: "",
            senderEmail = prefs[Keys.EMAIL_SENDER] ?: "",
            bossEmail = prefs[Keys.EMAIL_BOSS] ?: "",
            sendCopyToSelf = prefs[Keys.EMAIL_COPY_SELF] ?: true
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
            photoUrl = prefs[Keys.PROFILE_PHOTO_URL] ?: "",
            isDemo = prefs[Keys.DEMO_MODE_ENABLED] ?: false
        )
    }

    suspend fun setSessionActive(
        identifier: String,
        fullName: String,
        email: String,
        phone: String,
        employeeId: String,
        photoUrl: String = "",
        rememberMe: Boolean
    ): UserProfile {
        context.nexusDataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = true
            prefs[Keys.REMEMBER_ME] = rememberMe
            prefs[Keys.REMEMBERED_IDENTIFIER] = if (rememberMe) identifier else ""
            if (fullName.isNotBlank()) prefs[Keys.PROFILE_FULL_NAME] = fullName
            if (employeeId.isNotBlank()) prefs[Keys.PROFILE_EMP_ID] = employeeId
            if (email.isNotBlank()) prefs[Keys.PROFILE_EMAIL] = email
            if (phone.isNotBlank()) prefs[Keys.PROFILE_PHONE] = phone
            if (photoUrl.isNotBlank()) prefs[Keys.PROFILE_PHOTO_URL] = photoUrl
            if (prefs[Keys.PROFILE_DEPARTMENT].isNullOrBlank()) {
                prefs[Keys.PROFILE_DEPARTMENT] = "Operations"
            }
            if (prefs[Keys.PROFILE_DESIGNATION].isNullOrBlank()) {
                prefs[Keys.PROFILE_DESIGNATION] = "Team Member"
            }
        }
        return profileFlow.first()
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
            if (profile.photoUrl.isNotBlank()) {
                prefs[Keys.PROFILE_PHOTO_URL] = profile.photoUrl.trim()
            }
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

    suspend fun saveSalaryRules(rules: SalaryRules) {
        context.nexusDataStore.edit { prefs ->
            prefs[Keys.SALARY_MONTHLY] = rules.monthlySalary.coerceAtLeast(0.0)
            prefs[Keys.SALARY_BASIS] = rules.basis.name
            prefs[Keys.SALARY_DUTY_HOURS] = rules.standardDutyHoursPerDay.coerceIn(1, 24)
            prefs[Keys.SALARY_PAID_WEEKLY_OFF] = rules.paidWeeklyOffEnabled
            prefs[Keys.SALARY_PAID_HOLIDAYS] = rules.paidHolidaysEnabled
            prefs[Keys.SALARY_OVERTIME_ENABLED] = rules.overtimeEnabled
            prefs[Keys.SALARY_OVERTIME_MULT] = rules.overtimeMultiplier.coerceIn(0.5, 3.0)
            prefs[Keys.SALARY_CURRENCY] = rules.currencySymbol.ifBlank { "₹" }
        }
    }

    suspend fun saveEmailAlertSettings(settings: EmailAlertSettings) {
        context.nexusDataStore.edit { prefs ->
            prefs[Keys.EMAIL_ALERT_ENABLED] = settings.enabled
            prefs[Keys.EMAIL_BREVO_API_KEY] = settings.brevoApiKey.trim()
            prefs[Keys.EMAIL_SENDER] = settings.senderEmail.trim()
            prefs[Keys.EMAIL_BOSS] = settings.bossEmail.trim()
            prefs[Keys.EMAIL_COPY_SELF] = settings.sendCopyToSelf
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

    fun hashPassword(normalizedIdentifier: String, password: String): String {
        val input = "$normalizedIdentifier::nexus_v3::$password"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
