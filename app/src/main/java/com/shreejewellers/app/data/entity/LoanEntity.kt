package com.shreejewellers.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "loans",
    indices = [
        Index(value = ["loanCode"], unique = true),
        Index(value = ["customerId"]),
        Index(value = ["status", "isArchived"]),
    ],
)
data class LoanEntity(
    @PrimaryKey(autoGenerate = true)
    val loanId: Long = 0L,
    val customerId: Long,
    val loanCode: String,
    val registrationDateEpoch: Long,
    val disbursementDateEpoch: Long,
    val principalAmount: Double,
    val interestRate: Double,
    val calculationMethod: String,
    val frequency: String,
    val durationDays: Int,
    val maturityDateEpoch: Long,
    val status: String,
    val remarks: String? = null,
    val isArchived: Boolean = false,
)
