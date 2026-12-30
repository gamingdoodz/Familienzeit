package de.gamingdoodz.familienzeit.daten

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import de.gamingdoodz.familienzeit.konto.Familien
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Tresor
import de.gamingdoodz.familienzeit.konto.ServerFehler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

enum class AbgleichZustand {
    /** Alles abgeglichen (oder noch keine Familie). */
    AKTUELL,
    LAEUFT,
    /** Kein Internet: Änderungen warten auf dem Handy. */
    OFFLINE,
    /** Server antwortet gerade nicht richtig: später noch mal. */
    STOERUNG,
    /** Familie ist verschlüsselt, der Schlüssel kommt, sobald jemand aus der Familie die App öffnet. */
    SCHLUESSEL,
}

/**
 * Der Kalender der Familie: lokale Datenbank, aktueller Stand für die Ansichten und Abgleich.
 *
 * Alles wird zuerst auf dem Handy gespeichert und sofort angezeigt (geht auch offline).
 * Danach wird sparsam abgeglichen:
 * - nach einer eigenen Änderung (kurz gesammelt, dann ein Aufruf),
 * - beim Öffnen der App (höchstens einmal pro Minute),
 * - sobald nach einem Funkloch wieder Internet da ist,
 * - solange die App offen ist alle 5 Minuten, bei "sparsam" alle 15, bei "pause" alle 30 nur Senden,
 * - fehlt das Internet, übernimmt Android später im Hintergrund ([AbgleichArbeit]).
 */
class Kalender(private val context: Context, val konto: Konto, private val scope: CoroutineScope) {
    private val db = Datenbank(context, konto.platz)
    /** Familienschlüssel auf diesem Handy (Ende-zu-Ende-Verschlüsselung). */
    val tresor = Tresor(context, konto)
    private val abgleich = Abgleich(konto, db, tresor)
    private val fotos = Fotos(context, konto, db, tresor)
    /** „Wer kommt?“ und Abstimmungen. */
    val umfragen = Umfragen(context, konto, tresor)
    private val speicher = context.getSharedPreferences(Familien.name("kalender", konto.platz), Context.MODE_PRIVATE)
    private val sperre = Mutex()
    /** Immer nur ein [neuLaden] zur selben Zeit, sonst könnte ein älterer Stand einen neueren überschreiben. */
    private val ladesperre = Mutex()
    private val personenVorrat = Vorrat(db, Abgleich.PERSONEN, Umwandlung::person)
    private val terminVorrat = Vorrat(db, Abgleich.TERMINE, Umwandlung::termin)
    private val vorlagenVorrat = Vorrat(db, Abgleich.VORLAGEN, Umwandlung::vorlage)
    private val einkaufVorrat = Vorrat(db, Abgleich.EINKAUF, Einkauf::artikel)
    private val aufgabenVorrat = Vorrat(db, Abgleich.AUFGABEN, Aufgaben::aufgabe)
    private val hakenVorrat = Vorrat(db, Abgleich.HAKEN, Aufgaben::haken)
    private val essenVorrat = Vorrat(db, Abgleich.ESSEN, Essen::gericht)
    private val infosVorrat = Vorrat(db, Abgleich.INFOS, Infos::info)
    private val zettelVorrat = Vorrat(db, Abgleich.ZETTEL, Pinnwand::zettel)
    /** Wieder Internet nach einem Funkloch: nicht erst mit dem nächsten Takt abgleichen. */
    private val netz = Netzwacht(context) {
        scope.launch { if (vordergrund != null && zustand == AbgleichZustand.OFFLINE) abgleichen() }
    }
    /** Einkaufs-Gewohnheiten der Familie, nur auf diesem Handy (siehe [Gewohnheiten]). */
    private val gewohnheitenSpeicher = context.getSharedPreferences(Familien.name("einkauf_gewohnheiten", konto.platz), Context.MODE_PRIVATE)

    var daten by mutableStateOf(Kalenderdaten.LEER)
        private set
    var zustand by mutableStateOf(AbgleichZustand.AKTUELL)
        private set
    /** Anzahl eigener Änderungen, die noch zum Server müssen. */
    var wartend by mutableStateOf(0)
        private set
    /** Letzter erfolgreicher Abgleich. */
    var zuletzt by mutableStateOf(speicher.getLong(ZULETZT, 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli))
        private set
    /** Die Kopie der Termine für einen Abo-Link ließ sich zuletzt nicht ablegen (der Link zeigt dann Altes oder nichts). */
    private var aboKopieFehlt = false

    /** Gibt es gerade eigene Abo-Links, die gelten? null = seit dem Start noch nicht erfahren. */
    var aboAktiv by mutableStateOf<Boolean?>(null)
    /** Setzen die Benachrichtigungen: jemand ist neu dabei und hat gerade den Familienschlüssel bekommen (Namen). */
    var neuDabei: ((List<String>) -> Unit)? = null
    /** Hinweis, wenn der Server eine Änderung abgelehnt hat. */
    var hinweis by mutableStateOf<String?>(null)
    /** Hinweisleiste "Beispielfamilie" zeigen (für die Bilder im Workflow ausgeschaltet). */
    var beispielHinweis by mutableStateOf(true)
    var lage by mutableStateOf(Lage.FREI)
        private set
    /** Der Server kann „Wer sieht das?“ (erst dann bietet das Formular es an, sonst sähen es doch alle). */
    var sichtMoeglich by mutableStateOf(speicher.getBoolean(SICHT, false))
        private set
    /** Der Server kann „Nur für …“ (nur gewählte Personen sehen den Termin). */
    var sichtMitMoeglich by mutableStateOf(speicher.getBoolean(SICHT_MIT, false))
        private set
    /** Der Server kann „Auch zeigen in“ (geteilte Termine). */
    var teilenMoeglich by mutableStateOf(speicher.getBoolean(TEILEN, false))
        private set
    /** Lokale Daten sind einmal geladen (vorher ist [daten] noch leer). */
    var geladen by mutableStateOf(false)
        private set
    /** Gemeinsame Einkaufsliste der Familie (offen und abgehakt). */
    var einkauf by mutableStateOf<List<Artikel>>(emptyList())
        private set
    /** Was die Einkaufsliste aus den Gewohnheiten gelernt hat (frühere Käufe, gewählte Abteilungen). */
    var einkaufGedaechtnis by mutableStateOf(Gedaechtnis.LEER)
        private set
    private var gedaechtnisGeladen = false
    /** Aufgaben und Ämtchen der Familie. */
    var aufgaben by mutableStateOf<List<Aufgabe>>(emptyList())
        private set
    /** Erledigt-Einträge (wer hat wann welche Aufgabe abgehakt). */
    var haken by mutableStateOf<List<Haken>>(emptyList())
        private set
    /** Essensplan der Familie (alle Tage, auch vergangene, für die Lieblingsgerichte). */
    var essen by mutableStateOf<List<Gericht>>(emptyList())
        private set
    /** Wichtige Infos der Familie (Kinderarzt, Kita, WLAN …). */
    var infos by mutableStateOf<List<Info>>(emptyList())
        private set
    /** Zettel an der Pinnwand, auch gerade abgelaufene ([Pinnwand.haengend] nimmt nur, was noch hängt). */
    var zettel by mutableStateOf<List<Zettel>>(emptyList())
        private set
    /** Feiertage und Ferien (setzt der [Feriendienst]). */
    var besondere: BesondereTage = BesondereTage.KEINE
        private set

