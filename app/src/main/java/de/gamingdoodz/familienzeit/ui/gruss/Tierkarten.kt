package de.gamingdoodz.familienzeit.ui.gruss

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// Lustige und kindliche Karten, fast alle mit einem Tier. Raster und Bewegung wie in Festkarten.kt.

internal val Dunkel = Color(0xFF3A2E2A)

internal fun DrawScope.oval(farbe: Color, x: Float, y: Float, rx: Float, ry: Float) =
    drawOval(farbe, Offset(x - rx, y - ry), Size(rx * 2, ry * 2))

internal fun DrawScope.linie(farbe: Color, dicke: Float, zeichnen: Path.() -> Unit) =
    drawPath(Path().apply(zeichnen), farbe, style = Stroke(dicke, cap = StrokeCap.Round, join = StrokeJoin.Round))

/** Großes Auge mit Glanz; [offen] 0 = zu. */
internal fun DrawScope.auge(m: Offset, r: Float, offen: Float = 1f, blick: Offset = Offset.Zero) {
    if (offen < 0.25f) return linie(Dunkel, r * 0.4f) { moveTo(m.x - r, m.y); quadraticTo(m.x, m.y + r * 0.7f, m.x + r, m.y) }
    oval(Color.White, m.x, m.y, r, r * offen)
    oval(Dunkel, m.x + blick.x, m.y + blick.y, r * 0.62f, r * 0.62f * offen)
    drawCircle(Color.White, r * 0.22f, Offset(m.x + blick.x - r * 0.2f, m.y + blick.y - r * 0.25f))
}

/** Kurzes Zwinkern einmal pro Durchlauf, sonst offen. */
internal fun lid(t: Float, wann: Float = 0.6f): Float = (abs(t - wann) / 0.035f).coerceIn(0f, 1f)

/** Hüpfer zwischen 0 und 1, [n] mal pro Durchlauf. */
internal fun huepfer(t: Float, versatz: Float = 0f, n: Int = 2): Float = abs(sin(KREIS * (n * t + versatz) / 2f))

internal fun DrawScope.partyhut(fuss: Offset, g: Float, farbe: Color, grad: Float = 0f) = rotate(grad, pivot = fuss) {
    val hut = form { moveTo(fuss.x - 20f * g, fuss.y); quadraticTo(fuss.x, fuss.y + 8f * g, fuss.x + 20f * g, fuss.y); lineTo(fuss.x, fuss.y - 50f * g) }
    drawPath(hut, farbe)
    clipPath(hut) {
        for (i in 0..3) drawLine(Color.White.copy(alpha = 0.75f), Offset(fuss.x - 26f * g, fuss.y - i * 15f * g + 6f * g), Offset(fuss.x + 26f * g, fuss.y - i * 15f * g - 8f * g), 4.5f * g)
    }
    for (i in 0..7) drawCircle(Gelb, 5f * g, Offset(fuss.x + cos(i * KREIS / 8f) * 5f * g, fuss.y - 52f * g + sin(i * KREIS / 8f) * 5f * g))
    drawCircle(Gelb.heller(0.3f), 5f * g, Offset(fuss.x, fuss.y - 52f * g))
}

private fun DrawScope.muetze(fuss: Offset, g: Float, grad: Float = 0f) = rotate(grad, pivot = fuss) {
    val rot = Color(0xFFD9434E)
    drawPath(form {
        moveTo(fuss.x - 24f * g, fuss.y)
        cubicTo(fuss.x - 22f * g, fuss.y - 34f * g, fuss.x + 4f * g, fuss.y - 48f * g, fuss.x + 34f * g, fuss.y - 26f * g)
        cubicTo(fuss.x + 20f * g, fuss.y - 28f * g, fuss.x + 22f * g, fuss.y - 14f * g, fuss.x + 24f * g, fuss.y)
    }, rot)
    drawCircle(Color.White, 7.5f * g, Offset(fuss.x + 35f * g, fuss.y - 23f * g))
    drawRoundRect(Color.White, Offset(fuss.x - 28f * g, fuss.y - 6f * g), Size(56f * g, 13f * g), CornerRadius(6.5f * g))
}

/** Stücke, die langsam aufsteigen oder fallen und dabei im Textbereich ([ab] bis unten) blass werden. */
internal fun DrawScope.treiben(t: Float, n: Int, seed: Int, ab: Float, steigend: Boolean = false, stueck: DrawScope.(Offset, Float, Int, Float) -> Unit) = repeat(n) { i ->
    val r = Random(seed * 100 + i)
    val x = r.nextFloat() * W
    val f = (r.nextFloat() + t) % 1f
    val y = (if (steigend) 1f - f else f) * (H + 30f) - 15f
    val imText = if (x in 26f..374f) ((y - ab) / 30f).coerceIn(0f, 1f) else 0f
    stueck(Offset(x + welle(t, r.nextFloat()) * 7f, y), 0.7f + r.nextFloat() * 0.6f, i, 0.9f - 0.74f * imText)
}

internal fun DrawScope.herzen(t: Float, n: Int, seed: Int, ab: Float, farben: List<Color>) =
    treiben(t, n, seed, ab, steigend = true) { m, g, i, a -> drawPath(herzPfad(m, 7f * g), farben[i % farben.size].copy(alpha = a)) }

internal fun DrawScope.konfettiRegen(t: Float, n: Int, seed: Int, ab: Float, farben: List<Color> = Bunt) =
    treiben(t, n, seed, ab) { m, g, i, a -> konfettiStueck(Random(seed + i), m.x, m.y, farben[i % farben.size].copy(alpha = a), g) }

// ---------------- Winter ----------------

internal fun DrawScope.rentier(t: Float): Feld {
    drawRect(Brush.radialGradient(listOf(Color(0xFF2E6E73), Color(0xFF143B45)), center = Offset(200f, 150f), radius = 400f), size = Size(W, H))
    schnee(t, 26, 44, ruhe = 285f..495f)
    val fell = Color(0xFFA9713F)
    val geweih = Color(0xFFE3C08A)
    translate(0f, 6f + welle(t) * 3f) {
        rotate(welle(t, 0.1f) * 3f, pivot = Offset(200f, 250f)) {
            for (s in listOf(-1f, 1f)) {
                fun x(v: Float) = 200f + s * v
                linie(geweih, 10f) { moveTo(x(26f), 108f); cubicTo(x(40f), 80f, x(74f), 82f, x(86f), 34f) }
                linie(geweih, 8f) { moveTo(x(62f), 80f); quadraticTo(x(84f), 82f, x(104f), 62f) }
                linie(geweih, 8f) { moveTo(x(44f), 86f); quadraticTo(x(46f), 60f, x(38f), 42f) }
                rotate(s * (12f + welle(t, 0.3f, 2) * 5f), pivot = Offset(x(48f), 132f)) {
                    oval(fell, x(76f), 128f, 30f, 14f)
                    oval(Color(0xFFE8B79A), x(78f), 129f, 19f, 7f)
                }
            }
            // Lichterkette hat sich im Geweih verheddert
            val kette = listOf(Offset(112f, 44f), Offset(134f, 82f), Offset(162f, 54f), Offset(198f, 84f), Offset(238f, 56f), Offset(264f, 84f), Offset(290f, 42f))
            linie(Color(0xFF1C4A3A), 2.4f) {
                moveTo(kette[0].x, kette[0].y)
                kette.zipWithNext().forEach { (a, b) -> quadraticTo((a.x + b.x) / 2f, maxOf(a.y, b.y) + 12f, b.x, b.y) }
            }
            kette.forEachIndexed { i, m ->
                val an = 0.5f + 0.5f * welle(t, i / 3f, 2)
                val f = listOf(Color(0xFFFFD36B), Color(0xFFFF8A7A), Color(0xFF86DCFF), Color(0xFFB9F2A0))[i % 4]
                schein(m, 20f, f.copy(alpha = 0.65f * an))
                rotate(i * 40f, pivot = m) { oval(f.dunkler(0.25f * (1 - an)), m.x, m.y + 4f, 5f, 8f) }
            }
            // Kopf
            drawPath(form {
                moveTo(200f, 98f)
                cubicTo(252f, 98f, 262f, 138f, 250f, 176f); cubicTo(262f, 214f, 236f, 250f, 200f, 250f)
                cubicTo(164f, 250f, 138f, 214f, 150f, 176f); cubicTo(138f, 138f, 148f, 98f, 200f, 98f)
            }, fell)
            oval(fell.dunkler(0.12f), 200f, 106f, 20f, 13f)
            oval(Color(0xFFE9C9A0), 200f, 212f, 42f, 34f)
            // schielt auf die eigene Nase
            val o = lid(t)
            auge(Offset(176f, 156f), 15f, o, Offset(4f, 5f))
            auge(Offset(224f, 156f), 15f, o, Offset(-4f, 5f))
            linie(Dunkel, 3.4f) { moveTo(180f, 226f); quadraticTo(200f, 242f, 220f, 226f) }
            val glut = 0.6f + 0.4f * welle(t, 0.25f, 2)
            schein(Offset(200f, 196f), 58f, Color(0xFFFF5A4A).copy(alpha = 0.55f * glut))
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFF9A88), Color(0xFFE0322E)), center = Offset(194f, 190f), radius = 24f), 19f, Offset(200f, 196f))
            oval(Color.White.copy(alpha = 0.75f), 193f, 188f, 5f, 3.5f)
        }
    }
    return Feld(Farben(Color(0xFFFFD98A), Color(0xFFFFF3DC), Color(0xFFE4F1EF), Color(0xFFFFD98A)), 268f, 490f)
}

internal fun DrawScope.pinguine(t: Float): Feld {
    himmel(listOf(Color(0xFF17305E), Color(0xFF2B5C8E), Color(0xFF7DB9D6), Color(0xFFDDF1F8)))
    // Nordlicht
    for (i in 0..2) linie(listOf(Color(0xFF8CF0C8), Color(0xFF9BD8FF), Color(0xFFC6A8FF))[i].copy(alpha = 0.16f), 26f) {
        moveTo(-20f, 60f + i * 26f)
        for (x in 0..10) lineTo(x * 44f, 60f + i * 24f + welle(t, x * 0.13f + i * 0.2f) * 14f)
    }
    sternenhimmel(t, 46, 180f, 77)
    huegel(244f, 226f, 240f, Color(0xFFF3FAFF))
    fun pinguin(x: Float, g: Float, versatz: Float, schal: Color) {
        val h = huepfer(t, versatz)
        oval(Color(0x2A2B5C8E), x, 262f, 34f * g * (1f - h * 0.25f), 7f)
        translate(x, 262f - h * 16f) {
            scale(g, g, pivot = Offset.Zero) {
                rotate(welle(t, versatz) * 6f, pivot = Offset.Zero) {
                    val frack = Color(0xFF26324A)
                    for (s in listOf(-1f, 1f)) {
                        oval(Color(0xFFF2A23C), s * 14f, -2f, 13f, 6f)
                        rotate(s * (-24f - h * 46f), pivot = Offset(s * 30f, -74f)) { oval(frack, s * 34f, -52f, 9f, 27f) }
                    }
                    oval(frack, 0f, -58f, 37f, 58f)
                    oval(Color.White, 0f, -42f, 26f, 40f)
                    oval(Color.White, -11f, -84f, 14f, 15f)
                    oval(Color.White, 11f, -84f, 14f, 15f)
                    val o = lid((t + versatz) % 1f)
                    oval(Dunkel, -11f, -85f, 4.2f, 4.6f * o.coerceAtLeast(0.2f))
                    oval(Dunkel, 11f, -85f, 4.2f, 4.6f * o.coerceAtLeast(0.2f))
                    oval(Color(0x66F0705A), -20f, -75f, 5f, 3.5f)
                    oval(Color(0x66F0705A), 20f, -75f, 5f, 3.5f)
                    drawPath(form { moveTo(-8f, -78f); quadraticTo(0f, -83f, 8f, -78f); quadraticTo(2f, -68f, 0f, -68f); quadraticTo(-2f, -68f, -8f, -78f) }, Color(0xFFF2A23C))
                    drawRoundRect(schal.dunkler(0.12f), Offset(9f, -60f), Size(12f, 30f), CornerRadius(4f))
                    drawRoundRect(schal, Offset(-30f, -65f), Size(60f, 12f), CornerRadius(6f))
                    muetze(Offset(-2f, -106f), 0.95f, -8f)
                }
            }
        }
    }
    pinguin(200f, 1.38f, 0.65f, Color(0xFFD9434E))
    pinguin(90f, 1.05f, 0f, Color(0xFF3E9A7C))
    pinguin(310f, 1.05f, 0.35f, Color(0xFFE59B3B))
    schnee(t, 30, 19)
    drawRect(Color(0xFFF3FAFF), Offset(0f, 272f), Size(W, H - 272f))
    return Feld(Farben(Color(0xFF2B5C8E), Color(0xFFC23440), Color(0xFF2F4A5E), Color(0xFF2B5C8E)), 276f, 492f)
}

