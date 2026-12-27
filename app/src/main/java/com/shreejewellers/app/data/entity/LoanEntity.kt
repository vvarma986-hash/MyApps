package com.shreejewellers.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.math.RoundingMode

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
    val principalPaise: Long? = null,
) {
    val principalDecimal: BigDecimal
        get() = principalPaise?.let { BigDecimal.valueOf(it, 2) }
            ?: BigDecimal.valueOf(principalAmount).setScale(2, RoundingMode.HALF_UP)
}
