package com.shreejewellers.app.ui.screens.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shreejewellers.app.data.repository.AppRepository

@Composable
fun ReportsScreen() {
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val customers = repository.observeCustomerCount().collectAsState(initial = 0).value
    val loans = repository.observeLoanCount().collectAsState(initial = 0).value
    val transactions = repository.observeTransactionCount().collectAsState(initial = 0).value

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Ledger overview", style = MaterialTheme.typography.headlineMedium) }
        item { ReportCard("Active customer records", customers.toString()) }
        item { ReportCard("Active loans", loans.toString()) }
        item { ReportCard("Immutable ledger entries", transactions.toString()) }
        item {
            Text(
                "PDF/CSV exports, financial reconciliation, interest reports, and date-filtered reports are not implemented in this build. Do not rely on this screen for accounting or statutory reporting.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun ReportCard(title: String, value: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}
