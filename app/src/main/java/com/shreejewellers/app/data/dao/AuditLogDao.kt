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
}
