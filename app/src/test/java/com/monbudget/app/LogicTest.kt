package com.monbudget.app

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class LogicTest {
    private val today = LocalDate.of(2026, 12, 15)
    private fun op(cents: Long, date: LocalDate = today, kind: Kind = Kind.EXPENSE, cat: String = "groceries") =
        Operation(kind = kind, cents = cents, label = "x", categoryId = cat, date = date)
    private fun rec(cents: Long, next: LocalDate, kind: Kind = Kind.EXPENSE, day: Int = next.dayOfMonth, every: Int = 1) =
        Recurring(kind = kind, cents = cents, label = "r", categoryId = "bills", day = day, next = next, everyMonths = every)

    @Test fun montants() {
        assertEquals(1250L, parseAmount("12,5"))
        assertEquals(1250L, parseAmount("12.50"))
        assertEquals(123456L, parseAmount("1\u202F234,56"))
        assertEquals(50L, parseAmount(",5"))
        assertEquals(-4200L, parseAmount("-42"))
        listOf("", ",", "-", "abc", "1,234", "1,2,3").forEach { assertNull(it, parseAmount(it)) }
        assertEquals("1\u202F234\u202F567,05\u00A0€", money(123456705, "EUR"))
        assertEquals("−0,50\u00A0€", money(-50, "EUR"))
        listOf(0L, 5L, 100L, -99999L).forEach { assertEquals(it, parseAmount(plainAmount(it))) }
    }

    @Test fun dates() {
        assertEquals("1er janvier 2027", LocalDate.of(2027, 1, 1).long())
        assertEquals("Vendredi 1er janvier 2027", LocalDate.of(2027, 1, 1).relative(today))
        assertEquals("21 déc.", LocalDate.of(2026, 12, 21).short())
        assertEquals("Hier", today.minusDays(1).relative(today))
    }

    @Test fun `le solde saisi est celui affiche, puis suit les operations`() {
        val d = AppData(operations = listOf(op(1000), op(500, today.plusDays(3)))).withBalance(100_00, today)
        assertEquals(100_00, d.balanceAt(today))
        assertEquals(95_00, d.balanceAt(today.plusDays(3)))
        assertEquals(80_00, d.copy(operations = d.operations + op(20_00)).balanceAt(today))
    }

    @Test fun `le 31 du mois passe au 28 fevrier puis revient au 31`() {
        val dates = generateSequence(rec(1, LocalDate.of(2027, 1, 31))) { it.advanced() }.map { it.next }.take(4).toList()
        assertEquals(listOf("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30"), dates.map { it.toString() })
    }

    @Test fun `les echeances dues sont ajoutees une seule fois`() {
        val d = AppData(recurrings = listOf(rec(10_00, LocalDate.of(2026, 10, 5)))).applyDue(today)
        assertEquals(listOf("2026-10-05", "2026-11-05", "2026-12-05"), d.operations.map { it.date.toString() })
        assertEquals("2027-01-05", d.recurrings[0].next.toString())
        assertSame(d, d.applyDue(today))
    }

    @Test fun `le solde prevu est identique avant et apres enregistrement des echeances`() {
        val end = LocalDate.of(2027, 1, 31)
        val d = AppData(opening = 500_00, recurrings = listOf(
            rec(100_00, LocalDate.of(2026, 12, 20)),
            rec(2000_00, LocalDate.of(2026, 12, 28), Kind.INCOME),
            rec(300_00, LocalDate.of(2027, 1, 10), every = 12),
        ))
        assertEquals(500_00 - 200_00 + 4000_00 - 300_00L, d.balanceAt(end))
        assertEquals(d.balanceAt(end), d.applyDue(LocalDate.of(2027, 1, 5)).balanceAt(end))
    }

    @Test fun `une pause saute les echeances manquees`() {
        val paused = rec(1, LocalDate.of(2026, 9, 10)).toggled(today)
        assertEquals(0, AppData(recurrings = listOf(paused)).applyDue(today).operations.size)
        assertEquals("2027-01-10", paused.toggled(today).next.toString())
    }

    @Test fun `supprimer une categorie garde ses operations`() {
        val d = AppData(operations = listOf(op(700))).withoutCategory("groceries")
        assertEquals(mapOf(OTHER_EXPENSE to 700L), d.spentByCategory(YearMonth.from(today)))
        assertEquals(d, d.withoutCategory(OTHER_EXPENSE))
    }

    @Test fun `sauvegarde relue a l'identique et csv`() {
        val d = AppData(opening = 1, operations = listOf(op(1234).copy(label = "=A1;\"x\"")), recurrings = listOf(rec(5, today)))
        assertEquals(d, budgetJson.decodeFromString<AppData>(budgetJson.encodeToString(d)))
        assertTrue(d.toCsv().contains("2026-12-15;Dépense;\"Courses\";\"'=A1;\"\"x\"\"\";-12,34\r\n"))
    }

    /** Le même fichier et les mêmes nombres sont vérifiés côté web dans web/logic.test.mjs. */
    @Test fun `sauvegarde commune avec la version web`() {
        val d = budgetJson.decodeFromString<AppData>(java.io.File("../web/exemple-sauvegarde.json").readText())
        assertEquals(1107_11, d.balanceAt(LocalDate.of(2026, 12, 31)))
        assertEquals(4127_03, d.balanceAt(LocalDate.of(2027, 3, 31)))
        assertEquals(12, d.applyDue(LocalDate.of(2027, 3, 31)).operations.size)
        // Réécrit par Android, le fichier garde exactement le même contenu.
        assertEquals(java.io.File("../web/exemple-sauvegarde.json").readText().trim(), budgetJson.encodeToString(d))
    }
}
