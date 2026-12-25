package com.shreejewellers.app.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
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

@Composable
fun DashboardScreen(
    onOpenCustomers: () -> Unit,
    onOpenLoans: () -> Unit,
    onOpenReports: () -> Unit,
) {
    val businessName = LocalBusinessName.current
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val customerCount = repository.observeCustomerCount().collectAsState(initial = 0).value
    val loans by repository.observeLoans().collectAsState(initial = emptyList())
    val activeLoans = loans.filter { it.loan.status == "ACTIVE" && !it.loan.isArchived }
    var balances by remember { mutableStateOf<List<LoanBalance>>(emptyList()) }
    var balanceError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activeLoans) {
        try {
            balances = withContext(Dispatchers.IO) {
                activeLoans.map { repository.getBalance(it.loan.loanId) }
            }
            balanceError = null
        } catch (failure: Exception) {
            balanceError = failure.message ?: "Loan balances could not be calculated."
        }
    }

    val principalOutstanding = balances.fold(BigDecimal.ZERO) { total, balance ->
        total.add(balance.principalOutstanding)
    }
    val interestDue = balances.fold(BigDecimal.ZERO) { total, balance ->
        total.add(balance.unpaidInterest)
    }
    val today = LocalDate.now(ZoneOffset.UTC)
    val dueSoon = activeLoans.count { row ->
        val dueDate = Instant.ofEpochMilli(row.loan.maturityDateEpoch).atZone(ZoneOffset.UTC).toLocalDate()
        !dueDate.isBefore(today) && !dueDate.isAfter(today.plusDays(7))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(businessName.uppercase(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("Business overview", style = MaterialTheme.typography.headlineMedium)
                Text("Loan portfolio and customer activity", style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricCard("Customers", customerCount.toString(), Modifier.weight(1f))
                MetricCard("Active loans", activeLoans.size.toString(), Modifier.weight(1f))
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricCard("Principal outstanding", formatRupees(principalOutstanding), Modifier.weight(1f))
                MetricCard("Interest due", formatRupees(interestDue), Modifier.weight(1f))
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Upcoming maturities", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "$dueSoon active loan${if (dueSoon == 1) "" else "s"} due in the next 7 days",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    TextButton(onClick = onOpenLoans) { Text("Review loans") }
                }
            }
        }
        balanceError?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
        item {
            Text("Quick actions", style = MaterialTheme.typography.titleLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onOpenLoans, modifier = Modifier.weight(1f)) { Text("+ New loan") }
                Button(onClick = onOpenCustomers, modifier = Modifier.weight(1f)) { Text("Customers") }
            }
            TextButton(onClick = onOpenReports) { Text("Open ledger reports") }
        }
        item {
            Text(
                "Figures are an operational overview, not an accounting or statutory report. Verify balances before business use.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

private fun formatRupees(value: BigDecimal): String =
    NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(value)
