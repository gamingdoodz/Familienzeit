package de.gamingdoodz.familienzeit.daten

import android.content.Context
import de.gamingdoodz.familienzeit.konto.Familien
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Server
import de.gamingdoodz.familienzeit.konto.ServerFehler
import de.gamingdoodz.familienzeit.konto.Tresor
import de.gamingdoodz.familienzeit.konto.Verschluesselung
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Fotos der Personen auf dem Handy und sparsamer Abgleich.
 *
 * Ein Foto ist ein kleines JPEG (512 x 512). Es liegt in `fotos/<id>.jpg` und wird sofort gezeigt.
 * Neue Fotos warten, bis die Person beim Server angekommen ist, und gehen dann einzeln hoch.
 * Geholt wird ein Foto nur, wenn sich sein Dateiname auf dem Server geändert hat.
 * Auf dem Server sind Fotos geschützt: Abruf nur mit kurzem Datei-Token der eigenen Familie.
 * In verschlüsselten Familien liegt dort nur das verschlüsselte Foto (der Server sieht nichts davon).
 */
class Fotos(context: Context, private val konto: Konto, private val db: Datenbank, private val tresor: Tresor) {
    private val ordner = File(context.filesDir, Familien.name("fotos", konto.platz))
    private val speicher = context.getSharedPreferences(Familien.name("fotos", konto.platz), Context.MODE_PRIVATE)

    fun datei(id: String): File? = File(ordner, "$id.jpg").takeIf { it.isFile }

    /** Anzahl Fotos, die noch hochmüssen. */
    val wartend: Int get() = warten().size

    @Synchronized
    fun setzen(id: String, jpeg: ByteArray) {
        schreiben(id, jpeg)
        speicher.edit().putStringSet(WARTEN, warten() + id).remove(NAME + id).apply()
    }

    @Synchronized
    fun entfernen(id: String) {
        File(ordner, "$id.jpg").delete()
        speicher.edit().putStringSet(WARTEN, warten() - id).remove(NAME + id).apply()
    }

    @Synchronized
    fun leeren() {
        ordner.listFiles()?.forEach { it.delete() }
        speicher.edit().clear().apply()
    }

    /** Wartende Fotos hochladen. Wirft [ServerFehler] bei fehlender Verbindung oder Serverproblem. */
    suspend fun senden() = withContext(Dispatchers.IO) {
        val fam = konto.familieId ?: return@withContext
        // Verschlüsselte Familie ohne Schlüssel: warten
        if (tresor.stand(fam) == Tresor.Stand.WARTET) return@withContext
        val k = tresor.schluessel(fam)
        for (id in warten()) {
            // Person noch nicht beim Server: erst beim nächsten Mal
            if (db.wartet(Abgleich.PERSONEN, id) == Aktion.ANLEGEN) continue
            val bytes = datei(id)?.readBytes()
            if (bytes == null || db.eintrag(Abgleich.PERSONEN, id) == null) {
                fertig(id, null)
                continue
            }
            try {
                val antwort = if (k == null) {
                    konto.hochladen("/api/collections/${Abgleich.PERSONEN}/records/$id", "photo", "foto.jpg", "image/jpeg", bytes)
                } else {
                    val geheim = Verschluesselung.dateiVerschluesseln(k, Verschluesselung.aad(Abgleich.PERSONEN, id, "photo"), bytes)
                    konto.hochladen("/api/collections/${Abgleich.PERSONEN}/records/$id", "photo", "foto.bin", "application/octet-stream", geheim)
                }
                db.vomServer(Abgleich.PERSONEN, Geheimfelder.auf(Abgleich.PERSONEN, antwort, k))
                fertig(id, antwort.optString("photo"))
            } catch (e: ServerFehler) {
                if (e.keineVerbindung || e.status == 401 || e.status == 429 || e.status >= 500) throw e
                // abgelehnt (z. B. Person gelöscht oder keine Berechtigung): nicht endlos versuchen
                fertig(id, null)
            }
        }
    }

