package de.gamingdoodz.familienzeit

import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.gamingdoodz.familienzeit.daten.Fototext
import de.gamingdoodz.familienzeit.ui.foto.Texterkennung
import de.gamingdoodz.familienzeit.ui.foto.Textmodell
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Echte Texterkennung (freie PaddleOCR-Modelle, ONNX Runtime) auf dem Emulator mit Beispielfotos aus
 * androidTest/assets/fotos. Die Modelle lädt der Test wie die App aus dem Release „texterkennung-de“.
 * Gedrucktes und ordentliche Handschrift müssen klappen, der Rest wird gemessen und im Protokoll gezeigt (Zeilen „FOTO …“).
 */
@RunWith(AndroidJUnit4::class)
class FotoErkennung {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val heute = LocalDate.of(2026, 12, 16)

    private fun melden(text: String) {
        text.lines().forEach { android.util.Log.i("FOTO", it) }
        instr.sendStatus(0, Bundle().apply { putString("stream", text.lines().joinToString("") { "FOTO $it\n" }) })
    }

    private val app = instr.targetContext

    @Before fun modellLaden() = runBlocking { Textmodell.jetztLaden(app) }

    private fun lesen(datei: String): Fototext.Ergebnis {
        val bild = instr.context.assets.open("fotos/$datei").use { BitmapFactory.decodeStream(it) }
        val start = System.currentTimeMillis()
        val zeilen = runBlocking { Texterkennung.zeilen(app, bild) }
        melden("== $datei: gelesen in ${System.currentTimeMillis() - start} ms")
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

    /** Familienplaner mit Handschrift (erfunden, schräg fotografiert): Tag aus der Zeile, Person aus der Spalte. */
    @Test fun familienplaner() {
        val bild = instr.context.assets.open("fotos/planer_handschrift.jpg").use { BitmapFactory.decodeStream(it) }
        val start = System.currentTimeMillis()
        val e = runBlocking { Texterkennung.planer(app, Texterkennung.zeilen(app, bild), bild, heute) { null } }
        melden("== Familienplaner in ${System.currentTimeMillis() - start} ms: ${e?.monat} ${e?.spalten}\n" + e?.funde.orEmpty().joinToString("\n") { "-> ${it.beginn}–${it.ende} ${it.von}–${it.bis} ${it.titel} ${it.spalten}" })
        assertTrue("Kein Planer erkannt", e != null)
        assertTrue("${e!!.monat} ${e.spalten}", e.monat == java.time.YearMonth.of(2027, 3) && e.spalten == listOf("Anna", "Jonas", "Mia", "Ben", "Alle"))
        assertTrue("Über Nacht", e.funde.any { it.beginn.dayOfMonth == 5 && it.ende.dayOfMonth == 6 && it.von?.hour == 16 && it.bis?.hour == 10 && it.spalten == listOf("Anna") })
        assertTrue("Kleine Minuten", e.funde.any { it.beginn.dayOfMonth == 3 && it.von?.minute == 30 && it.bis?.hour == 12 })
        assertTrue("Spalte", e.funde.any { it.titel == "Zahnarzt" && it.beginn.dayOfMonth == 8 && it.spalten == listOf("Jonas") })
    }

    @Test fun handschrift() {
        // Nur messen: wie viele der 4 Termine mit Datum (Zahnarzt, Elternabend, Geburtstag) erkannt werden
        val ergebnisse = listOf("hand_ordentlich.jpg", "hand_schoen.jpg", "hand_krakelig.jpg", "hand_eilig.jpg").map { d ->
            val e = lesen(d)
            val treffer = listOf(LocalDate.of(2027, 1, 14), LocalDate.of(2027, 1, 21), LocalDate.of(2027, 2, 3)).count { tag -> e.funde.any { it.beginn == tag } }
            "$d: $treffer von 3"
        }
        val echt = lesen("hand_echt_englisch.png")
        melden("== Handschrift: " + ergebnisse.joinToString(", "))
        assertTrue("Ordentliche Handschrift: $ergebnisse", ergebnisse[0].endsWith("3 von 3"))
        assertTrue("Echte Handschrift: ${echt.text}", echt.text.contains("line", ignoreCase = true))
    }
}
