package de.gamingdoodz.familienzeit.daten

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import de.gamingdoodz.familienzeit.konto.Konto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Müllkalender einrichten und aktuell halten. Die Einrichtung (Adresse, Tonnen) merkt sich dieses Handy,
 * die Termine selbst gehen wie alle anderen an die ganze Familie. Frischt sich beim Öffnen der App
 * höchstens alle paar Tage auf (monatlich, öfter wenn die bekannten Termine knapp werden, z. B. im Dezember).
 */
class Muellkalender(private val context: Context, private val konto: Konto, private val scope: CoroutineScope) {
    private val speicher = context.getSharedPreferences("muell", Context.MODE_PRIVATE)

    /** Einrichtung für die angezeigte Familie, oder null. */
    var einrichtung by mutableStateOf<Muelleinrichtung?>(null)
        private set

    /** Gerade am Abholen (für die Anzeige). */
    var laeuft by mutableStateOf(false)
        private set

    /** Fehler beim letzten automatischen Auffrischen (Satz für die Familie). */
    var fehler by mutableStateOf<String?>(null)
        private set

    private var kalender: Kalender? = null

    private val orteGeladen by lazy {
        runCatching { context.assets.open("abfall-orte.json").bufferedReader().use { Muellorte.lesen(it.readText()) } }
            .getOrDefault(Muellorte.LEER)
    }

    /** Verzeichnis der Orte (beim ersten Zugriff aus der App geladen, im Hintergrund aufrufen). */
    suspend fun orte(): Muellorte = withContext(Dispatchers.IO) { orteGeladen }

    private fun schluessel(): String? = konto.familieId?.let { "einrichtung_$it" }

    fun start(k: Kalender) {
        kalender = k
        scope.launch {
            snapshotFlow { konto.familieId }.collect { fam ->
                einrichtung = fam?.let { Muelleinrichtung.aus(speicher.getString("einrichtung_$it", null)) }
                if (fam == null) return@collect
                snapshotFlow { k.geladen }.filter { it }.first()
                val e = einrichtung ?: return@collect
                if (konto.darfSchreiben && Muell.auffrischenFaellig(e, System.currentTimeMillis())) {
                    runCatching { auffrischen() }
                } else if (konto.darfSchreiben && !speicher.getBoolean("doppelte_geprueft_$fam", false)) {
                    // Einmal für schon Eingerichtetes (vor dem Aufräumen eingerichtet)
                    runCatching { doppelteEntfernen() }.onSuccess { speicher.edit().putBoolean("doppelte_geprueft_$fam", true).apply() }
                }
            }
        }
    }

    private fun merken(e: Muelleinrichtung?) {
        val s = schluessel() ?: return
        speicher.edit().apply { if (e == null) remove(s) else putString(s, e.json()) }.apply()
        einrichtung = e
    }

    /** Termine holen (für die Vorschau beim Einrichten). */
    suspend fun abholen(q: Muellquelle): List<Abfuhr> = withContext(Dispatchers.IO) { Muellquellen.abfuhren(q) }

    /**
     * Einrichten oder ändern: Termine der gewählten Tonnen eintragen, Überholtes entfernen.
     * Gibt die Zahl der eingetragenen kommenden Abholungen zurück.
     */
    suspend fun einrichten(e: Muelleinrichtung, abfuhren: List<Abfuhr>): Int {
        val k = kalender ?: return 0
        val fam = konto.familieId ?: return 0
        val heute = LocalDate.now()
        val neu = Muell.termine(fam, e, abfuhren, heute)
        val ab = Muell.abgleichen(neu, k.daten, heute)
        if (ab.loeschen.isNotEmpty()) k.mehrereLoeschen(ab.loeschen)
        if (ab.speichern.isNotEmpty()) k.mehrereSpeichern(emptyList(), ab.speichern)
        merken(e.copy(zuletzt = System.currentTimeMillis(), bis = abfuhren.maxOfOrNull { it.tag }))
        fehler = null
        ersetzt = doppelteEntfernen()
        return neu.size
    }

    /** Zahl der alten Tonnen-Termine, die beim letzten Einrichten ersetzt wurden (für die Meldung). */
    var ersetzt = 0
        private set

    /** Alte, von Hand oder per Import eingetragene Tonnen-Termine entfernen, die jetzt doppelt wären. */
    suspend fun doppelteEntfernen(): Int {
        val k = kalender ?: return 0
        if (!konto.darfSchreiben) return 0
        val d = Muell.doppelte(k.daten)
        d.papierkorb.forEach { k.inPapierkorb(it) }
        d.serien.forEach { k.terminSpeichern(it) }
        return d.anzahl
    }

    /** Neu beim Betrieb abholen und eintragen (automatisch oder per Knopf). */
    suspend fun auffrischen(): Int {
        val e = einrichtung ?: return 0
        laeuft = true
        try {
            val abfuhren = abholen(e.quelle)
            // Neue Arten (z. B. neue Tonne im neuen Jahr) nur übernehmen, wenn sie zur Vorauswahl gehören
            val bekannt = speicher.getStringSet("bekannt_${konto.familieId}", null) ?: e.arten
            val neueArten = Muell.vorauswahl(Muell.arten(abfuhren).map { it.first }).filter { it !in bekannt }
            val mit = e.copy(arten = e.arten + neueArten)
            speicher.edit().putStringSet("bekannt_${konto.familieId}", bekannt + Muell.arten(abfuhren).map { it.first }).apply()
            return einrichten(mit, abfuhren)
        } catch (x: Exception) {
            fehler = (x as? Muellquellen.Fehler)?.satz ?: (x as? KalenderLink.Fehler)?.satz ?: "Die Termine ließen sich nicht abholen."
            throw x
        } finally {
            laeuft = false
        }
    }

    /** Alle bekannten Arten der Adresse merken (damit später nur wirklich neue dazukommen). */
    fun artenMerken(arten: Collection<String>) {
        speicher.edit().putStringSet("bekannt_${konto.familieId}", arten.toSet()).apply()
    }

    /** Müllkalender ausschalten: kommende Abholungen verschwinden, Vergangenes bleibt. */
    suspend fun entfernen() {
        val k = kalender ?: return
        val ids = Muell.kommende(k.daten).map { it.id }
        if (ids.isNotEmpty()) k.mehrereLoeschen(ids)
        merken(null)
    }
}
