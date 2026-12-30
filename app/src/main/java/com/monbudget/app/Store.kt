package com.monbudget.app

import android.util.AtomicFile
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors

val budgetJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

/** Un seul fichier JSON dans le stockage privé de l'application, réécrit de façon atomique. */
class Store(private val dir: File) {
    private val file = AtomicFile(File(dir, "budget.json"))

    /** Vrai si le dernier fichier était illisible ; il est alors conservé à côté, jamais écrasé. */
    var damaged = false
        private set

    /** Attend les écritures en cours : AtomicFile efface une écriture inachevée quand on lit en même temps. */
    fun load(): AppData = io.submit(Callable { read() }).get()

    private fun read(): AppData {
        if (!file.baseFile.exists() && !File(dir, "budget.json.bak").exists()) return AppData()
        return try {
            budgetJson.decodeFromString<AppData>(file.readFully().decodeToString())
        } catch (e: Exception) {
            damaged = true
            file.baseFile.renameTo(File(dir, "budget-illisible-${System.currentTimeMillis()}.json"))
            AppData()
        }
    }

    fun save(data: AppData, onError: () -> Unit) {
        io.execute {
            var out: java.io.FileOutputStream? = null
            try {
                out = file.startWrite()
                out.write(budgetJson.encodeToString(data).encodeToByteArray())
                file.finishWrite(out)
            } catch (e: Exception) {
                out?.let(file::failWrite)
                onError()
            }
        }
    }

    private companion object {
        /** Une seule file pour tout le processus, même si l'écran est fermé puis rouvert aussitôt. */
        val io = Executors.newSingleThreadExecutor()
    }
}
