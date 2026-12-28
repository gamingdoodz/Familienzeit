package de.gamingdoodz.familienzeit.daten

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import de.gamingdoodz.familienzeit.konto.Konto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Sicherung auf dem Handy, zusätzlich zur Sicherung auf dem Server.
 *
 * - Einmal am Tag (beim Öffnen der App) legt das Handy still eine Sicherung aller Termine und Personen an.
 *   Dazu Aufgaben (mit Haken), Essensplan und Infos. Die letzten [BEHALTEN] bleiben. Sie liegen im App-Speicher und sind damit auch in der Android-Sicherung
 *   (Google Drive) enthalten.
 * - Vor dem Wiederherstellen und vor einem großen Import wird der aktuelle Stand gesichert.
 * - Wiederherstellen holt gelöschte Termine zurück und setzt geänderte auf den alten Stand.
 *   Termine, die es damals noch nicht gab, bleiben.
 * - Eine Sicherung lässt sich als Datei speichern und auf einem anderen Handy oder in einer neuen Familie einlesen.
 */
class Sicherung(private val context: Context, private val konto: Konto, private val kalender: Kalender) {
    private val ordner get() = File(context.filesDir, de.gamingdoodz.familienzeit.konto.Familien.name("sicherungen", konto.platz)).apply { mkdirs() }

    /** Eine gespeicherte Sicherung. */
    data class Stand(val datei: File, val erstellt: Instant, val termine: Int, val personen: Int, val anlass: String)

    /** Inhalt einer Sicherung. */
    class Inhalt(
        val erstellt: Instant,
        val familie: String?,
        val familienName: String,
        val personen: List<Person>,
        val termine: List<Termin>,
        val vorlagen: List<Vorlage> = emptyList(),
        val listen: Listen = Listen(),
    )

    /** Was Wiederherstellen tun würde. */
    data class Vorschau(val zurueck: Int, val geaendert: Int, val personen: Int, val vorlagen: Int = 0, val listen: Int = 0) {
        val nichts: Boolean get() = zurueck + geaendert + personen + vorlagen + listen == 0
    }

    /** Liste der Sicherungen (neueste zuerst), für die Anzeige. */
    var staende by mutableStateOf<List<Stand>>(emptyList())
        private set

    suspend fun laden() {
        staende = withContext(Dispatchers.IO) {
            ordner.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
                .mapNotNull { f -> runCatching { kopf(f) }.getOrNull() }
                .sortedByDescending { it.erstellt }
        }
    }

    /** Einmal am Tag still sichern, sobald die Daten geladen sind (nicht die Beispielfamilie). */
    suspend fun automatisch() {
        snapshotFlow { kalender.geladen }.first { it }
        if (staende.isEmpty()) laden()
        val heute = LocalDate.now()
        if (staende.any { it.anlass == AUTOMATISCH && it.erstellt.atZone(ZoneId.systemDefault()).toLocalDate() == heute }) return
        sichern(AUTOMATISCH)
    }

    /**
     * Aktuellen Stand sichern. [anlass] steht in der Liste (automatisch, vor dem Wiederherstellen, …).
     * Gibt null zurück, wenn es nichts zu sichern gibt.
     */
    suspend fun sichern(anlass: String = VON_HAND): Stand? {
        val d = kalender.daten
        if (d.beispiel || (d.termine.isEmpty() && d.papierkorb.isEmpty() && d.personen.isEmpty() && jetzigeListen().leer)) return null
        val stand = withContext(Dispatchers.IO) {
            val jetzt = Instant.now()
            val datei = File(ordner, DATEI.format(jetzt.atZone(ZoneId.systemDefault())) + ".json")
            datei.writeText(text(anlass, jetzt))
            // Alte aufräumen: die neuesten behalten
            ordner.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
                .sortedByDescending { it.name }
                .drop(BEHALTEN)
                .forEach { it.delete() }
            kopf(datei)
        }
        laden()
        return stand
    }