internal fun DrawScope.plaetzchen(t: Float): Feld {
    val rot = Color(0xFFB8323F)
    drawRect(Color(0xFFFFF5E8), size = Size(W, H))
    // Karierte Tischdecke, die zum Text hin ausblendet
    for (i in 0..12) drawRect(rot.copy(alpha = 0.16f), Offset(i * 40f - 50f, 0f), Size(20f, H))
    for (j in 0..13) drawRect(rot.copy(alpha = 0.16f), Offset(0f, j * 40f - 10f), Size(W, 20f))
    drawRect(Brush.verticalGradient(listOf(Color(0x00FFF5E8), Color(0xFFFFF5E8)), 236f, 282f), Offset(0f, 236f), Size(W, H - 236f))
    drawRoundRect(Color(0x33000000), Offset(30f, 34f), Size(344f, 224f), CornerRadius(20f))
    drawRoundRect(Color(0xFF8FA0AE), Offset(26f, 26f), Size(348f, 222f), CornerRadius(20f))
    drawRoundRect(Color(0xFFB9C7D1), Offset(34f, 34f), Size(332f, 206f), CornerRadius(14f))
    fun mann(x: Float, y: Float, g: Float, grad: Float, gebissen: Boolean, knopf: Color) = translate(x, y) {
        scale(g, g, pivot = Offset.Zero) {
            rotate(grad, pivot = Offset.Zero) {
                val teig = Color(0xFFC07A3C)
                val guss = Color(0xFFFFF8EE)
                val umriss = Path().apply {
                    fun glied(a: Offset, b: Offset, r: Float) = Path().apply {
                        val w = b - a; val l = w.getDistance(); val n = Offset(-w.y / l * r, w.x / l * r)
                        moveTo(a.x + n.x, a.y + n.y); lineTo(b.x + n.x, b.y + n.y); lineTo(b.x - n.x, b.y - n.y); lineTo(a.x - n.x, a.y - n.y); close()
                        addOval(Rect(b, r))
                    }
                    addOval(Rect(Offset(0f, -46f), 27f))
                    for ((a, b) in listOf(Offset(0f, -8f) to Offset(-40f, -14f), Offset(0f, -8f) to Offset(40f, -14f), Offset(0f, 16f) to Offset(-20f, 54f), Offset(0f, 16f) to Offset(20f, 54f)))
                        op(this, glied(a, b, 13f), PathOperation.Union)
                    op(this, Path().apply { addOval(Rect(-22f, -26f, 22f, 32f)) }, PathOperation.Union)
                    // Da hat jemand schon probiert
                    if (gebissen) for (b in listOf(Offset(28f, 66f), Offset(14f, 60f), Offset(34f, 50f))) op(this, Path().apply { addOval(Rect(b, 10f)) }, PathOperation.Difference)
                }
                translate(3f, 5f) { drawPath(umriss, Color(0x33000000)) }
                drawPath(umriss, teig)
                drawPath(umriss, teig.dunkler(0.16f), style = Stroke(2f))
                clipPath(umriss) {
                    for ((a, b) in listOf(Offset(-42f, -30f) to Offset(-36f, 2f), Offset(42f, -30f) to Offset(36f, 2f), Offset(-36f, 42f) to Offset(-6f, 52f), Offset(36f, 42f) to Offset(6f, 52f)))
                        linie(guss, 3f) { moveTo(a.x, a.y); for (i in 1..6) { val m = a + (b - a) * (i / 6f); lineTo(m.x + (if (i % 2 == 0) 2.5f else -2.5f), m.y + (if (i % 2 == 0) 2.5f else -2.5f)) } }
                }
                for (i in 0..2) drawCircle(knopf, 4f, Offset(0f, -10f + i * 13f))
                if (gebissen) {
                    drawCircle(guss, 6.5f, Offset(-10f, -50f)); drawCircle(guss, 6.5f, Offset(10f, -50f))
                    drawCircle(Dunkel, 3f, Offset(-8f, -47f)); drawCircle(Dunkel, 3f, Offset(12f, -47f))
                    oval(guss, 0f, -33f, 4.5f, 5.5f + welle(t, 0f, 2) * 1.2f)
                } else {
                    drawCircle(guss, 3.6f, Offset(-10f, -50f)); drawCircle(guss, 3.6f, Offset(10f, -50f))
                    linie(guss, 3f) { moveTo(-11f, -38f); quadraticTo(0f, -28f, 11f, -38f) }
                }
                linie(guss, 2.6f) { moveTo(-20f, -62f); for (i in 1..8) lineTo(-20f + i * 5f, -62f - (if (i % 2 == 1) 5f else 0f) - (4 - abs(i - 4)) * 1.6f) }
            }
        }
    }
    mann(98f, 142f, 1.05f, -8f + welle(t) * 5f, false, Color(0xFF3E9A7C))
    mann(302f, 142f, 1.05f, 8f - welle(t, 0.2f) * 5f, false, Color(0xFFE5658F))
    mann(200f, 142f, 1.35f, welle(t, 0f, 4) * 1.5f, true, rot)
    // Krümel und Sterne
    val r = Random(6)
    repeat(12) { drawCircle(Color(0xFFC07A3C), 1.4f + r.nextFloat() * 1.8f, Offset(224f + r.nextFloat() * 32f, 212f + r.nextFloat() * 20f)) }
    for ((m, g) in listOf(Offset(62f, 62f) to 15f, Offset(338f, 62f) to 15f, Offset(142f, 214f) to 13f, Offset(338f, 218f) to 12f, Offset(56f, 216f) to 12f)) {
        drawPath(sternPfad(m, g), Color(0xFFE0A55A)); drawPath(sternPfad(m, g * 0.72f), Color(0xFFFFF8EE))
    }
    return Feld(Farben(rot, rot, Color(0xFF5A3A2A), rot), 262f, 492f)
}

internal fun DrawScope.nikolaus(t: Float): Feld {
    drawRect(Brush.radialGradient(listOf(Color(0xFF3B5AA0), Color(0xFF16254F)), center = Offset(200f, 140f), radius = 400f), size = Size(W, H))
    sternenhimmel(t, 60, 260f, 52)
    schein(Offset(200f, 130f), 160f, Color(0x40FFE0A0))
    val rot = Color(0xFFCF3340)
    val gold = Color(0xFFF2C35A)
    val haut = Color(0xFFF7CFB0)
    translate(-8f, welle(t) * 2f) {
        // Mantel
        drawPath(form { moveTo(132f, 270f); cubicTo(134f, 190f, 160f, 158f, 200f, 158f); cubicTo(240f, 158f, 266f, 190f, 268f, 270f) }, rot)
        drawRect(gold, Offset(194f, 200f), Size(12f, 70f))
        // Stab
        rotate(welle(t, 0.2f) * 2f, pivot = Offset(294f, 270f)) {
            linie(gold, 7f) { moveTo(294f, 274f); lineTo(294f, 92f); cubicTo(294f, 52f, 338f, 56f, 334f, 86f); cubicTo(332f, 104f, 310f, 100f, 314f, 86f) }
            linie(rot, 15f) { moveTo(248f, 206f); quadraticTo(272f, 214f, 288f, 196f) }
            drawCircle(Color.White, 10f, Offset(293f, 194f))
        }
        // Winkt
        rotate(welle(t, 0f, 2) * 12f, pivot = Offset(148f, 204f)) {
            linie(rot, 18f) { moveTo(150f, 208f); quadraticTo(122f, 204f, 114f, 178f) }
            linie(Color.White, 6f) { moveTo(105f, 178f); lineTo(123f, 172f) }
            drawCircle(Color.White, 11f, Offset(110f, 162f)); oval(Color.White, 121f, 160f, 4f, 7f)
        }
        // Gesicht, Bart, Haar
        val weiss = Color(0xFFFBFBFF)
        for (s in listOf(-1f, 1f)) oval(weiss, 200f + s * 38f, 146f, 13f, 26f)
        oval(haut, 200f, 132f, 38f, 38f)
        drawPath(form {
            moveTo(161f, 134f)
            cubicTo(150f, 176f, 168f, 218f, 200f, 232f); cubicTo(232f, 218f, 250f, 176f, 239f, 134f)
            cubicTo(230f, 152f, 216f, 148f, 200f, 148f); cubicTo(184f, 148f, 170f, 152f, 161f, 134f)
        }, weiss)
        linie(Color(0xFFD9DEEF), 2.4f) { moveTo(182f, 182f); quadraticTo(186f, 200f, 194f, 210f); moveTo(218f, 182f); quadraticTo(214f, 200f, 206f, 210f) }
        oval(Color(0xFFC9555A), 200f, 160f, 8f, 5f)
        for (s in listOf(-1f, 1f)) oval(weiss, 200f + s * 13f, 150f, 16f, 7f)
        drawCircle(Color(0xFFF0A58C), 7.5f, Offset(200f, 140f))
        val o = lid(t)
        for (s in listOf(-1f, 1f)) {
            oval(Dunkel, 200f + s * 14f, 126f, 3.6f, 4.4f * o.coerceAtLeast(0.15f))
            linie(weiss, 5f) { moveTo(200f + s * 7f, 115f); quadraticTo(200f + s * 15f, 109f, 200f + s * 23f, 115f) }
            oval(Color(0x55F0705A), 200f + s * 26f, 138f, 7f, 5f)
        }
        // Bischofsmütze
        drawPath(form { moveTo(160f, 108f); quadraticTo(154f, 56f, 200f, 22f); quadraticTo(246f, 56f, 240f, 108f); quadraticTo(200f, 94f, 160f, 108f) }, rot)
        linie(gold, 7f) { moveTo(161f, 104f); quadraticTo(200f, 90f, 239f, 104f) }
        drawRect(gold, Offset(196f, 40f), Size(8f, 50f))
        drawRect(gold, Offset(182f, 58f), Size(36f, 8f))
    }
    // Sack mit Geschenken
    geschenk(Offset(70f, 206f), 30f, Color(0xFF3E9A7C), gold)
    geschenk(Offset(102f, 212f), 24f, Color(0xFFE5658F), Color.White)
    drawPath(form { moveTo(50f, 218f); quadraticTo(86f, 230f, 122f, 218f); cubicTo(146f, 250f, 132f, 276f, 86f, 276f); cubicTo(40f, 276f, 26f, 250f, 50f, 218f) }, Color(0xFFA9774A))
    linie(gold, 4f) { moveTo(50f, 220f); quadraticTo(86f, 232f, 122f, 220f) }
    schnee(t, 26, 63, ruhe = 290f..495f)
    drawRect(Brush.verticalGradient(listOf(Color(0x00F6F8FF), Color(0xFFF6F8FF)), 256f, 282f), Offset(0f, 256f), Size(W, H - 256f))
    return Feld(Farben(rot, rot, Color(0xFF2B3A5E), rot), 278f, 492f)
}

// ---------------- Glück und Feiern ----------------

