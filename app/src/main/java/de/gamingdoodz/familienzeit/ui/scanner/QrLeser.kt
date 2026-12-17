package de.gamingdoodz.familienzeit.ui.scanner

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/**
 * Liest einen QR-Code aus einem Kamerabild (nur die Helligkeit, Y-Ebene) – mit ZXing, ganz ohne Google-Dienste.
 * Für den Ersatz-Scanner auf Handys ohne Play-Dienste (z. B. Jolla/Sailfish, Huawei, LineageOS ohne Google).
 */
object QrLeser {
    private val hinweise = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
    )

    /**
     * @param helligkeit Y-Ebene des Bildes, Zeile für Zeile
     * @param zeilenAbstand Bytes pro Zeile im Puffer (kann größer als [breite] sein)
     * @return gelesener Text oder null
     */
    fun lies(helligkeit: ByteArray, breite: Int, hoehe: Int, zeilenAbstand: Int = breite): String? {
        if (breite <= 0 || hoehe <= 0 || zeilenAbstand < breite) return null
        val quelle = PlanarYUVLuminanceSource(helligkeit, zeilenAbstand, hoehe, 0, 0, breite, hoehe, false)
        // Normal und umgekehrt (heller Code auf dunklem Grund, z. B. im Dunkelmodus)
        return lies(quelle) ?: lies(quelle.invert())
    }

    private fun lies(quelle: LuminanceSource): String? {
        val leser = QRCodeReader()
        return try {
            leser.decode(BinaryBitmap(HybridBinarizer(quelle)), hinweise).text?.takeIf { it.isNotBlank() }
        } catch (_: ReaderException) {
            null
        } catch (_: RuntimeException) {
            null // kaputte Bilder dürfen den Scanner nicht abstürzen lassen
        }
    }
}
