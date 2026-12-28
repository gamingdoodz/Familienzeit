package de.gamingdoodz.familienzeit.ui.druck

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import kotlin.random.Random

// Design „Tierfreunde“: eigene Figuren. Oben schauen jeden Monat zwei andere Tiere über die Tabelle, unten ist ihre Wiese.
// Alle Köpfe sind um den Nullpunkt gezeichnet, rund 40 breit, das Kinn liegt bei y = 16.

private val DUNKEL = Color(0xFF3A2A24)

private fun form(bauen: Path.() -> Unit) = Path().apply { bauen(); close() }
private fun strich(bauen: Path.() -> Unit) = Path().apply(bauen)
private fun DrawScope.beidseits(malen: DrawScope.(Float) -> Unit) { malen(-1f); malen(1f) }
private fun DrawScope.ei(farbe: Color, x: Float, y: Float, rx: Float, ry: Float) = drawOval(farbe, Offset(x - rx, y - ry), Size(2 * rx, 2 * ry))

private enum class Tier(val pfote: Color) {
    FUCHS(Color(0xFF6B3A26)), HASE(Color(0xFFD9C9B8)), EULE(Color(0xFFE0A33E)), EICHHORN(Color(0xFFA9502B)),
    IGEL(Color(0xFFD9B08C)), REH(Color(0xFF5B3B2A)), DACHS(Color(0xFF3B3B42)), MAUS(Color(0xFFE8B4B0)),
}

/** Welche zwei Tiere im Monat dran sind. */
private fun paar(monat: Int): Pair<Tier, Tier> = when (monat % 4) {
    1 -> Tier.FUCHS to Tier.HASE
    2 -> Tier.EULE to Tier.EICHHORN
    3 -> Tier.IGEL to Tier.REH
    else -> Tier.DACHS to Tier.MAUS
}

private fun DrawScope.augen(weit: Float, y: Float, r: Float = 2f) = beidseits { s ->
    ei(DUNKEL, s * weit, y, r, r * 1.15f)
    drawCircle(Color.White, r * 0.36f, Offset(s * weit + r * 0.3f, y - r * 0.4f))
}

private fun DrawScope.backen(weit: Float, y: Float, farbe: Color = Color(0x66EE7F6B)) = beidseits { s -> ei(farbe, s * weit, y, 3f, 2f) }

private fun DrawScope.maeulchen(y: Float, breit: Float = 3f, farbe: Color = DUNKEL) {
    drawPath(strich { moveTo(-breit, y); quadraticTo(-breit / 2, y + breit * 0.75f, 0f, y); quadraticTo(breit / 2, y + breit * 0.75f, breit, y) }, farbe, style = Stroke(0.9f, cap = StrokeCap.Round))
}

/** Schultern unter dem Kopf, der Rest verschwindet hinter der Tabelle. */
private fun DrawScope.schultern(farbe: Color, latz: Color? = null) {
    drawPath(form { moveTo(-15f, 40f); cubicTo(-17f, 22f, -10f, 12f, 0f, 12f); cubicTo(10f, 12f, 17f, 22f, 15f, 40f) }, farbe)
    latz?.let { drawPath(form { moveTo(-7f, 40f); cubicTo(-9f, 24f, -5f, 15f, 0f, 15f); cubicTo(5f, 15f, 9f, 24f, 7f, 40f) }, it) }
}

