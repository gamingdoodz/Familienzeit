package de.gamingdoodz.familienzeit.daten

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** Stand eines Pakets, das die App nur auf Wunsch lädt. */
enum class PaketZustand { FEHLT, LAEDT, DA, FEHLER }

/**
 * Ein Paket (Modell für die Erkennung auf dem Handy), das die App nur auf Wunsch einmal lädt:
 * aus einem öffentlichen Release dieses Projekts auf GitHub, geprüft mit fester SHA-256-Prüfsumme.
 * Danach liegt es in der App und alles läuft ohne Internet. Hochgeladen wird nichts.
 *
 * @param ordnerName Ordner in filesDir
 * @param inhalt Unterordner im Zip, in dem das fertige Paket liegt ("" = direkt im Ordner)
 * @param bezeichnung für Meldungen, z. B. „Das Sprachpaket“
 */
abstract class LadbaresPaket(
    private val ordnerName: String,
    private val inhalt: String,
    private val adresse: String,
    val sha256: String,
    val groesseMb: Int,
    private val platzMb: Int,
    private val bezeichnung: String,
) {
    var zustand by mutableStateOf(PaketZustand.FEHLT)
        private set
    /** Fortschritt 0 bis 1 beim Laden. */
    var fortschritt by mutableFloatStateOf(0f)
        private set
    var fehler by mutableStateOf<String?>(null)
        private set

    private val bereich = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var auftrag: Job? = null

    /** Ist im entpackten Paket alles da, was gebraucht wird? */
    protected abstract fun vollstaendig(ziel: File): Boolean

    /** Wird vor dem Entfernen oder neu Laden aufgerufen (z. B. geöffnete Modelle schließen). */
    protected open fun freigeben() {}

    private fun ordner(context: Context) = File(context.filesDir, ordnerName)
    private fun ziel(context: Context) = if (inhalt.isEmpty()) ordner(context) else File(ordner(context), inhalt)

    /** Ordner mit dem fertigen Paket, falls vorhanden. */
    fun pfad(context: Context): File? = ziel(context).takeIf { File(it, "fertig").exists() }

    /** Einmal beim Öffnen nachsehen, ob das Paket schon da ist. */
    fun pruefen(context: Context) {
        if (zustand == PaketZustand.LAEDT) return
        zustand = if (pfad(context) != null) PaketZustand.DA else PaketZustand.FEHLT
    }

    fun laden(context: Context, fertig: () -> Unit = {}) {
        if (zustand == PaketZustand.LAEDT || zustand == PaketZustand.DA) return
        val app = context.applicationContext
        zustand = PaketZustand.LAEDT
        fortschritt = 0f
        fehler = null
        auftrag = bereich.launch {
            val ok = runCatching { herunterladen(app) }
            withContext(Dispatchers.Main) {
                if (ok.isSuccess) {
                    zustand = PaketZustand.DA
                    fertig()
                } else {
                    zustand = PaketZustand.FEHLER
                    fehler = when (ok.exceptionOrNull()) {
                        is PruefFehler -> "$bezeichnung kam beschädigt an. Versuch es bitte noch mal."
                        is PlatzFehler -> "Auf dem Handy ist nicht genug Platz frei (etwa $platzMb MB nötig)."
                        else -> "Laden hat nicht geklappt. Prüfe das Internet und versuch es noch mal."
                    }
                }
            }
        }
    }

    /** Für Tests: sofort laden und warten (wirft bei Fehlern). */
    suspend fun jetztLaden(context: Context) {
        if (pfad(context) != null) return
        herunterladen(context.applicationContext)
        withContext(Dispatchers.Main) { zustand = PaketZustand.DA }
    }

    fun abbrechen() {
        auftrag?.cancel()
        auftrag = null
        if (zustand == PaketZustand.LAEDT) zustand = PaketZustand.FEHLT
    }

    /** Paket wieder entfernen (Platz sparen). */
    fun entfernen(context: Context) {
        abbrechen()
        freigeben()
        ordner(context).deleteRecursively()
        zustand = PaketZustand.FEHLT
    }

    private class PruefFehler : IOException()
    private class PlatzFehler : IOException()

    private suspend fun herunterladen(context: Context) {
        freigeben()
        val basis = ordner(context)
        basis.deleteRecursively()
        basis.mkdirs()
        if (basis.usableSpace < (platzMb + 10L) * 1024 * 1024) throw PlatzFehler()
        val zip = File(basis, "laden.zip")
        val sha = MessageDigest.getInstance("SHA-256")
        var verbindung: HttpURLConnection? = null
        try {
            verbindung = (URL(adresse).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            if (verbindung.responseCode !in 200..299) throw IOException("HTTP ${verbindung.responseCode}")
            val gesamt = verbindung.contentLengthLong.takeIf { it > 0 } ?: (groesseMb * 1024L * 1024)
            var gelesen = 0L
            var zuletzt = 0f
            verbindung.inputStream.use { ein ->
                zip.outputStream().use { aus ->
                    val puffer = ByteArray(64 * 1024)
                    while (true) {
                        kotlin.coroutines.coroutineContext.ensureActive()
                        val n = ein.read(puffer)
                        if (n < 0) break
                        aus.write(puffer, 0, n)
                        sha.update(puffer, 0, n)
                        gelesen += n
                        val f = (gelesen.toFloat() / gesamt).coerceIn(0f, 0.97f)
                        if (f - zuletzt >= 0.01f) {
                            zuletzt = f
                            withContext(Dispatchers.Main) { fortschritt = f }
                        }
                    }
                }
            }
        } finally {
            verbindung?.disconnect()
        }
        val summe = sha.digest().joinToString("") { "%02x".format(it) }
        if (!summe.equals(sha256, ignoreCase = true)) {
            zip.delete()
            throw PruefFehler()
        }
        entpacken(zip, basis)
        zip.delete()
        val ziel = ziel(context)
        if (!vollstaendig(ziel)) throw PruefFehler()
        File(ziel, "fertig").writeText(sha256)
        withContext(Dispatchers.Main) { fortschritt = 1f }
    }

    /** Entpackt nur innerhalb des Zielordners (keine Pfade mit „..“). */
    private suspend fun entpacken(zip: File, ziel: File) {
        val wurzel = ziel.canonicalFile
        ZipInputStream(zip.inputStream().buffered()).use { ein ->
            while (true) {
                kotlin.coroutines.coroutineContext.ensureActive()
                val eintrag = ein.nextEntry ?: break
                val datei = File(wurzel, eintrag.name).canonicalFile
                if (!datei.path.startsWith(wurzel.path + File.separator)) throw PruefFehler()
                if (eintrag.isDirectory) {
                    datei.mkdirs()
                } else {
                    datei.parentFile?.mkdirs()
                    datei.outputStream().use { ein.copyTo(it) }
                }
            }
        }
    }
}
