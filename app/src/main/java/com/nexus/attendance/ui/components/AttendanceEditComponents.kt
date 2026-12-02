package com.nexus.attendance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.ui.theme.NexusTheme
import java.time.LocalDate

/**
 * Clean 12-hour (AM / PM) time input row used in both EditAttendanceDialog and Settings Rules.
 */
@Composable
fun Time12hPickerRow(
    label: String,
    hour12Text: String,
    onHour12Change: (String) -> Unit,
    minuteText: String,
    onMinuteChange: (String) -> Unit,
    isPm: Boolean,
    onAmPmChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = NexusTheme.glass
    Column(modifier = modifier.fillMaxWidth()) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GlassTextField(
                value = hour12Text,
                onValueChange = { onHour12Change(it.filter(Char::isDigit).take(2)) },
                label = "Hr (1–12)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            GlassTextField(
                value = minuteText,
                onValueChange = { onMinuteChange(it.filter(Char::isDigit).take(2)) },
                label = "Min",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.glassFill)
                    .border(1.dp, glass.glassBorderTop.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(3.dp)
            ) {
                AmPmPill(
                    text = "AM",
                    selected = !isPm,
                    onClick = { onAmPmChange(false) }
                )
                AmPmPill(
                    text = "PM",
                    selected = isPm,
                    onClick = { onAmPmChange(true) }
                )
            }
        }
    }
}

@Composable
private fun AmPmPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val glass = NexusTheme.glass
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) glass.accentCyan.copy(alpha = 0.28f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) glass.accentCyan else glass.textMuted
        )
    }
}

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
 * Reusable 12-hour AM/PM dialog to edit today's completed/active duty or any past date's record.
 * Defaults automatically to the user's configured [rules] shift start and end time.
 */