private fun DrawScope.tier(t: Tier) = when (t) {
    Tier.FUCHS -> {
        val rot = Color(0xFFE07B39)
        val creme = Color(0xFFFFF3E2)
        schultern(rot, creme)
        beidseits { s ->
            drawPath(form { moveTo(s * 5f, -9f); cubicTo(s * 8f, -19f, s * 13f, -25f, s * 16f, -25f); cubicTo(s * 20f, -18f, s * 19f, -8f, s * 17f, -1f) }, rot)
            drawPath(form { moveTo(s * 9.5f, -11f); cubicTo(s * 11f, -17f, s * 13.5f, -20f, s * 15f, -20.5f); cubicTo(s * 16.6f, -15f, s * 16.4f, -9f, s * 15f, -6f) }, DUNKEL)
        }
        drawPath(form { moveTo(0f, -13f); cubicTo(11f, -14f, 20f, -5f, 21f, 3f); cubicTo(13f, 8f, 7f, 16f, 0f, 17f); cubicTo(-7f, 16f, -13f, 8f, -21f, 3f); cubicTo(-20f, -5f, -11f, -14f, 0f, -13f) }, rot)
        beidseits { s -> drawPath(form { moveTo(s * 21f, 3f); cubicTo(s * 14f, -2f, s * 7f, 0f, s * 2.5f, 8f); lineTo(0f, 17f); cubicTo(s * 7f, 16f, s * 13f, 8f, s * 21f, 3f) }, creme) }
        augen(7.6f, -1f)
        ei(DUNKEL, 0f, 13.6f, 3f, 2.3f)
        backen(12f, 5.4f)
    }
    Tier.HASE -> {
        val fell = Color(0xFFEDE0D2)
        val rosa = Color(0xFFF3B7B0)
        schultern(fell, Color.White)
        beidseits { s ->
            rotate(s * 11f, Offset(s * 7f, -8f)) {
                ei(lerp(fell, DUNKEL, 0.05f), s * 7f, -23f, 5.6f, 17f)
                ei(rosa, s * 7f, -22f, 2.9f, 12.6f)
            }
        }
        ei(fell, 0f, 1.5f, 17.5f, 15f)
        ei(Color.White, -4f, 8f, 5.4f, 4.6f)
        ei(Color.White, 4f, 8f, 5.4f, 4.6f)
        augen(8f, 0f, 2.1f)
        drawPath(form { moveTo(-2.3f, 3.6f); quadraticTo(0f, 2.6f, 2.3f, 3.6f); quadraticTo(1f, 6f, 0f, 6.2f); quadraticTo(-1f, 6f, -2.3f, 3.6f) }, Color(0xFFD9756F))
        maeulchen(8f)
        backen(12.4f, 6f)
        beidseits { s -> for (i in 0..1) drawLine(Color(0x553A2A24), Offset(s * 8f, 7.5f + i * 1.8f), Offset(s * 16f, 6f + i * 3.4f), 0.5f) }
    }
    Tier.EULE -> {
        val braun = Color(0xFF8A6246)
        val hell = Color(0xFFEAD6B8)
        schultern(braun, hell)
        drawPath(form { moveTo(-19f, -19f); cubicTo(-12f, -13f, 12f, -13f, 19f, -19f); cubicTo(22f, 0f, 19f, 17f, 0f, 17f); cubicTo(-19f, 17f, -22f, 0f, -19f, -19f) }, braun)
        beidseits { s -> ei(hell, s * 7.6f, 0f, 9.4f, 10f) }
        beidseits { s ->
            drawCircle(Color.White, 6.6f, Offset(s * 7.4f, -0.6f))
            drawCircle(Color(0xFFE9A93A), 5f, Offset(s * 7f, -0.4f))
            drawCircle(DUNKEL, 3.2f, Offset(s * 6.8f, -0.3f))
            drawCircle(Color.White, 1.1f, Offset(s * 6.8f + 1f, -1.5f))
        }
        drawPath(form { moveTo(-2.6f, 4f); lineTo(2.6f, 4f); quadraticTo(1.6f, 8.6f, 0f, 9.6f); quadraticTo(-1.6f, 8.6f, -2.6f, 4f) }, Color(0xFFE39A35))
        for (i in -1..1) drawPath(strich { moveTo(i * 5f - 1.8f, 22f); quadraticTo(i * 5f, 24.6f, i * 5f + 1.8f, 22f) }, braun, style = Stroke(1f, cap = StrokeCap.Round))
    }
    Tier.EICHHORN -> {
        val fell = Color(0xFFC4632F)
        // Buschiger Schwanz hinter der Schulter
        drawPath(form { moveTo(10f, 40f); cubicTo(18f, 26f, 15f, 12f, 21f, -1f); cubicTo(26f, -15f, 41f, -12f, 38f, 1f); cubicTo(36f, 8f, 31f, 6f, 32f, 14f); cubicTo(34f, 26f, 26f, 36f, 20f, 40f) }, Color(0xFFB05426))
        drawPath(strich { moveTo(19f, 34f); cubicTo(25f, 24f, 22f, 10f, 27f, 1f); cubicTo(29f, -4f, 34f, -4f, 33f, 0f) }, Color(0xFFD98452), style = Stroke(3f, cap = StrokeCap.Round))
        schultern(fell, Color(0xFFFFF0DE))
        beidseits { s ->
            drawPath(form { moveTo(s * 6f, -9f); cubicTo(s * 8f, -20f, s * 12f, -27f, s * 14f, -29f); cubicTo(s * 17f, -20f, s * 17f, -12f, s * 15f, -5f) }, fell)
            drawPath(form { moveTo(s * 9f, -11f); cubicTo(s * 10.4f, -16f, s * 12f, -19f, s * 13f, -20f); cubicTo(s * 14.4f, -15f, s * 14.4f, -11f, s * 13f, -8f) }, Color(0xFFF1B08A))
        }
        ei(fell, 0f, 1f, 17f, 14.6f)
        ei(Color(0xFFFFF0DE), 0f, 8.4f, 9.4f, 6.6f)
        augen(8f, -0.4f, 2.3f)
        ei(DUNKEL, 0f, 5f, 2f, 1.5f)
        maeulchen(8f, 2.6f)
        drawRect(Color.White, Offset(-1.5f, 9f), Size(3f, 2.6f))
        backen(12f, 5f)
    }
    Tier.IGEL -> {
        val stachel = Color(0xFF6E5140)
        val haut = Color(0xFFF0D2B0)
        schultern(haut, Color(0xFFFBE7CF))
        for (lage in 0..1) for (i in 0..14) rotate(-118f + i * 236f / 14 + lage * 8f, Offset(0f, 1f)) {
            drawPath(form { moveTo(-3.4f, -13f); lineTo(0f, -26f + lage * 4f); lineTo(3.4f, -13f) }, if (lage == 0) stachel else Color(0xFF8B6A54))
        }
        ei(stachel, 0f, -1f, 18f, 16f)
        drawPath(form { moveTo(0f, -8f); cubicTo(4f, -13f, 16f, -8f, 15f, 4f); cubicTo(14f, 13f, 6f, 17f, 0f, 17f); cubicTo(-6f, 17f, -14f, 13f, -15f, 4f); cubicTo(-16f, -8f, -4f, -13f, 0f, -8f) }, haut)
        beidseits { s -> drawCircle(haut, 3.6f, Offset(s * 14f, -8f)); drawCircle(Color(0xFFD99F83), 1.9f, Offset(s * 14f, -8f)) }
        augen(6.6f, 1f, 2.1f)
        ei(DUNKEL, 0f, 7f, 2.9f, 2.3f)
        drawCircle(Color(0x88FFFFFF), 0.7f, Offset(-0.8f, 6.3f))
        maeulchen(10.6f, 2.8f)
        backen(10.4f, 7f)
    }
    Tier.REH -> {
        val fell = Color(0xFFC08A55)
        val hell = Color(0xFFF8E8CF)
        schultern(fell, hell)
        beidseits { s ->
            rotate(s * 62f, Offset(s * 11f, -7f)) { ei(fell, s * 11f, -17f, 5.4f, 12f); ei(Color(0xFFF0C4A8), s * 11f, -16f, 2.8f, 8.4f) }
            drawPath(strich { moveTo(s * 5f, -13f); cubicTo(s * 6f, -20f, s * 9f, -23f, s * 8f, -30f); moveTo(s * 7f, -21f); quadraticTo(s * 11f, -23f, s * 13f, -27f) }, Color(0xFF7A5637), style = Stroke(2f, cap = StrokeCap.Round))
        }
        drawPath(form { moveTo(0f, -15f); cubicTo(10f, -15f, 15f, -7f, 14f, 1f); cubicTo(13f, 7f, 8f, 9f, 7f, 12f); cubicTo(6f, 18f, -6f, 18f, -7f, 12f); cubicTo(-8f, 9f, -13f, 7f, -14f, 1f); cubicTo(-15f, -7f, -10f, -15f, 0f, -15f) }, fell)
        ei(hell, 0f, 11.4f, 6f, 5.4f)
        listOf(Offset(-3f, -9f), Offset(3.4f, -10f), Offset(0f, -6f)).forEach { drawCircle(hell, 1.2f, it) }
        beidseits { s -> ei(DUNKEL, s * 8.6f, 0f, 2.4f, 2.9f); drawCircle(Color.White, 0.9f, Offset(s * 8.6f + 0.7f, -1.2f)); drawLine(DUNKEL, Offset(s * 10.6f, -1.6f), Offset(s * 12.6f, -3f), 0.8f, StrokeCap.Round) }
        ei(DUNKEL, 0f, 9.4f, 3.2f, 2.2f)
        maeulchen(13f, 2.4f)
        backen(9.4f, 6f)
    }
    Tier.DACHS -> {
        val grau = Color(0xFF8C8F98)
        schultern(grau, Color(0xFF3B3B42))
        beidseits { s -> drawCircle(Color(0xFF3B3B42), 5f, Offset(s * 13f, -11f)); drawCircle(Color.White, 2.7f, Offset(s * 13.4f, -11.6f)) }
        drawPath(form { moveTo(0f, -15f); cubicTo(13f, -15f, 19f, -5f, 18f, 3f); cubicTo(15f, 11f, 7f, 17f, 0f, 17f); cubicTo(-7f, 17f, -15f, 11f, -18f, 3f); cubicTo(-19f, -5f, -13f, -15f, 0f, -15f) }, Color.White)
        beidseits { s -> drawPath(form { moveTo(s * 4f, -14.6f); cubicTo(s * 13f, -13f, s * 14f, -2f, s * 12.4f, 5f); cubicTo(s * 10f, 9f, s * 5f, 11f, s * 2.6f, 12f); cubicTo(s * 5f, 4f, s * 3f, -6f, s * 4f, -14.6f) }, Color(0xFF3B3B42)) }
        beidseits { s -> drawCircle(Color.White, 2.7f, Offset(s * 8f, -0.6f)); drawCircle(DUNKEL, 1.8f, Offset(s * 7.8f, -0.4f)); drawCircle(Color.White, 0.6f, Offset(s * 7.8f + 0.5f, -1f)) }
        ei(DUNKEL, 0f, 11.6f, 3.4f, 2.5f)
        drawCircle(Color(0x88FFFFFF), 0.8f, Offset(-1f, 10.8f))
        backen(14f, 6f)
    }
    Tier.MAUS -> {
        val fell = Color(0xFFB9B3B8)
        val rosa = Color(0xFFF2BDBB)
        schultern(fell, Color(0xFFEDE8EA))
        beidseits { s -> drawCircle(fell, 11.4f, Offset(s * 15f, -13f)); drawCircle(rosa, 7.6f, Offset(s * 15f, -12.6f)) }
        drawPath(form { moveTo(0f, -13f); cubicTo(11f, -13f, 17f, -5f, 15f, 4f); cubicTo(12f, 11f, 5f, 17f, 0f, 17f); cubicTo(-5f, 17f, -12f, 11f, -15f, 4f); cubicTo(-17f, -5f, -11f, -13f, 0f, -13f) }, fell)
        augen(6.8f, 0.6f, 2.2f)
        ei(Color(0xFFDF7F80), 0f, 11f, 2.6f, 2.1f)
        maeulchen(13.6f, 2.2f)
        backen(10.4f, 7f)
        beidseits { s -> for (i in 0..1) drawLine(Color(0x663A2A24), Offset(s * 5f, 11f + i * 1.4f), Offset(s * 15f, 9.4f + i * 4f), 0.5f) }
    }
}

