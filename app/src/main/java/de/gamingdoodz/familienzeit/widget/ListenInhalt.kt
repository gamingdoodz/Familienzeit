package de.gamingdoodz.familienzeit.widget

import de.gamingdoodz.familienzeit.daten.Artikel
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.Bildwahl
import de.gamingdoodz.familienzeit.daten.Countdown
import de.gamingdoodz.familienzeit.daten.Einkauf
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Pflicht
import de.gamingdoodz.familienzeit.daten.Vorfreude
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------------------------------------------------------- Einkauf

/** Eine Sache auf der Einkaufsliste im Widget. */
data class WidgetArtikel(val id: String, val titel: String, val menge: String, val bild: String, val erledigt: Boolean)

/** Einkaufsliste fürs Widget: offene Sachen in Laden-Reihenfolge, darunter die zuletzt abgehakten (zum Zurücknehmen). */
data class WidgetEinkauf(val offen: List<WidgetArtikel>, val zuletzt: List<WidgetArtikel>, val darfSchreiben: Boolean) {
    companion object {
        const val ZULETZT = 3

        fun erstellen(liste: List<Artikel>, darfSchreiben: Boolean): WidgetEinkauf {
            val offen = Einkauf.nachAbteilung(liste).flatMap { (abt, l) -> l.map { a -> artikel(a, abt.zeichen) } }
            val zuletzt = Einkauf.erledigte(liste).take(ZULETZT).map { artikel(it, Einkauf.abteilung(it.abteilung).zeichen) }
            return WidgetEinkauf(offen, zuletzt, darfSchreiben)
        }

        private fun artikel(a: Artikel, bild: String) = WidgetArtikel(a.id, a.titel, a.menge, bild, a.erledigt)
    }
}

// ---------------------------------------------------------------- Aufgaben

/** Eine Aufgabe für heute im Widget. */
data class WidgetAufgabe(
    /** [Pflicht.schluessel], zum Abhaken. */
    val schluessel: String,
    val titel: String,
    val bild: String,
    /** Name der Person, leer = für alle. */
    val wer: String,
    val farbe: Int,
    val sterne: Int,
    val erledigt: Boolean,
    /** "Seit gestern" bei Überfälligem, sonst leer. */
    val hinweis: String,
)

/** Sterne einer Person in dieser Woche. */
data class SterneStand(val name: String, val zeichen: String, val farbe: Int, val sterne: Int)

data class WidgetAufgaben(
    val zeilen: List<WidgetAufgabe>,
    val sterne: List<SterneStand>,
    val fuer: String?,
    val fuerFarbe: Int,
) {
    val offen: Int get() = zeilen.count { !it.erledigt }

    companion object {
        /** Was heute dran ist (auch Überfälliges), offene zuerst. [person] gesetzt: nur ihre und die für alle. */
        fun erstellen(
            daten: Kalenderdaten,
            aufgaben: List<Aufgabe>,
            haken: List<Haken>,
            heute: LocalDate,
            person: String? = null,
        ): WidgetAufgaben {
            val p = person?.let { daten.person(it) }
            val l = Aufgaben.liste(aufgaben, haken, heute, nur = p?.id, personen = daten.personen.map { it.id }.toSet())
            val pflichten = (l.ueberfaellig + l.heute).sortedBy { it.istErledigt }
            val zeilen = pflichten.map { pf ->
                val wer = pf.person?.let { daten.person(it) }
                // Gemeinsam: alle Namen, Farbe der ersten Person
                val zusammen = pf.gemeinsam.mapNotNull { daten.person(it) }
                WidgetAufgabe(
                    schluessel = pf.schluessel,
                    titel = Aufgaben.titelOhneBild(pf.aufgabe),
                    bild = Aufgaben.bild(pf.aufgabe),
                    wer = wer?.name ?: de.gamingdoodz.familienzeit.daten.namenListe(zusammen.map { it.name }),
                    farbe = wer?.farbe ?: zusammen.firstOrNull()?.farbe ?: -1,
                    sterne = pf.aufgabe.sterne,
                    erledigt = pf.istErledigt,
                    hinweis = if (pf.tag != null && pf.tag < heute) Aufgaben.wann(pf.tag, heute) else "",
                )
            }
            val woche = Aufgaben.sterneDerWoche(haken, heute)
            val sterne = daten.personen
                .filter { (p == null || it.id == p.id) && (woche[it.id] ?: 0) > 0 }
                .map { SterneStand(it.name, it.zeichen, it.farbe, woche[it.id] ?: 0) }
            return WidgetAufgaben(zeilen, sterne, p?.name, p?.farbe ?: -1)
        }

        /** Die Zeile zum Schlüssel wiederfinden (beim Abhaken im Widget). */
        fun pflicht(daten: Kalenderdaten, aufgaben: List<Aufgabe>, haken: List<Haken>, heute: LocalDate, schluessel: String): Pflicht? {
            val l = Aufgaben.liste(aufgaben, haken, heute, personen = daten.personen.map { it.id }.toSet())
            return (l.ueberfaellig + l.heute + l.bald + l.irgendwann + l.erledigt).firstOrNull { it.schluessel == schluessel }
        }
    }
}

// ---------------------------------------------------------------- Countdown

/** Ein Countdown im Widget. */
data class WidgetCountdown(
    /** Schlüssel zum Wählen: Termin-id, bei Geburtstagen "g:" + Person. */
    val schluessel: String,
    val titel: String,
    val bild: String,
    val tage: Int,
    val laeuft: Boolean,
    /** "Noch 5 Tage", "Morgen", "Heute", "Läuft gerade" */
    val text: String,
    /** "Fr, 24. Dez." */
    val datum: String,
    val fortschritt: Float,
    val farbe: Int,
    /** Termin zum Öffnen, null bei Geburtstagen. */
    val terminId: String?,
    val tag: LocalDate,
) {
    companion object {
        private val DATUM = DateTimeFormatter.ofPattern("EE, d. MMM", Locale.GERMAN)

        fun schluessel(v: Vorfreude): String = v.termin.geburtstagVon?.let { "g:$it" } ?: v.termin.id

        /** Alle kommenden Countdowns (wie oben im Kalender). */
        fun alle(daten: Kalenderdaten, heute: LocalDate, geburtstage: Boolean = true): List<WidgetCountdown> =
            Countdown.kommende(daten, heute, geburtstage = geburtstage).map { v ->
                WidgetCountdown(
                    schluessel = schluessel(v),
                    titel = Bildwahl.titel(v.termin, daten),
                    bild = Bildwahl.fuer(v.termin, daten.vorlagen),
                    tage = v.tage,
                    laeuft = v.laeuft,
                    text = Countdown.text(v),
                    datum = DATUM.format(v.tag).replace(".,", ","),
                    fortschritt = v.fortschritt.coerceIn(0f, 1f),
                    farbe = v.termin.personen.firstOrNull()?.let { daten.person(it)?.farbe }
                        ?: v.termin.geburtstagVon?.let { daten.person(it)?.farbe } ?: -1,
                    terminId = v.termin.id.takeIf { v.termin.geburtstagVon == null },
                    tag = v.tag,
                )
            }

        /** Gewählter Countdown zuerst (falls es ihn noch gibt), dann die übrigen. */
        fun fuerWidget(alle: List<WidgetCountdown>, gewaehlt: String?): List<WidgetCountdown> {
            val g = alle.firstOrNull { it.schluessel == gewaehlt } ?: return alle
            return listOf(g)
        }
    }
}
