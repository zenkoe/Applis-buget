package com.monbudget.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monbudget.app.*

private val listPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)

@Composable
fun OperationsTab(vm: BudgetViewModel, modifier: Modifier) {
    val data = vm.data
    var query by rememberSaveable { mutableStateOf("") }
    val searching = query.isNotBlank()
    // La recherche porte sur tout l'historique, pas seulement sur le mois affiché.
    val ops = if (searching) data.operations.filter {
        it.label.contains(query.trim(), true) || data.category(it.categoryId, it.kind).name.contains(query.trim(), true) ||
            plainAmount(it.cents).contains(query.trim().replace('.', ','))
    }.sortedByDescending { it.date } else data.operationsIn(vm.month)

    LazyColumn(modifier.fillMaxSize(), contentPadding = listPadding) {
        item {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Rechercher une opération") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Filled.Close, "Effacer la recherche") } },
            )
        }
        if (!searching) item { MonthPicker(vm.month) { vm.month = it } }
        if (ops.isEmpty()) item {
            EmptyState(if (searching) "Aucun résultat pour « ${query.trim()} »." else "Aucune opération en ${vm.month.title().lowercase()}.")
        }
        ops.groupBy { it.date }.forEach { (date, dayOps) ->
            item(key = date.toString()) {
                Text(
                    date.relative(vm.today), Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Panel {
                    dayOps.forEach { op ->
                        val cat = data.category(op.categoryId, op.kind)
                        val sub = if (op.recurringId != null) "${cat.name}, automatique" else cat.name
                        OperationRow(op, data, sub) { vm.screen = Screen.EditOperation(op) }
                    }
                }
            }
        }
    }
}

@Composable
fun BudgetRow(cat: Category, spent: Long, currency: String, onClick: () -> Unit) {
    val c = LocalDataColors.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        EmojiBadge(cat.emoji)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(cat.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(money(spent, currency), style = MaterialTheme.typography.bodyLarge.tabular(), fontWeight = FontWeight.SemiBold)
            }
            if (cat.limit <= 0) {
                Text("Pas de limite", style = MaterialTheme.typography.bodySmall, color = muted)
            } else {
                val ratio = spent.toFloat() / cat.limit
                val left = cat.limit - spent
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    // L'état est dit par le texte juste en dessous.
                    modifier = Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics { },
                    color = when { left < 0 -> c.critical; ratio >= 0.85f -> c.warning; else -> c.income },
                    trackColor = c.track, strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {},
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (left < 0) Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(16.dp), tint = c.critical)
                    else if (ratio >= 0.85f) Icon(Icons.Outlined.WarningAmber, null, Modifier.size(16.dp), tint = muted)
                    Text(
                        if (left < 0) "Limite de ${money(cat.limit, currency)} dépassée de ${money(-left, currency)}"
                        else "Reste ${money(left, currency)} sur ${money(cat.limit, currency)}",
                        style = MaterialTheme.typography.bodySmall, color = muted,
                    )
                }
            }
        }
    }
}

