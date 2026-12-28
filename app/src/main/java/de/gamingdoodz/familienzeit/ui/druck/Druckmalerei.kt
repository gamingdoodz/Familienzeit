package de.gamingdoodz.familienzeit.ui.druck

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// Zeichnungen der Druckdesigns. Gemalt wird vor allem oben und unten, die Mitte verdeckt die Tabelle.

/** Geschlossene, weiche Form durch alle [punkte]. */
internal fun weich(punkte: List<Offset>): Path = Path().apply {
    val n = punkte.size
    moveTo(punkte[0].x, punkte[0].y)
    for (i in 0 until n) {
        val a = punkte[(i + n - 1) % n]
        val b = punkte[i]
        val c = punkte[(i + 1) % n]
        val e = punkte[(i + 2) % n]
        cubicTo(b.x + (c.x - a.x) / 6, b.y + (c.y - a.y) / 6, c.x - (e.x - b.x) / 6, c.y - (e.y - b.y) / 6, c.x, c.y)
    }
    close()
}

private fun pfad(bauen: Path.() -> Unit) = Path().apply(bauen)

/** Zeichnet um den Nullpunkt, verschoben nach [m], gedreht und vergrößert. */
internal inline fun DrawScope.bei(m: Offset, grad: Float = 0f, gross: Float = 1f, spiegeln: Boolean = false, malen: DrawScope.() -> Unit) =
    withTransform({ translate(m.x, m.y); rotate(grad, Offset.Zero); scale(if (spiegeln) -gross else gross, gross, Offset.Zero) }) { malen() }

private fun rund(winkel: Float, r: Float) = Offset(cos(winkel) * r, sin(winkel) * r)
private fun bogen(grad: Float) = grad * PI.toFloat() / 180f

// ---------------- Aquarell ----------------

/** Je Monat zwei Farben für die Wolken und eine für Schrift und Linien. */
internal val AQUARELL_FARBEN = listOf(
    listOf(0xFF7FB2DC, 0xFF9C9BD6, 0xFF2F5684), listOf(0xFFB79AD6, 0xFFE79AB8, 0xFF6A4289), listOf(0xFF9CCB86, 0xFFF1D36B, 0xFF44702F),
    listOf(0xFFF2A6BE, 0xFFA5D3A0, 0xFF9A3E62), listOf(0xFF7CC4A4, 0xFFF3B0A0, 0xFF22694F), listOf(0xFF63BFD0, 0xFFF6CE6A, 0xFF17657A),
    listOf(0xFFF5A35E, 0xFFF27C86, 0xFFA2412F), listOf(0xFFF3C04E, 0xFF5FB7C9, 0xFF8A5A0B), listOf(0xFFB9A24B, 0xFFE0895A, 0xFF6F5312),
    listOf(0xFFE07B45, 0xFFB65A6E, 0xFF8C3B1C), listOf(0xFF8F8FB5, 0xFFC98B7B, 0xFF4B4A73), listOf(0xFF6FA88B, 0xFFD5746F, 0xFF24573F),
)

/** Ein Klecks Wasserfarbe: mehrere Lagen mit ausgefranstem Rand, am Rand sammelt sich die Farbe. */
private fun DrawScope.klecks(m: Offset, rx: Float, ry: Float, farbe: Color, zufall: Random, kraft: Float = 1f) {
    val grund = List(18) { 0.78f + zufall.nextFloat() * 0.34f }
    fun form(rauh: Float, gross: Float) = weich(List(72) { i ->
        val w = i / 72f * 2 * PI.toFloat()
        val p = i / 4f
        val a = grund[p.toInt() % 18]
        val b = grund[(p.toInt() + 1) % 18]
        val r = (a + (b - a) * (p % 1f) + (zufall.nextFloat() - 0.5f) * rauh) * gross
        Offset(m.x + cos(w) * rx * r, m.y + sin(w) * ry * r)
    })
    repeat(7) { drawPath(form(0.09f, 0.82f + it * 0.045f), farbe.copy(alpha = 0.085f * kraft)) }
    val rand = form(0.05f, 1.04f)
    drawPath(rand, Brush.radialGradient(listOf(farbe.copy(alpha = 0.03f * kraft), farbe.copy(alpha = 0.22f * kraft)), m, maxOf(rx, ry) * 1.05f))
    drawPath(rand, farbe.copy(alpha = 0.28f * kraft), style = Stroke(0.7f))
    // Hellere Stellen, wo das Wasser stand
    repeat(3) {
        val w = zufall.nextFloat() * 6.3f
        val p = Offset(m.x + cos(w) * rx * 0.45f, m.y + sin(w) * ry * 0.45f)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), p, rx * 0.35f), rx * 0.35f, p)
    }
}

private fun DrawScope.spritzer(m: Offset, weite: Float, farbe: Color, zufall: Random, n: Int) = repeat(n) {
    val p = m + rund(zufall.nextFloat() * 6.3f, weite * (0.4f + zufall.nextFloat() * 0.6f))
    val r = 0.6f + zufall.nextFloat() * zufall.nextFloat() * 4f
    drawCircle(farbe.copy(alpha = 0.35f), r, p)
    drawCircle(farbe.copy(alpha = 0.35f), r, p, style = Stroke(0.4f))
}

