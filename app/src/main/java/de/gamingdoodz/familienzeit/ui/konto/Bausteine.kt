package de.gamingdoodz.familienzeit.ui.konto

import androidx.compose.ui.platform.LocalDensity
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.PersistableBundle
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.graphicsLayer
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.konto.EinladungsCode
import de.gamingdoodz.familienzeit.konto.Mitglied
import de.gamingdoodz.familienzeit.konto.Rolle
import de.gamingdoodz.familienzeit.konto.ServerFehler
import de.gamingdoodz.familienzeit.konto.Wiederherstellungscode
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// ---------------- Laufende Aktion mit Fehlertext ----------------

/** Hält den Zustand einer Server-Aktion: läuft sie, und welcher Fehler kam zurück. */
@Stable
class Aktion(private val scope: CoroutineScope) {
    var laeuft by mutableStateOf(false)
        private set
    var fehler by mutableStateOf<String?>(null)

    fun starte(nachErfolg: () -> Unit = {}, block: suspend () -> Unit) {
        if (laeuft) return
        laeuft = true
        fehler = null
        scope.launch {
            try {
                block()
                nachErfolg()
            } catch (e: ServerFehler) {
                fehler = e.message
            } catch (e: Exception) {
                fehler = "Das hat nicht geklappt."
            } finally {
                laeuft = false
            }
        }
    }
}

@Composable
fun rememberAktion(): Aktion {
    val scope = rememberCoroutineScope()
    return remember(scope) { Aktion(scope) }
}

// ---------------- Farben und Bild für Mitglieder ----------------

@Composable
fun istDunkel(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/** Feste Farbe je Mitglied (bis Personen eigene Farben bekommen). */
@Composable
fun farbeFuer(id: String): Color {
    val f = PersonFarben[Math.floorMod(id.hashCode(), PersonFarben.size)]
    return if (istDunkel()) f.dunkel else f.hell
}

@Composable
fun Bild(name: String, id: String, groesse: Dp = 48.dp, modifier: Modifier = Modifier) {
    val farbe = farbeFuer(id)
    val dunkel = istDunkel()
    Box(
        modifier
            .size(groesse)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(farbe.copy(alpha = 0.85f), farbe))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().firstOrNull()?.uppercase() ?: "?",
            color = if (dunkel) Color(0xFF10201C) else Color.White,
            fontWeight = FontWeight.Bold,
            // Passt immer in den Kreis, auch bei großer Systemschrift
            fontSize = with(LocalDensity.current) { (groesse * 0.42f).toSp() },
            lineHeight = with(LocalDensity.current) { (groesse * 0.42f).toSp() },
            maxLines = 1,
        )
    }
}

