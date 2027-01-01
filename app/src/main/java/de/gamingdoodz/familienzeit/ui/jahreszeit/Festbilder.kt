package de.gamingdoodz.familienzeit.ui.jahreszeit

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/*
 * Bilder und Bewegung der Feste: Geburtstag, Karneval, Valentinstag, Ostern, Halloween.
 * Wie überall hinter den Karten kommen alle Farben aus [Zart], damit Text darauf lesbar bleibt.
 */

/** Fröhliche Farben für Ballons, Wimpel, Konfetti und Eier: hell und dunkel. */
private val buntHell = listOf(0xFFF0719E, 0xFFF4B52E, 0xFF3FBFAE, 0xFF5E9CE8, 0xFFA97FE3, 0xFFF08A4B)
private val buntDunkel = listOf(0xFFE07AA0, 0xFFD9AE45, 0xFF4FB5A6, 0xFF6C9FE0, 0xFFA588DB, 0xFFDB8A58)

/** Ohne Durchsicht, für das stille Bild. */
private fun bunt(i: Int, f: Zart): Color = f.deckend(buntHell[i % buntHell.size], buntDunkel[i % buntDunkel.size])

/** Durchsichtig, für alles, was vorbeizieht. */
private fun buntZart(i: Int, f: Zart, kraft: Float): Color =
    f.wahl(buntHell[i % buntHell.size], buntDunkel[i % buntDunkel.size]).let { it.copy(alpha = it.alpha * kraft) }

private fun welle(w: Float): Float = sin(w * 2f * PI.toFloat())

// ---------------- Geburtstag ----------------

internal fun DrawScope.geburtstag(f: Zart, oben: Float) {
    val dp = density
    himmel(f.wahl(0xFFC9F0EC, 0xFF1C4A50), oben)
    wimpelkette(oben, f)
    huegel(64f, 380f, 0.8f, f.deckend(0xFFFFE3C4, 0xFF263B40))
    // Zwischen Geschenken stehen Torten, an manchen Päckchen hängen Ballons
    val boden = f.deckend(0xFFFBD0D9, 0xFF35343F)
    reihe(66f) { i, x ->
        val fuss = size.height - (25f + 5f * zufall(i)) * dp
        if (i % 3 == 1) {
            torte(Offset(x, fuss), 21f * dp, f)
        } else {
            val b = (22f + 8f * zufall(i + 2)) * dp
            if (i % 3 == 0) {
                listOf(-13f, 12f, 0f).forEachIndexed { n, seite ->
                    val ort = Offset(x + seite * dp, fuss - b - (34f + 10f * zufall(i + n) + if (n == 2) 15f else 0f) * dp)
                    ballon(ort, 9.5f * dp, bunt(i + n * 2 + 1, f), schnurBis = Offset(x, fuss - b), schnur = f.deckend(0xFFB9AFA6, 0xFF7C868A))
                }
            }
            geschenk(Offset(x, fuss), b, bunt(i + 3, f), bunt(i + 1, f))
        }
    }
    huegel(28f, 300f, 2.1f, boden)
}

/** Bunte Wimpel ganz oben, in Bögen über die ganze Breite. */
private fun DrawScope.wimpelkette(oben: Float, f: Zart) {
    val dp = density
    val boegen = (size.width / (150f * dp)).toInt().coerceAtLeast(2)
    val breit = size.width / boegen
    val hoch = oben * 0.3f
    val tief = maxOf(oben - hoch, 8f * dp)
    val band = f.deckend(0xFFBFA98F, 0xFF6F7E82)
    val je = 6
    repeat(boegen) { b ->
        val links = b * breit
        fun ort(t: Float) = Offset(links + breit * t, hoch + 2 * (1 - t) * t * tief)
        for (i in 0 until je) {
            val a = ort((i + 0.14f) / je)
            val z = ort((i + 0.86f) / je)
            drawPath(
                Path().apply { moveTo(a.x, a.y); lineTo(z.x, z.y); lineTo((a.x + z.x) / 2, (a.y + z.y) / 2 + 17f * dp); close() },
                bunt(b * je + i, f),
            )
        }
        drawPath(
            Path().apply { moveTo(links, hoch); quadraticTo(links + breit / 2, hoch + tief, links + breit, hoch) },
            band, style = Stroke(1.6f * dp, cap = StrokeCap.Round),
        )
    }
}

