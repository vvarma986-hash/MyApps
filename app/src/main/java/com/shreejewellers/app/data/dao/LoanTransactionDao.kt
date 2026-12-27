package com.shreejewellers.app.data.dao

import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.shreejewellers.app.data.entity.LoanTransactionEntity
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.math.RoundingMode

data class LedgerReportRow(
    val transactionId: Long,
    val loanId: Long,
    val customerId: Long,
    val customerName: String,
    val loanCode: String,
    val paymentDateEpoch: Long,
    val amount: Double,
    val type: String,
    val method: String,
    val receiptNumber: String,
    val remarks: String?,
    val reversalOfTransactionId: Long?,
    val reversalTargetType: String?,
    val amountPaise: Long? = null,
) {
    val amountDecimal: BigDecimal
        get() = amountPaise?.let { BigDecimal.valueOf(it, 2) }
            ?: BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP)
}

data class ReceiptListRow(
    @Embedded val transaction: LoanTransactionEntity,
    @ColumnInfo(name = "customerName") val customerName: String,
    @ColumnInfo(name = "customerMobile") val customerMobile: String,
    @ColumnInfo(name = "loanCode") val loanCode: String,
)

@Dao
interface LoanTransactionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: LoanTransactionEntity): Long

    @Query(
        "SELECT * FROM loan_transactions WHERE loanId = :loanId " +
            "ORDER BY paymentDateEpoch DESC, transactionId DESC"
    )
    fun observeForLoan(loanId: Long): Flow<List<LoanTransactionEntity>>

    @Query(
        "SELECT t.*, c.fullName AS customerName, c.mobileNumber AS customerMobile, " +
            "l.loanCode AS loanCode FROM loan_transactions AS t " +
            "JOIN customers AS c ON c.customerId = t.customerId " +
            "JOIN loans AS l ON l.loanId = t.loanId " +
            "ORDER BY t.paymentDateEpoch DESC, t.transactionId DESC"
    )
    fun observeReceipts(): Flow<List<ReceiptListRow>>

    @Query("SELECT * FROM loan_transactions WHERE loanId = :loanId ORDER BY paymentDateEpoch, transactionId")
    suspend fun getForLoan(loanId: Long): List<LoanTransactionEntity>

    @Query(
        "SELECT t.transactionId, t.loanId, t.customerId, c.fullName AS customerName, " +
            "l.loanCode, t.paymentDateEpoch, t.amount, t.amountPaise, t.type, t.method, t.receiptNumber, " +
            "t.remarks, t.reversalOfTransactionId, original.type AS reversalTargetType " +
            "FROM loan_transactions AS t " +
            "JOIN customers AS c ON c.customerId = t.customerId " +
            "JOIN loans AS l ON l.loanId = t.loanId " +
            "LEFT JOIN loan_transactions AS original ON original.transactionId = t.reversalOfTransactionId " +
            "WHERE t.paymentDateEpoch >= :startInclusive AND t.paymentDateEpoch < :endExclusive " +
            "ORDER BY t.paymentDateEpoch, t.transactionId"
    )
    suspend fun getLedgerRows(startInclusive: Long, endExclusive: Long): List<LedgerReportRow>

    @Query("SELECT * FROM loan_transactions WHERE transactionId = :transactionId LIMIT 1")
    suspend fun findById(transactionId: Long): LoanTransactionEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM loan_transactions WHERE reversalOfTransactionId = :transactionId)")
    suspend fun hasReversal(transactionId: Long): Boolean

    @Query("SELECT COUNT(*) FROM loan_transactions")
    fun observeCount(): Flow<Int>
}