/** Zweig mit durchscheinenden Blättern, wächst von [fuss] in Richtung [grad]. */
private fun DrawScope.zweig(fuss: Offset, lang: Float, grad: Float, farbe: Color, blatt: Float, deckung: Float, paare: Int = 7, biegung: Float = 0.18f, spitz: Boolean = true) = bei(fuss, grad) {
    fun punkt(t: Float) = Offset(lang * t, -lang * biegung * sin(t * PI.toFloat() * 0.5f) * t)
    drawPath(pfad { moveTo(0f, 0f); for (i in 1..12) punkt(i / 12f).let { lineTo(it.x, it.y) } }, farbe.copy(alpha = (deckung + 0.2f).coerceAtMost(1f)), style = Stroke(blatt * 0.07f, cap = StrokeCap.Round))
    for (i in 1..paare) for (seite in listOf(-1, 1)) {
        val t = (i - if (seite < 0) 0.5f else 0f) / paare
        val g = blatt * (1.05f - 0.5f * t)
        bei(punkt(t), seite * (54f - 22f * t) - biegung * 60f * t) { drawPath(blattform(g, if (spitz) 0.23f else 0.36f), farbe.copy(alpha = deckung)) }
    }
    bei(punkt(1f), -biegung * 60f) { drawPath(blattform(blatt * 0.55f, if (spitz) 0.23f else 0.36f), farbe.copy(alpha = deckung)) }
}

private fun blattform(l: Float, dick: Float) = pfad {
    moveTo(0f, 0f)
    cubicTo(l * 0.25f, -l * dick * 1.3f, l * 0.7f, -l * dick * 1.1f, l, 0f)
    cubicTo(l * 0.7f, l * dick * 1.1f, l * 0.25f, l * dick * 1.3f, 0f, 0f)
    close()
}

internal fun DrawScope.aquarell(f: Flaeche) {
    val b = f.blatt.width
    val z = Random(f.monat.monthValue * 31)
    val (eins, zwei, _) = AQUARELL_FARBEN[f.monat.monthValue - 1].map { Color(it) }
    drawRect(Color(0xFFFEFDFB), size = f.blatt)
    val o = f.oben
    klecks(Offset(b * 0.1f, o * 0.42f), b * 0.2f, o * 0.72f, eins, z)
    klecks(Offset(b * 0.9f, o * 0.4f), b * 0.19f, o * 0.75f, zwei, z)
    klecks(Offset(b * 0.52f, o * 0.45f), b * 0.24f, o * 0.45f, lerp(eins, zwei, 0.5f), z, 0.55f)
    klecks(Offset(b * 0.28f, o * 0.2f), b * 0.1f, o * 0.35f, zwei, z, 0.7f)
    klecks(Offset(b * 0.74f, o * 0.16f), b * 0.1f, o * 0.3f, eins, z, 0.7f)
    val u = f.boden - f.unten * 0.35f
    klecks(Offset(b * 0.12f, u), b * 0.22f, f.unten * 0.85f, zwei, z, 0.9f)
    klecks(Offset(b * 0.88f, u), b * 0.24f, f.unten * 0.9f, eins, z, 0.9f)
    klecks(Offset(b * 0.5f, u + f.unten * 0.2f), b * 0.26f, f.unten * 0.55f, lerp(eins, zwei, 0.4f), z, 0.5f)
    spritzer(Offset(b * 0.2f, o * 0.5f), o, zwei, z, 16)
    spritzer(Offset(b * 0.8f, o * 0.5f), o, eins, z, 16)
    val tief = Color(AQUARELL_FARBEN[f.monat.monthValue - 1][2])
    val l = o * 1.15f
    zweig(Offset(-4f, o * 0.95f), l, -38f, lerp(tief, eins, 0.35f), l * 0.24f, 0.42f)
    zweig(Offset(-6f, o * 0.55f), l * 0.8f, -8f, lerp(tief, zwei, 0.5f), l * 0.2f, 0.36f, 6, spitz = false)
    bei(Offset(b, 0f), spiegeln = true) {
        zweig(Offset(-4f, o * 0.95f), l, -38f, lerp(tief, zwei, 0.35f), l * 0.24f, 0.42f)
        zweig(Offset(-6f, o * 0.55f), l * 0.8f, -8f, lerp(tief, eins, 0.5f), l * 0.2f, 0.36f, 6, spitz = false)
    }
}

// ---------------- Blumen ----------------

private val GRUEN = listOf(Color(0xFF5E8C61), Color(0xFF7FA66E), Color(0xFF44714F), Color(0xFF9BB982))

private class Bluete(val farbe: Color, val innen: Color, val mitte: Color, val art: Int)

private fun DrawScope.bluete(m: Offset, r: Float, b: Bluete, grad: Float) = bei(m, grad) {
    when (b.art) {
        // Pfingstrose: Lagen aus runden Blättern, nach innen dunkler
        0 -> {
            for (lage in 0..3) {
                val n = 8 - lage
                val gr = r * (1f - lage * 0.23f)
                val farbe = lerp(b.farbe, b.innen, lage / 3f)
                for (i in 0 until n) {
                    val p = rund(i * 2 * PI.toFloat() / n + lage * 0.5f, gr * 0.62f)
                    drawCircle(lerp(farbe, Color.Black, 0.1f), gr * 0.42f, p * 1.02f)
                    drawCircle(farbe, gr * 0.4f, p)
                }
            }
            drawCircle(lerp(b.innen, Color.Black, 0.12f), r * 0.13f, Offset.Zero)
        }
        // Margerite
        1 -> {
            for (i in 0 until 14) rotate(i * 360f / 14, Offset.Zero) {
                drawPath(blattform(r, 0.15f), if (i % 2 == 0) b.farbe else lerp(b.farbe, b.innen, 0.35f))
            }
            drawCircle(lerp(b.mitte, Color.Black, 0.18f), r * 0.3f, Offset(0f, r * 0.02f))
            drawCircle(b.mitte, r * 0.27f, Offset.Zero)
            for (i in 0 until 9) drawCircle(lerp(b.mitte, Color.White, 0.45f), r * 0.03f, rund(i * 2.4f, r * 0.05f * (i % 5)))
        }
        // Mohn und Anemone: fünf breite Blätter, dunkle Mitte
        else -> {
            for (i in 0 until 5) rotate(i * 72f, Offset.Zero) {
                val form = pfad {
                    moveTo(0f, 0f)
                    cubicTo(r * 0.2f, -r * 0.75f, r * 0.85f, -r * 0.7f, r, -r * 0.12f)
                    cubicTo(r * 1.06f, r * 0.45f, r * 0.45f, r * 0.62f, 0f, 0f)
                    close()
                }
                drawPath(form, Brush.radialGradient(listOf(b.innen, b.farbe), Offset.Zero, r))
                drawPath(form, lerp(b.farbe, Color.Black, 0.16f).copy(alpha = 0.5f), style = Stroke(r * 0.025f))
            }
            for (i in 0 until 16) {
                val p = rund(i * 0.3927f, r * 0.33f)
                drawLine(b.mitte, p * 0.4f, p, r * 0.025f)
                drawCircle(b.mitte, r * 0.045f, p)
            }
            drawCircle(b.mitte, r * 0.16f, Offset.Zero)
        }
    }
}

