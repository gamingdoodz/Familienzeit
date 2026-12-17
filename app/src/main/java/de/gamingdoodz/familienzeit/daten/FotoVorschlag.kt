package de.gamingdoodz.familienzeit.daten

import java.time.LocalDate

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
) {
    companion object {
        /** Aus den Funden Vorschläge machen: Personen aus dem Titel, Erinnerung wie bei neuen Terminen, Doppeltes und Vergangenes abgehakt. */
        fun aus(funde: List<Fototext.Fund>, daten: Kalenderdaten, heute: LocalDate = LocalDate.now()): List<FotoVorschlag> {
            val personen = if (daten.beispiel) emptyList() else daten.personen
            val schonDa = if (daten.beispiel) Kalenderdaten.LEER else daten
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
                    personen = personenIn(f.titel, personen),
                    erinnerungen = if (ganztags) Entwurf.vorschlagGanztags else Entwurf.vorschlagUhrzeit,
                )
                val k = Uebernahme.schluessel(t)
                val da = schonDa.amRoh(t.beginn).any { Uebernahme.schluessel(it.copy(beginn = t.beginn)) == k }
                val aehnlich = if (da) null else Uebernahme.aehnlicherVorhanden(t, schonDa)
                val vorbei = t.ende.isBefore(heute)
                FotoVorschlag(
                    i, t, an = !da && aehnlich == null && !vorbei, schonDa = da, vielleicht = aehnlich, vorbei = vorbei,
                    ohneTitel = f.ohneTitel, quelle = f.quelle,
                )
            }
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
