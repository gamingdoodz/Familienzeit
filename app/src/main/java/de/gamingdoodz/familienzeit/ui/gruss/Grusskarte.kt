package de.gamingdoodz.familienzeit.ui.gruss

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.ui.theme.Nunito
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Grußkarte öffnen, z. B. aus der Geburtstags-Benachrichtigung, vom Geburtstag im Kalender oder aus der Auswahl. */
data class GrussAuftrag(val name: String, val alter: Int?, val anlass: Anlass = Anlass.GEBURTSTAG)

object Grusskarte {
    /** Gesetzt, wenn die Karte geöffnet werden soll; die App zeigt sie und setzt zurück. */
    var auftrag by mutableStateOf<GrussAuftrag?>(null)

    fun oeffnen(name: String, alter: Int?) {
        auftrag = GrussAuftrag(name.trim(), alter?.takeIf { it in 1..120 })
    }

    /** Karte zu einem Fest, ohne Namen (der geht oft an mehrere). */
    fun oeffnen(anlass: Anlass) {
        auftrag = GrussAuftrag("", null, anlass)
    }

    /** Seitenverhältnis 4:5, wie ein Foto im Hochformat (sieht in WhatsApp groß und schön aus). */
    const val BREITE = 1080
    const val HOEHE = 1350

    /** Ein Durchlauf der Bewegung und der Abstand der Bilder im GIF, in Millisekunden. */
    const val DAUER = 3840
    const val GIF_SCHRITT = 80
}

/** Die Designs der Karten, alle selbst gezeichnet (ohne Emojis, ohne Bilder aus dem Netz). */
enum class Design(val titel: String) {
    BALLONS("Ballons"),
    KONFETTI("Konfetti"),
    TORTE("Torte"),
    GIRLANDE("Girlande"),
    STERNE("Sternenhimmel"),
    BLUMEN("Blumen"),
    // Feste und andere Anlässe (Festkarten.kt)
    WINTERDORF("Winterdorf"),
    BAUM("Weihnachtsbaum"),
    SCHNEEMANN("Schneemann"),
    KUGELN("Kugeln"),
    KERZEN("Adventskranz"),
    STIEFEL("Stiefel"),
    FEUERWERK("Feuerwerk"),
    SEKT("Sektgläser"),
    HERZEN("Herzen"),
    OSTEREIER("Ostereier"),
    OSTERHASE("Osterhase"),
    STRAUSS("Tulpen"),
    BERGE("Berge"),
    RINGE("Ringe"),
    WIEGE("Mond und Sterne"),
    SCHULTUETE("Schultüte"),
    KUERBIS("Kürbisse"),
    TEE("Teetasse"),
    KLEEBLATT("Glücksklee"),
    SONNE("Sonnenaufgang"),
    STRAND("Strand"),
    // Lustig und für Kinder (Tierkarten.kt)
    RENTIER("Rentier"),
    PINGUINE("Pinguine"),
    PLAETZCHEN("Lebkuchen"),
    NIKOLAUSMANN("Nikolaus"),
    SCHWEIN("Glücksschwein"),
    UHR("Mitternacht"),
    KATER("Partykater"),
    DINO("Dino"),
    RAKETE("Rakete"),
    BAER("Bär"),
    VOEGEL("Vögelchen"),
    HUHN("Huhn"),
    KUEKEN("Küken"),
    GRILL("Grill"),
    FAULTIER("Faultier"),
    REGENBOGEN("Regenbogen"),
    WAL("Wal"),
    BALLONFAHRT("Heißluftballon"),
    STORCH("Storch"),
    EULE("Eule"),
    FLAMINGO("Flamingo"),
    GESPENSTER("Gespenster"),
    MONDKATZE("Katze im Mondschein"),
    // Vor allem für Einladungen (Kinderfeste.kt, Einladungsbilder.kt)
    SCHATZ("Schatzkarte"),
    FUSSBALL("Fußball"),
    EINHORN("Einhorn"),
    SCHLOSS("Schloss"),
    MEER("Unterwasser"),
    FEUERWEHR("Feuerwehr"),
    LICHTER("Gartenlichter"),
    DISCO("Tanzfläche"),
    KREIDE("Kreidetafel"),
    TICKET("Eintrittskarte"),
    FORMEN("Bunte Formen"),
    BLAETTER("Grüne Zweige"),
    TAUBE("Taube"),
    KUCHEN("Kaffeetafel"),
    GEDECK("Gedeckter Tisch"),
    HAUS("Neues Zuhause"),
    SPIELE("Würfel und Karten"),
    KINO("Kino"),
    ZELT("Zelten"),
    // Zu jedem Anlass (Kartenstile.kt)
    GOLD("Gold"),
    SCHLICHT("Schlicht"),
    FOTO("Foto mit Rahmen"),
    FOTO_GROSS("Foto ganz groß"),
    ;