/** Etwas zur Jahreszeit: Mütze und Schal, Blumenkranz, Strohhut oder Herbstblatt. */
private fun DrawScope.zubehoer(monat: Int, t: Tier, links: Boolean) {
    val y = when (t) { Tier.FUCHS, Tier.MAUS -> -12f; Tier.EULE -> -14f; Tier.IGEL -> -15f; else -> -13f }
    when (monat) {
        12, 1, 2 -> {
            val farbe = if (links) Color(0xFFC8434A) else Color(0xFF3F7CAC)
            // Schal
            drawPath(form { moveTo(-13f, 15f); quadraticTo(0f, 22f, 13f, 15f); lineTo(14f, 20f); quadraticTo(0f, 28f, -14f, 20f) }, farbe)
            for (i in -2..2) drawLine(Color.White.copy(alpha = 0.7f), Offset(i * 5f - 0.6f, 18.4f - i * i * 0.5f), Offset(i * 5f, 23.2f - i * i * 0.6f), 1.2f)
            // Mütze, sitzt zwischen den Ohren
            if (t != Tier.REH) {
                drawPath(form { moveTo(-9.5f, y + 2f); cubicTo(-9f, y - 11f, 9f, y - 11f, 9.5f, y + 2f) }, farbe)
                drawLine(Color.White, Offset(-9f, y + 2f), Offset(9f, y + 2f), 4f, StrokeCap.Round)
                drawCircle(Color.White, 3.4f, Offset(0f, y - 9.6f))
            }
        }
        3, 4, 5 -> for (i in -2..2) {
            val m = Offset(i * 5.4f, y + i * i * 0.9f)
            val farbe = listOf(Color(0xFFF29DB5), Color.White, Color(0xFFF7D25C), Color(0xFFB9A3E3), Color(0xFFF29DB5))[i + 2]
            for (k in 0 until 5) rotate(k * 72f, m) { drawCircle(farbe, 1.8f, m + Offset(0f, -2f)) }
            drawCircle(Color(0xFFF0A93A), 1.3f, m)
        }
        6, 7, 8 -> if (links) {
            ei(Color(0xFFE9C46F), 0f, y + 1.6f, 17f, 3.8f)
            drawPath(form { moveTo(-9f, y + 1f); cubicTo(-9f, y - 11f, 9f, y - 11f, 9f, y + 1f) }, Color(0xFFF2D58C))
            drawPath(strich { moveTo(-9f, y - 0.6f); quadraticTo(0f, y + 1.6f, 9f, y - 0.6f) }, Color(0xFFC8434A), style = Stroke(2.6f))
        } else {
            val m = Offset(9f, y + 1f)
            for (k in 0 until 9) rotate(k * 40f, m) { ei(Color(0xFFF7C63C), m.x, m.y - 4f, 1.5f, 3f) }
            drawCircle(Color(0xFF7A4A1E), 2.4f, m)
        }
        else -> {
            val m = Offset(if (links) -4f else 4f, y - 1f)
            rotate(if (links) -24f else 20f, m) {
                drawPath(form { moveTo(m.x, m.y + 5f); cubicTo(m.x - 8f, m.y + 2f, m.x - 6f, m.y - 6f, m.x, m.y - 9f); cubicTo(m.x + 6f, m.y - 6f, m.x + 8f, m.y + 2f, m.x, m.y + 5f) }, if (links) Color(0xFFD9A22E) else Color(0xFFC0432F))
                drawLine(Color(0xFF7A3B16), Offset(m.x, m.y - 6f), Offset(m.x, m.y + 7f), 0.8f, StrokeCap.Round)
            }
        }
    }
}

