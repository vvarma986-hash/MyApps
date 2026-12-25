package com.shreejewellers.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "application_settings")
data class AppSettingEntity(
    @PrimaryKey
    val key: String,
    val value: String,
    val updatedAtEpoch: Long,
)
