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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.ui.theme.Pacifico
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// Karten für Weihnachten, Silvester, Ostern und alle anderen Anlässe. Wie bei den Geburtstagskarten wird im Raster
// 400 x 500 gezeichnet. Jede Bewegung hängt nur an t (0 bis 1) und ist bei 0 und 1 gleich, damit das GIF nahtlos läuft.

/** Wo der Text steht und welche Farben er hat. */
internal class Feld(val farben: Farben, val oben: Float, val unten: Float, /** So breit darf der Titel höchstens werden. */ val breite: Float = 356f)

internal const val KREIS = 2f * PI.toFloat()

/** Schwingung zwischen -1 und 1, [n] mal pro Durchlauf. */
internal fun welle(t: Float, versatz: Float = 0f, n: Int = 1): Float = sin(KREIS * (n * t + versatz))

/** Größe eines Funkelns zwischen 0,5 und 1. */
internal fun blinken(t: Float, versatz: Float): Float = 0.75f + 0.25f * welle(t, versatz + 0.25f, 2)

internal fun DrawScope.festbild(k: Karte, t: Float): Feld = when (k.design) {
    Design.WINTERDORF -> winterdorf(t)
    Design.BAUM -> weihnachtsbaum(t)
    Design.SCHNEEMANN -> schneemann(t)
    Design.KUGELN -> kugeln(t)
    Design.KERZEN -> adventskranz(t)
    Design.STIEFEL -> stiefel(t)
    Design.FEUERWERK -> feuerwerk(t)
    Design.SEKT -> sekt(t)
    Design.HERZEN -> herzen(t)
    Design.OSTEREIER -> ostereier(t)
    Design.OSTERHASE -> osterhase(t)
    Design.STRAUSS -> tulpen(t)
    Design.BERGE -> berge(t)
    Design.RINGE -> ringe(t)
    Design.WIEGE -> wiege(t)
    Design.SCHULTUETE -> schultuete(t)
    Design.KUERBIS -> kuerbisse(t)
    Design.TEE -> teetasse(t)
    Design.KLEEBLATT -> kleeblatt(t)
    Design.STRAND -> strand(t)
    Design.RENTIER -> rentier(t)
    Design.PINGUINE -> pinguine(t)
    Design.PLAETZCHEN -> plaetzchen(t)
    Design.NIKOLAUSMANN -> nikolaus(t)
    Design.SCHWEIN -> glueckschwein(t)
    Design.UHR -> mitternacht(t)
    Design.KATER -> partykater(t)
    Design.DINO -> dino(t, schule = k.anlass == Anlass.EINSCHULUNG)
    Design.RAKETE -> weltraum(t)
    Design.BAER -> baer(t, k.anlass)
    Design.VOEGEL -> voegel(t)
    Design.HUHN -> huhn(t)
    Design.KUEKEN -> kueken(t)
    Design.GRILL -> grill(t)
    Design.FAULTIER -> faultier(t)
    Design.REGENBOGEN -> regenbogen(t)
    Design.WAL -> wal(t)
    Design.BALLONFAHRT -> ballonfahrt(t)
    Design.STORCH -> storch(t)
    Design.EULE -> eule(t)
    Design.FLAMINGO -> flamingo(t)
    Design.GESPENSTER -> gespenster(t)
    Design.MONDKATZE -> mondkatze(t)
    Design.SCHATZ -> schatzkarte(t)
    Design.FUSSBALL -> fussball(t)
    Design.EINHORN -> einhorn(t)
    Design.SCHLOSS -> schloss(t)
    Design.MEER -> unterwasser(t)
    Design.FEUERWEHR -> feuerwehr(t)
    Design.LICHTER -> gartenlichter(t)
    Design.DISCO -> tanzflaeche(t)
    Design.KREIDE -> kreidetafel(t)
    Design.TICKET -> eintrittskarte(t)
    Design.FORMEN -> bunteFormen(t)
    Design.BLAETTER -> grueneZweige(t)
    Design.TAUBE -> taube(t)
    Design.KUCHEN -> kaffeetafel(t)
    Design.GEDECK -> gedeckterTisch(t)
    Design.HAUS -> neuesZuhause(t)
    Design.SPIELE -> wuerfelUndKarten(t)
    Design.KINO -> kino(t)
    Design.ZELT -> zelten(t)
    Design.GOLD -> gold(t, k.anlass)
    Design.SCHLICHT -> schlicht(t, k.anlass)
    Design.FOTO -> fotoAbzug(t, k.anlass, k.foto)
    Design.FOTO_GROSS -> fotoGross(t, k.anlass, k.foto)
    else -> sonne(t)
}

// ---------------- Texte ----------------

/** Überschrift in Schreibschrift, darunter Name, Text und Absender, alles mittig im Feld. Langes wird kleiner. */
internal fun DrawScope.festTexte(k: Karte, messer: TextMeasurer, feld: Feld) {
    val f = feld.farben
    val ueberschrift = if (k.anlass == Anlass.GEBURTSTAG) k.ueberschrift.replace(" zum ", "\nzum ") else k.ueberschrift
    // Zeilen der Überschrift einzeln, damit ihr Abstand auf jedem Gerät gleich eng ist (die Schrift selbst lässt viel Luft)
    fun kopf(groesse: Float) = ueberschrift.split("\n").map {
        messer.measure(AnnotatedString(it), style = TextStyle(fontFamily = Pacifico, fontSize = groesse.sp, color = f.name), softWrap = false, density = EINS)
    }
    val hoehe = feld.unten - feld.oben
    var gross = 66f
    var text = 19f
    var kopf: List<TextLayoutResult>
    var kopfHoehe: Float
    // Unterlängen (g, p, y …) brauchen zur nächsten Zeile mehr Luft
    val abstand = if (ueberschrift.substringBefore("\n").any { it in "gjpqyß" }) 1.28f else 1.14f
    var name: TextLayoutResult?
    var zeilen: TextLayoutResult?
    var von: TextLayoutResult?
    var gesamt: Float
    while (true) {
        kopf = kopf(gross)
        kopfHoehe = gross * (1.36f + (kopf.size - 1) * abstand)
        val breit = kopf.maxOf { it.size.width }
        name = if (k.name.isBlank()) null else messer.zeile("Für ${k.name}", text + 4f, FontWeight.ExtraBold, f.ueberschrift, 350f)
        zeilen = if (k.text.isBlank()) null else messer.zeile(k.text, text, FontWeight.Bold, f.text, 330f, zeilen = 8, hoehe = text * 1.3f, umbruch = LineBreak.Heading)
        von = if (k.von.isBlank()) null else messer.zeile(k.von, text, FontWeight.ExtraBold, f.von, 300f)
        gesamt = kopfHoehe + (name?.let { it.size.height + 4f } ?: 0f) + (zeilen?.let { it.size.height + 4f } ?: 0f) + (von?.let { it.size.height + 6f } ?: 0f)
        val passt = breit <= 356 && gesamt <= hoehe && zeilen?.hasVisualOverflow != true
        if (passt || (gross <= 26f && text <= 11f)) break
        if (gross > 26f) gross -= 2f
        if (gesamt > hoehe && gross < 50f && text > 11f) text -= 1f
    }
    var y = feld.oben + ((hoehe - gesamt) / 2f).coerceAtLeast(0f)
    kopf.forEachIndexed { i, zeile ->
        val grundlinie = y + gross * (0.98f + i * abstand)
        drawText(zeile, topLeft = Offset((W - zeile.size.width) / 2f, grundlinie - zeile.firstBaseline))
    }
    y += kopfHoehe + 4f
    name?.let {
        drawText(it, topLeft = Offset(25f, y))
        y += it.size.height + 4f
    }
    zeilen?.let {
        drawText(it, topLeft = Offset(35f, y))
        y += it.size.height + 6f
    }
    von?.let { drawText(it, topLeft = Offset(50f, y)) }
}

