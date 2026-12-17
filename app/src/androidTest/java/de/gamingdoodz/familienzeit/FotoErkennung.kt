package de.gamingdoodz.familienzeit

import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.gamingdoodz.familienzeit.daten.Fototext
import de.gamingdoodz.familienzeit.ui.foto.Texterkennung
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Echte Texterkennung (ML Kit) auf dem Emulator mit Beispielfotos aus androidTest/assets/fotos:
 * Gedrucktes muss klappen, Handschrift wird nur gemessen und im Protokoll gezeigt (Zeilen „FOTO …“).
 */
@RunWith(AndroidJUnit4::class)
class FotoErkennung {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val heute = LocalDate.of(2026, 12, 16)

    private fun melden(text: String) {
        text.lines().forEach { android.util.Log.i("FOTO", it) }
        instr.sendStatus(0, Bundle().apply { putString("stream", text.lines().joinToString("") { "FOTO $it\n" }) })
    }

    private fun lesen(datei: String): Fototext.Ergebnis {
        val bild = instr.context.assets.open("fotos/$datei").use { BitmapFactory.decodeStream(it) }
        val zeilen = runBlocking { Texterkennung.zeilen(bild) }
        val e = Fototext.lesen(zeilen, heute)
        melden(
            "== $datei: ${e.funde.size} Termine (${e.art})\n" +
                "-- Text: " + e.text.replace("\n", " | ") + "\n" +
                e.funde.joinToString("\n") { "-> ${it.beginn}${if (it.ende != it.beginn) "–" + it.ende else ""} ${it.von ?: ""}${it.bis?.let { b -> "–$b" } ?: ""} ${it.titel}" },
        )
        return e
    }

    @Test fun gedruckt() {
        val schule = lesen("druck_schulkalender.jpg")
        assertTrue("Schulkalender: ${schule.funde.size}", schule.funde.size >= 7)
        assertTrue(schule.funde.any { it.titel.startsWith("Elternabend") && it.beginn == LocalDate.of(2027, 1, 21) })
        assertTrue(schule.funde.any { it.titel == "Winterferien" && it.ende == LocalDate.of(2027, 2, 5) })

        val arzt = lesen("druck_arztkarte.jpg")
        val t = arzt.funde.firstOrNull()
        assertTrue("Arztkarte: ${arzt.funde}", t != null && t.beginn == LocalDate.of(2027, 1, 20) && t.von?.hour == 9 && t.von?.minute == 45)

        val muell = lesen("druck_muell.jpg")
        assertTrue("Müll: ${muell.funde.size}", muell.funde.size >= 10)
    }

    @Test fun handschrift() {
        // Nur messen: wie viele der 4 Termine mit Datum (Zahnarzt, Elternabend, Geburtstag) erkannt werden
        val ergebnisse = listOf("hand_ordentlich.jpg", "hand_schoen.jpg", "hand_krakelig.jpg", "hand_eilig.jpg").map { d ->
            val e = lesen(d)
            val treffer = listOf(LocalDate.of(2027, 1, 14), LocalDate.of(2027, 1, 21), LocalDate.of(2027, 2, 3)).count { tag -> e.funde.any { it.beginn == tag } }
            "$d: $treffer von 3"
        }
        lesen("hand_echt_englisch.png")
        melden("== Handschrift: " + ergebnisse.joinToString(", "))
    }
}
