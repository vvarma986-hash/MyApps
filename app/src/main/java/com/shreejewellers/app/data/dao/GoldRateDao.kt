package com.shreejewellers.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.shreejewellers.app.data.entity.GoldRateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GoldRateDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(rate: GoldRateEntity): Long

    @Query("SELECT * FROM gold_rates ORDER BY dateEpoch DESC, rateId DESC")
    fun observeAll(): Flow<List<GoldRateEntity>>

    @Query("SELECT * FROM gold_rates ORDER BY dateEpoch DESC, rateId DESC")
    suspend fun getAll(): List<GoldRateEntity>

    @Query("SELECT * FROM gold_rates WHERE purity = :purity ORDER BY dateEpoch DESC LIMIT 1")
    suspend fun latestForPurity(purity: Int): GoldRateEntity?
}
