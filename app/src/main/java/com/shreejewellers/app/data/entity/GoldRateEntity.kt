package com.shreejewellers.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "gold_rates", indices = [Index(value = ["purity", "dateEpoch"])])
data class GoldRateEntity(
    @PrimaryKey(autoGenerate = true)
    val rateId: Long = 0L,
    val dateEpoch: Long,
    val purity: Int,
    val ratePerGram: Double,
    val source: String? = null,
    val remarks: String? = null,
    val updatedAtEpoch: Long,
)