/** Farben des Straußes nach Jahreszeit. */
private fun straussFarben(monat: Int): List<Bluete> = when (monat) {
    12, 1, 2 -> listOf(
        Bluete(Color(0xFFF7E9EC), Color(0xFFE3A9B8), Color(0xFFC98A2B), 0), Bluete(Color.White, Color(0xFFDCE5EE), Color(0xFFE8B84A), 1),
        Bluete(Color(0xFFB9466A), Color(0xFFE28AA3), Color(0xFF3B2230), 2),
    )
    3, 4, 5 -> listOf(
        Bluete(Color(0xFFF7B7C8), Color(0xFFE2718F), Color(0xFFF2C14E), 0), Bluete(Color.White, Color(0xFFF2E3EE), Color(0xFFF2B632), 1),
        Bluete(Color(0xFFB49AE0), Color(0xFFE3D6F7), Color(0xFF3C2C5E), 2),
    )
    6, 7, 8 -> listOf(
        Bluete(Color(0xFFF9A98F), Color(0xFFE8604F), Color(0xFFF2C14E), 0), Bluete(Color(0xFFFFE08A), Color(0xFFF7B93E), Color(0xFF8A5220), 1),
        Bluete(Color(0xFFE2483D), Color(0xFFF58A6B), Color(0xFF2B2030), 2),
    )
    else -> listOf(
        Bluete(Color(0xFFEFB074), Color(0xFFC8622E), Color(0xFF7A3B16), 0), Bluete(Color(0xFFF6D9A8), Color(0xFFE5A95B), Color(0xFF7A4A1E), 1),
        Bluete(Color(0xFF9E3B4A), Color(0xFFD9727A), Color(0xFF2E1A20), 2),
    )
}

/** Strauß in der linken oberen Ecke. */
private fun DrawScope.eckstrauss(g: Float, farben: List<Bluete>) {
    zweig(Offset(g * 0.05f, g * 0.2f), g * 1.75f, 4f, GRUEN[1], g * 0.36f, 1f, 7, 0.1f)
    zweig(Offset(g * 0.1f, g * 0.1f), g * 1.45f, 26f, GRUEN[0], g * 0.36f, 1f, 6, 0.12f, spitz = false)
    zweig(Offset(g * 0.1f, g * 0.2f), g * 1.5f, 78f, GRUEN[2], g * 0.36f, 1f, 6, 0.1f)
    zweig(Offset(g * 0.1f, g * 0.2f), g * 1.2f, 52f, GRUEN[3], g * 0.34f, 1f, 5, 0.05f, spitz = false)
    // Kleine Beeren an dünnen Stielen
    listOf(12f to 1.5f, 18f to 1.32f, 66f to 1.25f, 62f to 1.42f).forEach { (w, l) ->
        val p = rund(bogen(w), g * l)
        drawLine(GRUEN[2], Offset(g * 0.2f, g * 0.2f), p, g * 0.018f)
        drawCircle(farben[2].farbe, g * 0.055f, p)
        drawCircle(Color.White.copy(alpha = 0.6f), g * 0.015f, p - Offset(g * 0.015f, g * 0.02f))
    }
    bluete(Offset(g * 1.02f, g * 0.2f), g * 0.24f, farben[1], 10f)
    bluete(Offset(g * 0.22f, g * 0.98f), g * 0.25f, farben[1], 30f)
    bluete(Offset(g * 0.7f, g * 0.56f), g * 0.27f, farben[2], 20f)
    bluete(Offset(g * 0.33f, g * 0.33f), g * 0.44f, farben[0], 0f)
}

internal fun DrawScope.blumen(f: Flaeche) {
    val b = f.blatt.width
    val h = f.blatt.height
    val farben = straussFarben(f.monat.monthValue)
    drawRect(Brush.verticalGradient(listOf(Color(0xFFFDF3EE), Color(0xFFFFFDFA), Color(0xFFF8F6EA)), 0f, h), size = f.blatt)
    val g = f.oben * 0.86f
    eckstrauss(g, farben)
    bei(Offset(b, 0f), spiegeln = true) { eckstrauss(g, listOf(farben[0], farben[1], farben[2])) }
    // Wiese am unteren Rand
    val z = Random(77)
    val u = f.u
    val n = (b / (9f * u)).toInt()
    repeat(n) { i ->
        val x = b * (i + z.nextFloat()) / n
        val hoch = (24f + z.nextFloat() * 26f) * u
        val neigung = (z.nextFloat() - 0.5f) * 14f * u
        val gruen = GRUEN[z.nextInt(4)]
        drawPath(pfad { moveTo(x, h + 2f); quadraticTo(x, h - hoch * 0.6f, x + neigung, h - hoch) }, gruen, style = Stroke(1.5f * u, cap = StrokeCap.Round))
        if (i % 2 == 0) bei(Offset(x + neigung * 0.3f, h - hoch * 0.45f), if (neigung > 0) -35f else -145f, u) { drawPath(blattform(12f, 0.22f), gruen) }
        when (i % 5) {
            0, 3 -> bluete(Offset(x + neigung, h - hoch), (7f + z.nextFloat() * 4f) * u, farben[z.nextInt(3)], z.nextFloat() * 90f)
            // Lavendel
            1 -> repeat(7) { k -> drawCircle(Color(0xFF9C86C9), (2.2f - k * 0.15f) * u, Offset(x + neigung + (k % 2 * 2 - 1) * 1.4f * u, h - hoch + 8f * u - k * 2.3f * u)) }
        }
    }
}

