package de.gamingdoodz.familienzeit.daten

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Liest einen Familienplaner vom Foto: jeder Tag eine Zeile, jede Person eine Spalte (Wandkalender mit Handschrift
 * oder unser ausgedruckter Planer).
 *
 * 1. Tageszahlen links finden und daraus die Zeilen rechnen, Namen oben und die senkrechten Linien geben die Spalten.
 * 2. Das Foto „waschen“: Hintergrundmuster und Schatten weg, übrig bleibt die Tinte.
 * 3. Tinte in Schriftzüge, Pfeile und Zeichnungen trennen. Hochgestellte Minuten (9³⁰) werden vor dem Lesen
 *    auf die Zeile gesetzt, sonst liest das Netz sie falsch.
 * 4. Aus Lage und Text Termine machen: „16:00“ und am Tag darunter „-10:00“ ist ein Termin über Nacht, ein langer
 *    senkrechter Pfeil oder ein Kasten geht über mehrere Tage, was über der Linie steht, gehört beiden Personen.
 *
 * Der Monat kommt aus der Überschrift, sonst daraus, auf welchen Wochentag der 1. fällt.
 * Regeln getestet in PlanerfotoTest, das Lesen selbst auf dem Emulator (FotoErkennung) mit einem erfundenen Planer.
 */
class Planerfoto(private val netz: Schriftleser, private val heute: LocalDate = LocalDate.now(), private val weiter: () -> Unit = {}) {

    data class Ergebnis(
        val monat: YearMonth,
        /** Aus der Überschrift gelesen; sonst nur aus den Wochentagen geschlossen. */
        val monatSicher: Boolean,
        val spalten: List<String>,
        val funde: List<Fototext.Fund>,
        val text: String,
    )

    /** Tageszahl mit Lage (rechter Rand und Mitte). */
    private class Zahl(val n: Int, val x: Double, val y: Double, val text: String)

    companion object {
        private val WOCHENTAGE = listOf("montag", "dienstag", "mittwoch", "donnerstag", "freitag", "samstag", "sonntag")
        private val MONATE = listOf("januar", "februar", "märz", "april", "mai", "juni", "juli", "august", "september", "oktober", "november", "dezember")

        /** Höhe einer Tageszeile im Arbeitsbild. */
        private const val ZEILE = 56.0

        /** Darunter steht „Titel prüfen“ in der Vorschau. */
        private const val LESBAR = 0.85f
        private val ZWEI_ZEITEN = Regex("\\p{L}{3} +\\d{1,2}[:.]\\d{2} ?\\p{L}{3}|\\d[:. ]\\d{2} ?\\p{L}{3}.*\\d[:. ]\\d{2} ?\\p{L}{3}")
        private val MIT_ZEIT = Regex("^\\D{0,3}\\d{1,2}[:. ]\\d{2}")
        private val ZEITRAUM = Regex("\\d:\\d{2} ?- ?\\d{1,2}:\\d{2}")

        /** Sieht der gelesene Text nach einem Planer aus: Tageszahlen untereinander in gleichem Abstand? */
        fun vermutet(zeilen: List<Fototext.Zeile>): Boolean = tage(zahlen(zeilen), 4) != null

        private val TAG_ZAHL = Regex("^(?:[\\p{L}.,]{0,12}[ .,]*)?(\\d{1,2})[.]?$")
        private val ZAHL_TAG = Regex("^(\\d{1,2})[.,]? ?\\p{L}{2,11}[.]?$")

        private fun zahlen(zeilen: List<Fototext.Zeile>): List<Zahl> = zeilen.mapNotNull { z ->
            val t = z.text.trim()
            val hinten = TAG_ZAHL.find(t)
            val m = hinten ?: ZAHL_TAG.find(t) ?: return@mapNotNull null
            val n = m.groupValues[1].toInt()
            if (n in 1..31) Zahl(n, if (hinten != null) z.rechts.toDouble() else z.links.toDouble(), z.mitte.toDouble(), t) else null
        }

        /** Gerade oder leicht gebogene Reihe a + b·n + c·n². */
        private class Reihe(val a: Double, val b: Double, val c: Double = 0.0) {
            fun bei(n: Double) = a + b * n + c * n * n
            fun bei(n: Int) = bei(n.toDouble())
        }

        private class Tage(val y: Reihe, val x: Reihe, val zahlen: List<Zahl>) {
            fun hoehe(n: Double) = y.bei(n + 0.5) - y.bei(n - 0.5)
        }

        /** Beste Reihe von Tageszahlen, die untereinander in gleichem Abstand stehen. */
        private fun tage(z: List<Zahl>, mindestens: Int): Tage? {
            var beste: List<Zahl> = emptyList()
            for (i in z.indices) for (j in z.indices) {
                if (z[j].n <= z[i].n) continue
                val h = (z[j].y - z[i].y) / (z[j].n - z[i].n)
                val dx = (z[j].x - z[i].x) / (z[j].n - z[i].n)
                if (h < 4 || abs(dx) > 0.35 * h) continue
                val dabei = z.filter { abs(it.y - (z[i].y + h * (it.n - z[i].n))) < 0.4 * h && abs(it.x - (z[i].x + dx * (it.n - z[i].n))) < 1.3 * h }
                    .groupBy { it.n }.map { (n, g) -> g.minBy { abs(it.y - (z[i].y + h * (n - z[i].n))) } }
                if (dabei.size > beste.size) beste = dabei
            }
            // Ein Monatsblatt (Mo bis So nebeneinander) hat in jeder Spalte nur jeden 7. Tag: kein Planer
            if (beste.size < mindestens || beste.map { it.n % 7 }.distinct().size < 3) return null
            if (beste.maxOf { it.n } - beste.minOf { it.n } < 5) return null
            val y = passend(beste.map { it.n.toDouble() to it.y })
            val x = passend(beste.map { it.n.toDouble() to it.x }, gebogen = false)
            return Tage(y, x, beste)
        }

        /** Kleinste Quadrate, ab 10 Punkten leicht gebogen (Foto von schräg unten). */
        private fun passend(p: List<Pair<Double, Double>>, gebogen: Boolean = true): Reihe {
            val grad = if (gebogen && p.size >= 10) 3 else 2
            val a = Array(grad) { DoubleArray(grad + 1) }
            for ((n, w) in p) {
                val s = doubleArrayOf(1.0, n / 31, n * n / 961)
                for (i in 0 until grad) {
                    for (j in 0 until grad) a[i][j] += s[i] * s[j]
                    a[i][grad] += s[i] * w
                }
            }
            for (i in 0 until grad) {
                val q = (i until grad).maxBy { abs(a[it][i]) }
                val t = a[i]; a[i] = a[q]; a[q] = t
                if (abs(a[i][i]) < 1e-9) continue
                for (k in 0 until grad) if (k != i) {
                    val f = a[k][i] / a[i][i]
                    for (j in i..grad) a[k][j] -= f * a[i][j]
                }
            }
            fun w(i: Int) = if (i < grad && abs(a[i][i]) > 1e-9) a[i][grad] / a[i][i] else 0.0
            return Reihe(w(0), w(1) / 31, w(2) / 961)
        }

        /** Unterschiedliche Zeichen (Levenshtein). */
        fun abstand(a: String, b: String): Int {
            var v = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                val j = IntArray(b.length + 1)
                j[0] = i
                for (k in 1..b.length) j[k] = minOf(v[k] + 1, j[k - 1] + 1, v[k - 1] + if (a[i - 1] == b[k - 1]) 0 else 1)
                v = j
            }
            return v[b.length]
        }

        private fun aehnlichster(wort: String, liste: List<String>, hoechstens: Double = 0.4): Int? {
            val w = wort.lowercase()
            val i = liste.indices.minBy { abstand(w, liste[it]) }
            return i.takeIf { abstand(w, liste[i]) <= liste[i].length * hoechstens }
        }

        /** Person zum Namen über der Spalte; Lesefehler („Sophle“ statt „Sophie“) sind erlaubt, Mehrdeutiges nicht. */
        fun person(spalte: String, personen: List<Person>): Person? {
            val s = spalte.trim().lowercase()
            if (s.length < 2) return null
            personen.firstOrNull { it.name.trim().lowercase() == s }?.let { return it }
            val nah = personen.map { it to abstand(s, it.name.trim().lowercase()) }.sortedBy { it.second }
            val (p, d) = nah.firstOrNull() ?: return null
            val erlaubt = if (max(s.length, p.name.trim().length) >= 6) 2 else if (min(s.length, p.name.trim().length) >= 4) 1 else 0
            return p.takeIf { d <= erlaubt && (nah.size < 2 || nah[1].second > d) }
        }