@Composable
fun BudgetsTab(vm: BudgetViewModel, modifier: Modifier) {
    val data = vm.data
    val spent = data.spentByCategory(vm.month)
    var editing by remember { mutableStateOf<Category?>(null) }
    val (income, expense) = data.categories.partition { it.kind == Kind.INCOME }
    val limited = expense.filter { it.limit > 0 }

    LazyColumn(modifier.fillMaxSize(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { MonthPicker(vm.month) { vm.month = it } }
        item {
            Panel {
                Column(Modifier.padding(16.dp)) {
                    if (limited.isEmpty()) {
                        Text("Fixez une limite par catégorie", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Touchez une catégorie pour choisir combien vous voulez y dépenser au maximum chaque mois.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val total = limited.sumOf { it.limit }
                        val left = total - limited.sumOf { spent[it.id] ?: 0 }
                        Text(if (left >= 0) "Reste à dépenser" else "Budget total dépassé de", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(money(kotlin.math.abs(left), data.currency), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                        Text("sur ${money(total, data.currency)} de budgets fixés", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            SectionTitle("Dépenses", "Ajouter") { editing = Category(name = "", emoji = "", kind = Kind.EXPENSE) }
            Panel { expense.forEach { BudgetRow(it, spent[it.id] ?: 0, data.currency) { editing = it } } }
        }
        item {
            SectionTitle("Revenus", "Ajouter") { editing = Category(name = "", emoji = "", kind = Kind.INCOME) }
            val received = data.operationsIn(vm.month).filter { it.kind == Kind.INCOME }
                .groupBy { data.category(it.categoryId, Kind.INCOME).id }
            Panel {
                income.forEach { cat ->
                    Row(
                        Modifier.fillMaxWidth().clickable { editing = cat }.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EmojiBadge(cat.emoji)
                        Text(cat.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            money(received[cat.id].orEmpty().sumOf { it.cents }, data.currency),
                            style = MaterialTheme.typography.bodyLarge.tabular(), fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
    editing?.let { CategoryDialog(vm, it) { editing = null } }
}

@Composable
private fun CategoryDialog(vm: BudgetViewModel, cat: Category, onDismiss: () -> Unit) {
    val isNew = vm.data.categories.none { it.id == cat.id }
    var name by remember { mutableStateOf(cat.name) }
    var emoji by remember { mutableStateOf(cat.emoji) }
    var limit by remember { mutableStateOf(if (cat.limit > 0) plainAmount(cat.limit) else "") }
    var confirmDelete by remember { mutableStateOf(false) }
    val parsed = if (limit.isBlank()) 0 else parseAmount(limit)?.takeIf { it >= 0 }

    if (confirmDelete) {
        ConfirmDelete("Supprimer « ${cat.name} » ?", "Ses opérations seront conservées et rangées dans « Autre ».", { confirmDelete = false }) {
            vm.update { withoutCategory(cat.id) }
            onDismiss()
        }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Nouvelle catégorie" else cat.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (cat.kind == Kind.EXPENSE) AmountField(
                    limit, { limit = it }, "Limite par mois", vm.data.currency,
                    error = if (parsed == null) "Montant non valide" else null,
                )
                OutlinedTextField(
                    name, { name = it }, label = { Text("Nom") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                OutlinedTextField(emoji, { emoji = it.take(12) }, label = { Text("Emoji") }, singleLine = true)
                if (!isNew && cat.id != OTHER_EXPENSE && cat.id != OTHER_INCOME) TextButton(
                    { confirmDelete = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Supprimer la catégorie") }
            }
        },
        confirmButton = {
            TextButton({
                vm.saveCategory(cat.copy(name = name.trim(), emoji = emoji.trim().ifEmpty { "🏷️" }, limit = parsed ?: 0))
                onDismiss()
            }, enabled = name.isNotBlank() && parsed != null) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Annuler") } },
    )
}

@Composable
fun RecurringTab(vm: BudgetViewModel, modifier: Modifier) {
    val data = vm.data
    LazyColumn(modifier.fillMaxSize(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (data.recurrings.isEmpty()) item {
            EmptyState("Salaire, loyer, abonnements : enregistrez ici ce qui revient régulièrement. Chaque opération s’ajoutera toute seule le jour prévu.")
        } else {
            val end = vm.today.withDayOfMonth(vm.today.lengthOfMonth())
            val coming = data.upcoming(end)
            item {
                Panel {
                    Column(Modifier.padding(16.dp)) {
                        Text("Encore attendu d’ici le ${end.short()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(money(coming.sumOf { it.signed }, data.currency, sign = true), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            item {
                Panel {
                    data.recurrings.sortedWith(compareBy({ !it.active }, { it.next })).forEach { r ->
                        val cat = data.category(r.categoryId, r.kind)
                        val every = when (r.everyMonths) { 1 -> ""; 3 -> ", tous les 3 mois"; 12 -> ", tous les ans"; else -> ", tous les ${r.everyMonths} mois" }
                        MoneyRow(
                            cat.emoji, r.label.ifBlank { cat.name },
                            if (r.active) "Le ${r.next.short()}$every" else "En pause",
                            r.signed, data.currency, dimmed = !r.active,
                        ) { vm.screen = Screen.EditRecurring(r) }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmDelete(title: String, text: String, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = {
        TextButton(onConfirm, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Supprimer") }
    },
    dismissButton = { TextButton(onDismiss) { Text("Annuler") } },
)
