package de.gamingdoodz.familienzeit.daten

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Ein Bild als ARGB-Pixel, ohne Android-Klassen. */
class Pixelbild(val breite: Int, val hoehe: Int, val px: IntArray) {

    /** Ausschnitt [x0], [y0], Größe [b] x [h] (im Bild), verkleinert oder vergrößert um [faktor]. */
    fun ausschnitt(x0: Int, y0: Int, b: Int, h: Int, faktor: Double): Pixelbild {
        val nb = max(1, (b * faktor).roundToInt())
        val nh = max(1, (h * faktor).roundToInt())
        val neu = IntArray(nb * nh)
        val k = max(1, (1 / faktor).toInt()) // beim Verkleinern mitteln, sonst fehlen dünne Striche
        for (y in 0 until nh) for (x in 0 until nb) {
            var r = 0
            var g = 0
            var bl = 0
            for (j in 0 until k) for (i in 0 until k) {
                val p = punkt(x0 + (x + (i + 0.5) / k) / faktor - 0.5, y0 + (y + (j + 0.5) / k) / faktor - 0.5)
                r += p shr 16 and 0xff
                g += p shr 8 and 0xff
                bl += p and 0xff
            }
            val n = k * k
            neu[y * nb + x] = (0xff shl 24) or (r / n shl 16) or (g / n shl 8) or (bl / n)
        }
        return Pixelbild(nb, nh, neu)
    }

    /** Farbe an einer Stelle zwischen den Pixeln. */
    private fun punkt(x: Double, y: Double): Int {
        val xx = x.coerceIn(0.0, breite - 1.0)
        val yy = y.coerceIn(0.0, hoehe - 1.0)
        val x0 = xx.toInt()
        val y0 = yy.toInt()
        val x1 = min(x0 + 1, breite - 1)
        val y1 = min(y0 + 1, hoehe - 1)
        val fx = ((xx - x0) * 256).toInt()
        val fy = ((yy - y0) * 256).toInt()
        val a = px[y0 * breite + x0]
        val b = px[y0 * breite + x1]
        val c = px[y1 * breite + x0]
        val d = px[y1 * breite + x1]
        fun misch(s: Int): Int {
            val o = (a shr s and 0xff) * (256 - fx) + (b shr s and 0xff) * fx
            val u = (c shr s and 0xff) * (256 - fx) + (d shr s and 0xff) * fx
            return (o * (256 - fy) + u * fy) shr 16
        }
        return (0xff shl 24) or (misch(16) shl 16) or (misch(8) shl 8) or misch(0)
    }

    /** Schneidet eine (schräge) Fläche aus und legt sie gerade in eine Zeile mit [zielHoehe] Pixel Höhe. */
    fun zeile(f: Flaeche, zielHoehe: Int = Schriftleser.ZEILE_HOEHE): Pixelbild {
        val b = ceil(f.breite / f.hoehe * zielHoehe).toInt().coerceIn(16, 2400)
        val k = f.hoehe / zielHoehe
        val c = cos(f.winkel) * k
        val s = sin(f.winkel) * k
        val neu = IntArray(b * zielHoehe)
        for (y in 0 until zielHoehe) for (x in 0 until b) {
            val u = x + 0.5 - b / 2.0
            val v = y + 0.5 - zielHoehe / 2.0
            neu[y * b + x] = punkt(f.x + u * c - v * s - 0.5, f.y + u * s + v * c - 0.5)
        }
        return Pixelbild(b, zielHoehe, neu)
    }
}
