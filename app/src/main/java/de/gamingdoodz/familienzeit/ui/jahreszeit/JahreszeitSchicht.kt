package de.gamingdoodz.familienzeit.ui.jahreszeit

import android.os.PowerManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import de.gamingdoodz.familienzeit.ui.theme.Jahreszeit
import de.gamingdoodz.familienzeit.ui.theme.kontrast
import de.gamingdoodz.familienzeit.ui.versteck.blatt
import de.gamingdoodz.familienzeit.ui.versteck.bluete
import de.gamingdoodz.familienzeit.ui.versteck.flocke
import de.gamingdoodz.familienzeit.ui.versteck.laubFarben
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Was hinter Kalender und Listen zu sehen ist: ein stilles Bild und etwas, das sich leise bewegt. */
data class Hintergrund(val bild: Jahreszeit?, val bewegung: Jahreszeit?)

/** true: hinter der Seite liegt ein [Hintergrund], sie selbst malt dann keinen eigenen Grund. */
val LocalMitHintergrund = staticCompositionLocalOf { false }

/** Grundfarbe für Hauptseiten (Kalender, Listen): durchsichtig, wenn ein Hintergrund da ist. */
@Composable
@ReadOnlyComposable
fun seitenGrund(): Color = if (LocalMitHintergrund.current) Color.Transparent else MaterialTheme.colorScheme.background

/** Ansichten ohne Karten (Monat): Bild und Bewegung schimmern dort nur ganz schwach durch, die Zahlen bleiben ruhig. */
@Composable
fun Modifier.ruhigerGrund(): Modifier {
    if (!LocalMitHintergrund.current) return this
    val grund = MaterialTheme.colorScheme.surface
    return drawBehind {
        drawRect(Brush.verticalGradient(listOf(grund.copy(alpha = 0f), grund.copy(alpha = 0.86f)), 0f, 20f * density))
    }
}

/** So lange bewegt sich etwas nach dem Öffnen oder Wechseln des Bereichs, dann kommt alles zur Ruhe (Akku). */
private const val BEWEGT_MS = 60_000L

/** Pause zwischen zwei Bildern: rund 30 pro Sekunde reichen für langsames Treiben. */
private const val BILD_PAUSE = 24L

/**
 * Liegt ganz hinten, hinter allen Karten und Knöpfen: verdeckt nichts und nimmt keine Tipps an. Alle Farben sind so
 * zart, dass Text darauf lesbar bleibt ([dezent]). Bewegung nur, solange die App vorn ist, höchstens eine Minute am
 * Stück und nie mit Energiesparmodus oder abgeschalteten Animationen im Handy. [neu]: ändert es sich, geht es wieder los.
 */
@Composable
fun JahreszeitSchicht(hintergrund: Hintergrund, neu: Any?, modifier: Modifier = Modifier) {
    val schema = MaterialTheme.colorScheme
    val oben = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
    hintergrund.bild?.let { j ->
        val farben = remember(schema) { Zart(schema) }
        // Eigene Ebene, am Rand abgeschnitten (daneben liegt auf Tablets die Leiste): wird nur einmal gezeichnet, nicht bei jedem Bild der Bewegung davor (Akku)
        Canvas(modifier.fillMaxSize().graphicsLayer(clip = true)) { landschaft(j, farben, oben) }
    }
    var zeit by remember { mutableFloatStateOf(0f) }
    var kraft by remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    val leben by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val vorn = leben.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(hintergrund.bewegung, neu, vorn) {
        val aus = hintergrund.bewegung == null ||
            currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f ||
            context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        if (aus) kraft = 0f
        if (!aus && vorn) {
            val beginn = withFrameMillis { it }
            var vorher = beginn
            while (vorher - beginn < BEWEGT_MS || kraft > 0f) {
                delay(BILD_PAUSE)
                val jetzt = withFrameMillis { it }
                val schritt = min(jetzt - vorher, 100L) / 1000f
                vorher = jetzt
                zeit += schritt
                // Weich einblenden, am Ende langsam ausklingen
                kraft = if (jetzt - beginn < BEWEGT_MS) min(1f, kraft + schritt / 1.5f) else maxOf(0f, kraft - schritt / 4f)
            }
        }
    }
    val treiben = hintergrund.bewegung
    if (treiben != null || hintergrund.bild == Jahreszeit.WEIHNACHTEN) {
        val farben = remember(schema) { Zart(schema, beiwerk = 3.5f) }
        val teile = remember { treibgut() }
        Canvas(modifier.fillMaxSize().graphicsLayer(clip = true)) {
            if (hintergrund.bild == Jahreszeit.WEIHNACHTEN) lichterkette(farben, oben, zeit, kraft)
            if (treiben != null && kraft > 0f) treibenZeichnen(treiben, teile, zeit, kraft, farben)
        }
    }
}