// ---------------- Bausteine ----------------

internal fun form(schreiben: Path.() -> Unit) = Path().apply(schreiben).also { it.close() }

internal fun DrawScope.himmel(farben: List<Color>) = drawRect(Brush.verticalGradient(farben, startY = 0f, endY = H), size = Size(W, H))

internal fun DrawScope.schein(m: Offset, r: Float, farbe: Color) =
    drawCircle(Brush.radialGradient(listOf(farbe, farbe.copy(alpha = 0f)), center = m, radius = r), r, m)

/** Weicher Boden: Welle von links nach rechts, bis zum unteren Rand gefüllt. */
internal fun DrawScope.huegel(links: Float, mitte: Float, rechts: Float, farbe: Color) = drawPath(form {
    moveTo(-5f, links)
    cubicTo(W * 0.25f, links, W * 0.3f, mitte, W * 0.5f, mitte)
    cubicTo(W * 0.72f, mitte, W * 0.75f, rechts, W + 5f, rechts)
    lineTo(W + 5f, H + 5f)
    lineTo(-5f, H + 5f)
}, farbe)

internal fun DrawScope.sternenhimmel(t: Float, n: Int, bis: Float, seed: Int, deckung: Float = 1f) {
    val r = Random(seed)
    repeat(n) {
        val p = Offset(r.nextFloat() * W, r.nextFloat() * bis)
        val a = (0.3f + r.nextFloat() * 0.6f) * (0.6f + 0.4f * welle(t, r.nextFloat(), 1 + it % 2))
        drawCircle(Color.White.copy(alpha = a * deckung), 0.6f + r.nextFloat() * 1.3f, p)
    }
}

/**
 * Ruhiger, nahtloser Schneefall: Jede Flocke hat Doppelgänger in gleichem Abstand über und unter sich,
 * pro Durchlauf rückt sie nur um einen Abstand weiter. In [ruhe] steht Text, dort ist der Schnee ganz blass.
 */
internal fun DrawScope.schnee(t: Float, n: Int, seed: Int, farbe: Color = Color.White, ruhe: ClosedFloatingPointRange<Float>? = null) {
    val r = Random(seed)
    repeat(n) {
        val gross = it % 3 == 0
        val abstand = (H + 24f) / (if (gross) 3 else 5)
        val x = r.nextFloat() * W
        val start = r.nextFloat() * abstand
        val versatz = r.nextFloat()
        val radius = if (gross) 2.6f + r.nextFloat() * 1.6f else 1.1f + r.nextFloat() * 1.1f
        var y = start + t * abstand - 12f
        while (y < H + 12f) {
            val m = Offset(x + welle(t, versatz) * 7f, y)
            val imText = if (ruhe == null) 0f else {
                val rand = minOf(y - ruhe.start, ruhe.endInclusive - y, m.x - 20f, 380f - m.x)
                (rand / 24f + 0.5f).coerceIn(0f, 1f)
            }
            drawCircle(farbe.copy(alpha = (if (gross) 0.9f else 0.65f) * (1f - 0.8f * imText)), radius, m)
            y += abstand
        }
    }
}

internal fun DrawScope.flamme(fuss: Offset, h: Float, t: Float, versatz: Float) {
    val hoch = h * (1f + 0.1f * welle(t, versatz, 3) + 0.05f * welle(t, versatz * 1.7f, 5))
    val zug = welle(t, versatz * 1.3f, 2) * h * 0.09f
    schein(Offset(fuss.x, fuss.y - h * 0.5f), h * (0.95f + 0.08f * welle(t, versatz, 2)), Color(0x66FFD27A))
    fun zunge(hh: Float, b: Float, farbe: Color) = drawPath(form {
        moveTo(fuss.x + zug, fuss.y - hh)
        cubicTo(fuss.x + b * 0.4f, fuss.y - hh * 0.6f, fuss.x + b, fuss.y - hh * 0.4f, fuss.x + b * 0.7f, fuss.y - hh * 0.15f)
        quadraticTo(fuss.x, fuss.y + hh * 0.08f, fuss.x - b * 0.7f, fuss.y - hh * 0.15f)
        cubicTo(fuss.x - b, fuss.y - hh * 0.4f, fuss.x - b * 0.4f, fuss.y - hh * 0.6f, fuss.x + zug, fuss.y - hh)
    }, farbe)
    zunge(hoch, h * 0.28f, Color(0xFFFFA52E))
    zunge(hoch * 0.55f, h * 0.16f, Color(0xFFFFF1B8))
}

/** Tanne mit geschwungenen Ästen, auf Wunsch mit Schnee. */
internal fun DrawScope.tanne(x: Float, fuss: Float, h: Float, farbe: Color, mitSchnee: Boolean = true) {
    val b = h * 0.32f
    drawRect(Color(0xFF6B4A34), Offset(x - h * 0.035f, fuss - h * 0.1f), Size(h * 0.07f, h * 0.1f))
    for (i in 0..2) {
        val unten = fuss - h * (0.08f + i * 0.25f)
        val oben = unten - h * (0.46f - i * 0.03f)
        val halb = b * (1f - i * 0.25f)
        drawPath(form {
            moveTo(x, oben)
            quadraticTo(x + halb * 0.35f, unten - h * 0.14f, x + halb, unten)
            quadraticTo(x + halb * 0.5f, unten + h * 0.035f, x, unten + h * 0.02f)
            quadraticTo(x - halb * 0.5f, unten + h * 0.035f, x - halb, unten)
            quadraticTo(x - halb * 0.35f, unten - h * 0.14f, x, oben)
        }, farbe.heller(i * 0.06f))
        if (mitSchnee) drawPath(form {
            moveTo(x, oben)
            quadraticTo(x + halb * 0.3f, unten - h * 0.17f, x + halb * 0.62f, unten - h * 0.075f)
            quadraticTo(x + halb * 0.3f, unten - h * 0.12f, x + halb * 0.12f, unten - h * 0.1f)
            quadraticTo(x - halb * 0.1f, unten - h * 0.16f, x - halb * 0.42f, unten - h * 0.11f)
            quadraticTo(x - halb * 0.2f, unten - h * 0.2f, x, oben)
        }, Color.White.copy(alpha = 0.92f))
    }
}

