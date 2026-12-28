package de.gamingdoodz.familienzeit.ui.gruss

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// Designs für alle anderen Einladungen: vom Gartenfest bis zur Taufe. Raster und Bewegung wie in Festkarten.kt.

/** Abend im Garten: Lichterketten, Glühwürmchen, gedeckter Tisch unter Bäumen. */
internal fun DrawScope.gartenlichter(t: Float): Feld {
    himmel(listOf(Color(0xFF1B2A4E), Color(0xFF3A3F72), Color(0xFF24405A), Color(0xFF17323B)))
    sternenhimmel(t, 40, 110f, 12)
    schein(Offset(200f, 160f), 190f, Color(0x55FFB45C))
    val baum = Color(0xFF14282F)
    for ((x, g) in listOf(20f to 1.25f, 384f to 1.15f)) { drawRect(baum, Offset(x - 8f, 90f), Size(16f, 130f)); oval(baum, x, 70f, 62f * g, 48f * g); oval(baum, x + (if (x < 200f) 30f else -30f), 100f, 40f * g, 30f * g) }
    fun kette(a: Offset, b: Offset, tief: Float, n: Int, v: Float) {
        val k = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f + tief * 2f + welle(t, v) * 3f)
        linie(Color(0xFF0D1A20), 2f) { moveTo(a.x, a.y); quadraticTo(k.x, k.y, b.x, b.y) }
        for (i in 1 until n) {
            val u = i / n.toFloat()
            val p = Offset((1 - u) * (1 - u) * a.x + 2 * (1 - u) * u * k.x + u * u * b.x, (1 - u) * (1 - u) * a.y + 2 * (1 - u) * u * k.y + u * u * b.y)
            val hell = 0.72f + 0.28f * welle(t, i * 0.29f + v, 2)
            schein(Offset(p.x, p.y + 9f), 24f, Color(0xFFFFC766).copy(alpha = 0.6f * hell))
            drawRect(Color(0xFF0D1A20), Offset(p.x - 2.4f, p.y), Size(4.8f, 5f)); oval(Color(0xFFFFE9B0).dunkler(0.15f * (1 - hell)), p.x, p.y + 10f, 5.2f, 6.8f)
        }
    }
    kette(Offset(30f, 34f), Offset(372f, 30f), 24f, 11, 0f); kette(Offset(26f, 78f), Offset(376f, 82f), 20f, 9, 0.35f)
    // Tisch mit Tuch, Gläsern, Windlicht
    drawPath(form { moveTo(112f, 162f); lineTo(288f, 162f); lineTo(296f, 200f); lineTo(104f, 200f) }, Color(0xFFF3E6D2)); drawPath(form { moveTo(112f, 162f); lineTo(288f, 162f); lineTo(290f, 169f); lineTo(110f, 169f) }, Color.White)
    for (i in 0..5) drawPath(form { moveTo(118f + i * 30f, 170f); lineTo(132f + i * 30f, 170f); lineTo(131f + i * 31f, 200f); lineTo(115f + i * 31f, 200f) }, Color(0x22B5784A))
    fun glas(x: Float, f: Color) { drawPath(form { moveTo(x - 8f, 126f); lineTo(x + 8f, 126f); quadraticTo(x + 8f, 142f, x, 144f); quadraticTo(x - 8f, 142f, x - 8f, 126f) }, Color(0x88FFFFFF)); drawPath(form { moveTo(x - 8f, 132f); lineTo(x + 8f, 132f); quadraticTo(x + 7f, 142f, x, 143f); quadraticTo(x - 7f, 142f, x - 8f, 132f) }, f); linie(Color(0xAAFFFFFF), 1.8f) { moveTo(x, 144f); lineTo(x, 160f); moveTo(x - 6f, 161f); lineTo(x + 6f, 161f) } }
    glas(144f, Color(0xFFC0395A)); glas(256f, Color(0xFFF1C95B))
    oval(Color(0xFF8A5A3A), 226f, 160f, 14f, 4f); oval(Color(0xFFD98B4A), 226f, 154f, 11f, 6f)
    drawRoundRect(Color(0x55FFFFFF), Offset(186f, 128f), Size(28f, 34f), CornerRadius(5f)); drawRect(Color(0xFFF7E9D0), Offset(194f, 146f), Size(12f, 15f)); flamme(Offset(200f, 146f), 15f, t, 0.1f)
    oval(Color(0xFF8A5A3A), 172f, 160f, 13f, 4f); for (i in 0..3) drawCircle(listOf(Color(0xFF8FB84A), Color(0xFFC0395A))[i % 2], 5f, Offset(164f + i * 5.5f, 155f - i % 2 * 4f))
    // Wiese
    huegel(204f, 196f, 204f, Color(0xFF12282C))
    treiben(t, 14, 83, 205f, steigend = true) { m, g, i, a -> if (m.y > 110f) { schein(m, 9f * g, Color(0xFFFFE27A).copy(alpha = a * 0.8f * blinken(t, i * 0.2f))); drawCircle(Color(0xFFFFF3B8).copy(alpha = a), 1.8f * g, m) } }
    return Feld(Farben(Color(0xFFFFD48A), Color(0xFFFFF3DC), Color(0xFFF2EAE0), Color(0xFFFFD48A)), 206f, 488f)
}