@Composable
fun EditAttendanceDialog(
    date: LocalDate,
    existingRecord: AttendanceRecord?,
    rules: AttendanceRules = AttendanceRules(),
    recentSites: List<String> = emptyList(),
    recentNotes: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        checkInMillis: Long?,
        checkOutMillis: Long?,
        overrideStatus: AttendanceStatus?,
        notes: String?,
        siteName: String?,
        customDailyPay: Double?
    ) -> Unit
) {
    val glass = NexusTheme.glass
    val existingIn = DateTimeUtils.epochToLocalTime(existingRecord?.checkInMillis)
    val existingOut = DateTimeUtils.epochToLocalTime(existingRecord?.checkOutMillis)

    val defaultIn12 = DateTimeUtils.from24Hour(
        hour24 = existingIn?.hour ?: rules.officeStartHour,
        minute = existingIn?.minute ?: rules.officeStartMinute
    )
    val defaultOut12 = DateTimeUtils.from24Hour(
        hour24 = existingOut?.hour ?: rules.officeEndHour,
        minute = existingOut?.minute ?: rules.officeEndMinute
    )

    var inHour12 by remember(date, existingRecord, rules) {
        mutableStateOf(defaultIn12.hour12.toString().padStart(2, '0'))
    }
    var inMin by remember(date, existingRecord, rules) {
        mutableStateOf(defaultIn12.minute.toString().padStart(2, '0'))
    }
    var inIsPm by remember(date, existingRecord, rules) {
        mutableStateOf(defaultIn12.isPm)
    }

    var outHour12 by remember(date, existingRecord, rules) {
        mutableStateOf(defaultOut12.hour12.toString().padStart(2, '0'))
    }
    var outMin by remember(date, existingRecord, rules) {
        mutableStateOf(defaultOut12.minute.toString().padStart(2, '0'))
    }
    var outIsPm by remember(date, existingRecord, rules) {
        mutableStateOf(defaultOut12.isPm)
    }

    var selectedOverride by remember(date, existingRecord) {
        mutableStateOf(
            if (existingRecord?.status == AttendanceStatus.CHECKED_IN && existingRecord.checkOutMillis == null) {
                AttendanceStatus.CHECKED_IN
            } else {
                null
            }
        )
    }
    var noteText by remember(date, existingRecord) {
        mutableStateOf(existingRecord?.notes ?: existingRecord?.editReason.orEmpty())
    }
    var siteNameText by remember(date, existingRecord) {
        mutableStateOf(existingRecord?.siteName.orEmpty())
    }
    var customPayText by remember(date, existingRecord) {
        mutableStateOf(existingRecord?.customDailyPay?.toLong()?.toString().orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val statusOptions: List<AttendanceStatus?> = listOf(
        null,
        AttendanceStatus.CHECKED_IN,
        AttendanceStatus.PRESENT,
        AttendanceStatus.LATE,
        AttendanceStatus.HALF_DAY,
        AttendanceStatus.ABSENT,
        AttendanceStatus.LEAVE,
        AttendanceStatus.HOLIDAY
    )

    val isStillCheckedIn = selectedOverride == AttendanceStatus.CHECKED_IN
    val requiresCheckIn = selectedOverride == null ||
        isStillCheckedIn ||
        selectedOverride == AttendanceStatus.PRESENT ||
        selectedOverride == AttendanceStatus.LATE ||
        selectedOverride == AttendanceStatus.HALF_DAY
    val requiresCheckOut = requiresCheckIn && !isStillCheckedIn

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
                verticalArrangement = Arrangement.spacedBy(12.dp),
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

                if (requiresCheckIn) {
                    Time12hPickerRow(
                        label = "Check-In Time (12-hour AM / PM)",
                        hour12Text = inHour12,
                        onHour12Change = {
                            inHour12 = it
                            validationError = null
                        },
                        minuteText = inMin,
                        onMinuteChange = {
                            inMin = it
                            validationError = null
                        },
                        isPm = inIsPm,
                        onAmPmChange = {
                            inIsPm = it
                            validationError = null
                        }
                    )

                    if (requiresCheckOut) {
                    Time12hPickerRow(
                        label = "Check-Out Time (12-hour AM / PM)",
                        hour12Text = outHour12,
                        onHour12Change = {
                            outHour12 = it
                            validationError = null
                        },
                        minuteText = outMin,
                        onMinuteChange = {
                            outMin = it
                            validationError = null
                        },
                        isPm = outIsPm,
                        onAmPmChange = {
                            outIsPm = it
                            validationError = null
                        }
                    )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTextField(
                        value = siteNameText,
                        onValueChange = { siteNameText = it },
                        label = "Company / Site (Opt.)",
                        placeholder = "e.g. Alipur",
                        modifier = Modifier.weight(1.2f)
                    )
                    GlassTextField(
                        value = customPayText,
                        onValueChange = { customPayText = it.filter(Char::isDigit).take(6) },
                        label = "Day Pay ₹ (Opt.)",
                        placeholder = "Auto",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                val siteSuggestions = (recentSites + listOf("Main Office", "Field Site")).distinct().take(5)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    siteSuggestions.forEach { suggestion ->
                        FilterChip(
                            selected = siteNameText.equals(suggestion, ignoreCase = true),
                            onClick = { siteNameText = suggestion },
                            label = { Text(suggestion) }
                        )
                    }
                }

                GlassTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = "Duty Note (Optional)",
                    placeholder = "e.g. Early/late leave reason or extra work details...",
                    singleLine = false,
                    maxLines = 3
                )

                val noteSuggestions = (recentNotes + listOf("Early leave", "Overtime", "Holiday", "Sunday")).distinct().take(5)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    noteSuggestions.forEach { quickNote ->
                        FilterChip(
                            selected = noteText.equals(quickNote, ignoreCase = true),
                            onClick = { noteText = quickNote },
                            label = { Text(quickNote) }
                        )
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.statusWarning
                    )
                }

                Text(
                    text = "Defaults follow your Settings shift (${DateTimeUtils.formatTime24(rules.officeStartHour, rules.officeStartMinute)} – ${DateTimeUtils.formatTime24(rules.officeEndHour, rules.officeEndMinute)}). Saving marks this record as Edited.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textMuted
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!requiresCheckIn) {
                        onSave(null, null, selectedOverride, noteText, siteNameText, customPayText.toDoubleOrNull())
                        return@TextButton
                    }
                    val ih12 = inHour12.toIntOrNull()
                    val im = inMin.toIntOrNull()
                    if (ih12 == null || ih12 !in 1..12 || im == null || im !in 0..59) {
                        validationError = "Enter a valid Check-In time (1–12 hr, 00–59 min)."
                        return@TextButton
                    }
                    val inHour24 = DateTimeUtils.to24Hour(ih12, inIsPm)
                    val inMillis = DateTimeUtils.toEpochMillis(date, inHour24, im)
                    if (!requiresCheckOut) {
                        onSave(inMillis, null, AttendanceStatus.CHECKED_IN, noteText, siteNameText, customPayText.toDoubleOrNull())
                        return@TextButton
                    }
                    val oh12 = outHour12.toIntOrNull()
                    val om = outMin.toIntOrNull()
                    if (oh12 == null || oh12 !in 1..12 || om == null || om !in 0..59) {
                        validationError = "Enter a valid Check-Out time (1–12 hr, 00–59 min)."
                        return@TextButton
                    }
                    val outHour24 = DateTimeUtils.to24Hour(oh12, outIsPm)
                    val outMillis = DateTimeUtils.toEpochMillis(date, outHour24, om)
                    if (outMillis <= inMillis) {
                        validationError = "Check-Out time must be after Check-In time."
                        return@TextButton
                    }
                    onSave(inMillis, outMillis, selectedOverride, noteText, siteNameText, customPayText.toDoubleOrNull())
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