internal fun DrawScope.glueckschwein(t: Float): Feld {
    drawRect(Brush.radialGradient(listOf(Color(0xFFFFF3C9), Color(0xFFF7D9A0)), center = Offset(200f, 140f), radius = 380f), size = Size(W, H))
    // Strahlen drehen sich ein Stück und passen dann wieder aufeinander
    rotate(t * 30f, pivot = Offset(200f, 150f)) {
        for (i in 0 until 12) rotate(i * 30f, pivot = Offset(200f, 150f)) {
            drawPath(form { moveTo(200f, 150f); lineTo(172f, -260f); lineTo(228f, -260f) }, Color.White.copy(alpha = 0.32f))
        }
    }
    treiben(t, 16, 71, 262f) { m, g, _, a -> kleeblattKlein(m, 7f * g, Color(0xFF6CB06A).copy(alpha = a)) }
    val h = huepfer(t)
    val rosa = Color(0xFFF6A9B8)
    oval(Color(0x2A8A5A2A), 200f, 258f, 74f * (1f - 0.2f * h), 9f)
    translate(0f, -h * 16f) {
        rotate(welle(t) * 4f, pivot = Offset(200f, 254f)) {
            for (x in listOf(162f, 188f, 216f, 242f)) drawRoundRect(rosa.dunkler(0.1f), Offset(x - 10f, 222f), Size(20f, 34f), CornerRadius(8f))
            linie(rosa.dunkler(0.14f), 5f) { moveTo(278f, 178f); cubicTo(302f, 168f, 300f, 194f, 288f, 184f); cubicTo(282f, 172f, 306f, 164f, 312f, 178f) }
            oval(rosa, 206f, 186f, 82f, 56f)
            for (s in listOf(-1f, 1f)) drawPath(form {
                moveTo(168f + s * 40f, 108f); quadraticTo(168f + s * 62f, 78f + welle(t, 0.4f, 2) * 4f, 168f + s * 54f, 126f); lineTo(168f + s * 26f, 112f)
            }, rosa.dunkler(0.12f))
            drawCircle(rosa.heller(0.12f), 54f, Offset(168f, 152f))
            oval(rosa.dunkler(0.1f), 168f, 168f, 24f, 17f)
            oval(Color(0xFFB5596E), 160f, 168f, 4f, 6f); oval(Color(0xFFB5596E), 176f, 168f, 4f, 6f)
            val o = lid(t)
            auge(Offset(148f, 138f), 9f, o); auge(Offset(188f, 138f), 9f, o)
            oval(Color(0x55E5455F), 128f, 162f, 9f, 6f); oval(Color(0x55E5455F), 208f, 162f, 9f, 6f)
            linie(Color(0xFFB5596E), 3f) { moveTo(152f, 188f); quadraticTo(168f, 200f, 184f, 188f) }
            // Kleeblatt im Mundwinkel
            linie(Color(0xFF3F8A4A), 3f) { moveTo(184f, 190f); quadraticTo(206f, 200f, 222f, 192f) }
            kleeblattKlein(Offset(232f, 186f), 17f, Color(0xFF4FA35A))
            // Zylinder
            val hut = Color(0xFF38435A)
            rotate(-10f, pivot = Offset(166f, 104f)) {
                drawRoundRect(hut, Offset(126f, 98f), Size(80f, 9f), CornerRadius(4.5f))
                drawRoundRect(hut, Offset(140f, 50f), Size(52f, 52f), CornerRadius(5f))
                drawRect(Color(0xFFD9434E), Offset(140f, 84f), Size(52f, 12f))
            }
        }
    }
    val braun = Color(0xFF7A3E2A)
    return Feld(Farben(Color(0xFF2F7A42), Color(0xFF2F7A42), braun, Color(0xFF2F7A42)), 266f, 490f)
}

private fun DrawScope.kleeblattKlein(m: Offset, r: Float, farbe: Color) {
    for (i in 0..3) rotate(45f + i * 90f, pivot = m) { drawPath(herzPfad(Offset(m.x, m.y - r * 0.72f), r * 0.72f), farbe) }
}

internal fun DrawScope.mitternacht(t: Float): Feld {
    drawRect(Brush.radialGradient(listOf(Color(0xFF2A3566), Color(0xFF0E1330)), center = Offset(200f, 140f), radius = 420f), size = Size(W, H))
    val gold = Color(0xFFF4C95D)
    rakete(Offset(62f, 80f), 56f, Color(0xFFFF8FB0), gold, t, 0.42f, 21)
    rakete(Offset(342f, 70f), 58f, Color(0xFF7FD8FF), Color.White, t, 0.55f, 22)
    rakete(Offset(350f, 214f), 40f, Color(0xFFB9F2A0), gold, t, 0.8f, 23)
    rakete(Offset(48f, 214f), 42f, gold, Color(0xFFFF9E5C), t, 0.68f, 24)
    val m = Offset(200f, 142f)
    schein(m, 170f, gold.copy(alpha = 0.25f + 0.08f * welle(t)))
    drawCircle(gold.dunkler(0.2f), 104f, m)
    drawCircle(Brush.linearGradient(listOf(Color(0xFFFFE9A8), gold, Color(0xFFC8923A)), start = Offset(120f, 60f), end = Offset(280f, 230f)), 100f, m)
    drawCircle(Color(0xFF172048), 86f, m)
    for (i in 0 until 60) {
        val w = i * KREIS / 60f
        val lang = i % 5 == 0
        drawLine(gold.copy(alpha = if (lang) 1f else 0.5f), m + Offset(sin(w), -cos(w)) * (if (lang) 68f else 76f), m + Offset(sin(w), -cos(w)) * 80f, if (lang) 3.4f else 1.2f, StrokeCap.Round)
    }
    // Zeiger stehen genau auf zwölf, der Sekundenzeiger dreht eine Runde
    fun zeiger(grad: Float, l: Float, d: Float, f: Color) = rotate(grad, pivot = m) {
        drawPath(form { moveTo(m.x - d, m.y + 12f); lineTo(m.x - d * 0.7f, m.y - l * 0.8f); lineTo(m.x, m.y - l); lineTo(m.x + d * 0.7f, m.y - l * 0.8f); lineTo(m.x + d, m.y + 12f) }, f)
    }
    zeiger(-1.5f, 44f, 5f, Color(0xFFFFE9A8))
    zeiger(0f, 68f, 3.4f, Color.White)
    zeiger(t * 360f, 72f, 1.2f, Color(0xFFFF8A7A))
    drawCircle(gold, 7f, m)
    konfettiRegen(t, 40, 81, 262f, listOf(gold, Color(0xFFFF8FB0), Color.White, Color(0xFF7FD8FF)))
    return Feld(Farben(gold, Color.White, Color(0xFFE6E9FF), gold), 256f, 490f)
}

internal fun DrawScope.partykater(t: Float): Feld {
    drawRect(Brush.radialGradient(listOf(Color(0xFF5CC6BE), Color(0xFF2A8F92)), center = Offset(200f, 130f), radius = 400f), size = Size(W, H))
    konfettiRegen(t, 60, 91, 262f, listOf(Gelb, Rosa, Color.White, Orange, Color(0xFFB9A2F0)))
    val fell = Color(0xFFF2A24A)
    val streifen = Color(0xFFD97F28)
    rotate(welle(t) * 3f, pivot = Offset(180f, 270f)) {
        // Schwanz und Körper
        linie(fell, 17f) { moveTo(244f, 258f); cubicTo(300f, 262f, 316f, 220f, 296f + welle(t, 0.2f) * 10f, 192f) }
        drawPath(form { moveTo(116f, 276f); cubicTo(112f, 212f, 140f, 186f, 180f, 186f); cubicTo(220f, 186f, 248f, 212f, 244f, 276f) }, fell)
        drawPath(form { moveTo(152f, 276f); cubicTo(150f, 230f, 164f, 210f, 180f, 210f); cubicTo(196f, 210f, 210f, 230f, 208f, 276f) }, Color(0xFFFFE6C4))
        // Kopf
        for (s in listOf(-1f, 1f)) {
            drawPath(form { moveTo(180f + s * 60f, 146f); lineTo(180f + s * 58f, 76f); lineTo(180f + s * 14f, 104f) }, fell)
            drawPath(form { moveTo(180f + s * 53f, 126f); lineTo(180f + s * 52f, 90f); lineTo(180f + s * 28f, 106f) }, Color(0xFFF7C1B0))
        }
        oval(fell, 180f, 146f, 64f, 52f)
        for (s in listOf(-1f, 1f)) for (i in 0..1) linie(streifen, 5f) { moveTo(180f + s * 61f, 142f + i * 14f); lineTo(180f + s * 44f, 145f + i * 11f) }
        linie(streifen, 5f) { moveTo(180f, 98f); lineTo(180f, 114f); moveTo(168f, 100f); lineTo(170f, 112f); moveTo(192f, 100f); lineTo(190f, 112f) }
        val o = lid(t, 0.72f)
        auge(Offset(155f, 140f), 13f, o, Offset(4f, 2f)); auge(Offset(205f, 140f), 13f, o, Offset(4f, 2f))
        oval(Color(0xFFFFE6C4), 180f, 168f, 24f, 16f)
        drawPath(form { moveTo(173f, 156f); lineTo(187f, 156f); lineTo(180f, 164f) }, Color(0xFFE5658F))
        for (s in listOf(-1f, 1f)) for (i in 0..1) drawLine(Color.White.copy(alpha = 0.8f), Offset(180f + s * 28f, 166f + i * 7f), Offset(180f + s * 76f, 160f + i * 14f), 1.8f, StrokeCap.Round)
        partyhut(Offset(182f, 102f), 1.15f, Rosa, 6f)
        // Tröte: rollt aus und wieder ein
        val lang = 24f + 74f * (0.5f + 0.5f * cos(KREIS * t * 2f))
        drawLine(Gelb, Offset(196f, 173f), Offset(222f, 178f), 8f, StrokeCap.Round)
        rotate(8f, pivot = Offset(222f, 178f)) {
            drawRoundRect(Rosa, Offset(222f, 171f), Size(lang, 14f), CornerRadius(5f))
            var x = 230f
            while (x < 220f + lang) { drawRect(Color.White.copy(alpha = 0.7f), Offset(x, 171f), Size(5f, 14f)); x += 14f }
            drawCircle(Rosa, 11f, Offset(222f + lang, 174f)); drawCircle(Color.White.copy(alpha = 0.7f), 6f, Offset(222f + lang, 174f)); drawCircle(Rosa, 3f, Offset(222f + lang, 174f))
        }
    }
    drawRect(Brush.verticalGradient(listOf(Color(0x001F6F78), Color(0xFF1F6F78)), 240f, 280f), Offset(0f, 240f), Size(W, H - 240f))
    return Feld(Farben(Color(0xFFFFE08A), Color.White, Color(0xFFE9F8F6), Color(0xFFFFE08A)), 268f, 490f)
}

internal fun DrawScope.dino(t: Float, schule: Boolean): Feld {
    himmel(listOf(Color(0xFFCDEFFA), Color(0xFFEFFAE6), Color(0xFFFFF9DF)))
    wolke(Offset(70f + welle(t) * 8f, 58f), 1f, Color.White); wolke(Offset(340f - welle(t) * 7f, 84f), 0.8f, Color.White)
    drawPath(form { moveTo(-20f, 260f); lineTo(60f, 150f); lineTo(86f, 150f); lineTo(156f, 260f) }, Color(0xFFD8B79A))
    drawPath(form { moveTo(54f, 158f); lineTo(60f, 150f); lineTo(86f, 150f); lineTo(94f, 162f); quadraticTo(82f, 172f, 74f, 160f); quadraticTo(66f, 176f, 54f, 158f) }, Color(0xFFF08A5C))
    for (i in 0..3) { val p = (i + t) / 4f; drawCircle(Color.White.copy(alpha = 0.7f * (1f - p)), 6f + p * 12f, Offset(73f + welle(p) * 6f, 144f - p * 60f)) }
    huegel(250f, 236f, 246f, Color(0xFFA9D48A))
    val gruen = Color(0xFF58B27A)
    val bauch = Color(0xFFE6F2B8)
    val h = huepfer(t)
    oval(Color(0x2A3A6A3A), 214f, 264f, 66f * (1f - h * 0.2f), 8f)
    translate(0f, -h * 14f) {
        rotate(welle(t) * 3f, pivot = Offset(214f, 262f)) {
            // Schwanz mit Zacken
            drawPath(form { moveTo(246f, 196f); cubicTo(290f, 210f, 316f, 236f, 344f, 214f + welle(t, 0.2f, 2) * 8f); cubicTo(330f, 262f, 270f, 264f, 232f, 250f) }, gruen)
            for (i in 0..3) drawPath(form { val x = 244f + i * 7f; val y = 116f + i * 24f; moveTo(x - 4f, y); lineTo(x + 18f, y + 6f); lineTo(x, y + 18f) }, Orange)
            for (x in listOf(192f, 234f)) drawRoundRect(gruen.dunkler(0.1f), Offset(x - 14f, 228f), Size(30f, 36f), CornerRadius(12f))
            oval(gruen, 212f, 198f, 46f, 52f)
            oval(bauch, 200f, 206f, 28f, 40f)
            for (i in 0..2) linie(gruen.copy(alpha = 0.5f), 2f) { moveTo(182f, 190f + i * 14f); quadraticTo(200f, 197f + i * 14f, 218f, 190f + i * 14f) }
            if (schule) {
                drawRoundRect(Color(0xFFD9434E), Offset(240f, 160f), Size(34f, 52f), CornerRadius(9f))
                drawRoundRect(Color(0xFFF4C95D), Offset(246f, 186f), Size(22f, 16f), CornerRadius(4f))
                linie(Color(0xFFB5303B), 7f) { moveTo(240f, 166f); quadraticTo(216f, 160f, 218f, 196f) }
            }
            // Kopf
            drawPath(form {
                moveTo(250f, 116f); cubicTo(250f, 74f, 204f, 66f, 178f, 84f); cubicTo(146f, 88f, 126f, 104f, 128f, 126f)
                cubicTo(130f, 152f, 176f, 156f, 200f, 156f); cubicTo(236f, 160f, 252f, 146f, 250f, 116f)
            }, gruen)
            linie(Dunkel, 3.2f) { moveTo(136f, 130f); quadraticTo(164f, 146f, 200f, 134f) }
            for (i in 0..2) drawPath(form { moveTo(146f + i * 14f, 134f + i * 2f); lineTo(154f + i * 14f, 136f + i); lineTo(150f + i * 14f, 144f + i) }, Color.White)
            drawCircle(Dunkel, 2.4f, Offset(138f, 112f)); drawCircle(Dunkel, 2.4f, Offset(147f, 108f))
            auge(Offset(196f, 104f), 13f, lid(t), Offset(-4f, 1f))
            oval(Color(0x66F0705A), 212f, 128f, 9f, 6f)
            if (!schule) partyhut(Offset(214f, 80f), 0.95f, Lila, 16f)
            // Ärmchen
            rotate(welle(t, 0f, 2) * 14f, pivot = Offset(190f, 178f)) { linie(gruen.dunkler(0.12f), 13f) { moveTo(190f, 178f); quadraticTo(170f, 184f, 158f, 172f) } }
        }
        // Luftballon oder Stift in der Hand
        if (schule) rotate(-24f + welle(t, 0f, 2) * 6f, pivot = Offset(156f, 172f)) {
            drawRect(Gelb, Offset(150f, 112f), Size(12f, 66f)); drawRect(Rosa, Offset(150f, 176f), Size(12f, 9f))
            drawPath(form { moveTo(150f, 112f); lineTo(162f, 112f); lineTo(156f, 96f) }, Color(0xFFF3D9B0)); drawCircle(Dunkel, 2f, Offset(156f, 99f))
        } else ballon(Offset(112f + welle(t) * 6f, 62f), 26f, 32f, Rosa, Offset(156f, 172f))
    }
    gras(262f, Color(0xFF8CC46E), 15, t)
    drawRect(Color(0xFFFFFBEA), Offset(0f, 270f), Size(W, H - 270f))
    return Feld(Farben(Color(0xFFD9620F), Color(0xFF2F8A5A), Color(0xFF3B4A3D), Color(0xFFD9620F)), 274f, 490f)
}

