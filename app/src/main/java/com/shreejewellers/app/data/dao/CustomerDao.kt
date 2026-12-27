package com.shreejewellers.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.shreejewellers.app.data.entity.CustomerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(customer: CustomerEntity): Long

    @Update
    suspend fun update(customer: CustomerEntity): Int

    @Query(
        "SELECT * FROM customers WHERE archived = 0 AND " +
            "(:search = '' OR fullName LIKE '%' || :search || '%' OR mobileNumber LIKE '%' || :search || '%' " +
            "OR CAST(customerId AS TEXT) LIKE '%' || :search || '%') " +
            "ORDER BY registrationDateEpoch DESC LIMIT :limit OFFSET :offset"
    )
    fun observeActive(search: String, limit: Int, offset: Int): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE archived = 0 ORDER BY fullName COLLATE NOCASE")
    fun observeAllActive(): Flow<List<CustomerEntity>>

    @Query(
        "SELECT * FROM customers WHERE archived = 1 AND " +
            "(:search = '' OR fullName LIKE '%' || :search || '%' OR mobileNumber LIKE '%' || :search || '%' " +
            "OR CAST(customerId AS TEXT) LIKE '%' || :search || '%') " +
            "ORDER BY registrationDateEpoch DESC LIMIT :limit OFFSET :offset"
    )
    fun observeArchived(search: String, limit: Int, offset: Int): Flow<List<CustomerEntity>>

    @Query("SELECT COUNT(*) FROM customers WHERE archived = 0")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT * FROM customers WHERE customerId = :customerId LIMIT 1")
    suspend fun findById(customerId: Long): CustomerEntity?
}