private fun DrawScope.haus(x: Float, fuss: Float, b: Float, h: Float, wand: Color, dach: Color, t: Float, nr: Int) {
    drawRect(wand, Offset(x, fuss - h), Size(b, h))
    // Schornstein mit Rauch
    val sx = x + b * 0.72f
    for (i in 0..3) {
        val p = (i + t) / 4f
        drawCircle(Color.White.copy(alpha = 0.32f * (1f - p)), 3f + p * 7f, Offset(sx + b * 0.06f + welle(p, 0.1f * nr) * 5f, fuss - h - b * 0.5f - p * 40f))
    }
    drawRect(dach.dunkler(0.2f), Offset(sx, fuss - h - b * 0.48f), Size(b * 0.13f, b * 0.35f))
    // Dach mit Schneedecke
    val first = Offset(x + b / 2f, fuss - h - b * 0.52f)
    drawPath(form { moveTo(x - 6f, fuss - h + 2f); lineTo(first.x, first.y); lineTo(x + b + 6f, fuss - h + 2f) }, dach)
    drawPath(Path().apply { moveTo(x - 6f, fuss - h); lineTo(first.x, first.y); lineTo(x + b + 6f, fuss - h) }, Color.White, style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // Fenster mit warmem Licht
    val licht = Color(0xFFFFD36B)
    val g = b * 0.2f
    listOf(x + b * 0.16f, x + b * 0.64f).forEachIndexed { i, fx ->
        val hell = 0.88f + 0.12f * welle(t, nr * 0.23f + i * 0.4f)
        schein(Offset(fx + g / 2f, fuss - h * 0.62f + g / 2f), g * 1.6f, licht.copy(alpha = 0.35f * hell))
        drawRoundRect(licht.copy(alpha = hell), Offset(fx, fuss - h * 0.62f), Size(g, g * 1.15f), CornerRadius(1.5f))
        drawLine(wand, Offset(fx + g / 2f, fuss - h * 0.62f), Offset(fx + g / 2f, fuss - h * 0.62f + g * 1.15f), 1.4f)
        drawLine(wand, Offset(fx, fuss - h * 0.62f + g * 0.55f), Offset(fx + g, fuss - h * 0.62f + g * 0.55f), 1.4f)
    }
    drawRoundRect(dach.dunkler(0.15f), Offset(x + b * 0.41f, fuss - h * 0.45f), Size(b * 0.18f, h * 0.45f), CornerRadius(3f))
}

/** Schlitten mit drei Rentieren als Schattenbild, Kufe bei [m]. */
private fun DrawScope.schlitten(m: Offset, farbe: Color, t: Float) {
    translate(m.x, m.y) {
        fun rentier(x: Float, y: Float, nr: Int) {
            drawOval(farbe, Offset(x - 8f, y - 4f), Size(16f, 7f))
            drawPath(form { moveTo(x + 5f, y - 2f); lineTo(x + 10f, y - 10f); lineTo(x + 13f, y - 8f); lineTo(x + 8f, y + 1f) }, farbe)
            drawOval(farbe, Offset(x + 9f, y - 12f), Size(8f, 4.5f))
            val lauf = welle(t, nr * 0.3f, 4) * 3f
            drawLine(farbe, Offset(x + 5f, y + 1f), Offset(x + 9f + lauf, y + 8f), 1.5f, StrokeCap.Round)
            drawLine(farbe, Offset(x + 3f, y + 1f), Offset(x + 5f - lauf, y + 9f), 1.5f, StrokeCap.Round)
            drawLine(farbe, Offset(x - 6f, y + 1f), Offset(x - 9f + lauf, y + 8f), 1.5f, StrokeCap.Round)
            drawLine(farbe, Offset(x - 4f, y + 1f), Offset(x - 5f - lauf, y + 9f), 1.5f, StrokeCap.Round)
            drawLine(farbe, Offset(x + 11f, y - 12f), Offset(x + 8f, y - 19f), 1.2f, StrokeCap.Round)
            drawLine(farbe, Offset(x + 9.5f, y - 15f), Offset(x + 13f, y - 19f), 1.2f, StrokeCap.Round)
        }
        val y = welle(t, 0f, 2) * 2f
        rentier(52f, -9f + y, 0)
        rentier(76f, -13f - y, 1)
        rentier(100f, -17f + y, 2)
        drawLine(farbe, Offset(16f, -8f), Offset(104f, -18f), 1f)
        drawPath(form {
            moveTo(-16f, -20f); quadraticTo(-14f, -4f, -6f, -3f); lineTo(14f, -3f); quadraticTo(20f, -5f, 20f, -13f)
            quadraticTo(12f, -8f, 6f, -10f); quadraticTo(-6f, -10f, -16f, -20f)
        }, farbe)
        drawPath(Path().apply { moveTo(-16f, 1f); lineTo(16f, 1f); quadraticTo(25f, 0f, 23f, -7f) }, farbe, style = Stroke(1.8f, cap = StrokeCap.Round))
        drawLine(farbe, Offset(-7f, -3f), Offset(-7f, 1f), 1.4f)
        drawLine(farbe, Offset(9f, -3f), Offset(9f, 1f), 1.4f)
        drawCircle(farbe, 8f, Offset(-9f, -21f)) // Sack
        drawOval(farbe, Offset(-1f, -21f), Size(11f, 13f)) // Weihnachtsmann
        drawCircle(farbe, 4f, Offset(5f, -24f))
        drawPath(form { moveTo(1f, -26f); lineTo(1f, -34f); lineTo(9f, -26f) }, farbe)
        drawLine(farbe, Offset(6f, -16f), Offset(17f, -11f), 2f, StrokeCap.Round)
    }
}

private fun DrawScope.kugel(aufhaengung: Offset, laenge: Float, r: Float, farbe: Color, muster: Int, grad: Float) {
    rotate(grad, pivot = aufhaengung) {
        val m = Offset(aufhaengung.x, aufhaengung.y + laenge + r)
        drawLine(Color(0xFFE9CF8B), aufhaengung, Offset(m.x, m.y - r), 1.3f)
        drawCircle(Brush.radialGradient(listOf(farbe.heller(0.4f), farbe, farbe.dunkler(0.35f)), center = Offset(m.x - r * 0.35f, m.y - r * 0.4f), radius = r * 1.6f), r, m)
        clipPath(Path().apply { addOval(Rect(m, r)) }) {
            val hell = Color.White.copy(alpha = 0.55f)
            when (muster) {
                0 -> for (i in -1..1) drawPath(Path().apply {
                    moveTo(m.x - r, m.y + i * r * 0.36f)
                    for (j in 1..6) lineTo(m.x - r + j * r / 3f, m.y + i * r * 0.36f + (if (j % 2 == 1) -r * 0.16f else 0f))
                }, hell, style = Stroke(r * 0.07f))
                1 -> for (i in -2..2) for (j in -2..2) drawCircle(hell, r * 0.07f, Offset(m.x + i * r * 0.38f + (if (j % 2 == 0) 0f else r * 0.19f), m.y + j * r * 0.36f))
                2 -> {
                    drawRect(hell, Offset(m.x - r, m.y - r * 0.2f), Size(r * 2, r * 0.07f))
                    drawRect(hell, Offset(m.x - r, m.y + r * 0.16f), Size(r * 2, r * 0.07f))
                    for (i in -2..2) funkeln(Offset(m.x + i * r * 0.42f, m.y + r * 0.015f), r * 0.14f, Color.White.copy(alpha = 0.8f))
                }
            }
        }
        drawOval(Color.White.copy(alpha = 0.5f), Offset(m.x - r * 0.6f, m.y - r * 0.7f), Size(r * 0.34f, r * 0.24f))
        drawRoundRect(Color(0xFFD9B25F), Offset(m.x - r * 0.17f, m.y - r * 1.13f), Size(r * 0.34f, r * 0.2f), CornerRadius(1.5f))
    }
}

/** Tannenzweig mit Nadeln, von [m] aus in Richtung [grad]. */
private fun DrawScope.zweig(m: Offset, laenge: Float, grad: Float, farbe: Color) {
    rotate(grad, pivot = m) {
        drawLine(Color(0xFF6B4A34), m, Offset(m.x + laenge, m.y), 2.2f, StrokeCap.Round)
        val n = (laenge / 4.2f).toInt()
        for (i in 0..n) {
            val x = m.x + i * laenge / n
            val l = 15f * (1f - 0.55f * i / n)
            val f = if (i % 3 == 0) farbe.heller(0.14f) else farbe
            drawLine(f, Offset(x, m.y), Offset(x + l * 0.75f, m.y - l), 2f, StrokeCap.Round)
            drawLine(f, Offset(x, m.y), Offset(x + l * 0.75f, m.y + l), 2f, StrokeCap.Round)
        }
        drawLine(farbe, Offset(m.x + laenge, m.y), Offset(m.x + laenge + 8f, m.y), 2f, StrokeCap.Round)
    }
}

internal fun sternPfad(m: Offset, r: Float, zacken: Int = 5, innen: Float = 0.45f, drehung: Float = 0f): Path = form {
    for (i in 0 until zacken * 2) {
        val w = -PI.toFloat() / 2f + drehung + i * PI.toFloat() / zacken
        val rr = if (i % 2 == 0) r else r * innen
        val p = Offset(m.x + cos(w) * rr, m.y + sin(w) * rr)
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
}

internal fun DrawScope.wolke(m: Offset, g: Float, farbe: Color) {
    drawRoundRect(farbe, Offset(m.x - 34f * g, m.y - 8f * g), Size(68f * g, 20f * g), CornerRadius(10f * g))
    drawCircle(farbe, 15f * g, Offset(m.x - 12f * g, m.y - 7f * g))
    drawCircle(farbe, 19f * g, Offset(m.x + 10f * g, m.y - 10f * g))
}

/** Lächelndes Gesicht mit roten Backen; [zu] = schlafend. */
internal fun DrawScope.gesicht(m: Offset, g: Float, farbe: Color, zu: Boolean = false, backen: Color = Color(0x66F0705A)) {
    for (s in listOf(-1f, 1f)) {
        if (zu) drawArc(farbe, 10f, 160f, false, Offset(m.x + s * 13f * g - 5f * g, m.y - 6f * g), Size(10f * g, 8f * g), style = Stroke(2.2f * g, cap = StrokeCap.Round))
        else drawCircle(farbe, 2.9f * g, Offset(m.x + s * 12f * g, m.y - 2f * g))
        drawCircle(backen, 5f * g, Offset(m.x + s * 20f * g, m.y + 7f * g))
    }
    drawArc(farbe, 20f, 140f, false, Offset(m.x - 8f * g, m.y - 3f * g), Size(16f * g, 13f * g), style = Stroke(2.2f * g, cap = StrokeCap.Round))
}

internal fun DrawScope.schmetterling(m: Offset, g: Float, farbe: Color, t: Float, versatz: Float) {
    val auf = 0.55f + 0.45f * abs(welle(t, versatz + 0.15f, 4))
    for (s in listOf(-1f, 1f)) {
        drawOval(farbe, Offset(if (s < 0) m.x - 12f * g * auf else m.x, m.y - 10f * g), Size(12f * g * auf, 12f * g))
        drawOval(farbe.dunkler(0.12f), Offset(if (s < 0) m.x - 9f * g * auf else m.x, m.y), Size(9f * g * auf, 9f * g))
    }
    drawRoundRect(Color(0xFF4A3426), Offset(m.x - 1.2f * g, m.y - 8f * g), Size(2.4f * g, 16f * g), CornerRadius(1.2f * g))
}

internal fun DrawScope.gras(y: Float, farbe: Color, seed: Int, t: Float, n: Int = 70) {
    val r = Random(seed)
    repeat(n) {
        val x = r.nextFloat() * W
        val h = 8f + r.nextFloat() * 12f
        val neigung = (r.nextFloat() - 0.5f) * 8f + welle(t, x / 400f) * 2.5f
        drawPath(form { moveTo(x - 2f, y + 6f); quadraticTo(x, y - h * 0.4f, x + neigung, y - h); quadraticTo(x + 1.5f, y - h * 0.3f, x + 2.4f, y + 6f) }, if (it % 3 == 0) farbe.heller(0.12f) else farbe)
    }
}

internal fun DrawScope.osterei(m: Offset, b: Float, farbe: Color, muster: Int, grad: Float) {
    val h = b * 1.3f
    rotate(grad, pivot = Offset(m.x, m.y + h / 2f)) {
        val ei = form {
            moveTo(m.x, m.y - h / 2f)
            cubicTo(m.x + b * 0.36f, m.y - h / 2f, m.x + b / 2f, m.y - h * 0.02f, m.x + b / 2f, m.y + h * 0.14f)
            cubicTo(m.x + b / 2f, m.y + h * 0.38f, m.x + b * 0.28f, m.y + h / 2f, m.x, m.y + h / 2f)
            cubicTo(m.x - b * 0.28f, m.y + h / 2f, m.x - b / 2f, m.y + h * 0.38f, m.x - b / 2f, m.y + h * 0.14f)
            cubicTo(m.x - b / 2f, m.y - h * 0.02f, m.x - b * 0.36f, m.y - h / 2f, m.x, m.y - h / 2f)
        }
        drawPath(ei, farbe)
        clipPath(ei) {
            val hell = Color.White.copy(alpha = 0.85f)
            when (muster) {
                0 -> for (i in -1..1) drawPath(Path().apply {
                    moveTo(m.x - b / 2f, m.y + i * h * 0.24f + 4f)
                    for (j in 1..8) lineTo(m.x - b / 2f + j * b / 8f, m.y + i * h * 0.24f + (if (j % 2 == 1) -3f else 4f))
                }, hell, style = Stroke(b * 0.07f, join = StrokeJoin.Round))
                1 -> for (i in -2..2) for (j in -3..3) drawCircle(hell, b * 0.065f, Offset(m.x + i * b * 0.26f + (if (j % 2 == 0) 0f else b * 0.13f), m.y + j * h * 0.15f))
                2 -> {
                    drawRect(hell, Offset(m.x - b, m.y - h * 0.16f), Size(b * 2, h * 0.05f))
                    drawRect(hell, Offset(m.x - b, m.y + h * 0.18f), Size(b * 2, h * 0.05f))
                    for (i in -1..1) blume(Offset(m.x + i * b * 0.34f, m.y + h * 0.035f), b * 0.14f, hell, Gelb, 5)
                }
                else -> for (i in -3..3) drawRect(hell, Offset(m.x - b, m.y + i * h * 0.17f), Size(b * 2, h * 0.055f))
            }
            drawPath(Path().apply { op(ei, Path().apply { addOval(Rect(m.x - b * 0.75f, m.y - h * 0.72f, m.x + b * 0.34f, m.y + h * 0.42f)) }, PathOperation.Difference) }, Color.Black.copy(alpha = 0.08f))
        }
        drawOval(Color.White.copy(alpha = 0.45f), Offset(m.x - b * 0.28f, m.y - h * 0.3f), Size(b * 0.14f, h * 0.18f))
    }
}

internal fun DrawScope.tulpe(fuss: Offset, kopf: Offset, g: Float, farbe: Color) {
    val gruen = Color(0xFF5C9A57)
    drawPath(Path().apply { moveTo(fuss.x, fuss.y); quadraticTo(fuss.x + (kopf.x - fuss.x) * 0.3f, (fuss.y + kopf.y) / 2f, kopf.x, kopf.y) }, gruen, style = Stroke(3.6f, cap = StrokeCap.Round))
    val dreh = (kopf.x - fuss.x) * 0.22f
    rotate(dreh, pivot = kopf) {
        fun blatt(dx: Float, f: Color) = drawPath(form {
            moveTo(kopf.x + dx * 0.4f, kopf.y + 2f)
            cubicTo(kopf.x + dx - 13f * g, kopf.y - 6f * g, kopf.x + dx - 11f * g, kopf.y - 24f * g, kopf.x + dx, kopf.y - 36f * g)
            cubicTo(kopf.x + dx + 11f * g, kopf.y - 24f * g, kopf.x + dx + 13f * g, kopf.y - 6f * g, kopf.x + dx * 0.4f, kopf.y + 2f)
        }, f)
        blatt(-9f * g, farbe.dunkler(0.14f))
        blatt(9f * g, farbe.dunkler(0.08f))
        blatt(0f, farbe)
    }
}

// ---------------- Winter ----------------

private fun DrawScope.winterdorf(t: Float): Feld {
    himmel(listOf(Color(0xFF14204A), Color(0xFF27376F), Color(0xFF5A5A9C), Color(0xFFC79AB0)))
    sternenhimmel(t, 110, 330f, 4)
    val mond = Offset(318f, 300f)
    schein(mond, 92f, Color(0x55FFE9B8))
    drawCircle(Color(0xFFFFF0C9), 40f, mond)
    drawCircle(Color(0x18B08A50), 8f, Offset(mond.x - 14f, mond.y - 8f))
    drawCircle(Color(0x18B08A50), 5f, Offset(mond.x + 10f, mond.y + 14f))
    drawCircle(Color(0x18B08A50), 6f, Offset(mond.x + 14f, mond.y - 14f))
    // Der Schlitten zieht einmal pro Durchlauf vorbei, beim Standbild steht er vor dem Mond
    val sx = (240f + 130f + t * 660f) % 660f - 130f
    schlitten(Offset(sx, 318f - 30f * sin(PI.toFloat() * (sx + 130f) / 660f)), Color(0xFF1B2148), t)
    huegel(392f, 372f, 398f, Color(0xFFAEB4DB))
    listOf(18f to 60f, 48f to 46f, 352f to 58f, 384f to 72f, 214f to 40f, 236f to 50f).forEach { (x, h) -> tanne(x, 402f, h, Color(0xFF2E4B62)) }
    huegel(420f, 408f, 414f, Color(0xFFD5DAF1))
    haus(70f, 432f, 58f, 38f, Color(0xFFA9524A), Color(0xFF6E3432), t, 1)
    // Kirche
    drawRect(Color(0xFFE8D9C2), Offset(170f, 352f), Size(26f, 82f))
    drawPath(form { moveTo(166f, 354f); lineTo(183f, 306f); lineTo(200f, 354f) }, Color(0xFF49608A))
    drawPath(Path().apply { moveTo(166f, 353f); lineTo(183f, 308f); lineTo(200f, 353f) }, Color.White, style = Stroke(3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(sternPfad(Offset(183f, 303f), 7f * blinken(t, 0.2f)), Color(0xFFFFD36B))
    drawCircle(Color(0xFFFFD36B), 6.5f, Offset(183f, 372f))
    drawLine(Color(0xFF6E3432), Offset(183f, 372f), Offset(183f, 367.5f), 1.3f)
    drawLine(Color(0xFF6E3432), Offset(183f, 372f), Offset(186f, 374f), 1.3f)
    haus(192f, 436f, 66f, 40f, Color(0xFFE8D9C2), Color(0xFF49608A), t, 2)
    haus(290f, 434f, 62f, 42f, Color(0xFFD08A4E), Color(0xFF7C4326), t, 3)
    huegel(446f, 432f, 440f, Color(0xFFF4F6FF))
    tanne(34f, 470f, 92f, Color(0xFF2F6A55))
    tanne(148f, 462f, 62f, Color(0xFF357560))
    tanne(272f, 468f, 74f, Color(0xFF2F6A55))
    tanne(372f, 480f, 104f, Color(0xFF2B6150))
    huegel(474f, 462f, 478f, Color.White)
    schnee(t, 46, 3, ruhe = 30f..255f)
    return Feld(Farben(Color(0xFFFFD98A), Color.White, Color(0xFFEFF1FF), Color(0xFFFFD98A)), 16f, 256f)
}

private fun DrawScope.weihnachtsbaum(t: Float): Feld {
    drawRect(Brush.radialGradient(listOf(Color(0xFFB8323F), Color(0xFF7D1626)), center = Offset(200f, 160f), radius = 380f), size = Size(W, H))
    // Tapete aus zarten Sternen
    for (i in 0..8) for (j in 0..11) funkeln(Offset(i * 50f + (if (j % 2 == 0) 0f else 25f), j * 46f), 5f, Color.White.copy(alpha = 0.06f))
    val x = 200f
    schein(Offset(x, 150f), 170f, Color(0x40FFD98A))
    drawOval(Color(0x33000000), Offset(90f, 252f), Size(220f, 18f))
    drawRect(Color(0xFF5D3B28), Offset(190f, 236f), Size(20f, 24f))
    val gruen = Color(0xFF1F6B4C)
    val stufen = listOf(Triple(58f, 122f, 46f), Triple(92f, 182f, 68f), Triple(136f, 244f, 92f))
    stufen.reversed().forEachIndexed { i, (oben, unten, halb) ->
        drawPath(form {
            moveTo(x, oben)
            quadraticTo(x + halb * 0.32f, unten - 24f, x + halb, unten)
            // gebogte Kante
            val n = 5
            for (k in 1..n) {
                val von = x + halb - (k - 1) * 2 * halb / n
                quadraticTo(von - halb / n, unten + 13f, von - 2 * halb / n, unten)
            }
            quadraticTo(x - halb * 0.32f, unten - 24f, x, oben)
        }, gruen.heller(i * 0.07f))
    }
    // Lichterketten: die Lämpchen leuchten abwechselnd
    val bunt = listOf(Color(0xFFFFD36B), Color(0xFFFF7B6B), Color(0xFF7FD4FF), Color(0xFFB6F09C))
    var nr = 0
    listOf(Triple(112f, 34f, 5), Triple(142f, 34f, 5), Triple(172f, 52f, 7), Triple(204f, 56f, 7), Triple(232f, 76f, 9)).forEach { (y, halb, n) ->
        val bogen = 9f
        fun p(f: Float) = Offset(x - halb + 2 * halb * f, y + bogen * 4f * f * (1f - f) - (f - 0.5f) * 8f)
        drawPath(Path().apply { p(0f).let { moveTo(it.x, it.y) }; for (i in 1..16) p(i / 16f).let { lineTo(it.x, it.y) } }, Color(0xFF123F2E), style = Stroke(1.2f))
        for (i in 0 until n) {
            val m = p((i + 0.5f) / n)
            val an = 0.5f + 0.5f * welle(t, nr * 0.5f + (i % 3) / 3f, 2)
            val f = bunt[nr++ % bunt.size]
            schein(m, 11f, f.copy(alpha = 0.6f * an))
            drawCircle(f.dunkler(0.35f * (1f - an)).heller(0.35f * an), 3.4f, m)
        }
    }
    listOf(Offset(186f, 128f) to Rosa, Offset(220f, 156f) to Gelb, Offset(168f, 190f) to Color(0xFFE9EDF5), Offset(232f, 218f) to Rosa, Offset(196f, 222f) to Gelb, Offset(146f, 222f) to Color(0xFF7FB6E8), Offset(256f, 238f) to Color(0xFFE9EDF5))
        .forEach { (m, f) ->
            drawCircle(Brush.radialGradient(listOf(f.heller(0.4f), f, f.dunkler(0.25f)), center = Offset(m.x - 2f, m.y - 2.5f), radius = 10f), 6.5f, m)
        }
    schein(Offset(x, 54f), 40f * blinken(t, 0f), Color(0x88FFE9A8))
    drawPath(sternPfad(Offset(x, 54f), 17f), Color(0xFFFFD36B))
    drawPath(sternPfad(Offset(x, 54f), 9f), Color(0xFFFFF0B8))
    geschenk(Offset(118f, 246f), 44f, Color(0xFF2F7D8C), Color(0xFFFFE2A0))
    geschenk(Offset(286f, 244f), 48f, Color(0xFFEBD9B8), Color(0xFFC23B4A))
    geschenk(Offset(244f, 254f), 32f, Color(0xFFE59B3B), Color.White)
    schnee(t, 30, 8, Color(0xFFFFF4E0), 280f..485f)
    return Feld(Farben(Color(0xFFFFD98A), Color(0xFFFFF6E4), Color(0xFFFFE9DD), Color(0xFFFFD98A)), 274f, 490f)
}

private fun DrawScope.schneemann(t: Float): Feld {
    himmel(listOf(Color(0xFF9CD3F0), Color(0xFFC9E9F8), Color(0xFFEAF6FC)))
    schein(Offset(70f, 60f), 90f, Color(0x99FFF3C4))
    drawCircle(Color(0xFFFFF0B8), 24f, Offset(70f, 60f))
    wolke(Offset(300f + welle(t) * 8f, 52f), 0.9f, Color.White.copy(alpha = 0.85f))
    huegel(212f, 196f, 206f, Color(0xFFD7ECF7))
    listOf(24f to 74f, 62f to 56f, 338f to 66f, 376f to 88f, 100f to 44f).forEach { (x, h) -> tanne(x, 222f, h, Color(0xFF3E8A74)) }
    huegel(236f, 224f, 232f, Color.White)
    schnee(t, 34, 26)
    // Der Schneemann wiegt sich und winkt
    val x = 214f
    drawOval(Color(0x226A9BB8), Offset(x - 62f, 246f), Size(124f, 16f))
    rotate(welle(t) * 2.4f, pivot = Offset(x, 254f)) {
        fun schneeball(m: Offset, r: Float) = drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFF3F9FD), Color(0xFFC5DDEC)), center = Offset(m.x - r * 0.3f, m.y - r * 0.35f), radius = r * 1.7f), r, m)
        val ast = Color(0xFF7A5238)
        drawLine(ast, Offset(x - 32f, 158f), Offset(x - 74f, 176f), 4f, StrokeCap.Round)
        drawLine(ast, Offset(x - 62f, 171f), Offset(x - 72f, 162f), 3f, StrokeCap.Round)
        rotate(welle(t, 0f, 2) * 16f, pivot = Offset(x + 32f, 156f)) {
            drawLine(ast, Offset(x + 32f, 156f), Offset(x + 72f, 122f), 4f, StrokeCap.Round)
            drawLine(ast, Offset(x + 61f, 131f), Offset(x + 60f, 117f), 3f, StrokeCap.Round)
            drawLine(ast, Offset(x + 63f, 129.5f), Offset(x + 76f, 131f), 3f, StrokeCap.Round)
        }
        schneeball(Offset(x, 214f), 46f)
        schneeball(Offset(x, 156f), 36f)
        for (y in listOf(152f, 168f, 206f)) drawCircle(Color(0xFF3B4653), 3.4f, Offset(x, y))
        schneeball(Offset(x, 106f), 29f)
        // Schal
        val rot = Color(0xFFD9434E)
        rotate(welle(t, 0.2f, 2) * 6f, pivot = Offset(x + 18f, 134f)) {
            drawRoundRect(rot.dunkler(0.1f), Offset(x + 12f, 132f), Size(15f, 42f), CornerRadius(4f))
            for (i in 0..2) drawRect(Color.White.copy(alpha = 0.8f), Offset(x + 12f, 142f + i * 11f), Size(15f, 3.5f))
        }
        drawRoundRect(rot, Offset(x - 29f, 125f), Size(58f, 15f), CornerRadius(7.5f))
        // Gesicht
        gesicht(Offset(x, 102f), 0.95f, Color(0xFF3B4653))
        drawPath(form { moveTo(x - 2f, 102f); lineTo(x + 26f, 108f); lineTo(x - 2f, 111f) }, Color(0xFFF08A2E))
        // Zylinder
        val hut = Color(0xFF38435A)
        drawRoundRect(hut, Offset(x - 32f, 77f), Size(64f, 8f), CornerRadius(4f))
        drawRoundRect(hut, Offset(x - 21f, 42f), Size(42f, 40f), CornerRadius(5f))
        drawRect(rot, Offset(x - 21f, 68f), Size(42f, 9f))
    }
    schnee(t, 7, 6)
    schnee(t, 14, 16, Color(0xFFC3DEEE), 262f..495f)
    return Feld(Farben(Color(0xFFB8323F), Color(0xFFC23440), Color(0xFF2F4A5E), Color(0xFFB8323F)), 268f, 492f)
}

