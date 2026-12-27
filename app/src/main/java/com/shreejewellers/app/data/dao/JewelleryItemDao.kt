package com.shreejewellers.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.shreejewellers.app.data.entity.JewelleryItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface JewelleryItemDao {
    @Query("SELECT COUNT(*) FROM jewellery_items")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: JewelleryItemEntity): Long

    @Query("SELECT * FROM jewellery_items WHERE loanId = :loanId ORDER BY itemId")
    fun observeForLoan(loanId: Long): Flow<List<JewelleryItemEntity>>

    @Query("SELECT * FROM jewellery_items WHERE loanId = :loanId ORDER BY itemId")
    suspend fun getForLoan(loanId: Long): List<JewelleryItemEntity>

    @Update
    suspend fun update(item: JewelleryItemEntity)

    @Query("SELECT * FROM jewellery_items WHERE itemId = :itemId LIMIT 1")
    suspend fun findById(itemId: Long): JewelleryItemEntity?
}
