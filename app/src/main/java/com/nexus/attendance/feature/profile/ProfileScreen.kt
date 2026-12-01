package com.nexus.attendance.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.attendance.ui.components.GlassPrimaryButton
import com.nexus.attendance.ui.components.GlassSecondaryButton
import com.nexus.attendance.ui.components.GlassTextField
import com.nexus.attendance.ui.components.LiquidGlassCard
import com.nexus.attendance.ui.components.NexusAppFooter
import com.nexus.attendance.ui.theme.NexusCyan
import com.nexus.attendance.ui.theme.NexusDeepNavy
import com.nexus.attendance.ui.theme.NexusTheme
import com.nexus.attendance.ui.theme.NexusViolet

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onNavigateToSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = NexusTheme.glass
    val profile = state.profile

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Employee Profile",
                style = MaterialTheme.typography.headlineMedium,
                color = glass.textPrimary
            )
            IconButton(onClick = onNavigateToSettings) {
                Icon(Icons.Rounded.Settings, "Settings", tint = glass.textPrimary)
            }
        }

        // Identity Hero Card
        LiquidGlassCard(elevated = true) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(NexusCyan, NexusViolet)))
                ) {
                    Text(
                        text = profile.initials,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = NexusDeepNavy
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = profile.fullName.ifBlank { "NEXUS Employee" },
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary
                )
                Text(
                    text = "${profile.designation.ifBlank { "Team Member" }} • ${profile.department.ifBlank { "Operations" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.accentCyan
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ID: ${profile.employeeId.ifBlank { "Not Assigned" }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textMuted
                )
            }
        }

        if (state.savedMessage != null) {
            Text(
                text = state.savedMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = glass.statusSuccess
            )
        }

        if (state.isEditing) {
            LiquidGlassCard {
                Text(
                    text = "Edit Profile Details",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassTextField(value = state.draftName, onValueChange = viewModel::onNameChange, label = "Full Name")
                    GlassTextField(value = state.draftDepartment, onValueChange = viewModel::onDepartmentChange, label = "Department")
                    GlassTextField(value = state.draftDesignation, onValueChange = viewModel::onDesignationChange, label = "Designation")
                    GlassTextField(value = state.draftEmail, onValueChange = viewModel::onEmailChange, label = "Work Email")
                    GlassTextField(value = state.draftPhone, onValueChange = viewModel::onPhoneChange, label = "Phone Number")
                    GlassTextField(value = state.draftLocation, onValueChange = viewModel::onLocationChange, label = "Office Location")
                }

                if (state.errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.statusWarning
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassSecondaryButton(
                        text = "Cancel",
                        onClick = viewModel::cancelEditing,
                        modifier = Modifier.weight(1f)
                    )
                    GlassPrimaryButton(
                        text = "Save",
                        onClick = viewModel::saveProfile,
                        icon = Icons.Rounded.Save,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            LiquidGlassCard {
                ProfileInfoRow(Icons.Rounded.Badge, "Employee ID", profile.employeeId.ifBlank { "Not set" })
                HorizontalDivider(color = glass.divider, modifier = Modifier.padding(vertical = 10.dp))
                ProfileInfoRow(Icons.Rounded.Business, "Department", profile.department.ifBlank { "Not set" })
                HorizontalDivider(color = glass.divider, modifier = Modifier.padding(vertical = 10.dp))
                ProfileInfoRow(Icons.Rounded.Work, "Designation", profile.designation.ifBlank { "Not set" })
                HorizontalDivider(color = glass.divider, modifier = Modifier.padding(vertical = 10.dp))
                ProfileInfoRow(Icons.Rounded.Email, "Email", profile.email.ifBlank { "Not set" })
                HorizontalDivider(color = glass.divider, modifier = Modifier.padding(vertical = 10.dp))
                ProfileInfoRow(Icons.Rounded.Phone, "Phone", profile.phone.ifBlank { "Not set" })
                HorizontalDivider(color = glass.divider, modifier = Modifier.padding(vertical = 10.dp))
                ProfileInfoRow(Icons.Rounded.LocationOn, "Office Location", profile.officeLocation.ifBlank { "Not set" })

                Spacer(modifier = Modifier.height(18.dp))
                GlassPrimaryButton(
                    text = "Edit Profile",
                    onClick = viewModel::startEditing,
                    icon = Icons.Rounded.Edit,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        NexusAppFooter(compact = true)
    }
}

@Composable
private fun ProfileInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    val glass = NexusTheme.glass
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = glass.accentCyan,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = glass.textMuted)
            Text(text = value, style = MaterialTheme.typography.bodyLarge, color = glass.textPrimary)
        }
    }
}
