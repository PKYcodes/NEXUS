package com.nexus.attendance.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
                modifier = Modifier.size(72.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "NEXUS",
                style = MaterialTheme.typography.headlineLarge,
                letterSpacing = 4.sp,
                color = glass.textPrimary
            )
            Text(
                text = "Sign in to manage your attendance",
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )

            Spacer(modifier = Modifier.height(28.dp))

            LiquidGlassCard(
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Workspace Sign In",
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Use your corporate email or Employee ID. First sign-in creates your offline device profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textMuted
                )

                Spacer(modifier = Modifier.height(20.dp))

                GlassTextField(
                    value = state.identifier,
                    onValueChange = viewModel::onIdentifierChange,
                    label = "Email or Employee ID",
                    placeholder = "e.g. alex@company.com or EMP104",
                    leadingIcon = Icons.Rounded.Badge,
                    isError = state.identifierError != null,
                    errorMessage = state.identifierError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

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
                        onDone = { viewModel.login(onLoginSuccess) }
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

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
                            text = "Remember me",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary
                        )
                    }
                    TextButton(onClick = { viewModel.showForgotPasswordDialog(true) }) {
                        Text(
                            text = "Forgot password?",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.accentCyan
                        )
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

                Spacer(modifier = Modifier.height(18.dp))

                GlassPrimaryButton(
                    text = "Sign In",
                    onClick = { viewModel.login(onLoginSuccess) },
                    loading = state.isLoading,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Offline-first storage • Your credentials stay encrypted on this device",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textMuted,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))
            NexusAppFooter(compact = true)
        }
    }

    if (state.showForgotDialog) {
        var resetId by remember { mutableStateOf(state.identifier) }
        var newPass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { viewModel.showForgotPasswordDialog(false) },
            title = { Text("Reset Local Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Enter your Email or Employee ID and choose a new password (min 6 characters).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    GlassTextField(
                        value = resetId,
                        onValueChange = { resetId = it },
                        label = "Email or Employee ID"
                    )
                    GlassTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = "New Password",
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.resetPassword(resetId, newPass) }) {
                    Text("Update Password")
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
