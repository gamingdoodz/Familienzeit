package de.gamingdoodz.familienzeit.ui.gruss

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// Karten, die es zu jedem Anlass gibt: elegant (Gold auf dunklem Grund), schlicht (Papier) und mit eigenem Foto.
// Bild und Farben richten sich nach dem Anlass, siehe [stil] und [motiv].

/** Eigenes Foto auf der Karte. [lage] 0 bis 1: welcher Teil zu sehen ist, wenn es nicht ganz hineinpasst. */
class Kartenfoto(val bild: ImageBitmap, val lage: Float = 0.5f)

private enum class Regen { SCHNEE, HERZEN, KONFETTI, FUNKELN }

private class Stil(val dunkel: Color, val farbe: Color, val zart: Color, val regen: Regen)

private fun stil(a: Anlass): Stil = when (a) {
    Anlass.WEIHNACHTEN -> Stil(Color(0xFF12402F), Color(0xFFB8323F), Color(0xFFF6DDD6), Regen.SCHNEE)
    Anlass.NEUJAHR -> Stil(Color(0xFF161B3F), Color(0xFF3B4A8C), Color(0xFFE0E4F6), Regen.KONFETTI)
    Anlass.VALENTINSTAG -> Stil(Color(0xFF5E1530), Color(0xFFC23A52), Color(0xFFFADCE0), Regen.HERZEN)
    Anlass.OSTERN -> Stil(Color(0xFF2F4A33), Color(0xFF4F8A4C), Color(0xFFE3F0D2), Regen.FUNKELN)
    Anlass.MUTTERTAG -> Stil(Color(0xFF5A2544), Color(0xFFB84A7A), Color(0xFFF8DEE9), Regen.HERZEN)
    Anlass.VATERTAG -> Stil(Color(0xFF1C3347), Color(0xFF2F6486), Color(0xFFDCE9F0), Regen.FUNKELN)
    Anlass.HALLOWEEN -> Stil(Color(0xFF2A1838), Color(0xFFD0641E), Color(0xFFFBE2C8), Regen.FUNKELN)
    Anlass.ADVENT -> Stil(Color(0xFF43202A), Color(0xFFA23A3A), Color(0xFFF7E0D2), Regen.SCHNEE)
    Anlass.NIKOLAUS -> Stil(Color(0xFF5A1520), Color(0xFFB8323F), Color(0xFFF6DDD6), Regen.SCHNEE)
    Anlass.GEBURTSTAG -> Stil(Color(0xFF1D3F3A), Color(0xFFD9620F), Color(0xFFFCE6D0), Regen.KONFETTI)
    Anlass.DANKE -> Stil(Color(0xFF3A3552), Color(0xFF7A5AA8), Color(0xFFEAE2F6), Regen.HERZEN)
    Anlass.BESSERUNG -> Stil(Color(0xFF1E474C), Color(0xFF2F7F92), Color(0xFFD9EEF1), Regen.FUNKELN)
    Anlass.GLUECK -> Stil(Color(0xFF1F4229), Color(0xFF3F8A4A), Color(0xFFDFF0D8), Regen.FUNKELN)
    Anlass.EINFACH_SO -> Stil(Color(0xFF2F4058), Color(0xFFE08A1E), Color(0xFFFDEBC8), Regen.FUNKELN)
    Anlass.HOCHZEIT -> Stil(Color(0xFF38433A), Color(0xFFA8782E), Color(0xFFF5EAD6), Regen.HERZEN)
    Anlass.BABY -> Stil(Color(0xFF2C3F62), Color(0xFF4F83B0), Color(0xFFDDEAF6), Regen.FUNKELN)
    Anlass.EINSCHULUNG -> Stil(Color(0xFF1F3F5C), Color(0xFF2F78AB), Color(0xFFDCEBF6), Regen.KONFETTI)
    Anlass.URLAUB -> Stil(Color(0xFF134650), Color(0xFF16808F), Color(0xFFD6EFF0), Regen.FUNKELN)
}

