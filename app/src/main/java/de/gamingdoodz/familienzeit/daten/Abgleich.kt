package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Server
import de.gamingdoodz.familienzeit.konto.ServerFehler
import de.gamingdoodz.familienzeit.konto.Rolle
import de.gamingdoodz.familienzeit.konto.Tresor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/** Lage der Serverabsprache, wie der Server sie meldet. */
enum class Lage(val wert: String) {
    FREI("frei"), SPARSAM("sparsam"), PAUSE("pause");

    companion object {
        fun aus(wert: String?): Lage = entries.firstOrNull { it.wert == wert } ?: SPARSAM
    }
}

/**
 * Sparsamer Abgleich mit dem Server.
 *
 * Senden: alle wartenden Änderungen in einem Aufruf über `/api/batch` (bis 50 Stück).
 * Holen: ein einziger Aufruf `/api/familienzeit/abgleich` liefert alle Änderungen seit dem letzten Stand
 * (Personen, Termine, Vorlagen, Einkaufsliste, Aufgaben, Haken, Essensplan, Infos, Zettel, Löschliste), dazu Familie, Rolle und die Lage der Serverabsprache.
 * Ist nichts passiert, ist die Antwort winzig.
 */
class Abgleich(private val konto: Konto, private val db: Datenbank, private val tresor: Tresor) {

    /** Ergebnis eines Durchgangs. [wartetAufSchluessel]: Familie ist verschlüsselt, dieses Handy hat den Schlüssel noch nicht. */
    data class Ergebnis(
        val lage: Lage,
        val abgelehnt: Int,
        val familieGeaendert: Boolean,
        val wartetAufSchluessel: Boolean = false,
        /** Eigene Abo-Links einer verschlüsselten Familie (für die Kopie der Termine). */
        val abos: List<AboKopie.Lage> = emptyList(),
        /** Gibt es noch Abo-Links von früher (Adresse und Kopie für den Server lesbar)? null = nicht bekannt. */
        val alteAbos: Boolean? = null,
        /** Wer gerade neu dazugekommen ist und von diesem Handy den Schlüssel bekommen hat (Namen). */
        val neuDabei: List<String> = emptyList(),
        /** Server kann „Wer sieht das?“ (verborgene Termine gibt er Ausgeschlossenen nicht heraus). null = unbekannt. */
        val sicht: Boolean? = null,
        /** Server kann „Nur für …“ (sicht "mit"). */
        val sichtMit: Boolean? = null,
        /** Server kann „Auch zeigen in“ (events.geteilt). */
        val geteilt: Boolean? = null,
        /** So viele Jahre bleiben vergangene Termine (0 = alles). null = Server kennt das noch nicht. */
        val behalten: Int? = null,
        /** Uhrzeit des Servers bei diesem Abgleich. */
        val jetzt: Instant? = null,
        /** Stand der Umfragen („Wer kommt?“), leer = keine, null = Server kennt sie noch nicht. */
        val umfragen: String? = null,
    )

    /** Familienschlüssel zum Senden: null = unverschlüsselt senden. Wirft, wenn er noch fehlt (dann nichts senden). */
    private class SchluesselFehlt : Exception()

    private fun sendeSchluessel(familie: String): ByteArray? = when (tresor.stand(familie)) {
        Tresor.Stand.OFFEN -> null
        Tresor.Stand.BEREIT -> tresor.schluessel(familie)
        Tresor.Stand.WARTET -> throw SchluesselFehlt()
    }

    /**
     * Wartende Änderungen senden. Wirft [ServerFehler] bei fehlender Verbindung oder Serverproblem.
     * Verschlüsselte Familie ohne Schlüssel auf diesem Handy: nichts senden, die Änderungen warten.
     */
    suspend fun senden(familie: String): Int = withContext(Dispatchers.IO) {
        try {
            return@withContext sendenMitSchluessel(familie)
        } catch (_: SchluesselFehlt) {
            return@withContext 0
        } catch (e: ServerFehler) {
            if (e.status != VERSCHLUESSELT) throw e
        }
        // Familie wurde inzwischen verschlüsselt (ein anderes Handy hat angefangen): Lage holen, noch einmal
        tresorAuffrischen(familie)
        try {
            sendenMitSchluessel(familie)
        } catch (_: SchluesselFehlt) {
            0
        } catch (e: ServerFehler) {
            if (e.status == VERSCHLUESSELT) throw ServerFehler(503, "Verschlüsselung wird eingerichtet") else throw e
        }
    }

    /** Nur die Lage der Verschlüsselung holen (ohne Daten). */
    suspend fun tresorAuffrischen(familie: String): Tresor.Stand {
        val antwort = konto.anfrage("GET", "/api/familienzeit/abgleich?v=5&nur=tresor")
        if (antwort.optJSONObject("ich")?.optString("family") != familie) return tresor.stand(familie)
        val e = tresor.nachAbgleich(familie, antwort.optJSONObject("tresor"))
        if (e.allesNeuHolen) db.staendeZuruecksetzen()
        return e.stand
    }