    /** Braucht ein eigenes Foto, steht darum nicht beim Anlass. */
    val mitFoto: Boolean get() = this == FOTO || this == FOTO_GROSS
}

/** Was auf der Karte steht. [alter] null = ohne Alter (gibt es nur zum Geburtstag). */
data class Karte(
    val design: Design,
    val name: String,
    val text: String,
    val von: String,
    val alter: Int? = null,
    val anlass: Anlass = Anlass.GEBURTSTAG,
    val foto: Kartenfoto? = null,
    /** Gesetzt: Einladung mit Tag, Uhrzeit und Ort statt Gruß. */
    val einladung: Einladung? = null,
) {
    val ueberschrift: String get() = when {
        anlass != Anlass.GEBURTSTAG -> anlass.ueberschrift
        alter != null -> "Alles Gute zum $alter. Geburtstag"
        else -> "Alles Gute zum Geburtstag"
    }
}

// Gezeichnet wird immer in einem festen Raster von 400 x 500, dann auf die echte Größe skaliert.
// So sehen Vorschau, kleine Auswahl und das geteilte Bild genau gleich aus.
internal const val W = 400f
internal const val H = 500f
internal val EINS = Density(1f, 1f)

internal val Orange = Color(0xFFF07F2E)
internal val Petrol = Color(0xFF1F6B5E)
internal val Rosa = Color(0xFFE5658F)
internal val Gelb = Color(0xFFF4B63F)
internal val Blau = Color(0xFF4C86D9)
internal val Lila = Color(0xFF8E5BC4)
internal val Gruen = Color(0xFF5AA469)
internal val Bunt = listOf(Orange, Petrol, Rosa, Gelb, Blau, Lila, Gruen)

internal data class Farben(val ueberschrift: Color, val name: Color, val text: Color, val von: Color)

/**
 * Die ganze Karte in die Fläche zeichnen (Vorschau, Auswahl, Bild und GIF).
 * [zeit] läuft von 0 bis 1 und beginnt dann ohne Sprung von vorn; 0 ist das Standbild.
 */
fun DrawScope.grusskarteZeichnen(k: Karte, messer: TextMeasurer, zeit: Float = 0f) {
    val s = min(size.width / W, size.height / H)
    val dx = (size.width - W * s) / 2f
    val dy = (size.height - H * s) / 2f
    withTransform({
        translate(dx, dy)
        scale(s, s, pivot = Offset.Zero)
        clipRect(0f, 0f, W, H)
    }) {
        val geburtstag = when (k.design) {
            Design.BALLONS -> ballons(zeit) to 268f
            Design.KONFETTI -> konfetti(k.alter, messer, zeit) to 262f
            Design.TORTE -> torte(k.alter, zeit) to 262f
            Design.GIRLANDE -> girlande(zeit) to 232f
            Design.STERNE -> sterne(zeit) to 240f
            Design.BLUMEN -> blumen(zeit) to 250f
            else -> null
        }
        when {
            k.einladung != null -> einladungsTexte(k.einladung, k, messer, geburtstag?.let { (f, oben) -> Feld(f, oben - 10f, H - 12f) } ?: festbild(k, zeit))
            geburtstag == null -> festTexte(k, messer, festbild(k, zeit))
            k.anlass == Anlass.GEBURTSTAG && k.name.isNotBlank() -> texte(k, messer, geburtstag.first, geburtstag.second)
            else -> festTexte(k, messer, Feld(geburtstag.first, geburtstag.second - 6f, H - 14f))
        }
    }
}

// ---------------- Texte ----------------

internal fun TextMeasurer.zeile(
    text: String, groesse: Float, dicke: FontWeight, farbe: Color, breite: Float,
    zeilen: Int = 1, abstand: Float = 0f, hoehe: Float = groesse * 1.3f, umbruch: LineBreak = LineBreak.Simple,
): TextLayoutResult = measure(
    AnnotatedString(text),
    style = TextStyle(
        fontFamily = Nunito, fontSize = groesse.sp, fontWeight = dicke, color = farbe,
        textAlign = TextAlign.Center, letterSpacing = abstand.em, lineHeight = hoehe.sp, lineBreak = umbruch,
    ),
    overflow = TextOverflow.Ellipsis,
    maxLines = zeilen,
    constraints = Constraints.fixedWidth(breite.toInt()),
    density = EINS,
)

