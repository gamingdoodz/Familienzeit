package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.daten.Muellorte
import de.gamingdoodz.familienzeit.daten.Muellquelle
import de.gamingdoodz.familienzeit.daten.Muellquellen
import de.gamingdoodz.familienzeit.daten.Wahl
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * Fragt echte Abfallbetriebe ab (nur mit FZ_MUELL_LIVE=1, läuft im Workflow „Müllkalender-Orte“).
 * Prüft Munningen (AWIDO), AbfallNavi, Jumomind und Abfall+ (Aalen, Walddorfhäslach u. a.).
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
        val s = strasse?.let { n -> strassen.firstOrNull { it.name == n } ?: run { println("  Straße $n fehlt"); null } } ?: strassen.firstOrNull()
        val mitKlammer = strassen.filter { "(" in it.name || "-" in it.name }.take(15).map { it.name }
        if (mitKlammer.isNotEmpty()) println("  Straßen mit Zusatz: $mitKlammer")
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
        println("  Je Art kommend: ${kommend.groupBy { it.art }.map { (art, l) -> "$art=${l.size} (${l.minOf { it.tag }}..${l.maxOf { it.tag }})" }}")
        assertTrue("$ortName ohne kommende Termine", kommend.isNotEmpty())
    }

    private fun stadt(ortName: String, suche: String, nummer: String?) {
        val ort = orte().suchen(ortName).first { it.name == ortName && it.betrieb.system == "stadt" }
        val st = Muellquellen.strassenSuchen(ort, suche)
        println("$ortName (${ort.betrieb.name}): Suche „$suche“: ${st.take(5).map { it.name }}")
        val s = st.first()
        val nummern = Muellquellen.hausnummern(ort, s)
        val h = nummer?.let { Wahl(it, it) } ?: nummern.firstOrNull()
        val q = Muellquelle(
            system = "stadt", betrieb = ort.betrieb.kennung, betriebName = ort.betrieb.name, ort = ort.name, ortSchluessel = ort.schluessel,
            strasse = s.name, strasseSchluessel = s.schluessel, hausnummer = h?.name.orEmpty(), hausnummerSchluessel = h?.schluessel.orEmpty(),
        )
        val a = Muellquellen.abfuhren(q)
        val kommend = a.filter { !it.tag.isBefore(LocalDate.now()) }
        println("  ${q.adresse}: ${a.size} Abholungen, kommend ${kommend.size}, bis ${a.maxOfOrNull { it.tag }}")
        println("  Arten: ${Muell.arten(a).map { "${it.first} (${Muell.vorgewaehlt(it.first)}) ${it.second}" }}")
        assertTrue("$ortName ohne kommende Termine", kommend.isNotEmpty())
    }

    @Test fun grossstaedte() {
        assumeTrue(System.getenv("FZ_MUELL_LIVE") == "1")
        val fehler = mutableListOf<String>()
        listOf(Triple("Berlin", "Kurfürstend", "21"), Triple("Köln", "Aachener", "50"), Triple("Leipzig", "Karl-Liebknecht", null), Triple("Stuttgart", "Königstr", "1")).forEach { (o, s, n) ->
            // Ein zweiter Versuch, falls ein Server kurz nicht antwortet
            runCatching { runCatching { stadt(o, s, n) }.getOrElse { Thread.sleep(3000); stadt(o, s, n) } }
                .onFailure { fehler += "$o: $it"; println("FEHLER $o: $it") }
        }
        assertTrue(fehler.joinToString("\n"), fehler.isEmpty())
    }

    @Test fun echteBetriebe() {
        assumeTrue(System.getenv("FZ_MUELL_LIVE") == "1")
        val fehler = mutableListOf<String>()
        val leer = mutableListOf<String>()
        listOf(
            Triple("Munningen", "awido", "Laub"),
            Triple("Wemding", "awido", null),
            Triple("Kummerfeld", "navi", null),
            Triple("Aachen", "navi", null),
            Triple("Celle", "jumo", null),
            Triple("Darmstadt", "jumo", null),
            Triple("Aalen", "aio", "Ebnater Hauptstraße"),
            // Unterrombach: Straße im Ortsteil
            Triple("Aalen", "aio", "Friedrichstraße"),
            Triple("Landshut", "aio", null),
            Triple("Blüthen", "aio", null),
            Triple("Walddorfhäslach", "aio3", null),
            Triple("Essen", "aio3", null),
            Triple("Adelebsen", "aio3", null),
        ).forEach { (o, s, st) ->
            // Ein zweiter Versuch, falls ein Server kurz nicht antwortet
            runCatching { runCatching { pruefen(o, s, st) }.getOrElse { Thread.sleep(3000); pruefen(o, s, st) } }.onFailure {
                val text = it.message.orEmpty()
                if (o in LASSEN_GITHUB_NICHT_DURCH && ("Keine Verbindung" in text || "(403)" in text)) println("GESPERRT $o: $text")
                // Einzelne Betriebe stellen die Termine fürs neue Jahr erst spät ein. Bei mehreren zugleich stimmt etwas nicht.
                else if ("ohne kommende Termine" in text) { leer += o; println("LEER $o: $text") }
                else { fehler += "$o: $it"; println("FEHLER $o: $it") }
            }
        }
        if (leer.size > 2) fehler += "Ohne kommende Termine: $leer"
        assertTrue(fehler.joinToString("\n"), fehler.isEmpty())
    }

    private companion object {
        /** Diese Betriebe sperren Rechenzentren aus, Handys kommen durch. Jeder andere Fehler bei ihnen zählt weiter. */
        val LASSEN_GITHUB_NICHT_DURCH = setOf("Kummerfeld", "Aachen", "Celle", "Darmstadt")
    }
}
