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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// Karten für Frühling, Familie und alle Tage. Regeln und Bausteine stehen in Festkarten.kt.

private val Braun = Color(0xFF4A3426)

// ---------------- Ostern ----------------

internal fun DrawScope.ostereier(t: Float): Feld {
    himmel(listOf(Color(0xFFFFF6DC), Color(0xFFFDEBD2), Color(0xFFE9F3D0)))
    schein(Offset(200f, 60f), 200f, Color(0x88FFF0A8))
    wolke(Offset(70f + welle(t) * 7f, 330f), 0.8f, Color.White.copy(alpha = 0.7f))
    wolke(Offset(338f - welle(t) * 7f, 304f), 1f, Color.White.copy(alpha = 0.8f))
    huegel(372f, 350f, 366f, Color(0xFFBBDD94))
    huegel(396f, 386f, 392f, Color(0xFF9CCB74))
    gras(396f, Color(0xFF7DB65C), 3, t)
    osterei(Offset(46f, 402f), 46f, Color(0xFFF59BB4), 1, welle(t, 0.1f) * 4f)
    osterei(Offset(104f, 388f), 56f, Color(0xFF7CC4E8), 0, welle(t, 0.4f) * 5f)
    osterei(Offset(296f, 390f), 56f, Color(0xFFB79AE6), 3, welle(t, 0.7f) * 5f)
    osterei(Offset(354f, 402f), 46f, Color(0xFFF6A65B), 0, welle(t, 0.9f) * 4f)
    osterei(Offset(162f, 402f), 50f, Color(0xFFF7CD54), 2, welle(t, 0.55f) * 4f)
    osterei(Offset(238f, 402f), 50f, Color(0xFF86CFA6), 1, welle(t, 0.25f) * 4f)
    // Küken schaut aus dem Ei
    val m = Offset(200f, 410f)
    val hoch = welle(t, 0.75f) * 4f
    drawCircle(Color(0xFFFFD84F), 25f, Offset(m.x, m.y - 20f - hoch))
    drawPath(form { moveTo(m.x - 4f, m.y - 44f - hoch); quadraticTo(m.x - 6f, m.y - 54f - hoch, m.x, m.y - 53f - hoch); quadraticTo(m.x + 6f, m.y - 54f - hoch, m.x + 4f, m.y - 44f - hoch) }, Color(0xFFFFD84F))
    drawCircle(Braun, 2.8f, Offset(m.x - 9f, m.y - 23f - hoch))
    drawCircle(Braun, 2.8f, Offset(m.x + 9f, m.y - 23f - hoch))
    drawCircle(Color(0x66F0705A), 4f, Offset(m.x - 16f, m.y - 16f - hoch))
    drawCircle(Color(0x66F0705A), 4f, Offset(m.x + 16f, m.y - 16f - hoch))
    drawPath(form { moveTo(m.x - 5f, m.y - 19f - hoch); lineTo(m.x + 5f, m.y - 19f - hoch); lineTo(m.x, m.y - 12f - hoch) }, Color(0xFFF08A2E))
    drawPath(form {
        moveTo(m.x - 28f, m.y - 6f)
        for (i in 1..7) lineTo(m.x - 28f + i * 8f, m.y - 6f + (if (i % 2 == 1) 8f else 0f))
        cubicTo(m.x + 30f, m.y + 20f, m.x + 16f, m.y + 32f, m.x, m.y + 32f)
        cubicTo(m.x - 16f, m.y + 32f, m.x - 30f, m.y + 20f, m.x - 28f, m.y - 6f)
    }, Color(0xFFFFFBF2))
    drawPath(Path().apply { moveTo(m.x - 28f, m.y - 6f); for (i in 1..7) lineTo(m.x - 28f + i * 8f, m.y - 6f + (if (i % 2 == 1) 8f else 0f)) }, Color(0xFFE8D9C0), style = Stroke(1.6f, join = StrokeJoin.Round))
    huegel(442f, 432f, 438f, Color(0xFF7FBB5C))
    gras(440f, Color(0xFF66A548), 7, t, 90)
    val r = Random(4)
    repeat(12) { blume(Offset(14f + it * 34f + r.nextFloat() * 10f, 456f + r.nextFloat() * 34f), 7f + r.nextFloat() * 3f, listOf(Color.White, Color(0xFFFFD0DC), Color(0xFFFFE58A))[it % 3], Gelb, 5, r.nextFloat() * 60f + welle(t, it * 0.1f) * 6f) }
    schmetterling(Offset(70f + welle(t) * 16f, 292f + welle(t, 0.1f, 2) * 7f), 0.9f, Color(0xFFF48FB0), t, 0f)
    schmetterling(Offset(320f + welle(t, 0.5f) * 14f, 334f + welle(t, 0.3f, 2) * 7f), 0.75f, Color(0xFF7CB8E8), t, 0.3f)
    return Feld(Farben(Color(0xFF6B8F2E), Color(0xFFD9577E), Color(0xFF4E5A3A), Color(0xFFC2487A)), 14f, 284f)
}

