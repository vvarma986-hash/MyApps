package com.shreejewellers.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.shreejewellers.app.data.repository.AppRepository
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun DailyRateConfirmationDialog(
    repository: AppRepository,
    savedGoldRate: String,
    savedSilverRate: String,
    onConfirmed: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val today = LocalDate.now(ZoneId.systemDefault())
    var gold by remember(today) { mutableStateOf(savedGoldRate) }
    var silver by remember(today) { mutableStateOf(savedSilverRate) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(savedGoldRate, savedSilverRate) {
        gold = savedGoldRate
        silver = savedSilverRate
    }

    AlertDialog(
        onDismissRequest = {},
        title = { Text("CONFIRM TODAY'S RATES") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Today's Date: $today")
                Text("Last confirmed gold: ₹$savedGoldRate per gram")
                Text("Last confirmed silver: ₹$savedSilverRate per gram")
                OutlinedTextField(
                    value = gold,
                    onValueChange = { gold = it.filter { char -> char.isDigit() || char == '.' } },
                    label = { Text("Pure gold rate per gram (₹)") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = silver,
                    onValueChange = { silver = it.filter { char -> char.isDigit() || char == '.' } },
                    label = { Text("Pure silver rate per gram (₹)") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (saving) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            repository.confirmTodayRates(gold, silver)
                            onConfirmed()
                        } catch (failure: Exception) {
                            error = failure.message ?: "Today's rates could not be saved."
                        } finally {
                            saving = false
                        }
                    }
                },
            ) { Text("Confirm today's rates") }
        },
    )
}
