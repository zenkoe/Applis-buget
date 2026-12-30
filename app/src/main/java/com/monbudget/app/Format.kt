package com.monbudget.app

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private const val NNBSP = '\u202F'

val currencies = linkedMapOf(
    "EUR" to "€", "CHF" to "CHF", "CAD" to "$", "USD" to "\$US", "GBP" to "£",
    "XOF" to "FCFA", "MAD" to "DH", "DZD" to "DA", "TND" to "DT",
)

/** 123456 -> « 1 234,56 € » */
fun money(cents: Long, currency: String, sign: Boolean = false): String {
    val digits = (abs(cents) / 100).toString().reversed().chunked(3).joinToString(NNBSP.toString()).reversed()
    val prefix = if (cents < 0) "−" else if (sign && cents > 0) "+" else ""
    // Le franc CFA n'a pas de centimes en pratique.
    val decimals = if (currency == "XOF" && cents % 100 == 0L) "" else "," + (abs(cents) % 100).toString().padStart(2, '0')
    return "$prefix$digits$decimals\u00A0${currencies[currency] ?: currency}"
}

/** Forme éditable sans symbole : 123450 -> « 1234,50 » */
fun plainAmount(cents: Long): String =
    (if (cents < 0) "-" else "") + "${abs(cents) / 100},${(abs(cents) % 100).toString().padStart(2, '0')}"

private val amountRegex = Regex("""([-−]?)(\d{0,9})(?:[.,](\d{0,2}))?""")

/** Accepte « 12 », « 12,5 », « 12.50 », « 1 234,56 » ; null si ce n'est pas un montant. */
fun parseAmount(text: String): Long? {
    val clean = text.filterNot { it.isWhitespace() || it == NNBSP || it == '\u00A0' }
    val m = amountRegex.matchEntire(clean) ?: return null
    val (sign, whole, dec) = m.destructured
    if (whole.isEmpty() && dec.isEmpty()) return null
    val cents = (whole.ifEmpty { "0" }).toLong() * 100 + dec.padEnd(2, '0').toLong()
    return if (sign.isEmpty()) cents else -cents
}

private val fr = Locale.FRANCE
private val fMonth = DateTimeFormatter.ofPattern("LLLL yyyy", fr)
private val fShortMonth = DateTimeFormatter.ofPattern("LLL", fr)
private val fDay = DateTimeFormatter.ofPattern("EEEE d MMMM", fr)
private val fDate = DateTimeFormatter.ofPattern("d MMMM yyyy", fr)
private val fShortDate = DateTimeFormatter.ofPattern("d MMM", fr)

private fun String.cap() = replaceFirstChar { it.titlecase(fr) }
fun YearMonth.title() = format(fMonth).cap()
fun YearMonth.short() = format(fShortMonth).removeSuffix(".")
private fun LocalDate.fr(f: DateTimeFormatter): String = format(f).let { if (dayOfMonth == 1) it.replaceFirst("1 ", "1er ") else it }
fun LocalDate.long(): String = fr(fDate)
fun LocalDate.short(): String = fr(fShortDate)
fun LocalDate.relative(today: LocalDate): String = when (this) {
    today -> "Aujourd’hui"
    today.minusDays(1) -> "Hier"
    today.plusDays(1) -> "Demain"
    else -> (if (year == today.year) fr(fDay) else "${fr(fDay)} $year").cap()
}
