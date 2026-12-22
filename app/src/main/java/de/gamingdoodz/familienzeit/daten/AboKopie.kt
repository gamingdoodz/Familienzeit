package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.konto.Konto
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant

/**
 * Abo-Link in einer verschlüsselten Familie: Kalender-Apps (Outlook, iPhone …) können nichts entschlüsseln.
 * Wer einen Abo-Link eingeschaltet hat, legt darum eine lesbare Kopie genau der Termine auf den Server, die der Link
 * zeigt (ganze Familie oder eine Person, Vergangenes bis ein Jahr zurück). Ohne Abo-Link gibt es keine Kopie.
 * Die Kopie wird nur geschickt, wenn sich etwas geändert hat (Prüfwert).
 */
object AboKopie {
    /** [abos]: eigene Abo-Links vom Server, Person ("" = alle) und Stand der Kopie dort. */
    suspend fun auffrischen(konto: Konto, db: Datenbank, abos: List<Pair<String, String>>) {
        if (abos.isEmpty()) return
        val personen = db.alle(Abgleich.PERSONEN)
        val termine = db.alle(Abgleich.TERMINE)
        for ((person, stand) in abos) {
            val kopie = kopie(personen, termine, person, Instant.now())
            val neu = pruefwert(kopie)
            if (neu == stand) continue
            konto.anfrage(
                "POST", "/api/familienzeit/abo",
                JSONObject().put("person", person).put("aktion", "kopie").put("kopie", kopie).put("stand", neu),
            )
        }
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

    fun pruefwert(kopie: JSONObject): String =
        MessageDigest.getInstance("SHA-256").digest(kopie.toString().toByteArray()).joinToString("") { "%02x".format(it) }.take(32)
}
