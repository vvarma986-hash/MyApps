package com.shreejewellers.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.shreejewellers.app.data.entity.AuditLogEntity

@Dao
interface AuditLogDao {
    @Insert
    suspend fun insert(log: AuditLogEntity): Long

    @Query("SELECT * FROM audit_logs ORDER BY createdAtEpoch DESC LIMIT 200")
    suspend fun latest(): List<AuditLogEntity>

    @Query(
        "SELECT * FROM audit_logs WHERE entityType = 'RATE_CONFIRMATION' " +
            "ORDER BY createdAtEpoch DESC LIMIT 50"
    )
    suspend fun rateConfirmationHistory(): List<AuditLogEntity>

    @Query(
        "SELECT * FROM audit_logs WHERE entityType = 'CUSTOMER_MESSAGE' AND entityId = :customerId " +
            "ORDER BY createdAtEpoch DESC LIMIT 20"
    )
    suspend fun customerMessageHistory(customerId: Long): List<AuditLogEntity>

    @Query(
        "SELECT * FROM audit_logs WHERE entityType = 'LOAN' AND entityId = :loanId " +
            "ORDER BY createdAtEpoch DESC"
    )
    suspend fun forLoan(loanId: Long): List<AuditLogEntity>
}
