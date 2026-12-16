package de.gamingdoodz.familienzeit

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Merkt sich Abstürze und abgefangene Fehler im Hintergrund, nur auf dem Handy (nichts geht an einen Server).
 * In den Einstellungen erscheint dann „Fehlerbericht“: Teilen schickt den Text z. B. per WhatsApp,
 * so lässt sich ein Fehler ohne PC finden.
 */
object Absturzprotokoll {
    private const val DATEI = "fehlerbericht.txt"
    private const val GRENZE = 48_000
    private var datei: File? = null
    private var version = ""

    /** Fängt Fehler in den Hintergrund-Abläufen der App ab, statt die App abstürzen zu lassen. */
    val auffangen = CoroutineExceptionHandler { _, e -> merken(e, "Hintergrund") }

    fun installieren(context: Context) {
        datei = File(context.filesDir, DATEI)
        version = runCatching {
            val p = context.packageManager.getPackageInfo(context.packageName, 0)
            "${p.versionName} (${p.longVersionCode})"
        }.getOrDefault("?")
        val vorher = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching { schreiben("ABSTURZ (${thread.name})", e) }
            vorher?.uncaughtException(thread, e)
        }
    }

    /** Abgefangenen Fehler festhalten (Abbrüche von Koroutinen sind keine Fehler). */
    fun merken(e: Throwable, wo: String) {
        if (e is CancellationException) return
        runCatching { schreiben("abgefangen: $wo", e) }
    }

    /** Läuft [block] und hält Fehler fest, statt abzustürzen. */
    inline fun <T> sicher(wo: String, block: () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        merken(e, wo)
        null
    }

    fun text(): String? = datei?.takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }

    fun leeren() {
        datei?.delete()
    }

    @Synchronized
    private fun schreiben(was: String, e: Throwable) {
        val d = datei ?: return
        val spur = StringWriter().also { e.printStackTrace(PrintWriter(it)) }.toString()
        val eintrag = buildString {
            append("=== ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss")))
            append(" · ").append(was).append('\n')
            append("FamilienZeit ").append(version).append(" · ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            append(" · Android ").append(Build.VERSION.RELEASE).append(" (").append(Build.VERSION.SDK_INT).append(")\n")
            append(spur.take(8_000)).append('\n')
        }
        // Neueste oben, alte fallen hinten heraus
        val alt = if (d.exists()) d.readText() else ""
        d.writeText((eintrag + alt).take(GRENZE))
    }
}
