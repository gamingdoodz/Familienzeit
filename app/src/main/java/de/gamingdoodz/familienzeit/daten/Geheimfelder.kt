package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.konto.Verschluesselung
import org.json.JSONArray
import org.json.JSONObject

/**
 * Welche Felder auf dem Server verschlüsselt liegen, und die Umwandlung an der Grenze zum Server.
 *
 * Auf dem Handy (lokale Datenbank, Ausgang) ist alles lesbar. Verschlüsselt wird erst beim Senden ([zu]),
 * entschlüsselt gleich beim Empfangen ([auf]).
 *
 * - Textfelder werden einzeln verschlüsselt (gleichzeitige Änderungen an verschiedenen Feldern bleiben erhalten).
 * - Felder, die keine Textfelder sind (Zeiten eines Termins, Geburtstag), stehen gemeinsam verschlüsselt in `geheim`;
 *   auf dem Server bleiben sie leer.
 * Sammlungsnamen wie in [Abgleich] (hier als Text, damit die Regeln ohne Android testbar sind).
 * - Bewusst lesbar: Verweise (Personen-Kennungen), Papierkorb-Zeit, abgehakt, Farbe, Sortierung, beim Essensplan Tag
 *   und Mahlzeit, bei Aufgaben Fälligkeit, Wiederholung und Sterne. Das braucht der Server zum Aufräumen und Prüfen.
 */
object Geheimfelder {
    const val GEHEIM = "geheim"

    private val TEXT = mapOf(
        "events" to listOf("title", "location", "note"),
        "templates" to listOf("title", "location", "note", "symbol"),
        "persons" to listOf("name", "symbol"),
        "shopping" to listOf("title", "amount", "category"),
        "tasks" to listOf("title"),
        "meals" to listOf("title", "ingredients"),
        "infos" to listOf("title", "phone", "note", "symbol"),
    )

    /** Gebündelte Felder und ihr leerer Wert auf dem Server. */
    private val BUENDEL: Map<String, Map<String, Any>> = mapOf(
        "events" to mapOf(
            "start_at" to "", "end_at" to "", "all_day" to false, "repeat" to "", "repeat_until" to "",
            "skip_dates" to JSONObject.NULL, "reminders" to JSONObject.NULL, "time_zone" to "", "countdown" to false,
        ),
        "persons" to mapOf("birthday" to ""),
    )

    fun textfelder(coll: String): List<String> = TEXT[coll].orEmpty()
    fun buendel(coll: String): Set<String> = BUENDEL[coll]?.keys.orEmpty()

    /**
     * Lesbare Felder für den Server verschlüsseln. [lokal] ist der ganze Eintrag auf dem Handy: ändert sich ein
     * gebündeltes Feld, muss das ganze Bündel neu geschickt werden.
     */
    fun zu(coll: String, id: String, felder: JSONObject, lokal: JSONObject?, k: ByteArray): JSONObject {
        val aus = JSONObject(felder.toString())
        for (f in textfelder(coll)) {
            if (!aus.has(f) || aus.isNull(f)) continue
            val wert = aus.optString(f)
            if (wert.isNotEmpty() && !Verschluesselung.istVerschluesselt(wert)) {
                aus.put(f, Verschluesselung.verschluesseln(k, Verschluesselung.aad(coll, id, f), wert))
            }
        }
        val leer = BUENDEL[coll] ?: return aus
        if (leer.keys.none { aus.has(it) }) return aus
        val buendel = JSONObject()
        for (f in leer.keys) {
            val quelle = if (felder.has(f)) felder else lokal
            if (quelle != null && quelle.has(f) && !quelle.isNull(f)) buendel.put(f, quelle.get(f))
        }
        aus.put(GEHEIM, Verschluesselung.verschluesseln(k, Verschluesselung.aad(coll, id, GEHEIM), buendel.toString()))
        for ((f, w) in leer) aus.put(f, w)
        return aus
    }

    /**
     * Eintrag vom Server lesbar machen. Ohne Schlüssel oder bei Kaputtem bleibt das Feld leer. [alte] sind frühere
     * Familienschlüssel (vor einem Schlüsselwechsel) für Felder, die noch nicht neu verschlüsselt sind.
     */
    fun auf(coll: String, json: JSONObject, k: ByteArray?, alte: List<ByteArray> = emptyList()): JSONObject {
        val id = json.optString("id")
        val aus = JSONObject(json.toString())
        val schluessel = listOfNotNull(k) + alte
        for (f in textfelder(coll)) {
            val wert = aus.optString(f)
            if (!Verschluesselung.istVerschluesselt(wert)) continue
            aus.put(f, oeffnen(schluessel, Verschluesselung.aad(coll, id, f), wert) ?: "")
        }
        val geheim = aus.optString(GEHEIM)
        aus.remove(GEHEIM)
        if (geheim.isNotEmpty() && k != null) {
            val text = oeffnen(schluessel, Verschluesselung.aad(coll, id, GEHEIM), geheim)
            val buendel = text?.let { runCatching { JSONObject(it) }.getOrNull() }
            if (buendel != null) for (f in buendel.keys()) aus.put(f, buendel.get(f))
        }
        return aus
    }

    /**
     * Liegt etwas dieses Server-Eintrags noch mit einem alten Schlüssel verschlüsselt? (Dann mit dem neuen neu senden.)
     * Nur wenn ein alter Schlüssel es öffnet: Unlesbares wird nicht überschrieben.
     */
    fun veraltet(coll: String, json: JSONObject, k: ByteArray, alte: List<ByteArray>): Boolean {
        if (alte.isEmpty()) return false
        val id = json.optString("id")
        val felder = textfelder(coll).map { it to json.optString(it) } + (GEHEIM to json.optString(GEHEIM))
        return felder.any { (f, wert) ->
            Verschluesselung.istVerschluesselt(wert) &&
                Verschluesselung.entschluesseln(k, Verschluesselung.aad(coll, id, f), wert) == null &&
                oeffnen(alte, Verschluesselung.aad(coll, id, f), wert) != null
        }
    }

    private fun oeffnen(schluessel: List<ByteArray>, aad: String, wert: String): String? {
        for (s in schluessel) Verschluesselung.entschluesseln(s, aad, wert)?.let { return it }
        return null
    }

    /** Ist etwas Geschütztes dieses Server-Eintrags noch lesbar gespeichert? (Dann neu verschlüsselt senden.) */
    fun nochLesbar(coll: String, json: JSONObject): Boolean {
        if (textfelder(coll).any { f -> json.optString(f).let { it.isNotEmpty() && !Verschluesselung.istVerschluesselt(it) } }) return true
        val leer = BUENDEL[coll] ?: return false
        if (json.optString(GEHEIM).isNotEmpty()) return false
        return leer.any { (f, w) -> json.has(f) && !json.isNull(f) && !gleichLeer(json.get(f), w) }
    }

    /** Felder, die zum Neu-Verschlüsseln geschickt werden (aus dem lesbaren Eintrag). */
    fun zumNeuVerschluesseln(coll: String, lesbar: JSONObject): JSONObject {
        val aus = JSONObject()
        for (f in textfelder(coll) + buendel(coll)) if (lesbar.has(f)) aus.put(f, lesbar.get(f))
        return aus
    }

    private fun gleichLeer(wert: Any, leer: Any): Boolean = when (leer) {
        "" -> wert == "" || wert == JSONObject.NULL
        false -> wert == false
        JSONObject.NULL -> wert == JSONObject.NULL || (wert is JSONArray && wert.length() == 0) || wert == ""
        else -> wert == leer
    }
}
