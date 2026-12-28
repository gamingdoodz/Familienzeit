package de.gamingdoodz.familienzeit.daten

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Gefundene Schrift: Mitte, Größe entlang der Zeile und quer dazu, Neigung (Bogenmaß). */
data class Flaeche(val x: Double, val y: Double, val breite: Double, val hoehe: Double, val winkel: Double)

/** Was die Texterkennung kann, ohne zu wissen, wie (so lässt sich [Planerfoto] ohne Modelle testen). */
interface Schriftleser {
    /** Findet Schrift im Bild. Breite und Höhe müssen durch 32 teilbar sein. */
    fun finden(px: IntArray, breite: Int, hoehe: Int): List<Flaeche>

    /** Liest eine gerade Zeile mit [ZEILE_HOEHE] Pixel Höhe: Text und mittlere Sicherheit (0 bis 1). */
    fun lesen(px: IntArray, breite: Int, hoehe: Int): Pair<String, Float>

    companion object {
        const val ZEILE_HOEHE = 48
    }
}

/** Die beiden Netze der Texterkennung (PaddleOCR als ONNX), ohne Android-Klassen: Bilder als ARGB-Pixel. */
class Textnetz(ordner: File) : Schriftleser {
    private val umgebung = OrtEnvironment.getEnvironment()
    private val finden: OrtSession
    private val lesen: OrtSession
    /** Zeichen wie im Modell, dazu am Ende das Leerzeichen. */
    private val zeichen = File(ordner, "zeichen.txt").readLines().map { it.trimEnd('\r') } + " "

    init {
        val optionen = OrtSession.SessionOptions().apply {
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 4))
        }
        finden = umgebung.createSession(File(ordner, "finden.onnx").path, optionen)
        lesen = umgebung.createSession(File(ordner, "lesen.onnx").path, optionen)
    }

    fun schliessen() {
        finden.close()
        lesen.close()
    }

    override fun finden(px: IntArray, breite: Int, hoehe: Int): List<Flaeche> {
        val nw = breite
        val nh = hoehe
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
        OnnxTensor.createTensor(umgebung, FloatBuffer.wrap(eingabe), longArrayOf(1, 3, nh.toLong(), nw.toLong())).use { t ->
            finden.run(mapOf(finden.inputNames.first() to t)).use { r ->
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
            ergebnis += Flaeche(cx, cy, bw + 2 * rand, bh + 2 * rand, winkel)
        }
        return ergebnis
    }

    override fun lesen(px: IntArray, breite: Int, hoehe: Int): Pair<String, Float> {
        val w = breite
        val h = hoehe
        val ebene = w * h
        val eingabe = FloatArray(3 * ebene)
        for (i in 0 until ebene) {
            val p = px[i]
            eingabe[i] = ((p and 0xff) / 255f - 0.5f) / 0.5f
            eingabe[ebene + i] = ((p shr 8 and 0xff) / 255f - 0.5f) / 0.5f
            eingabe[2 * ebene + i] = ((p shr 16 and 0xff) / 255f - 0.5f) / 0.5f
        }
        OnnxTensor.createTensor(umgebung, FloatBuffer.wrap(eingabe), longArrayOf(1, 3, h.toLong(), w.toLong())).use { t ->
            lesen.run(mapOf(lesen.inputNames.first() to t)).use { r ->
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
                        text.append(zeichen.getOrElse(beste - 1) { " " })
                        summe += wert
                        anzahl++
                    }
                    vorher = beste
                }
                return text.toString().trim() to (if (anzahl == 0) 0f else summe / anzahl)
            }
        }
    }
    private companion object {
        const val SCHRIFT_SCHWELLE = 0.3f
        const val FLAECHE_SCHWELLE = 0.5f
        /** Das Netz findet nur den Kern der Schrift; um so viel wird die Fläche vergrößert. */
        const val VERGROESSERN = 1.6
    }
}