private fun DrawScope.kugeln(t: Float): Feld {
    drawRect(Brush.radialGradient(listOf(Color(0xFF1F6B55), Color(0xFF0E3B31)), center = Offset(200f, 120f), radius = 430f), size = Size(W, H))
    val r = Random(12)
    repeat(26) {
        val m = Offset(r.nextFloat() * W, r.nextFloat() * H)
        schein(m, 14f + r.nextFloat() * 26f, Color(0xFFFFE2A0).copy(alpha = (0.05f + r.nextFloat() * 0.08f) * (1f + 0.6f * welle(t, r.nextFloat()))))
    }
    val gruen = Color(0xFF3E8A5C)
    listOf(Triple(40f, 96f, 28f), Triple(120f, 90f, 74f), Triple(200f, 84f, 60f), Triple(280f, 90f, 105f), Triple(362f, 96f, 150f), Triple(160f, 70f, 118f), Triple(240f, 70f, 62f), Triple(0f, 80f, 60f), Triple(400f, 80f, 120f), Triple(90f, 70f, 20f), Triple(310f, 70f, 160f))
        .forEachIndexed { i, (x, l, g) -> zweig(Offset(x, -8f), l, g + welle(t, i * 0.13f) * 1.2f, if (i % 2 == 0) gruen else gruen.dunkler(0.18f)) }
    fun w(v: Float) = welle(t, v) * 4f
    kugel(Offset(64f, 10f), 92f, 30f, Color(0xFFC9303F), 0, w(0f))
    kugel(Offset(136f, 8f), 40f, 25f, Color(0xFFE3B04B), 1, w(0.3f))
    kugel(Offset(204f, 6f), 108f, 38f, Color(0xFFC9303F), 2, w(0.55f))
    kugel(Offset(274f, 8f), 48f, 26f, Color(0xFFEDE6D6), 0, w(0.75f))
    kugel(Offset(340f, 10f), 100f, 31f, Color(0xFFE3B04B), 2, w(0.9f))
    listOf(Offset(26f, 176f), Offset(110f, 176f), Offset(290f, 200f), Offset(378f, 90f), Offset(24f, 60f)).forEachIndexed { i, m -> funkeln(m, 9f * blinken(t, i * 0.27f), Color(0xFFFFE2A0)) }
    return Feld(Farben(Color(0xFFF2C76B), Color(0xFFFFF3D6), Color(0xFFE3F0EA), Color(0xFFF2C76B)), 250f, 488f)
}

