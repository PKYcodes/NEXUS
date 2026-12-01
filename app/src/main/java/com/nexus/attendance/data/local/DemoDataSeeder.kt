package com.nexus.attendance.data.local

import com.nexus.attendance.data.local.db.AttendanceEntity
import com.nexus.attendance.data.local.db.LeaveEntity
import com.nexus.attendance.domain.logic.AttendanceCalculator
import com.nexus.attendance.domain.model.AttendanceRules
import com.nexus.attendance.domain.model.LeaveStatus
import com.nexus.attendance.domain.model.LeaveType
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Generates clearly flagged sample records (isDemo = true) strictly when
 * the user explicitly enables Demo Mode. Never mixed silently with real data.
 */
object DemoDataSeeder {

    fun generateSampleAttendance(
        rules: AttendanceRules,
        today: LocalDate = LocalDate.now()
    ): List<AttendanceEntity> {
        val zone = ZoneId.systemDefault()
        val list = mutableListOf<AttendanceEntity>()

        for (daysAgo in 1..20) {
            val date = today.minusDays(daysAgo.toLong())
            if (rules.weeklyOffDays.contains(date.dayOfWeek)) continue
            if (daysAgo == 6) continue // Leave day sample

            val checkInTime = when {
                daysAgo % 7 == 0 -> rules.officeStartTime.plusMinutes((rules.gracePeriodMinutes + rules.lateThresholdMinutes + 18).toLong())
                daysAgo % 5 == 0 -> rules.officeStartTime.plusMinutes(5)
                else -> rules.officeStartTime.minusMinutes(6)
            }
            val checkOutTime = when {
                daysAgo == 11 -> checkInTime.plusHours(5) // Half-day sample
                else -> LocalTime.of(
                    rules.officeEndHour.coerceIn(0, 23),
                    rules.officeEndMinute.coerceIn(0, 59)
                ).plusMinutes((daysAgo % 4) * 8L)
            }

            val inMillis = date.atTime(checkInTime).atZone(zone).toInstant().toEpochMilli()
            val outMillis = date.atTime(checkOutTime).atZone(zone).toInstant().toEpochMilli()
            val worked = AttendanceCalculator.calculateWorkedMinutes(inMillis, outMillis, rules.breakDurationMinutes)
            val status = AttendanceCalculator.evaluateFinalStatus(checkInTime, worked, rules)

            list.add(
                AttendanceEntity(
                    dateIso = date.toString(),
                    checkInMillis = inMillis,
                    checkOutMillis = outMillis,
                    workedMinutes = worked,
                    status = status.name,
                    locationLabel = "Demo Office Campus",
                    notes = "Sample record (Demo Mode)",
                    isDemo = true
                )
            )
        }
        return list
    }

    fun generateSampleLeaves(today: LocalDate = LocalDate.now()): List<LeaveEntity> {
        val pastLeave = today.minusDays(6)
        val upcomingStart = today.plusDays(5)
        val upcomingEnd = today.plusDays(6)
        return listOf(
            LeaveEntity(
                type = LeaveType.CASUAL.name,
                startDateIso = pastLeave.toString(),
                endDateIso = pastLeave.toString(),
                reason = "Family appointment (Sample Demo Entry)",
                status = LeaveStatus.APPROVED.name,
                appliedAtMillis = System.currentTimeMillis() - 86_400_000L * 8,
                isDemo = true
            ),
            LeaveEntity(
                type = LeaveType.ANNUAL.name,
                startDateIso = upcomingStart.toString(),
                endDateIso = upcomingEnd.toString(),
                reason = "Planned short break (Sample Demo Entry)",
                status = LeaveStatus.PENDING.name,
                appliedAtMillis = System.currentTimeMillis() - 86_400_000L,
                isDemo = true
            )
        )
    }
}
