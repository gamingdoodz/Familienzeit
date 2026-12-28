package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Feiertage
import de.gamingdoodz.familienzeit.ui.gruss.Anlass
import de.gamingdoodz.familienzeit.ui.gruss.Design
import de.gamingdoodz.familienzeit.ui.gruss.Einladungsart
import de.gamingdoodz.familienzeit.ui.gruss.Gif
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import kotlin.math.abs
import kotlin.random.Random

/** Grußkarten: Reihenfolge der Anlässe und der eigene GIF-Schreiber. */
class GrusskartenTest {
    private fun naechster(a: Anlass, heute: String) = a.naechster(LocalDate.parse(heute), Feiertage::ostern)
    private fun sortiert(heute: String) = Anlass.sortiert(LocalDate.parse(heute), Feiertage::ostern)

    @Test fun festeKommenRechtzeitigNachVorn() {
        assertEquals(listOf(Anlass.WEIHNACHTEN, Anlass.NEUJAHR), sortiert("2026-12-24").take(2))
        assertEquals(Anlass.WEIHNACHTEN, sortiert("2026-12-26").first())
        assertEquals(Anlass.NEUJAHR, sortiert("2026-12-27").first())
        assertEquals(Anlass.NEUJAHR, sortiert("2027-01-05").first())
        assertEquals(Anlass.OSTERN, sortiert("2027-03-20").first())
        assertEquals(Anlass.MUTTERTAG, sortiert("2027-05-07").first { it == Anlass.MUTTERTAG || it == Anlass.HALLOWEEN })
        // Im Hochsommer steht kein Fest an: Geburtstag zuerst
        assertEquals(Anlass.GEBURTSTAG, sortiert("2027-07-10").first())
        assertEquals(Anlass.entries.toSet(), sortiert("2027-07-10").toSet())
    }

    @Test fun beweglicheTage() {
        assertEquals(LocalDate.of(2027, 3, 28), naechster(Anlass.OSTERN, "2027-01-01"))
        assertEquals(LocalDate.of(2027, 5, 9), naechster(Anlass.MUTTERTAG, "2027-01-01"))
        assertEquals(LocalDate.of(2027, 5, 6), naechster(Anlass.VATERTAG, "2027-01-01"))
        assertEquals(LocalDate.of(2026, 11, 29), naechster(Anlass.ADVENT, "2026-12-10"))
        assertEquals(LocalDate.of(2027, 11, 28), naechster(Anlass.ADVENT, "2026-12-24"))
        assertEquals(LocalDate.of(2023, 12, 3), naechster(Anlass.ADVENT, "2023-11-01")) // 4. Advent = Heiligabend
    }

    @Test fun jedesDesignWirdGebraucht() {
        assertEquals(Design.entries.filter { !it.mitFoto }.toSet(), (Anlass.entries.flatMap { it.designs } + Einladungsart.entries.flatMap { it.designs }).toSet())
        Anlass.entries.forEach { a -> assertTrue(a.name, a.designs.size >= 5 && a.designs.toSet().size == a.designs.size && a.designs.containsAll(listOf(Design.GOLD, Design.SCHLICHT)) && a.texte.isNotEmpty() && a.texte.all { it.length <= 200 }) }
    }

    /** Erinnert wird nur an die großen Feste und nur genau am Tag. */
    @Test fun hinweisNurAmFesttag() {
        fun fest(tag: String) = Anlass.festAm(LocalDate.parse(tag), Feiertage::ostern)
        assertEquals(Anlass.WEIHNACHTEN, fest("2026-12-24"))
        assertEquals(null, fest("2026-12-25"))
        assertEquals(Anlass.NEUJAHR, fest("2026-12-31"))
        assertEquals(null, fest("2027-01-01"))
        assertEquals(Anlass.VALENTINSTAG, fest("2027-02-14"))
        assertEquals(Anlass.OSTERN, fest("2027-03-28"))
        assertEquals(Anlass.VATERTAG, fest("2027-05-06"))
        assertEquals(Anlass.MUTTERTAG, fest("2027-05-09"))
        assertEquals(null, fest("2026-10-31")) // Halloween: Karte ja, Hinweis nein
        // Höchstens einer pro Fest, übers ganze Jahr
        val tage = (0L..364L).mapNotNull { Anlass.festAm(LocalDate.of(2027, 1, 1).plusDays(it), Feiertage::ostern) }
        assertEquals(Anlass.ERINNERT.toSet(), tage.toSet())
        assertEquals(Anlass.ERINNERT.size, tage.size)
    }

