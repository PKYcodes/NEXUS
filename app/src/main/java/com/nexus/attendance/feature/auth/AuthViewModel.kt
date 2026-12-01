package com.nexus.attendance.feature.auth

import android.app.Activity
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

enum class AuthMode { SIGN_IN, CREATE_ACCOUNT, PHONE_OTP }

data class LoginUiState(
    val mode: AuthMode = AuthMode.SIGN_IN,
    val fullName: String = "",
    val identifier: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val rememberMe: Boolean = true,
    val phoneInput: String = "",
    val otpCode: String = "",
    val verificationId: String? = null,
    val fullNameError: String? = null,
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
            val hasAccount = repository.hasRegisteredAccount()
            val prefs = repository.preferencesFlow.first()
            _uiState.update {
                it.copy(
                    mode = if (hasAccount) AuthMode.SIGN_IN else AuthMode.CREATE_ACCOUNT,
                    identifier = if (prefs.rememberMe) prefs.rememberedIdentifier else "",
                    rememberMe = true
                )
            }
        }
    }

    fun setMode(mode: AuthMode) {
        _uiState.update {
            it.copy(
                mode = mode,
                fullNameError = null,
                identifierError = null,
                passwordError = null,
                formError = null,
                infoMessage = null
            )
        }
    }

    fun onFullNameChange(value: String) {
        _uiState.update { it.copy(fullName = value, fullNameError = null, formError = null) }
    }

    fun onIdentifierChange(value: String) {
        _uiState.update { it.copy(identifier = value, identifierError = null, formError = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, passwordError = null, formError = null) }
    }

    fun onPhoneInputChange(value: String) {
        _uiState.update { it.copy(phoneInput = value, formError = null, infoMessage = null) }
    }

    fun onOtpCodeChange(value: String) {
        _uiState.update { it.copy(otpCode = value.filter(Char::isDigit).take(6), formError = null) }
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
                val msg = if (identifier.contains("@")) {
                    "Password reset email sent to ${identifier.trim()}. Check your inbox."
                } else {
                    "Password updated. Sign in with your new password."
                }
                _uiState.update {
                    it.copy(
                        showForgotDialog = false,
                        mode = AuthMode.SIGN_IN,
                        identifier = identifier.trim(),
                        password = "",
                        infoMessage = msg,
                        formError = null
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(formError = err.message ?: "Unable to reset password.") }
            }
        }
    }

    fun signInWithGoogle(activity: Activity, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, formError = null, infoMessage = null) }
            repository.signInWithGoogle(activity, rememberMe = _uiState.value.rememberMe)
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false) }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            formError = err.message ?: "Google Sign-In failed."
                        )
                    }
                }
        }
    }

    fun sendPhoneOtp(activity: Activity, onAutoLoginSuccess: () -> Unit) {
        val rawPhone = _uiState.value.phoneInput.trim()
        if (!Validators.isPhoneNumber(rawPhone)) {
            _uiState.update { it.copy(formError = "Enter a valid 10-digit phone number (with or without +91).") }
            return
        }
        _uiState.update { it.copy(isLoading = true, formError = null, infoMessage = null) }
        repository.sendPhoneOtp(
            activity = activity,
            phoneNumber = rawPhone,
            onCodeSent = { verId ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        verificationId = verId,
                        infoMessage = "OTP sent to $rawPhone. Enter the 6-digit code below."
                    )
                }
            },
            onAutoVerified = { credential ->
                viewModelScope.launch {
                    repository.signInWithPhoneCredential(credential, _uiState.value.rememberMe)
                        .onSuccess {
                            _uiState.update { it.copy(isLoading = false) }
                            onAutoLoginSuccess()
                        }
                        .onFailure { err ->
                            _uiState.update {
                                it.copy(isLoading = false, formError = err.message ?: "Auto OTP login failed.")
                            }
                        }
                }
            },
            onError = { msg ->
                _uiState.update { it.copy(isLoading = false, formError = msg) }
            }
        )
    }

    fun verifyPhoneOtp(onSuccess: () -> Unit) {
        val verId = _uiState.value.verificationId
        val code = _uiState.value.otpCode.trim()
        if (verId.isNullOrBlank()) {
            _uiState.update { it.copy(formError = "Tap Send OTP first.") }
            return
        }
        if (code.length < 6) {
            _uiState.update { it.copy(formError = "Enter the 6-digit OTP code.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, formError = null) }
            repository.verifyPhoneOtp(verId, code, _uiState.value.rememberMe)
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false) }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, formError = err.message ?: "Invalid OTP code.")
                    }
                }
        }
    }

    fun submit(onSuccess: () -> Unit) {
        val state = _uiState.value
        val nameResult = if (state.mode == AuthMode.CREATE_ACCOUNT) {
            Validators.validateFullName(state.fullName)
        } else null
        val idResult = Validators.validateLoginIdentifier(state.identifier)
        val pwResult = Validators.validatePassword(state.password)

        if ((nameResult != null && !nameResult.isValid) || !idResult.isValid || !pwResult.isValid) {
            _uiState.update {
                it.copy(
                    fullNameError = nameResult?.errorOrNull,
                    identifierError = idResult.errorOrNull,
                    passwordError = pwResult.errorOrNull
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, formError = null, infoMessage = null) }
            val result = if (state.mode == AuthMode.CREATE_ACCOUNT) {
                repository.registerAccount(
                    fullName = state.fullName,
                    identifier = state.identifier,
                    password = state.password,
                    rememberMe = state.rememberMe
                )
            } else {
                repository.login(
                    identifier = state.identifier,
                    password = state.password,
                    rememberMe = state.rememberMe
                )
            }
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false) }
                onSuccess()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        formError = err.message ?: "Authentication failed."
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