/** Linienbild zum Anlass, gut 100 hoch, Mitte bei 0/0. [flaeche] füllt einzelne Teile zart aus. */
private fun DrawScope.motiv(a: Anlass, strich: Brush, flaeche: Color, t: Float, d: Float = 3f) {
    val stift = Stroke(d, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun voll(p: Path) { drawPath(p, flaeche); drawPath(p, strich, style = stift) }
    fun zug(zeichnen: Path.() -> Unit) = drawPath(Path().apply(zeichnen), strich, style = stift)
    fun kreis(x: Float, y: Float, r: Float) = voll(Path().apply { addOval(Rect(Offset(x, y), r)) })
    fun punkt(x: Float, y: Float, r: Float = d) = drawCircle(strich, r, Offset(x, y))
    fun blatt(x: Float, y: Float, l: Float, grad: Float) = rotate(grad, pivot = Offset(x, y)) {
        voll(form { moveTo(x, y); quadraticTo(x + l * 0.5f, y - l * 0.36f, x + l, y); quadraticTo(x + l * 0.5f, y + l * 0.36f, x, y) })
    }
    when (a) {
        Anlass.WEIHNACHTEN -> {
            for ((oben, unten, b) in listOf(Triple(4f, 48f, 42f), Triple(-22f, 18f, 32f), Triple(-46f, -10f, 22f))) voll(form {
                moveTo(0f, oben); quadraticTo(b * 0.4f, unten - 10f, b, unten); quadraticTo(0f, unten + 9f, -b, unten); quadraticTo(-b * 0.4f, unten - 10f, 0f, oben)
            })
            zug { moveTo(-6f, 54f); lineTo(-6f, 64f); lineTo(6f, 64f); lineTo(6f, 54f) }
            drawPath(sternPfad(Offset(0f, -56f), 11f * blinken(t, 0f)), strich)
            for ((x, y) in listOf(-12f to -14f, 12f to 10f, -18f to 16f, 22f to 42f, -4f to 44f, -26f to 46f)) punkt(x, y, 3f)
        }
        Anlass.NEUJAHR -> {
            for (s in listOf(-1f, 1f)) rotate(s * (-13f + welle(t) * 2f), pivot = Offset(s * 24f, 56f)) {
                val x = s * 24f
                voll(form { moveTo(x - 13f, -34f); lineTo(x + 13f, -34f); cubicTo(x + 16f, -4f, x + 12f, 22f, x, 26f); cubicTo(x - 12f, 22f, x - 16f, -4f, x - 13f, -34f) })
                zug { moveTo(x, 26f); lineTo(x, 56f); moveTo(x - 13f, 57f); lineTo(x + 13f, 57f); moveTo(x - 14f, -16f); lineTo(x + 14f, -16f) }
                for (i in 0..3) punkt(x + (i % 2) * 7f - 3f, 14f - ((i / 4f + t) % 1f) * 28f, 1.6f)
            }
            for (i in 0..4) { val w = -2.36f + i * 0.4f; zug { moveTo(cos(w) * 12f, -44f + sin(w) * 12f); lineTo(cos(w) * 24f, -44f + sin(w) * 24f) } }
        }
        Anlass.VALENTINSTAG -> {
            val p = 1f + 0.05f * welle(t, 0.25f, 2)
            voll(herzPfad(Offset(-16f, 2f), 42f * p)); voll(herzPfad(Offset(30f, 24f), 26f / p))
        }
        Anlass.OSTERN -> {
            for (s in listOf(-1f, 1f)) rotate(s * 9f + (if (s > 0) welle(t, 0f, 2) * 6f else 0f), pivot = Offset(s * 13f, -8f)) {
                voll(Path().apply { addOval(Rect(s * 13f - 11f, -66f, s * 13f + 11f, 2f)) }); zug { moveTo(s * 13f, -52f); lineTo(s * 13f, -18f) }
            }
            kreis(0f, 24f, 35f)
            punkt(-13f, 18f, 3.4f); punkt(13f, 18f, 3.4f)
            drawPath(herzPfad(Offset(0f, 29f), 4.5f), strich)
            zug { moveTo(-8f, 40f); quadraticTo(-3f, 44f, 0f, 37f); quadraticTo(3f, 44f, 8f, 40f); for (s in listOf(-1f, 1f)) { moveTo(s * 18f, 31f); lineTo(s * 44f, 27f); moveTo(s * 18f, 36f); lineTo(s * 43f, 41f) } }
        }
        Anlass.MUTTERTAG, Anlass.DANKE -> {
            for ((x, y, g) in listOf(Triple(-28f, -18f, 0.8f), Triple(28f, -18f, 0.8f), Triple(0f, -38f, 1f))) zug { moveTo(0f, 58f); quadraticTo(x * 0.4f, 20f, x, y + 10f * g) }
            blatt(-4f, 38f, 28f, 206f); blatt(4f, 38f, 28f, -26f)
            for ((x, y, g) in listOf(Triple(-28f, -18f, 0.8f), Triple(28f, -18f, 0.8f), Triple(0f, -38f, 1f))) rotate(welle(t, x / 90f) * 7f, pivot = Offset(x, y)) {
                for (i in 0..5) rotate(i * 60f, pivot = Offset(x, y)) { voll(Path().apply { addOval(Rect(x - 7f * g, y - 24f * g, x + 7f * g, y - 6f * g)) }) }
                drawCircle(strich, 5.5f * g, Offset(x, y))
            }
            if (a == Anlass.DANKE) drawPath(herzPfad(Offset(0f, 62f), 9f), strich) else zug { moveTo(0f, 50f); quadraticTo(-22f, 40f, -18f, 58f); quadraticTo(-8f, 62f, 0f, 50f); quadraticTo(22f, 40f, 18f, 58f); quadraticTo(8f, 62f, 0f, 50f) }
        }
        Anlass.VATERTAG -> {
            // Hemdkragen mit Krawatte
            voll(form { moveTo(-46f, -46f); lineTo(-16f, -58f); lineTo(0f, -34f); lineTo(16f, -58f); lineTo(46f, -46f); lineTo(46f, 58f); lineTo(-46f, 58f) })
            zug { moveTo(-16f, -58f); lineTo(-26f, -22f); lineTo(0f, -34f); lineTo(26f, -22f); lineTo(16f, -58f) }
            rotate(welle(t) * 5f, pivot = Offset(0f, -32f)) {
                voll(form { moveTo(-8f, -34f); lineTo(8f, -34f); lineTo(5f, -20f); lineTo(-5f, -20f) })
                voll(form { moveTo(-5f, -20f); lineTo(5f, -20f); lineTo(13f, 28f); lineTo(0f, 44f); lineTo(-13f, 28f) })
                zug { moveTo(-8f, 4f); lineTo(6f, -8f); moveTo(-11f, 20f); lineTo(9f, 3f); moveTo(-8f, 34f); lineTo(12f, 17f) }
            }
        }
        Anlass.HALLOWEEN -> {
            zug { moveTo(0f, -32f); quadraticTo(0f, -52f, 14f, -54f) }
            for (b in listOf(48f, 28f)) voll(Path().apply { addOval(Rect(-b, -32f, b, 46f)) })
            for (s in listOf(-1f, 1f)) drawPath(form { moveTo(s * 10f, 2f); lineTo(s * 28f, 2f); lineTo(s * 19f, -14f) }, strich)
            drawPath(form { moveTo(-28f, 16f); lineTo(-14f, 21f); lineTo(-8f, 15f); lineTo(0f, 22f); lineTo(8f, 15f); lineTo(14f, 21f); lineTo(28f, 16f); quadraticTo(0f, 42f + welle(t, 0f, 2) * 2f, -28f, 16f) }, strich)
            rotate(-30f, pivot = Offset(14f, -44f)) { voll(form { moveTo(14f, -44f); quadraticTo(26f, -58f, 40f, -44f); quadraticTo(26f, -34f, 14f, -44f) }) }
        }
        Anlass.ADVENT -> {
            for ((i, p) in listOf(-26f to 44f, 26f to 44f, 0f to 62f).withIndex()) {
                val (x, h) = p
                voll(form { moveTo(x - 10f, 38f); lineTo(x - 10f, 38f - h); lineTo(x + 10f, 38f - h); lineTo(x + 10f, 38f) })
                translate(x, 34f - h) { scale(1f + 0.06f * welle(t, i * 0.3f, 3), 1f + 0.1f * welle(t, i * 0.3f, 2), pivot = Offset.Zero) { voll(form { moveTo(0f, 0f); cubicTo(-13f, -8f, -5f, -20f, 0f, -30f); cubicTo(5f, -20f, 13f, -8f, 0f, 0f) }) } }
            }
            for (i in 0..5) { blatt(-50f + i * 20f, 46f, 22f, if (i % 2 == 0) -28f else 28f) }
            for (x in listOf(-34f, 0f, 34f)) kreis(x, 46f, 5f)
        }
        Anlass.NIKOLAUS -> {
            voll(form { moveTo(-24f, -34f); lineTo(16f, -34f); lineTo(17f, 14f); cubicTo(18f, 26f, 52f, 20f, 54f, 42f); quadraticTo(54f, 54f, 46f, 54f); lineTo(-16f, 54f); quadraticTo(-26f, 54f, -25f, 44f) })
            voll(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(-31f, -48f, 23f, -30f), CornerRadius(9f))) })
            zug { moveTo(-8f, -48f); lineTo(-8f, -62f); quadraticTo(-8f, -74f, -19f, -72f); quadraticTo(-26f, -70f, -24f, -62f) }
            drawPath(sternPfad(Offset(10f, -58f), 10f * blinken(t, 0.2f)), strich); drawPath(sternPfad(Offset(-4f, 12f), 11f), strich, style = stift)
        }
        Anlass.GEBURTSTAG -> {
            voll(form { moveTo(-48f, 54f); lineTo(-48f, 18f); lineTo(48f, 18f); lineTo(48f, 54f) })
            voll(form { moveTo(-32f, 18f); lineTo(-32f, -14f); lineTo(32f, -14f); lineTo(32f, 18f) })
            zug { moveTo(-48f, 30f); for (i in 0..5) { val x = -48f + i * 16f; quadraticTo(x + 8f, 44f, x + 16f, 30f) }; moveTo(-32f, -4f); for (i in 0..3) { val x = -32f + i * 16f; quadraticTo(x + 8f, 8f, x + 16f, -4f) }; moveTo(-58f, 57f); lineTo(58f, 57f) }
            for ((i, x) in listOf(-18f, 0f, 18f).withIndex()) {
                zug { moveTo(x, -14f); lineTo(x, -36f) }
                translate(x, -40f) { scale(1f, 1f + 0.14f * welle(t, i * 0.3f, 3), pivot = Offset.Zero) { voll(form { moveTo(0f, 0f); cubicTo(-9f, -5f, -3f, -13f, 0f, -20f); cubicTo(3f, -13f, 9f, -5f, 0f, 0f) }) } }
            }
        }
        Anlass.BESSERUNG -> {
            voll(form { moveTo(-40f, -8f); lineTo(30f, -8f); cubicTo(30f, 34f, 18f, 46f, -5f, 46f); cubicTo(-28f, 46f, -40f, 34f, -40f, -8f) })
            zug { moveTo(29f, 2f); cubicTo(56f, -4f, 54f, 28f, 24f, 26f); moveTo(-48f, 56f); quadraticTo(-5f, 64f, 38f, 56f) }
            drawPath(herzPfad(Offset(-5f, 18f), 10f), strich)
            for (i in 0..2) { val x = -25f + i * 20f; val w = welle(t, i * 0.3f) * 5f; zug { moveTo(x, -20f); cubicTo(x - 9f + w, -32f, x + 9f + w, -42f, x + w, -56f) } }
        }
        Anlass.GLUECK -> {
            zug { moveTo(0f, 0f); quadraticTo(4f, 40f, 24f, 60f) }
            rotate(welle(t) * 5f, pivot = Offset.Zero) { for (i in 0..3) rotate(45f + i * 90f, pivot = Offset.Zero) { voll(herzPfad(Offset(0f, -29f), 27f)); zug { moveTo(0f, -8f); lineTo(0f, -34f) } } }
        }
        Anlass.EINFACH_SO -> {
            rotate(t * 30f, pivot = Offset.Zero) { for (i in 0..11) rotate(i * 30f, pivot = Offset.Zero) { zug { moveTo(0f, -40f); lineTo(0f, if (i % 2 == 0) -58f else -50f) } } }
            kreis(0f, 0f, 30f)
            punkt(-10f, -5f, 3f); punkt(10f, -5f, 3f); zug { moveTo(-12f, 7f); quadraticTo(0f, 19f, 12f, 7f) }
        }
        Anlass.HOCHZEIT -> {
            for (s in listOf(-1f, 1f)) for (i in 0..4) { val w = PI.toFloat() * (0.5f + s * (0.12f + i * 0.17f)); blatt(cos(w) * 58f, sin(w) * 58f, 21f, w * 180f / PI.toFloat() + s * 72f + welle(t, i * 0.1f) * 3f) }
            zug { addOval(Rect(Offset(-15f, 6f), 26f)); addOval(Rect(Offset(15f, 6f), 26f)) }
            voll(form { moveTo(15f, -20f); lineTo(4f, -32f); lineTo(9f, -40f); lineTo(21f, -40f); lineTo(26f, -32f) }); funkeln(Offset(31f, -46f), 9f * blinken(t, 0f), flaeche.copy(alpha = 1f))
        }
        Anlass.BABY -> {
            rotate(welle(t) * 4f, pivot = Offset(0f, 40f)) {
                voll(form { moveTo(-46f, -4f); lineTo(46f, -4f); cubicTo(46f, 28f, 26f, 38f, 0f, 38f); cubicTo(-26f, 38f, -46f, 28f, -46f, -4f) })
                voll(form { moveTo(2f, -4f); lineTo(-46f, -4f); cubicTo(-46f, -34f, -24f, -52f, 2f, -52f) })
                zug { moveTo(2f, -4f); quadraticTo(-10f, -30f, 2f, -52f); moveTo(2f, -4f); quadraticTo(-30f, -18f, -30f, -40f); moveTo(46f, -4f); quadraticTo(52f, -22f, 64f, -22f) }
                drawPath(herzPfad(Offset(0f, 16f), 9f), strich)
            }
            kreis(-24f, 50f, 9f); kreis(24f, 50f, 9f)
        }
        Anlass.EINSCHULUNG -> {
            for ((x, y, v) in listOf(Triple(-12f, -52f, 0f), Triple(14f, -56f, 0.4f))) drawPath(sternPfad(Offset(x, y + welle(t, v) * 3f), 11f), strich, style = stift)
            voll(form { moveTo(-34f, -34f); lineTo(34f, -34f); lineTo(4f, 58f); quadraticTo(0f, 64f, -4f, 58f) })
            for (i in 0..5) kreis(-34f + i * 13.6f, -36f, 7.5f)
            zug { moveTo(-24f, -6f); lineTo(22f, -18f); moveTo(-17f, 16f); lineTo(16f, 6f); moveTo(-10f, 37f); lineTo(10f, 30f) }
        }
        Anlass.URLAUB -> {
            kreis(28f, -32f, 15f)
            zug { moveTo(-14f, 44f); cubicTo(-10f, 14f, -8f, -8f, -20f, -30f); moveTo(-6f, 44f); cubicTo(-2f, 12f, -4f, -10f, -20f, -30f) }
            for (g in listOf(-150f, -100f, -46f, 4f, 164f)) blatt(-20f, -30f, 36f, g + welle(t, g / 400f) * 4f)
            voll(form { moveTo(-44f, 46f); quadraticTo(-8f, 26f, 30f, 46f) })
            for (j in 0..1) zug { for (i in 0..3) { val x = -52f + i * 26f + j * 8f + welle(t, j * 0.3f) * 4f; moveTo(x, 54f + j * 9f); quadraticTo(x + 6f, 49f + j * 9f, x + 12f, 54f + j * 9f); quadraticTo(x + 18f, 59f + j * 9f, x + 24f, 54f + j * 9f) } }
        }
    }
}

