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
    val savedSmsTemplate by repository.observeAppSetting(AppRepository.SETTING_SMS_TEMPLATE)
        .collectAsState(initial = AppRepository.DEFAULT_SMS_TEMPLATE)
    val savedWhatsAppTemplate by repository.observeAppSetting(AppRepository.SETTING_WHATSAPP_TEMPLATE)
        .collectAsState(initial = AppRepository.DEFAULT_WHATSAPP_TEMPLATE)
    var businessName by remember { mutableStateOf(AppRepository.DEFAULT_BUSINESS_NAME) }
    var smsTemplate by remember { mutableStateOf(AppRepository.DEFAULT_SMS_TEMPLATE) }
    var whatsAppTemplate by remember { mutableStateOf(AppRepository.DEFAULT_WHATSAPP_TEMPLATE) }
    LaunchedEffect(savedBusinessName) {
        businessName = savedBusinessName ?: AppRepository.DEFAULT_BUSINESS_NAME
    }
    LaunchedEffect(savedSmsTemplate) {
        smsTemplate = savedSmsTemplate ?: AppRepository.DEFAULT_SMS_TEMPLATE
    }
    LaunchedEffect(savedWhatsAppTemplate) {
        whatsAppTemplate = savedWhatsAppTemplate ?: AppRepository.DEFAULT_WHATSAPP_TEMPLATE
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
                detail = "Choose a color combination for app screens.",
            )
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