/** Ballon mit Knoten, Glanz und auf Wunsch einer Schnur nach unten. */
private fun DrawScope.ballon(m: Offset, r: Float, farbe: Color, schnurBis: Offset?, schnur: Color) {
    val knoten = Offset(m.x, m.y + r * 1.2f)
    schnurBis?.let {
        drawPath(
            Path().apply { moveTo(knoten.x, knoten.y); quadraticTo(knoten.x + (it.x - knoten.x) * 0.2f, (knoten.y + it.y) / 2, it.x, it.y) },
            schnur, style = Stroke(1.1f * density, cap = StrokeCap.Round),
        )
    }
    // Ballon und Knoten als eine Form, sonst wäre die Überlappung bei zarten Farben dunkler
    drawPath(
        Path().apply {
            moveTo(m.x, m.y - r * 1.15f)
            cubicTo(m.x + r * 1.3f, m.y - r * 1.15f, m.x + r * 1.15f, m.y + r * 0.55f, m.x + r * 0.08f, m.y + r * 1.15f)
            lineTo(m.x + r * 0.2f, m.y + r * 1.36f)
            lineTo(m.x - r * 0.2f, m.y + r * 1.36f)
            lineTo(m.x - r * 0.08f, m.y + r * 1.15f)
            cubicTo(m.x - r * 1.15f, m.y + r * 0.55f, m.x - r * 1.3f, m.y - r * 1.15f, m.x, m.y - r * 1.15f)
            close()
        },
        farbe,
    )
    rotate(24f, m) { drawOval(Color.White.copy(alpha = 0.45f * farbe.alpha), Offset(m.x - r * 0.62f, m.y - r * 0.72f), Size(r * 0.3f, r * 0.6f)) }
}

/** Päckchen mit Deckel, Band und Schleife. Reicht unter [fuss] bis ganz nach unten, der Hügel davor verdeckt den Rest. */
private fun DrawScope.geschenk(fuss: Offset, b: Float, kiste: Color, band: Color) {
    val h = b * 0.86f
    val ecke = CornerRadius(b * 0.08f)
    drawRoundRect(kiste, Offset(fuss.x - b * 0.46f, fuss.y - h), Size(b * 0.92f, size.height - fuss.y + h), ecke)
    drawRect(band, Offset(fuss.x - b * 0.08f, fuss.y - h), Size(b * 0.16f, size.height - fuss.y + h))
    drawRoundRect(kiste, Offset(fuss.x - b * 0.54f, fuss.y - h - b * 0.1f), Size(b * 1.08f, b * 0.24f), ecke)
    drawRoundRect(Color.White.copy(alpha = 0.28f), Offset(fuss.x - b * 0.54f, fuss.y - h - b * 0.1f), Size(b * 1.08f, b * 0.24f), ecke)
    drawRect(band, Offset(fuss.x - b * 0.08f, fuss.y - h - b * 0.1f), Size(b * 0.16f, b * 0.24f))
    val knoten = Offset(fuss.x, fuss.y - h - b * 0.12f)
    listOf(-1f, 1f).forEach { s ->
        rotate(s * 28f, knoten) {
            drawOval(band, Offset(if (s < 0) knoten.x - b * 0.36f else knoten.x, knoten.y - b * 0.11f), Size(b * 0.36f, b * 0.22f), style = Stroke(b * 0.08f))
        }
    }
}

/** Zweistöckige Torte mit Guss und drei Kerzen. */
private fun DrawScope.torte(fuss: Offset, b: Float, f: Zart) {
    val teig = f.deckend(0xFFF7C9A0, 0xFF8A6650)
    val guss = f.deckend(0xFFFFFFFF, 0xFFC9B8BE)
    fun stock(breit: Float, unten: Float, hoch: Float, farbe: Color) {
        val o = fuss.y - unten - hoch
        drawRoundRect(farbe, Offset(fuss.x - breit, o), Size(breit * 2, (if (unten == 0f) size.height - fuss.y else b * 0.1f) + hoch), CornerRadius(b * 0.14f))
        // Guss mit Nasen, die unterschiedlich weit herunterlaufen
        drawRoundRect(guss, Offset(fuss.x - breit, o), Size(breit * 2, hoch * 0.34f), CornerRadius(b * 0.14f))
        val nasen = 6
        repeat(nasen) { i ->
            val w = breit * 2 / nasen
            drawRoundRect(guss, Offset(fuss.x - breit + i * w + w * 0.12f, o + hoch * 0.1f), Size(w * 0.76f, hoch * (0.38f + 0.3f * zufall(i + 3))), CornerRadius(w * 0.38f))
        }
    }
    val unten = b * 0.62f
    val oberer = b * 0.52f
    stock(b, 0f, unten, teig)
    stock(b * 0.62f, unten, oberer, bunt(0, f))
    for (i in -1..1) {
        val x = fuss.x + i * b * 0.34f
        val docht = fuss.y - unten - oberer
        drawLine(bunt(i + 3, f), Offset(x, docht), Offset(x, docht - b * 0.36f), b * 0.1f, StrokeCap.Round)
        drawOval(f.deckend(0xFFFFC23C, 0xFFE8BD55), Offset(x - b * 0.09f, docht - b * 0.72f), Size(b * 0.18f, b * 0.3f))
    }
}