private fun DrawScope.adventskranz(t: Float): Feld {
    himmel(listOf(Color(0xFF4A2A3A), Color(0xFF6E3A44), Color(0xFF8C4A4A)))
    sternenhimmel(t, 50, 240f, 9, 0.5f)
    schein(Offset(200f, 120f), 210f, Color(0x55FFB65C))
    val rot = Color(0xFFC9303F)
    val kerzen = listOf(Triple(112f, 206f, 72f), Triple(288f, 206f, 72f), Triple(168f, 196f, 92f), Triple(232f, 196f, 92f))
    fun kerze(x: Float, fuss: Float, h: Float, i: Int) {
        drawRoundRect(Brush.horizontalGradient(listOf(rot.heller(0.12f), rot, rot.dunkler(0.25f)), x - 15f, x + 15f), Offset(x - 15f, fuss - h), Size(30f, h), CornerRadius(4f))
        drawOval(rot.heller(0.3f), Offset(x - 15f, fuss - h - 3f), Size(30f, 8f))
        drawLine(Color(0xFF3A2620), Offset(x, fuss - h + 1f), Offset(x, fuss - h - 6f), 1.6f)
        flamme(Offset(x, fuss - h - 4f), 32f, t, i * 0.27f)
    }
    kerzen.drop(2).forEachIndexed { i, (x, f, h) -> kerze(x, f, h, i) }
    val gruen = Color(0xFF3E8A5C)
    for (i in 0..13) zweig(Offset(76f + i * 19f, 206f + 12f * sin(i / 13f * PI.toFloat()) * -1f), 34f, if (i % 2 == 0) -25f else 200f, gruen.dunkler(0.25f))
    kerzen.take(2).forEachIndexed { i, (x, f, h) -> kerze(x, f + 8f, h, i + 2) }
    for (i in 0..16) zweig(Offset(66f + i * 16.5f, 216f + 14f * sin(i / 16f * PI.toFloat())), 36f, if (i % 2 == 0) 18f + i else 160f + i, if (i % 3 == 0) gruen.dunkler(0.12f) else gruen)
    for (i in 0..8) {
        val m = Offset(84f + i * 29f, 222f + 12f * sin(i / 8f * PI.toFloat()))
        when (i % 3) {
            0 -> { drawCircle(rot, 5f, m); drawCircle(rot, 5f, Offset(m.x + 8f, m.y + 4f)); drawCircle(Color.White.copy(alpha = 0.6f), 1.4f, Offset(m.x - 1.5f, m.y - 1.5f)) }
            1 -> drawPath(sternPfad(m, 10f), Color(0xFFFFD98A))
            else -> { drawCircle(Color(0xFFE59B3B), 8f, m); drawCircle(Color(0xFFF6C98A), 6f, m); for (k in 0..5) drawLine(Color(0xFFE59B3B), m, Offset(m.x + cos(k * 1.047f) * 6f, m.y + sin(k * 1.047f) * 6f), 1f) }
        }
    }
    return Feld(Farben(Color(0xFFFFD98A), Color(0xFFFFF3DC), Color(0xFFFFE9DD), Color(0xFFFFD98A)), 256f, 490f)
}

