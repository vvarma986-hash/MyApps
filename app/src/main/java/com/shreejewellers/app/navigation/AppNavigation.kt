package com.shreejewellers.app.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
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
import com.shreejewellers.app.data.repository.AppRepository
import com.shreejewellers.app.reminders.LoanReminderScheduler
import com.shreejewellers.app.ui.screens.customers.CustomersScreen
import com.shreejewellers.app.ui.screens.dashboard.DashboardScreen
import com.shreejewellers.app.ui.screens.loans.LoansScreen
import com.shreejewellers.app.ui.screens.receipts.ReceiptsScreen
import com.shreejewellers.app.ui.screens.reports.ReportsScreen
import com.shreejewellers.app.ui.screens.settings.SettingsScreen
import com.shreejewellers.app.ui.theme.LocalBusinessName
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private object AppRoutes {
    const val HOME = "dashboard"
    const val CUSTOMERS = "customers"
    const val LOANS = "loans"
    const val NEW_LOAN = "loans/new"
    const val PAYMENTS = "payments"
    const val DUE = "due"
    const val RED_ALERTS = "red-alerts"
    const val REPORTS = "reports"
    const val RECEIPTS = "receipts"
    const val JEWELLERY = "jewellery"
    const val BACKUP = "backup"
    const val SETTINGS = "settings"
}

private data class DrawerEntry(val title: String, val route: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val businessName = LocalBusinessName.current
    val reminderScheduler = remember(context) { LoanReminderScheduler(context) }
    val loans by repository.observeLoans().collectAsState(initial = emptyList())
    LaunchedEffect(loans) {
        reminderScheduler.reconcile(loans.map { it.loan })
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
    val today = LocalDate.now(ZoneOffset.UTC)
    val unreadAlerts = loans.count { row ->
        row.loan.status == "ACTIVE" && !row.loan.isArchived &&
            !Instant.ofEpochMilli(row.loan.maturityDateEpoch).atZone(ZoneOffset.UTC)
                .toLocalDate().isAfter(today)
    }

    val drawerEntries = listOf(
        DrawerEntry("Home", AppRoutes.HOME),
        DrawerEntry("Register new loan", AppRoutes.NEW_LOAN),
        DrawerEntry("Customers & loan history", AppRoutes.CUSTOMERS),
        DrawerEntry("Loan cases", AppRoutes.LOANS),
        DrawerEntry("Payments & settlement", AppRoutes.PAYMENTS),
        DrawerEntry("Due & reminders", AppRoutes.DUE),
        DrawerEntry("Reports", AppRoutes.REPORTS),
        DrawerEntry("Receipts", AppRoutes.RECEIPTS),
        DrawerEntry("Jewellery & valuation", AppRoutes.JEWELLERY),
        DrawerEntry("Data backup & restore", AppRoutes.BACKUP),
        DrawerEntry("Settings", AppRoutes.SETTINGS),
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
                            selected = currentRoute == entry.route,
                            onClick = {
                                scope.launch { drawerState.close() }
                                openRoute(navController, entry.route)
                            },
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                    NavigationDrawerItem(
                        label = { Text("Help & user guide") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showHelp = true
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    NavigationDrawerItem(
                        label = { Text("About application") },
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
                    title = { Text(businessName) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu")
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
                                Icon(Icons.Filled.Notifications, contentDescription = "Open due and reminder alerts")
                            }
                        }
                    },
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { openRoute(navController, AppRoutes.NEW_LOAN) },
                    content = { Text("Register new loan") },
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
                onOpenReports = { openRoute(navController, AppRoutes.REPORTS) },
                onOpenReceipts = { openRoute(navController, AppRoutes.RECEIPTS) },
                onOpenJewellery = { openRoute(navController, AppRoutes.JEWELLERY) },
                onOpenBackup = { openRoute(navController, AppRoutes.BACKUP) },
                onOpenSettings = { openRoute(navController, AppRoutes.SETTINGS) },
            )
        }
        composable(AppRoutes.CUSTOMERS) { CustomersScreen() }
        composable(AppRoutes.LOANS) { LoansScreen(pageTitle = "Loan cases") }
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