private fun DrawScope.regen(s: Stil, t: Float, n: Int, ab: Float, seed: Int, farben: List<Color>) = when (s.regen) {
    Regen.SCHNEE -> schnee(t, n, seed, farben[0], ruhe = ab..495f)
    Regen.HERZEN -> herzen(t, n, seed, ab, farben)
    Regen.KONFETTI -> konfettiRegen(t, n * 2, seed, ab, farben)
    Regen.FUNKELN -> treiben(t, n, seed, ab, steigend = true) { m, g, i, a -> funkeln(m, 8f * g * blinken(t, i * 0.2f), farben[i % farben.size].copy(alpha = a)) }
}

/** Elegant: Goldlinien auf dunklem Grund, ein Lichtschein wandert darüber. */
internal fun DrawScope.gold(t: Float, a: Anlass): Feld {
    val s = stil(a)
    drawRect(Brush.radialGradient(listOf(s.dunkel.heller(0.12f), s.dunkel, s.dunkel.dunkler(0.35f)), center = Offset(200f, 150f), radius = 400f), size = Size(W, H))
    val hell = Color(0xFFFFF0BE)
    val gold = Color(0xFFE6BE68)
    val tief = Color(0xFFB98A3A)
    regen(s, t, 14, 256f, 210 + a.ordinal, listOf(gold.copy(alpha = 0.55f), hell.copy(alpha = 0.6f)))
    // Der Schein läuft schräg von links oben nach rechts unten, außerhalb der Karte beginnt er neu
    val x = -260f + ((t + 0.42f) % 1f) * 1100f
    fun strich(dx: Float = 0f, dy: Float = 0f) = Brush.linearGradient(0f to tief, 0.3f to gold, 0.5f to hell, 0.7f to gold, 1f to tief, start = Offset(x - 150f - dx, -dy), end = Offset(x + 150f - dx, 200f - dy))
    val rahmen = strich()
    drawRoundRect(rahmen, Offset(14f, 14f), Size(W - 28f, H - 28f), CornerRadius(4f), style = Stroke(2.2f))
    drawRoundRect(rahmen, Offset(21f, 21f), Size(W - 42f, H - 42f), CornerRadius(3f), style = Stroke(0.9f))
    // Ecken mit kleinen Bögen
    for (cx in listOf(21f, W - 21f)) for (cy in listOf(21f, H - 21f)) {
        val rx = if (cx < 200f) 1f else -1f
        val ry = if (cy < 200f) 1f else -1f
        drawPath(Path().apply { moveTo(cx, cy + ry * 34f); quadraticTo(cx + rx * 30f, cy + ry * 30f, cx + rx * 34f, cy) }, rahmen, style = Stroke(1.5f))
        drawCircle(rahmen, 2.6f, Offset(cx + rx * 12f, cy + ry * 12f))
    }
    schein(Offset(200f, 146f), 130f, gold.copy(alpha = 0.16f))
    translate(200f, 146f) { scale(1.32f, 1.32f, pivot = Offset.Zero) { motiv(a, Brush.linearGradient(0f to tief, 0.3f to gold, 0.5f to hell, 0.7f to gold, 1f to tief, start = Offset((x - 350f) / 1.32f, -110f), end = Offset((x - 50f) / 1.32f, 42f)), gold.copy(alpha = 0.13f), t, 2.3f) } }
    return Feld(Farben(gold, hell, Color(0xFFF1E9DA), gold), 250f, 470f, 326f)
}