    /** Aktueller Stand als Text (für "Als Datei speichern"). */
    fun text(anlass: String = VON_HAND, jetzt: Instant = Instant.now()): String {
        val d = kalender.daten
        val j = JSONObject()
            .put("app", "FamilienZeit")
            .put("version", 1)
            .put("erstellt", jetzt.toString())
            .put("anlass", anlass)
            .put("familie", konto.familieId.orEmpty())
            .put("familienName", konto.familienName)
            .put("personen", JSONArray(d.personen.map { Umwandlung.felder(it).put("id", it.id) }))
            .put("termine", JSONArray((d.termine + d.papierkorb).map { Umwandlung.felder(it).put("id", it.id) }))
            .put("vorlagen", JSONArray(d.vorlagen.filter { !it.vorschlag }.map { Umwandlung.felder(it).put("id", it.id) }))
        return Listensicherung.schreiben(jetzigeListen(), j).toString()
    }

    fun lesen(datei: File): Inhalt? = runCatching { lesen(datei.readText()) }.getOrNull()

    /** Sicherungsdatei lesen, null wenn es keine FamilienZeit-Sicherung ist. */
    fun lesen(text: String): Inhalt? = runCatching {
        val j = JSONObject(text)
        if (j.optString("app") != "FamilienZeit") return null
        Inhalt(
            erstellt = runCatching { Instant.parse(j.optString("erstellt")) }.getOrDefault(Instant.EPOCH),
            familie = j.optString("familie").ifBlank { null },
            familienName = j.optString("familienName"),
            personen = objekte(j.optJSONArray("personen")).map(Umwandlung::person),
            termine = objekte(j.optJSONArray("termine")).mapNotNull { runCatching { Umwandlung.termin(it) }.getOrNull() },
            vorlagen = objekte(j.optJSONArray("vorlagen")).mapNotNull { runCatching { Umwandlung.vorlage(it) }.getOrNull() },
            listen = Listensicherung.lesen(j),
        )
    }.getOrNull()

    /** Gehört die Sicherung zu dieser Familie (dann mit gleichen ids zurück, sonst als neue Termine)? */
    private fun gleicheFamilie(i: Inhalt) = i.familie == konto.familieId

    fun vorschau(i: Inhalt): Vorschau {
        val d = kalender.daten
        return if (gleicheFamilie(i)) {
            var zurueck = 0
            var geaendert = 0
            for (b in i.termine) {
                if (b.imPapierkorb) continue
                val jetzt = d.termin(b.id)
                when {
                    jetzt == null || jetzt.imPapierkorb -> zurueck++
                    gleich(jetzt, b) -> Unit
                    else -> geaendert++
                }
            }
            Vorschau(zurueck, geaendert, i.personen.count { d.person(it.id) == null }, fehlendeVorlagen(i).size, fehlendeListen(i).anzahl)
        } else {
            val (personen, termine) = fremdeUebernehmen(i)
            Vorschau(termine.size, 0, personen.count { p -> d.personen.none { it.id == p.id } }, fehlendeVorlagen(i).size, fehlendeListen(i).anzahl)
        }
    }

    /** Sicherung zurückspielen. Vorher wird der aktuelle Stand gesichert (damit es rückgängig geht). */
    suspend fun wiederherstellen(i: Inhalt): Vorschau {
        val v = vorschau(i)
        if (v.nichts) return v
        sichern(VOR_WIEDERHERSTELLEN)
        val d = kalender.daten
        // Eine Zuordnung für Termine und Listen (neue Personen bekommen sonst jedes Mal andere ids)
        val fremd = if (gleicheFamilie(i)) null else fremde(i)
        val listen = fehlendeListen(i, fremd)
        if (gleicheFamilie(i)) {
            val personen = i.personen.filter { d.person(it.id) == null }.map { it.copy(nutzer = null) }
            val termine = i.termine.filter { b ->
                if (b.imPapierkorb) return@filter false
                val jetzt = d.termin(b.id)
                jetzt == null || jetzt.imPapierkorb || !gleich(jetzt, b)
            }
            kalender.mehrereSpeichern(personen, termine)
        } else {
            val personen = fremd!!.personen
            val termine = fremd.termine
            kalender.mehrereSpeichern(personen.filter { p -> d.personen.none { it.id == p.id } }, termine)
        }
        if (!listen.leer) kalender.listenAnlegen(listen)
        // Fehlende Vorlagen (wenige, darum einzeln). In einer anderen Familie als neue, ohne Personen.
        for (vl in fehlendeVorlagen(i)) {
            runCatching { kalender.vorlageSpeichern(if (gleicheFamilie(i)) vl else vl.copy(id = "", personen = emptyList(), bringt = null, holtAb = null)) }
        }
        return v
    }