internal fun DrawScope.osterhase(t: Float): Feld {
    himmel(listOf(Color(0xFFBFE6F7), Color(0xFFDDF2F6), Color(0xFFF2F8DF)))
    schein(Offset(330f, 50f), 90f, Color(0xAAFFF0A8))
    drawCircle(Color(0xFFFFE48A), 25f, Offset(330f, 50f))
    wolke(Offset(74f + welle(t) * 8f, 60f), 1f, Color.White.copy(alpha = 0.9f))
    wolke(Offset(286f - welle(t) * 6f, 116f), 0.7f, Color.White.copy(alpha = 0.7f))
    huegel(206f, 186f, 200f, Color(0xFFB7DD90))
    huegel(226f, 214f, 220f, Color(0xFF97CB70))
    val x = 200f
    val fell = Color(0xFFC79A6E)
    val hell = Color(0xFFFFF3E4)
    // Ohren zucken, der Hase atmet
    fun ohr(s: Float, grad: Float) = rotate(grad, pivot = Offset(x + s * 13f, 92f)) {
        drawOval(fell, Offset(x + s * 13f - 11f, 20f), Size(22f, 80f))
        drawOval(Color(0xFFF7B9B9), Offset(x + s * 13f - 5.5f, 32f), Size(11f, 58f))
    }
    ohr(-1f, -11f + welle(t, 0.1f) * 3f)
    ohr(1f, 13f + welle(t, 0.4f, 2) * 5f)
    drawOval(fell, Offset(x - 46f, 146f), Size(92f, 92f + welle(t) * 2f))
    drawOval(hell, Offset(x - 28f, 160f), Size(56f, 74f))
    drawCircle(fell, 38f, Offset(x, 116f))
    drawOval(hell, Offset(x - 19f, 118f), Size(38f, 28f))
    val zu = abs(t - 0.62f) < 0.03f
    for (s in listOf(-1f, 1f)) {
        if (zu) drawLine(Braun, Offset(x + s * 15f - 4f, 111f), Offset(x + s * 15f + 4f, 111f), 2.4f, StrokeCap.Round)
        else {
            drawCircle(Braun, 4.4f, Offset(x + s * 15f, 110f))
            drawCircle(Color.White, 1.4f, Offset(x + s * 15f - 1.4f, 108.4f))
        }
        drawCircle(Color(0x66F0705A), 6f, Offset(x + s * 26f, 122f))
        for (k in -1..1) drawLine(Braun.copy(alpha = 0.5f), Offset(x + s * 14f, 128f + k * 2f), Offset(x + s * 34f, 129f + k * 6f), 1f, StrokeCap.Round)
    }
    drawPath(form { moveTo(x - 6f, 120f); quadraticTo(x, 117f, x + 6f, 120f); quadraticTo(x + 3f, 126f, x, 126f); quadraticTo(x - 3f, 126f, x - 6f, 120f) }, Color(0xFFE8788A))
    drawArc(Braun, 10f, 160f, false, Offset(x - 9f, 122f), Size(9f, 9f), style = Stroke(1.8f, cap = StrokeCap.Round))
    drawArc(Braun, 10f, 160f, false, Offset(x, 122f), Size(9f, 9f), style = Stroke(1.8f, cap = StrokeCap.Round))
    // Korb voller Eier, die Pfoten halten ihn
    osterei(Offset(166f, 194f), 28f, Color(0xFFF59BB4), 0, -14f)
    osterei(Offset(190f, 188f), 30f, Color(0xFFF7CD54), 1, -3f)
    osterei(Offset(214f, 189f), 30f, Color(0xFF7CC4E8), 3, 6f)
    osterei(Offset(237f, 195f), 28f, Color(0xFFB79AE6), 0, 15f)
    val korb = form { moveTo(146f, 202f); lineTo(254f, 202f); quadraticTo(250f, 246f, 236f, 248f); lineTo(164f, 248f); quadraticTo(150f, 246f, 146f, 202f) }
    drawPath(korb, Color(0xFFD9A05B))
    clipPath(korb) {
        for (j in 0..4) for (i in 0..11) drawRoundRect(Color(0xFFB87E3E), Offset(142f + i * 11f + (j % 2) * 5.5f, 205f + j * 10f), Size(7f, 5f), CornerRadius(2.5f))
    }
    drawRoundRect(Color(0xFFB87E3E), Offset(141f, 198f), Size(118f, 9f), CornerRadius(4.5f))
    drawOval(fell, Offset(142f, 192f), Size(24f, 18f))
    drawOval(fell, Offset(234f, 192f), Size(24f, 18f))
    gras(246f, Color(0xFF7DB65C), 5, t, 80)
    drawRect(Color(0xFF7DB65C), Offset(0f, 250f), Size(W, H))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF7DB65C), Color(0xFFFBFBE6)), 249f, 300f), Offset(0f, 249f), Size(W, H - 249f))
    osterei(Offset(62f, 238f), 34f, Color(0xFFF6A65B), 2, welle(t, 0.2f) * 6f)
    osterei(Offset(338f, 236f), 36f, Color(0xFFF59BB4), 0, welle(t, 0.6f) * 6f)
    listOf(24f, 104f, 296f, 378f).forEachIndexed { i, bx -> blume(Offset(bx, 250f + i % 2 * 6f), 9f, listOf(Color.White, Color(0xFFFFE58A))[i % 2], Gelb, 5, welle(t, i * 0.2f) * 10f) }
    schmetterling(Offset(88f + welle(t) * 18f, 140f + welle(t, 0.15f, 2) * 9f), 0.95f, Color(0xFFF48FB0), t, 0f)
    schmetterling(Offset(322f + welle(t, 0.45f) * 14f, 168f + welle(t, 0.3f, 2) * 8f), 0.8f, Color(0xFF9C8BE0), t, 0.3f)
    return Feld(Farben(Color(0xFF5E8A2F), Color(0xFFCB4F78), Color(0xFF4E5A3A), Color(0xFFB8436E)), 276f, 492f)
}

// ---------------- Liebe und Familie ----------------

internal fun DrawScope.herzen(t: Float): Feld {
    himmel(listOf(Color(0xFFFFE3E8), Color(0xFFFFD0DA), Color(0xFFFFE9DE)))
    val farben = listOf(Color(0xFFF27A98), Color(0xFFF7A8BA), Color(0xFFE5506F), Color(0xFFFBC4B2))
    repeat(26) { i ->
        val r = Random(700 + i)
        val g = 6f + r.nextFloat() * 11f
        val x = r.nextFloat() * W
        val y = H + 24f - (r.nextFloat() + t) % 1f * (H + 48f)
        val hinten = ((y - 230f) / 30f).coerceIn(0f, 1f) * (if (x in 30f..370f) 1f else 0.3f)
        val m = Offset(x + welle(t, r.nextFloat()) * 10f, y)
        rotate(welle(t, r.nextFloat()) * 14f, pivot = m) { drawPath(herzPfad(m, g), farben[i % 4].copy(alpha = 0.75f - 0.55f * hinten)) }
    }
    val m = Offset(200f, 136f)
    // Zwei Schläge wie ein Herz
    val schlag = 1f + 0.05f * maxOf(0f, welle(t, 0f, 2))
    schein(m, 140f, Color(0x99FFFFFF))
    scale(schlag, pivot = m) {
        drawPath(herzPfad(Offset(m.x, m.y + 5f), 78f), Color(0x33B02A4A))
        drawPath(herzPfad(m, 78f), Brush.radialGradient(listOf(Color(0xFFFF8FA6), Color(0xFFE5506F), Color(0xFFC63456)), center = Offset(m.x - 24f, m.y - 34f), radius = 130f))
        rotate(-32f, pivot = Offset(m.x - 48f, m.y - 40f)) { drawOval(Color.White.copy(alpha = 0.5f), Offset(m.x - 62f, m.y - 49f), Size(32f, 17f)) }
        gesicht(Offset(m.x, m.y + 4f), 1.4f, Color(0xFF7A1F38), backen = Color(0x55FFFFFF))
    }
    listOf(Offset(82f, 60f), Offset(322f, 66f), Offset(330f, 190f), Offset(66f, 184f)).forEachIndexed { i, p -> funkeln(p, 11f * blinken(t, i * 0.27f), Color.White) }
    return Feld(Farben(Color(0xFFB8324F), Color(0xFFC63456), Color(0xFF6E2A3C), Color(0xFFB8324F)), 238f, 490f)
}

