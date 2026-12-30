package de.gamingdoodz.familienzeit.daten

import org.json.JSONObject
import java.time.ZoneId
import java.util.TreeMap

/**
 * Gelesene Einträge einer Sammlung. Nach dem ersten Mal liest er nur, was sich in der Datenbank geändert hat: Abhaken im
 * Laden soll nicht jedes Mal tausende Termine neu einlesen. Ohne Änderung bleibt es dieselbe Liste, dann zeichnet auch
 * nichts neu. Nicht für mehrere Threads gleichzeitig (der [Kalender] lädt immer nur einmal zur selben Zeit).
 */
internal class Vorrat<T : Any>(private val db: Datenbank, private val coll: String, private val lesen: (JSONObject) -> T?) {
    /** Nach id, wie [Datenbank.alle]. */
    private val nachId = TreeMap<String, T>()
    private var liste: List<T> = emptyList()
    private var personen: Set<String>? = null
    private var zone: ZoneId? = null

    fun auffrischen(): List<T> {
        // Gelöschte Personen verschwinden aus allen Terminen, die Zeitzone des Handys verschiebt alle Uhrzeiten
        val p = if (Geheimfelder.hatPersonen(coll)) db.personenIds() else null
        val z = ZoneId.systemDefault()
        if (p != personen || z != zone) db.allesNeuLesen(coll)
        val ids = db.geaendert(coll)
        try {
            if (ids == null) {
                nachId.clear()
                db.alle(coll).forEach { j -> gelesen(j)?.let { nachId[j.optString("id")] = it } }
            } else {
                if (ids.isEmpty()) return liste
                val neu = db.einige(coll, ids)
                for (id in ids) {
                    val wert = neu[id]?.let(::gelesen)
                    if (wert == null) nachId.remove(id) else nachId[id] = wert
                }
            }
        } catch (e: Throwable) {
            db.allesNeuLesen(coll)
            throw e
        }
        personen = p
        zone = z
        // Wirklich anders? Der Abgleich schreibt auch Gleiches zurück
        val jetzt = nachId.values.toList()
        if (ids == null || jetzt != liste) liste = jetzt
        return liste
    }

    private fun gelesen(j: JSONObject): T? = runCatching { lesen(j) }.getOrNull()
}
