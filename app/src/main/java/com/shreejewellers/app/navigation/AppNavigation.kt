package com.shreejewellers.app.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.shreejewellers.app.data.repository.AppRepository
import com.shreejewellers.app.reminders.LoanReminderScheduler
import com.shreejewellers.app.ui.screens.customers.CustomersScreen
import com.shreejewellers.app.ui.screens.dashboard.DashboardScreen
import com.shreejewellers.app.ui.screens.loans.LoansScreen
import com.shreejewellers.app.ui.screens.receipts.ReceiptsScreen
import com.shreejewellers.app.ui.screens.reports.ReportsScreen
import com.shreejewellers.app.ui.screens.settings.SettingsScreen
import com.shreejewellers.app.ui.screens.settings.DailyRateConfirmationDialog
import com.shreejewellers.app.ui.theme.LocalBusinessName
import com.shreejewellers.app.util.DailyRateConfirmationPolicy
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZoneId

private object AppRoutes {
    const val HOME = "dashboard"
    const val CUSTOMERS = "customers"
    const val LOANS = "loans"
    const val NEW_LOAN = "loans/new"
    const val LOAN_DETAILS = "loan/{loanId}"
    const val PAYMENTS = "payments"
    const val DUE = "due"
    const val RED_ALERTS = "red-alerts"
    const val REPORTS = "reports"
    const val RECEIPTS = "receipts"
    const val JEWELLERY = "jewellery"
    const val BACKUP = "backup"
    const val SETTINGS = "settings"
}