private fun DrawScope.texte(k: Karte, messer: TextMeasurer, f: Farben, oben: Float) {
    var y = oben
    val kopf = messer.zeile(k.ueberschrift.uppercase(), 14f, FontWeight.ExtraBold, f.ueberschrift, 340f, abstand = 0.14f)
    drawText(kopf, topLeft = Offset((W - 340f) / 2f, y))
    y += kopf.size.height + 2f

    // Name so groß wie möglich, auf einer Zeile
    val name = k.name.ifBlank { " " }
    var groesse = 62f
    var namenZeile: TextLayoutResult
    while (true) {
        namenZeile = messer.measure(
            AnnotatedString(name),
            style = TextStyle(fontFamily = Nunito, fontSize = groesse.sp, fontWeight = FontWeight.ExtraBold, color = f.name, letterSpacing = (-0.02).em),
            softWrap = false,
            density = EINS,
        )
        if (namenZeile.size.width <= 350 || groesse <= 30f) break
        groesse -= 2f
    }
    namenZeile = messer.zeile(name, groesse, FontWeight.ExtraBold, f.name, 360f, abstand = -0.02f, hoehe = groesse * 1.15f)
    drawText(namenZeile, topLeft = Offset(20f, y))
    y += namenZeile.size.height + 8f

    // Text darunter, kleiner wenn er lang ist; „Von …“ steht unten fest
    val vonOben = H - 46f
    val platz = vonOben - y - 10f
    var t = 19f
    var textZeile = messer.zeile(k.text, t, FontWeight.SemiBold, f.text, 320f, zeilen = 6, hoehe = t * 1.35f)
    while ((textZeile.size.height > platz || textZeile.hasVisualOverflow) && t > 13f) {
        t -= 1f
        textZeile = messer.zeile(k.text, t, FontWeight.SemiBold, f.text, 320f, zeilen = 6, hoehe = t * 1.35f)
    }
    drawText(textZeile, topLeft = Offset(40f, y))

    if (k.von.isNotBlank()) {
        val von = messer.measure(
            AnnotatedString("Von ${k.von.trim()}"),
            style = TextStyle(fontFamily = Nunito, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = f.von),
            softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis,
            constraints = Constraints(maxWidth = 300), density = EINS,
        )
        drawText(von, topLeft = Offset((W - von.size.width) / 2f, vonOben))
    }
}

// ---------------- Bausteine ----------------

internal fun herzPfad(m: Offset, r: Float): Path = Path().apply {
    moveTo(m.x, m.y + r * 0.9f)
    cubicTo(m.x - r * 1.6f, m.y - r * 0.1f, m.x - r * 0.9f, m.y - r * 1.3f, m.x, m.y - r * 0.45f)
    cubicTo(m.x + r * 0.9f, m.y - r * 1.3f, m.x + r * 1.6f, m.y - r * 0.1f, m.x, m.y + r * 0.9f)
    close()
}

/** Vierzackiger Funkelstern. */
internal fun DrawScope.funkeln(m: Offset, r: Float, farbe: Color) {
    val p = Path().apply {
        moveTo(m.x, m.y - r)
        quadraticTo(m.x, m.y, m.x + r, m.y)
        quadraticTo(m.x, m.y, m.x, m.y + r)
        quadraticTo(m.x, m.y, m.x - r, m.y)
        quadraticTo(m.x, m.y, m.x, m.y - r)
        close()
    }
    drawPath(p, farbe)
}

