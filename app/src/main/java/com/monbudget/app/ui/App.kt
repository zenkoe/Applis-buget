package com.monbudget.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.monbudget.app.*

private val Tab.label
    get() = when (this) {
        Tab.HOME -> "Accueil"
        Tab.OPERATIONS -> "Opérations"
        Tab.BUDGETS -> "Budgets"
        Tab.RECURRING -> "Échéances"
    }
private val Tab.icon: ImageVector
    get() = when (this) {
        Tab.HOME -> Icons.Outlined.Home
        Tab.OPERATIONS -> Icons.AutoMirrored.Outlined.ReceiptLong
        Tab.BUDGETS -> Icons.Outlined.DonutLarge
        Tab.RECURRING -> Icons.Outlined.EventRepeat
    }

@Composable
fun App(vm: BudgetViewModel) {
    val snackbar = remember { SnackbarHostState() }
    vm.message?.let { msg ->
        LaunchedEffect(msg) {
            snackbar.showSnackbar(msg)
            vm.message = null
        }
    }
    BackHandler(vm.screen != Screen.Main || vm.tab != Tab.HOME) {
        if (vm.screen != Screen.Main) vm.screen = Screen.Main else vm.tab = Tab.HOME
    }
    when (val s = vm.screen) {
        Screen.Main -> MainScreen(vm, snackbar)
        Screen.Settings -> SettingsScreen(vm, snackbar)
        is Screen.EditOperation -> OperationEditor(vm, s.op)
        is Screen.EditRecurring -> RecurringEditor(vm, s.rec)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(vm: BudgetViewModel, snackbar: SnackbarHostState) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(if (vm.tab == Tab.HOME) "Mon Budget" else vm.tab.label) },
                actions = { IconButton({ vm.screen = Screen.Settings }) { Icon(Icons.Outlined.Settings, "Réglages") } },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = vm.tab == t, onClick = { vm.tab = t },
                        icon = { Icon(t.icon, null) }, label = { Text(t.label, maxLines = 1, softWrap = false, fontSize = navLabelSize()) },
                    )
                }
            }
        },
        floatingActionButton = {
            when (vm.tab) {
                Tab.HOME, Tab.OPERATIONS -> ExtendedFloatingActionButton(
                    onClick = { vm.screen = Screen.EditOperation(null) },
                    icon = { Icon(Icons.Filled.Add, "Ajouter une opération") }, text = { Text("Opération") },
                    containerColor = MaterialTheme.colorScheme.primary,
                )
                Tab.RECURRING -> ExtendedFloatingActionButton(
                    onClick = { vm.screen = Screen.EditRecurring(null) },
                    icon = { Icon(Icons.Filled.Add, "Ajouter une échéance") }, text = { Text("Échéance") },
                    containerColor = MaterialTheme.colorScheme.primary,
                )
                Tab.BUDGETS -> {}
            }
        },
    ) { padding ->
        val m = Modifier.padding(padding)
        when (vm.tab) {
            Tab.HOME -> HomeTab(vm, m)
            Tab.OPERATIONS -> OperationsTab(vm, m)
            Tab.BUDGETS -> BudgetsTab(vm, m)
            Tab.RECURRING -> RecurringTab(vm, m)
        }
    }
}

/** Quatre libellés doivent tenir en largeur : leur agrandissement est plafonné. */
@Composable
private fun navLabelSize(): TextUnit = 12.sp * (minOf(LocalDensity.current.fontScale, 1.1f) / LocalDensity.current.fontScale)