/** Ballons steigen gemächlich auf und schaukeln dabei. */
internal fun DrawScope.ballonFlug(t: Treibgut, schaukeln: Float, f: Zart, kraft: Float) {
    val r = (11f + 7f * t.groesse) * density
    rotate(schaukeln * 6f, Offset.Zero) {
        ballon(Offset.Zero, r, buntZart(t.nr, f, kraft), Offset(schaukeln * r * 0.5f, r * 3.2f), f.wahl(0xFF9A8F86, 0xFF9AA6AA).let { it.copy(alpha = it.alpha * 0.6f * kraft) })
    }
}

// ---------------- Karneval ----------------

internal fun DrawScope.karneval(f: Zart, oben: Float) {
    val dp = density
    himmel(f.wahl(0xFFFFE27A, 0xFF4A2A66), oben)
    // Konfetti am Himmel, oben dicht, nach unten immer weniger
    reihe(17f) { i, x ->
        val y = (oben + 150f * dp) * zufall(i * 3 + 1).let { it * it }
        translate(x, y) { konfetti(i, 3.6f * dp, bunt(i, f)) }
    }
    // Luftschlangen hängen von oben herein, rechts neben dem Titel
    listOf(Triple(24f, 58f, 0), Triple(58f, 26f, 1), Triple(100f, 38f, 3), Triple(146f, 20f, 4)).forEach { (rechts, lang, i) ->
        luftschlange(Offset(size.width - rechts * dp, -4f * dp), oben + lang * dp, bunt(i, f))
    }
    huegel(66f, 330f, 0.5f, f.deckend(0xFFC7D8FA, 0xFF2C3B72))
    reihe(72f) { i, x ->
        val fuss = Offset(x, size.height - (24f + 8f * zufall(i)) * dp)
        when (i % 3) {
            0 -> narrenkappe(fuss, 25f * dp, f)
            1 -> partyhut(fuss, 17f * dp, bunt(i + 1, f), bunt(i + 4, f), 9f)
            else -> partyhut(fuss, 14f * dp, bunt(i + 2, f), bunt(i + 5, f), -11f)
        }
    }
    huegel(30f, 260f, 2.4f, f.deckend(0xFFFFDF83, 0xFF4B3A6E))
    reihe(11f) { i, x -> translate(x, size.height - (3f + 19f * zufall(i * 5)) * dp) { konfetti(i + 2, 2.8f * dp, bunt(i * 2 + i / 3, f)) } }
}

/** Ein Schnipsel: Punkt, Streifen oder Kringel. */
private fun DrawScope.konfetti(i: Int, r: Float, farbe: Color) {
    rotate(i * 47f, Offset.Zero) {
        when (i % 3) {
            0 -> drawCircle(farbe, r * 0.75f, Offset.Zero)
            1 -> drawRoundRect(farbe, Offset(-r * 1.2f, -r * 0.5f), Size(r * 2.4f, r), CornerRadius(r * 0.3f))
            else -> drawPath(
                Path().apply { moveTo(-r * 1.4f, 0f); quadraticTo(-r * 0.7f, -r * 1.1f, 0f, 0f); quadraticTo(r * 0.7f, r * 1.1f, r * 1.4f, 0f) },
                farbe, style = Stroke(r * 0.55f, cap = StrokeCap.Round),
            )
        }
    }
}

/** Geringelte Papierschlange, von [von] senkrecht nach unten. */
private fun DrawScope.luftschlange(von: Offset, lang: Float, farbe: Color) {
    val form = Path().apply { moveTo(von.x, von.y) }
    val weit = 6f * density
    val ring = 13f * density
    var y = von.y
    while (y < von.y + lang) {
        // Jede Windung schlägt eine kleine Schlaufe
        form.cubicTo(von.x + weit * 1.9f, y + ring * 0.1f, von.x + weit * 1.9f, y + ring * 0.95f, von.x, y + ring * 0.8f)
        form.cubicTo(von.x - weit * 1.5f, y + ring * 0.65f, von.x - weit * 1.2f, y + ring * 0.75f, von.x, y + ring)
        y += ring
    }
    drawPath(form, farbe, style = Stroke(2.4f * density, cap = StrokeCap.Round))
}

/** Spitzer Hut mit Punkten und Bommel. */
private fun DrawScope.partyhut(fuss: Offset, b: Float, farbe: Color, zier: Color, grad: Float) = rotate(grad, fuss) {
    val h = b * 2f
    val hut = Path().apply {
        moveTo(fuss.x, fuss.y - h); lineTo(fuss.x + b * 0.72f, fuss.y); quadraticTo(fuss.x, fuss.y + b * 0.28f, fuss.x - b * 0.72f, fuss.y); close()
    }
    drawPath(hut, farbe)
    clipPath(hut) {
        listOf(Offset(-0.1f, -1.35f), Offset(0.2f, -0.85f), Offset(-0.3f, -0.72f), Offset(0.05f, -0.3f), Offset(0.52f, -0.28f), Offset(-0.5f, -0.18f)).forEach {
            drawCircle(zier, b * 0.12f, fuss + it * b)
        }
    }
    drawCircle(zier, b * 0.24f, Offset(fuss.x, fuss.y - h))
}

