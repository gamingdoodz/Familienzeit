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
 * - Stufe 2 (sobald alle in der Familie eine App haben, die das kann, siehe [Tresor]): zweites Bündel [BUENDEL2] mit
 *   Personen, Fälligkeit, Tagen, Vorlagen-Zeiten und wer eingetragen hat. Bei Terminen in `geheim2`, sonst in `geheim`
 *   (gab es dort vorher nicht, ältere Apps lesen es darum mit). Wer einen Termin zuletzt geändert hat, steht in `geaendert`.
 *   Schickt eine ältere App trotzdem etwas lesbar, nennt der Server die Felder in `offen`: sie gelten vor dem Bündel.
 * - Bewusst lesbar: wer einen Termin sehen darf, Papierkorb-Zeit, abgehakt, Farbe, Sortierung, Sterne, zu welcher Aufgabe
 *   ein Haken gehört. Das braucht der Server zum Aufräumen und Prüfen.
 */
object Geheimfelder {
    const val GEHEIM = "geheim"
    private val LEERE_LISTE = JSONArray()
    private val PERSONEN_FELDER = setOf("persons", "brings", "picks_up", "person")

    private val TEXT = mapOf(
        "events" to listOf("title", "location", "note", "geteilt"),
        "templates" to listOf("title", "location", "note", "symbol"),
        "persons" to listOf("name", "symbol"),
        "shopping" to listOf("title", "amount", "category", "note"),
        "tasks" to listOf("title"),
        "meals" to listOf("title", "ingredients"),
        "infos" to listOf("title", "phone", "note", "symbol", "frist"),
        "notes" to listOf("title"),
    )

    /** Gebündelte Felder und ihr leerer Wert auf dem Server. */
    private val BUENDEL: Map<String, Map<String, Any>> = mapOf(
        "events" to mapOf(
            "start_at" to "", "end_at" to "", "all_day" to false, "repeat" to "", "repeat_until" to "",
            "skip_dates" to JSONObject.NULL, "reminders" to JSONObject.NULL, "time_zone" to "", "countdown" to false,
        ),
        "persons" to mapOf("birthday" to ""),
    )

    const val GEHEIM2 = "geheim2"
    const val GEAENDERT = "geaendert"
    const val OFFEN = "offen"
    const val VON = "created_by"
    private const val ZULETZT_VON = "updated_by"

    /** Merker in einer wartenden Änderung: nur neu verschlüsselt, keine echte Änderung (niemand bekommt einen Hinweis). */
    const val UMGESTELLT = "umgestellt"

    /** Zweites Bündel (Stufe 2). Dazu kommt überall, wer eingetragen hat ([VON]). Gleiche Liste in lib.js und web/daten.js. */
    private val BUENDEL2: Map<String, Map<String, Any>> = mapOf(
        "events" to mapOf("persons" to LEERE_LISTE, "brings" to "", "picks_up" to ""),
        "templates" to mapOf(
            "start_time" to "", "duration_min" to 0, "all_day" to false, "persons" to LEERE_LISTE, "brings" to "", "picks_up" to "",
            "repeat" to "", "reminders" to JSONObject.NULL,
        ),
        "tasks" to mapOf("persons" to LEERE_LISTE, "due" to "", "repeat" to "", "mode" to ""),
        "task_log" to mapOf("person" to "", "day" to ""),
        "meals" to mapOf("day" to "", "slot" to ""),
        "shopping" to emptyMap(),
        "infos" to emptyMap(),
        "notes" to mapOf("bis" to ""),
    )

    private fun feld2(coll: String) = if (coll == "events") GEHEIM2 else GEHEIM

    fun textfelder(coll: String): List<String> = TEXT[coll].orEmpty()
    fun buendel(coll: String): Set<String> = BUENDEL[coll]?.keys.orEmpty()

