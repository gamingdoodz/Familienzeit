package de.gamingdoodz.familienzeit.daten

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.gamingdoodz.familienzeit.konto.Familien
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.ServerFehler
import de.gamingdoodz.familienzeit.konto.Tresor
import de.gamingdoodz.familienzeit.konto.Verschluesselung
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Was die Seite „Wer kommt?“ braucht (in den Bildertests ohne Server). */
interface UmfragenQuelle {
    val liste: List<Umfrage>
    suspend fun laden()
    suspend fun anlegen(inhalt: UmfrageInhalt, ende: LocalDate?, aussen: Boolean = false, zeigen: Boolean = false): Umfrage
    /** Eigene Antwort, null = zurückziehen. */
    suspend fun antworten(u: Umfrage, antwort: UmfrageAntwort?)
    suspend fun aendern(u: Umfrage, aussen: Boolean? = null, zeigen: Boolean? = null, beendet: Boolean? = null)
    suspend fun antwortLoeschen(u: Umfrage, a: UmfrageAntwort)
    suspend fun loeschen(u: Umfrage)
}

/**
 * Zu- und Absagen und Abstimmungen der Familie (`umfragen` auf dem Server, siehe server/pb_hooks/umfrage.pb.js).
 * Geholt wird nur, wenn der Abgleich einen neuen Stand meldet. Auf dem Handy liegt die Antwort des Servers, wie sie
 * kam (verschlossen), damit die Seite auch ohne Internet etwas zeigt. Anlegen und Antworten brauchen Internet.
 */
class Umfragen(context: Context, private val konto: Konto, private val tresor: Tresor) : UmfragenQuelle {
    private val speicher = context.getSharedPreferences(Familien.name("umfragen", konto.platz), Context.MODE_PRIVATE)
    private val sperre = Mutex()

    override var liste by mutableStateOf<List<Umfrage>>(emptyList())
        private set

    /** Setzen die Benachrichtigungen: neue Antworten auf eigene Umfragen, neue Abstimmungen von anderen. */
    var neues: ((List<Neu>) -> Unit)? = null

    /** [antwort] null = jemand anders hat eine Abstimmung angelegt. */
    data class Neu(val umfrage: Umfrage, val antwort: UmfrageAntwort?)

    /** Beim Start: was zuletzt da war. */
    suspend fun start() {
        if (liste.isNotEmpty()) return
        liste = withContext(Dispatchers.IO) { speicher.getString(ANTWORT, null)?.let { runCatching { lesen(JSONObject(it)) }.getOrNull() } }.orEmpty()
    }

    /** Nach dem Abgleich: [stand] des Servers (null = Server kennt Umfragen noch nicht). */
    suspend fun nachAbgleich(stand: String?, termine: (String) -> Termin?) {
        start()
        if (stand == null) return
        if (stand != speicher.getString(STAND, "")) laden()
        if (konto.darfSchreiben) pflegen(termine)
    }

    override suspend fun laden() = sperre.withLock {
        val antwort = konto.anfrage("GET", "$PFAD?v=2")
        val erstesMal = !speicher.contains(STAND)
        val vorher = liste
        val neu = withContext(Dispatchers.IO) {
            speicher.edit().putString(STAND, antwort.optString("stand")).putString(ANTWORT, antwort.toString()).apply()
            lesen(antwort)
        }
        liste = neu
        // Scheine gelöschter Abstimmungen braucht niemand mehr
        val da = antwort.optJSONArray("umfragen")?.let { a -> (0 until a.length()).map { STIMME + a.getJSONObject(it).optString("id") } }.orEmpty().toSet()
        speicher.all.keys.filter { it.startsWith(STIMME) && it !in da }.takeIf { it.isNotEmpty() }?.let { alte -> speicher.edit().apply { alte.forEach(::remove) }.apply() }
        if (!erstesMal) neues(vorher, neu, konto.nutzerId).takeIf { it.isNotEmpty() }?.let { neues?.invoke(it) }
    }