// ---------------- Unter Wasser ----------------

private fun DrawScope.fisch(m: Offset, g: Float, farbe: Color, zweite: Color, links: Boolean, streifen: Boolean) = bei(m, gross = g, spiegeln = links) {
    drawPath(pfad { moveTo(-7f, 0f); cubicTo(-12f, -3f, -15f, -8f, -17f, -7f); cubicTo(-15f, -2f, -15f, 2f, -17f, 7f); cubicTo(-15f, 8f, -12f, 3f, -7f, 0f); close() }, zweite)
    drawPath(pfad { moveTo(-4f, -5f); cubicTo(-3f, -12f, 5f, -11f, 5f, -5f); close() }, zweite)
    drawPath(pfad { moveTo(-2f, 5f); cubicTo(-3f, 10f, 2f, 10f, 3f, 5f); close() }, zweite)
    val koerper = pfad { moveTo(-10f, 0f); cubicTo(-5f, -9f, 7f, -9f, 12f, 0f); cubicTo(7f, 9f, -5f, 9f, -10f, 0f); close() }
    drawPath(koerper, farbe)
    if (streifen) listOf(-3f to 5.6f, 3f to 6.2f).forEach { (x, h) -> drawLine(Color.White, Offset(x, -h), Offset(x, h), 2f, StrokeCap.Round) }
    drawPath(pfad { moveTo(-1f, 1f); cubicTo(-5f, 0f, -6f, 4f, -4f, 5f); cubicTo(-2f, 5f, 0f, 3f, -1f, 1f); close() }, zweite)
    drawCircle(Color.White, 2.1f, Offset(7.4f, -1.7f))
    drawCircle(Color(0xFF18303A), 1.2f, Offset(7.8f, -1.6f))
    drawPath(pfad { moveTo(11f, 1.6f); quadraticTo(9.4f, 3f, 8f, 2.2f) }, lerp(farbe, Color.Black, 0.35f), style = Stroke(0.7f, cap = StrokeCap.Round))
}

private fun DrawScope.seegras(x: Float, boden: Float, hoch: Float, farbe: Color, breit: Float, phase: Float) {
    fun mitte(t: Float) = x + sin(t * 6f + phase) * breit * 1.3f * t
    val punkte = (0..10).map { it / 10f }
    drawPath(weich(punkte.map { Offset(mitte(it) - breit * (1 - it) * 0.5f - 0.3f, boden - hoch * it) } + punkte.reversed().map { Offset(mitte(it) + breit * (1 - it) * 0.5f + 0.3f, boden - hoch * it) }), farbe)
}

private fun DrawScope.koralle(m: Offset, h: Float, farbe: Color, grad: Float = -90f, tiefe: Int = 4) {
    val ende = m + rund(bogen(grad), h)
    drawLine(farbe, m, ende, h * 0.3f, StrokeCap.Round)
    if (tiefe > 0) {
        koralle(ende, h * 0.72f, farbe, grad - 27f, tiefe - 1)
        koralle(ende, h * 0.68f, farbe, grad + 25f, tiefe - 1)
    }
}

private fun DrawScope.krake(m: Offset, g: Float) = bei(m, gross = g) {
    val farbe = Color(0xFFE07A9B)
    val dunkel = Color(0xFFC65C80)
    for (i in 0 until 6) {
        val x = -15f + i * 6f
        val aus = if (i < 3) -1 else 1
        drawPath(pfad { moveTo(x * 0.6f, -2f); cubicTo(x, 6f, x + aus * 2f, 12f, x + aus * 8f, 12f); cubicTo(x + aus * 12f, 12f, x + aus * 11f, 7f, x + aus * 8f, 8f) }, if (i % 2 == 0) farbe else dunkel, style = Stroke(4.4f, cap = StrokeCap.Round))
    }
    drawPath(weich(listOf(Offset(-13f, 0f), Offset(-15f, -14f), Offset(-9f, -25f), Offset(0f, -28f), Offset(9f, -25f), Offset(15f, -14f), Offset(13f, 0f), Offset(0f, 4f))), farbe)
    listOf(-1, 1).forEach { s ->
        drawCircle(Color.White, 3.7f, Offset(s * 5.2f, -11f))
        drawCircle(Color(0xFF3A1F30), 2.2f, Offset(s * 4.8f, -10.6f))
        drawCircle(Color.White, 0.8f, Offset(s * 4.8f + 0.7f, -11.5f))
        drawCircle(Color(0x88F9B3C4), 2.2f, Offset(s * 9f, -6f))
    }
    drawPath(pfad { moveTo(-2.6f, -5.6f); quadraticTo(0f, -3f, 2.6f, -5.6f) }, Color(0xFF7A2C4C), style = Stroke(1f, cap = StrokeCap.Round))
    listOf(Offset(-6f, -21f), Offset(3f, -23f), Offset(8f, -18f)).forEach { drawCircle(Color(0x55FFFFFF), 1.7f, it) }
}