internal fun DrawScope.weltraum(t: Float): Feld {
    drawRect(Brush.linearGradient(listOf(Color(0xFF1A1740), Color(0xFF3A2A78), Color(0xFF6A3F96)), start = Offset.Zero, end = Offset(W, H)), size = Size(W, H))
    sternenhimmel(t, 120, H, 35, 0.8f)
    // Sterne ziehen vorbei, so scheint die Rakete zu fliegen
    treiben(t, 18, 36, 262f) { m, g, _, a -> drawLine(Color.White.copy(alpha = a * 0.5f), m, Offset(m.x, m.y - 16f * g), 1.6f, StrokeCap.Round) }
    val ring = Offset(326f, 78f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD79A), Color(0xFFE8864A)), center = Offset(314f, 64f), radius = 50f), 30f, ring)
    rotate(-18f, pivot = ring) {
        drawArc(Color(0xFFFFE9C4), 20f, 320f - 180f, false, Offset(ring.x - 50f, ring.y - 11f), Size(100f, 22f), style = Stroke(5f, cap = StrokeCap.Round))
    }
    val erde = Offset(56f, 92f)
    drawCircle(Color(0xFF6CC8E8), 25f, erde)
    clipPath(Path().apply { addOval(Rect(erde, 25f)) }) { oval(Color(0xFF7FC97A), 46f, 82f, 15f, 9f); oval(Color(0xFF7FC97A), 68f, 104f, 13f, 9f) }
    drawCircle(Color(0xFFCFC9E8), 15f, Offset(344f, 206f)); drawCircle(Color(0xFFB4ACD6), 4f, Offset(339f, 202f)); drawCircle(Color(0xFFB4ACD6), 2.6f, Offset(349f, 210f))
    translate(0f, welle(t) * 6f) {
        rotate(18f + welle(t, 0.2f) * 3f, pivot = Offset(200f, 140f)) {
            val flackern = 1f + 0.16f * welle(t, 0f, 5)
            for ((l, b, f) in listOf(Triple(66f, 22f, Color(0xFFFF7A3C)), Triple(46f, 15f, Gelb), Triple(26f, 8f, Color(0xFFFFF6D0)))) drawPath(form {
                moveTo(200f - b, 204f); quadraticTo(200f - b * 0.9f, 204f + l * 0.5f, 200f, 204f + l * flackern); quadraticTo(200f + b * 0.9f, 204f + l * 0.5f, 200f + b, 204f)
            }, f)
            for (s in listOf(-1f, 1f)) drawPath(form { moveTo(200f + s * 32f, 150f); quadraticTo(200f + s * 64f, 176f, 200f + s * 56f, 214f); lineTo(200f + s * 26f, 196f) }, Color(0xFFD9434E))
            val rumpf = form { moveTo(200f, 30f); cubicTo(250f, 80f, 246f, 160f, 226f, 204f); lineTo(174f, 204f); cubicTo(154f, 160f, 150f, 80f, 200f, 30f) }
            drawPath(rumpf, Brush.horizontalGradient(listOf(Color.White, Color(0xFFF1F1FA), Color(0xFFC4C6E0)), 160f, 240f))
            clipPath(rumpf) { drawRect(Color(0xFFD9434E), Offset(150f, 20f), Size(100f, 48f)); drawRect(Color(0xFFD9434E), Offset(150f, 184f), Size(100f, 10f)) }
            drawCircle(Color(0xFFF4C95D), 25f, Offset(200f, 112f)); drawCircle(Color(0xFF8FD6EE), 20f, Offset(200f, 112f))
            gesicht(Offset(200f, 111f), 0.62f, Dunkel)
            drawArc(Color.White.copy(alpha = 0.7f), 190f, 60f, false, Offset(184f, 96f), Size(32f, 32f), style = Stroke(3f, cap = StrokeCap.Round))
            drawCircle(Color(0xFF6F78B8), 7f, Offset(200f, 160f)); drawCircle(Color(0xFFB9C4F0), 4f, Offset(200f, 160f))
        }
    }
    return Feld(Farben(Gelb, Color.White, Color(0xFFE9E4FF), Gelb), 282f, 490f)
}

// ---------------- Lieb haben ----------------

internal fun DrawScope.baer(t: Float, anlass: Anlass): Feld {
    val krank = anlass == Anlass.BESSERUNG
    val oben = if (krank) Color(0xFFD9ECF2) else Color(0xFFFFE3E0)
    himmel(listOf(oben, Color(0xFFFFF8F0)))
    val rot = Color(0xFFDB4C62)
    if (krank) treiben(t, 14, 101, 262f, steigend = true) { m, g, _, a -> drawPath(herzPfad(m, 6f * g), Color(0xFF7FB9C9).copy(alpha = a * 0.8f)) }
    else herzen(t, 18, 101, 262f, listOf(Color(0xFFF2A0AC), rot.copy(alpha = 0.7f), Color(0xFFF7C4B0)))
    val fell = Color(0xFFB27A4C)
    val hell = Color(0xFFF0D3AE)
    rotate(welle(t) * 3f, pivot = Offset(200f, 270f)) {
        drawPath(form { moveTo(128f, 276f); cubicTo(120f, 200f, 146f, 158f, 200f, 158f); cubicTo(254f, 158f, 280f, 200f, 272f, 276f) }, fell)
        oval(hell, 200f, 246f, 40f, 44f)
        for (s in listOf(-1f, 1f)) { drawCircle(fell, 22f, Offset(200f + s * 50f, 68f)); drawCircle(hell.dunkler(0.08f), 13f, Offset(200f + s * 50f, 69f)) }
        oval(fell, 200f, 114f, 68f, 60f)
        oval(hell, 200f, 138f, 29f, 23f)
        oval(Dunkel, 200f, 127f, 10f, 7f)
        linie(Dunkel, 3f) { moveTo(200f, 133f); lineTo(200f, 141f); moveTo(188f, 142f); quadraticTo(194f, 149f, 200f, 141f); quadraticTo(206f, 149f, 212f, 142f) }
        val o = if (krank) 0.55f * lid(t) else lid(t)
        for (s in listOf(-1f, 1f)) {
            if (o < 0.2f) linie(Dunkel, 3f) { moveTo(200f + s * 29f - 7f, 104f); quadraticTo(200f + s * 29f, 109f, 200f + s * 29f + 7f, 104f) }
            else { oval(Dunkel, 200f + s * 29f, 104f, 6.5f, 7.5f * o); drawCircle(Color.White, 2f, Offset(200f + s * 29f - 2f, 104f - 3f * o)) }
            oval(Color(0x66F0705A), 200f + s * 46f, 128f, 10f, 7f)
        }
        if (krank) {
            // Pflaster, Fieberthermometer und Schal
            rotate(-24f, pivot = Offset(164f, 78f)) { drawRoundRect(Color(0xFFF7DDB8), Offset(142f, 70f), Size(44f, 16f), CornerRadius(8f)); drawRect(Color(0xFFE9C592), Offset(157f, 70f), Size(14f, 16f)) }
            rotate(-20f + welle(t, 0f, 2) * 4f, pivot = Offset(212f, 144f)) {
                drawRoundRect(Color.White, Offset(212f, 139f), Size(58f, 9f), CornerRadius(4.5f)); drawRoundRect(rot, Offset(216f, 142f), Size(34f, 3f), CornerRadius(1.5f)); drawCircle(rot, 6f, Offset(268f, 143.5f))
            }
            drawRoundRect(Color(0xFF4E9DB0), Offset(142f, 168f), Size(116f, 22f), CornerRadius(11f))
            drawRoundRect(Color(0xFF3F8899), Offset(222f, 176f), Size(24f, 54f), CornerRadius(6f))
            for (i in 0..2) drawRect(Color.White.copy(alpha = 0.75f), Offset(222f, 192f + i * 13f), Size(24f, 4f))
            // Tasse Tee mit Dampf
            for (i in 0..2) linie(Color.White.copy(alpha = 0.8f), 3f) { moveTo(188f + i * 12f, 206f); quadraticTo(184f + i * 12f + welle(t, i * 0.3f) * 6f, 198f, 188f + i * 12f + welle(t, i * 0.3f + 0.2f) * 4f, 188f) }
        }
    }
    val hand = Offset(200f, 226f)
    when {
        krank -> {
            drawRoundRect(Color(0xFFF08A5C), Offset(174f, 212f), Size(52f, 40f), CornerRadius(8f)); drawPath(herzPfad(Offset(200f, 232f), 8f), Color.White)
            drawArc(Color(0xFFF08A5C), -80f, 160f, false, Offset(216f, 218f), Size(22f, 24f), style = Stroke(6f))
        }
        anlass == Anlass.MUTTERTAG || anlass == Anlass.DANKE -> {
            listOf(-30f to Rosa, -12f to Gelb, 10f to Color(0xFFB79AE0), 28f to Orange).forEachIndexed { i, (dx, f) ->
                val kopf = Offset(200f + dx * 1.5f + welle(t, i * 0.2f) * 2f, 190f - (if (i in 1..2) 14f else 0f))
                linie(Color(0xFF5C9A57), 3f) { moveTo(200f, 244f); lineTo(kopf.x, kopf.y) }
                blume(kopf, 15f, f, Color(0xFFFFF1C9), 6, i * 20f + welle(t, i * 0.2f) * 8f)
            }
            drawPath(form { moveTo(166f, 206f); quadraticTo(200f, 220f, 234f, 206f); lineTo(208f, 262f); lineTo(192f, 262f) }, Color(0xFFFFF8EE))
            drawPath(form { moveTo(200f, 215f); lineTo(234f, 206f); lineTo(208f, 262f) }, Color(0xFFF3E2D2))
        }
        else -> {
            val puls = 1f + 0.07f * welle(t, 0.25f, 2)
            drawPath(herzPfad(hand, 34f * puls), rot); oval(Color.White.copy(alpha = 0.45f), 178f, 206f, 8f, 5f)
        }
    }
    for (s in listOf(-1f, 1f)) linie(fell.dunkler(0.1f), 24f) { moveTo(200f + s * 62f, 214f); quadraticTo(200f + s * 58f, 244f, 200f + s * 32f, 238f) }
    drawRect(Color(0xFFFFF8F0), Offset(0f, 268f), Size(W, H - 268f))
    val f = if (krank) Color(0xFF2F7F92) else Color(0xFFC23A52)
    return Feld(Farben(f, f, Color(0xFF5A4038), f), 270f, 490f)
}

