package de.gamingdoodz.familienzeit.ui.heute

import de.gamingdoodz.familienzeit.daten.Artikel
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.Countdown
import de.gamingdoodz.familienzeit.daten.Einkauf
import de.gamingdoodz.familienzeit.daten.Essen
import de.gamingdoodz.familienzeit.daten.FreieZeit
import de.gamingdoodz.familienzeit.daten.Fristen
import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Info
import de.gamingdoodz.familienzeit.daten.Infos
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.daten.Pflicht
import de.gamingdoodz.familienzeit.daten.Pinnwand
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Umfrage
import de.gamingdoodz.familienzeit.daten.Zettel
import de.gamingdoodz.familienzeit.daten.namenListe
import de.gamingdoodz.familienzeit.ui.kalender.istVorbei
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Eine Zeile in einem Baustein, für die Seite und das Widget gleich. */
data class Zeile(
    val titel: String,
    /** Steht fett davor, zum Beispiel die Uhrzeit. */
    val vorn: String = "",
    /** Kleiner darunter. */
    val unten: String = "",
    /** Leise am Ende. */
    val rechts: String = "",
    /** Personen, in deren Farbe die Zeile steht. */
    val personen: List<String> = emptyList(),
    /** Kleine Überschrift davor, wenn sie sich ändert („Morgen“). */
    val gruppe: String = "",
    val termin: Termin? = null,
    val tag: LocalDate? = null,
    /** Zum Abhaken: Schlüssel der Einkaufssache oder Aufgabe. */
    val haken: String? = null,
    val pflicht: Pflicht? = null,
)

/** Was ein Baustein zeigt. [mehr] = so viel passt nicht mehr hinein. */
data class Inhalt(val zeilen: List<Zeile>, val kopf: String = "", val mehr: Int = 0)

