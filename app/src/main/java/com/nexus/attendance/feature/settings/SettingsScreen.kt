package com.nexus.attendance.feature.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.attendance.BuildConfig
import com.nexus.attendance.core.util.DateTimeUtils
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.EmailAlertSettings
import com.nexus.attendance.domain.model.ThemeMode
import com.nexus.attendance.ui.components.ContactUsGlassCard
import com.nexus.attendance.ui.components.DeveloperOptionsGlassCard
import com.nexus.attendance.ui.components.GlassPrimaryButton
import com.nexus.attendance.ui.components.GlassSecondaryButton
import com.nexus.attendance.ui.components.GlassTextField
import com.nexus.attendance.ui.components.LiquidGlassCard
import com.nexus.attendance.ui.components.NexusAppFooter
import com.nexus.attendance.ui.components.StatusPill
import com.nexus.attendance.domain.logic.SalaryCalculator
import com.nexus.attendance.ui.components.SalaryRulesDialog
import com.nexus.attendance.ui.components.Time12hPickerRow
import com.nexus.attendance.ui.theme.NexusTheme
import java.time.DayOfWeek

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onLoggedOut: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = NexusTheme.glass

    var showRulesDialog by remember { mutableStateOf(false) }
    var showSalaryRulesDialog by remember { mutableStateOf(false) }
    var showEmailAlertsDialog by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val normalizedQuery = searchQuery.trim().lowercase()
    fun matches(vararg keywords: String): Boolean =
        normalizedQuery.isEmpty() || keywords.any { it.contains(normalizedQuery, ignoreCase = true) }

    val context = LocalContext.current
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    viewModel.restoreOfflineBackup(text)
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 36.dp)
    ) {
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
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                color = glass.textPrimary
            )
        }

        GlassTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Search settings...",
            placeholder = "salary, theme, rules, email, update, cloud, gps...",
            leadingIcon = Icons.Rounded.Search,
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = glass.textSecondary)
                    }
                }
            } else null
        )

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

        // Firebase Cloud Backup & Sync Card
        if (matches("firebase", "cloud", "sync", "backup", "firestore", "account")) {
        LiquidGlassCard(elevated = true) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Firebase Cloud Sync", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                StatusPill(
                    label = if (state.isFirebaseConnected) "Connected" else "Offline Local",
                    color = if (state.isFirebaseConnected) glass.statusSuccess else glass.statusAmber
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (state.isFirebaseConnected) {
                    "Signed in as ${state.firebaseAccountLabel ?: "Firebase User"}. Your duty logs, notes & rules auto-sync to Firestore."
                } else {
                    "Currently using offline device storage. Sign in with Gmail, Google, or Phone OTP to enable Firebase Cloud backup."
                },
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            GlassPrimaryButton(
                text = "Sync Cloud Now",
                onClick = viewModel::syncCloudNow,
                loading = state.isSyncing,
                icon = Icons.Rounded.CloudSync,
                modifier = Modifier.fillMaxWidth()
            )
        }

        }

        // Direct In-App OTA Updater Card (Update without uninstalling)
        if (matches("update", "ota", "version", "apk", "download", "github", "release")) {
        LiquidGlassCard {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("App Updates (OTA)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                StatusPill(
                    label = "v${BuildConfig.VERSION_NAME}",
                    color = glass.accentCyan
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Download & install new signed releases directly inside NEXUS without uninstalling or losing data.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Official Channel: ${state.updateRepo} (Verified by RV Group LTD)",
                style = MaterialTheme.typography.labelSmall,
                color = glass.accentCyan
            )

            val update = state.availableUpdate
            if (update != null && update.isUpdateAvailable) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "New Version Available: v${update.latestVersion} (${update.releaseName})",
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.statusSuccess
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = update.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }

            if (state.isDownloadingUpdate) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { state.downloadProgress },
                    color = glass.accentCyan,
                    trackColor = glass.divider,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Downloading ${(state.downloadProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentCyan
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                GlassSecondaryButton(
                    text = if (state.isCheckingUpdate) "Checking..." else "Check Updates",
                    onClick = viewModel::checkForAppUpdate,
                    enabled = !state.isCheckingUpdate && !state.isDownloadingUpdate,
                    icon = Icons.Rounded.SystemUpdate,
                    modifier = Modifier.weight(1f)
                )
                if (update != null && update.isUpdateAvailable) {
                    GlassPrimaryButton(
                        text = if (state.downloadedApkFile != null) "Install Now" else "Download",
                        onClick = viewModel::downloadAndInstallUpdate,
                        loading = state.isDownloadingUpdate,
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        }

        // Appearance: Dark / Light / System
        if (matches("appearance", "theme", "dark", "light", "system", "mode", "glass")) {
        LiquidGlassCard {
            Text("Appearance", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Aurora Liquid Glass supports Dark, Light, and System themes.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.preferences.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = { Text(mode.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = glass.accentCyan.copy(alpha = 0.22f),
                            selectedLabelColor = glass.accentCyan
                        )
                    )
                }
            }
        }

        }

        // Configurable Attendance Rules
        if (matches("attendance", "rules", "shift", "time", "start", "end", "late", "grace", "break", "weekly", "off", "sunday", "chutti", "gps")) {
        LiquidGlassCard {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Attendance Rules", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                StatusPill(
                    label = if (state.rules.requireGpsVerification) "GPS Required" else "GPS Optional",
                    color = if (state.rules.requireGpsVerification) glass.accentCyan else glass.textMuted
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Shift: ${DateTimeUtils.formatTime24(state.rules.officeStartHour, state.rules.officeStartMinute)} – ${DateTimeUtils.formatTime24(state.rules.officeEndHour, state.rules.officeEndMinute)}",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Text(
                text = "Min Hours: ${state.rules.minWorkingMinutes / 60}h • Break: ${state.rules.breakDurationMinutes}m • Grace: ${state.rules.gracePeriodMinutes}m • Late after +${state.rules.lateThresholdMinutes}m",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Text(
                text = "Weekly Off (Chutti): ${state.rules.weeklyOffDays.joinToString(", ") { it.name.take(3) }.ifEmpty { "None" }}",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            GlassSecondaryButton(
                text = "Configure Rules (12h AM/PM)",
                onClick = { showRulesDialog = true },
                icon = Icons.Rounded.Tune,
                modifier = Modifier.fillMaxWidth()
            )
        }

                }

        // Configurable Salary Rules Card
        if (matches("salary", "pay", "money", "rupee", "monthly", "overtime", "ot", "sunday", "holiday", "26", "27", "30")) {
        LiquidGlassCard {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Salary Rules", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                StatusPill(
                    label = SalaryCalculator.formatCurrency(state.salaryRules.monthlySalary, state.salaryRules.currencySymbol) + "/mo",
                    color = glass.statusSuccess
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Basis: ${state.salaryRules.basis.label} • Standard Duty: ${state.salaryRules.standardDutyHoursPerDay}h/day",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Text(
                text = "Paid Sunday: ${if (state.salaryRules.paidWeeklyOffEnabled) "Yes (8h pay)" else "No"} • Paid Holidays: ${if (state.salaryRules.paidHolidaysEnabled) "Yes" else "No"} • OT: ${if (state.salaryRules.overtimeEnabled) "${state.salaryRules.overtimeMultiplier}x" else "Off"}",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            GlassSecondaryButton(
                text = "Configure Salary Rules",
                onClick = { showSalaryRulesDialog = true },
                icon = Icons.Rounded.CurrencyRupee,
                modifier = Modifier.fillMaxWidth()
            )
        }

                }

        // Automated Boss / HR Email Alerts (Brevo 300/day Free API)
        if (matches("email", "mail", "brevo", "boss", "manager", "hr", "auto", "alert", "smtp", "api")) {
        LiquidGlassCard {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Auto Email Alerts (Brevo)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                StatusPill(
                    label = if (state.emailAlertSettings.enabled) "Active" else "Off",
                    color = if (state.emailAlertSettings.enabled) glass.statusSuccess else glass.textMuted
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (state.emailAlertSettings.bossEmail.isNotBlank()) {
                    "Auto-emails ${state.emailAlertSettings.bossEmail} silently on every Check-In & Check-Out."
                } else {
                    "Automatically email your Boss / HR on Check-In & Check-Out using your free Brevo API key."
                },
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            GlassSecondaryButton(
                text = "Configure Auto Email",
                onClick = { showEmailAlertsDialog = true },
                icon = Icons.Rounded.Email,
                modifier = Modifier.fillMaxWidth()
            )
        }

        }

        // Notifications & Permissions
        if (matches("notification", "reminder", "permission", "location", "gps", "alert")) {
        LiquidGlassCard {
            Text("Notifications & Permissions", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(modifier = Modifier.height(10.dp))

            SettingsSwitchRow(
                title = "Attendance Notifications",
                subtitle = "Confirmations when checking in or out",
                checked = state.preferences.notificationsEnabled,
                onCheckedChange = { checked ->
                    if (checked && !state.hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                    }
                    viewModel.setNotificationsEnabled(checked)
                }
            )
            HorizontalDivider(color = glass.divider, modifier = Modifier.padding(vertical = 8.dp))
            SettingsSwitchRow(
                title = "Daily Punch Reminders",
                subtitle = "Gentle reminder for shift start/end",
                checked = state.preferences.dailyReminderEnabled,
                onCheckedChange = viewModel::setDailyReminderEnabled
            )
            HorizontalDivider(color = glass.divider, modifier = Modifier.padding(vertical = 8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Location Permission", style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                    Text(
                        text = if (state.hasLocationPermission) {
                            "Granted (foreground-only at punch time)"
                        } else {
                            "Not granted — tap to allow for GPS punch verification"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                TextButton(
                    onClick = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                ) {
                    Text(if (state.hasLocationPermission) "Granted" else "Grant")
                }
            }
        }

        }


        // Offline JSON Backup & Restore Vault
        if (matches("backup", "restore", "json", "export", "import", "vault", "offline", "data", "save")) {
        LiquidGlassCard {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Offline Backup Vault", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                StatusPill(label = "JSON", color = glass.accentCyan)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Export all attendance logs, advances, kharcha, leaves & rules into one portable .json file, or restore anytime without internet.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                GlassPrimaryButton(
                    text = "Export JSON",
                    onClick = viewModel::exportOfflineBackup,
                    icon = Icons.Rounded.Backup,
                    modifier = Modifier.weight(1f)
                )
                GlassSecondaryButton(
                    text = "Restore",
                    onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                    icon = Icons.Rounded.Restore,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        }

        // Security & Demo Mode
        if (matches("security", "lock", "biometric", "demo", "sample", "data")) {
        LiquidGlassCard {
            Text("Security & Data", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(modifier = Modifier.height(10.dp))
            SettingsSwitchRow(
                title = "Biometric / PIN App Lock",
                subtitle = "Lock NEXUS with Fingerprint, Face ID, or Device PIN on launch & after 30s in background",
                checked = state.preferences.biometricLockEnabled,
                onCheckedChange = viewModel::setBiometricLockEnabled
            )
            HorizontalDivider(color = glass.divider, modifier = Modifier.padding(vertical = 8.dp))
            SettingsSwitchRow(
                title = "Demo Mode (Sample Data)",
                subtitle = "Populate clearly marked sample records for previewing charts & history",
                checked = state.preferences.demoModeEnabled,
                onCheckedChange = viewModel::setDemoModeEnabled
            )
        }

        }

        if (matches("contact", "github", "email", "whatsapp", "support", "pky", "pankaj", "link")) {
            ContactUsGlassCard()
        }

        if (matches("developer", "dev", "debug", "build", "room", "schema", "version", "rv group", "darbhanga")) {
        DeveloperOptionsGlassCard(
            demoModeEnabled = state.preferences.demoModeEnabled,
            onToggleDemoMode = viewModel::setDemoModeEnabled
        )

        }

        if (matches("session", "logout", "log out", "sign out", "account", "about")) {
        LiquidGlassCard {
            Text("Session", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "NEXUS Attendance Management • Version ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            GlassSecondaryButton(
                text = "Log Out",
                onClick = { showLogoutConfirm = true },
                icon = Icons.Rounded.Logout,
                tint = glass.statusWarning,
                modifier = Modifier.fillMaxWidth()
            )
        }

        }

        NexusAppFooter(compact = false)
    }

    if (showEmailAlertsDialog) {
        var enabled by remember { mutableStateOf(state.emailAlertSettings.enabled) }
        var apiKey by remember { mutableStateOf(state.emailAlertSettings.brevoApiKey) }
        var senderEmail by remember { mutableStateOf(state.emailAlertSettings.senderEmail) }
        var bossEmail by remember { mutableStateOf(state.emailAlertSettings.bossEmail) }
        var copySelf by remember { mutableStateOf(state.emailAlertSettings.sendCopyToSelf) }

        AlertDialog(
            onDismissRequest = { showEmailAlertsDialog = false },
            title = { Text("Auto Email Alerts (Brevo)") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Enable Auto-Send on Punch", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                    GlassTextField(
                        value = bossEmail,
                        onValueChange = { bossEmail = it },
                        label = "Boss / Manager Email",
                        placeholder = "boss@gmail.com"
                    )
                    GlassTextField(
                        value = senderEmail,
                        onValueChange = { senderEmail = it },
                        label = "Verified Brevo Sender Email",
                        placeholder = "yourmail@gmail.com"
                    )
                    GlassTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = "Brevo API Key (xkeysib-...)",
                        placeholder = "Paste key from Brevo → SMTP & API"
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Send Copy to My Email Too", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = copySelf, onCheckedChange = { copySelf = it })
                    }
                    GlassSecondaryButton(
                        text = "Send Test Email Now",
                        onClick = {
                            viewModel.sendTestBrevoEmail(
                                EmailAlertSettings(enabled, apiKey, senderEmail, bossEmail, copySelf)
                            )
                            showEmailAlertsDialog = false
                        },
                        icon = Icons.Rounded.Email,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveEmailAlertSettings(
                            EmailAlertSettings(enabled, apiKey, senderEmail, bossEmail, copySelf)
                        )
                        showEmailAlertsDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEmailAlertsDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSalaryRulesDialog) {
        SalaryRulesDialog(
            currentRules = state.salaryRules,
            onDismiss = { showSalaryRulesDialog = false },
            onSave = { updated ->
                viewModel.saveSalaryRules(updated)
                showSalaryRulesDialog = false
            }
        )
    }

    if (showRulesDialog) {
        AttendanceRulesDialog(
            currentRules = state.rules,
            onDismiss = { showRulesDialog = false },
            onSave = { updated ->
                viewModel.saveAttendanceRules(updated)
                showRulesDialog = false
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Log Out of NEXUS?") },
            text = { Text("Your local & Firebase cloud attendance records remain safely stored.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        viewModel.logout(onLoggedOut)
                    }
                ) { Text("Log Out") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val glass = NexusTheme.glass
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = glass.bgTop,
                checkedTrackColor = glass.accentCyan
            )
        )
    }
}

@Composable
private fun AttendanceRulesDialog(
    currentRules: AttendanceRules,
    onDismiss: () -> Unit,
    onSave: (AttendanceRules) -> Unit
) {
    val initStart = DateTimeUtils.from24Hour(currentRules.officeStartHour, currentRules.officeStartMinute)
    val initEnd = DateTimeUtils.from24Hour(currentRules.officeEndHour, currentRules.officeEndMinute)

    var startHour12 by remember { mutableStateOf(initStart.hour12.toString().padStart(2, '0')) }
    var startMin by remember { mutableStateOf(initStart.minute.toString().padStart(2, '0')) }
    var startIsPm by remember { mutableStateOf(initStart.isPm) }

    var endHour12 by remember { mutableStateOf(initEnd.hour12.toString().padStart(2, '0')) }
    var endMin by remember { mutableStateOf(initEnd.minute.toString().padStart(2, '0')) }
    var endIsPm by remember { mutableStateOf(initEnd.isPm) }

    var graceMins by remember { mutableStateOf(currentRules.gracePeriodMinutes.toString()) }
    var lateMins by remember { mutableStateOf(currentRules.lateThresholdMinutes.toString()) }
    var minWorkHours by remember { mutableStateOf((currentRules.minWorkingMinutes / 60).toString()) }
    var breakMins by remember { mutableStateOf(currentRules.breakDurationMinutes.toString()) }
    var requireGps by remember { mutableStateOf(currentRules.requireGpsVerification) }
    var weeklyOffs by remember { mutableStateOf(currentRules.weeklyOffDays) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Attendance Rules") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Time12hPickerRow(
                    label = "Duty Start Time (12-hour AM / PM)",
                    hour12Text = startHour12,
                    onHour12Change = { startHour12 = it; errorMsg = null },
                    minuteText = startMin,
                    onMinuteChange = { startMin = it; errorMsg = null },
                    isPm = startIsPm,
                    onAmPmChange = { startIsPm = it; errorMsg = null }
                )

                Time12hPickerRow(
                    label = "Duty Closing Time (12-hour AM / PM)",
                    hour12Text = endHour12,
                    onHour12Change = { endHour12 = it; errorMsg = null },
                    minuteText = endMin,
                    onMinuteChange = { endMin = it; errorMsg = null },
                    isPm = endIsPm,
                    onAmPmChange = { endIsPm = it; errorMsg = null }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTextField(
                        value = graceMins,
                        onValueChange = { graceMins = it.filter(Char::isDigit).take(3) },
                        label = "Grace (min)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    GlassTextField(
                        value = lateMins,
                        onValueChange = { lateMins = it.filter(Char::isDigit).take(3) },
                        label = "Late After (min)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTextField(
                        value = minWorkHours,
                        onValueChange = { minWorkHours = it.filter(Char::isDigit).take(2) },
                        label = "Min Work Hrs",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    GlassTextField(
                        value = breakMins,
                        onValueChange = { breakMins = it.filter(Char::isDigit).take(3) },
                        label = "Break (min)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Column {
                    Text("Weekly Off / Chutti Days", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "Select ONLY the days you have weekly OFF (e.g. Sun).",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexusTheme.glass.textMuted
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    DayOfWeek.entries.forEach { day ->
                        val selected = weeklyOffs.contains(day)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                weeklyOffs = if (selected) weeklyOffs - day else weeklyOffs + day
                            },
                            label = { Text(day.name.take(3)) }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Require GPS at Punch", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = requireGps, onCheckedChange = { requireGps = it })
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = NexusTheme.glass.statusWarning
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val sh12 = startHour12.toIntOrNull()
                    val sm = startMin.toIntOrNull()
                    val eh12 = endHour12.toIntOrNull()
                    val em = endMin.toIntOrNull()
                    if (sh12 == null || sh12 !in 1..12 || sm == null || sm !in 0..59) {
                        errorMsg = "Enter a valid start time (1–12 hr, 00–59 min)."
                        return@TextButton
                    }
                    if (eh12 == null || eh12 !in 1..12 || em == null || em !in 0..59) {
                        errorMsg = "Enter a valid closing time (1–12 hr, 00–59 min)."
                        return@TextButton
                    }
                    val start24 = DateTimeUtils.to24Hour(sh12, startIsPm)
                    val end24 = DateTimeUtils.to24Hour(eh12, endIsPm)
                    val minHrs = (minWorkHours.toIntOrNull() ?: 8).coerceIn(1, 16)
                    onSave(
                        AttendanceRules(
                            officeStartHour = start24,
                            officeStartMinute = sm,
                            officeEndHour = end24,
                            officeEndMinute = em,
                            gracePeriodMinutes = graceMins.toIntOrNull() ?: currentRules.gracePeriodMinutes,
                            lateThresholdMinutes = lateMins.toIntOrNull() ?: currentRules.lateThresholdMinutes,
                            minWorkingMinutes = minHrs * 60,
                            halfDayMinutes = (minHrs * 60) / 2,
                            breakDurationMinutes = breakMins.toIntOrNull() ?: currentRules.breakDurationMinutes,
                            weeklyOffDays = weeklyOffs,
                            requireGpsVerification = requireGps
                        )
                    )
                }
            ) { Text("Save Rules") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