/**
 * [farbe] so durchsichtig, dass die Texte der App auch genau darauf lesbar bleiben: normaler Text mind. 4,5 : 1,
 * leiser und farbiger Text mind. [beiwerk]. Hat das Farbschema selbst weniger, bleibt das der Maßstab.
 */
fun dezent(farbe: Color, schema: ColorScheme, beiwerk: Float = 4.5f, hoechstens: Float = 1f): Color {
    val grund = schema.surface
    val texte = listOf(schema.onSurface to 4.5f, schema.onSurfaceVariant to beiwerk, schema.primary to beiwerk)
        .map { (t, m) -> t to min(m, kontrast(t, grund)) }
    var a = hoechstens
    while (a > 0.02f) {
        val f = farbe.copy(alpha = a)
        if (texte.all { (t, m) -> kontrast(t, f.compositeOver(grund)) >= m }) return f
        a -= 0.02f
    }
    return farbe.copy(alpha = 0f)
}

/** Farben eines Bildes, passend zum Farbschema abgeschwächt (jede nur einmal berechnet). */
class Zart(private val schema: ColorScheme, private val beiwerk: Float = 4.5f) {
    val dunkel = schema.surface.luminance() < 0.5f
    private val fertig = HashMap<Color, Color>()
    operator fun invoke(farbe: Color): Color = fertig.getOrPut(farbe) { dezent(farbe, schema, beiwerk, if (dunkel) 0.75f else 0.95f) }
    fun wahl(hell: Long, dunkel: Long): Color = this(Color(if (this.dunkel) dunkel else hell))

    /** Ohne Durchsicht, damit sich Formen überlappen dürfen, ohne dunkler zu werden. */
    fun deckend(hell: Long, dunkel: Long): Color = wahl(hell, dunkel).compositeOver(schema.surface)
}

// ---------------- Stilles Bild ----------------

