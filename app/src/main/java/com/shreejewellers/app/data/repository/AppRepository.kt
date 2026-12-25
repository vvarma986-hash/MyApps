package com.shreejewellers.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.shreejewellers.app.data.AppDatabase
import com.shreejewellers.app.data.dao.LoanListRow
import com.shreejewellers.app.data.dao.LedgerReportRow
import com.shreejewellers.app.data.dao.RecordAttachmentListRow
import com.shreejewellers.app.data.entity.RecordAttachmentEntity
import com.shreejewellers.app.data.entity.CustomerEntity
import com.shreejewellers.app.data.entity.GoldRateEntity
import com.shreejewellers.app.data.entity.LoanEntity
import com.shreejewellers.app.data.entity.LoanTransactionEntity
import com.shreejewellers.app.data.entity.JewelleryItemEntity
import com.shreejewellers.app.data.entity.AuditLogEntity
import com.shreejewellers.app.data.entity.AppSettingEntity
import com.shreejewellers.app.util.FinancialCalculator
import com.shreejewellers.app.util.LoanBalance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

data class LoanItemAttachmentDraft(
    val displayName: String,
    val mimeType: String,
    val content: ByteArray,
)

class AppRepository(context: Context) {
    private val db = AppDatabase.getInstance(context)

    fun observeCustomers(search: String = ""): Flow<List<CustomerEntity>> =
        db.customerDao().observeActive(search.trim(), limit = 500, offset = 0)

    fun observeAllCustomers(): Flow<List<CustomerEntity>> = db.customerDao().observeAllActive()

    fun observeArchivedCustomers(search: String = ""): Flow<List<CustomerEntity>> =
        db.customerDao().observeArchived(search.trim(), limit = 500, offset = 0)

    fun observeCustomerAttachments(customerId: Long): Flow<List<RecordAttachmentListRow>> =
        db.attachmentDao().observeForCustomer(customerId)

    fun observeJewelleryAttachments(itemId: Long): Flow<List<RecordAttachmentListRow>> =
        db.attachmentDao().observeForJewelleryItem(itemId)

    suspend fun getAttachment(attachmentId: Long): RecordAttachmentEntity? =
        withContext(Dispatchers.IO) { db.attachmentDao().findById(attachmentId) }

    fun observeLoans(): Flow<List<LoanListRow>> = db.loanDao().observeAllWithCustomers()

    fun observeAppSetting(key: String): Flow<String?> = db.settingsDao().observeValue(key)

    suspend fun getAppSetting(key: String): String? =
        withContext(Dispatchers.IO) { db.settingsDao().readValue(key) }

    suspend fun saveAppSetting(key: String, value: String): Unit = withContext(Dispatchers.IO) {
        require(key in APP_SETTING_KEYS) { "Unsupported application setting." }
        val normalized = when (key) {
            SETTING_BUSINESS_NAME -> value.trim().take(80).ifBlank {
                throw IllegalArgumentException("Business name cannot be empty.")
            }
            SETTING_COLOR_PALETTE -> value.takeIf { it in COLOR_PALETTES }
                ?: throw IllegalArgumentException("Choose a supported color palette.")
            SETTING_SMS_TEMPLATE, SETTING_WHATSAPP_TEMPLATE -> value.trim().take(1000).ifBlank {
                throw IllegalArgumentException("Reminder message cannot be empty.")
            }
            else -> throw IllegalArgumentException("Unsupported application setting.")
        }
        db.settingsDao().upsert(
            AppSettingEntity(
                key = key,
                value = normalized,
                updatedAtEpoch = System.currentTimeMillis(),
            )
        )
    }

    suspend fun getLoan(loanId: Long): LoanEntity? =
        withContext(Dispatchers.IO) { db.loanDao().findById(loanId) }

    suspend fun hasCustomerMessageConsent(customerId: Long): Boolean =
        withContext(Dispatchers.IO) {
            db.settingsDao().readValue(messageConsentKey(customerId)) == "GRANTED"
        }

