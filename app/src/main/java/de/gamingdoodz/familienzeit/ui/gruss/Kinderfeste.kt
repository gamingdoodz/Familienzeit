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

// Designs für Kindergeburtstage und Vereinsfeste, alles eigene Figuren. Raster und Bewegung wie in Festkarten.kt.
// Das Bild steht oben (bis etwa 205), darunter braucht die Einladung Platz für Tag, Uhrzeit und Ort.

private fun DrawScope.wolke(x: Float, y: Float, g: Float, farbe: Color = Color.White) {
    oval(farbe, x, y, 34f * g, 13f * g)
    oval(farbe, x - 12f * g, y - 9f * g, 15f * g, 14f * g)
    oval(farbe, x + 9f * g, y - 13f * g, 18f * g, 17f * g)
}

/** Schatzkarte auf altem Papier: Insel, Schiff, gestrichelter Weg zum Kreuz. */
internal fun DrawScope.schatzkarte(t: Float): Feld {
    drawRect(Color(0xFF2B6C78), size = Size(W, H))
    // Papier mit welligem Rand
    val papier = form {
        val r = Random(31)
        moveTo(16f, 18f)
        for (i in 1..12) lineTo(16f + i * 30.6f, 15f + r.nextFloat() * 8f)
        for (i in 1..15) lineTo(384f - r.nextFloat() * 8f, 18f + i * 31f)
        for (i in 11 downTo 0) lineTo(16f + i * 30.6f, 485f - r.nextFloat() * 8f)
        for (i in 14 downTo 1) lineTo(16f + r.nextFloat() * 8f, 18f + i * 31f)
    }
    translate(3f, 5f) { drawPath(papier, Color(0x44000000)) }
    drawPath(papier, Brush.radialGradient(listOf(Color(0xFFFBEBC4), Color(0xFFF3D99C), Color(0xFFD9B06A)), center = Offset(200f, 270f), radius = 330f))
    drawPath(papier, Color(0xFFA87A3C), style = Stroke(1.6f))
    clipPath(papier) {
        val meer = Color(0xFF7DB3AE)
        // Wellenzeichen im Meer
        for ((i, p) in listOf(48f to 60f, 116f to 40f, 60f to 152f, 330f to 176f, 300f to 44f, 190f to 190f, 40f to 200f).withIndex()) {
            val dx = welle(t, i * 0.17f) * 3f
            linie(meer, 2.2f) { moveTo(p.first + dx, p.second); quadraticTo(p.first + 6f + dx, p.second - 6f, p.first + 12f + dx, p.second); quadraticTo(p.first + 18f + dx, p.second + 6f, p.first + 24f + dx, p.second) }
        }
        // Insel
        val insel = form { moveTo(196f, 108f); cubicTo(196f, 62f, 262f, 54f, 296f, 70f); cubicTo(350f, 78f, 368f, 120f, 340f, 148f); cubicTo(314f, 174f, 266f, 160f, 238f, 168f); cubicTo(206f, 170f, 194f, 140f, 196f, 108f) }
        drawPath(insel, Color(0x337DB3AE), style = Stroke(16f))
        drawPath(insel, Color(0xFFF0CF86)); drawPath(insel, Color(0xFFB98842), style = Stroke(2f))
        drawPath(form { moveTo(214f, 112f); cubicTo(222f, 74f, 276f, 74f, 300f, 88f); cubicTo(334f, 98f, 336f, 124f, 318f, 134f); cubicTo(290f, 146f, 262f, 132f, 240f, 146f); cubicTo(216f, 146f, 210f, 130f, 214f, 112f) }, Color(0xFFA9C06E))
        // Berg und Palme
        drawPath(form { moveTo(270f, 112f); lineTo(292f, 72f); lineTo(316f, 112f) }, Color(0xFF9B8468))
        drawPath(form { moveTo(284f, 87f); lineTo(292f, 72f); lineTo(301f, 87f); lineTo(294f, 84f); lineTo(289f, 90f) }, Color.White)
        linie(Color(0xFF8A5A2E), 5f) { moveTo(238f, 128f); quadraticTo(236f, 100f, 248f, 78f) }
        for (g in listOf(-160f, -115f, -60f, -15f, 25f, 160f)) blattGruen(Offset(248f, 78f), 27f, g + welle(t, g / 300f) * 4f, Color(0xFF4F8A4C))
        drawCircle(Color(0xFF7A4A24), 3.5f, Offset(245f, 82f)); drawCircle(Color(0xFF7A4A24), 3.5f, Offset(251f, 83f))
        // Weg zum Schatz
        drawPath(Path().apply { moveTo(128f, 146f); cubicTo(158f, 176f, 178f, 124f, 206f, 134f); cubicTo(238f, 158f, 262f, 116f, 304f, 128f) }, Color(0xFFC0392B), style = Stroke(3.4f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 9f))))
        val p = 1f + 0.12f * welle(t, 0f, 2)
        linie(Color(0xFFC0392B), 6.5f * p) { moveTo(308f, 116f); lineTo(326f, 136f); moveTo(326f, 116f); lineTo(308f, 136f) }
        // Schiff
        rotate(welle(t) * 5f, pivot = Offset(96f, 150f)) {
            linie(Color(0xFF6B4423), 3.5f) { moveTo(96f, 142f); lineTo(96f, 72f) }
            drawPath(form { moveTo(93f, 82f); quadraticTo(60f, 104f, 62f, 130f); quadraticTo(80f, 124f, 93f, 130f) }, Color(0xFFFFF9EC))
            drawPath(form { moveTo(99f, 84f); quadraticTo(136f, 102f, 132f, 130f); quadraticTo(116f, 124f, 99f, 130f) }, Color(0xFFFFF9EC))
            clipPath(form { moveTo(99f, 84f); quadraticTo(136f, 102f, 132f, 130f); quadraticTo(116f, 124f, 99f, 130f) }) { drawRect(Color(0xFFD9434E), Offset(98f, 100f), Size(40f, 8f)); drawRect(Color(0xFFD9434E), Offset(98f, 116f), Size(40f, 8f)) }
            val w = welle(t, 0f, 2) * 4f
            drawPath(form { moveTo(96f, 60f); quadraticTo(108f, 56f + w, 122f, 63f); quadraticTo(110f, 70f - w, 96f, 76f) }, Color(0xFF2E2A2A))
            drawPath(form { moveTo(54f, 138f); lineTo(140f, 138f); quadraticTo(134f, 166f, 116f, 166f); lineTo(76f, 166f); quadraticTo(58f, 164f, 54f, 138f) }, Color(0xFF8A5A2E))
            drawRect(Color(0xFFE8B04A), Offset(56f, 142f), Size(82f, 4f))
            for (i in 0..2) { drawCircle(Color(0xFF4A2E16), 5f, Offset(78f + i * 19f, 155f)); drawCircle(Color(0xFFBFE0E6), 3.2f, Offset(78f + i * 19f, 155f)) }
        }
        // Kompass
        val k = Offset(354f, 54f)
        drawCircle(Color(0xFFA87A3C), 17f, k, style = Stroke(1.6f))
        rotate(welle(t, 0.2f) * 14f, pivot = k) { for (i in 0..3) rotate(i * 90f, pivot = k) { drawPath(form { moveTo(k.x, k.y - 22f); lineTo(k.x + 4f, k.y - 4f); lineTo(k.x - 4f, k.y - 4f) }, if (i == 0) Color(0xFFC0392B) else Color(0xFF8A5A2E)) } }
    }
    return Feld(Farben(Color(0xFFA8461F), Color(0xFF6B2F14), Color(0xFF4A3218), Color(0xFFA8461F)), 196f, 474f, 322f)
}

