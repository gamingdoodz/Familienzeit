package de.gamingdoodz.familienzeit.ui.gruss

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import de.gamingdoodz.familienzeit.MainActivity
import de.gamingdoodz.familienzeit.ui.daten.Dateien
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import kotlin.coroutines.coroutineContext

/**
 * Karte erstellen, bewegt als GIF oder als Bild (1080 x 1350), und über das Android-Teilen-Menü schicken.
 * [text] geht als Begleittext mit, bei Einladungen Tag, Uhrzeit und Ort zum Antippen und Kopieren.
 */
suspend fun grusskarteTeilen(context: Context, karte: Karte, schriften: FontFamily.Resolver, bewegt: Boolean, text: String? = null, fortschritt: (Float) -> Unit = {}) {
    val uri = withContext(Dispatchers.Default) {
        // Eigener Textmesser: der auf dem Bildschirm zeichnet gleichzeitig die Vorschau
        val messer = TextMeasurer(schriften, Density(1f), LayoutDirection.Ltr, cacheSize = 24)
        val ordner = File(context.cacheDir, "teilen").apply { mkdirs() }
        ordner.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 24 * 3600_000L }?.forEach { it.delete() }
        val datei = File(ordner, Dateien.dateiname(karte.einladung?.let { "Einladung ${it.titel}".take(60) } ?: "${karte.anlass.titel} ${karte.name}".trim()) + if (bewegt) ".gif" else ".png")
        datei.outputStream().buffered().use {
            if (bewegt) grusskarteGif(karte, messer, it, fortschritt)
            else grusskarteBild(karte, messer).asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        FileProvider.getUriForFile(context, context.packageName + ".dateien", datei)
    }
    val senden = Intent(Intent.ACTION_SEND).apply {
        type = if (bewegt) "image/gif" else "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        text?.let { putExtra(Intent.EXTRA_TEXT, it) }
        clipData = ClipData.newRawUri(if (karte.einladung != null) "Einladung" else "Grußkarte", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    // FamilienZeit selbst nicht anbieten (es nimmt geteilte Bilder für „Termine vom Foto“ an)
    context.startActivity(
        Intent.createChooser(senden, if (karte.einladung != null) "Einladung verschicken" else if (karte.name.isBlank()) "Gruß senden" else "Gruß an ${karte.name} senden")
            .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, MainActivity::class.java))),
    )
}

/** Die Karte in voller Größe als Bild, zum Drucken [mal] so groß. */
fun grusskarteBild(karte: Karte, messer: TextMeasurer, mal: Int = 1): ImageBitmap =
    ImageBitmap(Grusskarte.BREITE * mal, Grusskarte.HOEHE * mal).also { zeichnen(it, karte, messer, 0f) }

/** Die Karte als bewegtes GIF, halb so groß wie das Bild (WhatsApp macht daraus ohnehin ein kleines Video). */
suspend fun grusskarteGif(karte: Karte, messer: TextMeasurer, aus: OutputStream, fortschritt: (Float) -> Unit = {}) {
    val breite = Grusskarte.BREITE / 2
    val hoehe = Grusskarte.HOEHE / 2
    val anzahl = Grusskarte.DAUER / Grusskarte.GIF_SCHRITT
    val bild = ImageBitmap(breite, hoehe)
    val pixel = IntArray(breite * hoehe)
    fun bei(nr: Int) {
        zeichnen(bild, karte, messer, nr / anzahl.toFloat())
        bild.asAndroidBitmap().getPixels(pixel, 0, breite, 0, 0, breite, hoehe)
    }
    // Farben aus einigen Bildern bestimmen, dann Bild für Bild schreiben (nie alle zugleich im Speicher)
    val palette = Gif.palette((0 until anzahl step 8).map { bei(it); pixel.copyOf() })
    val gif = Gif(aus, breite, hoehe, palette, Grusskarte.GIF_SCHRITT / 10)
    for (nr in 0 until anzahl) {
        coroutineContext.ensureActive()
        bei(nr)
        gif.bild(pixel)
        fortschritt((nr + 1f) / anzahl)
    }
    gif.fertig()
}

private fun zeichnen(bild: ImageBitmap, karte: Karte, messer: TextMeasurer, zeit: Float) {
    val flaeche = Size(bild.width.toFloat(), bild.height.toFloat())
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bild), flaeche) { grusskarteZeichnen(karte, messer, zeit) }
}
