package com.monbudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monbudget.app.*
import java.time.YearMonth

@Composable
fun HomeTab(vm: BudgetViewModel, modifier: Modifier) {
    val data = vm.data
    val month = vm.month
    var askBalance by remember { mutableStateOf(false) }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { MonthPicker(month) { vm.month = it } }
        item { BalanceCard(vm, onAdjust = { askBalance = true }) }

        val limited = data.categories.filter { it.kind == Kind.EXPENSE && it.limit > 0 }
        if (limited.isNotEmpty()) {
            val spent = data.spentByCategory(month)
            item { SectionTitle("Budgets du mois", "Tout voir") { vm.tab = Tab.BUDGETS } }
            item {
                Panel {
                    // Les plus entamés d'abord : ce sont ceux à surveiller.
                    limited.sortedByDescending { (spent[it.id] ?: 0).toDouble() / it.limit }.take(3).forEach {
                        BudgetRow(it, spent[it.id] ?: 0, data.currency) { vm.tab = Tab.BUDGETS }
                    }
                }
            }
        }

        if (data.operations.isNotEmpty()) {
            item { SectionTitle("Six derniers mois") }
            item { HistoryChart(vm) }
        }

        item {
            SectionTitle("Dernières opérations", if (data.operations.isEmpty()) null else "Tout voir") { vm.tab = Tab.OPERATIONS }
        }
        item {
            Panel {
                val ops = data.operationsIn(month).take(5)
                if (ops.isEmpty()) EmptyState("Aucune opération en ${month.title().lowercase()}.")
                ops.forEach { op ->
                    OperationRow(op, data, op.date.relative(vm.today)) { vm.screen = Screen.EditOperation(op) }
                }
            }
        }
    }

    if (askBalance) BalanceDialog(
        data, data.balanceAt(vm.today), { askBalance = false },
    ) { target -> vm.update { withBalance(target, vm.today) }; askBalance = false }
}

@Composable
private fun BalanceCard(vm: BudgetViewModel, onAdjust: () -> Unit) {
    val c = LocalDataColors.current
    val data = vm.data
    val current = YearMonth.from(vm.today)
    val isCurrent = vm.month == current
    val end = vm.month.atEndOfMonth()
    val totals = data.totals(vm.month)

    Surface(shape = RoundedCornerShape(20.dp), color = c.hero, contentColor = c.onHero) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            if (data.opening == null) {
                Text("Quel est le solde de votre compte ?", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text("Indiquez-le une fois. L’application le tient ensuite à jour avec vos opérations.", color = c.onHeroSoft)
                Spacer(Modifier.height(12.dp))
                Button(onAdjust, colors = ButtonDefaults.buttonColors(Color.White, Color(0xFF0F3F80))) { Text("Indiquer mon solde") }
            } else {
                val label = when {
                    isCurrent -> "Solde aujourd’hui"
                    vm.month < current -> "Solde au ${end.long()}"
                    else -> "Solde prévu au ${end.long()}"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f), color = c.onHeroSoft)
                    if (isCurrent) TextButton(onAdjust, colors = ButtonDefaults.textButtonColors(contentColor = c.onHero)) { Text("Corriger") }
                }
                Text(
                    money(data.balanceAt(if (isCurrent) vm.today else end), data.currency),
                    fontSize = 34.sp, lineHeight = 42.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                )
                if (isCurrent) Text(
                    "${money(data.balanceAt(end), data.currency)} prévus au ${end.short()}",
                    color = c.onHeroSoft,
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Color.White.copy(alpha = 0.2f))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Figure("Revenus", money(totals.income, data.currency), Modifier.weight(1f))
                Figure("Dépenses", money(totals.expense, data.currency), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Figure(label: String, value: String, modifier: Modifier) = Column(modifier) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = LocalDataColors.current.onHeroSoft)
    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
}

/** Colonnes revenus / dépenses. Toucher un mois affiche ses montants et le sélectionne partout. */
@Composable
private fun HistoryChart(vm: BudgetViewModel) {
    val c = LocalDataColors.current
    val data = vm.data
    val current = YearMonth.from(vm.today)
    // La fenêtre se termine au mois en cours, ou au mois consulté s'il est plus loin ou plus ancien.
    val last = if (vm.month in current.minusMonths(5)..current) current else vm.month
    val months = (5L downTo 0L).map { data.totals(last.minusMonths(it)) }
    val max = months.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(1)
    val selected = months.first { it.month == vm.month }

    Panel {
        Column(Modifier.padding(16.dp)) {
            Text(selected.month.title(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Legend(c.income, "Revenus", money(selected.income, data.currency), Modifier.weight(1f))
                Legend(c.expense, "Dépenses", money(selected.expense, data.currency), Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                months.forEach { t ->
                    val isSelected = t.month == selected.month
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                            .selectable(isSelected) { vm.month = t.month }
                            .semantics {
                                contentDescription = "${t.month.title()} : revenus ${money(t.income, data.currency)}, dépenses ${money(t.expense, data.currency)}"
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            Modifier.height(120.dp), verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Bar(t.income, max, c.income)
                            Bar(t.expense, max, c.expense)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            t.month.short(), Modifier.padding(vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Bar(value: Long, max: Long, color: Color) {
    val h = if (value == 0L) 0.dp else (120f * value / max).coerceAtLeast(2f).dp
    Box(Modifier.width(14.dp).height(h).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(color))
}

@Composable
private fun Legend(color: Color, label: String, value: String, modifier: Modifier) = Row(modifier) {
    Box(Modifier.padding(top = 4.dp).size(10.dp).clip(CircleShape).background(color))
    Spacer(Modifier.width(8.dp))
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