/** Discokugel über der Tanzfläche. */
internal fun DrawScope.tanzflaeche(t: Float): Feld {
    himmel(listOf(Color(0xFF2A0F4A), Color(0xFF45186B), Color(0xFF240C44)))
    val m = Offset(200f, 106f)
    val licht = listOf(Color(0xFFFF4FA3), Color(0xFF44D7FF), Color(0xFFFFD24A), Color(0xFF8CF56B), Color(0xFFB57BFF))
    for (i in 0..9) rotate(i * 36f + welle(t, i * 0.1f) * 7f, pivot = m) { drawPath(form { moveTo(m.x, m.y); lineTo(m.x - 34f, m.y + 420f); lineTo(m.x + 34f, m.y + 420f) }, Brush.radialGradient(listOf(licht[i % 5].copy(alpha = 0.42f), licht[i % 5].copy(alpha = 0.02f)), center = m, radius = 300f)) }
    drawLine(Color(0xFFD9D2E6), Offset(200f, 0f), Offset(200f, 44f), 3f)
    val r = 66f
    schein(m, 110f, Color(0x66FFFFFF))
    val kugel = Path().apply { addOval(Rect(m, r)) }
    drawPath(kugel, Color(0xFF7C7394))
    clipPath(kugel) {
        val reihen = 11
        for (j in 0 until reihen) {
            val b0 = -PI.toFloat() / 2f + j * PI.toFloat() / reihen; val b1 = b0 + PI.toFloat() / reihen
            for (i in -1..12) {
                // Kacheln wandern um die Kugel, nach zwei Kacheln sieht sie wieder gleich aus
                val l0 = -PI.toFloat() / 2f + (i + 2f * t - 1f) * PI.toFloat() / 12f; val l1 = l0 + PI.toFloat() / 12f
                if (l1 <= -PI / 2 || l0 >= PI / 2) continue
                fun p(l: Float, b: Float) = Offset(m.x + sin(l.coerceIn(-1.571f, 1.571f)) * cos(b) * r, m.y + sin(b) * r)
                val a = p(l0, b0); val c = p(l1, b0); val d = p(l1, b1); val e = p(l0, b1)
                val feld = ((i % 2 + 2) % 2) + j * 2
                val glanz = (0.5f + 0.5f * sin(feld * 2.4f + KREIS * t)) * cos((l0 + l1) / 2f)
                val f = if (feld % 5 == 0) licht[j % 5].heller(0.35f) else Color(0xFFCFC8E2).dunkler(0.45f * (1 - glanz))
                drawPath(form { moveTo(a.x + 0.7f, a.y + 0.7f); lineTo(c.x - 0.7f, c.y + 0.7f); lineTo(d.x - 0.7f, d.y - 0.7f); lineTo(e.x + 0.7f, e.y - 0.7f) }, f)
            }
        }
        drawCircle(Brush.radialGradient(listOf(Color(0x99FFFFFF), Color(0x00FFFFFF)), center = Offset(m.x - 24f, m.y - 26f), radius = 40f), 40f, Offset(m.x - 24f, m.y - 26f))
        drawCircle(Brush.radialGradient(listOf(Color(0x00000000), Color(0x661A0833)), center = Offset(m.x - 12f, m.y - 14f), radius = r * 1.35f), r, m)
    }
    drawRoundRect(Color(0xFFD9D2E6), Offset(190f, 34f), Size(20f, 9f), CornerRadius(3f))
    for ((i, p) in listOf(Offset(158f, 66f), Offset(246f, 88f), Offset(186f, 154f), Offset(70f, 60f), Offset(330f, 64f), Offset(92f, 160f), Offset(312f, 164f)).withIndex()) funkeln(p, (15f - i % 3 * 4f) * blinken(t, i * 0.23f), Color.White)
    treiben(t, 26, 91, 196f) { q, g, i, a -> drawCircle(licht[i % 5].copy(alpha = a * 0.8f), 4f * g, q) }
    return Feld(Farben(Color(0xFFFFD24A), Color.White, Color(0xFFF0E6FA), Color(0xFFFF8FC6)), 196f, 488f)
}

/** Schiefertafel im Holzrahmen, mit Kreide gemalt. */
internal fun DrawScope.kreidetafel(t: Float): Feld {
    drawRect(Color(0xFFB07B47), size = Size(W, H))
    for (i in 0..24) drawLine(Color(0xFF8F5F32).copy(alpha = 0.35f), Offset(0f, i * 21f + 3f), Offset(W, i * 21f + 7f), 1.4f)
    drawRoundRect(Color(0xFF7A4E27), Offset(16f, 16f), Size(368f, 468f), CornerRadius(8f)); drawRoundRect(Color(0xFF2C3B38), Offset(20f, 20f), Size(360f, 460f), CornerRadius(6f))
    val r = Random(14)
    // verwischte Kreide
    repeat(9) { oval(Color.White.copy(alpha = 0.022f), 60f + r.nextFloat() * 280f, 50f + r.nextFloat() * 400f, 90f, 26f) }
    val k = Color(0xFFF6F3EA); val gelb = Color(0xFFFFE08A); val rosa = Color(0xFFFFB3C4); val blau = Color(0xFFA6DCF2); val gruen = Color(0xFFBFE6A8)
    fun w(v: Float) = welle(t, v)
    // Wimpelkette
    linie(k, 2f) { moveTo(20f, 40f); quadraticTo(200f, 92f, 380f, 40f) }
    for (i in 0..8) { val u = (i + 0.5f) / 9f; val x = 20f + u * 360f; val y = 40f + 104f * u * (1 - u); val f = listOf(rosa, gelb, blau, gruen)[i % 4]; val p = form { moveTo(x - 13f, y); lineTo(x + 13f, y); lineTo(x + w(i * 0.13f) * 3f, y + 26f) }; drawPath(p, f.copy(alpha = 0.32f)); drawPath(p, f, style = Stroke(2f)) }
    // Sonne, Glas, Torte, Noten, Herz
    rotate(t * 45f, pivot = Offset(74f, 132f)) { for (i in 0..7) rotate(i * 45f, pivot = Offset(74f, 132f)) { linie(gelb, 2.6f) { moveTo(74f, 106f); lineTo(74f, 97f) } } }; drawCircle(gelb.copy(alpha = 0.28f), 19f, Offset(74f, 132f)); drawCircle(gelb, 19f, Offset(74f, 132f), style = Stroke(2.6f))
    rotate(w(0.1f) * 5f, pivot = Offset(140f, 178f)) { val g = form { moveTo(122f, 112f); lineTo(158f, 112f); lineTo(140f, 142f) }; drawPath(g, blau.copy(alpha = 0.3f)); drawPath(g, k, style = Stroke(2.6f)); linie(k, 2.6f) { moveTo(140f, 142f); lineTo(140f, 172f); moveTo(128f, 173f); lineTo(152f, 173f) }; linie(rosa, 2.6f) { moveTo(148f, 124f); lineTo(163f, 98f) }; drawCircle(gruen, 5f, Offset(131f, 112f)) }
    drawPath(form { moveTo(178f, 176f); lineTo(178f, 144f); lineTo(240f, 144f); lineTo(240f, 176f) }, rosa.copy(alpha = 0.26f)); linie(k, 2.6f) { moveTo(178f, 176f); lineTo(178f, 144f); lineTo(240f, 144f); lineTo(240f, 176f); moveTo(170f, 177f); lineTo(248f, 177f) }; linie(rosa, 2.6f) { moveTo(178f, 152f); for (i in 0..3) quadraticTo(186f + i * 15.5f, 166f, 193.5f + i * 15.5f, 152f) }
    for ((i, x) in listOf(194f, 209f, 224f).withIndex()) { linie(listOf(gelb, blau, gruen)[i], 3f) { moveTo(x, 144f); lineTo(x, 126f) }; val f = 1f + 0.15f * welle(t, i * 0.3f, 3); linie(gelb, 2.2f) { moveTo(x, 122f); quadraticTo(x - 6f, 115f, x, 122f - 14f * f); quadraticTo(x + 6f, 115f, x, 122f) } }
    translate(0f, w(0.3f) * 4f) { linie(blau, 3f) { moveTo(276f, 162f); lineTo(276f, 124f); lineTo(302f, 117f); lineTo(302f, 154f) }; oval(blau, 270f, 163f, 7.5f, 5.5f); oval(blau, 296f, 155f, 7.5f, 5.5f) }
    val h = 1f + 0.06f * welle(t, 0f, 2); drawPath(herzPfad(Offset(338f, 140f), 20f * h), rosa.copy(alpha = 0.3f)); drawPath(herzPfad(Offset(338f, 140f), 20f * h), rosa, style = Stroke(2.6f))
    for ((i, p) in listOf(Offset(106f, 92f), Offset(248f, 104f), Offset(322f, 100f), Offset(50f, 170f), Offset(354f, 178f)).withIndex()) drawPath(sternPfad(p, 7f * blinken(t, i * 0.2f)), gelb, style = Stroke(1.8f))
    // Kreidestaub: feine dunkle Körner lassen die Striche rau wirken
    val s = Random(15); repeat(900) { drawCircle(Color(0xFF2C3B38), 0.55f + s.nextFloat() * 0.5f, Offset(24f + s.nextFloat() * 352f, 28f + s.nextFloat() * 158f)) }
    return Feld(Farben(gelb, k, Color(0xFFE8E6DC), rosa), 190f, 472f, 326f)
}

