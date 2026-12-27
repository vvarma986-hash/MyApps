package com.shreejewellers.app.ui.screens.settings

import android.Manifest
import android.net.Uri
import android.os.Build
import android.content.pm.PackageManager
import androidx.biometric.BiometricManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.shreejewellers.app.backup.BackupManager
import com.shreejewellers.app.data.repository.AppRepository
import com.shreejewellers.app.data.entity.AuditLogEntity
import com.shreejewellers.app.security.SecurityManager
import com.shreejewellers.app.ui.theme.AppColorPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { AppRepository(context) }
    val savedBusinessName by repository.observeAppSetting(AppRepository.SETTING_BUSINESS_NAME)
        .collectAsState(initial = AppRepository.DEFAULT_BUSINESS_NAME)
    val savedPalette by repository.observeAppSetting(AppRepository.SETTING_COLOR_PALETTE)
        .collectAsState(initial = AppColorPalette.EMERALD.key)
    val savedThemeMode by repository.observeAppSetting(AppRepository.SETTING_THEME_MODE)
        .collectAsState(initial = "SYSTEM")
    val savedCustomPrimary by repository.observeAppSetting(AppRepository.SETTING_CUSTOM_PRIMARY)
        .collectAsState(initial = "#145C45")
    val savedCustomSecondary by repository.observeAppSetting(AppRepository.SETTING_CUSTOM_SECONDARY)
        .collectAsState(initial = "#D7AD55")
    val savedCustomAccent by repository.observeAppSetting(AppRepository.SETTING_CUSTOM_ACCENT)
        .collectAsState(initial = "#F2DFAF")
    val savedCustomBackground by repository.observeAppSetting(AppRepository.SETTING_CUSTOM_BACKGROUND)
        .collectAsState(initial = "#F3F6F3")
    val savedCustomCard by repository.observeAppSetting(AppRepository.SETTING_CUSTOM_CARD)
        .collectAsState(initial = "#FFFFFF")
    val savedCustomText by repository.observeAppSetting(AppRepository.SETTING_CUSTOM_TEXT)
        .collectAsState(initial = "#17231F")
    val savedSmsTemplate by repository.observeAppSetting(AppRepository.SETTING_SMS_TEMPLATE)
        .collectAsState(initial = AppRepository.DEFAULT_SMS_TEMPLATE)
    val savedWhatsAppTemplate by repository.observeAppSetting(AppRepository.SETTING_WHATSAPP_TEMPLATE)
        .collectAsState(initial = AppRepository.DEFAULT_WHATSAPP_TEMPLATE)
    val savedMonthlyInterestRate by repository.observeAppSetting(AppRepository.SETTING_DEFAULT_MONTHLY_RATE)
        .collectAsState(initial = AppRepository.DEFAULT_MONTHLY_INTEREST_RATE)
    val savedGoldRate by repository.observeAppSetting(AppRepository.SETTING_GOLD_RATE_PER_GRAM)
        .collectAsState(initial = "0")
    val savedSilverRate by repository.observeAppSetting(AppRepository.SETTING_SILVER_RATE_PER_GRAM)
        .collectAsState(initial = "0")
    val savedGoldPercent by repository.observeAppSetting(AppRepository.SETTING_GOLD_VALUATION_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_GOLD_VALUATION_PERCENT)
    val savedSilverPercent by repository.observeAppSetting(AppRepository.SETTING_SILVER_VALUATION_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_SILVER_VALUATION_PERCENT)
    val savedRedAlertPercent by repository.observeAppSetting(AppRepository.SETTING_RED_ALERT_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_RED_ALERT_PERCENT)
    val savedYellowAlertPercent by repository.observeAppSetting(AppRepository.SETTING_YELLOW_ALERT_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_YELLOW_ALERT_PERCENT)
    val savedCriticalAlertPercent by repository.observeAppSetting(AppRepository.SETTING_CRITICAL_ALERT_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_CRITICAL_ALERT_PERCENT)
    val savedRequireDailyConfirmation by repository.observeAppSetting(
        AppRepository.SETTING_REQUIRE_DAILY_RATE_CONFIRMATION,
    ).collectAsState(initial = AppRepository.DEFAULT_REQUIRE_DAILY_RATE_CONFIRMATION)
    val savedAutomaticSms by repository.observeAppSetting(AppRepository.SETTING_AUTOMATIC_SMS_ENABLED)
        .collectAsState(initial = AppRepository.DEFAULT_AUTOMATIC_SMS_ENABLED)
    val savedRiskNotifications by repository.observeAppSetting(
        AppRepository.SETTING_LOCAL_RISK_NOTIFICATIONS_ENABLED,
    ).collectAsState(initial = AppRepository.DEFAULT_LOCAL_RISK_NOTIFICATIONS_ENABLED)
    val savedReminderFrequency by repository.observeAppSetting(AppRepository.SETTING_REMINDER_FREQUENCY)
        .collectAsState(initial = AppRepository.DEFAULT_REMINDER_FREQUENCY)
    val lastConfirmedRateDate by repository.observeAppSetting(AppRepository.SETTING_LAST_CONFIRMED_LOCAL_DATE)
        .collectAsState(initial = null)
    var businessName by remember { mutableStateOf(AppRepository.DEFAULT_BUSINESS_NAME) }
    var smsTemplate by remember { mutableStateOf(AppRepository.DEFAULT_SMS_TEMPLATE) }
    var whatsAppTemplate by remember { mutableStateOf(AppRepository.DEFAULT_WHATSAPP_TEMPLATE) }
    var monthlyInterestRate by remember { mutableStateOf(AppRepository.DEFAULT_MONTHLY_INTEREST_RATE) }
    var customPrimary by remember { mutableStateOf("#145C45") }
    var customSecondary by remember { mutableStateOf("#D7AD55") }
    var customAccent by remember { mutableStateOf("#F2DFAF") }
    var customBackground by remember { mutableStateOf("#F3F6F3") }
    var customCard by remember { mutableStateOf("#FFFFFF") }
    var customText by remember { mutableStateOf("#17231F") }
    var goldRate by remember { mutableStateOf("0") }
    var silverRate by remember { mutableStateOf("0") }
    var goldValuationPercent by remember { mutableStateOf(AppRepository.DEFAULT_GOLD_VALUATION_PERCENT) }
    var silverValuationPercent by remember { mutableStateOf(AppRepository.DEFAULT_SILVER_VALUATION_PERCENT) }
    var redAlertPercent by remember { mutableStateOf(AppRepository.DEFAULT_RED_ALERT_PERCENT) }
    var yellowAlertPercent by remember { mutableStateOf(AppRepository.DEFAULT_YELLOW_ALERT_PERCENT) }
    var criticalAlertPercent by remember { mutableStateOf(AppRepository.DEFAULT_CRITICAL_ALERT_PERCENT) }
    var requireDailyConfirmation by remember { mutableStateOf(true) }
    var automaticSmsEnabled by remember { mutableStateOf(false) }
    var riskNotificationsEnabled by remember { mutableStateOf(true) }
    var reminderFrequency by remember { mutableStateOf(AppRepository.DEFAULT_REMINDER_FREQUENCY) }
    var rateHistory by remember { mutableStateOf(emptyList<AuditLogEntity>()) }
    var showDailyRateDialog by remember { mutableStateOf(false) }
    LaunchedEffect(savedBusinessName) {
        businessName = savedBusinessName ?: AppRepository.DEFAULT_BUSINESS_NAME
    }
    LaunchedEffect(savedSmsTemplate) {
        smsTemplate = savedSmsTemplate ?: AppRepository.DEFAULT_SMS_TEMPLATE
    }
    LaunchedEffect(savedWhatsAppTemplate) {
        whatsAppTemplate = savedWhatsAppTemplate ?: AppRepository.DEFAULT_WHATSAPP_TEMPLATE
    }
    LaunchedEffect(savedMonthlyInterestRate) {
        monthlyInterestRate = savedMonthlyInterestRate ?: AppRepository.DEFAULT_MONTHLY_INTEREST_RATE
    }
    LaunchedEffect(savedCustomPrimary) { customPrimary = savedCustomPrimary ?: "#145C45" }
    LaunchedEffect(savedCustomSecondary) { customSecondary = savedCustomSecondary ?: "#D7AD55" }
    LaunchedEffect(savedCustomAccent) { customAccent = savedCustomAccent ?: "#F2DFAF" }
    LaunchedEffect(savedCustomBackground) { customBackground = savedCustomBackground ?: "#F3F6F3" }
    LaunchedEffect(savedCustomCard) { customCard = savedCustomCard ?: "#FFFFFF" }
    LaunchedEffect(savedCustomText) { customText = savedCustomText ?: "#17231F" }
    LaunchedEffect(savedGoldRate) { goldRate = savedGoldRate ?: "0" }
    LaunchedEffect(savedSilverRate) { silverRate = savedSilverRate ?: "0" }
    LaunchedEffect(savedGoldPercent) {
        goldValuationPercent = savedGoldPercent ?: AppRepository.DEFAULT_GOLD_VALUATION_PERCENT
    }
    LaunchedEffect(savedSilverPercent) {
        silverValuationPercent = savedSilverPercent ?: AppRepository.DEFAULT_SILVER_VALUATION_PERCENT
    }
    LaunchedEffect(savedRedAlertPercent) {
        redAlertPercent = savedRedAlertPercent ?: AppRepository.DEFAULT_RED_ALERT_PERCENT
    }
    LaunchedEffect(savedYellowAlertPercent) {
        yellowAlertPercent = savedYellowAlertPercent ?: AppRepository.DEFAULT_YELLOW_ALERT_PERCENT
    }
    LaunchedEffect(savedCriticalAlertPercent) {
        criticalAlertPercent = savedCriticalAlertPercent ?: AppRepository.DEFAULT_CRITICAL_ALERT_PERCENT
    }
    LaunchedEffect(savedRequireDailyConfirmation) {
        requireDailyConfirmation = savedRequireDailyConfirmation != "false"
    }
    LaunchedEffect(savedAutomaticSms) { automaticSmsEnabled = savedAutomaticSms == "true" }
    LaunchedEffect(savedRiskNotifications) {
        riskNotificationsEnabled = savedRiskNotifications != "false"
    }
    LaunchedEffect(savedReminderFrequency) {
        reminderFrequency = savedReminderFrequency ?: AppRepository.DEFAULT_REMINDER_FREQUENCY
    }
    LaunchedEffect(Unit) {
        rateHistory = withContext(Dispatchers.IO) { repository.rateConfirmationHistory() }
    }
    var showBackupPasswordDialog by remember { mutableStateOf(false) }
    var showRestoreConfirmation by remember { mutableStateOf(false) }
    var pendingPassword by remember { mutableStateOf<CharArray?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var backupMode by remember { mutableStateOf(BackupMode.CREATE) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var biometricEnabled by remember { mutableStateOf(SecurityManager.biometricUnlockEnabled(context)) }
    var showPinChange by remember { mutableStateOf(false) }
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var pinBusy by remember { mutableStateOf(false) }
    var notificationsGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val biometricAvailable = remember(context) {
        BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsGranted = granted
        status = if (granted) "Loan reminders are enabled." else "Notifications are disabled; reminders cannot appear."
    }

    val createBackup = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val password = pendingPassword
        pendingPassword = null
        if (uri != null && password != null) {
            busy = true
            error = null
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { BackupManager(context).createBackup(uri, password) }
                    status = "Encrypted backup created. Store it separately from this phone."
                } catch (e: Exception) {
                    error = e.message ?: "Backup could not be created."
                } finally {
                    password.fill('\u0000')
                    busy = false
                }
            }
        } else {
            password?.fill('\u0000')
        }
    }

    val selectBackup = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null && pendingPassword != null) {
            pendingRestoreUri = uri
            showRestoreConfirmation = true
        } else {
            pendingPassword?.fill('\u0000')
            pendingPassword = null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Settings & data protection", style = MaterialTheme.typography.headlineMedium) }
        item {
            SettingCard(
                title = "Default loan interest",
                detail = "Default 3% per fixed 30-day month. First 30 days charge one full month; later interest accrues daily on remaining principal. Existing loans retain their stored method and rate.",
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = monthlyInterestRate,
                    onValueChange = { monthlyInterestRate = it.filter { char -> char.isDigit() || char == '.' } },
                    label = { Text("Default monthly rate (%)") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                Button(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            status = null
                            try {
                                repository.saveAppSetting(
                                    AppRepository.SETTING_DEFAULT_MONTHLY_RATE,
                                    monthlyInterestRate,
                                )
                                status = "Default monthly interest rate saved."
                            } catch (failure: Exception) {
                                error = failure.message ?: "Default monthly interest rate could not be saved."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save default interest rate") }
            }
        }
        item {
                SettingCard(
                    title = "GOLD, SILVER, LOAN & RISK SETTINGS",
                    detail = "One offline configuration for pure-metal rates, loan eligibility, daily confirmation, and risk thresholds.",
                )
        }
        item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = goldRate,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Current confirmed pure gold rate per gram (₹)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = silverRate,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Current confirmed pure silver rate per gram (₹)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = goldValuationPercent,
                        onValueChange = { goldValuationPercent = it.filter { char -> char.isDigit() || char == '.' } },
                        label = { Text("Gold loan eligibility (%)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = silverValuationPercent,
                        onValueChange = { silverValuationPercent = it.filter { char -> char.isDigit() || char == '.' } },
                        label = { Text("Silver loan eligibility (%)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = yellowAlertPercent,
                        onValueChange = { yellowAlertPercent = it.filter { char -> char.isDigit() || char == '.' } },
                        label = { Text("Early-warning exposure (%)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = redAlertPercent,
                        onValueChange = { redAlertPercent = it.filter { char -> char.isDigit() || char == '.' } },
                        label = { Text("High-risk exposure (%)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = criticalAlertPercent,
                        onValueChange = { criticalAlertPercent = it.filter { char -> char.isDigit() || char == '.' } },
                        label = { Text("Critical exposure (%)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Require daily rate confirmation", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = requireDailyConfirmation,
                            onCheckedChange = { requireDailyConfirmation = it },
                        )
                    }
                    Text(
                        "Last confirmed local date: ${lastConfirmedRateDate ?: "Not confirmed"}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(
                        onClick = { showDailyRateDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Confirm or update today's rates") }
                    Text("Rate confirmation history", style = MaterialTheme.typography.titleSmall)
                    if (rateHistory.isEmpty()) {
                        Text("No rate confirmations recorded yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        rateHistory.take(5).forEach { record ->
                            Text(
                                record.message,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    Text("Minimum first-month interest: one complete month (fixed 30-day method).")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Automatic SMS (not supported)", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = automaticSmsEnabled,
                            onCheckedChange = {},
                            enabled = false,
                        )
                    }
                    Text("Automatic sending remains disabled; SMS/WhatsApp messages are prepared for manual review and require recorded customer consent.")
                    Text("Pre-maturity notices remain scheduled 7 days and 1 day before, and on maturity.")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Local risk notifications", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = riskNotificationsEnabled,
                            onCheckedChange = { riskNotificationsEnabled = it },
                        )
                    }
                    Text("Overdue reminder frequency")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("DAILY", "WEEKLY").forEach { frequency ->
                            FilterChip(
                                selected = reminderFrequency == frequency,
                                onClick = { reminderFrequency = frequency },
                                label = { Text(frequency.lowercase().replaceFirstChar(Char::uppercase)) },
                            )
                        }
                    }
                    Button(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                status = null
                                try {
                                    repository.saveAppSettings(
                                        mapOf(
                                            AppRepository.SETTING_GOLD_VALUATION_PERCENT to goldValuationPercent,
                                            AppRepository.SETTING_SILVER_VALUATION_PERCENT to silverValuationPercent,
                                            AppRepository.SETTING_YELLOW_ALERT_PERCENT to yellowAlertPercent,
                                            AppRepository.SETTING_RED_ALERT_PERCENT to redAlertPercent,
                                            AppRepository.SETTING_CRITICAL_ALERT_PERCENT to criticalAlertPercent,
                                            AppRepository.SETTING_REQUIRE_DAILY_RATE_CONFIRMATION to
                                                requireDailyConfirmation.toString(),
                                            AppRepository.SETTING_AUTOMATIC_SMS_ENABLED to "false",
                                            AppRepository.SETTING_LOCAL_RISK_NOTIFICATIONS_ENABLED to
                                                riskNotificationsEnabled.toString(),
                                            AppRepository.SETTING_REMINDER_FREQUENCY to reminderFrequency,
                                        )
                                    )
                                    status = "Jewellery valuation settings saved."
                                } catch (failure: Exception) {
                                    error = failure.message ?: "Valuation settings could not be saved."
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Save valuation settings") }
                }
        }
        item {
            SettingCard(
                title = "Store identity",
                detail = "Choose the name shown in the app and reminder notifications.",
            )
        }
        item {
            OutlinedTextField(
                value = businessName,
                onValueChange = { businessName = it.take(80) },
                label = { Text("Business name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Button(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        status = null
                        try {
                            repository.saveAppSetting(AppRepository.SETTING_BUSINESS_NAME, businessName)
                            status = "Business name saved."
                        } catch (failure: Exception) {
                            error = failure.message ?: "Business name could not be saved."
                        } finally {
                            busy = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save business name") }
        }
        item {
            SettingCard(
                title = "App colors",
                detail = "Choose a preset, appearance mode, or configure a custom six-color palette.",
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Appearance mode", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark").forEach { (mode, label) ->
                        FilterChip(
                            selected = savedThemeMode == mode,
                            onClick = {
                                scope.launch {
                                    try {
                                        repository.saveAppSetting(AppRepository.SETTING_THEME_MODE, mode)
                                        status = "$label appearance selected."
                                        error = null
                                    } catch (failure: Exception) {
                                        error = failure.message ?: "Appearance mode could not be saved."
                                    }
                                }
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppColorPalette.values().forEach { palette ->
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                status = null
                                try {
                                    repository.saveAppSetting(
                                        AppRepository.SETTING_COLOR_PALETTE,
                                        palette.key,
                                    )
                                    status = "${palette.title} theme applied."
                                } catch (failure: Exception) {
                                    error = failure.message ?: "Color theme could not be saved."
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val selected = savedPalette == palette.key
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("●", color = palette.lightPrimary)
                            Text("${if (selected) "✓  " else ""}${palette.title}")
                        }
                    }
                }
            }
        }
        if (savedPalette == AppColorPalette.CUSTOM.key) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Custom palette (hex colors)", style = MaterialTheme.typography.titleSmall)
                    listOf(
                        "Primary" to customPrimary,
                        "Secondary" to customSecondary,
                        "Accent" to customAccent,
                        "Background" to customBackground,
                        "Card" to customCard,
                        "Text" to customText,
                    ).forEach { (label, value) ->
                        OutlinedTextField(
                            value = value,
                            onValueChange = { updated ->
                                when (label) {
                                    "Primary" -> customPrimary = updated.take(7)
                                    "Secondary" -> customSecondary = updated.take(7)
                                    "Accent" -> customAccent = updated.take(7)
                                    "Background" -> customBackground = updated.take(7)
                                    "Card" -> customCard = updated.take(7)
                                    "Text" -> customText = updated.take(7)
                                }
                            },
                            label = { Text("$label color (#RRGGBB)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                    }
                    Text(
                        "Text color must remain readable on both the background and card colors.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                status = null
                                try {
                                    repository.saveAppSettings(
                                        mapOf(
                                            AppRepository.SETTING_CUSTOM_PRIMARY to customPrimary,
                                            AppRepository.SETTING_CUSTOM_SECONDARY to customSecondary,
                                            AppRepository.SETTING_CUSTOM_ACCENT to customAccent,
                                            AppRepository.SETTING_CUSTOM_BACKGROUND to customBackground,
                                            AppRepository.SETTING_CUSTOM_CARD to customCard,
                                            AppRepository.SETTING_CUSTOM_TEXT to customText,
                                        )
                                    )
                                    status = "Custom colors saved."
                                } catch (failure: Exception) {
                                    error = failure.message ?: "Custom colors could not be saved."
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Save custom colors") }
                }
            }
        }
        item {
            SettingCard(
                title = "Reminder message templates",
                detail = "Edit the default text used when preparing customer SMS and WhatsApp reminders. " +
                    "Messages open in the selected app for staff review and manual sending.",
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = smsTemplate,
                    onValueChange = { smsTemplate = it.take(1000) },
                    label = { Text("SMS reminder") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
                OutlinedTextField(
                    value = whatsAppTemplate,
                    onValueChange = { whatsAppTemplate = it.take(1000) },
                    label = { Text("WhatsApp reminder") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
                Text(
                    "Available placeholders: {customerName}, {storeName}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Button(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            status = null
                            try {
                                repository.saveAppSetting(
                                    AppRepository.SETTING_SMS_TEMPLATE,
                                    smsTemplate,
                                )
                                repository.saveAppSetting(
                                    AppRepository.SETTING_WHATSAPP_TEMPLATE,
                                    whatsAppTemplate,
                                )
                                status = "Reminder message templates saved."
                            } catch (failure: Exception) {
                                error = failure.message ?: "Reminder templates could not be saved."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save reminder messages") }
            }
        }
        item {
            SettingCard(
                title = "Encrypted local database",
                detail = "Records are stored in app-private storage in an SQLCipher database. " +
                    "The database passphrase is protected by Android Keystore-backed encrypted preferences.",
            )
        }
        item {
            SettingCard(
                title = "Encrypted backup and restore",
                detail = "Create an AES-GCM encrypted backup and save it outside the app. " +
                    "Restoring replaces this device's current records after password and database integrity checks. " +
                    "Always keep a separate copy of the backup password.",
            )
        }
        item {
            Button(
                enabled = !busy,
                onClick = {
                    backupMode = BackupMode.CREATE
                    pendingPassword = null
                    error = null
                    status = null
                    showBackupPasswordDialog = true
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Create encrypted backup") }
        }
        item {
            Button(
                enabled = !busy,
                onClick = {
                    backupMode = BackupMode.RESTORE
                    pendingPassword = null
                    error = null
                    status = null
                    showBackupPasswordDialog = true
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Restore from encrypted backup") }
        }
        if (busy) item { CircularProgressIndicator() }
        error?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
        status?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.primary) }
        }
        item {
            SettingCard(
                title = "Screen privacy",
                detail = "Screenshots and Android recent-app previews are blocked.",
            )
        }
        item {
            SettingCard(
                title = "App lock",
                detail = "A six-digit PIN is required to open the app. It locks after five minutes without activity.",
            )
        }
        item {
            SettingCard(
                title = "Loan maturity reminders",
                detail = "Private device notifications are scheduled 7 days before, 1 day before, on the due date, " +
                    "and daily after maturity. They do not send SMS or WhatsApp messages.",
            )
        }
        item {
            Button(
                enabled = !busy && !notificationsGranted,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            ) {
                Text(if (notificationsGranted) "Loan reminders enabled" else "Allow loan reminder notifications")
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Biometric unlock", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (biometricAvailable) "Use an enrolled strong biometric as an optional unlock."
                        else "No supported strong biometric is enrolled on this device.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(
                    checked = biometricEnabled,
                    enabled = biometricAvailable,
                    onCheckedChange = { enabled ->
                        try {
                            SecurityManager.setBiometricUnlockEnabled(context, enabled)
                            biometricEnabled = enabled
                            error = null
                        } catch (failure: Exception) {
                            error = failure.message ?: "Biometric setting could not be changed."
                        }
                    },
                )
            }
        }
        item {
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    currentPin = ""
                    newPin = ""
                    confirmPin = ""
                    pinError = null
                    showPinChange = true
                },
            ) { Text("Change app PIN") }
        }
        item {
            SettingCard(
                title = "Still required before production use",
                detail = "Backup recovery and reminder delivery have not been verified on your phone. Interest rules " +
                    "are still fixed to actual/365 simple interest; SMS/WhatsApp handoffs are manual; PDF receipts " +
                    "and independent security/financial review are still outstanding. Keep a verified second backup.",
                warning = true,
            )
        }
    }

    if (showDailyRateDialog) {
        DailyRateConfirmationDialog(
            repository = repository,
            savedGoldRate = goldRate,
            savedSilverRate = silverRate,
            onConfirmed = {
                showDailyRateDialog = false
                scope.launch {
                    rateHistory = withContext(Dispatchers.IO) {
                        repository.rateConfirmationHistory()
                    }
                }
            },
        )
    }

    if (showBackupPasswordDialog) {
        BackupPasswordDialog(
            mode = backupMode,
            onDismiss = { showBackupPasswordDialog = false },
            onConfirm = { password ->
                showBackupPasswordDialog = false
                pendingPassword = password
                if (backupMode == BackupMode.CREATE) {
                    createBackup.launch("ShreeJewellers-${System.currentTimeMillis()}.sjbackup")
                } else {
                    selectBackup.launch(arrayOf("application/octet-stream", "*/*"))
                }
            },
        )
    }

    if (showPinChange) {
        AlertDialog(
            onDismissRequest = {
                if (!pinBusy) {
                    showPinChange = false
                    currentPin = ""
                    newPin = ""
                    confirmPin = ""
                }
            },
            title = { Text("Change app PIN") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        currentPin,
                        { currentPin = it.filter(Char::isDigit).take(6) },
                        label = { Text("Current PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        newPin,
                        { newPin = it.filter(Char::isDigit).take(6) },
                        label = { Text("New six-digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        confirmPin,
                        { confirmPin = it.filter(Char::isDigit).take(6) },
                        label = { Text("Confirm new PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                    )
                    pinError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (pinBusy) CircularProgressIndicator()
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !pinBusy,
                    onClick = {
                        when {
                            currentPin.length != 6 -> pinError = "Enter your current six-digit PIN."
                            newPin.length != 6 -> pinError = "Choose a six-digit PIN."
                            newPin != confirmPin -> pinError = "PINs do not match."
                            else -> {
                                pinBusy = true
                                pinError = null
                                val current = currentPin.toCharArray()
                                val replacement = newPin.toCharArray()
                                scope.launch {
                                    try {
                                        val changed = withContext(Dispatchers.IO) {
                                            if (!SecurityManager.verifyAppPin(context, current)) {
                                                false
                                            } else {
                                                SecurityManager.setAppPin(
                                                    context,
                                                    replacement,
                                                    SecurityManager.biometricUnlockEnabled(context),
                                                )
                                                true
                                            }
                                        }
                                        if (changed) {
                                            showPinChange = false
                                            currentPin = ""
                                            newPin = ""
                                            confirmPin = ""
                                            status = "App PIN changed."
                                        } else {
                                            pinError = "Current PIN is incorrect."
                                        }
                                    } catch (failure: Exception) {
                                        pinError = failure.message ?: "App PIN could not be changed."
                                    } finally {
                                        current.fill('\u0000')
                                        replacement.fill('\u0000')
                                        pinBusy = false
                                    }
                                }
                            }
                        }
                    },
                ) { Text("Update PIN") }
            },
            dismissButton = {
                TextButton(
                    enabled = !pinBusy,
                    onClick = {
                        showPinChange = false
                        currentPin = ""
                        newPin = ""
                        confirmPin = ""
                    },
                ) { Text("Cancel") }
            },
        )
    }

    if (showRestoreConfirmation) {
        AlertDialog(
            onDismissRequest = {
                showRestoreConfirmation = false
                pendingRestoreUri = null
                pendingPassword?.fill('\u0000')
                pendingPassword = null
            },
            title = { Text("Replace current records?") },
            text = {
                Text(
                    "The selected backup will replace the data on this phone. A private encrypted safety copy " +
                        "will be saved first. Do not continue unless you have another copy of important records.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val uri = pendingRestoreUri
                    val password = pendingPassword
                    pendingRestoreUri = null
                    pendingPassword = null
                    showRestoreConfirmation = false
                    if (uri != null && password != null) {
                        busy = true
                        error = null
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    BackupManager(context).restoreBackup(uri, password)
                                }
                                status = "Backup restored and database integrity checks passed."
                            } catch (e: Exception) {
                                error = e.message ?: "Backup could not be restored."
                            } finally {
                                password.fill('\u0000')
                                busy = false
                            }
                        }
                    }
                }) { Text("Restore and replace") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestoreConfirmation = false
                    pendingRestoreUri = null
                    pendingPassword?.fill('\u0000')
                    pendingPassword = null
                }) { Text("Cancel") }
            },
        )
    }
}

private enum class BackupMode { CREATE, RESTORE }

@Composable
private fun BackupPasswordDialog(
    mode: BackupMode,
    onDismiss: () -> Unit,
    onConfirm: (CharArray) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (mode == BackupMode.CREATE) "Protect backup" else "Unlock backup") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Backup password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                )
                if (mode == BackupMode.CREATE) {
                    OutlinedTextField(
                        value = confirmation,
                        onValueChange = { confirmation = it },
                        label = { Text("Confirm password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                    )
                    Text("Use at least 10 characters and store the password separately. It cannot be recovered.")
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    password.length < 10 -> error = "Use at least 10 characters."
                    mode == BackupMode.CREATE && password != confirmation -> error = "Passwords do not match."
                    else -> onConfirm(password.toCharArray())
                }
            }) { Text(if (mode == BackupMode.CREATE) "Choose file" else "Select backup") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SettingCard(title: String, detail: String, warning: Boolean = false) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = if (warning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
