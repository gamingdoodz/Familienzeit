package de.gamingdoodz.familienzeit.ui.versteck

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import de.gamingdoodz.familienzeit.ui.theme.istDunkel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Liegt über der ganzen App und zeichnet nur, solange eine Überraschung läuft. Nimmt keine Tipps an:
 * alles darunter bleibt bedienbar. Sind Animationen im Handy ausgeschaltet, ist sie sofort vorbei.
 */
@Composable
fun VersteckSchicht() {
    val lauf = Versteck.lauf ?: return
    key(lauf.nr) {
        val zeit = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            zeit.animateTo(1f, tween(lauf.spass.dauer, easing = LinearEasing))
            Versteck.vorbei(lauf)
        }
        val teile = remember { teilchen(lauf.spass, Random(System.nanoTime())) }
        val dunkel = istDunkel()
        Canvas(Modifier.fillMaxSize()) { spassZeichnen(lauf.spass, teile, zeit.value, dunkel) }
    }
}

/**
 * Heimliche Tippstelle: [onTipp] bei jedem Tipp, [onGefunden] nach [anzahl] schnellen Tipps. Bewusst ohne
 * Knopf-Eigenschaft, damit weder Auge noch Vorlesefunktion etwas verraten.
 */
@Composable
fun Modifier.geheimTipp(anzahl: Int, onTipp: () -> Unit = {}, onGefunden: () -> Unit): Modifier {
    val zaehler = remember { Tippzaehler(anzahl) }
    val tipp by rememberUpdatedState(onTipp)
    val gefunden by rememberUpdatedState(onGefunden)
    return pointerInput(Unit) {
        detectTapGestures {
            tipp()
            if (zaehler.tipp(SystemClock.uptimeMillis())) gefunden()
        }
    }
}

/** Ein Teilchen; alle Werte 0..1, damit sie auf jeder Bildschirmgröße passen. */
class Teilchen(val x: Float, val y: Float, val start: Float, val tempo: Float, val groesse: Float, val phase: Float, val farbe: Int)

fun teilchen(spass: Spass, r: Random): List<Teilchen> {
    val anzahl = when (spass) {
        Spass.KONFETTI -> 110
        Spass.SCHNEE -> 90
        Spass.BLUETEN -> 42
        Spass.LAUB -> 36
        Spass.SEIFENBLASEN -> 30
        Spass.HERZEN -> 34
        Spass.BALLONS -> 16
        Spass.FEUERWERK -> 8
        Spass.STERNSCHNUPPEN -> 9
    }
    return List(anzahl) { i ->
        Teilchen(
            // Gleichmäßig über die Breite verteilt, dazu etwas Zufall
            x = ((i * 0.618034f) % 1f + r.nextFloat() * 0.08f) % 1f,
            y = r.nextFloat(),
            start = i / anzahl.toFloat(),
            tempo = r.nextFloat(),
            groesse = r.nextFloat(),
            phase = r.nextFloat(),
            farbe = r.nextInt(1000),
        )
    }
}

fun DrawScope.spassZeichnen(spass: Spass, teile: List<Teilchen>, zeit: Float, dunkel: Boolean) {
    if (zeit <= 0f || zeit >= 1f) return
    teile.forEach { t ->
        when (spass) {
            Spass.FEUERWERK -> rakete(t, zeit, dunkel)
            Spass.STERNSCHNUPPEN -> schnuppe(t, zeit, dunkel)
            else -> {
                // Eigene Zeit des Teilchens: nacheinander los, spätestens am Ende draußen
                val dauer = 0.5f + 0.12f * (1f - t.tempo)
                val z = (zeit - t.start * (1f - dauer)) / dauer
                if (z in 0f..1f) fliegend(spass, t, z, dunkel)
            }
        }
    }
}

private fun bunt(t: Teilchen, dunkel: Boolean): Color =
    // Ohne Braun und Grau (die letzten beiden)
    PersonFarben[t.farbe % (PersonFarben.size - 2)].let { if (dunkel) it.dunkel else it.hell }