/** Oben etwas am Himmel, unten ein Stück Landschaft. Maße in dp, damit es auf Handy und Tablet gleich groß wirkt. */
fun DrawScope.landschaft(j: Jahreszeit, f: Zart, oben: Float) {
    val dp = density
    when (j) {
        Jahreszeit.FRUEHLING -> {
            himmel(f.wahl(0xFFFFD6E4, 0xFF5A2A40), oben)
            zweig(oben, f.deckend(0xFFB98A6A, 0xFF6B5240)) { i, r -> bluete(r * if (i % 3 == 0) 1.15f else 0.85f, f.deckend(0xFFF7A8C4, 0xFFB0708A), f.deckend(0xFFFFD257, 0xFFB08A30)) }
            huegel(92f, 330f, 0.4f, f.deckend(0xFFD3E8B0, 0xFF2A3A1E))
            huegel(56f, 240f, 2.2f, f.deckend(0xFFB9DB88, 0xFF36491F))
            reihe(38f) { i, x ->
                val y = size.height - (16f + 22f * zufall(i)) * dp
                val stiel = f.deckend(0xFF8DBB57, 0xFF5B7A38)
                drawLine(stiel, Offset(x, size.height), Offset(x, y), 1.8f * dp, StrokeCap.Round)
                translate(x, y) { bluete((5f + 3f * zufall(i + 7)) * dp, if (i % 2 == 0) f.deckend(0xFFF7A8C4, 0xFFB0708A) else f.deckend(0xFFFFFFFF, 0xFFB9BFA9), f.deckend(0xFFFFD257, 0xFFB08A30)) }
            }
        }
        Jahreszeit.SOMMER -> {
            himmel(f.wahl(0xFFBFE6FA, 0xFF16405A), oben)
            sonne(Offset(size.width - 136f * dp, oben + 26f * dp), 25f * dp, f)
            wolke(Offset(size.width - 92f * dp, oben * 0.45f + 6f * dp), 13f * dp, f.deckend(0xFFFFFFFF, 0xFF2C4655))
            wellen(84f, 120f, 0.3f, f.deckend(0xFFC4E6F5, 0xFF123247))
            wellen(58f, 96f, 1.7f, f.deckend(0xFFA3D8EF, 0xFF174059))
            huegel(26f, 420f, 1.1f, f.deckend(0xFFFBE3AE, 0xFF4A4026))
        }
        Jahreszeit.HERBST -> {
            himmel(f.wahl(0xFFFFD9A0, 0xFF4F3413), oben)
            zweig(oben, f.deckend(0xFFA97B55, 0xFF6B5038)) { i, r -> blatt(r * 1.35f, herbstlaub(i, f)) }
            huegel(88f, 340f, 1.0f, f.deckend(0xFFF1D49C, 0xFF3A2C16))
            reihe(74f) { i, x ->
                val fuss = size.height - (44f + 16f * zufall(i)) * dp
                val r = (13f + 8f * zufall(i + 3)) * dp
                drawLine(f.deckend(0xFFA97B55, 0xFF6B5038), Offset(x, fuss + r), Offset(x, fuss - r), 3f * dp, StrokeCap.Round)
                drawCircle(herbstlaub(i + 1, f), r, Offset(x, fuss - r * 1.5f))
            }
            huegel(50f, 250f, 2.6f, f.deckend(0xFFE8BD76, 0xFF4A3718))
        }
        Jahreszeit.WINTER -> {
            himmel(f.wahl(0xFFC9DCF7, 0xFF223B66), oben)
            berge(oben, f)
            schneeland(f)
        }
        Jahreszeit.WEIHNACHTEN -> {
            himmel(f.wahl(0xFFFFE3B8, 0xFF1F3A2A), oben)
            schneeland(f, tannen = f.deckend(0xFFA5CDAE, 0xFF2F5A3F))
        }
        Jahreszeit.SILVESTER -> {
            himmel(f.wahl(0xFFFFE6A0, 0xFF26337A), oben)
            sterne(oben, f)
            // Drei stehende Feuerwerke oben rechts, neben dem Titel und nicht dahinter: auch ohne Bewegung sieht man, was gefeiert wird
            listOf(Triple(42f, 8f, 32f), Triple(142f, 14f, 25f), Triple(95f, -2f, 14f)).forEachIndexed { i, (rechts, tief, r) ->
                strahlen(Offset(size.width - rechts * dp, oben + tief * dp), r * dp, 0.75f, 1f, raketenFarbe(i, f), raketenFarbe(i + 1, f))
            }
            stadt(f)
        }
        Jahreszeit.GEBURTSTAG -> geburtstag(f, oben)
        Jahreszeit.KARNEVAL -> karneval(f, oben)
        Jahreszeit.VALENTINSTAG -> valentinstag(f, oben)
        Jahreszeit.OSTERN -> ostern(f, oben)
        Jahreszeit.HALLOWEEN -> halloween(f, oben)
    }
}

/** Laub im stillen Bild: deckend und warm, auch hell noch deutlich orange, gelb und rot. */
private fun herbstlaub(i: Int, f: Zart): Color = when (i % 3) {
    0 -> f.deckend(0xFFF5A85C, 0xFFB5652A)
    1 -> f.deckend(0xFFF3C04F, 0xFFA8822A)
    else -> f.deckend(0xFFEE9A80, 0xFF9C4535)
}

private fun laub(i: Int, f: Zart): Color = f(laubFarben[i % laubFarben.size])

/** Fester „Zufall“ je Nummer, 0..1: das Bild sieht bei jedem Zeichnen gleich aus. */
internal fun zufall(i: Int): Float = ((i * 0.7548777f + 0.31f) % 1f).let { if (it < 0) it + 1f else it }

internal fun DrawScope.himmel(farbe: Color, oben: Float) {
    drawRect(Brush.verticalGradient(listOf(farbe, farbe.copy(alpha = 0f)), 0f, oben + 170f * density), size = Size(size.width, oben + 170f * density))
}

