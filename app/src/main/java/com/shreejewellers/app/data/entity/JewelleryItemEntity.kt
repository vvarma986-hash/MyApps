package com.shreejewellers.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo

@Entity(tableName = "jewellery_items", indices = [Index(value = ["loanId"])])
data class JewelleryItemEntity(
    @PrimaryKey(autoGenerate = true)
    val itemId: Long = 0L,
    val loanId: Long,
    val category: String,
    val description: String,
    val pieces: Int,
    val grossWeight: Double,
    val stoneWeight: Double,
    val otherDeductions: Double,
    val netGoldWeight: Double,
    val purity: Int,
    val hallmark: String? = null,
    val remarks: String? = null,
    @ColumnInfo(defaultValue = "'GOLD'")
    val metalType: String = "GOLD",
    val valuationRatePerGram: String? = null,
    val valuationPercentage: String? = null,
    val calculatedValuePaise: Long? = null,
    val manualAdjustmentPaise: Long? = null,
    val acceptedValuePaise: Long? = null,
    val valuationDateEpoch: Long? = null,
    val manualAdjustmentReason: String? = null,
    val purityPercentage: String? = null,
    val eligibleValuePaise: Long? = null,
    val currentMarketValuePaise: Long? = null,
    val currentEligibleValuePaise: Long? = null,
    val currentRatePerGram: String? = null,
    val currentValuationDateEpoch: Long? = null,
)
