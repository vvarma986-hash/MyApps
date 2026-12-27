package com.shreejewellers.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.shreejewellers.app.data.entity.AppSettingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppSettingsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: AppSettingEntity): Long

    @Query("SELECT value FROM application_settings WHERE `key` = :key LIMIT 1")
    suspend fun readValue(key: String): String?

    @Query("SELECT value FROM application_settings WHERE `key` = :key LIMIT 1")
    fun observeValue(key: String): Flow<String?>
}
