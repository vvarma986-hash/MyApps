package com.shreejewellers.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true)
    val auditId: Long = 0L,
    val entityType: String,
    val entityId: Long,
    val action: String,
    val message: String,
    val createdAtEpoch: Long,
    val actor: String = "system",
)