private fun Flaeche.kopfmass() = oben / 74f * 1.02f

private fun DrawScope.igelSeite(m: Offset, g: Float) = bei(m, gross = g) {
    val stachel = Color(0xFF6E5140)
    val haut = Color(0xFFF0D2B0)
    drawPath(form { moveTo(6f, 0f); cubicTo(8f, -13f, 18f, -11f, 25f, -3.6f); cubicTo(24f, 1f, 14f, 1f, 6f, 1f) }, haut)
    for (lage in 0..2) for (i in 0..13) rotate(-104f + i * 156f / 13 + lage * 5f, Offset(-2f, -3f)) {
        drawPath(form { moveTo(-4.4f, -9f); lineTo(-2f, -22f + lage * 3.4f); lineTo(0.4f, -9f) }, if (lage % 2 == 0) stachel else Color(0xFF8B6A54))
    }
    drawPath(form { moveTo(-17f, 1f); cubicTo(-19f, -17f, 10f, -20f, 12f, -3f); quadraticTo(10f, 1f, 6f, 1f) }, stachel)
    drawCircle(DUNKEL, 1.7f, Offset(17f, -5.6f))
    drawCircle(Color.White, 0.6f, Offset(17.5f, -6.2f))
    drawCircle(DUNKEL, 2f, Offset(25f, -4f))
    drawCircle(haut, 2.8f, Offset(9.6f, -9f))
    listOf(-9f, 0f, 9f).forEach { ei(Color(0xFFC99C78), it, 1f, 3f, 1.6f) }
    // Apfel auf dem Rücken
    drawCircle(Color(0xFFD6453F), 5f, Offset(-4f, -22f))
    drawLine(Color(0xFF5B3B2A), Offset(-4f, -26f), Offset(-3f, -29f), 0.9f)
    ei(Color(0xFF7FA66E), -0.6f, -28f, 2.4f, 1.2f)
}

