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
import androidx.compose.ui.geometry.Size
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.AufgabenArt
import de.gamingdoodz.familienzeit.daten.AufgabenTakt
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Info
import de.gamingdoodz.familienzeit.ui.druck.notfallNummern
import de.gamingdoodz.familienzeit.ui.druck.plangruppen
import de.gamingdoodz.familienzeit.ui.gruss.Kartenblatt
import de.gamingdoodz.familienzeit.ui.gruss.kartenPlaetze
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

    private val montag = LocalDate.of(2027, 1, 11)
    private fun plan(vararg a: Aufgabe, haken: List<Haken> = emptyList(), wer: List<String> = listOf("a", "b"), offene: Boolean = true) =
        plangruppen(a.toList(), haken, setOf("a", "b"), wer, montag, offene)

    @Test fun aufgabenplanVerteiltAufPersonen() {
        val gruppen = plan(
            Aufgabe("1", "Tisch decken", listOf("a", "b"), takt = AufgabenTakt.TAEGLICH, art = AufgabenArt.ABWECHSELND),
            Aufgabe("2", "Einkaufen", listOf("a", "b"), montag.plusDays(5), art = AufgabenArt.GEMEINSAM),
            Aufgabe("3", "Pflanzen gießen", takt = AufgabenTakt.WOECHENTLICH),
        )
        assertEquals(listOf(listOf("a"), listOf("b"), listOf("a", "b"), emptyList()), gruppen.map { it.leute })
        // Beim Abwechseln hat an jedem Tag genau einer das Kästchen
        val a = gruppen[0].zeilen.single().tage
        val b = gruppen[1].zeilen.single().tage
        assertTrue((a intersect b).isEmpty())
        assertEquals(7, (a + b).size)
        assertEquals(setOf(montag.plusDays(5)), gruppen[2].zeilen.single().tage)
        assertEquals(listOf(listOf("a"), listOf("a", "b"), emptyList()), plan(
            Aufgabe("1", "X", listOf("a", "b"), montag), Aufgabe("2", "Y", listOf("a", "b"), montag, art = AufgabenArt.GEMEINSAM), Aufgabe("3", "Z", tag = montag),
            wer = listOf("a"),
        ).map { it.leute })
    }

    @Test fun aufgabenplanOhneErledigtes() {
        val offen = Aufgabe("1", "Rad reparieren", listOf("a"))
        val alt = Aufgabe("2", "Paket abholen", listOf("a"), montag.minusDays(3))
        val fertig = Aufgabe("3", "Fertig", listOf("a"), montag.plusDays(1))
        val haken = listOf(Haken("h", "3", "a", montag))
        assertEquals(listOf("Paket abholen", "Rad reparieren"), plan(offen, alt, fertig, haken = haken).single().zeilen.map { it.titel })
        assertTrue(plan(offen, alt, offene = false).isEmpty())
    }

    /** WLAN-Passwort und Ähnliches kommt nur aufs Blatt, wenn man es selbst anhakt. */
    @Test fun notfallblattNurMitNummern() {
        val infos = listOf(Info("arzt", "Kinderarzt", "030 1234"), Info("wlan", "WLAN", notiz = "geheim"))
        assertEquals(listOf("arzt"), notfallNummern(infos, emptyList()))
        assertEquals(listOf("wlan"), notfallNummern(infos, listOf("arzt", "wlan")))
        assertEquals("Notfallblatt A4", Druckausgabe.name(auftrag(Druckvorlage.NOTFALL)))
        assertEquals("Aufgabenplan KW 2 2027 A4", Druckausgabe.name(auftrag(Druckvorlage.AUFGABEN)))
    }

    @Test fun volleBlaetterZeichnen() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val viele = List(70) { Aufgabe("$it", "Aufgabe mit einem ziemlich langen Namen $it", listOf("a", "b"), takt = AufgabenTakt.TAEGLICH, sterne = 5) }
        val infos = List(40) { Info("$it", "Nummer $it", "030 $it", notiz = "Lange Notiz ".repeat(60)) }
        listOf(Druckvorlage.AUFGABEN, Druckvorlage.NOTFALL).forEach { v ->
            val a = auftrag(v).copy(nummern = infos.map { it.id })
            val d = Druck(a, Kalenderdaten(listOf(Person("a", "Anna", 1), Person("b", "Ben", 2)), emptyList()), viele, infos = infos, messer = TextMeasurer(createFontFamilyResolver(app), Density(1f), LayoutDirection.Ltr, cacheSize = 0))
            Druckausgabe.bild(d, 0, 400)
        }
    }

    /** Karten bleiben ganz auf dem Blatt und auf ihrer Hälfte oder ihrem Viertel. */
    @Test fun kartenAufDemBlatt() {
        Kartenblatt.entries.forEach { k ->
            val g = if (k.quer) Size(842f, 595f) else Size(595f, 842f)
            val plaetze = kartenPlaetze(k, g)
            assertEquals(if (k == Kartenblatt.VIER) 4 else 1, plaetze.size)
            plaetze.forEachIndexed { i, r ->
                assertTrue(r.left >= 19f && r.top >= 19f && r.right <= g.width - 19f && r.bottom <= g.height - 19f)
                assertEquals(0.8f, r.width / r.height, 0.001f)
                plaetze.drop(i + 1).forEach { assertTrue(!r.overlaps(it)) }
            }
        }
        assertTrue(kartenPlaetze(Kartenblatt.FALTEN, Size(842f, 595f)).single().left > 421f)
    }
}
