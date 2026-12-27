package com.shreejewellers.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.math.RoundingMode

@Entity(
    tableName = "loan_transactions",
    indices = [
        Index(value = ["loanId", "paymentDateEpoch"]),
        Index(value = ["customerId", "paymentDateEpoch"]),
        Index(value = ["reversalOfTransactionId"]),
        Index(value = ["receiptNumber"], unique = true),
    ],
)
data class LoanTransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val transactionId: Long = 0L,
    val loanId: Long,
    val customerId: Long,
    val paymentDateEpoch: Long,
    val amount: Double,
    val type: String,
    val method: String,
    val receiptNumber: String,
    val remarks: String? = null,
    val reversalOfTransactionId: Long? = null,
    val amountPaise: Long? = null,
) {
    val amountDecimal: BigDecimal
        get() = amountPaise?.let { BigDecimal.valueOf(it, 2) }
            ?: BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP)
}