/** Alles, woraus die Bausteine lesen. */
data class HeuteDaten(
    val daten: Kalenderdaten,
    val einkauf: List<Artikel> = emptyList(),
    val aufgaben: List<Aufgabe> = emptyList(),
    val haken: List<Haken> = emptyList(),
    val essen: List<Gericht> = emptyList(),
    val infos: List<Info> = emptyList(),
    val umfragen: List<Umfrage> = emptyList(),
    val zettel: List<Zettel> = emptyList(),
    /** Eigene Person auf diesem Handy, null = unbekannt. */
    val ich: String? = null,
    val jetzt: LocalDateTime = LocalDateTime.now(),
) {
    val heute: LocalDate get() = jetzt.toLocalDate()

    /** Inhalt eines Bausteins, null = gerade leer. Eigene Bausteine (Text, Bild, Knöpfe, Monat) kommen ohne aus. */
    fun inhalt(b: Baustein): Inhalt? {
        val ich = ich.takeIf { b.nurIch }
        val alle: List<Zeile> = when (b.art) {
            Bausteinart.TERMINE -> tage(b).flatMap { tag ->
                daten.am(tag)
                    .filter { !istVorbei(it, tag, heute, jetzt.toLocalTime()) && (ich == null || it.personen.isEmpty() || ich in it.personen) }
                    .map { t -> Zeile(t.titel, vorn = t.von?.takeIf { t.beginn == tag }?.let(UHR::format).orEmpty(), personen = t.personen, gruppe = gruppe(tag), termin = t, tag = tag) }
            }
            Bausteinart.EINKAUF -> Einkauf.nachAbteilung(einkauf).flatMap { it.second }.map { a -> Zeile(a.titel, rechts = a.menge, haken = a.id) }
            Bausteinart.AUFGABEN -> Aufgaben.liste(aufgaben, haken, heute, nur = ich, personen = daten.personen.map { it.id }.toSet())
                .let { it.ueberfaellig + it.heute }.filter { !it.istErledigt }
                .map { p -> Zeile(Aufgaben.titelOhneBild(p.aufgabe), rechts = namenListe(p.leute.mapNotNull { daten.person(it)?.name }), haken = p.schluessel, pflicht = p) }
            Bausteinart.ESSEN -> tage(b).flatMap { tag ->
                val am = essen.filter { it.tag == tag }.sortedBy { it.mahlzeit.ordinal }
                // Gibt es nur eins am Tag, ist klar, was gemeint ist
                am.map { g -> Zeile(Essen.titelOhneBild(g).trim(), unten = if (am.size > 1) g.mahlzeit.text else "", gruppe = gruppe(tag)) }
            }
            Bausteinart.GEBURTSTAGE -> Geburtstage.alle(daten, heute).map { t -> Zeile(t.geburtstagName?.takeIf { t.alter == null } ?: t.titel, unten = wann(t.beginn), termin = t, tag = t.beginn, personen = listOfNotNull(t.geburtstagVon)) }
            Bausteinart.MUELL -> Muell.kommende(daten, heute).map { t -> Zeile(t.titel, unten = wann(t.beginn), termin = t, tag = t.beginn) }
            Bausteinart.COUNTDOWN -> Countdown.kommende(daten, heute).map { v -> Zeile(v.termin.titel, unten = Countdown.text(v), termin = v.termin, tag = v.tag, personen = v.termin.personen) }
            Bausteinart.FRISTEN -> Fristen.anstehend(infos, heute).map { i -> Zeile(Infos.titelOhneBild(i), unten = Fristen.rest(i.frist!!.am, heute)) }
            // Was nur eine Frist ist, steht im Baustein „Fristen“
            Bausteinart.INFOS -> Infos.sortiert(infos).filter { it.frist == null || it.telefon.isNotBlank() || it.notiz.isNotBlank() }.map { i -> Zeile(Infos.titelOhneBild(i), unten = i.telefon.ifBlank { i.notiz.lineSequence().firstOrNull().orEmpty() }) }
            Bausteinart.PINNWAND -> Pinnwand.haengend(zettel, heute).map { z ->
                Zeile(z.text, unten = listOfNotNull(Pinnwand.name(z, daten.personen), z.bis?.let { Pinnwand.bisText(it, heute) }).joinToString(" · "))
            }
            Bausteinart.FREIE_ZEIT ->
                if (daten.personen.isEmpty()) emptyList()
                else FreieZeit.finden(daten, daten.personen.map { it.id }.toSet(), FreieZeit.naechsteHalbe(jetzt), heute.plusDays(14))
                    .map { t -> Zeile(tagName(t.tag), unten = t.fenster.joinToString(", ") { f -> if (f.ganzerTag) "Den ganzen Tag" else "${UHR.format(f.von)} bis ${UHR.format(f.bis)}" }) }
            Bausteinart.ABSTIMMUNGEN -> umfragen.filter { !it.vorbei(jetzt.atZone(ZoneId.systemDefault()).toInstant()) }.map { u ->
                val n = if (u.anonym) u.stimmen else u.antworten.size
                Zeile(u.inhalt.frage.ifBlank { u.inhalt.titel }, unten = if (n == 1) "1 Antwort" else "$n Antworten")
            }
            Bausteinart.UEBERSCHRIFT, Bausteinart.TEXT, Bausteinart.BILD, Bausteinart.KNOEPFE, Bausteinart.MONAT -> return null
        }
        if (alle.isEmpty()) return null
        val zeigen = alle.take(b.groesse.zeilen)
        return Inhalt(
            zeilen = zeigen,
            kopf = when (b.art) {
                Bausteinart.EINKAUF, Bausteinart.AUFGABEN -> "${alle.size} offen"
                else -> ""
            },
            // Bei endlosen Listen (Geburtstage, Abholungen …) sagt „und 40 weitere“ nichts
            mehr = if (b.art in ZAEHLEN) alle.size - zeigen.size else 0,
        )
    }

    /** Nichts zu zeigen: der Baustein verschwindet, bis es wieder etwas gibt. */
    fun leer(b: Baustein): Boolean = when (b.art) {
        Bausteinart.UEBERSCHRIFT, Bausteinart.TEXT, Bausteinart.BILD -> b.text.isBlank()
        Bausteinart.KNOEPFE -> b.kacheln.isEmpty()
        Bausteinart.MONAT -> false
        else -> inhalt(b) == null
    }

    private fun tage(b: Baustein) = if (b.morgen) listOf(heute, heute.plusDays(1)) else listOf(heute)
    private fun gruppe(tag: LocalDate) = if (tag == heute) "" else "Morgen"

    private fun tagName(tag: LocalDate): String = when (ChronoUnit.DAYS.between(heute, tag).toInt()) {
        0 -> "Heute"
        1 -> "Morgen"
        in 2..6 -> WOCHENTAG.format(tag)
        else -> DATUM.format(tag)
    }

    /** „Heute“, „Morgen“, „Freitag“ oder „in 12 Tagen“. */
    private fun wann(tag: LocalDate): String {
        val n = ChronoUnit.DAYS.between(heute, tag)
        return if (n in 0..6) tagName(tag) else "in $n Tagen"
    }

    companion object {
        private val UHR = DateTimeFormatter.ofPattern("HH:mm")
        private val WOCHENTAG = DateTimeFormatter.ofPattern("EEEE", Locale.GERMANY)
        private val DATUM = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMANY)
        private val ZAEHLEN = setOf(Bausteinart.TERMINE, Bausteinart.EINKAUF, Bausteinart.AUFGABEN, Bausteinart.ABSTIMMUNGEN, Bausteinart.ESSEN, Bausteinart.PINNWAND, Bausteinart.FRISTEN)
    }
}
