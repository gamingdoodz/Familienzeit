package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Server
import de.gamingdoodz.familienzeit.konto.ServerFehler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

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
 * (Personen, Termine, Vorlagen, Einkaufsliste, Aufgaben, Haken, Essensplan, Infos, Löschliste), dazu Familie, Rolle und die Lage der Serverabsprache.
 * Ist nichts passiert, ist die Antwort winzig.
 */
class Abgleich(private val konto: Konto, private val db: Datenbank) {

    /** Ergebnis eines Durchgangs. */
    data class Ergebnis(val lage: Lage, val abgelehnt: Int, val familieGeaendert: Boolean)

    /** Wartende Änderungen senden. Wirft [ServerFehler] bei fehlender Verbindung oder Serverproblem. */
    suspend fun senden(familie: String): Int = withContext(Dispatchers.IO) {
        var abgelehnt = 0
        val liste = db.ausgang().sortedWith(REIHENFOLGE)
        for ((i, stueck) in liste.chunked(50).withIndex()) {
            // Der Server nimmt höchstens 3 Stapel pro Sekunde an: bei sehr vielen Änderungen kurz verschnaufen
            if (i > 0) delay(400)
            try {
                stapel(familie, stueck)
            } catch (e: ServerFehler) {
                if (voruebergehend(e)) throw e
                // Ein Eintrag passt nicht: der Stapel ist ganz zurückgerollt. Dann einzeln, damit der Rest durchkommt.
                for (a in stueck) if (!einzeln(familie, a)) abgelehnt++
            }
        }
        abgelehnt
    }

    /** Änderungen vom Server holen. */
    suspend fun holen(familie: String): Ergebnis = withContext(Dispatchers.IO) {
        var lage = Lage.SPARSAM
        var runde = 0
        while (true) {
            val q = SAMMLUNGEN.joinToString("&") { (coll, k) -> "$k=" + Server.kodiert(db.stand(coll)) }
            val antwort = konto.anfrage("GET", "/api/familienzeit/abgleich?$q")
            lage = Lage.aus(antwort.optString("lage"))

            val ich = antwort.optJSONObject("ich")
            val fam = ich?.optString("family").orEmpty().ifBlank { null }
            // Bundesland der Familie zieht mit (ältere Server schicken es noch nicht)
            if (ich?.has("state") == true && ich.optString("family") == familie) konto.bundeslandVomServer(ich.optString("state"))
            if (fam != familie || ich?.optString("role").orEmpty() != konto.rolle?.wert.orEmpty()) {
                // Rolle geändert, entfernt oder Familie gelöscht: Konto auffrischen, der Kalender reagiert darauf
                runCatching { konto.mitgliederLaden() }
                if (fam != familie) return@withContext Ergebnis(lage, 0, familieGeaendert = true)
            }

            for ((coll, _) in SAMMLUNGEN) {
                val items = antwort.optJSONArray(coll) ?: continue
                val liste = objekte(items)
                if (liste.isEmpty()) continue
                if (coll == TOMBSTONES) {
                    liste.groupBy { it.optString("coll") }.forEach { (c, l) -> db.entfernt(c, l.map { it.optString("record") }) }
                } else {
                    db.vomServer(coll, liste)
                }
                liste.maxOfOrNull { it.optString("updated") }?.let { db.standSetzen(coll, it) }
            }
            // erster Abgleich: Löschliste erst ab jetzt nötig
            if (db.stand(TOMBSTONES).isEmpty()) antwort.optString("jetzt").ifBlank { null }?.let { db.standSetzen(TOMBSTONES, it) }

            if (!antwort.optBoolean("mehr") || ++runde >= 20) break
        }
        Ergebnis(lage, 0, familieGeaendert = false)
    }

    // ---------------- Senden ----------------

