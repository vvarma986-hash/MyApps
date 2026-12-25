package com.shreejewellers.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true)
    val customerId: Long = 0L,
    val fullName: String,
    val mobileNumber: String,
    val alternateMobile: String? = null,
    val whatsappNumber: String? = null,
    val address: String,
    val city: String,
    val district: String,
    val pinCode: String,
    val registrationDateEpoch: Long,
    val remarks: String? = null,
    val archived: Boolean = false,
)
