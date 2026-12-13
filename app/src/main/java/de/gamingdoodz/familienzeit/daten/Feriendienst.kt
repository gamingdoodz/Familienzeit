package de.gamingdoodz.familienzeit.daten

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Server
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/**
 * Feiertage und Schulferien für den Kalender.
 *
 * Feiertage rechnet das Handy selbst aus. Die Schulferien liegen der App bei (`assets/ferien.json`,
 * Quelle OpenHolidays API, ODbL 1.0). Neue Ferientermine holt sie sparsam vom eigenen Server:
 * höchstens einmal im Monat ein kleiner Aufruf, der nur dann Daten schickt, wenn es wirklich neue gibt.
 *
 * Das Bundesland gilt für die ganze Familie (legt der Ersteller fest). Ohne Familie wählt man es nur für dieses Handy.
 */
class Feriendienst(
    private val context: Context,
    private val konto: Konto,
    private val einstellungen: Einstellungen,
    private val scope: CoroutineScope,
) {
    private val speicher = context.getSharedPreferences("ferien", Context.MODE_PRIVATE)
    private val datei = File(context.filesDir, "ferien.json")

    var tabelle by mutableStateOf(Ferientabelle.LEER)
        private set

    /** Bundesland, das gerade gilt: das der Familie, sonst das auf diesem Handy gewählte. */
    val bundesland: Bundesland?
        get() = if (konto.hatFamilie) konto.bundesland else einstellungen.bundesland

    fun start(kalender: Kalender) {
        scope.launch {
            tabelle = withContext(Dispatchers.IO) { laden() }
            launch { runCatching { pruefen() } }
            snapshotFlow {
                Triple(bundesland, einstellungen.feiertageZeigen to einstellungen.ferienZeigen, tabelle)
            }.collect { (land, zeigen, t) ->
                kalender.besondereSetzen(
                    BesondereTage(
                        land = land,
                        feiertage = zeigen.first,
                        ferien = if (zeigen.second && land != null) t.von(land) else emptyList(),
                    ),
                )
            }
        }
        // Familie neu gegründet: das vorher auf dem Handy gewählte Bundesland für die Familie übernehmen
        scope.launch {
            snapshotFlow { Triple(konto.familieId, konto.istErsteller, konto.bundesland) }.collect { (fam, ersteller, land) ->
                val eigenes = einstellungen.bundesland
                if (fam != null && ersteller && land == null && eigenes != null && !speicher.getBoolean("uebernommen_$fam", false)) {
                    runCatching { konto.bundeslandAendern(eigenes) }.onSuccess {
                        speicher.edit().putBoolean("uebernommen_$fam", true).apply()
                    }
                }
            }
        }
    }

    /** Beigelegte oder geladene Daten, je nachdem welche weiter reichen. */
    private fun laden(): Ferientabelle {
        val beigelegt = runCatching {
            context.assets.open("ferien.json").bufferedReader().use { Ferientabelle.lesen(it.readText()) }
        }.getOrDefault(Ferientabelle.LEER)
        val geladen = runCatching { if (datei.exists()) Ferientabelle.lesen(datei.readText()) else null }.getOrNull()
            ?: return beigelegt
        val b = beigelegt.bis ?: LocalDate.MIN
        val g = geladen.bis ?: LocalDate.MIN
        return if (g.isBefore(b)) beigelegt else geladen
    }

    /** Höchstens einmal im Monat beim Server nach neuen Ferienterminen fragen. */
    private suspend fun pruefen() {
        val jetzt = System.currentTimeMillis()
        if (jetzt - speicher.getLong(ZULETZT, 0L) < 30L * 24 * 60 * 60 * 1000) return
        val stand = tabelle.stand
        val antwort = Server.datei("/api/familienzeit/ferien?stand=" + Server.kodiert(stand)) ?: return
        speicher.edit().putLong(ZULETZT, jetzt).apply()
        if (antwort.isEmpty()) return // nichts Neues
        val text = antwort.decodeToString()
        val neu = runCatching { Ferientabelle.lesen(text) }.getOrNull() ?: return
        if (neu.stand == stand) return
        withContext(Dispatchers.IO) {
            val tmp = File(datei.path + ".neu")
            tmp.writeText(text)
            tmp.renameTo(datei)
        }
        tabelle = neu
    }

    private companion object {
        const val ZULETZT = "zuletzt_geprueft"
    }
}
