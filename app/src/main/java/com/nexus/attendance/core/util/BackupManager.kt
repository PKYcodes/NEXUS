package com.nexus.attendance.core.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.nexus.attendance.BuildConfig
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.LeaveRequest
import com.nexus.attendance.domain.model.LeaveStatus
import com.nexus.attendance.domain.model.LeaveType
import com.nexus.attendance.domain.model.SalaryBasis
import com.nexus.attendance.domain.model.SalaryRules
import com.nexus.attendance.domain.model.SalaryTransaction
import com.nexus.attendance.domain.model.TransactionType
import com.nexus.attendance.domain.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

data class BackupSnapshot(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val profile: UserProfile?,
    val rules: AttendanceRules?,
    val salaryRules: SalaryRules?,
    val attendance: List<AttendanceRecord>,
    val transactions: List<SalaryTransaction>,
    val leaves: List<LeaveRequest>
)

class BackupManager(private val context: Context) {

    fun exportToJsonFile(
        profile: UserProfile,
        rules: AttendanceRules,
        salaryRules: SalaryRules,
        attendance: List<AttendanceRecord>,
        transactions: List<SalaryTransaction>,
        leaves: List<LeaveRequest>
    ): Result<File> = runCatching {
        val root = JSONObject().apply {
            put("app", "NEXUS Attendance")
            put("schemaVersion", 1)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("exportedAtMillis", System.currentTimeMillis())

            put("profile", JSONObject().apply {
                put("employeeId", profile.employeeId)
                put("fullName", profile.fullName)
                put("email", profile.email)
                put("department", profile.department)
                put("designation", profile.designation)
                put("phone", profile.phone)
                put("officeLocation", profile.officeLocation)
                put("photoUrl", profile.photoUrl)
            })

            put("rules", JSONObject().apply {
                put("officeStartHour", rules.officeStartHour)
                put("officeStartMinute", rules.officeStartMinute)
                put("officeEndHour", rules.officeEndHour)
                put("officeEndMinute", rules.officeEndMinute)
                put("lateThresholdMinutes", rules.lateThresholdMinutes)
                put("gracePeriodMinutes", rules.gracePeriodMinutes)
                put("minWorkingMinutes", rules.minWorkingMinutes)
                put("halfDayMinutes", rules.halfDayMinutes)
                put("breakDurationMinutes", rules.breakDurationMinutes)
                put("requireGpsVerification", rules.requireGpsVerification)
                put("weeklyOffDays", JSONArray().apply {
                    rules.weeklyOffDays.forEach { put(it.name) }
                })
            })

            put("salaryRules", JSONObject().apply {
                put("monthlySalary", salaryRules.monthlySalary)
                put("basis", salaryRules.basis.name)
                put("standardDutyHoursPerDay", salaryRules.standardDutyHoursPerDay)
                put("paidWeeklyOffEnabled", salaryRules.paidWeeklyOffEnabled)
                put("paidHolidaysEnabled", salaryRules.paidHolidaysEnabled)
                put("overtimeEnabled", salaryRules.overtimeEnabled)
                put("overtimeMultiplier", salaryRules.overtimeMultiplier)
                put("currencySymbol", salaryRules.currencySymbol)
            })

            put("attendance", JSONArray().apply {
                attendance.filterNot { it.isDemo }.forEach { rec ->
                    put(JSONObject().apply {
                        put("date", rec.date.toString())
                        if (rec.checkInMillis != null) put("checkInMillis", rec.checkInMillis)
                        if (rec.checkOutMillis != null) put("checkOutMillis", rec.checkOutMillis)
                        put("workedMinutes", rec.workedMinutes)
                        put("status", rec.status.name)
                        if (!rec.locationLabel.isNullOrBlank()) put("locationLabel", rec.locationLabel)
                        if (!rec.notes.isNullOrBlank()) put("notes", rec.notes)
                        put("isEdited", rec.isEdited)
                        if (rec.editedAtMillis != null) put("editedAtMillis", rec.editedAtMillis)
                        if (!rec.editReason.isNullOrBlank()) put("editReason", rec.editReason)
                        if (!rec.siteName.isNullOrBlank()) put("siteName", rec.siteName)
                        if (rec.customDailyPay != null) put("customDailyPay", rec.customDailyPay)
                    })
                }
            })

            put("transactions", JSONArray().apply {
                transactions.forEach { txn ->
                    put(JSONObject().apply {
                        put("date", txn.date.toString())
                        put("type", txn.type.name)
                        put("amount", txn.amount)
                        put("note", txn.note)
                        put("createdAtMillis", txn.createdAtMillis)
                    })
                }
            })

            put("leaves", JSONArray().apply {
                leaves.filterNot { it.isDemo }.forEach { leave ->
                    put(JSONObject().apply {
                        put("type", leave.type.name)
                        put("startDate", leave.startDate.toString())
                        put("endDate", leave.endDate.toString())
                        put("reason", leave.reason)
                        put("status", leave.status.name)
                        put("appliedAtMillis", leave.appliedAtMillis)
                    })
                }
            })
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "NEXUS_Backup_${LocalDate.now()}.json"
        val outFile = File(exportDir, fileName)
        outFile.writeText(root.toString(2), Charsets.UTF_8)
        outFile
    }

    fun shareBackupFile(file: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "NEXUS Attendance Full Backup (${LocalDate.now()})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Save or Share NEXUS Backup").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun parseBackupJson(rawJson: String): Result<BackupSnapshot> = runCatching {
        val root = JSONObject(rawJson)
        val schemaVersion = root.optInt("schemaVersion", 1)
        val exportedAt = root.optLong("exportedAtMillis", System.currentTimeMillis())

        val profile = root.optJSONObject("profile")?.let { p ->
            UserProfile(
                employeeId = p.optString("employeeId", ""),
                fullName = p.optString("fullName", ""),
                email = p.optString("email", ""),
                department = p.optString("department", ""),
                designation = p.optString("designation", ""),
                phone = p.optString("phone", ""),
                officeLocation = p.optString("officeLocation", ""),
                photoUrl = p.optString("photoUrl", "")
            )
        }

        val rules = root.optJSONObject("rules")?.let { r ->
            val offDaysArr = r.optJSONArray("weeklyOffDays")
            val offDays = mutableSetOf<DayOfWeek>()
            if (offDaysArr != null) {
                for (i in 0 until offDaysArr.length()) {
                    runCatching { DayOfWeek.valueOf(offDaysArr.getString(i)) }.getOrNull()?.let { offDays.add(it) }
                }
            }
            AttendanceRules(
                officeStartHour = r.optInt("officeStartHour", 9),
                officeStartMinute = r.optInt("officeStartMinute", 0),
                officeEndHour = r.optInt("officeEndHour", 18),
                officeEndMinute = r.optInt("officeEndMinute", 0),
                lateThresholdMinutes = r.optInt("lateThresholdMinutes", 15),
                gracePeriodMinutes = r.optInt("gracePeriodMinutes", 10),
                minWorkingMinutes = r.optInt("minWorkingMinutes", 480),
                halfDayMinutes = r.optInt("halfDayMinutes", 240),
                breakDurationMinutes = r.optInt("breakDurationMinutes", 60),
                weeklyOffDays = if (offDays.isEmpty()) setOf(DayOfWeek.SUNDAY) else offDays,
                requireGpsVerification = r.optBoolean("requireGpsVerification", false)
            )
        }

        val salaryRules = root.optJSONObject("salaryRules")?.let { s ->
            val basis = runCatching {
                SalaryBasis.valueOf(s.optString("basis", SalaryBasis.MONTH_DAYS_30.name))
            }.getOrDefault(SalaryBasis.MONTH_DAYS_30)
            SalaryRules(
                monthlySalary = s.optDouble("monthlySalary", 20_000.0),
                basis = basis,
                standardDutyHoursPerDay = s.optInt("standardDutyHoursPerDay", 8),
                paidWeeklyOffEnabled = s.optBoolean("paidWeeklyOffEnabled", true),
                paidHolidaysEnabled = s.optBoolean("paidHolidaysEnabled", true),
                overtimeEnabled = s.optBoolean("overtimeEnabled", true),
                overtimeMultiplier = s.optDouble("overtimeMultiplier", 1.0),
                currencySymbol = s.optString("currencySymbol", "₹").ifBlank { "₹" }
            )
        }

        val attendanceList = mutableListOf<AttendanceRecord>()
        val attArr = root.optJSONArray("attendance")
        if (attArr != null) {
            for (i in 0 until attArr.length()) {
                val obj = attArr.optJSONObject(i) ?: continue
                val date = runCatching { LocalDate.parse(obj.getString("date")) }.getOrNull() ?: continue
                val status = runCatching {
                    AttendanceStatus.valueOf(obj.optString("status", AttendanceStatus.PRESENT.name))
                }.getOrDefault(AttendanceStatus.PRESENT)
                attendanceList.add(
                    AttendanceRecord(
                        date = date,
                        checkInMillis = if (obj.has("checkInMillis") && !obj.isNull("checkInMillis")) obj.optLong("checkInMillis") else null,
                        checkOutMillis = if (obj.has("checkOutMillis") && !obj.isNull("checkOutMillis")) obj.optLong("checkOutMillis") else null,
                        workedMinutes = obj.optLong("workedMinutes", 0L),
                        status = status,
                        locationLabel = obj.optString("locationLabel", "").ifBlank { null },
                        notes = obj.optString("notes", "").ifBlank { null },
                        isDemo = false,
                        isEdited = obj.optBoolean("isEdited", false),
                        editedAtMillis = if (obj.has("editedAtMillis") && !obj.isNull("editedAtMillis")) obj.optLong("editedAtMillis") else null,
                        editReason = obj.optString("editReason", "").ifBlank { null },
                        siteName = obj.optString("siteName", "").ifBlank { null },
                        customDailyPay = if (obj.has("customDailyPay") && !obj.isNull("customDailyPay")) obj.optDouble("customDailyPay") else null
                    )
                )
            }
        }

        val txnsList = mutableListOf<SalaryTransaction>()
        val txnArr = root.optJSONArray("transactions")
        if (txnArr != null) {
            for (i in 0 until txnArr.length()) {
                val obj = txnArr.optJSONObject(i) ?: continue
                val date = runCatching { LocalDate.parse(obj.getString("date")) }.getOrNull() ?: continue
                val type = runCatching {
                    TransactionType.valueOf(obj.optString("type", TransactionType.ADVANCE.name))
                }.getOrDefault(TransactionType.ADVANCE)
                val amount = obj.optDouble("amount", 0.0)
                if (amount <= 0.0) continue
                txnsList.add(
                    SalaryTransaction(
                        date = date,
                        type = type,
                        amount = amount,
                        note = obj.optString("note", ""),
                        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                    )
                )
            }
        }

        val leavesList = mutableListOf<LeaveRequest>()
        val leaveArr = root.optJSONArray("leaves")
        if (leaveArr != null) {
            for (i in 0 until leaveArr.length()) {
                val obj = leaveArr.optJSONObject(i) ?: continue
                val start = runCatching { LocalDate.parse(obj.getString("startDate")) }.getOrNull() ?: continue
                val end = runCatching { LocalDate.parse(obj.getString("endDate")) }.getOrNull() ?: continue
                val type = runCatching {
                    LeaveType.valueOf(obj.optString("type", LeaveType.CASUAL.name))
                }.getOrDefault(LeaveType.CASUAL)
                val status = runCatching {
                    LeaveStatus.valueOf(obj.optString("status", LeaveStatus.PENDING.name))
                }.getOrDefault(LeaveStatus.PENDING)
                leavesList.add(
                    LeaveRequest(
                        type = type,
                        startDate = start,
                        endDate = end,
                        reason = obj.optString("reason", ""),
                        status = status,
                        appliedAtMillis = obj.optLong("appliedAtMillis", System.currentTimeMillis()),
                        isDemo = false
                    )
                )
            }
        }

        BackupSnapshot(
            schemaVersion = schemaVersion,
            exportedAtMillis = exportedAt,
            profile = profile,
            rules = rules,
            salaryRules = salaryRules,
            attendance = attendanceList,
            transactions = txnsList,
            leaves = leavesList
        )
    }
}
