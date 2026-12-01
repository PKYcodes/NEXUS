package com.nexus.attendance.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexus.attendance.data.repository.NexusRepositoryImpl
import com.nexus.attendance.domain.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val profile: UserProfile = UserProfile(),
    val isEditing: Boolean = false,
    val draftName: String = "",
    val draftEmail: String = "",
    val draftPhone: String = "",
    val draftDepartment: String = "",
    val draftDesignation: String = "",
    val draftLocation: String = "",
    val errorMessage: String? = null,
    val savedMessage: String? = null
)

class ProfileViewModel(
    private val repository: NexusRepositoryImpl
) : ViewModel() {

    private val editFlow = MutableStateFlow(EditState())

    private data class EditState(
        val isEditing: Boolean = false,
        val draftName: String = "",
        val draftEmail: String = "",
        val draftPhone: String = "",
        val draftDepartment: String = "",
        val draftDesignation: String = "",
        val draftLocation: String = "",
        val errorMessage: String? = null,
        val savedMessage: String? = null
    )

    val uiState: StateFlow<ProfileUiState> = combine(
        repository.profileFlow,
        editFlow
    ) { profile, edit ->
        ProfileUiState(
            profile = profile,
            isEditing = edit.isEditing,
            draftName = edit.draftName,
            draftEmail = edit.draftEmail,
            draftPhone = edit.draftPhone,
            draftDepartment = edit.draftDepartment,
            draftDesignation = edit.draftDesignation,
            draftLocation = edit.draftLocation,
            errorMessage = edit.errorMessage,
            savedMessage = edit.savedMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState()
    )

    fun startEditing() {
        val p = uiState.value.profile
        editFlow.value = EditState(
            isEditing = true,
            draftName = p.fullName,
            draftEmail = p.email,
            draftPhone = p.phone,
            draftDepartment = p.department,
            draftDesignation = p.designation,
            draftLocation = p.officeLocation
        )
    }

    fun cancelEditing() {
        editFlow.update { it.copy(isEditing = false, errorMessage = null) }
    }

    fun onNameChange(v: String) = editFlow.update { it.copy(draftName = v, errorMessage = null) }
    fun onEmailChange(v: String) = editFlow.update { it.copy(draftEmail = v, errorMessage = null) }
    fun onPhoneChange(v: String) = editFlow.update { it.copy(draftPhone = v, errorMessage = null) }
    fun onDepartmentChange(v: String) = editFlow.update { it.copy(draftDepartment = v, errorMessage = null) }
    fun onDesignationChange(v: String) = editFlow.update { it.copy(draftDesignation = v, errorMessage = null) }
    fun onLocationChange(v: String) = editFlow.update { it.copy(draftLocation = v, errorMessage = null) }

    fun saveProfile() {
        val current = uiState.value
        val updated = current.profile.copy(
            fullName = current.draftName,
            email = current.draftEmail,
            phone = current.draftPhone,
            department = current.draftDepartment,
            designation = current.draftDesignation,
            officeLocation = current.draftLocation
        )
        viewModelScope.launch {
            repository.updateProfile(updated)
                .onSuccess {
                    editFlow.update {
                        it.copy(
                            isEditing = false,
                            errorMessage = null,
                            savedMessage = "Profile updated."
                        )
                    }
                }
                .onFailure { err ->
                    editFlow.update {
                        it.copy(errorMessage = err.message ?: "Unable to save profile.")
                    }
                }
        }
    }

    companion object {
        fun factory(repository: NexusRepositoryImpl): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ProfileViewModel(repository) as T
            }
    }
}
