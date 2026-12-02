package com.nexus.attendance.core.util

import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.EmailAlertSettings
import com.nexus.attendance.domain.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Automated silent background email sender powered by Brevo Transactional Email API v3
 * (300 free emails/day). API key is stored locally by the user in Settings (never hardcoded).
 */
class BrevoEmailService {

    suspend fun sendPunchAlert(
        settings: EmailAlertSettings,
        profile: UserProfile,
        record: AttendanceRecord,
        isCheckIn: Boolean
    ): Result<Unit> {
        if (!settings.enabled) return Result.success(Unit)
        val actionLabel = if (isCheckIn) "Checked In" else "Checked Out"
        val timeLabel = DateTimeUtils.formatEpochTime(
            if (isCheckIn) record.checkInMillis else record.checkOutMillis
        )
        val empName = profile.fullName.ifBlank { "NEXUS Employee" }
        val empId = profile.employeeId.ifBlank { "N/A" }
        val subject = "NEXUS Attendance: $empName $actionLabel ($timeLabel)"

        val htmlBody = buildString {
            append("<div style='font-family:sans-serif;max-width:520px;margin:auto;padding:20px;background:#080D24;color:#FFFFFF;border-radius:14px;'>")
            append("<h2 style='color:#91E8FF;margin-top:0;'>NEXUS Attendance Alert</h2>")
            append("<p style='font-size:15px;'><strong>$empName</strong> ($empId) has <strong>$actionLabel</strong>.</p>")
            append("<table style='width:100%;border-collapse:collapse;margin-top:12px;font-size:14px;'>")
            append("<tr><td style='padding:6px 0;color:#B5C2E3;'>Date</td><td style='padding:6px 0;text-align:right;'>${DateTimeUtils.formatDateDisplay(record.date)}</td></tr>")
            append("<tr><td style='padding:6px 0;color:#B5C2E3;'>Status</td><td style='padding:6px 0;text-align:right;color:#61DDB4;'>${record.status.label}</td></tr>")
            append("<tr><td style='padding:6px 0;color:#B5C2E3;'>Check-In</td><td style='padding:6px 0;text-align:right;'>${DateTimeUtils.formatEpochTime(record.checkInMillis)}</td></tr>")
            append("<tr><td style='padding:6px 0;color:#B5C2E3;'>Check-Out</td><td style='padding:6px 0;text-align:right;'>${DateTimeUtils.formatEpochTime(record.checkOutMillis)}</td></tr>")
            if (!isCheckIn) {
                append("<tr><td style='padding:6px 0;color:#B5C2E3;'>Worked Duration</td><td style='padding:6px 0;text-align:right;color:#9B8CFF;'>${DateTimeUtils.formatMinutesAsDuration(record.workedMinutes)}</td></tr>")
            }
            if (!record.locationLabel.isNullOrBlank()) {
                append("<tr><td style='padding:6px 0;color:#B5C2E3;'>Location</td><td style='padding:6px 0;text-align:right;'>${escapeHtml(record.locationLabel)}</td></tr>")
            }
            if (!record.notes.isNullOrBlank()) {
                append("<tr><td style='padding:6px 0;color:#B5C2E3;'>Duty Note</td><td style='padding:6px 0;text-align:right;'>${escapeHtml(record.notes)}</td></tr>")
            }
            append("</table>")
            append("<p style='margin-top:18px;font-size:11px;color:#7D8CB8;'>Sent automatically via NEXUS • Powered by RV Group LTD</p>")
            append("</div>")
        }

        val recipients = buildList {
            if (settings.bossEmail.isNotBlank()) add(settings.bossEmail.trim())
            if (settings.sendCopyToSelf && profile.email.isNotBlank()) {
                val selfEmail = profile.email.trim()
                if (none { it.equals(selfEmail, ignoreCase = true) }) add(selfEmail)
            }
        }
        return sendEmail(
            apiKey = settings.brevoApiKey,
            senderEmail = settings.senderEmail,
            senderName = empName,
            toEmails = recipients,
            subject = subject,
            htmlContent = htmlBody
        )
    }

    suspend fun sendTestEmail(
        settings: EmailAlertSettings,
        profile: UserProfile
    ): Result<Unit> {
        val recipients = buildList {
            if (settings.bossEmail.isNotBlank()) add(settings.bossEmail.trim())
            if (isEmpty() && profile.email.isNotBlank()) add(profile.email.trim())
        }
        return sendEmail(
            apiKey = settings.brevoApiKey,
            senderEmail = settings.senderEmail,
            senderName = profile.fullName.ifBlank { "NEXUS Attendance" },
            toEmails = recipients,
            subject = "NEXUS Auto Email Test — Connected Successfully",
            htmlContent = "<div style='font-family:sans-serif;padding:18px;background:#080D24;color:#FFFFFF;border-radius:12px;'>" +
                "<h3 style='color:#61DDB4;margin-top:0;'>Brevo Auto Email Connected!</h3>" +
                "<p>Your NEXUS Attendance app is ready to automatically email punch-in and punch-out alerts.</p>" +
                "<p style='font-size:11px;color:#7D8CB8;'>Powered by RV Group LTD</p></div>"
        )
    }

    private suspend fun sendEmail(
        apiKey: String,
        senderEmail: String,
        senderName: String,
        toEmails: List<String>,
        subject: String,
        htmlContent: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            val cleanSender = senderEmail.trim()
            if (cleanKey.isBlank()) throw IllegalArgumentException("Enter your Brevo API Key (xkeysib-...).")
            if (cleanSender.isBlank() || !cleanSender.contains("@")) {
                throw IllegalArgumentException("Enter your verified Brevo Sender Email.")
            }
            if (toEmails.isEmpty()) {
                throw IllegalArgumentException("Enter at least one Boss / Manager recipient email.")
            }

            val toArray = JSONArray()
            toEmails.forEach { email ->
                toArray.put(JSONObject().put("email", email))
            }

            val payload = JSONObject().apply {
                put(
                    "sender",
                    JSONObject()
                        .put("name", senderName.ifBlank { "NEXUS Attendance" })
                        .put("email", cleanSender)
                )
                put("to", toArray)
                put("subject", subject)
                put("htmlContent", htmlContent)
            }

            val conn = (URL("https://api.brevo.com/v3/smtp/email").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("accept", "application/json")
                setRequestProperty("content-type", "application/json")
                setRequestProperty("api-key", cleanKey)
            }

            conn.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            val errBody = if (code !in 200..299) {
                conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            } else ""
            conn.disconnect()

            if (code !in 200..299) {
                val msg = runCatching { JSONObject(errBody).optString("message") }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "Brevo API returned HTTP $code"
                throw IllegalStateException(msg)
            }
        }
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
