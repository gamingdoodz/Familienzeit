package de.gamingdoodz.familienzeit.widget

import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.kalender.terminBeschreibung
import de.gamingdoodz.familienzeit.ui.kalender.zeitText
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Ein Termin, wie ihn das Widget zeigt (fertig gerechnet, ohne Oberfläche). */
data class WidgetTermin(
    /** Termin zum Öffnen, null bei Geburtstagen (dann öffnet der Tag). */
    val id: String?,
    val titel: String,
    /** "15:00 – 16:00", "Ganztägig", "Tag 2 von 5" … */
    val zeit: String,
    /** Namen der Personen, z. B. "Lena, Max". */
    val wer: String,
    /** Farben der Personen (Index in PersonFarben). Leer = Farbe der App. */
    val farben: List<Int>,
    val tag: LocalDate,
    /** Läuft gerade. */
    val laeuft: Boolean,
    /** Ist heute schon vorbei. */
    val vorbei: Boolean,
    /** Ganzer Satz für TalkBack. */
    val beschreibung: String,
    /** Ausdrücklich eingetragene Personen (ids), bei Geburtstagen das Geburtstagskind. */
    val personenIds: List<String> = emptyList(),
)

/** Ein Tag im Widget. */
data class WidgetTag(
    val tag: LocalDate,
    /** "Heute", "Morgen" oder "Mittwoch, 16. Dez." */
    val titel: String,
    /** Wochentag kurz: "Mo". */
    val kurz: String,
    val termine: List<WidgetTermin>,
    /** Feiertag oder Ferien, z. B. "1. Weihnachtstag" oder "Weihnachtsferien". */
    val besonderes: String?,
    val schulfrei: Boolean,
    /** Personenfarben der Termine an diesem Tag (höchstens 3, für die Punkte in der Wochenleiste). */
    val punkte: List<Int>,
) {
    /** Für schmale Widgets: "Heute", "Morgen" oder "Mi, 16.12." */
    val kurzTitel: String get() = if ("," in titel) "$kurz, ${tag.dayOfMonth}.${tag.monthValue}." else titel
}

