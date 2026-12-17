package de.gamingdoodz.familienzeit.ui.scanner

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Ergebnis eines Scans: gelesener Text, abgebrochen oder Scanner (noch) nicht da. */
sealed interface QrErgebnis {
    data class Gelesen(val text: String) : QrErgebnis
    data object Abgebrochen : QrErgebnis
    /** Google Play-Dienste fehlen oder laden den Scanner gerade noch nach. */
    data object NichtVerfuegbar : QrErgebnis
}

/**
 * QR-Code mit der Kamera lesen (Google Code Scanner aus den Play-Diensten).
 * Braucht keine Kamera-Berechtigung und kein Firebase; das Bild bleibt auf dem Handy.
 * Gibt den rohen Text zurück, die Aufrufer entscheiden selbst, was er bedeutet
 * (Einladung /e/…, Bildschirm koppeln /k/…).
 */
suspend fun scanneQr(context: Context): QrErgebnis = suspendCancellableCoroutine { weiter ->
    val optionen = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .enableAutoZoom()
        .build()
    val scanner = runCatching { GmsBarcodeScanning.getClient(context, optionen) }.getOrElse {
        weiter.resume(QrErgebnis.NichtVerfuegbar)
        return@suspendCancellableCoroutine
    }
    scanner.startScan()
        .addOnSuccessListener { code ->
            val text = code.rawValue
            if (weiter.isActive) weiter.resume(if (text.isNullOrBlank()) QrErgebnis.Abgebrochen else QrErgebnis.Gelesen(text))
        }
        .addOnCanceledListener { if (weiter.isActive) weiter.resume(QrErgebnis.Abgebrochen) }
        .addOnFailureListener { if (weiter.isActive) weiter.resume(QrErgebnis.NichtVerfuegbar) }
}

/** Kurzer Hinweis, wenn der Scanner nicht geht. */
const val SCANNER_FEHLT = "Der Scanner ist gerade nicht bereit. Versuch es gleich noch einmal oder gib den Code ein."
