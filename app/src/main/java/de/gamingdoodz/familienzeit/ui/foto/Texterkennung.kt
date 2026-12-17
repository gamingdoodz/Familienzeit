package de.gamingdoodz.familienzeit.ui.foto

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import de.gamingdoodz.familienzeit.daten.Fototext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Texterkennung auf dem Handy (ML Kit, Modell steckt in der App). Das Bild verlässt das Handy nicht;
 * ML Kit meldet nur anonyme Nutzungs- und Fehlerzahlen an Google (Play-Datensicherheit: Diagnose).
 */
object Texterkennung {
    /** Längste Seite fürs Erkennen: scharf genug für kleine Schrift, schnell genug für alte Handys. */
    const val MAX_SEITE = 2400

    /** Alle Textzeilen mit ihrer Lage im Bild. */
    suspend fun zeilen(bild: Bitmap): List<Fototext.Zeile> {
        val leser = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val text = suspendCancellableCoroutine { weiter ->
                leser.process(InputImage.fromBitmap(bild, 0))
                    .addOnSuccessListener { weiter.resume(it) }
                    .addOnFailureListener { weiter.resumeWithException(it) }
            }
            return text.textBlocks.flatMap { block ->
                block.lines.map { z ->
                    val r = z.boundingBox
                    Fototext.Zeile(z.text, r?.left ?: 0, r?.top ?: 0, r?.right ?: 0, r?.bottom ?: 0)
                }
            }
        } finally {
            leser.close()
        }
    }
}
