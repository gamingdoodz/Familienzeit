package de.gamingdoodz.familienzeit.konto

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.gamingdoodz.familienzeit.daten.Bundesland
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class Rolle(val wert: String, val titel: String, val erklaerung: String) {
    ERSTELLER("ersteller", "Ersteller", "Hat die Familie gegründet und verwaltet sie."),
    ERWACHSENER("erwachsener", "Erwachsener", "Darf Termine anlegen, ändern und löschen."),
    KIND("kind", "Kind", "Darf alles ansehen, aber nichts ändern."),
    ;

    companion object {
        fun aus(wert: String?): Rolle? = entries.firstOrNull { it.wert == wert }
    }
}

/** Hinweis auf einem Handy, das unter „Meine Geräte“ auf einem anderen Handy abgemeldet wurde. */
internal const val ABGEMELDET = "Dieses Handy wurde auf einem anderen Handy abgemeldet. Deine Termine sind hier gelöscht."

/** Der Code wurde auf einem anderen Handy erneuert. */
internal const val CODE_ANDERSWO = "Dein Wiederherstellungscode wurde auf einem anderen Handy erneuert. Gib den neuen hier unter „Konto von einem anderen Gerät holen“ ein."

data class Mitglied(val id: String, val name: String, val rolle: Rolle?)

/** Ein Handy mit diesem Konto (Einstellungen → Konto und Geräte). [id] ist einer seiner Einträge beim Server. */
data class Geraet(val id: String, val name: String, val zuletzt: String, val diesesHandy: Boolean)

/**
 * Gesperrt vom Ersteller: nicht mehr in der Familie, kommt mit demselben Konto auch per Einladung nicht zurück und lässt
 * sich jederzeit wieder entsperren. [person] = ihr Eintrag im Kalender, [bildschirme] = mitgesperrte Bildschirme.
 */
data class Gesperrt(val id: String, val name: String, val person: String, val seit: String, val bildschirme: Int)

/** Hat eine Einladung eingelöst und wartet, bis der Ersteller zustimmt. Sieht bis dahin nichts und hat keinen Schlüssel. */
data class Beitritt(val id: String, val name: String, val rolle: Rolle?, val seit: String)

/** Verbundener Bildschirm (Web-Oberfläche, Wandbildschirm): eigenes Konto der Familie, Kind = nur ansehen. */
data class Bildschirm(val id: String, val name: String, val nurAnsehen: Boolean, val gekoppeltVon: String)

/**
 * Das unsichtbare Gerätekonto und die eigene Familie.
 *
 * Beim ersten Start legt die App still ein Konto an (keine Anmeldung). Zugangsdaten bleiben nur auf dem Handy,
 * der Wiederherstellungscode holt das Konto auf ein neues Handy. Familie und Rolle setzt nur der Server.
 * Das Wichtigste wird zwischengespeichert, damit die App auch offline sofort Bescheid weiß.
 */
