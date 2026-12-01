package com.nexus.attendance.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexus.attendance.data.repository.NexusRepositoryImpl
import com.nexus.attendance.domain.logic.Validators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val identifier: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val rememberMe: Boolean = false,
    val identifierError: String? = null,
    val passwordError: String? = null,
    val formError: String? = null,
    val infoMessage: String? = null,
    val isLoading: Boolean = false,
    val showForgotDialog: Boolean = false
)

class AuthViewModel(
    private val repository: NexusRepositoryImpl
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val prefs = repository.preferencesFlow.first()
            if (prefs.rememberMe && prefs.rememberedIdentifier.isNotBlank()) {
                _uiState.update {
                    it.copy(
                        identifier = prefs.rememberedIdentifier,
                        rememberMe = true
                    )
                }
            }
        }
    }

    fun onIdentifierChange(value: String) {
        _uiState.update { it.copy(identifier = value, identifierError = null, formError = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, passwordError = null, formError = null) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onRememberMeChange(checked: Boolean) {
        _uiState.update { it.copy(rememberMe = checked) }
    }

    fun showForgotPasswordDialog(show: Boolean) {
        _uiState.update { it.copy(showForgotDialog = show, infoMessage = null) }
    }

    fun resetPassword(identifier: String, newPassword: String) {
        viewModelScope.launch {
            val result = repository.resetPassword(identifier, newPassword)
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        showForgotDialog = false,
                        identifier = identifier.trim(),
                        password = "",
                        infoMessage = "Local password updated. You can now sign in.",
                        formError = null
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(formError = err.message ?: "Unable to reset password.") }
            }
        }
    }

    fun login(onSuccess: () -> Unit) {
        val state = _uiState.value
        val idResult = Validators.validateLoginIdentifier(state.identifier)
        val pwResult = Validators.validatePassword(state.password)

        if (!idResult.isValid || !pwResult.isValid) {
            _uiState.update {
                it.copy(
                    identifierError = idResult.errorOrNull,
                    passwordError = pwResult.errorOrNull
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, formError = null) }
            val result = repository.login(
                identifier = state.identifier,
                password = state.password,
                rememberMe = state.rememberMe
            )
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false) }
                onSuccess()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        formError = err.message ?: "Sign in failed."
                    )
                }
            }
        }
    }

    companion object {
        fun factory(repository: NexusRepositoryImpl): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AuthViewModel(repository) as T
            }
    }
}
