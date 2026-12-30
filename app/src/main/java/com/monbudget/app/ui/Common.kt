package com.monbudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monbudget.app.*
import java.time.YearMonth

/** Chiffres de largeur égale : les montants s'alignent d'une ligne à l'autre. */
fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
) { Column(content = content) }

@Composable
fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(text, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    if (action != null) TextButton(onAction) { Text(action) }
}

@Composable
fun MonthPicker(month: YearMonth, onChange: (YearMonth) -> Unit) = Row(
    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
) {
    IconButton({ onChange(month.minusMonths(1)) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mois précédent") }
    Text(month.title(), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
    IconButton({ onChange(month.plusMonths(1)) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mois suivant") }
}

@Composable
fun EmojiBadge(emoji: String) = Box(
    Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).clearAndSetSemantics { },
    contentAlignment = Alignment.Center,
) { Text(emoji, fontSize = 18.sp) }

@Composable
fun MoneyRow(
    emoji: String, title: String, subtitle: String, signedCents: Long, currency: String,
    dimmed: Boolean = false, trailing: @Composable () -> Unit = {}, onClick: () -> Unit,
) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    EmojiBadge(emoji)
    Column(Modifier.weight(1f)) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (dimmed) muted else LocalContentColor.current)
        Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = muted)
    }
    Text(
        money(signedCents, currency, sign = true), maxLines = 1,
        style = MaterialTheme.typography.bodyLarge.tabular(),
        fontWeight = if (signedCents > 0) FontWeight.SemiBold else FontWeight.Normal,
        color = if (dimmed) muted else LocalContentColor.current,
    )
    trailing()
}

@Composable
fun OperationRow(op: Operation, data: AppData, subtitle: String, onClick: () -> Unit) {
    val cat = data.category(op.categoryId, op.kind)
    MoneyRow(cat.emoji, op.label.ifBlank { cat.name }, subtitle, op.signed, data.currency, onClick = onClick)
}

@Composable
fun EmptyState(text: String, button: String? = null, onClick: () -> Unit = {}) = Column(
    Modifier.fillMaxWidth().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (button != null) Button(onClick) { Text(button) }
}

@Composable
fun AmountField(
    value: String, onChange: (String) -> Unit, label: String, currency: String,
    modifier: Modifier = Modifier, error: String? = null, big: Boolean = false, allowNegative: Boolean = false,
) = OutlinedTextField(
    value, onChange, modifier.fillMaxWidth(),
    label = { Text(label) },
    suffix = { Text(currencies[currency] ?: currency) },
    isError = error != null,
    supportingText = error?.let { { Text(it) } },
    singleLine = true,
    textStyle = (if (big) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.bodyLarge).tabular(),
    // Le pavé décimal n'a pas toujours de signe moins, utile pour un découvert.
    keyboardOptions = KeyboardOptions(keyboardType = if (allowNegative) KeyboardType.Text else KeyboardType.Decimal),
)

@Composable
fun BalanceDialog(data: AppData, current: Long, onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    val text = androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(if (data.opening == null) "" else plainAmount(current))
    }
    val amount = parseAmount(text.value)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Solde du compte") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Recopiez le solde affiché aujourd’hui par votre banque. Mettez un signe moins si vous êtes à découvert.")
                AmountField(text.value, { text.value = it }, "Solde actuel", data.currency, allowNegative = true)
            }
        },
        confirmButton = { TextButton({ amount?.let(onConfirm) }, enabled = amount != null) { Text("Valider") } },
        dismissButton = { TextButton(onDismiss) { Text("Annuler") } },
    )
}