/** Alte Eintrittskarte mit Zackenrand und Strahlen. */
internal fun DrawScope.eintrittskarte(t: Float): Feld {
    drawRect(Color(0xFF1F5E63), size = Size(W, H))
    val m = Offset(200f, 126f)
    clipPath(Path().apply { addRect(Rect(0f, 0f, W, H)) }) { rotate(t * 30f, pivot = m) { for (i in 0..11) rotate(i * 30f, pivot = m) { drawPath(form { moveTo(m.x, m.y); lineTo(m.x - 60f, m.y - 480f); lineTo(m.x + 60f, m.y - 480f) }, Color(0xFF276D72)) } } }
    val karte = Path().apply {
        moveTo(26f, 20f)
        for (i in 0..11) { val x = 26f + i * 29f; quadraticTo(x + 14.5f, 34f, x + 29f, 20f) }
        lineTo(374f, 186f); quadraticTo(358f, 200f, 374f, 214f); lineTo(374f, 480f)
        for (i in 0..11) { val x = 374f - i * 29f; quadraticTo(x - 14.5f, 466f, x - 29f, 480f) }
        lineTo(26f, 214f); quadraticTo(42f, 200f, 26f, 186f); close()
    }
    translate(4f, 6f) { drawPath(karte, Color(0x55000000)) }
    drawPath(karte, Color(0xFFFCEFD6))
    clipPath(karte) {
        drawRect(Color(0xFFE2533B), Offset(26f, 0f), Size(348f, 200f))
        rotate(-t * 30f, pivot = m) { for (i in 0..11) rotate(i * 30f + 15f, pivot = m) { drawPath(form { moveTo(m.x, m.y); lineTo(m.x - 48f, m.y - 360f); lineTo(m.x + 48f, m.y - 360f) }, Color(0xFFF07A4E)) } }
        drawRect(Color(0xFFFCEFD6), Offset(26f, 200f), Size(348f, 300f))
    }
    drawLine(Color(0xFFB9402B), Offset(46f, 200f), Offset(354f, 200f), 2.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 7f)))
    drawPath(karte, Color(0x33B9402B), style = Stroke(1.5f))
    // Stern im Kreis
    drawCircle(Color(0xFFFCEFD6), 64f, m); drawCircle(Color(0xFF1F5E63), 57f, m)
    for (i in 0..19) { val w = i * KREIS / 20f; val an = 0.55f + 0.45f * welle(t, i / 2f, 2); drawCircle(Color(0xFFFFE08A).copy(alpha = an), 3f, Offset(m.x + cos(w) * 60.5f, m.y + sin(w) * 60.5f)) }
    rotate(welle(t) * 8f, pivot = m) { drawPath(sternPfad(m, 40f), Color(0xFFFFC94A)); drawPath(sternPfad(m, 24f), Color(0xFFFFE08A)) }
    for ((i, p) in listOf(Offset(82f, 70f), Offset(318f, 70f), Offset(76f, 160f), Offset(324f, 160f)).withIndex()) drawPath(sternPfad(p, 13f * blinken(t, i * 0.25f)), Color(0xFFFFE08A))
    return Feld(Farben(Color(0xFFC2452D), Color(0xFF1F5E63), Color(0xFF3F3A34), Color(0xFFC2452D)), 206f, 464f, 312f)
}

/** Große bunte Formen, modern und ohne Motiv. */
internal fun DrawScope.bunteFormen(t: Float): Feld {
    drawRect(Color(0xFFFFF8EE), size = Size(W, H))
    val koralle = Color(0xFFF26B5B); val senf = Color(0xFFF5B841); val petrol = Color(0xFF1F7A78); val rosa = Color(0xFFF7B7C3); val nacht = Color(0xFF27365E)
    drawCircle(koralle, 78f, Offset(70f + welle(t) * 4f, 62f)); drawCircle(senf, 48f, Offset(330f, 148f + welle(t, 0.3f) * 5f))
    rotate(welle(t, 0.2f) * 4f, pivot = Offset(290f, 50f)) { drawRoundRect(petrol, Offset(216f, 10f), Size(160f, 66f), CornerRadius(33f)) }
    drawArc(nacht, 180f + welle(t) * 6f, 180f, true, Offset(120f, 96f), Size(150f, 150f))
    drawCircle(rosa, 34f, Offset(36f, 172f)); drawArc(Color(0xFFFFF8EE), 0f, 180f, true, Offset(46f, 44f), Size(56f, 56f))
    for (j in 0..3) for (i in 0..4) drawCircle(koralle, 2.8f, Offset(292f + i * 13f, 90f + j * 13f - 6f))
    linie(senf, 7f) { moveTo(126f, 40f); for (i in 0..3) { quadraticTo(134f + i * 18f, 22f + welle(t, i * 0.2f) * 3f, 144f + i * 18f, 40f); if (i < 3) quadraticTo(144f + i * 18f, 40f, 144f + i * 18f, 40f) } }
    for (i in 0..3) drawLine(Color(0xFFFFF8EE), Offset(236f + i * 26f, 26f), Offset(224f + i * 26f, 60f), 5f, StrokeCap.Round)
    drawCircle(koralle, 15f, Offset(196f, 142f)); drawCircle(Color(0xFFFFF8EE), 7f, Offset(330f, 148f + welle(t, 0.3f) * 5f))
    drawRect(Color(0xFFFFF8EE), Offset(0f, 206f), Size(W, 60f))
    rotate(t * 90f, pivot = Offset(92f, 152f)) { drawRoundRect(petrol, Offset(78f, 138f), Size(28f, 28f), CornerRadius(5f)) }
    drawPath(form { moveTo(-5f, 505f); lineTo(-5f, 460f); quadraticTo(36f, 462f, 40f, 505f) }, senf); drawCircle(rosa, 30f, Offset(400f, 494f))
    return Feld(Farben(Color(0xFFD1493A), nacht, Color(0xFF3C4258), petrol), 210f, 488f)
}