private fun DrawScope.schildkroete(m: Offset, g: Float) = bei(m, -8f, g) {
    val haut = Color(0xFF8CC08A)
    val panzer = Color(0xFF4C8C6B)
    drawPath(pfad { moveTo(8f, 2f); cubicTo(12f, 10f, 8f, 18f, 0f, 19f); cubicTo(1f, 12f, 0f, 8f, 1f, 4f); close() }, lerp(haut, Color.Black, 0.1f))
    drawPath(pfad { moveTo(-12f, 1f); cubicTo(-18f, 4f, -22f, 8f, -21f, 11f); cubicTo(-16f, 10f, -11f, 8f, -8f, 4f); close() }, haut)
    drawOval(haut, Offset(15f, -8f), Size(14f, 11.5f))
    drawPath(pfad { moveTo(-17f, 2f); cubicTo(-14f, -17f, 13f, -18f, 18f, 1f); cubicTo(12f, 7f, -10f, 7f, -17f, 2f); close() }, panzer)
    val hell = Color(0xFF76B08C)
    listOf(Offset(-8f, -4f), Offset(1f, -8f), Offset(9f, -4f), Offset(0.5f, -0.5f)).forEach { p -> drawPath(weich(List(6) { p + rund(it * 1.047f, 3.6f) }), hell) }
    drawLine(Color(0xFFD9E8B4), Offset(-16.4f, 2.4f), Offset(17.4f, 1.6f), 1.8f, StrokeCap.Round)
    drawCircle(Color(0xFF1C332A), 1.4f, Offset(24f, -3.6f))
    drawCircle(Color.White, 0.5f, Offset(24.5f, -4.1f))
    drawPath(pfad { moveTo(24.6f, -0.2f); quadraticTo(26.6f, 0.6f, 28f, -1f) }, Color(0xFF3C6A4B), style = Stroke(0.7f, cap = StrokeCap.Round))
}

internal fun DrawScope.meer(f: Flaeche) {
    val b = f.blatt.width
    val h = f.blatt.height
    val u = f.u
    val z = Random(5)
    drawRect(Brush.verticalGradient(0f to Color(0xFFD3F3F1), 0.35f to Color(0xFF9FDDE2), 1f to Color(0xFF3E9DB8), startY = 0f, endY = h), size = f.blatt)
    // Sonnenstrahlen durchs Wasser
    listOf(0.05f, 0.24f, 0.42f, 0.63f, 0.84f).forEachIndexed { i, x ->
        val weit = b * (0.05f + i % 2 * 0.035f)
        drawPath(
            pfad { moveTo(b * x, 0f); lineTo(b * x + weit, 0f); lineTo(b * (x + 0.12f) + weit * 2f, h * 0.7f); lineTo(b * (x + 0.05f), h * 0.7f); close() },
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.Transparent), 0f, h * 0.65f),
        )
    }
    val o = f.oben
    val g = o / 74f
    fisch(Offset(b * 0.1f, o * 0.36f), g * 1.15f, Color(0xFFF58A3C), Color(0xFFE2662A), false, true)
    fisch(Offset(b * 0.2f, o * 0.72f), g * 0.72f, Color(0xFFF7C948), Color(0xFFE79F2B), false, false)
    fisch(Offset(b * 0.055f, o * 0.8f), g * 0.5f, Color(0xFFF7C948), Color(0xFFE79F2B), false, false)
    fisch(Offset(b * 0.8f, o * 0.72f), g * 0.8f, Color(0xFF6C7BD0), Color(0xFF4757B0), true, true)
    schildkroete(Offset(b * 0.9f, o * 0.38f), g)
    repeat(26) {
        val links = z.nextBoolean()
        val p = Offset(if (links) b * z.nextFloat() * 0.3f else b * (1f - z.nextFloat() * 0.3f), o * z.nextFloat())
        val r = 1f + z.nextFloat() * 3f
        drawCircle(Color.White.copy(alpha = 0.35f), r, p)
        drawCircle(Color.White.copy(alpha = 0.9f), r, p, style = Stroke(0.5f))
    }
    // Grund: Sand, Korallen, Seegras
    val gras = listOf(Color(0xFF2C8C72), Color(0xFF4FA87C), Color(0xFF1F7466))
    repeat(26) { i ->
        val x = b * (i + 0.2f + z.nextFloat() * 0.6f) / 26
        val rand = x < b * 0.05f || x > b * 0.95f
        seegras(x, h - 6f * u, (if (rand) 120f else 34f + z.nextFloat() * 26f) * u, gras[i % 3], 5f * u, i.toFloat())
    }
    listOf(0.14f to Color(0xFFF0716B), 0.37f to Color(0xFFF7A24B), 0.63f to Color(0xFFC56BB0), 0.9f to Color(0xFFF0716B)).forEach { (x, farbe) -> koralle(Offset(b * x, h - 8f * u), 13f * u, farbe) }
    drawPath(
        pfad { moveTo(0f, h); lineTo(0f, h - 15f * u); cubicTo(b * 0.2f, h - 24f * u, b * 0.32f, h - 6f * u, b * 0.52f, h - 13f * u); cubicTo(b * 0.7f, h - 20f * u, b * 0.86f, h - 7f * u, b, h - 17f * u); lineTo(b, h); close() },
        Brush.verticalGradient(listOf(Color(0xFFF8E3B4), Color(0xFFE9C98C)), h - 22f * u, h),
    )
    repeat(60) { drawCircle(Color(0x55A97F45), 0.7f, Offset(b * z.nextFloat(), h - z.nextFloat() * 9f * u)) }
    krake(Offset(b * 0.76f, h - 15f * u), 1.15f * u)
    fisch(Offset(b * 0.5f, h - 38f * u), 0.9f * u, Color(0xFFF58A3C), Color(0xFFE2662A), true, true)
    fisch(Offset(b * 0.25f, h - 36f * u), 0.7f * u, Color(0xFF6C7BD0), Color(0xFF4757B0), false, false)
    // Seestern
    bei(Offset(b * 0.27f, h - 9f * u), 14f, u) {
        drawPath(weich(List(10) { rund(it * 0.6283f - 1.57f, if (it % 2 == 0) 9f else 4.2f) }), Color(0xFFF2906B))
        listOf(-1, 1).forEach { drawCircle(Color(0xFF6B2F1C), 0.8f, Offset(it * 1.9f, -0.8f)) }
        drawPath(pfad { moveTo(-1.3f, 1.3f); quadraticTo(0f, 2.6f, 1.3f, 1.3f) }, Color(0xFF6B2F1C), style = Stroke(0.6f, cap = StrokeCap.Round))
    }
}