/** Etwas im Abstand von [weit] dp über die ganze Breite, leicht versetzt. */
internal inline fun DrawScope.reihe(weit: Float, zeichnen: DrawScope.(Int, Float) -> Unit) {
    val schritt = weit * density
    val anzahl = (size.width / schritt).toInt() + 1
    for (i in 0..anzahl) zeichnen(i, (i + 0.6f * zufall(i + 11) - 0.1f) * schritt)
}

internal fun DrawScope.huegel(hoch: Float, lang: Float, phase: Float, farbe: Color) {
    val form = Path()
    val h = hoch * density
    form.moveTo(0f, size.height)
    var x = 0f
    while (x <= size.width + 8f * density) {
        val w = sin(x / (lang * density) * 2f * PI.toFloat() + phase)
        form.lineTo(x, size.height - h * (0.78f + 0.22f * w))
        x += 8f * density
    }
    form.lineTo(size.width, size.height)
    form.close()
    drawPath(form, farbe)
}

/** Meer: runde Wellenkämme statt weicher Hügel. */
private fun DrawScope.wellen(hoch: Float, lang: Float, phase: Float, farbe: Color) {
    val breit = lang * density / 2
    val y = size.height - hoch * density
    val form = Path()
    var x = -phase * breit
    form.moveTo(x, size.height)
    form.lineTo(x, y)
    while (x < size.width) {
        form.quadraticTo(x + breit / 2, y + 13f * density, x + breit, y)
        x += breit
    }
    form.lineTo(x, size.height)
    form.close()
    drawPath(form, farbe)
}

/** Ein Zweig, der von oben rechts hereinragt; [schmuck] zeichnet Blüte oder Blatt an die Stelle. */
internal fun DrawScope.zweig(oben: Float, holz: Color, schmuck: DrawScope.(Int, Float) -> Unit) {
    val dp = density
    val von = Offset(size.width + 6f * dp, oben * 0.35f)
    val knick = Offset(size.width - 120f * dp, oben * 0.2f + 2f * dp)
    val bis = Offset(size.width - 166f * dp, oben + 14f * dp)
    val ast = Path().apply { moveTo(von.x, von.y); quadraticTo(knick.x, knick.y, bis.x, bis.y) }
    drawPath(ast, holz, style = Stroke(3.2f * dp, cap = StrokeCap.Round))
    val anzahl = 11
    repeat(anzahl) { i ->
        val t = 0.12f + 0.88f * i / (anzahl - 1)
        val a = (1 - t) * (1 - t)
        val b = 2 * (1 - t) * t
        val c = t * t
        val ort = Offset(a * von.x + b * knick.x + c * bis.x, a * von.y + b * knick.y + c * bis.y)
        val seite = if (i % 2 == 0) 1f else -0.7f
        val ende = ort + Offset(-7f * dp, seite * (7f + 6f * zufall(i)) * dp)
        drawLine(holz, ort, ende, 1.8f * dp, StrokeCap.Round)
        translate(ende.x, ende.y) { rotate(150f * zufall(i + 5) + if (seite > 0) 120f else -30f, Offset.Zero) { schmuck(i, (8f + 2.5f * zufall(i + 2)) * dp) } }
    }
}

private fun DrawScope.sonne(mitte: Offset, r: Float, f: Zart) {
    val schein = f.wahl(0xFFFFE27A, 0xFF8A7420)
    drawCircle(Brush.radialGradient(listOf(schein, schein.copy(alpha = 0f)), mitte, r * 3.4f), r * 3.4f, mitte)
    val gelb = f.deckend(0xFFFFD84D, 0xFFB59A3A)
    repeat(12) { i ->
        val w = i * PI.toFloat() / 6f
        val richtung = Offset(cos(w), sin(w))
        drawLine(gelb, mitte + richtung * (r * 1.28f), mitte + richtung * (r * if (i % 2 == 0) 1.62f else 1.48f), 2.6f * density, StrokeCap.Round)
    }
    drawCircle(gelb, r, mitte)
}

private fun DrawScope.wolke(ort: Offset, r: Float, farbe: Color) {
    listOf(Triple(-1.5f, 0.35f, 0.75f), Triple(-0.5f, -0.1f, 1.05f), Triple(0.75f, 0f, 0.95f), Triple(1.75f, 0.4f, 0.65f)).forEach { (x, y, g) ->
        drawCircle(farbe, r * g, ort + Offset(x * r, y * r))
    }
}