/** Eukalyptuszweige rahmen den Text, wie mit Wasserfarbe. */
internal fun DrawScope.grueneZweige(t: Float): Feld {
    drawRect(Color(0xFFFFFDF8), size = Size(W, H))
    val r = Random(4); repeat(110) { drawCircle(Color(0xFF8A7A66).copy(alpha = 0.06f), 0.6f + r.nextFloat() * 0.8f, Offset(r.nextFloat() * W, r.nextFloat() * H)) }
    val toene = listOf(Color(0xFF8FB39A), Color(0xFF6F9A84), Color(0xFFB4CDB4), Color(0xFF5F8A78), Color(0xFFA3BFA0))
    fun zweig(a: Offset, winkel: Float, l: Float, seed: Int, biegung: Float, rund: Boolean) {
        val z = Random(seed); var w = winkel * PI.toFloat() / 180f; var p = a; val n = (l / 15f).toInt()
        val wind = welle(t, seed * 0.13f) * 0.018f
        for (i in 0..n) {
            val q = Offset(p.x + cos(w) * 15f, p.y + sin(w) * 15f)
            drawLine(Color(0xFF7C9A7E), p, q, 2.2f - 1.4f * i / n, StrokeCap.Round)
            val g = (1f - 0.55f * i / n) * (if (rund) 15f else 27f)
            for (s in listOf(-1f, 1f)) {
                val f = toene[z.nextInt(5)].copy(alpha = 0.62f + z.nextFloat() * 0.25f)
                val grad = w * 180f / PI.toFloat() + s * (48f + z.nextFloat() * 14f) + welle(t, i * 0.09f + seed) * 2.5f
                if (rund) rotate(grad, pivot = q) { oval(f, q.x + g, q.y, g, g * 0.82f); drawLine(Color.White.copy(alpha = 0.5f), q, Offset(q.x + g * 1.7f, q.y), 0.9f) } else blattGruen(q, g, grad, f)
            }
            p = q; w += biegung + wind
        }
    }
    zweig(Offset(196f, 40f), 172f, 170f, 3, -0.055f, true); zweig(Offset(204f, 40f), 8f, 170f, 5, 0.055f, true)
    zweig(Offset(190f, 48f), 158f, 120f, 7, -0.09f, false); zweig(Offset(210f, 48f), 22f, 120f, 9, 0.09f, false)
    zweig(Offset(150f, 494f), 184f, 130f, 11, 0.09f, true); zweig(Offset(250f, 494f), -4f, 130f, 13, -0.09f, true)
    val rose = Color(0xFFF2C6BC)
    for ((p, g) in listOf(Offset(200f, 50f) to 27f, Offset(158f, 40f) to 17f, Offset(242f, 40f) to 17f)) {
        for (j in 0..2) for (i in 0..6) { val w = i * KREIS / 7f + j * 0.45f; val d = g * (0.62f - j * 0.2f); drawCircle(rose.heller(0.35f - j * 0.12f).copy(alpha = 0.92f), g * (0.46f - j * 0.09f), Offset(p.x + cos(w) * d, p.y + sin(w) * d)) }
        drawCircle(rose.dunkler(0.12f), g * 0.17f, p)
    }
    for ((i, p) in listOf(Offset(122f, 64f), Offset(278f, 64f), Offset(176f, 78f), Offset(226f, 80f), Offset(94f, 30f), Offset(306f, 30f)).withIndex()) drawCircle(Color(0xFFD9A98C), 3.6f + i % 2, p)
    val gold = Color(0xFFB98A4A)
    for ((i, p) in listOf(Offset(66f, 190f), Offset(334f, 190f), Offset(50f, 340f), Offset(350f, 340f)).withIndex()) funkeln(p, 7f * blinken(t, i * 0.25f), gold.copy(alpha = 0.5f))
    return Feld(Farben(Color(0xFFA0743A), Color(0xFF3F6654), Color(0xFF4A5049), Color(0xFFA0743A)), 112f, 452f)
}

/** Weiße Taube mit Ölzweig im Licht, für Taufe, Kommunion und Konfirmation. */
internal fun DrawScope.taube(t: Float): Feld {
    himmel(listOf(Color(0xFF9CCBE8), Color(0xFFD5EAF6), Color(0xFFFBFDFE)))
    val m = Offset(200f, 100f)
    for (i in 0..15) rotate(i * 22.5f + t * 22.5f, pivot = m) { drawPath(form { moveTo(m.x, m.y); lineTo(m.x - 13f, m.y - 330f); lineTo(m.x + 13f, m.y - 330f) }, Brush.radialGradient(listOf(Color(0x77FFFFFF), Color(0x00FFFFFF)), center = m, radius = 220f)) }
    schein(m, 130f, Color(0xDDFFF7DD))
    val weiss = Color.White; val grau = Color(0xFFDCE6EE)
    translate(0f, welle(t) * 4f) {
        val schlag = welle(t, 0f, 2) * 9f
        fun fluegel(grad: Float, farbe: Color, g: Float) = rotate(grad, pivot = Offset(206f, 108f)) { for (i in 0..5) rotate(-i * 11f, pivot = Offset(206f, 108f)) { drawPath(form { val l = (104f - i * 9f) * g; moveTo(198f, 110f); quadraticTo(206f + l * 0.5f, 86f, 206f + l, 100f); quadraticTo(206f + l * 0.6f, 120f, 204f, 118f) }, if (i % 2 == 0) farbe else farbe.dunkler(0.035f)); drawPath(Path().apply { val l = (104f - i * 9f) * g; moveTo(204f, 117f); quadraticTo(206f + l * 0.6f, 119f, 206f + l, 100f) }, Color(0x559FB6C8), style = Stroke(1f)) } }
        fluegel(-62f - schlag, grau, 0.9f)
        // Schwanz, Körper, Kopf
        for (i in 0..4) rotate(-14f + i * 9f, pivot = Offset(236f, 124f)) { drawPath(form { moveTo(230f, 120f); lineTo(290f, 116f); quadraticTo(298f, 124f, 288f, 131f); lineTo(230f, 128f) }, if (i % 2 == 0) weiss else grau) }
        drawPath(form { moveTo(150f, 92f); cubicTo(168f, 84f, 186f, 106f, 208f, 102f); cubicTo(232f, 100f, 246f, 112f, 246f, 126f); cubicTo(224f, 148f, 176f, 146f, 160f, 124f); cubicTo(152f, 114f, 146f, 104f, 150f, 92f) }, weiss)
        drawCircle(weiss, 16f, Offset(154f, 90f))
        drawPath(form { moveTo(141f, 85f); lineTo(126f, 92f); lineTo(141f, 95f) }, Color(0xFFF0B04A)); drawCircle(Dunkel, 2.6f, Offset(149f, 86f))
        // Ölzweig
        rotate(welle(t, 0.2f) * 5f, pivot = Offset(128f, 92f)) { linie(Color(0xFF6E9A5E), 2f) { moveTo(132f, 92f); quadraticTo(112f, 100f, 100f, 122f) }; for ((i, p) in listOf(Offset(120f, 97f), Offset(111f, 105f), Offset(104f, 115f)).withIndex()) { blattGruen(p, 17f, 175f - i * 12f, Color(0xFF86B374)); blattGruen(p, 17f, 70f - i * 6f, Color(0xFF6E9A5E)) } }
        fluegel(-104f + schlag, weiss, 1f)
    }
    for ((i, p) in listOf(Offset(56f, 64f), Offset(346f, 60f), Offset(80f, 170f), Offset(328f, 176f), Offset(300f, 34f)).withIndex()) funkeln(p, (12f - i % 2 * 4f) * blinken(t, i * 0.27f), Color(0xFFE3B65A))
    drawPath(form { moveTo(-5f, 505f); lineTo(-5f, 478f); quadraticTo(100f, 466f + welle(t) * 3f, 200f, 480f); quadraticTo(300f, 494f - welle(t) * 3f, 405f, 476f); lineTo(405f, 505f) }, Color(0x559CCBE8))
    return Feld(Farben(Color(0xFFA57A2A), Color(0xFF2C5F86), Color(0xFF3F4E5A), Color(0xFFA57A2A)), 196f, 478f)
}

