package de.gamingdoodz.familienzeit.ui.konto

import de.gamingdoodz.familienzeit.ui.theme.Dialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import de.gamingdoodz.familienzeit.konto.GeraetVerbinden
import de.gamingdoodz.familienzeit.ui.familie.QrCode

private val Dunkelgruen = Color(0xFF0B5F66)

/**
 * „Weiteres Gerät verbinden“ (Einstellungen → Konto und Geräte): zeigt den Wiederherstellungscode als QR-Code.
 * Das andere Gerät scannt ihn unter „Ich nutze FamilienZeit schon“ und ist dann dasselbe Konto.
 * Immer schwarz auf weiß und Bildschirm ganz hell, damit jede Kamera ihn liest.
 */
@Composable
fun GeraetVerbindenDialog(code: String, onZu: () -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onZu, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val fenster = (LocalView.current.parent as? DialogWindowProvider)?.window ?: context.aktivitaet()?.window
        DisposableEffect(fenster) {
            val vorher = fenster?.attributes?.screenBrightness
            fenster?.let { w -> w.attributes = w.attributes.apply { screenBrightness = 1f } }
            onDispose { fenster?.let { w -> w.attributes = w.attributes.apply { screenBrightness = vorher ?: -1f } } }
        }
        GeraetVerbindenInhalt(code, onZu)
    }
}

/** Inhalt des Dialogs (eigene Funktion für Bilder und Barrierefreiheit-Test). */
@Composable
fun GeraetVerbindenInhalt(code: String, onZu: () -> Unit) {
    Surface(
        color = Color.White,
        contentColor = Color.Black,
        shape = RoundedCornerShape(32.dp),
        modifier = Modifier.padding(16.dp).fillMaxWidth().widthIn(max = 520.dp),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Weiteres Gerät verbinden",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Tablet oder zweites Handy: Du bist dann auf beiden Geräten dieselbe Person.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Black.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            QrCode(
                GeraetVerbinden.qrText(code),
                Modifier.fillMaxWidth(0.82f).aspectRatio(1f).semantics { contentDescription = "QR-Code für dein anderes Gerät" },
            )
            Spacer(Modifier.height(20.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SchrittZeile(1, "Auf dem anderen Gerät FamilienZeit öffnen.")
                SchrittZeile(2, "„Ich nutze FamilienZeit schon“ antippen. Ist die App dort schon eingerichtet: Einstellungen → Konto und Geräte → $KONTO_HOLEN.")
                SchrittZeile(3, "„QR-Code scannen“ und diesen Code scannen. Fertig.")
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().background(Color(0xFFFFF3E0), RoundedCornerShape(16.dp)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(KontoSymbole.Schluessel, contentDescription = null, tint = Color(0xFF8A4B00), modifier = Modifier.size(22.dp))
                Spacer(Modifier.size(12.dp))
                Text(
                    "Nur mit deinen eigenen Geräten scannen. Wer diesen Code hat, ist in der App du.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF5A3200),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onZu, modifier = Modifier.heightIn(min = 48.dp)) {
                KnopfText("Fertig", color = Dunkelgruen, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun SchrittZeile(nummer: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
        Modifier.defaultMinSize(28.dp, 28.dp).background(Dunkelgruen, CircleShape).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
            Text("$nummer", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
        Spacer(Modifier.size(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

private tailrec fun Context.aktivitaet(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.aktivitaet()
    else -> null
}