// ---------------- Weltall ----------------

private fun DrawScope.planet(m: Offset, r: Float, hell: Color, dunkel: Color, ring: Color?) {
    if (ring != null) rotate(-18f, m) { drawArc(ring, 180f, 180f, false, Offset(m.x - r * 1.75f, m.y - r * 0.42f), Size(r * 3.5f, r * 0.84f), style = Stroke(r * 0.2f)) }
    drawCircle(Brush.radialGradient(listOf(hell, dunkel), m - Offset(r * 0.4f, r * 0.45f), r * 1.6f), r, m)
    drawOval(Color.White.copy(alpha = 0.16f), Offset(m.x - r * 0.75f, m.y - r * 0.2f), Size(r * 1.3f, r * 0.16f))
    drawOval(Color.Black.copy(alpha = 0.1f), Offset(m.x - r * 0.5f, m.y + r * 0.25f), Size(r * 1.2f, r * 0.2f))
    if (ring != null) rotate(-18f, m) { drawArc(ring, 0f, 180f, false, Offset(m.x - r * 1.75f, m.y - r * 0.42f), Size(r * 3.5f, r * 0.84f), style = Stroke(r * 0.2f)) }
}

private fun DrawScope.rakete(m: Offset, g: Float, grad: Float) = bei(m, grad, g) {
    drawPath(pfad { moveTo(-5f, 15f); cubicTo(-7f, 23f, -2f, 25f, 0f, 33f); cubicTo(2f, 25f, 7f, 23f, 5f, 15f); close() }, Color(0xFFF79A3B))
    drawPath(pfad { moveTo(-2.6f, 15f); cubicTo(-3.4f, 20f, -1f, 22f, 0f, 27f); cubicTo(1f, 22f, 3.4f, 20f, 2.6f, 15f); close() }, Color(0xFFFFE48A))
    listOf(-1f, 1f).forEach { s -> drawPath(pfad { moveTo(s * 6f, 2f); cubicTo(s * 13f, 6f, s * 13f, 12f, s * 12f, 18f); lineTo(s * 5f, 13f); close() }, Color(0xFFE5484D)) }
    drawPath(pfad { moveTo(0f, -22f); cubicTo(9f, -13f, 10f, 4f, 6f, 15f); lineTo(-6f, 15f); cubicTo(-10f, 4f, -9f, -13f, 0f, -22f); close() }, Brush.horizontalGradient(listOf(Color.White, Color(0xFFD5DBF0)), -8f, 8f))
    drawPath(pfad { moveTo(0f, -22f); cubicTo(4f, -18f, 6.2f, -13.6f, 7.4f, -9f); lineTo(-7.4f, -9f); cubicTo(-6.2f, -13.6f, -4f, -18f, 0f, -22f); close() }, Color(0xFFE5484D))
    drawCircle(Color(0xFF3B2F7E), 4.4f, Offset(0f, -1.5f))
    drawCircle(Color(0xFF8FD3F4), 3.2f, Offset(0f, -1.5f))
    drawArc(Color.White.copy(alpha = 0.8f), 190f, 80f, false, Offset(-2.2f, -3.7f), Size(4.4f, 4.4f), style = Stroke(0.8f, cap = StrokeCap.Round))
}

private fun DrawScope.astronaut(m: Offset, g: Float, grad: Float) = bei(m, grad, g) {
    val anzug = Color(0xFFF1F3FA)
    val falte = Color(0xFFC9CFE4)
    drawRoundRect(falte, Offset(-9f, -4f), Size(18f, 17f), CornerRadius(4f))
    listOf(-1f, 1f).forEach { s ->
        drawLine(anzug, Offset(s * 7f, 1f), Offset(s * 14f, -5f * s), 5f, StrokeCap.Round)
        drawCircle(Color(0xFFF79A3B), 2.8f, Offset(s * 14.6f, -5.6f * s))
        drawLine(anzug, Offset(s * 3.4f, 13f), Offset(s * 5.4f, 21f), 5.6f, StrokeCap.Round)
        drawLine(Color(0xFFF79A3B), Offset(s * 5.2f, 23f), Offset(s * 7.4f, 23f), 4f, StrokeCap.Round)
    }
    drawRoundRect(anzug, Offset(-7f, -4f), Size(14f, 19f), CornerRadius(5f))
    drawRoundRect(falte, Offset(-4f, 4f), Size(8f, 5.4f), CornerRadius(1.4f))
    drawCircle(Color(0xFFE5484D), 0.9f, Offset(-2f, 6.7f))
    drawCircle(Color(0xFF5FC27E), 0.9f, Offset(0.6f, 6.7f))
    drawCircle(anzug, 11f, Offset(0f, -12f))
    drawOval(Color(0xFF2B2560), Offset(-8.4f, -18.6f), Size(16.8f, 13.6f))
    drawArc(Color.White.copy(alpha = 0.55f), 200f, 60f, false, Offset(-6.4f, -17f), Size(12f, 10f), style = Stroke(1.3f, cap = StrokeCap.Round))
}

