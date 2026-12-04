package com.nexus.attendance.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexus.attendance.core.util.AppUpdateInfo
import com.nexus.attendance.core.util.AppUpdateManager
import com.nexus.attendance.core.util.BackupManager
import com.nexus.attendance.core.util.LocationHelper
import com.nexus.attendance.core.util.NotificationHelper
import com.nexus.attendance.data.repository.NexusRepositoryImpl
import com.nexus.attendance.domain.model.AppPreferences
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.EmailAlertSettings
import com.nexus.attendance.domain.model.SalaryRules
import com.nexus.attendance.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class SettingsUiState(
    val preferences: AppPreferences = AppPreferences(),
    val rules: AttendanceRules = AttendanceRules(),
    val salaryRules: SalaryRules = SalaryRules(),
    val emailAlertSettings: EmailAlertSettings = EmailAlertSettings(),
    val hasLocationPermission: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val isFirebaseConnected: Boolean = false,
    val firebaseAccountLabel: String? = null,
    val isSyncing: Boolean = false,
    val updateRepo: String = AppUpdateManager.DEFAULT_GITHUB_REPO,
    val isCheckingUpdate: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val downloadProgress: Float = 0f,
    val availableUpdate: AppUpdateInfo? = null,
    val downloadedApkFile: File? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class SettingsViewModel(
    private val repository: NexusRepositoryImpl,
    private val locationHelper: LocationHelper,
    private val notificationHelper: NotificationHelper,
    private val appUpdateManager: AppUpdateManager,
    private val backupManager: BackupManager
) : ViewModel() {

    private val metaFlow = MutableStateFlow(SettingsMeta())

    private data class SettingsMeta(
        val permissionTick: Int = 0,
        val isSyncing: Boolean = false,
        val updateRepo: String = AppUpdateManager.DEFAULT_GITHUB_REPO,
        val isCheckingUpdate: Boolean = false,
        val isDownloadingUpdate: Boolean = false,
        val downloadProgress: Float = 0f,
        val availableUpdate: AppUpdateInfo? = null,
        val downloadedApkFile: File? = null,
        val statusMessage: String? = null,
        val errorMessage: String? = null
    )

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.preferencesFlow,
        repository.rulesFlow,
        repository.salaryRulesFlow,
        repository.emailAlertSettingsFlow,
        metaFlow
    ) { prefs, rules, salaryRules, emailAlerts, meta ->
        SettingsUiState(
            preferences = prefs,
            rules = rules,
            salaryRules = salaryRules,
            emailAlertSettings = emailAlerts,
            hasLocationPermission = locationHelper.hasLocationPermission(),
            hasNotificationPermission = notificationHelper.hasNotificationPermission(),
            isFirebaseConnected = repository.isFirebaseSignedIn(),
            firebaseAccountLabel = repository.firebaseUserSummary(),
            isSyncing = meta.isSyncing,
            updateRepo = meta.updateRepo,
            isCheckingUpdate = meta.isCheckingUpdate,
            isDownloadingUpdate = meta.isDownloadingUpdate,
            downloadProgress = meta.downloadProgress,
            availableUpdate = meta.availableUpdate,
            downloadedApkFile = meta.downloadedApkFile,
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

    fun onUpdateRepoChange(repo: String) {
        metaFlow.update { it.copy(updateRepo = repo) }
    }

    fun checkForAppUpdate() {
        val repo = metaFlow.value.updateRepo.trim().ifBlank { AppUpdateManager.DEFAULT_GITHUB_REPO }
        viewModelScope.launch {
            metaFlow.update {
                it.copy(
                    isCheckingUpdate = true,
                    statusMessage = null,
                    errorMessage = null
                )
            }
            appUpdateManager.checkForUpdate(repo)
                .onSuccess { info ->
                    metaFlow.update {
                        it.copy(
                            isCheckingUpdate = false,
                            availableUpdate = info,
                            statusMessage = if (info.isUpdateAvailable) {
                                "Update v${info.latestVersion} available! Tap Download & Install below."
                            } else {
                                "You are on the latest version (v${info.latestVersion})."
                            }
                        )
                    }
                }
                .onFailure { err ->
                    metaFlow.update {
                        it.copy(
                            isCheckingUpdate = false,
                            errorMessage = err.message ?: "Unable to check for updates."
                        )
                    }
                }
        }
    }

    fun downloadAndInstallUpdate() {
        val update = metaFlow.value.availableUpdate ?: return
        val existingApk = metaFlow.value.downloadedApkFile
        if (existingApk != null && existingApk.exists()) {
            appUpdateManager.installApk(existingApk)
                .onFailure { err ->
                    metaFlow.update { it.copy(errorMessage = err.message) }
                }
            return
        }

        viewModelScope.launch {
            metaFlow.update {
                it.copy(
                    isDownloadingUpdate = true,
                    downloadProgress = 0f,
                    statusMessage = "Downloading v${update.latestVersion}...",
                    errorMessage = null
                )
            }
            appUpdateManager.downloadUpdateApk(update.apkDownloadUrl) { progress ->
                metaFlow.update { it.copy(downloadProgress = progress) }
            }.onSuccess { apkFile ->
                metaFlow.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        downloadProgress = 1f,
                        downloadedApkFile = apkFile,
                        statusMessage = "Download complete. Launching Android installer..."
                    )
                }
                appUpdateManager.installApk(apkFile)
                    .onFailure { err ->
                        metaFlow.update { it.copy(errorMessage = err.message) }
                    }
            }.onFailure { err ->
                metaFlow.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        errorMessage = err.message ?: "Update download failed."
                    )
                }
            }
        }
    }

    fun syncCloudNow() {
        viewModelScope.launch {
            metaFlow.update { it.copy(isSyncing = true, statusMessage = null, errorMessage = null) }
            repository.syncBidirectional()
                .onSuccess { count ->
                    metaFlow.update {
                        it.copy(
                            isSyncing = false,
                            statusMessage = "Cloud sync complete • $count duty records backed up to Firebase."
                        )
                    }
                }
                .onFailure { err ->
                    metaFlow.update {
                        it.copy(
                            isSyncing = false,
                            errorMessage = err.message ?: "Cloud sync failed."
                        )
                    }
                }
        }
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

    fun saveSalaryRules(salaryRules: SalaryRules) {
        viewModelScope.launch {
            repository.updateSalaryRules(salaryRules)
                .onSuccess {
                    metaFlow.update {
                        it.copy(statusMessage = "Salary rules updated.", errorMessage = null)
                    }
                }
                .onFailure { err ->
                    metaFlow.update {
                        it.copy(errorMessage = err.message ?: "Unable to save salary rules.")
                    }
                }
        }
    }

    fun saveEmailAlertSettings(settings: EmailAlertSettings) {
        viewModelScope.launch {
            repository.saveEmailAlertSettings(settings)
            metaFlow.update {
                it.copy(
                    statusMessage = if (settings.enabled) {
                        "Auto Email Alerts saved & enabled (Brevo)."
                    } else {
                        "Auto Email Alerts saved (currently OFF)."
                    },
                    errorMessage = null
                )
            }
        }
    }

    fun sendTestBrevoEmail(settings: EmailAlertSettings) {
        viewModelScope.launch {
            metaFlow.update { it.copy(statusMessage = "Sending test email via Brevo...", errorMessage = null) }
            repository.sendTestBrevoEmail(settings)
                .onSuccess {
                    metaFlow.update {
                        it.copy(statusMessage = "Test email sent successfully to ${settings.bossEmail.ifBlank { "your inbox" }}!", errorMessage = null)
                    }
                }
                .onFailure { err ->
                    metaFlow.update {
                        it.copy(errorMessage = err.message ?: "Brevo test email failed.", statusMessage = null)
                    }
                }
        }
    }


    fun exportOfflineBackup() {
        viewModelScope.launch {
            metaFlow.update { it.copy(statusMessage = "Creating offline JSON backup...", errorMessage = null) }
            repository.exportBackupJson(backupManager)
                .onSuccess { file ->
                    backupManager.shareBackupFile(file)
                    metaFlow.update {
                        it.copy(
                            statusMessage = "Backup ready (${file.name}). Save to Drive, Files, or WhatsApp.",
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    metaFlow.update {
                        it.copy(
                            statusMessage = null,
                            errorMessage = err.message ?: "Unable to export backup."
                        )
                    }
                }
        }
    }

    fun restoreOfflineBackup(rawJson: String) {
        viewModelScope.launch {
            metaFlow.update { it.copy(statusMessage = "Restoring NEXUS backup...", errorMessage = null) }
            backupManager.parseBackupJson(rawJson)
                .fold(
                    onSuccess = { snapshot ->
                        repository.restoreBackupSnapshot(snapshot)
                            .onSuccess { summary ->
                                metaFlow.update { it.copy(statusMessage = summary, errorMessage = null) }
                            }
                            .onFailure { err ->
                                metaFlow.update {
                                    it.copy(statusMessage = null, errorMessage = err.message ?: "Restore failed.")
                                }
                            }
                    },
                    onFailure = { err ->
                        metaFlow.update {
                            it.copy(
                                statusMessage = null,
                                errorMessage = "Invalid NEXUS backup file: ${err.message ?: "parse error"}"
                            )
                        }
                    }
                )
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
            notificationHelper: NotificationHelper,
            appUpdateManager: AppUpdateManager,
            backupManager: BackupManager
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(repository, locationHelper, notificationHelper, appUpdateManager, backupManager) as T
        }
    }
}