/** Einhorn mit bunter Mähne vor Wolken und Sternen. */
internal fun DrawScope.einhorn(t: Float): Feld {
    himmel(listOf(Color(0xFFE9D8FF), Color(0xFFFFDDEE), Color(0xFFFFF4F8)))
    for ((i, f) in listOf(Color(0xFFFF9FB2), Color(0xFFFFC78A), Color(0xFFFFEC9E), Color(0xFFAEE6B8), Color(0xFF9FD3FF), Color(0xFFC9B0FF)).withIndex())
        drawCircle(f.copy(alpha = 0.75f), 176f - i * 11f, Offset(200f, 212f), style = Stroke(11.5f))
    schein(Offset(200f, 330f), 210f, Color(0xFFFFF6FA))
    drawRect(Brush.verticalGradient(listOf(Color(0x00FFF4F8), Color(0xFFFFF4F8)), startY = 178f, endY = 218f), Offset(0f, 178f), Size(W, H - 178f))
    wolke(46f + welle(t) * 6f, 196f, 1.3f); wolke(352f - welle(t) * 6f, 194f, 1.3f)
    val maehne = listOf(Color(0xFFFF8FB1), Color(0xFFB79CF2), Color(0xFF7FC8F5), Color(0xFFFFD36B))
    translate(0f, welle(t) * 3f) {
        rotate(welle(t, 0.2f) * 2.5f, pivot = Offset(210f, 210f)) {
            // Mähne hinten
            for (i in 0..5) {
                val w = welle(t, i * 0.13f) * 4f
                linie(maehne[i % 4], 17f) { moveTo(222f + i * 3f, 72f + i * 15f); quadraticTo(268f + w, 78f + i * 18f, 262f + w - i * 2f, 116f + i * 18f) }
            }
            // Hals und Kopf
            drawPath(form { moveTo(236f, 78f); cubicTo(266f, 110f, 262f, 170f, 272f, 212f); lineTo(188f, 212f); cubicTo(196f, 184f, 190f, 164f, 176f, 152f) }, Color(0xFFFFFFFF))
            // Ohr
            drawPath(form { moveTo(212f, 74f); lineTo(226f, 44f); lineTo(238f, 80f) }, Color.White); drawPath(form { moveTo(218f, 72f); lineTo(226f, 54f); lineTo(232f, 76f) }, Color(0xFFFFC2D6))
            drawPath(form {
                moveTo(200f, 66f); cubicTo(232f, 62f, 250f, 92f, 240f, 122f); cubicTo(230f, 150f, 196f, 156f, 172f, 168f)
                cubicTo(150f, 178f, 126f, 168f, 128f, 146f); cubicTo(130f, 126f, 154f, 116f, 164f, 98f); cubicTo(170f, 82f, 180f, 68f, 200f, 66f)
            }, Color(0xFFFFFFFF))
            drawPath(form { moveTo(128f, 146f); cubicTo(130f, 132f, 142f, 126f, 150f, 118f); cubicTo(166f, 128f, 172f, 146f, 166f, 171f); cubicTo(146f, 178f, 126f, 166f, 128f, 146f) }, Color(0xFFFFE3EC))
            drawCircle(Color(0xFFD98AA6), 2.6f, Offset(140f, 144f))
            linie(Color(0xFFD98AA6), 2.4f) { moveTo(138f, 160f); quadraticTo(150f, 164f, 158f, 154f) }
            drawCircle(Color(0xFFFFC2D6).copy(alpha = 0.7f), 9f, Offset(188f, 134f))
            // Auge mit Wimpern
            if (lid(t) < 0.4f) linie(Dunkel, 2.8f) { moveTo(182f, 108f); quadraticTo(190f, 115f, 198f, 107f) } else {
                oval(Dunkel, 190f, 106f, 6.5f, 8.5f); drawCircle(Color.White, 2.6f, Offset(188f, 102f))
                linie(Dunkel, 2f) { moveTo(196f, 100f); lineTo(203f, 95f); moveTo(197f, 105f); lineTo(205f, 103f) }
            }
            // Horn
            val horn = form { moveTo(180f, 72f); lineTo(158f, 14f); lineTo(200f, 64f) }
            drawPath(horn, Brush.linearGradient(listOf(Color(0xFFFFE9A8), Color(0xFFF2B63C)), start = Offset(160f, 14f), end = Offset(196f, 70f)))
            clipPath(horn) { for (i in 0..5) drawLine(Color.White.copy(alpha = 0.7f), Offset(150f, 34f + i * 10f), Offset(204f, 20f + i * 10f), 2.4f) }
            // Stirnlocke
            for (i in 0..2) linie(maehne[(i + 1) % 4], 12f) { moveTo(204f + i * 7f, 64f); quadraticTo(176f + i * 13f + welle(t, i * 0.2f) * 3f, 72f, 196f + i * 13f, 90f + i * 5f) }
        }
        drawRect(Brush.verticalGradient(listOf(Color(0x00FFF4F8), Color(0xFFFFF4F8)), startY = 176f, endY = 210f), Offset(150f, 176f), Size(150f, 50f))
        funkeln(Offset(158f, 13f), 12f * blinken(t, 0f), Color.White)
    }
    for ((i, p) in listOf(Offset(60f, 70f), Offset(96f, 128f), Offset(340f, 60f), Offset(318f, 132f), Offset(100f, 30f), Offset(292f, 26f)).withIndex()) funkeln(p, (13f - i % 3 * 3f) * blinken(t, i * 0.23f), listOf(Color(0xFFFFC23C), Color(0xFFB07FE8), Color(0xFFFF7FA8))[i % 3])
    return Feld(Farben(Color(0xFFB0509A), Color(0xFF7A3FA6), Color(0xFF4F3A5E), Color(0xFFB0509A)), 214f, 488f)
}