internal fun DrawScope.voegel(t: Float): Feld {
    himmel(listOf(Color(0xFFFFD9CF), Color(0xFFFFEDE2), Color(0xFFFFF9F2)))
    schein(Offset(200f, 110f), 150f, Color(0x99FFF6DC)); drawCircle(Color(0xFFFFF2CE), 74f, Offset(200f, 108f))
    val ast = Color(0xFF8A6248)
    linie(ast, 9f) { moveTo(-10f, 232f); cubicTo(110f, 200f, 260f, 236f, 410f, 196f) }
    linie(ast, 5f) { moveTo(300f, 214f); quadraticTo(336f, 180f, 362f, 172f); moveTo(70f, 216f); quadraticTo(44f, 184f, 26f, 180f) }
    listOf(Offset(362f, 172f), Offset(338f, 188f), Offset(26f, 180f), Offset(48f, 194f), Offset(384f, 200f), Offset(16f, 226f), Offset(318f, 208f)).forEachIndexed { i, m -> blume(m, 12f, Color(0xFFF7A9B8), Color(0xFFFFF1C9), 5, i * 24f + welle(t, i * 0.2f) * 8f) }
    // Sie rücken zusammen und geben sich ein Küsschen
    val nah = 0.5f + 0.5f * cos(KREIS * t)
    fun vogel(s: Float, farbe: Color, x: Float) = scale(s, 1f, pivot = Offset(x, 180f)) {
        rotate(8f * nah, pivot = Offset(x, 214f)) {
            linie(Color(0xFFE59B3B), 3f) { moveTo(x - 6f, 206f); lineTo(x - 6f, 218f); moveTo(x + 8f, 206f); lineTo(x + 8f, 218f) }
            drawPath(form { moveTo(x - 34f, 184f); lineTo(x - 78f, 208f + welle(t, 0f, 2) * 4f); lineTo(x - 66f, 190f); lineTo(x - 82f, 188f); lineTo(x - 30f, 160f) }, farbe.dunkler(0.18f))
            oval(farbe, x, 174f, 42f, 37f)
            drawCircle(farbe, 27f, Offset(x + 16f, 136f))
            oval(farbe.heller(0.55f), x + 14f, 186f, 25f, 22f)
            rotate(-10f + welle(t, 0.1f, 2) * 5f, pivot = Offset(x + 4f, 164f)) { oval(farbe.dunkler(0.14f), x - 14f, 172f, 24f, 14f) }
            drawPath(form { moveTo(x + 39f, 128f); lineTo(x + 56f, 137f); lineTo(x + 39f, 144f) }, Color(0xFFF2A23C))
            linie(Dunkel, 3f) { moveTo(x + 18f, 132f); quadraticTo(x + 24f, 126f, x + 30f, 132f) }
            oval(Color(0x77F0705A), x + 23f, 143f, 6f, 4.5f)
        }
    }
    vogel(1f, Color(0xFF5C9FD0), 136f + 6f * nah)
    vogel(-1f, Color(0xFFE8788C), 264f - 6f * nah)
    val r = Color(0xFFDB4C62)
    drawPath(herzPfad(Offset(200f, 92f - 6f * nah), 17f + 6f * nah), r.copy(alpha = 0.35f + 0.65f * nah))
    herzen(t, 14, 111, 262f, listOf(r.copy(alpha = 0.6f), Color(0xFFF7A9B8)))
    return Feld(Farben(Color(0xFFC23A52), Color(0xFFC23A52), Color(0xFF5A4038), Color(0xFFC23A52)), 256f, 490f)
}

// ---------------- Ostern ----------------

internal fun DrawScope.huhn(t: Float): Feld {
    himmel(listOf(Color(0xFFFFE9A8), Color(0xFFFFF4D2), Color(0xFFFFFBEE)))
    huegel(240f, 226f, 238f, Color(0xFFB4DB8E))
    val stroh = Color(0xFFE0B25A)
    val schreck = huepfer(t, 0f, 2)
    // Huhn hebt ab und staunt über das bunte Ei
    osterei(Offset(200f, 214f), 52f, Color(0xFF6FB8D8), 0, welle(t, 0f, 2) * 5f)
    translate(0f, -18f - schreck * 12f) {
        for (s in listOf(-1f, 1f)) {
            linie(Color(0xFFF2A23C), 4f) { moveTo(200f + s * 24f, 186f); lineTo(200f + s * 32f, 208f); moveTo(200f + s * 32f, 208f); lineTo(200f + s * 42f, 210f); moveTo(200f + s * 32f, 208f); lineTo(200f + s * 24f, 214f) }
            rotate(s * (-20f - schreck * 34f), pivot = Offset(200f + s * 52f, 142f)) {
                drawPath(form { moveTo(200f + s * 48f, 126f); cubicTo(200f + s * 96f, 122f, 200f + s * 116f, 148f, 200f + s * 106f, 160f); lineTo(200f + s * 96f, 158f); lineTo(200f + s * 92f, 170f); lineTo(200f + s * 80f, 164f); lineTo(200f + s * 72f, 174f); lineTo(200f + s * 48f, 162f) }, Color(0xFFF3E6D8))
            }
        }
        drawPath(form { moveTo(200f, 52f); cubicTo(244f, 52f, 240f, 96f, 254f, 122f); cubicTo(276f, 168f, 246f, 194f, 200f, 194f); cubicTo(154f, 194f, 124f, 168f, 146f, 122f); cubicTo(160f, 96f, 156f, 52f, 200f, 52f) }, Color(0xFFFFFCF6))
        for (j in 0..1) for (i in -2..2) linie(Color(0xFFEADBC8), 2.6f) { val x = 200f + i * 19f + j * 9f; val y = 150f + j * 15f; moveTo(x - 7f, y); quadraticTo(x, y + 8f, x + 7f, y) }
        for ((dx, r) in listOf(-15f to 10f, 0f to 13f, 15f to 10f)) drawCircle(Color(0xFFDB4C4C), r, Offset(200f + dx, 48f - (r - 10f)))
        auge(Offset(180f, 84f), 16f, 1f, Offset(2f, 6f)); auge(Offset(220f, 84f), 16f, 1f, Offset(-2f, 6f))
        drawPath(form { moveTo(188f, 101f); quadraticTo(200f, 95f, 212f, 101f); lineTo(200f, 110f) }, Color(0xFFF2A23C))
        drawPath(form { moveTo(190f, 108f); lineTo(210f, 108f); lineTo(200f, 116f + schreck * 6f) }, Color(0xFFD9822A))
        oval(Color(0xFFDB4C4C), 200f, 124f + schreck * 4f, 6f, 9f)
        oval(Color(0x55F0705A), 160f, 106f, 9f, 6f); oval(Color(0x55F0705A), 240f, 106f, 9f, 6f)
        for (s in listOf(-1f, 1f)) for (i in 0..1) drawLine(Color(0xFFD9822A), Offset(200f + s * (56f + i * 10f), 52f - i * -16f), Offset(200f + s * (70f + i * 12f), 40f - i * -14f), 3.4f, StrokeCap.Round)
    }
    // Nest davor
    val r = Random(18)
    repeat(70) {
        val x = 118f + r.nextFloat() * 164f
        val y = 238f + r.nextFloat() * 20f
        rotate((r.nextFloat() - 0.5f) * 70f, pivot = Offset(x, y)) { drawLine(stroh.dunkler(r.nextFloat() * 0.25f), Offset(x - 18f, y), Offset(x + 18f, y), 3.2f, StrokeCap.Round) }
    }
    osterei(Offset(74f, 238f), 32f, Rosa, 1, -12f); osterei(Offset(330f, 240f), 34f, Lila, 2, 10f); osterei(Offset(40f, 248f), 26f, Gelb, 3, 16f)
    gras(262f, Color(0xFF8CC46E), 41, t)
    drawRect(Color(0xFFFFFBEE), Offset(0f, 270f), Size(W, H - 270f))
    return Feld(Farben(Color(0xFFD9620F), Color(0xFF3E8A4C), Color(0xFF4A4A36), Color(0xFFD9620F)), 272f, 490f)
}

internal fun DrawScope.kueken(t: Float): Feld {
    himmel(listOf(Color(0xFFBFE6F7), Color(0xFFE6F6EE), Color(0xFFFFFBEA)))
    wolke(Offset(84f + welle(t) * 8f, 56f), 1.1f, Color.White); wolke(Offset(322f - welle(t) * 8f, 44f), 0.8f, Color.White)
    huegel(230f, 218f, 232f, Color(0xFFB9E09A))
    schmetterling(Offset(200f + welle(t) * 26f, 66f + welle(t, 0.2f, 2) * 8f), 1.1f, Rosa, t, 0f)
    fun ei(x: Float, g: Float, farbe: Color, versatz: Float) = translate(x, 258f) {
        scale(g, g, pivot = Offset.Zero) {
            // Taucht langsam auf und wieder ab; in der Mitte schaut es beim Standbild ganz heraus
            val hoch = (0.5f + 0.5f * cos(KREIS * (t + versatz))).let { it * it * (3 - 2 * it) }
            val y = -44f - 34f * hoch
            val gelb = Color(0xFFFFD658)
            translate(welle(t, versatz, 2) * 2f, 0f) {
                for (s in listOf(-1f, 1f)) rotate(s * (-20f - 26f * huepfer(t, versatz, 4) * hoch), pivot = Offset(s * 24f, y + 10f)) { oval(gelb.dunkler(0.08f), s * 34f, y + 14f, 13f, 8f) }
                oval(gelb, 0f, y + 14f, 31f, 32f)
                linie(gelb.dunkler(0.1f), 3f) { moveTo(-4f, y - 16f); quadraticTo(-8f, y - 26f, -2f, y - 28f); moveTo(2f, y - 16f); quadraticTo(6f, y - 28f, 11f, y - 25f) }
                val o = lid((t + versatz) % 1f)
                oval(Dunkel, -11f, y + 4f, 4f, 4.8f * o.coerceAtLeast(0.15f)); oval(Dunkel, 11f, y + 4f, 4f, 4.8f * o.coerceAtLeast(0.15f))
                drawPath(form { moveTo(-7f, y + 11f); lineTo(7f, y + 11f); lineTo(0f, y + 19f) }, Orange)
                oval(Color(0x66F0705A), -20f, y + 13f, 5f, 3.6f); oval(Color(0x66F0705A), 20f, y + 13f, 5f, 3.6f)
            }
            val schale = form {
                moveTo(-37f, -40f)
                for (i in 1..8) lineTo(-37f + i * 9.25f, -40f + (if (i % 2 == 1) 11f else 0f))
                cubicTo(40f, -8f, 22f, 6f, 0f, 6f); cubicTo(-22f, 6f, -40f, -8f, -37f, -40f)
            }
            drawPath(schale, farbe)
            clipPath(schale) { for (i in -2..2) drawCircle(Color.White.copy(alpha = 0.7f), 4.5f, Offset(i * 16f, -14f + (if (i % 2 == 0) 0f else 8f))) }
            // Hütchen aus Schale
            rotate(-14f, pivot = Offset(0f, y - 14f)) {
                drawPath(form { moveTo(-23f, y - 8f); quadraticTo(-18f, y - 34f, 0f, y - 35f); quadraticTo(18f, y - 34f, 23f, y - 8f); for (i in 1..5) lineTo(23f - i * 9.2f, y - 8f - (if (i % 2 == 1) 8f else 0f)) }, farbe)
            }
        }
    }
    gras(250f, Color(0xFF9CCF7C), 45, t)
    ei(84f, 0.92f, Color(0xFFF7A9B8), 0.4f)
    ei(316f, 0.92f, Color(0xFFA9C8F2), 0.7f)
    ei(200f, 1.4f, Color(0xFFFFFDF6), 0f)
    gras(268f, Color(0xFF7FBF62), 46, t)
    drawRect(Color(0xFFFFFBEA), Offset(0f, 274f), Size(W, H - 274f))
    return Feld(Farben(Color(0xFF3E8A4C), Color(0xFFE07A1F), Color(0xFF4A4A36), Color(0xFF3E8A4C)), 276f, 490f)
}

// ---------------- Alltag ----------------