/** Schlicht: Papier, ein zarter Farbfleck und ein Linienbild, viel Ruhe. */
internal fun DrawScope.schlicht(t: Float, a: Anlass): Feld {
    val s = stil(a)
    drawRect(Color(0xFFFFFDF9), size = Size(W, H))
    val r = Random(9)
    repeat(140) { drawCircle(Color(0xFF8A7A66).copy(alpha = 0.05f + r.nextFloat() * 0.05f), 0.6f + r.nextFloat() * 0.8f, Offset(r.nextFloat() * W, r.nextFloat() * H)) }
    // Farbfleck wie mit Wasserfarbe, atmet ganz leicht
    for (lage in 0..2) drawPath(form {
        for (i in 0..36) {
            val w = i * KREIS / 36f
            val rad = (96f - lage * 13f) * (1f + 0.06f * sin(w * 3f + lage * 1.4f + a.ordinal) + 0.035f * sin(w * 5f + lage + KREIS * t))
            val p = Offset(200f + cos(w) * rad * 1.12f, 142f + sin(w) * rad)
            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
    }, s.zart.copy(alpha = 0.55f))
    translate(200f, 142f) { scale(1.16f, 1.16f, pivot = Offset.Zero) { motiv(a, Brush.verticalGradient(listOf(s.farbe, s.farbe.dunkler(0.12f)), -60f, 60f), Color.White.copy(alpha = 0.55f), t, 2.8f) } }
    for ((i, p) in listOf(Offset(66f, 78f), Offset(334f, 92f), Offset(82f, 212f), Offset(326f, 206f)).withIndex()) funkeln(p, (9f - i % 2 * 3f) * blinken(t, i * 0.27f), s.farbe.copy(alpha = 0.55f))
    drawLine(s.farbe.copy(alpha = 0.5f), Offset(176f, 476f), Offset(224f, 476f), 2f, StrokeCap.Round)
    return Feld(Farben(s.farbe, s.farbe, Color(0xFF45413C), s.farbe), 252f, 466f)
}

/** Foto formatfüllend in [r], bei Überstand entscheidet die Lage. */
private fun DrawScope.foto(f: Kartenfoto?, r: Rect) {
    if (f == null) return drawRect(Color(0xFFE6E0D8), r.topLeft, r.size)
    val b = f.bild
    val m = min(b.width / r.width, b.height / r.height)
    val w = (r.width * m).roundToInt().coerceIn(1, b.width)
    val h = (r.height * m).roundToInt().coerceIn(1, b.height)
    val lage = f.lage.coerceIn(0f, 1f)
    // Gezeichnet wird in ganzen Punkten des großen Bilds, sonst bliebe am Rand ein Spalt
    scale(0.1f, 0.1f, pivot = Offset.Zero) {
        drawImage(
            b, IntOffset(((b.width - w) * lage).roundToInt(), ((b.height - h) * lage).roundToInt()), IntSize(w, h),
            IntOffset((r.left * 10).roundToInt(), (r.top * 10).roundToInt()), IntSize((r.width * 10).roundToInt(), (r.height * 10).roundToInt()),
            filterQuality = FilterQuality.Medium,
        )
    }
}

/** Seitenverhältnis des Ausschnitts, für den Regler im Bildschirm. */
internal fun fotoFormat(d: Design): Float = if (d == Design.FOTO_GROSS) W / H else 296f / 212f

/** Foto wie ein Abzug auf farbigem Papier, angeklebt, mit kleinem Bild zum Anlass. */
internal fun DrawScope.fotoAbzug(t: Float, a: Anlass, f: Kartenfoto?): Feld {
    val s = stil(a)
    drawRect(Brush.verticalGradient(listOf(s.zart, Color(0xFFFFFBF5))), size = Size(W, H))
    val bunt = when (s.regen) {
        Regen.SCHNEE -> listOf(Color.White)
        Regen.KONFETTI -> Bunt
        else -> listOf(s.farbe.copy(alpha = 0.8f), s.farbe.heller(0.4f))
    }
    regen(s, t, 18, 268f, 310 + a.ordinal, bunt)
    // Das Foto selbst bleibt ruhig: bewegt würde es im GIF flimmern und die Datei sehr groß machen
    rotate(-1.6f, pivot = Offset(200f, 20f)) {
        drawRoundRect(Color(0x22000000), Offset(42f, 28f), Size(320f, 238f), CornerRadius(5f))
        drawRoundRect(Color.White, Offset(40f, 22f), Size(320f, 238f), CornerRadius(4f))
        foto(f, Rect(52f, 34f, 348f, 246f))
        rotate(-3f, pivot = Offset(200f, 22f)) { drawRect(s.farbe.copy(alpha = 0.5f), Offset(156f, 11f), Size(88f, 22f)); for (i in 0..7) drawLine(Color.White.copy(alpha = 0.35f), Offset(160f + i * 11f, 11f), Offset(154f + i * 11f, 33f), 3f) }
    }
    drawCircle(Color.White, 37f, Offset(338f, 238f)); drawCircle(s.farbe.copy(alpha = 0.35f), 34f, Offset(338f, 238f), style = Stroke(1.6f))
    translate(338f, 238f) { scale(0.42f, 0.42f, pivot = Offset.Zero) { motiv(a, Brush.verticalGradient(listOf(s.farbe, s.farbe), -60f, 60f), s.zart, t, 4.6f) } }
    return Feld(Farben(s.farbe, s.farbe, Color(0xFF45413C), s.farbe), 274f, 492f)
}

/** Foto über die ganze Karte, unten dunkel, damit die Schrift gut zu lesen ist. */
internal fun DrawScope.fotoGross(t: Float, a: Anlass, f: Kartenfoto?): Feld {
    val s = stil(a)
    foto(f, Rect(0f, 0f, W, H))
    val d = s.dunkel.dunkler(0.4f)
    drawRect(Brush.verticalGradient(0f to d.copy(alpha = 0f), 0.4f to d.copy(alpha = 0.62f), 1f to d.copy(alpha = 0.92f), startY = 214f, endY = H), Offset(0f, 214f), Size(W, H - 214f))
    clipPath(Path().apply { addRect(Rect(0f, 0f, W, H)) }) {
        regen(s, t, 20, 268f, 410 + a.ordinal, if (s.regen == Regen.KONFETTI) listOf(Gelb, Rosa, Color.White, Orange) else if (s.regen == Regen.HERZEN) listOf(Color(0xFFFF9DB0), Color.White) else listOf(Color.White, Color(0xFFFFE9B0)))
    }
    return Feld(Farben(Color(0xFFFFE3A0), Color.White, Color(0xFFF7F3EC), Color(0xFFFFE3A0)), 278f, 488f)
}