    /**
     * Sicherung einer anderen Familie (oder von vor der Familie): Personen nach Namen zuordnen oder neu anlegen,
     * Termine als neue Termine, schon vorhandene weglassen.
     */
    private fun fremdeUebernehmen(i: Inhalt): Pair<List<Person>, List<Termin>> = fremde(i).let { it.personen to it.termine }

    private class Fremd(val personen: List<Person>, val termine: List<Termin>, val zuordnung: Map<String, String>)

    private fun fremde(i: Inhalt): Fremd {
        val d = kalender.daten
        val vorhanden = if (d.beispiel) Kalenderdaten.LEER else d
        val nachName = vorhanden.personen.associateBy { it.name.trim().lowercase() }
        val zuordnung = HashMap<String, String>()
        val personen = i.personen.map { p ->
            val da = nachName[p.name.trim().lowercase()]
            val neu = da ?: p.copy(id = Kalender.neueId(), nutzer = null)
            zuordnung[p.id] = neu.id
            neu
        }
        val schonDa = HashSet<String>()
        val termine = i.termine.filter { !it.imPapierkorb }.mapNotNull { t ->
            val k = Uebernahme.schluessel(t)
            if (!schonDa.add(k) || vorhanden.amRoh(t.beginn).any { Uebernahme.schluessel(it) == k }) return@mapNotNull null
            t.copy(
                id = "",
                personen = t.personen.mapNotNull { zuordnung[it] },
                bringt = t.bringt?.let { zuordnung[it] },
                holtAb = t.holtAb?.let { zuordnung[it] },
                erstelltVon = null, erstelltAm = null, geaendertVon = null, geaendertAm = null,
                geteiltIn = emptyMap(), kopie = false, kopieZurueckgezogen = false,
            )
        }
        return Fremd(personen, termine, zuordnung)
    }

    private fun jetzigeListen() = Listen(kalender.aufgaben, kalender.haken, kalender.essen, kalender.infos)

    /**
     * Aufgaben, Gerichte und Infos aus der Sicherung, die jetzt fehlen (mit neuen ids). Personen: in derselben
     * Familie gleiche ids (auch die, die gerade mit zurückkommen), sonst nach Namen wie bei den Terminen.
     */
    private fun fehlendeListen(i: Inhalt, fremd: Fremd? = null): Listen {
        if (i.listen.leer) return Listen()
        val person: (String) -> String? = if (gleicheFamilie(i)) {
            val bekannt = (kalender.daten.personen.map { it.id } + i.personen.map { it.id }).toSet()
            ({ id -> id.takeIf { it in bekannt } })
        } else {
            val z = (fremd ?: fremde(i)).zuordnung
            ({ id -> z[id] })
        }
        return Listensicherung.fehlende(i.listen, jetzigeListen(), person) { Kalender.neueId() }
    }

    /** Vorlagen aus der Sicherung, die es jetzt nicht mehr gibt (gleiche id bzw. gleicher Titel). */
    private fun fehlendeVorlagen(i: Inhalt): List<Vorlage> {
        val jetzt = kalender.daten.vorlagen.filter { !it.vorschlag }
        return if (gleicheFamilie(i)) {
            i.vorlagen.filter { b -> jetzt.none { it.id == b.id } }
        } else {
            i.vorlagen.filter { b -> jetzt.none { it.titel.trim().equals(b.titel.trim(), ignoreCase = true) } }
        }
    }

    private fun gleich(a: Termin, b: Termin) = Umwandlung.felder(a).toString() == Umwandlung.felder(b).toString()

    /** Nur die Eckdaten lesen (für die Liste). */
    private fun kopf(f: File): Stand {
        val j = JSONObject(f.readText())
        return Stand(
            datei = f,
            erstellt = Instant.parse(j.getString("erstellt")),
            termine = j.optJSONArray("termine")?.let { a -> objekte(a).count { it.optString("deleted_at").isBlank() } } ?: 0,
            personen = j.optJSONArray("personen")?.length() ?: 0,
            anlass = j.optString("anlass", AUTOMATISCH),
        )
    }

    private fun objekte(a: JSONArray?): List<JSONObject> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it) }

    companion object {
        const val BEHALTEN = 10
        const val AUTOMATISCH = "automatisch"
        const val VON_HAND = "von Hand"
        const val VOR_WIEDERHERSTELLEN = "vor dem Wiederherstellen"
        const val VOR_IMPORT = "vor dem Import"
        private val DATEI = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss")
    }
}
