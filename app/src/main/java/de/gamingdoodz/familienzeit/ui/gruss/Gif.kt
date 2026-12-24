package de.gamingdoodz.familienzeit.ui.gruss

import java.io.OutputStream

/**
 * Bewegte GIFs schreiben (GIF89a, Endlosschleife), ohne Bibliothek und ohne Android-Teile.
 * Eine gemeinsame Palette für alle Bilder, feines festes Raster statt Farbstufen, und pro Bild nur, was sich ändert.
 *
 * Ablauf: erst mit einigen Bildern [palette] bestimmen, dann [Gif] öffnen, jedes Bild mit [bild] anhängen, [fertig].
 */
class Gif(private val aus: OutputStream, private val breite: Int, private val hoehe: Int, palette: IntArray, private val dauer: Int) {
    private val farben = palette.copyOf(256)
    private val naechste = ByteArray(1 shl 18) // nächste Palettenfarbe je 6-Bit-Farbe
    private val bekannt = BooleanArray(1 shl 18)
    private var vorher: ByteArray? = null
    private val r = IntArray(256) { farben[it] shr 16 and 255 }
    private val g = IntArray(256) { farben[it] shr 8 and 255 }
    private val b = IntArray(256) { farben[it] and 255 }

    init {
        aus.write("GIF89a".toByteArray(Charsets.US_ASCII))
        zahl(breite)
        zahl(hoehe)
        aus.write(0xF7) // gemeinsame Palette, 256 Farben
        aus.write(0)
        aus.write(0)
        farben.forEach { aus.write(it shr 16); aus.write(it shr 8); aus.write(it) }
        aus.write(byteArrayOf(0x21, 0xFF.toByte(), 11))
        aus.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        aus.write(byteArrayOf(3, 1, 0, 0, 0)) // endlos
    }

    /** Ein Bild anhängen, [pixel] als ARGB (deckend), Zeile für Zeile. */
    fun bild(pixel: IntArray) {
        val neu = ByteArray(breite * hoehe)
        for (y in 0 until hoehe) for (x in 0 until breite) {
            val p = pixel[y * breite + x]
            val d = RASTER[(y and 3) * 4 + (x and 3)]
            neu[y * breite + x] = suche(
                ((p shr 16 and 255) + d).coerceIn(0, 255),
                ((p shr 8 and 255) + d).coerceIn(0, 255),
                ((p and 255) + d).coerceIn(0, 255),
            )
        }
        // Nur den geänderten Ausschnitt schreiben, Gleiches darin bleibt durchsichtig
        val alt = vorher
        var x0 = 0
        var y0 = 0
        var x1 = breite - 1
        var y1 = hoehe - 1
        if (alt != null) {
            x0 = breite; y0 = hoehe; x1 = -1; y1 = -1
            for (y in 0 until hoehe) for (x in 0 until breite) if (neu[y * breite + x] != alt[y * breite + x]) {
                if (x < x0) x0 = x
                if (x > x1) x1 = x
                if (y < y0) y0 = y
                y1 = y
            }
            if (x1 < 0) { x0 = 0; y0 = 0; x1 = 0; y1 = 0 }
        }
        val b = x1 - x0 + 1
        val h = y1 - y0 + 1
        val teil = ByteArray(b * h)
        for (y in 0 until h) for (x in 0 until b) {
            val i = (y + y0) * breite + x + x0
            teil[y * b + x] = if (alt != null && alt[i] == neu[i]) DURCHSICHTIG.toByte() else neu[i]
        }
        aus.write(byteArrayOf(0x21, 0xF9.toByte(), 4, (if (alt == null) 4 else 5).toByte()))
        zahl(dauer)
        aus.write(DURCHSICHTIG)
        aus.write(0)
        aus.write(0x2C)
        zahl(x0); zahl(y0); zahl(b); zahl(h)
        aus.write(0)
        lzw(teil)
        vorher = neu
    }

    fun fertig() {
        aus.write(0x3B)
        aus.flush()
    }

    private fun zahl(n: Int) {
        aus.write(n and 255)
        aus.write(n shr 8 and 255)
    }

    private fun suche(rr: Int, gg: Int, bb: Int): Byte {
        val k = (rr shr 2 shl 12) or (gg shr 2 shl 6) or (bb shr 2)
        if (!bekannt[k]) {
            var am = 0
            var abstand = Int.MAX_VALUE
            for (i in 0 until DURCHSICHTIG) {
                val dr = r[i] - rr
                val dg = g[i] - gg
                val db = b[i] - bb
                val a = 3 * dr * dr + 6 * dg * dg + 2 * db * db
                if (a < abstand) { abstand = a; am = i }
            }
            naechste[k] = am.toByte()
            bekannt[k] = true
        }
        return naechste[k]
    }