internal fun DrawScope.tulpen(t: Float): Feld {
    himmel(listOf(Color(0xFFFFF4E6), Color(0xFFFDE7E0), Color(0xFFFBEFE2)))
    schein(Offset(200f, 100f), 190f, Color(0xAAFFFFFF))
    val w = { v: Float -> welle(t, v) * 5f }
    val fuss = Offset(200f, 196f)
    val farben = listOf(Color(0xFFE85D7E), Color(0xFFF6A04D), Color(0xFFF4C542), Color(0xFFB57BD9), Color(0xFFF28FA8), Color(0xFFE9573F), Color(0xFFFFFFFF))
    // Blätter
    for ((grad, l) in listOf(-150f to 74f, -30f to 74f, -118f to 90f, -62f to 90f, -90f to 84f)) blattGruen(fuss, l, grad + welle(t, grad / 100f) * 2f, Color(0xFF78B06A))
    listOf(Offset(108f, 116f) to 0, Offset(292f, 116f) to 1, Offset(142f, 76f) to 3, Offset(258f, 76f) to 4, Offset(200f, 60f) to 2, Offset(170f, 114f) to 5, Offset(232f, 114f) to 0)
        .forEachIndexed { i, (k, f) -> tulpe(fuss, Offset(k.x + w(i * 0.17f), k.y + abs(k.x - 200f) * 0.02f), 0.95f, farben[f]) }
    // Vase
    val vase = form {
        moveTo(170f, 168f); lineTo(230f, 168f)
        cubicTo(224f, 184f, 246f, 196f, 246f, 220f)
        cubicTo(246f, 242f, 230f, 250f, 220f, 250f)
        lineTo(180f, 250f)
        cubicTo(170f, 250f, 154f, 242f, 154f, 220f)
        cubicTo(154f, 196f, 176f, 184f, 170f, 168f)
    }
    drawOval(Color(0x226B4A34), Offset(140f, 242f), Size(120f, 14f))
    drawPath(vase, Brush.horizontalGradient(listOf(Color(0xFF8CC7DB), Color(0xFF6FB2CC), Color(0xFF4F93B0)), 154f, 246f))
    clipPath(vase) { for (i in 0..6) drawPath(herzPfad(Offset(160f + i * 14f, 220f + (i % 2) * 6f), 4.5f), Color.White.copy(alpha = 0.75f)) }
    drawRoundRect(Color(0xFFA7D7E6), Offset(166f, 164f), Size(68f, 8f), CornerRadius(4f))
    drawLine(Color.White.copy(alpha = 0.5f), Offset(166f, 212f), Offset(168f, 232f), 4f, StrokeCap.Round)
    schmetterling(Offset(64f + welle(t) * 14f, 70f + welle(t, 0.15f, 2) * 9f), 1.05f, Color(0xFF7CB8E8), t, 0f)
    schmetterling(Offset(340f + welle(t, 0.4f) * 10f, 160f + welle(t, 0.3f, 2) * 8f), 0.85f, Color(0xFFF6A65B), t, 0.3f)
    listOf(Offset(40f, 180f), Offset(356f, 50f), Offset(92f, 32f)).forEachIndexed { i, p -> funkeln(p, 8f * blinken(t, i * 0.3f), Color(0xFFF4B63F)) }
    return Feld(Farben(Color(0xFF3F7F63), Color(0xFFCF4468), Color(0xFF55403A), Color(0xFFB83A5C)), 256f, 490f)
}

internal fun DrawScope.ringe(t: Float): Feld {
    himmel(listOf(Color(0xFFFDF7EE), Color(0xFFF9ECE4), Color(0xFFFBF3EA)))
    schein(Offset(200f, 126f), 170f, Color.White)
    // Blütenblätter fallen
    repeat(26) { i ->
        val r = Random(900 + i)
        val x = r.nextFloat() * W
        val y = (r.nextFloat() + t) % 1f * (H + 24f) - 12f
        val hinten = if (x in 30f..370f) ((y - 226f) / 30f).coerceIn(0f, 1f) else 0f
        val m = Offset(x + welle(t, r.nextFloat()) * 12f, y)
        rotate(r.nextFloat() * 180f + welle(t, r.nextFloat()) * 40f, pivot = m) {
            drawOval(listOf(Color(0xFFF3B6C2), Color(0xFFF8D3D3), Color(0xFFEFA3B3))[i % 3].copy(alpha = 0.85f - 0.65f * hinten), Offset(m.x - 7f, m.y - 4f), Size(14f, 8f))
        }
    }
    // Kranz
    val mitte = Offset(200f, 126f)
    for (i in 0 until 30) {
        val grad = i * 12f
        val b = grad * PI.toFloat() / 180f
        blattGruen(Offset(mitte.x + cos(b) * 100f, mitte.y + sin(b) * 100f), 24f, grad + 90f + (if (i % 2 == 0) 34f else -34f) + welle(t, i * 0.1f) * 3f, if (i % 3 == 0) Color(0xFF9DBF95) else Color(0xFF7FA97B))
    }
    listOf(120f, 150f, 180f, 60f, 300f, 330f).forEachIndexed { i, grad ->
        val b = grad * PI.toFloat() / 180f
        blume(Offset(mitte.x + cos(b) * 100f, mitte.y + sin(b) * 100f), if (i == 1 || i == 4) 19f else 14f, listOf(Color(0xFFF3B6C2), Color.White, Color(0xFFF7D9B8))[i % 3], Color(0xFFF4D06F), 6, i * 20f + welle(t, i * 0.2f) * 8f)
    }
    val dunkel = Color(0xFFC08A2E)
    val gold = Color(0xFFEDC35A)
    fun ring(m: Offset, von: Float, bis: Float) {
        drawArc(dunkel, von, bis, false, Offset(m.x - 36f, m.y - 36f), Size(72f, 72f), style = Stroke(12f))
        drawArc(gold, von, bis, false, Offset(m.x - 36f, m.y - 36f), Size(72f, 72f), style = Stroke(8.5f))
        drawArc(Color(0xFFFFEDB8), von, bis, false, Offset(m.x - 37.5f, m.y - 37.5f), Size(75f, 75f), style = Stroke(2f))
    }
    val a = Offset(177f, 134f)
    val b = Offset(223f, 134f)
    ring(a, 0f, 360f)
    ring(b, 0f, 360f)
    ring(a, 300f, 50f) // hier liegt der erste Ring wieder oben
    drawPath(form { moveTo(223f, 100f); lineTo(209f, 84f); lineTo(215f, 75f); lineTo(231f, 75f); lineTo(237f, 84f) }, Color(0xFFBFE9F5))
    drawPath(form { moveTo(223f, 100f); lineTo(217f, 84f); lineTo(229f, 84f) }, Color.White)
    drawLine(Color(0xFF8CC7DB), Offset(209f, 84f), Offset(237f, 84f), 1.2f)
    funkeln(Offset(238f, 72f), 15f * blinken(t, 0f), Color(0xFFFFFFFF))
    funkeln(Offset(150f, 112f), 9f * blinken(t, 0.4f), Color.White)
    funkeln(Offset(200f, 172f), 7f * blinken(t, 0.6f), Color.White)
    return Feld(Farben(Color(0xFF6B8A64), Color(0xFFB07B2A), Color(0xFF5A4A40), Color(0xFFA8702A)), 242f, 490f)
}

