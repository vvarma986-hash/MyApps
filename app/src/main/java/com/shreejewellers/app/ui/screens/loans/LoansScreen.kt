package com.shreejewellers.app.ui.screens.loans

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter
import com.shreejewellers.app.data.entity.CustomerEntity
import com.shreejewellers.app.data.entity.GoldRateEntity
import com.shreejewellers.app.data.entity.JewelleryItemEntity
import com.shreejewellers.app.data.entity.LoanEntity
import com.shreejewellers.app.data.repository.AppRepository
import com.shreejewellers.app.data.repository.LoanItemAttachmentDraft
import com.shreejewellers.app.ui.components.RecordAttachmentsDialog
import com.shreejewellers.app.ui.theme.LocalBusinessName
import com.shreejewellers.app.util.FinancialCalculator
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private data class JewelleryDraft(
    val metalType: String = "GOLD",
    val category: String = "OTHER",
    val description: String = "",
    val pieces: String = "1",
    val grossWeight: String = "",
    val stoneWeight: String = "0",
    val deductions: String = "0",
    val purity: String = "22",
    val photoUri: Uri? = null,
    val manualAdjustment: String = "0",
    val manualAcceptedValue: String = "",
    val adjustmentReason: String = "",
)

@Composable
fun LoansScreen(
    pageTitle: String = "Loans",
    initialStatusFilter: String = "ALL",
    autoOpenCreate: Boolean = false,
) {
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val loans by repository.observeLoans().collectAsState(initial = emptyList())
    val customers by repository.observeAllCustomers().collectAsState(initial = emptyList())
    val goldRates by repository.observeGoldRates().collectAsState(initial = emptyList())
    val transactionCount by repository.observeTransactionCount().collectAsState(initial = 0)
    val jewelleryItemCount by repository.observeJewelleryItemCount().collectAsState(initial = 0)
    val redAlertThreshold by repository.observeAppSetting(AppRepository.SETTING_RED_ALERT_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_RED_ALERT_PERCENT)
    var showCreateLoan by remember(autoOpenCreate) { mutableStateOf(autoOpenCreate) }
    var showGoldRate by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var statusFilter by remember(initialStatusFilter) { mutableStateOf(initialStatusFilter) }
    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }
    var minimumAmount by remember { mutableStateOf("") }
    var maximumAmount by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf("Newest first") }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var redAlertLoanIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var riskCalculationError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(loans, transactionCount, jewelleryItemCount, redAlertThreshold) {
        try {
            redAlertLoanIds = withContext(Dispatchers.IO) {
                val active = loans.filter { it.loan.status == "ACTIVE" && !it.loan.isArchived }
                val threshold = redAlertThreshold?.toDoubleOrNull()
                    ?: AppRepository.DEFAULT_RED_ALERT_PERCENT.toDouble()
                active.mapNotNull { row ->
                    val items = repository.getJewelleryItems(row.loan.loanId)
                    val values = items.mapNotNull { it.acceptedValuePaise }
                    if (items.isEmpty() || values.size != items.size || values.any { it <= 0L }) {
                        null
                    } else {
                        val balance = repository.getBalance(row.loan.loanId)
                        val collateralPaise = values.sum()
                        val ratio = balance.totalExposure
                            .multiply(BigDecimal("100"))
                            .divide(BigDecimal.valueOf(collateralPaise, 2), 2, java.math.RoundingMode.HALF_UP)
                            .toDouble()
                        row.loan.loanId.takeIf { ratio >= threshold }
                    }
                }.toSet()
            }
            riskCalculationError = null
        } catch (failure: Exception) {
            riskCalculationError = failure.message ?: "Risk status could not be calculated."
        }
    }
    val visibleLoans = remember(
        loans, searchText, statusFilter, fromDate, toDate, minimumAmount, maximumAmount, sortOrder,
        redAlertLoanIds,
    ) {
        val query = searchText.trim()
        val start = parseSearchDate(fromDate)
        val end = parseSearchDate(toDate)
        val today = LocalDate.now(ZoneOffset.UTC)
        loans.asSequence()
            .filter { row ->
                query.isBlank() ||
                    row.loan.loanCode.contains(query, ignoreCase = true) ||
                    row.customerName.contains(query, ignoreCase = true) ||
                    row.customerMobile.contains(query, ignoreCase = true) ||
                    row.customerIdSearch.toString().contains(query, ignoreCase = true)
            }
            .filter { row ->
                when (statusFilter) {
                    "ALL" -> true
                    "DUE_SOON" -> row.loan.status == "ACTIVE" &&
                        !Instant.ofEpochMilli(row.loan.maturityDateEpoch).atZone(ZoneOffset.UTC)
                            .toLocalDate().isBefore(today) &&
                        !Instant.ofEpochMilli(row.loan.maturityDateEpoch).atZone(ZoneOffset.UTC)
                            .toLocalDate().isAfter(today.plusDays(7))
                    "DUE_AND_OVERDUE" -> row.loan.status == "ACTIVE" &&
                        !Instant.ofEpochMilli(row.loan.maturityDateEpoch).atZone(ZoneOffset.UTC)
                            .toLocalDate().isAfter(today.plusDays(7))
                    "RED_ALERT" -> row.loan.loanId in redAlertLoanIds
                    "OVERDUE" -> row.loan.status == "ACTIVE" &&
                        Instant.ofEpochMilli(row.loan.maturityDateEpoch).atZone(ZoneOffset.UTC)
                            .toLocalDate().isBefore(today)
                    else -> row.loan.status.equals(statusFilter, ignoreCase = true)
                }
            }
            .filter { start == null || !Instant.ofEpochMilli(it.loan.registrationDateEpoch)
                .atZone(ZoneOffset.UTC).toLocalDate().isBefore(start) }
            .filter { end == null || !Instant.ofEpochMilli(it.loan.registrationDateEpoch)
                .atZone(ZoneOffset.UTC).toLocalDate().isAfter(end) }
            .filter { minimumAmount.toDoubleOrNull()?.let { value -> it.loan.principalAmount >= value } ?: true }
            .filter { maximumAmount.toDoubleOrNull()?.let { value -> it.loan.principalAmount <= value } ?: true }
            .let { matches ->
                when (sortOrder) {
                    "Oldest first" -> matches.sortedBy { it.loan.registrationDateEpoch }
                    "Amount: high to low" -> matches.sortedByDescending { it.loan.principalAmount }
                    "Amount: low to high" -> matches.sortedBy { it.loan.principalAmount }
                    "Customer: A to Z" -> matches.sortedBy { it.customerName.lowercase() }
                    "Due date: soonest" -> matches.sortedBy { it.loan.maturityDateEpoch }
                    else -> matches.sortedByDescending { it.loan.registrationDateEpoch }
                }
            }.toList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(pageTitle, style = MaterialTheme.typography.headlineMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showGoldRate = true }) { Text("Gold rate") }
                    Button(onClick = { showCreateLoan = true }) {
                        Text("New loan")
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                label = { Text("Search loan ID, customer, phone or customer ID") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
        }
        riskCalculationError?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { showFilters = true }) { Text("Filters · Sort: $sortOrder") }
                TextButton(
                    onClick = {
                        searchText = ""
                        statusFilter = "ALL"
                        fromDate = ""
                        toDate = ""
                        minimumAmount = ""
                        maximumAmount = ""
                        sortOrder = "Newest first"
                    },
                ) { Text("Clear") }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "ALL", "DRAFT", "PENDING_APPROVAL", "APPROVED", "ACTIVE", "RED_ALERT",
                    "DUE_SOON", "OVERDUE", "CLOSED",
                ).forEach { status ->
                    FilterChip(
                        selected = statusFilter == status,
                        onClick = { statusFilter = status },
                        label = {
                            Text(
                                when (status) {
                                    "ALL" -> "All cases"
                                    "DUE_SOON" -> "Due soon"
                                    "PENDING_APPROVAL" -> "Pending approval"
                                    "RED_ALERT" -> "Red alert"
                                    else -> status.lowercase().replaceFirstChar(Char::uppercase)
                                },
                            )
                        },
                    )
                }
            }
        }
        goldRates.firstOrNull { it.purity == 24 }?.let { rate ->
            item {
                Text(
                    "Latest 24K rate: ₹${money(rate.ratePerGram)}/g · " +
                        "${Instant.ofEpochMilli(rate.dateEpoch).atZone(ZoneOffset.UTC).toLocalDate()}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (customers.isEmpty()) {
            item { Text("No customers yet. Add one directly from New loan.") }
        }
        if (visibleLoans.isEmpty() && customers.isNotEmpty()) {
            item {
                Text(
                    if (loans.isEmpty()) "No loans recorded yet."
                    else "No loans match this search or filter.",
                )
            }
        }
        items(visibleLoans, key = { it.loan.loanId }) { row ->
            LoanCard(row = row, repository = repository, goldRates = goldRates)
        }
    }

    if (showFilters) {
        AlertDialog(
            onDismissRequest = { showFilters = false },
            title = { Text("Filter and sort loans") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Loan registration date (YYYY-MM-DD)")
                    OutlinedTextField(
                        value = fromDate,
                        onValueChange = { fromDate = it.take(10) },
                        label = { Text("From date") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = toDate,
                        onValueChange = { toDate = it.take(10) },
                        label = { Text("To date") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = minimumAmount,
                        onValueChange = { minimumAmount = it.filterDecimalInput() },
                        label = { Text("Minimum loan amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = maximumAmount,
                        onValueChange = { maximumAmount = it.filterDecimalInput() },
                        label = { Text("Maximum loan amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    Text("Sort results", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(
                        onClick = { sortMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(sortOrder) }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                    ) {
                        listOf(
                            "Newest first",
                            "Oldest first",
                            "Amount: high to low",
                            "Amount: low to high",
                            "Customer: A to Z",
                            "Due date: soonest",
                        ).forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    sortOrder = option
                                    sortMenuExpanded = false
                                },
                            )
                        }
                    }
                    if ((fromDate.isNotBlank() && parseSearchDate(fromDate) == null) ||
                        (toDate.isNotBlank() && parseSearchDate(toDate) == null)
                    ) {
                        Text("Enter dates in YYYY-MM-DD format.", color = MaterialTheme.colorScheme.error)
                    }
                    if (minimumAmount.toDoubleOrNull()?.let { it < 0 } == true ||
                        maximumAmount.toDoubleOrNull()?.let { it < 0 } == true
                    ) {
                        Text("Amounts must be zero or greater.", color = MaterialTheme.colorScheme.error)
                    }
                    val minValue = minimumAmount.toDoubleOrNull()
                    val maxValue = maximumAmount.toDoubleOrNull()
                    if (minValue != null && maxValue != null && minValue > maxValue) {
                        Text("Minimum amount must not exceed maximum amount.", color = MaterialTheme.colorScheme.error)
                    }
                    val parsedStart = parseSearchDate(fromDate)
                    val parsedEnd = parseSearchDate(toDate)
                    if (parsedStart != null && parsedEnd != null && parsedEnd.isBefore(parsedStart)) {
                        Text("To date must be on or after the from date.", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                val validDates = (fromDate.isBlank() || parseSearchDate(fromDate) != null) &&
                    (toDate.isBlank() || parseSearchDate(toDate) != null)
                val validAmounts = (minimumAmount.isBlank() || minimumAmount.toDoubleOrNull() != null) &&
                    (maximumAmount.isBlank() || maximumAmount.toDoubleOrNull() != null) &&
                    (minimumAmount.toDoubleOrNull() ?: 0.0) <= (maximumAmount.toDoubleOrNull() ?: Double.MAX_VALUE)
                val validOrder = parseSearchDate(fromDate)?.let { start ->
                    parseSearchDate(toDate)?.let { end -> !end.isBefore(start) } ?: true
                } ?: true
                TextButton(
                    enabled = validDates && validAmounts && validOrder,
                    onClick = { showFilters = false },
                ) { Text("Done") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        statusFilter = "ALL"
                        fromDate = ""
                        toDate = ""
                        minimumAmount = ""
                        maximumAmount = ""
                        sortOrder = "Newest first"
                    },
                ) { Text("Reset filters") }
            },
        )
    }

    if (showCreateLoan) {
        CreateLoanDialog(
            customers = customers,
            repository = repository,
            onDismiss = { showCreateLoan = false },
            onSaved = { showCreateLoan = false },
        )
    }

    if (showGoldRate) {
        GoldRateDialog(
            repository = repository,
            onDismiss = { showGoldRate = false },
            onSaved = { showGoldRate = false },
        )
    }
}

private fun parseSearchDate(value: String): LocalDate? =
    if (value.isBlank()) null else runCatching {
        LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE)
    }.getOrNull()

private fun String.filterDecimalInput(): String {
    val filtered = filter { it.isDigit() || it == '.' }
    val decimal = filtered.indexOf('.')
    return if (decimal < 0) filtered else {
        filtered.substring(0, decimal + 1) + filtered.substring(decimal + 1).replace(".", "")
    }
}

private fun readAttachment(context: Context, uri: Uri): ByteArray {
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("Selected item photo could not be opened.")
    return input.use { stream ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var totalBytes = 0
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            totalBytes += read
            require(totalBytes <= AppRepository.MAX_ATTACHMENT_BYTES) {
                "Each item photo must be 10 MB or smaller."
            }
            output.write(buffer, 0, read)
        }
        output.toByteArray()
    }
}

@Composable
private fun LoanCard(
    row: com.shreejewellers.app.data.dao.LoanListRow,
    repository: AppRepository,
    goldRates: List<GoldRateEntity>,
) {
    val loan = row.loan
    val businessName = LocalBusinessName.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val payments by remember(repository, loan.loanId) {
        repository.observeTransactions(loan.loanId)
    }.collectAsState(initial = emptyList())
    val items by remember(repository, loan.loanId) {
        repository.observeJewelleryItems(loan.loanId)
    }.collectAsState(initial = emptyList())
    val configuredGoldRate by repository.observeAppSetting(AppRepository.SETTING_GOLD_RATE_PER_GRAM)
        .collectAsState(initial = "0")
    val configuredSilverRate by repository.observeAppSetting(AppRepository.SETTING_SILVER_RATE_PER_GRAM)
        .collectAsState(initial = "0")
    val configuredGoldPercent by repository.observeAppSetting(AppRepository.SETTING_GOLD_VALUATION_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_GOLD_VALUATION_PERCENT)
    val configuredSilverPercent by repository.observeAppSetting(AppRepository.SETTING_SILVER_VALUATION_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_SILVER_VALUATION_PERCENT)
    val yellowAlertPercent by repository.observeAppSetting(AppRepository.SETTING_YELLOW_ALERT_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_YELLOW_ALERT_PERCENT)
    val redAlertPercent by repository.observeAppSetting(AppRepository.SETTING_RED_ALERT_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_RED_ALERT_PERCENT)
    var showPayment by remember { mutableStateOf(false) }
    var showSettlement by remember { mutableStateOf(false) }
    var showDisbursement by remember { mutableStateOf(false) }
    var attachmentItem by remember { mutableStateOf<JewelleryItemEntity?>(null) }
    var transactionToReverse by remember { mutableStateOf<com.shreejewellers.app.data.entity.LoanTransactionEntity?>(null) }
    var receiptTransaction by remember {
        mutableStateOf<com.shreejewellers.app.data.entity.LoanTransactionEntity?>(null)
    }
    var receiptStatus by remember { mutableStateOf<String?>(null) }
    var receiptError by remember { mutableStateOf<String?>(null) }
    val receiptLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri: Uri? ->
        val payment = receiptTransaction
        receiptTransaction = null
        if (uri != null && payment != null) {
            scope.launch {
                receiptStatus = null
                receiptError = null
                try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri, "wt")
                            ?: throw IllegalStateException("Could not open the receipt destination.")
                        output.use {
                            ReceiptExporter.writePdf(
                                output = it,
                                customerName = row.customerName,
                                customerMobile = row.customerMobile,
                                loanCode = loan.loanCode,
                                transaction = payment,
                                businessName = businessName,
                            )
                        }
                    }
                    receiptStatus = "PDF receipt saved."
                } catch (failure: Exception) {
                    receiptError = failure.message ?: "PDF receipt could not be saved."
                }
            }
        }
    }

    val balance = FinancialCalculator.calculateLoanBalance(
        originalPrincipal = loan.principalAmount,
        annualRatePercent = loan.interestRate,
        disbursementDateEpochMillis = loan.disbursementDateEpoch,
        asOfEpochMillis = if (loan.status == "ACTIVE") {
            maxOf(System.currentTimeMillis(), loan.disbursementDateEpoch)
        } else {
            loan.disbursementDateEpoch
        },
        transactions = payments,
        calculationMethod = loan.calculationMethod,
        originalPrincipalPaise = loan.principalPaise,
    )
    val latest24KRate = goldRates.firstOrNull { it.purity == 24 }?.ratePerGram
    val collateralPaiseValues = items.map { item ->
        val rate = if (item.metalType == "GOLD") {
            configuredGoldRate?.toBigDecimalOrNull()
                ?.takeIf { it.signum() > 0 }
                ?: latest24KRate?.let { BigDecimal.valueOf(it) }
        } else {
            configuredSilverRate?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }
        }
        val percent = if (item.metalType == "GOLD") {
            configuredGoldPercent?.toBigDecimalOrNull()
                ?: BigDecimal(AppRepository.DEFAULT_GOLD_VALUATION_PERCENT)
        } else {
            configuredSilverPercent?.toBigDecimalOrNull()
                ?: BigDecimal(AppRepository.DEFAULT_SILVER_VALUATION_PERCENT)
        }
        if (rate == null) {
            item.acceptedValuePaise
        } else {
            runCatching {
                com.shreejewellers.app.util.JewelleryValuationCalculator.calculate(
                    metalType = item.metalType,
                    netWeightGrams = BigDecimal.valueOf(item.netGoldWeight),
                    purity = item.purity,
                    ratePerGram = rate,
                    maximumValuationPercent = percent,
                ).calculatedValuePaise
            }.getOrNull()
        }
    }
    val collateralValue = collateralPaiseValues.takeIf {
        items.isNotEmpty() && it.all { value -> value != null }
    }?.sumOf { it ?: 0L }?.let { BigDecimal.valueOf(it, 2).toDouble() }
        ?.takeIf { it > 0.0 }
    val exposureRatio = collateralValue?.takeIf { it > 0.0 }?.let {
        balance.totalExposure.toDouble() * 100.0 / it
    }
    val yellowThreshold = yellowAlertPercent?.toDoubleOrNull()
        ?: AppRepository.DEFAULT_YELLOW_ALERT_PERCENT.toDouble()
    val redThreshold = redAlertPercent?.toDoubleOrNull()
        ?: AppRepository.DEFAULT_RED_ALERT_PERCENT.toDouble()
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(loan.loanCode, style = MaterialTheme.typography.titleLarge)
            Text(row.customerName, style = MaterialTheme.typography.bodyLarge)
            Text(row.customerMobile)
            Text("Status: ${loan.status.replace('_', ' ')}")
            Text("Principal issued: ₹${money(loan.principalAmount)}")
            Text("Principal outstanding: ₹${balance.principalOutstanding}")
            Text("Accrued unpaid interest: ₹${balance.unpaidInterest}")
            if (collateralValue != null) {
                Text("Estimated collateral value: ₹${money(collateralValue)}")
                Text("Exposure / collateral: ${"%.1f".format(java.util.Locale.US, exposureRatio)}%")
                if (exposureRatio != null && exposureRatio >= yellowThreshold) {
                    Text(
                        if (exposureRatio >= redThreshold) {
                            "HIGH RISK — exposure has reached the configured ${redThreshold}% threshold."
                        } else {
                            "EARLY WARNING — exposure has reached the configured ${yellowThreshold}% threshold."
                        },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            } else {
                Text("Collateral valuation is incomplete. Add rates or a manual accepted value for every item.")
            }
            Text(
                if (loan.calculationMethod == FinancialCalculator.FIXED_30_DAY_MONTH) {
                    "Rate: ${loan.interestRate}% per 30-day month · ${loan.durationDays} days"
                } else {
                    "Rate: ${loan.interestRate}% p.a. · ${loan.durationDays} days"
                }
            )
            Text("Maturity: ${Instant.ofEpochMilli(loan.maturityDateEpoch).atZone(ZoneOffset.UTC).toLocalDate()}")
            items.forEach { item ->
                val itemRate = if (item.metalType == "GOLD") {
                    configuredGoldRate?.toBigDecimalOrNull()
                        ?.takeIf { it.signum() > 0 }
                        ?: latest24KRate?.let { BigDecimal.valueOf(it) }
                } else {
                    configuredSilverRate?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }
                }
                val itemPercent = if (item.metalType == "GOLD") {
                    configuredGoldPercent?.toBigDecimalOrNull()
                        ?: BigDecimal(AppRepository.DEFAULT_GOLD_VALUATION_PERCENT)
                } else {
                    configuredSilverPercent?.toBigDecimalOrNull()
                        ?: BigDecimal(AppRepository.DEFAULT_SILVER_VALUATION_PERCENT)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "${item.description} · ${item.metalType.lowercase().replaceFirstChar { it.uppercase() }} " +
                            "· ${item.netGoldWeight} g · purity ${item.purity}",
                    )
                    item.acceptedValuePaise?.let {
                        Text("Accepted valuation: ₹${BigDecimal.valueOf(it, 2)}")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { attachmentItem = item }) { Text("Photos / files") }
                        TextButton(
                            enabled = itemRate != null,
                            onClick = {
                                val rate = itemRate ?: return@TextButton
                                scope.launch {
                                    receiptError = null
                                    try {
                                        repository.revalueJewelleryItem(item.itemId, rate, itemPercent)
                                    } catch (failure: Exception) {
                                        receiptError = failure.message ?: "Jewellery item could not be revalued."
                                    }
                                }
                            },
                        ) { Text("Revalue") }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (loan.status == "PENDING_APPROVAL") {
                    Button(
                        onClick = {
                            scope.launch {
                                receiptError = null
                                try {
                                    repository.approveLoan(loan.loanId)
                                } catch (failure: Exception) {
                                    receiptError = failure.message ?: "Loan could not be approved."
                                }
                            }
                        },
                    ) { Text("Approve") }
                }
                if (loan.status == "APPROVED") {
                    Button(onClick = { showDisbursement = true }) { Text("Disburse loan") }
                }
                Button(
                    enabled = loan.status == "ACTIVE",
                    onClick = { showPayment = true },
                ) { Text("Record payment") }
                TextButton(
                    enabled = loan.status == "ACTIVE",
                    onClick = { showSettlement = true },
                ) { Text(if (loan.status == "CLOSED") "Closed" else "Settle") }
            }
            payments.firstOrNull { it.type == "DISBURSEMENT" }?.let { disbursement ->
                TextButton(
                    onClick = {
                        receiptTransaction = disbursement
                        receiptLauncher.launch(receiptFileName(disbursement.receiptNumber))
                    },
                ) { Text("Loan disbursement receipt") }
            }
            payments.filter { it.type == "PRINCIPAL_PAYMENT" || it.type == "INTEREST_PAYMENT" }
                .forEach { payment ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "${payment.type.replace('_', ' ')} · ₹${payment.amountDecimal} · " +
                                "${Instant.ofEpochMilli(payment.paymentDateEpoch).atZone(ZoneOffset.UTC).toLocalDate()}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(
                            onClick = {
                                receiptTransaction = payment
                                receiptLauncher.launch(receiptFileName(payment.receiptNumber))
                            },
                        ) { Text("PDF receipt") }
                        if (payments.none { it.reversalOfTransactionId == payment.transactionId }) {
                            TextButton(onClick = { transactionToReverse = payment }) { Text("Reverse") }
                        } else {
                            Text("Reversed", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            receiptError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            receiptStatus?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        }
    }

    if (showPayment) {
        RecordPaymentDialog(
            loanId = loan.loanId,
            repository = repository,
            onDismiss = { showPayment = false },
            onSaved = { showPayment = false },
        )
    }

    if (showSettlement) {
        SettleLoanDialog(
            loanId = loan.loanId,
            loanCode = loan.loanCode,
            balance = balance,
            repository = repository,
            onDismiss = { showSettlement = false },
            onSaved = { showSettlement = false },
        )
    }

    if (showDisbursement) {
        DisbursementDialog(
            onDismiss = { showDisbursement = false },
            onConfirm = { method ->
                scope.launch {
                    receiptError = null
                    try {
                        repository.disburseLoan(loan.loanId, method)
                        showDisbursement = false
                    } catch (failure: Exception) {
                        receiptError = failure.message ?: "Loan could not be disbursed."
                    }
                }
            },
        )
    }

    transactionToReverse?.let { transaction ->
        ReversePaymentDialog(
            transaction = transaction,
            repository = repository,
            onDismiss = { transactionToReverse = null },
            onSaved = { transactionToReverse = null },
        )
    }

    attachmentItem?.let { item ->
        RecordAttachmentsDialog(
            title = "${item.description} · photos and documents",
            jewelleryItemId = item.itemId,
            repository = repository,
            onDismiss = { attachmentItem = null },
        )
    }
}

