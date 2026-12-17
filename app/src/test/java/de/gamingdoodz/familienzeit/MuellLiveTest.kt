package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.daten.Muellorte
import de.gamingdoodz.familienzeit.daten.Muellquelle
import de.gamingdoodz.familienzeit.daten.Muellquellen
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * Fragt echte Abfallbetriebe ab (nur mit FZ_MUELL_LIVE=1, läuft im Workflow „Müllkalender-Orte“).
 * Prüft Zeitlarn (Kevs Ort, AWIDO), AbfallNavi, Jumomind und Abfall+ (Aalen, Walddorfhäslach u. a.).
 */
class MuellLiveTest {
    private fun orte(): Muellorte {
        val datei = listOf("../server/daten/abfall-orte.json", "server/daten/abfall-orte.json").map(::File).first { it.exists() }
        return Muellorte.lesen(datei.readText())
    }

    private fun pruefen(ortName: String, system: String, strasse: String? = null) {
        val ort = orte().suchen(ortName).first { it.name == ortName && it.betrieb.system == system }
        val strassen = Muellquellen.strassen(ort)
        println("$ortName (${ort.betrieb.name}): ${strassen.size} Straßen, z. B. ${strassen.take(5).map { it.name }}")
        val s = strasse?.let { n -> strassen.first { it.name == n } } ?: strassen.firstOrNull()
        val nummern = if (s != null) Muellquellen.hausnummern(ort, s) else emptyList()
        val h = nummern.firstOrNull()
        val q = Muellquelle(
            system = ort.betrieb.system, betrieb = ort.betrieb.kennung, basis = ort.betrieb.basis, betriebName = ort.betrieb.name,
            ort = ort.name, ortSchluessel = ort.schluessel, strasse = s?.name.orEmpty(), strasseSchluessel = s?.schluessel.orEmpty(),
            hausnummer = h?.name.orEmpty(), hausnummerSchluessel = h?.schluessel.orEmpty(),
        )
        val a = Muellquellen.abfuhren(q)
        val kommend = a.filter { !it.tag.isBefore(LocalDate.now()) }
        println("  ${q.adresse}: ${a.size} Abholungen, kommend ${kommend.size}, bis ${a.maxOfOrNull { it.tag }}")
        println("  Arten: ${Muell.arten(a).map { "${it.first} (${Muell.vorgewaehlt(it.first)}) ${it.second}" }}")
        println("  Nächste: ${kommend.sortedBy { it.tag }.take(8)}")
        assertTrue("$ortName ohne kommende Termine", kommend.isNotEmpty())
    }

    @Test fun echteBetriebe() {
        assumeTrue(System.getenv("FZ_MUELL_LIVE") == "1")
        val fehler = mutableListOf<String>()
        listOf(
            Triple("Zeitlarn", "awido", "Laub"),
            Triple("Lappersdorf", "awido", null),
            Triple("Kummerfeld", "navi", null),
            Triple("Aachen", "navi", null),
            Triple("Celle", "jumo", null),
            Triple("Darmstadt", "jumo", null),
            Triple("Aalen", "aio", "Ebnater Hauptstraße"),
            Triple("Landshut", "aio", null),
            Triple("Blüthen", "aio", null),
            Triple("Walddorfhäslach", "aio3", null),
            Triple("Essen", "aio3", null),
            Triple("Adelebsen", "aio3", null),
        ).forEach { (o, s, st) ->
            runCatching { pruefen(o, s, st) }.onFailure { fehler += "$o: $it"; println("FEHLER $o: $it") }
        }
        assertTrue(fehler.joinToString("\n"), fehler.isEmpty())
    }
}