internal fun DrawScope.ballon(m: Offset, rx: Float, ry: Float, farbe: Color, schnurBis: Offset?) {
    schnurBis?.let { z ->
        val start = Offset(m.x, m.y + ry + 6f)
        val p = Path().apply {
            moveTo(start.x, start.y)
            val mitte = Offset((start.x + z.x) / 2f, (start.y + z.y) / 2f)
            quadraticTo(start.x - 10f, mitte.y - 10f, mitte.x, mitte.y)
            quadraticTo(z.x + 10f, mitte.y + 12f, z.x, z.y)
        }
        drawPath(p, Color(0x66554433), style = Stroke(1.4f))
    }
    // Knoten
    val knoten = Path().apply {
        moveTo(m.x, m.y + ry - 2f)
        lineTo(m.x - 5f, m.y + ry + 7f)
        lineTo(m.x + 5f, m.y + ry + 7f)
        close()
    }
    drawPath(knoten, farbe)
    drawOval(
        Brush.radialGradient(listOf(farbe.heller(0.25f), farbe, farbe.dunkler(0.18f)), center = Offset(m.x - rx * 0.3f, m.y - ry * 0.35f), radius = ry * 1.4f),
        topLeft = Offset(m.x - rx, m.y - ry), size = Size(rx * 2, ry * 2),
    )
    // Glanz
    rotate(-25f, pivot = Offset(m.x - rx * 0.42f, m.y - ry * 0.42f)) {
        drawOval(Color.White.copy(alpha = 0.45f), topLeft = Offset(m.x - rx * 0.55f, m.y - ry * 0.62f), size = Size(rx * 0.26f, ry * 0.42f))
    }
}

internal fun Color.heller(a: Float) = Color(red + (1 - red) * a, green + (1 - green) * a, blue + (1 - blue) * a, alpha)
internal fun Color.dunkler(a: Float) = Color(red * (1 - a), green * (1 - a), blue * (1 - a), alpha)

internal fun DrawScope.konfettiStueck(r: Random, x: Float, y: Float, farbe: Color, gross: Float = 1f) {
    when (r.nextInt(3)) {
        0 -> rotate(r.nextFloat() * 180f, pivot = Offset(x, y)) {
            drawRoundRect(farbe, Offset(x - 5f * gross, y - 2.2f * gross), Size(10f * gross, 4.4f * gross), CornerRadius(1.5f))
        }
        1 -> drawCircle(farbe, 3.2f * gross, Offset(x, y))
        else -> {
            val p = Path().apply {
                moveTo(x - 7f * gross, y)
                quadraticTo(x - 3.5f * gross, y - 5f * gross, x, y)
                quadraticTo(x + 3.5f * gross, y + 5f * gross, x + 7f * gross, y)
            }
            rotate(r.nextFloat() * 180f, pivot = Offset(x, y)) {
                drawPath(p, farbe, style = Stroke(2.2f * gross, cap = StrokeCap.Round))
            }
        }
    }
}

internal fun DrawScope.geschenk(m: Offset, b: Float, kiste: Color, band: Color) {
    val h = b * 0.8f
    // Kiste und Deckel
    drawRoundRect(kiste, Offset(m.x - b / 2f, m.y - h / 2f + b * 0.12f), Size(b, h - b * 0.12f), CornerRadius(6f))
    drawRoundRect(kiste.heller(0.15f), Offset(m.x - b / 2f - 6f, m.y - h / 2f - 2f), Size(b + 12f, b * 0.22f), CornerRadius(6f))
    drawRect(band, Offset(m.x - b * 0.08f, m.y - h / 2f - 2f), Size(b * 0.16f, h + 2f))
    drawRect(band, Offset(m.x - b / 2f, m.y + b * 0.06f), Size(b, b * 0.12f))
    // Schleife
    val oben = Offset(m.x, m.y - h / 2f - 2f)
    rotate(-35f, pivot = oben) { drawOval(band, Offset(oben.x - b * 0.42f, oben.y - b * 0.14f), Size(b * 0.42f, b * 0.24f), style = Stroke(b * 0.07f)) }
    rotate(35f, pivot = oben) { drawOval(band, Offset(oben.x, oben.y - b * 0.14f), Size(b * 0.42f, b * 0.24f), style = Stroke(b * 0.07f)) }
    drawCircle(band, b * 0.07f, oben)
}

internal fun DrawScope.blume(m: Offset, r: Float, blatt: Color, mitte: Color, blaetter: Int = 6, drehung: Float = 0f) {
    for (i in 0 until blaetter) {
        val w = drehung + i * 360f / blaetter
        val rad = w * PI.toFloat() / 180f
        val c = Offset(m.x + cos(rad) * r * 0.62f, m.y + sin(rad) * r * 0.62f)
        rotate(w, pivot = c) {
            drawOval(blatt, Offset(c.x - r * 0.52f, c.y - r * 0.34f), Size(r * 1.04f, r * 0.68f))
        }
    }
    drawCircle(mitte, r * 0.36f, m)
    drawCircle(mitte.dunkler(0.15f), r * 0.36f, m, style = Stroke(1.2f))
}

