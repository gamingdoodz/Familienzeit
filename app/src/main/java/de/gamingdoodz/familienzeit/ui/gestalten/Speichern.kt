package de.gamingdoodz.familienzeit.ui.gestalten

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText

/** Merkt der App, dass gerade etwas angepasst wird. Wer woanders hinwill (Leiste, Widget), geht über [vor]. */
class Ungespeichert {
    internal var fragen: ((() -> Unit) -> Unit)? = null

    /** Führt [tun] aus, bei ungespeicherten Änderungen erst nach der Antwort. */
    fun vor(tun: () -> Unit) {
        val f = fragen
        if (f == null) tun() else f(tun)
    }
}

val LocalUngespeichert = staticCompositionLocalOf<Ungespeichert?> { null }

/**
 * Anpassen gilt erst mit „Speichern“ (Kev 31.12.). Die zurückgegebene Funktion verlässt die Seite: ohne Änderungen
 * sofort, sonst nach der Frage „Speichern“ oder „Verwerfen“. Wer daneben tippt, passt weiter an.
 * [onVerwerfen] wird auch gerufen, wenn es nichts zu speichern gibt.
 */
@Composable
internal fun speicherfrage(aktiv: Boolean, geaendert: Boolean, onSpeichern: () -> Unit, onVerwerfen: () -> Unit): (() -> Unit) -> Unit {
    var danach by remember { mutableStateOf<(() -> Unit)?>(null) }
    val verlassen: (() -> Unit) -> Unit = { tun ->
        if (geaendert) danach = tun else { onVerwerfen(); tun() }
    }
    val jetzt by rememberUpdatedState(verlassen)
    val wache = LocalUngespeichert.current
    if (aktiv && wache != null) {
        DisposableEffect(wache) {
            // Liegt die Seite über einer anderen, die auch fragt („Design“ über „Anpassen“), kommt danach deren Frage
            val darunter = wache.fragen
            val f: (() -> Unit) -> Unit = { tun -> jetzt { if (darunter != null) darunter(tun) else tun() } }
            wache.fragen = f
            onDispose { if (wache.fragen === f) wache.fragen = darunter }
        }
    }
    danach?.let { tun ->
        AlertDialog(
            onDismissRequest = { danach = null },
            title = { Text("Änderungen speichern?") },
            text = { Text("Beim Verwerfen bleibt alles, wie es vorher war.") },
            confirmButton = { TextButton(onClick = { danach = null; onSpeichern(); tun() }) { KnopfText("Speichern") } },
            dismissButton = { TextButton(onClick = { danach = null; onVerwerfen(); tun() }) { KnopfText("Verwerfen") } },
        )
    }
    return verlassen
}