@Composable
fun RollenSchild(rolle: Rolle?) {
    if (rolle == null) return
    val (hinten, vorne) = when (rolle) {
        Rolle.ERSTELLER -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        Rolle.ERWACHSENER -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        Rolle.KIND -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(color = hinten, contentColor = vorne, shape = CircleShape) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (rolle == Rolle.ERSTELLER) {
                Icon(KontoSymbole.Krone, contentDescription = null, modifier = Modifier.size(14.dp))
                Box(Modifier.size(4.dp))
            }
            Text(rolle.titel, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Überlappende Bilder der Mitglieder, z. B. im Kopf der Familie. */
@Composable
fun BilderStapel(mitglieder: List<Mitglied>, groesse: Dp = 44.dp, max: Int = 5) {
    val rand = MaterialTheme.colorScheme.surfaceContainerHigh
    Row(horizontalArrangement = Arrangement.spacedBy(-groesse / 3)) {
        mitglieder.take(max).forEach { m ->
            Bild(m.name, m.id, groesse, Modifier.border(3.dp, rand, CircleShape))
        }
        if (mitglieder.size > max) {
            Box(
                Modifier
                    .size(groesse)
                    .border(3.dp, rand, CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) { Text("+${mitglieder.size - max}", style = MaterialTheme.typography.labelLarge) }
        }
    }
}

// ---------------- Illustration: schwebende Familie ----------------

/** Ruhige Begrüßung: farbige Kreise wie eine kleine Familie, die sanft schwebt. */
@Composable
fun FamilienBild(modifier: Modifier = Modifier) {
    val zeit = rememberInfiniteTransition(label = "schweben")
    val welle by zeit.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "welle",
    )
    val dunkel = istDunkel()
    fun farbe(i: Int) = PersonFarben[i].let { if (dunkel) it.dunkel else it.hell }
    // (Farbe, Größe, x, y, Phase)
    val kreise = listOf(
        listOf(5, 92, -58, -8, 0),
        listOf(1, 104, 46, -18, 1),
        listOf(3, 64, -20, 54, 2),
        listOf(7, 54, 78, 58, 3),
        listOf(4, 34, -96, 60, 1),
    )
    // Höchstens so groß wie auf dem Handy hochkant: quer (wenig Höhe) und auf breiten Seiten sonst riesig
    val eng = niedrig()
    Box(
        modifier
            .widthIn(max = if (eng) 300.dp else 480.dp)
            .fillMaxWidth()
            .aspectRatio(1.6f)
            .graphicsLayer { if (eng) { scaleX = 0.8f; scaleY = 0.8f } },
        contentAlignment = Alignment.Center,
    ) {
        // Weicher Lichthof
        Box(
            Modifier
                .size(260.dp)
                .background(
                    Brush.radialGradient(
                        listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), Color.Transparent),
                    ),
                    CircleShape,
                ),
        )
        kreise.forEach { (f, g, x, y, phase) ->
            val versatz = ((if (phase % 2 == 0) welle else 1f - welle) - 0.5f) * 12f
            Box(
                Modifier
                    .offset(x.dp, (y + versatz).dp)
                    .size(g.dp)
                    .scale(1f + (versatz / 400f))
                    .background(Brush.linearGradient(listOf(farbe(f).copy(alpha = 0.75f), farbe(f))), CircleShape),
            )
        }
        // Herz in der Mitte
        Box(
            Modifier
                .offset(4.dp, (12 + (welle - 0.5f) * 6f).dp)
                .size(46.dp)
                .background(MaterialTheme.colorScheme.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Symbole.Herz, contentDescription = null, tint = farbe(0), modifier = Modifier.size(26.dp)) }
    }
}

// ---------------- Code-Eingabe in Kästchen ----------------

/** Einladungscode: 8 große Kästchen, die beim Tippen aufleuchten. */
@Composable
fun CodeKaestchen(
    wert: String,
    onWert: (String) -> Unit,
    anzahl: Int = 8,
    onFertig: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = wert,
        // Eingefügter Link oder ganze Nachricht: nur den Code übernehmen
        onValueChange = { neu -> onWert(EinladungsCode.aus(neu).take(anzahl)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onFertig() }),
        modifier = modifier,
        decorationBox = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(anzahl) { i ->
                    val zeichen = wert.getOrNull(i)
                    val aktiv = i == wert.length
                    val rand by animateColorAsState(
                        when {
                            aktiv -> MaterialTheme.colorScheme.primary
                            zeichen != null -> MaterialTheme.colorScheme.outline
                            else -> MaterialTheme.colorScheme.outlineVariant
                        },
                        label = "rand",
                    )
                    if (i == anzahl / 2) Box(Modifier.size(4.dp))
                    Box(
                        Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(BorderStroke(if (aktiv) 2.dp else 1.dp, rand), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            zeichen?.toString() ?: "",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        },
    )
}

@Composable
fun KleinerLader(farbe: Color = MaterialTheme.colorScheme.onPrimary) {
    CircularProgressIndicator(Modifier.size(22.dp), color = farbe, strokeWidth = 2.5.dp)
}

// ---------------- Kopieren und Teilen ----------------

fun kopieren(context: Context, text: String, geheim: Boolean = false) {
    val clip = ClipData.newPlainText("FamilienZeit", text)
    if (geheim) {
        // Android zeigt den Code dann nicht in der Vorschau an.
        clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    }
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
}

/** Text aus der Zwischenablage (nur auf Knopfdruck, damit Android nichts meldet). */
fun einfuegen(context: Context): String? {
    val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

fun teilen(context: Context, text: String) {
    val senden = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    // FamilienZeit selbst nicht anbieten (es kann geteilten Text übernehmen)
    context.startActivity(
        Intent.createChooser(senden, null).putExtra(
            Intent.EXTRA_EXCLUDE_COMPONENTS,
            arrayOf(android.content.ComponentName(context, de.gamingdoodz.familienzeit.MainActivity::class.java)),
        ),
    )
}
