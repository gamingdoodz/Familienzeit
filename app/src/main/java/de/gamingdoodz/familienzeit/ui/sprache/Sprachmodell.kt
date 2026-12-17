package de.gamingdoodz.familienzeit.ui.sprache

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

/** Stand des Offline-Sprachpakets. */
enum class PaketZustand { FEHLT, LAEDT, DA, FEHLER }

/**
 * Deutsches Sprachpaket für Handys ohne eigene Spracherkennung (z. B. ohne Google-Dienste).
 * Wird nur auf Wunsch einmal geladen (rund 46 MB, entpackt 95 MB, Vosk-Modell, Apache 2.0) und liegt dann in der App.
 * Danach läuft die Erkennung komplett auf dem Handy, ohne Internet. Es wird nichts hochgeladen:
 * der Download kommt aus dem öffentlichen Release dieses Projekts auf GitHub.
 */
object Sprachmodell {
    const val NAME = "vosk-model-small-de-0.15"
    const val GROESSE_MB = 46
    private const val ADRESSE = "https://github.com/gamingdoodz/Familienzeit/releases/download/sprachmodell-de/$NAME.zip"
    /** Prüfsumme der Datei im Release (Workflow „Sprachmodell“). */
    const val SHA256 = "b7e53c90b1f0a38456f4cd62b366ecd58803cd97cd42b06438e2c131713d5e43"

    var zustand by mutableStateOf(PaketZustand.FEHLT)
        private set
    /** Fortschritt 0 bis 1 beim Laden. */
    var fortschritt by mutableFloatStateOf(0f)
        private set
    var fehler by mutableStateOf<String?>(null)
        private set

    private val bereich = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var auftrag: Job? = null

    private fun ordner(context: Context) = File(context.filesDir, "sprachmodell")
    /** Ordner mit dem fertigen Modell (am, conf, graph …), falls vorhanden. */
    fun pfad(context: Context): File? = File(ordner(context), NAME).takeIf { File(it, "fertig").exists() }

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
                        is PruefFehler -> "Das Sprachpaket kam beschädigt an. Versuch es bitte noch mal."
                        is PlatzFehler -> "Auf dem Handy ist nicht genug Platz frei (etwa 150 MB nötig)."
                        else -> "Laden hat nicht geklappt. Prüfe das Internet und versuch es noch mal."
                    }
                }
            }
        }
    }

    fun abbrechen() {
        auftrag?.cancel()
        auftrag = null
        if (zustand == PaketZustand.LAEDT) zustand = PaketZustand.FEHLT
    }

    /** Paket wieder entfernen (Platz sparen). */
    fun entfernen(context: Context) {
        abbrechen()
        ordner(context).deleteRecursively()
        zustand = PaketZustand.FEHLT
    }

    private class PruefFehler : IOException()
    private class PlatzFehler : IOException()

    private suspend fun herunterladen(context: Context) {
        val basis = ordner(context)
        basis.deleteRecursively()
        basis.mkdirs()
        if (basis.usableSpace < 160L * 1024 * 1024) throw PlatzFehler()
        val zip = File(basis, "laden.zip")
        val sha = MessageDigest.getInstance("SHA-256")
        var verbindung: HttpURLConnection? = null
        try {
            verbindung = (URL(ADRESSE).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            if (verbindung.responseCode !in 200..299) throw IOException("HTTP ${verbindung.responseCode}")
            val gesamt = verbindung.contentLengthLong.takeIf { it > 0 } ?: (GROESSE_MB * 1024L * 1024)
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
        if (!summe.equals(SHA256, ignoreCase = true)) {
            zip.delete()
            throw PruefFehler()
        }
        entpacken(zip, basis)
        zip.delete()
        val ziel = File(basis, NAME)
        if (!File(ziel, "conf").isDirectory) throw PruefFehler()
        File(ziel, "fertig").writeText(SHA256)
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
