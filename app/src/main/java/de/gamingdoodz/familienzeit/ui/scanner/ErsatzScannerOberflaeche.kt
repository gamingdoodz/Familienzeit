package de.gamingdoodz.familienzeit.ui.scanner

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import de.gamingdoodz.familienzeit.ui.symbole.Symbole

enum class ScannerZustand {
    /** Android fragt gerade nach der Kamera. */
    WARTET,
    /** Kamera läuft, es wird gelesen. */
    KAMERA,
    /** Kamera abgelehnt, man kann nochmal fragen. */
    ABGELEHNT,
    /** Kamera dauerhaft abgelehnt, nur noch über die Einstellungen. */
    GESPERRT,
}

/**
 * Oberfläche des eigenen Scanners: Kamerabild, abgedunkelt bis auf einen runden Rahmen, darunter eine kurze Anleitung.
 * Ohne Kamera-Erlaubnis eine freundliche Erklärung. Immer erreichbar: „Code lieber eintippen“ (zurück zur Eingabe).
 */
@Composable
fun ErsatzScannerOberflaeche(
    zustand: ScannerZustand,
    vorschau: @Composable () -> Unit,
    onErlauben: () -> Unit,
    onSchliessen: () -> Unit,
    /** false: den Code kann man nicht eintippen (Termin), dann steht dort „Abbrechen“. */
    eintippen: Boolean = true,
) {
    val zurueck = if (eintippen) "Code lieber eintippen" else "Abbrechen"
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when (zustand) {
            ScannerZustand.KAMERA -> {
                vorschau()
                Sucher()
                Anleitung(zurueck, onSchliessen, Modifier.align(Alignment.BottomCenter))
            }
            ScannerZustand.ABGELEHNT, ScannerZustand.GESPERRT ->
                KameraErlauben(zustand == ScannerZustand.GESPERRT, zurueck, onErlauben, onSchliessen, Modifier.align(Alignment.Center))
            ScannerZustand.WARTET -> Unit
        }
        FilledTonalIconButton(
            onClick = onSchliessen,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.45f),
                contentColor = Color.White,
            ),
            modifier = Modifier.statusBarsPadding().padding(12.dp).size(48.dp),
        ) {
            Icon(Symbole.Schliessen, contentDescription = "Scanner schließen", modifier = Modifier.size(22.dp))
        }
    }
}

/** Dunkler Schleier mit rundem Fenster, weiße Ecken und eine sanft wandernde Linie. */
@Composable
private fun Sucher() {
    val akzent = MaterialTheme.colorScheme.primary
    val linie by rememberInfiniteTransition(label = "suchlinie").animateFloat(
        initialValue = 0.12f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "suchlinie",
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val seite = min(maxWidth, maxHeight) * 0.68f
        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            val s = seite.toPx()
            val links = (size.width - s) / 2f
            val oben = (size.height - s) / 2f - size.height * 0.06f
            val ecke = 28.dp.toPx()
            drawRect(Color.Black.copy(alpha = 0.55f))
            drawRoundRect(Color.Transparent, Offset(links, oben), Size(s, s), CornerRadius(ecke), blendMode = BlendMode.Clear)
            // Ecken des Rahmens
            val strich = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            val l = s * 0.18f
            listOf(
                Triple(links, oben, 0f), Triple(links + s, oben, 90f),
                Triple(links + s, oben + s, 180f), Triple(links, oben + s, 270f),
            ).forEach { (x, y, winkel) ->
                drawArc(
                    color = Color.White,
                    startAngle = 180f + winkel,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = when (winkel) {
                        0f -> Offset(x, y)
                        90f -> Offset(x - 2 * ecke, y)
                        180f -> Offset(x - 2 * ecke, y - 2 * ecke)
                        else -> Offset(x, y - 2 * ecke)
                    },
                    size = Size(2 * ecke, 2 * ecke),
                    style = strich,
                )
            }
            val gerade = l - ecke
            if (gerade > 0f) {
                val w = Color.White
                val b = strich.width
                // oben links / oben rechts
                drawLine(w, Offset(links + ecke, oben), Offset(links + ecke + gerade, oben), b, StrokeCap.Round)
                drawLine(w, Offset(links, oben + ecke), Offset(links, oben + ecke + gerade), b, StrokeCap.Round)
                drawLine(w, Offset(links + s - ecke, oben), Offset(links + s - ecke - gerade, oben), b, StrokeCap.Round)
                drawLine(w, Offset(links + s, oben + ecke), Offset(links + s, oben + ecke + gerade), b, StrokeCap.Round)
                // unten links / unten rechts
                drawLine(w, Offset(links + ecke, oben + s), Offset(links + ecke + gerade, oben + s), b, StrokeCap.Round)
                drawLine(w, Offset(links, oben + s - ecke), Offset(links, oben + s - ecke - gerade), b, StrokeCap.Round)
                drawLine(w, Offset(links + s - ecke, oben + s), Offset(links + s - ecke - gerade, oben + s), b, StrokeCap.Round)
                drawLine(w, Offset(links + s, oben + s - ecke), Offset(links + s, oben + s - ecke - gerade), b, StrokeCap.Round)
            }
            // Suchlinie
            val y = oben + s * linie
            drawLine(akzent.copy(alpha = 0.9f), Offset(links + s * 0.1f, y), Offset(links + s * 0.9f, y), 3.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
private fun Anleitung(zurueck: String, onSchliessen: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "QR-Code in den Rahmen halten",
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            "Er wird von selbst erkannt. Das Bild bleibt auf deinem Handy.",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onSchliessen, modifier = Modifier.height(48.dp)) {
            KnopfText(zurueck, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun KameraErlauben(gesperrt: Boolean, zurueck: String, onErlauben: () -> Unit, onSchliessen: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(88.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Symbole.Kamera, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(40.dp))
        }
        Text(
            "Kamera zum Scannen",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            if (gesperrt) "Die Kamera ist für FamilienZeit ausgeschaltet. Du kannst sie in den Einstellungen unter „Berechtigungen“ erlauben."
            else "Zum Scannen braucht FamilienZeit die Kamera. Das Bild bleibt auf deinem Handy und wird nicht gespeichert.",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = onErlauben, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            KnopfText(if (gesperrt) "Einstellungen öffnen" else "Kamera erlauben")
        }
        TextButton(onClick = onSchliessen, modifier = Modifier.height(48.dp)) {
            KnopfText(zurueck, color = Color.White)
        }
    }
}
