package com.shreejewellers.app.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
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
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.shreejewellers.app.ui.screens.customers.CustomersScreen
import com.shreejewellers.app.ui.screens.dashboard.DashboardScreen
import com.shreejewellers.app.ui.screens.loans.LoansScreen
import com.shreejewellers.app.ui.screens.reports.ReportsScreen
import com.shreejewellers.app.ui.screens.settings.SettingsScreen
import com.shreejewellers.app.data.repository.AppRepository
import com.shreejewellers.app.reminders.LoanReminderScheduler

sealed class BottomNavScreen(val route: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    data object Dashboard : BottomNavScreen("dashboard", "Dashboard", Icons.Filled.Dashboard)
    data object Customers : BottomNavScreen("customers", "Customers", Icons.Filled.Person)
    data object Loans : BottomNavScreen("loans", "Loans", Icons.Filled.AccountBalance)
    data object Reports : BottomNavScreen("reports", "Reports", Icons.Filled.BarChart)
    data object Settings : BottomNavScreen("settings", "Settings", Icons.Filled.Settings)
}

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val reminderScheduler = remember(context) { LoanReminderScheduler(context) }
    val loans by repository.observeLoans().collectAsState(initial = emptyList())
    LaunchedEffect(loans) {
        reminderScheduler.reconcile(loans.map { it.loan })
    }

    val navController = rememberNavController()
    var selectedScreen: BottomNavScreen by remember { mutableStateOf(BottomNavScreen.Dashboard) }
    var showQuickAdd by remember { mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            BottomAppBar {
                listOf(
                    BottomNavScreen.Dashboard,
                    BottomNavScreen.Customers,
                    BottomNavScreen.Loans,
                    BottomNavScreen.Reports,
                    BottomNavScreen.Settings,
                ).forEach { screen ->
                    NavigationBarItem(
                        selected = selectedScreen.route == screen.route,
                        onClick = {
                            selectedScreen = screen
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(screen.icon, contentDescription = screen.title) },
                        label = { Text(screen.title) }
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showQuickAdd = true }) {
                Text("+")
            }
        }
    ) { innerPadding ->
        AppNavHost(
            navController = navController,
            modifier = Modifier.padding(innerPadding),
            onRouteChanged = { selectedScreen = it }
        )
    }

    if (showQuickAdd) {
        AlertDialog(
            onDismissRequest = { showQuickAdd = false },
            title = { Text("Create a record") },
            text = { Text("Choose where to add a customer or loan record.") },
            confirmButton = {
                Button(onClick = {
                    showQuickAdd = false
                    selectedScreen = BottomNavScreen.Customers
                    navController.navigate(BottomNavScreen.Customers.route) {
                        launchSingleTop = true
                    }
                }) { Text("Customers") }
            },
            dismissButton = {
                Button(onClick = {
                    showQuickAdd = false
                    selectedScreen = BottomNavScreen.Loans
                    navController.navigate(BottomNavScreen.Loans.route) {
                        launchSingleTop = true
                    }
                }) { Text("Loans") }
            },
        )
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    onRouteChanged: (BottomNavScreen) -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = BottomNavScreen.Dashboard.route,
        modifier = modifier,
    ) {
        composable(BottomNavScreen.Dashboard.route) {
            onRouteChanged(BottomNavScreen.Dashboard)
            DashboardScreen(
                onOpenCustomers = {
                    navController.navigate(BottomNavScreen.Customers.route) {
                        launchSingleTop = true
                    }
                },
                onOpenLoans = {
                    navController.navigate(BottomNavScreen.Loans.route) {
                        launchSingleTop = true
                    }
                },
                onOpenReports = {
                    navController.navigate(BottomNavScreen.Reports.route) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(BottomNavScreen.Customers.route) {
            onRouteChanged(BottomNavScreen.Customers)
            CustomersScreen()
        }
        composable(BottomNavScreen.Loans.route) {
            onRouteChanged(BottomNavScreen.Loans)
            LoansScreen()
        }
        composable(BottomNavScreen.Reports.route) {
            onRouteChanged(BottomNavScreen.Reports)
            ReportsScreen()
        }
        composable(BottomNavScreen.Settings.route) {
            onRouteChanged(BottomNavScreen.Settings)
            SettingsScreen()
        }
    }
}