private fun DrawScope.stiefel(t: Float): Feld {
    himmel(listOf(Color(0xFF1C2B57), Color(0xFF344A86), Color(0xFF7088BE)))
    sternenhimmel(t, 70, 240f, 14)
    huegel(232f, 222f, 236f, Color(0xFFE6ECFA))
    drawOval(Color(0x33304070), Offset(116f, 246f), Size(180f, 18f))
    // Was oben herausschaut
    rotate(-14f + welle(t) * 2f, pivot = Offset(166f, 110f)) {
        val stange = Path().apply { moveTo(166f, 110f); lineTo(166f, 58f); quadraticTo(166f, 40f, 150f, 40f); quadraticTo(136f, 40f, 136f, 54f) }
        drawPath(stange, Color.White, style = Stroke(11f, cap = StrokeCap.Round))
        for (i in 0..4) drawLine(Color(0xFFD9434E), Offset(161f, 104f - i * 12f), Offset(171f, 98f - i * 12f), 4f)
        drawLine(Color(0xFFD9434E), Offset(158f, 46f), Offset(162f, 38f), 4f)
        drawLine(Color(0xFFD9434E), Offset(141f, 38f), Offset(146f, 46f), 4f)
    }
    drawCircle(Color(0xFFF08A2E), 15f, Offset(196f, 92f))
    drawCircle(Color(0xFFF7B267), 4f, Offset(191f, 87f))
    zweig(Offset(210f, 108f), 48f, -58f + welle(t, 0.3f) * 2f, Color(0xFF3E8A5C))
    drawPath(sternPfad(Offset(238f, 88f), 16f, drehung = 0.2f + welle(t, 0.5f) * 0.08f), Color(0xFFE9B04B))
    // Stiefel
    val rot = Color(0xFFD03A45)
    drawPath(form {
        moveTo(152f, 110f); lineTo(230f, 110f); lineTo(232f, 184f)
        cubicTo(234f, 200f, 292f, 194f, 298f, 224f)
        cubicTo(300f, 242f, 294f, 248f, 284f, 248f)
        lineTo(166f, 248f)
        quadraticTo(150f, 248f, 151f, 232f)
    }, Brush.horizontalGradient(listOf(rot, rot.heller(0.1f), rot.dunkler(0.22f)), 150f, 300f))
    drawRoundRect(Color(0xFF5B2A2A), Offset(150f, 243f), Size(150f, 11f), CornerRadius(5.5f))
    // Fellrand
    for (i in 0..6) drawCircle(Color.White, 12f, Offset(148f + i * 14.4f, 114f + (i % 2) * 3f))
    drawPath(sternPfad(Offset(192f, 172f), 16f), Color(0xFFFFD98A))
    geschenk(Offset(100f, 238f), 46f, Color(0xFF2F8C74), Color(0xFFFFE2A0))
    geschenk(Offset(328f, 244f), 36f, Color(0xFFE59B3B), Color.White)
    schnee(t, 40, 5)
    drawRect(Brush.verticalGradient(listOf(Color(0x00F3F6FF), Color(0xFFF3F6FF)), 236f, 290f), Offset(0f, 254f), Size(W, H - 254f))
    return Feld(Farben(Color(0xFFB8323F), Color(0xFFC23440), Color(0xFF2B3A5E), Color(0xFFB8323F)), 274f, 490f)
}