/** Alles, was die Widgets zeigen. */
data class WidgetInhalt(
    val heute: LocalDate,
    /** Heute und die nächsten 6 Tage. */
    val tage: List<WidgetTag>,
    val darfSchreiben: Boolean,
    /** Noch keine Familie: Beispielfamilie zum Umsehen. */
    val beispiel: Boolean,
    /** Nur die Termine dieser Person (Name), null = ganze Familie. */
    val fuer: String? = null,
    /** Farbe dieser Person (Index in PersonFarben), -1 = ganze Familie. */
    val fuerFarbe: Int = -1,
) {
    val heuteTag: WidgetTag get() = tage.first()
    val morgen: WidgetTag? get() = tage.getOrNull(1)

    /** Was heute noch kommt (Laufendes eingeschlossen). */
    val nochHeute: List<WidgetTermin> get() = heuteTag.termine.filter { !it.vorbei }

    /** "14. – 20. Dezember" oder "28. Dez. – 3. Jan." (die ersten 7 Tage) */
    val zeitraum: String
        get() {
            val von = tage.first().tag
            val bis = tage[minOf(TAGE, tage.size) - 1].tag
            return when {
                von.month == bis.month -> "${von.dayOfMonth}. – ${bis.dayOfMonth}. ${MONAT.format(bis)}"
                else -> "${von.dayOfMonth}. ${MONAT_KURZ.format(von)} – ${bis.dayOfMonth}. ${MONAT_KURZ.format(bis)}"
            }
        }

    companion object {
        const val TAGE = 7
        private val DE = Locale.GERMAN
        private val TAG_TITEL = DateTimeFormatter.ofPattern("EEEE, d. MMM", DE)
        private val KURZ = DateTimeFormatter.ofPattern("EE", DE)
        private val MONAT = DateTimeFormatter.ofPattern("MMMM", DE)
        private val MONAT_KURZ = DateTimeFormatter.ofPattern("MMM", DE)
        val WOCHENTAG: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE", DE)
        val DATUM: DateTimeFormatter = DateTimeFormatter.ofPattern("d. MMMM", DE)

        /** "16. – 22. Dezember" für eine Liste von Tagen. */
        /** Kurz für schmale Widgets: „17.–23.12.“ */
        fun kurzZeitraum(tage: List<WidgetTag>): String {
            val von = tage.first().tag
            val bis = tage[minOf(TAGE, tage.size) - 1].tag
            return if (von.month == bis.month) "${von.dayOfMonth}.–${bis.dayOfMonth}.${bis.monthValue}."
            else "${von.dayOfMonth}.${von.monthValue}.–${bis.dayOfMonth}.${bis.monthValue}."
        }

        fun erstellenZeitraum(tage: List<WidgetTag>): String =
            WidgetInhalt(tage.first().tag, tage, darfSchreiben = false, beispiel = false).zeitraum

        /** Termine ohne Ende zählen eine Stunde lang als "läuft". */
        private const val OHNE_ENDE_MINUTEN = 60L

        /**
         * [person] gesetzt: nur Termine dieser Person und solche für alle (ohne Personen), Geburtstage immer.
         * [anzahl] Tage ab heute (Woche 7, nächste Termine mehr).
         */
        fun erstellen(
            daten: Kalenderdaten,
            jetzt: LocalDateTime,
            darfSchreiben: Boolean,
            person: String? = null,
            anzahl: Int = TAGE,
        ): WidgetInhalt {
            val heute = jetzt.toLocalDate()
            val p = person?.let { daten.person(it) }
            val tage = (0 until anzahl).map { n ->
                val tag = heute.plusDays(n.toLong())
                val termine = daten.am(tag).filter { gehoertZu(it, p?.id) }.map { t -> widgetTermin(daten, t, tag, jetzt) }
                val b = daten.besondereAm(tag)
                WidgetTag(
                    tag = tag,
                    titel = when (n) {
                        0 -> "Heute"
                        1 -> "Morgen"
                        else -> TAG_TITEL.format(tag)
                    },
                    kurz = KURZ.format(tag).removeSuffix("."),
                    termine = termine,
                    besonderes = b?.feiertag ?: b?.ferien,
                    schulfrei = b?.schulfrei == true,
                    punkte = termine.flatMap { it.farben.ifEmpty { listOf(-1) } }.distinct().take(3),
                )
            }
            return WidgetInhalt(heute, tage, darfSchreiben, daten.beispiel, fuer = p?.name, fuerFarbe = p?.farbe ?: -1)
        }

        /** Gehört der Termin zur Person? Termine ohne Personen gelten für alle, Geburtstage sieht jeder. */
        fun gehoertZu(t: Termin, person: String?): Boolean =
            person == null || t.personen.isEmpty() || person in t.personen || t.geburtstagVon != null

        private fun widgetTermin(daten: Kalenderdaten, t: Termin, tag: LocalDate, jetzt: LocalDateTime): WidgetTermin {
            val personen = daten.personenVon(t)
            val heute = tag == jetzt.toLocalDate()
            val mitUhrzeit = !t.ganztaegig && !t.mehrtaegig
            val ende = ende(t)
            val vorbei = heute && mitUhrzeit && ende != null && !ende.isAfter(jetzt.toLocalTime())
            val laeuft = heute && mitUhrzeit && !vorbei && !t.von!!.isAfter(jetzt.toLocalTime())
            return WidgetTermin(
                id = t.id.takeIf { t.geburtstagVon == null },
                titel = t.titel,
                zeit = zeitText(t, tag),
                wer = personen.joinToString(", ") { it.name },
                farben = personen.map { it.farbe },
                tag = tag,
                laeuft = laeuft,
                vorbei = vorbei,
                beschreibung = terminBeschreibung(t, tag, personen, vorbei) + if (laeuft) ", läuft gerade" else "",
                personenIds = (t.personen + listOfNotNull(t.geburtstagVon)).distinct(),
            )
        }

        /** Ende eines Termins mit Uhrzeit (ohne Ende: eine Stunde nach Beginn, höchstens bis Mitternacht). */
        private fun ende(t: Termin): LocalTime? {
            val von = t.von ?: return null
            t.bis?.let { return it }
            val plus = von.plusMinutes(OHNE_ENDE_MINUTEN)
            return if (plus.isBefore(von)) LocalTime.MAX else plus
        }

        /**
         * Wann sich das Widget das nächste Mal von selbst ändert: Beginn oder Ende eines Termins heute
         * (dann wechselt "Jetzt" bzw. der Termin verschwindet), sonst kurz nach Mitternacht.
         */
        fun naechsteAenderung(daten: Kalenderdaten, jetzt: LocalDateTime): LocalDateTime {
            val heute = jetzt.toLocalDate()
            val mitternacht = heute.plusDays(1).atStartOfDay().plusMinutes(1)
            val zeit = jetzt.toLocalTime()
            val zeiten = daten.am(heute)
                .filter { !it.ganztaegig && !it.mehrtaegig }
                .flatMap { listOfNotNull(it.von, ende(it)) }
                .filter { it.isAfter(zeit) && it != LocalTime.MAX }
            val naechste = zeiten.minOrNull()?.let { heute.atTime(it) } ?: return mitternacht
            return minOf(naechste, mitternacht)
        }
    }
}