class Konto(
    context: Context,
    /** 0 = Hauptkonto (mit dem Wiederherstellungscode), ab 1 = Konto für eine weitere Familie, siehe [Familien]. */
    val platz: Int = 0,
    /** Hauptkonto, wenn dies ein Konto für eine weitere Familie ist (dessen Code gilt für alle). */
    private val haupt: Konto? = null,
) {
    private val speicher: android.content.SharedPreferences = context.getSharedPreferences(Familien.name("konto", platz), Context.MODE_PRIVATE)
    /**
     * Eigener Zugang dieses Handys (Meine Geräte), für alle Plätze in einer Datei. Kommt nicht in die Android-Sicherung
     * (res/xml/sicherung*.xml): ein neues Handy aus der Sicherung bekommt einen eigenen Zugang, das alte behält seinen.
     */
    private val geraete: android.content.SharedPreferences = context.getSharedPreferences(GERAETE_DATEI, Context.MODE_PRIVATE)
    internal val geraetName: String = listOf(android.os.Build.MANUFACTURER, android.os.Build.MODEL)
        .mapNotNull { it?.trim()?.ifBlank { null } }
        .let { teile -> if (teile.size == 2 && teile[1].startsWith(teile[0], ignoreCase = true)) listOf(teile[1]) else teile }
        .joinToString(" ") { it.replaceFirstChar(Char::uppercaseChar) }
        .ifBlank { "Handy" }
    private val sperre = Mutex()
    /**
     * Token vom Server. Bleibt auf dem Handy gespeichert (gilt einige Tage), damit nicht jeder App-Start und jedes
     * Nachsehen im Hintergrund neu mit Passwort anmelden muss (das kostet am Server viel Rechenzeit).
     */
    private var token: String? = speicher.getString(TOKEN, null)?.takeIf { Token.gueltig(it) }

    var nutzerId by mutableStateOf(speicher.getString(NUTZER, null))
        private set
    var name by mutableStateOf(speicher.getString(NAME, "").orEmpty())
        private set
    var familieId by mutableStateOf(speicher.getString(FAMILIE, null))
        private set
    /**
     * Familie, in der dieses Konto gerade gesperrt ist (dann ist [familieId] null), sonst null. Die App sieht beim
     * Abgleich nach, ob die Sperre aufgehoben ist ([sperreNachsehen]).
     */
    var gesperrtIn by mutableStateOf(speicher.getString(GESPERRT_IN, null))
        private set
    /** Name dieser Familie, wenn das Handy ihn noch kennt. */
    var gesperrtName by mutableStateOf(speicher.getString(GESPERRT_NAME, "").orEmpty())
        private set
    /**
     * Familie, deren Ersteller den Beitritt noch bestätigen muss (dann ist [familieId] null), sonst null. Die App sieht
     * regelmäßig nach ([sperreNachsehen]).
     */
    var wartetAuf by mutableStateOf(speicher.getString(WARTET_AUF, null))
        private set
    /** Name dieser Familie. */
    var wartetName by mutableStateOf(speicher.getString(WARTET_NAME, "").orEmpty())
        private set
    var familienName by mutableStateOf(speicher.getString(FAMILIEN_NAME, "").orEmpty())
        private set
    /** Bundesland der Familie (für Feiertage und Ferien), legt der Ersteller fest. */
    var bundesland by mutableStateOf(Bundesland.aus(speicher.getString(BUNDESLAND, null)))
        private set
    /** So viele Jahre behält die Familie vergangene Termine, 0 = alles (siehe Aufraeumen). */
    var behalten by mutableStateOf(speicher.getInt(BEHALTEN, 0))
        private set
    var rolle by mutableStateOf(Rolle.aus(speicher.getString(ROLLE, null)))
        private set
    var mitglieder by mutableStateOf(ladeMitglieder())
        private set

    /** Verbundene Bildschirme der Familie (lädt der Familie-Bildschirm frisch, nicht gespeichert). */
    var bildschirme by mutableStateOf(emptyList<Bildschirm>())

    /** Gesperrte der Familie (nur beim Ersteller, lädt [mitgliederLaden], nicht gespeichert). */
    var gesperrte by mutableStateOf(emptyList<Gesperrt>())
        private set

    /** Wer auf die Bestätigung wartet (nur beim Ersteller, bringt jeder Abgleich mit, nicht gespeichert). */
    var beitritte by mutableStateOf(emptyList<Beitritt>())
        private set

    /** Lässt der Ersteller Eingeladene ohne Nachfrage herein? null = noch nicht bekannt. */
    var beitrittFrei by mutableStateOf(if (speicher.contains(BEITRITT_FREI)) speicher.getBoolean(BEITRITT_FREI, false) else null)
        private set

    /** Code aus einem Bildschirm-QR-Code ("CODE" oder "CODE#fingerabdruck"), der Familie-Bildschirm fragt dann nach. */
    var offeneKopplung by mutableStateOf<String?>(null)

    /** Willkommen schon gesehen (gegründet, beigetreten oder „erst mal umsehen“). */
    var willkommenErledigt by mutableStateOf(speicher.getBoolean(WILLKOMMEN, false))
        private set

    /** Code aus einem geöffneten Einladungslink, bis der Beitreten-Bildschirm ihn übernimmt. */
    var offeneEinladung by mutableStateOf<String?>(null)

    /** Hinweis, wenn der Ersteller einen entfernt hat oder die Familie gelöscht wurde. */
    var hinweis by mutableStateOf<String?>(null)

    /** Erklärung für jemanden, der gerade gesperrt ist, sonst null. */
    val sperrText: String? get() = if (gesperrtIn == null) null else
        "Du bist ${if (gesperrtName.isBlank()) "in deiner Familie" else "in „$gesperrtName“"} gerade gesperrt. " +
            "Wer die Familie gegründet hat, kann dich wieder entsperren. Dann ist hier alles von selbst wieder da."

    /** Erklärung für jemanden, der auf die Bestätigung wartet, sonst null. */
    val wartetText: String? get() = if (wartetAuf == null) null else
        "Deine Anfrage ist angekommen. Wer ${if (wartetName.isBlank()) "die Familie" else "„$wartetName“"} gegründet hat, muss dich noch bestätigen. " +
            "Danach ist der Kalender von selbst da."

    val hatFamilie: Boolean get() = familieId != null
    val istErsteller: Boolean get() = rolle == Rolle.ERSTELLER
    /** Darf Termine und Listen ändern: kein Kind und kein Kinderschutz auf diesem Handy. */
    val darfSchreiben: Boolean get() = rolle != Rolle.KIND && !kinderschutz

    /** Darf auf der Einkaufsliste abhaken (auch mit Kinderschutz, nur Kinder-Konten nicht). */
    val darfAbhaken: Boolean get() = rolle != Rolle.KIND

    // ---------------- Kinderschutz ----------------

    private val schutz = context.getSharedPreferences("kinderschutz", Context.MODE_PRIVATE)

    /**
     * Kinderschutz auf diesem Handy (z. B. Familien-Tablet oder Handy an ein Kind ausgeliehen): Die App verhält sich
     * wie für ein Kind, also nur ansehen und abhaken. Einstellungen gehen nur mit der PIN.
     */
    var kinderschutz by mutableStateOf(schutz.getString(PIN, null) != null)
        private set

    fun kinderschutzAn(pin: String) {
        schutz.edit().putString(PIN, pinWert(pin)).apply()
        kinderschutz = true
    }

    /** PIN richtig? Der Wiederherstellungscode geht auch (falls die PIN vergessen ist). */
    fun pinStimmt(eingabe: String): Boolean {
        val gespeichert = schutz.getString(PIN, null) ?: return true
        if (pinWert(eingabe) == gespeichert) return true
        val c = code ?: return false
        fun ohne(s: String) = s.filter { it.isLetterOrDigit() }.uppercase()
        return ohne(eingabe).length >= 8 && ohne(eingabe) == ohne(c)
    }

    fun kinderschutzAus() {
        schutz.edit().remove(PIN).apply()
        kinderschutz = false
    }

    private fun pinWert(pin: String): String {
        val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(("familienzeit:" + pin.trim()).toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /** Wiederherstellungscode in Vierergruppen, oder null wenn noch kein Konto angelegt ist. Gilt für alle Familien. */
    val code: String?
        get() {
            if (haupt != null) return haupt.code
            val k = speicher.getString(KENNUNG, null) ?: return null
            val p = speicher.getString(PASSWORT, null) ?: return null
            if (nutzerId == null || codeVeraltet) return null
            return Wiederherstellungscode.lesbar(Wiederherstellungscode.zusammensetzen(k, p))
        }

    /**
     * Der Code wurde auf einem anderen Handy erneuert: der hier gespeicherte gilt nicht mehr. Dieses Handy bleibt mit
     * seinem eigenen Zugang angemeldet, zeigt den alten Code aber nicht mehr an (neuen per „Konto holen“ eingeben).
     */
    val codeVeraltet: Boolean get() = haupt?.codeVeraltet ?: veraltet
    private var veraltet by mutableStateOf(speicher.getBoolean(CODE_VERALTET, false))

    /** Dieses Handy wurde unter „Meine Geräte“ auf einem anderen Handy abgemeldet (setzt [Familien] zurück). */
    var nachAbmeldung: (() -> Unit)? = null

    fun willkommenFertig() {
        willkommenErledigt = true
        speicher.edit().putBoolean(WILLKOMMEN, true).apply()
    }

    // ---------------- Ablauf ----------------

    /**
     * Beim App-Start: Konto anlegen oder anmelden und Familie auffrischen. Ohne Netz still.
     * Sparsam: Mitglieder höchstens alle 12 Stunden (der Familie-Bildschirm lädt sie ohnehin frisch,
     * einen Wechsel der Familie oder Rolle meldet der Abgleich).
     */
    suspend fun start() {
        runCatching {
            anmelden()
            val her = System.currentTimeMillis() - speicher.getLong(MITGLIEDER_ZEIT, 0L)
            if (hatFamilie && (her > 12 * 3_600_000L || her < 0)) mitgliederLaden()
        }
    }

    /** Sorgt für ein gültiges Konto und gibt den Token zurück. */
    private suspend fun anmelden(): String {
        sperre.lock()
        try {
            return anmeldenOhneSperre()
        } finally {
            sperre.unlock()
        }
    }

    private suspend fun anmeldenOhneSperre(): String {
        token?.takeIf { Token.gueltig(it) }?.let {
            geraetEintragen(it)
            return it
        }
        geraetAnmelden()?.let { return it }
        var kennung = speicher.getString(KENNUNG, null)
        var passwort = speicher.getString(PASSWORT, null)
        if (platz > 0) return anmeldenWeitere(kennung, passwort)
        if (kennung == null || passwort == null) {
            // Neues Gerätekonto. Kennung belegt? Dann einfach eine neue.
            for (versuch in 0..2) {
                val k = Wiederherstellungscode.neueKennung()
                val p = Wiederherstellungscode.neuesPasswort()
                try {
                    Server.anfrage(
                        "POST", "/api/collections/users/records",
                        JSONObject()
                            .put("email", Wiederherstellungscode.email(k))
                            .put("password", Verschluesselung.anmeldePasswort(p))
                            .put("passwordConfirm", Verschluesselung.anmeldePasswort(p))
                            .put("name", name)
                            .put("pub", schluesselpaar().second),
                    )
                    kennung = k
                    passwort = p
                    speicher.edit().putString(KENNUNG, k).putString(PASSWORT, p).putBoolean(ANMELDUNG_NEU, true).commit()
                    break
                } catch (e: ServerFehler) {
                    if (e.keineVerbindung || e.status != 400 || versuch == 2) throw e
                }
            }
        }
        val antwort = try {
            mitCodeAnmelden(kennung!!, passwort!!, speicher.getBoolean(ANMELDUNG_NEU, false), zuerstAlt = true)
        } catch (e: ServerFehler) {
            // Konto gibt es auf dem Server nicht mehr (z. B. gelöscht): beim nächsten Mal neu anlegen.
            if (e.status == 400) vergessen()
            throw e
        }
        if (!speicher.getBoolean(ANMELDUNG_NEU, false)) speicher.edit().putBoolean(ANMELDUNG_NEU, true).apply()
        val t = antwort.getString("token")
        tokenMerken(t)
        uebernehmen(antwort.getJSONObject("record"))
        geraetEintragen(t)
        return t
    }

    // ---------------- Meine Geräte ----------------

    /**
     * Mit dem eigenen Zugang dieses Handys anmelden (seit Meine Geräte). null = kein Zugang (dann wie bisher mit dem
     * Passwort). Wurde das Handy auf einem anderen abgemeldet, vergisst es alles ([nachAbmeldung]).
     */
    private suspend fun geraetAnmelden(): String? {
        val id = geraete.getString(ZUGANG + platz, null) ?: return null
        val geheim = geraete.getString(GEHEIM + platz, null) ?: return null
        val antwort = try {
            Server.anfrage("POST", "/api/familienzeit/geraet/anmelden", JSONObject().put("id", id).put("geheim", geheim))
        } catch (e: ServerFehler) {
            if (e.status == 404 && e.message.orEmpty().contains("abgemeldet")) {
                geraetVergessen()
                abgemeldetLokal()
                nachAbmeldung?.invoke() ?: haupt?.nachAbmeldung?.invoke()
                throw ServerFehler(401, ABGEMELDET)
            }
            throw e
        }
        val t = antwort.getString("token")
        tokenMerken(t)
        uebernehmen(antwort.getJSONObject("record"))
        return t
    }

    /** Nach dem Anmelden mit Passwort: eigenen Zugang für dieses Handy anlegen (höchstens alle 6 Stunden ein Versuch). */
    private suspend fun geraetEintragen(t: String) {
        if (geraete.getString(ZUGANG + platz, null) != null) return
        val her = System.currentTimeMillis() - geraete.getLong(VERSUCH + platz, 0L)
        if (her in 0 until 6 * 3_600_000L) return
        geraete.edit().putLong(VERSUCH + platz, System.currentTimeMillis()).apply()
        val geheim = Verschluesselung.base64(java.security.SecureRandom().let { r -> ByteArray(32).also(r::nextBytes) })
        val inhalt = JSONObject().put("geraet", geraetKennung()).put("name", geraetName).put("geheim", geheim)
        if (platz > 0) haupt?.nutzerId?.let { inhalt.put("haupt", it) }
        runCatching { Server.anfrage("POST", "/api/familienzeit/geraet/neu", inhalt, t) }.getOrNull()?.optString("id")?.ifBlank { null }?.let { id ->
            geraete.edit().putString(ZUGANG + platz, id).putString(GEHEIM + platz, geheim).remove(VERSUCH + platz).commit()
        }
    }

    /** Kennung dieses Handys, gleich für alle Familien darauf (so erscheint es unter Meine Geräte nur einmal). */
    private fun geraetKennung(): String = geraete.getString(KENNUNG_GERAET, null) ?: synchronized(geraete) {
        geraete.getString(KENNUNG_GERAET, null) ?: java.util.UUID.randomUUID().toString().also {
            geraete.edit().putString(KENNUNG_GERAET, it).commit()
        }
    }

    private fun geraetVergessen() {
        geraete.edit().remove(ZUGANG + platz).remove(GEHEIM + platz).remove(VERSUCH + platz).commit()
    }

    /** Alle Handys mit diesem Konto, dieses zuerst, dann nach „zuletzt da“. */
    suspend fun geraeteLaden(): List<Geraet> {
        val ich = geraetKennung()
        val antwort = mitToken("GET", "/api/collections/geraete/records?perPage=200&sort=-zuletzt")
        val items = antwort.optJSONArray("items") ?: JSONArray()
        val liste = (0 until items.length()).mapNotNull { items.optJSONObject(it) }
        return liste.groupBy { it.optString("geraet") }.map { (kennung, eintraege) ->
            // Am liebsten der Eintrag des eigenen Kontos (die weiteren Familien desselben Handys hängen daran)
            val e = eintraege.firstOrNull { it.optString("konto") == nutzerId } ?: eintraege.first()
            Geraet(e.getString("id"), e.optString("name").ifBlank { "Handy" }, eintraege.maxOf { it.optString("zuletzt") }, kennung == ich)
        }.sortedWith(compareByDescending<Geraet> { it.diesesHandy }.thenByDescending { it.zuletzt })
    }

    /** Ein anderes Handy abmelden: es kommt nicht mehr an Konto und Familie (auch nicht an weitere Familien darauf). */
    suspend fun geraetAbmelden(geraet: Geraet) {
        try {
            mitToken("POST", "/api/familienzeit/geraet/abmelden", JSONObject().put("id", geraet.id))
        } catch (e: ServerFehler) {
            if (e.status != 404) throw e
        }
        // Alle Anmeldungen sind jetzt ungültig: dieses Handy meldet sich mit seinem eigenen Zugang neu an
        tokenMerken(null)
    }

    /** Beim Trennen: den eigenen Eintrag unter Meine Geräte entfernen. Ohne Netz bleibt er stehen (dort abmeldbar). */
    internal suspend fun eigenesGeraetAbmelden() {
        val id = geraete.getString(ZUGANG + platz, null) ?: return
        runCatching { mitToken("POST", "/api/familienzeit/geraet/abmelden", JSONObject().put("id", id)) }
    }

    /**
     * Neuen Wiederherstellungscode erstellen (z. B. nachdem ein Handy verloren ging). Der alte gilt danach nirgends mehr,
     * auch nicht für die weiteren Familien. Gibt den neuen Code lesbar zurück.
     */
    suspend fun codeErneuern(): String {
        if (platz != 0) return haupt?.codeErneuern() ?: throw ServerFehler(400, "Kein Konto.")
        if (codeVeraltet) throw ServerFehler(400, CODE_ANDERSWO)
        val k = speicher.getString(KENNUNG, null) ?: throw ServerFehler(0, Server.KEINE_VERBINDUNG)
        val alt = speicher.getString(PASSWORT, null) ?: throw ServerFehler(0, Server.KEINE_VERBINDUNG)
        val neu = Wiederherstellungscode.neuesPasswort()
        sperre.withLock {
            val t = anmeldenOhneSperre()
            // Der Server bekommt nie den Code selbst (der neue öffnet die Code-Kopie des Familienschlüssels), nur Abgeleitetes
            val weitere = JSONArray()
            for (nr in 1..Ableitung.GROESSTER_PLATZ) {
                val (ak, ap) = Ableitung.zugang(alt, nr)
                val (nk, np) = Ableitung.zugang(neu, nr)
                weitere.put(
                    JSONObject().put("alt", JSONObject().put("kennung", ak).put("passwort", ap))
                        .put("neu", JSONObject().put("kennung", nk).put("passwort", np)),
                )
            }
            val inhalt = JSONObject()
                .put("alt", Verschluesselung.anmeldePasswort(alt))
                .put("neu", Verschluesselung.anmeldePasswort(neu))
                .put("weitere", weitere)
            val a = Server.anfrage("POST", "/api/familienzeit/code-neu", inhalt, t)
            speicher.edit().putString(PASSWORT, neu).putBoolean(ANMELDUNG_NEU, true).remove(CODE_VERALTET)
                .putInt(CODE_STAND, a.getJSONObject("record").optInt("code_stand")).commit()
            veraltet = false
            tokenMerken(a.getString("token"))
            uebernehmen(a.getJSONObject("record"))
        }
        // Die weiteren Familien auf diesem Handy bekommen ihre neuen Zugänge (sie melden sich sonst mit dem eigenen Gerätezugang an)
        runCatching { nachCodeNeu?.invoke(neu) }
        return Wiederherstellungscode.lesbar(Wiederherstellungscode.zusammensetzen(k, neu))
    }

    /** Setzt [Familien]: neue Zugänge der weiteren Familien nach [codeErneuern]. */
    internal var nachCodeNeu: (suspend (neuesPasswort: String) -> Unit)? = null

    /** Für [Familien]: nach dem Erneuern den abgeleiteten Zugang dieses Platzes austauschen (Rest bleibt). */
    internal fun passwortErsetzen(kennung: String, passwort: String) {
        speicher.edit().putString(KENNUNG, kennung).putString(PASSWORT, passwort).commit()
        token = null
    }

    private fun abgemeldetLokal() {
        vergessen()
        name = ""
        willkommenErledigt = false
        speicher.edit().clear().commit()
        hinweis = ABGEMELDET
    }

    /**
     * Konto einer weiteren Familie: Zugang ist abgeleitet ([Ableitung]) und steht schon in den Einstellungen.
     * Gibt es das Konto am Server noch nicht, wird es jetzt mit genau diesem Zugang angelegt.
     */
    private suspend fun anmeldenWeitere(kennung: String?, passwort: String?): String {
        if (kennung == null || passwort == null) throw ServerFehler(400, "Kein Zugang für diese Familie.")
        val anmeldung = JSONObject().put("identity", Wiederherstellungscode.email(kennung)).put("password", passwort)
        val antwort = try {
            Server.anfrage("POST", "/api/collections/users/auth-with-password", anmeldung)
        } catch (e: ServerFehler) {
            if (e.status != 400) throw e
            Server.anfrage(
                "POST", "/api/collections/users/records",
                JSONObject()
                    .put("email", Wiederherstellungscode.email(kennung))
                    .put("password", passwort)
                    .put("passwordConfirm", passwort)
                    .put("name", name)
                    .put("pub", schluesselpaar().second),
            )
            Server.anfrage("POST", "/api/collections/users/auth-with-password", anmeldung)
        }
        val t = antwort.getString("token")
        tokenMerken(t)
        uebernehmen(antwort.getJSONObject("record"))
        geraetEintragen(t)
        return t
    }

    /**
     * Hauptkonto mit dem Wiederherstellungscode anmelden. Der Server bekommt nur das daraus abgeleitete Passwort
     * ([Verschluesselung.anmeldePasswort]), nie den Code. Ältere Konten haben noch das Code-Passwort am Server:
     * dann einmal damit anmelden und auf das abgeleitete umstellen.
     */
    private suspend fun mitCodeAnmelden(kennung: String, passwort: String, neu: Boolean, zuerstAlt: Boolean = false): JSONObject {
        val email = Wiederherstellungscode.email(kennung)
        val abgeleitet = Verschluesselung.anmeldePasswort(passwort)
        suspend fun mit(pw: String) = Server.anfrage("POST", "/api/collections/users/auth-with-password", JSONObject().put("identity", email).put("password", pw))
        if (neu) return mit(abgeleitet)
        // Erster Start nach dem Update: das Konto hat fast sicher noch das alte Passwort. Erst das versuchen,
        // sonst kostet ein Fehlversuch eine der wenigen Anmeldungen, die der Server in kurzer Zeit erlaubt.
        val alt = if (zuerstAlt) {
            try {
                mit(passwort)
            } catch (e: ServerFehler) {
                if (e.status != 400) throw e
                return mit(abgeleitet)
            }
        } else {
            try {
                return mit(abgeleitet)
            } catch (e: ServerFehler) {
                if (e.status != 400) throw e
            }
            mit(passwort)
        }
        val geaendert = runCatching {
            Server.anfrage(
                "PATCH", "/api/collections/users/records/${alt.getJSONObject("record").getString("id")}",
                JSONObject().put("oldPassword", passwort).put("password", abgeleitet).put("passwordConfirm", abgeleitet),
                alt.getString("token"),
            )
        }.isSuccess
        if (!geaendert) return alt
        // Das Ändern macht den alten Token ungültig: neu anmelden (mit kurzer Pause wegen der Anmelde-Bremse)
        repeat(3) { versuch ->
            try {
                return mit(abgeleitet)
            } catch (e: ServerFehler) {
                if (e.status != 429 && !e.keineVerbindung) throw e
                delay(3_500L * (versuch + 1))
            }
        }
        return mit(abgeleitet)
    }

    /** Kennung und Passwort des Wiederherstellungscodes (Hauptkonto), für den Schlüssel der Wiederherstellung. */
    internal fun codeZugang(): Pair<String, String>? {
        if (platz != 0) return haupt?.codeZugang()
        if (codeVeraltet) return null
        val k = speicher.getString(KENNUNG, null) ?: return null
        val p = speicher.getString(PASSWORT, null) ?: return null
        return k to p
    }

    /** Schlüsselpaar dieses Handys für dieses Konto (privat, öffentlich), entsteht beim ersten Gebrauch. */
    @Synchronized
    internal fun schluesselpaar(): Pair<String, String> {
        val priv = speicher.getString(PRIVAT, null)
        val pub = speicher.getString(OEFFENTLICH, null)
        if (priv != null && pub != null) return priv to pub
        val neu = Verschluesselung.schluesselpaar()
        speicher.edit().putString(PRIVAT, neu.first).putString(OEFFENTLICH, neu.second).commit()
        return neu
    }

    /** Nur anmelden, nie anlegen (zum Suchen weiterer Familien). false = Konto gibt es nicht. */
    internal suspend fun nurAnmelden(): Boolean {
        val k = speicher.getString(KENNUNG, null) ?: return false
        val p = speicher.getString(PASSWORT, null) ?: return false
        val antwort = try {
            Server.anfrage(
                "POST", "/api/collections/users/auth-with-password",
                JSONObject().put("identity", Wiederherstellungscode.email(k)).put("password", p),
            )
        } catch (e: ServerFehler) {
            if (e.status == 400) return false
            throw e
        }
        tokenMerken(antwort.getString("token"))
        uebernehmen(antwort.getJSONObject("record"))
        return true
    }

    /** Für [Familien]: Zugang einer weiteren Familie setzen (vor der ersten Anmeldung). */
    internal fun zugangSetzen(kennung: String, passwort: String, meinName: String) {
        speicher.edit().clear()
            .putString(KENNUNG, kennung).putString(PASSWORT, passwort)
            .putString(NAME, meinName).putBoolean(WILLKOMMEN, true)
            .commit()
        token = null
        name = meinName
        willkommenErledigt = true
    }

    /** Passwort des Hauptkontos (für die abgeleiteten Zugänge), null solange es noch kein Konto gibt. */
    internal suspend fun hauptPasswort(): String? {
        if (platz != 0) return null
        runCatching { anmelden() }
        if (codeVeraltet) throw ServerFehler(400, CODE_ANDERSWO)
        return speicher.getString(PASSWORT, null)
    }

    /** Anmelden, ohne etwas zu ändern (z. B. vor dem Ableiten). Ohne Netz still. */
    suspend fun bereit(): Boolean = runCatching { anmelden(); true }.getOrDefault(false)

    /** Anfrage mit Token. Ist er abgelaufen, einmal neu anmelden. */
    private suspend fun mitToken(methode: String, pfad: String, inhalt: JSONObject? = null): JSONObject {
        val t = anmelden()
        return try {
            Server.anfrage(methode, pfad, inhalt, t)
        } catch (e: ServerFehler) {
            if (e.status != 401) throw e
            tokenMerken(null)
            Server.anfrage(methode, pfad, inhalt, anmelden())
        }
    }

    /** Datei mit dem Gerätekonto hochladen (z. B. Foto einer Person). */
    suspend fun hochladen(pfad: String, feld: String, dateiname: String, mime: String, inhalt: ByteArray): JSONObject {
        val t = anmelden()
        return try {
            Server.hochladen(pfad, feld, dateiname, mime, inhalt, t)
        } catch (e: ServerFehler) {
            if (e.status != 401) throw e
            tokenMerken(null)
            Server.hochladen(pfad, feld, dateiname, mime, inhalt, anmelden())
        }
    }

    /** Anfrage mit dem Gerätekonto, z. B. für den Abgleich. */
    suspend fun anfrage(methode: String, pfad: String, inhalt: JSONObject? = null): JSONObject = mitToken(methode, pfad, inhalt)

    private fun tokenMerken(t: String?) {
        token = t
        speicher.edit().putString(TOKEN, t).apply()
    }

    private fun uebernehmen(nutzer: JSONObject) {
        val vorher = familieId
        val fam = nutzer.optString("family").ifBlank { null }
        // Vor familieId setzen: der Kalender räumt danach auf und behält bei einer Sperre den Schlüssel (Abo-Links)
        val gesperrt = if (fam == null) nutzer.optString("gesperrt").ifBlank { null } else null
        if (gesperrt != null && gesperrt == vorher) gesperrtName = familienName
        else if (gesperrt == null && fam != null && fam == gesperrtIn) familienName = gesperrtName
        else if (gesperrt != gesperrtIn) gesperrtName = ""
        gesperrtIn = gesperrt
        val gewartet = wartetAuf
        val gewartetName = wartetName
        wartetAuf = if (fam == null) nutzer.optString("wartet").ifBlank { null } else null
        wartetName = if (wartetAuf != null) nutzer.optString("wartet_name") else ""
        nutzerId = nutzer.getString("id")
        name = nutzer.optString("name")
        familieId = fam
        rolle = Rolle.aus(nutzer.optString("role"))
        if (platz == 0 && nutzer.has("code_stand")) {
            val stand = nutzer.optInt("code_stand")
            val bisher = speicher.getInt(CODE_STAND, -1)
            if (bisher in 0 until stand) {
                veraltet = true
                speicher.edit().putBoolean(CODE_VERALTET, true).apply()
            }
            if (stand > bisher) speicher.edit().putInt(CODE_STAND, stand).apply()
        }
        if (fam == null) {
            familienName = ""
            bundesland = null
            behalten = 0
            mitglieder = emptyList()
            gesperrte = emptyList()
            beitritte = emptyList()
            if (vorher != null) hinweis = sperrText ?: "Du bist nicht mehr in der Familie."
            if (gewartet != null && wartetAuf == null) {
                hinweis = (if (gewartetName.isBlank()) "Deine Anfrage" else "Deine Anfrage bei „$gewartetName“") + " wurde nicht bestätigt."
            } else if (wartetAuf != null) {
                hinweis = null
            }
        } else if (vorher == null) {
            hinweis = null
            if (fam == gewartet) familienName = gewartetName
        }
        speichern()
        // Hat der Ersteller geantwortet? Das Handy sagt Bescheid, auch wenn die App zu ist
        if (gewartet != null && wartetAuf == null && (fam == null || fam == gewartet)) beitrittEntschieden?.invoke(fam != null, gewartetName)
    }

    private fun speichern() {
        speicher.edit()
            .putString(NUTZER, nutzerId)
            .putString(NAME, name)
            .putString(FAMILIE, familieId)
            .putString(FAMILIEN_NAME, familienName)
            .putString(GESPERRT_IN, gesperrtIn)
            .putString(GESPERRT_NAME, gesperrtName)
            .putString(WARTET_AUF, wartetAuf)
            .putString(WARTET_NAME, wartetName)
            .apply { beitrittFrei.let { if (it == null) remove(BEITRITT_FREI) else putBoolean(BEITRITT_FREI, it) } }
            .putString(BUNDESLAND, bundesland?.name)
            .putInt(BEHALTEN, behalten)
            .putString(ROLLE, rolle?.wert)
            .putString(MITGLIEDER, JSONArray(mitglieder.map {
                JSONObject().put("id", it.id).put("name", it.name).put("role", it.rolle?.wert ?: "")
            }).toString())
            .apply()
    }

    private fun ladeMitglieder(): List<Mitglied> = runCatching {
        val liste = JSONArray(speicher.getString(MITGLIEDER, "[]"))
        (0 until liste.length()).map { i ->
            val m = liste.getJSONObject(i)
            Mitglied(m.getString("id"), m.optString("name"), Rolle.aus(m.optString("role")))
        }
    }.getOrDefault(emptyList())

    private fun vergessen() {
        token = null
        speicher.edit().clear().putBoolean(WILLKOMMEN, willkommenErledigt).commit()
        nutzerId = null
        gesperrtIn = null
        gesperrtName = ""
        gesperrte = emptyList()
        wartetAuf = null
        wartetName = ""
        beitritte = emptyList()
        beitrittFrei = null
        familieId = null
        familienName = ""
        bundesland = null
        behalten = 0
        rolle = null
        mitglieder = emptyList()
    }

    // ---------------- Familie ----------------

    /** Familie und Mitglieder vom Server holen. */
    suspend fun mitgliederLaden() {
        val ich = mitToken("GET", "/api/collections/users/records/${idNachAnmeldung()}")
        uebernehmen(ich)
        val fam = familieId ?: return
        val familie = mitToken("GET", "/api/collections/families/records/$fam")
        familienName = familie.optString("name")
        bundesland = Bundesland.aus(familie.optString("state"))
        behalten = familie.optInt("behalten")
        beitrittFrei = if (familie.has("beitritt_frei")) familie.optBoolean("beitritt_frei") else null
        val filter = Server.kodiert("family='$fam'")
        val liste = mitToken("GET", "/api/collections/users/records?filter=$filter&perPage=200&fields=id,name,role,bildschirm,gekoppelt_von")
            .getJSONArray("items")
        val alle = (0 until liste.length()).map { liste.getJSONObject(it) }
        mitglieder = alle.filter { !it.optBoolean("bildschirm") }.map { m ->
            Mitglied(m.getString("id"), m.optString("name"), Rolle.aus(m.optString("role")))
        }.sortedWith(compareBy({ it.rolle?.ordinal ?: 9 }, { it.name.lowercase() }))
        bildschirme = alle.filter { it.optBoolean("bildschirm") }.map { m ->
            Bildschirm(m.getString("id"), m.optString("name"), Rolle.aus(m.optString("role")) == Rolle.KIND, m.optString("gekoppelt_von"))
        }.sortedBy { it.name.lowercase() }
        // Ältere Server kennen das Sperren noch nicht: dann bleibt die Liste leer
        gesperrte = if (istErsteller) runCatching { gesperrteLaden() }.getOrDefault(gesperrte) else emptyList()
        if (istErsteller) runCatching { beitritteVomServer(mitToken("GET", "/api/familienzeit/beitritte").optJSONArray("beitritte")) }
        speicher.edit().putLong(MITGLIEDER_ZEIT, System.currentTimeMillis()).apply()
        speichern()
    }

    suspend fun nameAendern(neu: String) {
        val n = neu.trim().take(60)
        uebernehmen(mitToken("PATCH", "/api/collections/users/records/${idNachAnmeldung()}", JSONObject().put("name", n)))
        mitglieder = mitglieder.map { if (it.id == nutzerId) it.copy(name = n) else it }
        speichern()
    }

    suspend fun familieGruenden(familie: String, meinName: String) {
        if (meinName.isNotBlank() && meinName.trim() != name) nameAendern(meinName)
        val id = idNachAnmeldung()
        val f = mitToken(
            "POST", "/api/collections/families/records",
            JSONObject().put("name", familie.trim().take(60)).put("owner", id),
        )
        familienName = f.optString("name")
        mitgliederLaden()
    }

    /** Einladung einlösen. false = der Ersteller muss noch zustimmen ([wartetAuf]). */
    suspend fun beitreten(einladung: String, meinName: String): Boolean {
        if (meinName.isNotBlank() && meinName.trim() != name) nameAendern(meinName)
        mitToken("POST", "/api/familienzeit/beitreten", JSONObject().put("code", einladung).put("wartet", true))
        mitgliederLaden()
        return hatFamilie
    }

    // ---------------- Beitritt bestätigen ----------------

    /** Der Ersteller hat über die eigene Anfrage entschieden (ja/nein, Name der Familie). Setzt Benachrichtigungen. */
    var beitrittEntschieden: ((dabei: Boolean, familie: String) -> Unit)? = null

    /** Die Liste der Wartenden ist neu vom Server da. Setzt Benachrichtigungen. */
    var beitritteGeladen: ((List<Beitritt>) -> Unit)? = null

    /** Namen, die dieses Handy gerade selbst bestätigt hat („ist neu dabei“ braucht es dann nicht noch einmal). */
    internal val selbstBestaetigt = mutableSetOf<String>()

    fun beitritteVomServer(liste: JSONArray?) {
        if (liste == null) return
        beitritte = (0 until liste.length()).map { liste.getJSONObject(it) }.map {
            Beitritt(it.getString("user"), it.optString("name"), Rolle.aus(it.optString("role")), it.optString("seit"))
        }
        beitritteGeladen?.invoke(beitritte)
    }

    /** Ersteller lässt jemanden herein. false = die Person ist inzwischen in einer anderen Familie. */
    suspend fun beitrittBestaetigen(wer: Beitritt): Boolean {
        selbstBestaetigt += wer.name
        val antwort = beitrittAntworten(wer, "bestaetigen")
        runCatching { mitgliederLaden() }
        gleichAbgleichen?.invoke() // gibt den Familienschlüssel gleich weiter
        return antwort.optBoolean("dabei")
    }

    suspend fun beitrittAblehnen(wer: Beitritt) {
        beitrittAntworten(wer, "ablehnen")
    }

    private suspend fun beitrittAntworten(wer: Beitritt, aktion: String): JSONObject {
        fun weg() {
            beitritte = beitritte.filter { it.id != wer.id }
            beitritteGeladen?.invoke(beitritte)
        }
        val antwort = try {
            mitToken("POST", "/api/familienzeit/mitglied", JSONObject().put("user", wer.id).put("aktion", aktion))
        } catch (e: ServerFehler) {
            if (e.status == 404) weg() // zurückgezogen oder auf einem anderen Gerät beantwortet
            throw e
        }
        weg()
        return antwort
    }

    /** Eigene Anfrage zurückziehen. */
    suspend fun anfrageZurueckziehen() {
        mitToken("POST", "/api/familienzeit/verlassen")
        wartetAuf = null
        wartetName = ""
        hinweis = null
        speichern()
    }

    /** Eingeladene ohne Nachfrage hereinlassen (nur Ersteller). */
    suspend fun beitrittFreiAendern(frei: Boolean) {
        val fam = familieId ?: return
        beitrittFrei = mitToken("PATCH", "/api/collections/families/records/$fam", JSONObject().put("beitritt_frei", frei)).optBoolean("beitritt_frei")
        speichern()
    }

    // ---------------- Einladungen ----------------

    /** Vorschau einer Einladung (geht auch ohne Konto). Null, wenn abgelaufen oder benutzt. */
    suspend fun einladungsVorschau(code: String): EinladungsVorschau? = try {
        EinladungsVorschau.aus(Server.anfrage("GET", "/api/familienzeit/einladung/${Server.kodiert(code)}"))
    } catch (e: ServerFehler) {
        if (e.status == 404) null else throw e
    }

    /** Einladungen der Familie (nur Ersteller): offene und kürzlich angenommene, neueste zuerst. */
    suspend fun einladungenLaden(): List<Einladung> {
        val fam = familieId ?: return emptyList()
        val filter = Server.kodiert("family='$fam'")
        val liste = mitToken("GET", "/api/collections/invites/records?filter=$filter&sort=-created&perPage=50")
            .getJSONArray("items")
        return (0 until liste.length()).map { Einladung.aus(liste.getJSONObject(it)) }
    }

    suspend fun einladen(rolle: Rolle): Einladung {
        val fam = familieId ?: throw ServerFehler(400, "Du bist in keiner Familie.")
        return Einladung.aus(
            mitToken("POST", "/api/collections/invites/records", JSONObject().put("family", fam).put("role", rolle.wert)),
        )
    }

    suspend fun einladungZurueckziehen(einladung: Einladung) {
        try {
            mitToken("DELETE", "/api/collections/invites/records/${einladung.id}")
        } catch (e: ServerFehler) {
            if (e.status != 404) throw e
        }
    }

    suspend fun familieUmbenennen(neu: String) {
        val fam = familieId ?: return
        val f = mitToken("PATCH", "/api/collections/families/records/$fam", JSONObject().put("name", neu.trim().take(60)))
        familienName = f.optString("name")
        speichern()
    }

    /** Bundesland der Familie ändern (nur Ersteller). null = keins. */
    suspend fun bundeslandAendern(neu: Bundesland?) {
        val fam = familieId ?: return
        val f = mitToken("PATCH", "/api/collections/families/records/$fam", JSONObject().put("state", neu?.name ?: ""))
        bundesland = Bundesland.aus(f.optString("state"))
        speichern()
    }

    /** Bundesland, wie es der Abgleich gerade gemeldet hat (ändert ein anderes Mitglied es, zieht es hier mit). */
    fun bundeslandVomServer(kurz: String) {
        val neu = Bundesland.aus(kurz)
        if (neu != bundesland) {
            bundesland = neu
            speichern()
        }
    }

    /** Einstellen, wie viele Jahre vergangene Termine bleiben (Erwachsene, gilt für die ganze Familie). */
    suspend fun behaltenAendern(jahre: Int) {
        behalten = mitToken("POST", "/api/familienzeit/behalten", JSONObject().put("jahre", jahre)).optInt("behalten")
        speichern()
    }

    fun behaltenVomServer(jahre: Int) {
        if (jahre == behalten) return
        behalten = jahre
        speichern()
    }

    suspend fun rolleAendern(mitglied: Mitglied, neu: Rolle) {
        mitToken("POST", "/api/familienzeit/mitglied", JSONObject().put("user", mitglied.id).put("aktion", "rolle").put("role", neu.wert))
        mitglieder = mitglieder.map { if (it.id == mitglied.id) it.copy(rolle = neu) else it }
        speichern()
    }

    suspend fun entfernen(mitglied: Mitglied) {
        mitToken("POST", "/api/familienzeit/mitglied", JSONObject().put("user", mitglied.id).put("aktion", "entfernen"))
        mitglieder = mitglieder.filter { it.id != mitglied.id }
        speichern()
    }

    // ---------------- Sperren (nur Ersteller) ----------------

    private suspend fun gesperrteLaden(): List<Gesperrt> {
        val liste = mitToken("GET", "/api/familienzeit/sperren").optJSONArray("sperren") ?: return emptyList()
        return (0 until liste.length()).map { liste.getJSONObject(it) }.map {
            Gesperrt(it.getString("user"), it.optString("name"), it.optString("person"), it.optString("seit"), it.optInt("bildschirme"))
        }
    }

    /**
     * Mitglied sperren: Es ist sofort draußen, mit allen Geräten und den Bildschirmen, die es verbunden hat. Danach wechselt
     * die Familie den Schlüssel, damit der alte auf dessen Handy für Neues nichts mehr taugt.
     */
    suspend fun sperren(mitglied: Mitglied) {
        mitToken("POST", "/api/familienzeit/mitglied", JSONObject().put("user", mitglied.id).put("aktion", "sperren"))
        mitglieder = mitglieder.filter { it.id != mitglied.id }
        speichern()
        runCatching { mitgliederLaden() }
        gleichAbgleichen?.invoke()
    }

    /**
     * Sperre aufheben: zurück mit alter Rolle, Person und allen Geräten, ohne Einladung. false = die Person ist inzwischen in
     * einer anderen Familie, dann fällt nur die Sperre weg.
     */
    suspend fun entsperren(gesperrt: Gesperrt): Boolean {
        val antwort = mitToken("POST", "/api/familienzeit/mitglied", JSONObject().put("user", gesperrt.id).put("aktion", "entsperren"))
        gesperrte = gesperrte.filter { it.id != gesperrt.id }
        runCatching { mitgliederLaden() }
        gleichAbgleichen?.invoke() // gibt den Familienschlüssel gleich weiter
        return antwort.optBoolean("zurueck")
    }

    /** Gesperrt oder noch nicht bestätigt? Nachsehen, ob es weitergeht (der Kalender reagiert auf [familieId]). */
    suspend fun sperreNachsehen() {
        // Zu Ende führen, auch wenn die Seite verschwindet, sobald die Familie da ist: sonst fehlen die Mitglieder
        if (gesperrtIn != null || wartetAuf != null) withContext(NonCancellable) { mitgliederLaden() }
    }

    suspend fun verlassen() {
        mitToken("POST", "/api/familienzeit/verlassen")
        familieVerlassenLokal()
    }

    suspend fun familieLoeschen() {
        val fam = familieId ?: return
        mitToken("DELETE", "/api/collections/families/records/$fam")
        familieVerlassenLokal()
    }

    private fun familieVerlassenLokal() {
        familieId = null
        familienName = ""
        bundesland = null
        behalten = 0
        rolle = null
        mitglieder = emptyList()
        beitritte = emptyList()
        beitrittFrei = null
        speichern()
    }

    // ---------------- Konto ----------------

    /** Konto und alle Daten auf dem Server löschen. Beim Ersteller verschwindet die ganze Familie. */
    suspend fun kontoLoeschen() {
        val id = idNachAnmeldung()
        try {
            mitToken("DELETE", "/api/collections/users/records/$id")
        } catch (e: ServerFehler) {
            if (e.status != 404) throw e
        }
        geraetVergessen()
        vergessen()
        name = ""
        willkommenErledigt = false
        speicher.edit().clear().commit()
    }

    /**
     * Nur dieses Handy trennen: Konto und Familie werden hier vergessen, auf dem Server bleibt alles
     * (die Person und die anderen Handys mit demselben Konto merken nichts). Danach fängt das Handy neu an.
     */
    fun diesesHandyTrennen() {
        geraetVergessen()
        vergessen()
        name = ""
        willkommenErledigt = false
        speicher.edit().clear().commit()
    }

    /**
     * Konto von einem anderen Gerät holen (neues Handy oder zweites Gerät derselben Person).
     * Das bisherige Gerätekonto wird nur gelöscht, wenn es leer war, oder mit [ersetzen]: Es ist gerade erst
     * per Einladung beigetreten und die Person stand schon in der Familie (sonst stünde sie doppelt da).
     * Ein Ersteller wird nie gelöscht, sonst verschwände seine Familie.
     */
    suspend fun wiederherstellen(eingabe: String, ersetzen: Boolean = false) {
        val (kennung, passwort) = Wiederherstellungscode.zerlegen(eingabe)
            ?: throw ServerFehler(400, "Der Code hat 24 Zeichen. Bitte genau prüfen.")
        val antwort = try {
            mitCodeAnmelden(kennung, passwort, neu = false)
        } catch (e: ServerFehler) {
            if (e.status == 400) throw ServerFehler(400, "Diesen Code kennen wir nicht. Bitte genau prüfen.")
            throw e
        }
        val neu = antwort.getJSONObject("record")
        // Zweites Handy derselben Person in derselben Familie (z. B. mit zwei Handys angemeldet): das bisherige
        // Konto dieses Handys verlässt die Familie und wird gelöscht. Seine Person bleibt (ohne Handy) mit allen
        // Terminen und lässt sich danach unter Familie zusammenlegen. Nie beim Ersteller.
        val gleicheFamilie = hatFamilie && neu.optString("family").isNotBlank() && neu.optString("family") == familieId
        val loeschbar = !hatFamilie || ((ersetzen || gleicheFamilie) && rolle != Rolle.ERSTELLER)
        val alteId = nutzerId
        val altesKonto = if (loeschbar && alteId != null && alteId != neu.getString("id")) {
            token ?: if (hatFamilie) runCatching { anmelden() }.getOrNull() else null
        } else {
            null
        }
        if (altesKonto != null && alteId != null) {
            if (hatFamilie) runCatching { Server.anfrage("POST", "/api/familienzeit/verlassen", token = altesKonto) }
            runCatching { Server.anfrage("DELETE", "/api/collections/users/records/$alteId", token = altesKonto) }
        }
        sperre.withLock {
            // Anderes Konto: der Gerätezugang des bisherigen gilt nicht mehr. Der eingegebene Code ist der gültige.
            if (alteId != neu.getString("id")) geraetVergessen()
            speicher.edit().putString(KENNUNG, kennung).putString(PASSWORT, passwort).putBoolean(ANMELDUNG_NEU, true)
                .remove(CODE_VERALTET).putInt(CODE_STAND, neu.optInt("code_stand")).commit()
            veraltet = false
            wartetAuf = null // eine offene Anfrage gehörte dem bisherigen Konto
            tokenMerken(antwort.getString("token"))
            uebernehmen(antwort.getJSONObject("record"))
            geraetEintragen(antwort.getString("token"))
        }
        hinweis = null
        if (hatFamilie) mitgliederLaden()
        // Gleiche Person, anderes Handy: der übrig gebliebene Eintrag des alten Kontos geht gleich in die eigene Person auf
        if (gleicheFamilie && altesKonto != null && alteId != null) runCatching { nachUmzugInDerFamilie?.invoke(alteId) }
        // Weitere Familien desselben Codes mitholen
        runCatching { nachWiederherstellen?.invoke() }
    }

    /** Setzt der Kalender: dieses Handy hat das Konto derselben Person übernommen, alte Person zusammenlegen. */
    var nachUmzugInDerFamilie: (suspend (alteNutzerId: String) -> Unit)? = null

    /** Setzt der Kalender: jemand ist der Familie beigetreten (Schlüssel gleich weitergeben). */
    var neuesMitglied: (suspend () -> Unit)? = null

    /** Setzt der Kalender: im Hintergrund gleich abgleichen, ohne darauf zu warten. */
    var gleichAbgleichen: (() -> Unit)? = null

    /** Setzt [Familien]: nach dem Wiederherstellen die weiteren Familien suchen. */
    internal var nachWiederherstellen: (suspend () -> Unit)? = null

    private suspend fun idNachAnmeldung(): String {
        anmelden()
        return nutzerId ?: throw ServerFehler(0, Server.KEINE_VERBINDUNG)
    }

    private companion object {
        const val KENNUNG = "kennung"
        const val PASSWORT = "passwort"
        const val NUTZER = "nutzer"
        const val NAME = "name"
        const val FAMILIE = "familie"
        const val FAMILIEN_NAME = "familien_name"
        const val GESPERRT_IN = "gesperrt_in"
        const val GESPERRT_NAME = "gesperrt_name"
        const val WARTET_AUF = "wartet_auf"
        const val WARTET_NAME = "wartet_name"
        const val BEITRITT_FREI = "beitritt_frei"
        const val BUNDESLAND = "bundesland"
        const val BEHALTEN = "behalten"
        const val ROLLE = "rolle"
        const val PIN = "pin"
        const val MITGLIEDER = "mitglieder"
        const val WILLKOMMEN = "willkommen"
        const val TOKEN = "token"
        const val MITGLIEDER_ZEIT = "mitglieder_zeit"
        const val ANMELDUNG_NEU = "anmeldung_neu"
        const val PRIVAT = "schluessel_privat"
        const val OEFFENTLICH = "schluessel_oeffentlich"
        const val CODE_STAND = "code_stand"
        const val CODE_VERALTET = "code_veraltet"
        const val GERAETE_DATEI = "geraet"
        const val KENNUNG_GERAET = "kennung"
        const val ZUGANG = "zugang_"
        const val GEHEIM = "geheim_"
        const val VERSUCH = "versuch_"
    }
}
