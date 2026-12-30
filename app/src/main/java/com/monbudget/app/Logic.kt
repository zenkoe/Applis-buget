package com.monbudget.app

import java.time.LocalDate
import java.time.YearMonth

data class MonthTotals(val month: YearMonth, val income: Long, val expense: Long) {
    val net get() = income - expense
}

fun AppData.category(id: String, kind: Kind): Category =
    categories.find { it.id == id }
        ?: categories.find { it.id == if (kind == Kind.INCOME) OTHER_INCOME else OTHER_EXPENSE }
        ?: defaultCategories.first { it.id == if (kind == Kind.INCOME) OTHER_INCOME else OTHER_EXPENSE }

fun AppData.operationsIn(month: YearMonth): List<Operation> =
    operations.filter { YearMonth.from(it.date) == month }.sortedByDescending { it.date }

fun AppData.totals(month: YearMonth): MonthTotals {
    val ops = operationsIn(month)
    return MonthTotals(
        month,
        income = ops.filter { it.kind == Kind.INCOME }.sumOf { it.cents },
        expense = ops.filter { it.kind == Kind.EXPENSE }.sumOf { it.cents },
    )
}

fun AppData.spentByCategory(month: YearMonth): Map<String, Long> =
    operationsIn(month).filter { it.kind == Kind.EXPENSE }
        .groupBy { category(it.categoryId, Kind.EXPENSE).id }
        .mapValues { (_, ops) -> ops.sumOf { it.cents } }

/** Échéances actives pas encore enregistrées, jusqu'à [until] inclus. */
fun AppData.upcoming(until: LocalDate): List<Recurring> = recurrings.filter { it.active }
    .flatMap { r -> generateSequence(r) { it.advanced() }.takeWhile { it.next <= until }.toList() }
    .sortedBy { it.next }

/** Solde à une date, échéances à venir comprises. */
fun AppData.balanceAt(date: LocalDate): Long =
    (opening ?: 0) + operations.filter { it.date <= date }.sumOf { it.signed } + upcoming(date).sumOf { it.signed }

/** Règle le solde de départ pour que le solde d'aujourd'hui soit exactement [target]. */
fun AppData.withBalance(target: Long, today: LocalDate): AppData =
    copy(opening = target - operations.filter { it.date <= today }.sumOf { it.signed })

/** Transforme en opérations toutes les échéances arrivées à date. */
fun AppData.applyDue(today: LocalDate): AppData {
    val created = mutableListOf<Operation>()
    val updated = recurrings.map { start ->
        var r = start
        while (r.active && r.next <= today) {
            created += Operation(
                kind = r.kind, cents = r.cents, label = r.label,
                categoryId = r.categoryId, date = r.next, recurringId = r.id,
            )
            r = r.advanced()
        }
        r
    }
    return if (created.isEmpty()) this else copy(operations = operations + created, recurrings = updated)
}

/** Pause ou reprise. À la reprise, les échéances manquées pendant la pause sont sautées. */
fun Recurring.toggled(today: LocalDate): Recurring =
    if (active) copy(active = false)
    else generateSequence(copy(active = true)) { it.advanced() }.first { it.next >= today }

fun AppData.withoutCategory(id: String): AppData {
    if (id == OTHER_EXPENSE || id == OTHER_INCOME) return this
    val cat = categories.find { it.id == id } ?: return this
    val other = if (cat.kind == Kind.INCOME) OTHER_INCOME else OTHER_EXPENSE
    return copy(
        categories = categories - cat,
        operations = operations.map { if (it.categoryId == id) it.copy(categoryId = other) else it },
        recurrings = recurrings.map { if (it.categoryId == id) it.copy(categoryId = other) else it },
    )
}

fun AppData.toCsv(): String = buildString {
    append('\uFEFF').append("Date;Type;Catégorie;Libellé;Montant\r\n")
    operations.sortedBy { it.date }.forEach { op ->
        val cells = listOf(
            op.date.toString(),
            if (op.kind == Kind.INCOME) "Revenu" else "Dépense",
            csvText(category(op.categoryId, op.kind).name),
            csvText(op.label),
            plainAmount(op.signed),
        )
        append(cells.joinToString(";")).append("\r\n")
    }
}

/** L'apostrophe évite qu'un tableur prenne un libellé pour une formule. */
private fun csvText(s: String): String {
    val safe = if (s.firstOrNull() in listOf('=', '+', '-', '@')) "'$s" else s
    return "\"" + safe.replace("\"", "\"\"") + "\""
}