private val raketenHell = listOf(0xFFD9A21B, 0xFF5468C9, 0xFFD8618A, 0xFF3C9C93)
private val raketenDunkel = listOf(0xFFFFD777, 0xFF9DB0FF, 0xFFFF9DBE, 0xFF7FE0D2)

private fun raketenFarbe(i: Int, f: Zart): Color = f.wahl(raketenHell[i % raketenHell.size], raketenDunkel[i % raketenDunkel.size])

/** Kleine Sterne am Nachthimmel, nur im dunklen Aussehen. */
internal fun DrawScope.sterne(oben: Float, f: Zart) {
    if (!f.dunkel) return
    val farbe = f.wahl(0xFFFFFFFF, 0xFFDCE1FF)
    reihe(23f) { i, x -> drawCircle(farbe, (0.7f + 0.8f * zufall(i + 2)) * density, Offset(x, (oben + 130f * density) * zufall(i * 3 + 1))) }
}

/**
 * Ein aufgegangenes Feuerwerk: [offen] 0..1 wie weit, [alpha] wie hell. Außen lange Funken mit Punkt an der Spitze,
 * dazwischen kürzere in [innen].
 */
private fun DrawScope.strahlen(mitte: Offset, r: Float, offen: Float, alpha: Float, aussen: Color, innen: Color, fall: Float = 0f) {
    val funken = 14
    repeat(funken * 2) { i ->
        val kurz = i % 2 == 1
        val w = i * PI.toFloat() / funken
        val weit = r * (0.35f + 0.65f * offen) * if (kurz) 0.62f else 1f
        val farbe = (if (kurz) innen else aussen).let { it.copy(alpha = it.alpha * alpha) }
        fun punkt(a: Float) = mitte + Offset(cos(w) * weit * a, sin(w) * weit * a + fall * a * a)
        drawLine(farbe, punkt(0.3f + 0.35f * offen), punkt(0.88f), 1.7f * density, StrokeCap.Round)
        if (!kurz) drawCircle(farbe, 1.7f * density, punkt(1.04f))
    }
}

/** Dächer einer kleinen Stadt bei Nacht, in vielen Fenstern brennt noch Licht. */
private fun DrawScope.stadt(f: Zart) {
    haeuser(58f, 34f, 0, f.deckend(0xFFD5D9F0, 0xFF1B2552), null)
    haeuser(26f, 42f, 20, f.deckend(0xFFB4BCE3, 0xFF2A3670), f.deckend(0xFFFFE28A, 0xFFC79A34))
}

/** Eine Häuserzeile über die ganze Breite, [sockel] dp und bis zu 34 dp höher. Jedes fünfte Haus ist ein Kirchturm. */
private fun DrawScope.haeuser(sockel: Float, breit: Float, start: Int, wand: Color, licht: Color?) {
    val dp = density
    reihe(breit) { n, _ ->
        val i = n + start
        val links = n * breit * dp
        val turm = i % 5 == 3
        val b = breit * dp * if (turm) 0.62f else 1f
        val hoch = (sockel + if (turm) 30f else 26f * zufall(i)) * dp
        val o = size.height - hoch
        val dach = (if (turm) 26f else if (i % 3 == 0) 0f else 11f) * dp
        // Etwas breiter als nötig, damit zwischen den Häusern keine Lücke blitzt
        drawPath(
            Path().apply {
                moveTo(links, size.height); lineTo(links, o); lineTo(links + b / 2, o - dach); lineTo(links + b, o); lineTo(links + b, size.height); close()
            },
            wand,
        )
        drawRect(wand, Offset(links + b - 1f, size.height - sockel * dp), Size(breit * dp - b + 2f, sockel * dp))
        if (licht != null) {
            val spalten = if (turm) 1 else 3
            var y = o + 7f * dp
            var z = 0
            while (y < size.height - 6f * dp) {
                repeat(spalten) { s ->
                    if (zufall(i * 7 + z * 3 + s) > 0.42f) {
                        drawRoundRect(licht, Offset(links + b * (s + 1) / (spalten + 1) - 2.2f * dp, y), Size(4.4f * dp, 6f * dp), CornerRadius(1.2f * dp))
                    }
                }
                y += 12f * dp
                z++
            }
        }
    }
}