/** Narrenkappe mit drei Zipfeln und Schellen. */
private fun DrawScope.narrenkappe(fuss: Offset, b: Float, f: Zart) {
    fun p(x: Float, y: Float) = Offset(fuss.x + x * b, fuss.y + y * b)
    fun zipfel(farbe: Color, spitze: Offset, a: Offset, z: Offset, ka: Offset, kz: Offset) = drawPath(
        Path().apply { moveTo(a.x, a.y); quadraticTo(ka.x, ka.y, spitze.x, spitze.y); quadraticTo(kz.x, kz.y, z.x, z.y); close() }, farbe,
    )
    zipfel(bunt(0, f), p(-1.05f, -0.42f), p(-0.55f, -0.1f), p(0.1f, -0.1f), p(-0.72f, -1.0f), p(-0.2f, -1.15f).let { Offset(it.x - b * 0.1f, it.y) })
    zipfel(bunt(3, f), p(1.05f, -0.42f), p(0.55f, -0.1f), p(-0.1f, -0.1f), p(0.72f, -1.0f), p(0.3f, -1.15f))
    zipfel(bunt(1, f), p(0f, -1.35f), p(-0.34f, -0.1f), p(0.34f, -0.1f), p(-0.24f, -0.75f), p(0.24f, -0.75f))
    drawRoundRect(bunt(2, f), p(-0.62f, -0.2f), Size(b * 1.24f, b * 0.3f), CornerRadius(b * 0.12f))
    val schelle = f.deckend(0xFFEBB32B, 0xFFE0BE5C)
    listOf(p(-1.05f, -0.36f), p(1.05f, -0.36f), p(0f, -1.4f)).forEach { drawCircle(schelle, b * 0.13f, it) }
}

/** Konfetti fällt und trudelt, dabei wird es scheinbar schmaler und breiter. */
internal fun DrawScope.konfettiFall(t: Treibgut, zeit: Float, f: Zart, kraft: Float) {
    val dreh = abs(welle(zeit * (0.35f + 0.3f * t.tempo) + t.phase))
    scale(1f, 0.25f + 0.75f * dreh, Offset.Zero) { konfetti(t.nr, (3.4f + 1.6f * t.groesse) * density, buntZart(t.nr + t.nr / 6, f, kraft)) }
}

// ---------------- Valentinstag ----------------

private val herzenHell = listOf(0xFFE8527C, 0xFFF28AA8, 0xFFD96BA8)
private val herzenDunkel = listOf(0xFFD8567C, 0xFFE08AA4, 0xFFC071A2)

internal fun DrawScope.valentinstag(f: Zart, oben: Float) {
    val dp = density
    himmel(f.wahl(0xFFFFC9D6, 0xFF5E2440), oben)
    // Herzen an einer Schnur, vom rechten Rand bis neben den Titel
    val faden = f.deckend(0xFFD9A3AE, 0xFF8A5A6C)
    listOf(Triple(22f, 30f, 8f), Triple(56f, 12f, 10f), Triple(92f, 22f, 7f), Triple(126f, 8f, 8.5f), Triple(154f, 18f, 5.5f)).forEachIndexed { i, (rechts, lang, r) ->
        val x = size.width - rechts * dp
        val y = oben * 0.55f + lang * dp
        drawLine(faden, Offset(x, 0f), Offset(x, y - r * 0.4f * dp), 1.1f * dp)
        translate(x, y) { herz(r * dp, f.deckend(herzenHell[i % 3], herzenDunkel[i % 3])) }
    }
    huegel(84f, 350f, 0.9f, f.deckend(0xFFFFDDE5, 0xFF3A2130))
    // Bäume mit Kronen aus Herzen
    reihe(70f) { i, x ->
        val fuss = size.height - (42f + 14f * zufall(i)) * dp
        val r = (14f + 8f * zufall(i + 3)) * dp
        drawLine(f.deckend(0xFFC79A8B, 0xFF7A5852), Offset(x, size.height), Offset(x, fuss - r * 0.6f), 3f * dp, StrokeCap.Round)
        translate(x, fuss - r * 1.3f) { herz(r, f.deckend(herzenHell[(i + 1) % 3], herzenDunkel[(i + 1) % 3])) }
    }
    huegel(50f, 270f, 2.5f, f.deckend(0xFFFFC7D4, 0xFF4A2A3C))
    reihe(41f) { i, x -> translate(x, size.height - (9f + 20f * zufall(i + 1)) * dp) { herz(3.6f * dp, f.deckend(0xFFFFFFFF, 0xFF7E4A62)) } }
}

