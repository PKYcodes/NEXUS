package com.nexus.attendance.feature.auth

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.attendance.R
import com.nexus.attendance.ui.components.AuroraBackground
import com.nexus.attendance.ui.components.GlassPrimaryButton
import com.nexus.attendance.ui.components.GlassSecondaryButton
import com.nexus.attendance.ui.components.GlassTextField
import com.nexus.attendance.ui.components.LiquidGlassCard
import com.nexus.attendance.ui.components.NexusAppFooter
import com.nexus.attendance.ui.theme.NexusTheme

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onLoginSuccess: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = NexusTheme.glass
    val activity = LocalContext.current as? Activity

    AuroraBackground(animated = true) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_nexus_logo),
                contentDescription = "NEXUS Logo",
                modifier = Modifier.size(68.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "NEXUS",
                style = MaterialTheme.typography.headlineLarge,
                letterSpacing = 4.sp,
                color = glass.textPrimary
            )
            Text(
                text = "Cloud-backed permanent attendance workspace",
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )

            Spacer(modifier = Modifier.height(22.dp))

            LiquidGlassCard(
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                // 3-Mode Auth Switcher: Sign In | Sign Up | Phone OTP
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(glass.glassFill)
                        .padding(4.dp)
                ) {
                    AuthModeTab(
                        label = "Sign In",
                        selected = state.mode == AuthMode.SIGN_IN,
                        onClick = { viewModel.setMode(AuthMode.SIGN_IN) },
                        modifier = Modifier.weight(1f)
                    )
                    AuthModeTab(
                        label = "Sign Up",
                        selected = state.mode == AuthMode.CREATE_ACCOUNT,
                        onClick = { viewModel.setMode(AuthMode.CREATE_ACCOUNT) },
                        modifier = Modifier.weight(1f)
                    )
                    AuthModeTab(
                        label = "Phone OTP",
                        selected = state.mode == AuthMode.PHONE_OTP,
                        onClick = { viewModel.setMode(AuthMode.PHONE_OTP) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (state.mode == AuthMode.PHONE_OTP) {
                    Text(
                        text = "Sign in with your mobile number via Firebase SMS OTP. Duty records sync automatically to Firebase Cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textMuted
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    GlassTextField(
                        value = state.phoneInput,
                        onValueChange = viewModel::onPhoneInputChange,
                        label = "Mobile Number",
                        placeholder = "+91 9876543210",
                        leadingIcon = Icons.Rounded.Phone,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )

                    if (state.verificationId != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassTextField(
                            value = state.otpCode,
                            onValueChange = viewModel::onOtpCodeChange,
                            label = "6-Digit OTP",
                            placeholder = "Enter SMS code",
                            leadingIcon = Icons.Rounded.Sms,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }

                    if (state.formError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = state.formError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.statusWarning,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (state.infoMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = state.infoMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.statusSuccess,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (state.verificationId == null) {
                        GlassPrimaryButton(
                            text = "Send OTP",
                            onClick = {
                                if (activity != null) {
                                    viewModel.sendPhoneOtp(activity, onLoginSuccess)
                                }
                            },
                            loading = state.isLoading,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        GlassPrimaryButton(
                            text = "Verify OTP & Sign In",
                            onClick = { viewModel.verifyPhoneOtp(onLoginSuccess) },
                            loading = state.isLoading,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Text(
                        text = if (state.mode == AuthMode.CREATE_ACCOUNT) {
                            "Register with Gmail/Email for Firebase Cloud Sync, or use your Employee ID for offline mode."
                        } else {
                            "Sign in with your registered Gmail, Phone Number, or Employee ID."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textMuted
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    if (state.mode == AuthMode.CREATE_ACCOUNT) {
                        GlassTextField(
                            value = state.fullName,
                            onValueChange = viewModel::onFullNameChange,
                            label = "Full Name",
                            placeholder = "e.g. Pankaj Kumar",
                            leadingIcon = Icons.Rounded.Person,
                            isError = state.fullNameError != null,
                            errorMessage = state.fullNameError,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    GlassTextField(
                        value = state.identifier,
                        onValueChange = viewModel::onIdentifierChange,
                        label = "Gmail / Email, Phone, or Employee ID",
                        placeholder = "e.g. name@gmail.com",
                        leadingIcon = Icons.Rounded.Badge,
                        isError = state.identifierError != null,
                        errorMessage = state.identifierError,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    GlassTextField(
                        value = state.password,
                        onValueChange = viewModel::onPasswordChange,
                        label = "Password",
                        placeholder = "Minimum 6 characters",
                        leadingIcon = Icons.Rounded.Lock,
                        trailingIcon = {
                            IconButton(onClick = viewModel::togglePasswordVisibility) {
                                Icon(
                                    imageVector = if (state.passwordVisible) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = if (state.passwordVisible) "Hide password" else "Show password",
                                    tint = glass.textSecondary
                                )
                            }
                        },
                        visualTransformation = if (state.passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        isError = state.passwordError != null,
                        errorMessage = state.passwordError,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { viewModel.submit(onLoginSuccess) }
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = state.rememberMe,
                                onCheckedChange = viewModel::onRememberMeChange,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = glass.accentCyan,
                                    uncheckedColor = glass.textMuted
                                )
                            )
                            Text(
                                text = "Keep signed in",
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textSecondary
                            )
                        }
                        if (state.mode == AuthMode.SIGN_IN) {
                            TextButton(onClick = { viewModel.showForgotPasswordDialog(true) }) {
                                Text(
                                    text = "Forgot password?",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.accentCyan
                                )
                            }
                        }
                    }

                    if (state.formError != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.formError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.statusWarning,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (state.infoMessage != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.infoMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.statusSuccess,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    GlassPrimaryButton(
                        text = if (state.mode == AuthMode.CREATE_ACCOUNT) "Create Account & Sync" else "Sign In",
                        onClick = { viewModel.submit(onLoginSuccess) },
                        loading = state.isLoading,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Divider + 1-Tap Google Sign-In
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HorizontalDivider(color = glass.divider, modifier = Modifier.weight(1f))
                    Text("OR", style = MaterialTheme.typography.labelSmall, color = glass.textMuted)
                    HorizontalDivider(color = glass.divider, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(14.dp))

                GlassSecondaryButton(
                    text = "Continue with Google",
                    onClick = {
                        if (activity != null) {
                            viewModel.signInWithGoogle(activity, onLoginSuccess)
                        }
                    },
                    icon = Icons.Rounded.AccountCircle,
                    enabled = !state.isLoading,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Firebase Cloud Sync + Offline Room DB • Data never wipes on restart",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textMuted,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))
            NexusAppFooter(compact = true)
        }
    }

    if (state.showForgotDialog) {
        var resetId by remember { mutableStateOf(state.identifier) }
        var newPass by remember { mutableStateOf("") }
        val isEmailReset = resetId.contains("@")
        AlertDialog(
            onDismissRequest = { viewModel.showForgotPasswordDialog(false) },
            title = { Text("Reset Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isEmailReset) {
                            "We will send a Firebase password reset link to your Gmail/Email address."
                        } else {
                            "Enter your registered Gmail/Email (sends reset link) or local ID + new password."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    GlassTextField(
                        value = resetId,
                        onValueChange = { resetId = it },
                        label = "Registered Gmail / Phone / ID"
                    )
                    if (!isEmailReset) {
                        GlassTextField(
                            value = newPass,
                            onValueChange = { newPass = it },
                            label = "New Password",
                            visualTransformation = PasswordVisualTransformation()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.resetPassword(resetId, newPass) }) {
                    Text(if (isEmailReset) "Send Reset Email" else "Update Password")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.showForgotPasswordDialog(false) }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AuthModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = NexusTheme.glass
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) glass.accentCyan.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) glass.accentCyan else glass.textSecondary
        )
    }
}
