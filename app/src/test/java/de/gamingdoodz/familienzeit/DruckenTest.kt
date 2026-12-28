package de.gamingdoodz.familienzeit

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Sicht
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.druck.Druck
import de.gamingdoodz.familienzeit.ui.druck.Druckauftrag
import de.gamingdoodz.familienzeit.ui.druck.Druckausgabe
import de.gamingdoodz.familienzeit.ui.druck.Druckdesign
import de.gamingdoodz.familienzeit.ui.druck.Druckvorlage
import de.gamingdoodz.familienzeit.ui.druck.Papier
import de.gamingdoodz.familienzeit.ui.druck.druckBeginn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Kalender zum Ausdrucken: Zeitraum, Blätter und was darauf darf. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class DruckenTest {
    private val tag = LocalDate.of(2027, 1, 12)

    private fun druck(auftrag: Druckauftrag, vararg termine: Termin): Druck {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val daten = Kalenderdaten(listOf(Person("a", "Anna", 1), Person("b", "Ben", 2)), termine.toList())
        return Druck(auftrag, daten, messer = TextMeasurer(createFontFamilyResolver(app), Density(1f), LayoutDirection.Ltr, cacheSize = 0))
    }

    private fun auftrag(v: Druckvorlage, vararg wer: String = arrayOf("a", "b")) = Druckauftrag(v, tag, personen = wer.toList())

    @Test fun beginntMitDemNaechstenZeitraumWennDieserFastVorbeiIst() {
        assertEquals(LocalDate.of(2026, 12, 1), druckBeginn(Druckvorlage.PLANER, LocalDate.of(2026, 12, 20)))
        assertEquals(LocalDate.of(2027, 1, 1), druckBeginn(Druckvorlage.PLANER, LocalDate.of(2026, 12, 28)))
        assertEquals(LocalDate.of(2027, 2, 1), druckBeginn(Druckvorlage.MONAT, LocalDate.of(2027, 1, 31)))
        assertEquals(LocalDate.of(2026, 12, 28), druckBeginn(Druckvorlage.WOCHE, LocalDate.of(2026, 12, 31)))
        assertEquals(LocalDate.of(2027, 1, 4), druckBeginn(Druckvorlage.WOCHE, LocalDate.of(2027, 1, 1)))
        assertEquals(LocalDate.of(2027, 1, 1), druckBeginn(Druckvorlage.JAHR, LocalDate.of(2026, 9, 1)))
        assertEquals(LocalDate.of(2026, 1, 1), druckBeginn(Druckvorlage.GEBURTSTAGE, LocalDate.of(2026, 11, 30)))
    }

    @Test fun blaetterUndNamen() {
        assertEquals(13, auftrag(Druckvorlage.JAHR).seiten)
        assertEquals(LocalDate.of(2027, 12, 1), auftrag(Druckvorlage.JAHR).beginn(12))
        val drei = auftrag(Druckvorlage.PLANER).copy(anzahl = 3, papier = Papier.A3)
        assertEquals(LocalDate.of(2027, 3, 1), drei.beginn(2))
        assertEquals("Familienplaner Januar 2027 bis März 2027 A3", Druckausgabe.name(drei))
        assertEquals("Jahreskalender 2027 A4", Druckausgabe.name(auftrag(Druckvorlage.JAHR)))
        assertTrue(auftrag(Druckvorlage.MONAT).let { it.breite > it.hoehe })
    }

    @Test fun privatesNurAufWunsch() {
        val offen = Termin("1", "Zahnarzt", tag, personen = listOf("a"))
        val geheim = Termin("2", "Geheim", tag, personen = listOf("a"), sicht = Sicht.NUR_ICH)
        val a = auftrag(Druckvorlage.PLANER)
        assertEquals(listOf("Zahnarzt"), druck(a, offen, geheim).am(tag).map { it.titel })
        assertEquals(setOf("Zahnarzt", "Geheim"), druck(a.copy(mitPrivaten = true), offen, geheim).am(tag).map { it.titel }.toSet())
        assertTrue(druck(a.copy(mitTerminen = false), offen).am(tag).isEmpty())
    }

    /** Leer zum Selberschreiben: nichts aus der Familie steht darauf, auch keine Geburtstage. */
    @Test fun leereBlaetter() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val daten = Kalenderdaten(listOf(Person("a", "Anna", 1, geburtstag = LocalDate.of(1990, 1, 14))), listOf(Termin("1", "Zahnarzt", tag, personen = listOf("a"))))
        fun d(a: Druckauftrag) = Druck(a, daten, messer = TextMeasurer(createFontFamilyResolver(app), Density(1f), LayoutDirection.Ltr, cacheSize = 0))
        assertEquals(1, d(auftrag(Druckvorlage.GEBURTSTAGE)).geburtstage(2027).size)
        Druckvorlage.entries.forEach { v ->
            val leer = d(auftrag(v).copy(mitTerminen = false, mitNamen = false))
            assertTrue(leer.am(tag).isEmpty() && leer.geburtstage(2027).isEmpty())
            Druckausgabe.bild(leer, leer.auftrag.seiten - 1, 300)
            Druckausgabe.bild(d(auftrag(v).copy(mitTerminen = false, personen = emptyList())), 0, 300)
        }
        assertEquals("Familienplaner leer Januar 2027 A4", Druckausgabe.name(auftrag(Druckvorlage.PLANER).copy(mitTerminen = false)))
    }

    @Test fun nurGewaehltePersonen() {
        val termine = arrayOf(
            Termin("1", "Anna allein", tag, personen = listOf("a")),
            Termin("2", "Ben allein", tag, personen = listOf("b")),
            Termin("3", "Beide", tag, personen = listOf("a", "b")),
            Termin("4", "Ohne Person", tag),
        )
        assertEquals(setOf("Anna allein", "Beide", "Ohne Person"), druck(auftrag(Druckvorlage.MONAT, "a"), *termine).am(tag).map { it.titel }.toSet())
    }

    /** Jedes Design passt auf jede Vorlage und in jeden Monat. */
    @Test fun alleDesignsZeichnen() {
        Druckdesign.entries.forEach { design ->
            Druckvorlage.entries.forEach { v -> Druckausgabe.bild(druck(auftrag(v).copy(design = design)), auftrag(v).seiten - 1, 200) }
            val jahr = auftrag(Druckvorlage.PLANER).copy(design = design, anzahl = 12)
            for (nr in 0 until 12) Druckausgabe.bild(druck(jahr), nr, 120)
        }
    }

    /** Jede Vorlage lässt sich zeichnen, mit Terminen, ohne Personen und in beiden Größen. */
    @Test fun alleVorlagenZeichnen() {
        val lang = Termin("1", "Sehr langer Titel mit vielen Wörtern, der nirgends ganz hineinpasst und umbrechen muss", tag, tag.plusDays(9), personen = listOf("a"))
        Druckvorlage.entries.forEach { v ->
            Papier.entries.forEach { p ->
                val a = auftrag(v).copy(papier = p)
                val bild = Druckausgabe.bild(druck(a, lang), a.seiten - 1, 300)
                assertEquals(300, bild.width)
                assertEquals(v.quer, bild.width > bild.height)
            }
            Druckausgabe.bild(druck(auftrag(v).copy(personen = emptyList())), 0, 200)
        }
    }
}
