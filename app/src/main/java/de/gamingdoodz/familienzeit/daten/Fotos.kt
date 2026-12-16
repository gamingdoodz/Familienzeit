package de.gamingdoodz.familienzeit.daten

import android.content.Context
import de.gamingdoodz.familienzeit.konto.Familien
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Server
import de.gamingdoodz.familienzeit.konto.ServerFehler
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
 */
class Fotos(context: Context, private val konto: Konto, private val db: Datenbank) {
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
        for (id in warten()) {
            // Person noch nicht beim Server: erst beim nächsten Mal
            if (db.wartet(Abgleich.PERSONEN, id) == Aktion.ANLEGEN) continue
            val bytes = datei(id)?.readBytes()
            if (bytes == null || db.eintrag(Abgleich.PERSONEN, id) == null) {
                fertig(id, null)
                continue
            }
            try {
                val antwort = konto.hochladen("/api/collections/${Abgleich.PERSONEN}/records/$id", "photo", "foto.jpg", "image/jpeg", bytes)
                db.vomServer(Abgleich.PERSONEN, antwort)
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
            if (name == hier && datei(id) != null) continue
            if (dateiToken == null) dateiToken = konto.anfrage("POST", "/api/files/token").optString("token")
            val bytes = Server.datei("/api/files/${Abgleich.PERSONEN}/$id/${Server.kodiert(name)}?token=${Server.kodiert(dateiToken.orEmpty())}")
            synchronized(this@Fotos) {
                if (id in warten()) return@synchronized
                if (bytes != null) schreiben(id, bytes)
                speicher.edit().putString(NAME + id, name).apply()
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
    }
}