    override suspend fun anlegen(inhalt: UmfrageInhalt, ende: LocalDate?, aussen: Boolean, zeigen: Boolean): Umfrage {
        val g = UmfrageGeheimnis.neu()
        val id = Kalender.neueId()
        konto.anfrage(
            "POST", PFAD,
            JSONObject().put("aktion", "anlegen").put("id", id).put("event", inhalt.event)
                .put("kennung", UmfrageGeheimnis.kennung(g)).put("link", verschlossen(id, g)).put("inhalt", zu(id, g, "inhalt", inhalt.text()))
                .put("bis", Umwandlung.text(Umfrage.bis(ende, LocalDate.now()))).put("aussen", aussen).put("zeigen", zeigen).put("anonym", inhalt.anonym),
        )
        laden()
        return liste.firstOrNull { it.id == id } ?: Umfrage(id, konto.nutzerId.orEmpty(), g, inhalt, aussen, zeigen)
    }

    override suspend fun antworten(u: Umfrage, antwort: UmfrageAntwort?) {
        if (u.anonym) return anonymAntworten(u, antwort)
        senden("antworten", u) { put("inhalt", antwort?.let { zu(u.id, u.geheimnis, "antwort", it.text()) }.orEmpty()) }
    }

    /**
     * Die Stimme geht ohne Namen an den Server und gehört dort zu einem zufälligen Schein statt zum Konto. Schein und Wahl
     * kennt nur dieses Handy; der Schein liegt vor dem Senden bereit, falls die Antwort des Servers verloren geht.
     */
    private suspend fun anonymAntworten(u: Umfrage, antwort: UmfrageAntwort?) {
        val alt = stimme(u.id)
        val schein = alt?.optString("schein")?.ifEmpty { null } ?: UmfrageGeheimnis.neu()
        fun merken(wahl: Set<String>?) = speicher.edit()
            .putString(STIMME + u.id, JSONObject().put("schein", schein).apply { wahl?.let { put("wahl", JSONArray(it.toList())) } }.toString()).commit()
        if (alt == null) merken(null)
        konto.anfrage(
            "POST", PFAD,
            JSONObject().put("aktion", "antworten").put("id", u.id).put("schein", schein)
                .put("inhalt", antwort?.let { zu(u.id, u.geheimnis, "antwort", UmfrageAntwort("", "", "", wahl = it.wahl).text()) }.orEmpty()),
        )
        merken(antwort?.wahl)
        laden()
    }

    private fun stimme(id: String): JSONObject? = speicher.getString(STIMME + id, null)?.let { runCatching { JSONObject(it) }.getOrNull() }

    /** null = dieses Handy hat keinen Schein; leer = es darf abstimmen, weiß aber von keiner Wahl. */
    private fun eigeneWahl(id: String): Set<String>? = stimme(id)?.let { s ->
        s.optJSONArray("wahl")?.let { w -> (0 until w.length()).map { w.optString(it) }.toSet() }.orEmpty()
    }

    override suspend fun aendern(u: Umfrage, aussen: Boolean?, zeigen: Boolean?, beendet: Boolean?) = senden("aendern", u) {
        aussen?.let { put("aussen", it) }
        zeigen?.let { put("zeigen", it) }
        beendet?.let { put("beendet", it) }
    }

    override suspend fun antwortLoeschen(u: Umfrage, a: UmfrageAntwort) = senden("antwort_weg", u) { put("antwort", a.id) }

    override suspend fun loeschen(u: Umfrage) = senden("loeschen", u) {}

    /** Familie gewechselt oder verlassen: alles vom Handy. */
    fun leeren() {
        speicher.edit().clear().apply()
        liste = emptyList()
    }

    private suspend fun senden(aktion: String, u: Umfrage, mehr: JSONObject.() -> Unit) {
        konto.anfrage("POST", PFAD, JSONObject().put("aktion", aktion).put("id", u.id).apply(mehr))
        laden()
    }