/** Kaffeetafel: Torte auf dem Ständer, Kanne und Tasse auf der Tischdecke. */
internal fun DrawScope.kaffeetafel(t: Float): Feld {
    drawRect(Color(0xFFFBE9E3), size = Size(W, H))
    for (i in 0..13) drawRect(Color(0xFFF7DCD4), Offset(i * 30f, 0f), Size(15f, 176f))
    drawRect(Color(0xFFFFFBF6), Offset(0f, 168f), Size(W, H))
    // Spitzenkante
    for (i in 0..16) { drawCircle(Color(0xFFFFFBF6), 14f, Offset(i * 25f, 168f)); drawCircle(Color(0xFFF7DCD4), 3f, Offset(i * 25f, 163f)) }
    for (y in 0..14) for (x in 0..18) if ((x + y) % 2 == 0) drawCircle(Color(0xFFD9738A).copy(alpha = 0.06f), 2.4f, Offset(x * 23f, 212f + y * 21f))
    val rose = Color(0xFFD9738A)
    // Tortenständer
    drawPath(form { moveTo(192f, 158f); lineTo(208f, 158f); lineTo(214f, 182f); lineTo(186f, 182f) }, Color(0xFFDDE8EA)); oval(Color(0xFFDDE8EA), 200f, 183f, 32f, 6f); oval(Color(0xFFCBD9DC), 200f, 156f, 78f, 9f); oval(Color(0xFFEFF6F7), 200f, 153f, 78f, 9f)
    drawPath(form { moveTo(142f, 150f); lineTo(142f, 92f); lineTo(258f, 92f); lineTo(258f, 150f); quadraticTo(200f, 160f, 142f, 150f) }, Color(0xFFFFF3E0)); drawRect(Color(0xFFD9A066), Offset(142f, 114f), Size(116f, 8f)); drawRect(rose.copy(alpha = 0.6f), Offset(142f, 122f), Size(116f, 5f))
    oval(Color(0xFFFFFFFF), 200f, 92f, 58f, 11f); drawPath(form { moveTo(142f, 90f); lineTo(258f, 90f); lineTo(258f, 100f); for (i in 7 downTo 0) quadraticTo(142f + i * 14.5f + 7f, 100f + (if (i % 2 == 0) 20f else 12f), 142f + i * 14.5f, 100f) }, Color.White)
    for (i in 0..4) { val x = 156f + i * 22f; drawPath(herzPfad(Offset(x, 80f), 9f), Color(0xFFD9434E)); for (g in listOf(-1f, 1f)) blattGruen(Offset(x, 73f), 7f, -90f + g * 50f, Gruen); drawCircle(Color.White, 0.9f, Offset(x - 3f, 78f)); drawCircle(Color.White, 0.9f, Offset(x + 3f, 80f)) }
    // Kanne
    val blau = Color(0xFF5B8FA8)
    linie(blau, 7f) { moveTo(76f, 112f); cubicTo(108f, 108f, 108f, 150f, 78f, 152f) }
    drawPath(form { moveTo(38f, 108f); quadraticTo(16f, 108f, 12f, 88f); lineTo(22f, 84f); quadraticTo(26f, 96f, 38f, 92f) }, blau)
    drawPath(form { moveTo(36f, 92f); lineTo(80f, 92f); cubicTo(92f, 126f, 94f, 160f, 82f, 178f); lineTo(34f, 178f); cubicTo(22f, 160f, 24f, 126f, 36f, 92f) }, blau); oval(blau.dunkler(0.12f), 58f, 90f, 23f, 7f); drawCircle(blau.dunkler(0.12f), 5f, Offset(58f, 80f))
    blume(Offset(58f, 138f), 15f, Color.White, Gelb, 6, 10f)
    for (i in 0..2) linie(Color(0xFFB9A6A0).copy(alpha = 0.45f), 3f) { val w = welle(t, i * 0.3f) * 4f; moveTo(8f + i * 8f, 76f); quadraticTo(1f + i * 8f + w, 62f, 9f + i * 8f + w, 48f - i * 4f) }
    // Tasse
    oval(Color(0xFFCBD9DC), 336f, 180f, 42f, 8f); oval(Color.White, 336f, 177f, 42f, 8f); linie(rose, 6f) { moveTo(362f, 142f); cubicTo(386f, 138f, 382f, 166f, 356f, 164f) }
    drawPath(form { moveTo(308f, 134f); lineTo(364f, 134f); cubicTo(364f, 164f, 352f, 176f, 336f, 176f); cubicTo(320f, 176f, 308f, 164f, 308f, 134f) }, rose); oval(rose.heller(0.3f), 336f, 134f, 28f, 6.5f); oval(Color(0xFF6B4028), 336f, 135f, 24f, 4.8f); drawPath(herzPfad(Offset(336f, 153f), 8f), Color.White)
    for (i in 0..2) linie(Color(0xFFB9A6A0).copy(alpha = 0.5f), 3.4f) { val x = 324f + i * 12f; val w = welle(t, 0.2f + i * 0.3f) * 5f; moveTo(x, 122f); cubicTo(x - 8f + w, 108f, x + 8f + w, 98f, x + w, 82f) }
    return Feld(Farben(Color(0xFFB9506A), Color(0xFF8A2F4A), Color(0xFF54403C), Color(0xFF3F7891)), 204f, 488f)
}