internal fun DrawScope.grill(t: Float): Feld {
    himmel(listOf(Color(0xFF7EC8E3), Color(0xFFBFE6EE), Color(0xFFF3FAEC)))
    val sonne = Offset(338f, 58f)
    schein(sonne, 70f, Color(0x99FFF0A8)); drawCircle(Color(0xFFFFE07A), 26f, sonne)
    huegel(236f, 224f, 240f, Color(0xFF9CCF7C))
    for (i in 0..5) { val p = (i + t) / 6f; drawCircle(Color.White.copy(alpha = 0.55f * (1f - p)), 9f + p * 18f, Offset(200f + (i % 3 - 1) * 34f + welle(p, i * 0.2f) * 12f, 116f - p * 110f)) }
    // Kugelgrill
    val stahl = Color(0xFF3A4048)
    for (s in listOf(-1f, 1f)) drawLine(Color(0xFF8A929B), Offset(200f + s * 40f, 200f), Offset(200f + s * 66f, 268f), 7f, StrokeCap.Round)
    drawLine(Color(0xFF8A929B), Offset(200f, 206f), Offset(200f, 262f), 7f, StrokeCap.Round)
    for (i in 0..4) flamme(Offset(136f + i * 32f, 160f), 30f, t, i * 0.23f)
    drawPath(form { moveTo(100f, 152f); cubicTo(104f, 206f, 150f, 222f, 200f, 222f); cubicTo(250f, 222f, 296f, 206f, 300f, 152f) }, Brush.verticalGradient(listOf(Color(0xFFD9434E), Color(0xFF9E2A35)), 150f, 222f))
    oval(Color.White.copy(alpha = 0.25f), 140f, 182f, 14f, 7f)
    drawRoundRect(stahl, Offset(92f, 144f), Size(216f, 10f), CornerRadius(5f))
    // Würstchen sonnen sich
    fun wurst(x: Float, y: Float, g: Float, v: Float) = rotate(welle(t, v) * 5f, pivot = Offset(x, y)) {
        val braun = Color(0xFFB5573A)
        linie(braun, 30f * g) { moveTo(x - 30f * g, y + 2f); quadraticTo(x, y + 10f * g, x + 30f * g, y + 2f) }
        linie(braun.dunkler(0.25f), 3f) { for (i in -1..1) { moveTo(x + i * 22f * g - 5f, y + 16f * g); lineTo(x + i * 22f * g + 3f, y + 11f * g) } }
        linie(Color.White.copy(alpha = 0.3f), 3f) { moveTo(x - 32f * g, y - 6f * g); quadraticTo(x - 26f * g, y - 5f * g, x - 20f * g, y - 4f * g) }
        for (s in listOf(-1f, 1f)) drawRoundRect(Dunkel, Offset(x + s * 10f * g - 9f * g, y - 6f * g), Size(18f * g, 11f * g), CornerRadius(4f * g))
        drawLine(Dunkel, Offset(x - 26f * g, y - 4f * g), Offset(x + 26f * g, y - 4f * g), 2.6f * g)
        drawLine(Color.White.copy(alpha = 0.7f), Offset(x - 14f * g, y - 3f * g), Offset(x - 10f * g, y + 2f * g), 2f * g)
        linie(Color(0xFFFFE6D0), 2.6f * g) { moveTo(x - 7f * g, y + 11f * g); quadraticTo(x, y + 17f * g, x + 7f * g, y + 11f * g) }
    }
    wurst(142f, 124f, 0.92f, 0f); wurst(258f, 124f, 0.92f, 0.4f); wurst(200f, 108f, 1.02f, 0.7f)
    // Grillzange winkt
    rotate(24f + welle(t, 0f, 2) * 8f, pivot = Offset(344f, 262f)) { for (s in listOf(-1f, 1f)) linie(Color(0xFFB9C2CA), 6f) { moveTo(344f, 262f); quadraticTo(344f + s * 14f, 210f, 344f + s * 6f, 164f) } }
    // Kaltes Getränk
    drawRoundRect(Color(0xCCF4C04A), Offset(38f, 216f), Size(34f, 46f), CornerRadius(5f)); drawRoundRect(Color.White, Offset(34f, 206f), Size(42f, 15f), CornerRadius(7.5f))
    drawArc(Color(0xCCF4C04A), -90f, 180f, false, Offset(62f, 224f), Size(22f, 26f), style = Stroke(5f))
    gras(264f, Color(0xFF7FBF62), 51, t)
    drawRect(Color(0xFFF9FCEF), Offset(0f, 270f), Size(W, H - 270f))
    return Feld(Farben(Color(0xFFB5303B), Color(0xFFB5303B), Color(0xFF3B4A3D), Color(0xFF2F7A42)), 272f, 490f)
}

internal fun DrawScope.faultier(t: Float): Feld {
    himmel(listOf(Color(0xFFCDE8C2), Color(0xFFE6F3D6), Color(0xFFFAF8E8)))
    for ((x, l, g) in listOf(Triple(20f, 80f, 60f), Triple(388f, 86f, 124f), Triple(60f, 60f, 100f), Triple(346f, 62f, 78f))) blattGruen(Offset(x, -10f), l * 1.5f, g + welle(t, x / 400f) * 3f, Color(0xFF7DB87A))
    val ast = Color(0xFF8A6248)
    linie(ast, 17f) { moveTo(-20f, 70f); cubicTo(120f, 50f, 280f, 74f, 420f, 46f) }
    for ((x, g) in listOf(40f to -40f, 96f to 40f, 330f to -30f, 372f to 50f)) blattGruen(Offset(x, 60f), 36f, g + welle(t, x / 300f) * 5f, Color(0xFF5FA862))
    val fell = Color(0xFFA88A6C)
    val hell = Color(0xFFEBD8BC)
    rotate(welle(t) * 5f, pivot = Offset(200f, 60f)) {
        for (s in listOf(-1f, 1f)) {
            linie(fell.dunkler(0.08f), 24f) { moveTo(200f + s * 40f, 168f); quadraticTo(200f + s * 84f, 120f, 200f + s * 62f, 66f) }
            for (i in -1..1) linie(Color(0xFF5E4A38), 4f) { moveTo(200f + s * 62f + i * 8f, 60f); quadraticTo(200f + s * 62f + i * 8f, 44f, 200f + s * 62f + i * 8f + 4f, 48f) }
        }
        oval(fell, 200f, 206f, 56f, 48f)
        oval(hell, 200f, 212f, 34f, 34f)
        for (s in listOf(-1f, 1f)) linie(fell.dunkler(0.08f), 22f) { moveTo(200f + s * 34f, 234f); quadraticTo(200f + s * 58f, 250f, 200f + s * 62f, 236f + welle(t, s * 0.25f) * 6f) }
        oval(fell, 200f, 142f, 52f, 46f)
        oval(hell, 200f, 146f, 41f, 34f)
        for (s in listOf(-1f, 1f)) rotate(s * 24f, pivot = Offset(200f + s * 22f, 142f)) { oval(Color(0xFF7A5E48), 200f + s * 22f, 142f, 14f, 8.5f) }
        // Ein Auge geht ganz gemütlich auf
        val auf = (0.5f - 0.5f * cos(KREIS * t)).let { if (it > 0.8f) (it - 0.8f) * 5f else 0f }
        linie(Color.White, 2.8f) { moveTo(171f, 141f); quadraticTo(178f, 147f, 185f, 141f) }
        if (auf < 0.2f) linie(Color.White, 2.8f) { moveTo(215f, 141f); quadraticTo(222f, 147f, 229f, 141f) } else auge(Offset(222f, 141f), 7f, auf)
        oval(Dunkel, 200f, 152f, 9f, 6f)
        linie(Dunkel, 3f) { moveTo(180f, 162f); quadraticTo(200f, 180f, 220f, 162f) }
        blume(Offset(238f, 106f), 14f, Rosa, Color(0xFFFFF1C9), 5, welle(t) * 10f)
    }
    val g = Color(0xFF3F7A4A)
    return Feld(Farben(g, g, Color(0xFF4A4636), g), 268f, 490f)
}

internal fun DrawScope.regenbogen(t: Float): Feld {
    himmel(listOf(Color(0xFFAFDDF5), Color(0xFFD9F0FA), Color(0xFFFFF9EE)))
    val farben = listOf(Color(0xFFF28B82), Color(0xFFF9B572), Color(0xFFFBE07A), Color(0xFF9AD6A0), Color(0xFF8FC1EE), Color(0xFFC1A3E6))
    farben.forEachIndexed { i, f ->
        val r = 142f - i * 13f
        // Eine helle Welle läuft durch die Farben
        drawArc(f.heller(0.18f + 0.18f * welle(t, -i / 6f)), 180f, 180f, false, Offset(200f - r, 200f - r), Size(r * 2, r * 2), style = Stroke(13.6f))
    }
    treiben(t, 16, 121, 262f) { m, g, i, a -> if (i % 2 == 0) funkeln(m, 8f * g, Color.White.copy(alpha = a)) else drawPath(herzPfad(m, 6f * g), farben[i % 6].copy(alpha = a)) }
    for ((s, v) in listOf(-1f to 0f, 1f to 0.5f)) {
        val m = Offset(200f + s * 112f, 208f - huepfer(t, v) * 9f)
        wolke(m, 2f, Color.White)
        gesicht(Offset(m.x, m.y - 2f), 1.15f, Color(0xFF4A5A70), zu = lid((t + v) % 1f) < 0.5f)
    }
    val sonne = Offset(200f, 172f)
    schein(sonne, 60f, Color(0x88FFE9A0))
    rotate(t * 45f, pivot = sonne) { for (i in 0..7) rotate(i * 45f, pivot = sonne) { drawRoundRect(Color(0xFFFFD25E), Offset(sonne.x - 3.5f, sonne.y - 48f), Size(7f, 14f), CornerRadius(3.5f)) } }
    drawCircle(Color(0xFFFFD25E), 29f, sonne); gesicht(sonne, 1f, Color(0xFF7A4A1E))
    return Feld(Farben(Color(0xFF3F78B0), Color(0xFFD9578A), Color(0xFF3F4A5A), Color(0xFF3F78B0)), 256f, 490f)
}

internal fun DrawScope.wal(t: Float): Feld {
    himmel(listOf(Color(0xFFBDE7F2), Color(0xFFE2F6F6), Color(0xFFFFF6E4)))
    wolke(Offset(80f + welle(t) * 9f, 62f), 1f, Color.White); wolke(Offset(330f - welle(t) * 9f, 88f), 0.8f, Color.White)
    fun welleZeichnen(y: Float, farbe: Color, versatz: Float, rtg: Float) = drawPath(form {
        moveTo(-60f, H + 5f); lineTo(-60f, y)
        for (i in 0..24) { val x = -60f + i * 22f; lineTo(x, y + sin(KREIS * (x / 110f + versatz + rtg * t)) * 6f) }
        lineTo(W + 80f, H + 5f)
    }, farbe)
    welleZeichnen(222f, Color(0xFF8CCFE0), 0.2f, 1f)
    translate(0f, welle(t) * 5f) {
        rotate(welle(t, 0.15f) * 3f, pivot = Offset(200f, 200f)) {
            val blau = Color(0xFF4A86B8)
            // Fontäne mit Herzen
            for (s in listOf(-1f, 1f)) linie(Color(0xFFFFFFFF).copy(alpha = 0.9f), 6f) { moveTo(170f, 122f); cubicTo(170f, 84f, 170f + s * 16f, 60f, 170f + s * 40f, 74f + welle(t, 0f, 3) * 4f) }
            for (i in 0..4) { val p = (i / 5f + t) % 1f; val w = (i - 2) * 0.32f; drawPath(herzPfad(Offset(170f + sin(w) * 90f * p, 112f - 80f * p + 46f * p * p), 6f + 3f * p), Rosa.copy(alpha = 1f - p * p)) }
            drawPath(form { moveTo(272f, 176f); cubicTo(304f, 168f, 312f, 142f, 308f, 124f); quadraticTo(326f, 116f, 330f, 134f); quadraticTo(344f, 118f, 358f, 130f); cubicTo(352f, 172f, 320f, 212f, 262f, 226f) }, blau)
            val leib = form { moveTo(88f, 184f); cubicTo(88f, 132f, 140f, 116f, 186f, 120f); cubicTo(250f, 124f, 292f, 166f, 296f, 200f); cubicTo(280f, 250f, 130f, 262f, 98f, 226f); quadraticTo(88f, 208f, 88f, 184f) }
            drawPath(leib, blau)
            clipPath(leib) { oval(Color(0xFFE8F4F8), 160f, 246f, 100f, 46f); for (i in 0..4) linie(Color(0xFFB9D6E4), 2.4f) { moveTo(84f + i * 4f, 218f + i * 8f); quadraticTo(160f, 226f + i * 9f, 240f, 214f + i * 9f) } }
            val o = lid(t)
            auge(Offset(134f, 176f), 11f, o, Offset(-2f, 1f))
            linie(Dunkel, 3.2f) { moveTo(98f, 202f); quadraticTo(120f, 214f, 146f, 202f) }
            oval(Color(0x77F0889A), 158f, 194f, 10f, 7f)
            rotate(welle(t, 0.2f, 2) * 12f, pivot = Offset(206f, 208f)) { drawPath(form { moveTo(194f, 204f); quadraticTo(236f, 214f, 238f, 244f); quadraticTo(204f, 240f, 190f, 220f) }, blau.dunkler(0.14f)) }
        }
    }
    welleZeichnen(240f, Color(0xFF5FB3CC), 0.5f, -1f)
    welleZeichnen(258f, Color(0xFF3F93B2), 0f, 1f)
    drawRect(Brush.verticalGradient(listOf(Color(0x002C6E92), Color(0xFF2C6E92)), 270f, 420f), Offset(0f, 270f), Size(W, H - 270f))
    treiben(t, 12, 131, 268f, steigend = true) { m, g, _, a -> if (m.y > 280f) drawCircle(Color.White.copy(alpha = a), 4f * g, m, style = Stroke(1.4f)) }
    return Feld(Farben(Color(0xFFFFE9B0), Color.White, Color(0xFFEAF7FB), Color(0xFFFFE9B0)), 274f, 490f)
}