private fun DrawScope.schnecke(m: Offset, g: Float) = bei(m, gross = g) {
    val leib = Color(0xFFE9C79B)
    drawPath(form { moveTo(-16f, 1f); cubicTo(-8f, -4f, 6f, -2f, 9f, -8f); cubicTo(9f, -17f, 18f, -17f, 17f, -9f); cubicTo(16f, 0f, 10f, 1.4f, 4f, 1.4f) }, leib)
    listOf(11f to 9f, 15f to 18.4f).forEach { (von, bis) -> drawLine(leib, Offset(von, -14f), Offset(bis, -20f), 1.2f, StrokeCap.Round); drawCircle(DUNKEL, 1.1f, Offset(bis, -20.4f)) }
    drawCircle(Color(0xFFB8674A), 9.4f, Offset(-3f, -8f))
    drawPath(strich { moveTo(5f, -6f); cubicTo(4f, -17f, -11f, -17f, -10f, -7f); cubicTo(-9f, 0f, 1f, -1f, 0f, -8f); cubicTo(-1f, -12f, -7f, -11f, -5.6f, -7.4f) }, Color(0xFFEBB28F), style = Stroke(1.6f, cap = StrokeCap.Round))
    drawPath(strich { moveTo(12.4f, -7f); quadraticTo(14f, -5.6f, 15.6f, -7.4f) }, DUNKEL, style = Stroke(0.7f, cap = StrokeCap.Round))
    drawCircle(Color(0x66EE7F6B), 1.6f, Offset(11.6f, -9f))
}