internal fun DrawScope.wiege(t: Float): Feld {
    himmel(listOf(Color(0xFF2C3A6E), Color(0xFF4A5A96), Color(0xFF7674B0), Color(0xFF9C84B8)))
    sternenhimmel(t, 90, 420f, 41)
    val gold = Color(0xFFFFDF8E)
    // Sterne an Fäden pendeln wie ein Mobile
    fun faden(x: Float, l: Float, v: Float, malen: DrawScope.(Offset) -> Unit) = rotate(welle(t, v) * 5f, pivot = Offset(x, -10f)) {
        drawLine(Color.White.copy(alpha = 0.55f), Offset(x, -10f), Offset(x, l), 1.2f)
        malen(Offset(x, l + 12f))
    }
    faden(48f, 96f, 0f) { drawPath(sternPfad(it, 17f, innen = 0.55f), gold) }
    faden(96f, 38f, 0.3f) { drawPath(herzPfad(it, 13f), Color(0xFFF7A8BA)) }
    faden(312f, 34f, 0.6f) { wolke(it, 0.55f, Color.White.copy(alpha = 0.95f)) }
    faden(356f, 104f, 0.8f) { drawPath(sternPfad(it, 17f, innen = 0.55f), Color(0xFFA9DDF3)) }
    // Schlafender Mond auf der Wolke
    val m = Offset(200f, 122f + welle(t) * 3f)
    schein(m, 120f, Color(0x66FFE9A8))
    val mond = Path().apply { op(Path().apply { addOval(Rect(m, 74f)) }, Path().apply { addOval(Rect(Offset(m.x + 44f, m.y - 26f), 58f)) }, PathOperation.Difference) }
    drawPath(mond, gold)
    gesicht(Offset(m.x - 26f, m.y + 22f), 1.05f, Color(0xFF8A5A2A), zu = true)
    // Schlafmütze
    val blau = Color(0xFF6FA8DC)
    drawPath(form { moveTo(m.x - 64f, m.y - 36f); quadraticTo(m.x - 50f, m.y - 88f, m.x + 6f, m.y - 82f); quadraticTo(m.x - 14f, m.y - 74f, m.x - 14f, m.y - 60f) }, blau)
    drawCircle(Color.White, 8f, Offset(m.x + 8f, m.y - 80f))
    drawLine(Color.White, Offset(m.x - 64f, m.y - 36f), Offset(m.x - 13f, m.y - 60f), 9f, StrokeCap.Round)
    // Kleine Träume steigen auf
    for (i in 0..2) {
        val p = (i / 3f + t) % 1f
        val z = Offset(m.x + 26f + p * 44f, m.y + 4f - p * 62f)
        val g = 5f + p * 6f
        val zPfad = Path().apply { moveTo(z.x - g, z.y - g); lineTo(z.x + g, z.y - g); lineTo(z.x - g, z.y + g); lineTo(z.x + g, z.y + g) }
        drawPath(zPfad, Color.White.copy(alpha = sin(p * PI.toFloat())), style = Stroke(2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    wolke(Offset(130f, 212f), 1.6f, Color.White.copy(alpha = 0.55f))
    wolke(Offset(276f, 214f), 1.5f, Color.White.copy(alpha = 0.55f))
    wolke(Offset(200f, 216f + welle(t) * 1.5f), 2f, Color.White.copy(alpha = 0.95f))
    return Feld(Farben(Color(0xFFFFE6A6), Color.White, Color.White, Color(0xFFFFE6A6)), 246f, 490f)
}

internal fun DrawScope.berge(t: Float): Feld {
    himmel(listOf(Color(0xFF7CC0E4), Color(0xFFBCE0EC), Color(0xFFFCE9C4)))
    schein(Offset(82f, 70f), 100f, Color(0xBBFFF2B8))
    drawCircle(Color(0xFFFFE48A), 27f, Offset(82f, 70f))
    wolke(Offset(330f + welle(t) * 9f, 44f), 0.9f, Color.White.copy(alpha = 0.9f))
    wolke(Offset(150f - welle(t) * 9f, 110f), 0.7f, Color.White.copy(alpha = 0.7f))
    fun berg(x: Float, spitze: Float, halb: Float, farbe: Color) {
        drawPath(form { moveTo(x - halb, 232f); lineTo(x, spitze); lineTo(x + halb, 232f) }, farbe)
        drawPath(form { moveTo(x, spitze); lineTo(x + halb, 232f); lineTo(x + halb * 0.2f, 232f); lineTo(x - halb * 0.06f, spitze + 60f) }, farbe.dunkler(0.13f))
        val s = 30f
        val b = halb * s / (232f - spitze)
        drawPath(form { moveTo(x, spitze); lineTo(x + b, spitze + s); lineTo(x + b * 0.4f, spitze + s * 0.75f); lineTo(x, spitze + s * 1.15f); lineTo(x - b * 0.45f, spitze + s * 0.75f); lineTo(x - b, spitze + s) }, Color.White)
    }
    berg(300f, 96f, 130f, Color(0xFF8FA8C4))
    berg(100f, 124f, 120f, Color(0xFF9DB4CC))
    berg(196f, 110f, 124f, Color(0xFF7E97B8))
    huegel(222f, 204f, 214f, Color(0xFF9CCB74))
    listOf(28f to 52f, 58f to 40f, 346f to 46f, 376f to 58f, 318f to 34f).forEach { (x, h) -> tanne(x, 232f, h, Color(0xFF3E7F5C), mitSchnee = false) }
    huegel(240f, 226f, 236f, Color(0xFF7FBB5C))
    // Heißluftballon
    val m = Offset(236f + welle(t) * 9f, 84f + welle(t, 0.25f) * 8f)
    rotate(welle(t, 0.1f) * 2f, pivot = m) {
        val huelle = form {
            moveTo(m.x - 12f, m.y + 46f)
            cubicTo(m.x - 22f, m.y + 26f, m.x - 42f, m.y + 14f, m.x - 42f, m.y - 10f)
            cubicTo(m.x - 42f, m.y - 62f, m.x + 42f, m.y - 62f, m.x + 42f, m.y - 10f)
            cubicTo(m.x + 42f, m.y + 14f, m.x + 22f, m.y + 26f, m.x + 12f, m.y + 46f)
        }
        drawPath(huelle, Color(0xFFE9573F))
        clipPath(huelle) {
            drawOval(Color(0xFFF9C74F), Offset(m.x - 26f, m.y - 52f), Size(52f, 104f))
            drawOval(Color(0xFFE9573F), Offset(m.x - 10f, m.y - 52f), Size(20f, 104f))
            drawPath(herzPfad(Offset(m.x, m.y - 10f), 12f), Color.White)
        }
        drawLine(Braun, Offset(m.x - 11f, m.y + 46f), Offset(m.x - 9f, m.y + 60f), 1.4f)
        drawLine(Braun, Offset(m.x + 11f, m.y + 46f), Offset(m.x + 9f, m.y + 60f), 1.4f)
        drawRoundRect(Color(0xFFA86B3C), Offset(m.x - 11f, m.y + 59f), Size(22f, 16f), CornerRadius(3.5f))
        drawRoundRect(Color(0xFF7C4B26), Offset(m.x - 12.5f, m.y + 57f), Size(25f, 5f), CornerRadius(2.5f))
    }
    // Vögel
    listOf(Offset(136f, 52f), Offset(158f, 64f), Offset(116f, 40f)).forEachIndexed { i, p ->
        val f = 4f + welle(t, i * 0.2f, 3) * 3f
        val c = Offset(p.x + welle(t, 0.1f) * 10f, p.y)
        drawPath(Path().apply { moveTo(c.x - 9f, c.y - f); quadraticTo(c.x - 4f, c.y - f, c.x, c.y); quadraticTo(c.x + 4f, c.y - f, c.x + 9f, c.y - f) }, Color(0xFF45607A), style = Stroke(2f, cap = StrokeCap.Round))
    }
    drawRect(Brush.verticalGradient(listOf(Color(0xFF7FBB5C), Color(0xFFFBF8E4)), 240f, 296f), Offset(0f, 240f), Size(W, H - 240f))
    gras(244f, Color(0xFF6AAB4B), 8, t, 80)
    return Feld(Farben(Color(0xFF3D7558), Color(0xFFCB4B34), Color(0xFF44504A), Color(0xFFB8432E)), 268f, 492f)
}

internal fun DrawScope.schultuete(t: Float): Feld {
    himmel(listOf(Color(0xFFFFF3CF), Color(0xFFFFE3B0), Color(0xFFFFF1D8)))
    schein(Offset(200f, 90f), 190f, Color(0x88FFFFFF))
    // Kariertes Papier
    var g = 10f
    while (g < H) { drawLine(Color(0x145A8AC0), Offset(0f, g), Offset(W, g), 1f); if (g < W) drawLine(Color(0x145A8AC0), Offset(g, 0f), Offset(g, H), 1f); g += 20f }
    val x = 200f
    // Aus der Tüte hüpft allerlei heraus
    fun h(v: Float) = welle(t, v) * 7f
    rotate(-18f + h(0.1f), pivot = Offset(172f, 90f)) { // Bleistift
        drawRect(Color(0xFFF4B63F), Offset(164f, 30f), Size(15f, 62f))
        drawRect(Color(0xFFE09A28), Offset(174f, 30f), Size(5f, 62f))
        drawPath(form { moveTo(164f, 30f); lineTo(171.5f, 10f); lineTo(179f, 30f) }, Color(0xFFF7DDB5))
        drawPath(form { moveTo(168.8f, 17f); lineTo(171.5f, 10f); lineTo(174.2f, 17f) }, Braun)
    }
    drawPath(sternPfad(Offset(214f, 40f - h(0.5f)), 21f, innen = 0.52f, drehung = welle(t, 0.2f) * 0.12f), Color(0xFFF7C948))
    drawCircle(Color(0xFFE9573F), 17f, Offset(252f, 66f - h(0.8f)))
    drawCircle(Color(0xFFF58A74), 4f, Offset(246f, 60f - h(0.8f)))
    drawPath(Path().apply { moveTo(252f, 50f - h(0.8f)); quadraticTo(253f, 43f - h(0.8f), 257f, 41f - h(0.8f)) }, Braun, style = Stroke(2.4f, cap = StrokeCap.Round))
    blattGruen(Offset(254f, 47f - h(0.8f)), 13f, -20f, Color(0xFF6AAB4B))
    // Tüte
    val tuete = form { moveTo(142f, 90f); lineTo(258f, 90f); lineTo(206f, 244f); quadraticTo(200f, 252f, 194f, 244f) }
    drawPath(tuete, Color(0xFF3E8FC4))
    clipPath(tuete) {
        drawRect(Color(0xFF2F78AB), Offset(222f, 80f), Size(60f, 180f))
        for (i in 0..5) for (j in 0..4) drawPath(sternPfad(Offset(152f + j * 26f + (i % 2) * 13f, 118f + i * 24f), 7f, innen = 0.5f), listOf(Color(0xFFFFE08A), Color.White, Color(0xFFF7A8BA))[(i + j) % 3])
    }
    // Krepprand und Schleife
    for (i in 0..8) drawCircle(if (i % 2 == 0) Color(0xFFF26D8D) else Color(0xFFF58DA6), 11f, Offset(142f + i * 14.5f, 92f - (i % 2) * 5f))
    drawRoundRect(Color(0xFFE5506F), Offset(140f, 97f), Size(120f, 9f), CornerRadius(4.5f))
    // ABC-Schilder pendeln an einer Leine
    fun buchstabe(m: Offset, farbe: Color, v: Float, malen: Path.(Offset) -> Unit) = rotate(welle(t, v) * 7f, pivot = m) {
        drawRoundRect(farbe, Offset(m.x - 18f, m.y), Size(36f, 40f), CornerRadius(7f))
        drawPath(Path().apply { malen(Offset(m.x, m.y + 20f)) }, Color.White, style = Stroke(4.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Color.White, 2f, Offset(m.x, m.y + 4.5f))
    }
    drawPath(Path().apply { moveTo(-5f, 114f); quadraticTo(60f, 150f, 144f, 116f) }, Braun.copy(alpha = 0.6f), style = Stroke(1.6f))
    drawPath(Path().apply { moveTo(256f, 116f); quadraticTo(340f, 150f, W + 5f, 114f) }, Braun.copy(alpha = 0.6f), style = Stroke(1.6f))
    buchstabe(Offset(40f, 129f), Color(0xFFE9573F), 0f) { p -> moveTo(p.x - 8f, p.y + 11f); lineTo(p.x, p.y - 9f); lineTo(p.x + 8f, p.y + 11f); moveTo(p.x - 5f, p.y + 4f); lineTo(p.x + 5f, p.y + 4f) }
    buchstabe(Offset(96f, 130f), Color(0xFF5AA469), 0.3f) { p -> moveTo(p.x - 6f, p.y + 11f); lineTo(p.x - 6f, p.y - 9f); cubicTo(p.x + 8f, p.y - 10f, p.x + 8f, p.y + 1f, p.x - 6f, p.y + 1f); cubicTo(p.x + 11f, p.y + 1f, p.x + 10f, p.y + 12f, p.x - 6f, p.y + 11f) }
    buchstabe(Offset(304f, 130f), Color(0xFF8E5BC4), 0.6f) { p -> moveTo(p.x + 7f, p.y - 6f); cubicTo(p.x - 2f, p.y - 14f, p.x - 10f, p.y - 5f, p.x - 9f, p.y + 1f); cubicTo(p.x - 10f, p.y + 9f, p.x, p.y + 15f, p.x + 7f, p.y + 8f) }
    buchstabe(Offset(360f, 129f), Color(0xFFF08A2E), 0.85f) { p -> moveTo(p.x - 5f, p.y - 4f); lineTo(p.x + 1f, p.y - 9f); lineTo(p.x + 1f, p.y + 11f) }
    listOf(Offset(70f, 50f), Offset(330f, 48f), Offset(110f, 214f), Offset(296f, 212f)).forEachIndexed { i, p -> funkeln(p, 11f * blinken(t, i * 0.3f), listOf(Color(0xFFF26D8D), Color(0xFF3E8FC4))[i % 2]) }
    return Feld(Farben(Color(0xFF2F78AB), Color(0xFFD9434E), Color(0xFF4A4238), Color(0xFFC23B46)), 252f, 490f)
}

// ---------------- Für alle Tage ----------------

internal fun DrawScope.kuerbisse(t: Float): Feld {
    himmel(listOf(Color(0xFF1E1438), Color(0xFF43265E), Color(0xFF8A3F5E), Color(0xFFD9743F)))
    sternenhimmel(t, 60, 300f, 51, 0.7f)
    val mond = Offset(316f, 284f)
    schein(mond, 100f, Color(0x55FFE9B8))
    drawCircle(Color(0xFFFFE9B8), 42f, mond)
    // Fledermäuse
    fun fledermaus(m: Offset, g: Float, v: Float) {
        val f = welle(t, v, 4) * 8f * g
        val farbe = Color(0xFF1A1029)
        for (s in listOf(-1f, 1f)) drawPath(form {
            moveTo(m.x, m.y - 3f * g)
            quadraticTo(m.x + s * 12f * g, m.y - 12f * g - f, m.x + s * 26f * g, m.y - 5f * g - f)
            quadraticTo(m.x + s * 20f * g, m.y - 1f * g - f * 0.5f, m.x + s * 18f * g, m.y + 4f * g - f * 0.4f)
            quadraticTo(m.x + s * 13f * g, m.y - 0f * g, m.x + s * 9f * g, m.y + 5f * g)
            quadraticTo(m.x + s * 5f * g, m.y + 2f * g, m.x, m.y + 8f * g)
        }, farbe)
        drawOval(farbe, Offset(m.x - 4f * g, m.y - 8f * g), Size(8f * g, 16f * g))
        drawPath(form { moveTo(m.x - 4f * g, m.y - 5f * g); lineTo(m.x - 4f * g, m.y - 12f * g); lineTo(m.x, m.y - 7f * g); lineTo(m.x + 4f * g, m.y - 12f * g); lineTo(m.x + 4f * g, m.y - 5f * g) }, farbe)
    }
    fledermaus(Offset(304f + welle(t) * 20f, 276f + welle(t, 0.1f, 2) * 6f), 0.9f, 0f)
    fledermaus(Offset(86f + welle(t, 0.4f) * 22f, 292f + welle(t, 0.3f, 2) * 7f), 1.05f, 0.3f)
    fledermaus(Offset(176f + welle(t, 0.7f) * 16f, 268f + welle(t, 0.6f, 2) * 5f), 0.65f, 0.6f)
    huegel(396f, 372f, 390f, Color(0xFF38204A))
    // Haus auf dem Hügel
    val hausfarbe = Color(0xFF1E1430)
    drawRect(hausfarbe, Offset(168f, 326f), Size(44f, 60f))
    drawRect(hausfarbe, Offset(206f, 306f), Size(26f, 78f))
    drawPath(form { moveTo(160f, 330f); lineTo(188f, 296f); lineTo(214f, 330f) }, hausfarbe)
    drawPath(form { moveTo(200f, 310f); lineTo(219f, 272f); lineTo(238f, 310f) }, hausfarbe)
    listOf(Offset(177f, 342f), Offset(194f, 342f), Offset(214f, 322f)).forEachIndexed { i, p -> drawRoundRect(Color(0xFFFFC04D).copy(alpha = 0.8f + 0.2f * welle(t, i * 0.4f, 2)), p, Size(9f, 13f), CornerRadius(4f)) }
    huegel(440f, 424f, 436f, Color(0xFF241433))
    fun kuerbis(m: Offset, b: Float, v: Float, frech: Boolean) {
        val h = b * 0.78f
        val orange = Color(0xFFEE7D22)
        val glut = 0.75f + 0.25f * (0.6f * welle(t, v, 3) + 0.4f * welle(t, v * 2f, 5))
        schein(Offset(m.x, m.y), b * 1.0f, Color(0xFFFFA52E).copy(alpha = 0.35f * glut))
        drawPath(Path().apply { moveTo(m.x, m.y - h * 0.45f); quadraticTo(m.x + 1f, m.y - h * 0.62f, m.x + b * 0.1f, m.y - h * 0.68f) }, Color(0xFF5E7F3A), style = Stroke(b * 0.09f, cap = StrokeCap.Round))
        drawOval(orange.dunkler(0.16f), Offset(m.x - b * 0.5f, m.y - h * 0.46f), Size(b * 0.44f, h * 0.94f))
        drawOval(orange.dunkler(0.16f), Offset(m.x + b * 0.06f, m.y - h * 0.46f), Size(b * 0.44f, h * 0.94f))
        drawOval(orange.dunkler(0.06f), Offset(m.x - b * 0.36f, m.y - h * 0.5f), Size(b * 0.42f, h))
        drawOval(orange.dunkler(0.06f), Offset(m.x - b * 0.06f, m.y - h * 0.5f), Size(b * 0.42f, h))
        drawOval(orange, Offset(m.x - b * 0.2f, m.y - h * 0.51f), Size(b * 0.4f, h * 1.02f))
        val licht = Color(0xFFFFE07A).copy(alpha = 0.55f + 0.45f * glut)
        for (s in listOf(-1f, 1f)) drawPath(form {
            moveTo(m.x + s * b * 0.1f, m.y - h * 0.06f)
            lineTo(m.x + s * b * 0.29f, m.y - h * 0.06f)
            lineTo(m.x + s * b * (if (frech) 0.27f else 0.19f), m.y - h * 0.27f)
        }, licht)
        drawPath(form { moveTo(m.x - b * 0.04f, m.y + h * 0.07f); lineTo(m.x, m.y - h * 0.02f); lineTo(m.x + b * 0.04f, m.y + h * 0.07f) }, licht)
        drawPath(form {
            moveTo(m.x - b * 0.3f, m.y + h * 0.1f)
            quadraticTo(m.x, m.y + h * 0.26f, m.x + b * 0.3f, m.y + h * 0.1f)
            quadraticTo(m.x + b * 0.2f, m.y + h * 0.33f, m.x + b * 0.1f, m.y + h * 0.34f)
            lineTo(m.x + b * 0.08f, m.y + h * 0.27f); lineTo(m.x, m.y + h * 0.28f); lineTo(m.x - b * 0.02f, m.y + h * 0.37f)
            quadraticTo(m.x - b * 0.2f, m.y + h * 0.34f, m.x - b * 0.3f, m.y + h * 0.1f)
        }, licht)
    }
    kuerbis(Offset(88f, 432f), 104f, 0f, false)
    kuerbis(Offset(314f, 436f), 96f, 0.35f, true)
    kuerbis(Offset(202f, 456f), 66f, 0.7f, false)
    gras(486f, Color(0xFF17102A), 6, t, 90)
    drawRect(Color(0xFF17102A), Offset(0f, 488f), Size(W, 12f))
    return Feld(Farben(Color(0xFFFFB04D), Color(0xFFFF9A3D), Color(0xFFF8E9FF), Color(0xFFFFB04D)), 16f, 254f)
}

internal fun DrawScope.teetasse(t: Float): Feld {
    himmel(listOf(Color(0xFFE6F3EE), Color(0xFFF7F1E2), Color(0xFFFBEBDD)))
    schein(Offset(200f, 120f), 180f, Color(0xCCFFFFFF))
    val x = 196f
    // Dampf in Schlangenlinien, dazwischen kleine Herzen
    for (i in 0..2) {
        val sx = x - 30f + i * 30f
        val p = Path()
        for (k in 0..20) {
            val y = 112f - k * 3.6f
            val dx = welle(t, k * 0.06f + i * 0.3f) * (2f + k * 0.35f)
            if (k == 0) p.moveTo(sx + dx, y) else p.lineTo(sx + dx, y)
        }
        drawPath(p, Brush.verticalGradient(listOf(Color(0x00A8C4BC), Color(0xAAA8C4BC)), 40f, 112f), style = Stroke(6f, cap = StrokeCap.Round))
    }
    for (i in 0..2) {
        val q = (i / 3f + t) % 1f
        val m = Offset(x + (i - 1) * 34f + welle(q, i * 0.3f) * 9f, 104f - q * 84f)
        drawPath(herzPfad(m, 7f + q * 5f), Color(0xFFE8788A).copy(alpha = sin(q * PI.toFloat()) * 0.9f))
    }
    // Untertasse, Tasse mit Gesicht
    drawOval(Color(0x1F6B4A34), Offset(x - 98f, 226f), Size(196f, 24f))
    drawOval(Color(0xFFF2B9A0), Offset(x - 92f, 216f), Size(184f, 24f))
    drawOval(Color(0xFFF9D3C0), Offset(x - 92f, 212f), Size(184f, 22f))
    drawArc(Color(0xFF63A58F), -80f, 170f, false, Offset(x + 38f, 136f), Size(56f, 52f), style = Stroke(12f, cap = StrokeCap.Round))
    val tasse = form {
        moveTo(x - 66f, 118f); lineTo(x + 66f, 118f)
        cubicTo(x + 66f, 176f, x + 52f, 224f, x + 24f, 226f)
        lineTo(x - 24f, 226f)
        cubicTo(x - 52f, 224f, x - 66f, 176f, x - 66f, 118f)
    }
    drawPath(tasse, Brush.horizontalGradient(listOf(Color(0xFF8CCBB5), Color(0xFF74B8A1), Color(0xFF5B9C86)), x - 66f, x + 66f))
    drawOval(Color(0xFFA9DCCB), Offset(x - 66f, 106f), Size(132f, 25f))
    drawOval(Color(0xFFB9672F), Offset(x - 58f, 110f), Size(116f, 18f))
    drawOval(Color(0xFFD08A4E), Offset(x - 44f, 112f), Size(60f, 8f))
    gesicht(Offset(x, 168f), 1.4f, Color(0xFF2F5549))
    // Teebeutel-Schildchen
    rotate(welle(t, 0.3f) * 6f, pivot = Offset(x - 40f, 126f)) {
        drawLine(Color.White, Offset(x - 40f, 124f), Offset(x - 46f, 150f), 1.4f)
        drawRoundRect(Color(0xFFFFF7E6), Offset(x - 58f, 149f), Size(22f, 24f), CornerRadius(3f))
        drawPath(herzPfad(Offset(x - 47f, 161f), 6f), Color(0xFFE8788A))
    }
    // Pflaster und Kamille
    rotate(-22f, pivot = Offset(330f, 212f)) {
        drawRoundRect(Color(0xFFE9B98C), Offset(302f, 203f), Size(56f, 19f), CornerRadius(9.5f))
        drawRect(Color(0xFFF7DDC0), Offset(320f, 203f), Size(20f, 19f))
        for (i in 0..2) for (j in 0..1) drawCircle(Color(0xFFD59C6A), 1.2f, Offset(325f + i * 5f, 209f + j * 7f))
    }
    blume(Offset(66f, 214f), 17f, Color.White, Gelb, 8, welle(t) * 8f)
    blume(Offset(40f, 234f), 13f, Color.White, Gelb, 8, welle(t, 0.4f) * 8f)
    blattGruen(Offset(78f, 226f), 26f, 20f, Color(0xFF8DBB7A))
    funkeln(Offset(74f, 78f), 10f * blinken(t, 0f), Color(0xFFF4B63F))
    funkeln(Offset(324f, 82f), 12f * blinken(t, 0.4f), Color(0xFFF4B63F))
    return Feld(Farben(Color(0xFF3F7F6A), Color(0xFF2F7A63), Color(0xFF4A4640), Color(0xFFC4566B)), 250f, 490f)
}

internal fun DrawScope.kleeblatt(t: Float): Feld {
    himmel(listOf(Color(0xFFEAF6DE), Color(0xFFD5ECC4), Color(0xFFF1F7E4)))
    schein(Offset(200f, 110f), 190f, Color(0xBBFFFFFF))
    val r = Random(6)
    repeat(16) {
        val m = Offset(r.nextFloat() * W, r.nextFloat() * H)
        val g = 7f + r.nextFloat() * 7f
        rotate(r.nextFloat() * 90f + welle(t, r.nextFloat()) * 10f, pivot = m) { for (i in 0..3) rotate(i * 90f, pivot = m) { drawPath(herzPfad(Offset(m.x, m.y - g), g * 0.8f), Color(0xFF8CC46E).copy(alpha = 0.22f)) } }
    }
    val m = Offset(200f, 112f)
    drawPath(Path().apply { moveTo(m.x, m.y); quadraticTo(m.x + 6f, m.y + 80f, m.x + 40f, m.y + 124f) }, Color(0xFF4F9A48), style = Stroke(8f, cap = StrokeCap.Round))
    rotate(welle(t) * 5f, pivot = m) {
        for (i in 0..3) rotate(45f + i * 90f, pivot = m) {
            val c = Offset(m.x, m.y - 47f)
            drawPath(herzPfad(c, 44f), Brush.radialGradient(listOf(Color(0xFF8AD070), Color(0xFF5DB356), Color(0xFF3F9447)), center = c, radius = 64f))
            drawPath(Path().apply { moveTo(m.x, m.y - 6f); lineTo(m.x, m.y - 62f) }, Color(0xFFB4E39A).copy(alpha = 0.8f), style = Stroke(2.6f, cap = StrokeCap.Round))
        }
        for (i in 0..3) drawCircle(Color.White.copy(alpha = 0.75f), 4f - i * 0.6f, Offset(m.x - 58f + i * 13f, m.y - 52f + i * 9f))
    }
    // Marienkäfer krabbelt auf und ab
    fun kaefer(p: Offset, g: Float, grad: Float) = rotate(grad, pivot = p) {
        for (s in listOf(-1f, 1f)) for (k in -1..1) drawLine(Braun, Offset(p.x + k * 7f * g, p.y), Offset(p.x + k * 8f * g + welle(t, k * 0.3f, 6) * 1.5f, p.y + s * 14f * g), 1.8f * g, StrokeCap.Round)
        drawCircle(Color(0xFF33261F), 7f * g, Offset(p.x + 11f * g, p.y))
        drawOval(Color(0xFFE2402F), Offset(p.x - 14f * g, p.y - 11f * g), Size(26f * g, 22f * g))
        drawLine(Color(0xFF33261F), Offset(p.x - 14f * g, p.y), Offset(p.x + 12f * g, p.y), 1.6f * g)
        for ((dx, dy) in listOf(-6f to -5f, 3f to -5.5f, -6f to 5f, 3f to 5.5f)) drawCircle(Color(0xFF33261F), 2.4f * g, Offset(p.x + dx * g, p.y + dy * g))
        for (s in listOf(-1f, 1f)) drawCircle(Color.White, 1.7f * g, Offset(p.x + 14f * g, p.y + s * 3f * g))
    }
    kaefer(Offset(312f + welle(t) * 14f, 206f - welle(t) * 8f), 1.15f, -30f)
    kaefer(Offset(82f, 204f + welle(t, 0.4f) * 10f), 0.8f, -80f)
    // Glückspfennig
    val e = Offset(338f, 70f)
    val b = abs(cos(KREIS * t)).coerceAtLeast(0.12f)
    scale(b, 1f, pivot = e) {
        drawCircle(Color(0xFFC98A2E), 24f, e)
        drawCircle(Color(0xFFF4C95D), 20f, e)
        drawPath(sternPfad(e, 12f), Color(0xFFC98A2E))
    }
    listOf(Offset(62f, 62f), Offset(48f, 150f), Offset(300f, 128f)).forEachIndexed { i, p -> funkeln(p, 11f * blinken(t, i * 0.3f), Color(0xFFF4B63F)) }
    return Feld(Farben(Color(0xFF3F7F3A), Color(0xFF2F8040), Color(0xFF3F4A38), Color(0xFFC23B2E)), 246f, 490f)
}

internal fun DrawScope.sonne(t: Float): Feld {
    himmel(listOf(Color(0xFFFFC98A), Color(0xFFFFDFA8), Color(0xFFFFF0CF)))
    val m = Offset(200f, 142f)
    // Strahlen drehen sich um genau einen Strahl weiter
    val n = 16
    rotate(t * 360f / n * 2f, pivot = m) {
        for (i in 0 until n) {
            val w0 = (i - 0.27f) * KREIS / n
            val w1 = (i + 0.27f) * KREIS / n
            drawPath(form { moveTo(m.x, m.y); lineTo(m.x + cos(w0) * 420f, m.y + sin(w0) * 420f); lineTo(m.x + cos(w1) * 420f, m.y + sin(w1) * 420f) }, Color.White.copy(alpha = if (i % 2 == 0) 0.26f else 0.14f))
        }
    }
    schein(m, 150f, Color(0xAAFFF3B8))
    val g = 1f + 0.025f * welle(t)
    scale(g, pivot = m) {
        rotate(-t * 360f / 12f, pivot = m) { drawPath(sternPfad(m, 84f, 12, 0.8f), Color(0xFFFFB13B)) }
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE680), Color(0xFFFFCB45)), center = Offset(m.x - 14f, m.y - 18f), radius = 80f), 62f, m)
        gesicht(m, 1.8f, Color(0xFF8A4A14))
    }
    wolke(Offset(88f + welle(t) * 9f, 210f), 1.5f, Color.White)
    wolke(Offset(318f - welle(t, 0.1f) * 9f, 214f), 1.6f, Color.White)
    wolke(Offset(330f + welle(t, 0.3f) * 8f, 60f), 0.8f, Color.White.copy(alpha = 0.85f))
    wolke(Offset(62f - welle(t, 0.3f) * 8f, 84f), 0.7f, Color.White.copy(alpha = 0.8f))
    drawRect(Brush.verticalGradient(listOf(Color(0x00FFF7E6), Color(0xFFFFF7E6)), 210f, 262f), Offset(0f, 210f), Size(W, H - 210f))
    listOf(Offset(130f, 46f), Offset(280f, 110f)).forEachIndexed { i, p ->
        val f = 5f + welle(t, i * 0.3f, 3) * 3f
        val c = Offset(p.x + welle(t, i * 0.4f) * 12f, p.y)
        drawPath(Path().apply { moveTo(c.x - 11f, c.y - f); quadraticTo(c.x - 5f, c.y - f, c.x, c.y); quadraticTo(c.x + 5f, c.y - f, c.x + 11f, c.y - f) }, Color(0xFFB8693A), style = Stroke(2.2f, cap = StrokeCap.Round))
    }
    return Feld(Farben(Color(0xFFB0611F), Color(0xFFD9620F), Color(0xFF5A4634), Color(0xFFC24E3A)), 246f, 490f)
}