private data class DrawerEntry(
    val title: String,
    val route: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val businessName = LocalBusinessName.current
    val reminderScheduler = remember(context) { LoanReminderScheduler(context) }
    val loans by repository.observeLoans().collectAsState(initial = emptyList())
    val transactionCount by repository.observeTransactionCount().collectAsState(initial = 0)
    val dailyRateConfirmation by repository.observeAppSetting(
        AppRepository.SETTING_REQUIRE_DAILY_RATE_CONFIRMATION,
    ).collectAsState(initial = AppRepository.DEFAULT_REQUIRE_DAILY_RATE_CONFIRMATION)
    val confirmedLocalDate by repository.observeAppSetting(
        AppRepository.SETTING_LAST_CONFIRMED_LOCAL_DATE,
    ).collectAsState(initial = null)
    val savedGoldRate by repository.observeAppSetting(AppRepository.SETTING_GOLD_RATE_PER_GRAM)
        .collectAsState(initial = "0")
    val savedSilverRate by repository.observeAppSetting(AppRepository.SETTING_SILVER_RATE_PER_GRAM)
        .collectAsState(initial = "0")
    val reminderFrequency by repository.observeAppSetting(AppRepository.SETTING_REMINDER_FREQUENCY)
        .collectAsState(initial = AppRepository.DEFAULT_REMINDER_FREQUENCY)
    val yellowThreshold by repository.observeAppSetting(AppRepository.SETTING_YELLOW_ALERT_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_YELLOW_ALERT_PERCENT)
    val redThreshold by repository.observeAppSetting(AppRepository.SETTING_RED_ALERT_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_RED_ALERT_PERCENT)
    val criticalThreshold by repository.observeAppSetting(AppRepository.SETTING_CRITICAL_ALERT_PERCENT)
        .collectAsState(initial = AppRepository.DEFAULT_CRITICAL_ALERT_PERCENT)
    var localToday by remember { mutableStateOf(LocalDate.now(ZoneId.systemDefault())) }
    LaunchedEffect(Unit) {
        while (true) {
            localToday = LocalDate.now(ZoneId.systemDefault())
            delay(30_000)
        }
    }
    LaunchedEffect(loans, reminderFrequency) {
        reminderScheduler.reconcile(
            loans.map { it.loan },
            reminderFrequency ?: AppRepository.DEFAULT_REMINDER_FREQUENCY,
        )
    }
    LaunchedEffect(
        loans, transactionCount, savedGoldRate, savedSilverRate,
        yellowThreshold, redThreshold, criticalThreshold,
    ) {
        loans.asSequence()
            .filter { it.loan.status == "ACTIVE" && !it.loan.isArchived }
            .forEach { reminderScheduler.requestRiskCheck(it.loan.loanId) }
    }

    val navController = rememberNavController()
    val drawerState = androidx.compose.material3.rememberDrawerState(
        initialValue = androidx.compose.material3.DrawerValue.Closed,
    )
    val scope = rememberCoroutineScope()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: AppRoutes.HOME
    var showHelp by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val today = LocalDate.now(ZoneId.systemDefault())
    val unreadAlerts = loans.count { row ->
        row.loan.status == "ACTIVE" && !row.loan.isArchived &&
            !Instant.ofEpochMilli(row.loan.maturityDateEpoch).atZone(ZoneId.systemDefault())
                .toLocalDate().isAfter(today)
    }
    val requiresDailyRateConfirmation = DailyRateConfirmationPolicy.requiresConfirmation(
        enabled = dailyRateConfirmation != "false",
        lastConfirmedLocalDate = confirmedLocalDate,
        today = localToday,
    )

    val drawerEntries = listOf(
        DrawerEntry("Home", AppRoutes.HOME, Icons.Filled.Home),
        DrawerEntry("Register New Loan", AppRoutes.NEW_LOAN, Icons.Filled.PersonAdd),
        DrawerEntry("Search Records", AppRoutes.LOANS, Icons.Filled.Search),
        DrawerEntry("Collect Payment", AppRoutes.PAYMENTS, Icons.Filled.Payments),
        DrawerEntry("Loan Alerts", AppRoutes.DUE, Icons.Filled.Notifications),
        DrawerEntry("Reports", AppRoutes.REPORTS, Icons.Filled.Assessment),
        DrawerEntry("Receipts", AppRoutes.RECEIPTS, Icons.Filled.ReceiptLong),
        DrawerEntry("Backup & Restore", AppRoutes.BACKUP, Icons.Filled.Backup),
        DrawerEntry("Settings", AppRoutes.SETTINGS, Icons.Filled.Settings),
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        businessName,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    drawerEntries.forEach { entry ->
                        NavigationDrawerItem(
                            label = { Text(entry.title) },
                            icon = { Icon(entry.icon, contentDescription = null) },
                            selected = currentRoute == entry.route,
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ),
                            onClick = {
                                scope.launch { drawerState.close() }
                                openRoute(navController, entry.route)
                            },
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                    NavigationDrawerItem(
                        label = { Text("Help & user guide") },
                        icon = { Icon(Icons.Filled.Help, contentDescription = null) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showHelp = true
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    NavigationDrawerItem(
                        label = { Text("About application") },
                        icon = { Icon(Icons.Filled.Info, contentDescription = null) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showAbout = true
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        },
    ) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        androidx.compose.foundation.layout.Row(
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Filled.Diamond,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                            Text(
                                businessName,
                                maxLines = 1,
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                Icons.Filled.Menu,
                                contentDescription = "Open navigation menu",
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    },
                    actions = {
                        BadgedBox(
                            badge = {
                                if (unreadAlerts > 0) {
                                    Badge { Text(if (unreadAlerts > 99) "99+" else unreadAlerts.toString()) }
                                }
                            },
                        ) {
                            IconButton(onClick = { openRoute(navController, AppRoutes.DUE) }) {
                                Icon(
                                    Icons.Filled.Notifications,
                                    contentDescription = "Open due and reminder alerts",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            },
        ) { innerPadding ->
            AppNavHost(
                navController = navController,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("Help & user guide") },
            text = {
                Text(
                    "Start from the home options. Register a customer while creating a loan, " +
                        "review pledged-item valuations, approve the case, then confirm disbursement. " +
                        "Use Loan Cases to search and filter; open a case to record payments, settle, " +
                        "view attachments, and save receipts. Messaging is prepared for manual review.",
                )
            },
            confirmButton = {
                Button(onClick = { showHelp = false }) { Text("Close") }
            },
        )
    }
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("About $businessName") },
            text = { Text("Shree Jewellers loan management · Version 1.1.0") },
            confirmButton = {
                Button(onClick = { showAbout = false }) { Text("Close") }
            },
        )
    }
    if (requiresDailyRateConfirmation) {
        DailyRateConfirmationDialog(
            repository = repository,
            savedGoldRate = savedGoldRate ?: "0",
            savedSilverRate = savedSilverRate ?: "0",
            onConfirmed = {},
        )
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = AppRoutes.HOME,
        modifier = modifier,
    ) {
        composable(AppRoutes.HOME) {
            DashboardScreen(
                onRegisterLoan = { openRoute(navController, AppRoutes.NEW_LOAN) },
                onOpenCustomers = { openRoute(navController, AppRoutes.CUSTOMERS) },
                onOpenLoans = { openRoute(navController, AppRoutes.LOANS) },
                onOpenPayments = { openRoute(navController, AppRoutes.PAYMENTS) },
                onOpenDue = { openRoute(navController, AppRoutes.DUE) },
                onOpenRedAlerts = { openRoute(navController, AppRoutes.RED_ALERTS) },
                onOpenLoanDetails = { loanId ->
                    openRoute(navController, "loan/$loanId")
                },
                onOpenReports = { openRoute(navController, AppRoutes.REPORTS) },
                onOpenReceipts = { openRoute(navController, AppRoutes.RECEIPTS) },
                onOpenJewellery = { openRoute(navController, AppRoutes.JEWELLERY) },
                onOpenBackup = { openRoute(navController, AppRoutes.BACKUP) },
                onOpenSettings = { openRoute(navController, AppRoutes.SETTINGS) },
            )
        }
        composable(AppRoutes.CUSTOMERS) { CustomersScreen() }
        composable(AppRoutes.LOANS) { LoansScreen(pageTitle = "Loan cases") }
        composable(
            route = AppRoutes.LOAN_DETAILS,
            arguments = listOf(navArgument("loanId") { type = NavType.LongType }),
        ) { entry ->
            LoansScreen(
                pageTitle = "Loan details",
                initialLoanId = entry.arguments?.getLong("loanId"),
            )
        }
        composable(AppRoutes.NEW_LOAN) {
            LoansScreen(pageTitle = "Register loan", autoOpenCreate = true)
        }
        composable(AppRoutes.PAYMENTS) { LoansScreen(pageTitle = "Payments & settlement") }
        composable(AppRoutes.DUE) { LoansScreen(pageTitle = "Due & reminders", initialStatusFilter = "DUE_AND_OVERDUE") }
        composable(AppRoutes.RED_ALERTS) {
            LoansScreen(pageTitle = "Red alert loans", initialStatusFilter = "RED_ALERT")
        }
        composable(AppRoutes.REPORTS) { ReportsScreen() }
        composable(AppRoutes.RECEIPTS) { ReceiptsScreen() }
        composable(AppRoutes.JEWELLERY) { LoansScreen(pageTitle = "Jewellery & valuation") }
        composable(AppRoutes.BACKUP) { SettingsScreen() }
        composable(AppRoutes.SETTINGS) { SettingsScreen() }
    }
}

private fun openRoute(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(AppRoutes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
