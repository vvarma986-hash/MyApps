package com.shreejewellers.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.shreejewellers.app.data.AppDatabase
import com.shreejewellers.app.data.dao.LoanListRow
import com.shreejewellers.app.data.dao.LedgerReportRow
import com.shreejewellers.app.data.dao.RecordAttachmentListRow
import com.shreejewellers.app.data.dao.ReceiptListRow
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
import com.shreejewellers.app.util.CurrentMarketJewelleryItem
import com.shreejewellers.app.util.CurrentMarketLoanRiskCalculator
import com.shreejewellers.app.util.CurrentMarketLoanRiskInput
import com.shreejewellers.app.util.CurrentPureMetalRates
import com.shreejewellers.app.util.JewelleryMetal
import com.shreejewellers.app.util.LoanRiskLevel
import com.shreejewellers.app.util.LoanRiskThresholds
import com.shreejewellers.app.util.DailyRateConfirmationPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.math.BigDecimal
import java.util.UUID
import kotlin.math.pow

data class LoanItemAttachmentDraft(
    val displayName: String,
    val mimeType: String,
    val content: ByteArray,
)

data class RiskAlertChange(
    val severity: String,
    val changed: Boolean,
    val message: String? = null,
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

    suspend fun confirmTodayRates(goldRate: String, silverRate: String): Unit =
        withContext(Dispatchers.IO) {
            val date = LocalDate.now(ZoneId.systemDefault())
            val normalizedRates = mapOf(
                SETTING_GOLD_RATE_PER_GRAM to normalizeAppSetting(SETTING_GOLD_RATE_PER_GRAM, goldRate),
                SETTING_SILVER_RATE_PER_GRAM to normalizeAppSetting(SETTING_SILVER_RATE_PER_GRAM, silverRate),
            )
            require(normalizedRates.values.all { it.toBigDecimal().signum() > 0 }) {
                "Both confirmed metal rates must be greater than zero."
            }
            db.withTransaction {
                val now = System.currentTimeMillis()
                normalizedRates.forEach { (key, value) ->
                    db.settingsDao().upsert(AppSettingEntity(key, value, now))
                }
                db.settingsDao().upsert(
                    AppSettingEntity(SETTING_LAST_CONFIRMED_LOCAL_DATE, date.toString(), now)
                )
                db.auditLogDao().insert(
                    AuditLogEntity(
                        entityType = "RATE_CONFIRMATION",
                        entityId = 0L,
                        action = "DAILY_RATES_CONFIRMED",
                        message = "Confirmed pure gold ₹${normalizedRates.getValue(SETTING_GOLD_RATE_PER_GRAM)}/g " +
                            "and silver ₹${normalizedRates.getValue(SETTING_SILVER_RATE_PER_GRAM)}/g for $date.",
                        createdAtEpoch = now,
                    )
                )
            }
        }

    suspend fun rateConfirmationHistory(): List<AuditLogEntity> =
        withContext(Dispatchers.IO) { db.auditLogDao().rateConfirmationHistory() }

    suspend fun requireRatesConfirmedForToday(): Unit = withContext(Dispatchers.IO) {
        val enabled = db.settingsDao().readValue(SETTING_REQUIRE_DAILY_RATE_CONFIRMATION) != "false"
        val today = LocalDate.now(ZoneId.systemDefault())
        val lastConfirmed = db.settingsDao().readValue(SETTING_LAST_CONFIRMED_LOCAL_DATE)
        check(!DailyRateConfirmationPolicy.requiresConfirmation(enabled, lastConfirmed, today)) {
            "Confirm today's gold and silver rates before creating or disbursing a loan."
        }
        check(
            (db.settingsDao().readValue(SETTING_GOLD_RATE_PER_GRAM)?.toBigDecimalOrNull()?.signum() ?: 0) > 0 &&
                (db.settingsDao().readValue(SETTING_SILVER_RATE_PER_GRAM)?.toBigDecimalOrNull()?.signum() ?: 0) > 0
        ) { "Configure and confirm positive gold and silver rates before proceeding." }
    }

    suspend fun saveAppSetting(key: String, value: String): Unit =
        saveAppSettings(mapOf(key to value))

    suspend fun saveAppSettings(values: Map<String, String>): Unit = withContext(Dispatchers.IO) {
        require(values.isNotEmpty()) { "Choose at least one setting to save." }
        val normalized = values.mapValues { (key, value) -> normalizeAppSetting(key, value) }
        val customColorKeys = listOf(
            SETTING_CUSTOM_PRIMARY,
            SETTING_CUSTOM_BACKGROUND,
            SETTING_CUSTOM_CARD,
            SETTING_CUSTOM_TEXT,
        )
        if (customColorKeys.all(normalized::containsKey)) {
            val text = normalized.getValue(SETTING_CUSTOM_TEXT)
            require(
                contrastRatio(text, normalized.getValue(SETTING_CUSTOM_BACKGROUND)) >= 4.5 &&
                    contrastRatio(text, normalized.getValue(SETTING_CUSTOM_CARD)) >= 4.5
            ) {
                "Choose a text color with at least 4.5:1 contrast on the background and card."
            }
        }
        val yellowThreshold = normalized[SETTING_YELLOW_ALERT_PERCENT]?.toBigDecimalOrNull()
        val redThreshold = normalized[SETTING_RED_ALERT_PERCENT]?.toBigDecimalOrNull()
        val criticalThreshold = normalized[SETTING_CRITICAL_ALERT_PERCENT]?.toBigDecimalOrNull()
        if (yellowThreshold != null && redThreshold != null) {
            require(yellowThreshold <= redThreshold) {
                "The early-warning threshold must not exceed the high-risk threshold."
            }
        }
        if (redThreshold != null && criticalThreshold != null) {
            require(redThreshold <= criticalThreshold) {
                "The critical threshold must not be below the high-risk threshold."
            }
        }
        db.withTransaction {
            val now = System.currentTimeMillis()
            normalized.forEach { (key, value) ->
                val oldValue = db.settingsDao().readValue(key)
                db.settingsDao().upsert(
                    AppSettingEntity(key = key, value = value, updatedAtEpoch = now)
                )
                if (oldValue != value && key in FINANCIAL_SETTING_KEYS) {
                    db.auditLogDao().insert(
                        AuditLogEntity(
                            entityType = "FINANCIAL_SETTING",
                            entityId = 0L,
                            action = "SETTING_CHANGED",
                            message = "$key changed from ${oldValue ?: "unset"} to $value.",
                            createdAtEpoch = now,
                        )
                    )
                }
            }
        }
    }

    private fun normalizeAppSetting(key: String, value: String): String {
        require(key in APP_SETTING_KEYS) { "Unsupported application setting." }
        return when (key) {
            SETTING_BUSINESS_NAME -> value.trim().take(80).ifBlank {
                throw IllegalArgumentException("Business name cannot be empty.")
            }
            SETTING_COLOR_PALETTE -> value.takeIf { it in COLOR_PALETTES }
                ?: throw IllegalArgumentException("Choose a supported color palette.")
            SETTING_THEME_MODE -> value.takeIf { it in THEME_MODES }
                ?: throw IllegalArgumentException("Choose system, light, or dark appearance.")
            SETTING_CUSTOM_PRIMARY, SETTING_CUSTOM_SECONDARY, SETTING_CUSTOM_ACCENT,
            SETTING_CUSTOM_BACKGROUND, SETTING_CUSTOM_CARD, SETTING_CUSTOM_TEXT ->
                value.takeIf { CUSTOM_COLOR_PATTERN.matches(it) }
                    ?.uppercase()
                    ?: throw IllegalArgumentException("Enter a six-digit hex color such as #145C45.")
            SETTING_SMS_TEMPLATE, SETTING_WHATSAPP_TEMPLATE -> value.trim().take(1000).ifBlank {
                throw IllegalArgumentException("Reminder message cannot be empty.")
            }
            SETTING_DEFAULT_MONTHLY_RATE -> {
                val rate = value.toBigDecimalOrNull()
                    ?: throw IllegalArgumentException("Enter a valid default monthly rate.")
                require(rate >= java.math.BigDecimal.ZERO && rate <= java.math.BigDecimal("100")) {
                    "Default monthly rate must be between 0 and 100 percent."
                }
                rate.stripTrailingZeros().toPlainString()
            }
            SETTING_GOLD_RATE_PER_GRAM, SETTING_SILVER_RATE_PER_GRAM -> {
                val rate = value.toBigDecimalOrNull()
                    ?: throw IllegalArgumentException("Enter a valid jewellery rate.")
                require(rate >= java.math.BigDecimal.ZERO && rate <= java.math.BigDecimal("1000000000")) {
                    "Jewellery rate must be between zero and one billion rupees per gram."
                }
                rate.stripTrailingZeros().toPlainString()
            }
            SETTING_GOLD_VALUATION_PERCENT, SETTING_SILVER_VALUATION_PERCENT -> {
                val percent = value.toBigDecimalOrNull()
                    ?: throw IllegalArgumentException("Enter a valid percentage.")
                require(percent >= java.math.BigDecimal.ZERO && percent <= java.math.BigDecimal("100")) {
                    "Valuation percentage must be between 0 and 100."
                }
                percent.stripTrailingZeros().toPlainString()
            }
            SETTING_RED_ALERT_PERCENT, SETTING_YELLOW_ALERT_PERCENT -> {
                val percent = value.toBigDecimalOrNull()
                    ?: throw IllegalArgumentException("Enter a valid percentage.")
                require(percent >= java.math.BigDecimal.ZERO && percent <= java.math.BigDecimal("1000")) {
                    "Alert percentage must be between 0 and 1000."
                }
                percent.stripTrailingZeros().toPlainString()
            }
            SETTING_CRITICAL_ALERT_PERCENT -> {
                val percent = value.toBigDecimalOrNull()
                    ?: throw IllegalArgumentException("Enter a valid critical exposure percentage.")
                require(percent >= BigDecimal.ZERO && percent <= BigDecimal("1000")) {
                    "Critical exposure percentage must be between 0 and 1000."
                }
                percent.stripTrailingZeros().toPlainString()
            }
            SETTING_REQUIRE_DAILY_RATE_CONFIRMATION, SETTING_AUTOMATIC_SMS_ENABLED ->
                value.takeIf { it == "true" || it == "false" }
                    ?: throw IllegalArgumentException("Choose on or off.")
            SETTING_LOCAL_RISK_NOTIFICATIONS_ENABLED ->
                value.takeIf { it == "true" || it == "false" }
                    ?: throw IllegalArgumentException("Choose whether local risk notifications are enabled.")
            SETTING_REMINDER_FREQUENCY ->
                value.takeIf { it in REMINDER_FREQUENCIES }
                    ?: throw IllegalArgumentException("Choose a supported reminder frequency.")
            SETTING_AUTOMATIC_VALUATION -> value.takeIf { it == "true" || it == "false" }
                ?: throw IllegalArgumentException("Choose whether automatic valuation is enabled.")
            else -> throw IllegalArgumentException("Unsupported application setting.")
        }
    }

    private fun contrastRatio(first: String, second: String): Double {
        fun luminance(hex: String): Double {
            val channels = (1..5 step 2).map { start ->
                hex.substring(start, start + 2).toInt(16) / 255.0
            }.map { channel ->
                if (channel <= 0.04045) channel / 12.92
                else ((channel + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2]
        }
        val firstLuminance = luminance(first)
        val secondLuminance = luminance(second)
        return (maxOf(firstLuminance, secondLuminance) + 0.05) /
            (minOf(firstLuminance, secondLuminance) + 0.05)
    }

    suspend fun getLoan(loanId: Long): LoanEntity? =
        withContext(Dispatchers.IO) { db.loanDao().findById(loanId) }

    suspend fun getCustomer(customerId: Long): CustomerEntity? =
        withContext(Dispatchers.IO) { db.customerDao().findById(customerId) }

    suspend fun getLoanTransactions(loanId: Long): List<LoanTransactionEntity> =
        withContext(Dispatchers.IO) { db.transactionDao().getForLoan(loanId) }

    suspend fun getCustomerAttachments(customerId: Long): List<RecordAttachmentEntity> =
        withContext(Dispatchers.IO) { db.attachmentDao().getForCustomer(customerId) }

    suspend fun getJewelleryAttachments(itemId: Long): List<RecordAttachmentEntity> =
        withContext(Dispatchers.IO) { db.attachmentDao().getForJewelleryItem(itemId) }

    suspend fun getLoanAuditHistory(loanId: Long): List<AuditLogEntity> =
        withContext(Dispatchers.IO) { db.auditLogDao().forLoan(loanId) }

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

    fun observeReceiptRows(): Flow<List<ReceiptListRow>> =
        db.transactionDao().observeReceipts()

    suspend fun getLedgerReportRows(startInclusive: Long, endExclusive: Long): List<LedgerReportRow> =
        withContext(Dispatchers.IO) {
            require(endExclusive > startInclusive) { "Report end date must be after its start date." }
            db.transactionDao().getLedgerRows(startInclusive, endExclusive)
        }

    fun observeJewelleryItems(loanId: Long): Flow<List<JewelleryItemEntity>> =
        db.jewelleryItemDao().observeForLoan(loanId)

    suspend fun getJewelleryItems(loanId: Long): List<JewelleryItemEntity> =
        withContext(Dispatchers.IO) { db.jewelleryItemDao().getForLoan(loanId) }

    suspend fun revalueJewelleryItem(
        itemId: Long,
        ratePerGram: java.math.BigDecimal,
        maximumValuationPercent: java.math.BigDecimal,
    ): Unit = withContext(Dispatchers.IO) {
        db.withTransaction {
            val item = checkNotNull(db.jewelleryItemDao().findById(itemId)) {
                "Jewellery item not found."
            }
            val purityPercent = item.purityPercentage?.toBigDecimalOrNull()
                ?: com.shreejewellers.app.util.JewelleryValuationCalculator
                    .legacyPurityPercentage(item.metalType, item.purity)
            val valuation = com.shreejewellers.app.util.JewelleryValuationCalculator.calculateMarketValue(
                netWeightGrams = java.math.BigDecimal.valueOf(item.netGoldWeight),
                purityPercent = purityPercent,
                pureMetalRatePerGram = ratePerGram,
                eligibilityPercent = maximumValuationPercent,
            )
            val now = System.currentTimeMillis()
            db.jewelleryItemDao().update(
                item.copy(
                    currentMarketValuePaise = valuation.marketValuePaise,
                    currentEligibleValuePaise = valuation.eligibleAmountPaise,
                    currentRatePerGram = ratePerGram.stripTrailingZeros().toPlainString(),
                    currentValuationDateEpoch = now,
                )
            )
            db.auditLogDao().insert(
                AuditLogEntity(
                    entityType = "JEWELLERY_ITEM",
                    entityId = itemId,
                    action = "CURRENT_VALUATION_UPDATED",
                    message = "Updated current market valuation for ${item.metalType.lowercase()} item " +
                        "${item.description} to ₹${valuation.marketValue}; original valuation snapshot retained.",
                    createdAtEpoch = now,
                )
            )
        }
    }

    fun observeCustomerCount(): Flow<Int> = db.customerDao().observeActiveCount()

    fun observeLoanCount(): Flow<Int> = db.loanDao().observeActiveCount()

    fun observeTransactionCount(): Flow<Int> = db.transactionDao().observeCount()

    fun observeJewelleryItemCount(): Flow<Int> = db.jewelleryItemDao().observeCount()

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
        requireRatesConfirmedForToday()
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
        requireRatesConfirmedForToday()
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
        require(loan.status in setOf("DRAFT", "PENDING_APPROVAL", "APPROVED", "ACTIVE")) {
            "Choose a valid loan workflow status."
        }
        val principalDecimal = java.math.BigDecimal.valueOf(loan.principalAmount)
            .setScale(2, java.math.RoundingMode.HALF_UP)
        require(principalDecimal.signum() > 0) { "Principal must be at least ₹0.01." }

        db.withTransaction {
            val customer = checkNotNull(db.customerDao().findById(loan.customerId)) {
                "Select an existing customer."
            }
            check(!customer.archived) { "Restore this customer before creating a loan." }
            val loanId = db.loanDao().insert(
                loan.copy(
                    principalAmount = principalDecimal.toDouble(),
                    principalPaise = toPaise(principalDecimal),
                )
            )
            if (loan.status == "ACTIVE") {
                db.transactionDao().insert(
                    LoanTransactionEntity(
                        customerId = loan.customerId,
                        loanId = loanId,
                        paymentDateEpoch = loan.disbursementDateEpoch,
                        amount = principalDecimal.toDouble(),
                        amountPaise = toPaise(principalDecimal),
                        type = "DISBURSEMENT",
                        method = "OTHER",
                        receiptNumber = "DIS-${loan.loanCode}",
                        remarks = "Original loan disbursement",
                    )
                )
            }
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = "LOAN",
                    entityId = loanId,
                    action = loan.status,
                    message = "Loan ${loan.loanCode} created for customer ${loan.customerId} with status ${loan.status}.",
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
        eligibilityOverrideReason: String? = null,
        backdateReason: String? = null,
    ): Long =
        withContext(Dispatchers.IO) {
            requireRatesConfirmedForToday()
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
                require(
                    if (jewelleryItem.purityPercentage != null) {
                        jewelleryItem.purityPercentage.toBigDecimalOrNull()?.let {
                            it > java.math.BigDecimal.ZERO && it <= java.math.BigDecimal("100")
                        } == true
                    } else if (jewelleryItem.metalType == "GOLD") {
                        jewelleryItem.purity in 1..24
                    } else {
                        jewelleryItem.metalType == "SILVER" && jewelleryItem.purity in 1..1000
                    }
                ) { "Purity must be valid for the selected metal." }
            }
            require(jewelleryItems.isNotEmpty()) { "Add at least one jewellery item." }
            require(loan.status in setOf("DRAFT", "PENDING_APPROVAL", "APPROVED", "ACTIVE")) {
                "Choose a valid loan workflow status."
            }
            val principalDecimal = java.math.BigDecimal.valueOf(loan.principalAmount)
                .setScale(2, java.math.RoundingMode.HALF_UP)
            require(principalDecimal.signum() > 0) { "Principal must be at least ₹0.01." }
            val eligibleTotalPaise = jewelleryItems.sumOf {
                it.eligibleValuePaise ?: it.acceptedValuePaise ?: 0L
            }
            val principalPaise = toPaise(principalDecimal)
            require(eligibleTotalPaise > 0L) {
                "A positive eligible loan amount is required before creating this loan."
            }
            if (principalPaise > eligibleTotalPaise) {
                require(!eligibilityOverrideReason.isNullOrBlank()) {
                    "Principal exceeds jewellery eligibility. Provide an override reason."
                }
            }
            require(loan.disbursementDateEpoch <= loan.maturityDateEpoch) {
                "Maturity date must not precede the disbursement date."
            }
            val loanDate = java.time.Instant.ofEpochMilli(loan.disbursementDateEpoch)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
            val today = LocalDate.now(java.time.ZoneId.systemDefault())
            require(!loanDate.isAfter(today)) { "Future loan dates are not allowed." }
            if (loanDate.isBefore(today)) {
                require(!backdateReason.isNullOrBlank()) {
                    "Provide a reason for the backdated disbursement."
                }
            }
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
                val loanId = db.loanDao().insert(
                    loan.copy(
                        principalAmount = principalDecimal.toDouble(),
                        principalPaise = toPaise(principalDecimal),
                    )
                )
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
                if (loan.status == "ACTIVE") {
                    db.transactionDao().insert(
                        LoanTransactionEntity(
                            customerId = loan.customerId,
                            loanId = loanId,
                            paymentDateEpoch = loan.disbursementDateEpoch,
                            amount = principalDecimal.toDouble(),
                            amountPaise = toPaise(principalDecimal),
                            type = "DISBURSEMENT",
                            method = "OTHER",
                            receiptNumber = "DIS-${loan.loanCode}",
                            remarks = "Original loan disbursement",
                        )
                    )
                }
                db.auditLogDao().insert(
                    com.shreejewellers.app.data.entity.AuditLogEntity(
                        entityType = "LOAN",
                        entityId = loanId,
                        action = loan.status,
                        message = "Loan ${loan.loanCode} created for customer ${loan.customerId} with status ${loan.status}.",
                        createdAtEpoch = System.currentTimeMillis(),
                    )
                )
                if (principalPaise > eligibleTotalPaise) {
                    db.auditLogDao().insert(
                        AuditLogEntity(
                            entityType = "LOAN",
                            entityId = loanId,
                            action = "ELIGIBILITY_OVERRIDE",
                            message = "Principal ₹${principalDecimal} exceeds eligible amount " +
                                "₹${java.math.BigDecimal.valueOf(eligibleTotalPaise, 2)}. Reason: " +
                                eligibilityOverrideReason!!.trim(),
                            createdAtEpoch = System.currentTimeMillis(),
                        )
                    )
                }
                if (loanDate.isBefore(today) && !backdateReason.isNullOrBlank()) {
                    db.auditLogDao().insert(
                        AuditLogEntity(
                            entityType = "LOAN",
                            entityId = loanId,
                            action = "BACKDATED_DISBURSEMENT",
                            message = "Loan disbursement date set to $loanDate. Reason: ${backdateReason.trim()}",
                            createdAtEpoch = System.currentTimeMillis(),
                        )
                    )
                }
                loanId
            }
        }

    suspend fun approveLoan(loanId: Long): Unit = withContext(Dispatchers.IO) {
        db.withTransaction {
            val loan = checkNotNull(db.loanDao().findById(loanId)) { "Loan not found." }
            check(db.loanDao().approvePendingLoan(loanId) == 1) {
                "Only a pending, non-archived loan can be approved."
            }
            db.auditLogDao().insert(
                AuditLogEntity(
                    entityType = "LOAN",
                    entityId = loanId,
                    action = "APPROVED",
                    message = "Loan ${loan.loanCode} approved for disbursement.",
                    createdAtEpoch = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun disburseLoan(loanId: Long, method: String): Unit = withContext(Dispatchers.IO) {
        require(method in setOf("CASH", "UPI", "BANK_TRANSFER", "OTHER")) {
            "Choose a supported disbursement method."
        }
        db.withTransaction {
            val loan = checkNotNull(db.loanDao().findById(loanId)) { "Loan not found." }
            val now = System.currentTimeMillis()
            val maturity = LocalDate.now(ZoneOffset.UTC).plusDays(loan.durationDays.toLong())
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            check(db.loanDao().markDisbursed(loanId, now, maturity) == 1) {
                "Only an approved, non-archived loan can be disbursed."
            }
            db.transactionDao().insert(
                LoanTransactionEntity(
                    customerId = loan.customerId,
                    loanId = loanId,
                    paymentDateEpoch = now,
                    amount = loan.principalDecimal.toDouble(),
                    amountPaise = toPaise(loan.principalDecimal),
                    type = "DISBURSEMENT",
                    method = method,
                    receiptNumber = "DIS-${loan.loanCode}",
                    remarks = "Confirmed loan disbursement",
                )
            )
            db.auditLogDao().insert(
                AuditLogEntity(
                    entityType = "LOAN",
                    entityId = loanId,
                    action = "DISBURSED",
                    message = "Loan ${loan.loanCode} disbursed by $method.",
                    createdAtEpoch = now,
                )
            )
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
                    amountPaise = toPaise(roundedAmount),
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

    suspend fun recordAllocatedPayment(
        loanId: Long,
        amount: java.math.BigDecimal,
        method: String,
        remarks: String?,
    ): List<Long> = withContext(Dispatchers.IO) {
        require(method in setOf("CASH", "UPI", "BANK_TRANSFER", "OTHER")) {
            "Choose a supported payment method."
        }
        val roundedAmount = amount.setScale(2, java.math.RoundingMode.HALF_UP)
        require(roundedAmount.signum() > 0) { "Payment must be at least ₹0.01." }
        db.withTransaction {
            val loan = checkNotNull(db.loanDao().findById(loanId)) { "Loan not found." }
            check(loan.status == "ACTIVE" && !loan.isArchived) {
                "Payments can only be recorded on active loans."
            }
            val balance = balanceFor(
                loan,
                db.transactionDao().getForLoan(loanId),
                System.currentTimeMillis(),
            )
            val allocation = FinancialCalculator.allocatePaymentInterestFirst(roundedAmount, balance)
            val timestamp = System.currentTimeMillis()
            val receipt = "SJ-${loan.loanCode}-$timestamp"
            val transactionIds = buildList {
                if (allocation.interestAmount.signum() > 0) {
                    add(
                        db.transactionDao().insert(
                            LoanTransactionEntity(
                                loanId = loanId,
                                customerId = loan.customerId,
                                paymentDateEpoch = timestamp,
                                amount = allocation.interestAmount.toDouble(),
                                amountPaise = toPaise(allocation.interestAmount),
                                type = "INTEREST_PAYMENT",
                                method = method,
                                receiptNumber = "$receipt-I",
                                remarks = remarks?.trim()?.takeIf(String::isNotEmpty),
                            )
                        )
                    )
                }
                if (allocation.principalAmount.signum() > 0) {
                    add(
                        db.transactionDao().insert(
                            LoanTransactionEntity(
                                loanId = loanId,
                                customerId = loan.customerId,
                                paymentDateEpoch = timestamp,
                                amount = allocation.principalAmount.toDouble(),
                                amountPaise = toPaise(allocation.principalAmount),
                                type = "PRINCIPAL_PAYMENT",
                                method = method,
                                receiptNumber = "$receipt-P",
                                remarks = remarks?.trim()?.takeIf(String::isNotEmpty),
                            )
                        )
                    )
                }
            }
            db.auditLogDao().insert(
                AuditLogEntity(
                    entityType = "LOAN_TRANSACTION",
                    entityId = transactionIds.first(),
                    action = "PAYMENT_RECEIVED",
                    message = "Combined payment ₹$roundedAmount received for ${loan.loanCode}; " +
                        "₹${allocation.interestAmount} interest and ₹${allocation.principalAmount} principal " +
                        "allocated; receipt $receipt.",
                    createdAtEpoch = timestamp,
                )
            )
            transactionIds
        }
    }

    suspend fun correctLoanPrincipal(
        loanId: Long,
        updatedPrincipalPaise: Long,
        reason: String,
    ): Unit = withContext(Dispatchers.IO) {
        require(reason.isNotBlank()) { "A correction reason is required." }
        require(updatedPrincipalPaise > 0L) { "Principal must be positive." }
        db.withTransaction {
            val loan = checkNotNull(db.loanDao().findById(loanId)) { "Loan not found." }
            val originalPaise = loan.principalPaise ?: toPaise(loan.principalDecimal)
            check(originalPaise != updatedPrincipalPaise) { "The principal amount has not changed." }
            db.loanDao().update(
                loan.copy(
                    principalAmount = java.math.BigDecimal.valueOf(updatedPrincipalPaise, 2).toDouble(),
                    principalPaise = updatedPrincipalPaise,
                )
            )
            db.auditLogDao().insert(
                AuditLogEntity(
                    entityType = "LOAN",
                    entityId = loanId,
                    action = "PRINCIPAL_CORRECTED",
                    message = "Principal corrected from ₹${java.math.BigDecimal.valueOf(originalPaise, 2)} " +
                        "to ₹${java.math.BigDecimal.valueOf(updatedPrincipalPaise, 2)}. Reason: ${reason.trim()}",
                    createdAtEpoch = System.currentTimeMillis(),
                )
            )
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
                    amount = original.amountDecimal.toDouble(),
                    amountPaise = toPaise(original.amountDecimal),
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

    suspend fun settleLoan(
        loanId: Long,
        method: String,
        remarks: String?,
        jewelleryReleaseConfirmed: Boolean,
    ): Unit =
        withContext(Dispatchers.IO) {
            require(jewelleryReleaseConfirmed) {
                "Confirm the pledged jewellery release before closing the loan."
            }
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
                            amountPaise = toPaise(balance.unpaidInterest),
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
                            amountPaise = toPaise(balance.principalOutstanding),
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
                            "interest ₹${balance.unpaidInterest}; pledged jewellery release confirmed. " +
                                "Remarks: ${remarks?.trim().orEmpty()}",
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

    suspend fun currentLoanRisk(
        loanId: Long,
        asOfEpochMillis: Long = System.currentTimeMillis(),
    ): com.shreejewellers.app.util.CurrentMarketLoanRiskResult = withContext(Dispatchers.IO) {
        val loan = checkNotNull(db.loanDao().findById(loanId)) { "Loan not found." }
        if (loan.status != "ACTIVE" || loan.isArchived) {
            return@withContext com.shreejewellers.app.util.CurrentMarketLoanRiskResult(
                level = LoanRiskLevel.NORMAL,
                reasons = emptyList(),
                valuationRequired = false,
                currentMarketValuePaise = null,
                totalExposurePaise = 0L,
                exposurePercent = null,
            )
        }
        val now = maxOf(asOfEpochMillis, loan.disbursementDateEpoch)
        val balance = balanceFor(loan, db.transactionDao().getForLoan(loanId), now)
        calculateCurrentMarketRisk(loan, db.jewelleryItemDao().getForLoan(loanId), balance, now)
    }

    private suspend fun calculateCurrentMarketRisk(
        loan: LoanEntity,
        items: List<JewelleryItemEntity>,
        balance: LoanBalance,
        asOfEpochMillis: Long,
    ): com.shreejewellers.app.util.CurrentMarketLoanRiskResult {
        val currentItems = runCatching {
            items.map { item ->
                CurrentMarketJewelleryItem(
                    metal = if (item.metalType == "GOLD") JewelleryMetal.GOLD else JewelleryMetal.SILVER,
                    netWeightGrams = java.math.BigDecimal.valueOf(item.netGoldWeight),
                    purityPercent = item.purityPercentage?.toBigDecimalOrNull()
                        ?: com.shreejewellers.app.util.JewelleryValuationCalculator
                            .legacyPurityPercentage(item.metalType, item.purity),
                )
            }
        }.getOrNull().orEmpty()
        suspend fun settingDecimal(key: String, default: String) =
            db.settingsDao().readValue(key)?.toBigDecimalOrNull() ?: java.math.BigDecimal(default)
        val localToday = java.time.Instant.ofEpochMilli(asOfEpochMillis)
            .atZone(ZoneId.systemDefault()).toLocalDate()
        val ratesConfirmed = !DailyRateConfirmationPolicy.requiresConfirmation(
            enabled = db.settingsDao().readValue(SETTING_REQUIRE_DAILY_RATE_CONFIRMATION) != "false",
            lastConfirmedLocalDate = db.settingsDao().readValue(SETTING_LAST_CONFIRMED_LOCAL_DATE),
            today = localToday,
        )
        return CurrentMarketLoanRiskCalculator.evaluate(
            CurrentMarketLoanRiskInput(
                items = currentItems,
                rates = CurrentPureMetalRates(
                    goldPerGram = if (ratesConfirmed) {
                        db.settingsDao().readValue(SETTING_GOLD_RATE_PER_GRAM)?.toBigDecimalOrNull()
                    } else null,
                    silverPerGram = if (ratesConfirmed) {
                        db.settingsDao().readValue(SETTING_SILVER_RATE_PER_GRAM)?.toBigDecimalOrNull()
                    } else null,
                ),
                remainingPrincipalPaise = toPaise(balance.principalOutstanding),
                accruedUnpaidInterestPaise = toPaise(balance.unpaidInterest),
                maturityDate = java.time.Instant.ofEpochMilli(loan.maturityDateEpoch)
                    .atZone(ZoneId.systemDefault()).toLocalDate(),
                asOfDate = localToday,
                thresholds = LoanRiskThresholds(
                    yellowPercent = settingDecimal(SETTING_YELLOW_ALERT_PERCENT, DEFAULT_YELLOW_ALERT_PERCENT),
                    redPercent = settingDecimal(SETTING_RED_ALERT_PERCENT, DEFAULT_RED_ALERT_PERCENT),
                    criticalPercent = settingDecimal(SETTING_CRITICAL_ALERT_PERCENT, DEFAULT_CRITICAL_ALERT_PERCENT),
                ),
            )
        )
    }

    suspend fun evaluateAndRecordRiskAlert(loanId: Long): RiskAlertChange =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                val loan = checkNotNull(db.loanDao().findById(loanId)) { "Loan not found." }
                val risk = if (loan.status != "ACTIVE" || loan.isArchived) null else {
                    val now = System.currentTimeMillis()
                    val items = db.jewelleryItemDao().getForLoan(loanId)
                    val balance = balanceFor(loan, db.transactionDao().getForLoan(loanId), now)
                    calculateCurrentMarketRisk(loan, items, balance, now)
                }
                val severity = when (risk?.level) {
                    LoanRiskLevel.YELLOW -> "YELLOW"
                    LoanRiskLevel.RED -> "RED"
                    LoanRiskLevel.CRITICAL -> "CRITICAL"
                    LoanRiskLevel.VALUATION_REQUIRED -> "MISSING_VALUATION"
                    LoanRiskLevel.NORMAL, null -> "NONE"
                }
                val reasonMessage = risk?.reasons?.joinToString(", ") {
                    it.name.lowercase().replace('_', ' ')
                }
                val stateKey = "risk_alert_state_$loanId"
                val previous = db.settingsDao().readValue(stateKey)
                if (previous != severity) {
                    db.settingsDao().upsert(
                        AppSettingEntity(
                            key = stateKey,
                            value = severity,
                            updatedAtEpoch = System.currentTimeMillis(),
                        )
                    )
                }
                RiskAlertChange(
                    severity = severity,
                    changed = previous != severity,
                    message = buildString {
                        append("Loan ${loan.loanCode}: ${reasonMessage ?: "no active alert"}.")
                        risk?.exposurePercent?.let { append(" Exposure ${it.stripTrailingZeros().toPlainString()}%.") }
                        risk?.currentMarketValuePaise?.let {
                            append(" Current jewellery market value ₹${java.math.BigDecimal.valueOf(it, 2)}.")
                        }
                    },
                )
            }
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
            calculationMethod = loan.calculationMethod,
            originalPrincipalPaise = loan.principalPaise,
        )
    }

    private fun toPaise(amount: java.math.BigDecimal): Long =
        amount.setScale(2, java.math.RoundingMode.HALF_UP).movePointRight(2).longValueExact()

    companion object {
        const val MAX_ATTACHMENT_BYTES = 10 * 1024 * 1024
        const val SETTING_BUSINESS_NAME = "business_name"
        const val SETTING_COLOR_PALETTE = "color_palette"
        const val SETTING_THEME_MODE = "theme_mode"
        const val SETTING_CUSTOM_PRIMARY = "custom_primary_color"
        const val SETTING_CUSTOM_SECONDARY = "custom_secondary_color"
        const val SETTING_CUSTOM_ACCENT = "custom_accent_color"
        const val SETTING_CUSTOM_BACKGROUND = "custom_background_color"
        const val SETTING_CUSTOM_CARD = "custom_card_color"
        const val SETTING_CUSTOM_TEXT = "custom_text_color"
        const val SETTING_SMS_TEMPLATE = "sms_reminder_template"
        const val SETTING_WHATSAPP_TEMPLATE = "whatsapp_reminder_template"
        const val SETTING_DEFAULT_MONTHLY_RATE = "default_monthly_interest_rate"
        const val SETTING_GOLD_RATE_PER_GRAM = "gold_rate_per_gram"
        const val SETTING_SILVER_RATE_PER_GRAM = "silver_rate_per_gram"
        const val SETTING_GOLD_VALUATION_PERCENT = "gold_max_valuation_percent"
        const val SETTING_SILVER_VALUATION_PERCENT = "silver_max_valuation_percent"
        const val SETTING_AUTOMATIC_VALUATION = "automatic_valuation_enabled"
        const val SETTING_RED_ALERT_PERCENT = "red_alert_percent"
        const val SETTING_YELLOW_ALERT_PERCENT = "yellow_alert_percent"
        const val SETTING_CRITICAL_ALERT_PERCENT = "critical_alert_percent"
        const val SETTING_REQUIRE_DAILY_RATE_CONFIRMATION = "require_daily_rate_confirmation"
        const val SETTING_LAST_CONFIRMED_LOCAL_DATE = "last_confirmed_local_date"
        const val SETTING_AUTOMATIC_SMS_ENABLED = "automatic_sms_enabled"
        const val SETTING_LOCAL_RISK_NOTIFICATIONS_ENABLED = "local_risk_notifications_enabled"
        const val SETTING_REMINDER_FREQUENCY = "reminder_frequency"
        const val DEFAULT_BUSINESS_NAME = "Shree Jewellers"
        const val DEFAULT_SMS_TEMPLATE =
            "Hello {customerName}, this is a payment reminder from {storeName}. Please contact us when convenient."
        const val DEFAULT_WHATSAPP_TEMPLATE =
            "Hello {customerName}, this is a payment reminder from {storeName}. Please contact us when convenient."
        const val DEFAULT_MONTHLY_INTEREST_RATE = "3"
        const val DEFAULT_GOLD_VALUATION_PERCENT = "75"
        const val DEFAULT_SILVER_VALUATION_PERCENT = "75"
        const val DEFAULT_RED_ALERT_PERCENT = "90"
        const val DEFAULT_YELLOW_ALERT_PERCENT = "75"
        const val DEFAULT_CRITICAL_ALERT_PERCENT = "100"
        const val DEFAULT_REQUIRE_DAILY_RATE_CONFIRMATION = "true"
        const val DEFAULT_AUTOMATIC_SMS_ENABLED = "false"
        const val DEFAULT_LOCAL_RISK_NOTIFICATIONS_ENABLED = "true"
        const val DEFAULT_REMINDER_FREQUENCY = "DAILY"
        private val REMINDER_FREQUENCIES = setOf("DAILY", "WEEKLY")
        private val FINANCIAL_SETTING_KEYS = setOf(
            SETTING_DEFAULT_MONTHLY_RATE,
            SETTING_GOLD_RATE_PER_GRAM,
            SETTING_SILVER_RATE_PER_GRAM,
            SETTING_GOLD_VALUATION_PERCENT,
            SETTING_SILVER_VALUATION_PERCENT,
            SETTING_YELLOW_ALERT_PERCENT,
            SETTING_RED_ALERT_PERCENT,
            SETTING_CRITICAL_ALERT_PERCENT,
        )
        private val COLOR_PALETTES = setOf("emerald", "navy", "plum", "terracotta", "white", "black", "custom")
        private val THEME_MODES = setOf("SYSTEM", "LIGHT", "DARK")
        private val CUSTOM_COLOR_PATTERN = Regex("^#[0-9A-Fa-f]{6}$")
        private val APP_SETTING_KEYS = setOf(
            SETTING_BUSINESS_NAME,
            SETTING_COLOR_PALETTE,
            SETTING_THEME_MODE,
            SETTING_CUSTOM_PRIMARY,
            SETTING_CUSTOM_SECONDARY,
            SETTING_CUSTOM_ACCENT,
            SETTING_CUSTOM_BACKGROUND,
            SETTING_CUSTOM_CARD,
            SETTING_CUSTOM_TEXT,
            SETTING_SMS_TEMPLATE,
            SETTING_WHATSAPP_TEMPLATE,
            SETTING_DEFAULT_MONTHLY_RATE,
            SETTING_GOLD_RATE_PER_GRAM,
            SETTING_SILVER_RATE_PER_GRAM,
            SETTING_GOLD_VALUATION_PERCENT,
            SETTING_SILVER_VALUATION_PERCENT,
            SETTING_AUTOMATIC_VALUATION,
            SETTING_RED_ALERT_PERCENT,
            SETTING_YELLOW_ALERT_PERCENT,
            SETTING_CRITICAL_ALERT_PERCENT,
            SETTING_REQUIRE_DAILY_RATE_CONFIRMATION,
            SETTING_AUTOMATIC_SMS_ENABLED,
            SETTING_LOCAL_RISK_NOTIFICATIONS_ENABLED,
            SETTING_REMINDER_FREQUENCY,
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