// ---------------- Silvester ----------------

internal fun DrawScope.rakete(m: Offset, radius: Float, farbe: Color, zweite: Color, t: Float, versatz: Float, seed: Int) {
    val p = (t + versatz) % 1f
    val start = 0.22f
    if (p < start) {
        val q = p / start
        val von = m.y + 150f
        val y = von + (m.y - von) * (1f - (1f - q).pow(2))
        val y2 = von + (m.y - von) * (1f - (1f - (q - 0.18f).coerceAtLeast(0f)).pow(2))
        drawLine(Brush.verticalGradient(listOf(Color(0xFFFFE9B0), Color(0x00FFE9B0)), y, y2 + 1f), Offset(m.x, y), Offset(m.x, y2), 2.4f, StrokeCap.Round)
        return
    }
    val q = (p - start) / (1f - start)
    val auf = 1f - (1f - q).pow(3)
    val hell = (1f - q * q)
    if (q < 0.25f) schein(m, radius * 1.3f, Color.White.copy(alpha = 0.5f * (1f - q * 4f)))
    schein(m, radius * 1.4f, farbe.copy(alpha = 0.28f * hell))
    val r = Random(seed)
    for (ring in 0..2) {
        val n = listOf(22, 16, 9)[ring]
        val weit = radius * listOf(1f, 0.66f, 0.34f)[ring] * auf
        for (i in 0 until n) {
            val w = (i + r.nextFloat() * 0.4f) * KREIS / n
            val sinken = q * q * 26f
            val aussen = Offset(m.x + cos(w) * weit, m.y + sin(w) * weit + sinken)
            val innen = Offset(m.x + cos(w) * weit * 0.72f, m.y + sin(w) * weit * 0.72f + sinken * 0.6f)
            val f = if (ring == 1) zweite else farbe
            drawLine(f.copy(alpha = 0.55f * hell), innen, aussen, 1.7f, StrokeCap.Round)
            drawCircle(f.heller(0.45f).copy(alpha = hell), 2.3f * (0.6f + 0.4f * hell), aussen)
        }
    }
}