/** Herz um die Mitte, [r] ist etwa die halbe Breite. */
private fun DrawScope.herz(r: Float, farbe: Color) = drawPath(
    Path().apply {
        moveTo(0f, r * 0.95f)
        cubicTo(-r * 1.55f, -r * 0.05f, -r * 0.85f, -r * 1.3f, 0f, -r * 0.45f)
        cubicTo(r * 0.85f, -r * 1.3f, r * 1.55f, -r * 0.05f, 0f, r * 0.95f)
        close()
    },
    farbe,
)

internal fun DrawScope.herzFlug(t: Treibgut, schaukeln: Float, f: Zart, kraft: Float) = rotate(schaukeln * 16f, Offset.Zero) {
    herz((5f + 6f * t.groesse) * density, f.wahl(herzenHell[t.nr % 3], herzenDunkel[t.nr % 3]).let { it.copy(alpha = it.alpha * kraft) })
}

// ---------------- Ostern ----------------

internal fun DrawScope.ostern(f: Zart, oben: Float) {
    val dp = density
    himmel(f.wahl(0xFFDCD0FA, 0xFF3A3166), oben)
    // Osterstrauß: Eier hängen an einem Zweig mit frischem Grün
    val holz = f.deckend(0xFFB59A7C, 0xFF6E6152)
    val gruen = f.deckend(0xFFA9D67E, 0xFF5F8848)
    zweig(oben, holz) { _, r -> drawOval(gruen, Offset(-r * 0.28f, -r * 1.1f), Size(r * 0.56f, r * 1.1f)) }
    listOf(Triple(30f, 22f, 0), Triple(66f, 15f, 1), Triple(104f, 20f, 3), Triple(140f, 27f, 4)).forEach { (rechts, tief, i) ->
        val ort = Offset(size.width - rechts * dp, oben + tief * dp - 8f * dp)
        drawLine(holz, Offset(ort.x, oben * 0.35f + 2f * dp), ort, 1.1f * dp)
        ei(ort + Offset(0f, 7f * dp), 11f * dp, i, f)
    }
    huegel(88f, 340f, 0.4f, f.deckend(0xFFD4EFC4, 0xFF20352C))
    // Hasen sitzen auf dem hinteren Hügel und schauen nach links oder rechts
    reihe(122f) { i, x ->
        val m = Offset(x + 34f * dp, size.height - (57f + 4f * zufall(i)) * dp)
        scale(if (i % 2 == 0) 1f else -1f, 1f, m) { hase(m, (30f + 8f * zufall(i + 1)) * dp, f) }
    }
    huegel(56f, 250f, 2.2f, f.deckend(0xFFB9E29A, 0xFF2C4A34))
    val halm = f.deckend(0xFF8FC46A, 0xFF4F7A48)
    reihe(35f) { i, x ->
        val fuss = size.height - (10f + 18f * zufall(i + 2)) * dp
        rotate(24f * zufall(i + 5) - 12f, Offset(x, fuss)) { ei(Offset(x, fuss - 7f * dp), (12f + 4f * zufall(i)) * dp, i, f) }
        // Gras vor den Eiern: sie liegen im Nest
        for (g in -3..3) {
            val gx = x + g * 3.4f * dp
            drawLine(halm, Offset(gx, fuss + 4f * dp), Offset(gx + g * 0.9f * dp, fuss - (4f + 4f * zufall(i * 7 + g + 3)) * dp), 1.7f * dp, StrokeCap.Round)
        }
    }
}

/** Bemaltes Ei, [m] ist die Mitte, [b] die Breite. */
private fun DrawScope.ei(m: Offset, b: Float, i: Int, f: Zart) {
    val h = b * 1.3f
    val form = Path().apply {
        moveTo(m.x, m.y - h / 2)
        cubicTo(m.x + b * 0.36f, m.y - h / 2, m.x + b / 2, m.y - h * 0.02f, m.x + b / 2, m.y + h * 0.14f)
        cubicTo(m.x + b / 2, m.y + h * 0.38f, m.x + b * 0.28f, m.y + h / 2, m.x, m.y + h / 2)
        cubicTo(m.x - b * 0.28f, m.y + h / 2, m.x - b / 2, m.y + h * 0.38f, m.x - b / 2, m.y + h * 0.14f)
        cubicTo(m.x - b / 2, m.y - h * 0.02f, m.x - b * 0.36f, m.y - h / 2, m.x, m.y - h / 2)
        close()
    }
    drawPath(form, bunt(i, f))
    val zier = Color.White.copy(alpha = if (f.dunkel) 0.4f else 0.8f)
    clipPath(form) {
        when (i % 3) {
            0 -> listOf(-0.16f, 0.12f, 0.34f).forEach { y -> drawRect(zier, Offset(m.x - b, m.y + y * h), Size(b * 2, h * 0.09f)) }
            1 -> for (r in -2..3) for (s in -1..1) drawCircle(zier, b * 0.09f, Offset(m.x + (s + if (r % 2 == 0) 0f else 0.5f) * b * 0.36f, m.y + r * h * 0.16f))
            else -> drawPath(
                Path().apply {
                    moveTo(m.x - b * 0.6f, m.y + h * 0.12f)
                    for (n in 1..6) lineTo(m.x - b * 0.6f + n * b * 0.2f, m.y + h * if (n % 2 == 1) -0.04f else 0.12f)
                },
                zier, style = Stroke(b * 0.12f, cap = StrokeCap.Round),
            )
        }
    }
}

