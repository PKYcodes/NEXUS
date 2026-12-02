package com.nexus.attendance.feature.history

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
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.feature.dashboard.RecentAttendanceRow
import com.nexus.attendance.ui.components.EditAttendanceDialog
import com.nexus.attendance.ui.components.EmptyGlassState
import com.nexus.attendance.ui.components.GlassTextField
import com.nexus.attendance.ui.theme.NexusTheme
import java.time.YearMonth

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = NexusTheme.glass
    val currentMonth = YearMonth.now()
    val previousMonth = currentMonth.minusMonths(1)
    var editingRecord by remember { mutableStateOf<AttendanceRecord?>(null) }

    val filterStatuses = listOf(
        AttendanceStatus.PRESENT,
        AttendanceStatus.LATE,
        AttendanceStatus.HALF_DAY,
        AttendanceStatus.ABSENT,
        AttendanceStatus.CHECKED_IN
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 12.dp)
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
                    text = "Attendance History",
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary
                )
                Text(
                    text = "${state.records.size} of ${state.totalCount} records • Tap edit on any day",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }

        GlassTextField(
            value = state.searchQuery,
            onValueChange = viewModel::onSearchChange,
            label = "Search by date, status, note, edited, or location",
            leadingIcon = Icons.Rounded.Search
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = state.selectedMonth == null,
                onClick = { viewModel.onMonthSelect(null) },
                label = { Text("All Dates") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = glass.accentCyan.copy(alpha = 0.22f),
                    selectedLabelColor = glass.accentCyan
                )
            )
            FilterChip(
                selected = state.selectedMonth == currentMonth,
                onClick = { viewModel.onMonthSelect(currentMonth) },
                label = { Text(DateTimeUtils.formatMonthYear(currentMonth)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = glass.accentCyan.copy(alpha = 0.22f),
                    selectedLabelColor = glass.accentCyan
                )
            )
            FilterChip(
                selected = state.selectedMonth == previousMonth,
                onClick = { viewModel.onMonthSelect(previousMonth) },
                label = { Text(DateTimeUtils.formatMonthYear(previousMonth)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = glass.accentCyan.copy(alpha = 0.22f),
                    selectedLabelColor = glass.accentCyan
                )
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            filterStatuses.forEach { status ->
                FilterChip(
                    selected = state.selectedStatus == status,
                    onClick = { viewModel.onStatusSelect(status) },
                    label = { Text(status.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = glass.accentViolet.copy(alpha = 0.24f),
                        selectedLabelColor = glass.accentViolet
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (state.records.isEmpty()) {
            EmptyGlassState(
                icon = Icons.Rounded.History,
                title = "No Matching Records",
                message = "Try adjusting your search or status filter, or punch in to log new attendance entries."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(state.records, key = { it.id }) { record ->
                    RecentAttendanceRow(
                        record = record,
                        onEditClick = { editingRecord = record }
                    )
                }
            }
        }
    }

    editingRecord?.let { target ->
        EditAttendanceDialog(
            date = target.date,
            existingRecord = target,
            rules = state.rules,
            onDismiss = { editingRecord = null },
            onSave = { inMillis, outMillis, overrideStatus, notes, siteName, customPay ->
                viewModel.editRecord(
                    date = target.date,
                    checkInMillis = inMillis,
                    checkOutMillis = outMillis,
                    overrideStatus = overrideStatus,
                    notes = notes,
                    siteName = siteName,
                    customDailyPay = customPay
                )
                editingRecord = null
            }
        )
    }
}
