package com.nexus.attendance.feature.attendance

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.feature.dashboard.statusColorFor
import com.nexus.attendance.ui.components.DutyNoteBanner
import com.nexus.attendance.ui.components.EditAttendanceDialog
import com.nexus.attendance.ui.components.EditedRecordFooter
import com.nexus.attendance.ui.components.GlassSecondaryButton
import com.nexus.attendance.ui.components.GlassTextField
import com.nexus.attendance.ui.components.LiquidGlassCard
import com.nexus.attendance.ui.components.StatusPill
import com.nexus.attendance.ui.components.Time12hPickerRow
import com.nexus.attendance.ui.theme.NexusCoral
import com.nexus.attendance.ui.theme.NexusCyan
import com.nexus.attendance.ui.theme.NexusDeepNavy
import com.nexus.attendance.ui.theme.NexusMint
import com.nexus.attendance.ui.theme.NexusTheme
import com.nexus.attendance.ui.theme.NexusViolet
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
fun AttendanceScreen(
    viewModel: AttendanceViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = NexusTheme.glass

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var showLocationRationale by remember { mutableStateOf(false) }
    var showEditTodayDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) {
            viewModel.requestPunchConfirmation()
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "punch_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (state.isCompleted) 1f else 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val liveDurationMinutes = remember(state.todayRecord, now) {
        val rec = state.todayRecord
        when {
            rec == null -> 0L
            rec.checkOutMillis != null -> rec.workedMinutes
            rec.checkInMillis != null -> {
                ((System.currentTimeMillis() - rec.checkInMillis) / 60_000L).coerceAtLeast(0L)
            }
            else -> 0L
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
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
            Column {
                Text(
                    text = "Attendance Punch",
                    style = MaterialTheme.typography.headlineMedium,
                    color = glass.textPrimary
                )
                Text(
                    text = DateTimeUtils.formatDateDisplay(LocalDate.now()),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.accentCyan
                )
            }
            StatusPill(
                label = state.todayRecord?.status?.label ?: "Not Checked In",
                color = statusColorFor(state.todayRecord?.status)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        LiquidGlassCard(
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = DateTimeUtils.formatLiveClock(now),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Shift: ${DateTimeUtils.formatTime24(state.rules.officeStartHour, state.rules.officeStartMinute)} – ${DateTimeUtils.formatTime24(state.rules.officeEndHour, state.rules.officeEndMinute)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        val buttonColors = when {
            state.isCompleted -> listOf(NexusMint, NexusCyan)
            state.canCheckOut -> listOf(NexusCoral, NexusViolet)
            else -> listOf(NexusCyan, NexusViolet)
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(210.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(buttonColors.first().copy(alpha = 0.28f), glass.glassFill)))
                .border(1.5.dp, Brush.linearGradient(buttonColors), CircleShape)
                .clickable(enabled = !state.isProcessing) {
                    if (state.rules.requireGpsVerification && !viewModel.hasLocationPermission()) {
                        showLocationRationale = true
                    } else {
                        viewModel.requestPunchConfirmation()
                    }
                }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(164.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(buttonColors))
            ) {
                if (state.isProcessing) {
                    CircularProgressIndicator(color = NexusDeepNavy, strokeWidth = 3.dp)
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = when {
                                state.isCompleted -> Icons.Rounded.CheckCircle
                                state.canCheckOut -> Icons.Rounded.Logout
                                else -> Icons.Rounded.Fingerprint
                            },
                            contentDescription = "Punch Attendance",
                            tint = NexusDeepNavy,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = when {
                                state.isCompleted -> "COMPLETED"
                                state.canCheckOut -> "CHECK OUT"
                                else -> "CHECK IN"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NexusDeepNavy
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (state.feedbackMessage != null) {
            Text(
                text = state.feedbackMessage.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = glass.statusSuccess,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (state.errorMessage != null) {
            Text(
                text = state.errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = glass.statusWarning,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                PunchMetricColumn("Check-In", DateTimeUtils.formatEpochTime(state.todayRecord?.checkInMillis))
                PunchMetricColumn("Check-Out", DateTimeUtils.formatEpochTime(state.todayRecord?.checkOutMillis))
                PunchMetricColumn("Duration", DateTimeUtils.formatMinutesAsDuration(liveDurationMinutes))
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = if (state.rules.requireGpsVerification) glass.accentCyan else glass.textMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = state.locationLabel ?: if (state.rules.requireGpsVerification) {
                        "GPS verification enabled — location captured only at punch time"
                    } else {
                        "GPS verification optional (configure in Settings)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = glass.accentViolet,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Min ${state.rules.minWorkingMinutes / 60}h shift • ${state.rules.breakDurationMinutes}m break • ${state.rules.gracePeriodMinutes}m grace",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textMuted
                )
            }

            DutyNoteBanner(note = state.todayRecord?.notes)

            if (state.todayRecord != null) {
                Spacer(modifier = Modifier.height(14.dp))
                GlassSecondaryButton(
                    text = "Edit Today's Duty / Note",
                    onClick = { showEditTodayDialog = true },
                    icon = Icons.Rounded.Edit,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (state.todayRecord?.isEdited == true) {
                EditedRecordFooter(
                    editedAtMillis = state.todayRecord?.editedAtMillis,
                    editReason = state.todayRecord?.editReason
                )
            }
        }
    }

    if (showEditTodayDialog) {
        EditAttendanceDialog(
            date = LocalDate.now(),
            existingRecord = state.todayRecord,
            rules = state.rules,
            onDismiss = { showEditTodayDialog = false },
            onSave = { inMillis, outMillis, overrideStatus, notes, siteName, customPay ->
                viewModel.editTodayRecord(inMillis, outMillis, overrideStatus, notes, siteName, customPay)
                showEditTodayDialog = false
            }
        )
    }

    if (state.showConfirmDialog) {
        var punchNote by remember { mutableStateOf("") }
        var useCustomExitTime by remember { mutableStateOf(false) }
        val initNow12 = remember { DateTimeUtils.from24Hour(now.hour, now.minute) }
        var exitHour12 by remember { mutableStateOf(initNow12.hour12.toString().padStart(2, '0')) }
        var exitMin by remember { mutableStateOf(initNow12.minute.toString().padStart(2, '0')) }
        var exitIsPm by remember { mutableStateOf(initNow12.isPm) }
        var exitError by remember { mutableStateOf<String?>(null) }

        val actionTitle = if (state.canCheckIn) "Confirm Check-In" else "Confirm Check-Out"
        val actionBody = if (state.canCheckIn) {
            "Record your check-in timestamp now at ${DateTimeUtils.formatLiveClock(now)}?"
        } else {
            "Record your check-out now at ${DateTimeUtils.formatLiveClock(now)}, or set your actual exit time if you forgot to punch out earlier."
        }
        AlertDialog(
            onDismissRequest = viewModel::dismissConfirmDialog,
            title = { Text(actionTitle) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(actionBody)

                    if (state.canCheckOut) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Set Actual Exit Time",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Saves as normal Check-Out (not marked Edited)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textMuted
                                )
                            }
                            Switch(
                                checked = useCustomExitTime,
                                onCheckedChange = {
                                    useCustomExitTime = it
                                    exitError = null
                                }
                            )
                        }

                        if (useCustomExitTime) {
                            Time12hPickerRow(
                                label = "Actual Exit Time (12-hour AM / PM)",
                                hour12Text = exitHour12,
                                onHour12Change = { exitHour12 = it; exitError = null },
                                minuteText = exitMin,
                                onMinuteChange = { exitMin = it; exitError = null },
                                isPm = exitIsPm,
                                onAmPmChange = { exitIsPm = it; exitError = null }
                            )
                        }
                    }

                    GlassTextField(
                        value = punchNote,
                        onValueChange = { punchNote = it },
                        label = "Duty Note (Optional)",
                        placeholder = "Leave blank by default, or note company/site/early leave...",
                        singleLine = false,
                        maxLines = 3
                    )

                    if (exitError != null) {
                        Text(
                            text = exitError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.statusWarning
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (state.canCheckOut && useCustomExitTime) {
                            val h12 = exitHour12.toIntOrNull()
                            val m = exitMin.toIntOrNull()
                            if (h12 == null || h12 !in 1..12 || m == null || m !in 0..59) {
                                exitError = "Enter a valid exit time (1–12 hr, 00–59 min)."
                                return@TextButton
                            }
                            val h24 = DateTimeUtils.to24Hour(h12, exitIsPm)
                            val chosenMillis = DateTimeUtils.toEpochMillis(LocalDate.now(), h24, m)
                            val checkInMillis = state.todayRecord?.checkInMillis ?: 0L
                            if (chosenMillis <= checkInMillis) {
                                exitError = "Exit time must be after your Check-In time."
                                return@TextButton
                            }
                            if (chosenMillis > System.currentTimeMillis() + 60_000L) {
                                exitError = "Exit time cannot be in the future."
                                return@TextButton
                            }
                            viewModel.confirmPunch(punchNote, customExitMillis = chosenMillis)
                        } else {
                            viewModel.confirmPunch(punchNote, customExitMillis = null)
                        }
                    }
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissConfirmDialog) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showLocationRationale) {
        AlertDialog(
            onDismissRequest = { showLocationRationale = false },
            title = { Text("Location Verification") },
            text = {
                Text(
                    "GPS verification is enabled in your Attendance Rules. NEXUS requests foreground location only at the moment you tap Check In or Check Out — it never tracks location in the background."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLocationRationale = false
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                ) {
                    Text("Allow Location")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationRationale = false }) {
                    Text("Not Now")
                }
            }
        )
    }
}

@Composable
private fun PunchMetricColumn(label: String, value: String) {
    val glass = NexusTheme.glass
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = glass.textMuted)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = glass.textPrimary
        )
    }
}
