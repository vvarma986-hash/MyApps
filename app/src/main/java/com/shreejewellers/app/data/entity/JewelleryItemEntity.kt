package com.shreejewellers.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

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
)
