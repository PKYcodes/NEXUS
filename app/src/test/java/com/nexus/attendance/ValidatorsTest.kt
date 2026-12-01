package com.nexus.attendance

import com.nexus.attendance.domain.logic.Validators
import com.nexus.attendance.domain.model.AttendanceRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ValidatorsTest {

    @Test
    fun loginIdentifier_acceptsValidEmailAndEmployeeId() {
        assertTrue(Validators.validateLoginIdentifier("alex.mercer@nexus.io").isValid)
        assertTrue(Validators.validateLoginIdentifier("EMP-204").isValid)
        assertFalse(Validators.validateLoginIdentifier("").isValid)
        assertFalse(Validators.validateLoginIdentifier("invalid@email").isValid)
        assertFalse(Validators.validateLoginIdentifier("a").isValid)
    }

    @Test
    fun passwordValidation_enforcesMinimumLength() {
        assertFalse(Validators.validatePassword("12345").isValid)
        assertTrue(Validators.validatePassword("secure123").isValid)
    }

    @Test
    fun leaveRequestValidation_rejectsEndBeforeStartAndShortReason() {
        val start = LocalDate.of(2026, 11, 20)
        val endBefore = LocalDate.of(2026, 11, 18)
        val endValid = LocalDate.of(2026, 11, 22)

        assertFalse(Validators.validateLeaveRequest(start, endBefore, "Family event").isValid)
        assertFalse(Validators.validateLeaveRequest(start, endValid, "Hi").isValid)
        assertTrue(Validators.validateLeaveRequest(start, endValid, "Medical checkup").isValid)
    }

    @Test
    fun attendanceRulesValidation_rejectsInvalidOfficeWindow() {
        val validRules = AttendanceRules()
        assertTrue(Validators.validateAttendanceRules(validRules).isValid)

        val invalidWindow = AttendanceRules(officeStartHour = 18, officeEndHour = 9)
        assertFalse(Validators.validateAttendanceRules(invalidWindow).isValid)

        val invalidBreak = AttendanceRules(breakDurationMinutes = 240)
        assertFalse(Validators.validateAttendanceRules(invalidBreak).isValid)
    }
}