        /** Monat zu den Wochentagen: der nächste, in dem der 1. auf [erster] fällt. */
        fun monatFuer(erster: DayOfWeek, heute: LocalDate, nurMonat: Int? = null): YearMonth? {
            val jetzt = YearMonth.from(heute)
            // Der laufende Monat und die nächsten zuerst, ein gerade vergangener nur zur Not
            return ((0L..11L) + (-1L downTo -6L)).map { jetzt.plusMonths(it) }
                .firstOrNull { it.atDay(1).dayOfWeek == erster && (nurMonat == null || it.monthValue == nurMonat) }
        }
    }

    // ---------------- Arbeitsbild ----------------

    /** Ein zusammenhängender Strich. */
    private class Strich(val x0: Int, val y0: Int, val x1: Int, val y1: Int, val pixel: IntArray) {
        val b get() = x1 - x0 + 1
        val h get() = y1 - y0 + 1
        val mx get() = (x0 + x1) / 2.0
        val my get() = (y0 + y1) / 2.0
    }

    /** Ein Schriftzug in der Tabelle. */
    private class Zug(val text: String, val sicher: Float, val x0: Double, val y0: Double, val x1: Double, val y1: Double, val my: Double = (y0 + y1) / 2) {
        val mx get() = (x0 + x1) / 2
    }

    internal class Eintrag(
        val tag: Int,
        val spalten: List<Int>,
        val von: LocalTime?,
        val bis: LocalTime?,
        val titel: String,
        /** Beginnt mit einem Strich („-10:00“): Ende von etwas, das am Tag davor beginnt. */
        val nurBis: Boolean,
        val quelle: String,
        val bisTag: Int = tag,
        /** Der Text war schlecht zu lesen. */
        val wacklig: Boolean = false,
    )

    /**
     * [zeilen] vom ersten Lesen (Lage im Bild, das um [faktor] kleiner war als das volle Foto mit [fotoBreite] x
     * [fotoHoehe]). [teil] liefert einen Ausschnitt (links, oben, Breite, Höhe) des vollen Fotos, so liegt nie das
     * ganze Foto im Speicher. Null, wenn es doch kein Planer ist.
     */
    fun lesen(zeilen: List<Fototext.Zeile>, faktor: Double, fotoBreite: Int, fotoHoehe: Int, teil: (Int, Int, Int, Int) -> Pixelbild): Ergebnis? {
        val grob = tage(zahlen(zeilen), 4) ?: return null
        // Ausschnitt um die Tabelle, so groß, dass eine Tageszeile ZEILE Pixel hoch ist
        val h0 = grob.hoehe(16.0) * faktor
        val k = min(ZEILE / h0, 2.0)
        val links = ((min(grob.x.bei(1), grob.x.bei(31)) * faktor) - 6 * h0).toInt().coerceAtLeast(0)
        val oben = (grob.y.bei(1) * faktor - 7 * h0).toInt().coerceAtLeast(0)
        val unten = (grob.y.bei(31) * faktor + 3 * h0).toInt().coerceAtMost(fotoHoehe)
        val breite = min(fotoBreite - links, (45 * h0).toInt())
        if (unten - oben < 100 || breite < 100) return null
        val bild = teil(links, oben, breite, unten - oben).let { it.ausschnitt(0, 0, it.breite, it.hoehe, k) }
        weiter()
        val w = bild.breite
        val h = bild.hoehe

        // Tageszahlen und Namen genau lesen
        val erste = texte(bild, 0, 0, w, h)
        val tage = tage(zahlen(erste), 7) ?: return null
        val pitch = tage.hoehe(1.0)
        val grau = waschen(bild, (tage.hoehe(16.0) * 0.42).roundToInt())
        weiter()

        val neigung = neigung(erste, tage)
        val kopf = kopf(erste, tage, neigung, pitch) ?: return null
        val raster = raster(grau, w, h, tage, kopf, neigung) ?: return null
        val namen = raster.namen
        // Übersicht über das ganze Jahr: die Spalten sind Monate, das liest der normale Weg
        if (namen.count { n -> n.length >= 3 && MONATE.any { it.startsWith(n.lowercase().trimEnd('.').take(5)) } } >= 2) return null

        val (monat, sicher) = monat(erste, zeilen.filter { it.mitte < grob.y.bei(1) + grob.hoehe(1.0) }.map { it.text }, raster)
        val eintraege = eintraege(grau, w, h, tage, raster)
        val funde = funde(eintraege, monat, namen)
        val text = funde.joinToString("\n") { "${it.beginn.dayOfMonth}. ${it.spalten.joinToString(" und ")}: ${it.quelle}" }
        return Ergebnis(monat, sicher, namen, funde, text)
    }

    /** Text in Kacheln suchen (spart Speicher) und lesen; Lage im Arbeitsbild. */
    private fun texte(b: Pixelbild, x0: Int, y0: Int, x1: Int, y1: Int): List<Fototext.Zeile> =
        flaechen(b, x0, y0, x1, y1).mapNotNull { f ->
            weiter()
            val z = b.zeile(f)
            val (t, s) = netz.lesen(z.px, z.breite, z.hoehe)
            if (t.isBlank() || s < 0.5f) null
            else Fototext.Zeile(t, (f.x - f.breite / 2).toInt(), (f.y - f.hoehe / 2).toInt(), (f.x + f.breite / 2).toInt(), (f.y + f.hoehe / 2).toInt())
        }

    private fun flaechen(b: Pixelbild, x0: Int, y0: Int, x1: Int, y1: Int): List<Flaeche> {
        val gross = 960
        val schritt = 720
        val alle = mutableListOf<Flaeche>()
        var y = y0
        while (true) {
            var x = x0
            while (true) {
                weiter()
                val px = IntArray(gross * gross) { -1 }
                for (j in 0 until gross) {
                    val yy = y + j
                    if (yy >= y1) break
                    val n = min(gross, x1 - x)
                    if (n > 0) System.arraycopy(b.px, yy * b.breite + x, px, j * gross, n)
                }
                for (f in netz.finden(px, gross, gross)) {
                    // An der Naht Abgeschnittenes nimmt die Nachbarkachel
                    val r = 3
                    val l = f.x - f.breite / 2
                    val o = f.y - f.hoehe / 2
                    if ((l < r && x > x0) || (o < r && y > y0) || (f.x + f.breite / 2 > gross - r && x + gross < x1) || (f.y + f.hoehe / 2 > gross - r && y + gross < y1)) continue
                    val g = f.copy(x = f.x + x, y = f.y + y)
                    val da = alle.indexOfFirst { abs(it.x - g.x) < (it.breite + g.breite) * 0.35 && abs(it.y - g.y) < min(it.hoehe, g.hoehe) * 0.5 }
                    if (da < 0) alle += g else if (g.breite > alle[da].breite) alle[da] = g
                }
                if (x + gross >= x1) break
                x += schritt
            }
            if (y + gross >= y1) break
            y += schritt
        }
        return alle
    }

    /** Helligkeit im Vergleich zur Umgebung (0 schwarz, 255 Papier): Muster, Farben und Schatten verschwinden. */
    private fun waschen(b: Pixelbild, r: Int): IntArray {
        val w = b.breite
        val h = b.hoehe
        val dunkel = IntArray(w * h) { i -> val p = b.px[i]; minOf(p and 0xff, p shr 8 and 0xff, p shr 16 and 0xff) }
        val aus = IntArray(w * h)
        val spalte = IntArray(w) // Summe je Spalte über die Zeilen y-r bis y+r
        for (y in 0 until min(r, h)) for (x in 0 until w) spalte[x] += dunkel[y * w + x]
        for (y in 0 until h) {
            if (y + r < h) for (x in 0 until w) spalte[x] += dunkel[(y + r) * w + x]
            if (y - r - 1 >= 0) for (x in 0 until w) spalte[x] -= dunkel[(y - r - 1) * w + x]
            val zeilen = min(h, y + r + 1) - max(0, y - r)
            var summe = 0L
            for (x in 0 until min(r, w)) summe += spalte[x]
            for (x in 0 until w) {
                if (x + r < w) summe += spalte[x + r]
                if (x - r - 1 >= 0) summe -= spalte[x - r - 1]
                val m = summe.toDouble() / (zeilen * (min(w, x + r + 1) - max(0, x - r)))
                aus[y * w + x] = (255 * dunkel[y * w + x] / max(1.0, m)).toInt().coerceAtMost(255)
            }
        }
        return aus
    }

    // ---------------- Raster ----------------

    /** Neigung der Zeilen (y pro x) aus den breiten Texten der Namenzeile, sonst waagerecht. */
    private fun neigung(z: List<Fototext.Zeile>, tage: Tage): Double {
        // Paare in der Kopfzeile: die Gerade durch die meisten Namen
        val hoch = tage.hoehe(1.0)
        val k = z.filter { it.mitte < tage.y.bei(1) + 0.4 * hoch && it.mitte > tage.y.bei(1) - 5 * hoch && it.hoehe > 0.3 * hoch && it.text.count(Char::isLetter) >= 2 }
        var beste = 0.0
        var punkte = 1
        for (a in k) for (b in k) {
            val dx = (b.mx - a.mx)
            if (dx < 3 * hoch) continue
            val s = (b.mitte - a.mitte) / dx
            if (abs(s) > 0.15) continue
            val n = k.filter { abs(it.mitte - (a.mitte + s * (it.mx - a.mx))) < 0.3 * hoch }
            if (n.size > punkte || (n.size == punkte && abs(s) < abs(beste))) {
                punkte = n.size
                val mx = n.sumOf { it.mx } / n.size
                val my = n.sumOf { it.mitte.toDouble() } / n.size
                beste = n.sumOf { (it.mx - mx) * (it.mitte - my) } / max(1.0, n.sumOf { (it.mx - mx) * (it.mx - mx) })
            }
        }
        return beste
    }

    private val Fototext.Zeile.mx get() = (links + rechts) / 2.0

    /** Namen über den Spalten: die Texte rechts der Tageszahlen, dicht über dem 1. */
    private fun kopf(z: List<Fototext.Zeile>, tage: Tage, s: Double, pitch: Double): List<Fototext.Zeile>? {
        val rand = tage.x.bei(1)
        val ueber = z.filter { it.links > rand - 0.2 * pitch && it.text.any(Char::isLetter) && it.hoehe in (0.35 * pitch).toInt()..(3 * pitch).toInt() }
            .map { it to (tage.y.bei(1) + s * (it.mx - rand) - it.mitte) / pitch }
            .filter { it.second in 0.45..4.5 }
        // Die unterste gut besetzte Reihe
        val reihe = ueber.map { it.second }.sorted().firstNotNullOfOrNull { u ->
            ueber.filter { abs(it.second - u - 0.25) < 0.45 }.takeIf { it.size >= 2 }
        } ?: return null
        return reihe.map { it.first }.sortedBy { it.links }
    }

    /** Spaltengrenzen (x je Bildzeile) und Zeilenlage. */
    private class Raster(val grenzen: List<IntArray>, val namen: List<String>, val tage: Tage, val s0: Double, val s1: Double) {
        /** Tag (mit Nachkommastellen, 1.0 = Mitte des 1.) an einer Stelle im Bild. */
        fun tag(x: Double, y: Double): Double {
            var n = 16.0
            repeat(6) {
                val s = s0 + (s1 - s0) * (n - 1) / 30
                n += (y - tage.y.bei(n) - s * (x - tage.x.bei(n))) / tage.hoehe(n)
                n = n.coerceIn(-8.0, 40.0)
            }
            return n
        }

        fun y(n: Double, x: Double) = tage.y.bei(n) + (s0 + (s1 - s0) * (n - 1) / 30) * (x - tage.x.bei(n))

        fun spalte(x: Double, y: Double): Int {
            val yy = y.roundToInt().coerceIn(0, grenzen[0].size - 1)
            return grenzen.count { it[yy] <= x } - 1
        }
    }

    private fun raster(grau: IntArray, w: Int, h: Int, tage: Tage, kopf: List<Fototext.Zeile>, s: Double): Raster? {
        val pitch = tage.hoehe(1.0)
        val oben = (tage.y.bei(1) - 0.6 * pitch).roundToInt().coerceIn(0, h - 2)
        val unten = tage.y.bei(31.5).roundToInt().coerceIn(oben + 1, h - 1)
        // Dunkelste Linie von oben nach unten zwischen zwei Namen
        fun linie(a: Double, b: Double, wandert: Double? = null): Pair<IntArray, Double>? {
            val x0 = a.toInt().coerceIn(1, w - 2)
            val x1 = b.toInt().coerceIn(1, w - 2)
            if (x1 - x0 < 3) return null
            val lauf = (0.12 * (unten - oben)).toInt() // so weit darf die Linie schräg laufen
            // Neben den Tageszahlen ist bekannt, wie schräg sie läuft: nicht auf die Linie links davon rutschen
            fun erlaubt(x: Int, y: Int) = wandert == null || (x - wandert * (y - oben)).let { it > x0 - 0.5 * pitch && it < x1 + 0.5 * pitch }
            val l = max(1, x0 - lauf)
            val r = min(w - 2, x1 + lauf)
            val n = r - l + 1
            var kosten = DoubleArray(n) { if (l + it in x0..x1) 0.0 else 1e12 }
            val woher = Array(unten - oben + 1) { ByteArray(n) }
            for (y in oben..unten) {
                val neu = DoubleArray(n)
                for (i in 0 until n) {
                    var best = kosten[i]
                    var d = 0
                    if (i > 0 && kosten[i - 1] + 25 < best) { best = kosten[i - 1] + 25; d = -1 }
                    if (i < n - 1 && kosten[i + 1] + 25 < best) { best = kosten[i + 1] + 25; d = 1 }
                    woher[y - oben][i] = d.toByte()
                    val p = y * w + l + i
                    neu[i] = if (erlaubt(l + i, y)) best + min(grau[p], min(grau[p - 1], grau[p + 1]) + 20) else 1e12
                }
                kosten = neu
            }
            var i = kosten.indices.minBy { kosten[it] }
            val mittel = kosten[i] / (unten - oben + 1)
            val bahn = IntArray(h)
            for (y in unten downTo oben) {
                bahn[y] = l + i
                i += woher[y - oben][i]
            }
            for (y in 0 until oben) bahn[y] = bahn[oben]
            for (y in unten + 1 until h) bahn[y] = bahn[unten]
            return bahn to mittel
        }

        val drift = (tage.x.bei(31) - tage.x.bei(1)) / 30 // Tageszahlen wandern beim schrägen Foto zur Seite
        fun gerade(x: Double, anteil: Double) = IntArray(h) { y -> (x + drift * anteil * ((y - tage.y.bei(1)) / pitch)).roundToInt().coerceIn(0, w - 1) }
        val mitten = kopf.map { it.mx }
        val abstaende = mitten.zipWithNext { a, b -> b - a }.sorted()
        val normal = abstaende[abstaende.size / 2]
        val grenzen = mutableListOf<IntArray>()
        val namen = mutableListOf<String>()
        val rechtsTage = tage.x.bei(1)
        val hell = 150.0
        val erster = linie(rechtsTage - 0.1 * pitch, kopf[0].links + 0.1 * pitch, drift / pitch)?.takeIf { it.second < hell }?.first
            ?: gerade((rechtsTage + max(rechtsTage, mitten[0] - normal / 2)) / 2, 1.0)
        grenzen += erster
        kopf.forEachIndexed { i, z ->
            namen += z.text.trim().trim('.', ':', ',', '|', '-').trim()
            val naechster = kopf.getOrNull(i + 1)
            if (naechster != null) {
                // Dazwischen ein leerer oder unlesbarer Name? Dann fehlt eine Linie.
                val luecke = ((naechster.mx - z.mx) / normal).roundToInt()
                val stuecke = luecke.coerceIn(1, 4)
                for (j in 1..stuecke) {
                    val a = if (stuecke == 1) z.rechts.toDouble() else z.mx + (naechster.mx - z.mx) * (j - 0.85) / stuecke
                    val b = if (stuecke == 1) naechster.links.toDouble() else z.mx + (naechster.mx - z.mx) * (j - 0.15) / stuecke
                    if (j > 1) namen += ""
                    grenzen += linie(a, b)?.takeIf { it.second < hell }?.first ?: gerade((a + b) / 2, 1 - i / kopf.size.toDouble())
                }
            } else {
                grenzen += linie(max(z.rechts.toDouble(), z.mx + 0.3 * normal), z.mx + 0.8 * normal)?.takeIf { it.second < hell }?.first
                    ?: gerade(min(w - 1.0, z.mx + normal / 2), 0.0)
            }
        }
        for (i in 1 until grenzen.size) if (grenzen[i][oben] <= grenzen[i - 1][oben]) return null

        // Neigung oben und unten an den waagerechten Linien nachstellen
        // Von oben nach unten in kleinen Schritten: bei einem großen Sprung rastet es sonst eine Zeile daneben ein
        val punkte = mutableListOf<Pair<Double, Double>>()
        var jetzt = s
        for (n in 1..24 step 3) {
            jetzt = nachstellen(grau, w, h, tage, grenzen, jetzt, n..n + 6)
            punkte += (n + 3.0) to jetzt
        }
        val g = passend(punkte, gebogen = false)
        return Raster(grenzen, namen, tage, g.bei(1), g.bei(31))
    }

    /** Die Neigung, bei der die waagerechten Linien am schärfsten übereinanderliegen. */
    private fun nachstellen(grau: IntArray, w: Int, h: Int, tage: Tage, grenzen: List<IntArray>, s: Double, tagen: IntRange): Double {
        var beste = s
        var bester = 0.0
        val stufen = 14
        for (k in listOf(0, -1, 1, -2, 2, -3, 3, -4, 4, -5, 5, -6, 6)) {
            val neu = s + k * 0.003
            var quadrat = 0.0
            var summe = 0.0
            var anzahl = 0
            for (n in tagen) for (f in 0 until stufen) {
                val nn = n + f / stufen.toDouble()
                val x0 = tage.x.bei(nn)
                val y0 = tage.y.bei(nn)
                var hell = 0L
                var zahl = 0
                val yy = y0.toInt().coerceIn(0, h - 1)
                var x = grenzen.first()[yy] + 8
                while (x < grenzen.last()[yy] - 8) {
                    val y = (y0 + neu * (x - x0)).toInt()
                    if (y in 0 until h) {
                        hell += max(150, grau[y * w + x])
                        zahl++
                    }
                    x += 3
                }
                if (zahl == 0) continue
                val m = hell.toDouble() / zahl
                quadrat += m * m
                summe += m
                anzahl++
            }
            if (anzahl == 0) return s
            val streuung = quadrat / anzahl - (summe / anzahl) * (summe / anzahl)
            if (streuung > bester * 1.02) {
                bester = streuung
                beste = neu
            }
        }
        return beste
    }

    // ---------------- Monat ----------------

    private fun monat(z: List<Fototext.Zeile>, ueberschrift: List<String>, raster: Raster): Pair<YearMonth, Boolean> {
        // Welcher Wochentag ist der 1.? Jede lesbare Zeile stimmt ab.
        val stimmen = IntArray(7)
        for (t in z) {
            if (t.mx > raster.grenzen[0][t.mitte.coerceIn(0, raster.grenzen[0].size - 1)]) continue
            val wort = t.text.filter { it.isLetter() }
            if (wort.length < 2) continue
            val wt = if (wort.length <= 3) WOCHENTAGE.indexOfFirst { it.startsWith(wort.lowercase().take(2)) }.takeIf { it >= 0 } else aehnlichster(wort, WOCHENTAGE)
            val n = raster.tag(t.mx, t.mitte.toDouble())
            if (wt == null || abs(n - n.roundToInt()) > 0.35 || n.roundToInt() !in 1..31) continue
            stimmen[Math.floorMod(wt - (n.roundToInt() - 1), 7)]++
        }
        val erster = stimmen.indices.maxBy { stimmen[it] }.takeIf { stimmen[it] >= 3 && stimmen[it] * 2 > stimmen.sum() }?.let { DayOfWeek.of(it + 1) }
        val oben = (ueberschrift + z.filter { it.mitte < raster.y(0.5, it.mx) }.map { it.text }).flatMap { it.split(' ', '/') }
        val nr = oben.firstNotNullOfOrNull { w -> w.filter(Char::isLetter).takeIf { it.length >= 3 }?.let { aehnlichster(it, MONATE, 0.25) } }?.plus(1)
        val jahr = oben.firstNotNullOfOrNull { Regex("20[2-4]\\d").find(it)?.value?.toInt() }
        if (nr != null && jahr != null) return YearMonth.of(jahr, nr) to true
        if (erster != null) {
            if (nr != null) monatFuer(erster, heute, nr)?.let { return it to true }
            if (jahr != null) (1..12).map { YearMonth.of(jahr, it) }.filter { it.atDay(1).dayOfWeek == erster }
                .minByOrNull { abs(it.compareTo(YearMonth.from(heute))) }?.let { return it to false }
            monatFuer(erster, heute)?.let { return it to false }
        }
        val jetzt = YearMonth.from(heute)
        if (nr != null) return ((0L..10L) + (-1L downTo -1L)).map { jetzt.plusMonths(it) }.first { it.monthValue == nr || it == jetzt.minusMonths(1) } to true
        return (if (heute.dayOfMonth > 20) jetzt.plusMonths(1) else jetzt) to false
    }

    // ---------------- Tinte ----------------

    private fun eintraege(grau: IntArray, w: Int, h: Int, tage: Tage, raster: Raster): List<Eintrag> {
        val pitch = tage.hoehe(16.0)
        val rand = max(3, (0.09 * pitch).roundToInt())
        // Nur das Innere der Tabelle, ohne die Linien zwischen den Spalten
        val innen = IntArray(w * h) { 255 }
        val anfang = raster.grenzen.first()
        val schluss = raster.grenzen.last()
        for (y in 0 until h) {
            for (x in anfang[y] until min(w, schluss[y])) {
                val n = raster.tag(x.toDouble(), y.toDouble())
                if (n in 0.42..31.6) innen[y * w + x] = grau[y * w + x]
            }
            // Die Linien selbst wegnehmen, so breit, wie sie gemalt sind
            for (g in raster.grenzen) for (richtung in intArrayOf(-1, 1)) {
                var d = 0
                while (d < 4 * rand) {
                    val x = g[y] + richtung * d
                    if (x !in 0 until w || (d >= rand && grau[y * w + x] > 200)) break
                    innen[y * w + x] = 255
                    d++
                }
            }
            if (y % 200 == 0) weiter()
        }
        val alle = striche(innen, w, h, pitch)
        val schrift = mutableListOf<Strich>()
        val pfeile = mutableListOf<Strich>()
        val kaesten = mutableListOf<Strich>()
        val linien = mutableListOf<Strich>()
        for (s in alle) {
            val spalte = raster.spalte(s.mx, s.my).coerceIn(0, raster.namen.size - 1)
            val breit = raster.grenzen[spalte + 1][s.my.toInt()] - raster.grenzen[spalte][s.my.toInt()]
            when {
                s.b < 0.05 * pitch && s.h < 0.05 * pitch -> loeschen(innen, s)
                // Schreiblinien der Zeilen, Rand der Sonntage
                s.h < 0.16 * pitch + 0.06 * s.b && s.b > 0.75 * pitch -> if (s.b > 0.7 * breit) { linien += s; loeschen(innen, s) } else if (s.pixel.size < 0.5 * s.b * s.h || s.b > 0.4 * breit || s.h < 0.12 * pitch) loeschen(innen, s) else schrift += s
                s.h > 1.5 * pitch && s.b < 0.8 * pitch && gerade(s, w) -> { pfeile += s; loeschen(innen, s) }
                s.b > 0.6 * breit && s.b < 1.05 * breit && s.h > 0.8 * pitch && kasten(s, w) -> { kaesten += s; loeschen(innen, s) }
                // Zeichnungen
                s.h > 1.9 * pitch || s.b > 4 * pitch || (s.h > 1.3 * pitch && s.b > 1.3 * pitch) -> loeschen(innen, s)
                else -> schrift += s
            }
        }
        // Rahmen, die in einzelne Striche zerfallen: zwei kräftige Linien untereinander, die es nur in dieser Spalte gibt
        // (die Linien des Vordrucks gehen durch alle Spalten)
        val kraeftig = linien.filter { a ->
            a.pixel.size / a.b.toDouble() > 0.05 * pitch && raster.tag(a.mx, a.my) < 31.2 &&
                linien.none { b -> b !== a && raster.spalte(b.mx, b.my) != raster.spalte(a.mx, a.my) && abs(raster.tag(b.mx, b.my) - raster.tag(a.mx, a.my)) < 0.3 }
        }.sortedBy { it.my }
        for ((i, a) in kraeftig.withIndex()) {
            val sp = raster.spalte(a.mx, a.my)
            val b = kraeftig.drop(i + 1).firstOrNull { raster.spalte(it.mx, it.my) == sp } ?: continue
            if (b.my - a.my in 1.5 * pitch..14 * pitch) kaesten += Strich(min(a.x0, b.x0), a.my.toInt(), max(a.x1, b.x1), b.my.toInt(), IntArray(0))
        }
        weiter()
        val bild = Pixelbild(w, h, IntArray(w * h) { val g = strecken(innen[it]); (0xff shl 24) or (g shl 16) or (g shl 8) or g })
        val roh = Pixelbild(w, h, IntArray(w * h) { val g = strecken(grau[it]); (0xff shl 24) or (g shl 16) or (g shl 8) or g })
        val zuege = zuege(bild, roh, w, h, schrift, pitch, raster)
        return deuten(zuege, pfeile, kaesten, raster, pitch)
    }

    private fun strecken(g: Int) = ((g - 60) * 255 / 150).coerceIn(0, 255)

    private fun loeschen(g: IntArray, s: Strich) = s.pixel.forEach { g[it] = 255 }

    /** Ein Pfeilschaft: in der Mitte schmal, ohne Ausfransen. */
    private fun gerade(s: Strich, w: Int): Boolean {
        val mitte = (s.y0 + s.h / 5)..(s.y1 - s.h / 5)
        val von = HashMap<Int, Int>()
        val bis = HashMap<Int, Int>()
        for (p in s.pixel) {
            val y = p / w
            if (y !in mitte) continue
            val x = p % w
            von[y] = min(von[y] ?: x, x)
            bis[y] = max(bis[y] ?: x, x)
        }
        val breiten = von.map { (y, a) -> bis.getValue(y) - a + 1 }.sorted()
        if (breiten.isEmpty() || breiten[breiten.size * 9 / 10] > 0.12 * s.h) return false
        // Unten (oder oben) die Spitze: deutlich breiter als der Schaft
        val spitze = 2.5 * breiten[breiten.size / 2]
        return s.pixel.groupBy { it / w }.any { (y, p) -> y !in mitte && p.maxOf { it % w } - p.minOf { it % w } + 1 > spitze }
    }

    /** Ein gemalter Rahmen: oben und unten eine durchgehende Linie, innen leer. */
    private fun kasten(s: Strich, w: Int): Boolean {
        if (s.pixel.size > 0.3 * s.b * s.h) return false
        fun anteil(y: IntRange) = s.pixel.filter { it / w in y }.map { it % w }.distinct().size.toDouble() / s.b
        val rand = (0.3 * s.h).roundToInt()
        return anteil(s.y0..s.y0 + rand) > 0.8 && anteil(s.y1 - rand..s.y1) > 0.8
    }

    private fun striche(g: IntArray, w: Int, h: Int, pitch: Double): List<Strich> {
        val tinte = 178
        val marke = BooleanArray(w * h)
        val ergebnis = mutableListOf<Strich>()
        var stapel = IntArray(4096)
        for (start in g.indices) {
            if (marke[start] || g[start] >= tinte) continue
            var oben = 0
            val pixel = ArrayList<Int>()
            stapel[oben++] = start
            marke[start] = true
            var x0 = w; var x1 = 0; var y0 = h; var y1 = 0
            while (oben > 0) {
                val i = stapel[--oben]
                pixel += i
                val x = i % w
                val y = i / w
                x0 = min(x0, x); x1 = max(x1, x); y0 = min(y0, y); y1 = max(y1, y)
                for (dy in -1..1) for (dx in -1..1) {
                    val xx = x + dx
                    val yy = y + dy
                    if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue
                    val j = yy * w + xx
                    if (!marke[j] && g[j] < tinte) {
                        marke[j] = true
                        if (oben == stapel.size) stapel = stapel.copyOf(oben * 2)
                        stapel[oben++] = j
                    }
                }
            }
            // Krümel vom Papiermuster gleich weg
            if (pixel.size < 0.002 * pitch * pitch) pixel.forEach { g[it] = 255 }
            else ergebnis += Strich(x0, y0, x1, y1, pixel.toIntArray())
        }
        return ergebnis
    }

    // ---------------- Schriftzüge ----------------

    private fun zuege(bild: Pixelbild, roh: Pixelbild, w: Int, h: Int, schrift: List<Strich>, pitch: Double, raster: Raster): List<Zug> {
        val felder = flaechen(bild, raster.grenzen.first().min(), 0, w, h)
        val fertig = mutableListOf<Zug>()
        val belegt = HashSet<Strich>()

        // Schräg Geschriebenes: so lesen, wie es steht
        for (f in felder) {
            if (abs(f.winkel) < 0.3 || f.breite < 1.3 * f.hoehe || f.breite < 1.2 * pitch) continue
            val z = bild.zeile(f)
            val (t, s) = netz.lesen(z.px, z.breite, z.hoehe)
            if (s < 0.5f || t.count(Char::isLetter) < 3) continue
            val dx = abs(f.breite * kotlin.math.cos(f.winkel)) / 2
            val dy = abs(f.breite * kotlin.math.sin(f.winkel)) / 2
            fertig += Zug(t, s, f.x - dx, f.y - dy, f.x + dx, f.y + dy)
            belegt += schrift.filter { s2 ->
                val c = kotlin.math.cos(f.winkel); val sn = kotlin.math.sin(f.winkel)
                val u = (s2.mx - f.x) * c + (s2.my - f.y) * sn
                val v = -(s2.mx - f.x) * sn + (s2.my - f.y) * c
                abs(u) < f.breite / 2 && abs(v) < f.hoehe / 2
            }
        }

        val offen = ArrayDeque(gruppen(schrift.filter { it !in belegt }, pitch, raster))
        while (offen.isNotEmpty()) {
            val gruppe = offen.removeFirst()
            weiter()
            val x0 = gruppe.minOf { it.x0 }.toDouble()
            val x1 = gruppe.maxOf { it.x1 }.toDouble()
            val y0 = gruppe.minOf { it.y0 }.toDouble()
            val y1 = gruppe.maxOf { it.y1 }.toDouble()
            // Nur, wo das Netz auch Schrift sieht (sonst sind es Zeichnungen)
            if (felder.none { it.x + it.breite / 2 > x0 && it.x - it.breite / 2 < x1 && abs(it.y - (y0 + y1) / 2) < (it.hoehe + y1 - y0) / 2 * 0.7 }) continue
            val (t, s) = lesen(bild, roh, gruppe, pitch, raster, w)
            if (t.isBlank() || s < (if (ZEITRAUM.containsMatchIn(t)) 0.45f else 0.55f)) continue
            // „14:30 Flöte | 15:30 Schwimmen“: zwei Termine nebeneinander, an der Spaltenlinie trennen
            if (ZWEI_ZEITEN.containsMatchIn(t)) {
                val teile = gruppe.groupBy { raster.spalte(it.mx, it.my) }.values
                if (teile.size > 1) {
                    offen += teile
                    continue
                }
            }
            // Welche Zeile: nach den großen Zeichen, auf die Mitte des Schriftzugs umgerechnet
            val hoch = gruppe.maxOf { it.h }
            val grosse = gruppe.filter { it.h > 0.6 * hoch }
            val tag = grosse.sumOf { raster.tag(it.mx, it.my) } / grosse.size
            fertig += Zug(t, s, x0, y0, x1, y1, raster.y(tag, (x0 + x1) / 2))
        }
        return fertig
    }

    /** Striche, die nebeneinander stehen, zu Schriftzügen verbinden. */
    private fun gruppen(alle: List<Strich>, pitch: Double, raster: Raster): List<List<Strich>> {
        // Punkte und Krümel erst am Schluss dem nächsten Zeichen geben
        val (gross, klein) = alle.partition { max(it.b, it.h) > 0.14 * pitch }
        val rechts = HashMap<Strich, Strich>()
        val links = HashMap<Strich, Strich>()
        fun kosten(a: Strich, b: Strich): Double {
            val luecke = max(0, b.x0 - a.x1)
            // Höhe im geraden Blatt vergleichen (Zeilen laufen auf dem Foto schräg)
            val dy = abs(raster.tag(a.mx, a.my) - raster.tag(b.mx, b.my)) * pitch
            if (b.mx <= a.mx || luecke > 0.95 * pitch || dy > 0.62 * pitch) return 1e9
            if (b.x0 < a.x1 - 0.6 * min(a.b, b.b) && dy > 0.35 * pitch) return 1e9 // steht darunter, nicht daneben
            return luecke + 1.6 * dy
        }
        for (a in gross) {
            gross.minByOrNull { if (it === a) 1e9 else kosten(a, it) }?.takeIf { kosten(a, it) < 1e8 && it !== a }?.let { rechts[a] = it }
            gross.minByOrNull { if (it === a) 1e9 else kosten(it, a) }?.takeIf { kosten(it, a) < 1e8 && it !== a }?.let { links[a] = it }
        }
        val gruppe = HashMap<Strich, MutableList<Strich>>()
        gross.forEach { gruppe[it] = mutableListOf(it) }
        fun verbinden(a: Strich, b: Strich) {
            val ga = gruppe.getValue(a)
            val gb = gruppe.getValue(b)
            if (ga === gb) return
            ga += gb
            gb.forEach { gruppe[it] = ga }
        }
        for (a in gross) rechts[a]?.let { b -> if (links[b] === a) verbinden(a, b) }
        // Zeichen, die sich überlappen (T über R, i-Punkte), gehören auch zusammen
        for (a in gross) for (b in gross) {
            if (a === b || a.x0 > b.x1 || b.x0 > a.x1) continue
            val oben = max(a.y0, b.y0)
            val unten = min(a.y1, b.y1)
            if (unten - oben > 0.4 * min(a.h, b.h) && a.h < 1.2 * pitch && b.h < 1.2 * pitch) verbinden(a, b)
        }
        // Stücke derselben Zeile, die an einer Spaltenlinie auseinandergefallen sind
        fun zeile(g: List<Strich>) = g.sumOf { raster.tag(it.mx, it.my) } / g.size
        for (a in gross) for (b in gross) {
            val ga = gruppe.getValue(a)
            val gb = gruppe.getValue(b)
            if (ga === gb || a.mx > b.mx || b.x0 - a.x1 > 0.6 * pitch) continue
            val luecke = gb.minOf { it.x0 } - ga.maxOf { it.x1 }
            if (luecke > -0.3 * pitch && luecke < 0.6 * pitch && abs(zeile(ga) - zeile(gb)) < 0.35) verbinden(a, b)
        }
        for (k in klein) {
            fun weg(s: Strich) = max(0, max(s.x0 - k.x1, k.x0 - s.x1)) + max(0, max(s.y0 - k.y1, k.y0 - s.y1))
            gross.minByOrNull { weg(it) }?.takeIf { weg(it) < 0.3 * pitch }?.let { gruppe.getValue(it) += k }
        }
        return gross.map { gruppe.getValue(it) }.distinctBy { System.identityHashCode(it) }
    }

    /** Einen Schriftzug lesen. Hochgestellte Minuten werden vorher auf die Zeile gesetzt und vergrößert. */
    private fun lesen(bild: Pixelbild, roh: Pixelbild, gruppe: List<Strich>, pitch: Double, raster: Raster, w: Int): Pair<String, Float> {
        val gross = gruppe.filter { max(it.b, it.h) > 0.14 * pitch }.sortedBy { it.x0 }
        val x0 = gruppe.minOf { it.x0 }
        val x1 = gruppe.maxOf { it.x1 }
        // Lage auf der geraden Zeile
        val tagMitte = raster.tag((x0 + x1) / 2.0, gross.sumOf { it.my } / gross.size)
        fun gerade(x: Double) = raster.y(tagMitte, x)
        val steigung = (gerade(x1.toDouble()) - gerade(x0.toDouble())) / max(1, x1 - x0)

        val ueberLinie = raster.spalte(x0.toDouble(), gross[0].my) != raster.spalte(x1.toDouble(), gross.last().my)

        fun ganz(): Pair<String, Float> {
            val o = gruppe.minOf { it.y0 - gerade(it.mx) }
            val u = gruppe.maxOf { it.y1 - gerade(it.mx) }
            val hoch = (u - o) * 1.25 + 4
            val mitte = (x0 + x1) / 2.0
            val z = bild.zeile(Flaeche(mitte, gerade(mitte) + (o + u) / 2, x1 - x0 + hoch * 0.6, hoch, kotlin.math.atan(steigung)))
            val sauber = netz.lesen(z.px, z.breite, z.hoehe)
            // Geht die Schrift über eine Spaltenlinie, fehlt im geputzten Bild ein Stück: das bessere nehmen
            if (!ueberLinie) return sauber
            val r = roh.zeile(Flaeche(mitte, gerade(mitte) + (o + u) / 2, x1 - x0 + hoch * 0.6, hoch, kotlin.math.atan(steigung)))
            val mitLinie = netz.lesen(r.px, r.breite, r.hoehe)
            return if (mitLinie.second > sauber.second) mitLinie else sauber
        }

        // Hochgestellt: endet deutlich höher als die große Ziffer davor
        val hoch = gross.map { it.h }.sorted().let { it[it.size * 3 / 4] }.toDouble()
        fun strich(s: Strich) = s.h < 0.6 * s.b && s.h < 0.25 * pitch
        val oben = HashSet<Strich>()
        var vorher: Strich? = null
        for (s in gross) {
            val v = vorher
            if (strich(s)) vorher = null
            else if (v != null && s.h < 0.95 * hoch && s.y1 - gerade(s.mx) < v.y1 - gerade(v.mx) - 0.28 * v.h && s.my - gerade(s.mx) < v.my - gerade(v.mx)) oben += s
            else vorher = s
        }
        // Wo auf der Zeile: ohne die Hochgestellten gerechnet
        val normal = ganz()
        if (oben.isEmpty()) return normal
        // Abschnitte: große Zeichen, Minuten, große Zeichen …
        val teile = mutableListOf<Pair<Boolean, MutableList<Strich>>>()
        for (s in gross) if (teile.isNotEmpty() && teile.last().first == (s in oben)) teile.last().second += s else teile += (s in oben) to mutableListOf(s)
        // Kleiner Pfeil hinter der Uhrzeit („geht am nächsten Tag weiter“)
        if (teile.size > 1) teile.last().let { (m, t) -> if (!m && t.size == 1 && t[0].b < 0.65 * pitch && !strich(t[0])) teile.removeAt(teile.lastIndex) }
        val text = StringBuilder()
        var sicher = 0f
        var zahl = 0
        for ((nr, teil) in teile.withIndex()) {
            // Hochgestelltes nur hinter einer Zahl, sonst ist es Schrift: den Rest am Stück lesen
            val minuten = teil.first && Regex("(?<!\\d)\\d{1,2}$").containsMatchIn(text)
            if (teil.first && !minuten && ':' !in text) return normal
            val rest = !minuten && nr > 0 && (teil.first || !strich(teil.second.first()))
            val stuecke = if (rest) teile.drop(nr).flatMap { it.second } else teil.second
            val folgt = !rest && nr + 1 < teile.size
            val a = stuecke.minOf { it.x0 }
            val b = stuecke.maxOf { it.x1 }
            val o = stuecke.minOf { it.y0 - gerade(it.mx) }
            val u = stuecke.maxOf { it.y1 - gerade(it.mx) }
            val hh = (u - o) * 1.3 + 3
            // Nur diese Striche auf leeres Papier legen, damit nichts von nebenan hineinragt
            val rand = 6
            val bb = b - a + 1 + 2 * rand
            val yy0 = stuecke.minOf { it.y0 } - rand
            val hhh = stuecke.maxOf { it.y1 } - yy0 + 1 + rand
            val papier = IntArray(bb * hhh) { -1 }
            val eigene = stuecke + if (minuten) emptyList() else gruppe.filter { it !in gross && it.mx > a && it.mx < b }
            for (s in eigene) for (p in s.pixel) for (dy in -1..1) for (dx in -1..1) {
                val x = p % w + dx - a + rand
                val y = p / w + dy - yy0
                if (x in 0 until bb && y in 0 until hhh) papier[y * bb + x] = bild.px[min(bild.px.size - 1, max(0, p + dy * w + dx))]
            }
            val mx = (a + b) / 2.0
            val z = Pixelbild(bb, hhh, papier).zeile(Flaeche(mx - a + rand, gerade(mx) + (o + u) / 2 - yy0, (b - a) + hh * 0.7, hh, kotlin.math.atan(steigung)))
            var (t, s) = netz.lesen(z.px, z.breite, z.hoehe)
            if (rest && ueberLinie) {
                val r = roh.zeile(Flaeche(mx, gerade(mx) + (o + u) / 2, (b - a) + hh * 0.7, hh, kotlin.math.atan(steigung)))
                netz.lesen(r.px, r.breite, r.hoehe).let { if (it.second > s) { t = it.first; s = it.second } }
            }
            if (minuten) {
                val m = minuten(t, stuecke.sumOf { loecher(it, w) })
                text.append(":").append(m).append(' ')
            } else {
                val strich = strich(stuecke.first())
                if (strich) text.append("-")
                val rein = if (strich) t.dropWhile { !it.isLetterOrDigit() } else t
                text.append(if (folgt) stunden(rein) else rein.trimEnd('.', ' ', ','))
            }
            // Hochgestelltes ist winzig und oft unsicher, zählen soll das Große
            if (!minuten) {
                sicher += s
                zahl++
            }
            if (rest) break
        }
        val zusammen = text.toString().trim()
        return if (Regex("\\d{1,2}:\\d{2}").containsMatchIn(zusammen)) zusammen to sicher / zahl else normal
    }

    /** Vor den Minuten steht eine Stunde: typische Lesefehler am Ende ausbessern („N6“ ist 16, „NO“ ist 10). */
    private fun stunden(t: String): String {
        val s = t.trimEnd('.', ' ', ',')
        val ende = s.takeLastWhile { it.isLetterOrDigit() }
        // Nur, wenn da wirklich bloß eine Stunde steht („16“, „- 16“, „ab 16“), nicht das Ende eines Worts
        if (ende.length > 2 || s.dropLast(ende.length).filter { it.isLetterOrDigit() }.lowercase() !in setOf("", "ab", "um", "von", "bis")) return s
        val z = ende.map { c ->
            when (c) {
                'N', 'n', 'l', 'I', 'i', 'A', 'M', '/' -> '1'
                'O', 'o', 'Q', 'D' -> '0'
                'g', 'q' -> '9'
                'B' -> '8'
                'S', 's' -> '5'
                'b', 'G' -> '6'
                'z', 'Z' -> '2'
                else -> c
            }
        }.joinToString("")
        return if (z.toIntOrNull() in 0..24) s.dropLast(ende.length) + z else s
    }

    /** Hochgestellte Minuten: 00, 15, 30 oder 45. Zwei Nullen verwechselt das Netz gern, dafür zählen die [loecher]. */
    private fun minuten(t: String, loecher: Int): String {
        val z = t.map { c ->
            when (c) {
                'O', 'o', 'Q', 'D', 'a', 'c', 'C', 'e', 'G' -> '0'
                'S', 's' -> '5'
                'B', 'z', 'Z' -> '3'
                else -> c
            }
        }.filter { it.isDigit() }.joinToString("")
        return when {
            z.length == 2 && z != "00" && z.toInt() % 5 == 0 && z.toInt() < 60 -> z
            loecher >= 2 -> "00"
            z.startsWith("3") -> "30"
            z.startsWith("4") -> "45"
            z == "5" -> "15"
            else -> "00"
        }
    }

    /** Wie viele geschlossene Kringel ein Strich hat (0: einer, 8 und 00: zwei). */
    private fun loecher(s: Strich, w: Int): Int {
        val b = s.b + 2
        val h = s.h + 2
        val voll = BooleanArray(b * h)
        s.pixel.forEach { voll[(it / w - s.y0 + 1) * b + it % w - s.x0 + 1] = true }
        var zahl = -1 // das Äußere zählt nicht
        val stapel = ArrayDeque<Int>()
        for (i in voll.indices) {
            if (voll[i]) continue
            var groesse = 0
            stapel += i
            voll[i] = true
            while (stapel.isNotEmpty()) {
                val p = stapel.removeLast()
                groesse++
                val x = p % b
                val y = p / b
                if (x > 0 && !voll[p - 1]) { voll[p - 1] = true; stapel += p - 1 }
                if (x < b - 1 && !voll[p + 1]) { voll[p + 1] = true; stapel += p + 1 }
                if (y > 0 && !voll[p - b]) { voll[p - b] = true; stapel += p - b }
                if (y < h - 1 && !voll[p + b]) { voll[p + b] = true; stapel += p + b }
            }
            if (groesse >= 3) zahl++
        }
        return zahl
    }

    // ---------------- Deuten ----------------

    private val zeitBereich = Regex("(?<!\\d)(\\d{1,2})(?:[:.](\\d{2}))? ?(?:Uhr)? ?- ?(\\d{1,2})(?:[:.](\\d{2}))?(?!\\d) ?(?:Uhr|h\\b)?", RegexOption.IGNORE_CASE)
    private val zeitBis = Regex("^[^\\p{L}\\d]*(?:-|bis) ?(\\d{1,2})(?:[:.](\\d{2}))?(?!\\d) ?(?:Uhr|h\\b)?", RegexOption.IGNORE_CASE)
    private val zeitVon = Regex("(?<!\\d)(?:(?:ab|um|von) ?)?(\\d{1,2})[:.](\\d{2})(?!\\d) ?(?:Uhr|h\\b)?|(?:(?:ab|um|von) ?)(\\d{1,2})(?!\\d) ?(?:Uhr|h\\b)?|(?<!\\d)(\\d{1,2}) ?(?:Uhr|h\\b)|^(\\d{1,2})[.]?$", RegexOption.IGNORE_CASE)

    private fun zeit(h: String, m: String): LocalTime? {
        val hh = h.toIntOrNull() ?: return null
        val mm = m.ifEmpty { "0" }.toIntOrNull() ?: return null
        return if (hh in 0..24 && mm in 0..59) LocalTime.of(hh % 24, mm) else null
    }

    private fun deuten(zuege: List<Zug>, pfeile: List<Strich>, kaesten: List<Strich>, raster: Raster, pitch: Double): List<Eintrag> {
        val letzte = raster.namen.size - 1
        val ergebnis = mutableListOf<Eintrag>()
        val verbraucht = HashSet<Zug>()
        // Lange Pfeile: der Titel steht schräg oder quer daneben und gilt auch für den Pfeil der Nachbarspalte
        for (p in pfeile) {
            val sp = raster.spalte(p.mx, p.my).coerceIn(0, letzte)
            val von = (raster.tag(p.mx, p.y0.toDouble()) + 0.35).roundToInt().coerceIn(1, 31)
            val bis = (raster.tag(p.mx, p.y1.toDouble()) - 0.25).roundToInt().coerceIn(von, 31)
            if (bis == von) continue
            val daneben = zuege.filter { z ->
                z.text.count(Char::isLetter) >= 3 && !MIT_ZEIT.containsMatchIn(z.text) && z.my > p.y0 - 1.6 * pitch && z.my < p.y1 + 0.7 * pitch &&
                    (raster.spalte(z.x0, z.my) == sp || raster.spalte(z.x1, z.my) == sp || raster.spalte(z.mx, z.my) == sp)
            }
            // Steht der Titel über dem Pfeil, beginnt der Termin dort
            val ueber = daneben.filter { it.my < p.y0 + 0.4 * pitch && raster.spalte(it.mx, it.my) == sp }.maxByOrNull { it.my }
            val titel = ueber ?: daneben.minByOrNull { abs(it.mx - p.mx) }
            val ab = ueber?.let { min(von, raster.tag(it.mx, it.my).roundToInt()).coerceAtLeast(1) } ?: von
            titel?.let { verbraucht += it }
            val t = titel?.let { Fototext.sauber(it.text) }.orEmpty()
            ergebnis += Eintrag(ab, listOf(sp), null, null, t, false, t.ifEmpty { "Pfeil ohne Text" }, bis, (titel?.sicher ?: 1f) < LESBAR)
        }
        // Kästen: was drinsteht, gilt für alle Tage im Kasten
        for (k in kaesten) {
            val sp = raster.spalte(k.mx, k.my).coerceIn(0, letzte)
            val von = (raster.tag(k.mx, k.y0.toDouble()) + 0.65).roundToInt().coerceIn(1, 31)
            val bis = (raster.tag(k.mx, k.y1.toDouble()) - 0.4).roundToInt().coerceIn(von, 31)
            val drin = zuege.filter { it !in verbraucht && it.mx > k.x0 && it.mx < k.x1 && it.my > k.y0 && it.my < k.y1 }
            if (bis == von || drin.isEmpty() || drin.any { it.text.count(Char::isDigit) >= 3 }) continue
            verbraucht += drin
            val t = Fototext.sauber(drin.sortedBy { it.my }.joinToString(" ") { it.text }.replace("- ", ""))
            ergebnis += Eintrag(von, listOf(sp), null, null, t, false, t, bis, drin.any { it.sicher < LESBAR })
        }
        for (z in zuege.sortedWith(compareBy({ raster.tag(it.mx, it.my).roundToInt() }, { it.x0 }))) {
            if (z in verbraucht) continue
            val tag = raster.tag(z.mx, z.my).roundToInt()
            if (tag !in 1..31) continue
            // Reicht ein Schriftzug deutlich in die nächste Spalte, gilt er für beide
            val spalten = (0..letzte).filter { i ->
                val y = z.my.toInt()
                val a = raster.grenzen[i][y].toDouble()
                val b = raster.grenzen[i + 1][y].toDouble()
                val drin = min(b, z.x1) - max(a, z.x0)
                drin > 0.5 * (z.x1 - z.x0) || (drin > 0.15 * (b - a) && drin > 0.15 * (z.x1 - z.x0))
            }
            if (spalten.isEmpty()) continue
            ergebnis += eintrag(Fototext.sauber(z.text), tag, spalten, z.sicher < LESBAR)
        }
        return ergebnis
    }

    internal fun eintrag(gelesen: String, tag: Int, spalten: List<Int>, wacklig: Boolean = false): Eintrag {
        // Kleine Minuten, die am Stück gelesen wurden: „12∞“ ist 12:00, „7%0“ ist 7:30
        val text = gelesen.dropWhile { !it.isLetterOrDigit() && it != '-' && it != '"' && it != '„' }
            .replace(Regex("^(\\d{1,2}) (00|15|30|45)(?= |$)"), "$1:$2").replace(Regex("(?<!\\d)(\\d{1,2}) ?[.:]?(?:∞|[o°º]{1,2}|%)(?!\\d)"), "$1:00 ").replace(Regex("(?<!\\d)(\\d{1,2}) ?(?:%0|3°|3o|³⁰)"), "$1:30 ")
            .replace(Regex("(?<![\\p{L}\\d])[IlT7]([0-9Ss])[:.](\\d{2})(?!\\d)")) { m -> "1" + m.groupValues[1].replace(Regex("[Ss]"), "5") + ":" + m.groupValues[2] }
            .replace(Regex("(?<!\\d)([01]?\\d|2[0-3])(00|15|30|45)(?= ?(?:Uhr|-|$))"), "$1:$2").trim()
        fun rest(r: IntRange) = text.removeRange(r).replace(Regex("\\s+"), " ").trim(' ', '-', ',', ':', '.', '/', '|', '\'', '"')
        zeitBis.find(text)?.let { m ->
            zeit(m.groupValues[1], m.groupValues[2])?.let { return Eintrag(tag, spalten, null, it, rest(m.range), true, text, wacklig = wacklig) }
        }
        zeitBereich.find(text)?.let { m ->
            val g = m.groupValues
            val a = zeit(g[1], g[2])
            val b = zeit(g[3], g[4])
            if (a != null && b != null) return Eintrag(tag, spalten, a, b, rest(m.range), false, text, wacklig = wacklig)
        }
        zeitVon.find(text)?.let { m ->
            val g = m.groupValues
            val a = if (g[1].isNotEmpty()) zeit(g[1], g[2]) else zeit(g[3].ifEmpty { g[4].ifEmpty { g[5] } }, "")
            if (a != null) return Eintrag(tag, spalten, a, null, rest(m.range), false, text, wacklig = wacklig)
        }
        return Eintrag(tag, spalten, null, null, text.trim(' ', '-', ',', ':', '.', '|'), false, text, wacklig = wacklig || text.count(Char::isLetter) < 3)
    }

    /** Zusammengehöriges verbinden: über Nacht, Uhrzeit und Titel im selben Feld. */
    internal fun funde(eintraege: List<Eintrag>, monat: YearMonth, namen: List<String>): List<Fototext.Fund> {
        val offen = eintraege.filter { it.tag <= monat.lengthOfMonth() && (it.von != null || it.bis != null || it.bisTag > it.tag || it.titel.count(Char::isLetterOrDigit) >= 3) }.toMutableList()
        val fertig = mutableListOf<Eintrag>()
        // „16:00“, am nächsten Tag „-10:00“
        for (e in offen.filter { it.nurBis }) {
            val a = offen.firstOrNull { !it.nurBis && it.tag == e.tag - 1 && it.spalten == e.spalten && it.von != null && it.bis == null }
                ?: offen.firstOrNull { !it.nurBis && it.tag == e.tag && it.spalten == e.spalten && it.von != null && it.bis == null }
                ?: continue
            offen -= a
            offen -= e
            fertig += Eintrag(a.tag, a.spalten, a.von, e.bis, listOf(a.titel, e.titel).filter { it.isNotEmpty() }.joinToString(" "), false, a.quelle + " " + e.quelle, e.tag, a.wacklig || e.wacklig)
        }
        fertig += offen
        // Uhrzeit und Titel untereinander im selben Feld
        for (e in fertig.filter { it.titel.isEmpty() && it.bisTag == it.tag }) {
            val selbes = fertig.filter { it !== e && it.tag == e.tag && it.spalten == e.spalten }
            val t = selbes.singleOrNull()?.takeIf { it.von == null && it.bis == null && it.titel.isNotEmpty() && it.bisTag == it.tag } ?: continue
            fertig -= t
            fertig[fertig.indexOf(e)] = Eintrag(e.tag, e.spalten, e.von, e.bis, t.titel, e.nurBis, e.quelle + " " + t.quelle, wacklig = t.wacklig)
        }
        // Zweite Zeile eines Titels („Kindergeburtstag / bei Lukas“): klein geschrieben, im selben Feld
        for (t in fertig.filter { it.von == null && it.bis == null && it.bisTag == it.tag && it.titel.firstOrNull()?.isLowerCase() == true }) {
            val e = fertig.filter { it !== t && it.tag == t.tag && it.spalten == t.spalten && it.titel.isNotEmpty() }.singleOrNull() ?: continue
            fertig -= t
            fertig[fertig.indexOf(e)] = Eintrag(e.tag, e.spalten, e.von, e.bis, e.titel + " " + t.titel, e.nurBis, e.quelle + " " + t.quelle, e.bisTag, e.wacklig || t.wacklig)
        }
        // Gleicher Pfeil bei mehreren Personen: ein Termin für alle
        val zusammen = fertig.groupBy { if (it.bisTag > it.tag && it.von == null && it.titel.isNotEmpty()) listOf(it.tag, it.bisTag, it.titel) else it }
            .values.map { g -> if (g.size == 1) g[0] else g[0].let { Eintrag(it.tag, g.flatMap { e -> e.spalten }.distinct().sorted(), null, null, it.titel, false, it.quelle, it.bisTag, it.wacklig) } }
        return zusammen.sortedWith(compareBy({ it.tag }, { it.spalten.first() }, { it.von })).map { e ->
            val beginn = monat.atDay(e.tag)
            val ende = if (e.bisTag > monat.lengthOfMonth() && e.von == null) monat.atEndOfMonth() else beginn.plusDays((e.bisTag - e.tag).toLong())
            Fototext.Fund(
                titel = e.titel.ifEmpty { "Termin" }.take(120),
                beginn = beginn,
                ende = ende,
                // „-10:00“ ohne Anfang: als Uhrzeit zeigen, damit nichts verloren geht
                von = e.von ?: e.bis,
                bis = if (e.von == null) null else e.bis?.takeIf { ende.isAfter(beginn) || it.isAfter(e.von) },
                quelle = e.quelle,
                ohneTitel = e.titel.isEmpty() || e.wacklig,
                spalten = e.spalten.map { namen[it].ifEmpty { "Spalte ${it + 1}" } },
            )
        }
    }
}
