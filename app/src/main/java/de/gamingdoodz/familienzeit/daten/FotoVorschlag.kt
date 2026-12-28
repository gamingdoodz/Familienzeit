package de.gamingdoodz.familienzeit.daten

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Ein Termin aus dem Foto in der Vorschau: anhaken, ändern, Personen zuordnen (getestet in FotoVorschlagTest). */
data class FotoVorschlag(
    val nr: Int,
    val termin: Termin,
    /** Wird eingetragen. */
    val an: Boolean,
    /** Gleicher Titel, Tag und Uhrzeit stehen schon im Kalender. */
    val schonDa: Boolean = false,
    /** Ähnlicher Termin am selben Tag im Kalender (vielleicht derselbe), darum erst einmal abgehakt. */
    val vielleicht: Termin? = null,
    /** Liegt in der Vergangenheit. */
    val vorbei: Boolean = false,
    /** Titel wurde nicht erkannt („Termin“), bitte ansehen. */
    val ohneTitel: Boolean = false,
    /** Die Zeile aus dem Foto. */
    val quelle: String = "",
    /** Beim Familienplaner: Überschriften der Spalten, in denen der Termin steht. */
    val spalten: List<String> = emptyList(),
) {
    companion object {
        /** Aus den Funden Vorschläge machen: Personen aus dem Titel, Erinnerung wie bei neuen Terminen, Doppeltes und Vergangenes abgehakt. */
        fun aus(funde: List<Fototext.Fund>, daten: Kalenderdaten, heute: LocalDate = LocalDate.now(), zuordnung: Map<String, String?> = emptyMap()): List<FotoVorschlag> {
            val personen = if (daten.beispiel) emptyList() else daten.personen
            return funde.mapIndexed { i, f ->
                val ganztags = f.von == null
                val t = Termin(
                    id = "",
                    titel = f.titel,
                    beginn = f.beginn,
                    ende = f.ende,
                    von = f.von,
                    bis = f.bis,
                    ort = f.ort,
                    wiederholung = f.wiederholung,
                    personen = if (f.spalten.isEmpty()) personenIn(f.titel, personen) else f.spalten.mapNotNull { zuordnung[it] }.distinct(),
                    erinnerungen = if (ganztags) Entwurf.vorschlagGanztags else Entwurf.vorschlagUhrzeit,
                )
                pruefen(FotoVorschlag(i, t, an = true, ohneTitel = f.ohneTitel, quelle = f.quelle, spalten = f.spalten), daten, heute)
            }
        }

        /** Mit dem Kalender vergleichen: Doppeltes und Vergangenes abhaken. */
        private fun pruefen(v: FotoVorschlag, daten: Kalenderdaten, heute: LocalDate): FotoVorschlag {
            val vorhanden = if (daten.beispiel) Kalenderdaten.LEER else daten
            val t = v.termin
            val k = Uebernahme.schluessel(t)
            val da = vorhanden.amRoh(t.beginn).any { Uebernahme.schluessel(it.copy(beginn = t.beginn)) == k }
            val aehnlich = if (da) null else Uebernahme.aehnlicherVorhanden(t, vorhanden)
            val vorbei = t.ende.isBefore(heute)
            return v.copy(an = !da && aehnlich == null && !vorbei, schonDa = da, vielleicht = aehnlich, vorbei = vorbei)
        }

        /** Familienplaner: anderer Monat, gleiche Tage. Tage, die es dort nicht gibt, rücken auf den letzten. */
        fun imMonat(liste: List<FotoVorschlag>, monat: YearMonth, daten: Kalenderdaten, heute: LocalDate = LocalDate.now()): List<FotoVorschlag> =
            liste.map { v ->
                val beginn = monat.atDay(v.termin.beginn.dayOfMonth.coerceAtMost(monat.lengthOfMonth()))
                val tage = ChronoUnit.DAYS.between(v.termin.beginn, v.termin.ende)
                pruefen(v.copy(termin = v.termin.copy(beginn = beginn, ende = beginn.plusDays(tage))), daten, heute)
            }

        /** Familienplaner: wem gehört welche Spalte? Gemerktes geht vor, sonst nach dem Namen; null = noch offen. */
        fun zuordnen(spalten: List<String>, personen: List<Person>, gemerkt: Map<String, String> = emptyMap()): Map<String, String?> =
            spalten.associateWith { s ->
                gemerkt[s.trim().lowercase()]?.takeIf { id -> personen.any { it.id == id } } ?: Planerfoto.person(s, personen)?.id
            }

        /** Familienplaner: die Spalte [spalte] gehört jetzt [neu] statt [alt] (null = niemandem bestimmten). */
        fun spalteFuer(liste: List<FotoVorschlag>, spalte: String, alt: String?, neu: String?): List<FotoVorschlag> = liste.map { v ->
            if (spalte !in v.spalten) v
            else v.copy(termin = v.termin.copy(personen = (v.termin.personen.filter { it != alt } + listOfNotNull(neu)).distinct()))
        }

        /** Familienplaner: Uhrzeiten ohne Text in einer Spalte (oft Arbeitszeiten) bekommen alle denselben Titel. */
        fun titelFuer(liste: List<FotoVorschlag>, nummern: Set<Int>, titel: String): List<FotoVorschlag> = liste.map { v ->
            if (v.nr !in nummern) v
            else v.copy(termin = v.termin.copy(titel = titel.ifBlank { "Termin" }.take(120)), ohneTitel = titel.isBlank())
        }

        /** Personen, deren Name als eigenes Wort im Titel steht („Lena Zahnarzt“). */
        fun personenIn(titel: String, personen: List<Person>): List<String> {
            val woerter = titel.lowercase().split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }.toSet()
            return personen.filter { p -> p.name.isNotBlank() && p.name.trim().lowercase() in woerter }.map { it.id }
        }

        /** Für alle angehakten: diese Personen setzen (gleiche Auswahl für alle). */
        fun personenFuerAlle(liste: List<FotoVorschlag>, ids: List<String>): List<FotoVorschlag> =
            liste.map { if (it.an) it.copy(termin = it.termin.copy(personen = ids)) else it }

        /** Was gespeichert wird: angehakte Termine mit aufgeräumtem Titel. */
        fun zumSpeichern(liste: List<FotoVorschlag>): List<Termin> =
            liste.filter { it.an }.map { v -> v.termin.copy(titel = v.termin.titel.trim().ifBlank { "Termin" }.take(120)) }
    }
}