internal fun DrawScope.ballonfahrt(t: Float): Feld {
    himmel(listOf(Color(0xFF9FD4EE), Color(0xFFDDEFF2), Color(0xFFFFE9CF), Color(0xFFFFF7EA)))
    // Wolken ziehen einmal durchs Bild
    for ((x, y, g) in listOf(Triple(60f, 70f, 1f), Triple(260f, 120f, 0.8f), Triple(400f, 40f, 0.9f))) wolke(Offset((x + t * 520f) % 520f - 60f, y), g, Color.White.copy(alpha = 0.9f))
    fun fahrt(x: Float, y: Float, g: Float, farben: List<Color>, v: Float) = translate(x + welle(t, v) * 5f, y + welle(t, v + 0.25f) * 7f) {
        scale(g, g, pivot = Offset.Zero) {
            for (dx in listOf(-20f, -7f, 7f, 20f)) drawLine(Color(0xFF8A6A4A), Offset(dx * 1.5f, 62f), Offset(dx * 0.75f, 96f), 1.8f)
            flamme(Offset(0f, 88f), 16f, t, v)
            val huelle = form { moveTo(0f, -84f); cubicTo(92f, -84f, 88f, 18f, 30f, 66f); lineTo(-30f, 66f); cubicTo(-88f, 18f, -92f, -84f, 0f, -84f) }
            drawPath(huelle, farben[0])
            clipPath(huelle) {
                oval(farben[1], 0f, -8f, 46f, 90f); oval(farben[2], 0f, -8f, 20f, 92f)
                oval(Color.White.copy(alpha = 0.22f), -34f, -40f, 18f, 32f)
                drawRect(Color.Black.copy(alpha = 0.06f), Offset(-90f, 34f), Size(180f, 40f))
            }
            drawRoundRect(Color(0xFFB9824E), Offset(-17f, 95f), Size(34f, 25f), CornerRadius(5f)); drawRoundRect(Color(0xFF9A6838), Offset(-20f, 93f), Size(40f, 7f), CornerRadius(3.5f))
        }
    }
    drawPath(form { moveTo(-10f, 260f); lineTo(80f, 186f); lineTo(150f, 246f); lineTo(230f, 196f); lineTo(320f, 250f); lineTo(410f, 190f); lineTo(410f, 300f); lineTo(-10f, 300f) }, Color(0xFFB5C9D9))
    fahrt(324f, 92f, 0.5f, listOf(Color(0xFF4F93B8), Color(0xFFBFE0EE), Color(0xFF4F93B8)), 0.5f)
    fahrt(70f, 138f, 0.36f, listOf(Color(0xFF7DB06A), Color(0xFFFFF1C9), Color(0xFF7DB06A)), 0.8f)
    huegel(262f, 244f, 256f, Color(0xFFBBD9A0))
    fahrt(196f, 112f, 1f, listOf(Color(0xFFE2604E), Color(0xFFF7C04A), Color(0xFFE2604E)), 0f)
    huegel(276f, 262f, 272f, Color(0xFFFFF9EE))
    return Feld(Farben(Color(0xFFC24A3A), Color(0xFFC24A3A), Color(0xFF4A4438), Color(0xFFC24A3A)), 274f, 490f)
}

internal fun DrawScope.storch(t: Float): Feld {
    himmel(listOf(Color(0xFFBFDDF2), Color(0xFFE3EFF6), Color(0xFFFFF6EC)))
    for ((x, y, g) in listOf(Triple(30f, 210f, 1.3f), Triple(210f, 60f, 0.8f), Triple(360f, 190f, 1.1f))) wolke(Offset((x + (1f - t) * 520f) % 520f - 60f, y), g, Color.White.copy(alpha = 0.95f))
    val schlag = welle(t, 0.1f, 2)
    val rot = Color(0xFFE8703C)
    translate(0f, -schlag * 6f) {
        fun fluegel(grad: Float, farbe: Color) = rotate(grad, pivot = Offset(236f, 128f)) {
            drawPath(form { moveTo(206f, 132f); cubicTo(214f, 88f, 246f, 46f, 306f, 28f); cubicTo(302f, 78f, 288f, 116f, 262f, 138f) }, farbe)
            drawPath(form { moveTo(306f, 28f); cubicTo(304f, 60f, 298f, 84f, 288f, 104f); lineTo(280f, 92f); lineTo(276f, 80f); lineTo(262f, 72f); lineTo(262f, 54f); cubicTo(276f, 42f, 290f, 34f, 306f, 28f) }, Color(0xFF3A4048))
        }
        fluegel(-16f + schlag * 20f, Color(0xFFDDE3E8))
        for (d in listOf(0f, 9f)) linie(rot, 4.5f) { moveTo(284f, 148f + d); lineTo(352f, 160f + d + schlag * 2f) }
        drawPath(form { moveTo(276f, 134f); lineTo(318f, 134f); lineTo(306f, 146f); lineTo(280f, 152f) }, Color(0xFF3A4048))
        oval(Color.White, 236f, 138f, 58f, 25f)
        linie(Color.White, 17f) { moveTo(192f, 138f); quadraticTo(164f, 130f, 142f, 104f) }
        drawCircle(Color.White, 19f, Offset(136f, 98f))
        drawPath(form { moveTo(124f, 90f); lineTo(56f, 118f); lineTo(126f, 110f) }, rot)
        oval(Dunkel, 131f, 93f, 3.4f, 4f * lid(t).coerceAtLeast(0.2f)); oval(Color(0x66F0705A), 142f, 106f, 5f, 3.6f)
        fluegel(schlag * 26f, Color(0xFFF7FAFC))
        // Bündel mit Baby
        rotate(welle(t, 0.2f) * 7f, pivot = Offset(74f, 112f)) {
            val tuch = Color(0xFFF7B8C4)
            drawPath(form { moveTo(74f, 110f); quadraticTo(52f, 142f, 40f, 164f); quadraticTo(74f, 180f, 108f, 164f); quadraticTo(96f, 142f, 74f, 110f) }, tuch)
            drawCircle(tuch.heller(0.12f), 36f, Offset(74f, 184f))
            for (s in listOf(-1f, 1f)) rotate(s * 34f, pivot = Offset(74f, 111f)) { oval(tuch, 74f, 101f, 6f, 12f) }
            drawCircle(Color(0xFFFFE0C8), 22f, Offset(74f, 178f)); gesicht(Offset(74f, 178f), 0.72f, Dunkel, zu = true)
            linie(Color(0xFFB27A4C), 3f) { moveTo(72f, 158f); quadraticTo(78f, 150f, 82f, 157f) }
        }
    }
    treiben(t, 14, 141, 262f) { m, g, i, a -> if (i % 2 == 0) drawPath(sternPfad(m, 7f * g), Color(0xFFF4C95D).copy(alpha = a)) else drawPath(herzPfad(m, 6f * g), Color(0xFFF0A0B0).copy(alpha = a)) }
    return Feld(Farben(Color(0xFFC75A72), Color(0xFF3F78A0), Color(0xFF4A4A52), Color(0xFFC75A72)), 250f, 490f)
}

internal fun DrawScope.eule(t: Float): Feld {
    val tafel = Color(0xFF2F5E50)
    drawRect(Brush.radialGradient(listOf(Color(0xFF3B7362), tafel), center = Offset(200f, 160f), radius = 340f), size = Size(W, H))
    drawRect(Color(0xFFC08A52), size = Size(W, H), style = Stroke(20f)); drawRect(Color(0xFF9A6838), Offset(10f, 10f), Size(W - 20f, H - 20f), style = Stroke(2f))
    // Kreidezeichnungen
    val kreide = Color.White.copy(alpha = 0.55f)
    linie(kreide, 3f) {
        moveTo(46f, 92f); lineTo(58f, 58f); lineTo(70f, 92f); moveTo(51f, 80f); lineTo(65f, 80f) // A
        moveTo(326f, 150f); lineTo(326f, 116f); moveTo(326f, 116f); cubicTo(350f, 116f, 350f, 132f, 326f, 132f); cubicTo(354f, 132f, 354f, 150f, 326f, 150f) // B
        moveTo(334f, 62f); lineTo(350f, 62f); moveTo(342f, 54f); lineTo(342f, 70f); moveTo(316f, 54f); lineTo(322f, 48f); lineTo(322f, 74f); moveTo(362f, 54f); lineTo(368f, 48f); lineTo(368f, 74f) // 1 + 1
        moveTo(40f, 176f); lineTo(58f, 160f); lineTo(76f, 176f); lineTo(76f, 200f); lineTo(40f, 200f); lineTo(40f, 176f); moveTo(54f, 200f); lineTo(54f, 186f); lineTo(63f, 186f); lineTo(63f, 200f)
    }
    drawPath(sternPfad(Offset(108f, 50f), 13f * blinken(t, 0.1f)), Color(0xFFFFE08A).copy(alpha = 0.8f), style = Stroke(2.6f))
    drawPath(herzPfad(Offset(340f, 196f), 13f * blinken(t, 0.5f)), Color(0xFFF7A9B8).copy(alpha = 0.85f), style = Stroke(2.6f))
    // Bücherstapel
    listOf(Triple(118f, 252f, Color(0xFFD9434E)), Triple(132f, 234f, Color(0xFF4C86D9)), Triple(124f, 216f, Color(0xFFF4B63F))).forEach { (x, y, f) ->
        val b = 400f - 2 * x
        drawRoundRect(f, Offset(x, y), Size(b, 18f), CornerRadius(4f)); drawRect(Color(0xFFFFF8EA), Offset(x + 14f, y + 4f), Size(b - 14f, 10f)); drawRect(f, Offset(x + 6f, y), Size(8f, 18f))
    }
    val braun = Color(0xFFA9774A)
    rotate(welle(t) * 3f, pivot = Offset(200f, 216f)) {
        for (s in listOf(-1f, 1f)) {
            for (i in -1..1) oval(Color(0xFFF2A23C), 200f + s * 20f + i * 8f, 214f, 4f, 6f)
            drawPath(form { moveTo(200f + s * 20f, 84f); lineTo(200f + s * 56f, 50f); lineTo(200f + s * 58f, 104f) }, braun.dunkler(0.12f))
        }
        oval(braun, 200f, 152f, 60f, 62f)
        oval(Color(0xFFF0D9B5), 200f, 174f, 38f, 36f)
        for (j in 0..2) for (i in -1..1) linie(braun.copy(alpha = 0.7f), 2.4f) { val x = 200f + i * 18f + (j % 2) * 9f - 4f; val y = 164f + j * 12f; moveTo(x - 5f, y); quadraticTo(x, y + 6f, x + 5f, y) }
        for (s in listOf(-1f, 1f)) rotate(s * (6f - welle(t, 0.25f, 2) * 8f), pivot = Offset(200f + s * 50f, 128f)) { oval(braun.dunkler(0.15f), 200f + s * 56f, 158f, 14f, 36f) }
        // Zwinkert erst mit einem, dann mit beiden Augen
        for ((s, o) in listOf(-1f to lid(t, 0.72f), 1f to minOf(lid(t, 0.3f), lid(t, 0.72f)))) {
            drawCircle(Color(0xFFF6E7CC), 27f, Offset(200f + s * 25f, 116f))
            if (o < 0.25f) linie(Dunkel, 3.4f) { moveTo(200f + s * 25f - 12f, 116f); quadraticTo(200f + s * 25f, 125f, 200f + s * 25f + 12f, 116f) } else auge(Offset(200f + s * 25f, 116f), 17f, o, Offset(welle(t) * 4f, 1f))
            drawCircle(Color(0xFF7A2E3A), 25f, Offset(200f + s * 25f, 116f), style = Stroke(4f))
        }
        drawPath(form { moveTo(191f, 126f); lineTo(209f, 126f); lineTo(200f, 142f) }, Color(0xFFF2A23C))
    }
    return Feld(Farben(Color(0xFFFFE08A), Color.White, Color(0xFFE9F3EC), Color(0xFFFFE08A)), 280f, 482f)
}