private fun DrawScope.feuerwerk(t: Float): Feld {
    himmel(listOf(Color(0xFF0D1233), Color(0xFF1D1F56), Color(0xFF43326F), Color(0xFF7A4A7C)))
    sternenhimmel(t, 80, 400f, 31, 0.7f)
    val gold = Color(0xFFFFCF5C)
    rakete(Offset(104f, 104f), 82f, gold, Color(0xFFFF8A5C), t, 0.40f, 1)
    rakete(Offset(296f, 92f), 86f, Color(0xFFFF6B9A), Color(0xFFFFD98A), t, 0.34f, 2)
    rakete(Offset(200f, 160f), 60f, Color(0xFF6FD8FF), Color.White, t, 0.47f, 3)
    rakete(Offset(46f, 210f), 46f, Color(0xFF9BF0A8), gold, t, 0.62f, 4)
    rakete(Offset(356f, 206f), 50f, Color(0xFFC9A0FF), Color(0xFF6FD8FF), t, 0.72f, 5)
    rakete(Offset(200f, 60f), 52f, Color(0xFFFF9E5C), gold, t, 0.86f, 6)
    // Stadt im Dunkeln mit hellen Fenstern
    fun haeuser(seed: Int, fuss: Float, min: Float, max: Float, farbe: Color, licht: Float) {
        val r = Random(seed)
        var x = -6f
        while (x < W) {
            val b = 22f + r.nextFloat() * 24f
            val h = min + r.nextFloat() * (max - min)
            val spitz = r.nextInt(3) == 0
            drawRect(farbe, Offset(x, fuss - h), Size(b + 1f, h + 40f))
            if (spitz) drawPath(form { moveTo(x - 2f, fuss - h + 1f); lineTo(x + b / 2f, fuss - h - b * 0.55f); lineTo(x + b + 2f, fuss - h + 1f) }, farbe)
            var y = fuss - h + 7f
            while (y < H - 6f) {
                var fx = x + 5f
                while (fx < x + b - 6f) {
                    val an = r.nextFloat()
                    if (an < 0.42f) drawRect(Color(0xFFFFD98A).copy(alpha = licht * (0.75f + 0.25f * welle(t, an * 9f))), Offset(fx, y), Size(4f, 5f))
                    fx += 8f
                }
                y += 11f
            }
            x += b
        }
    }
    haeuser(5, 470f, 18f, 46f, Color(0xFF2B2557), 0.4f)
    haeuser(8, 486f, 8f, 34f, Color(0xFF14132F), 0.95f)
    return Feld(Farben(Color(0xFFFFD98A), Color.White, Color(0xFFEDEBFF), Color(0xFFFFD98A)), 206f, 424f)
}

private fun DrawScope.sekt(t: Float): Feld {
    drawRect(Brush.radialGradient(listOf(Color(0xFF2F2B52), Color(0xFF15142E)), center = Offset(200f, 130f), radius = 420f), size = Size(W, H))
    val gold = Color(0xFFF4C95D)
    val r = Random(17)
    repeat(34) {
        val m = Offset(r.nextFloat() * W, r.nextFloat() * H)
        schein(m, 8f + r.nextFloat() * 22f, gold.copy(alpha = (0.06f + r.nextFloat() * 0.1f) * (1f + 0.7f * welle(t, r.nextFloat()))))
    }
    val stoss = Offset(200f, 62f)
    // Die Gläser kommen zusammen und stoßen an (beim Standbild berühren sie sich)
    val weg = (1f - cos(KREIS * t)) / 2f
    for (s in listOf(-1f, 1f)) {
        val x = 200f + s * (54f + weg * 9f)
        rotate(s * (-15f + weg * 8f), pivot = Offset(x, 236f)) {
            val glas = form {
                moveTo(x - 21f, 60f); lineTo(x + 21f, 60f)
                cubicTo(x + 25f, 110f, x + 20f, 158f, x, 168f)
                cubicTo(x - 20f, 158f, x - 25f, 110f, x - 21f, 60f)
            }
            drawPath(glas, Color.White.copy(alpha = 0.13f))
            clipPath(glas) {
                drawRect(Brush.verticalGradient(listOf(Color(0xFFFFE08A), Color(0xFFE9A83A)), 82f, 168f), Offset(x - 30f, 84f), Size(60f, 90f))
                drawRect(Color(0xFFFFF6D8), Offset(x - 30f, 82f), Size(60f, 6f))
                val p = Random(if (s < 0) 3 else 4)
                repeat(16) {
                    val bx = x + (p.nextFloat() - 0.5f) * 30f
                    val h = (p.nextFloat() + t) % 1f
                    drawCircle(Color.White.copy(alpha = 0.8f), 1.1f + p.nextFloat() * 1.3f, Offset(bx + welle(h, 0f, 2) * 1.5f, 164f - h * 76f))
                }
            }
            drawPath(glas, Color.White.copy(alpha = 0.7f), style = Stroke(1.8f))
            drawLine(Color.White.copy(alpha = 0.6f), Offset(x - 14f, 72f), Offset(x - 15f, 118f), 2.6f, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.8f), Offset(x, 168f), Offset(x, 226f), 3f)
            drawOval(Color.White.copy(alpha = 0.75f), Offset(x - 22f, 223f), Size(44f, 9f), style = Stroke(2.2f))
        }
    }
    val glanz = 1f - weg
    schein(stoss, 46f, Color(0xFFFFF0B8).copy(alpha = 0.6f * glanz))
    for (i in 0..8) {
        val w = -PI.toFloat() + i * PI.toFloat() / 8f
        val a = 16f + weg * 24f
        drawLine(gold.copy(alpha = glanz), Offset(stoss.x + cos(w) * a, stoss.y - 6f + sin(w) * a), Offset(stoss.x + cos(w) * (a + 13f), stoss.y - 6f + sin(w) * (a + 13f)), 2.6f, StrokeCap.Round)
    }
    // Goldregen
    repeat(46) { i ->
        val z = Random(500 + i)
        val x = z.nextFloat() * W
        val y = (z.nextFloat() + t) % 1f * (H + 20f) - 10f
        val hinten = if (x in 30f..370f) ((y - 225f) / 30f).coerceIn(0f, 1f) else 0f
        konfettiStueck(z, x, y, listOf(gold, Rosa, Color.White, Color(0xFF8FD6E8))[i % 4].copy(alpha = 0.9f - 0.72f * hinten), 0.8f)
    }
    return Feld(Farben(gold, Color.White, Color(0xFFEDEBFF), gold), 248f, 490f)
}
