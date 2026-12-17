package de.gamingdoodz.familienzeit.ui.scanner

import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Ergebnis eines Scans: gelesener Text, abgebrochen oder Scannen geht auf diesem Gerät gar nicht. */
sealed interface QrErgebnis {
    data class Gelesen(val text: String) : QrErgebnis
    data object Abgebrochen : QrErgebnis
    /** Weder Google-Scanner noch Kamera verfügbar. */
    data object NichtVerfuegbar : QrErgebnis
}

/**
 * QR-Code scannen. Gibt eine Funktion zurück, die den Scan startet; das Ergebnis kommt in [onErgebnis].
 *
 * 1. Mit Google Play-Diensten: Google Code Scanner (keine Kamera-Berechtigung nötig, Bild bleibt auf dem Handy).
 * 2. Ohne Play-Dienste (Jolla/Sailfish, Huawei, LineageOS …) oder wenn der Google-Scanner scheitert:
 *    eigener Scanner ([ErsatzScannerActivity], Kamera + ZXing). Nur dann fragt Android nach der Kamera.
 *
 * Die Aufrufer entscheiden selbst, was der Text bedeutet (Einladung /e/…, Bildschirm koppeln /k/…).
 */
@Composable
fun rememberQrScanner(onErgebnis: (QrErgebnis) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ergebnis by rememberUpdatedState(onErgebnis)
    val ersatz = rememberLauncherForActivityResult(ErsatzScannerActivity.Vertrag) { text ->
        ergebnis(if (text.isNullOrBlank()) QrErgebnis.Abgebrochen else QrErgebnis.Gelesen(text))
    }
    return remember(context) {
        {
            scope.launch {
                val google = if (googleDiensteDa(context)) scanneMitGoogle(context) else QrErgebnis.NichtVerfuegbar
                if (google != QrErgebnis.NichtVerfuegbar) ergebnis(google)
                else if (hatKamera(context)) runCatching { ersatz.launch(Unit) }.onFailure { ergebnis(QrErgebnis.NichtVerfuegbar) }
                else ergebnis(QrErgebnis.NichtVerfuegbar)
            }
        }
    }
}

/** Sind Google Play-Dienste installiert und nutzbar? (microG meldet sich hier auch, darum zusätzlich Ausweichen bei Fehlern.) */
private fun googleDiensteDa(context: Context): Boolean = runCatching {
    GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
}.getOrDefault(false)

private fun hatKamera(context: Context): Boolean =
    context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

/** Google Code Scanner aus den Play-Diensten. Fehler (Modul fehlt, lädt noch, microG …) = [QrErgebnis.NichtVerfuegbar]. */
private suspend fun scanneMitGoogle(context: Context): QrErgebnis = suspendCancellableCoroutine { weiter ->
    val optionen = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .enableAutoZoom()
        .build()
    val gestartet = runCatching {
        GmsBarcodeScanning.getClient(context, optionen).startScan()
            .addOnSuccessListener { code ->
                val text = code.rawValue
                if (weiter.isActive) weiter.resume(if (text.isNullOrBlank()) QrErgebnis.Abgebrochen else QrErgebnis.Gelesen(text))
            }
            .addOnCanceledListener { if (weiter.isActive) weiter.resume(QrErgebnis.Abgebrochen) }
            .addOnFailureListener { if (weiter.isActive) weiter.resume(QrErgebnis.NichtVerfuegbar) }
    }
    if (gestartet.isFailure && weiter.isActive) weiter.resume(QrErgebnis.NichtVerfuegbar)
}

/** Kurzer Hinweis, wenn Scannen auf dem Gerät gar nicht geht (keine Kamera). */
const val SCANNER_FEHLT = "Scannen geht auf diesem Gerät nicht. Gib bitte den Code ein."