/** Ferne Gipfel hinter der Kopfzeile, nach unten im Dunst verschwunden. */
private fun DrawScope.berge(oben: Float, f: Zart) {
    val dp = density
    val fuss = oben + 104f * dp
    val farbe = f.wahl(0xFFBDD2EF, 0xFF33507F)
    val schnee = f.deckend(0xFFFFFFFF, 0xFF8FA6CC)
    listOf(Triple(300f, 74f, 78f), Triple(212f, 98f, 96f), Triple(108f, 82f, 90f), Triple(20f, 104f, 92f)).forEach { (rechts, hoch, breit) ->
        val spitze = Offset(size.width - rechts * dp, fuss - hoch * dp)
        val berg = Path().apply { moveTo(spitze.x, spitze.y); lineTo(spitze.x + breit * dp, fuss); lineTo(spitze.x - breit * dp, fuss); close() }
        drawPath(berg, Brush.verticalGradient(listOf(farbe, farbe.copy(alpha = 0f)), spitze.y, fuss))
        val s = 0.24f
        fun punkt(x: Float, y: Float) = Offset(spitze.x + x * breit * dp * s, spitze.y + y * hoch * dp * s)
        val kappe = Path().apply {
            moveTo(spitze.x, spitze.y)
            listOf(1f to 1f, 0.45f to 0.78f, 0.1f to 1.12f, -0.4f to 0.8f, -1f to 1f).forEach { (x, y) -> punkt(x, y).let { lineTo(it.x, it.y) } }
            close()
        }
        drawPath(kappe, schnee)
    }
}

private fun DrawScope.schneeland(f: Zart, tannen: Color = f.deckend(0xFFA9C4DF, 0xFF36557F)) {
    val dp = density
    huegel(86f, 340f, 0.6f, f.deckend(0xFFDCE8F6, 0xFF1C2A40))
    reihe(46f) { i, x -> tanne(Offset(x, size.height - (30f + 22f * zufall(i + 4)) * dp), (30f + 26f * zufall(i)) * dp, tannen, f.deckend(0xFFFFFFFF, 0xFF7C93B8)) }
    huegel(44f, 260f, 2.4f, f.deckend(0xFFFFFFFF, 0xFF26364F))
}

private fun DrawScope.tanne(fuss: Offset, h: Float, gruen: Color, schnee: Color) {
    repeat(3) { i ->
        val spitze = fuss.y - h + i * h * 0.24f
        val unten = spitze + h * 0.42f
        val halb = h * (0.2f + 0.08f * i)
        drawPath(Path().apply { moveTo(fuss.x, spitze); lineTo(fuss.x + halb, unten); lineTo(fuss.x - halb, unten); close() }, gruen)
        if (i == 0) drawPath(Path().apply { moveTo(fuss.x, spitze); lineTo(fuss.x + halb * 0.5f, spitze + h * 0.21f); lineTo(fuss.x - halb * 0.5f, spitze + h * 0.21f); close() }, schnee)
    }
}

private val lichterFarben = listOf(0xFFE8505B, 0xFFFFC23C, 0xFF3FA66B, 0xFF5AA9E6)

/** Lichterkette ganz oben, in Bögen; jedes Licht glimmt für sich. Ohne Bewegung leuchten alle gleich. */
fun DrawScope.lichterkette(f: Zart, oben: Float, zeit: Float, kraft: Float) {
    val dp = density
    val boegen = (size.width / (128f * dp)).toInt().coerceAtLeast(2)
    val breit = size.width / boegen
    val hoch = oben * 0.3f
    val tief = maxOf(oben - hoch, 10f * dp) + 2f * dp
    val kabel = f.deckend(0xFF7FA98A, 0xFF4C7A5C)
    var nr = 0
    repeat(boegen) { b ->
        val links = Offset(b * breit, hoch)
        drawPath(
            Path().apply { moveTo(links.x, links.y); quadraticTo(links.x + breit / 2, hoch + tief * 1.5f, links.x + breit, hoch) },
            kabel, style = Stroke(1.6f * dp, cap = StrokeCap.Round),
        )
        for (i in 1..4) {
            val t = i / 5f + if (b % 2 == 0) 0f else 0.02f
            val ort = Offset(links.x + breit * t, hoch + 2 * (1 - t) * t * tief * 1.5f + 5f * dp)
            val hell = 0.75f + 0.25f * kraft * sin(zeit * (1.1f + 0.5f * zufall(nr)) + nr * 2.1f)
            val farbe = Color(lichterFarben[nr % lichterFarben.size])
            drawCircle(Brush.radialGradient(listOf(farbe.copy(alpha = 0.34f * hell), farbe.copy(alpha = 0f)), ort, 13f * dp), 13f * dp, ort)
            drawOval(farbe.copy(alpha = if (f.dunkel) hell else 0.55f + 0.35f * hell), ort - Offset(3.4f * dp, 4.6f * dp), Size(6.8f * dp, 9.2f * dp))
            nr++
        }
    }
}

