package com.nexus.attendance.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.nexus.attendance.ui.components.GlassPrimaryButton
import java.time.YearMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.CalendarDayCell
import com.nexus.attendance.feature.dashboard.statusColorFor
import com.nexus.attendance.ui.components.DutyNoteBanner
import com.nexus.attendance.ui.components.EditAttendanceDialog
import com.nexus.attendance.ui.components.EditedRecordFooter
import com.nexus.attendance.ui.components.GlassSecondaryButton
import com.nexus.attendance.ui.components.LiquidGlassCard
import com.nexus.attendance.ui.components.StatusPill
import com.nexus.attendance.ui.theme.NexusTheme
import java.time.LocalDate

@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = NexusTheme.glass
    val weekdays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    var showEditDialog by remember { mutableStateOf(false) }
    var showBulkFillDialog by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Attendance Calendar",
                style = MaterialTheme.typography.headlineMedium,
                color = glass.textPrimary
            )
            GlassSecondaryButton(
                text = "Bulk Fill",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showBulkFillDialog = true
                },
                icon = Icons.Rounded.AutoAwesome
            )
        }

        LiquidGlassCard(elevated = true, contentPadding = PaddingValues(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = viewModel::previousMonth) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous Month",
                        tint = glass.textPrimary
                    )
                }
                Text(
                    text = DateTimeUtils.formatMonthYear(state.displayedMonth),
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
                IconButton(onClick = viewModel::nextMonth) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next Month",
                        tint = glass.textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { day ->
                    Text(
                        text = day,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val rows = state.cells.chunked(7)
            rows.forEach { week ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                ) {
                    week.forEach { cell ->
                        CalendarCellView(
                            cell = cell,
                            selected = cell.date == state.selectedDate,
                            onClick = { viewModel.selectDate(cell.date) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()
            ) {
                LegendDot("Present", glass.statusSuccess)
                LegendDot("Late", glass.statusAmber)
                LegendDot("Absent", glass.statusWarning)
                LegendDot("Leave", glass.accentViolet)
                LegendDot("Holiday", glass.accentCyan)
            }
        }

        if (state.statusMessage != null) {
            Text(
                text = state.statusMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = glass.statusSuccess
            )
        }
        if (state.errorMessage != null) {
            Text(
                text = state.errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = glass.statusWarning
            )
        }

        state.selectedCell?.let { cell ->
            val canEditDate = !cell.date.isAfter(LocalDate.now())
            LiquidGlassCard {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = DateTimeUtils.formatDateDisplay(cell.date),
                            style = MaterialTheme.typography.titleLarge,
                            color = glass.textPrimary
                        )
                        if (cell.holidayName != null) {
                            Text(
                                text = cell.holidayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.accentCyan
                            )
                        }
                    }
                    StatusPill(
                        label = cell.status?.label ?: "Upcoming",
                        color = statusColorFor(cell.status)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val record = cell.record
                val leave = cell.leaveRequest
                when {
                    record != null -> {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            DetailItem("Check-In", DateTimeUtils.formatEpochTime(record.checkInMillis))
                            DetailItem("Check-Out", DateTimeUtils.formatEpochTime(record.checkOutMillis))
                            DetailItem("Worked", DateTimeUtils.formatMinutesAsDuration(record.workedMinutes))
                        }
                        if (!record.locationLabel.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Location: ${record.locationLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                        DutyNoteBanner(note = record.notes)
                        if (record.isDemo) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Sample record (Demo Mode)",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.statusAmber
                            )
                        }
                    }
                    leave != null -> {
                        Text(
                            text = "${leave.type.label} (${leave.status.label})",
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.accentViolet
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = leave.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary
                        )
                    }
                    cell.status == AttendanceStatus.WEEKLY_OFF -> {
                        Text(
                            text = "Configured weekly off day.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary
                        )
                    }
                    cell.holidayName != null -> {
                        Text(
                            text = "Public / Company Holiday: ${cell.holidayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary
                        )
                    }
                    else -> {
                        Text(
                            text = "No punch record saved for this date.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary
                        )
                    }
                }

                if (canEditDate) {
                    Spacer(modifier = Modifier.height(14.dp))
                    GlassSecondaryButton(
                        text = if (record != null) "Edit Duty / Note" else "Add / Edit Past Duty",
                        onClick = { showEditDialog = true },
                        icon = Icons.Rounded.Edit,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (record?.isEdited == true) {
                    EditedRecordFooter(
                        editedAtMillis = record.editedAtMillis,
                        editReason = record.editReason
                    )
                }
            }
        }
    }

    val activeCell = state.selectedCell
    if (showEditDialog && activeCell != null) {
        EditAttendanceDialog(
            date = activeCell.date,
            existingRecord = activeCell.record,
            rules = state.rules,
            recentSites = state.cells.mapNotNull { it.record?.siteName?.takeIf(String::isNotBlank) }.distinct(),
            recentNotes = state.cells.mapNotNull { it.record?.notes?.takeIf(String::isNotBlank) }.distinct(),
            onDismiss = { showEditDialog = false },
            onSave = { inMillis, outMillis, overrideStatus, notes, siteName, customPay ->
                viewModel.editDateRecord(
                    date = activeCell.date,
                    checkInMillis = inMillis,
                    checkOutMillis = outMillis,
                    overrideStatus = overrideStatus,
                    notes = notes,
                    siteName = siteName,
                    customDailyPay = customPay
                )
                showEditDialog = false
            }
        )
    }

    if (showBulkFillDialog) {
        BulkFillAttendanceDialog(
            displayedMonth = state.displayedMonth,
            recentSites = state.cells.mapNotNull { it.record?.siteName?.takeIf(String::isNotBlank) }.distinct(),
            recentNotes = state.cells.mapNotNull { it.record?.notes?.takeIf(String::isNotBlank) }.distinct(),
            onDismiss = { showBulkFillDialog = false },
            onApply = { start, end, status, site, note, skipOffs, skipExisting ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.bulkFillRange(
                    startDate = start,
                    endDate = end,
                    status = status,
                    siteName = site,
                    notes = note,
                    skipWeeklyOffs = skipOffs,
                    skipExisting = skipExisting
                )
                showBulkFillDialog = false
            }
        )
    }
}

@Composable
private fun BulkFillAttendanceDialog(
    displayedMonth: YearMonth,
    recentSites: List<String>,
    recentNotes: List<String>,
    onDismiss: () -> Unit,
    onApply: (
        startDate: LocalDate,
        endDate: LocalDate,
        status: AttendanceStatus,
        siteName: String?,
        notes: String?,
        skipWeeklyOffs: Boolean,
        skipExisting: Boolean
    ) -> Unit
) {
    val glass = NexusTheme.glass
    val today = LocalDate.now()
    val defaultEnd = if (displayedMonth == YearMonth.from(today)) today else displayedMonth.atEndOfMonth().let { if (it.isAfter(today)) today else it }
    val defaultStart = displayedMonth.atDay(1).let { if (it.isAfter(defaultEnd)) defaultEnd else it }

    var startDate by remember { mutableStateOf(defaultStart) }
    var endDate by remember { mutableStateOf(defaultEnd) }
    var selectedStatus by remember { mutableStateOf(AttendanceStatus.PRESENT) }
    var siteText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var skipWeeklyOffs by remember { mutableStateOf(true) }
    var skipExisting by remember { mutableStateOf(true) }

    val statusChoices = listOf(
        AttendanceStatus.PRESENT,
        AttendanceStatus.HALF_DAY,
        AttendanceStatus.ABSENT,
        AttendanceStatus.LEAVE
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glass.glassElevated,
        title = {
            Text(
                text = "Bulk Fill Past Days",
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Quick Presets",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textMuted
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = startDate == today.minusDays(6) && endDate == today,
                        onClick = {
                            startDate = today.minusDays(6)
                            endDate = today
                        },
                        label = { Text("Last 7 Days") }
                    )
                    FilterChip(
                        selected = startDate == YearMonth.from(today).atDay(1) && endDate == today,
                        onClick = {
                            startDate = YearMonth.from(today).atDay(1)
                            endDate = today
                        },
                        label = { Text("This Month") }
                    )
                    val prevMonth = YearMonth.from(today).minusMonths(1)
                    FilterChip(
                        selected = startDate == prevMonth.atDay(1) && endDate == prevMonth.atEndOfMonth(),
                        onClick = {
                            startDate = prevMonth.atDay(1)
                            endDate = prevMonth.atEndOfMonth()
                        },
                        label = { Text("Last Month") }
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("From", style = MaterialTheme.typography.labelSmall, color = glass.textMuted)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { startDate = startDate.minusDays(1) }) { Text("-") }
                            Text(
                                text = DateTimeUtils.formatShortDate(startDate),
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textPrimary
                            )
                            TextButton(onClick = {
                                val next = startDate.plusDays(1)
                                if (!next.isAfter(endDate)) startDate = next
                            }) { Text("+") }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("To", style = MaterialTheme.typography.labelSmall, color = glass.textMuted)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                val prev = endDate.minusDays(1)
                                if (!prev.isBefore(startDate)) endDate = prev
                            }) { Text("-") }
                            Text(
                                text = DateTimeUtils.formatShortDate(endDate),
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textPrimary
                            )
                            TextButton(onClick = {
                                val next = endDate.plusDays(1)
                                if (!next.isAfter(today)) endDate = next
                            }) { Text("+") }
                        }
                    }
                }

                Text("Status", style = MaterialTheme.typography.labelMedium, color = glass.textMuted)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    statusChoices.forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = glass.accentCyan.copy(alpha = 0.24f),
                                selectedLabelColor = glass.accentCyan
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = siteText,
                    onValueChange = { siteText = it },
                    label = { Text("Site / Location (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (recentSites.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        recentSites.take(5).forEach { s ->
                            FilterChip(
                                selected = siteText == s,
                                onClick = { siteText = s },
                                label = { Text(s) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Duty Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (recentNotes.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        recentNotes.take(4).forEach { n ->
                            FilterChip(
                                selected = noteText == n,
                                onClick = { noteText = n },
                                label = { Text(n) }
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = skipWeeklyOffs, onCheckedChange = { skipWeeklyOffs = it })
                    Text(
                        text = "Skip Weekly Offs (Sundays)",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textPrimary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = skipExisting, onCheckedChange = { skipExisting = it })
                    Text(
                        text = "Skip Already Marked Days",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textPrimary
                    )
                }
            }
        },
        confirmButton = {
            GlassPrimaryButton(
                text = "Apply Bulk Fill",
                onClick = {
                    onApply(
                        startDate,
                        endDate,
                        selectedStatus,
                        siteText.ifBlank { null },
                        noteText.ifBlank { null },
                        skipWeeklyOffs,
                        skipExisting
                    )
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = glass.textSecondary)
            }
        }
    )
}

@Composable
private fun CalendarCellView(
    cell: CalendarDayCell,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = NexusTheme.glass
    val dotColor = if (cell.isCurrentMonth && cell.status != null) statusColorFor(cell.status) else Color.Transparent

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    selected -> glass.accentCyan.copy(alpha = 0.22f)
                    cell.isToday -> glass.accentViolet.copy(alpha = 0.18f)
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (selected || cell.isToday) 1.dp else 0.dp,
                color = if (selected) glass.accentCyan else if (cell.isToday) glass.accentViolet else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(enabled = cell.isCurrentMonth, onClick = onClick)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = cell.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (selected || cell.isToday) FontWeight.Bold else FontWeight.Medium,
                color = if (cell.isCurrentMonth) glass.textPrimary else glass.textMuted.copy(alpha = 0.35f)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                if (cell.isCurrentMonth && cell.record?.isEdited == true) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(glass.statusAmber)
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    val glass = NexusTheme.glass
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
    }
}

@Composable
private fun DetailItem(label: String, value: String) {
    val glass = NexusTheme.glass
    Column {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = glass.textMuted)
        Text(text = value, style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
    }
}
