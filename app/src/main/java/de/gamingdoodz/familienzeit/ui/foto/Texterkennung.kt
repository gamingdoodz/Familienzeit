package de.gamingdoodz.familienzeit.ui.foto

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import de.gamingdoodz.familienzeit.daten.Fototext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.atan2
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
    /** Längste Seite fürs Finden der Schrift. */
    private const val FINDEN_MAX = 1280
    private const val SCHRIFT_SCHWELLE = 0.3f
    private const val FLAECHE_SCHWELLE = 0.5f
    /** Das Netz findet nur den Kern der Schrift; um so viel wird die Fläche vergrößert. */
    private const val VERGROESSERN = 1.6
    private const val ZEILE_HOEHE = 48
    private const val ZEILE_MAX_BREITE = 2400
    private const val SICHER_GENUG = 0.5f

    private class Modelle(val umgebung: OrtEnvironment, val finden: OrtSession, val lesen: OrtSession, val zeichen: List<String>)

    @Volatile private var modelle: Modelle? = null

    /** Ist die Texterkennung geladen? Sonst erst [Textmodell] laden. */
    fun bereit(context: Context): Boolean = Textmodell.pfad(context) != null

    /** Alle Textzeilen mit ihrer Lage im (geraden) Bild. */
    suspend fun zeilen(context: Context, bild: Bitmap): List<Fototext.Zeile> = withContext(Dispatchers.Default) {
        val m = oeffnen(context)
        val flaechen = finden(m, bild)
        // Neigung des Blatts: mittlerer Winkel der breiten Flächen
        val winkel = flaechen.filter { it.breite > 2 * it.hoehe }.map { it.winkel }.sorted().let { if (it.isEmpty()) 0.0 else it[it.size / 2] }
        val c = cos(-winkel)
        val s = sin(-winkel)
        flaechen.mapNotNull { f ->
            ensureActive()
            val (text, sicher) = lesen(m, ausschneiden(bild, f))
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

    /** Geöffnete Modelle schließen (vor dem Entfernen oder neu Laden). */
    fun schliessen() = synchronized(this) {
        modelle?.let {
            it.finden.close()
            it.lesen.close()
        }
        modelle = null
    }

    private fun oeffnen(context: Context): Modelle {
        modelle?.let { return it }
        synchronized(this) {
            modelle?.let { return it }
            val ordner = Textmodell.pfad(context) ?: throw IllegalStateException("Texterkennung ist nicht geladen")
            val umgebung = OrtEnvironment.getEnvironment()
            val optionen = OrtSession.SessionOptions().apply {
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 4))
            }
            val finden = umgebung.createSession(File(ordner, "finden.onnx").path, optionen)
            val lesen = umgebung.createSession(File(ordner, "lesen.onnx").path, optionen)
            // Zeichen wie im Modell, dazu am Ende das Leerzeichen
            val zeichen = File(ordner, "zeichen.txt").readLines().map { it.trimEnd('\r') } + " "
            return Modelle(umgebung, finden, lesen, zeichen).also { modelle = it }
        }
    }

    // ---------------- 1. Text finden ----------------

    /** Gefundene Fläche: Mitte, Größe entlang der Zeile und quer dazu, Neigung (Bogenmaß), alles im Originalbild. */
    private class Flaeche(val x: Double, val y: Double, val breite: Double, val hoehe: Double, val winkel: Double)

    private fun finden(m: Modelle, bild: Bitmap): List<Flaeche> {
        val w = bild.width
        val h = bild.height
        val f = min(1.0, FINDEN_MAX.toDouble() / max(w, h))
        val nw = max(32, (w * f / 32).roundToInt() * 32)
        val nh = max(32, (h * f / 32).roundToInt() * 32)
        val klein = Bitmap.createScaledBitmap(bild, nw, nh, true)
        val px = IntArray(nw * nh)
        klein.getPixels(px, 0, nw, 0, 0, nw, nh)
        if (klein !== bild) klein.recycle()
        val ebene = nw * nh
        val eingabe = FloatArray(3 * ebene)
        for (i in 0 until ebene) {
            val p = px[i]
            // Reihenfolge Blau, Grün, Rot wie beim Lernen des Modells
            eingabe[i] = (((p and 0xff) / 255f) - 0.485f) / 0.229f
            eingabe[ebene + i] = (((p shr 8 and 0xff) / 255f) - 0.456f) / 0.224f
            eingabe[2 * ebene + i] = (((p shr 16 and 0xff) / 255f) - 0.406f) / 0.225f
        }
        val karte = FloatArray(ebene)
        OnnxTensor.createTensor(m.umgebung, FloatBuffer.wrap(eingabe), longArrayOf(1, 3, nh.toLong(), nw.toLong())).use { t ->
            m.finden.run(mapOf(m.finden.inputNames.first() to t)).use { r ->
                val aus = r.get(0) as OnnxTensor
                val form = aus.info.shape
                check(form[form.size - 1] == nw.toLong() && form[form.size - 2] == nh.toLong()) { "Unerwartete Ausgabe ${form.toList()}" }
                aus.floatBuffer.get(karte)
            }
        }

        // Zusammenhängende Flächen (8er-Nachbarschaft)
        val marke = BooleanArray(ebene)
        val stapel = IntArray(ebene)
        val pixel = IntArray(ebene)
        val sx = w.toDouble() / nw
        val sy = h.toDouble() / nh
        val ergebnis = mutableListOf<Flaeche>()
        for (start in 0 until ebene) {
            if (marke[start] || karte[start] <= SCHRIFT_SCHWELLE) continue
            var oben = 0
            var anzahl = 0
            stapel[oben++] = start
            marke[start] = true
            while (oben > 0) {
                val i = stapel[--oben]
                pixel[anzahl++] = i
                val x = i % nw
                val y = i / nw
                for (dy in -1..1) {
                    val yy = y + dy
                    if (yy < 0 || yy >= nh) continue
                    for (dx in -1..1) {
                        val xx = x + dx
                        if (xx < 0 || xx >= nw) continue
                        val j = yy * nw + xx
                        if (!marke[j] && karte[j] > SCHRIFT_SCHWELLE) {
                            marke[j] = true
                            stapel[oben++] = j
                        }
                    }
                }
            }
            if (anzahl < 10) continue
            var summe = 0.0
            var mx = 0.0
            var my = 0.0
            for (k in 0 until anzahl) {
                val i = pixel[k]
                summe += karte[i]
                mx += i % nw
                my += i / nw
            }
            if (summe / anzahl < FLAECHE_SCHWELLE) continue
            mx /= anzahl
            my /= anzahl
            var cxx = 0.0
            var cyy = 0.0
            var cxy = 0.0
            for (k in 0 until anzahl) {
                val dx = pixel[k] % nw - mx
                val dy = pixel[k] / nw - my
                cxx += dx * dx
                cyy += dy * dy
                cxy += dx * dy
            }
            var winkel = 0.5 * atan2(2 * cxy, cxx - cyy)
            // Schrift läuft waagerecht: immer die Achse nehmen, die näher an waagerecht liegt
            if (winkel > PI / 4) winkel -= PI / 2 else if (winkel < -PI / 4) winkel += PI / 2
            val c = cos(winkel)
            val s = sin(winkel)
            var uMin = Double.MAX_VALUE
            var uMax = -Double.MAX_VALUE
            var vMin = Double.MAX_VALUE
            var vMax = -Double.MAX_VALUE
            for (k in 0 until anzahl) {
                val dx = pixel[k] % nw - mx
                val dy = pixel[k] / nw - my
                val u = dx * c + dy * s
                val v = -dx * s + dy * c
                if (u < uMin) uMin = u
                if (u > uMax) uMax = u
                if (v < vMin) vMin = v
                if (v > vMax) vMax = v
            }
            val bw = uMax - uMin + 1
            val bh = vMax - vMin + 1
            if (min(bw, bh) < 3) continue
            val rand = bw * bh * VERGROESSERN / (2 * (bw + bh))
            val mu = (uMax + uMin) / 2
            val mv = (vMax + vMin) / 2
            val cx = mx + mu * c - mv * s
            val cy = my + mu * s + mv * c
            // Zurück ins Originalbild (sx ≈ sy, die Ränder runden nur auf 32)
            ergebnis += Flaeche(cx * sx, cy * sy, (bw + 2 * rand) * sx, (bh + 2 * rand) * sy, winkel)
        }
        return ergebnis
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

    /** Liest eine gerade Zeile: Text und mittlere Sicherheit (0 bis 1). */
    private fun lesen(m: Modelle, zeile: Bitmap): Pair<String, Float> {
        val w = zeile.width
        val h = zeile.height
        val px = IntArray(w * h)
        zeile.getPixels(px, 0, w, 0, 0, w, h)
        zeile.recycle()
        val ebene = w * h
        val eingabe = FloatArray(3 * ebene)
        for (i in 0 until ebene) {
            val p = px[i]
            eingabe[i] = ((p and 0xff) / 255f - 0.5f) / 0.5f
            eingabe[ebene + i] = ((p shr 8 and 0xff) / 255f - 0.5f) / 0.5f
            eingabe[2 * ebene + i] = ((p shr 16 and 0xff) / 255f - 0.5f) / 0.5f
        }
        OnnxTensor.createTensor(m.umgebung, FloatBuffer.wrap(eingabe), longArrayOf(1, 3, h.toLong(), w.toLong())).use { t ->
            m.lesen.run(mapOf(m.lesen.inputNames.first() to t)).use { r ->
                val aus = r.get(0) as OnnxTensor
                val form = aus.info.shape
                val schritte = form[1].toInt()
                val klassen = form[2].toInt()
                val werte = FloatArray(schritte * klassen)
                aus.floatBuffer.get(werte)
                val text = StringBuilder()
                var summe = 0f
                var anzahl = 0
                var vorher = 0
                for (t2 in 0 until schritte) {
                    var beste = 0
                    var wert = werte[t2 * klassen]
                    for (k in 1 until klassen) {
                        val v = werte[t2 * klassen + k]
                        if (v > wert) {
                            wert = v
                            beste = k
                        }
                    }
                    // 0 = Lücke; gleiches Zeichen direkt hintereinander zählt einmal
                    if (beste != 0 && beste != vorher) {
                        text.append(m.zeichen.getOrElse(beste - 1) { " " })
                        summe += wert
                        anzahl++
                    }
                    vorher = beste
                }
                return text.toString().trim() to (if (anzahl == 0) 0f else summe / anzahl)
            }
        }
    }
}