    /** Was geschrieben wird, kommt beim Lesen wieder heraus, auch über das volle Wörterbuch hinaus und bei wenig Änderung. */
    @Test fun gifHinUndZurueck() {
        val b = 211
        val h = 173
        val zufall = Random(1)
        val bunt = IntArray(b * h) { zufall.nextInt(8) * 36 shl 16 or (zufall.nextInt(8) * 36 shl 8) or (zufall.nextInt(3) * 127) }
        val flaeche = IntArray(b * h) { 0x336699 }
        val punkt = flaeche.copyOf().also { it[b * 40 + 17] = 0xFFFFFF; it[b * 90 + 120] = 0xCC2222 }
        val bilder = listOf(flaeche, punkt, punkt, flaeche, bunt, punkt)
        val aus = ByteArrayOutputStream()
        val gif = Gif(aus, b, h, Gif.palette(bilder), 8)
        bilder.forEach(gif::bild)
        gif.fertig()
        val gelesen = Leser(aus.toByteArray()).bilder()
        assertEquals(bilder.size, gelesen.size)
        // Unbewegtes bleibt über alle Bilder genau gleich
        assertArrayEquals(gelesen[0], gelesen[3])
        assertArrayEquals(gelesen[1], gelesen[2])
        assertArrayEquals(gelesen[1], gelesen[5])
        bilder.zip(gelesen).forEachIndexed { nr, (soll, ist) ->
            val groesste = soll.indices.maxOf { i -> maxOf(abs((soll[i] shr 16 and 255) - (ist[i] shr 16 and 255)), abs((soll[i] shr 8 and 255) - (ist[i] shr 8 and 255)), abs((soll[i] and 255) - (ist[i] and 255))) }
            assertTrue("Bild $nr weicht um $groesste ab", groesste <= if (nr == 4) 80 else 24)
        }
    }

    /** Kleiner GIF-Leser nach der Beschreibung des Formats, nur für diesen Test. */
    private class Leser(private val d: ByteArray) {
        private var p = 0
        private fun byte() = d[p++].toInt() and 255
        private fun zahl() = byte() or (byte() shl 8)

        fun bilder(): List<IntArray> {
            assertEquals("GIF89a", String(d, 0, 6, Charsets.US_ASCII))
            p = 6
            val breite = zahl()
            val hoehe = zahl()
            p += 3
            val farben = IntArray(256) { (byte() shl 16) or (byte() shl 8) or byte() }
            val bild = IntArray(breite * hoehe)
            val alle = mutableListOf<IntArray>()
            var durchsichtig = -1
            while (true) when (val art = byte()) {
                0x3B -> {
                    assertEquals(d.size, p)
                    return alle
                }
                0x21 -> {
                    if (byte() == 0xF9) {
                        assertEquals(4, byte())
                        val an = byte() and 1
                        zahl()
                        durchsichtig = byte().takeIf { an == 1 } ?: -1
                    }
                    while (true) { val n = byte(); if (n == 0) break; p += n }
                }
                0x2C -> {
                    val x0 = zahl(); val y0 = zahl(); val b = zahl(); val h = zahl()
                    byte()
                    val punkte = lzw(b * h)
                    punkte.forEachIndexed { i, f -> if (f != durchsichtig) bild[(y0 + i / b) * breite + x0 + i % b] = farben[f] }
                    alle += bild.copyOf()
                }
                else -> error("Unbekannter Block $art bei $p")
            }
        }

        private fun lzw(erwartet: Int): IntArray {
            assertEquals(8, byte())
            val daten = ByteArrayOutputStream()
            while (true) { val n = byte(); if (n == 0) break; daten.write(d, p, n); p += n }
            val bytes = daten.toByteArray()
            var bit = 0
            var breite = 9
            fun code(): Int {
                var c = 0
                for (i in 0 until breite) { c = c or ((bytes[bit shr 3].toInt() shr (bit and 7) and 1) shl i); bit++ }
                return c
            }
            val aus = ArrayList<Int>(erwartet)
            var buch = ArrayList<IntArray>()
            var vor: IntArray? = null
            while (true) {
                val c = code()
                if (c == 257) break
                if (c == 256) {
                    buch = ArrayList((0 until 258).map { intArrayOf(it) })
                    breite = 9
                    vor = null
                    continue
                }
                val alt = vor
                val folge = if (c < buch.size) buch[c] else alt!! + alt[0]
                aus.addAll(folge.asList())
                if (alt != null && buch.size < 4096) buch.add(alt + folge[0])
                if (buch.size == 1 shl breite && breite < 12) breite++
                vor = folge
            }
            assertEquals(erwartet, aus.size)
            return aus.toIntArray()
        }
    }
}
