package de.gamingdoodz.familienzeit.ui.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Kurzes, leichtes Vibrieren bei wichtigen Knöpfen (Neuer Termin, Speichern, Löschen, Schalter).
 * Läuft über die Android-Rückmeldung des Bildschirms: ist „Vibration bei Berührung“ in den
 * Handy-Einstellungen aus, vibriert auch hier nichts.
 */
class Haptik(private val view: View) {
    /** Leichter Tick, z. B. Knopf oder Auswahl. */
    fun tippen() {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    /** Schalter an oder aus (ab Android 14 unterschiedlich spürbar). */
    fun schalter(an: Boolean) {
        val art = if (Build.VERSION.SDK_INT >= 34) {
            if (an) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(art)
    }

    /** Hängt das Vibrieren vor eine Schalter-Aktion. */
    fun schalterMit(aktion: (Boolean) -> Unit): (Boolean) -> Unit = { an -> schalter(an); aktion(an) }

    /** Etwas ist geschafft, z. B. Termin gespeichert. */
    fun fertig() {
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY,
        )
    }

    /** Etwas Ernstes, z. B. Löschen. */
    fun deutlich() {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}

@Composable
fun rememberHaptik(): Haptik {
    val view = LocalView.current
    return remember(view) { Haptik(view) }
}
