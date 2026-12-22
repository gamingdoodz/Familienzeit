package de.gamingdoodz.familienzeit.konto

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.gamingdoodz.familienzeit.daten.Bundesland
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

data class Mitglied(val id: String, val name: String, val rolle: Rolle?)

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
    var familienName by mutableStateOf(speicher.getString(FAMILIEN_NAME, "").orEmpty())
        private set
    /** Bundesland der Familie (für Feiertage und Ferien), legt der Ersteller fest. */
    var bundesland by mutableStateOf(Bundesland.aus(speicher.getString(BUNDESLAND, null)))
        private set
    var rolle by mutableStateOf(Rolle.aus(speicher.getString(ROLLE, null)))
        private set
    var mitglieder by mutableStateOf(ladeMitglieder())
        private set

    /** Verbundene Bildschirme der Familie (lädt der Familie-Bildschirm frisch, nicht gespeichert). */
    var bildschirme by mutableStateOf(emptyList<Bildschirm>())

    /** Code aus einem Bildschirm-QR-Code ("CODE" oder "CODE#fingerabdruck"), der Familie-Bildschirm fragt dann nach. */
    var offeneKopplung by mutableStateOf<String?>(null)

    /** Willkommen schon gesehen (gegründet, beigetreten oder „erst mal umsehen“). */
    var willkommenErledigt by mutableStateOf(speicher.getBoolean(WILLKOMMEN, false))
        private set

    /** Code aus einem geöffneten Einladungslink, bis der Beitreten-Bildschirm ihn übernimmt. */
    var offeneEinladung by mutableStateOf<String?>(null)

    /** Hinweis, wenn der Ersteller einen entfernt hat oder die Familie gelöscht wurde. */
    var hinweis by mutableStateOf<String?>(null)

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
            if (nutzerId == null) return null
            return Wiederherstellungscode.lesbar(Wiederherstellungscode.zusammensetzen(k, p))
        }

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
        token?.takeIf { Token.gueltig(it) }?.let { return it }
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
        return t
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
        nutzerId = nutzer.getString("id")
        name = nutzer.optString("name")
        familieId = fam
        rolle = Rolle.aus(nutzer.optString("role"))
        if (fam == null) {
            familienName = ""
            bundesland = null
            mitglieder = emptyList()
            if (vorher != null) hinweis = "Du bist nicht mehr in der Familie."
        }
        speichern()
    }

    private fun speichern() {
        speicher.edit()
            .putString(NUTZER, nutzerId)
            .putString(NAME, name)
            .putString(FAMILIE, familieId)
            .putString(FAMILIEN_NAME, familienName)
            .putString(BUNDESLAND, bundesland?.name)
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
        familieId = null
        familienName = ""
        bundesland = null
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

    suspend fun beitreten(einladung: String, meinName: String) {
        if (meinName.isNotBlank() && meinName.trim() != name) nameAendern(meinName)
        mitToken("POST", "/api/familienzeit/beitreten", JSONObject().put("code", einladung))
        mitgliederLaden()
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
        rolle = null
        mitglieder = emptyList()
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
            speicher.edit().putString(KENNUNG, kennung).putString(PASSWORT, passwort).putBoolean(ANMELDUNG_NEU, true).commit()
            tokenMerken(antwort.getString("token"))
            uebernehmen(antwort.getJSONObject("record"))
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
        const val BUNDESLAND = "bundesland"
        const val ROLLE = "rolle"
        const val PIN = "pin"
        const val MITGLIEDER = "mitglieder"
        const val WILLKOMMEN = "willkommen"
        const val TOKEN = "token"
        const val MITGLIEDER_ZEIT = "mitglieder_zeit"
        const val ANMELDUNG_NEU = "anmeldung_neu"
        const val PRIVAT = "schluessel_privat"
        const val OEFFENTLICH = "schluessel_oeffentlich"
    }
}
