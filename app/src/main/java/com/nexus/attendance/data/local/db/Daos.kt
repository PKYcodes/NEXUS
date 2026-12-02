package com.nexus.attendance.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {

    @Query("SELECT * FROM users WHERE identifier = :identifier LIMIT 1")
    suspend fun findByIdentifier(identifier: String): UserEntity?

    @Query("SELECT COUNT(*) FROM users")
    suspend fun countUsers(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity): Long

    @Query("UPDATE users SET passwordHash = :newHash WHERE identifier = :identifier")
    suspend fun updatePassword(identifier: String, newHash: String)
}

@Dao
interface AttendanceDao {

    @Query("SELECT * FROM attendance_records ORDER BY dateIso DESC")
    fun observeAll(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance_records WHERE dateIso = :dateIso LIMIT 1")
    fun observeByDate(dateIso: String): Flow<AttendanceEntity?>

    @Query("SELECT * FROM attendance_records WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getByDate(dateIso: String): AttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AttendanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<AttendanceEntity>)

    @Update
    suspend fun update(entity: AttendanceEntity)

    @Query("DELETE FROM attendance_records WHERE isDemo = 1")
    suspend fun deleteDemoRecords()
}

@Dao
interface LeaveDao {

    @Query("SELECT * FROM leave_requests ORDER BY appliedAtMillis DESC")
    fun observeAll(): Flow<List<LeaveEntity>>

    @Query("SELECT * FROM leave_requests WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LeaveEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LeaveEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<LeaveEntity>)

    @Query("UPDATE leave_requests SET status = :newStatus WHERE id = :id")
    suspend fun updateStatus(id: Long, newStatus: String)

    @Query("DELETE FROM leave_requests WHERE isDemo = 1")
    suspend fun deleteDemoLeaves()
}

@Dao
interface SalaryTransactionDao {

    @Query("SELECT * FROM salary_transactions ORDER BY dateIso DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<SalaryTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SalaryTransactionEntity): Long

    @Query("DELETE FROM salary_transactions WHERE id = :id")
    suspend fun deleteById(id: Long)
}