internal fun DrawScope.strand(t: Float): Feld {
    himmel(listOf(Color(0xFF5CC3E8), Color(0xFFA8E2F0), Color(0xFFFDF0CF)))
    schein(Offset(300f, 268f), 90f, Color(0xBBFFF2B8))
    drawCircle(Color(0xFFFFE07A), 27f, Offset(300f, 268f))
    wolke(Offset(70f + welle(t) * 8f, 276f), 0.8f, Color.White.copy(alpha = 0.9f))
    // Meer: Wellenreihen wandern seitlich, genau eine Wellenlänge pro Durchlauf
    fun see(y: Float, hoehe: Float, laenge: Float, farbe: Color, rtg: Float) = drawPath(form {
        moveTo(-5f, H + 5f)
        var x = -5f
        while (x <= W + 5f) { lineTo(x, y + sin(KREIS * (x / laenge + rtg * t)) * hoehe); x += 5f }
        lineTo(W + 5f, H + 5f)
    }, farbe)
    see(328f, 2f, 80f, Color(0xFF3FAFD1), 1f)
    // Segelboot schaukelt
    val b = Offset(222f + welle(t) * 8f, 342f + welle(t, 0.2f, 2) * 1.8f)
    rotate(welle(t, 0.1f) * 4f, pivot = b) {
        drawLine(Braun, Offset(b.x, b.y), Offset(b.x, b.y - 54f), 2.4f)
        drawPath(form { moveTo(b.x + 3f, b.y - 54f); quadraticTo(b.x + 24f, b.y - 26f, b.x + 28f, b.y - 7f); lineTo(b.x + 3f, b.y - 7f) }, Color.White)
        drawPath(form { moveTo(b.x - 3f, b.y - 46f); quadraticTo(b.x - 14f, b.y - 24f, b.x - 19f, b.y - 7f); lineTo(b.x - 3f, b.y - 7f) }, Color(0xFFF26D5B))
        drawPath(form { moveTo(b.x - 27f, b.y - 3f); lineTo(b.x + 32f, b.y - 3f); quadraticTo(b.x + 24f, b.y + 11f, b.x + 14f, b.y + 11f); lineTo(b.x - 14f, b.y + 11f); quadraticTo(b.x - 24f, b.y + 9f, b.x - 27f, b.y - 3f) }, Color(0xFFC2563F))
    }
    see(350f, 3f, 100f, Color(0xFF2E9AC2), -1f)
    see(378f, 3.5f, 133.34f, Color(0xFF4DB9D4), 1f)
    // Strand, die Brandung kommt und geht
    val s = 408f + welle(t) * 5f
    huegel(s, s + 6f, s - 4f, Color(0xFFE9F9FA))
    huegel(416f, 424f, 412f, Color(0xFFF5DDA8))
    huegel(446f, 456f, 440f, Color(0xFFEFCF8E))
    // Palme
    drawPath(Path().apply { moveTo(66f, 452f); quadraticTo(60f, 390f, 92f, 322f) }, Color(0xFF9A6B3F), style = Stroke(11f, cap = StrokeCap.Round))
    for (i in 0..7) drawLine(Color(0xFF7C5230), Offset(61f + i * i * 0.5f, 436f - i * 14f), Offset(71f + i * i * 0.5f, 433f - i * 14f), 2f, StrokeCap.Round)
    val k = Offset(92f, 320f)
    listOf(-168f, -205f, -128f, -84f, -42f, -8f, 28f).forEachIndexed { i, w ->
        val gr = w + welle(t, i * 0.09f) * 4f
        rotate(gr, pivot = k) {
            drawPath(form {
                moveTo(k.x, k.y)
                val auf = if (w < -90f) 1f else -1f
                quadraticTo(k.x + 32f, k.y + auf * 22f, k.x + 68f, k.y - auf * 10f)
                quadraticTo(k.x + 34f, k.y + auf * 2f, k.x, k.y)
            }, if (i % 2 == 0) Color(0xFF3E9A57) else Color(0xFF56B26A))
        }
    }
    drawCircle(Color(0xFF7C5230), 6f, Offset(86f, 326f))
    drawCircle(Color(0xFF6B4526), 6f, Offset(98f, 327f))
    // Sonnenschirm, Ball und Seestern
    rotate(12f, pivot = Offset(312f, 470f)) {
        drawLine(Color(0xFFFFF7E6), Offset(312f, 470f), Offset(312f, 384f), 4f, StrokeCap.Round)
        for (i in 0..4) drawPath(form { moveTo(312f, 376f); lineTo(258f + i * 21.6f, 414f); quadraticTo(268.8f + i * 21.6f, 408f, 279.6f + i * 21.6f, 414f) }, if (i % 2 == 0) Color(0xFFF26D5B) else Color.White)
    }
    val ball = Offset(236f, 462f)
    rotate(welle(t) * 20f, pivot = ball) {
        drawCircle(Color.White, 17f, ball)
        for (i in 0..2) drawArc(listOf(Color(0xFFF4B63F), Color(0xFF3FAFD1), Color(0xFFF26D5B))[i], i * 120f, 60f, true, Offset(ball.x - 17f, ball.y - 17f), Size(34f, 34f))
        drawCircle(Color.White, 4f, ball)
    }
    drawPath(sternPfad(Offset(146f, 478f), 13f, innen = 0.5f, drehung = 0.3f), Color(0xFFF08A5C))
    return Feld(Farben(Color(0xFF17506E), Color.White, Color(0xFF123F57), Color(0xFF17506E)), 14f, 246f)
}
