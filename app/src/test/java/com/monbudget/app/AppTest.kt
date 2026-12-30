package com.monbudget.app

import android.app.Application
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.serialization.encodeToString
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "fr-rFR-w393dp-h851dp-xhdpi")
class AppTest {
    @get:Rule(order = 0) val clock = object : ExternalResource() {
        override fun before() {
            androidx.test.espresso.IdlingPolicies.setMasterPolicyTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            BudgetViewModel.now = { LocalDate.of(2026, 12, 15) } }
    }
    @get:Rule(order = 1) val ui = createAndroidComposeRule<MainActivity>()
    private val vm get() = androidx.lifecycle.ViewModelProvider(ui.activity)[BudgetViewModel::class.java]

    @OptIn(ExperimentalRoborazziApi::class)
    private fun shot(name: String) {
        ui.waitForIdle()
        captureScreenRoboImage("build/shots/$name.png")
    }
    private fun type(field: String, text: String) =
        ui.onNodeWithText(field).performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(text)) }
    private fun tab(name: String) = ui.onNode(hasText(name) and hasClickAction() and isSelectable()).performClick()

    @Test fun parcoursPremiereUtilisation() {
        shot("01-vide")
        // Robolectric n'atteint jamais le repos avec un champ de texte dans un dialogue, même vide de notre code :
        // les dialogues « Solde » et « Catégorie » sont vérifiés sur émulateur.
        ui.runOnUiThread { vm.update { withBalance(1250_40, vm.today) } }
        ui.onNodeWithText("1\u202F250,40\u00A0€").assertExists()

        ui.onNodeWithContentDescription("Ajouter une opération").performClick()
        ui.onNodeWithText("Enregistrer").performClick()
        ui.onNodeWithText("Saisissez un montant, par exemple 12,50").assertExists()
        shot("03-erreur")
        type("Montant", "50,40")
        ui.onNodeWithText("🛒  Courses").performClick()
        type("Libellé (facultatif)", "Marché")
        ui.onNodeWithText("Enregistrer").performClick()
        assertEquals(1200_00, vm.data.balanceAt(vm.today))

        // Limite de budget, puis dépassement.
        tab("Budgets")
        ui.runOnUiThread { vm.saveCategory(vm.data.category("groceries", Kind.EXPENSE).copy(limit = 40_00)) }
        ui.onNodeWithText("Limite de 40,00\u00A0€ dépassée de 10,40\u00A0€").assertExists()

        tab("Échéances")
        shot("05-echeances-vide")
        ui.onNodeWithContentDescription("Ajouter une échéance").performClick()
        type("Montant", "9,99")
        ui.onNodeWithText("💡  Factures et abonnements").performClick()
        shot("06-echeance")
        ui.onNodeWithText("Enregistrer").performClick()
        assertEquals(1190_01, vm.data.balanceAt(vm.today))
        assertEquals(LocalDate.of(2027, 1, 15), vm.data.recurrings.single().next)

        // Modifier puis supprimer.
        tab("Opérations")
        ui.onNodeWithText("Marché").performClick()
        type("Montant", "60")
        ui.onNodeWithText("Enregistrer").performClick()
        assertEquals(1180_41, vm.data.balanceAt(vm.today))
        ui.onNodeWithText("Marché").performClick()
        ui.onNodeWithContentDescription("Supprimer").performClick()
        ui.onNodeWithText("Supprimer").performClick()
        assertEquals(1240_41, vm.data.balanceAt(vm.today))

        // Tout est relu depuis le disque.
        val dir = ApplicationProvider.getApplicationContext<Application>().filesDir
        assertEquals(vm.data, Store(dir).load())
    }

    private fun sample(): AppData {
        val ops = mutableListOf<Operation>()
        fun add(m: Int, d: Int, euros: Double, label: String, cat: String, k: Kind = Kind.EXPENSE) {
            ops += Operation(kind = k, cents = Math.round(euros * 100), label = label, categoryId = cat, date = LocalDate.of(2026, m, d))
        }
        for (m in 7..12) {
            add(m, 1, 2140.0, "Salaire", "salary", Kind.INCOME)
            add(m, 3, 720.0, "Loyer", "housing")
            add(m, 6, 180.0 + m * 14, "Supermarché", "groceries")
            add(m, 9, 64.9, "Électricité", "bills")
            add(m, 11, 40.0 + (m % 3) * 160, "Sortie", "leisure")
        }
        add(12, 14, 52.35, "Plein d’essence", "transport")
        add(12, 14, 38.5, "Déjeuner en famille", "restaurants")
        add(12, 15, 23.9, "Mutuelle", "benefits", Kind.INCOME)
        val limits = mapOf("groceries" to 380_00L, "leisure" to 30_00L, "transport" to 150_00L, "restaurants" to 90_00L)
        return AppData(
            opening = 640_00, operations = ops,
            categories = defaultCategories.map { it.copy(limit = limits[it.id] ?: 0) },
            recurrings = listOf(
                Recurring(kind = Kind.EXPENSE, cents = 720_00, label = "Loyer", categoryId = "housing", day = 3, next = LocalDate.of(2027, 1, 3)),
                Recurring(kind = Kind.INCOME, cents = 2140_00, label = "Salaire", categoryId = "salary", day = 1, next = LocalDate.of(2027, 1, 1)),
                Recurring(kind = Kind.EXPENSE, cents = 29_99, label = "Internet", categoryId = "bills", day = 20, next = LocalDate.of(2026, 12, 20)),
                Recurring(kind = Kind.EXPENSE, cents = 412_00, label = "Assurance auto", categoryId = "transport", day = 2, next = LocalDate.of(2027, 3, 2), everyMonths = 12),
                Recurring(kind = Kind.EXPENSE, cents = 25_00, label = "Salle de sport", categoryId = "leisure", day = 5, next = LocalDate.of(2026, 9, 5), active = false),
            ),
        )
    }

    private fun tour(prefix: String) {
        ui.runOnUiThread { vm.update { sample() } }
        shot("$prefix-accueil")
        val november = hasContentDescription("Novembre 2026", substring = true)
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(november)
        ui.onNode(november).performClick()
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        ui.onNodeWithText("Solde au 30 novembre 2026").assertExists()
        ui.runOnUiThread { vm.month = java.time.YearMonth.of(2026, 12) }
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Dernières opérations"))
        shot("$prefix-accueil-bas")
        tab("Opérations"); shot("$prefix-operations")
        type("Rechercher une opération", "sortie")
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Samedi 11 juillet"))
        ui.onAllNodesWithText("Supermarché").assertCountEquals(0)
        tab("Budgets"); shot("$prefix-budgets")
        tab("Échéances"); shot("$prefix-echeances")
        ui.onNodeWithContentDescription("Réglages").performClick(); shot("$prefix-reglages")
    }

    @Test fun visiteClair() = tour("clair")
    @Test @Config(qualifiers = "+night") fun visiteSombre() = tour("sombre")
    /** Petit téléphone et très gros caractères. */
    @Test @Config(qualifiers = "fr-rFR-w320dp-h640dp-xhdpi", fontScale = 1.5f) fun visiteGrosTexte() = tour("gros")

    @Test fun sauvegardeEtRestauration() {
        ui.runOnUiThread { vm.update { sample() } }
        val before = vm.data
        val f = File(ui.activity.cacheDir, "s.json")
        ui.runOnUiThread { vm.exportTo(Uri.fromFile(f), csv = false) }
        ui.waitUntil(5000) { vm.message == "Sauvegarde enregistrée." || f.length() > 0 && !vm.message.isNullOrEmpty() }
        ui.runOnUiThread { vm.update { AppData() }; vm.screen = Screen.Settings; vm.readBackup(Uri.fromFile(f)) }
        ui.waitUntil(5000) { vm.pendingImport != null }
        shot("07-restaurer")
        ui.onNodeWithText("Restaurer").performClick()
        assertEquals(before, vm.data)

        f.writeText("{\"autre\":1}")
        ui.runOnUiThread { vm.readBackup(Uri.fromFile(f)) }
        ui.waitUntil(5000) { vm.message?.contains("n’est pas une sauvegarde") == true }
        assertNull(vm.pendingImport)
        assertEquals(before, vm.data)
    }

    /** Fermer puis rouvrir l'application juste après une saisie ne doit jamais perdre cette saisie. */
    @Test fun relectureImmediateApresEcriture() {
        val dir = File(ui.activity.cacheDir, "rapide").apply { mkdirs() }
        repeat(300) { i ->
            val data = sample().copy(opening = i.toLong())
            Store(dir).save(data) { fail("écriture") }
            assertEquals(data, Store(dir).load())
        }
    }

    @Test fun fichierIllisibleConserve() {
        val dir = File(ui.activity.cacheDir, "store").apply { mkdirs() }
        File(dir, "budget.json").writeText("{cassé")
        val s = Store(dir)
        assertEquals(AppData(), s.load())
        assertTrue(s.damaged)
        assertEquals("{cassé", dir.listFiles()!!.single { it.name.startsWith("budget-illisible") }.readText())
    }
}