private fun DrawScope.fliegend(spass: Spass, t: Teilchen, z: Float, dunkel: Boolean) {
    val hoch = spass == Spass.BALLONS || spass == Spass.HERZEN || spass == Spass.SEIFENBLASEN
    val rand = 70f * density
    val weg = size.height + 2 * rand
    val y = if (hoch) size.height + rand - weg * z else -rand + weg * z
    val welle = sin((z * (1.2f + t.tempo) + t.phase) * 2f * PI.toFloat())
    val x = t.x * size.width + welle * (10f + 16f * t.groesse) * density
    translate(x, y) {
        val drehung = (t.phase - 0.5f) * 900f * z
        when (spass) {
            Spass.KONFETTI -> rotate(drehung * 1.6f, Offset.Zero) {
                val b = (4f + 4f * t.groesse) * density
                drawRoundRect(bunt(t, dunkel), Offset(-b, -b * 0.45f), Size(b * 2, b * 0.9f), CornerRadius(b * 0.3f))
            }
            Spass.SCHNEE -> rotate(drehung * 0.3f, Offset.Zero) { flocke((4f + 7f * t.groesse) * density, flockenFarbe(dunkel)) }
            Spass.BLUETEN -> rotate(drehung * 0.6f, Offset.Zero) { bluete((6f + 6f * t.groesse) * density, if (dunkel) Color(0xFFF8BBD0) else Color(0xFFEC7FA9)) }
            Spass.LAUB -> rotate(drehung * 0.5f + welle * 25f, Offset.Zero) { blatt((11f + 9f * t.groesse) * density, laubFarben[t.farbe % laubFarben.size]) }
            Spass.SEIFENBLASEN -> blase((9f + 20f * t.groesse) * density, dunkel)
            Spass.HERZEN -> rotate(welle * 14f, Offset.Zero) { herz((9f + 13f * t.groesse) * density, t.farbe, dunkel) }
            Spass.BALLONS -> rotate(welle * 5f, Offset.Zero) { ballon((21f + 9f * t.groesse) * density, bunt(t, dunkel), dunkel) }
            Spass.FEUERWERK, Spass.STERNSCHNUPPEN -> Unit
        }
    }
}

/** Auf hellem Grund wäre Weiß unsichtbar. */
private fun flockenFarbe(dunkel: Boolean) = if (dunkel) Color.White.copy(alpha = 0.9f) else Color(0xFF6FA8D6)

internal fun DrawScope.flocke(r: Float, farbe: Color) {
    val strich = (r * 0.17f).coerceAtLeast(1.2f * density)
    repeat(6) { i ->
        rotate(i * 60f, Offset.Zero) {
            drawLine(farbe, Offset.Zero, Offset(0f, -r), strich, StrokeCap.Round)
            if (r > 6f * density) {
                drawLine(farbe, Offset(0f, -r * 0.55f), Offset(r * 0.26f, -r * 0.82f), strich * 0.8f, StrokeCap.Round)
                drawLine(farbe, Offset(0f, -r * 0.55f), Offset(-r * 0.26f, -r * 0.82f), strich * 0.8f, StrokeCap.Round)
            }
        }
    }
}

internal fun DrawScope.bluete(r: Float, rosa: Color, mitte: Color = Color(0xFFFFC53D)) {
    repeat(5) { i ->
        rotate(i * 72f, Offset.Zero) { drawOval(rosa, Offset(-r * 0.36f, -r), Size(r * 0.72f, r * 0.9f)) }
    }
    drawCircle(mitte, r * 0.25f, Offset.Zero)
}

internal val laubFarben = listOf(Color(0xFFD9772B), Color(0xFFC0432F), Color(0xFFE0A526), Color(0xFF9A6A3A))

internal fun DrawScope.blatt(r: Float, farbe: Color) {
    val form = Path().apply {
        moveTo(0f, -r)
        quadraticTo(r * 0.85f, -r * 0.15f, 0f, r * 0.7f)
        quadraticTo(-r * 0.85f, -r * 0.15f, 0f, -r)
        close()
    }
    drawPath(form, farbe)
    val ader = Color.White.copy(alpha = 0.45f)
    drawLine(ader, Offset(0f, -r * 0.7f), Offset(0f, r * 0.6f), r * 0.06f, StrokeCap.Round)
    drawLine(farbe, Offset(0f, r * 0.6f), Offset(r * 0.08f, r), r * 0.11f, StrokeCap.Round)
}

