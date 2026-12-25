package com.shreejewellers.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.shreejewellers.app.data.entity.LoanTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LoanTransactionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: LoanTransactionEntity): Long

    @Query(
        "SELECT * FROM loan_transactions WHERE loanId = :loanId " +
            "ORDER BY paymentDateEpoch DESC, transactionId DESC"
    )
    fun observeForLoan(loanId: Long): Flow<List<LoanTransactionEntity>>

    @Query("SELECT * FROM loan_transactions WHERE loanId = :loanId ORDER BY paymentDateEpoch, transactionId")
    suspend fun getForLoan(loanId: Long): List<LoanTransactionEntity>

    @Query("SELECT * FROM loan_transactions WHERE transactionId = :transactionId LIMIT 1")
    suspend fun findById(transactionId: Long): LoanTransactionEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM loan_transactions WHERE reversalOfTransactionId = :transactionId)")
    suspend fun hasReversal(transactionId: Long): Boolean

    @Query("SELECT COUNT(*) FROM loan_transactions")
    fun observeCount(): Flow<Int>
}