/** Teller mit Besteck, Kerze und Zweig, von oben gesehen. */
internal fun DrawScope.gedeckterTisch(t: Float): Feld {
    drawRect(Color(0xFF2F4F4A), size = Size(W, H))
    for (i in 0..20) { drawLine(Color.White.copy(alpha = 0.025f), Offset(i * 20f, 0f), Offset(i * 20f, H), 6f); drawLine(Color.White.copy(alpha = 0.02f), Offset(0f, i * 25f), Offset(W, i * 25f), 6f) }
    val gold = Color(0xFFE3BE78); val m = Offset(200f, 106f)
    drawCircle(Color(0x44000000), 88f, Offset(203f, 111f)); drawCircle(Color(0xFFF8F3E8), 86f, m); drawCircle(gold, 82f, m, style = Stroke(2f)); drawCircle(Color(0xFFE6DDCB), 58f, m, style = Stroke(3f)); drawCircle(Color.White, 56f, m)
    // Serviette mit Zweig
    rotate(-18f + welle(t) * 2f, pivot = m) { drawPath(form { moveTo(172f, 72f); lineTo(228f, 72f); lineTo(216f, 142f); lineTo(184f, 142f) }, Color(0xFFD9A08A)); drawLine(Color(0x33000000), Offset(200f, 72f), Offset(200f, 142f), 1.4f); drawRoundRect(gold, Offset(178f, 110f), Size(44f, 9f), CornerRadius(4f)); linie(Color(0xFF6E8F62), 2.4f) { moveTo(200f, 142f); quadraticTo(204f, 100f, 196f, 62f) }; for (i in 0..5) for (s in listOf(-1f, 1f)) blattGruen(Offset(200f, 134f - i * 12f), 21f - i * 1.6f, -90f + s * 48f + welle(t, i * 0.1f) * 3f, if (i % 2 == 0) Color(0xFF7FA672) else Color(0xFF9BBE8A)) }
    // Gabel links, Messer rechts
    val silber = Brush.linearGradient(listOf(Color(0xFFF6E3B4), Color(0xFFC99A4E), Color(0xFFF6E3B4)), start = Offset(0f, 30f + 60f * t), end = Offset(0f, 210f))
    drawPath(Path().apply { for (i in 0..3) { moveTo(74f + i * 7f, 38f); lineTo(74f + i * 7f, 66f) }; moveTo(74f, 64f); quadraticTo(74f, 82f, 84.5f, 84f); quadraticTo(95f, 82f, 95f, 64f); moveTo(84.5f, 84f); lineTo(84.5f, 176f) }, silber, style = Stroke(4.4f, cap = StrokeCap.Round))
    drawPath(form { moveTo(310f, 38f); quadraticTo(328f, 66f, 322f, 110f); lineTo(311f, 110f) }, silber); drawPath(Path().apply { moveTo(315f, 108f); lineTo(315f, 176f) }, silber, style = Stroke(7f, cap = StrokeCap.Round))
    // Kerzen und Glas
    for ((i, p) in listOf(Offset(38f, 60f), Offset(362f, 58f), Offset(40f, 164f), Offset(364f, 168f)).withIndex()) { schein(p, 40f, Color(0xFFFFC766).copy(alpha = 0.45f + 0.15f * welle(t, i * 0.27f, 2))); drawCircle(Color(0xFFF7EBD2), 12f, p); drawCircle(gold, 12f, p, style = Stroke(2f)); drawCircle(Color(0xFFFFE08A), 4.5f + welle(t, i * 0.3f, 3), p) }
    return Feld(Farben(gold, Color(0xFFFFF6E2), Color(0xFFEDE8DC), gold), 206f, 488f)
}

/** Kleines Haus mit Licht in den Fenstern, davor Umzugskisten. */
internal fun DrawScope.neuesZuhause(t: Float): Feld {
    himmel(listOf(Color(0xFFFFD9A8), Color(0xFFFFECD0), Color(0xFFFFF8EC)))
    drawCircle(Color(0xFFFFC36B), 26f, Offset(330f, 52f)); schein(Offset(330f, 52f), 70f, Color(0x88FFD98A))
    huegel(196f, 172f, 190f, Color(0xFFB9D59A))
    for ((x, g) in listOf(44f to 1f, 368f to 0.85f)) { drawRect(Color(0xFF8A6242), Offset(x - 4f, 140f), Size(8f, 48f)); drawCircle(Color(0xFF7DAE6B), 30f * g, Offset(x + welle(t, x / 400f) * 2f, 122f)); drawCircle(Color(0xFF8FBE7B), 20f * g, Offset(x - 8f, 112f)) }
    // Schornstein mit Herzchen als Rauch
    drawRect(Color(0xFFB0533E), Offset(238f, 44f), Size(20f, 40f)); drawRect(Color(0xFF8F3F2D), Offset(234f, 40f), Size(28f, 7f))
    for (i in 0..2) { val p = (i + t) / 3f; drawPath(herzPfad(Offset(248f + welle(p, 0.1f) * 9f, 34f - p * 42f), 5f + p * 7f), Color(0xFFE2606E).copy(alpha = 0.95f * (1f - p))) }
    drawRect(Color(0xFFFFF6EA), Offset(118f, 98f), Size(164f, 92f)); drawRect(Color(0xFFEFDFC8), Offset(118f, 98f), Size(164f, 8f))
    drawPath(form { moveTo(100f, 104f); lineTo(200f, 34f); lineTo(300f, 104f); lineTo(290f, 112f); lineTo(200f, 50f); lineTo(110f, 112f) }, Color(0xFFC9583F)); drawPath(form { moveTo(118f, 106f); lineTo(200f, 50f); lineTo(282f, 106f) }, Color(0xFFD96B50))
    drawCircle(Color(0xFFFFD36B), 12f, Offset(200f, 84f)); drawCircle(Color(0xFFFFF6EA), 12f, Offset(200f, 84f), style = Stroke(3.4f)); drawLine(Color(0xFFFFF6EA), Offset(188f, 84f), Offset(212f, 84f), 2f); drawLine(Color(0xFFFFF6EA), Offset(200f, 72f), Offset(200f, 96f), 2f)
    for ((i, x) in listOf(132f, 236f).withIndex()) { val an = 0.85f + 0.15f * welle(t, i * 0.4f); drawRoundRect(Color(0xFFFFCF66).dunkler(0.2f * (1 - an)), Offset(x, 120f), Size(32f, 34f), CornerRadius(3f)); drawRoundRect(Color(0xFF3F7A8C), Offset(x, 120f), Size(32f, 34f), CornerRadius(3f), style = Stroke(3f)); drawLine(Color(0xFF3F7A8C), Offset(x + 16f, 120f), Offset(x + 16f, 154f), 2.2f); drawLine(Color(0xFF3F7A8C), Offset(x, 137f), Offset(x + 32f, 137f), 2.2f); drawRect(Color(0xFF9A5A3A), Offset(x - 3f, 155f), Size(38f, 7f)); for (j in 0..3) blume(Offset(x + 2f + j * 9.5f, 153f), 5.5f, listOf(Rosa, Color(0xFFD9434E))[j % 2], Gelb, 5) }
    drawPath(form { moveTo(184f, 190f); lineTo(184f, 130f); quadraticTo(200f, 118f, 216f, 130f); lineTo(216f, 190f) }, Color(0xFF3F7A8C)); drawCircle(Gelb, 2.8f, Offset(210f, 160f)); drawPath(herzPfad(Offset(200f, 142f), 6f), Color(0xFFFFF6EA))
    // Kisten
    fun kiste(x: Float, y: Float, b: Float, h: Float) { drawRoundRect(Color(0xFFD2A26A), Offset(x, y - h), Size(b, h), CornerRadius(2f)); drawRect(Color(0xFFB9854C), Offset(x + b * 0.42f, y - h), Size(b * 0.16f, h * 0.45f)); drawLine(Color(0xFFB9854C), Offset(x, y - h + 6f), Offset(x + b, y - h + 6f), 1.4f) }
    kiste(292f, 196f, 42f, 32f); kiste(298f, 164f, 30f, 22f); kiste(76f, 198f, 34f, 26f)
    blattGruen(Offset(313f, 142f), 20f, -120f + welle(t) * 5f, Gruen); blattGruen(Offset(313f, 142f), 22f, -85f + welle(t, 0.2f) * 5f, Color(0xFF7DB56A)); blattGruen(Offset(313f, 142f), 18f, -50f + welle(t, 0.4f) * 5f, Gruen)
    drawPath(form { moveTo(-5f, 206f); quadraticTo(200f, 186f, 405f, 206f); lineTo(405f, 505f); lineTo(-5f, 505f) }, Color(0xFFFFF8EC))
    return Feld(Farben(Color(0xFFB34A32), Color(0xFF2F6272), Color(0xFF4A423A), Color(0xFFB34A32)), 210f, 488f)
}