    suspend fun setCustomerMessageConsent(customerId: Long, granted: Boolean): Unit =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                val customer = checkNotNull(db.customerDao().findById(customerId)) {
                    "Customer not found."
                }
                check(!customer.archived) { "Restore this customer before changing messaging consent." }
                val now = System.currentTimeMillis()
                db.settingsDao().upsert(
                    AppSettingEntity(
                        key = messageConsentKey(customerId),
                        value = if (granted) "GRANTED" else "REVOKED",
                        updatedAtEpoch = now,
                    )
                )
                db.auditLogDao().insert(
                    AuditLogEntity(
                        entityType = "CUSTOMER_MESSAGING",
                        entityId = customerId,
                        action = if (granted) "CONSENT_GRANTED" else "CONSENT_REVOKED",
                        message = "Messaging consent ${if (granted) "granted" else "revoked"} for ${customer.fullName}.",
                        createdAtEpoch = now,
                    )
                )
            }
        }

    suspend fun recordCustomerMessageHandoff(customerId: Long, channel: String): Unit =
        withContext(Dispatchers.IO) {
            require(channel == "SMS" || channel == "WHATSAPP") { "Unsupported message channel." }
            db.withTransaction {
                val customer = checkNotNull(db.customerDao().findById(customerId)) {
                    "Customer not found."
                }
                check(!customer.archived) { "Restore this customer before contacting them." }
                check(db.settingsDao().readValue(messageConsentKey(customerId)) == "GRANTED") {
                    "Record the customer's consent before preparing a message."
                }
                db.auditLogDao().insert(
                    AuditLogEntity(
                        entityType = "CUSTOMER_MESSAGE",
                        entityId = customerId,
                        action = "${channel}_HANDOFF",
                        message = "Prepared a $channel message handoff. Delivery is not verified.",
                        createdAtEpoch = System.currentTimeMillis(),
                    )
                )
            }
        }

    suspend fun customerMessageHistory(customerId: Long): List<AuditLogEntity> =
        withContext(Dispatchers.IO) { db.auditLogDao().customerMessageHistory(customerId) }

    fun observeTransactions(loanId: Long): Flow<List<LoanTransactionEntity>> =
        db.transactionDao().observeForLoan(loanId)

    suspend fun getLedgerReportRows(startInclusive: Long, endExclusive: Long): List<LedgerReportRow> =
        withContext(Dispatchers.IO) {
            require(endExclusive > startInclusive) { "Report end date must be after its start date." }
            db.transactionDao().getLedgerRows(startInclusive, endExclusive)
        }

    fun observeJewelleryItems(loanId: Long): Flow<List<JewelleryItemEntity>> =
        db.jewelleryItemDao().observeForLoan(loanId)

    fun observeCustomerCount(): Flow<Int> = db.customerDao().observeActiveCount()

    fun observeLoanCount(): Flow<Int> = db.loanDao().observeActiveCount()

    fun observeTransactionCount(): Flow<Int> = db.transactionDao().observeCount()

    fun observeGoldRates(): Flow<List<GoldRateEntity>> = db.goldRateDao().observeAll()

    suspend fun addCustomer(customer: CustomerEntity): Long = withContext(Dispatchers.IO) {
        validateCustomer(customer)
        db.withTransaction {
            val id = db.customerDao().insert(customer)
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = "CUSTOMER",
                    entityId = id,
                    action = "CREATED",
                    message = "Customer ${customer.fullName.trim()} registered.",
                    createdAtEpoch = System.currentTimeMillis(),
                )
            )
            id
        }
    }

    suspend fun updateCustomer(customer: CustomerEntity): Unit = withContext(Dispatchers.IO) {
        validateCustomer(customer)
        db.withTransaction {
            val existing = checkNotNull(db.customerDao().findById(customer.customerId)) {
                "Customer not found."
            }
            check(!existing.archived) { "Restore this customer before editing." }
            val updated = customer.copy(
                archived = false,
                registrationDateEpoch = existing.registrationDateEpoch,
            )
            check(db.customerDao().update(updated) == 1) { "Customer could not be updated." }
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = "CUSTOMER",
                    entityId = customer.customerId,
                    action = "UPDATED",
                    message = "Customer ${customer.fullName.trim()} details updated.",
                    createdAtEpoch = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun setCustomerArchived(customerId: Long, archived: Boolean): Unit =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                val customer = checkNotNull(db.customerDao().findById(customerId)) {
                    "Customer not found."
                }
                if (customer.archived == archived) return@withTransaction
                check(db.customerDao().update(customer.copy(archived = archived)) == 1) {
                    "Customer status could not be updated."
                }
                db.auditLogDao().insert(
                    com.shreejewellers.app.data.entity.AuditLogEntity(
                        entityType = "CUSTOMER",
                        entityId = customerId,
                        action = if (archived) "ARCHIVED" else "RESTORED",
                        message = "Customer ${customer.fullName} ${if (archived) "archived" else "restored"}.",
                        createdAtEpoch = System.currentTimeMillis(),
                    )
                )
            }
        }

    suspend fun addAttachment(
        customerId: Long?,
        jewelleryItemId: Long?,
        displayName: String,
        mimeType: String,
        content: ByteArray,
    ): Long = withContext(Dispatchers.IO) {
        require((customerId == null) xor (jewelleryItemId == null)) {
            "Choose exactly one customer or jewellery item for this attachment."
        }
        require(displayName.isNotBlank() && displayName.length <= 255) {
            "Attachment name must contain 1 to 255 characters."
        }
        require(mimeType.startsWith("image/") || mimeType == "application/pdf") {
            "Only images and PDF documents are supported."
        }
        require(content.isNotEmpty() && content.size <= MAX_ATTACHMENT_BYTES) {
            "Attachment must be between 1 byte and 10 MB."
        }
        db.withTransaction {
            val ownerDescription: String
            val ownerId: Long
            val entityType: String
            if (customerId != null) {
                val customer = checkNotNull(db.customerDao().findById(customerId)) { "Customer not found." }
                check(!customer.archived) { "Restore this customer before adding files." }
                ownerDescription = "customer ${customer.fullName}"
                ownerId = customerId
                entityType = "CUSTOMER_ATTACHMENT"
            } else {
                val item = checkNotNull(db.jewelleryItemDao().findById(checkNotNull(jewelleryItemId))) {
                    "Jewellery item not found."
                }
                ownerDescription = "jewellery item ${item.itemId}"
                ownerId = item.itemId
                entityType = "JEWELLERY_ATTACHMENT"
            }
            val now = System.currentTimeMillis()
            val attachmentId = db.attachmentDao().insert(
                RecordAttachmentEntity(
                    customerId = customerId,
                    jewelleryItemId = jewelleryItemId,
                    displayName = displayName.trim(),
                    mimeType = mimeType,
                    byteSize = content.size.toLong(),
                    content = content,
                    createdAtEpoch = now,
                )
            )
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = entityType,
                    entityId = ownerId,
                    action = "ATTACHMENT_ADDED",
                    message = "Added $displayName to $ownerDescription.",
                    createdAtEpoch = now,
                )
            )
            attachmentId
        }
    }

    suspend fun deleteAttachment(attachmentId: Long): Unit = withContext(Dispatchers.IO) {
        db.withTransaction {
            val attachment = checkNotNull(db.attachmentDao().findById(attachmentId)) {
                "Attachment not found."
            }
            check(db.attachmentDao().delete(attachmentId) == 1) { "Attachment could not be deleted." }
            val customerId = attachment.customerId
            val itemId = attachment.jewelleryItemId
            val ownerId = customerId ?: checkNotNull(itemId)
            val ownerName = customerId?.let { db.customerDao().findById(it)?.fullName }
                ?: "jewellery item $ownerId"
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = if (customerId != null) "CUSTOMER_ATTACHMENT" else "JEWELLERY_ATTACHMENT",
                    entityId = ownerId,
                    action = "ATTACHMENT_DELETED",
                    message = "Removed ${attachment.displayName} from $ownerName.",
                    createdAtEpoch = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun createLoan(loan: LoanEntity): Long = withContext(Dispatchers.IO) {
        require(loan.principalAmount.isFinite() && loan.principalAmount > 0.0) {
            "Principal must be greater than zero."
        }
        require(loan.interestRate.isFinite() && loan.interestRate >= 0.0) {
            "Interest rate must be a non-negative annual percentage."
        }
        require(loan.durationDays > 0) { "Loan duration must be greater than zero." }
        require(loan.disbursementDateEpoch <= loan.maturityDateEpoch) {
            "Maturity date must not precede the disbursement date."
        }

        db.withTransaction {
            val customer = checkNotNull(db.customerDao().findById(loan.customerId)) {
                "Select an existing customer."
            }
            check(!customer.archived) { "Restore this customer before creating a loan." }
            val loanId = db.loanDao().insert(loan)
            db.transactionDao().insert(
                LoanTransactionEntity(
                    customerId = loan.customerId,
                    loanId = loanId,
                    paymentDateEpoch = loan.disbursementDateEpoch,
                    amount = loan.principalAmount,
                    type = "DISBURSEMENT",
                    method = "OTHER",
                    receiptNumber = "DIS-${loan.loanCode}",
                    remarks = "Original loan disbursement",
                )
            )
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = "LOAN",
                    entityId = loanId,
                    action = "CREATED",
                    message = "Loan ${loan.loanCode} created for customer ${loan.customerId}.",
                    createdAtEpoch = System.currentTimeMillis(),
                )
            )
            loanId
        }
    }

    suspend fun createLoan(loan: LoanEntity, jewelleryItem: JewelleryItemEntity?): Long =
        createLoan(loan, listOfNotNull(jewelleryItem))

    suspend fun createLoan(
        loan: LoanEntity,
        jewelleryItems: List<JewelleryItemEntity>,
        itemAttachments: List<List<LoanItemAttachmentDraft>> = emptyList(),
    ): Long =
        withContext(Dispatchers.IO) {
            require(loan.principalAmount.isFinite() && loan.principalAmount > 0.0) {
                "Principal must be greater than zero."
            }
            require(loan.interestRate.isFinite() && loan.interestRate >= 0.0) {
                "Interest rate must be a non-negative annual percentage."
            }
            require(loan.durationDays > 0) { "Loan duration must be greater than zero." }
            jewelleryItems.forEach { jewelleryItem ->
                require(jewelleryItem.description.isNotBlank()) { "Jewellery description is required." }
                require(jewelleryItem.pieces > 0) { "Jewellery pieces must be at least one." }
                require(jewelleryItem.grossWeight.isFinite() && jewelleryItem.grossWeight > 0.0) {
                    "Gross weight must be greater than zero."
                }
                require(jewelleryItem.stoneWeight.isFinite() && jewelleryItem.stoneWeight >= 0.0)
                require(jewelleryItem.otherDeductions.isFinite() && jewelleryItem.otherDeductions >= 0.0)
                require(jewelleryItem.netGoldWeight.isFinite() && jewelleryItem.netGoldWeight > 0.0) {
                    "Net gold weight must be greater than zero."
                }
                require(jewelleryItem.purity in 1..24) { "Purity must be between 1K and 24K." }
            }
            require(jewelleryItems.isNotEmpty()) { "Add at least one jewellery item." }
            require(itemAttachments.isEmpty() || itemAttachments.size == jewelleryItems.size) {
                "Each item photo must match an item in this loan."
            }
            itemAttachments.flatten().forEach { attachment ->
                require(attachment.displayName.isNotBlank() && attachment.displayName.length <= 255) {
                    "Attachment name must contain 1 to 255 characters."
                }
                require(attachment.mimeType.startsWith("image/") || attachment.mimeType == "application/pdf") {
                    "Only images and PDF documents are supported."
                }
                require(attachment.content.isNotEmpty() && attachment.content.size <= MAX_ATTACHMENT_BYTES) {
                    "Attachment must be between 1 byte and 10 MB."
                }
            }
            db.withTransaction {
                val customer = checkNotNull(db.customerDao().findById(loan.customerId)) {
                    "Select an existing customer."
                }
                check(!customer.archived) { "Restore this customer before creating a loan." }
                val loanId = db.loanDao().insert(loan)
                jewelleryItems.forEachIndexed { index, jewelleryItem ->
                    val itemId = db.jewelleryItemDao().insert(jewelleryItem.copy(loanId = loanId))
                    itemAttachments.getOrNull(index).orEmpty().forEach { attachment ->
                        val now = System.currentTimeMillis()
                        db.attachmentDao().insert(
                            RecordAttachmentEntity(
                                jewelleryItemId = itemId,
                                customerId = null,
                                displayName = attachment.displayName.trim(),
                                mimeType = attachment.mimeType,
                                byteSize = attachment.content.size.toLong(),
                                content = attachment.content,
                                createdAtEpoch = now,
                            )
                        )
                        db.auditLogDao().insert(
                            AuditLogEntity(
                                entityType = "JEWELLERY_ATTACHMENT",
                                entityId = itemId,
                                action = "ATTACHMENT_ADDED",
                                message = "Added ${attachment.displayName.trim()} to jewellery item $itemId.",
                                createdAtEpoch = now,
                            )
                        )
                    }
                }
                db.transactionDao().insert(
                    LoanTransactionEntity(
                        customerId = loan.customerId,
                        loanId = loanId,
                        paymentDateEpoch = loan.disbursementDateEpoch,
                        amount = loan.principalAmount,
                        type = "DISBURSEMENT",
                        method = "OTHER",
                        receiptNumber = "DIS-${loan.loanCode}",
                        remarks = "Original loan disbursement",
                    )
                )
                db.auditLogDao().insert(
                    com.shreejewellers.app.data.entity.AuditLogEntity(
                        entityType = "LOAN",
                        entityId = loanId,
                        action = "CREATED",
                        message = "Loan ${loan.loanCode} created for customer ${loan.customerId}.",
                        createdAtEpoch = System.currentTimeMillis(),
                    )
                )
                loanId
            }
        }

    suspend fun recordPayment(
        loanId: Long,
        amount: Double,
        type: String,
        method: String,
        remarks: String?,
    ): Long = withContext(Dispatchers.IO) {
        require(amount.isFinite() && amount > 0.0) { "Payment must be greater than zero." }
        require(type == "PRINCIPAL_PAYMENT" || type == "INTEREST_PAYMENT") {
            "Choose principal repayment or interest payment."
        }

        db.withTransaction {
            val loan = checkNotNull(db.loanDao().findById(loanId)) { "Loan not found." }
            check(loan.status == "ACTIVE" && !loan.isArchived) { "Payments can only be recorded on active loans." }
            val balance = balanceFor(loan, db.transactionDao().getForLoan(loanId), System.currentTimeMillis())
            val available = if (type == "PRINCIPAL_PAYMENT") {
                balance.principalOutstanding
            } else {
                balance.unpaidInterest
            }
            val roundedAmount = java.math.BigDecimal.valueOf(amount).setScale(2, java.math.RoundingMode.HALF_UP)
            check(roundedAmount.signum() > 0) { "Payment must be at least ₹0.01." }
            check(roundedAmount <= available) {
                "Payment exceeds the current ${if (type == "PRINCIPAL_PAYMENT") "principal" else "accrued interest"} due of ₹${available.setScale(2)}."
            }

            val timestamp = System.currentTimeMillis()
            val receipt = "SJ-${loan.loanCode}-${timestamp}"
            val transactionId = db.transactionDao().insert(
                LoanTransactionEntity(
                    loanId = loan.loanId,
                    customerId = loan.customerId,
                    paymentDateEpoch = timestamp,
                    amount = roundedAmount.toDouble(),
                    type = type,
                    method = method,
                    receiptNumber = receipt,
                    remarks = remarks?.trim()?.takeIf(String::isNotEmpty),
                )
            )
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = "LOAN_TRANSACTION",
                    entityId = transactionId,
                    action = "PAYMENT_RECEIVED",
                    message = "$type of ₹$roundedAmount received for ${loan.loanCode}; receipt $receipt.",
                    createdAtEpoch = timestamp,
                )
            )
            transactionId
        }
    }

    suspend fun reversePayment(transactionId: Long, reason: String): Long = withContext(Dispatchers.IO) {
        require(reason.isNotBlank()) { "A correction reason is required." }
        db.withTransaction {
            val original = checkNotNull(db.transactionDao().findById(transactionId)) { "Transaction not found." }
            check(original.type == "PRINCIPAL_PAYMENT" || original.type == "INTEREST_PAYMENT") {
                "Only a payment entry can be reversed."
            }
            check(!db.transactionDao().hasReversal(transactionId)) { "This payment has already been reversed." }
            val timestamp = System.currentTimeMillis()
            val reversalId = db.transactionDao().insert(
                LoanTransactionEntity(
                    loanId = original.loanId,
                    customerId = original.customerId,
                    paymentDateEpoch = timestamp,
                    amount = original.amount,
                    type = "REVERSAL",
                    method = "OTHER",
                    receiptNumber = "REV-${original.receiptNumber}-$timestamp",
                    remarks = reason.trim(),
                    reversalOfTransactionId = original.transactionId,
                )
            )
            db.loanDao().updateStatus(original.loanId, "ACTIVE")
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = "LOAN_TRANSACTION",
                    entityId = reversalId,
                    action = "PAYMENT_REVERSED",
                    message = "Transaction ${original.transactionId} reversed. Reason: ${reason.trim()}",
                    createdAtEpoch = timestamp,
                )
            )
            reversalId
        }
    }

    suspend fun settleLoan(loanId: Long, method: String, remarks: String?): Unit =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                val loan = checkNotNull(db.loanDao().findById(loanId)) { "Loan not found." }
                check(loan.status == "ACTIVE" && !loan.isArchived) { "This loan is not active." }
                val now = System.currentTimeMillis()
                val balance = balanceFor(loan, db.transactionDao().getForLoan(loanId), now)
                val receipt = "SET-${loan.loanCode}-$now"
                if (balance.unpaidInterest.signum() > 0) {
                    db.transactionDao().insert(
                        LoanTransactionEntity(
                            loanId = loanId,
                            customerId = loan.customerId,
                            paymentDateEpoch = now,
                            amount = balance.unpaidInterest.toDouble(),
                            type = "INTEREST_PAYMENT",
                            method = method,
                            receiptNumber = "$receipt-I",
                            remarks = listOf("Full settlement: interest", remarks?.trim()).filterNotNull().joinToString(" · "),
                        )
                    )
                }
                if (balance.principalOutstanding.signum() > 0) {
                    db.transactionDao().insert(
                        LoanTransactionEntity(
                            loanId = loanId,
                            customerId = loan.customerId,
                            paymentDateEpoch = now,
                            amount = balance.principalOutstanding.toDouble(),
                            type = "PRINCIPAL_PAYMENT",
                            method = method,
                            receiptNumber = "$receipt-P",
                            remarks = listOf("Full settlement: principal", remarks?.trim()).filterNotNull().joinToString(" · "),
                        )
                    )
                }
                db.loanDao().updateStatus(loanId, "CLOSED")
                db.auditLogDao().insert(
                    com.shreejewellers.app.data.entity.AuditLogEntity(
                        entityType = "LOAN",
                        entityId = loanId,
                        action = "SETTLED",
                        message = "Loan ${loan.loanCode} settled; principal ₹${balance.principalOutstanding}, " +
                            "interest ₹${balance.unpaidInterest}. Remarks: ${remarks?.trim().orEmpty()}",
                        createdAtEpoch = now,
                    )
                )
            }
        }

    suspend fun getBalance(loanId: Long, asOfEpochMillis: Long = System.currentTimeMillis()): LoanBalance =
        withContext(Dispatchers.IO) {
            val loan = checkNotNull(db.loanDao().findById(loanId)) { "Loan not found." }
            balanceFor(loan, db.transactionDao().getForLoan(loanId), asOfEpochMillis)
        }

    suspend fun addGoldRate(rate: GoldRateEntity): Long = withContext(Dispatchers.IO) {
        require(rate.purity in 1..24) { "Gold purity must be between 1K and 24K." }
        require(rate.ratePerGram.isFinite() && rate.ratePerGram > 0.0) {
            "Gold rate must be greater than zero."
        }
        db.goldRateDao().insert(rate)
    }

    private fun balanceFor(
        loan: LoanEntity,
        transactions: List<LoanTransactionEntity>,
        asOfEpochMillis: Long,
    ): LoanBalance {
        val effectiveDate = maxOf(asOfEpochMillis, loan.disbursementDateEpoch)
        return FinancialCalculator.calculateLoanBalance(
            originalPrincipal = loan.principalAmount,
            annualRatePercent = loan.interestRate,
            disbursementDateEpochMillis = loan.disbursementDateEpoch,
            asOfEpochMillis = effectiveDate,
            transactions = transactions,
        )
    }

    companion object {
        const val MAX_ATTACHMENT_BYTES = 10 * 1024 * 1024
        const val SETTING_BUSINESS_NAME = "business_name"
        const val SETTING_COLOR_PALETTE = "color_palette"
        const val SETTING_SMS_TEMPLATE = "sms_reminder_template"
        const val SETTING_WHATSAPP_TEMPLATE = "whatsapp_reminder_template"
        const val DEFAULT_BUSINESS_NAME = "Shree Jewellers"
        const val DEFAULT_SMS_TEMPLATE =
            "Hello {customerName}, this is a payment reminder from {storeName}. Please contact us when convenient."
        const val DEFAULT_WHATSAPP_TEMPLATE =
            "Hello {customerName}, this is a payment reminder from {storeName}. Please contact us when convenient."
        private val COLOR_PALETTES = setOf("emerald", "navy", "plum", "terracotta")
        private val APP_SETTING_KEYS = setOf(
            SETTING_BUSINESS_NAME,
            SETTING_COLOR_PALETTE,
            SETTING_SMS_TEMPLATE,
            SETTING_WHATSAPP_TEMPLATE,
        )
        private fun messageConsentKey(customerId: Long) = "customer_message_consent_$customerId"

        private fun validateCustomer(customer: CustomerEntity) {
            require(customer.fullName.isNotBlank()) { "Customer name is required." }
            require(customer.mobileNumber.filter(Char::isDigit).length in 10..15) {
                "Enter a valid mobile number with 10 to 15 digits."
            }
        }

        fun newLoanCode(now: LocalDate = LocalDate.now(ZoneOffset.UTC)): String =
            "SJ${now.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)}-${UUID.randomUUID().toString().take(8).uppercase()}"
    }
}
