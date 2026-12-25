package com.shreejewellers.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.shreejewellers.app.data.entity.JewelleryItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface JewelleryItemDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: JewelleryItemEntity): Long

    @Query("SELECT * FROM jewellery_items WHERE loanId = :loanId ORDER BY itemId")
    fun observeForLoan(loanId: Long): Flow<List<JewelleryItemEntity>>
}