private fun DrawScope.ufo(m: Offset, g: Float) = bei(m, -9f, g) {
    drawPath(pfad { moveTo(-8f, 5f); lineTo(-17f, 25f); lineTo(17f, 25f); lineTo(8f, 5f); close() }, Brush.verticalGradient(listOf(Color(0x99FFF3A8), Color.Transparent), 4f, 25f))
    drawCircle(Color(0xFFBFE8F5), 9f, Offset(0f, -4f))
    drawOval(Color(0xFF83C96B), Offset(-5f, -10f), Size(10f, 10.5f))
    listOf(-1, 1).forEach {
        drawLine(Color(0xFF83C96B), Offset(it * 2f, -9f), Offset(it * 3.4f, -12f), 0.9f)
        drawCircle(Color(0xFF83C96B), 1.1f, Offset(it * 3.4f, -12f))
        drawCircle(Color.White, 1.8f, Offset(it * 2f, -5.6f))
        drawCircle(Color(0xFF22331C), 1f, Offset(it * 2f, -5.4f))
    }
    drawPath(pfad { moveTo(-1.6f, -2.8f); quadraticTo(0f, -1.4f, 1.6f, -2.8f) }, Color(0xFF2F4E26), style = Stroke(0.6f, cap = StrokeCap.Round))
    drawOval(Color(0xFF8E7CE0), Offset(-18f, -2.4f), Size(36f, 10f))
    drawOval(Color(0xFFB9ABF5), Offset(-18f, -3.4f), Size(36f, 7.4f))
    for (i in -2..2) drawCircle(Color(0xFFFFE48A), 1.2f, Offset(i * 6.4f, 1.6f - i * i * 0.3f))
}

internal fun DrawScope.weltall(f: Flaeche) {
    val b = f.blatt.width
    val h = f.blatt.height
    val o = f.oben
    val u = f.u
    val z = Random(12)
    drawRect(Brush.verticalGradient(listOf(Color(0xFF1B1548), Color(0xFF3A2A7C), Color(0xFF6A3F9B), Color(0xFF33246E)), 0f, h), size = f.blatt)
    listOf(Offset(b * 0.2f, o * 0.3f) to Color(0xFF7E5BD6), Offset(b * 0.8f, o * 0.8f) to Color(0xFFC75BA8), Offset(b * 0.4f, h) to Color(0xFF4F7BE0)).forEach { (p, farbe) ->
        drawCircle(Brush.radialGradient(listOf(farbe.copy(alpha = 0.45f), Color.Transparent), p, b * 0.32f), b * 0.32f, p)
    }
    repeat(240) {
        val p = Offset(b * z.nextFloat(), if (it % 3 == 0) h - z.nextFloat() * f.unten else if (it % 3 == 1) z.nextFloat() * o else z.nextFloat() * h)
        drawCircle(Color.White.copy(alpha = 0.35f + z.nextFloat() * 0.6f), 0.35f + z.nextFloat() * z.nextFloat() * 1.3f, p)
    }
    fun stern(p: Offset, r: Float) = drawPath(pfad {
        moveTo(p.x, p.y - r)
        for (i in 0 until 4) { val w = i * 1.5708f; val c = p + rund(w - 0.785f, r * 0.22f); val e = p + rund(w, r); lineTo(c.x, c.y); lineTo(e.x, e.y) }
        close()
    }, Color(0xFFFFF0B3))
    listOf(0.27f to 0.2f, 0.71f to 0.16f, 0.05f to 0.88f, 0.96f to 0.12f, 0.25f to 0.8f).forEach { (x, y) -> stern(Offset(b * x, o * y), o * 0.055f) }
    val g = o / 74f
    planet(Offset(b * 0.095f, o * 0.45f), 15f * g, Color(0xFFFFC98A), Color(0xFFD9683F), Color(0xFFF7DDB0))
    planet(Offset(b * 0.2f, o * 0.66f), 5.4f * g, Color(0xFF9FE3E0), Color(0xFF2F8FA6), null)
    rakete(Offset(b * 0.88f, o * 0.44f), g * 0.95f, 38f)
    planet(Offset(b * 0.965f, o * 0.8f), 4.4f * g, Color(0xFFF7B3CF), Color(0xFFB34A86), null)
    // Unten: Mondoberfläche
    drawPath(
        pfad { moveTo(0f, h); lineTo(0f, h - 18f * u); cubicTo(b * 0.25f, h - 30f * u, b * 0.4f, h - 10f * u, b * 0.6f, h - 17f * u); cubicTo(b * 0.78f, h - 24f * u, b * 0.9f, h - 12f * u, b, h - 20f * u); lineTo(b, h); close() },
        Brush.verticalGradient(listOf(Color(0xFFD9D3EE), Color(0xFFA79CCB)), h - 26f * u, h),
    )
    listOf(0.08f to 7f, 0.31f to 9f, 0.52f to 6f, 0.68f to 9f, 0.93f to 7f).forEach { (x, r) ->
        drawOval(Color(0xFF8D82B8), Offset(b * x - r * u, h - 11f * u), Size(2 * r * u, r * 0.62f * u))
        drawOval(Color(0xFFB9AFDB), Offset(b * x - r * 0.86f * u, h - 9.8f * u), Size(1.72f * r * u, r * 0.44f * u))
    }
    astronaut(Offset(b * 0.17f, h - 38f * u), 0.92f * u, -12f)
    ufo(Offset(b * 0.8f, h - 39f * u), 1f * u)
    planet(Offset(b * 0.5f, h - 38f * u), 8f * u, Color(0xFF9FC8F7), Color(0xFF4A63C9), Color(0xFFCFE0FF))
}

// ---------------- Edel ----------------

