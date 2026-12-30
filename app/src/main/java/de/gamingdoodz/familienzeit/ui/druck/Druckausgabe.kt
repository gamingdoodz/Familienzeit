package de.gamingdoodz.familienzeit.ui.druck

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import de.gamingdoodz.familienzeit.MainActivity
import de.gamingdoodz.familienzeit.ui.daten.Dateien
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.personen.bildLaden
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.time.format.DateTimeFormatter
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min

/** Eigene Fotos aus der Galerie. Bleiben auf dem Handy, nur das zuletzt gebrauchte liegt im Speicher. */
class GalerieFotos(private val context: Context, private val uris: List<String>) : Druckfotos {
    override val anzahl: Int get() = uris.size
    private var letztes: Pair<Int, ImageBitmap?>? = null

    @Synchronized
    override fun laden(nr: Int): ImageBitmap? {
        letztes?.let { (n, bild) -> if (n == nr) return bild }
        letztes = null
        return bildLaden(context, Uri.parse(uris[nr]), 1600)?.asImageBitmap().also { letztes = nr to it }
    }
}

object Druckausgabe {
    private val monat = DateTimeFormatter.ofPattern("LLLL yyyy", Zeitraum.DEUTSCH)

    /** „Familienplaner Januar 2027 A4“, für Dateien und den Druckauftrag. */
    fun name(a: Druckauftrag): String {
        val von = a.beginn(0)
        val bis = a.beginn(a.seiten - 1)
        val zeit = when (a.vorlage) {
            Druckvorlage.PLANER, Druckvorlage.MONAT -> if (von == bis) monat.format(von) else "${monat.format(von)} bis ${monat.format(bis)}"
            Druckvorlage.WOCHE, Druckvorlage.AUFGABEN, Druckvorlage.ESSEN -> (if (von == bis) Zeitraum.kwText(von) else "${Zeitraum.kwText(von)} bis ${Zeitraum.kw(bis)}") + " ${von.plusDays(3).year}"
            Druckvorlage.JAHR, Druckvorlage.GEBURTSTAGE -> "${von.year}"
            Druckvorlage.NOTFALL -> ""
        }
        return Dateien.dateiname("${a.vorlage.titel}${if (a.leer) " leer" else ""} $zeit ${a.papier.titel}".replace("  ", " "))
    }

