package de.gamingdoodz.familienzeit

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import de.gamingdoodz.familienzeit.ui.scanner.QrLeser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Eigener Scanner (ohne Google-Dienste): liest QR-Codes aus Kamerabildern (Y-Ebene) wie CameraX sie liefert. */
class QrLeserTest {
    private val einladung = "https://familienzeit.valdrakor.duckdns.org/e/K7PM3QXR"

    /** Graues „Kamerabild“ mit dem Code irgendwo drin, Zeilen mit Rand (rowStride > Breite). */
    private fun bild(text: String, breite: Int, hoehe: Int, zeilenAbstand: Int, groesse: Int, x: Int, y: Int, hell: Boolean = false): ByteArray {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, groesse, groesse, mapOf(EncodeHintType.MARGIN to 2))
        val hintergrund = if (hell) 40 else 170
        val daten = ByteArray(zeilenAbstand * (hoehe - 1) + breite) { hintergrund.toByte() }
        for (j in 0 until matrix.height) for (i in 0 until matrix.width) {
            val schwarz = matrix[i, j]
            val wert = if (hell) (if (schwarz) 235 else 20) else (if (schwarz) 25 else 225)
            daten[(y + j) * zeilenAbstand + x + i] = wert.toByte()
        }
        return daten
    }

    @Test fun liestEinladungMitZeilenrand() {
        val daten = bild(einladung, 1280, 720, 1344, 360, 450, 180)
        assertEquals(einladung, QrLeser.lies(daten, 1280, 720, 1344))
    }

    @Test fun liestKleinesBild() {
        val daten = bild("https://familienzeit.valdrakor.duckdns.org/k/ABCD2345#f1", 640, 480, 640, 260, 100, 120)
        assertEquals("https://familienzeit.valdrakor.duckdns.org/k/ABCD2345#f1", QrLeser.lies(daten, 640, 480))
    }

    @Test fun liestHellenCodeAufDunklemGrund() {
        val daten = bild(einladung, 640, 480, 640, 300, 170, 90, hell = true)
        assertEquals(einladung, QrLeser.lies(daten, 640, 480))
    }

    @Test fun ohneCodeNichts() {
        val daten = ByteArray(640 * 480) { ((it * 31) % 251).toByte() }
        assertNull(QrLeser.lies(daten, 640, 480))
        assertNull(QrLeser.lies(ByteArray(0), 0, 0))
    }
}