/** Sitzender Hase von der Seite, schaut nach rechts. [fuss] ist die Mitte unten, [h] die Höhe samt Ohren. */
private fun DrawScope.hase(fuss: Offset, h: Float, f: Zart) {
    val fell = f.deckend(0xFFD9BC9C, 0xFF7E6E62)
    val hell = f.deckend(0xFFFFFFFF, 0xFFB5A79C)
    fun p(x: Float, y: Float) = Offset(fuss.x + x * h, fuss.y + y * h)
    fun oval(farbe: Color, x: Float, y: Float, b: Float, hoch: Float) = drawOval(farbe, p(x - b / 2, y - hoch / 2), Size(b * h, hoch * h))
    oval(hell, -0.31f, -0.13f, 0.17f, 0.17f)
    oval(fell, -0.06f, -0.2f, 0.52f, 0.44f)
    rotate(-26f, p(0.12f, -0.6f)) { oval(fell, 0.12f, -0.8f, 0.12f, 0.42f) }
    rotate(-6f, p(0.17f, -0.6f)) {
        oval(fell, 0.17f, -0.8f, 0.13f, 0.44f)
        oval(f.deckend(0xFFF7B9C2, 0xFFA87C80), 0.175f, -0.79f, 0.055f, 0.3f)
    }
    oval(fell, 0.18f, -0.49f, 0.32f, 0.28f)
    oval(fell, 0.14f, -0.05f, 0.24f, 0.11f)
    drawCircle(f.deckend(0xFF6B4A36, 0xFF1E1A18), h * 0.022f, p(0.23f, -0.52f))
    drawCircle(f.deckend(0xFFF08A98, 0xFFCF8F96), h * 0.02f, p(0.335f, -0.47f))
}

/** Schmetterlinge flattern quer über den Bildschirm, mal höher, mal tiefer. */
internal fun DrawScope.schmetterlinge(teile: List<Treibgut>, zeit: Float, kraft: Float, f: Zart) {
    quer(teile, zeit, flaeche = 34_000f, hoechstens = 14, tempo = 20f, hub = 46f) { t, schlag, nachRechts ->
        val g = (6.5f + 3f * t.groesse) * density
        val farbe = buntZart(t.nr, f, kraft)
        rotate(if (nachRechts) 24f else -24f, Offset.Zero) {
            // Flügel klappen auf und zu
            scale(0.35f + 0.65f * abs(welle(schlag * 1.1f)), 1f, Offset.Zero) {
                listOf(-1f, 1f).forEach { s ->
                    drawPath(
                        Path().apply {
                            moveTo(0f, 0f)
                            cubicTo(s * g * 0.5f, -g * 1.5f, s * g * 1.9f, -g * 1.2f, s * g * 1.25f, -g * 0.1f)
                            cubicTo(s * g * 1.5f, g * 0.6f, s * g * 0.6f, g * 1.3f, 0f, g * 0.25f)
                            close()
                        },
                        farbe,
                    )
                }
            }
            drawLine(f.wahl(0xFF7A6A8A, 0xFFD8D0E8).let { it.copy(alpha = it.alpha * kraft) }, Offset(0f, -g * 0.45f), Offset(0f, g * 0.6f), g * 0.2f, StrokeCap.Round)
        }
    }
}

// ---------------- Halloween ----------------