internal fun DrawScope.edel(f: Flaeche) {
    val b = f.blatt.width
    val h = f.blatt.height
    drawRect(Color(0xFFFBF8F1), size = f.blatt)
    val gold = Brush.linearGradient(listOf(Color(0xFFC9A24F), Color(0xFFEBD59A), Color(0xFFB98B35), Color(0xFFE3C67F), Color(0xFFB5852F)), Offset.Zero, Offset(b, h))
    drawRect(gold, Offset(9f, 9f), Size(b - 18f, h - 18f), style = Stroke(1.1f))
    drawRect(gold, Offset(12.5f, 12.5f), Size(b - 25f, h - 25f), style = Stroke(0.45f))
    val salbei = Color(0xFF8FA189)
    val o = f.oben
    fun ecke() {
        val l = o * 1.2f
        zweig(Offset(7f, o * 0.42f), l * 0.98f, -2f, salbei, l * 0.17f, 0.75f, 9, 0.1f, spitz = false)
        zweig(Offset(9f, o * 0.3f), l * 0.72f, 34f, Color(0xFFB4C0AC), l * 0.16f, 0.75f, 7, 0.1f, spitz = false)
        zweig(Offset(9f, o * 0.42f), l * 0.95f, -22f, Color(0xFFC29A48), l * 0.12f, 0.95f, 9, 0.05f)
        zweig(Offset(9f, o * 0.34f), l * 0.62f, 14f, Color(0xFFC29A48), l * 0.1f, 0.95f, 8, 0.05f)
    }
    ecke()
    bei(Offset(b, 0f), spiegeln = true) { ecke() }
    // Zierlinie unter der Überschrift
    val y = o - 9f
    listOf(-1, 1).forEach { s -> drawLine(gold, Offset(b / 2 + s * 8f, y), Offset(b / 2 + s * b * 0.13f, y), 0.8f) }
    rotate(45f, Offset(b / 2, y)) { drawRect(gold, Offset(b / 2 - 2.4f, y - 2.4f), Size(4.8f, 4.8f)) }
    val u = f.unten
    if (u > 44f) {
        bei(Offset(b / 2, h - u * 0.42f)) {
            val l = min(b * 0.24f, u * 2.4f)
            for (s in listOf(false, true)) bei(Offset.Zero, spiegeln = s) {
                zweig(Offset(3f, 0f), l, 0f, salbei, u * 0.24f, 0.75f, 9, 0.06f, spitz = false)
                zweig(Offset(3f, 1f), l * 0.72f, -7f, Color(0xFFC29A48), u * 0.17f, 0.95f, 8, 0.05f)
            }
            drawCircle(gold, 2.6f, Offset.Zero)
        }
    }
}

// ---------------- Modern ----------------

private val MODERN_FARBEN = listOf(Color(0xFFF25F4C), Color(0xFFFFB627), Color(0xFF2A9D8F), Color(0xFF3D5A98), Color(0xFFF7A7A0), Color(0xFF9AD1C6))

/** Ein Feld aus einfachen Formen. */
private fun DrawScope.kachel(x: Float, y: Float, k: Float, art: Int, eins: Color, zwei: Color, grad: Int) {
    drawRect(eins, Offset(x, y), Size(k, k))
    rotate(grad * 90f, Offset(x + k / 2, y + k / 2)) {
        when (art) {
            0 -> drawArc(zwei, 0f, 90f, true, Offset(x - k, y - k), Size(2 * k, 2 * k))
            1 -> drawArc(zwei, 0f, 180f, true, Offset(x, y - k / 2), Size(k, k))
            2 -> drawCircle(zwei, k * 0.3f, Offset(x + k / 2, y + k / 2))
            3 -> drawPath(pfad { moveTo(x, y); lineTo(x + k, y); lineTo(x, y + k); close() }, zwei)
            4 -> for (i in 0 until 3) for (j in 0 until 3) drawCircle(zwei, k * 0.075f, Offset(x + k * (0.22f + i * 0.28f), y + k * (0.22f + j * 0.28f)))
            5 -> {
                drawArc(zwei, 0f, 90f, true, Offset(x - k, y - k), Size(2 * k, 2 * k))
                drawArc(eins, 0f, 90f, true, Offset(x - k * 0.62f, y - k * 0.62f), Size(1.24f * k, 1.24f * k))
                drawArc(zwei, 0f, 90f, true, Offset(x - k * 0.3f, y - k * 0.3f), Size(0.6f * k, 0.6f * k))
            }
            else -> for (i in 0 until 3) drawRect(zwei, Offset(x, y + k * (0.08f + i * 0.33f)), Size(k, k * 0.17f))
        }
    }
}

internal fun DrawScope.modern(f: Flaeche) {
    val b = f.blatt.width
    val h = f.blatt.height
    drawRect(Color(0xFFFBF7F0), size = f.blatt)
    val z = Random(f.monat.monthValue * 7 + 1)
    val grund = listOf(Color(0xFFF5EADB), Color(0xFFFFF3D6), Color(0xFFE3F1ED), Color(0xFFE4E9F4))
    fun feld(x: Float, y: Float, k: Float) {
        val eins = if (z.nextInt(3) == 0) MODERN_FARBEN[z.nextInt(6)] else grund[z.nextInt(4)]
        kachel(x, y, k, z.nextInt(7), eins, MODERN_FARBEN.filter { it != eins }.let { it[z.nextInt(it.size)] }, z.nextInt(4))
    }
    // Oben links und rechts zwei Reihen, die Mitte bleibt für die Überschrift
    val k = (f.oben - 14f) / 2
    val n = (b * 0.23f / k).toInt().coerceAtLeast(2)
    for (r in 0..1) for (i in 0 until n) if (r == 0 || i < n - 1) {
        feld(i * k, r * k, k)
        feld(b - (i + 1) * k, r * k, k)
    }
    val unten = f.unten - 14f
    if (unten > 8f) {
        val m = (b / unten).toInt()
        val breit = b / m
        for (i in 0 until m) feld(i * breit, h - breit, breit)
    }
}