// ---------------- Bewegung ----------------

/** Ein Teilchen im Hintergrund, alle Werte 0..1. */
class Treibgut(val x: Float, val phase: Float, val tempo: Float, val groesse: Float, val nr: Int)

private const val HOECHSTENS = 60

fun treibgut(r: Random = Random(5)): List<Treibgut> =
    List(HOECHSTENS) { i -> Treibgut((i * 0.7548777f + 0.08f * r.nextFloat()) % 1f, (i * 0.5698403f + 0.08f * r.nextFloat()) % 1f, r.nextFloat(), r.nextFloat(), i) }

/**
 * Erst ab hier (Anteil der Höhe) bewegt sich etwas, über der Landschaft unten: oben stehen Titel, Knöpfe und
 * Überschriften ohne Karte, und durch Text soll nichts fliegen.
 */
internal const val BEWEGT_AB = 0.58f

/** 0 an der oberen Grenze der Bewegung, darunter weich bis 1. */
internal fun DrawScope.einblenden(y: Float): Float = ((y - size.height * BEWEGT_AB) / (size.height * 0.10f)).coerceIn(0f, 1f)

fun DrawScope.treibenZeichnen(j: Jahreszeit, teile: List<Treibgut>, zeit: Float, kraft: Float, f: Zart) {
    // Was nicht fällt oder steigt, hat seinen eigenen Weg
    when (j) {
        Jahreszeit.SILVESTER -> return raketen(teile, zeit, kraft, f)
        Jahreszeit.OSTERN -> return schmetterlinge(teile, zeit, kraft, f)
        Jahreszeit.HALLOWEEN -> return fledermaeuse(teile, zeit, kraft, f)
        else -> Unit
    }
    val ab = size.height * BEWEGT_AB
    val flaeche = size.width / density * (size.height - ab) / density
    // Schnee fällt dichter, Blätter und Blasen einzeln
    val platz = when (j) {
        Jahreszeit.WINTER, Jahreszeit.WEIHNACHTEN -> 9_000f
        Jahreszeit.FRUEHLING -> 15_000f
        Jahreszeit.SOMMER, Jahreszeit.HERBST -> 21_000f
        Jahreszeit.KARNEVAL -> 10_000f
        Jahreszeit.VALENTINSTAG -> 19_000f
        Jahreszeit.GEBURTSTAG -> 32_000f
        else -> return
    }
    val steigt = j == Jahreszeit.SOMMER || j == Jahreszeit.GEBURTSTAG || j == Jahreszeit.VALENTINSTAG
    val anzahl = (flaeche / platz).toInt().coerceIn(5, teile.size)
    // Ballons sind mit Schnur höher als alles andere
    val rand = (if (j == Jahreszeit.GEBURTSTAG) 62f else 24f) * density
    val weg = size.height - ab + rand
    for (i in 0 until anzahl) {
        val t = teile[i]
        // dp pro Sekunde: gemächlich, auf jedem Bildschirm gleich schnell
        val tempo = (18f + 16f * t.tempo) * density
        val z = (t.phase + zeit * tempo / weg) % 1f
        val y = if (steigt) size.height + rand - weg * z else ab + weg * z
        val k = kraft * einblenden(y)
        val welle = sin((zeit * (0.10f + 0.08f * t.tempo) + t.phase) * 2f * PI.toFloat())
        val x = t.x * size.width + welle * (12f + 14f * t.groesse) * density
        val drehung = zeit * (t.tempo - 0.5f) * 70f + t.phase * 360f
        translate(x, y) {
            when (j) {
                Jahreszeit.FRUEHLING -> rotate(drehung, Offset.Zero) {
                    val rosa = f.wahl(0xFFEC7FA9, 0xFFF8BBD0).leiser(k)
                    // Meist einzelne Blütenblätter, dazwischen eine ganze Blüte
                    if (t.nr % 4 == 0) bluete((6f + 3f * t.groesse) * density, rosa, f(Color(0xFFFFC53D)).leiser(k))
                    else drawOval(rosa, Offset(-3f * density, -5f * density), Size((5f + 2f * t.groesse) * density, (9f + 3f * t.groesse) * density))
                }
                Jahreszeit.SOMMER -> {
                    val r = (7f + 11f * t.groesse) * density
                    val farbe = f.wahl(0xFF3E9CC4, 0xFF9FDCF5).leiser(k)
                    drawCircle(farbe.copy(alpha = farbe.alpha * 0.25f), r, Offset.Zero)
                    drawCircle(farbe, r, Offset.Zero, style = Stroke(1.3f * density))
                    drawArc(farbe, 195f, 60f, false, Offset(-r * 0.7f, -r * 0.7f), Size(r * 1.4f, r * 1.4f), style = Stroke(r * 0.13f, cap = StrokeCap.Round))
                }
                Jahreszeit.HERBST -> rotate(drehung + welle * 30f, Offset.Zero) { blatt((9f + 6f * t.groesse) * density, laub(t.nr, f).leiser(k)) }
                Jahreszeit.WINTER, Jahreszeit.WEIHNACHTEN -> rotate(drehung * 0.5f, Offset.Zero) {
                    val farbe = f.wahl(0xFF6FA8D6, 0xFFFFFFFF).leiser(k)
                    // Kleine Punkte weit hinten, größere als Kristall
                    if (t.nr % 3 == 0) flocke((5f + 4f * t.groesse) * density, farbe) else drawCircle(farbe, (1.6f + 1.8f * t.groesse) * density, Offset.Zero)
                }
                Jahreszeit.GEBURTSTAG -> ballonFlug(t, welle, f, k)
                Jahreszeit.VALENTINSTAG -> herzFlug(t, welle, f, k)
                Jahreszeit.KARNEVAL -> rotate(drehung * 1.5f, Offset.Zero) { konfettiFall(t, zeit, f, k) }
                Jahreszeit.SILVESTER, Jahreszeit.OSTERN, Jahreszeit.HALLOWEEN -> Unit
            }
        }
    }
}