private fun DrawScope.pilz(m: Offset, g: Float, farbe: Color) = bei(m, gross = g) {
    drawPath(form { moveTo(-3f, -9f); cubicTo(-2.4f, -4f, -4f, 0f, -4.4f, 1f); lineTo(4.4f, 1f); cubicTo(4f, 0f, 2.4f, -4f, 3f, -9f) }, Color(0xFFFBF0DC))
    drawPath(form { moveTo(-10f, -8f); cubicTo(-10f, -20f, 10f, -20f, 10f, -8f); quadraticTo(0f, -5f, -10f, -8f) }, farbe)
    listOf(Offset(-5f, -11f) to 1.7f, Offset(1f, -14f) to 1.9f, Offset(5.6f, -10.4f) to 1.4f).forEach { (p, r) -> drawCircle(Color.White, r, p) }
}

private fun DrawScope.vogel(m: Offset, g: Float, farbe: Color, spiegeln: Boolean) = bei(m, gross = g, spiegeln = spiegeln) {
    drawPath(form { moveTo(-8f, -6f); lineTo(-17f, -11f); lineTo(-14f, -4f) }, lerp(farbe, Color.Black, 0.2f))
    ei(farbe, 0f, -7f, 9f, 7.6f)
    ei(Color(0xFFFFF0DC), 3f, -5f, 5f, 4.6f)
    drawPath(form { moveTo(-5f, -9f); cubicTo(-9f, -3f, -2f, 0f, 2f, -5f); quadraticTo(0f, -9f, -5f, -9f) }, lerp(farbe, Color.Black, 0.18f))
    drawPath(form { moveTo(8f, -10f); lineTo(13f, -8.4f); lineTo(8f, -6.6f) }, Color(0xFFF0A93A))
    drawCircle(DUNKEL, 1.3f, Offset(4.6f, -10f))
    drawCircle(Color.White, 0.45f, Offset(5f, -10.4f))
    listOf(-1f, 2.6f).forEach { drawLine(Color(0xFFD98A2B), Offset(it, 0f), Offset(it, 3.4f), 0.9f) }
}