private fun DrawScope.blase(r: Float, dunkel: Boolean) {
    val rand = if (dunkel) Color(0xFF9FDCF5) else Color(0xFF3E9CC4)
    drawCircle(
        Brush.radialGradient(listOf(rand.copy(alpha = 0.04f), rand.copy(alpha = 0.24f)), Offset.Zero, r),
        r,
        Offset.Zero,
    )
    drawCircle(rand.copy(alpha = 0.75f), r, Offset.Zero, style = Stroke(1.4f * density))
    drawArc(
        if (dunkel) Color.White else Color(0xFFE58AB8), 195f, 60f, false,
        Offset(-r * 0.72f, -r * 0.72f), Size(r * 1.44f, r * 1.44f), style = Stroke(r * 0.13f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.herz(r: Float, nr: Int, dunkel: Boolean) {
    val farbe = listOf(Color(0xFFE5405E), Color(0xFFF06A8A), Color(0xFFD12C6F))[nr % 3]
    val form = Path().apply {
        moveTo(0f, r * 0.85f)
        cubicTo(-r * 1.5f, -r * 0.1f, -r * 0.75f, -r * 1.15f, 0f, -r * 0.4f)
        cubicTo(r * 0.75f, -r * 1.15f, r * 1.5f, -r * 0.1f, 0f, r * 0.85f)
        close()
    }
    drawPath(form, if (dunkel) farbe else farbe.copy(alpha = 0.9f))
}

private fun DrawScope.ballon(r: Float, farbe: Color, dunkel: Boolean) {
    val schnur = Path().apply {
        moveTo(0f, r * 1.25f)
        cubicTo(r * 0.3f, r * 1.6f, -r * 0.3f, r * 2f, 0f, r * 2.4f)
    }
    drawPath(schnur, (if (dunkel) Color.White else Color.Black).copy(alpha = 0.4f), style = Stroke(1.3f * density))
    drawOval(farbe, Offset(-r, -r * 1.15f), Size(r * 2, r * 2.35f))
    drawPath(Path().apply { moveTo(0f, r * 1.12f); lineTo(r * 0.16f, r * 1.36f); lineTo(-r * 0.16f, r * 1.36f); close() }, farbe)
    rotate(28f, Offset(-r * 0.42f, -r * 0.5f)) {
        drawOval(Color.White.copy(alpha = 0.4f), Offset(-r * 0.58f, -r * 0.84f), Size(r * 0.32f, r * 0.66f))
    }
}

/** Eine Rakete: steigt auf, platzt, die Funken fallen und verblassen. */
private fun DrawScope.rakete(t: Teilchen, zeit: Float, dunkel: Boolean) {
    val z = (zeit - t.start * 0.62f) / 0.38f
    if (z !in 0f..1f) return
    val farbe = bunt(t, dunkel)
    val ort = Offset(size.width * (0.12f + 0.76f * t.x), size.height * (0.14f + 0.4f * t.y))
    val steigen = 0.3f
    if (z < steigen) {
        val s = z / steigen
        val y = size.height + (ort.y - size.height) * (1f - (1f - s) * (1f - s))
        drawLine(farbe, Offset(ort.x, y), Offset(ort.x, y + 26f * density * (1f - s)), 3f * density, StrokeCap.Round)
        return
    }
    val p = (z - steigen) / (1f - steigen)
    val offen = 1f - (1f - p) * (1f - p) * (1f - p)
    val radius = size.minDimension * (0.2f + 0.12f * t.groesse)
    val funken = 22
    repeat(funken * 2) { i ->
        val innen = i >= funken
        val a = 2f * PI.toFloat() * (i % funken + if (innen) 0.5f else 0f) / funken
        val r = radius * offen * if (innen) 0.6f else 1f
        fun punkt(weit: Float) = Offset(ort.x + cos(a) * weit, ort.y + sin(a) * weit + p * p * 40f * density)
        val f = if (innen) Color(0xFFFFC53D) else farbe
        drawLine(f.copy(alpha = 1f - p * p), punkt(r * (0.72f + 0.25f * p)), punkt(r), 2.6f * density, StrokeCap.Round)
    }
}

private fun DrawScope.schnuppe(t: Teilchen, zeit: Float, dunkel: Boolean) {
    val z = (zeit - t.start * 0.7f) / 0.3f
    if (z !in 0f..1f) return
    val gold = if (dunkel) Color(0xFFFFE9A8) else Color(0xFFE0A100)
    val von = Offset(size.width * (0.35f + 0.85f * t.x), size.height * (0.02f + 0.45f * t.y))
    val richtung = Offset(-0.86f, 0.5f)
    val kopf = von + richtung * (size.minDimension * 0.95f * z)
    val schweif = 110f * density * sin(z * PI.toFloat())
    val alpha = sin(z * PI.toFloat())
    val ende = kopf - richtung * schweif
    drawLine(Brush.linearGradient(listOf(gold.copy(alpha = alpha), gold.copy(alpha = 0f)), kopf, ende), kopf, ende, 3f * density, StrokeCap.Round)
    val r = (7f + 4f * t.groesse) * density
    rotate(z * 180f, kopf) {
        val stern = Path()
        repeat(10) { i ->
            val w = (i * 36.0 - 90.0) * PI / 180.0
            val weit = if (i % 2 == 0) r else r * 0.45f
            val x = kopf.x + weit * cos(w).toFloat()
            val y = kopf.y + weit * sin(w).toFloat()
            if (i == 0) stern.moveTo(x, y) else stern.lineTo(x, y)
        }
        stern.close()
        drawPath(stern, gold.copy(alpha = alpha))
    }
}
