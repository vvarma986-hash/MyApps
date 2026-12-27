package com.shreejewellers.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Embedded
import androidx.room.ColumnInfo
import com.shreejewellers.app.data.entity.LoanEntity
import kotlinx.coroutines.flow.Flow

data class LoanListRow(
    @Embedded val loan: LoanEntity,
    @ColumnInfo(name = "customerName") val customerName: String,
    @ColumnInfo(name = "customerMobile") val customerMobile: String,
    @ColumnInfo(name = "customerIdSearch") val customerIdSearch: Long,
)

@Dao
interface LoanDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(loan: LoanEntity): Long

    @Query(
        "SELECT loans.*, customers.fullName AS customerName, customers.mobileNumber AS customerMobile, " +
            "customers.customerId AS customerIdSearch " +
            "FROM loans INNER JOIN customers ON loans.customerId = customers.customerId " +
            "WHERE loans.isArchived = 0 ORDER BY loans.disbursementDateEpoch DESC"
    )
    fun observeActiveWithCustomers(): Flow<List<LoanListRow>>

    @Query(
        "SELECT loans.*, customers.fullName AS customerName, customers.mobileNumber AS customerMobile, " +
            "customers.customerId AS customerIdSearch " +
            "FROM loans INNER JOIN customers ON loans.customerId = customers.customerId " +
            "ORDER BY loans.disbursementDateEpoch DESC"
    )
    fun observeAllWithCustomers(): Flow<List<LoanListRow>>

    @Query("SELECT COUNT(*) FROM loans WHERE isArchived = 0 AND status = 'ACTIVE'")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT * FROM loans WHERE loanId = :loanId LIMIT 1")
    suspend fun findById(loanId: Long): LoanEntity?

    @Query("UPDATE loans SET status = :status WHERE loanId = :loanId")
    suspend fun updateStatus(loanId: Long, status: String)

    @Update
    suspend fun update(loan: LoanEntity): Int

    @Query(
        "UPDATE loans SET status = 'APPROVED' " +
            "WHERE loanId = :loanId AND status = 'PENDING_APPROVAL' AND isArchived = 0"
    )
    suspend fun approvePendingLoan(loanId: Long): Int

    @Query(
        "UPDATE loans SET status = 'ACTIVE', disbursementDateEpoch = :disbursementDateEpoch, " +
            "maturityDateEpoch = :maturityDateEpoch " +
            "WHERE loanId = :loanId AND status = 'APPROVED' AND isArchived = 0"
    )
    suspend fun markDisbursed(
        loanId: Long,
        disbursementDateEpoch: Long,
        maturityDateEpoch: Long,
    ): Int
}