    private suspend fun sendenMitSchluessel(familie: String): Int {
        val k = sendeSchluessel(familie)
        var abgelehnt = 0
        // Der Server lernt die Pinnwand vielleicht erst nach der App: bis dahin warten Zettel, statt abgelehnt zu werden
        val zettel = db.stand(KANN_ZETTEL).isNotEmpty()
        val liste = db.ausgang().filter { zettel || it.coll != ZETTEL }.sortedWith(REIHENFOLGE)
        for ((i, stueck) in liste.chunked(50).withIndex()) {
            // Der Server nimmt höchstens 3 Stapel pro Sekunde an: bei sehr vielen Änderungen kurz verschnaufen
            if (i > 0) delay(400)
            try {
                stapel(familie, stueck, k)
            } catch (e: ServerFehler) {
                if (voruebergehend(e)) throw e
                // Ein Eintrag passt nicht: der Stapel ist ganz zurückgerollt. Dann einzeln, damit der Rest durchkommt.
                for (a in stueck) if (!einzeln(familie, a, k)) abgelehnt++
            }
        }
        return abgelehnt
    }

    /** Änderungen vom Server holen. */
    suspend fun holen(familie: String): Ergebnis = withContext(Dispatchers.IO) {
        var lage = Lage.SPARSAM
        var runde = 0
        var abos = emptyList<AboKopie.Lage>()
        var alteAbos: Boolean? = null
        val neuDabei = mutableListOf<String>()
        var sicht: Boolean? = null
        var sichtMit: Boolean? = null
        var geteilt: Boolean? = null
        var behalten: Int? = null
        var jetzt: Instant? = null
        var umfragen: String? = null
        while (true) {
            val q = SAMMLUNGEN.joinToString("&") { (coll, k) -> "$k=" + Server.kodiert(db.stand(coll)) }
            val antwort = konto.anfrage("GET", "/api/familienzeit/abgleich?v=5&$q")
            lage = Lage.aus(antwort.optString("lage"))
            val kann = antwort.optJSONArray("kann")?.let { k -> (0 until k.length()).map { k.optString(it) } }.orEmpty()
            sicht = "sicht" in kann
            sichtMit = "sicht_mit" in kann
            umfragen = if ("umfragen" in kann) antwort.optString("umfragen") else null
            geteilt = "geteilt" in kann
            merkeZettel("pinnwand" in kann)

            val ich = antwort.optJSONObject("ich")
            val fam = ich?.optString("family").orEmpty().ifBlank { null }
            // Bundesland der Familie zieht mit (ältere Server schicken es noch nicht)
            if (ich?.has("state") == true && ich.optString("family") == familie) konto.bundeslandVomServer(ich.optString("state"))
            if (ich?.has("behalten") == true && fam == familie) behalten = ich.optInt("behalten").also(konto::behaltenVomServer)
            jetzt = Umwandlung.zeit(antwort.optString("jetzt"))
            if (fam != familie || ich?.optString("role").orEmpty() != konto.rolle?.wert.orEmpty()) {
                // Rolle geändert, entfernt oder Familie gelöscht: Konto auffrischen, der Kalender reagiert darauf
                runCatching { konto.mitgliederLaden() }
                if (fam != familie) return@withContext Ergebnis(lage, 0, familieGeaendert = true)
            }

            konto.beitritteVomServer(antwort.optJSONArray("beitritte"))

            // Verschlüsselung: Schlüssel holen oder weitergeben. Ohne Schlüssel nichts speichern (später alles holen).
            val t = tresor.nachAbgleich(familie, antwort.optJSONObject("tresor"))
            neuDabei += t.neuDabei
            if (t.stand == Tresor.Stand.WARTET) return@withContext Ergebnis(lage, 0, familieGeaendert = false, wartetAufSchluessel = true)
            if (t.allesNeuHolen) {
                db.staendeZuruecksetzen()
                continue
            }
            val k = if (t.stand == Tresor.Stand.BEREIT) tresor.schluessel(familie) else null
            val stufe = tresor.stufe(familie)
            val umstellen = k != null && konto.rolle != Rolle.KIND && konto.rolle != null
            val alte = if (k != null) tresor.alteSchluessel(familie) else emptyList()
            if (k != null) antwort.optJSONObject("tresor")?.let { r ->
                alteAbos = if (r.has("abosNeu")) (r.optJSONArray("abos")?.length() ?: 0) > 0 else null
                abos = r.optJSONArray("abosNeu")?.let(::objekte).orEmpty().map { AboKopie.Lage(it.optString("id"), it.optString("stand"), it.optString("link")) }
            }

            for ((coll, _) in SAMMLUNGEN) {
                val items = antwort.optJSONArray(coll) ?: continue
                val liste = objekte(items)
                if (liste.isEmpty()) continue
                if (coll == TOMBSTONES) {
                    liste.groupBy { it.optString("coll") }.forEach { (c, l) -> db.entfernt(c, l.map { it.optString("record") }) }
                } else {
                    val offen = liste.map { lesbar(coll, it, k) }
                    db.vomServer(coll, offen)
                    // Noch lesbar beim Server (vor der Verschlüsselung angelegt): verschlüsselt zurückschicken
                    if (umstellen) liste.forEachIndexed { i, roh ->
                        // oder noch mit dem Schlüssel von vor einem Schlüsselwechsel: mit dem neuen zurückschicken
                        if (Geheimfelder.nochLesbar(coll, roh, stufe) || Geheimfelder.veraltet(coll, roh, k!!, alte)) {
                            val felder = Geheimfelder.zumNeuVerschluesseln(coll, offen[i], stufe)
                            if (felder.length() > 0) db.lokalAendern(coll, roh.optString("id"), felder)
                        }
                    }
                }
                liste.maxOfOrNull { it.optString("updated") }?.let { db.standSetzen(coll, it) }
            }
            // Termine, die (jetzt) vor mir verborgen sind: still vom Handy nehmen (ohne Papierkorb, ohne Hinweis)
            antwort.optJSONArray("verborgen")?.let(::objekte)?.takeIf { it.isNotEmpty() }?.let { weg ->
                db.entfernt(TERMINE, weg.map { it.optString("id") })
                val bisher = db.stand(TERMINE)
                weg.maxOf { it.optString("updated") }.takeIf { it > bisher }?.let { db.standSetzen(TERMINE, it) }
            }
            // erster Abgleich: Löschliste erst ab jetzt nötig
            if (db.stand(TOMBSTONES).isEmpty()) antwort.optString("jetzt").ifBlank { null }?.let { db.standSetzen(TOMBSTONES, it) }

            if (!antwort.optBoolean("mehr") || ++runde >= 20) break
        }
        Ergebnis(lage, 0, familieGeaendert = false, abos = abos, alteAbos = alteAbos, neuDabei = neuDabei, sicht = sicht, sichtMit = sichtMit, geteilt = geteilt, behalten = behalten, jetzt = jetzt, umfragen = umfragen)
    }