    /** Termin, den die Ansicht öffnen soll (z. B. nach Tippen auf eine Erinnerung): id und Tag. */
    var oeffnen: Pair<String, LocalDate?>?
        get() = oeffnenZiel
        set(wert) {
            oeffnenZiel = wert
            if (wert != null) angetippt++
        }
    private var oeffnenZiel by mutableStateOf<Pair<String, LocalDate?>?>(null)

    /** Woche mit diesem Tag zeigen (Tippen auf die Wochenvorschau). */
    var oeffneWoche: LocalDate?
        get() = wocheZiel
        set(wert) {
            wocheZiel = wert
            if (wert != null) angetippt++
        }
    private var wocheZiel by mutableStateOf<LocalDate?>(null)

    /** Zählt jedes Antippen mit, damit auch derselbe Termin ein zweites Mal aufgeht. */
    var angetippt by mutableIntStateOf(0)
        private set

    /** Neuen Termin an diesem Tag anlegen (Plus-Knopf im Widget). */
    var neuAnlegen by mutableStateOf<LocalDate?>(null)

    /** Aus einem Widget: diese Liste öffnen ("einkauf", "aufgaben"), aus einer Benachrichtigung auch "familie". */
    var oeffneListe by mutableStateOf<String?>(null)

    /** App ist gerade sichtbar (dann keine Hinweise über Änderungen). */
    val sichtbar: Boolean get() = vordergrund != null

    private var vordergrund: Job? = null
    private var gleich: Job? = null
    private var nochmal: Job? = null
    private var letzterAbruf = 0L

    init {
        // Jemand ist gerade beigetreten (Einladen-Bildschirm): gleich abgleichen, dann bekommt er den Schlüssel
        konto.neuesMitglied = { abgleichen(vonHand = true) }
        konto.gleichAbgleichen = { aktualisieren() }
        // Gerade eine Einladung eingelöst: ab jetzt öfter nachsehen
        scope.launch { snapshotFlow { konto.wartetAuf }.collect { if (it != null && vordergrund != null) vordergrund() } }
        konto.nachUmzugInDerFamilie = { alteId -> eigenePersonUebernehmen(alteId) }
        scope.launch {
            neuLaden()
            umfragen.start()
            // Familie gewechselt, verlassen oder entfernt: lokale Daten passend machen und abgleichen
            snapshotFlow { konto.familieId }.collect { fam -> familieGeaendert(fam) }
        }
    }

    // ---------------- Lesen ----------------

    /** Neue Feiertage/Ferien (anderes Bundesland, Einstellung geändert, neue Ferientermine): Ansichten neu zeichnen. */
    fun besondereSetzen(neu: BesondereTage) {
        besondere = neu
        daten = daten.mit(neu)
    }

    /** Termin mit allen Feldern (auch im Papierkorb). */
    fun termin(id: String): Termin? = daten.termin(id)

    // ---------------- Schreiben (für Termin anlegen, Personen, Papierkorb) ----------------

    /** Termin anlegen oder ändern. Neue Termine bekommen eine id, wenn [Termin.id] leer ist. */
    suspend fun terminSpeichern(t: Termin): Termin {
        val vorher = if (t.id.isBlank()) emptySet() else termin(t.id)?.geteiltIn?.values.orEmpty().toSet()
        return terminSchreiben(t).also { geteilteNachziehen(it.id, it.geteiltIn.values.toSet() - vorher) }
    }

    private suspend fun terminSchreiben(t: Termin): Termin = schreiben {
        // Neuer Termin aus einem geteilten (z. B. „nur diesen“ einer Serie): eigene Kopien, sonst hingen zwei an einer
        val neu = if (t.id.isBlank()) t.copy(id = neueId(), geteiltIn = t.geteiltIn.mapValues { neueId() }) else t
        // Von Hand eingetragen oder geändert, obwohl er schon alt ist: dann soll er auch bleiben
        val raeumen = if (Aufraeumen.zuAlt(neu, konto.behalten, LocalDate.now())) Aufraeumen.NIE else ""
        speichern(Abgleich.TERMINE, neu.id, Umwandlung.felder(neu).put("raeumen", raeumen))
        Frisch.merken(neu.id)
        neu
    }

    /** Setzt [Gruppenabgleich]: geteilte Termine in die anderen Gruppen nachziehen (Termin, null = alle; gerade neu geteilte Kopien). */
    var geteilteAbgleichen: (suspend (String?, Set<String>) -> Unit)? = null

