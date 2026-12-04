package com.nexus.attendance.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.logic.SalaryCalculator
import com.nexus.attendance.ui.components.DutyNoteBanner
import com.nexus.attendance.ui.components.ProfileAvatar
import com.nexus.attendance.ui.components.AdvanceExpenseDialog
import com.nexus.attendance.ui.components.SalaryRulesDialog
import com.nexus.attendance.ui.components.EditAttendanceDialog
import com.nexus.attendance.ui.components.EditedRecordFooter
import com.nexus.attendance.ui.components.EmptyGlassState
import com.nexus.attendance.ui.components.GlassPrimaryButton
import com.nexus.attendance.ui.components.GlassSecondaryButton
import com.nexus.attendance.ui.components.LiquidGlassCard
import com.nexus.attendance.ui.components.LoadingGlassState
import com.nexus.attendance.ui.components.MetricGlassCard
import com.nexus.attendance.ui.components.StatusPill
import com.nexus.attendance.ui.theme.NexusCyan
import com.nexus.attendance.ui.theme.NexusDeepNavy
import com.nexus.attendance.ui.theme.NexusTheme
import com.nexus.attendance.ui.theme.NexusViolet
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToPunch: () -> Unit,
    onNavigateToCalendar: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToLeave: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = NexusTheme.glass
    val haptic = LocalHapticFeedback.current
    val today = LocalDate.now()
    val greeting = DateTimeUtils.greetingForHour(LocalTime.now().hour)

    var editingRecord by remember { mutableStateOf<AttendanceRecord?>(null) }
    var liveTick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.todayRecord?.checkOutMillis) {
        if (state.todayRecord != null && state.todayRecord?.checkOutMillis == null) {
            while (true) {
                liveTick = System.currentTimeMillis()
                kotlinx.coroutines.delay(30_000L)
            }
        }
    }
    var showSalaryRulesDialog by remember { mutableStateOf(false) }
    var showTxnDialog by remember { mutableStateOf(false) }

    if (state.isLoading) {
        LoadingGlassState("Loading dashboard...")
        return
    }

    val report = state.monthlyReport
    val todayRecord = state.todayRecord
    val punchLabel = when {
        todayRecord == null -> "Check In Now"
        todayRecord.checkOutMillis == null -> "Check Out Now"
        else -> "Shift Completed"
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProfileAvatar(
                        photoUrl = state.profile.photoUrl,
                        initials = state.profile.initials,
                        size = 48.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "$greeting,",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Text(
                            text = state.profile.fullName.ifBlank { "NEXUS Member" },
                            style = MaterialTheme.typography.titleLarge,
                            color = glass.textPrimary
                        )
                        Text(
                            text = DateTimeUtils.formatDateDisplay(today),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.accentCyan
                        )
                    }
                }
                IconButton(onClick = onNavigateToSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = glass.textPrimary
                    )
                }
            }
        }

        if (state.isDemoMode) {
            item {
                StatusPill(
                    label = "Demo Mode Active — Sample Records Included",
                    color = glass.statusAmber
                )
            }
        }

        item {
            LiquidGlassCard(elevated = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = "Today's Attendance",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        StatusPill(
                            label = todayRecord?.status?.label ?: "Not Punched Yet",
                            color = statusColorFor(todayRecord?.status)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Worked Today",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textMuted
                        )
                        Text(
                            text = DateTimeUtils.formatMinutesAsDuration(
                                when {
                                    todayRecord == null -> 0L
                                    todayRecord.checkOutMillis != null -> todayRecord.workedMinutes
                                    todayRecord.checkInMillis != null -> ((liveTick - todayRecord.checkInMillis) / 60_000L).coerceAtLeast(0L)
                                    else -> 0L
                                }
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = glass.textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text("Check-In", style = MaterialTheme.typography.bodySmall, color = glass.textMuted)
                        Text(
                            text = DateTimeUtils.formatEpochTime(todayRecord?.checkInMillis),
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Check-Out", style = MaterialTheme.typography.bodySmall, color = glass.textMuted)
                        Text(
                            text = DateTimeUtils.formatEpochTime(todayRecord?.checkOutMillis),
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary
                        )
                    }
                }

                DutyNoteBanner(note = todayRecord?.notes)

                Spacer(modifier = Modifier.height(18.dp))

                GlassPrimaryButton(
                    text = punchLabel,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onNavigateToPunch()
                    },
                    icon = Icons.Rounded.Fingerprint,
                    modifier = Modifier.fillMaxWidth()
                )

                if (todayRecord != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    GlassSecondaryButton(
                        text = "Edit Today's Duty / Note",
                        onClick = { editingRecord = todayRecord },
                        icon = Icons.Rounded.Edit,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (todayRecord?.isEdited == true) {
                    EditedRecordFooter(
                        editedAtMillis = todayRecord.editedAtMillis,
                        editReason = todayRecord.editReason
                    )
                }
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricGlassCard(
                    title = "Present Days",
                    value = "${(report?.presentDays ?: 0) + (report?.lateDays ?: 0)}",
                    subtitle = "${report?.lateDays ?: 0} late arrivals",
                    accentColor = glass.statusSuccess,
                    icon = Icons.Rounded.CheckCircle,
                    modifier = Modifier.weight(1f)
                )
                MetricGlassCard(
                    title = "Absent Days",
                    value = "${report?.absentDays ?: 0}",
                    subtitle = "${report?.leaveDays ?: 0} on leave",
                    accentColor = glass.statusWarning,
                    icon = Icons.Rounded.EventBusy,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricGlassCard(
                    title = "Attendance %",
                    value = "${report?.attendancePercentage ?: 0.0}%",
                    subtitle = DateTimeUtils.formatMonthYear(YearMonth.now()),
                    accentColor = glass.accentCyan,
                    icon = Icons.Rounded.Percent,
                    modifier = Modifier.weight(1f)
                )
                MetricGlassCard(
                    title = "Working Hours",
                    value = DateTimeUtils.formatMinutesAsDuration(report?.totalWorkedMinutes ?: 0L),
                    subtitle = "Avg ${DateTimeUtils.formatMinutesAsDuration(report?.averageWorkedMinutes ?: 0L)}/day",
                    accentColor = glass.accentViolet,
                    icon = Icons.Rounded.AccessTime,
                    modifier = Modifier.weight(1f)
                )
            }
        }


        // Streak & Month-End Earnings Pace Card
        item {
            LiquidGlassCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Streak",
                            tint = glass.statusAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "${state.currentStreakDays}-Day Duty Streak",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            Text(
                                text = "${state.remainingWorkingDays} working days left this month",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textMuted
                            )
                        }
                    }
                    StatusPill(
                        label = "Avg ${DateTimeUtils.formatMinutesAsDuration(report?.averageWorkedMinutes ?: 0L)}",
                        color = glass.accentCyan
                    )
                }

                state.salaryBreakdown?.let { sal ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(glass.accentViolet.copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.TrendingUp,
                                contentDescription = "Projected",
                                tint = glass.statusSuccess,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Projected Month-End Net",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                        Text(
                            text = SalaryCalculator.formatCurrency(state.projectedMonthEndSalary, sal.currencySymbol),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = glass.statusSuccess
                        )
                    }
                }
            }
        }

        // Salary Calculation Card right on Home
        state.salaryBreakdown?.let { sal ->
            item {
                LiquidGlassCard(elevated = true) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(glass.statusSuccess.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CurrencyRupee,
                                    contentDescription = "Salary",
                                    tint = glass.statusSuccess,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Estimated Salary",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = "${sal.basis.label} • ${SalaryCalculator.formatCurrency(sal.monthlySalary, sal.currencySymbol)}/mo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textMuted
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = SalaryCalculator.formatCurrency(sal.netInHandSalary, sal.currencySymbol),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = glass.statusSuccess
                            )
                            if (sal.totalAdvances > 0.0 || sal.totalExpenses > 0.0) {
                                Text(
                                    text = "Net In-Hand",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textMuted
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text("Paid Days", style = MaterialTheme.typography.bodySmall, color = glass.textMuted)
                            Text(
                                text = "${sal.totalPaidDays} d (${sal.paidWeeklyOffDays} Sun)",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Per Day", style = MaterialTheme.typography.bodySmall, color = glass.textMuted)
                            Text(
                                text = SalaryCalculator.formatCurrency(sal.perDayRate, sal.currencySymbol),
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.accentCyan
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Overtime", style = MaterialTheme.typography.bodySmall, color = glass.textMuted)
                            Text(
                                text = "${DateTimeUtils.formatMinutesAsDuration(sal.overtimeMinutes)} (${SalaryCalculator.formatCurrency(sal.overtimePay, sal.currencySymbol)})",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.accentViolet
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (sal.totalAdvances > 0.0 || sal.totalExpenses > 0.0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Advance: -${SalaryCalculator.formatCurrency(sal.totalAdvances, sal.currencySymbol)}  •  Kharcha: +${SalaryCalculator.formatCurrency(sal.totalExpenses, sal.currencySymbol)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.statusAmber
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        GlassSecondaryButton(
                            text = "Advance / Kharcha",
                            onClick = { showTxnDialog = true },
                            icon = Icons.Rounded.CurrencyRupee,
                            tint = glass.statusAmber,
                            modifier = Modifier.weight(1f)
                        )
                        GlassSecondaryButton(
                            text = "Rules",
                            onClick = { showSalaryRulesDialog = true },
                            icon = Icons.Rounded.Edit,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                }
            }
        }

        item {
            val pct = ((report?.attendancePercentage ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f)
            LiquidGlassCard {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Monthly Summary",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "${report?.totalWorkingDays ?: 0} tracked days",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.accentCyan
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { pct },
                    color = glass.accentCyan,
                    trackColor = glass.divider,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if ((report?.totalWorkingDays ?: 0) == 0) {
                        "No attendance logs saved for this month yet. Punch in to start tracking."
                    } else {
                        "Present: ${report?.presentDays ?: 0} • Late: ${report?.lateDays ?: 0} • Half Day: ${report?.halfDays ?: 0} • Leave: ${report?.leaveDays ?: 0}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }

        item {
            Text(
                text = "Quick Actions",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                QuickActionTile(
                    label = "Leave",
                    icon = Icons.Rounded.WorkOff,
                    accent = glass.accentViolet,
                    onClick = onNavigateToLeave,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = "History",
                    icon = Icons.Rounded.History,
                    accent = glass.accentCyan,
                    onClick = onNavigateToHistory,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = "Calendar",
                    icon = Icons.Rounded.CalendarMonth,
                    accent = glass.statusSuccess,
                    onClick = onNavigateToCalendar,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = "Reports",
                    icon = Icons.Rounded.Assessment,
                    accent = glass.statusAmber,
                    onClick = onNavigateToReports,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Recent Activity",
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
                Text(
                    text = "View All",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentCyan,
                    modifier = Modifier.clickable(onClick = onNavigateToHistory)
                )
            }
        }

        if (state.recentRecords.isEmpty()) {
            item {
                EmptyGlassState(
                    icon = Icons.Rounded.History,
                    title = "No Activity Recorded Yet",
                    message = "Your real attendance records will appear here after your first check-in. You can also enable Demo Mode in Settings to preview sample data.",
                    actionLabel = "Go to Punch Screen",
                    onAction = onNavigateToPunch
                )
            }
        } else {
            items(state.recentRecords, key = { it.id }) { record ->
                RecentAttendanceRow(
                    record = record,
                    onEditClick = { editingRecord = record }
                )
            }
        }
    }

    if (showTxnDialog) {
        AdvanceExpenseDialog(
            onDismiss = { showTxnDialog = false },
            onSave = { type, amount, note ->
                viewModel.addTransaction(type, amount, note)
                showTxnDialog = false
            }
        )
    }

    if (showSalaryRulesDialog) {
        SalaryRulesDialog(
            currentRules = state.salaryRules,
            onDismiss = { showSalaryRulesDialog = false },
            onSave = { updated ->
                viewModel.updateSalaryRules(updated)
                showSalaryRulesDialog = false
            }
        )
    }

    editingRecord?.let { target ->
        EditAttendanceDialog(
            date = target.date,
            existingRecord = target,
            rules = state.rules,
            recentSites = state.recentRecords.mapNotNull { it.siteName?.takeIf(String::isNotBlank) }.distinct(),
            recentNotes = state.recentRecords.mapNotNull { it.notes?.takeIf(String::isNotBlank) }.distinct(),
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

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = NexusTheme.glass
    val haptic = LocalHapticFeedback.current
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 8.dp),
        onClick = onClick
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = glass.textPrimary
            )
        }
    }
}

@Composable
fun RecentAttendanceRow(
    record: AttendanceRecord,
    onEditClick: (() -> Unit)? = null
) {
    val glass = NexusTheme.glass
    val haptic = LocalHapticFeedback.current
    LiquidGlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = DateTimeUtils.formatDateDisplay(record.date),
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
                    )
                    if (record.isDemo) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "DEMO",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.statusAmber
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "In: ${DateTimeUtils.formatEpochTime(record.checkInMillis)}  •  Out: ${DateTimeUtils.formatEpochTime(record.checkOutMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                val siteBadge = listOfNotNull(
                    record.siteName?.takeIf { it.isNotBlank() },
                    record.customDailyPay?.takeIf { it > 0.0 }?.let { "₹${it.toLong()}/d" }
                ).joinToString(" • ")
                if (siteBadge.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "🏢 $siteBadge",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.statusSuccess
                    )
                }
                if (!record.locationLabel.isNullOrBlank() && record.locationLabel != "Manual Edit") {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "📍 ${record.locationLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentCyan
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    StatusPill(
                        label = record.status.label,
                        color = statusColorFor(record.status)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = DateTimeUtils.formatMinutesAsDuration(record.workedMinutes),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textMuted
                    )
                }
                if (onEditClick != null) {
                    IconButton(onClick = onEditClick) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit Duty Record",
                            tint = glass.accentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        DutyNoteBanner(note = record.notes)
        if (record.isEdited) {
            EditedRecordFooter(
                editedAtMillis = record.editedAtMillis,
                editReason = record.editReason
            )
        }
    }
}

@Composable
fun statusColorFor(status: AttendanceStatus?): Color {
    val glass = NexusTheme.glass
    val haptic = LocalHapticFeedback.current
    return when (status) {
        AttendanceStatus.PRESENT -> glass.statusSuccess
        AttendanceStatus.CHECKED_IN -> glass.accentCyan
        AttendanceStatus.LATE -> glass.statusAmber
        AttendanceStatus.HALF_DAY -> glass.accentViolet
        AttendanceStatus.ABSENT -> glass.statusWarning
        AttendanceStatus.LEAVE -> glass.accentViolet
        AttendanceStatus.HOLIDAY -> glass.accentCyan
        AttendanceStatus.WEEKLY_OFF -> glass.textMuted
        null -> glass.textMuted
    }
}
