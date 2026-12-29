package de.gamingdoodz.familienzeit.ui.daten

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import de.gamingdoodz.familienzeit.MainActivity
import de.gamingdoodz.familienzeit.daten.Kontakte
import de.gamingdoodz.familienzeit.daten.Stammbaum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Dateien weitergeben, speichern und lesen (ICS, Sicherungen). */
object Dateien {
    /** Messenger, die geteilte Termine direkt bekommen können. */
    fun whatsApp(context: Context): String? =
        listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }

    /** Text teilen, mit [paket] direkt an diese App (z. B. WhatsApp), sonst über die Android-Auswahl. */
    fun textTeilen(context: Context, text: String, paket: String? = null, titel: String? = null) {
        val senden = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            titel?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
        }
        if (paket != null) {
            try {
                context.startActivity(Intent(senden).setPackage(paket))
                return
            } catch (_: ActivityNotFoundException) {
            }
        }
        // FamilienZeit selbst nicht anbieten (es kann geteilten Text übernehmen)
        context.startActivity(
            Intent.createChooser(senden, null)
                .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, MainActivity::class.java))),
        )
    }

    /** Datei mit [inhalt] im Cache anlegen und über die Android-Auswahl teilen (Mail, Drive, Messenger …). */
    suspend fun dateiTeilen(context: Context, name: String, inhalt: String, mime: String, betreff: String? = null) {
        val uri = withContext(Dispatchers.IO) {
            val ordner = File(context.cacheDir, "teilen").apply { mkdirs() }
            // Alte geteilte Dateien wegräumen
            ordner.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 24 * 3600_000L }?.forEach { it.delete() }
            val datei = File(ordner, dateiname(name))
            datei.writeText(inhalt)
            FileProvider.getUriForFile(context, context.packageName + ".dateien", datei)
        }
        val senden = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            betreff?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
            clipData = ClipData.newRawUri(name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        // FamilienZeit selbst nicht anbieten (es kann .ics-Dateien empfangen)
        val auswahl = Intent.createChooser(senden, null)
            .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, MainActivity::class.java)))
        context.startActivity(auswahl)
    }

    /** In eine vom Nutzer gewählte Datei schreiben (Ordner auf dem Handy, Google Drive …). */
    suspend fun schreiben(context: Context, uri: Uri, inhalt: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(inhalt.toByteArray(Charsets.UTF_8)) } != null
        }.getOrDefault(false)
    }

    /** Gewählte Datei lesen (höchstens 20 MB, mehr ist kein Kalender). */
    suspend fun lesen(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { s ->
                val bytes = s.readNBytesKompatibel(20 * 1024 * 1024)
                String(bytes, Charsets.UTF_8)
            }
        }.getOrNull()
    }

    /** Stammbaum-Datei lesen, oder null, wenn es keine ist. */
    suspend fun stammbaum(context: Context, uri: Uri): Stammbaum.Datei? = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.openInputStream(uri)?.use { Stammbaum.lesen(it) } }.getOrNull()
    }

    /** Geburtstage aus Kontaktdateien (.vcf), oder null, wenn es keine sind. Manche Handys teilen jeden Kontakt einzeln. */
    suspend fun kontakte(context: Context, uris: List<Uri>): Stammbaum.Datei? = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri -> runCatching { context.contentResolver.openInputStream(uri)?.use { Kontakte.lesen(it) } }.getOrNull() }
            .takeIf { it.isNotEmpty() }
            ?.let { d -> Stammbaum.Datei(d.flatMap { it.menschen }, d.sumOf { it.unvollstaendig }) }
    }

    /** Für Dateinamen: keine Schrägstriche, Doppelpunkte usw. */
    fun dateiname(name: String): String = name.replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "-").trim().ifBlank { "FamilienZeit" }

    private fun java.io.InputStream.readNBytesKompatibel(max: Int): ByteArray {
        val aus = java.io.ByteArrayOutputStream()
        val puffer = ByteArray(64 * 1024)
        var gesamt = 0
        while (gesamt < max) {
            val n = read(puffer, 0, minOf(puffer.size, max - gesamt))
            if (n < 0) break
            aus.write(puffer, 0, n)
            gesamt += n
        }
        return aus.toByteArray()
    }
}