internal fun DrawScope.halloween(f: Zart, oben: Float) {
    val dp = density
    himmel(f.wahl(0xFFFFCF9E, 0xFF45265E), oben)
    sterne(oben, f)
    val mond = Offset(size.width - 118f * dp, oben + 14f * dp)
    val schein = f.wahl(0xFFFFE08A, 0xFF8A7440)
    drawCircle(Brush.radialGradient(listOf(schein, schein.copy(alpha = 0f)), mond, 72f * dp), 72f * dp, mond)
    drawCircle(f.deckend(0xFFFFE9A8, 0xFFCDB676), 25f * dp, mond)
    val nacht = f.deckend(0xFF9A7DB5, 0xFF0C0814)
    listOf(Triple(104f, 6f, 9f), Triple(38f, 2f, 7f), Triple(150f, 26f, 5.5f)).forEach { (rechts, tief, g) ->
        translate(size.width - rechts * dp, oben + tief * dp) { fledermaus(g * dp, 0.25f, nacht) }
    }
    huegel(84f, 360f, 0.7f, f.deckend(0xFFE3D5EE, 0xFF2A1B3C))
    val haus = f.deckend(0xFFC3AAD8, 0xFF3D2856)
    val licht = f.deckend(0xFFFFD873, 0xFFD69A3A)
    reihe(158f) { i, x ->
        val m = Offset(x + 46f * dp, size.height - (52f + 4f * zufall(i)) * dp)
        if (i % 2 == 0) spukhaus(m, 44f * dp, haus, licht) else kahlerBaum(m, 56f * dp, haus)
    }
    huegel(54f, 260f, 2.5f, f.deckend(0xFFCFB9E0, 0xFF372449))
    reihe(56f) { i, x -> kuerbis(Offset(x, size.height - (13f + 14f * zufall(i + 1)) * dp), (24f + 10f * zufall(i + 4)) * dp, i, f) }
}

/** Fledermaus um die Mitte, [g] ist die halbe Spannweite; [schlag] -1..1 hebt und senkt die Flügel. */
private fun DrawScope.fledermaus(g: Float, schlag: Float, farbe: Color) = drawPath(
    Path().apply {
        val hub = -g * 0.42f * schlag
        moveTo(0f, -g * 0.12f)
        lineTo(g * 0.08f, -g * 0.36f)
        lineTo(g * 0.18f, -g * 0.1f)
        quadraticTo(g * 0.5f, -g * 0.5f + hub, g, -g * 0.2f + hub)
        quadraticTo(g * 0.8f, g * 0.02f + hub * 0.6f, g * 0.74f, g * 0.24f + hub * 0.5f)
        quadraticTo(g * 0.56f, g * 0.04f + hub * 0.3f, g * 0.4f, g * 0.28f)
        quadraticTo(g * 0.22f, g * 0.14f, 0f, g * 0.46f)
        quadraticTo(-g * 0.22f, g * 0.14f, -g * 0.4f, g * 0.28f)
        quadraticTo(-g * 0.56f, g * 0.04f + hub * 0.3f, -g * 0.74f, g * 0.24f + hub * 0.5f)
        quadraticTo(-g * 0.8f, g * 0.02f + hub * 0.6f, -g, -g * 0.2f + hub)
        quadraticTo(-g * 0.5f, -g * 0.5f + hub, -g * 0.18f, -g * 0.1f)
        lineTo(-g * 0.08f, -g * 0.36f)
        close()
    },
    farbe,
)

/** Schiefes Häuschen mit Turm, in den Fenstern brennt Licht. */
private fun DrawScope.spukhaus(fuss: Offset, h: Float, wand: Color, licht: Color) {
    fun p(x: Float, y: Float) = Offset(fuss.x + x * h, fuss.y + y * h)
    val umriss = Path().apply {
        listOf(
            Offset(fuss.x - h * 0.5f, size.height), p(-0.46f, -0.42f), p(-0.6f, -0.4f), p(-0.2f, -0.82f), p(0.06f, -0.55f), p(0.04f, -0.86f), p(-0.04f, -0.86f),
            p(0.2f, -1.36f), p(0.44f, -0.86f), p(0.36f, -0.86f), Offset(fuss.x + h * 0.4f, size.height),
        ).forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
        close()
    }
    drawPath(umriss, wand)
    listOf(p(-0.36f, -0.36f), p(-0.12f, -0.36f), p(0.13f, -0.78f), p(0.13f, -0.36f)).forEach {
        drawRoundRect(licht, it, Size(h * 0.15f, h * 0.22f), CornerRadius(h * 0.07f))
    }
}

/** Baum ohne Blätter. */
private fun DrawScope.kahlerBaum(fuss: Offset, h: Float, holz: Color) {
    fun ast(von: Offset, dx: Float, dy: Float, dick: Float): Offset {
        val bis = von + Offset(dx * h, dy * h)
        drawPath(Path().apply { moveTo(von.x, von.y); quadraticTo(von.x + dx * h * 0.25f, von.y + dy * h * 0.75f, bis.x, bis.y) }, holz, style = Stroke(dick * h, cap = StrokeCap.Round))
        return bis
    }
    val gabel = ast(fuss + Offset(0f, h * 0.2f), 0.03f, -0.68f, 0.1f)
    val links = ast(gabel, -0.28f, -0.3f, 0.055f)
    ast(links, -0.16f, -0.02f, 0.032f)
    ast(links, 0.02f, -0.2f, 0.032f)
    val rechts = ast(gabel, 0.26f, -0.36f, 0.055f)
    ast(rechts, 0.18f, -0.06f, 0.032f)
    ast(rechts, -0.06f, -0.18f, 0.032f)
    ast(gabel, 0.01f, -0.4f, 0.04f)
}

