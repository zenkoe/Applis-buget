package com.monbudget.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.monbudget.app.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: BudgetViewModel, snackbar: SnackbarHostState) {
    val data = vm.data
    var askBalance by remember { mutableStateOf(false) }
    val saveJson = rememberLauncherForActivityResult(CreateDocument("application/json")) { it?.let { uri -> vm.exportTo(uri, csv = false) } }
    val saveCsv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { it?.let { uri -> vm.exportTo(uri, csv = true) } }
    // Certains gestionnaires de fichiers ne reconnaissent pas le type JSON : on laisse tout choisir.
    val open = rememberLauncherForActivityResult(OpenDocument()) { it?.let(vm::readBackup) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Réglages") },
                navigationIcon = { IconButton({ vm.screen = Screen.Main }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Panel {
                Entry("Solde du compte", "Le remettre d’accord avec celui de votre banque") { askBalance = true }
            }
            SectionTitle("Devise")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                currencies.forEach { (code, symbol) ->
                    FilterChip(data.currency == code, { vm.update { copy(currency = code) } }, { Text(symbol) })
                }
            }
            SectionTitle("Sauvegarde")
            Panel {
                Entry("Enregistrer une sauvegarde", "Un fichier à garder sur votre Drive ou votre ordinateur") {
                    saveJson.launch("mon-budget-${vm.today}.json")
                }
                Entry("Restaurer une sauvegarde", "Remplace les données de ce téléphone") { open.launch(arrayOf("*/*")) }
                Entry("Exporter en tableau", "Un fichier CSV pour Excel ou Google Sheets") {
                    saveCsv.launch("mon-budget-${vm.today}.csv")
                }
            }
            Text(
                "Vos données restent sur ce téléphone. L’application n’a pas accès à Internet ni à votre banque. " +
                    "Si vous la désinstallez, elles sont effacées : pensez à la sauvegarde.",
                Modifier.padding(4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (askBalance) BalanceDialog(data, data.balanceAt(vm.today), { askBalance = false }) { target ->
        vm.update { withBalance(target, vm.today) }
        askBalance = false
        vm.message = "Solde mis à jour."
    }
    vm.pendingImport?.let { imported ->
        AlertDialog(
            onDismissRequest = { vm.pendingImport = null },
            title = { Text("Restaurer cette sauvegarde ?") },
            text = {
                Text(
                    "Elle contient ${imported.operations.size} opération(s) et ${imported.recurrings.size} échéance(s). " +
                        "Les ${data.operations.size} opération(s) de ce téléphone seront remplacées.",
                )
            },
            confirmButton = { TextButton(vm::confirmImport) { Text("Restaurer") } },
            dismissButton = { TextButton({ vm.pendingImport = null }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun Entry(title: String, subtitle: String, onClick: () -> Unit) = Column(
    Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
) {
    Text(title)
    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
