package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Tresor
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.Instant

/**
 * Abo-Link in einer verschlüsselten Familie: Kalender-Apps (Outlook, iPhone …) können nichts entschlüsseln.
 * Wer einen Abo-Link eingeschaltet hat, legt darum eine Kopie genau der Termine auf den Server, die der Link
 * zeigt (ganze Familie oder eine Person, Vergangenes bis ein Jahr zurück), verschlossen mit dem Geheimnis des Links
 * ([AboGeheimnis]). Ohne Abo-Link gibt es keine Kopie. Geschickt wird sie nur, wenn sich etwas geändert hat (Prüfwert).
 */
object AboKopie {
    /** Eigener Abo-Link aus der Lage vom Server: [stand] der Kopie dort, [link] = verschlossene Adresse. */
    data class Lage(val id: String, val stand: String, val link: String)

    /** [abos]: umgestellte eigene Links. [alte]: gibt es noch Links von früher, deren Adresse der Server kennt? (null = nicht bekannt) */
    suspend fun auffrischen(konto: Konto, db: Datenbank, tresor: Tresor, abos: List<Lage>, alte: Boolean?) {
        val fam = konto.familieId ?: return
        if (alte == false) tresor.aboUmstellungFertig(fam)
        if (abos.isEmpty() && alte != true) return
        val personen = db.alle(Abgleich.PERSONEN)
        val termine = db.alle(Abgleich.TERMINE)
        val kopien = mutableMapOf<String, String>()
        fun kopieFuer(person: String) = kopien.getOrPut(person) { kopie(personen, termine, person, Instant.now()).toString() }
        var fehler: Throwable? = null
        for (a in abos) runCatching {
            // Für wen der Link ist, sagt der verschlossene Teil, nicht der Server
            val innen = Abo.oeffnen(konto, tresor, fam, a.link) ?: return@runCatching
            if (Abo.veraltet(konto, tresor, fam, a.link)) Abo.merken(konto, tresor, a.id, innen)
            val g = AboGeheimnis.ausAdresse(innen.url) ?: return@runCatching
            val k = kopieFuer(innen.person)
            if (AboGeheimnis.pruefwert(g, k) != a.stand) Abo.ablegen(konto, a.id, g, k)
        }.onFailure { fehler = it }
        // Links von früher einmal umstellen. Danach nie wieder: neue solche Links gibt es nicht mehr.
        if (alte == true && !tresor.aboUmgestellt(fam)) {
            Abo.laden(konto, tresor).filter { !it.umgestellt }.forEach { Abo.umstellen(konto, tresor, it, ::kopieFuer) }
            tresor.aboUmstellungFertig(fam)
        }
        fehler?.let { throw it }
    }

    /** Kopie im Format, das der Server in einen Kalender (ICS) verwandelt. */
    fun kopie(personen: List<JSONObject>, termine: List<JSONObject>, person: String, jetzt: Instant): JSONObject {
        val grenze = jetzt.minus(Duration.ofDays(365))
        val liste = JSONArray()
        for (t in termine.sortedBy { it.optString("start_at") }) {
            if (t.optString("deleted_at").isNotEmpty() || t.optString("start_at").isEmpty()) continue
            if (!gehoertZu(t, person)) continue
            if (t.optString("sicht").isNotEmpty()) continue // private Termine nie in den Abo-Link
            val ende = Umwandlung.zeit(t.optString("end_at")) ?: Umwandlung.zeit(t.optString("start_at"))
            val bis = Umwandlung.zeit(t.optString("repeat_until"))
            val laeuft = (ende != null && !ende.isBefore(grenze)) ||
                (t.optString("repeat").isNotEmpty() && (bis == null || !bis.isBefore(grenze)))
            if (!laeuft) continue
            liste.put(
                JSONObject()
                    .put("id", t.optString("id"))
                    .put("title", t.optString("title"))
                    .put("start_at", t.optString("start_at"))
                    .put("end_at", t.optString("end_at"))
                    .put("all_day", t.optBoolean("all_day"))
                    .put("time_zone", t.optString("time_zone"))
                    .put("persons", t.optJSONArray("persons") ?: JSONArray())
                    .put("brings", t.optString("brings"))
                    .put("picks_up", t.optString("picks_up"))
                    .put("location", t.optString("location"))
                    .put("note", t.optString("note"))
                    .put("repeat", t.optString("repeat"))
                    .put("repeat_until", t.optString("repeat_until"))
                    .put("skip_dates", t.optJSONArray("skip_dates") ?: JSONArray())
                    .put("updated", t.optString("updated")),
            )
        }
        // Link für eine Person: Geburtstag nur von ihr, Namen nur von ihr und von allen, die in ihren Terminen vorkommen
        val noetig = mutableSetOf(person)
        for (i in 0 until liste.length()) {
            val t = liste.getJSONObject(i)
            val ids = t.getJSONArray("persons")
            for (n in 0 until ids.length()) noetig += ids.optString(n)
            noetig += t.optString("brings")
            noetig += t.optString("picks_up")
        }
        val p = JSONObject()
        for (j in personen) {
            val id = j.optString("id").ifEmpty { continue }
            if (person.isNotEmpty() && id !in noetig) continue
            val eintrag = JSONObject().put("id", id).put("name", j.optString("name"))
            if (person.isEmpty() || id == person) eintrag.put("birthday", j.optString("birthday"))
            p.put(id, eintrag)
        }
        return JSONObject().put("personen", p).put("termine", liste)
    }

    private fun gehoertZu(t: JSONObject, person: String): Boolean {
        if (person.isEmpty()) return true
        val p = t.optJSONArray("persons")
        val ids = (0 until (p?.length() ?: 0)).map { p!!.optString(it) }
        return ids.isEmpty() || person in ids || t.optString("brings") == person || t.optString("picks_up") == person
    }
}