/**
 * Feuerwerk: ab und zu steigt eine Rakete auf, geht auf und verglüht. Jede wartet zwischendurch, darum sind nie viele
 * zugleich zu sehen, und alles blendet weich ein und aus (kein Blitzen).
 */
private fun DrawScope.raketen(teile: List<Treibgut>, zeit: Float, kraft: Float, f: Zart) {
    val anzahl = (size.width / density * size.height * (1f - BEWEGT_AB) / density / 40_000f).toInt().coerceIn(3, 10)
    for (i in 0 until anzahl) {
        val t = teile[i]
        val dauer = 6.5f + 3f * t.tempo
        val lauf = zeit / dauer + t.phase
        val runde = lauf.toInt()
        val z = (lauf - runde) * dauer / 3.2f
        if (z >= 1f) continue
        // Jede Runde woanders und in anderer Farbe
        val nr = i * 5 + runde * 7
        val ort = Offset(size.width * (0.08f + 0.84f * zufall(nr)), size.height * (0.66f + 0.2f * zufall(nr + 3)))
        val farbe = raketenFarbe(nr, f)
        val steigen = 0.32f
        if (z < steigen) {
            val s = z / steigen
            val y = ort.y + 110f * density * (1f - s) * (1f - s)
            val schweif = 22f * density * (1f - s)
            drawLine(farbe.leiser(kraft * min(1f, s * 3f)), Offset(ort.x, y), Offset(ort.x, y + schweif), 2f * density, StrokeCap.Round)
        } else {
            val p = (z - steigen) / (1f - steigen)
            val offen = 1f - (1f - p) * (1f - p) * (1f - p)
            val r = (28f + 20f * t.groesse) * density
            strahlen(ort, r, offen, kraft * min(1f, p * 6f) * (1f - p * p), farbe, raketenFarbe(nr + 1, f), fall = 14f * density * p * p)
        }
    }
}

private fun Color.leiser(kraft: Float): Color = copy(alpha = alpha * kraft)
