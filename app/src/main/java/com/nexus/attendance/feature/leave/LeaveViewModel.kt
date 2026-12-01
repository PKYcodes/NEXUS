package com.nexus.attendance.feature.leave

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexus.attendance.core.util.NotificationHelper
import com.nexus.attendance.data.repository.NexusRepositoryImpl
import com.nexus.attendance.domain.model.LeaveRequest
import com.nexus.attendance.domain.model.LeaveType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class LeaveUiState(
    val selectedType: LeaveType = LeaveType.CASUAL,
    val startDate: LocalDate = LocalDate.now().plusDays(1),
    val endDate: LocalDate = LocalDate.now().plusDays(1),
    val reason: String = "",
    val leaves: List<LeaveRequest> = emptyList(),
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class LeaveViewModel(
    private val repository: NexusRepositoryImpl,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    private val formFlow = MutableStateFlow(LeaveFormState())

    private data class LeaveFormState(
        val selectedType: LeaveType = LeaveType.CASUAL,
        val startDate: LocalDate = LocalDate.now().plusDays(1),
        val endDate: LocalDate = LocalDate.now().plusDays(1),
        val reason: String = "",
        val isSubmitting: Boolean = false,
        val errorMessage: String? = null,
        val successMessage: String? = null
    )

    val uiState: StateFlow<LeaveUiState> = combine(
        repository.allLeavesFlow,
        formFlow
    ) { leaves, form ->
        LeaveUiState(
            selectedType = form.selectedType,
            startDate = form.startDate,
            endDate = form.endDate,
            reason = form.reason,
            leaves = leaves,
            isSubmitting = form.isSubmitting,
            errorMessage = form.errorMessage,
            successMessage = form.successMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LeaveUiState()
    )

    fun selectType(type: LeaveType) {
        formFlow.update { it.copy(selectedType = type, errorMessage = null, successMessage = null) }
    }

    fun setStartDate(date: LocalDate) {
        formFlow.update {
            val adjustedEnd = if (it.endDate.isBefore(date)) date else it.endDate
            it.copy(startDate = date, endDate = adjustedEnd, errorMessage = null, successMessage = null)
        }
    }

    fun setEndDate(date: LocalDate) {
        formFlow.update { it.copy(endDate = date, errorMessage = null, successMessage = null) }
    }

    fun onReasonChange(reason: String) {
        formFlow.update { it.copy(reason = reason, errorMessage = null, successMessage = null) }
    }

    fun submitLeave() {
        val current = formFlow.value
        viewModelScope.launch {
            formFlow.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
            val result = repository.applyLeave(
                type = current.selectedType,
                startDate = current.startDate,
                endDate = current.endDate,
                reason = current.reason
            )
            result.onSuccess { created ->
                val prefs = repository.preferencesFlow.first()
                if (prefs.notificationsEnabled) {
                    notificationHelper.sendLeaveUpdate(
                        title = "Leave Request Submitted",
                        message = "${created.type.label} (${created.startDate} to ${created.endDate}) is Pending."
                    )
                }
                formFlow.update {
                    it.copy(
                        isSubmitting = false,
                        reason = "",
                        successMessage = "Leave request submitted successfully."
                    )
                }
            }.onFailure { err ->
                formFlow.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Unable to submit leave request."
                    )
                }
            }
        }
    }

    fun cancelLeave(leaveId: Long) {
        viewModelScope.launch {
            repository.cancelLeave(leaveId)
                .onSuccess {
                    formFlow.update { it.copy(successMessage = "Pending leave request cancelled.", errorMessage = null) }
                }
                .onFailure { err ->
                    formFlow.update { it.copy(errorMessage = err.message ?: "Unable to cancel leave.") }
                }
        }
    }

    companion object {
        fun factory(
            repository: NexusRepositoryImpl,
            notificationHelper: NotificationHelper
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                LeaveViewModel(repository, notificationHelper) as T
        }
    }
}
