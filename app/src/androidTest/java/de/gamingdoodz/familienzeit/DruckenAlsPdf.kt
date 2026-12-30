package de.gamingdoodz.familienzeit

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.ui.druck.Druck
import de.gamingdoodz.familienzeit.ui.druck.Druckauftrag
import de.gamingdoodz.familienzeit.ui.druck.Druckausgabe
import de.gamingdoodz.familienzeit.ui.druck.Druckdesign
import de.gamingdoodz.familienzeit.ui.druck.Druckvorlage
import de.gamingdoodz.familienzeit.ui.druck.Papier
import de.gamingdoodz.familienzeit.ui.gruss.Anlass
import de.gamingdoodz.familienzeit.ui.gruss.Design
import de.gamingdoodz.familienzeit.ui.gruss.Karte
import de.gamingdoodz.familienzeit.ui.gruss.Kartenblatt
import de.gamingdoodz.familienzeit.ui.gruss.kartePdf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs

/** Echte PDFs auf dem Gerät: jede Vorlage in A4 und A3 schreiben, wieder öffnen, Größe, Seiten und Inhalt prüfen. */
@RunWith(AndroidJUnit4::class)
class DruckenAlsPdf {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val ab = LocalDate.of(2027, 1, 1)

    private val daten = Kalenderdaten(
        listOf(Person("a", "Anna", 1), Person("b", "Ben", 2), Person("m", "Mia", 3)),
        listOf(
            Termin("1", "Zahnarzt", ab.plusDays(11), von = LocalTime.of(9, 30), personen = listOf("a")),
            Termin("2", "Turnen", ab.plusDays(3), von = LocalTime.of(16, 0), personen = listOf("m"), wiederholung = Wiederholung.WOECHENTLICH),
            Termin("3", "Skiurlaub", ab.plusDays(28), ab.plusDays(33), personen = listOf("a", "b", "m")),
        ),
    )

    /** Mittlerer Unterschied der drei Farben, 0 bis 255. */
    private fun abstand(a: Int, b: Int) = (abs(Color.red(a) - Color.red(b)) + abs(Color.green(a) - Color.green(b)) + abs(Color.blue(a) - Color.blue(b))) / 3.0

    @Test fun alleVorlagen() = runBlocking {
        val messer = TextMeasurer(createFontFamilyResolver(app), Density(1f), LayoutDirection.Ltr, cacheSize = 0)
        // Jede Vorlage in beiden Größen, dazu jedes Design einmal
        val alle = Druckvorlage.entries.flatMap { v -> Papier.entries.map { p -> Druckauftrag(v, ab, personen = daten.personen.map { it.id }, papier = p) } } +
            Druckdesign.entries.map { Druckauftrag(Druckvorlage.PLANER, ab, personen = daten.personen.map { p -> p.id }, design = it) }
        alle.forEach { auftrag ->
            val v = auftrag.vorlage
            val p = auftrag.papier
            run {
                val datei = File(app.cacheDir, "druck.pdf")
                val start = System.currentTimeMillis()
                datei.outputStream().use { Druckausgabe.pdf(Druck(auftrag, daten, messer = messer), it) }
                Log.i("DRUCK", "${v.titel} ${auftrag.design.titel} ${p.titel}: ${auftrag.seiten} Seiten, ${datei.length() / 1024} KB in ${System.currentTimeMillis() - start} ms")
                assertTrue("${v.titel} ${p.titel} ist zu groß zum Verschicken", datei.length() < 15_000_000)
                PdfRenderer(ParcelFileDescriptor.open(datei, ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
                    assertEquals(auftrag.seiten, pdf.pageCount)
                    for (nr in 0 until pdf.pageCount) pdf.openPage(nr).use { seite ->
                        assertEquals(auftrag.breite, seite.width)
                        assertEquals(auftrag.hoehe, seite.height)
                        val bild = Bitmap.createBitmap(seite.width, seite.height, Bitmap.Config.ARGB_8888)
                        bild.eraseColor(Color.WHITE)
                        seite.render(bild, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        val farben = (0 until bild.height step 7).flatMap { y -> (0 until bild.width step 7).map { x -> bild.getPixel(x, y) } }.toSet()
                        assertTrue("${v.titel} Blatt ${nr + 1} ist leer", farben.size > 10)
                        // Das PDF sieht aus wie die Vorschau (die Bildertests zeigen sie)
                        val vorschau = Druckausgabe.bild(Druck(auftrag, daten, messer = messer), nr, seite.width).asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
                        val abweichung = (0 until bild.height step 3).flatMap { y -> (0 until bild.width step 3).map { x -> abstand(bild.getPixel(x, y), vorschau.getPixel(x, y)) } }.average()
                        Log.i("DRUCK", "${v.titel} ${auftrag.design.titel} ${p.titel} Blatt ${nr + 1}: Abweichung von der Vorschau ${"%.1f".format(abweichung)}")
                        assertTrue("${v.titel} ${auftrag.design.titel} Blatt ${nr + 1} sieht im PDF anders aus: $abweichung", abweichung < 8)
                        // Zum Ansehen, emulator.sh holt die Bilder ab
                        if (nr <= 1) File(app.getExternalFilesDir(null), "druck_${v.name.lowercase()}_${auftrag.design.name.lowercase()}_${p.titel}_$nr.png").outputStream().use { bild.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        bild.recycle()
                    }
                }
            }
        }
    }

    /** Karten auf Papier: falten, vier auf einem Blatt oder groß. */
    @Test fun karten() {
        val messer = TextMeasurer(createFontFamilyResolver(app), Density(1f), LayoutDirection.Ltr, cacheSize = 0)
        val karte = Karte(Design.BALLONS, "Mia", "Alles Liebe zum Geburtstag!", "Anna und Ben", 8, Anlass.GEBURTSTAG)
        Kartenblatt.entries.forEach { k ->
            val datei = File(app.cacheDir, "karte.pdf")
            datei.outputStream().use { kartePdf(karte, messer, k, it) }
            Log.i("DRUCK", "Karte ${k.titel}: ${datei.length() / 1024} KB")
            assertTrue(datei.length() < 20_000_000)
            PdfRenderer(ParcelFileDescriptor.open(datei, ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
                assertEquals(1, pdf.pageCount)
                pdf.openPage(0).use { seite ->
                    assertEquals(k.quer, seite.width > seite.height)
                    val bild = Bitmap.createBitmap(seite.width, seite.height, Bitmap.Config.ARGB_8888)
                    bild.eraseColor(Color.WHITE)
                    seite.render(bild, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    val farben = (0 until bild.height step 7).flatMap { y -> (0 until bild.width step 7).map { x -> bild.getPixel(x, y) } }.toSet()
                    assertTrue("${k.titel} ist leer", farben.size > 10)
                    File(app.getExternalFilesDir(null), "druck_karte_${k.name.lowercase()}.png").outputStream().use { bild.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        }
    }
}
