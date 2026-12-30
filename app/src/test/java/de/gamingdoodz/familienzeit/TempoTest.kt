package de.gamingdoodz.familienzeit

import androidx.test.core.app.ApplicationProvider
import de.gamingdoodz.familienzeit.daten.Abgleich
import de.gamingdoodz.familienzeit.daten.Datenbank
import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Umwandlung
import de.gamingdoodz.familienzeit.daten.Vorrat
import de.gamingdoodz.familienzeit.daten.Wiederholung
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random

/** Viele Termine: Die schnellen Wege müssen dasselbe liefern wie das Durchgehen aller Termine. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TempoTest {
    private val heute = LocalDate.of(2027, 1, 15)

    private fun termine(anzahl: Int, zufall: Random = Random(3)) = List(anzahl) { i ->
        val beginn = if (i % 50 == 0) LocalDate.of(2024, 2, 29) else heute.plusDays(zufall.nextLong(-1200, 400))
        val w = if (i % 3 == 0) Wiederholung.entries[zufall.nextInt(Wiederholung.entries.size)] else null
        Termin(
            id = "t%05d".format(i),
            titel = listOf("Turnen", "Geburtstag Nora", "Tag der Bäume", "Zahnarzt", "Opa wird 80")[i % 5],
            beginn = beginn,
            ende = beginn.plusDays(listOf(0L, 0, 0, 2, 90)[zufall.nextInt(5)]),
            von = if (i % 4 == 0) null else LocalTime.of(zufall.nextInt(24), 0),
            wiederholung = w,
            wiederholenBis = if (w != null && i % 2 == 0) beginn.plusDays(300) else null,
            ausgelassen = if (w != null && i % 7 == 0) setOf(beginn.plusDays(7), beginn.plusDays(14)) else emptySet(),
        )
    }

    @Test
    fun `Tag nachschlagen findet dasselbe wie alle durchgehen`() {
        val alle = termine(1500)
        val daten = Kalenderdaten(emptyList(), alle)
        for (i in -1300L..800L) {
            val tag = heute.plusDays(i)
            assertEquals("$tag", alle.mapNotNull { it.vorkommenAm(tag) }, daten.amRoh(tag))
        }
        // Schalttag und der 28. Februar in anderen Jahren
        for (tag in listOf(LocalDate.of(2028, 2, 29), LocalDate.of(2028, 2, 28), LocalDate.of(2029, 2, 28), LocalDate.of(2029, 3, 1))) {
            assertEquals("$tag", alle.mapNotNull { it.vorkommenAm(tag) }, daten.amRoh(tag))
        }
    }

    @Test
    fun `Ein halbes Jahr mit 5000 Terminen ist schnell da`() {
        val daten = Kalenderdaten(emptyList(), termine(5000))
        val vorher = System.nanoTime()
        repeat(181) { daten.am(heute.plusDays(it.toLong())) }
        val ms = (System.nanoTime() - vorher) / 1_000_000
        println("TEMPO 181 Tage, 5000 Termine: $ms ms")
        // Früher weit über eine Sekunde; großzügig, damit ein langsamer Rechner nicht stört
        assertTrue("$ms ms", ms < 1500)
    }

    @Test
    fun `Geburtstage werden weiter erkannt`() {
        for (t in listOf("Geburtstag Nora", "GEBURTSTAG von Nora", "Nora Geb.", "Nora B-Day", "Nora birthday", "🎂 Nora", "Nora WIRD 34")) {
            assertEquals(t, "Nora", Geburtstage.erkennen(t, null, heute)?.name)
        }
        assertEquals(null, Geburtstage.erkennen("Turnen", null, heute))
    }

    @Test
    fun `Vorrat liest nur Geändertes und bleibt sonst dieselbe Liste`() {
        val db = Datenbank(ApplicationProvider.getApplicationContext(), 3)
        var gelesen = 0
        val vorrat = Vorrat(db, Abgleich.TERMINE) { gelesen++; Umwandlung.termin(it) }
        db.vomServer(Abgleich.PERSONEN, JSONObject().put("id", "p1").put("name", "Anna"))
        termine(200).forEach { db.lokalAnlegen(Abgleich.TERMINE, it.id, Umwandlung.felder(it.copy(personen = listOf("p1")))) }
        val erste = vorrat.auffrischen()
        assertEquals(200, erste.size)
        assertEquals(200, gelesen)

        // Einkaufsliste abgehakt: Termine bleiben unberührt
        db.lokalAnlegen(Abgleich.EINKAUF, "e1", JSONObject().put("title", "Milch"))
        assertSame(erste, vorrat.auffrischen())
        assertEquals(200, gelesen)

        // Einer geändert, einer gelöscht, einer neu
        db.lokalAendern(Abgleich.TERMINE, "t00005", JSONObject().put("title", "Neu"))
        db.lokalLoeschen(Abgleich.TERMINE, "t00006")
        db.vomServer(Abgleich.TERMINE, listOf(Umwandlung.felder(termine(1)[0]).put("id", "a0")))
        val zweite = vorrat.auffrischen()
        assertNotSame(erste, zweite)
        assertEquals(202, gelesen)
        assertEquals("Neu", zweite.first { it.id == "t00005" }.titel)
        assertTrue(zweite.none { it.id == "t00006" })
        assertEquals("a0", zweite.first().id)
        assertEquals(db.alle(Abgleich.TERMINE).map { it.getString("id") }, zweite.map { it.id })

        // Server schickt dasselbe noch einmal: gleiche Liste
        db.vomServer(Abgleich.TERMINE, db.eintrag(Abgleich.TERMINE, "t00009")!!)
        assertSame(zweite, vorrat.auffrischen())

        // Person gelöscht: verschwindet aus allen Terminen
        db.entfernt(Abgleich.PERSONEN, listOf("p1"))
        assertTrue(vorrat.auffrischen().all { it.personen.isEmpty() })

        db.leeren()
        assertTrue(vorrat.auffrischen().isEmpty())
        db.close()
    }
}