    /** Fotos passend zum Server-Stand holen oder löschen. Gibt true zurück, wenn sich etwas geändert hat. */
    suspend fun holen(personen: List<JSONObject>): Boolean = withContext(Dispatchers.IO) {
        val fam = konto.familieId
        val k = fam?.let { tresor.schluessel(it) }
        val umstellen = k != null && konto.darfSchreiben
        // Nach einem Schlüsselwechsel einmal alle Fotos prüfen: noch mit dem alten Schlüssel? Dann neu hochladen.
        val alte = fam?.takeIf { k != null }?.let { tresor.alteSchluessel(it) }.orEmpty()
        val kid = k?.let(Verschluesselung::schluesselId)
        val nochmal = kid != null && alte.isNotEmpty() && speicher.getString(GEPRUEFT, null) != kid
        val offen = warten()
        var geaendert = false
        var dateiToken: String? = null
        val ids = mutableSetOf<String>()
        for (p in personen) {
            val id = p.optString("id").ifBlank { continue }
            ids += id
            if (id in offen) continue
            val name = p.optString("photo")
            val hier = speicher.getString(NAME + id, null)
            if (name.isBlank()) {
                if (datei(id) != null) {
                    entfernen(id)
                    geaendert = true
                }
                continue
            }
            if (name == hier && datei(id) != null && !nochmal) continue
            if (dateiToken == null) dateiToken = konto.anfrage("POST", "/api/files/token").optString("token")
            val roh = Server.datei("/api/files/${Abgleich.PERSONEN}/$id/${Server.kodiert(name)}?token=${Server.kodiert(dateiToken.orEmpty())}")
            val verschluesselt = roh != null && Verschluesselung.istVerschluesselteDatei(roh)
            // Verschlüsselt, aber (noch) kein Schlüssel: später noch mal
            if (verschluesselt && k == null) continue
            val aad = Verschluesselung.aad(Abgleich.PERSONEN, id, "photo")
            val mitAktuellem = if (roh != null && k != null) Verschluesselung.dateiEntschluesseln(k, aad, roh) else roh
            val mitAltem = mitAktuellem == null && verschluesselt && roh != null
            val bytes = mitAktuellem ?: if (mitAltem) alte.firstNotNullOfOrNull { Verschluesselung.dateiEntschluesseln(it, aad, roh!!) } else null
            // Mit keinem Schlüssel lesbar (z. B. noch nicht neu verschlüsselt): später noch mal
            if (verschluesselt && bytes == null) continue
            synchronized(this@Fotos) {
                if (id in warten()) return@synchronized
                if (bytes != null) schreiben(id, bytes)
                speicher.edit().putString(NAME + id, name).apply()
                // Foto von vor der Verschlüsselung oder mit altem Schlüssel: mit dem aktuellen neu hochladen
                if (bytes != null && (!verschluesselt || mitAltem) && umstellen) speicher.edit().putStringSet(WARTEN, warten() + id).apply()
            }
            geaendert = true
        }
        // Fotos von Personen, die es nicht mehr gibt
        ordner.listFiles()?.forEach { f ->
            val id = f.name.removeSuffix(".jpg")
            if (id !in ids && id !in offen) {
                f.delete()
                speicher.edit().remove(NAME + id).apply()
                geaendert = true
            }
        }
        if (nochmal) speicher.edit().putString(GEPRUEFT, kid).apply()
        geaendert
    }

    @Synchronized
    private fun fertig(id: String, name: String?) {
        val e = speicher.edit().putStringSet(WARTEN, warten() - id)
        if (name.isNullOrBlank()) e.remove(NAME + id) else e.putString(NAME + id, name)
        e.apply()
    }

    private fun schreiben(id: String, bytes: ByteArray) {
        ordner.mkdirs()
        val tmp = File(ordner, "$id.tmp")
        tmp.writeBytes(bytes)
        tmp.renameTo(File(ordner, "$id.jpg"))
    }

    private fun warten(): Set<String> = speicher.getStringSet(WARTEN, emptySet())?.toSet() ?: emptySet()

    private companion object {
        const val WARTEN = "warten"
        const val NAME = "name_"
        const val GEPRUEFT = "geprueft_mit"
    }
}