    /**
     * Lesbare Felder für den Server verschlüsseln. [lokal] ist der ganze Eintrag auf dem Handy: ändert sich ein
     * gebündeltes Feld, muss das ganze Bündel neu geschickt werden. [stufe] 2 verschlüsselt auch [BUENDEL2]; [ich] ist
     * dann das eigene Konto, [neu] ein neuer Eintrag.
     */
    fun zu(
        coll: String, id: String, felder: JSONObject, lokal: JSONObject?, k: ByteArray,
        stufe: Int = 1, ich: String = "", neu: Boolean = false,
    ): JSONObject {
        val aus = JSONObject(felder.toString())
        val umgestellt = aus.optBoolean(UMGESTELLT)
        if (coll != "events") aus.remove(UMGESTELLT)
        for (f in textfelder(coll)) {
            if (!aus.has(f) || aus.isNull(f)) continue
            val wert = aus.optString(f)
            if (wert.isNotEmpty() && !Verschluesselung.istVerschluesselt(wert)) {
                aus.put(f, Verschluesselung.verschluesseln(k, Verschluesselung.aad(coll, id, f), wert))
            }
        }
        fun sammeln(namen: Set<String>, ziel: JSONObject) {
            for (f in namen) {
                val quelle = if (felder.has(f)) felder else lokal
                if (quelle != null && quelle.has(f) && !quelle.isNull(f)) ziel.put(f, quelle.get(f))
            }
        }
        val leer2 = if (stufe >= 2) BUENDEL2[coll] else null
        val buendel2 = JSONObject()
        if (leer2 != null) {
            sammeln(leer2.keys, buendel2)
            val von = if (neu) ich else lokal?.optString(VON).orEmpty()
            if (von.isNotEmpty()) buendel2.put(VON, von)
        }
        val leer = BUENDEL[coll]
        if (leer != null && leer.keys.any { aus.has(it) }) {
            // Kopie des zweiten Bündels mit hinein: eine ältere App in der Familie liest nur dieses Feld
            val buendel = JSONObject(buendel2.toString())
            sammeln(leer.keys, buendel)
            aus.put(GEHEIM, Verschluesselung.verschluesseln(k, Verschluesselung.aad(coll, id, GEHEIM), buendel.toString()))
            for ((f, w) in leer) aus.put(f, w)
        }
        if (leer2 != null) {
            if (neu || umgestellt || leer2.keys.any { felder.has(it) }) {
                val ziel = feld2(coll)
                aus.put(ziel, Verschluesselung.verschluesseln(k, Verschluesselung.aad(coll, id, ziel), buendel2.toString()))
                for ((f, w) in leer2) aus.put(f, w)
                aus.put(OFFEN, "") // sagt dem Server: neue App, nichts davon ist lesbar
            }
            if (coll == "events") {
                val wer = if (umgestellt) lokal?.optString(ZULETZT_VON).orEmpty() else ich
                aus.put(GEAENDERT, Verschluesselung.verschluesseln(k, Verschluesselung.aad(coll, id, GEAENDERT), wer))
            }
        }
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
        for (b in listOf(GEHEIM, GEHEIM2)) { // in dieser Reihenfolge: bei Terminen gilt das zweite Bündel vor der Kopie im ersten
            val geheim = aus.optString(b)
            aus.remove(b)
            if (geheim.isEmpty() || k == null) continue
            val text = oeffnen(schluessel, Verschluesselung.aad(coll, id, b), geheim)
            val buendel = text?.let { runCatching { JSONObject(it) }.getOrNull() } ?: continue
            for (f in buendel.keys()) aus.put(f, buendel.get(f))
        }
        // Von einer älteren App lesbar geschickt: gilt vor dem Bündel
        for (f in offene(json)) if (json.has(f)) aus.put(f, json.get(f))
        aus.remove(OFFEN)
        val geaendert = json.optString(GEAENDERT)
        aus.remove(GEAENDERT)
        if (geaendert.isNotEmpty() && aus.optString(ZULETZT_VON).isEmpty()) {
            aus.put(ZULETZT_VON, oeffnen(schluessel, Verschluesselung.aad(coll, id, GEAENDERT), geaendert).orEmpty())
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
        val felder = textfelder(coll).map { it to json.optString(it) } + (GEHEIM to json.optString(GEHEIM)) + (GEHEIM2 to json.optString(GEHEIM2))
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

    /** Verweist diese Sammlung verschlüsselt auf Personen? */
    fun hatPersonen(coll: String): Boolean = BUENDEL2[coll].orEmpty().keys.any { it in PERSONEN_FELDER }

    /** Personen, die es nicht mehr gibt, aus einem lesbaren Eintrag nehmen. */
    fun ohneGeloeschte(json: JSONObject, personen: Set<String>) {
        for (f in PERSONEN_FELDER) when (val wert = json.opt(f)) {
            is JSONArray -> {
                val ids = (0 until wert.length()).map { wert.optString(it) }
                if (ids.any { it !in personen }) json.put(f, JSONArray(ids.filter { it in personen }))
            }
            is String -> if (wert.isNotEmpty() && wert !in personen) json.put(f, "")
        }
    }

    /** Ist etwas Geschütztes dieses Server-Eintrags noch lesbar gespeichert? (Dann neu verschlüsselt senden.) */
    fun nochLesbar(coll: String, json: JSONObject, stufe: Int = 1): Boolean {
        val leer2 = if (stufe >= 2) BUENDEL2[coll] else null
        if (leer2 != null) {
            if (offene(json).isNotEmpty()) return true
            if (leer2.any { (f, w) -> json.has(f) && !json.isNull(f) && !gleichLeer(json.get(f), w) }) return true
            // Haken: beim Kind bleibt lesbar, von wem er ist (es darf nur eigene zurücknehmen)
            if (coll != "task_log" && json.optString(VON).isNotEmpty()) return true
        }
        if (textfelder(coll).any { f -> json.optString(f).let { it.isNotEmpty() && !Verschluesselung.istVerschluesselt(it) } }) return true
        val leer = BUENDEL[coll] ?: return false
        if (json.optString(GEHEIM).isNotEmpty()) return false
        return leer.any { (f, w) -> json.has(f) && !json.isNull(f) && !gleichLeer(json.get(f), w) }
    }

    /** Felder, die zum Neu-Verschlüsseln geschickt werden (aus dem lesbaren Eintrag). */
    fun zumNeuVerschluesseln(coll: String, lesbar: JSONObject, stufe: Int = 1): JSONObject {
        val aus = JSONObject()
        if (stufe >= 2) BUENDEL2[coll]?.let { b ->
            for (f in b.keys) if (lesbar.has(f)) aus.put(f, lesbar.get(f))
            aus.put(UMGESTELLT, true)
        }
        for (f in textfelder(coll) + buendel(coll)) if (lesbar.has(f)) aus.put(f, lesbar.get(f))
        return aus
    }

    private fun offene(json: JSONObject): List<String> = json.optString(OFFEN).split(",").filter { it.isNotEmpty() }

    private fun gleichLeer(wert: Any, leer: Any): Boolean = when (leer) {
        "" -> wert == "" || wert == JSONObject.NULL
        false -> wert == false
        0 -> (wert as? Number)?.toInt() == 0
        LEERE_LISTE -> wert is JSONArray && wert.length() == 0 || wert == ""
        JSONObject.NULL -> wert == JSONObject.NULL || (wert is JSONArray && wert.length() == 0) || wert == ""
        else -> wert == leer
    }
}
