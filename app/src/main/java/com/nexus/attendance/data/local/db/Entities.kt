package com.nexus.attendance.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nexus.attendance.domain.model.AttendanceRecord
import com.nexus.attendance.domain.model.AttendanceStatus
import com.nexus.attendance.domain.model.LeaveRequest
import com.nexus.attendance.domain.model.LeaveStatus
import com.nexus.attendance.domain.model.LeaveType
import java.time.LocalDate

@Entity(
    tableName = "users",
    indices = [Index(value = ["identifier"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val identifier: String,
    val fullName: String,
    val email: String = "",
    val phone: String = "",
    val employeeId: String = "",
    val passwordHash: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attendance_records",
    indices = [Index(value = ["dateIso"], unique = true)]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String,
    val checkInMillis: Long? = null,
    val checkOutMillis: Long? = null,
    val workedMinutes: Long = 0L,
    val status: String,
    val locationLabel: String? = null,
    val notes: String? = null,
    val isDemo: Boolean = false,
    val isEdited: Boolean = false,
    val editedAtMillis: Long? = null,
    val editReason: String? = null
) {
    fun toDomain(): AttendanceRecord = AttendanceRecord(
        id = id,
        date = LocalDate.parse(dateIso),
        checkInMillis = checkInMillis,
        checkOutMillis = checkOutMillis,
        workedMinutes = workedMinutes,
        status = runCatching { AttendanceStatus.valueOf(status) }.getOrDefault(AttendanceStatus.PRESENT),
        locationLabel = locationLabel,
        notes = notes,
        isDemo = isDemo,
        isEdited = isEdited,
        editedAtMillis = editedAtMillis,
        editReason = editReason
    )

    companion object {
        fun fromDomain(record: AttendanceRecord): AttendanceEntity = AttendanceEntity(
            id = record.id,
            dateIso = record.date.toString(),
            checkInMillis = record.checkInMillis,
            checkOutMillis = record.checkOutMillis,
            workedMinutes = record.workedMinutes,
            status = record.status.name,
            locationLabel = record.locationLabel,
            notes = record.notes,
            isDemo = record.isDemo,
            isEdited = record.isEdited,
            editedAtMillis = record.editedAtMillis,
            editReason = record.editReason
        )
    }
}

@Entity(tableName = "leave_requests")
data class LeaveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String,
    val startDateIso: String,
    val endDateIso: String,
    val reason: String,
    val status: String,
    val appliedAtMillis: Long,
    val isDemo: Boolean = false
) {
    fun toDomain(): LeaveRequest = LeaveRequest(
        id = id,
        type = runCatching { LeaveType.valueOf(type) }.getOrDefault(LeaveType.CASUAL),
        startDate = LocalDate.parse(startDateIso),
        endDate = LocalDate.parse(endDateIso),
        reason = reason,
        status = runCatching { LeaveStatus.valueOf(status) }.getOrDefault(LeaveStatus.PENDING),
        appliedAtMillis = appliedAtMillis,
        isDemo = isDemo
    )

    companion object {
        fun fromDomain(leave: LeaveRequest): LeaveEntity = LeaveEntity(
            id = leave.id,
            type = leave.type.name,
            startDateIso = leave.startDate.toString(),
            endDateIso = leave.endDate.toString(),
            reason = leave.reason,
            status = leave.status.name,
            appliedAtMillis = leave.appliedAtMillis,
            isDemo = leave.isDemo
        )
    }
}