/** Kürbis mit freundlichem Gesicht. [m] ist die Mitte, [b] die Breite. */
private fun DrawScope.kuerbis(m: Offset, b: Float, i: Int, f: Zart) {
    val h = b * 0.8f
    drawPath(
        Path().apply { moveTo(m.x, m.y - h * 0.4f); quadraticTo(m.x, m.y - h * 0.62f, m.x + b * 0.12f, m.y - h * 0.68f) },
        f.deckend(0xFF8DAE63, 0xFF5E7F48), style = Stroke(b * 0.1f, cap = StrokeCap.Round),
    )
    val aussen = f.deckend(0xFFEE9748, 0xFFA85A22)
    val innen = f.deckend(0xFFF9AE66, 0xFFC26E2C)
    drawOval(aussen, Offset(m.x - b * 0.5f, m.y - h * 0.44f), Size(b * 0.5f, h * 0.9f))
    drawOval(aussen, Offset(m.x, m.y - h * 0.44f), Size(b * 0.5f, h * 0.9f))
    drawOval(innen, Offset(m.x - b * 0.3f, m.y - h * 0.5f), Size(b * 0.6f, h))
    // Hell leuchtet es aus dem Kürbis, im Dunkeln ist das Gesicht ausgeschnitten (heller dürfte es dort nicht sein)
    val gesicht = f.deckend(0xFFFFEFA8, 0xFF1E0F1A)
    listOf(-1f, 1f).forEach { s ->
        drawPath(
            Path().apply { moveTo(m.x + s * b * 0.18f, m.y - h * 0.24f); lineTo(m.x + s * b * 0.28f, m.y - h * 0.03f); lineTo(m.x + s * b * 0.08f, m.y - h * 0.03f); close() },
            gesicht,
        )
    }
    drawPath(
        Path().apply {
            moveTo(m.x - b * 0.29f, m.y + h * 0.1f)
            quadraticTo(m.x, m.y + h * 0.26f, m.x + b * 0.29f, m.y + h * 0.1f)
            quadraticTo(m.x + b * 0.2f, m.y + h * 0.38f, m.x + b * 0.07f, m.y + h * 0.38f)
            // Ein Zahn, mal links, mal rechts
            val z = if (i % 2 == 0) 0.04f else -0.1f
            lineTo(m.x + b * (z + 0.03f), m.y + h * 0.29f)
            lineTo(m.x + b * (z - 0.06f), m.y + h * 0.29f)
            quadraticTo(m.x - b * 0.2f, m.y + h * 0.38f, m.x - b * 0.29f, m.y + h * 0.1f)
            close()
        },
        gesicht,
    )
}

internal fun DrawScope.fledermaeuse(teile: List<Treibgut>, zeit: Float, kraft: Float, f: Zart) {
    val farbe = f.wahl(0xFF7B5A9C, 0xFFB79AD6).let { it.copy(alpha = it.alpha * kraft) }
    quer(teile, zeit, flaeche = 40_000f, hoechstens = 12, tempo = 34f, hub = 30f) { t, schlag, nachRechts ->
        rotate(if (nachRechts) 8f else -8f, Offset.Zero) { fledermaus((10f + 8f * t.groesse) * density, welle(schlag * 1.4f), farbe) }
    }
}

/**
 * Alles, was fliegt statt zu fallen: von einer Seite zur anderen, jede Runde auf anderer Höhe, immer unterhalb von [BEWEGT_AB]. [zeichnen] bekommt
 * das Teilchen, seine Zeit für den Flügelschlag und die Richtung.
 */
private inline fun DrawScope.quer(
    teile: List<Treibgut>, zeit: Float, flaeche: Float, hoechstens: Int, tempo: Float, hub: Float,
    zeichnen: DrawScope.(Treibgut, Float, Boolean) -> Unit,
) {
    val anzahl = (size.width / density * size.height * (1f - BEWEGT_AB) / density / flaeche).toInt().coerceIn(4, hoechstens)
    val rand = 30f * density
    val weg = size.width + 2 * rand
    for (i in 0 until anzahl) {
        val t = teile[i]
        val lauf = zeit * (tempo * (0.75f + 0.6f * t.tempo)) * density / weg + t.x
        val runde = lauf.toInt()
        val z = lauf - runde
        val nachRechts = i % 2 == 0
        val x = if (nachRechts) -rand + weg * z else size.width + rand - weg * z
        val hoch = zufall(i * 5 + runde * 3 + 2)
        val y = size.height * (BEWEGT_AB + 0.08f + 0.28f * hoch) + welle(zeit * 0.11f + t.phase) * hub * density + welle(zeit * 0.37f + t.phase * 3f) * 6f * density
        translate(x, y) { zeichnen(t, zeit + t.phase * 5f, nachRechts) }
    }
}
