package com.nexus.attendance.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nexus.attendance.domain.model.SalaryBasis
import com.nexus.attendance.domain.model.SalaryRules
import com.nexus.attendance.ui.theme.NexusTheme

@Composable
fun SalaryRulesDialog(
    currentRules: SalaryRules,
    onDismiss: () -> Unit,
    onSave: (SalaryRules) -> Unit
) {
    val glass = NexusTheme.glass
    var monthlySalaryText by remember(currentRules) {
        mutableStateOf(currentRules.monthlySalary.toLong().toString())
    }
    var dutyHoursText by remember(currentRules) {
        mutableStateOf(currentRules.standardDutyHoursPerDay.toString())
    }
    var selectedBasis by remember(currentRules) { mutableStateOf(currentRules.basis) }
    var paidWeeklyOff by remember(currentRules) { mutableStateOf(currentRules.paidWeeklyOffEnabled) }
    var paidHolidays by remember(currentRules) { mutableStateOf(currentRules.paidHolidaysEnabled) }
    var overtimeEnabled by remember(currentRules) { mutableStateOf(currentRules.overtimeEnabled) }
    var overtimeMult by remember(currentRules) { mutableStateOf(currentRules.overtimeMultiplier) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val otMultipliers = listOf(1.0, 1.5, 2.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Salary Rules") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTextField(
                        value = monthlySalaryText,
                        onValueChange = {
                            monthlySalaryText = it.filter(Char::isDigit).take(8)
                            errorMsg = null
                        },
                        label = "Monthly Salary (₹)",
                        placeholder = "20000",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1.4f)
                    )
                    GlassTextField(
                        value = dutyHoursText,
                        onValueChange = {
                            dutyHoursText = it.filter(Char::isDigit).take(2)
                            errorMsg = null
                        },
                        label = "Duty Hrs/Day",
                        placeholder = "8",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Column {
                    Text("Salary Calculation Basis", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        SalaryBasis.entries.forEach { basis ->
                            FilterChip(
                                selected = selectedBasis == basis,
                                onClick = { selectedBasis = basis },
                                label = { Text(basis.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = glass.accentCyan.copy(alpha = 0.22f),
                                    selectedLabelColor = glass.accentCyan
                                )
                            )
                        }
                    }
                    Text(
                        text = selectedBasis.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textMuted
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Paid Sunday / Weekly Off", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Normal Sunday 8h pay milta hai (Sunday absent hone par bhi)",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textMuted
                        )
                    }
                    Switch(checked = paidWeeklyOff, onCheckedChange = { paidWeeklyOff = it })
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Paid Holidays", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Count marked Holidays (e.g. Dipawali) as paid days",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textMuted
                        )
                    }
                    Switch(checked = paidHolidays, onCheckedChange = { paidHolidays = it })
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Overtime Pay (OT)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Pay extra hours worked beyond daily shift hours",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textMuted
                        )
                    }
                    Switch(checked = overtimeEnabled, onCheckedChange = { overtimeEnabled = it })
                }

                if (overtimeEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        otMultipliers.forEach { mult ->
                            FilterChip(
                                selected = overtimeMult == mult,
                                onClick = { overtimeMult = mult },
                                label = { Text("${mult}x Rate") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = glass.accentViolet.copy(alpha = 0.24f),
                                    selectedLabelColor = glass.accentViolet
                                )
                            )
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.statusWarning
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val monthly = monthlySalaryText.toDoubleOrNull()
                    val hours = dutyHoursText.toIntOrNull()
                    if (monthly == null || monthly <= 0.0) {
                        errorMsg = "Enter a valid monthly salary amount."
                        return@TextButton
                    }
                    if (hours == null || hours !in 1..24) {
                        errorMsg = "Enter valid daily duty hours (1–24)."
                        return@TextButton
                    }
                    onSave(
                        SalaryRules(
                            monthlySalary = monthly,
                            basis = selectedBasis,
                            standardDutyHoursPerDay = hours,
                            paidWeeklyOffEnabled = paidWeeklyOff,
                            paidHolidaysEnabled = paidHolidays,
                            overtimeEnabled = overtimeEnabled,
                            overtimeMultiplier = overtimeMult,
                            currencySymbol = currentRules.currencySymbol
                        )
                    )
                }
            ) {
                Text("Save Salary Rules")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
