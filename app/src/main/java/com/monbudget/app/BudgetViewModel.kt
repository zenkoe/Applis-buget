package com.monbudget.app

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import java.time.YearMonth

enum class Tab { HOME, OPERATIONS, BUDGETS, RECURRING }

sealed interface Screen {
    data object Main : Screen
    data object Settings : Screen
    data class EditOperation(val op: Operation?) : Screen
    data class EditRecurring(val rec: Recurring?) : Screen
}

class BudgetViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app.filesDir)

    var today: LocalDate by mutableStateOf(now())
        private set
    var data by mutableStateOf(store.load())
        private set
    var month: YearMonth by mutableStateOf(YearMonth.from(today))
    var tab by mutableStateOf(Tab.HOME)
    var screen: Screen by mutableStateOf(Screen.Main)
    var message by mutableStateOf<String?>(null)
    var pendingImport by mutableStateOf<AppData?>(null)

    init {
        if (store.damaged) message = "Vos données étaient illisibles. Restaurez une sauvegarde dans les réglages."
        update { this }
    }

    /** À chaque retour dans l'application : la date a pu changer. */
    fun refresh() {
        val d = now()
        if (d != today) {
            if (month == YearMonth.from(today)) month = YearMonth.from(d)
            today = d
        }
        update { this }
    }

    fun update(change: AppData.() -> AppData) {
        val new = data.change().applyDue(today)
        if (new == data) return
        data = new
        store.save(new) { message = "Enregistrement impossible : la mémoire du téléphone est peut-être pleine." }
    }

    fun saveOperation(op: Operation) = update { copy(operations = operations.filterNot { it.id == op.id } + op) }
    fun deleteOperation(id: String) = update { copy(operations = operations.filterNot { it.id == id }) }
    fun saveRecurring(r: Recurring) = update {
        copy(recurrings = if (recurrings.any { it.id == r.id }) recurrings.map { if (it.id == r.id) r else it } else recurrings + r)
    }
    fun deleteRecurring(id: String) = update { copy(recurrings = recurrings.filterNot { it.id == id }) }
    fun saveCategory(c: Category) = update {
        copy(categories = if (categories.any { it.id == c.id }) categories.map { if (it.id == c.id) c else it } else categories + c)
    }

    fun exportTo(uri: Uri, csv: Boolean) {
        val snapshot = data
        viewModelScope.launch {
            message = try {
                withContext(Dispatchers.IO) {
                    val text = if (csv) snapshot.toCsv() else budgetJson.encodeToString(snapshot)
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!
                        .use { it.write(text.encodeToByteArray()) }
                }
                if (csv) "Tableau exporté." else "Sauvegarde enregistrée."
            } catch (e: Exception) {
                "L’export a échoué. Choisissez un autre emplacement."
            }
        }
    }

    fun readBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                pendingImport = withContext(Dispatchers.IO) {
                    val text = getApplication<Application>().contentResolver.openInputStream(uri)!!
                        .use { it.readBytes().decodeToString() }
                    // Sans ces clés, n'importe quel objet JSON passerait pour une sauvegarde vide.
                    require("\"operations\"" in text && "\"categories\"" in text)
                    budgetJson.decodeFromString<AppData>(text)
                }
            } catch (e: Exception) {
                message = "Ce fichier n’est pas une sauvegarde de Mon Budget."
            }
        }
    }

    fun confirmImport() {
        pendingImport?.let { imported ->
            update { imported }
            message = "Sauvegarde restaurée."
        }
        pendingImport = null
    }

    companion object {
        /** Remplaçable dans les tests. */
        var now: () -> LocalDate = { LocalDate.now() }
    }
}
