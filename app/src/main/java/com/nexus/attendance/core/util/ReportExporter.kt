package com.nexus.attendance.core.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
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


    fun generateSalarySlipImage(
        report: MonthlyReport,
        profile: UserProfile,
        salary: SalaryBreakdown?
    ): Result<File> = runCatching {
        val width = 1080
        val height = 1480
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Deep Aurora Dark Background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    Color.parseColor("#080D24"),
                    Color.parseColor("#0F173B"),
                    Color.parseColor("#141236")
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Soft Aurora Glow Orbs (matching Nova / NEXUS Liquid Glass aesthetic)
        fun drawOrb(cx: Float, cy: Float, radius: Float, centerColor: Int) {
            val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, radius,
                    intArrayOf(centerColor, Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, radius, orbPaint)
        }
        drawOrb(width * 0.16f, height * 0.14f, 440f, Color.argb(72, 145, 232, 255))
        drawOrb(width * 0.86f, height * 0.22f, 460f, Color.argb(82, 155, 140, 255))
        drawOrb(width * 0.82f, height * 0.84f, 480f, Color.argb(70, 97, 221, 180))
        drawOrb(width * 0.20f, height * 0.80f, 400f, Color.argb(55, 255, 140, 168))

        // 3. Outer Frosted Liquid Glass Card
        val cardRect = RectF(70f, 84f, width - 70f, height - 84f)
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                intArrayOf(
                    Color.argb(46, 255, 255, 255),
                    Color.argb(38, 24, 38, 83),
                    Color.argb(115, 8, 13, 36)
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardFill)

        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                intArrayOf(
                    Color.argb(135, 145, 232, 255),
                    Color.argb(65, 255, 255, 255),
                    Color.argb(115, 155, 140, 255)
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardBorder)

        // Typography Paints
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#91E8FF")
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B5C2E3")
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val heroLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9B8CFF")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.15f
        }
        val heroAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#61DDB4")
            textSize = 86f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(22f, 0f, 0f, Color.argb(145, 97, 221, 180))
        }
        val rowLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B5C2E3")
            textSize = 29f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        val rowValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, 255, 255, 255)
            strokeWidth = 1.6f
        }

        val cx = width / 2f
        val leftX = 128f
        val rightX = width - 128f
        val monthStr = DateTimeUtils.formatMonthYear(report.yearMonth)
        val empName = profile.fullName.ifBlank { "NEXUS Employee" }
        val empId = profile.employeeId.ifBlank { "N/A" }

        // 4. Header & Hero Net Salary
        var y = 186f
        canvas.drawText("✦ NEXUS SALARY SLIP", cx, y, brandPaint)
        y += 54f
        canvas.drawText("$empName  •  $empId", cx, y, subHeaderPaint)
        y += 42f
        canvas.drawText(monthStr, cx, y, subHeaderPaint)

        y += 88f
        canvas.drawText(
            if (salary != null) "NET IN-HAND SALARY" else "MONTHLY ATTENDANCE",
            cx,
            y,
            heroLabelPaint
        )
        y += 96f
        val heroText = if (salary != null) {
            SalaryCalculator.formatCurrency(salary.netInHandSalary, salary.currencySymbol)
        } else {
            "${report.attendancePercentage}%"
        }
        canvas.drawText(heroText, cx, y, heroAmountPaint)

        y += 48f
        canvas.drawLine(leftX, y, rightX, y, dividerPaint)

        // 5. Crisp Attendance & Salary Breakdown Rows
        fun drawRow(label: String, value: String, valueColor: Int = Color.WHITE) {
            y += 56f
            rowValPaint.color = valueColor
            canvas.drawText(label, leftX, y, rowLabelPaint)
            canvas.drawText(value, rightX, y, rowValPaint)
        }

        drawRow(
            "Attendance Score",
            "${report.attendancePercentage}%  (${report.presentDays + report.lateDays}P / ${report.halfDays}H / ${report.absentDays}A)",
            Color.parseColor("#91E8FF")
        )
        drawRow(
            "Total Worked Hours",
            DateTimeUtils.formatMinutesAsDuration(report.totalWorkedMinutes)
        )

        if (salary != null) {
            val c = salary.currencySymbol
            drawRow(
                "Monthly Package",
                "${SalaryCalculator.formatCurrency(salary.monthlySalary, c)} (${salary.divisorDays}d)"
            )
            drawRow(
                "Paid Days",
                "${salary.totalPaidDays} d  (Sun: ${salary.paidWeeklyOffDays}, Hol: ${salary.paidHolidayDays})",
                Color.parseColor("#61DDB4")
            )
            drawRow(
                "Base Earned",
                SalaryCalculator.formatCurrency(salary.baseEarnedSalary, c)
            )
            drawRow(
                "Overtime (${DateTimeUtils.formatMinutesAsDuration(salary.overtimeMinutes)})",
                "+${SalaryCalculator.formatCurrency(salary.overtimePay, c)}",
                Color.parseColor("#9B8CFF")
            )
            if (salary.totalAdvances > 0.0) {
                drawRow(
                    "Advance / Udhaar",
                    "-${SalaryCalculator.formatCurrency(salary.totalAdvances, c)}",
                    Color.parseColor("#FF8CA8")
                )
            }
            if (salary.totalExpenses > 0.0) {
                drawRow(
                    "Expense / Kharcha",
                    "+${SalaryCalculator.formatCurrency(salary.totalExpenses, c)}",
                    Color.parseColor("#61DDB4")
                )
            }
        }

        // 6. Timestamp + Branded Footer (RV Group LTD | ❤️ BY PANKAJ)
        val footerTop = cardRect.bottom - 182f
        canvas.drawLine(leftX, footerTop, rightX, footerTop, dividerPaint)

        val timestampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7D8CB8")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        val poweredPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#91E8FF")
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        val creditPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.10f
        }

        val nowStamp = DateTimeUtils.formatEpochDateTime(System.currentTimeMillis())
        canvas.drawText(nowStamp, cx, footerTop + 48f, timestampPaint)
        canvas.drawText("── powered by RV GROUP LTD ──", cx, footerTop + 98f, poweredPaint)
        canvas.drawText("RV Group LTD  |  ♥ BY PANKAJ", cx, footerTop + 144f, creditPaint)

        val outFile = File(reportsDir(), "NEXUS_Salary_Slip_${report.yearMonth}.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bitmap.recycle()
        outFile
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
            append("_Powered by RV Group LTD • Developed by Pankaj_")
        }

        val imageFile = generateSalarySlipImage(report, profile, salary).getOrThrow()
        val imageUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile
        )

        val waIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_STREAM, imageUri)
            putExtra(Intent.EXTRA_TEXT, slipText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedWhatsApp = runCatching {
            context.startActivity(waIntent)
            true
        }.getOrDefault(false)

        if (!launchedWhatsApp) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, imageUri)
                putExtra(Intent.EXTRA_TEXT, slipText)
                putExtra(Intent.EXTRA_SUBJECT, "NEXUS Salary Slip - $monthStr")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(fallback, "Share Salary Slip Image").apply {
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
