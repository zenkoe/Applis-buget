package com.monbudget.app

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

@Serializable
enum class Kind { EXPENSE, INCOME }

/** Tous les montants sont des centimes positifs ; le signe vient de [Kind]. */
@Serializable
data class Category(
    val id: String = newId(),
    val name: String,
    val emoji: String,
    val kind: Kind,
    /** Budget mensuel, 0 = pas de limite. */
    val limit: Long = 0,
)

@Serializable
data class Operation(
    val id: String = newId(),
    val kind: Kind,
    val cents: Long,
    val label: String,
    val categoryId: String,
    @Serializable(LocalDateSerializer::class) val date: LocalDate,
    val recurringId: String? = null,
) {
    val signed: Long get() = if (kind == Kind.INCOME) cents else -cents
}

@Serializable
data class Recurring(
    val id: String = newId(),
    val kind: Kind,
    val cents: Long,
    val label: String,
    val categoryId: String,
    /** Jour voulu (1-31), ramené au dernier jour des mois plus courts. */
    val day: Int,
    /** Prochaine échéance pas encore enregistrée. */
    @Serializable(LocalDateSerializer::class) val next: LocalDate,
    val everyMonths: Int = 1,
    val active: Boolean = true,
) {
    val signed: Long get() = if (kind == Kind.INCOME) cents else -cents

    fun advanced(): Recurring {
        val m = YearMonth.from(next).plusMonths(everyMonths.coerceAtLeast(1).toLong())
        return copy(next = m.atDay(day.coerceIn(1, m.lengthOfMonth())))
    }
}

@Serializable
data class AppData(
    val version: Int = 1,
    /** Solde avant la première opération ; null tant que l'utilisateur ne l'a pas indiqué. */
    val opening: Long? = null,
    val currency: String = "EUR",
    val categories: List<Category> = defaultCategories,
    val operations: List<Operation> = emptyList(),
    val recurrings: List<Recurring> = emptyList(),
)

const val OTHER_EXPENSE = "other-expense"
const val OTHER_INCOME = "other-income"

fun newId(): String = UUID.randomUUID().toString()

val defaultCategories = listOf(
    Category("housing", "Logement", "🏠", Kind.EXPENSE),
    Category("groceries", "Courses", "🛒", Kind.EXPENSE),
    Category("transport", "Transport", "🚗", Kind.EXPENSE),
    Category("bills", "Factures et abonnements", "💡", Kind.EXPENSE),
    Category("restaurants", "Restaurants", "🍽️", Kind.EXPENSE),
    Category("leisure", "Loisirs", "🎬", Kind.EXPENSE),
    Category("health", "Santé", "💊", Kind.EXPENSE),
    Category("clothes", "Vêtements", "👕", Kind.EXPENSE),
    Category("savings", "Épargne", "🐷", Kind.EXPENSE),
    Category(OTHER_EXPENSE, "Autre", "📦", Kind.EXPENSE),
    Category("salary", "Salaire", "💼", Kind.INCOME),
    Category("benefits", "Aides et remboursements", "🤝", Kind.INCOME),
    Category(OTHER_INCOME, "Autre revenu", "💰", Kind.INCOME),
)
