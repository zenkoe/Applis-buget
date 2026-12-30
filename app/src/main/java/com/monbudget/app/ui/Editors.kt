package com.monbudget.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.monbudget.app.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Champs communs à une opération et à une échéance. */
private class Form(kind: Kind, amount: String, label: String, category: String?, date: LocalDate) {
    var kind by mutableStateOf(kind)
    var amount by mutableStateOf(amount)
    var label by mutableStateOf(label)
    var category by mutableStateOf(category)
    var date by mutableStateOf(date)
    var tried by mutableStateOf(false)
    val cents get() = parseAmount(amount)?.takeIf { it > 0 }

    companion object {
        val saver = androidx.compose.runtime.saveable.listSaver<Form, Any?>(
            save = { listOf(it.kind.name, it.amount, it.label, it.category, it.date.toString()) },
            restore = { Form(Kind.valueOf(it[0] as String), it[1] as String, it[2] as String, it[3] as String?, LocalDate.parse(it[4] as String)) },
        )
    }
}

@Composable
fun OperationEditor(vm: BudgetViewModel, op: Operation?) {
    // Sur un autre mois que le mois en cours, on propose une date dans ce mois-là.
    val defaultDate = if (vm.month == java.time.YearMonth.from(vm.today)) vm.today else vm.month.atDay(1)
    val f = rememberSaveable(saver = Form.saver) {
        Form(op?.kind ?: Kind.EXPENSE, op?.let { plainAmount(it.cents) } ?: "", op?.label ?: "", op?.categoryId, op?.date ?: defaultDate)
    }
    EditorScaffold(
        vm, f, if (op == null) "Nouvelle opération" else "Modifier l’opération", "Date", autofocus = op == null,
        deleteText = "Elle sera retirée de votre solde.", onDelete = op?.let { { vm.deleteOperation(it.id) } },
        onSave = { cents, category ->
            vm.saveOperation(
                Operation(op?.id ?: newId(), f.kind, cents, f.label.trim(), category, f.date, op?.recurringId),
            )
        },
    )
}

@Composable
fun RecurringEditor(vm: BudgetViewModel, rec: Recurring?) {
    val f = rememberSaveable(saver = Form.saver) {
        Form(rec?.kind ?: Kind.EXPENSE, rec?.let { plainAmount(it.cents) } ?: "", rec?.label ?: "", rec?.categoryId, rec?.next ?: vm.today)
    }
    var every by rememberSaveable { mutableIntStateOf(rec?.everyMonths ?: 1) }
    var active by rememberSaveable { mutableStateOf(rec?.active ?: true) }
    EditorScaffold(
        vm, f, if (rec == null) "Nouvelle échéance" else "Modifier l’échéance",
        if (rec == null) "Première échéance" else "Prochaine échéance", autofocus = rec == null,
        deleteText = "Les opérations déjà enregistrées sont conservées.", onDelete = rec?.let { { vm.deleteRecurring(it.id) } },
        onSave = { cents, category ->
            // Une échéance du 31 affichée au 28 février reste au 31 si la date n'a pas été changée.
            val day = if (rec != null && f.date == rec.next) rec.day else f.date.dayOfMonth
            val r = Recurring(rec?.id ?: newId(), f.kind, cents, f.label.trim(), category, day, f.date, every, active)
            val resumed = rec != null && !rec.active && active
            vm.saveRecurring(if (resumed) r.copy(active = false).toggled(vm.today) else r)
        },
    ) {
        if (f.date <= vm.today && active && (rec == null || rec.active)) Text(
            if (f.date == vm.today) "L’opération d’aujourd’hui sera ajoutée tout de suite."
            else "Les opérations dues depuis le ${f.date.long()} seront ajoutées tout de suite.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Fréquence", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1 to "Mois", 3 to "Trimestre", 12 to "Année").forEach { (n, name) ->
                FilterChip(every == n, { every = n }, { Text(name) })
            }
        }
        if (rec != null) Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Active", Modifier.weight(1f))
            Switch(active, { active = it })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditorScaffold(
    vm: BudgetViewModel, f: Form, title: String, dateLabel: String, autofocus: Boolean,
    deleteText: String, onDelete: (() -> Unit)?, onSave: (Long, String) -> Unit,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    var askDelete by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    val close = { vm.screen = Screen.Main }
    val focus = remember { FocusRequester() }
    if (autofocus) LaunchedEffect(Unit) { focus.requestFocus() }
    val categories = vm.data.categories.filter { it.kind == f.kind }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(close) { Icon(Icons.Filled.Close, "Fermer sans enregistrer") } },
                actions = { if (onDelete != null) IconButton({ askDelete = true }) { Icon(Icons.Outlined.Delete, "Supprimer") } },
            )
        },
        bottomBar = {
            Button(
                {
                    f.tried = true
                    val cents = f.cents
                    val cat = f.category
                    if (cents != null && cat != null) { onSave(cents, cat); close() }
                },
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp).height(52.dp),
            ) { Text("Enregistrer") }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(Kind.EXPENSE to "Dépense", Kind.INCOME to "Revenu").forEachIndexed { i, (k, name) ->
                    SegmentedButton(f.kind == k, { if (f.kind != k) { f.kind = k; f.category = null } }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(name) }
                }
            }
            AmountField(
                f.amount, { f.amount = it }, "Montant", vm.data.currency, Modifier.focusRequester(focus), big = true,
                error = if (f.tried && f.cents == null) "Saisissez un montant, par exemple 12,50" else null,
            )
            Text("Catégorie", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { c ->
                    FilterChip(f.category == c.id, { f.category = c.id }, { Text("${c.emoji}  ${c.name}") })
                }
            }
            if (f.tried && f.category == null) Text(
                "Choisissez une catégorie", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
            )
            OutlinedTextField(
                f.label, { f.label = it }, Modifier.fillMaxWidth(), label = { Text("Libellé (facultatif)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            OutlinedButton({ pickDate = true }, Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Outlined.CalendarToday, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("$dateLabel : ${f.date.long()}")
            }
            extra()
            Spacer(Modifier.height(8.dp))
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(f.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { f.date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                }) { Text("Valider") }
            },
            dismissButton = { TextButton({ pickDate = false }) { Text("Annuler") } },
        ) { DatePicker(state) }
    }
    if (askDelete && onDelete != null) ConfirmDelete("Supprimer ?", deleteText, { askDelete = false }) { onDelete(); close() }
}