    private fun merkeZettel(kann: Boolean) {
        val wert = if (kann) "1" else ""
        if (db.stand(KANN_ZETTEL) != wert) db.standSetzen(KANN_ZETTEL, wert)
    }

    // ---------------- Senden ----------------

    private suspend fun stapel(familie: String, stueck: List<Aenderung>, k: ByteArray?) {
        if (stueck.size == 1) {
            if (!einzeln(familie, stueck[0], k)) throw ServerFehler(400, "abgelehnt")
            return
        }
        val anfragen = JSONArray()
        for (a in stueck) {
            val r = JSONObject().put("method", methode(a)).put("url", pfad(a))
            koerper(familie, a, k)?.let { r.put("body", it) }
            anfragen.put(r)
        }
        val antwort = konto.anfrage("POST", "/api/batch", JSONObject().put("requests", anfragen))
        val ergebnisse = antwort.optJSONArray("liste") ?: JSONArray()
        stueck.forEachIndexed { i, a ->
            val body = ergebnisse.optJSONObject(i)?.optJSONObject("body")
            db.gesendet(a, body?.takeIf { it.has("id") }?.let { lesbar(a.coll, it, k) })
        }
    }

    /** Eine Änderung einzeln senden. false = endgültig abgelehnt (wird verworfen). */
    private suspend fun einzeln(familie: String, a: Aenderung, k: ByteArray?): Boolean {
        try {
            val antwort = konto.anfrage(methode(a), pfad(a), koerper(familie, a, k))
            db.gesendet(a, antwort.takeIf { it.has("id") }?.let { lesbar(a.coll, it, k) })
            return true
        } catch (e: ServerFehler) {
            if (voruebergehend(e)) throw e
            when {
                // schon gelöscht oder nie da gewesen
                a.aktion == Aktion.LOESCHEN && e.status == 404 -> { db.gesendet(a, null); return true }
                // Anlegen kam schon einmal an (Antwort ging verloren): als Ändern nachschieben
                a.aktion == Aktion.ANLEGEN && e.status == 400 -> {
                    val geaendert = runCatching {
                        konto.anfrage("PATCH", "/api/collections/${a.coll}/records/${a.id}", verschluesselt(a, ohneKennung(a.felder), k))
                    }.getOrNull()
                    if (geaendert != null) { db.gesendet(a, lesbar(a.coll, geaendert, k)); return true }
                }
            }
            db.verwerfen(a)
            nachladen(a.coll, a.id, k)
            return false
        }
    }

