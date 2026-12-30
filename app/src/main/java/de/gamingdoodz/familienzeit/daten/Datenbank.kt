package de.gamingdoodz.familienzeit.daten

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONObject

/** Eine wartende Änderung, die noch zum Server muss. */
data class Aenderung(
    val coll: String,
    val id: String,
    val aktion: Aktion,
    /** Nur die geänderten Felder (bei Anlegen alle). */
    val felder: JSONObject,
    /** Fortlaufende Nummer der letzten Änderung, damit spätere Änderungen beim Senden nicht verloren gehen. */
    val nr: Long,
)

enum class Aktion { ANLEGEN, AENDERN, LOESCHEN }

/**
 * Lokale Datenbank (SQLite ohne Zusatzbibliothek). Hält alle Einträge der Familie wie der Server,
 * dazu die wartenden Änderungen ("Ausgang") und den Stand des letzten Abgleichs je Sammlung.
 *
 * Ein Eintrag zeigt immer den Server-Stand mit den eigenen, noch nicht gesendeten Änderungen darüber.
 * Pro Eintrag gibt es höchstens eine wartende Änderung; mehrere Änderungen werden zusammengefasst.
 */
class Datenbank(context: Context, platz: Int = 0) :
    SQLiteOpenHelper(context, de.gamingdoodz.familienzeit.konto.Familien.name("familienzeit", platz) + ".db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE eintrag (coll TEXT NOT NULL, id TEXT NOT NULL, json TEXT NOT NULL, PRIMARY KEY (coll, id))")
        db.execSQL(
            "CREATE TABLE ausgang (coll TEXT NOT NULL, id TEXT NOT NULL, aktion TEXT NOT NULL, felder TEXT NOT NULL, " +
                "nr INTEGER NOT NULL, PRIMARY KEY (coll, id))",
        )
        db.execSQL("CREATE TABLE stand (coll TEXT PRIMARY KEY, wert TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, alt: Int, neu: Int) = Unit

    // ---------------- Was hat sich geändert? ----------------

    /** Seit dem letzten [geaendert] angefasste Einträge je Sammlung. Fehlt eine Sammlung, wurde sie noch nie gelesen. */
    private val angefasst = HashMap<String, MutableSet<String>>()

    private fun merken(coll: String, id: String) {
        angefasst[coll]?.add(id)
    }

    /** ids der Einträge, die sich seit dem letzten Aufruf geändert haben, null = alles neu lesen. */
    @Synchronized
    fun geaendert(coll: String): Set<String>? = angefasst.put(coll, HashSet())

    /** Beim nächsten [geaendert] wieder alles lesen. */
    @Synchronized
    fun allesNeuLesen(coll: String) {
        angefasst.remove(coll)
    }

    // ---------------- Lesen ----------------

    /**
     * Alle Einträge einer Sammlung. Gelöschte Personen stehen nicht mehr darin: seit Stufe 2 sieht der Server nicht,
     * wer zu einem Termin gehört, und kann sie dort nicht selbst herausnehmen.
     */
    @Synchronized
    fun alle(coll: String): List<JSONObject> {
        val liste = readableDatabase.rawQuery("SELECT json FROM eintrag WHERE coll = ? ORDER BY id", arrayOf(coll)).use { c ->
            buildList { while (c.moveToNext()) runCatching { add(JSONObject(c.getString(0))) } }
        }
        ohneGeloeschtePersonen(coll, liste)
        return liste
    }

    /** Einzelne Einträge, bereinigt wie bei [alle]. Was es nicht gibt, fehlt. */
    @Synchronized
    fun einige(coll: String, ids: Collection<String>): Map<String, JSONObject> {
        val gefunden = buildMap { for (id in ids) eintrag(coll, id)?.let { put(id, it) } }
        ohneGeloeschtePersonen(coll, gefunden.values)
        return gefunden
    }

    @Synchronized
    fun personenIds(): Set<String> =
        readableDatabase.rawQuery("SELECT id FROM eintrag WHERE coll = ?", arrayOf(Abgleich.PERSONEN)).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }

    private fun ohneGeloeschtePersonen(coll: String, liste: Collection<JSONObject>) {
        if (!Geheimfelder.hatPersonen(coll) || liste.isEmpty()) return
        val personen = personenIds()
        liste.forEach { Geheimfelder.ohneGeloeschte(it, personen) }
    }

    @Synchronized
    fun eintrag(coll: String, id: String): JSONObject? =
        readableDatabase.rawQuery("SELECT json FROM eintrag WHERE coll = ? AND id = ?", arrayOf(coll, id)).use { c ->
            if (c.moveToFirst()) runCatching { JSONObject(c.getString(0)) }.getOrNull() else null
        }

    /** Noch keine Personen, Termine oder Vorlagen (Einkaufsliste, Aufgaben, Essensplan, Infos und Zettel zählen nicht, sie halten die Beispielfamilie nicht auf). */
    @Synchronized
    fun istLeer(): Boolean =
        readableDatabase.rawQuery(
            "SELECT 1 FROM eintrag WHERE coll NOT IN (?, ?, ?, ?, ?, ?) LIMIT 1",
            arrayOf(Abgleich.EINKAUF, Abgleich.AUFGABEN, Abgleich.HAKEN, Abgleich.ESSEN, Abgleich.INFOS, Abgleich.ZETTEL),
        ).use { !it.moveToFirst() }

    @Synchronized
    fun ausgang(): List<Aenderung> =
        readableDatabase.rawQuery("SELECT coll, id, aktion, felder, nr FROM ausgang ORDER BY nr", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(Aenderung(c.getString(0), c.getString(1), Aktion.valueOf(c.getString(2)), JSONObject(c.getString(3)), c.getLong(4)))
                }
            }
        }

    /** Wartende Aktion für einen Eintrag, oder null. */
    @Synchronized
    fun wartet(coll: String, id: String): Aktion? = ausgangIn(readableDatabase, coll, id)?.aktion

    @Synchronized
    fun wartend(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM ausgang", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    @Synchronized
    fun stand(coll: String): String =
        readableDatabase.rawQuery("SELECT wert FROM stand WHERE coll = ?", arrayOf(coll)).use { if (it.moveToFirst()) it.getString(0) else "" }

    @Synchronized
    fun standSetzen(coll: String, wert: String) {
        writableDatabase.insertWithOnConflict("stand", null, ContentValues().apply { put("coll", coll); put("wert", wert) }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // ---------------- Eigene Änderungen ----------------

    @Synchronized
    fun lokalAnlegen(coll: String, id: String, felder: JSONObject) = transaktion { db ->
        speichereEintrag(db, coll, id, kopie(felder).put("id", id))
        speichereAusgang(db, coll, id, Aktion.ANLEGEN, felder)
    }

    @Synchronized
    fun lokalAendern(coll: String, id: String, felder: JSONObject) = transaktion { db ->
        val alt = eintragIn(db, coll, id) ?: return@transaktion
        speichereEintrag(db, coll, id, zusammen(alt, felder))
        val wartet = ausgangIn(db, coll, id)
        when (wartet?.aktion) {
            null -> speichereAusgang(db, coll, id, Aktion.AENDERN, felder)
            Aktion.LOESCHEN -> Unit
            else -> {
                val beide = zusammen(wartet.felder, felder)
                // „nur neu verschlüsselt“ gilt nur, wenn keine echte Änderung dabei ist
                if (!wartet.felder.has(Geheimfelder.UMGESTELLT) || !felder.has(Geheimfelder.UMGESTELLT)) beide.remove(Geheimfelder.UMGESTELLT)
                speichereAusgang(db, coll, id, wartet.aktion, beide)
            }
        }
    }

    @Synchronized
    fun lokalLoeschen(coll: String, id: String) = transaktion { db ->
        merken(coll, id)
        db.delete("eintrag", "coll = ? AND id = ?", arrayOf(coll, id))
        val wartet = ausgangIn(db, coll, id)
        if (wartet?.aktion == Aktion.ANLEGEN) {
            // nie beim Server angekommen: einfach vergessen
            db.delete("ausgang", "coll = ? AND id = ?", arrayOf(coll, id))
        } else {
            speichereAusgang(db, coll, id, Aktion.LOESCHEN, JSONObject())
        }
    }

    /** Änderung ist beim Server angekommen. Kam inzwischen eine neue dazu, bleibt diese als Ändern stehen. */
    @Synchronized
    fun gesendet(a: Aenderung, antwort: JSONObject?) = transaktion { db ->
        val jetzt = ausgangIn(db, a.coll, a.id)
        if (jetzt == null || jetzt.nr == a.nr) {
            db.delete("ausgang", "coll = ? AND id = ?", arrayOf(a.coll, a.id))
            if (antwort != null && a.aktion != Aktion.LOESCHEN) speichereEintrag(db, a.coll, a.id, antwort)
        } else if (jetzt.aktion == Aktion.ANLEGEN) {
            val v = ContentValues().apply { put("aktion", Aktion.AENDERN.name) }
            db.update("ausgang", v, "coll = ? AND id = ?", arrayOf(a.coll, a.id))
        }
    }

    /** Änderung hat der Server endgültig abgelehnt: wegwerfen. */
    @Synchronized
    fun verwerfen(a: Aenderung) {
        writableDatabase.delete("ausgang", "coll = ? AND id = ? AND nr = ?", arrayOf(a.coll, a.id, a.nr.toString()))
    }

    // ---------------- Vom Server ----------------

    /** Neuer Server-Stand eines Eintrags. Eigene wartende Änderungen bleiben obendrauf. */
    @Synchronized
    fun vomServer(coll: String, json: JSONObject) = transaktion { db -> vomServerIn(db, coll, json) }

    @Synchronized
    fun vomServer(coll: String, liste: List<JSONObject>) = transaktion { db -> liste.forEach { vomServerIn(db, coll, it) } }

    private fun vomServerIn(db: SQLiteDatabase, coll: String, json: JSONObject) {
        val id = json.optString("id").ifBlank { return }
        val wartet = ausgangIn(db, coll, id)
        when (wartet?.aktion) {
            Aktion.LOESCHEN -> Unit
            null -> speichereEintrag(db, coll, id, json)
            else -> speichereEintrag(db, coll, id, zusammen(json, wartet.felder))
        }
    }

    /** Eintrag wurde auf dem Server endgültig gelöscht. */
    @Synchronized
    fun entfernt(coll: String, ids: Collection<String>) = transaktion { db ->
        for (id in ids) {
            merken(coll, id)
            db.delete("eintrag", "coll = ? AND id = ?", arrayOf(coll, id))
            db.delete("ausgang", "coll = ? AND id = ?", arrayOf(coll, id))
        }
    }

    /** Beim nächsten Abgleich alles neu holen (z. B. nach dem Start der Verschlüsselung). */
    @Synchronized
    fun staendeZuruecksetzen() {
        writableDatabase.delete("stand", null, null)
    }

    /** Alles vergessen (Familie verlassen, Konto gelöscht). */
    @Synchronized
    fun leeren(auchAusgang: Boolean = true) = transaktion { db ->
        angefasst.clear()
        db.delete("eintrag", null, null)
        db.delete("stand", null, null)
        if (auchAusgang) db.delete("ausgang", null, null)
    }

    // ---------------- intern ----------------

    private inline fun transaktion(block: (SQLiteDatabase) -> Unit) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            block(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun eintragIn(db: SQLiteDatabase, coll: String, id: String): JSONObject? =
        db.rawQuery("SELECT json FROM eintrag WHERE coll = ? AND id = ?", arrayOf(coll, id)).use { c ->
            if (c.moveToFirst()) JSONObject(c.getString(0)) else null
        }

    private fun ausgangIn(db: SQLiteDatabase, coll: String, id: String): Aenderung? =
        db.rawQuery("SELECT aktion, felder, nr FROM ausgang WHERE coll = ? AND id = ?", arrayOf(coll, id)).use { c ->
            if (c.moveToFirst()) Aenderung(coll, id, Aktion.valueOf(c.getString(0)), JSONObject(c.getString(1)), c.getLong(2)) else null
        }

    private fun speichereEintrag(db: SQLiteDatabase, coll: String, id: String, json: JSONObject) {
        merken(coll, id)
        val v = ContentValues().apply { put("coll", coll); put("id", id); put("json", json.toString()) }
        db.insertWithOnConflict("eintrag", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun speichereAusgang(db: SQLiteDatabase, coll: String, id: String, aktion: Aktion, felder: JSONObject) {
        val nr = db.rawQuery("SELECT COALESCE(MAX(nr), 0) + 1 FROM ausgang", null).use { it.moveToFirst(); it.getLong(0) }
            .coerceAtLeast(System.currentTimeMillis())
        val v = ContentValues().apply {
            put("coll", coll); put("id", id); put("aktion", aktion.name); put("felder", felder.toString()); put("nr", nr)
        }
        db.insertWithOnConflict("ausgang", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun kopie(j: JSONObject) = JSONObject(j.toString())

    private fun zusammen(basis: JSONObject, oben: JSONObject): JSONObject {
        val neu = kopie(basis)
        for (k in oben.keys()) neu.put(k, oben.get(k))
        return neu
    }
}
