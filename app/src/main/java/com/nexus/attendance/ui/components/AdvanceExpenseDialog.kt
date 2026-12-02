package com.nexus.attendance.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nexus.attendance.domain.model.TransactionType
import com.nexus.attendance.ui.theme.NexusTheme

@Composable
fun AdvanceExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (type: TransactionType, amount: Double, note: String) -> Unit
) {
    val glass = NexusTheme.glass
    var selectedType by remember { mutableStateOf(TransactionType.ADVANCE) }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Advance / Kharcha") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TransactionType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (type == TransactionType.ADVANCE) {
                                    glass.statusWarning.copy(alpha = 0.22f)
                                } else {
                                    glass.statusSuccess.copy(alpha = 0.22f)
                                },
                                selectedLabelColor = if (type == TransactionType.ADVANCE) {
                                    glass.statusWarning
                                } else {
                                    glass.statusSuccess
                                }
                            )
                        )
                    }
                }

                GlassTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it.filter(Char::isDigit).take(7)
                        errorMsg = null
                    },
                    label = "Amount (₹)",
                    placeholder = "e.g. 2000",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                GlassTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = "Note / Reason",
                    placeholder = if (selectedType == TransactionType.ADVANCE) {
                        "e.g. Mid-month salary advance"
                    } else {
                        "e.g. Site travel / fuel / food expense"
                    },
                    singleLine = false,
                    maxLines = 2
                )

                Text(
                    text = if (selectedType == TransactionType.ADVANCE) {
                        "Advance is deducted from your Net In-Hand Salary."
                    } else {
                        "Expense (Kharcha) is added to your Net In-Hand Salary."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textMuted
                )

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
                    val amt = amountText.toDoubleOrNull()
                    if (amt == null || amt <= 0.0) {
                        errorMsg = "Enter a valid amount greater than 0."
                        return@TextButton
                    }
                    onSave(
                        selectedType,
                        amt,
                        noteText.trim().ifBlank { selectedType.label }
                    )
                }
            ) { Text("Save Entry") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