/** Würfel, Karten und Spielfiguren auf grünem Tuch. */
internal fun DrawScope.wuerfelUndKarten(t: Float): Feld {
    drawRect(Brush.radialGradient(listOf(Color(0xFF2F8A66), Color(0xFF1D6349), Color(0xFF124434)), center = Offset(200f, 150f), radius = 420f), size = Size(W, H))
    val r = Random(6); repeat(300) { drawCircle(Color.White.copy(alpha = 0.03f), 1f, Offset(r.nextFloat() * W, r.nextFloat() * H)) }
    fun karte(grad: Float, nr: Int) = rotate(grad + welle(t, nr * 0.12f) * 2f, pivot = Offset(118f, 210f)) {
        drawRoundRect(Color(0x33000000), Offset(82f, 56f), Size(76f, 108f), CornerRadius(8f)); drawRoundRect(Color(0xFFFFFDF6), Offset(80f, 52f), Size(76f, 108f), CornerRadius(8f))
        val f = listOf(Color(0xFF2B3A55), Color(0xFFD9434E), Color(0xFF2F6FB8), Color(0xFFE08A1E))[nr]
        drawRoundRect(f, Offset(86f, 58f), Size(64f, 96f), CornerRadius(5f), style = Stroke(1.6f))
        when (nr) { 1 -> drawPath(herzPfad(Offset(118f, 106f), 21f), f); 2 -> drawPath(form { moveTo(118f, 82f); lineTo(138f, 106f); lineTo(118f, 130f); lineTo(98f, 106f) }, f); 3 -> drawPath(sternPfad(Offset(118f, 106f), 24f), f); else -> drawCircle(f, 18f, Offset(118f, 106f)) }
        when (nr) { 1 -> drawPath(herzPfad(Offset(95f, 68f), 5f), f); 2 -> drawPath(form { moveTo(95f, 62f); lineTo(100f, 68f); lineTo(95f, 74f); lineTo(90f, 68f) }, f); 3 -> drawPath(sternPfad(Offset(95f, 68f), 6.5f), f); else -> drawCircle(f, 4.5f, Offset(95f, 68f)) }
    }
    karte(-34f, 0); karte(-12f, 2); karte(10f, 3); karte(32f, 1)
    fun wuerfel(x: Float, y: Float, g: Float, grad: Float, farbe: Color, augen: Int, punkt: Color) = rotate(grad, pivot = Offset(x, y)) {
        drawRoundRect(Color(0x44000000), Offset(x - g + 4f, y - g + 6f), Size(g * 2, g * 2), CornerRadius(g * 0.34f)); drawRoundRect(Brush.linearGradient(listOf(farbe.heller(0.2f), farbe), start = Offset(x - g, y - g), end = Offset(x + g, y + g)), Offset(x - g, y - g), Size(g * 2, g * 2), CornerRadius(g * 0.34f))
        val d = g * 0.52f
        val lagen = buildList { if (augen % 2 == 1) add(Offset(0f, 0f)); if (augen >= 2) { add(Offset(-d, -d)); add(Offset(d, d)) }; if (augen >= 4) { add(Offset(d, -d)); add(Offset(-d, d)) }; if (augen == 6) { add(Offset(-d, 0f)); add(Offset(d, 0f)) } }
        lagen.forEach { drawCircle(punkt, g * 0.17f, Offset(x + it.x, y + it.y)) }
    }
    val h = 1f - (0.5f + 0.5f * welle(t, 0.25f, 1))
    wuerfel(262f, 92f - h * 14f, 33f, 14f + welle(t) * 14f, Color(0xFFFFFDF6), 5, Color(0xFF2B3A55)); wuerfel(336f, 128f + welle(t, 0.3f) * 4f, 27f, -20f - welle(t) * 12f, Color(0xFFD9434E), 6, Color.White)
    fun figur(x: Float, y: Float, g: Float, f: Color) { oval(Color(0x44000000), x + 4f, y + 2f, 18f * g, 6f * g); drawPath(form { moveTo(x - 17f * g, y); quadraticTo(x - 7f * g, y - 20f * g, x - 7f * g, y - 36f * g); lineTo(x + 7f * g, y - 36f * g); quadraticTo(x + 7f * g, y - 20f * g, x + 17f * g, y); quadraticTo(x, y + 7f * g, x - 17f * g, y) }, f); drawCircle(f.heller(0.12f), 12f * g, Offset(x, y - 42f * g)); drawCircle(Color.White.copy(alpha = 0.5f), 3.4f * g, Offset(x - 4f * g, y - 47f * g)) }
    figur(232f, 190f, 0.95f, Color(0xFFF4B63F)); figur(278f, 194f, 0.95f, Color(0xFF4C86D9)); figur(318f, 196f, 0.75f, Color(0xFF8CCB5E))
    for ((i, p) in listOf(Offset(218f, 40f), Offset(356f, 56f), Offset(196f, 150f)).withIndex()) funkeln(p, 10f * blinken(t, i * 0.3f), Color(0xFFFFE08A))
    return Feld(Farben(Color(0xFFFFE08A), Color(0xFFFFFDF6), Color(0xFFEAF5EF), Color(0xFFFFE08A)), 210f, 488f)
}