internal fun DrawScope.blattGruen(m: Offset, laenge: Float, winkel: Float, farbe: Color) {
    rotate(winkel, pivot = m) {
        val p = Path().apply {
            moveTo(m.x, m.y)
            quadraticTo(m.x + laenge * 0.5f, m.y - laenge * 0.32f, m.x + laenge, m.y)
            quadraticTo(m.x + laenge * 0.5f, m.y + laenge * 0.32f, m.x, m.y)
            close()
        }
        drawPath(p, farbe)
        drawLine(farbe.dunkler(0.2f), m, Offset(m.x + laenge * 0.85f, m.y), 1f)
    }
}

// ---------------- Designs ----------------

private fun DrawScope.ballons(t: Float): Farben {
    drawRect(Brush.verticalGradient(listOf(Color(0xFFFFF8EE), Color(0xFFFBE9D9))), size = Size(W, H))
    val r = Random(7)
    // kleine Punkte wie Konfetti im Hintergrund
    repeat(40) {
        val x = r.nextFloat() * W
        val y = r.nextFloat() * 250f
        drawCircle(Bunt[r.nextInt(Bunt.size)].copy(alpha = 0.25f), 2f + r.nextFloat() * 2.5f, Offset(x, y))
    }
    val bund = Offset(200f, 246f)
    val liste = listOf(
        Triple(Offset(92f, 128f), Size(40f, 50f), Orange),
        Triple(Offset(306f, 124f), Size(40f, 50f), Rosa),
        Triple(Offset(150f, 84f), Size(46f, 57f), Petrol),
        Triple(Offset(252f, 80f), Size(46f, 57f), Gelb),
        Triple(Offset(200f, 138f), Size(42f, 52f), Blau),
    )
    val schwebend = liste.mapIndexed { i, (m, g, f) -> Triple(Offset(m.x + welle(t, i * 0.21f) * 4f, m.y + welle(t, i * 0.37f + 0.25f) * 6f), g, f) }
    schwebend.forEach { (m, g, _) -> ballon(m, g.width, g.height, Color.Transparent, bund) }
    schwebend.forEach { (m, g, f) -> ballon(m, g.width, g.height, f, null) }
    // Schleife am Bund
    rotate(-30f, pivot = bund) { drawOval(Rosa, Offset(bund.x - 14f, bund.y - 4f), Size(14f, 8f)) }
    rotate(30f, pivot = bund) { drawOval(Rosa, Offset(bund.x, bund.y - 4f), Size(14f, 8f)) }
    funkeln(Offset(48f, 60f), 9f * blinken(t, 0f), Gelb)
    funkeln(Offset(356f, 52f), 7f * blinken(t, 0.5f), Orange)
    funkeln(Offset(352f, 214f), 6f, Petrol.copy(alpha = 0.6f))
    return Farben(Color(0xFFB0611F), Petrol, Color(0xFF3B3F3D), Color(0xFFB0611F))
}