internal fun DrawScope.flamingo(t: Float): Feld {
    himmel(listOf(Color(0xFFFFB88A), Color(0xFFFFD3A8), Color(0xFFFFEBC8)))
    val sonne = Offset(294f, 104f)
    schein(sonne, 100f, Color(0x88FFF3C0)); drawCircle(Color(0xFFFFF0B4), 40f, sonne)
    for ((s, x) in listOf(-1f to 0f, 1f to 400f)) for (i in 0..3) blattGruen(Offset(x, 20f), 92f, (if (s < 0) 6f + i * 26f else 174f - i * 26f) + welle(t, i * 0.2f) * 3f, Color(0xFF4F9A78).heller(i * 0.06f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF4FC4C9), Color(0xFF2A93A8)), 206f, H), Offset(0f, 206f), Size(W, H - 206f))
    for (j in 0..3) for (i in 0..4) linie(Color.White.copy(alpha = 0.35f), 3f) { val x = i * 96f - 30f + (j % 2) * 48f + welle(t, j * 0.2f) * 9f; val y = 220f + j * 15f; moveTo(x, y); quadraticTo(x + 11f, y - 5f, x + 22f, y); quadraticTo(x + 33f, y + 5f, x + 44f, y) }
    val pink = Color(0xFFF27E9D)
    translate(welle(t) * 5f, welle(t, 0.25f, 2) * 4f) {
        rotate(welle(t, 0.1f) * 4f, pivot = Offset(190f, 230f)) {
            fun reifen(vorn: Boolean) = clipPath(Path().apply { addRect(Rect(60f, if (vorn) 222f else 160f, 330f, if (vorn) 280f else 222f)) }) {
                drawOval(Color.White, Offset(100f, 200f), Size(186f, 48f), style = Stroke(27f))
                for (i in 0..7) drawArc(Color(0xFFF4B63F), i * 45f + 6f, 22f, false, Offset(100f, 200f), Size(186f, 48f), style = Stroke(27f))
            }
            reifen(false)
            oval(pink, 196f, 196f, 58f, 34f)
            drawPath(form { moveTo(238f, 184f); quadraticTo(276f, 168f, 290f, 182f); quadraticTo(272f, 190f, 280f, 200f); quadraticTo(258f, 206f, 236f, 212f) }, pink.dunkler(0.1f))
            linie(pink, 18f) { moveTo(150f, 196f); cubicTo(96f, 178f, 178f, 126f, 142f, 84f) }
            oval(pink, 142f, 78f, 24f, 20f)
            drawPath(form { moveTo(122f, 70f); quadraticTo(92f, 72f, 92f, 100f); quadraticTo(106f, 98f, 124f, 90f) }, Color(0xFFFFF1E4))
            drawPath(form { moveTo(95f, 86f); quadraticTo(92f, 92f, 92f, 100f); quadraticTo(100f, 99f, 107f, 97f) }, Dunkel)
            // Sonnenbrille mit wanderndem Glanz
            drawRoundRect(Dunkel, Offset(124f, 64f), Size(27f, 19f), CornerRadius(8f)); drawLine(Dunkel, Offset(150f, 70f), Offset(166f, 74f), 3.6f, StrokeCap.Round)
            val gx = 126f + 16f * (0.5f + 0.5f * welle(t)); drawLine(Color.White.copy(alpha = 0.75f), Offset(gx + 5f, 67f), Offset(gx, 80f), 3f, StrokeCap.Round)
            drawPath(form { moveTo(172f, 180f); cubicTo(200f, 160f, 242f, 172f, 250f, 194f); cubicTo(230f, 216f, 190f, 214f, 172f, 180f) }, pink.dunkler(0.14f))
            reifen(true)
        }
    }
    // Getränk mit Schirmchen schwimmt mit
    translate(0f, welle(t, 0.6f, 2) * 4f) {
        drawPath(form { moveTo(318f, 196f); lineTo(356f, 196f); lineTo(350f, 242f); lineTo(324f, 242f) }, Color(0xCCFFD36B)); drawLine(Color.White, Offset(332f, 236f), Offset(348f, 172f), 3.4f)
        drawPath(form { moveTo(302f, 188f); quadraticTo(320f, 158f, 344f, 180f) }, Rosa); drawCircle(Orange, 9f, Offset(356f, 198f))
    }
    return Feld(Farben(Color(0xFFFFE9B0), Color.White, Color(0xFFEFFBFB), Color(0xFFFFE9B0)), 272f, 490f)
}

// ---------------- Halloween ----------------

internal fun DrawScope.gespenster(t: Float): Feld {
    drawRect(Brush.radialGradient(listOf(Color(0xFF6A4A9A), Color(0xFF2A1C50)), center = Offset(200f, 120f), radius = 420f), size = Size(W, H))
    sternenhimmel(t, 60, 260f, 61)
    drawCircle(Color(0xFFFFE9B0), 40f, Offset(326f, 70f)); schein(Offset(326f, 70f), 90f, Color(0x55FFE9B0))
    fun fledermaus(m: Offset, g: Float, v: Float) {
        val auf = welle(t, v, 4) * 7f * g
        drawPath(form {
            moveTo(m.x, m.y - 5f * g); quadraticTo(m.x + 14f * g, m.y - 14f * g - auf, m.x + 30f * g, m.y - 4f * g - auf); quadraticTo(m.x + 20f * g, m.y - 3f * g, m.x + 16f * g, m.y + 5f * g); quadraticTo(m.x + 8f * g, m.y, m.x, m.y + 8f * g)
            quadraticTo(m.x - 8f * g, m.y, m.x - 16f * g, m.y + 5f * g); quadraticTo(m.x - 20f * g, m.y - 3f * g, m.x - 30f * g, m.y - 4f * g - auf); quadraticTo(m.x - 14f * g, m.y - 14f * g - auf, m.x, m.y - 5f * g)
        }, Color(0xFF1A1036))
    }
    fledermaus(Offset(70f + welle(t) * 12f, 48f), 0.9f, 0f); fledermaus(Offset(300f + welle(t, 0.4f) * 12f, 60f), 0.8f, 0.3f); fledermaus(Offset(370f, 150f + welle(t) * 8f), 0.7f, 0.6f)
    fun geist(x: Float, y: Float, g: Float, v: Float, art: Int) = translate(x + welle(t, v) * 6f, y + welle(t, v + 0.2f) * 9f) {
        scale(g, g, pivot = Offset.Zero) {
            schein(Offset.Zero, 84f, Color(0x33FFFFFF))
            for (s in listOf(-1f, 1f)) rotate(s * welle(t, v, 2) * 14f, pivot = Offset(s * 36f, 4f)) { oval(Color(0xFFF4F1FF), s * 48f, if (art == 1) -8f else 10f, 14f, 9f) }
            drawPath(form {
                moveTo(-42f, 52f); cubicTo(-46f, -20f, -40f, -62f, 0f, -62f); cubicTo(40f, -62f, 46f, -20f, 42f, 52f)
                for (i in 0..3) { val x0 = 42f - i * 21f; quadraticTo(x0 - 5f, 66f + welle(t, v + i * 0.25f) * 5f, x0 - 10.5f, 54f); quadraticTo(x0 - 16f, 42f, x0 - 21f, 52f) }
            }, Brush.verticalGradient(listOf(Color.White, Color(0xFFDDD6F5)), -60f, 60f))
            when (art) {
                0 -> gesicht(Offset(0f, -18f), 1.15f, Color(0xFF3A2A5E))
                1 -> { oval(Color(0xFF3A2A5E), -14f, -24f, 6f, 9f); oval(Color(0xFF3A2A5E), 14f, -24f, 6f, 9f); oval(Color(0xFF3A2A5E), 0f, 0f, 9f, 11f + welle(t, 0f, 2) * 3f); oval(Color(0xFFE5658F), 0f, 6f, 5f, 4f); oval(Color(0x55F0705A), -26f, -8f, 7f, 5f); oval(Color(0x55F0705A), 26f, -8f, 7f, 5f) }
                else -> { gesicht(Offset(0f, -18f), 1.05f, Color(0xFF3A2A5E), zu = true) }
            }
        }
    }
    geist(88f, 170f, 0.84f, 0.3f, 0); geist(316f, 176f, 0.8f, 0.7f, 2); geist(200f, 142f, 1.28f, 0f, 1)
    // Süßigkeiten
    for ((i, m) in listOf(Offset(48f, 252f), Offset(140f, 258f), Offset(262f, 256f), Offset(356f, 250f)).withIndex()) {
        val f = listOf(Orange, Rosa, Color(0xFF8FE0A0), Gelb)[i]
        rotate(i * 37f + welle(t, i * 0.2f) * 14f, pivot = m) { for (s in listOf(-1f, 1f)) drawPath(form { moveTo(m.x + s * 6f, m.y); lineTo(m.x + s * 19f, m.y - 8f); lineTo(m.x + s * 19f, m.y + 8f) }, f); drawCircle(f.heller(0.2f), 9f, m) }
    }
    return Feld(Farben(Color(0xFFFFB45C), Color(0xFFFFC27A), Color(0xFFEDE6FF), Color(0xFFFFB45C)), 276f, 490f)
}

internal fun DrawScope.mondkatze(t: Float): Feld {
    himmel(listOf(Color(0xFF2B1A3E), Color(0xFF6B2F4E), Color(0xFFD9683A), Color(0xFF3A1D34)))
    val mond = Offset(200f, 134f)
    schein(mond, 180f, Color(0x66FFD98A)); drawCircle(Color(0xFFFFE6A8), 96f, mond)
    for ((x, y, r) in listOf(Triple(160f, 90f, 13f), Triple(246f, 110f, 10f), Triple(150f, 160f, 9f), Triple(236f, 74f, 7f))) drawCircle(Color(0x22A86A2A), r, Offset(x, y))
    val nacht = Color(0xFF1C1026)
    // Kahler Baum
    linie(nacht, 15f) { moveTo(20f, 300f); cubicTo(40f, 220f, 14f, 150f, 40f, 60f) }
    linie(nacht, 7f) { moveTo(34f, 160f); quadraticTo(76f, 130f, 92f, 82f); moveTo(30f, 120f); quadraticTo(10f, 90f, -6f, 84f); moveTo(38f, 80f); quadraticTo(60f, 54f, 66f, 28f) }
    linie(nacht, 3.4f) { moveTo(76f, 122f); quadraticTo(104f, 118f, 118f, 100f); moveTo(86f, 100f); quadraticTo(80f, 80f, 84f, 66f); moveTo(56f, 58f); quadraticTo(76f, 46f, 88f, 44f) }
    // Dachfirst
    drawPath(form { moveTo(-10f, 266f); lineTo(140f, 226f); lineTo(410f, 226f); lineTo(410f, H + 5f); lineTo(-10f, H + 5f) }, nacht)
    drawRect(nacht, Offset(312f, 176f), Size(34f, 60f)); drawRect(nacht, Offset(306f, 170f), Size(46f, 10f))
    for (i in 0..3) { val p = (i + t) / 4f; drawCircle(Color(0xFFEFD9D0).copy(alpha = 0.25f * (1f - p)), 6f + p * 14f, Offset(329f + welle(p) * 8f, 164f - p * 80f)) }
    // Katze: Schwanz schwingt, Augen blinzeln
    linie(nacht, 13f) { moveTo(232f, 222f); cubicTo(276f, 222f, 284f, 180f + welle(t) * 6f, 262f + welle(t) * 14f, 158f) }
    drawPath(form { moveTo(166f, 230f); cubicTo(160f, 176f, 176f, 154f, 200f, 152f); cubicTo(230f, 156f, 248f, 190f, 242f, 230f) }, nacht)
    rotate(welle(t, 0.3f) * 5f, pivot = Offset(192f, 160f)) {
        oval(nacht, 190f, 128f, 33f, 28f)
        for (s in listOf(-1f, 1f)) drawPath(form { moveTo(190f + s * 32f, 124f); lineTo(190f + s * 30f, 82f); lineTo(190f + s * 6f, 104f) }, nacht)
        val o = lid(t, 0.5f)
        for (s in listOf(-1f, 1f)) { oval(Color(0xFFB9F06A), 190f + s * 13f, 126f, 8f, 8.5f * o.coerceAtLeast(0.1f)); if (o > 0.3f) oval(nacht, 190f + s * 13f, 126f, 2.4f, 7f * o) }
        drawPath(form { moveTo(186f, 137f); lineTo(194f, 137f); lineTo(190f, 142f) }, Color(0xFFE5658F))
        for (s in listOf(-1f, 1f)) for (i in 0..1) drawLine(Color(0xFF7A5A6E), Offset(190f + s * 14f, 140f + i * 4f), Offset(190f + s * 42f, 136f + i * 10f), 1.4f)
    }
    treiben(t, 12, 151, 236f) { m, g, i, a -> rotate(i * 40f + t * 360f, pivot = m) { oval(listOf(Orange, Color(0xFFD9434E), Gelb)[i % 3].copy(alpha = a), m.x, m.y, 7f * g, 3.4f * g) } }
    return Feld(Farben(Color(0xFFFFB45C), Color(0xFFFF9E4C), Color(0xFFF7E6DA), Color(0xFFFFB45C)), 246f, 490f)
}
