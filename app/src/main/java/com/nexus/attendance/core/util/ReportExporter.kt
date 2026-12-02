package com.nexus.attendance.core.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.nexus.attendance.domain.logic.SalaryCalculator
import com.nexus.attendance.domain.model.MonthlyReport
import com.nexus.attendance.domain.model.SalaryBreakdown
import com.nexus.attendance.domain.model.UserProfile
import java.io.File
import java.io.FileOutputStream

class ReportExporter(private val context: Context) {

    private fun reportsDir(): File {
        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun exportMonthlyCsv(
        report: MonthlyReport,
        profile: UserProfile,
        salary: SalaryBreakdown? = null
    ): Result<File> = runCatching {
        val filename = "NEXUS_Attendance_${report.yearMonth}.csv"
        val outFile = File(reportsDir(), filename)

        val sb = StringBuilder()
        sb.appendLine("NEXUS Attendance Report,${report.yearMonth}")
        sb.appendLine("Employee,${escapeCsv(profile.fullName)},Employee ID,${escapeCsv(profile.employeeId)}")
        sb.appendLine("Department,${escapeCsv(profile.department)},Attendance %,${report.attendancePercentage}%")
        if (salary != null) {
            sb.appendLine("Estimated Salary,${escapeCsv(SalaryCalculator.formatCurrency(salary.estimatedTotalSalary, salary.currencySymbol))},Paid Days,${salary.totalPaidDays} (incl. ${salary.paidWeeklyOffDays} Sun),Overtime Pay,${escapeCsv(SalaryCalculator.formatCurrency(salary.overtimePay, salary.currencySymbol))}")
        }
        sb.appendLine()
        sb.appendLine("Date,Status,Check-In,Check-Out,Worked Hours,Location,Duty Note,Edited,Edited On,Data Source")
        for (record in report.records) {
            sb.appendLine(
                listOf(
                    DateTimeUtils.formatIsoDate(record.date),
                    record.status.label,
                    DateTimeUtils.formatEpochTime(record.checkInMillis),
                    DateTimeUtils.formatEpochTime(record.checkOutMillis),
                    DateTimeUtils.formatMinutesAsDuration(record.workedMinutes),
                    record.locationLabel ?: "-",
                    record.notes ?: "-",
                    if (record.isEdited) "Edited" else "Original",
                    if (record.isEdited) DateTimeUtils.formatEpochDateTime(record.editedAtMillis) else "-",
                    if (record.isDemo) "Demo" else "Recorded"
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        outFile.writeText(sb.toString())
        outFile
    }

    fun exportMonthlyPdf(
        report: MonthlyReport,
        profile: UserProfile,
        salary: SalaryBreakdown? = null
    ): Result<File> = runCatching {
        val filename = "NEXUS_Attendance_${report.yearMonth}.pdf"
        val outFile = File(reportsDir(), filename)

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas

        val headerBgPaint = Paint().apply { color = Color.parseColor("#080D24") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#91E8FF")
            textSize = 11f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#182653")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1A2238")
            textSize = 9.5f
            isAntiAlias = true
        }
        val notePaint = Paint().apply {
            color = Color.parseColor("#0E7C9E")
            textSize = 8.5f
            isAntiAlias = true
        }
        val editedPaint = Paint().apply {
            color = Color.parseColor("#B87409")
            textSize = 8.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#D6DFEE")
            strokeWidth = 1f
        }

        // Top Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, headerBgPaint)
        canvas.drawText("NEXUS ATTENDANCE REPORT", 36f, 44f, titlePaint)
        canvas.drawText(
            "${DateTimeUtils.formatMonthYear(report.yearMonth)}  |  ${profile.fullName.ifBlank { "Employee" }} (${profile.employeeId.ifBlank { "N/A" }})",
            36f,
            70f,
            subtitlePaint
        )

        var y = 128f
        canvas.drawText("Monthly Summary", 36f, y, sectionPaint)
        y += 22f
        val summaryLine1 = "Attendance: ${report.attendancePercentage}%   |   Present: ${report.presentDays}   |   Late: ${report.lateDays}   |   Half Day: ${report.halfDays}"
        val summaryLine2 = "Absent: ${report.absentDays}   |   Leave: ${report.leaveDays}   |   Total Hours: ${DateTimeUtils.formatMinutesAsDuration(report.totalWorkedMinutes)}   |   Avg/Day: ${DateTimeUtils.formatMinutesAsDuration(report.averageWorkedMinutes)}"
        canvas.drawText(summaryLine1, 36f, y, bodyPaint)
        y += 18f
        canvas.drawText(summaryLine2, 36f, y, bodyPaint)
        y += 18f
        if (salary != null) {
            val salLine = "Net In-Hand: ${SalaryCalculator.formatCurrency(salary.netInHandSalary, salary.currencySymbol)}   |   Earned: ${SalaryCalculator.formatCurrency(salary.estimatedTotalSalary, salary.currencySymbol)}   |   Adv: -${SalaryCalculator.formatCurrency(salary.totalAdvances, salary.currencySymbol)}   |   Exp: +${SalaryCalculator.formatCurrency(salary.totalExpenses, salary.currencySymbol)}"
            canvas.drawText(salLine, 36f, y, bodyPaint)
            y += 16f
        }
        canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)

        y += 26f
        canvas.drawText("Daily Attendance Log", 36f, y, sectionPaint)
        y += 20f

        val headerTextPaint = Paint(bodyPaint).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Date", 36f, y, headerTextPaint)
        canvas.drawText("Status", 120f, y, headerTextPaint)
        canvas.drawText("Check-In", 205f, y, headerTextPaint)
        canvas.drawText("Check-Out", 285f, y, headerTextPaint)
        canvas.drawText("Duration", 365f, y, headerTextPaint)
        canvas.drawText("Audit", 440f, y, headerTextPaint)
        y += 8f
        canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
        y += 16f

        if (report.records.isEmpty()) {
            canvas.drawText("No attendance records saved for this month.", 36f, y, bodyPaint)
        } else {
            for (record in report.records) {
                if (y > pageHeight - 68f) {
                    pdf.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    page = pdf.startPage(pageInfo)
                    canvas = page.canvas
                    y = 48f
                }
                canvas.drawText(DateTimeUtils.formatIsoDate(record.date), 36f, y, bodyPaint)
                canvas.drawText(record.status.label, 120f, y, bodyPaint)
                canvas.drawText(DateTimeUtils.formatEpochTime(record.checkInMillis), 205f, y, bodyPaint)
                canvas.drawText(DateTimeUtils.formatEpochTime(record.checkOutMillis), 285f, y, bodyPaint)
                canvas.drawText(DateTimeUtils.formatMinutesAsDuration(record.workedMinutes), 365f, y, bodyPaint)
                val auditLabel = if (record.isEdited) "Edited" else if (record.isDemo) "Demo" else "Original"
                canvas.drawText(auditLabel, 440f, y, if (record.isEdited) editedPaint else bodyPaint)
                y += 15f
                if (!record.notes.isNullOrBlank()) {
                    canvas.drawText("  Note: ${record.notes}", 36f, y, notePaint)
                    y += 13f
                }
                if (record.isEdited) {
                    val editedStamp = DateTimeUtils.formatEpochDateTime(record.editedAtMillis)
                    canvas.drawText("  Edited on $editedStamp", 36f, y, editedPaint)
                    y += 13f
                }
            }
        }

        pdf.finishPage(page)
        FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        pdf.close()
        outFile
    }

    fun shareFile(file: File, mimeType: String): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Share ${file.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }


    fun shareWhatsAppSalarySlip(
        report: MonthlyReport,
        profile: UserProfile,
        salary: SalaryBreakdown?
    ): Result<Unit> = runCatching {
        val monthStr = DateTimeUtils.formatMonthYear(report.yearMonth)
        val empName = profile.fullName.ifBlank { "Employee" }
        val empId = profile.employeeId.ifBlank { "N/A" }

        val slipText = buildString {
            appendLine("*NEXUS — MONTHLY SALARY SLIP*")
            appendLine("Month: *$monthStr*")
            appendLine("Employee: *$empName* ($empId)")
            appendLine("────────────────────")
            appendLine("Present: ${report.presentDays}d | Late: ${report.lateDays}d | Half: ${report.halfDays}d")
            appendLine("Absent: ${report.absentDays}d | Leave: ${report.leaveDays}d | Holidays: ${report.holidayDays}d")
            appendLine("Total Worked: ${DateTimeUtils.formatMinutesAsDuration(report.totalWorkedMinutes)}")
            if (salary != null) {
                val c = salary.currencySymbol
                appendLine("────────────────────")
                appendLine("Package: ${SalaryCalculator.formatCurrency(salary.monthlySalary, c)} (${salary.basis.label})")
                appendLine("Paid Days: ${salary.totalPaidDays}d (incl. ${salary.paidWeeklyOffDays} Sun, ${salary.paidHolidayDays} Hol)")
                appendLine("Base Earned: ${SalaryCalculator.formatCurrency(salary.baseEarnedSalary, c)}")
                appendLine("Overtime (${DateTimeUtils.formatMinutesAsDuration(salary.overtimeMinutes)}): +${SalaryCalculator.formatCurrency(salary.overtimePay, c)}")
                if (salary.totalAdvances > 0.0) {
                    appendLine("Advance / Udhaar: -${SalaryCalculator.formatCurrency(salary.totalAdvances, c)}")
                }
                if (salary.totalExpenses > 0.0) {
                    appendLine("Expense / Kharcha: +${SalaryCalculator.formatCurrency(salary.totalExpenses, c)}")
                }
                appendLine("────────────────────")
                appendLine("*NET IN-HAND: ${SalaryCalculator.formatCurrency(salary.netInHandSalary, c)}*")
            }
            appendLine()
            append("_Generated by NEXUS • Powered by RV Group LTD_")
        }

        val waIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_TEXT, slipText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedWhatsApp = runCatching {
            context.startActivity(waIntent)
            true
        }.getOrDefault(false)

        if (!launchedWhatsApp) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, slipText)
                putExtra(Intent.EXTRA_SUBJECT, "NEXUS Salary Slip - $monthStr")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(fallback, "Share Salary Slip").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n")
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }
}