    private fun lzw(daten: ByteArray) {
        aus.write(8)
        val block = ByteArray(256)
        var imBlock = 0
        var puffer = 0
        var bits = 0
        var breite = 9
        fun raus(code: Int) {
            puffer = puffer or (code shl bits)
            bits += breite
            while (bits >= 8) {
                block[++imBlock] = puffer.toByte()
                puffer = puffer ushr 8
                bits -= 8
                if (imBlock == 255) { block[0] = -1; aus.write(block, 0, 256); imBlock = 0 }
            }
        }
        // Wörterbuch als offene Streutabelle: Schlüssel (Vorgänger, Farbe) -> Code
        val schluessel = IntArray(TABELLE)
        val werte = IntArray(TABELLE)
        schluessel.fill(-1)
        var naechster = 258
        raus(256)
        var vor = daten[0].toInt() and 255
        for (n in 1 until daten.size) {
            val c = daten[n].toInt() and 255
            val s = (vor shl 8) or c
            var i = (s * -1640531527 ushr 18) and (TABELLE - 1)
            while (schluessel[i] != -1 && schluessel[i] != s) i = (i + 1) and (TABELLE - 1)
            if (schluessel[i] == s) { vor = werte[i]; continue }
            raus(vor)
            if (naechster < 4096) {
                schluessel[i] = s
                werte[i] = naechster
                if (naechster == 1 shl breite) breite++
                naechster++
            } else {
                raus(256)
                schluessel.fill(-1)
                naechster = 258
                breite = 9
            }
            vor = c
        }
        raus(vor)
        // Der Leser legt nach dem letzten Code noch einen Eintrag an und liest danach womöglich schon breiter
        if (naechster == 1 shl breite && breite < 12) breite++
        raus(257)
        if (bits > 0) block[++imBlock] = puffer.toByte()
        if (imBlock > 0) { block[0] = imBlock.toByte(); aus.write(block, 0, imBlock + 1) }
        aus.write(0)
    }

    companion object {
        private const val TABELLE = 1 shl 14
        private const val DURCHSICHTIG = 255
        // Geordnetes 4x4-Raster, bleibt an Ort und Stelle (nichts flimmert, unbewegte Flächen kosten keinen Platz)
        private val RASTER = IntArray(16) { (intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)[it] - 7) / 2 }

        /** 255 passende Farben für diese Bilder (Median-Schnitt über 5-Bit-Farben), die letzte ist „durchsichtig“. */
        fun palette(bilder: List<IntArray>): IntArray {
            val zahl = IntArray(1 shl 15)
            val sr = LongArray(1 shl 15)
            val sg = LongArray(1 shl 15)
            val sb = LongArray(1 shl 15)
            for (b in bilder) for (i in b.indices step 3) {
                val p = b[i]
                val k = (p shr 19 and 31 shl 10) or (p shr 11 and 31 shl 5) or (p shr 3 and 31)
                zahl[k]++
                sr[k] += (p shr 16 and 255).toLong()
                sg[k] += (p shr 8 and 255).toLong()
                sb[k] += (p and 255).toLong()
            }
            class Kiste(val farben: List<Int>) {
                val menge = farben.sumOf { zahl[it].toLong() }
                val weiten = intArrayOf(10, 5, 0).map { s -> farben.maxOf { it shr s and 31 } - farben.minOf { it shr s and 31 } }
                val achse = weiten.indices.maxBy { weiten[it] * intArrayOf(3, 4, 2)[it] }
                // Große Unterschiede zuerst teilen, Häufiges nur gedämpft bevorzugen (kleine bunte Lichter zählen auch)
                val gewicht = if (farben.size < 2) 0.0 else weiten[achse] * Math.pow(menge.toDouble(), 0.35)
            }
            val kisten = mutableListOf(Kiste(zahl.indices.filter { zahl[it] > 0 }))
            while (kisten.size < DURCHSICHTIG) {
                val k = kisten.maxBy { it.gewicht }
                if (k.gewicht == 0.0) break
                val s = intArrayOf(10, 5, 0)[k.achse]
                val sortiert = k.farben.sortedBy { it shr s and 31 }
                var summe = 0L
                var schnitt = sortiert.indexOfFirst { summe += zahl[it]; summe * 2 >= k.menge } + 1
                schnitt = schnitt.coerceIn(1, sortiert.size - 1)
                kisten.remove(k)
                kisten += Kiste(sortiert.subList(0, schnitt))
                kisten += Kiste(sortiert.subList(schnitt, sortiert.size))
            }
            return IntArray(256) { i ->
                val k = kisten.getOrNull(i)?.takeIf { i < DURCHSICHTIG } ?: return@IntArray 0
                val n = k.menge
                ((k.farben.sumOf { sr[it] } / n).toInt() shl 16) or ((k.farben.sumOf { sg[it] } / n).toInt() shl 8) or (k.farben.sumOf { sb[it] } / n).toInt()
            }
        }
    }
}
