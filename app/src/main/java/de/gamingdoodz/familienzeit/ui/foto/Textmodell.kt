package de.gamingdoodz.familienzeit.ui.foto

import de.gamingdoodz.familienzeit.daten.LadbaresPaket
import java.io.File

/**
 * Modelle der freien Texterkennung für „Termine vom Foto“ (PaddleOCR PP-OCRv5, Apache 2.0, als ONNX):
 * Text finden und lateinische Schrift mit Umlauten lesen. Rund 12 MB, nur auf Wunsch einmal geladen aus dem
 * öffentlichen Release „texterkennung-de“ dieses Projekts (Workflow „Texterkennung“), danach ohne Internet.
 */
object Textmodell : LadbaresPaket(
    ordnerName = "texterkennung",
    inhalt = "",
    adresse = "https://github.com/gamingdoodz/Familienzeit/releases/download/texterkennung-de/texterkennung-de.zip",
    sha256 = "fbdc93da29fa955f1f75f9d09324a4f15339504d69a5aa15d270993314983b1b",
    groesseMb = 12,
    platzMb = 30,
    bezeichnung = "Die Texterkennung",
) {
    const val GROESSE_MB = 12

    override fun vollstaendig(ziel: File) = listOf("finden.onnx", "lesen.onnx", "zeichen.txt").all { File(ziel, it).isFile }

    override fun freigeben() = Texterkennung.schliessen()
}
