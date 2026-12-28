package de.gamingdoodz.familienzeit.ui.scanner

import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/** Ergebnis eines Scans: gelesener Text, abgebrochen oder Scannen geht auf diesem Gerät gar nicht. */
sealed interface QrErgebnis {
    data class Gelesen(val text: String) : QrErgebnis
    data object Abgebrochen : QrErgebnis
    /** Keine Kamera verfügbar. */
    data object NichtVerfuegbar : QrErgebnis
}

/**
 * QR-Code scannen. Gibt eine Funktion zurück, die den Scan startet; das Ergebnis kommt in [onErgebnis].
 * Eigener Scanner ([ErsatzScannerActivity], Kamera + ZXing), ganz ohne Google-Dienste: das Kamerabild wird nur
 * auf dem Handy ausgewertet. Android fragt beim ersten Mal nach der Kamera.
 *
 * Die Aufrufer entscheiden selbst, was der Text bedeutet (Einladung /e/…, Bildschirm koppeln /k/…, Termin).
 */
@Composable
fun rememberQrScanner(
    /** Den Code kann man auch eintippen: der Scanner bietet das an (sonst „Abbrechen“). */
    eintippen: Boolean = true,
    onErgebnis: (QrErgebnis) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val ergebnis by rememberUpdatedState(onErgebnis)
    val scanner = rememberLauncherForActivityResult(ErsatzScannerActivity.Vertrag) { text ->
        ergebnis(if (text.isNullOrBlank()) QrErgebnis.Abgebrochen else QrErgebnis.Gelesen(text))
    }
    return remember(context, eintippen) {
        {
            if (hatKamera(context)) runCatching { scanner.launch(eintippen) }.onFailure { ergebnis(QrErgebnis.NichtVerfuegbar) }
            else ergebnis(QrErgebnis.NichtVerfuegbar)
        }
    }
}

private fun hatKamera(context: Context): Boolean =
    context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

/** Kurzer Hinweis, wenn Scannen auf dem Gerät gar nicht geht (keine Kamera). */
const val SCANNER_FEHLT = "Scannen geht auf diesem Gerät nicht. Gib bitte den Code ein."
