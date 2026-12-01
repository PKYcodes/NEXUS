package com.nexus.attendance.feature.leave

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.WorkOff
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.domain.model.LeaveRequest
import com.nexus.attendance.domain.model.LeaveStatus
import com.nexus.attendance.domain.model.LeaveType
import com.nexus.attendance.ui.components.EmptyGlassState
import com.nexus.attendance.ui.components.GlassPrimaryButton
import com.nexus.attendance.ui.components.GlassSecondaryButton
import com.nexus.attendance.ui.components.GlassTextField
import com.nexus.attendance.ui.components.LiquidGlassCard
import com.nexus.attendance.ui.components.StatusPill
import com.nexus.attendance.ui.theme.NexusTheme
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveScreen(
    viewModel: LeaveViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = NexusTheme.glass

    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = glass.textPrimary
                    )
                }
                Column {
                    Text(
                        text = "Leave Management",
                        style = MaterialTheme.typography.headlineSmall,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "Apply for leave & track approval status",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
            }
        }

        // Apply Leave Form Card
        item {
            LiquidGlassCard(elevated = true) {
                Text(
                    text = "New Leave Request",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Leave Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    LeaveType.entries.forEach { type ->
                        FilterChip(
                            selected = state.selectedType == type,
                            onClick = { viewModel.selectType(type) },
                            label = { Text(type.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = glass.accentCyan.copy(alpha = 0.22f),
                                selectedLabelColor = glass.accentCyan
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassSecondaryButton(
                        text = "Start: ${DateTimeUtils.formatShortDate(state.startDate)}",
                        onClick = { pickingStartDate = true },
                        icon = Icons.Rounded.CalendarToday,
                        modifier = Modifier.weight(1f)
                    )
                    GlassSecondaryButton(
                        text = "End: ${DateTimeUtils.formatShortDate(state.endDate)}",
                        onClick = { pickingEndDate = true },
                        icon = Icons.Rounded.CalendarToday,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                GlassTextField(
                    value = state.reason,
                    onValueChange = viewModel::onReasonChange,
                    label = "Reason for Leave",
                    placeholder = "Briefly describe your leave request",
                    singleLine = false,
                    maxLines = 3
                )

                if (state.errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.statusWarning
                    )
                }

                if (state.successMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.successMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.statusSuccess
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                GlassPrimaryButton(
                    text = "Submit Leave Request",
                    onClick = viewModel::submitLeave,
                    loading = state.isSubmitting,
                    icon = Icons.Rounded.Send,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Text(
                text = "Leave History (${state.leaves.size})",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
        }

        if (state.leaves.isEmpty()) {
            item {
                EmptyGlassState(
                    icon = Icons.Rounded.WorkOff,
                    title = "No Leave Requests Yet",
                    message = "Submitted leave requests will appear here with real-time status updates."
                )
            }
        } else {
            items(state.leaves, key = { it.id }) { leave ->
                LeaveHistoryCard(
                    leave = leave,
                    onCancel = { viewModel.cancelLeave(leave.id) }
                )
            }
        }
    }

    if (pickingStartDate) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            viewModel.setStartDate(picked)
                        }
                        pickingStartDate = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (pickingEndDate) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.endDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            viewModel.setEndDate(picked)
                        }
                        pickingEndDate = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEndDate = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun LeaveHistoryCard(
    leave: LeaveRequest,
    onCancel: () -> Unit
) {
    val glass = NexusTheme.glass
    val pillColor = when (leave.status) {
        LeaveStatus.APPROVED -> glass.statusSuccess
        LeaveStatus.PENDING -> glass.statusAmber
        LeaveStatus.REJECTED -> glass.statusWarning
        LeaveStatus.CANCELLED -> glass.textMuted
    }

    LiquidGlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = leave.type.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
                Text(
                    text = "${DateTimeUtils.formatShortDate(leave.startDate)} → ${DateTimeUtils.formatShortDate(leave.endDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.accentCyan
                )
            }
            StatusPill(label = leave.status.label, color = pillColor)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = leave.reason,
            style = MaterialTheme.typography.bodyMedium,
            color = glass.textSecondary
        )

        if (leave.status == LeaveStatus.PENDING) {
            Spacer(modifier = Modifier.height(12.dp))
            GlassSecondaryButton(
                text = "Cancel Request",
                onClick = onCancel,
                icon = Icons.Rounded.Cancel,
                tint = glass.statusWarning,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