private fun DrawScope.konfetti(alter: Int?, messer: TextMeasurer, t: Float): Farben {
    drawRect(Brush.linearGradient(listOf(Color(0xFF23786A), Color(0xFF123F38)), start = Offset.Zero, end = Offset(W, H)), size = Size(W, H))
    val farben = listOf(Gelb, Rosa, Orange, Color(0xFF8FE0CF), Color.White, Color(0xFFB9A2F0))
    repeat(120) { i ->
        val r = Random(1100 + i) // eigenes Glück für jedes Stück, damit beim Fallen nichts flackert
        val x = r.nextFloat() * W
        val y = (r.nextFloat() + t) % 1f * (H + 20f) - 10f
        // Hinter dem Text nur wenige, blasse Stücke, weich ausgeblendet
        val hinten = if (x in 20f..380f) ((y - 215f) / 30f).coerceIn(0f, 1f) else 0f
        val deckung = 0.9f + ((if (i % 8 == 0) 0.3f else 0f) - 0.9f) * hinten
        konfettiStueck(r, x, y, farben[i % farben.size].copy(alpha = deckung), 0.8f + r.nextFloat() * 0.7f)
    }
    // Luftschlangen aus den Ecken
    listOf(Triple(Offset(-10f, 30f), 1f, Rosa), Triple(Offset(W + 10f, 40f), -1f, Gelb)).forEach { (start, rtg, farbe) ->
        val p = Path().apply {
            moveTo(start.x, start.y)
            cubicTo(start.x + rtg * 60f, start.y + 70f, start.x + rtg * 20f, start.y + 110f, start.x + rtg * 80f, start.y + 150f)
            cubicTo(start.x + rtg * 110f, start.y + 165f, start.x + rtg * 70f, start.y + 180f, start.x + rtg * 95f, start.y + 190f)
        }
        drawPath(p, farbe, style = Stroke(4f, cap = StrokeCap.Round))
    }
    val m = Offset(200f, 138f)
    drawCircle(Color.White.copy(alpha = 0.08f), 96f, m)
    drawCircle(Color(0xFFFFD27A), 74f, m)
    if (alter != null) {
        val zahl = messer.measure(
            AnnotatedString(alter.toString()),
            style = TextStyle(fontFamily = Nunito, fontSize = (if (alter >= 100) 62 else 80).sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF123F38)),
            softWrap = false, density = EINS,
        )
        drawText(zahl, topLeft = Offset(m.x - zahl.size.width / 2f, m.y - zahl.size.height / 2f))
    } else {
        geschenk(Offset(m.x, m.y + 6f), 70f, Color(0xFF23786A), Rosa)
    }
    funkeln(Offset(m.x + 82f, m.y - 60f), 11f * blinken(t, 0f), Color.White)
    funkeln(Offset(m.x - 86f, m.y + 50f), 8f, Color(0xFFFFD27A))
    return Farben(Color(0xFFFFD27A), Color.White, Color(0xFFE6F2EF), Color(0xFFFFD27A))
}

private fun DrawScope.torte(alter: Int?, t: Float): Farben {
    drawRect(Brush.verticalGradient(listOf(Color(0xFFFFF3E7), Color(0xFFFFE0C8))), size = Size(W, H))
    val r = Random(5)
    repeat(26) {
        val x = r.nextFloat() * W
        val y = r.nextFloat() * 240f
        if (x in 100f..300f && y > 60f) return@repeat
        konfettiStueck(r, x, y, Bunt[r.nextInt(Bunt.size)].copy(alpha = 0.55f), 0.8f)
    }
    // Teller
    drawOval(Color(0x22000000), Offset(92f, 222f), Size(216f, 22f))
    drawOval(Color.White, Offset(96f, 216f), Size(208f, 24f))
    // Unterer Boden
    val unten = Rect(118f, 160f, 282f, 228f)
    drawRoundRect(Color(0xFFF2A65A), unten.topLeft, unten.size, CornerRadius(10f))
    drawRect(Color(0xFFE48F3E), Offset(unten.left, 196f), Size(unten.width, 6f))
    // Oberer Boden
    val oben = Rect(144f, 116f, 256f, 166f)
    drawRoundRect(Color(0xFFF7B9C8), oben.topLeft, oben.size, CornerRadius(10f))
    // Guss mit Tropfen
    fun guss(b: Rect, farbe: Color) {
        val p = Path().apply {
            moveTo(b.left, b.top + 10f)
            quadraticTo(b.left, b.top, b.left + 10f, b.top)
            lineTo(b.right - 10f, b.top)
            quadraticTo(b.right, b.top, b.right, b.top + 10f)
            lineTo(b.right, b.top + 16f)
            val n = 6
            val schritt = b.width / n
            for (i in n downTo 1) {
                val x0 = b.left + i * schritt
                val tiefe = if (i % 2 == 0) 26f else 16f
                quadraticTo(x0 - schritt * 0.5f, b.top + tiefe + 6f, x0 - schritt, b.top + 16f)
            }
            close()
        }
        drawPath(p, farbe)
    }
    guss(unten, Color(0xFFFFF7F0))
    guss(oben, Color.White)
    // Streusel
    repeat(18) {
        val x = unten.left + 10f + r.nextFloat() * (unten.width - 20f)
        val y = 206f + r.nextFloat() * 16f
        rotate(r.nextFloat() * 180f, pivot = Offset(x, y)) {
            drawRoundRect(Bunt[r.nextInt(Bunt.size)], Offset(x - 3f, y - 1f), Size(6f, 2.2f), CornerRadius(1f))
        }
    }
    // Kerzen: so viele wie das Alter (höchstens 10), sonst 3
    val anzahl = (alter ?: 3).coerceIn(1, 10)
    val abstand = min(18f, (oben.width - 20f) / anzahl)
    val start = 200f - abstand * (anzahl - 1) / 2f
    for (i in 0 until anzahl) {
        val x = start + i * abstand
        val farbe = Bunt[(i + 1) % Bunt.size]
        drawRoundRect(farbe, Offset(x - 3f, 84f), Size(6f, 34f), CornerRadius(2f))
        drawLine(Color.White.copy(alpha = 0.6f), Offset(x - 3f, 92f), Offset(x + 3f, 88f), 1.4f)
        drawLine(Color.White.copy(alpha = 0.6f), Offset(x - 3f, 102f), Offset(x + 3f, 98f), 1.4f)
        drawLine(Color(0xFF5A4A3A), Offset(x, 84f), Offset(x, 80f), 1f)
        flamme(Offset(x, 80f), 20f, t, i * 0.29f)
    }
    funkeln(Offset(70f, 120f), 10f * blinken(t, 0f), Gelb)
    funkeln(Offset(330f, 100f), 8f * blinken(t, 0.4f), Rosa)
    funkeln(Offset(316f, 190f), 6f, Orange)
    return Farben(Color(0xFFB5651D), Color(0xFF7A3A0C), Color(0xFF4A3426), Color(0xFFB5651D))
}

