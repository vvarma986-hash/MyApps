package com.shreejewellers.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.shreejewellers.app.data.entity.RecordAttachmentEntity
import kotlinx.coroutines.flow.Flow

data class RecordAttachmentListRow(
    val attachmentId: Long,
    val displayName: String,
    val mimeType: String,
    val byteSize: Long,
    val createdAtEpoch: Long,
)

@Dao
interface RecordAttachmentDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(attachment: RecordAttachmentEntity): Long

    @Query(
        "SELECT attachmentId, displayName, mimeType, byteSize, createdAtEpoch " +
            "FROM record_attachments WHERE customerId = :customerId ORDER BY createdAtEpoch DESC"
    )
    fun observeForCustomer(customerId: Long): Flow<List<RecordAttachmentListRow>>

    @Query(
        "SELECT attachmentId, displayName, mimeType, byteSize, createdAtEpoch " +
            "FROM record_attachments WHERE jewelleryItemId = :itemId ORDER BY createdAtEpoch DESC"
    )
    fun observeForJewelleryItem(itemId: Long): Flow<List<RecordAttachmentListRow>>

    @Query("SELECT * FROM record_attachments WHERE attachmentId = :attachmentId LIMIT 1")
    suspend fun findById(attachmentId: Long): RecordAttachmentEntity?

    @Query("SELECT * FROM record_attachments WHERE customerId = :customerId ORDER BY createdAtEpoch DESC")
    suspend fun getForCustomer(customerId: Long): List<RecordAttachmentEntity>

    @Query("SELECT * FROM record_attachments WHERE jewelleryItemId = :itemId ORDER BY createdAtEpoch DESC")
    suspend fun getForJewelleryItem(itemId: Long): List<RecordAttachmentEntity>

    @Query("DELETE FROM record_attachments WHERE attachmentId = :attachmentId")
    suspend fun delete(attachmentId: Long): Int
}