    private suspend fun geteilteNachziehen(id: String?, neu: Set<String> = emptySet()) {
        runCatching { geteilteAbgleichen?.invoke(id, neu) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
    }

    /** Kopien geteilter Termine aus einer anderen Gruppe anlegen oder nachziehen ([Teilen]). */
    suspend fun kopienSpeichern(kopien: List<Termin>) {
        schreiben { kopien.forEach { speichern(Abgleich.TERMINE, it.id, Umwandlung.felder(it)) } }
        // Im Hintergrund (Nachsehen) endet die App gleich wieder: Android schickt den Rest
        if (!sichtbar) AbgleichArbeit.planen(context)
    }

    /** Gibt es diesen Termin auf dem Handy (auch wenn er gerade nicht lesbar ist)? */
    suspend fun kennt(id: String): Boolean = withContext(Dispatchers.IO) { db.eintrag(Abgleich.TERMINE, id) != null }

    /** Kopien, die dieses Handy in anderen Gruppen schon gesehen hat (Familie, für die das gilt, und JSON), siehe [Gruppenabgleich]. */
    internal var geteiltGesehen: String?
        get() = speicher.getString(GETEILT_GESEHEN, null)
        set(wert) = speicher.edit().putString(GETEILT_GESEHEN, wert).apply()

    /** In den Papierkorb (30 Tage, Rückgängig möglich). */
    suspend fun inPapierkorb(id: String) = schreiben {
        db.lokalAendern(Abgleich.TERMINE, id, JSONObject().put("deleted_at", Umwandlung.text(Instant.now())))
    }.also { geteilteNachziehen(id) }

    suspend fun ausPapierkorb(id: String) = schreiben {
        val felder = JSONObject().put("deleted_at", "")
        daten.termin(id)?.let { t ->
            if (Aufraeumen.zuAlt(t, konto.behalten, LocalDate.now())) felder.put("raeumen", Aufraeumen.NIE)
            else if (t.raeumen.isNotEmpty()) felder.put("raeumen", "")
        }
        db.lokalAendern(Abgleich.TERMINE, id, felder)
    }.also { geteilteNachziehen(id) }

    suspend fun endgueltigLoeschen(id: String) = schreiben { db.lokalLoeschen(Abgleich.TERMINE, id) }

    /** Papierkorb leeren: alle gelöschten Termine endgültig weg (gesammelt in einem Abgleich). */
    suspend fun papierkorbLeeren(): Int = schreiben {
        val ids = daten.papierkorb.map { it.id }
        ids.forEach { db.lokalLoeschen(Abgleich.TERMINE, it) }
        ids.size
    }

    /**
     * Person anlegen oder ändern (leere id = neu). [neuesFoto] ist ein fertiges JPEG,
     * [fotoEntfernen] nimmt das Foto weg (dann zeigt die Person wieder ihr Symbol).
     */
    suspend fun personSpeichern(p: Person, neuesFoto: ByteArray? = null, fotoEntfernen: Boolean = false): Person = schreiben {
        val neu = if (p.id.isBlank()) p.copy(id = neueId()) else p
        val felder = Umwandlung.felder(neu)
        if (fotoEntfernen && neuesFoto == null) felder.put("photo", "")
        speichern(Abgleich.PERSONEN, neu.id, felder)
        when {
            neuesFoto != null -> fotos.setzen(neu.id, neuesFoto)
            fotoEntfernen -> fotos.entfernen(neu.id)
        }
        neu
    }

    /**
     * Vorlage anlegen oder ändern (leere id oder Vorschlag = neu). Personen nur aus der Familie
     * (in der Beispielfamilie ohne Personen, sonst kämen sie später nicht durch).
     */
    suspend fun vorlageSpeichern(v: Vorlage): Vorlage {
        val ids = if (daten.beispiel) emptySet() else daten.personen.map { it.id }.toSet()
        val neu = (if (v.id.isBlank() || v.vorschlag) v.copy(id = neueId(), vorschlag = false) else v).copy(
            titel = v.titel.trim().take(120),
            personen = v.personen.filter { it in ids }.distinct(),
            bringt = v.bringt?.takeIf { it in ids },
            holtAb = v.holtAb?.takeIf { it in ids },
            ort = v.ort?.trim()?.ifBlank { null },
            notiz = v.notiz?.trim()?.ifBlank { null },
            erinnerungen = v.erinnerungen.distinct().sorted(),
            sortierung = if (v.id.isBlank() || v.vorschlag) (daten.vorlagen.maxOfOrNull { it.sortierung } ?: 0) + 1 else v.sortierung,
        )
        return schreiben {
            speichern(Abgleich.VORLAGEN, neu.id, Umwandlung.felder(neu))
            neu
        }
    }

    suspend fun vorlageLoeschen(id: String) = schreiben { db.lokalLoeschen(Abgleich.VORLAGEN, id) }

    // ---------------- Einkaufsliste ----------------

    /** Ergebnis von [einkaufEintragen]: neu eingetragen, wieder auf die Liste geholt, stand schon drauf. */
    data class Eingetragen(val neu: List<String>, val wieder: List<String>, val schonDa: List<String>)

    /**
     * Sachen eintragen ("2 l Milch, Brot"). Steht etwas schon offen drauf, bleibt es einmal;
     * war es abgehakt, kommt es wieder auf die Liste (mit der neuen Menge).
     */
    suspend fun einkaufEintragen(text: String): Eingetragen {
        val teile = Einkauf.eingabe(text)
        if (teile.isEmpty()) return Eingetragen(emptyList(), emptyList(), emptyList())
        val neu = mutableListOf<String>()
        val wieder = mutableListOf<String>()
        val schonDa = mutableListOf<String>()
        schreiben {
            val alle = db.alle(Abgleich.EINKAUF).mapNotNull { runCatching { Einkauf.artikel(it) }.getOrNull() }
            for ((titel, menge) in teile) {
                val gleich = alle.filter { Einkauf.schluessel(it.titel) == Einkauf.schluessel(titel) }
                val offen = gleich.firstOrNull { !it.erledigt }
                val erledigt = gleich.firstOrNull { it.erledigt }
                when {
                    offen != null -> {
                        if (menge.isNotBlank() && menge != offen.menge) speichern(Abgleich.EINKAUF, offen.id, Einkauf.felder(offen.copy(menge = menge)))
                        schonDa += offen.titel
                    }
                    erledigt != null -> {
                        speichern(Abgleich.EINKAUF, erledigt.id, Einkauf.felder(erledigt.copy(erledigt = false, menge = menge)))
                        wieder += erledigt.titel
                    }
                    else -> {
                        val a = Artikel(neueId(), titel, menge, Gewohnheiten.abteilung(einkaufGedaechtnis, titel))
                        speichern(Abgleich.EINKAUF, a.id, Einkauf.felder(a))
                        neu += titel
                    }
                }
            }
        }
        return Eingetragen(neu, wieder, schonDa)
    }

    /** Abhaken oder wieder auf die Liste. */
    suspend fun einkaufAbhaken(id: String, erledigt: Boolean) {
        // Vor dem Speichern merken: so zählt der Kauf für heute, nicht für den Tag der letzten Server-Änderung
        if (konto.darfSchreiben || konto.darfAbhaken) {
            val heute = LocalDate.now()
            gedaechtnisSetzen(
                if (erledigt) einkauf.firstOrNull { it.id == id }?.let { Gewohnheiten.gekauft(einkaufGedaechtnis, it, heute) } ?: einkaufGedaechtnis
                else Gewohnheiten.nichtGekauft(einkaufGedaechtnis, id, heute),
            )
        }
        einkaufSpeichernAbhaken(id, erledigt)
    }

    private suspend fun einkaufSpeichernAbhaken(id: String, erledigt: Boolean) = schreiben(kinderErlaubt = konto.darfAbhaken) {
        if (db.eintrag(Abgleich.EINKAUF, id) != null) db.lokalAendern(Abgleich.EINKAUF, id, JSONObject().put("done", erledigt))
    }

    /** Titel, Menge oder Abteilung ändern. */
    suspend fun einkaufAendern(a: Artikel) = schreiben {
        val titel = a.titel.trim().ifBlank { return@schreiben }
        speichern(Abgleich.EINKAUF, a.id, Einkauf.felder(a.copy(titel = titel)))
    }

    suspend fun einkaufLoeschen(id: String) = schreiben { db.lokalLoeschen(Abgleich.EINKAUF, id) }

    /** Alles Abgehakte von der Liste nehmen. Gibt die entfernten Sachen zurück (für Rückgängig). */
    suspend fun einkaufAufraeumen(): List<Artikel> = schreiben {
        val weg = einkauf.filter { it.erledigt }
        weg.forEach { db.lokalLoeschen(Abgleich.EINKAUF, it.id) }
        weg
    }

    /** Entfernte Sachen zurückholen (Rückgängig), mit neuer id. */
    suspend fun einkaufZurueck(liste: List<Artikel>) = schreiben {
        liste.forEach { a -> val n = a.copy(id = neueId()); db.lokalAnlegen(Abgleich.EINKAUF, n.id, Einkauf.felder(n)) }
    }

    /** Kluge Vorschläge für die Liste: wieder fällig, Zutaten aus dem Essensplan, oft gekauft. */
    fun einkaufVorschlaege(mitEssen: Boolean, heute: LocalDate = LocalDate.now()): Einkaufsvorschlaege =
        Gewohnheiten.vorschlaege(einkaufGedaechtnis, einkauf, heute, if (mitEssen) essen else emptyList())

    /** Vorlieben beim Essen (für Ideen im Essensplan), je Familie auf dem Handy. */
    var essenVorlieben by mutableStateOf(vorliebenLesen())
        private set

    fun vorliebenSetzen(v: Vorlieben) {
        essenVorlieben = v
        gewohnheitenSpeicher.edit().putString(VORLIEBEN, org.json.JSONObject()
            .put("veg", v.vegetarisch).put("schnell", v.schnell).put("kinder", v.kinder)
            .put("nicht", org.json.JSONArray(v.magNicht.toList())).toString()).apply()
    }

    private fun vorliebenLesen(): Vorlieben = runCatching {
        val j = org.json.JSONObject(gewohnheitenSpeicher.getString(VORLIEBEN, null) ?: return Vorlieben())
        val n = j.optJSONArray("nicht")
        Vorlieben(j.optBoolean("veg"), j.optBoolean("schnell"), j.optBoolean("kinder"), (0 until (n?.length() ?: 0)).map { n!!.getString(it) }.toSet())
    }.getOrDefault(Vorlieben())

    /** Zutaten, die die Familie für geplante Gerichte als „hab ich“ abgewählt hat („Gericht-id|Schlüssel“). */
    val zutatenVorhanden: Set<String> get() = einkaufGedaechtnis.vorhanden.keys

    /**
     * „Was fehlt noch?“ übernehmen: Angehaktes kommt auf die Einkaufsliste, Abgewähltes merkt sich das Handy
     * für diese Gerichte als vorhanden (kommt dann nicht mehr als Vorschlag).
     */
    suspend fun zutatenEinkaufen(auswahl: List<ZutatWahl>, heute: LocalDate = LocalDate.now()): Eingetragen {
        gedaechtnisSetzen(Gewohnheiten.vorhandenMerken(einkaufGedaechtnis, auswahl, essen, heute))
        return einkaufEintragen(auswahl.filter { it.fehlt && !it.schonDrauf }.joinToString(", ") { it.eingabe })
    }

    /** Ergänzen beim Tippen aus eigenen Käufen und gängigen Sachen. */
    fun einkaufErgaenzen(text: String): List<Vorschlag> = Gewohnheiten.ergaenzen(einkaufGedaechtnis, einkauf, text)

    private fun gedaechtnisSetzen(neu: Gedaechtnis) {
        if (neu == einkaufGedaechtnis) return
        einkaufGedaechtnis = neu
        gewohnheitenSpeicher.edit().putString(GEDAECHTNIS, Gewohnheiten.alsJson(neu)).apply()
    }

    // ---------------- Aufgaben und Ämtchen ----------------

    /** Die eigene Person (Mitglied mit App), falls es eine gibt. */
    fun eigenePerson(): String? = konto.nutzerId?.let { n -> daten.personen.firstOrNull { it.nutzer == n }?.id }

    /** Aufgabe anlegen oder ändern (leere id = neu). In der Beispielfamilie ohne Personen. */
    suspend fun aufgabeSpeichern(a: Aufgabe): Aufgabe = schreiben {
        val ids = if (daten.beispiel) emptySet() else daten.personen.map { it.id }.toSet()
        val neu = a.copy(id = a.id.ifBlank { neueId() }, titel = a.titel.trim().take(120), personen = a.personen.filter { it in ids })
        speichern(Abgleich.AUFGABEN, neu.id, Aufgaben.felder(neu))
        neu
    }

    /** Aufgabe löschen (mit ihren Haken). Gibt beides zurück, für Rückgängig. */
    suspend fun aufgabeLoeschen(id: String): Pair<Aufgabe, List<Haken>>? = schreiben {
        val a = aufgaben.firstOrNull { it.id == id } ?: return@schreiben null
        val h = haken.filter { it.aufgabe == id }
        h.forEach { db.lokalLoeschen(Abgleich.HAKEN, it.id) }
        db.lokalLoeschen(Abgleich.AUFGABEN, id)
        a to h
    }

    /** Gelöschte Aufgaben zurückholen (Rückgängig): neue ids, Haken zeigen auf die neue Aufgabe. */
    suspend fun aufgabenZurueck(liste: List<Pair<Aufgabe, List<Haken>>>) = schreiben {
        for ((a, hs) in liste) {
            val n = a.copy(id = neueId())
            db.lokalAnlegen(Abgleich.AUFGABEN, n.id, Aufgaben.felder(n))
            hs.forEach { h -> val k = h.copy(id = neueId(), aufgabe = n.id); db.lokalAnlegen(Abgleich.HAKEN, k.id, Aufgaben.felder(k)) }
        }
    }

    /** Abhaken oder Haken zurücknehmen. Dürfen auch Kinder. */
    suspend fun aufgabeAbhaken(p: Pflicht, erledigt: Boolean) = schreiben(kinderErlaubt = true) {
        if (erledigt) {
            if (p.erledigt != null) return@schreiben
            // Bei „Gemeinsam“ bekommt jeder seinen Haken (und seine Sterne)
            val tag = Aufgaben.hakenTag(p, LocalDate.now())
            Aufgaben.hakenFuerAlle(p, if (daten.beispiel) null else eigenePerson()).forEach { wer ->
                val h = Haken(id = neueId(), aufgabe = p.aufgabe.id, person = wer, tag = tag, sterne = p.aufgabe.sterne)
                db.lokalAnlegen(Abgleich.HAKEN, h.id, Aufgaben.felder(h))
            }
        } else {
            Aufgaben.hakenDerZeile(p, haken).forEach { db.lokalLoeschen(Abgleich.HAKEN, it.id) }
        }
        Unit
    }

    // ---------------- Übernehmen aus anderen Apps ----------------

    /**
     * Sachen aus einer anderen App auf die Einkaufsliste (Titel, Menge). Was schon offen draufsteht, bleibt einmal.
     * Gibt die ids der neu angelegten Sachen zurück (für Rückgängig über [einkaufLoeschen]).
     */
    suspend fun einkaufUebernehmen(sachen: List<Pair<String, String>>): List<String> = schreiben {
        val offen = einkauf.filter { !it.erledigt }.map { Einkauf.schluessel(it.titel) }.toMutableSet()
        sachen.mapNotNull { (titel0, menge) ->
            val titel = titel0.trim().take(120)
            if (titel.isEmpty() || !offen.add(Einkauf.schluessel(titel))) return@mapNotNull null
            val a = Artikel(neueId(), titel, menge.take(40), Einkauf.abteilungFuer(titel).schluessel)
            speichern(Abgleich.EINKAUF, a.id, Einkauf.felder(a))
            a.id
        }
    }

    /** Aufgaben aus einer anderen App (einmalig, ohne Datum). Gleiche offene bleiben einmal. Gibt die neuen ids zurück. */
    suspend fun aufgabenUebernehmen(titel: List<String>, personen: List<String>): List<String> = schreiben {
        val ids = if (daten.beispiel) emptySet() else daten.personen.map { it.id }.toSet()
        val da = aufgaben.map { Textliste.schluessel(it.titel) }.toMutableSet()
        titel.mapNotNull { t0 ->
            val t = t0.trim().take(120)
            if (t.isEmpty() || !da.add(Textliste.schluessel(t))) return@mapNotNull null
            val a = Aufgabe(neueId(), t, personen.filter { it in ids })
            speichern(Abgleich.AUFGABEN, a.id, Aufgaben.felder(a))
            a.id
        }
    }

    /** Übernommene Sachen und Aufgaben wieder entfernen (Rückgängig). */
    suspend fun uebernommeneEntfernen(einkaufIds: List<String>, aufgabenIds: List<String>) = schreiben {
        einkaufIds.forEach { db.lokalLoeschen(Abgleich.EINKAUF, it) }
        aufgabenIds.forEach { db.lokalLoeschen(Abgleich.AUFGABEN, it) }
    }

    /** Erledigte einmalige Aufgaben wegräumen. Gibt sie zurück (für Rückgängig). */
    suspend fun aufgabenAufraeumen(): List<Pair<Aufgabe, List<Haken>>> = schreiben {
        val liste = Aufgaben.liste(aufgaben, haken, LocalDate.now(), personen = daten.personen.map { it.id }.toSet())
        // nur Aufgaben, bei denen alle Zeilen erledigt sind
        val offen = (liste.ueberfaellig + liste.heute + liste.bald + liste.irgendwann).map { it.aufgabe.id }.toSet()
        val weg = liste.erledigt.map { it.aufgabe }.distinctBy { it.id }.filter { it.id !in offen }
        weg.map { a ->
            val h = haken.filter { it.aufgabe == a.id }
            h.forEach { db.lokalLoeschen(Abgleich.HAKEN, it.id) }
            db.lokalLoeschen(Abgleich.AUFGABEN, a.id)
            a to h
        }
    }

    // ---------------- Essensplan ----------------

    /** Gericht anlegen oder ändern (leere id = neu). */
    suspend fun gerichtSpeichern(g: Gericht): Gericht = schreiben {
        val neu = g.copy(id = g.id.ifBlank { neueId() }, titel = g.titel.trim().take(120))
        speichern(Abgleich.ESSEN, neu.id, Essen.felder(neu))
        neu
    }

    /** Gericht löschen. Gibt es zurück (für Rückgängig). */
    suspend fun gerichtLoeschen(id: String): Gericht? = schreiben {
        val g = essen.firstOrNull { it.id == id } ?: return@schreiben null
        db.lokalLoeschen(Abgleich.ESSEN, id)
        g
    }

    suspend fun gerichtZurueck(g: Gericht) = schreiben {
        val n = g.copy(id = neueId())
        db.lokalAnlegen(Abgleich.ESSEN, n.id, Essen.felder(n))
    }

    // ---------------- Wichtige Infos ----------------

    /** Info anlegen oder ändern (leere id = neu). */
    suspend fun infoSpeichern(i: Info): Info = schreiben {
        val neu = i.copy(id = i.id.ifBlank { neueId() }, titel = i.titel.trim().take(120))
        speichern(Abgleich.INFOS, neu.id, Infos.felder(neu))
        neu
    }

    /** Info löschen. Gibt sie zurück (für Rückgängig). */
    suspend fun infoLoeschen(id: String): Info? = schreiben {
        val i = infos.firstOrNull { it.id == id } ?: return@schreiben null
        db.lokalLoeschen(Abgleich.INFOS, id)
        i
    }

    suspend fun infoZurueck(i: Info) = schreiben {
        val n = i.copy(id = neueId())
        db.lokalAnlegen(Abgleich.INFOS, n.id, Infos.felder(n))
    }

    // ---------------- Pinnwand ----------------

    /** Zettel anpinnen oder ändern (leere id = neu). */
    suspend fun zettelSpeichern(z: Zettel): Zettel = schreiben {
        val neu = z.copy(id = z.id.ifBlank { neueId() })
        val felder = Pinnwand.felder(neu)
        // Wer ihn geschrieben hat, setzt der Server; bis dahin weiß es wenigstens das eigene Handy
        if (z.id.isBlank()) konto.nutzerId?.let { felder.put("created_by", it) }
        speichern(Abgleich.ZETTEL, neu.id, felder)
        neu
    }

    /** Zettel abnehmen. Gibt ihn zurück (für Rückgängig). */
    suspend fun zettelLoeschen(id: String): Zettel? = schreiben {
        val z = zettel.firstOrNull { it.id == id } ?: return@schreiben null
        db.lokalLoeschen(Abgleich.ZETTEL, id)
        z
    }

    suspend fun zettelZurueck(z: Zettel) = zettelSpeichern(z.copy(id = ""))

    /** Abgelaufene Zettel ganz löschen: ab Stufe 2 kennt der Server ihr Datum nicht. true = es gibt etwas zu senden. */
    private suspend fun zettelAbnehmen(serverZeit: Instant?): Boolean {
        // Auch die Uhr des Servers muss so weit sein: eine falsch gestellte Handyuhr löscht der Familie nichts weg
        val server = serverZeit?.atZone(java.time.ZoneId.systemDefault())?.toLocalDate()
        if (!konto.darfSchreiben || server == null) return false
        val heute = minOf(server, LocalDate.now())
        return withContext(Dispatchers.IO) {
            val alt = db.alle(Abgleich.ZETTEL).mapNotNull { runCatching { Pinnwand.zettel(it) }.getOrNull() }.filter { Pinnwand.vorbei(it, heute) }
            alt.forEach { db.lokalLoeschen(Abgleich.ZETTEL, it.id) }
            alt.isNotEmpty()
        }
    }

    /**
     * Zwei Personen zu einer machen ([Zusammenlegen]): alles von [weg] geht an [bleibt], dann ist [weg] gelöscht.
     * Fehlt [bleibt] ein Foto, bekommt sie das von [weg].
     */
    suspend fun personenZusammenlegen(weg: Person, bleibt: Person, alterNutzer: String? = null) = schreiben {
        require(weg.id != bleibt.id && (weg.nutzer == null || weg.nutzer == alterNutzer)) { "Diese Person kann nicht wegfallen." }
        val w = weg.id
        val b = bleibt.id
        // Nur die Personen-Felder ändern, alles andere (Zeiten, Zeitzone …) bleibt genau wie es ist
        db.alle(Abgleich.TERMINE).forEach { j ->
            val t = runCatching { Umwandlung.termin(j) }.getOrNull() ?: return@forEach
            val felder = JSONObject()
            Zusammenlegen.termin(t, w, b)?.let { n ->
                felder.put("persons", JSONArray(n.personen)).put("brings", n.bringt.orEmpty()).put("picks_up", n.holtAb.orEmpty())
                if (n.sicht == Sicht.OHNE) felder.put("sicht_ohne", JSONArray(n.verborgenVor))
            }
            // „Nur für …“ (sicht_mit): nur umschreiben, wenn der Termin das Feld hat
            j.optJSONArray("sicht_mit")?.let { a ->
                val alt = (0 until a.length()).map { a.optString(it) }
                val neu = Zusammenlegen.ids(alt, w, b)
                if (neu != alt) felder.put("sicht_mit", JSONArray(neu))
            }
            if (felder.length() > 0) db.lokalAendern(Abgleich.TERMINE, t.id, felder)
        }
        db.alle(Abgleich.VORLAGEN).mapNotNull { runCatching { Umwandlung.vorlage(it) }.getOrNull() }.forEach { v ->
            Zusammenlegen.vorlage(v, w, b)?.let { n ->
                db.lokalAendern(
                    Abgleich.VORLAGEN, n.id,
                    JSONObject().put("persons", JSONArray(n.personen)).put("brings", n.bringt.orEmpty()).put("picks_up", n.holtAb.orEmpty()),
                )
            }
        }
        db.alle(Abgleich.AUFGABEN).mapNotNull { runCatching { Aufgaben.aufgabe(it) }.getOrNull() }.forEach { a ->
            Zusammenlegen.aufgabe(a, w, b)?.let { n -> db.lokalAendern(Abgleich.AUFGABEN, n.id, JSONObject().put("persons", JSONArray(n.personen))) }
        }
        // Haken lassen sich am Server nicht ändern: neu für die bleibende Person, die alten weg
        val plan = Zusammenlegen.haken(db.alle(Abgleich.HAKEN).mapNotNull { runCatching { Aufgaben.haken(it) }.getOrNull() }, w, b)
        plan.umziehen.forEach { h ->
            val n = h.copy(id = neueId(), person = b)
            db.lokalAnlegen(Abgleich.HAKEN, n.id, Aufgaben.felder(n))
        }
        (plan.umziehen + plan.wegfallen).forEach { db.lokalLoeschen(Abgleich.HAKEN, it.id) }
        speichern(Abgleich.PERSONEN, b, Umwandlung.felder(Zusammenlegen.person(bleibt, weg)))
        if (fotos.datei(b) == null) fotos.datei(w)?.let { f -> runCatching { fotos.setzen(b, f.readBytes()) } }
        db.lokalLoeschen(Abgleich.PERSONEN, w)
        fotos.entfernen(w)
    }

    /**
     * Nach „Konto von einem anderen Gerät holen“ in derselben Familie: Die Person des alten Kontos dieses Handys
     * geht in die eigene Person auf (Termine, Aufgaben … bleiben). Die eigene Person kommt notfalls erst mit dem Abgleich.
     */
    suspend fun eigenePersonUebernehmen(alteNutzerId: String) {
        val weg = daten.personen.firstOrNull { it.nutzer == alteNutzerId } ?: return
        if (!konto.darfSchreiben) return
        var bleibt = daten.personen.firstOrNull { it.nutzer != null && it.nutzer == konto.nutzerId }
        if (bleibt == null) {
            abgleichen(vonHand = true)
            bleibt = daten.personen.firstOrNull { it.nutzer != null && it.nutzer == konto.nutzerId } ?: return
        }
        val alt = daten.person(weg.id) ?: return
        if (alt.nutzer != null && alt.nutzer != alteNutzerId) return
        personenZusammenlegen(alt, bleibt, alterNutzer = alteNutzerId)
    }

    suspend fun personLoeschen(id: String) = schreiben {
        db.lokalLoeschen(Abgleich.PERSONEN, id)
        fotos.entfernen(id)
    }

    /**
     * Viele Personen und Termine auf einmal (Import, Wiederherstellen): einmal neu laden, ein Abgleich.
     * Leere ids werden neu vergeben. Gibt die gespeicherten Termine (mit id) zurück.
     */
    suspend fun mehrereSpeichern(personen: List<Person>, termine: List<Termin>): List<Termin> = schreiben {
        personen.forEach { p ->
            val neu = if (p.id.isBlank()) p.copy(id = neueId()) else p
            speichern(Abgleich.PERSONEN, neu.id, Umwandlung.felder(neu))
        }
        termine.map { t ->
            val neu = if (t.id.isBlank()) t.copy(id = neueId()) else t
            speichern(Abgleich.TERMINE, neu.id, Umwandlung.felder(neu))
            neu
        }
    }

    /** Vorhandenen Terminen geben, was ihnen fehlt ([Ergaenzen]). Gibt zurück, was sich wirklich geändert hat (für Rückgängig). */
    suspend fun ergaenzen(liste: List<Ergaenzen.Ergaenzung>): List<Ergaenzen.Ergaenzung> {
        if (liste.isEmpty()) return emptyList()
        return schreiben {
            liste.mapNotNull { e -> daten.termin(e.vorher.id)?.let { Ergaenzen.anwenden(e, it) } }
                .onEach { speichern(Abgleich.TERMINE, it.nachher.id, Umwandlung.felder(it.nachher)) }
        }.also { geteilteNachziehen(null) }
    }

    /** Rückgängig zu [ergaenzen]. Was seitdem jemand geändert hat, bleibt. */
    suspend fun ergaenzenZurueck(liste: List<Ergaenzen.Ergaenzung>) {
        if (liste.isEmpty()) return
        schreiben {
            liste.forEach { e ->
                daten.termin(e.vorher.id)?.let { speichern(Abgleich.TERMINE, it.id, Umwandlung.felder(Ergaenzen.zuruecknehmen(e, it))) }
            }
        }
        geteilteNachziehen(null)
    }

    /** Listen aus einer Sicherung anlegen (ids schon vergeben, siehe [Listensicherung.fehlende]). */
    suspend fun listenAnlegen(l: Listen) = schreiben {
        l.aufgaben.forEach { db.lokalAnlegen(Abgleich.AUFGABEN, it.id, Aufgaben.felder(it)) }
        l.haken.forEach { db.lokalAnlegen(Abgleich.HAKEN, it.id, Aufgaben.felder(it)) }
        l.essen.forEach { db.lokalAnlegen(Abgleich.ESSEN, it.id, Essen.felder(it)) }
        l.infos.forEach { db.lokalAnlegen(Abgleich.INFOS, it.id, Infos.felder(it)) }
    }

    /** Mehrere Termine endgültig weg (z. B. Import rückgängig machen). */
    suspend fun mehrereLoeschen(ids: Collection<String>) = schreiben { ids.forEach { db.lokalLoeschen(Abgleich.TERMINE, it) } }

    /** Nur geänderte Felder vormerken, damit gleichzeitige Änderungen an anderen Feldern erhalten bleiben. */
    private fun speichern(coll: String, id: String, felder: JSONObject) {
        val alt = db.eintrag(coll, id)
        if (alt == null) {
            db.lokalAnlegen(coll, id, felder)
            return
        }
        val geaendert = JSONObject()
        for (k in felder.keys()) {
            if (alt.opt(k)?.toString().orEmpty() != felder.opt(k)?.toString().orEmpty()) geaendert.put(k, felder.get(k))
        }
        if (geaendert.length() > 0) db.lokalAendern(coll, id, geaendert)
    }

    private suspend fun <T> schreiben(kinderErlaubt: Boolean = false, block: () -> T): T {
        if (!konto.darfSchreiben && !kinderErlaubt) throw ServerFehler(403, "Kinder dürfen nur ansehen.")
        val ergebnis = withContext(Dispatchers.IO) { block() }
        neuLaden()
        bald()
        return ergebnis
    }

    // ---------------- Abgleich ----------------

    /** App ist sichtbar: gleich abgleichen (wenn länger her) und dann regelmäßig. */
    fun vordergrund() {
        netz.beobachten()
        vordergrund?.cancel()
        vordergrund = scope.launch {
            if (System.currentTimeMillis() - letzterAbruf > 60_000) abgleichen()
            while (isActive) {
                delay(
                    when {
                        // Wartet auf den Familienschlüssel (gerade beigetreten): öfter nachsehen
                        zustand == AbgleichZustand.SCHLUESSEL -> 30_000L
                        // Wartet auf die Bestätigung durch den Ersteller
                        konto.wartetAuf != null -> 20_000L
                        lage == Lage.FREI -> 5 * 60_000L
                        lage == Lage.SPARSAM -> 15 * 60_000L
                        else -> 30 * 60_000L
                    },
                )
                abgleichen()
            }
        }
    }

    /** App ist weg: nicht mehr regelmäßig fragen. Wartet noch etwas, übernimmt Android. */
    fun hintergrund() {
        vordergrund?.cancel()
        vordergrund = null
        netz.beenden()
        // Von vorn planen: Nach vielen vergeblichen Versuchen wartet Android sonst stundenlang bis zum nächsten
        if (wartend > 0) AbgleichArbeit.planen(context, vonVorn = true)
    }


    /** Von Hand (nach unten ziehen): sofort. */
    fun aktualisieren() {
        scope.launch { abgleichen(vonHand = true) }
    }

    /**
     * Neuer Abo-Link: die Termine gleich ablegen, sonst holt der andere Kalender zuerst nichts und fragt
     * erst Stunden später wieder. false = kommt mit dem nächsten Abgleich.
     */
    suspend fun aboFuellen(): Boolean = abgleichen(vonHand = true) && !aboKopieFehlt

    /** Eigenes ging nicht raus (schlechter Empfang, Server beschäftigt): solange die App offen ist bald wieder versuchen. */
    private fun spaeterNochmal() {
        nochmal?.cancel()
        nochmal = scope.launch {
            delay(NOCHMAL_MS)
            if (vordergrund != null && wartend > 0) abgleichen()
        }
    }

    /** Nach einer eigenen Änderung: kurz sammeln, dann senden. */
    private fun bald() {
        gleich?.cancel()
        gleich = scope.launch {
            delay(1_500)
            abgleichen(nurSenden = System.currentTimeMillis() - letzterAbruf < 60_000)
        }
    }

    /**
     * Ein Durchgang: erst senden, dann holen. Gibt true zurück, wenn alles geklappt hat
     * (oder es nichts zu tun gab), false wenn später noch mal versucht werden soll.
     */
    suspend fun abgleichen(nurSenden: Boolean = false, vonHand: Boolean = false): Boolean =
        durchgang(nurSenden, vonHand).also { if (it && !nurSenden) geteilteNachziehen(null) }

    private suspend fun durchgang(nurSenden: Boolean, vonHand: Boolean): Boolean = sperre.withLock {
        val fam = konto.familieId
        if (fam == null) {
            // Gesperrt oder noch nicht bestätigt: sobald es weitergeht, kommt die Familie zurück und mit ihr alle Daten (familieGeaendert)
            runCatching { konto.sperreNachsehen() }
            zustand = AbgleichZustand.AKTUELL
            return@withLock true
        }
        // Im Funkloch bleibt „Offline“ stehen, bis es geklappt hat, sonst blinkt der Hinweis bei jedem Versuch
        if (zustand != AbgleichZustand.OFFLINE && zustand != AbgleichZustand.STOERUNG) zustand = AbgleichZustand.LAEUFT
        try {
            val abgelehnt = abgleich.senden(fam)
            fotos.senden()
            if (abgelehnt > 0) {
                hinweis = if (abgelehnt == 1) "Eine Änderung konnte nicht gespeichert werden." else "$abgelehnt Änderungen konnten nicht gespeichert werden."
            }
            // Bei "pause" nur Eigenes senden, außer von Hand
            var wartet = false
            if (!nurSenden && (lage != Lage.PAUSE || vonHand || zuletzt == null)) {
                val e = abgleich.holen(fam)
                lage = e.lage
                wartet = e.wartetAufSchluessel
                if (e.neuDabei.isNotEmpty()) neuDabei?.invoke(e.neuDabei)
                e.sicht?.let { if (it != sichtMoeglich) { sichtMoeglich = it; speicher.edit().putBoolean(SICHT, it).apply() } }
                e.sichtMit?.let { if (it != sichtMitMoeglich) { sichtMitMoeglich = it; speicher.edit().putBoolean(SICHT_MIT, it).apply() } }
                e.geteilt?.let { if (it != teilenMoeglich) { teilenMoeglich = it; speicher.edit().putBoolean(TEILEN, it).apply() } }
                if (!e.familieGeaendert && !wartet) {
                    e.alteAbos?.let { aboAktiv = it || e.abos.isNotEmpty() }
                    // Beim Holen kann Neu-Verschlüsseln dazugekommen sein (Umstellung bestehender Daten): gleich los
                    if (withContext(Dispatchers.IO) { db.wartend() } > 0) abgleich.senden(fam)
                    fotos.holen(withContext(Dispatchers.IO) { db.alle(Abgleich.PERSONEN) })
                    // Abo-Link in verschlüsselter Familie: verschlossene Kopie auffrischen (nur wer einen Abo-Link hat)
                    aboKopieFehlt = runCatching { AboKopie.auffrischen(konto, db, tresor, e.abos, e.alteAbos) }.isFailure
                    // Übernommene Geburtstage („Geburtstag von Nora Geburtstag 1992“) zu sauberen jährlichen machen
                    if (runCatching { geburtstageOrdnen() }.getOrDefault(false)) abgleich.senden(fam)
                    if (runCatching { zettelAbnehmen(e.jetzt) }.getOrDefault(false)) abgleich.senden(fam)
                    if (runCatching { alteAufraeumen(e.behalten, e.jetzt) }.getOrDefault(false)) abgleich.senden(fam)
                    neuLaden()
                    runCatching { umfragen.nachAbgleich(e.umfragen, daten::termin) }
                }
                letzterAbruf = System.currentTimeMillis()
            }
            if (wartet) {
                zustand = AbgleichZustand.SCHLUESSEL
                return@withLock false
            }
            zuletzt = Instant.now()
            speicher.edit().putLong(ZULETZT, zuletzt!!.toEpochMilli()).apply()
            zustand = AbgleichZustand.AKTUELL
            true
        } catch (e: ServerFehler) {
            zustand = if (e.keineVerbindung) AbgleichZustand.OFFLINE else AbgleichZustand.STOERUNG
            false
        } catch (e: Exception) {
            zustand = AbgleichZustand.STOERUNG
            false
        } finally {
            neuLaden()
            if (wartend > 0 && zustand != AbgleichZustand.AKTUELL) {
                AbgleichArbeit.planen(context)
                if (zustand != AbgleichZustand.SCHLUESSEL) spaeterNochmal()
            }
        }
    }

    /**
     * Als Geburtstag erkannte Termine einmal aufräumen: je Geburtstag ein jährlicher Termin „Geburtstag Name“,
     * doppelte (z. B. ein Eintrag pro Jahr) in den Papierkorb. Auf allen Handys gleich, darum ohne Doppeltes.
     * Gibt true zurück, wenn etwas geändert wurde.
     */
    private suspend fun geburtstageOrdnen(): Boolean {
        if (!konto.darfSchreiben) return false
        neuLaden()
        val d = daten
        if (d.beispiel) return false
        val o = withContext(Dispatchers.Default) { Geburtstage.ordnen(d.termine, d.personen) }
        if (o.behalten.isEmpty() && o.doppelt.isEmpty()) return false
        withContext(Dispatchers.IO) {
            o.behalten.forEach { speichern(Abgleich.TERMINE, it.id, Umwandlung.felder(it)) }
            val jetzt = Umwandlung.text(Instant.now())
            o.doppelt.forEach { db.lokalAendern(Abgleich.TERMINE, it.id, JSONObject().put("deleted_at", jetzt)) }
        }
        return true
    }

    /**
     * Vergangene Termine nach der Einstellung der Familie in den Papierkorb legen, bei einer längeren Einstellung wieder
     * zurückholen ([Aufraeumen]). Nur mit frischem Stand und der Uhr des Servers: Eine falsch gestellte Handyuhr räumt nichts weg.
     */
    private suspend fun alteAufraeumen(jahre: Int?, jetzt: Instant?): Boolean {
        if (jahre == null || jetzt == null || !konto.darfSchreiben) return false
        neuLaden()
        val d = daten
        if (d.beispiel) return false
        val heute = jetzt.atZone(ZoneOffset.UTC).toLocalDate()
        val (weg, zurueck) = withContext(Dispatchers.Default) {
            Aufraeumen.weg(d.termine, jahre, heute).take(Aufraeumen.AUF_EINMAL) to
                Aufraeumen.zurueck(d.papierkorb, jahre, heute).take(Aufraeumen.AUF_EINMAL)
        }
        if (weg.isEmpty() && zurueck.isEmpty()) return false
        withContext(Dispatchers.IO) {
            val zeit = Umwandlung.text(jetzt)
            weg.forEach { db.lokalAendern(Abgleich.TERMINE, it.id, JSONObject().put("deleted_at", zeit).put("raeumen", Aufraeumen.AUTO)) }
            zurueck.forEach { db.lokalAendern(Abgleich.TERMINE, it.id, JSONObject().put("deleted_at", "").put("raeumen", "")) }
        }
        return true
    }

    private suspend fun familieGeaendert(fam: String?) {
        val vorher = speicher.getString(DATEN_FAMILIE, null)
        if (fam != vorher) {
            sperre.withLock {
                withContext(Dispatchers.IO) {
                    // Neue Familie gegründet oder beigetreten: was vorher ohne Familie angelegt wurde, darf mit.
                    // Familie verlassen, entfernt oder gewechselt: alles der alten Familie vom Handy löschen.
                    tresor.nurBehalten(listOfNotNull(fam, konto.gesperrtIn))
                    if (vorher != null) {
                        db.leeren()
                        fotos.leeren()
                        gewohnheitenSpeicher.edit().clear().apply()
                    }
                    umfragen.leeren()
                    speicher.edit().putString(DATEN_FAMILIE, fam).apply()
                }
                letzterAbruf = 0
                zuletzt = null
                speicher.edit().remove(ZULETZT).apply()
                if (vorher != null) einkaufGedaechtnis = Gedaechtnis.LEER
            }
            neuLaden()
            if (fam != null) abgleichen()
        }
    }

    /** Stand aus der Datenbank übernehmen. Liest nur, was sich geändert hat ([Vorrat]); alles erscheint auf einmal. */
    private suspend fun neuLaden() = ladesperre.withLock {
        val l = withContext(Dispatchers.IO) {
            Ladung(
                personenVorrat.auffrischen().map { p ->
                    val f = fotos.datei(p.id)
                    if (f == null) p else p.copy(foto = f, fotoStand = f.lastModified() * 31 + f.length())
                }.sortedWith(compareBy({ it.sortierung }, { it.name.lowercase() })),
                papierkorbAufraeumen(terminVorrat.auffrischen()),
                db.wartend() + fotos.wartend,
                db.istLeer(),
                vorlagenVorrat.auffrischen().sortedWith(compareBy({ it.sortierung }, { it.titel.lowercase() })),
                einkaufVorrat.auffrischen(),
                aufgabenVorrat.auffrischen(),
                hakenVorrat.auffrischen(),
                essenVorrat.auffrischen(),
                infosVorrat.auffrischen(),
                zettelVorrat.auffrischen(),
                if (gedaechtnisGeladen) null else Gewohnheiten.ausJson(gewohnheitenSpeicher.getString(GEDAECHTNIS, null)),
            )
        }
        wartend = l.wartend
        einkauf = l.einkauf
        if (!gedaechtnisGeladen) {
            einkaufGedaechtnis = l.gedaechtnis ?: Gedaechtnis.LEER
            gedaechtnisGeladen = true
        }
        gedaechtnisSetzen(Gewohnheiten.merken(einkaufGedaechtnis, einkauf, LocalDate.now()))
        aufgaben = l.aufgaben
        haken = l.haken
        essen = l.essen
        infos = l.infos
        zettel = l.zettel
        val alt = daten
        daten = when {
            // Noch keine Familie: Beispielfamilie zum Umsehen
            konto.familieId == null && l.leer -> Beispieldaten.erzeugen(LocalDate.now()).mit(besondere)
            // Nichts Neues: gleiche Daten behalten, dann rechnen Ansichten, Widgets und Erinnerungen nicht umsonst
            geladen && !alt.beispiel && alt.besondere === besondere && alt.gleich(l.personen, l.termine, l.vorlagen) -> alt
            else -> Kalenderdaten(l.personen, l.termine, vorlagen = l.vorlagen, besondere = besondere)
        }
        geladen = true
    }

    /**
     * Nach 30 Tagen sind Termine im Papierkorb endgültig weg. Der Server löscht sie selbst (und meldet es),
     * darum hier nur still vom Handy entfernen, ohne etwas zu senden.
     */
    private fun papierkorbAufraeumen(termine: List<Termin>): List<Termin> {
        val jetzt = Instant.now()
        val alt = termine.filter { Papierkorb.abgelaufen(it, jetzt) }
        if (alt.isEmpty()) return termine
        db.entfernt(Abgleich.TERMINE, alt.map { it.id })
        return termine - alt.toSet()
    }

    private class Ladung(
        val personen: List<Person>, val termine: List<Termin>, val wartend: Int, val leer: Boolean, val vorlagen: List<Vorlage>,
        val einkauf: List<Artikel>, val aufgaben: List<Aufgabe>, val haken: List<Haken>, val essen: List<Gericht>, val infos: List<Info>, val zettel: List<Zettel>,
        val gedaechtnis: Gedaechtnis?,
    )

    companion object {
        private const val ZULETZT = "zuletzt"
        private const val NOCHMAL_MS = 60_000L
        private const val SICHT = "sicht_moeglich"
        private const val SICHT_MIT = "sicht_mit_moeglich"
        private const val TEILEN = "teilen_moeglich"
        private const val GETEILT_GESEHEN = "geteilt_gesehen"
        private const val DATEN_FAMILIE = "daten_familie"
        private const val GEDAECHTNIS = "gedaechtnis"
        private const val VORLIEBEN = "essen_vorlieben"
        private const val ZEICHEN = "abcdefghijklmnopqrstuvwxyz0123456789"
        private val zufall = SecureRandom()

        /** id wie bei PocketBase (15 Zeichen a-z0-9), damit offline Angelegtes seine id behält. */
        fun neueId(): String = (1..15).map { ZEICHEN[zufall.nextInt(ZEICHEN.length)] }.joinToString("")
    }
}