    /**
     * Termin verschoben oder umbenannt: Gäste sollen es auf ihrer Seite sehen. Verglichen werden nur Angaben, die auf
     * jedem Handy gleich sind, sonst schrieben zwei Handys abwechselnd. Nach einem Schlüsselwechsel den Link mit dem
     * neuen Schlüssel verschließen.
     */
    private suspend fun pflegen(termine: (String) -> Termin?) {
        var geaendert = false
        for (u in liste) {
            val body = JSONObject()
            if (!u.aktuell) verschlossenOderNull(u.id, u.geheimnis)?.let { body.put("link", it) }
            val i = u.inhalt
            if (i.event.isNotEmpty()) termine(i.event)?.takeIf { !it.imPapierkorb }?.let { t ->
                // Serie: Tag bleibt, nur Titel, Ort und Uhrzeit ziehen mit
                val mal = if (t.wiederholung == null) t else i.tag?.let(t::vorkommenAm) ?: return@let
                val neu = Umfrage.mitTermin(i, mal)
                if (neu.titel != i.titel || neu.ort != i.ort || neu.beginn != i.beginn || neu.ende != i.ende || neu.tag != i.tag) {
                    body.put("inhalt", zu(u.id, u.geheimnis, "inhalt", neu.text())).put("bis", Umwandlung.text(Umfrage.bis(mal.ende, LocalDate.now())))
                }
            }
            if (body.length() == 0) continue
            try {
                konto.anfrage("POST", PFAD, body.put("aktion", "aendern").put("id", u.id))
                geaendert = true
            } catch (e: ServerFehler) {
                if (e.keineVerbindung) return
            }
        }
        if (geaendert) laden()
    }

    private fun lesen(antwort: JSONObject): List<Umfrage> {
        val fam = konto.familieId ?: return emptyList()
        return Umfrage.lesen(
            antwort,
            link = { id, wert -> tresor.textOeffnen(fam, Umfrage.aad(id, "link"), wert) },
            aktuell = { id, wert -> tresor.stand(fam) != Tresor.Stand.BEREIT || tresor.mitJetzigem(fam, Umfrage.aad(id, "link"), wert) },
            eigene = ::eigeneWahl,
        )
    }

    private fun zu(id: String, geheimnis: String, feld: String, text: String) =
        Verschluesselung.verschluesseln(UmfrageGeheimnis.schluessel(geheimnis), Umfrage.aad(id, feld), text)

    private fun verschlossenOderNull(id: String, geheimnis: String): String? =
        konto.familieId?.let { tresor.textVerschliessen(it, Umfrage.aad(id, "link"), geheimnis) }

    private fun verschlossen(id: String, geheimnis: String): String =
        verschlossenOderNull(id, geheimnis) ?: throw ServerFehler(503, "Dieses Handy ist noch nicht ganz fertig eingerichtet. Versuch es gleich noch einmal.")

    companion object {
        private const val PFAD = "/api/familienzeit/umfragen"
        private const val STAND = "stand2" // „2“: seit es anonyme Abstimmungen gibt, damit das Update sie gleich holt
        private const val ANTWORT = "antwort"
        private const val STIMME = "stimme_"

        /** Was seit [vorher] dazugekommen ist und [ich] wissen will. */
        fun neues(vorher: List<Umfrage>, jetzt: List<Umfrage>, ich: String?): List<Neu> = jetzt.flatMap { u ->
            val alt = vorher.firstOrNull { it.id == u.id }
            val bekannt = alt?.antworten?.map { it.id }.orEmpty().toSet()
            when {
                // Anonym: keine Meldung bei neuen Stimmen, der Zeitpunkt könnte verraten, von wem sie ist
                u.user == ich && u.anonym -> emptyList()
                u.user == ich -> u.antworten.filter { it.id !in bekannt && it.user != ich }.map { Neu(u, it) }
                alt == null && !u.inhalt.zusage && !u.vorbei() -> listOf(Neu(u, null))
                else -> emptyList()
            }
        }
    }
}
