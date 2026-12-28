package de.gamingdoodz.familienzeit

import android.app.Application
import de.gamingdoodz.familienzeit.daten.Aufraeumen
import de.gamingdoodz.familienzeit.daten.Gemeinsam
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Sicht
import de.gamingdoodz.familienzeit.daten.Teilen
import de.gamingdoodz.familienzeit.daten.Teilen.Gesehen
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Umwandlung
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** „Auch zeigen in“: was in den anderen Gruppen passiert, und dass dort nichts Fremdes angefasst wird. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class GruppenTeilenTest {
    private val tag = LocalDate.of(2027, 1, 2)
    private val essen = Termin(
        "o1", "Essen mit allen", tag, von = LocalTime.of(18, 0), bis = LocalTime.of(20, 0), personen = listOf("p1"), bringt = "p1",
        ort = "Gasthaus", notiz = "Kuchen", erinnerungen = listOf(60), geteiltIn = mapOf("fb" to "k1"),
    )
    private val kopie = Termin(
        "k1", "Essen mit allen", tag, von = LocalTime.of(18, 0), bis = LocalTime.of(20, 0),
        ort = "Gasthaus", notiz = "Kuchen", erinnerungen = listOf(60), kopie = true,
    )
    private val gesehen = listOf(Gesehen("k1", "fb", "o1"))

    private fun daten(vararg t: Termin) = Kalenderdaten(emptyList(), t.toList())
    private fun plan(o: List<Termin>, b: Kalenderdaten, g: List<Gesehen> = gesehen, neu: Set<String> = emptySet(), unlesbar: Set<String> = emptySet()) =
        Teilen.plan(o, mapOf("fb" to b), g, neu, unlesbar = unlesbar)

    @Test fun neuGeteiltLegtKopieOhnePersonenAn() {
        val p = plan(listOf(essen), daten(), emptyList(), neu = setOf("k1"))
        assertEquals(listOf(kopie), p.kopien["fb"])
        assertEquals(gesehen, p.gesehen)
        // Beim nächsten Mal ist nichts mehr zu tun
        assertTrue(plan(listOf(essen), daten(kopie)).kopien.isEmpty())
    }

    @Test fun aenderungGehtMitPersonenDortBleiben() {
        val dort = kopie.copy(personen = listOf("b1"))
        val neu = plan(listOf(essen.copy(titel = "Essen", von = LocalTime.of(19, 0))), daten(dort)).kopien["fb"]!!.single()
        assertEquals("Essen", neu.titel)
        assertEquals(LocalTime.of(19, 0), neu.von)
        assertEquals(listOf("b1"), neu.personen)
    }

    @Test fun papierkorbUndZurueck() {
        val weg = plan(listOf(essen.copy(geloeschtAm = Instant.now())), daten(kopie))
        val k = weg.kopien["fb"]!!.single()
        assertTrue(k.imPapierkorb && k.kopieZurueckgezogen)
        assertEquals(listOf(kopie), plan(listOf(essen), daten(k), weg.gesehen).kopien["fb"])
    }

    @Test fun dortEntferntBleibtWeg() {
        val entfernt = kopie.copy(geloeschtAm = Instant.now())
        assertTrue(plan(listOf(essen), daten(entfernt)).kopien.isEmpty())
        // auch, wenn der Papierkorb dort geleert ist
        assertTrue(plan(listOf(essen), daten()).kopien.isEmpty())
    }

    @Test fun nichtMehrGeteiltPrivatOderVerschwunden() {
        assertTrue(plan(listOf(essen.copy(geteiltIn = emptyMap())), daten(kopie)).kopien["fb"]!!.single().imPapierkorb)
        assertTrue(plan(listOf(essen.copy(sicht = Sicht.NUR_ICH)), daten(kopie)).kopien["fb"]!!.single().imPapierkorb)
        val ohne = plan(emptyList(), daten(kopie))
        assertTrue(ohne.kopien["fb"]!!.single().imPapierkorb)
        assertTrue(ohne.gesehen.isEmpty())
        // Da, aber gerade nicht lesbar: nichts tun
        assertTrue(plan(emptyList(), daten(kopie), unlesbar = setOf("o1")).kopien.isEmpty())
    }

    @Test fun aufraeumenAlterTermineBleibtInDerEigenenGruppe() {
        val alt = essen.copy(geloeschtAm = Instant.now(), raeumen = Aufraeumen.AUTO)
        val p = plan(listOf(alt), daten(kopie))
        assertTrue(p.kopien.isEmpty())
        assertTrue(plan(emptyList(), daten(kopie), p.gesehen).kopien.isEmpty())
    }

    /** Jemand aus der einen Gruppe trägt von Hand Verweise ein: in der anderen darf nichts entstehen oder sich ändern. */
    @Test fun gefaelschteVerweiseBewirkenNichts() {
        val echt = Termin("wichtig", "Arzt", tag)
        val falsch = essen.copy(id = "o9", geteiltIn = mapOf("fb" to "wichtig"))
        assertTrue(plan(listOf(falsch), daten(echt), emptyList()).kopien.isEmpty())
        assertTrue(plan(listOf(falsch.copy(geloeschtAm = Instant.now())), daten(echt), emptyList()).kopien.isEmpty())
        // Neue Einträge, die niemand auf diesem Handy geteilt hat
        val viele = (1..50).map { essen.copy(id = "x$it", geteiltIn = mapOf("fb" to "y$it")) }
        assertTrue(plan(viele, daten(), emptyList()).kopien.isEmpty())
        // Verweis auf die Kopie eines anderen Termins
        assertTrue(plan(listOf(essen, essen.copy(id = "o2", titel = "Quatsch")), daten(kopie)).kopien.isEmpty())
    }

    @Test fun aufgeteilteSerieEinesAnderenKommtMitAberBegrenzt() {
        val serie = essen.copy(wiederholung = Wiederholung.WOECHENTLICH, ausgelassen = setOf(tag.plusDays(7)))
        val einzeln = (1..5).map { essen.copy(id = "e$it", beginn = tag.plusDays(8), ende = tag.plusDays(8), geteiltIn = mapOf("fb" to "n$it")) }
        val p = plan(listOf(serie) + einzeln, daten(kopie))
        assertEquals(1, p.kopien["fb"]!!.count { it.id != "k1" })
        assertEquals(1, p.gesehen.count { it.fremd })
    }

    @Test fun speichernUndLesen() {
        fun hin(t: Termin) = Umwandlung.termin(Umwandlung.felder(t).put("id", t.id))!!
        assertEquals(mapOf("fb" to "k1"), hin(essen).geteiltIn)
        assertTrue(hin(kopie).kopie)
        assertFalse(hin(kopie).kopieZurueckgezogen)
        // In der Kopie steht nichts über die Herkunft
        assertEquals("""{"kopie":true}""", Teilen.schreiben(kopie))
        assertEquals("", Teilen.schreiben(essen.copy(geteiltIn = emptyMap())))
        assertTrue(Teilen.lesen(essen.copy(geteiltIn = emptyMap()), "kaputt").geteiltIn.isEmpty())
    }

    @Test fun nurEinmalInDerGemeinsamenAnsicht() {
        val a = daten(essen)
        val b = daten(kopie, Termin("b2", "Turnen", tag))
        fun titel(d: Kalenderdaten) = d.am(tag).map { it.titel }.sorted()
        assertEquals(listOf("Essen mit allen", "Turnen"), titel(Gemeinsam.zusammen(a, listOf(Gemeinsam.Fremd(1, "B", b)))))
        assertEquals(listOf("Essen mit allen", "Turnen"), titel(Gemeinsam.zusammen(b, listOf(Gemeinsam.Fremd(0, "A", a)))))
        // Beide sind nicht die angezeigte Familie: das Original bleibt
        val c = Gemeinsam.zusammen(daten(), listOf(Gemeinsam.Fremd(0, "A", a), Gemeinsam.Fremd(1, "B", b)))
        assertEquals("o1", c.am(tag).single { it.titel == "Essen mit allen" }.id)
        val fremde = listOf(Gemeinsam.Fremd(1, "B", daten(Termin("b2", "Turnen", tag))))
        assertSame(fremde, Teilen.nurEinmal(daten(), fremde))
    }

    @Test fun gleicheTermine() {
        val neu = Termin("", "Essen mit allen", tag, von = LocalTime.of(12, 0))
        assertEquals("o1", Teilen.gleiche(neu, daten(essen)).single().termin.id)
        // Geteilter Termin zählt nur einmal, ein anderer in der anderen Gruppe mit deren Namen
        assertEquals(listOf(null), Teilen.gleiche(neu, daten(essen), listOf(Gemeinsam.Fremd(1, "B", daten(kopie)))).map { it.gruppe })
        assertEquals("B", Teilen.gleiche(neu, daten(), listOf(Gemeinsam.Fremd(1, "B", daten(kopie)))).single().gruppe)
        assertTrue(Teilen.gleiche(neu.copy(titel = ""), daten(essen)).isEmpty())
        assertTrue(Teilen.gleiche(neu.copy(beginn = tag.plusDays(1), ende = tag.plusDays(1)), daten(essen)).isEmpty())
        assertNull(Teilen.gleiche(neu.copy(titel = "Zahnarzt"), daten(essen)).firstOrNull())
    }
}
