package com.nexus.attendance.feature.reports

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.domain.logic.SalaryCalculator
import com.nexus.attendance.ui.components.GlassPrimaryButton
import com.nexus.attendance.ui.components.GlassSecondaryButton
import com.nexus.attendance.domain.model.TransactionType
import com.nexus.attendance.ui.components.AdvanceExpenseDialog
import com.nexus.attendance.ui.components.LiquidGlassCard
import com.nexus.attendance.ui.theme.NexusTheme

@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = NexusTheme.glass
    val monthly = state.monthlyReport
    val yearly = state.yearlyReport
    var showAddTxnDialog by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp)
    ) {
        Text(
            text = "Analytics & Reports",
            style = MaterialTheme.typography.headlineMedium,
            color = glass.textPrimary
        )

        // Monthly / Yearly Segmented Toggle
        LiquidGlassCard(cornerRadius = 18.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                PeriodTab(
                    label = "Monthly",
                    selected = state.mode == ReportPeriodMode.MONTHLY,
                    onClick = { viewModel.setMode(ReportPeriodMode.MONTHLY) },
                    modifier = Modifier.weight(1f)
                )
                PeriodTab(
                    label = "Yearly",
                    selected = state.mode == ReportPeriodMode.YEARLY,
                    onClick = { viewModel.setMode(ReportPeriodMode.YEARLY) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Period Selector
        LiquidGlassCard(cornerRadius = 18.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = { viewModel.shiftPeriod(-1) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous", tint = glass.textPrimary)
                }
                Text(
                    text = if (state.mode == ReportPeriodMode.MONTHLY) {
                        DateTimeUtils.formatMonthYear(state.selectedMonth)
                    } else {
                        "Year ${state.selectedYear}"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
                IconButton(onClick = { viewModel.shiftPeriod(1) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next", tint = glass.textPrimary)
                }
            }
        }

        if (state.mode == ReportPeriodMode.MONTHLY && monthly != null) {
            // Donut Chart & Breakdown
            LiquidGlassCard(elevated = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AttendanceRingChart(
                        percentage = monthly.attendancePercentage.toFloat(),
                        present = monthly.presentDays,
                        late = monthly.lateDays,
                        absent = monthly.absentDays,
                        leave = monthly.leaveDays
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        ReportStatRow("Present", "${monthly.presentDays} d", glass.statusSuccess)
                        ReportStatRow("Late", "${monthly.lateDays} d", glass.statusAmber)
                        ReportStatRow("Half Day", "${monthly.halfDays} d", glass.accentViolet)
                        ReportStatRow("Absent", "${monthly.absentDays} d", glass.statusWarning)
                        ReportStatRow("Leave", "${monthly.leaveDays} d", glass.accentCyan)
                    }
                }
            }

            // Working Hours Card
            LiquidGlassCard {
                Text(
                    text = "Working Hours Summary",
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text("Total Hours", style = MaterialTheme.typography.bodySmall, color = glass.textMuted)
                        Text(
                            text = DateTimeUtils.formatMinutesAsDuration(monthly.totalWorkedMinutes),
                            style = MaterialTheme.typography.headlineSmall,
                            color = glass.accentCyan
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Daily Average", style = MaterialTheme.typography.bodySmall, color = glass.textMuted)
                        Text(
                            text = DateTimeUtils.formatMinutesAsDuration(monthly.averageWorkedMinutes),
                            style = MaterialTheme.typography.headlineSmall,
                            color = glass.accentViolet
                        )
                    }
                }
            }

                        // Monthly Salary Calculation Breakdown Card
            state.salaryBreakdown?.let { sal ->
                LiquidGlassCard(elevated = true) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text("Salary Calculation", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                            Text(
                                text = "${sal.basis.label} (${sal.divisorDays}d) • ${sal.sundaysInMonth} Sundays",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textMuted
                            )
                        }
                        Text(
                            text = SalaryCalculator.formatCurrency(sal.estimatedTotalSalary, sal.currencySymbol),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = glass.statusSuccess
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    ReportStatRow("Monthly Package", SalaryCalculator.formatCurrency(sal.monthlySalary, sal.currencySymbol), glass.accentCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    ReportStatRow("Per Day / Per Hour", "${SalaryCalculator.formatCurrency(sal.perDayRate, sal.currencySymbol)}/d • ${SalaryCalculator.formatCurrency(sal.perHourRate, sal.currencySymbol)}/hr", glass.accentViolet)
                    Spacer(modifier = Modifier.height(6.dp))
                    ReportStatRow("Worked Pay Days", "${sal.workedPayDays} d", glass.statusSuccess)
                    Spacer(modifier = Modifier.height(6.dp))
                    ReportStatRow("Paid Sundays / Weekly Off", "${sal.paidWeeklyOffDays} d", glass.accentCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    ReportStatRow("Paid Holidays", "${sal.paidHolidayDays} d", glass.statusAmber)
                    Spacer(modifier = Modifier.height(6.dp))
                    ReportStatRow("Base Earned (${sal.totalPaidDays}d)", SalaryCalculator.formatCurrency(sal.baseEarnedSalary, sal.currencySymbol), glass.statusSuccess)
                    Spacer(modifier = Modifier.height(6.dp))
                    ReportStatRow("Overtime (${DateTimeUtils.formatMinutesAsDuration(sal.overtimeMinutes)})", SalaryCalculator.formatCurrency(sal.overtimePay, sal.currencySymbol), glass.accentViolet)
                    Spacer(modifier = Modifier.height(6.dp))
                    ReportStatRow("Advances / Udhaar (-)", SalaryCalculator.formatCurrency(sal.totalAdvances, sal.currencySymbol), glass.statusWarning)
                    Spacer(modifier = Modifier.height(6.dp))
                    ReportStatRow("Expenses / Kharcha (+)", SalaryCalculator.formatCurrency(sal.totalExpenses, sal.currencySymbol), glass.statusSuccess)
                    Spacer(modifier = Modifier.height(8.dp))
                    ReportStatRow("Net In-Hand Salary", SalaryCalculator.formatCurrency(sal.netInHandSalary, sal.currencySymbol), glass.accentCyan)
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        GlassPrimaryButton(
                            text = "WhatsApp Slip",
                            onClick = viewModel::shareWhatsAppSalarySlip,
                            icon = Icons.Rounded.Share,
                            modifier = Modifier.weight(1f)
                        )
                        GlassSecondaryButton(
                            text = "Add Adv/Exp",
                            onClick = { showAddTxnDialog = true },
                            icon = Icons.Rounded.Add,
                            tint = glass.statusAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Advance & Kharcha Ledger for Selected Month
            if (state.monthTransactions.isNotEmpty()) {
                LiquidGlassCard {
                    Text(
                        text = "Advances & Expenses (${state.monthTransactions.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    state.monthTransactions.forEach { txn ->
                        val isAdv = txn.type == TransactionType.ADVANCE
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${txn.note} (${DateTimeUtils.formatShortDate(txn.date)})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = txn.type.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isAdv) glass.statusWarning else glass.statusSuccess
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = (if (isAdv) "-" else "+") + SalaryCalculator.formatCurrency(txn.amount),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAdv) glass.statusWarning else glass.statusSuccess
                                )
                                IconButton(onClick = { viewModel.deleteTransaction(txn.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Delete Entry",
                                        tint = glass.statusWarning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Export Actions
            LiquidGlassCard {
                Text(
                    text = "Export Monthly Report",
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Generate a formatted PDF or spreadsheet-ready CSV from your saved records.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassPrimaryButton(
                        text = "Export PDF",
                        onClick = viewModel::exportPdf,
                        icon = Icons.Rounded.PictureAsPdf,
                        modifier = Modifier.weight(1f)
                    )
                    GlassSecondaryButton(
                        text = "Export CSV",
                        onClick = viewModel::exportCsv,
                        icon = Icons.Rounded.Description,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (state.exportMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.exportMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.statusSuccess
                    )
                }
                if (state.exportError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.exportError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.statusWarning
                    )
                }
            }
        } else if (yearly != null) {
            // Yearly Bar Chart Card
            LiquidGlassCard(elevated = true) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text("Yearly Attendance", style = MaterialTheme.typography.titleMedium, color = glass.textSecondary)
                        Text(
                            text = "${yearly.overallPercentage}%",
                            style = MaterialTheme.typography.displayMedium,
                            color = glass.textPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total Hours", style = MaterialTheme.typography.bodySmall, color = glass.textMuted)
                        Text(
                            text = DateTimeUtils.formatMinutesAsDuration(yearly.totalWorkedMinutes),
                            style = MaterialTheme.typography.titleLarge,
                            color = glass.accentCyan
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                YearlyBarChart(
                    percentages = yearly.monthlyReports.map { it.attendancePercentage.toFloat() }
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Present: ${yearly.totalPresent + yearly.totalLate}", style = MaterialTheme.typography.bodySmall, color = glass.statusSuccess)
                    Text("Absent: ${yearly.totalAbsent}", style = MaterialTheme.typography.bodySmall, color = glass.statusWarning)
                    Text("Leave: ${yearly.totalLeave}", style = MaterialTheme.typography.bodySmall, color = glass.accentViolet)
                }
            }
        }
    }

    if (showAddTxnDialog) {
        AdvanceExpenseDialog(
            onDismiss = { showAddTxnDialog = false },
            onSave = { type, amount, note ->
                viewModel.addTransaction(type, amount, note)
                showAddTxnDialog = false
            }
        )
    }
}

@Composable
private fun PeriodTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = NexusTheme.glass
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) glass.accentCyan.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) glass.accentCyan else glass.textSecondary
        )
    }
}

@Composable
private fun AttendanceRingChart(
    percentage: Float,
    present: Int,
    late: Int,
    absent: Int,
    leave: Int
) {
    val glass = NexusTheme.glass
    val total = (present + late + absent + leave).coerceAtLeast(1).toFloat()

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(132.dp)) {
        Canvas(modifier = Modifier.size(124.dp)) {
            val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = glass.divider,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )
            var start = -90f
            val slices = listOf(
                present to glass.statusSuccess,
                late to glass.statusAmber,
                leave to glass.accentCyan,
                absent to glass.statusWarning
            )
            slices.forEach { (count, color) ->
                if (count > 0) {
                    val sweep = (count / total) * 360f
                    drawArc(
                        color = color,
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = stroke
                    )
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${percentage.toInt()}%",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = glass.textPrimary
            )
            Text(
                text = "Score",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textMuted
            )
        }
    }
}

@Composable
private fun YearlyBarChart(percentages: List<Float>) {
    val glass = NexusTheme.glass
    val labels = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            val count = percentages.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = slotWidth * 0.48f

            percentages.forEachIndexed { idx, pct ->
                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                val normalized = (pct / 100f).coerceIn(0f, 1f)
                val barHeight = (size.height * normalized).coerceAtLeast(if (pct > 0f) 6.dp.toPx() else 2.dp.toPx())
                drawRoundRect(
                    color = glass.divider,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )
                drawRoundRect(
                    color = if (pct >= 75f) glass.accentCyan else glass.accentViolet,
                    topLeft = Offset(x, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEach { m ->
                Text(
                    text = m,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textMuted,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun ReportStatRow(label: String, value: String, color: Color) {
    val glass = NexusTheme.glass
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = glass.textPrimary
        )
    }
}
