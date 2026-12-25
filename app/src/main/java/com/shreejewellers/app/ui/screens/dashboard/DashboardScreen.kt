package com.shreejewellers.app.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shreejewellers.app.data.repository.AppRepository
import com.shreejewellers.app.ui.theme.LocalBusinessName
import com.shreejewellers.app.util.LoanBalance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

private data class BusinessOverview(
    val principalOutstanding: BigDecimal = BigDecimal.ZERO,
    val unpaidInterest: BigDecimal = BigDecimal.ZERO,
    val activeLoans: Int = 0,
    val overdueLoans: Int = 0,
    val redAlertLoans: Int = 0,
    val dueToday: Int = 0,
    val todayCollections: BigDecimal = BigDecimal.ZERO,
    val activeExposure: BigDecimal = BigDecimal.ZERO,
)

private data class HomeFeature(
    val title: String,
    val description: String,
    val action: () -> Unit,
)

@Composable
fun DashboardScreen(
    onRegisterLoan: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenLoans: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenDue: () -> Unit,
    onOpenRedAlerts: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenReceipts: () -> Unit,
    onOpenJewellery: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val businessName = LocalBusinessName.current
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val loans by repository.observeLoans().collectAsState(initial = emptyList())
    val transactionCount by repository.observeTransactionCount().collectAsState(initial = 0)
    val jewelleryItemCount by repository.observeJewelleryItemCount().collectAsState(initial = 0)
    val redThreshold by repository.observeAppSetting(AppRepository.SETTING_RED_ALERT_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_RED_ALERT_PERCENT)
    var overview by remember { mutableStateOf(BusinessOverview()) }
    var overviewError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(loans, transactionCount, jewelleryItemCount, redThreshold) {
        try {
            overview = withContext(Dispatchers.IO) {
                val active = loans.filter { it.loan.status == "ACTIVE" && !it.loan.isArchived }
                val balances: List<LoanBalance> =
                    active.map { repository.getBalance(it.loan.loanId) }
                val today = LocalDate.now(ZoneOffset.UTC)
                val todayStart = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                val tomorrowStart = today.plusDays(1).atStartOfDay(ZoneOffset.UTC)
                    .toInstant().toEpochMilli()
                val todayRows = repository.getLedgerReportRows(todayStart, tomorrowStart)
                val collected = todayRows.fold(BigDecimal.ZERO) { total, row ->
                    val isCollection = row.type == "INTEREST_PAYMENT" || row.type == "PRINCIPAL_PAYMENT"
                    val isCollectionReversal = row.type == "REVERSAL" &&
                        (row.reversalTargetType == "INTEREST_PAYMENT" ||
                            row.reversalTargetType == "PRINCIPAL_PAYMENT")
                    when {
                        isCollection -> total.add(row.amountDecimal)
                        isCollectionReversal -> total.subtract(row.amountDecimal)
                        else -> total
                    }
                }.max(BigDecimal.ZERO).setScale(2, java.math.RoundingMode.HALF_UP)
                val redLimit = redThreshold?.toDoubleOrNull()
                    ?: AppRepository.DEFAULT_RED_ALERT_PERCENT.toDouble()
                val redAlerts = active.zip(balances).count { (row, balance) ->
                    val items = repository.getJewelleryItems(row.loan.loanId)
                    val collateralPaise = items.mapNotNull { it.acceptedValuePaise }
                        .takeIf { items.isNotEmpty() && it.size == items.size }
                        ?.sum() ?: 0L
                    collateralPaise > 0L && balance.totalExposure
                        .multiply(BigDecimal("100"))
                        .divide(BigDecimal.valueOf(collateralPaise, 2), 2, java.math.RoundingMode.HALF_UP)
                        .toDouble() >= redLimit
                }
                val overdue = active.count { row ->
                    Instant.ofEpochMilli(row.loan.maturityDateEpoch).atZone(ZoneOffset.UTC)
                        .toLocalDate().isBefore(today)
                }
                val dueToday = active.count { row ->
                    Instant.ofEpochMilli(row.loan.maturityDateEpoch).atZone(ZoneOffset.UTC)
                        .toLocalDate() == today
                }
                BusinessOverview(
                    principalOutstanding = balances.fold(BigDecimal.ZERO) { total, balance ->
                        total.add(balance.principalOutstanding)
                    }.setScale(2, java.math.RoundingMode.HALF_UP),
                    unpaidInterest = balances.fold(BigDecimal.ZERO) { total, balance ->
                        total.add(balance.unpaidInterest)
                    }.setScale(2, java.math.RoundingMode.HALF_UP),
                    activeLoans = active.size,
                    overdueLoans = overdue,
                    redAlertLoans = redAlerts,
                    dueToday = dueToday,
                    todayCollections = collected,
                    activeExposure = balances.fold(BigDecimal.ZERO) { total, balance ->
                        total.add(balance.totalExposure)
                    }.setScale(2, java.math.RoundingMode.HALF_UP),
                )
            }
            overviewError = null
        } catch (failure: Exception) {
            overviewError = failure.message ?: "Business overview could not be calculated."
        }
    }

    val features = listOf(
        HomeFeature("Customers & loan history", "Find customers and their cases", onOpenCustomers),
        HomeFeature("Loan cases", "Search and manage all cases", onOpenLoans),
        HomeFeature("Payments & settlement", "Collect, correct, or settle", onOpenPayments),
        HomeFeature("Due & reminders", "Maturity and risk monitoring", onOpenDue),
        HomeFeature("Reports", "Ledger and financial summaries", onOpenReports),
        HomeFeature("Receipts", "Open loan and payment receipts", onOpenReceipts),
        HomeFeature("Jewellery & valuation", "Pledged items and valuations", onOpenJewellery),
        HomeFeature("Data backup & restore", "Manage encrypted backups", onOpenBackup),
        HomeFeature("Settings", "Branding and app configuration", onOpenSettings),
    )

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(businessName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text("Business overview", style = MaterialTheme.typography.headlineMedium)
                Text("Customers, loans, collections, and collateral at a glance.")
                Button(onClick = onRegisterLoan, modifier = Modifier.fillMaxWidth()) {
                    Text("Register new loan")
                }
                Text("Main options", style = MaterialTheme.typography.titleLarge)
            }
        }
        items(features) { feature ->
            FeatureCard(feature)
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                "Business overview",
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.titleLarge,
            )
        }
        item { MetricCard("Outstanding principal", formatRupees(overview.principalOutstanding), onOpenLoans) }
        item { MetricCard("Unpaid interest", formatRupees(overview.unpaidInterest), onOpenLoans) }
        item { MetricCard("Active loans", overview.activeLoans.toString(), onOpenLoans) }
        item { MetricCard("Overdue loans", overview.overdueLoans.toString(), onOpenDue) }
        item { MetricCard("Red alert loans", overview.redAlertLoans.toString(), onOpenRedAlerts) }
        item { MetricCard("Maturing today", overview.dueToday.toString(), onOpenDue) }
        item { MetricCard("Today's collections", formatRupees(overview.todayCollections), onOpenReceipts) }
        item { MetricCard("Total active exposure", formatRupees(overview.activeExposure), onOpenLoans) }
        overviewError?.let { message ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(message, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun FeatureCard(feature: HomeFeature) {
    Card(
        onClick = feature.action,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(feature.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(feature.description, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, action: () -> Unit) {
    Card(
        onClick = action,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun formatRupees(value: BigDecimal): String =
    NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(value)