private fun DrawScope.girlande(t: Float): Farben {
    drawRect(Color(0xFFFFFCF6), size = Size(W, H))
    // feines Punktraster wie Papier
    var y = 12f
    while (y < H) {
        var x = 12f
        while (x < W) {
            drawCircle(Petrol.copy(alpha = 0.07f), 1.2f, Offset(x, y))
            x += 22f
        }
        y += 22f
    }
    fun reihe(hoehe: Float, durchhang: Float, n: Int, versatz: Int) {
        val a = Offset(-12f, hoehe)
        val b = Offset(W + 12f, hoehe)
        val k = Offset(W / 2f, hoehe + durchhang * 2f)
        fun punkt(t: Float) = Offset(
            (1 - t) * (1 - t) * a.x + 2 * (1 - t) * t * k.x + t * t * b.x,
            (1 - t) * (1 - t) * a.y + 2 * (1 - t) * t * k.y + t * t * b.y,
        )
        val schnur = Path().apply {
            moveTo(a.x, a.y)
            quadraticTo(k.x, k.y, b.x, b.y)
        }
        drawPath(schnur, Color(0xFF8A7A66), style = Stroke(1.6f))
        for (i in 0 until n) {
            val t0 = (i + 0.12f) / n
            val t1 = (i + 0.88f) / n
            val p0 = punkt(t0)
            val p1 = punkt(t1)
            val mitte = Offset((p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f + 40f) + Offset(welle(t, i * 0.13f + versatz * 0.2f) * 5f, 0f)
            val wimpel = Path().apply {
                moveTo(p0.x, p0.y)
                lineTo(p1.x, p1.y)
                lineTo(mitte.x, mitte.y)
                close()
            }
            val farbe = Bunt[(i + versatz) % Bunt.size]
            drawPath(wimpel, farbe)
            // heller Streifen
            drawPath(Path().apply {
                moveTo(p0.x + (p1.x - p0.x) * 0.25f, p0.y + (p1.y - p0.y) * 0.25f + 6f)
                lineTo(p0.x + (p1.x - p0.x) * 0.75f, p0.y + (p1.y - p0.y) * 0.75f + 6f)
            }, Color.White.copy(alpha = 0.35f), style = Stroke(2f))
        }
    }
    reihe(18f, 26f, 8, 0)
    reihe(84f, 22f, 7, 3)
    val r = Random(3)
    repeat(9) {
        val x = 30f + r.nextFloat() * 340f
        val yy = 150f + r.nextFloat() * 60f
        funkeln(Offset(x, yy), (4f + r.nextFloat() * 6f) * blinken(t, it * 0.37f), Bunt[r.nextInt(Bunt.size)].copy(alpha = 0.8f))
    }
    return Farben(Petrol, Color(0xFFD9620F), Color(0xFF3B3F3D), Petrol)
}

private fun DrawScope.sterne(t: Float): Farben {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF18213B), Color(0xFF2B2A5E), Color(0xFF3B2F6B))), size = Size(W, H))
    val r = Random(21)
    repeat(110) {
        val x = r.nextFloat() * W
        val y = r.nextFloat() * H
        val imText = x in 20f..380f && y in 230f..490f
        drawCircle(Color.White.copy(alpha = (0.25f + r.nextFloat() * 0.6f) * (if (imText) 0.35f else 1f) * (0.55f + 0.45f * blinken(t, it * 0.31f))), 0.5f + r.nextFloat() * 1.4f, Offset(x, y))
    }
    val gold = Color(0xFFF6C667)
    // Mond
    val m = Offset(300f, 100f)
    drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = 0.25f), Color.Transparent), center = m, radius = 90f), 90f, m)
    val mond = Path().apply {
        op(
            Path().apply { addOval(Rect(m, 46f)) },
            Path().apply { addOval(Rect(Offset(m.x + 20f, m.y - 14f), 40f)) },
            PathOperation.Difference,
        )
    }
    drawPath(mond, gold)
    // Funkelsterne
    listOf(Offset(70f, 70f) to 12f, Offset(140f, 150f) to 8f, Offset(210f, 50f) to 7f, Offset(56f, 200f) to 6f, Offset(350f, 200f) to 9f, Offset(240f, 190f) to 5f)
        .forEachIndexed { i, (p, g) -> funkeln(p, g * blinken(t, i * 0.29f), gold) }
    // Sternschnuppe
    drawLine(
        Brush.linearGradient(listOf(Color.Transparent, Color.White), start = Offset(90f, 100f), end = Offset(170f, 70f)),
        Offset(90f, 100f), Offset(170f, 70f), 2f, cap = StrokeCap.Round,
    )
    funkeln(Offset(172f, 69f), 5f, Color.White)
    return Farben(gold, Color.White, Color(0xFFDADDF2), gold)
}