internal fun DrawScope.ball(m: Offset, r: Float, grad: Float) {
    val kreis = Path().apply { addOval(Rect(m, r)) }
    drawPath(kreis, Brush.radialGradient(listOf(Color.White, Color(0xFFF4F6F7), Color(0xFFC3CBD0)), center = Offset(m.x - r * 0.3f, m.y - r * 0.35f), radius = r * 1.5f))
    clipPath(kreis) {
        rotate(grad, pivot = m) {
            fun fuenfeck(c: Offset, g: Float, d: Float) = drawPath(form { for (i in 0..4) { val w = d + i * KREIS / 5f; val p = Offset(c.x + cos(w) * g, c.y + sin(w) * g); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }, Color(0xFF26323A))
            fuenfeck(m, r * 0.34f, -PI.toFloat() / 2f)
            for (i in 0..4) {
                val w = -PI.toFloat() / 2f + i * KREIS / 5f
                drawLine(Color(0xFF26323A), Offset(m.x + cos(w) * r * 0.34f, m.y + sin(w) * r * 0.34f), Offset(m.x + cos(w) * r * 0.72f, m.y + sin(w) * r * 0.72f), r * 0.045f)
                fuenfeck(Offset(m.x + cos(w) * r * 0.98f, m.y + sin(w) * r * 0.98f), r * 0.32f, w + PI.toFloat())
                val v = w + KREIS / 10f
                val a = Offset(m.x + cos(v) * r * 0.7f, m.y + sin(v) * r * 0.7f)
                drawLine(Color(0xFF26323A), a, Offset(m.x + cos(w) * r * 0.72f, m.y + sin(w) * r * 0.72f), r * 0.045f)
                drawLine(Color(0xFF26323A), a, Offset(m.x + cos(w + KREIS / 5f) * r * 0.72f, m.y + sin(w + KREIS / 5f) * r * 0.72f), r * 0.045f)
                drawLine(Color(0xFF26323A), a, Offset(m.x + cos(v) * r, m.y + sin(v) * r), r * 0.045f)
            }
        }
    }
    drawCircle(Color(0x5526323A), r, m, style = Stroke(1.4f))
}

/** Ball fliegt ins Tor, unten liegt der Rasen mit Mähstreifen. */
internal fun DrawScope.fussball(t: Float): Feld {
    himmel(listOf(Color(0xFF6EC1EE), Color(0xFFBFE6F7), Color(0xFFBFE6F7)))
    wolke(60f + welle(t) * 5f, 46f, 0.9f); wolke(330f - welle(t) * 5f, 34f, 0.8f)
    // Wimpelkette
    linie(Color.White, 2f) { moveTo(-5f, 6f); quadraticTo(200f, 44f, 405f, 6f) }
    for (i in 0..10) { val u = (i + 0.5f) / 11f; val x = u * W; val y = 6f + 38f * 2f * u * (1 - u); drawPath(form { moveTo(x - 11f, y); lineTo(x + 11f, y); lineTo(x + welle(t, i * 0.13f) * 3f, y + 22f) }, listOf(Color(0xFFE5484D), Color.White, Color(0xFFF4B63F), Color(0xFF2F6FB8))[i % 4]) }
    // Rasen
    drawRect(Color(0xFF2F8A47), Offset(0f, 168f), Size(W, H))
    for (i in 0..6) if (i % 2 == 0) { val a = 168f + i * i * 7.5f; val b = 168f + (i + 1) * (i + 1) * 7.5f; drawRect(Color(0xFF39994F), Offset(0f, a), Size(W, b - a)) }
    // Tor mit Netz
    val netz = Path().apply { moveTo(84f, 176f); lineTo(84f, 68f); lineTo(316f, 68f); lineTo(316f, 176f); close() }
    val beule = 0.5f + 0.5f * welle(t, -0.25f)
    clipPath(netz) {
        drawRect(Color(0x22FFFFFF), Offset(84f, 68f), Size(232f, 108f))
        for (i in 0..16) linie(Color.White.copy(alpha = 0.55f), 1.1f) { val x = 84f + i * 14.5f; moveTo(x, 68f); quadraticTo(x + (232f - x) * 0.1f * beule, 118f, x, 176f) }
        for (i in 0..7) linie(Color.White.copy(alpha = 0.55f), 1.1f) { val y = 68f + i * 14.5f; moveTo(84f, y); quadraticTo(232f, y - (y - 116f) * 0.2f * beule, 316f, y) }
    }
    drawPath(Path().apply { moveTo(84f, 178f); lineTo(84f, 68f); lineTo(316f, 68f); lineTo(316f, 178f) }, Color.White, style = Stroke(7f))
    // Ball mit Schwung
    val m = Offset(232f, 122f + welle(t) * 5f)
    for (i in 0..2) linie(Color.White.copy(alpha = 0.6f - i * 0.12f), 4f) { val d = (i - 1) * 22f; moveTo(m.x - 60f, m.y + d + 22f); quadraticTo(m.x - 100f, m.y + d * 1.2f + 42f, m.x - 128f + i * 8f, m.y + d + 72f) }
    ball(m, 43f, welle(t) * 24f)
    // Sterne beim Treffer
    for ((i, p) in listOf(Offset(290f, 92f), Offset(178f, 88f), Offset(284f, 160f)).withIndex()) drawPath(sternPfad(p, 9f * blinken(t, i * 0.3f)), Gelb)
    // Mittelkreis scheint ganz zart durch
    drawOval(Color.White.copy(alpha = 0.16f), Offset(70f, 430f), Size(260f, 130f), style = Stroke(5f))
    return Feld(Farben(Color(0xFFFFE27A), Color.White, Color.White, Color(0xFFFFE27A)), 204f, 490f)
}

/** Märchenschloss auf dem Hügel, Fahnen wehen. */
internal fun DrawScope.schloss(t: Float): Feld {
    himmel(listOf(Color(0xFFFFC9DC), Color(0xFFFFE6D5), Color(0xFFFFF6EC)))
    schein(Offset(200f, 120f), 170f, Color(0xAAFFFFFF))
    wolke(58f + welle(t) * 6f, 92f, 1.1f, Color(0xFFFFF7FA)); wolke(346f - welle(t) * 6f, 74f, 1f, Color(0xFFFFF7FA))
    val wand = Color(0xFFF7EFFB); val schatten = Color(0xFFE2D2EE); val dach = Color(0xFF9A6BC9); val pink = Color(0xFFE56A9B)
    fun turm(x: Float, b: Float, oben: Float, unten: Float, d: Color, hoch: Float, nr: Int) {
        drawRect(wand, Offset(x - b / 2f, oben), Size(b, unten - oben)); drawRect(schatten, Offset(x + b * 0.2f, oben), Size(b * 0.3f, unten - oben))
        val w = welle(t, nr * 0.21f, 2) * 3f
        linie(Color(0xFF8A6A9E), 2f) { moveTo(x, oben - hoch); lineTo(x, oben - hoch - 20f) }
        drawPath(form { moveTo(x, oben - hoch - 20f); quadraticTo(x + 9f, oben - hoch - 22f + w, x + 19f, oben - hoch - 15f); quadraticTo(x + 9f, oben - hoch - 10f - w, x, oben - hoch - 8f) }, Gelb)
        drawPath(form { moveTo(x - b * 0.68f, oben + 2f); quadraticTo(x - b * 0.12f, oben - hoch * 0.4f, x, oben - hoch); quadraticTo(x + b * 0.12f, oben - hoch * 0.4f, x + b * 0.68f, oben + 2f) }, d)
        drawPath(form { moveTo(x + b * 0.18f, oben + 2f); quadraticTo(x + b * 0.1f, oben - hoch * 0.4f, x, oben - hoch); quadraticTo(x + b * 0.12f, oben - hoch * 0.4f, x + b * 0.68f, oben + 2f) }, d.dunkler(0.14f))
        val hell = 0.82f + 0.18f * welle(t, nr * 0.3f)
        drawPath(form { moveTo(x - 5f, oben + 32f); lineTo(x - 5f, oben + 20f); quadraticTo(x, oben + 11f, x + 5f, oben + 20f); lineTo(x + 5f, oben + 32f) }, Color(0xFFFFD36B).copy(alpha = hell).let { it.copy(alpha = 1f).dunkler(0.12f * (1 - hell) * 5f) })
    }
    huegel(208f, 178f, 204f, Color(0xFFCDE6B0))
    turm(200f, 40f, 84f, 180f, pink, 48f, 0)
    turm(152f, 30f, 112f, 186f, dach, 42f, 1); turm(248f, 30f, 112f, 186f, dach, 42f, 2)
    // Mauer mit Zinnen und Tor
    drawRect(wand, Offset(118f, 146f), Size(164f, 44f))
    for (i in 0..8) drawRect(wand, Offset(118f + i * 19f, 138f), Size(12f, 10f))
    turm(114f, 32f, 128f, 192f, pink, 38f, 3); turm(286f, 32f, 128f, 192f, pink, 38f, 4)
    drawPath(form { moveTo(182f, 190f); lineTo(182f, 170f); quadraticTo(200f, 146f, 218f, 170f); lineTo(218f, 190f) }, Color(0xFF8A5A3E)); drawPath(form { moveTo(182f, 190f); lineTo(182f, 170f); quadraticTo(200f, 146f, 218f, 170f); lineTo(218f, 190f) }, Color(0xFFD9B98A), style = Stroke(3f)); drawLine(Color(0xFF5E3A26), Offset(200f, 160f), Offset(200f, 190f), 1.6f)
    huegel(214f, 188f, 212f, Color(0xFFFFF6EC))
    for ((i, p) in listOf(28f to 200f, 62f to 192f, 336f to 192f, 372f to 200f, 90f to 200f, 312f to 202f).withIndex()) blume(Offset(p.first, p.second), 8f, if (i % 2 == 0) Rosa else Color(0xFFB79CF2), Gelb, 5, welle(t, i * 0.2f) * 10f)
    for ((i, p) in listOf(Offset(48f, 40f), Offset(120f, 60f), Offset(300f, 40f), Offset(356f, 128f), Offset(40f, 146f)).withIndex()) funkeln(p, (11f - i % 2 * 4f) * blinken(t, i * 0.27f), if (i % 2 == 0) Color(0xFFF2B63C) else pink)
    return Feld(Farben(Color(0xFFB04A86), Color(0xFF7B3FA0), Color(0xFF533B57), Color(0xFFB04A86)), 210f, 488f)
}

/** Unterwasserwelt mit Krake, Fischen und Luftblasen. */
internal fun DrawScope.unterwasser(t: Float): Feld {
    himmel(listOf(Color(0xFF7FDCE8), Color(0xFF2AA3C4), Color(0xFF125E92), Color(0xFF0E4676)))
    for (i in 0..3) { val x = 40f + i * 100f + welle(t, i * 0.2f) * 10f; drawPath(form { moveTo(x, -5f); lineTo(x + 34f, -5f); lineTo(x + 6f, 300f); lineTo(x - 66f, 300f) }, Brush.verticalGradient(listOf(Color(0x40FFFFFF), Color(0x00FFFFFF)), 0f, 300f)) }
    fun fisch(x: Float, y: Float, g: Float, farbe: Color, rtg: Float, v: Float) = translate(x + welle(t, v) * 14f, y + welle(t, v + 0.3f) * 5f) { scale(rtg * g, g, pivot = Offset.Zero) {
        val s = welle(t, v, 4) * 5f
        drawPath(form { moveTo(-20f, 0f); lineTo(-40f, -15f + s); quadraticTo(-33f, 0f, -40f, 15f + s) }, farbe.dunkler(0.12f))
        drawPath(form { moveTo(-4f, -14f); quadraticTo(4f, -30f, 14f, -13f) }, farbe.dunkler(0.12f))
        oval(farbe, 0f, 0f, 26f, 17f)
        clipPath(Path().apply { addOval(Rect(-26f, -17f, 26f, 17f)) }) { drawRect(Color.White.copy(alpha = 0.8f), Offset(-10f, -20f), Size(7f, 40f)); drawRect(Color.White.copy(alpha = 0.8f), Offset(3f, -20f), Size(6f, 40f)) }
        auge(Offset(15f, -4f), 4.6f)
        linie(Dunkel, 1.6f) { moveTo(17f, 6f); quadraticTo(21f, 7f, 23f, 3f) }
    } }
    fisch(72f, 62f, 1f, Color(0xFFFF8A3D), 1f, 0f); fisch(334f, 52f, 0.8f, Color(0xFFFFD24A), -1f, 0.4f); fisch(334f, 140f, 1f, Color(0xFFF2689A), -1f, 0.7f); fisch(60f, 152f, 0.7f, Color(0xFFFFD24A), 1f, 0.2f)
    // Krake
    translate(0f, welle(t, 0.1f) * 5f) {
        val lila = Color(0xFFB57BE8)
        for (i in 0..5) {
            val s = if (i < 3) -1f else 1f; val n = if (i < 3) i else i - 3; val w = welle(t, i * 0.17f) * 7f
            linie(lila.dunkler(0.06f + 0.05f * (n % 2)), 17f - n) { moveTo(200f + s * (12f + n * 10f), 138f); cubicTo(200f + s * (22f + n * 24f), 172f, 200f + s * (24f + n * 30f) + w, 196f - n * 8f, 200f + s * (44f + n * 26f) + w, 182f - n * 18f) }
        }
        drawPath(form { moveTo(200f, 34f); cubicTo(256f, 34f, 262f, 92f, 246f, 122f); cubicTo(244f, 160f, 156f, 160f, 154f, 122f); cubicTo(138f, 92f, 144f, 34f, 200f, 34f) }, Brush.radialGradient(listOf(lila.heller(0.25f), lila), center = Offset(184f, 62f), radius = 90f))
        for (p in listOf(Offset(174f, 54f), Offset(222f, 48f), Offset(236f, 72f))) drawCircle(lila.heller(0.35f), 6f, p)
        val o = lid(t)
        auge(Offset(180f, 98f), 13f, o, Offset(welle(t) * 3f, 1f)); auge(Offset(220f, 98f), 13f, o, Offset(welle(t) * 3f, 1f))
        for (s in listOf(-1f, 1f)) drawCircle(Color(0xFFF59AC6).copy(alpha = 0.7f), 8f, Offset(200f + s * 36f, 118f))
        linie(Dunkel, 3f) { moveTo(188f, 118f); quadraticTo(200f, 131f, 212f, 118f) }
        partyhut(Offset(214f, 40f), 0.72f, Color(0xFFFF8A3D), 14f)
    }
    // Algen am Rand, Blasen steigen
    for ((i, x) in listOf(8f, 26f, 376f, 394f).withIndex()) linie(if (i % 2 == 0) Color(0xFF2FA872) else Color(0xFF59C98B), 9f) { val w = welle(t, i * 0.2f) * 9f; moveTo(x, 505f); cubicTo(x - 14f, 440f, x + 14f + w, 400f, x + w, 330f + i % 2 * 40f) }
    treiben(t, 22, 71, 205f, steigend = true) { m, g, _, a -> drawCircle(Color.White.copy(alpha = a * 0.25f), 6f * g, m); drawCircle(Color.White.copy(alpha = a * 0.7f), 6f * g, m, style = Stroke(1.2f)) }
    return Feld(Farben(Color(0xFFFFE27A), Color.White, Color(0xFFEFFAFF), Color(0xFFFFE27A)), 208f, 488f)
}

/** Feuerwehrauto mit Blaulicht im Einsatz zum Fest. */
internal fun DrawScope.feuerwehr(t: Float): Feld {
    himmel(listOf(Color(0xFFBFE3F7), Color(0xFFE9F6FC), Color(0xFFFFFBF2)))
    // Häuser im Hintergrund
    for ((i, h) in listOf(Triple(0f, 62f, 96f), Triple(62f, 54f, 66f), Triple(290f, 58f, 78f), Triple(348f, 60f, 106f)).withIndex()) {
        drawRect(listOf(Color(0xFFF6D9B8), Color(0xFFD9E6C8), Color(0xFFF3C9C3), Color(0xFFD8D6EE))[i], Offset(h.first, 186f - h.third), Size(h.second, h.third))
        for (y in 0..(h.third / 32).toInt() - 1) for (x in 0..1) drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(h.first + 10f + x * (h.second - 34f), 196f - h.third + y * 30f), Size(14f, 17f), CornerRadius(2f))
    }
    wolke(150f + welle(t) * 6f, 38f, 0.9f)
    drawRect(Color(0xFF7D8790), Offset(0f, 184f), Size(W, 22f)); for (i in -1..6) drawRoundRect(Color.White, Offset(((i + t) * 66f), 193f), Size(32f, 4f), CornerRadius(2f))
    val rot = Color(0xFFD9342B)
    val b = welle(t, 0f, 4) * 1.4f
    // Blaulicht leuchtet
    val an = 0.5f + 0.5f * welle(t, 0f, 4)
    schein(Offset(268f, 66f), 46f, Color(0xFF3D8BFF).copy(alpha = 0.15f + 0.55f * an))
    translate(0f, b) {
        // Leiter
        rotate(-7f, pivot = Offset(90f, 84f)) { drawRoundRect(Color(0xFFDDE3E8), Offset(70f, 76f), Size(166f, 4.5f), CornerRadius(2f)); drawRoundRect(Color(0xFFDDE3E8), Offset(70f, 90f), Size(166f, 4.5f), CornerRadius(2f)); for (i in 0..10) drawRect(Color(0xFFB9C3CB), Offset(76f + i * 15f, 78f), Size(3.5f, 14f)) }
        drawRoundRect(rot, Offset(70f, 100f), Size(160f, 76f), CornerRadius(8f))
        drawPath(form { moveTo(230f, 176f); lineTo(230f, 82f); quadraticTo(230f, 76f, 238f, 76f); lineTo(292f, 76f); quadraticTo(302f, 76f, 306f, 88f); lineTo(318f, 128f); quadraticTo(324f, 132f, 324f, 140f); lineTo(324f, 176f) }, rot)
        drawPath(form { moveTo(262f, 88f); lineTo(292f, 88f); lineTo(304f, 126f); lineTo(262f, 126f) }, Color(0xFFCDEBFA)); drawRoundRect(Color(0xFFCDEBFA), Offset(238f, 88f), Size(18f, 38f), CornerRadius(3f))
        drawLine(Color.White, Offset(276f, 90f), Offset(268f, 124f), 4f, alpha = 0.7f)
        drawRect(Color.White, Offset(70f, 146f), Size(254f, 8f)); drawRect(Color(0xFFFFD24A), Offset(70f, 154f), Size(254f, 4f))
        for (i in 0..2) { drawRoundRect(Color(0xFFEFF3F5), Offset(80f + i * 48f, 108f), Size(40f, 32f), CornerRadius(4f)); for (j in 0..3) drawLine(Color(0xFFB9C3CB), Offset(82f + i * 48f, 115f + j * 7f), Offset(118f + i * 48f, 115f + j * 7f), 1.4f) }
        drawRoundRect(Color(0xFF3D8BFF).heller(0.45f * an), Offset(254f, 62f), Size(28f, 14f), CornerRadius(7f)); drawRect(Color(0xFF59636B), Offset(250f, 73f), Size(36f, 4f))
        drawCircle(Color(0xFFFFEFA8), 6.5f, Offset(316f, 144f)); drawRoundRect(Color(0xFF59636B), Offset(60f, 170f), Size(270f, 9f), CornerRadius(4f))
        // Luftballons am Heck
        for ((i, f) in listOf(Gelb, Blau, Gruen).withIndex()) ballon(Offset(38f + i * 17f + welle(t, i * 0.2f) * 4f, 54f - (i % 2) * 14f), 14f, 17f, f, Offset(74f, 104f))
    }
    for (x in listOf(114f, 276f)) { drawCircle(Color(0xFF2E3438), 23f, Offset(x, 178f)); drawCircle(Color(0xFFDDE3E8), 12f, Offset(x, 178f)); rotate(t * 360f, pivot = Offset(x, 178f)) { for (i in 0..4) { val w = i * KREIS / 5f; drawCircle(Color(0xFF7D8790), 2.2f, Offset(x + cos(w) * 7f, 178f + sin(w) * 7f)) } } }
    return Feld(Farben(Color(0xFFC22F27), Color(0xFFA8231C), Color(0xFF3A3F45), Color(0xFFC22F27)), 216f, 490f)
}