    /** Nach einer Ablehnung den echten Stand vom Server holen, damit das Handy nichts Falsches zeigt. */
    private suspend fun nachladen(coll: String, id: String, k: ByteArray?) {
        try {
            db.vomServer(coll, lesbar(coll, konto.anfrage("GET", "/api/collections/$coll/records/$id"), k))
        } catch (e: ServerFehler) {
            if (e.status == 404) db.entfernt(coll, listOf(id))
        }
    }

    private fun methode(a: Aenderung) = when (a.aktion) {
        Aktion.ANLEGEN -> "POST"
        Aktion.AENDERN -> "PATCH"
        Aktion.LOESCHEN -> "DELETE"
    }

    private fun pfad(a: Aenderung) =
        if (a.aktion == Aktion.ANLEGEN) "/api/collections/${a.coll}/records" else "/api/collections/${a.coll}/records/${a.id}"

    private fun koerper(familie: String, a: Aenderung, k: ByteArray?): JSONObject? = when (a.aktion) {
        Aktion.ANLEGEN -> verschluesselt(a, ohneKennung(a.felder), k).put("id", a.id).put("family", familie)
        Aktion.AENDERN -> verschluesselt(a, ohneKennung(a.felder), k)
        Aktion.LOESCHEN -> null
    }

    /** Vom Server Empfangenes entschlüsseln (auch mit Schlüsseln von vor einem Schlüsselwechsel). */
    private fun lesbar(coll: String, json: JSONObject, k: ByteArray?): JSONObject =
        Geheimfelder.auf(coll, json, k, if (k != null) konto.familieId?.let(tresor::alteSchluessel).orEmpty() else emptyList())

    /** Mit Familienschlüssel: geschützte Felder verschlüsseln (siehe [Geheimfelder]). */
    private fun verschluesselt(a: Aenderung, felder: JSONObject, k: ByteArray?): JSONObject =
        if (k == null) {
            felder
        } else {
            Geheimfelder.zu(
                a.coll, a.id, felder, db.eintrag(a.coll, a.id), k,
                stufe = konto.familieId?.let(tresor::stufe) ?: 1, ich = konto.nutzerId.orEmpty(), neu = a.aktion == Aktion.ANLEGEN,
            )
        }

    private fun ohneKennung(j: JSONObject): JSONObject {
        val k = JSONObject(j.toString())
        for (f in GESCHUETZT) k.remove(f)
        return k
    }

    private fun voruebergehend(e: ServerFehler) =
        e.keineVerbindung || e.status == 401 || e.status == 429 || e.status >= 500 || e.status == VERSCHLUESSELT

    private fun objekte(a: JSONArray): List<JSONObject> = (0 until a.length()).mapNotNull { a.optJSONObject(it) }

    companion object {
        const val PERSONEN = "persons"
        const val TERMINE = "events"
        const val VORLAGEN = "templates"
        const val EINKAUF = "shopping"
        const val AUFGABEN = "tasks"
        const val HAKEN = "task_log"
        const val ESSEN = "meals"
        const val INFOS = "infos"
        const val ZETTEL = "notes"
        const val TOMBSTONES = "tombstones"

        /** Server: „Familie ist verschlüsselt, lesbar geht nicht mehr“ (erst Lage holen, dann verschlüsselt senden). */
        const val VERSCHLUESSELT = 423

        /** Merker in der Datenbank: dieser Server kennt die Pinnwand. */
        private const val KANN_ZETTEL = "kann_zettel"

        /** Sammlung und Kürzel im Abgleich-Aufruf. */
        private val SAMMLUNGEN = listOf(PERSONEN to "p", TERMINE to "e", VORLAGEN to "t", EINKAUF to "s", AUFGABEN to "a", HAKEN to "l", ESSEN to "m", INFOS to "i", ZETTEL to "n", TOMBSTONES to "g")

        private val GESCHUETZT = listOf(
            "id", "family", "created", "updated", "collectionId", "collectionName", "expand", "created_by", "updated_by",
        )

        /** Erst Personen anlegen (Termine verweisen darauf), beim Löschen umgekehrt. */
        private val REIHENFOLGE = compareBy<Aenderung>(
            { if (it.aktion == Aktion.LOESCHEN) 1 else 0 },
            {
                val rang = listOf(PERSONEN, VORLAGEN, TERMINE, EINKAUF, AUFGABEN, HAKEN, ESSEN, INFOS, ZETTEL).indexOf(it.coll)
                if (it.aktion == Aktion.LOESCHEN) -rang else rang
            },
            { it.nr },
        )
    }
}
