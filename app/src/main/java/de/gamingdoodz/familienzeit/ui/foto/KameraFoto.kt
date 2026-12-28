package de.gamingdoodz.familienzeit.ui.foto

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Foto mit der Kamera-App des Handys machen.
 *
 * Seit es den eigenen QR-Scanner gibt, steht die Kamera-Erlaubnis im Manifest. Android lässt dann die
 * Kamera-App nur starten, wenn die Erlaubnis auch erteilt ist (sonst SecurityException). Darum hier
 * bei Bedarf zuerst einmal fragen und danach die Kamera-App öffnen.
 */
@Composable
fun rememberKameraFoto(onFehler: (String) -> Unit, onFertig: (Boolean) -> Unit): (Uri) -> Unit {
    val context = LocalContext.current
    val fertig by rememberUpdatedState(onFertig)
    val fehler by rememberUpdatedState(onFehler)
    var wartend by rememberSaveable { mutableStateOf<Uri?>(null) }
    val foto = rememberLauncherForActivityResult(FotoAufnehmen()) { ok -> fertig(ok) }
    val oeffnen: (Uri) -> Unit = { uri ->
        try {
            foto.launch(uri)
        } catch (_: ActivityNotFoundException) {
            fehler("Auf diesem Handy gibt es keine Kamera-App. Du kannst ein Bild aus der Galerie wählen.")
        } catch (_: SecurityException) {
            fehler("Die Kamera ließ sich nicht öffnen. Du kannst ein Bild aus der Galerie wählen.")
        }
    }
    val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val uri = wartend
        wartend = null
        if (uri == null) return@rememberLauncherForActivityResult
        if (ok) oeffnen(uri)
        else fehler("Für Fotos braucht FamilienZeit die Kamera. Du kannst stattdessen ein Bild aus der Galerie wählen.")
    }
    return remember(context) {
        { uri ->
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                oeffnen(uri)
            } else {
                wartend = uri
                erlaubnis.launch(Manifest.permission.CAMERA)
            }
        }
    }
}

/** Ab Android 18 bekommt die Kamera-App den Platz für das Foto nur noch, wenn wir ihn ausdrücklich freigeben. */
private class FotoAufnehmen : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: Context, input: Uri): Intent = super.createIntent(context, input)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
}
