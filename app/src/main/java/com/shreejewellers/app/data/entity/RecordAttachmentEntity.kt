package com.shreejewellers.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "record_attachments",
    indices = [
        Index(value = ["customerId"]),
        Index(value = ["jewelleryItemId"]),
    ],
)
data class RecordAttachmentEntity(
    @PrimaryKey(autoGenerate = true)
    val attachmentId: Long = 0L,
    val customerId: Long?,
    val jewelleryItemId: Long?,
    val displayName: String,
    val mimeType: String,
    val byteSize: Long,
    val content: ByteArray,
    val createdAtEpoch: Long,
)