internal fun DrawScope.tierwiese(f: Flaeche) {
    val b = f.blatt.width
    val h = f.blatt.height
    val u = f.u
    val o = f.oben
    val monat = f.monat.monthValue
    val winter = monat == 12 || monat <= 2
    val herbst = monat in 9..11
    val himmel = if (winter) Color(0xFFDCE9F2) else if (herbst) Color(0xFFFBE6CC) else if (monat in 6..8) Color(0xFFD8EEF0) else Color(0xFFE3F1DC)
    drawRect(Brush.verticalGradient(listOf(himmel, Color(0xFFFFFAF0)), 0f, h * 0.7f), size = f.blatt)
    val z = Random(monat)
    // Wolken, im Winter Flocken, im Herbst Blätter in der Luft
    listOf(0.28f to 0.26f, 0.7f to 0.2f, 0.98f to 0.3f, 0.01f to 0.24f).forEach { (x, y) ->
        val m = Offset(b * x, o * y)
        val g = o / 74f
        for ((dx, dy, r) in listOf(Triple(-13f, 2f, 7f), Triple(-3f, -3f, 10f), Triple(9f, 0f, 8f), Triple(18f, 4f, 5f))) drawCircle(Color.White.copy(alpha = 0.95f), r * g, m + Offset(dx, dy) * g)
    }
    repeat(18) {
        // Neben der Überschrift, nicht in ihren Buchstaben
        val seite = z.nextFloat() * 0.24f
        val p = Offset(b * if (it % 2 == 0) seite else 1f - seite, o * z.nextFloat() * 0.95f)
        if (winter) drawCircle(Color.White, 1f + z.nextFloat() * 1.6f, p)
        else if (herbst && it < 10) bei(p, z.nextFloat() * 360f, 0.7f) { ei(if (it % 4 < 2) Color(0xFFD9A22E) else Color(0xFFC96B35), 0f, 0f, 5f, 2.6f) }
    }
    val (eins, zwei) = paar(monat)
    val g = f.kopfmass()
    // Die Köpfe schauen ganz über die Tabelle, Schultern und Pfoten stützen sich auf
    bei(f.gucker(true) - Offset(0f, 20f * g), -4f, g) { tier(eins); zubehoer(monat, eins, true) }
    bei(f.gucker(false) - Offset(0f, 20f * g), 4f, g, spiegeln = zwei == Tier.EICHHORN) { tier(zwei); zubehoer(monat, zwei, false) }

    // Wiese
    val gruen = if (winter) Color(0xFFC9DDE8) else if (herbst) Color(0xFFC9B064) else Color(0xFFA9CB84)
    val vorn = if (winter) Color(0xFFF4F9FC) else if (herbst) Color(0xFFB1974A) else Color(0xFF86B266)
    drawPath(form { moveTo(0f, h); lineTo(0f, h - 40f * u); cubicTo(b * 0.2f, h - 58f * u, b * 0.35f, h - 30f * u, b * 0.55f, h - 40f * u); cubicTo(b * 0.75f, h - 52f * u, b * 0.9f, h - 34f * u, b, h - 46f * u); lineTo(b, h) }, gruen)
    drawPath(form { moveTo(0f, h); lineTo(0f, h - 17f * u); cubicTo(b * 0.25f, h - 8f * u, b * 0.4f, h - 24f * u, b * 0.62f, h - 16f * u); cubicTo(b * 0.8f, h - 9f * u, b * 0.9f, h - 22f * u, b, h - 18f * u); lineTo(b, h) }, vorn)
    if (!winter) repeat((b / 9f).toInt()) {
        val x = b * z.nextFloat()
        val fuss = h - z.nextFloat() * 14f * u
        for (k in -1..1) drawLine(lerp(vorn, Color.Black, 0.16f), Offset(x, fuss), Offset(x + k * 2.4f * u, fuss - (6f - k * k * 1.6f) * u), 0.9f * u, StrokeCap.Round)
        if (!herbst && it % 3 == 0) { val m = Offset(x + 5f, fuss - 5f * u); for (k in 0 until 5) rotate(k * 72f, m) { drawCircle(listOf(Color.White, Color(0xFFF7D25C), Color(0xFFF29DB5))[it / 3 % 3], 1.5f * u, m + Offset(0f, -1.8f * u)) }; drawCircle(Color(0xFFE79F2B), 1.1f * u, m) }
    }
    igelSeite(Offset(b * 0.15f, h - 15f * u), 1.12f * u)
    pilz(Offset(b * 0.245f, h - 12f * u), 1f * u, Color(0xFFD6453F))
    pilz(Offset(b * 0.272f, h - 10f * u), 0.66f * u, Color(0xFFD6453F))
    vogel(Offset(b * 0.4f, h - 19f * u), 0.95f * u, Color(0xFF5E9BC4), false)
    vogel(Offset(b * 0.455f, h - 20f * u), 0.8f * u, Color(0xFFE08A5A), true)
    schnecke(Offset(b * 0.64f, h - 13f * u), 1f * u)
    pilz(Offset(b * 0.735f, h - 10f * u), 0.85f * u, Color(0xFFC98A4B))
    // Zwei Mäusekinder sitzen im Gras
    bei(Offset(b * 0.84f, h - 25f * u), -5f, 0.78f * u) { tier(Tier.MAUS) }
    bei(Offset(b * 0.91f, h - 20f * u), 7f, 0.58f * u) { tier(Tier.MAUS) }
    drawPath(form { moveTo(b * 0.78f, h); cubicTo(b * 0.82f, h - 15f * u, b * 0.92f, h - 15f * u, b * 0.98f, h) }, vorn)
}

/** Pfoten auf der Tabellenkante, als hielten sich die Tiere fest. */
internal fun DrawScope.tierPfoten(f: Flaeche, tabelle: Rect) {
    val (eins, zwei) = paar(f.monat.monthValue)
    val g = f.kopfmass()
    listOf(eins to true, zwei to false).forEach { (t, links) ->
        val m = f.gucker(links).copy(y = tabelle.top)
        for (s in listOf(-1f, 1f)) bei(m + Offset(s * 11f * g, 0f), gross = g) {
            ei(lerp(t.pfote, Color.White, 0.12f), 0f, 0.6f, 4.6f, 3.5f)
            listOf(-1.5f, 1.5f).forEach { drawLine(lerp(t.pfote, Color.Black, 0.35f), Offset(it, 1.6f), Offset(it, 3.6f), 0.6f, StrokeCap.Round) }
        }
    }
}
