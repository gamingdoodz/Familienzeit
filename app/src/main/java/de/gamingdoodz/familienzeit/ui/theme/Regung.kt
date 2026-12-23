package de.gamingdoodz.familienzeit.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Frisch
import de.gamingdoodz.familienzeit.ui.symbole.SternFarbe
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tempo aller Animationen der App: wie im Handy eingestellt, mit dem Schalter „Animationen“ aus stehen alle still.
 * Gilt für jedes Fenster der App ([einrichten], einmal beim Start), ohne dass jede Stelle daran denken muss. Scrollen bleibt.
 */
class AnimationsTempo(private val context: Context, private val an: () -> Boolean) : MotionDurationScale {
    @Volatile private var handy = lesen()
    override val scaleFactor: Float get() = if (an()) handy else 0f

    /** Handy-Einstellung neu lesen (sie kann sich ändern, während die App hinten ist). */
    fun pruefen() { handy = lesen() }

    private fun lesen() = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

    companion object {
        /** Über die Fabrik von Compose statt am einzelnen Fenster: so können die Tests weiter ihre eigene Uhr einsetzen. */
        @OptIn(InternalComposeUiApi::class, ExperimentalComposeUiApi::class)
        fun einrichten(tempo: AnimationsTempo) {
            WindowRecomposerPolicy.setFactory { fenster -> fenster.createLifecycleAwareWindowRecomposer(tempo) }
        }
    }
}

/** Wechsel zwischen Nachbarn (Bereiche, Ansichten): rutscht ein Stück in die Richtung, in der der neue liegt. */
fun <T> AnimatedContentTransitionScope<T>.seitlich(platz: (T) -> Int): ContentTransform {
    val richtung = if (platz(targetState) >= platz(initialState)) 1 else -1
    return (slideInHorizontally(Bewegung.weich()) { richtung * it / 8 } + fadeIn(Bewegung.weich()))
        .togetherWith(slideOutHorizontally(Bewegung.weich()) { -richtung * it / 8 } + fadeOut(Bewegung.weich(Bewegung.DAUER / 2)))
}

/** Runder Haken zum Abhaken: beim Setzen springt er auf und ein paar bunte Funken fliegen. Nur Bild, der Tipp gehört der Zeile. */
@Composable
fun AbhakKreis(erledigt: Boolean, groesse: Dp) {
    val schema = MaterialTheme.colorScheme
    val kreis by animateColorAsState(if (erledigt) schema.primary else Color.Transparent, Bewegung.weich(), label = "Haken")
    val haken by animateFloatAsState(if (erledigt) 1f else 0.4f, spring(dampingRatio = 0.42f, stiffness = 420f), label = "Haken")
    // Nur wenn gerade abgehakt wurde, nicht bei schon Erledigtem, das ins Bild kommt
    var vorher by remember { mutableStateOf(erledigt) }
    val funken = remember { Animatable(1f) }
    LaunchedEffect(erledigt) {
        if (erledigt && !vorher) {
            funken.snapTo(0f)
            vorher = true
            funken.animateTo(1f, tween(620, easing = LinearOutSlowInEasing))
        }
        vorher = erledigt
    }
    val farben = listOf(schema.primary, SternFarbe, schema.tertiary)
    Box(
        Modifier
            .size(groesse)
            .drawBehind {
                val z = funken.value
                if (z >= 1f) return@drawBehind
                val r = size.minDimension / 2
                repeat(9) { i ->
                    val w = 2f * PI.toFloat() * i / 9f - PI.toFloat() / 2
                    val richtung = Offset(cos(w), sin(w))
                    val weit = r * (1.05f + (if (i % 2 == 0) 0.95f else 0.65f) * z)
                    drawLine(
                        farben[i % farben.size].copy(alpha = 1f - z * z),
                        center + richtung * weit, center + richtung * (weit + r * 0.3f * (1f - z)),
                        2.6.dp.toPx(), StrokeCap.Round,
                    )
                }
            }
            .background(kreis, CircleShape)
            .border(2.dp, if (erledigt) schema.primary else schema.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (erledigt) Icon(Symbole.Haken, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(groesse * 0.66f).scale(haken))
    }
}

/** Symbol in der Leiste hüpft einmal kurz, wenn sein Bereich gewählt wird. */
@Composable
fun Modifier.huepfen(gewaehlt: Boolean): Modifier {
    val hoch = remember { Animatable(0f) }
    var vorher by remember { mutableStateOf(gewaehlt) }
    LaunchedEffect(gewaehlt) {
        val los = gewaehlt && !vorher
        vorher = gewaehlt
        if (los) {
            hoch.animateTo(1f, tween(110))
            hoch.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 500f))
        } else {
            hoch.snapTo(0f)
        }
    }
    return graphicsLayer {
        translationY = -4.dp.toPx() * hoch.value
        scaleX = 1f + 0.1f * hoch.value
        scaleY = 1f + 0.1f * hoch.value
    }
}

/** Gerade gespeicherter Termin: springt im Kalender einmal auf, so sieht man gleich, wo er gelandet ist. */
@Composable
fun Modifier.frischGespeichert(id: String): Modifier {
    val frisch = remember(id) { Frisch.ist(id) }
    // Animationen aus: gleich in voller Größe, sonst stünde er kurz klein da
    val still = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor == 0f
    if (!frisch || still) return this
    val groesse = remember { Animatable(0.72f) }
    LaunchedEffect(Unit) {
        // Erst wenn der Kalender nach dem Speichern wieder ganz da ist
        delay(Bewegung.DAUER.toLong())
        groesse.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 320f))
    }
    return graphicsLayer { scaleX = groesse.value; scaleY = groesse.value }
}