    private suspend fun stapel(familie: String, stueck: List<Aenderung>) {
        if (stueck.size == 1) {
            if (!einzeln(familie, stueck[0])) throw ServerFehler(400, "abgelehnt")
            return
        }
        val anfragen = JSONArray()
        for (a in stueck) {
            val r = JSONObject().put("method", methode(a)).put("url", pfad(a))
            koerper(familie, a)?.let { r.put("body", it) }
            anfragen.put(r)
        }
        val antwort = konto.anfrage("POST", "/api/batch", JSONObject().put("requests", anfragen))
        val ergebnisse = antwort.optJSONArray("liste") ?: JSONArray()
        stueck.forEachIndexed { i, a ->
            val body = ergebnisse.optJSONObject(i)?.optJSONObject("body")
            db.gesendet(a, body?.takeIf { it.has("id") })
        }
    }

    /** Eine Änderung einzeln senden. false = endgültig abgelehnt (wird verworfen). */
    private suspend fun einzeln(familie: String, a: Aenderung): Boolean {
        try {
            val antwort = konto.anfrage(methode(a), pfad(a), koerper(familie, a))
            db.gesendet(a, antwort.takeIf { it.has("id") })
            return true
        } catch (e: ServerFehler) {
            if (voruebergehend(e)) throw e
            when {
                // schon gelöscht oder nie da gewesen
                a.aktion == Aktion.LOESCHEN && e.status == 404 -> { db.gesendet(a, null); return true }
                // Anlegen kam schon einmal an (Antwort ging verloren): als Ändern nachschieben
                a.aktion == Aktion.ANLEGEN && e.status == 400 -> {
                    val geaendert = runCatching {
                        konto.anfrage("PATCH", "/api/collections/${a.coll}/records/${a.id}", ohneKennung(a.felder))
                    }.getOrNull()
                    if (geaendert != null) { db.gesendet(a, geaendert); return true }
                }
            }
            db.verwerfen(a)
            nachladen(a.coll, a.id)
            return false
        }
    }

    /** Nach einer Ablehnung den echten Stand vom Server holen, damit das Handy nichts Falsches zeigt. */
    private suspend fun nachladen(coll: String, id: String) {
        try {
            db.vomServer(coll, konto.anfrage("GET", "/api/collections/$coll/records/$id"))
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

    private fun koerper(familie: String, a: Aenderung): JSONObject? = when (a.aktion) {
        Aktion.ANLEGEN -> ohneKennung(a.felder).put("id", a.id).put("family", familie)
        Aktion.AENDERN -> ohneKennung(a.felder)
        Aktion.LOESCHEN -> null
    }

    private fun ohneKennung(j: JSONObject): JSONObject {
        val k = JSONObject(j.toString())
        for (f in GESCHUETZT) k.remove(f)
        return k
    }

    private fun voruebergehend(e: ServerFehler) = e.keineVerbindung || e.status == 401 || e.status == 429 || e.status >= 500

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
        const val TOMBSTONES = "tombstones"

        /** Sammlung und Kürzel im Abgleich-Aufruf. */
        private val SAMMLUNGEN = listOf(PERSONEN to "p", TERMINE to "e", VORLAGEN to "t", EINKAUF to "s", AUFGABEN to "a", HAKEN to "l", ESSEN to "m", INFOS to "i", TOMBSTONES to "g")

        private val GESCHUETZT = listOf(
            "id", "family", "created", "updated", "collectionId", "collectionName", "expand", "created_by", "updated_by",
        )

        /** Erst Personen anlegen (Termine verweisen darauf), beim Löschen umgekehrt. */
        private val REIHENFOLGE = compareBy<Aenderung>(
            { if (it.aktion == Aktion.LOESCHEN) 1 else 0 },
            {
                val rang = listOf(PERSONEN, VORLAGEN, TERMINE, EINKAUF, AUFGABEN, HAKEN, ESSEN, INFOS).indexOf(it.coll)
                if (it.aktion == Aktion.LOESCHEN) -rang else rang
            },
            { it.nr },
        )
    }
}
