package com.nexus.attendance.core.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nexus.attendance.data.local.db.NexusDatabase
import com.nexus.attendance.domain.model.AttendanceRules
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class ShiftReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val kind = inputData.getString(KEY_KIND) ?: KIND_START
        val hour = inputData.getInt(KEY_HOUR, 9)
        val minute = inputData.getInt(KEY_MINUTE, 0)

        val helper = NotificationHelper(applicationContext)
        if (kind == KIND_START) {
            helper.sendPunchConfirmation(
                title = "NEXUS — Shift Starting Soon",
                message = "Don't forget to Check In for your duty today."
            )
        } else {
            helper.sendPunchConfirmation(
                title = "NEXUS — Shift Closing Reminder",
                message = "Remember to Check Out so your working hours and salary are logged."
            )
        }

        ShiftReminderScheduler.scheduleSingle(applicationContext, kind, hour, minute, forceNextDay = true)
        return Result.success()
    }

    companion object {
        const val KEY_KIND = "reminder_kind"
        const val KEY_HOUR = "reminder_hour"
        const val KEY_MINUTE = "reminder_minute"
        const val KIND_START = "shift_start"
        const val KIND_END = "shift_end"
    }
}

/**
 * Progressive Check-Out Follow-Up Worker:
 * 1. Fires 30 minutes after configured shift duration completes (e.g. 8h 30m after Check-In).
 * 2. Repeats every 2 hours while still Checked In.
 * 3. Sends a final 10:00 PM reminder letting the user enter their actual exit time (e.g. 9:00 PM)
 *    without marking the record as Edited.
 */
class ActiveDutyFollowUpWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val todayRec = runCatching {
            NexusDatabase.getInstance(applicationContext)
                .attendanceDao()
                .getByDate(LocalDate.now().toString())
                ?.toDomain()
        }.getOrNull()

        // Already checked out or no active punch today -> stop cleanly
        if (todayRec == null || todayRec.checkOutMillis != null) {
            NotificationHelper(applicationContext).cancelOngoingPunchInNotification()
            return Result.success()
        }

        val isFinalNight = inputData.getBoolean(KEY_IS_FINAL_NIGHT, false)
        val checkInMillis = todayRec.checkInMillis ?: System.currentTimeMillis()
        val elapsedMins = ((System.currentTimeMillis() - checkInMillis) / 60_000L).coerceAtLeast(0L)
        val elapsedStr = DateTimeUtils.formatMinutesAsDuration(elapsedMins)
        val helper = NotificationHelper(applicationContext)

        if (isFinalNight) {
            helper.sendCheckOutPrompt(
                title = "NEXUS • Punch Out Reminder (10:00 PM)",
                message = "Aap abhi tak Checked In hain ($elapsedStr). Agar aap pehle nikal gaye the to app kholkar apna actual exit time daal kar Check Out kar sakte hain (bina Edited tag ke)."
            )
            return Result.success()
        }

        helper.sendCheckOutPrompt(
            title = "NEXUS • Kya aap Punch Out kar rahe hain?",
            message = "Aapki duty $elapsedStr complete ho chuki hai. Agar duty khatam ho gayi hai to Check Out karein, warna continue rakhein."
        )

        // Schedule next check-in 2 hours later (only if before 10:00 PM)
        val now = LocalDateTime.now()
        val cutoff10Pm = now.with(LocalTime.of(22, 0))
        if (now.plusHours(2).isBefore(cutoff10Pm)) {
            ShiftReminderScheduler.scheduleNextFollowUp(applicationContext, delayMinutes = 120L)
        }
        return Result.success()
    }

    companion object {
        const val KEY_IS_FINAL_NIGHT = "is_final_night"
    }
}

object ShiftReminderScheduler {

    private const val WORK_START = "nexus_daily_shift_start_reminder"
    private const val WORK_END = "nexus_daily_shift_end_reminder"
    private const val WORK_FOLLOW_UP = "nexus_active_duty_follow_up"
    private const val WORK_FINAL_NIGHT = "nexus_active_duty_final_10pm"

    fun syncReminders(context: Context, enabled: Boolean, rules: AttendanceRules) {
        if (!enabled) {
            cancelDailyReminders(context)
            return
        }
        scheduleSingle(
            context = context,
            kind = ShiftReminderWorker.KIND_START,
            hour = rules.officeStartHour,
            minute = rules.officeStartMinute,
            forceNextDay = false
        )
        scheduleSingle(
            context = context,
            kind = ShiftReminderWorker.KIND_END,
            hour = rules.officeEndHour,
            minute = rules.officeEndMinute,
            forceNextDay = false
        )
    }

    /**
     * Called on Check-In:
     * - First follow-up at (shift duration + 30 min), then every 2 hours while still Checked In.
     * - Final 10:00 PM reminder if user forgot to Punch Out.
     */
    fun scheduleActiveDutyFollowUps(context: Context, rules: AttendanceRules) {
        val firstDelayMinutes = (rules.minWorkingMinutes + 30).coerceAtLeast(30).toLong()
        scheduleNextFollowUp(context, delayMinutes = firstDelayMinutes)

        val now = LocalDateTime.now()
        val tenPm = now.with(LocalTime.of(22, 0))
        if (tenPm.isAfter(now)) {
            val delayTo10Pm = Duration.between(now, tenPm).toMinutes().coerceAtLeast(1L)
            val data = Data.Builder()
                .putBoolean(ActiveDutyFollowUpWorker.KEY_IS_FINAL_NIGHT, true)
                .build()
            val nightReq = OneTimeWorkRequestBuilder<ActiveDutyFollowUpWorker>()
                .setInitialDelay(delayTo10Pm, TimeUnit.MINUTES)
                .setInputData(data)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_FINAL_NIGHT,
                ExistingWorkPolicy.REPLACE,
                nightReq
            )
        }
    }

    fun scheduleNextFollowUp(context: Context, delayMinutes: Long) {
        val data = Data.Builder()
            .putBoolean(ActiveDutyFollowUpWorker.KEY_IS_FINAL_NIGHT, false)
            .build()
        val req = OneTimeWorkRequestBuilder<ActiveDutyFollowUpWorker>()
            .setInitialDelay(delayMinutes.coerceAtLeast(1L), TimeUnit.MINUTES)
            .setInputData(data)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_FOLLOW_UP,
            ExistingWorkPolicy.REPLACE,
            req
        )
    }

    fun cancelActiveDutyFollowUps(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(WORK_FOLLOW_UP)
        wm.cancelUniqueWork(WORK_FINAL_NIGHT)
    }

    fun scheduleSingle(
        context: Context,
        kind: String,
        hour: Int,
        minute: Int,
        forceNextDay: Boolean
    ) {
        val now = LocalDateTime.now()
        var target = now.with(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        if (forceNextDay || !target.isAfter(now)) {
            target = target.plusDays(1)
        }
        val delayMinutes = Duration.between(now, target).toMinutes().coerceAtLeast(1L)

        val data = Data.Builder()
            .putString(ShiftReminderWorker.KEY_KIND, kind)
            .putInt(ShiftReminderWorker.KEY_HOUR, hour)
            .putInt(ShiftReminderWorker.KEY_MINUTE, minute)
            .build()

        val request = OneTimeWorkRequestBuilder<ShiftReminderWorker>()
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .setInputData(data)
            .build()

        val workName = if (kind == ShiftReminderWorker.KIND_START) WORK_START else WORK_END
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelDailyReminders(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(WORK_START)
        wm.cancelUniqueWork(WORK_END)
    }
}