    /** Die gewünschten [seiten] (ab 0) als PDF. Schrift und Zeichnungen bleiben beliebig scharf. */
    suspend fun pdf(druck: Druck, aus: OutputStream, seiten: List<Int> = (0 until druck.auftrag.seiten).toList(), breite: Int = druck.auftrag.breite, hoehe: Int = druck.auftrag.hoehe) {
        val dokument = PdfDocument()
        try {
            seiten.forEach { nr ->
                coroutineContext.ensureActive()
                val seite = dokument.startPage(PdfDocument.PageInfo.Builder(breite, hoehe, nr + 1).create())
                CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(seite.canvas), Size(breite.toFloat(), hoehe.toFloat())) {
                    with(druck) { zeichnen(nr, breite, hoehe) }
                }
                dokument.finishPage(seite)
            }
            dokument.writeTo(aus)
        } finally {
            dokument.close()
        }
    }

    /** Eine Seite als Bild für die Vorschau, [breite] Pixel breit. */
    fun bild(druck: Druck, seite: Int, breite: Int): ImageBitmap {
        val a = druck.auftrag
        val bild = ImageBitmap(breite, breite * a.hoehe / a.breite)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bild), Size(bild.width.toFloat(), bild.height.toFloat())) {
            with(druck) { zeichnen(seite) }
        }
        return bild
    }

    /** In die vom Nutzer gewählte Datei. */
    suspend fun speichern(context: Context, druck: Druck, ziel: Uri) = withContext(Dispatchers.Default) {
        checkNotNull(context.contentResolver.openOutputStream(ziel, "wt")).buffered().use { pdf(druck, it) }
    }

    /** Über die Android-Auswahl verschicken (WhatsApp, Mail …). */
    suspend fun teilen(context: Context, druck: Druck) {
        val name = name(druck.auftrag)
        val uri = withContext(Dispatchers.Default) {
            val ordner = File(context.cacheDir, "teilen").apply { mkdirs() }
            ordner.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 24 * 3600_000L }?.forEach { it.delete() }
            val datei = File(ordner, "$name.pdf")
            datei.outputStream().buffered().use { pdf(druck, it) }
            FileProvider.getUriForFile(context, context.packageName + ".dateien", datei)
        }
        val senden = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, name)
            clipData = ClipData.newRawUri(name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(senden, null)
                .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, MainActivity::class.java))),
        )
    }

    /** Druckfenster von Android öffnen. false: dieses Gerät kann nicht drucken (z. B. Android auf einem Jolla). */
    fun drucken(context: Context, auftrag: Druckauftrag, bauen: () -> Druck): Boolean =
        drucken(context, name(auftrag), auftrag.papier, auftrag.vorlage.quer, auftrag.seiten) { aus, seiten, b, h -> pdf(bauen(), aus, seiten, b, h) }

    /** Dasselbe für alles andere, zum Beispiel Karten. [schreiben] bekommt Ziel, gewünschte Seiten (ab 0), Breite und Höhe in Punkt. */
    fun drucken(
        context: Context, name: String, papier: Papier, quer: Boolean, seiten: Int,
        schreiben: suspend (OutputStream, List<Int>, Int, Int) -> Unit,
    ): Boolean = runCatching {
        val manager = checkNotNull(context.getSystemService(PrintManager::class.java))
        val groesse = if (papier == Papier.A3) PrintAttributes.MediaSize.ISO_A3 else PrintAttributes.MediaSize.ISO_A4
        val eigenschaften = PrintAttributes.Builder()
            .setMediaSize(if (quer) groesse.asLandscape() else groesse.asPortrait())
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()
        checkNotNull(manager.print(name, Druckadapter(name, papier, quer, seiten, schreiben), eigenschaften))
    }.isSuccess
}

/** Liefert dem Druckfenster die Seiten in genau der Papiergröße, die dort gewählt ist. */
private class Druckadapter(
    private val name: String, papier: Papier, private val quer: Boolean, private val anzahl: Int,
    private val schreiben: suspend (OutputStream, List<Int>, Int, Int) -> Unit,
) : PrintDocumentAdapter() {
    private val ablauf = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var breite = if (quer) papier.hoehe else papier.breite
    private var hoehe = if (quer) papier.breite else papier.hoehe

    override fun onLayout(alt: PrintAttributes?, neu: PrintAttributes, abbruch: CancellationSignal, antwort: LayoutResultCallback, extras: Bundle?) {
        if (abbruch.isCanceled) return antwort.onLayoutCancelled()
        val vorher = breite to hoehe
        neu.mediaSize?.let {
            // Tausendstel Zoll in Punkt. Hoch oder quer bestimmt die Vorlage, nicht das Druckfenster
            val kurz = min(it.widthMils, it.heightMils) * 72 / 1000
            val lang = max(it.widthMils, it.heightMils) * 72 / 1000
            breite = if (quer) lang else kurz
            hoehe = if (quer) kurz else lang
        }
        antwort.onLayoutFinished(
            PrintDocumentInfo.Builder("$name.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(anzahl).build(),
            alt == null || vorher != breite to hoehe,
        )
    }

    override fun onWrite(seiten: Array<out PageRange>, ziel: ParcelFileDescriptor, abbruch: CancellationSignal, antwort: WriteResultCallback) {
        val nummern = (0 until anzahl).filter { nr -> seiten.any { nr in it.start..it.end } }
        val b = breite
        val h = hoehe
        val arbeit = ablauf.launch {
            try {
                withContext(Dispatchers.Default) { schreiben(FileOutputStream(ziel.fileDescriptor), nummern, b, h) }
                antwort.onWriteFinished(nummern.map { PageRange(it, it) }.toTypedArray())
            } catch (e: CancellationException) {
                antwort.onWriteCancelled()
                throw e
            } catch (e: Throwable) {
                antwort.onWriteFailed(null)
            }
        }
        abbruch.setOnCancelListener { arbeit.cancel() }
    }

    override fun onFinish() = ablauf.cancel()
}
