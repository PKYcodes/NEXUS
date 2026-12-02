package com.nexus.attendance.feature.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.core.util.LocationHelper
import com.nexus.attendance.core.util.NotificationHelper
import com.nexus.attendance.data.repository.NexusRepositoryImpl
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class AttendancePunchUiState(
    val todayRecord: AttendanceRecord? = null,
    val rules: AttendanceRules = AttendanceRules(),
    val isProcessing: Boolean = false,
    val showConfirmDialog: Boolean = false,
    val locationLabel: String? = null,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
) {
    val canCheckIn: Boolean get() = todayRecord == null
    val canCheckOut: Boolean get() = todayRecord != null && todayRecord.checkOutMillis == null
    val isCompleted: Boolean get() = todayRecord?.checkOutMillis != null
}

class AttendanceViewModel(
    private val repository: NexusRepositoryImpl,
    private val locationHelper: LocationHelper,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    private val _transient = MutableStateFlow(TransientPunchState())

    private data class TransientPunchState(
        val isProcessing: Boolean = false,
        val showConfirmDialog: Boolean = false,
        val locationLabel: String? = null,
        val feedbackMessage: String? = null,
        val errorMessage: String? = null
    )

    val uiState: StateFlow<AttendancePunchUiState> = combine(
        repository.observeTodayAttendance(LocalDate.now()),
        repository.rulesFlow,
        _transient
    ) { todayRecord, rules, transient ->
        AttendancePunchUiState(
            todayRecord = todayRecord,
            rules = rules,
            isProcessing = transient.isProcessing,
            showConfirmDialog = transient.showConfirmDialog,
            locationLabel = transient.locationLabel ?: todayRecord?.locationLabel,
            feedbackMessage = transient.feedbackMessage,
            errorMessage = transient.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AttendancePunchUiState()
    )

    fun requestPunchConfirmation() {
        val current = uiState.value
        if (current.isCompleted) {
            _transient.update {
                it.copy(errorMessage = "Today's shift is already completed. Tap Edit Today's Duty below to modify it.")
            }
            return
        }
        _transient.update { it.copy(showConfirmDialog = true, errorMessage = null, feedbackMessage = null) }
    }

    fun dismissConfirmDialog() {
        _transient.update { it.copy(showConfirmDialog = false) }
    }

    fun clearMessages() {
        _transient.update { it.copy(errorMessage = null, feedbackMessage = null) }
    }

    fun hasLocationPermission(): Boolean = locationHelper.hasLocationPermission()

    fun editTodayRecord(
        checkInMillis: Long?,
        checkOutMillis: Long?,
        overrideStatus: AttendanceStatus?,
        notes: String?,
        siteName: String? = null,
        customDailyPay: Double? = null
    ) {
        viewModelScope.launch {
            _transient.update { it.copy(isProcessing = true, errorMessage = null, feedbackMessage = null) }
            repository.editAttendanceRecord(
                date = LocalDate.now(),
                checkInMillis = checkInMillis,
                checkOutMillis = checkOutMillis,
                overrideStatus = overrideStatus,
                notes = notes,
                siteName = siteName,
                customDailyPay = customDailyPay
            ).onSuccess { updated ->
                _transient.update {
                    it.copy(
                        isProcessing = false,
                        feedbackMessage = "Today's duty updated (${updated.status.label}) • Marked as Edited."
                    )
                }
            }.onFailure { err ->
                _transient.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = err.message ?: "Unable to update today's duty."
                    )
                }
            }
        }
    }

    fun confirmPunch(optionalNote: String? = null, customExitMillis: Long? = null) {
        val current = uiState.value
        _transient.update { it.copy(showConfirmDialog = false, isProcessing = true, errorMessage = null) }

        viewModelScope.launch {
            var capturedLocation: String? = null
            if (current.rules.requireGpsVerification) {
                val locResult = locationHelper.captureCurrentLocation()
                if (locResult.isFailure) {
                    _transient.update {
                        it.copy(
                            isProcessing = false,
                            errorMessage = locResult.exceptionOrNull()?.message
                                ?: "GPS verification is required to punch."
                        )
                    }
                    return@launch
                }
                capturedLocation = locResult.getOrNull()?.label
            } else if (locationHelper.hasLocationPermission()) {
                capturedLocation = locationHelper.captureCurrentLocation().getOrNull()?.label
            }

            val prefs = repository.preferencesFlow.first()
            val nowMillis = System.currentTimeMillis()
            val exitMillis = customExitMillis ?: nowMillis
            val result = if (current.canCheckIn) {
                repository.checkIn(
                    date = LocalDate.now(),
                    timestampMillis = nowMillis,
                    locationLabel = capturedLocation,
                    notes = optionalNote
                )
            } else {
                repository.checkOut(
                    date = LocalDate.now(),
                    timestampMillis = exitMillis,
                    locationLabel = capturedLocation,
                    notes = optionalNote
                )
            }

            result.onSuccess { saved ->
                val actionWord = if (saved.checkOutMillis == null) "Checked In" else "Checked Out"
                val timeStr = DateTimeUtils.formatEpochTime(saved.checkOutMillis ?: saved.checkInMillis)
                if (prefs.notificationsEnabled) {
                    notificationHelper.sendPunchConfirmation(
                        title = "NEXUS — $actionWord",
                        message = "$actionWord at $timeStr (${saved.status.label})"
                    )
                }
                _transient.update {
                    it.copy(
                        isProcessing = false,
                        locationLabel = capturedLocation ?: saved.locationLabel,
                        feedbackMessage = "$actionWord successfully at $timeStr."
                    )
                }
            }.onFailure { err ->
                _transient.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = err.message ?: "Unable to save attendance punch."
                    )
                }
            }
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
                AttendanceViewModel(repository, locationHelper, notificationHelper) as T
        }
    }
}