private fun DrawScope.blumen(t: Float): Farben {
    drawRect(Brush.verticalGradient(listOf(Color(0xFFEFF5EC), Color(0xFFFAF4EA))), size = Size(W, H))
    val gruen = Color(0xFF79A86F)
    val gruenHell = Color(0xFFA6C98F)
    // Kranz als Bogen oben
    val mitte = Offset(200f, 250f)
    val radius = 170f
    val bogen = Path().apply { arcTo(Rect(mitte, radius), 200f, 140f, true) }
    drawPath(bogen, gruen.copy(alpha = 0.7f), style = Stroke(2f))
    val r = Random(9)
    for (i in 0..16) {
        val w = (200f + i * 140f / 16f) * PI.toFloat() / 180f
        val p = Offset(mitte.x + cos(w) * radius, mitte.y + sin(w) * radius)
        val grad = w * 180f / PI.toFloat()
        blattGruen(p, 22f + r.nextFloat() * 8f, grad + 90f + 35f + welle(t, i * 0.11f) * 4f, if (i % 2 == 0) gruen else gruenHell)
        blattGruen(p, 20f + r.nextFloat() * 8f, grad - 90f - 35f, if (i % 2 == 0) gruenHell else gruen)
    }
    val blueten = listOf(Rosa, Color(0xFFF4A261), Color(0xFFF4C95D), Color(0xFFB39DDB), Color.White, Rosa, Color(0xFFF4A261))
    for (i in 0 until 7) {
        val w = (208f + i * 124f / 6f) * PI.toFloat() / 180f
        val p = Offset(mitte.x + cos(w) * radius, mitte.y + sin(w) * radius)
        val g = if (i == 3) 26f else if (i % 2 == 0) 20f else 16f
        val farbe = blueten[i]
        blume(p, g, farbe, if (farbe == Color.White) Color(0xFFF4C95D) else Color(0xFFFFF1C9), blaetter = if (i % 2 == 0) 6 else 5, drehung = i * 17f + welle(t, i * 0.17f) * 9f)
    }
    // kleine Beeren
    repeat(12) {
        val w = (205f + r.nextFloat() * 130f) * PI.toFloat() / 180f
        val p = Offset(mitte.x + cos(w) * (radius + 14f * (r.nextFloat() - 0.5f) * 2f), mitte.y + sin(w) * (radius + 14f * (r.nextFloat() - 0.5f) * 2f))
        drawCircle(Rosa.copy(alpha = 0.6f), 2.6f, p)
    }
    // Ecke unten
    blume(Offset(30f, 478f), 18f, Rosa.copy(alpha = 0.5f), Color(0xFFFFF1C9))
    blume(Offset(374f, 482f), 16f, Color(0xFFF4C95D).copy(alpha = 0.6f), Color.White)
    return Farben(Color(0xFF5A7D52), Color(0xFF2F5D3A), Color(0xFF3B3F3D), Color(0xFF5A7D52))
}
