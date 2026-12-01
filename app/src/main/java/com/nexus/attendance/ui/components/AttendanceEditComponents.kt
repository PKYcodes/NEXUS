package com.nexus.attendance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.ui.theme.NexusTheme
import java.time.LocalDate

/**
 * Displays an optional user-saved duty note (e.g., different company/site, early/late leave reason).
 */
@Composable
fun DutyNoteBanner(
    note: String?,
    modifier: Modifier = Modifier
) {
    if (note.isNullOrBlank()) return
    val glass = NexusTheme.glass
    Row(
        verticalAlignment = Alignment.Top,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(glass.accentCyan.copy(alpha = 0.10f))
            .border(1.dp, glass.accentCyan.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.StickyNote2,
            contentDescription = "Duty Note",
            tint = glass.accentCyan,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Note: $note",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textPrimary
        )
    }
}

/**
 * Frosted footer shown on every edited attendance record, clearly displaying
 * the "Edited" badge and exact edit date & time.
 */
@Composable
fun EditedRecordFooter(
    editedAtMillis: Long?,
    editReason: String? = null,
    modifier: Modifier = Modifier
) {
    val glass = NexusTheme.glass
    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = glass.divider)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(glass.statusAmber.copy(alpha = 0.12f))
                .border(1.dp, glass.statusAmber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.EditNote,
                contentDescription = "Edited",
                tint = glass.statusAmber,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Edited",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = glass.statusAmber
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "• ${DateTimeUtils.formatEpochDateTime(editedAtMillis)}",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
            )
        }
    }
}

/**
 * Reusable dialog to edit today's completed/active duty or any past date's attendance record,
 * including an optional Duty Note for company/site details or leave/shift reasons.
 */
@Composable
fun EditAttendanceDialog(
    date: LocalDate,
    existingRecord: AttendanceRecord?,
    onDismiss: () -> Unit,
    onSave: (
        checkInMillis: Long?,
        checkOutMillis: Long?,
        overrideStatus: AttendanceStatus?,
        notes: String?
    ) -> Unit
) {
    val glass = NexusTheme.glass
    val existingIn = DateTimeUtils.epochToLocalTime(existingRecord?.checkInMillis)
    val existingOut = DateTimeUtils.epochToLocalTime(existingRecord?.checkOutMillis)

    var inHour by remember(date, existingRecord) {
        mutableStateOf((existingIn?.hour ?: 9).toString().padStart(2, '0'))
    }
    var inMin by remember(date, existingRecord) {
        mutableStateOf((existingIn?.minute ?: 30).toString().padStart(2, '0'))
    }
    var outHour by remember(date, existingRecord) {
        mutableStateOf((existingOut?.hour ?: 18).toString().padStart(2, '0'))
    }
    var outMin by remember(date, existingRecord) {
        mutableStateOf((existingOut?.minute ?: 30).toString().padStart(2, '0'))
    }
    var selectedOverride by remember(date, existingRecord) {
        mutableStateOf<AttendanceStatus?>(null)
    }
    var noteText by remember(date, existingRecord) {
        mutableStateOf(existingRecord?.notes ?: existingRecord?.editReason.orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val statusOptions: List<AttendanceStatus?> = listOf(
        null,
        AttendanceStatus.PRESENT,
        AttendanceStatus.LATE,
        AttendanceStatus.HALF_DAY,
        AttendanceStatus.ABSENT,
        AttendanceStatus.LEAVE,
        AttendanceStatus.HOLIDAY
    )

    val requiresTimes = selectedOverride == null ||
        selectedOverride == AttendanceStatus.PRESENT ||
        selectedOverride == AttendanceStatus.LATE ||
        selectedOverride == AttendanceStatus.HALF_DAY

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (existingRecord != null) "Edit Duty Record" else "Add / Edit Past Duty",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = DateTimeUtils.formatDateDisplay(date),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.accentCyan
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Status (Auto calculates from shift rules)",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    statusOptions.forEach { option ->
                        FilterChip(
                            selected = selectedOverride == option,
                            onClick = {
                                selectedOverride = option
                                validationError = null
                            },
                            label = { Text(option?.label ?: "Auto (Rules)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = glass.accentCyan.copy(alpha = 0.22f),
                                selectedLabelColor = glass.accentCyan
                            )
                        )
                    }
                }

                if (requiresTimes) {
                    Text("Check-In Time (24-hour)", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassTextField(
                            value = inHour,
                            onValueChange = {
                                inHour = it.filter(Char::isDigit).take(2)
                                validationError = null
                            },
                            label = "Hour (0–23)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        GlassTextField(
                            value = inMin,
                            onValueChange = {
                                inMin = it.filter(Char::isDigit).take(2)
                                validationError = null
                            },
                            label = "Min (0–59)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Check-Out Time (24-hour)", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassTextField(
                            value = outHour,
                            onValueChange = {
                                outHour = it.filter(Char::isDigit).take(2)
                                validationError = null
                            },
                            label = "Hour (0–23)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        GlassTextField(
                            value = outMin,
                            onValueChange = {
                                outMin = it.filter(Char::isDigit).take(2)
                                validationError = null
                            },
                            label = "Min (0–59)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                GlassTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = "Duty Note (Optional)",
                    placeholder = "e.g. Worked at another company/site, early/late leave reason...",
                    singleLine = false,
                    maxLines = 3
                )

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.statusWarning
                    )
                }

                Text(
                    text = "Leave Note blank for normal duty. Saving marks this record as Edited with today's date & time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textMuted
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!requiresTimes) {
                        onSave(null, null, selectedOverride, noteText)
                        return@TextButton
                    }
                    val ih = inHour.toIntOrNull()
                    val im = inMin.toIntOrNull()
                    val oh = outHour.toIntOrNull()
                    val om = outMin.toIntOrNull()
                    if (ih == null || ih !in 0..23 || im == null || im !in 0..59) {
                        validationError = "Enter a valid Check-In time (00:00 – 23:59)."
                        return@TextButton
                    }
                    if (oh == null || oh !in 0..23 || om == null || om !in 0..59) {
                        validationError = "Enter a valid Check-Out time (00:00 – 23:59)."
                        return@TextButton
                    }
                    val inMillis = DateTimeUtils.toEpochMillis(date, ih, im)
                    val outMillis = DateTimeUtils.toEpochMillis(date, oh, om)
                    if (outMillis <= inMillis) {
                        validationError = "Check-Out time must be after Check-In time."
                        return@TextButton
                    }
                    onSave(inMillis, outMillis, selectedOverride, noteText)
                }
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
