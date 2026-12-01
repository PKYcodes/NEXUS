package com.nexus.attendance.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexus.attendance.core.util.LocationHelper
import com.nexus.attendance.core.util.NotificationHelper
import com.nexus.attendance.data.repository.NexusRepositoryImpl
import com.nexus.attendance.domain.model.AppPreferences
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: AppPreferences = AppPreferences(),
    val rules: AttendanceRules = AttendanceRules(),
    val hasLocationPermission: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class SettingsViewModel(
    private val repository: NexusRepositoryImpl,
    private val locationHelper: LocationHelper,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    private val metaFlow = MutableStateFlow(SettingsMeta())

    private data class SettingsMeta(
        val permissionTick: Int = 0,
        val statusMessage: String? = null,
        val errorMessage: String? = null
    )

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.preferencesFlow,
        repository.rulesFlow,
        metaFlow
    ) { prefs, rules, meta ->
        SettingsUiState(
            preferences = prefs,
            rules = rules,
            hasLocationPermission = locationHelper.hasLocationPermission(),
            hasNotificationPermission = notificationHelper.hasNotificationPermission(),
            statusMessage = meta.statusMessage,
            errorMessage = meta.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun refreshPermissions() {
        metaFlow.update { it.copy(permissionTick = it.permissionTick + 1) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setNotificationsEnabled(enabled) }
    }

    fun setDailyReminderEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setDailyReminderEnabled(enabled) }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setBiometricLockEnabled(enabled) }
    }

    fun setDemoModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDemoModeEnabled(enabled)
            metaFlow.update {
                it.copy(
                    statusMessage = if (enabled) {
                        "Demo Mode enabled — sample records added."
                    } else {
                        "Demo Mode disabled — sample records cleared."
                    },
                    errorMessage = null
                )
            }
        }
    }

    fun saveAttendanceRules(rules: AttendanceRules) {
        viewModelScope.launch {
            repository.updateAttendanceRules(rules)
                .onSuccess {
                    metaFlow.update {
                        it.copy(statusMessage = "Attendance rules updated.", errorMessage = null)
                    }
                }
                .onFailure { err ->
                    metaFlow.update {
                        it.copy(errorMessage = err.message ?: "Invalid attendance rule configuration.")
                    }
                }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            repository.logout()
            onLoggedOut()
        }
    }

    companion object {
        fun factory(
            repository: NexusRepositoryImpl,
            locationHelper: LocationHelper,
            notificationHelper: NotificationHelper
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(repository, locationHelper, notificationHelper) as T
        }
    }
}
