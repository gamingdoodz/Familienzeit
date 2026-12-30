package de.gamingdoodz.familienzeit.widget

import de.gamingdoodz.familienzeit.daten.Artikel
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.Bildwahl
import de.gamingdoodz.familienzeit.daten.Countdown
import de.gamingdoodz.familienzeit.daten.Einkauf
import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Pflicht
import de.gamingdoodz.familienzeit.daten.Vorfreude
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------------------------------------------------------- Einkauf

/** Eine Sache auf der Einkaufsliste im Widget. */
data class WidgetArtikel(val id: String, val titel: String, val menge: String, val bild: String, val erledigt: Boolean, val notiz: String = "")

/** Einkaufsliste fürs Widget: offene Sachen in Laden-Reihenfolge, darunter die zuletzt abgehakten (zum Zurücknehmen). */
data class WidgetEinkauf(val offen: List<WidgetArtikel>, val zuletzt: List<WidgetArtikel>, val darfSchreiben: Boolean) {
    companion object {
        const val ZULETZT = 3

        fun erstellen(liste: List<Artikel>, darfSchreiben: Boolean): WidgetEinkauf {
            val offen = Einkauf.nachAbteilung(liste).flatMap { (abt, l) -> l.map { a -> artikel(a, abt.zeichen) } }
            val zuletzt = Einkauf.erledigte(liste).take(ZULETZT).map { artikel(it, Einkauf.abteilung(it.abteilung).zeichen) }
            return WidgetEinkauf(offen, zuletzt, darfSchreiben)
        }

        private fun artikel(a: Artikel, bild: String) = WidgetArtikel(a.id, a.titel, a.menge, bild, a.erledigt, a.notiz)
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

/** Woher ein Countdown im Widget kommt. [art] steht klein über dem Titel, wenn er automatisch gewählt ist. */
enum class CountdownQuelle(val art: String) {
    MARKIERT("Countdown"),
    GEBURTSTAG("Nächster Geburtstag"),
    FERIEN("Nächste Ferien"),
    FEIERTAG("Nächster Feiertag"),
    REISE("Bald"),
    TERMIN("Nächster Termin"),
}

/** Ein Countdown im Widget. */
data class WidgetCountdown(
    /** Schlüssel zum Wählen: Termin-id, bei Geburtstagen "g:" + Person, Ferien "fe:" + Name, Feiertage "ft:" + Name. */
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
    /** Termin zum Öffnen, null bei Geburtstagen, Ferien und Feiertagen. */
    val terminId: String?,
    val tag: LocalDate,
    val quelle: CountdownQuelle = CountdownQuelle.MARKIERT,
    /** Niemand hat ihn ausgesucht: das Widget hat ihn selbst gewählt (Tippen öffnet dann die Auswahl). */
    val automatisch: Boolean = false,
) {
    companion object {
        private val DATUM = DateTimeFormatter.ofPattern("EE, d. MMM", Locale.GERMAN)

        /** So viele Tage voraus sucht das Widget nach normalen Terminen. */
        const val TERMIN_TAGE = 60

        fun schluessel(v: Vorfreude): String = v.termin.geburtstagVon?.let { "g:$it" } ?: v.termin.id

        private fun datum(tag: LocalDate) = DATUM.format(tag).replace(".,", ",")

        private fun aus(v: Vorfreude, daten: Kalenderdaten, quelle: CountdownQuelle) = WidgetCountdown(
            schluessel = schluessel(v),
            titel = Bildwahl.titel(v.termin, daten),
            bild = if (v.termin.istGeburtstag) "🎂" else Bildwahl.fuer(v.termin, daten.vorlagen),
            tage = v.tage,
            laeuft = v.laeuft,
            text = Countdown.text(v),
            datum = datum(v.tag),
            fortschritt = v.fortschritt.coerceIn(0f, 1f),
            farbe = v.termin.personen.firstOrNull()?.let { daten.person(it)?.farbe }
                ?: v.termin.geburtstagVon?.let { daten.person(it)?.farbe } ?: -1,
            terminId = v.termin.id.takeIf { v.termin.geburtstagVon == null },
            tag = v.tag,
            quelle = quelle,
        )

        private fun tagesCountdown(schluessel: String, titel: String, bild: String, tag: LocalDate, heute: LocalDate, quelle: CountdownQuelle): WidgetCountdown {
            val tage = Countdown.schlafen(heute, tag)
            val v = Vorfreude(Termin(schluessel, titel, tag), tage)
            return WidgetCountdown(
                schluessel = schluessel, titel = titel, bild = bild, tage = tage, laeuft = false,
                text = Countdown.text(v), datum = datum(tag),
                fortschritt = Countdown.fortschritt(heute, tag, null), farbe = -1, terminId = null, tag = tag, quelle = quelle,
            )
        }

        /** Alle kommenden Countdowns (wie oben im Kalender). */
        fun alle(daten: Kalenderdaten, heute: LocalDate, geburtstage: Boolean = true): List<WidgetCountdown> =
            Countdown.kommende(daten, heute, geburtstage = geburtstage).map { v -> aus(v, daten, CountdownQuelle.MARKIERT) }

        /**
         * Besondere Tage, auch ohne „Tage bis dahin zählen“: alle Geburtstage im nächsten Jahr (Personen und erkannte),
         * Ferien, Feiertage und mehrtägige Termine (Urlaub, Freizeit), der nächste zuerst.
         */
        fun besondere(daten: Kalenderdaten, heute: LocalDate, geburtstage: Boolean = true): List<WidgetCountdown> {
            val liste = mutableListOf<WidgetCountdown>()
            if (geburtstage) {
                for (p in daten.personen) {
                    val tag = p.naechsterGeburtstag(heute) ?: continue
                    val g = daten.geburtstageAm(tag).firstOrNull { it.geburtstagVon == p.id } ?: continue
                    liste += aus(Vorfreude(g, Countdown.schlafen(heute, tag), fortschritt = Countdown.fortschritt(heute, tag, tag.minusYears(1))), daten, CountdownQuelle.GEBURTSTAG)
                }
            }
            for (t in daten.termine) {
                if (Muell.ist(t) || t.familie != null) continue
                val erkannt = Geburtstage.erkennen(t) != null
                if (erkannt && !geburtstage) continue
                if (!erkannt && !t.mehrtaegig) continue
                val v = Countdown.naechstes(t, heute)?.let(Geburtstage::dekorieren) ?: continue
                if (v.beginn.isAfter(heute.plusDays(Countdown.HORIZONT.toLong()))) continue
                val laeuft = v.beginn.isBefore(heute)
                val tage = Countdown.schlafen(heute, v.beginn)
                val seit = if (erkannt) v.beginn.minusYears(1) else t.erstelltAm?.atZone(java.time.ZoneId.systemDefault())?.toLocalDate()
                liste += aus(
                    Vorfreude(v, tage, laeuft, Countdown.fortschritt(heute, v.beginn, seit)), daten,
                    if (erkannt) CountdownQuelle.GEBURTSTAG else CountdownQuelle.REISE,
                )
            }
            daten.besondere.ferienAb(heute).take(3).forEach { f ->
                liste += tagesCountdown("fe:${f.name}", f.name, "🏖️", f.von, heute, CountdownQuelle.FERIEN)
            }
            daten.besondere.feiertageAb(heute).distinctBy { it.second }.take(4).forEach { (tag, name) ->
                liste += tagesCountdown("ft:$name", name, "🎉", tag, heute, CountdownQuelle.FEIERTAG)
            }
            return liste.distinctBy { it.schluessel }.sortedWith(compareBy({ it.tage }, { it.quelle.ordinal }, { it.titel }))
        }

        /** Die nächsten normalen Termine (ohne Müll, Serien einmal), zum Auswählen und wenn sonst nichts ansteht. */
        fun termine(daten: Kalenderdaten, heute: LocalDate, anzahl: Int = 12): List<WidgetCountdown> {
            val liste = mutableListOf<WidgetCountdown>()
            val gesehen = mutableSetOf<String>()
            var tag = heute
            val jetzt = java.time.LocalTime.now()
            while (!tag.isAfter(heute.plusDays(TERMIN_TAGE.toLong())) && liste.size < anzahl) {
                for (t in daten.amRoh(tag).sortedWith(compareBy({ it.von != null }, { it.von }))) {
                    val id = t.id
                    if (t.geburtstagVon != null || t.familie != null || Muell.ist(t) || !gesehen.add(id)) continue
                    if (t.beginn != tag) continue
                    if (tag == heute && t.bis != null && t.bis.isBefore(jetzt)) continue
                    liste += aus(Vorfreude(Geburtstage.dekorieren(t), Countdown.schlafen(heute, tag), fortschritt = Countdown.fortschritt(heute, tag, null)), daten, CountdownQuelle.TERMIN)
                    if (liste.size >= anzahl) break
                }
                tag = tag.plusDays(1)
            }
            return liste
        }

        /** Alles, was man für ein Widget wählen kann: Countdowns, besondere Tage, nächste Termine. */
        fun auswahl(daten: Kalenderdaten, heute: LocalDate, geburtstage: Boolean = true): List<WidgetCountdown> =
            (alle(daten, heute, geburtstage) + besondere(daten, heute, geburtstage) + termine(daten, heute)).distinctBy { it.schluessel }

        /** Gewählter Countdown zuerst (falls es ihn noch gibt), dann die übrigen. */
        fun fuerWidget(alle: List<WidgetCountdown>, gewaehlt: String?): List<WidgetCountdown> {
            val g = alle.firstOrNull { it.schluessel == gewaehlt } ?: return alle
            return listOf(g)
        }

        /**
         * Was das Widget zeigt: der gewählte (auch ein Geburtstag, Feiertag oder Termin), sonst die Countdowns,
         * sonst von selbst die nächsten besonderen Tage, sonst die nächsten Termine. Nie leer, solange irgendetwas ansteht.
         */
        fun fuerWidget(daten: Kalenderdaten, heute: LocalDate, geburtstage: Boolean, gewaehlt: String?): List<WidgetCountdown> {
            val markiert = alle(daten, heute, geburtstage)
            if (gewaehlt != null) {
                (markiert + besondere(daten, heute, geburtstage) + termine(daten, heute, 40)).firstOrNull { it.schluessel == gewaehlt }
                    ?.let { return listOf(it) }
            }
            if (markiert.isNotEmpty()) return markiert
            val auto = besondere(daten, heute, geburtstage).ifEmpty { termine(daten, heute) }
            return auto.take(6).map { it.copy(automatisch = true) }
        }
    }
}