@Composable
private fun NewLoanCustomerDialog(
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: (CustomerEntity) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var whatsapp by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Add customer to this loan") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full name *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile number *") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = { whatsapp = it },
                    label = { Text("WhatsApp number") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address") },
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (saving) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    if (name.isBlank() || mobile.isBlank()) {
                        error = "Customer name and mobile number are required."
                        return@TextButton
                    }
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            val now = System.currentTimeMillis()
                            val customer = CustomerEntity(
                                fullName = name.trim(),
                                mobileNumber = mobile.trim(),
                                whatsappNumber = whatsapp.trim().ifBlank { null },
                                address = address.trim(),
                                city = "",
                                district = "",
                                pinCode = "",
                                registrationDateEpoch = now,
                            )
                            val id = repository.addCustomer(customer)
                            onSaved(customer.copy(customerId = id))
                        } catch (failure: Exception) {
                            error = failure.message ?: "Customer could not be saved."
                            saving = false
                        }
                    }
                },
            ) { Text("Save and use") }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun CreateLoanDialog(
    customers: List<CustomerEntity>,
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val defaultMonthlyRate by repository.observeAppSetting(AppRepository.SETTING_DEFAULT_MONTHLY_RATE)
        .collectAsState(initial = AppRepository.DEFAULT_MONTHLY_INTEREST_RATE)
    val goldRates by repository.observeGoldRates().collectAsState(initial = emptyList())
    val configuredGoldRate by repository.observeAppSetting(AppRepository.SETTING_GOLD_RATE_PER_GRAM)
        .collectAsState(initial = "0")
    val configuredSilverRate by repository.observeAppSetting(AppRepository.SETTING_SILVER_RATE_PER_GRAM)
        .collectAsState(initial = "0")
    val configuredGoldPercent by repository.observeAppSetting(AppRepository.SETTING_GOLD_VALUATION_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_GOLD_VALUATION_PERCENT)
    val configuredSilverPercent by repository.observeAppSetting(AppRepository.SETTING_SILVER_VALUATION_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_SILVER_VALUATION_PERCENT)
    val automaticValuationSetting by repository.observeAppSetting(AppRepository.SETTING_AUTOMATIC_VALUATION)
        .collectAsState(initial = "true")
    var selectedCustomer by remember { mutableStateOf(customers.firstOrNull()) }
    var customerMenu by remember { mutableStateOf(false) }
    var principal by remember { mutableStateOf("") }
    var showInlineCustomer by remember { mutableStateOf(false) }
    var showCustomerDocuments by remember { mutableStateOf(false) }
    var photoTargetIndex by remember { mutableStateOf<Int?>(null) }
    var metalMenuIndex by remember { mutableStateOf<Int?>(null) }
    var annualRate by remember(defaultMonthlyRate) {
        mutableStateOf(defaultMonthlyRate ?: AppRepository.DEFAULT_MONTHLY_INTEREST_RATE)
    }
    var durationDays by remember { mutableStateOf("90") }
    var jewelleryDrafts by remember { mutableStateOf(listOf(JewelleryDraft())) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val itemPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        val index = photoTargetIndex
        if (uri != null && index != null) {
            jewelleryDrafts = jewelleryDrafts.mapIndexed { itemIndex, draft ->
                if (itemIndex == index) draft.copy(photoUri = uri) else draft
            }
        }
        photoTargetIndex = null
    }
    LaunchedEffect(customers) {
        if (selectedCustomer == null) selectedCustomer = customers.firstOrNull()
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Create gold loan") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = { customerMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(selectedCustomer?.let { "${it.fullName} · ${it.mobileNumber}" } ?: "Select customer")
                }
                DropdownMenu(expanded = customerMenu, onDismissRequest = { customerMenu = false }) {
                    customers.forEach { customer ->
                        DropdownMenuItem(
                            text = { Text("${customer.fullName} · ${customer.mobileNumber}") },
                            onClick = {
                                selectedCustomer = customer
                                customerMenu = false
                            },
                        )
                    }
                }
                TextButton(onClick = { showInlineCustomer = true }) {
                    Text("＋ Add a new customer here")
                }
                if (selectedCustomer != null) {
                    TextButton(onClick = { showCustomerDocuments = true }) {
                        Text("Customer photos / documents")
                    }
                }
                OutlinedTextField(
                    principal,
                    { principal = it },
                    label = { Text("Principal (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedTextField(
                    annualRate,
                    { annualRate = it },
                    label = { Text("Simple interest rate (% per 30-day month) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedTextField(
                    durationDays,
                    { durationDays = it.filter(Char::isDigit).take(4) },
                    label = { Text("Term (days) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                Text("Pledged jewellery", style = MaterialTheme.typography.titleMedium)
                jewelleryDrafts.forEachIndexed { index, draft ->
                    Text("Item ${index + 1}", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(
                        onClick = { metalMenuIndex = index },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Metal: ${draft.metalType.lowercase().replaceFirstChar(Char::uppercase)}") }
                    DropdownMenu(
                        expanded = metalMenuIndex == index,
                        onDismissRequest = { metalMenuIndex = null },
                    ) {
                        listOf("GOLD", "SILVER").forEach { metal ->
                            DropdownMenuItem(
                                text = { Text(metal.lowercase().replaceFirstChar(Char::uppercase)) },
                                onClick = {
                                    jewelleryDrafts = jewelleryDrafts.mapIndexed { itemIndex, item ->
                                        if (itemIndex == index) {
                                            item.copy(
                                                metalType = metal,
                                                purity = if (metal == "GOLD") "22" else "925",
                                            )
                                        } else item
                                    }
                                    metalMenuIndex = null
                                },
                            )
                        }
                    }
                    OutlinedTextField(
                        draft.category,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(category = value) else item } },
                        label = { Text("Category") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        draft.description,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(description = value) else item } },
                        label = { Text("Description *") },
                        singleLine = true,
                    )
                    OutlinedButton(
                        onClick = {
                            photoTargetIndex = index
                            itemPhotoPicker.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (draft.photoUri == null) "Add item photo" else "Change item photo")
                    }
                    draft.photoUri?.let { photo ->
                        Text(
                            "Photo selected: ${photo.lastPathSegment?.substringAfterLast('/') ?: "item image"}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    OutlinedTextField(
                        draft.pieces,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(pieces = value.filter(Char::isDigit).take(4)) else item } },
                        label = { Text("Pieces") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        draft.grossWeight,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(grossWeight = value) else item } },
                        label = { Text("Gross weight (g) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        draft.stoneWeight,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(stoneWeight = value) else item } },
                        label = { Text("Stone weight (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        draft.deductions,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(deductions = value) else item } },
                        label = { Text("Other deductions (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        draft.purity,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(purity = value.filter(Char::isDigit).take(4)) else item } },
                        label = { Text(if (draft.metalType == "GOLD") "Purity (K) *" else "Silver purity (per mille) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                    val net = (draft.grossWeight.toDoubleOrNull() ?: 0.0) -
                        (draft.stoneWeight.toDoubleOrNull() ?: 0.0) -
                        (draft.deductions.toDoubleOrNull() ?: 0.0)
                    Text("Calculated net gold: ${"%.3f".format(java.util.Locale.US, net.coerceAtLeast(0.0))} g")
                    val latestGoldRate = goldRates.firstOrNull { it.purity == 24 }?.ratePerGram
                    val configuredRate = if (draft.metalType == "GOLD") {
                        configuredGoldRate?.toBigDecimalOrNull()
                            ?.takeIf { it.signum() > 0 }
                            ?: latestGoldRate?.let { BigDecimal.valueOf(it) }
                    } else {
                        configuredSilverRate?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }
                    }
                    val valuationPercent = if (draft.metalType == "GOLD") {
                        configuredGoldPercent?.toBigDecimalOrNull()
                            ?: BigDecimal(AppRepository.DEFAULT_GOLD_VALUATION_PERCENT)
                    } else {
                        configuredSilverPercent?.toBigDecimalOrNull()
                            ?: BigDecimal(AppRepository.DEFAULT_SILVER_VALUATION_PERCENT)
                    }
                    val automaticValuation = automaticValuationSetting != "false"
                    val valuation = if (
                        automaticValuation && configuredRate != null && net > 0.0
                    ) {
                        runCatching {
                            com.shreejewellers.app.util.JewelleryValuationCalculator.calculate(
                                metalType = draft.metalType,
                                netWeightGrams = BigDecimal.valueOf(net),
                                purity = draft.purity.toInt(),
                                ratePerGram = configuredRate,
                                maximumValuationPercent = valuationPercent,
                                manualAdjustment = draft.manualAdjustment.toBigDecimalOrNull()
                                    ?: BigDecimal.ZERO,
                            )
                        }.getOrNull()
                    } else null
                    Text(
                        valuation?.let { "Calculated ₹${it.calculatedValue} · Accepted ₹${it.acceptedValue}" }
                            ?: "Valuation required: configure a rate or enter an accepted value.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (valuation != null) {
                        OutlinedTextField(
                            value = draft.manualAdjustment,
                            onValueChange = { value ->
                                jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item ->
                                    if (i == index) item.copy(manualAdjustment = value) else item
                                }
                            },
                            label = { Text("Manual adjustment (+/- ₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                        )
                        if (draft.manualAdjustment.toBigDecimalOrNull()?.signum() != 0) {
                            OutlinedTextField(
                                value = draft.adjustmentReason,
                                onValueChange = { value ->
                                    jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item ->
                                        if (i == index) item.copy(adjustmentReason = value) else item
                                    }
                                },
                                label = { Text("Adjustment reason *") },
                                singleLine = true,
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = draft.manualAcceptedValue,
                            onValueChange = { value ->
                                jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item ->
                                    if (i == index) item.copy(manualAcceptedValue = value) else item
                                }
                            },
                            label = { Text("Manual accepted value (₹) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                        )
                    }
                    if (jewelleryDrafts.size > 1) {
                        TextButton(onClick = {
                            jewelleryDrafts = jewelleryDrafts.filterIndexed { i, _ -> i != index }
                        }) { Text("Remove item") }
                    }
                }
                OutlinedButton(
                    onClick = { jewelleryDrafts = jewelleryDrafts + JewelleryDraft() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add another jewellery item") }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (saving) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val customer = selectedCustomer
                    val principalValue = principal.toDoubleOrNull()
                    val rateValue = annualRate.toDoubleOrNull()
                    val days = durationDays.toIntOrNull()
                    if (customer == null || principalValue == null || rateValue == null || days == null) {
                        error = "Complete all required fields with valid numbers."
                        return@TextButton
                    }
                    val automaticValuation = automaticValuationSetting != "false"
                    val latestGoldRate = goldRates.firstOrNull { it.purity == 24 }?.ratePerGram
                    val items = jewelleryDrafts.mapIndexedNotNull { _, draft ->
                        val pieces = draft.pieces.toIntOrNull()
                        val gross = draft.grossWeight.toDoubleOrNull()
                        val stones = draft.stoneWeight.toDoubleOrNull()
                        val deductions = draft.deductions.toDoubleOrNull()
                        val itemPurity = draft.purity.toIntOrNull()
                        val purityRange = if (draft.metalType == "GOLD") 1..24 else 1..1000
                        val net = if (gross != null && stones != null && deductions != null) {
                            gross - stones - deductions
                        } else null
                        if (draft.description.isBlank() || pieces == null || gross == null ||
                            stones == null || deductions == null || itemPurity == null ||
                            net == null || net <= 0.0 || itemPurity !in purityRange
                        ) {
                            null
                        } else {
                            val configuredRate = if (draft.metalType == "GOLD") {
                                configuredGoldRate?.toBigDecimalOrNull()
                                    ?.takeIf { it.signum() > 0 }
                                    ?: latestGoldRate?.let { BigDecimal.valueOf(it) }
                            } else {
                                configuredSilverRate?.toBigDecimalOrNull()
                                    ?.takeIf { it.signum() > 0 }
                            }
                            val valuationPercent = if (draft.metalType == "GOLD") {
                                configuredGoldPercent?.toBigDecimalOrNull()
                                    ?: BigDecimal(AppRepository.DEFAULT_GOLD_VALUATION_PERCENT)
                            } else {
                                configuredSilverPercent?.toBigDecimalOrNull()
                                    ?: BigDecimal(AppRepository.DEFAULT_SILVER_VALUATION_PERCENT)
                            }
                            val adjustment = draft.manualAdjustment.toBigDecimalOrNull()
                                ?: return@mapIndexedNotNull null
                            if (adjustment.signum() != 0 && draft.adjustmentReason.isBlank()) {
                                return@mapIndexedNotNull null
                            }
                            val valuation = if (
                                automaticValuation && configuredRate != null
                            ) {
                                runCatching {
                                    com.shreejewellers.app.util.JewelleryValuationCalculator.calculate(
                                        metalType = draft.metalType,
                                        netWeightGrams = BigDecimal.valueOf(net),
                                        purity = itemPurity,
                                        ratePerGram = configuredRate,
                                        maximumValuationPercent = valuationPercent,
                                        manualAdjustment = adjustment,
                                    )
                                }.getOrNull()
                            } else null
                            val manualValuePaise = draft.manualAcceptedValue.toBigDecimalOrNull()
                                ?.takeIf { it.signum() > 0 }
                                ?.let {
                                    runCatching {
                                        it.setScale(2, java.math.RoundingMode.HALF_UP)
                                            .movePointRight(2).longValueExact()
                                    }.getOrNull()
                                }
                            val acceptedValuePaise =
                                valuation?.acceptedValuePaise ?: manualValuePaise
                            if (acceptedValuePaise == null || acceptedValuePaise <= 0L) {
                                return@mapIndexedNotNull null
                            }
                            JewelleryItemEntity(
                                loanId = 0,
                                category = draft.category.trim().ifBlank { "OTHER" },
                                description = draft.description.trim(),
                                pieces = pieces,
                                grossWeight = gross,
                                stoneWeight = stones,
                                otherDeductions = deductions,
                                netGoldWeight = net,
                                purity = itemPurity,
                                metalType = draft.metalType,
                                valuationRatePerGram = configuredRate?.toPlainString(),
                                valuationPercentage = valuationPercent.toPlainString(),
                                calculatedValuePaise = valuation?.calculatedValuePaise,
                                manualAdjustmentPaise = valuation?.manualAdjustmentPaise,
                                acceptedValuePaise = acceptedValuePaise,
                                valuationDateEpoch = System.currentTimeMillis(),
                                manualAdjustmentReason = when {
                                    valuation != null && adjustment.signum() != 0 ->
                                        draft.adjustmentReason.trim()
                                    valuation == null -> "Manual accepted valuation"
                                    else -> null
                                },
                            )
                        }
                    }
                    if (items.size != jewelleryDrafts.size) {
                        error = "Check each item: details, valid metal purity, valuation and any adjustment reason are required."
                        return@TextButton
                    }
                    val disbursement = System.currentTimeMillis()
                    val dueDate = LocalDate.now(ZoneOffset.UTC).plusDays(days.toLong())
                        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    val code = AppRepository.newLoanCode()
                    val loan = LoanEntity(
                        customerId = customer.customerId,
                        loanCode = code,
                        registrationDateEpoch = disbursement,
                        disbursementDateEpoch = disbursement,
                        principalAmount = principalValue,
                        interestRate = rateValue,
                        calculationMethod = FinancialCalculator.FIXED_30_DAY_MONTH,
                        frequency = "FIXED_30_DAY_MONTH",
                        durationDays = days,
                        maturityDateEpoch = dueDate,
                        status = "PENDING_APPROVAL",
                    )
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            val itemAttachments = withContext(Dispatchers.IO) {
                                jewelleryDrafts.mapIndexed { index, draft ->
                                    val photo = draft.photoUri ?: return@mapIndexed emptyList()
                                    val mimeType = context.contentResolver.getType(photo) ?: "image/jpeg"
                                    listOf(
                                        LoanItemAttachmentDraft(
                                            displayName = "Pledged item ${index + 1} photo",
                                            mimeType = mimeType,
                                            content = readAttachment(context, photo),
                                        )
                                    )
                                }
                            }
                            repository.createLoan(loan, items, itemAttachments)
                            onSaved()
                        } catch (e: Exception) {
                            error = e.message ?: "Loan could not be saved."
                            saving = false
                        }
                    }
                },
            ) { Text("Create loan") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )

    if (showInlineCustomer) {
        NewLoanCustomerDialog(
            repository = repository,
            onDismiss = { showInlineCustomer = false },
            onSaved = { customer ->
                selectedCustomer = customer
                showInlineCustomer = false
            },
        )
    }

    if (showCustomerDocuments) {
        selectedCustomer?.let { customer ->
            RecordAttachmentsDialog(
                title = "${customer.fullName} · photos and documents",
                customerId = customer.customerId,
                repository = repository,
                onDismiss = { showCustomerDocuments = false },
            )
        }
    }
}

@Composable
private fun GoldRateDialog(
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    var purity by remember { mutableStateOf("24") }
    var rate by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now(ZoneOffset.UTC).toString()) }
    var source by remember { mutableStateOf("Manual entry") }
    var remarks by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Add historical gold rate") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    purity,
                    { purity = it.filter(Char::isDigit).take(2) },
                    label = { Text("Purity (K) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                OutlinedTextField(
                    rate,
                    { rate = it },
                    label = { Text("Rate per gram (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedTextField(
                    date,
                    { date = it },
                    label = { Text("Rate date (YYYY-MM-DD) *") },
                    singleLine = true,
                )
                OutlinedTextField(source, { source = it }, label = { Text("Source") }, singleLine = true)
                OutlinedTextField(remarks, { remarks = it }, label = { Text("Remarks") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (saving) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                val purityValue = purity.toIntOrNull()
                val rateValue = rate.toDoubleOrNull()
                val rateDate = runCatching { LocalDate.parse(date) }.getOrNull()
                if (purityValue == null || rateValue == null || rateDate == null) {
                    error = "Enter a valid purity, rate and ISO date (YYYY-MM-DD)."
                    return@TextButton
                }
                saving = true
                error = null
                scope.launch {
                    try {
                        val epoch = rateDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                        repository.addGoldRate(
                            GoldRateEntity(
                                dateEpoch = epoch,
                                purity = purityValue,
                                ratePerGram = rateValue,
                                source = source.trim().ifBlank { null },
                                remarks = remarks.trim().ifBlank { null },
                                updatedAtEpoch = System.currentTimeMillis(),
                            )
                        )
                        onSaved()
                    } catch (e: Exception) {
                        error = e.message ?: "Gold rate could not be saved."
                        saving = false
                    }
                }
            }) { Text("Save rate") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RecordPaymentDialog(
    loanId: Long,
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("CASH") }
    var methodMenu by remember { mutableStateOf(false) }
    var remarks by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Record payment") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("The payment is applied to accrued interest first; any remainder reduces principal.")
                OutlinedTextField(
                    amount,
                    { amount = it },
                    label = { Text("Amount received (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedButton(onClick = { methodMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Method: ${method.replaceFirstChar(Char::uppercase)}")
                }
                DropdownMenu(expanded = methodMenu, onDismissRequest = { methodMenu = false }) {
                    listOf("CASH", "UPI", "BANK_TRANSFER", "OTHER").forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.replace('_', ' ')) },
                            onClick = {
                                method = option
                                methodMenu = false
                            },
                        )
                    }
                }
                OutlinedTextField(remarks, { remarks = it }, label = { Text("Remarks") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (saving) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val paymentAmount = amount.toBigDecimalOrNull()
                    if (paymentAmount == null) {
                        error = "Enter a valid payment amount."
                        return@TextButton
                    }
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            repository.recordAllocatedPayment(loanId, paymentAmount, method, remarks)
                            onSaved()
                        } catch (e: Exception) {
                            error = e.message ?: "Payment could not be saved."
                            saving = false
                        }
                    }
                },
            ) { Text("Save payment") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SettleLoanDialog(
    loanId: Long,
    loanCode: String,
    balance: com.shreejewellers.app.util.LoanBalance,
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    var method by remember { mutableStateOf("CASH") }
    var methodMenu by remember { mutableStateOf(false) }
    var remarks by remember { mutableStateOf("") }
    var jewelleryReleaseConfirmed by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val total = balance.totalExposure

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Settle $loanCode") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Principal due: ₹${balance.principalOutstanding}")
                Text("Interest due: ₹${balance.unpaidInterest}")
                Text("Total settlement: ₹$total", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(onClick = { methodMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Method: ${method.replace('_', ' ')}")
                }
                DropdownMenu(expanded = methodMenu, onDismissRequest = { methodMenu = false }) {
                    listOf("CASH", "UPI", "BANK_TRANSFER", "OTHER").forEach { option ->
                        DropdownMenuItem(text = { Text(option.replace('_', ' ')) }, onClick = {
                            method = option
                            methodMenu = false
                        })
                    }
                }
                OutlinedTextField(remarks, { remarks = it }, label = { Text("Remarks") })
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(
                        checked = jewelleryReleaseConfirmed,
                        onCheckedChange = { jewelleryReleaseConfirmed = it },
                    )
                    Text("I confirm the pledged jewellery has been released.")
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (saving) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(enabled = !saving && jewelleryReleaseConfirmed, onClick = {
                saving = true
                scope.launch {
                    try {
                        repository.settleLoan(
                            loanId,
                            method,
                            remarks,
                            jewelleryReleaseConfirmed,
                        )
                        onSaved()
                    } catch (e: Exception) {
                        error = e.message ?: "Loan settlement failed."
                        saving = false
                    }
                }
            }) { Text("Record full settlement") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun DisbursementDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var method by remember { mutableStateOf("CASH") }
    var methodMenu by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirm disbursement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This activates the loan and records the disbursement in its ledger.")
                OutlinedButton(onClick = { methodMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Method: ${method.replace('_', ' ')}")
                }
                DropdownMenu(expanded = methodMenu, onDismissRequest = { methodMenu = false }) {
                    listOf("CASH", "UPI", "BANK_TRANSFER", "OTHER").forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.replace('_', ' ')) },
                            onClick = {
                                method = option
                                methodMenu = false
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(method) }) { Text("Confirm disbursement") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ReversePaymentDialog(
    transaction: com.shreejewellers.app.data.entity.LoanTransactionEntity,
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Reverse payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This creates a new ledger entry; the original payment will remain in history.")
                Text("Amount: ₹${transaction.amountDecimal} · Receipt ${transaction.receiptNumber}")
                OutlinedTextField(reason, { reason = it }, label = { Text("Correction reason *") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                if (reason.isBlank()) {
                    error = "A correction reason is mandatory."
                    return@TextButton
                }
                saving = true
                scope.launch {
                    try {
                        repository.reversePayment(transaction.transactionId, reason)
                        onSaved()
                    } catch (e: Exception) {
                        error = e.message ?: "Payment reversal failed."
                        saving = false
                    }
                }
            }) { Text("Confirm reversal") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun money(amount: Double): String = "%.2f".format(java.util.Locale.US, amount)

private fun receiptFileName(receiptNumber: String): String {
    val safeReceiptNumber = receiptNumber.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    return "receipt-$safeReceiptNumber.pdf"
}
