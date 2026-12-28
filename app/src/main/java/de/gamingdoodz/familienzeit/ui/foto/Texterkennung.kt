package de.gamingdoodz.familienzeit.ui.foto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import de.gamingdoodz.familienzeit.daten.Flaeche
import de.gamingdoodz.familienzeit.daten.Fototext
import de.gamingdoodz.familienzeit.daten.Pixelbild
import de.gamingdoodz.familienzeit.daten.Planerfoto
import de.gamingdoodz.familienzeit.daten.Schriftleser
import de.gamingdoodz.familienzeit.daten.Textnetz
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Freie Texterkennung ganz auf dem Handy: PaddleOCR PP-OCRv5 (Apache 2.0) mit ONNX Runtime (MIT).
 * Ohne Google-Dienste, ohne Internet, ohne Meldungen an irgendwen. Die Modelle lädt die App einmal auf Wunsch
 * ([Textmodell]). Schritte wie in werkzeuge/texterkennung_probe.py:
 * 1. Text finden: das Netz malt eine Karte „hier ist Schrift“, daraus werden zusammenhängende Flächen (Zeilen),
 *    jede mit Lage, Größe und Neigung.
 * 2. Jede Fläche gerade ausschneiden und lesen (Zeichen pro Spalte, doppelte und Lücken weg).
 * Schräge Fotos: die Lage der Zeilen wird im geraden Blatt angegeben, damit nebeneinander Stehendes zusammenfindet.
 */
object Texterkennung {
    /** Längste Seite beim Laden des Fotos: scharf genug für kleine Schrift. */
    const val MAX_SEITE = 2400
    /** Familienplaner: das Foto noch einmal größer laden, die Handschrift ist im Verhältnis winzig. */
    const val PLANER_SEITE = 4000
    /** Längste Seite fürs Finden der Schrift. */
    private const val FINDEN_MAX = 1280
    private const val ZEILE_HOEHE = Schriftleser.ZEILE_HOEHE
    private const val ZEILE_MAX_BREITE = 2400
    private const val SICHER_GENUG = 0.5f

    @Volatile private var netz: Textnetz? = null

    /** Ist die Texterkennung geladen? Sonst erst [Textmodell] laden. */
    fun bereit(context: Context): Boolean = Textmodell.pfad(context) != null

    /** Alle Textzeilen mit ihrer Lage im (geraden) Bild. */
    suspend fun zeilen(context: Context, bild: Bitmap): List<Fototext.Zeile> = withContext(Dispatchers.Default) {
        val n = oeffnen(context)
        val flaechen = finden(n, bild)
        // Neigung des Blatts: mittlerer Winkel der breiten Flächen
        val winkel = flaechen.filter { it.breite > 2 * it.hoehe }.map { it.winkel }.sorted().let { if (it.isEmpty()) 0.0 else it[it.size / 2] }
        val c = cos(-winkel)
        val s = sin(-winkel)
        flaechen.mapNotNull { f ->
            ensureActive()
            val (text, sicher) = lesen(n, ausschneiden(bild, f))
            if (text.isBlank() || sicher < SICHER_GENUG) return@mapNotNull null
            val x = f.x * c - f.y * s
            val y = f.x * s + f.y * c
            Fototext.Zeile(
                text,
                (x - f.breite / 2).roundToInt(),
                (y - f.hoehe / 2).roundToInt(),
                (x + f.breite / 2).roundToInt(),
                (y + f.hoehe / 2).roundToInt(),
            )
        }.sortedWith(compareBy({ it.oben }, { it.links }))
    }

    /**
     * Ist auf dem Foto ein Familienplaner (Tage als Zeilen, Personen als Spalten)? Dann genau lesen, sonst null.
     * [scharf] lädt dasselbe Foto in voller Größe (kleine Handschrift auf einem großen Kalender).
     */
    suspend fun planer(context: Context, zeilen: List<Fototext.Zeile>, bild: Bitmap, heute: LocalDate, scharf: () -> Bitmap?): Planerfoto.Ergebnis? =
        withContext(Dispatchers.Default) {
            if (!Planerfoto.vermutet(zeilen)) return@withContext null
            val n = oeffnen(context)
            val gross = scharf() ?: bild
            Planerfoto(n, heute) { ensureActive() }.lesen(zeilen, gross.width.toDouble() / bild.width, gross.width, gross.height) { x, y, b, h ->
                val px = IntArray(b * h)
                gross.getPixels(px, 0, b, x, y, b, h)
                if (gross !== bild) gross.recycle()
                Pixelbild(b, h, px)
            }
        }

    /** Geöffnete Modelle schließen (vor dem Entfernen oder neu Laden). */
    fun schliessen() = synchronized(this) {
        netz?.schliessen()
        netz = null
    }

    private fun oeffnen(context: Context): Textnetz {
        netz?.let { return it }
        synchronized(this) {
            netz?.let { return it }
            val ordner = Textmodell.pfad(context) ?: throw IllegalStateException("Texterkennung ist nicht geladen")
            return Textnetz(ordner).also { netz = it }
        }
    }

    // ---------------- 1. Text finden ----------------

    /** Alle Flächen mit Schrift, Lage im Originalbild. */
    private fun finden(n: Textnetz, bild: Bitmap): List<Flaeche> {
        val w = bild.width
        val h = bild.height
        val f = min(1.0, FINDEN_MAX.toDouble() / max(w, h))
        val nw = max(32, (w * f / 32).roundToInt() * 32)
        val nh = max(32, (h * f / 32).roundToInt() * 32)
        val klein = Bitmap.createScaledBitmap(bild, nw, nh, true)
        val px = IntArray(nw * nh)
        klein.getPixels(px, 0, nw, 0, 0, nw, nh)
        if (klein !== bild) klein.recycle()
        // Zurück ins Originalbild (sx ≈ sy, die Ränder runden nur auf 32)
        val sx = w.toDouble() / nw
        val sy = h.toDouble() / nh
        return n.finden(px, nw, nh).map { Flaeche(it.x * sx, it.y * sy, it.breite * sx, it.hoehe * sy, it.winkel) }
    }

    // ---------------- 2. Zeile ausschneiden und lesen ----------------

    /** Schneidet die (schräge) Fläche aus und legt sie gerade in ein Bild mit 48 Pixel Höhe. */
    private fun ausschneiden(bild: Bitmap, f: Flaeche): Bitmap {
        val breite = ceil(f.breite / f.hoehe * ZEILE_HOEHE).toInt().coerceIn(16, ZEILE_MAX_BREITE)
        val massstab = (ZEILE_HOEHE / f.hoehe).toFloat()
        val matrix = Matrix().apply {
            setTranslate(-f.x.toFloat(), -f.y.toFloat())
            postRotate(-Math.toDegrees(f.winkel).toFloat())
            postScale(massstab, massstab)
            postTranslate(breite / 2f, ZEILE_HOEHE / 2f)
        }
        val zeile = Bitmap.createBitmap(breite, ZEILE_HOEHE, Bitmap.Config.ARGB_8888)
        Canvas(zeile).drawBitmap(bild, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        return zeile
    }

    private fun lesen(n: Textnetz, zeile: Bitmap): Pair<String, Float> {
        val px = IntArray(zeile.width * zeile.height)
        zeile.getPixels(px, 0, zeile.width, 0, 0, zeile.width, zeile.height)
        return n.lesen(px, zeile.width, zeile.height).also { zeile.recycle() }
    }
}