/** Popcorn, Filmklappe und Lichtstrahl. */
internal fun DrawScope.kino(t: Float): Feld {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF7A1420), Color(0xFF9E1E2C), Color(0xFF5E0F1A))), size = Size(W, H))
    // Vorhang mit Falten
    for (i in 0..13) { val x = i * 30f + welle(t, i * 0.09f) * 1.6f; drawRect(Brush.horizontalGradient(listOf(Color(0x44000000), Color(0x00000000), Color(0x22FFFFFF), Color(0x00000000)), x, x + 30f), Offset(x, 0f), Size(30f, H)) }
    schein(Offset(200f, 110f), 180f, Color(0x55FFE9A8))
    drawPath(form { moveTo(-5f, -5f); lineTo(405f, -5f); lineTo(405f, 16f); for (i in 7 downTo 0) quadraticTo(i * 51f + 25f, 46f, i * 51f - 1f, 16f) }, Color(0xFF6E0F1B)); for (i in 0..7) linie(Color(0xFFE8B957), 3.4f) { moveTo(i * 51f, 16f); quadraticTo(i * 51f + 25f, 46f, i * 51f + 51f, 16f) }
    // Popcorn springt
    val korn = { p: Offset, g: Float, i: Int -> for (j in 0..3) { val w = j * KREIS / 4f + i; drawCircle(if ((i + j) % 3 == 0) Color(0xFFFFE6A3) else Color(0xFFFFF9E8), 6.4f * g, Offset(p.x + cos(w) * 5f * g, p.y + sin(w) * 5f * g)) }; drawCircle(Color(0xFFF2C25A), 2.2f * g, p) }
    for (i in 0..5) { val p = (t + i / 6f) % 1f; val x = 128f + (i - 2.5f) * 10f + (i - 2.5f) * 16f * p; val y = 92f - 150f * p * (1 - p); korn(Offset(x, y), 0.95f, i) }
    val r = Random(8); repeat(26) { korn(Offset(86f + r.nextFloat() * 84f, 80f + r.nextFloat() * 20f), 1.05f, it) }
    val eimer = form { moveTo(76f, 92f); lineTo(180f, 92f); lineTo(166f, 192f); lineTo(90f, 192f) }
    drawPath(eimer, Color(0xFFFFFAF0)); clipPath(eimer) { for (i in 0..4) drawPath(form { moveTo(76f + i * 23f, 90f); lineTo(88f + i * 23f, 90f); lineTo(99f + i * 16.6f, 194f); lineTo(90f + i * 16.6f, 194f) }, Color(0xFFD9342B)) }
    drawCircle(Color(0xFFFFFAF0), 21f, Offset(128f, 142f)); drawPath(sternPfad(Offset(128f, 142f), 15f), Color(0xFFE8B957))
    // Filmklappe
    val auf = 9f + 9f * (0.5f + 0.5f * welle(t, 0f, 2))
    fun streifen(o: Float) { drawRoundRect(Color(0xFF23262B), Offset(218f, o), Size(130f, 20f), CornerRadius(3f)); clipPath(Path().apply { addRect(Rect(218f, o, 348f, o + 20f)) }) { for (i in -1..5) drawPath(form { moveTo(222f + i * 28f, o + 20f); lineTo(236f + i * 28f, o + 20f); lineTo(248f + i * 28f, o); lineTo(234f + i * 28f, o) }, Color.White) } }
    rotate(-6f, pivot = Offset(283f, 140f)) { drawRoundRect(Color(0xFF23262B), Offset(218f, 118f), Size(130f, 74f), CornerRadius(4f)); streifen(100f); rotate(-auf, pivot = Offset(222f, 98f)) { streifen(79f) }; for (i in 0..1) drawLine(Color(0x88FFFFFF), Offset(228f, 142f + i * 24f), Offset(338f, 142f + i * 24f), 1.6f); drawPath(form { moveTo(276f, 146f); lineTo(296f, 156f); lineTo(276f, 166f) }, Color(0xFFE8B957)) }
    for ((i, p) in listOf(Offset(42f, 72f), Offset(204f, 72f), Offset(368f, 78f), Offset(44f, 160f)).withIndex()) funkeln(p, 10f * blinken(t, i * 0.27f), Color(0xFFFFE08A))
    return Feld(Farben(Color(0xFFFFD98A), Color(0xFFFFF7E6), Color(0xFFFBEDE4), Color(0xFFFFD98A)), 202f, 488f)
}

/** Zelt und Lagerfeuer unter Sternen. */
internal fun DrawScope.zelten(t: Float): Feld {
    himmel(listOf(Color(0xFF14243F), Color(0xFF2B4A66), Color(0xFF47707A), Color(0xFF1C3A3A)))
    sternenhimmel(t, 70, 130f, 33)
    drawCircle(Color(0xFFFFF1C2), 19f, Offset(330f, 46f)); schein(Offset(330f, 46f), 60f, Color(0x55FFF1C2)); drawCircle(Color(0x22A08850), 4f, Offset(324f, 42f)); drawCircle(Color(0x22A08850), 3f, Offset(336f, 52f))
    val fern = Color(0xFF274A55); drawPath(form { moveTo(-5f, 180f); lineTo(60f, 92f); lineTo(110f, 146f); lineTo(170f, 78f); lineTo(250f, 156f); lineTo(306f, 104f); lineTo(405f, 176f); lineTo(405f, 220f); lineTo(-5f, 220f) }, fern)
    for ((x, h) in listOf(16f to 104f, 52f to 78f, 352f to 86f, 388f to 112f, 316f to 60f)) tanne(x, 198f, h, Color(0xFF17353A), mitSchnee = false)
    huegel(196f, 184f, 198f, Color(0xFF15302F))
    val feuer = Offset(272f, 186f); val hell = 0.8f + 0.2f * welle(t, 0f, 3)
    schein(feuer, 120f, Color(0xFFFF9A3D).copy(alpha = 0.42f * hell))
    // Zelt
    drawPath(form { moveTo(92f, 194f); lineTo(152f, 90f); lineTo(212f, 194f) }, Color(0xFFE8833A)); drawPath(form { moveTo(92f, 194f); lineTo(152f, 90f); lineTo(140f, 194f) }, Color(0xFFC9642A)); drawPath(form { moveTo(140f, 194f); quadraticTo(150f, 150f, 152f, 108f); quadraticTo(160f, 150f, 176f, 194f) }, Color(0xFFFFD98A)); drawPath(form { moveTo(158f, 194f); quadraticTo(156f, 150f, 152f, 108f); quadraticTo(162f, 150f, 176f, 194f) }, Color(0xFFF6B45A)); linie(Color(0xFFF3E6D2), 1.4f) { moveTo(152f, 90f); lineTo(152f, 82f); moveTo(92f, 194f); lineTo(80f, 200f); moveTo(212f, 194f); lineTo(224f, 200f) }
    // Feuer mit Holz und Funken
    rotate(14f, pivot = feuer) { drawRoundRect(Color(0xFF7A4A2A), Offset(feuer.x - 28f, feuer.y - 2f), Size(56f, 9f), CornerRadius(4.5f)) }; rotate(-14f, pivot = feuer) { drawRoundRect(Color(0xFF8F5A34), Offset(feuer.x - 28f, feuer.y - 2f), Size(56f, 9f), CornerRadius(4.5f)) }
    flamme(Offset(feuer.x - 11f, feuer.y), 38f, t, 0.3f); flamme(Offset(feuer.x + 12f, feuer.y), 34f, t, 0.6f); flamme(feuer, 58f, t, 0f)
    for (i in 0..6) { val p = (t + i / 7f) % 1f; drawCircle(Color(0xFFFFC25A).copy(alpha = 1f - p), 1.8f, Offset(feuer.x + (i - 3f) * 5f + welle(p, i * 0.2f) * 7f, feuer.y - 40f - p * 76f)) }
    // Stockbrot
    rotate(welle(t) * 3f, pivot = Offset(350f, 200f)) { linie(Color(0xFF9A6A3E), 3.4f) { moveTo(352f, 204f); lineTo(300f, 150f) }; rotate(46f, pivot = Offset(304f, 154f)) { drawRoundRect(Color(0xFFE8BE82), Offset(290f, 147f), Size(30f, 13f), CornerRadius(6.5f)); for (i in 0..2) drawLine(Color(0xFFB9834A), Offset(296f + i * 8f, 148f), Offset(300f + i * 8f, 159f), 1.8f) } }
    return Feld(Farben(Color(0xFFFFC76B), Color(0xFFFFF4DC), Color(0xFFE8F0EC), Color(0xFFFFC76B)), 208f, 488f)
}
