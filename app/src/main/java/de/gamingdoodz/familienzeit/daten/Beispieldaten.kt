package de.gamingdoodz.familienzeit.daten

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** Beispielfamilie, damit die Ansichten schon etwas zeigen. Fällt weg, sobald echte Daten kommen. */
object Beispieldaten {
    private fun personen(heute: LocalDate) = listOf(
        Person("mama", "Mama", farbe = 7, symbol = "👩", geburtstag = heute.minusYears(38).plusDays(40)),
        Person("papa", "Papa", farbe = 5, symbol = "👨", geburtstag = heute.minusYears(41).minusDays(70)),
        Person("lena", "Lena", farbe = 3, symbol = "👧", geburtstag = heute.minusYears(6).plusDays(9)),
        Person("max", "Max", farbe = 1, symbol = "👦", geburtstag = heute.minusYears(9).plusDays(120)),
    )

    fun erzeugen(heute: LocalDate): Kalenderdaten {
        val personen = personen(heute)
        val montag = heute.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val termine = mutableListOf<Termin>()
        var nr = 0
        fun t(
            titel: String,
            tag: LocalDate,
            von: String? = null,
            bis: String? = null,
            vararg wer: String,
            ende: LocalDate = tag,
            ort: String? = null,
            notiz: String? = null,
            countdown: Boolean = false,
        ) {
            termine += Termin(
                id = "b${nr++}",
                titel = titel,
                beginn = tag,
                ende = ende,
                von = von?.let(LocalTime::parse),
                bis = bis?.let(LocalTime::parse),
                personen = wer.toList(),
                ort = ort,
                notiz = notiz,
                countdown = countdown,
            )
        }

        // Regelmäßiges über acht Wochen, damit Wischen etwas zeigt.
        for (w in -2L..5L) {
            val mo = montag.plusWeeks(w)
            t("Turnen", mo.plusDays(1), "15:00", "16:00", "lena", ort = "Turnhalle Lindenschule")
            t("Fußball", mo.plusDays(3), "16:30", "18:00", "max", ort = "Sportplatz Am Wald", notiz = "Schienbeinschoner nicht vergessen")
            t("Wocheneinkauf", mo.plusDays(5), "10:00", "11:00", "mama", "papa")
        }
        t("Kinderarzt", heute, "09:30", "10:15", "mama", "lena", ort = "Praxis Dr. Sommer", notiz = "Impfpass mitnehmen")
        t("Elternabend", heute, "19:00", "20:30", "papa", ort = "Kita Sonnenschein")
        t("Zahnarzt", heute.plusDays(1), "08:00", "08:45", "max")
        t("Oma kommt zu Besuch", heute.plusDays(2), "14:00", "18:00", "mama", "papa", "lena", "max")
        t("Geburtstag Oma 🎂", heute.plusDays(4), wer = arrayOf("mama", "papa", "lena", "max"), countdown = true)
        t("Schwimmkurs", heute.plusDays(6), "11:00", "12:00", "lena", "max", ort = "Hallenbad")
        t("Kita geschlossen", heute.plusDays(8), wer = arrayOf("lena"))
        t("Urlaub Ostsee 🏖️", heute.plusDays(12), ende = heute.plusDays(18), wer = arrayOf("mama", "papa", "lena", "max"), countdown = true)
        t("Dienstreise", heute.minusDays(3), ende = heute.minusDays(2), wer = arrayOf("papa"))
        t("Laternenumzug", heute.minusDays(1), "17:00", "18:30", "lena", "mama")

        return Kalenderdaten(personen, termine, beispiel = true, vorlagen = vorlagen())
    }

    /** Beispiel-Vorlagen, damit man Vorlagen und Spracheingabe gleich ausprobieren kann. */
    fun vorlagen(): List<Vorlage> = listOf(
        Vorlage("bv1", "Turnen", "🤸", von = LocalTime.of(15, 0), dauerMin = 60, personen = listOf("lena"), holtAb = "papa", ort = "Turnhalle Lindenschule", notiz = "Turnbeutel mitnehmen", sortierung = 1),
        Vorlage("bv2", "Kita abholen", "🧸", von = LocalTime.of(15, 30), dauerMin = 30, personen = listOf("lena"), ort = "Kita Sonnenschein", sortierung = 2),
        Vorlage("bv3", "Fußball", "⚽", von = LocalTime.of(16, 30), dauerMin = 90, personen = listOf("max"), bringt = "mama", ort = "Sportplatz Am Wald", sortierung = 3),
        Vorlage("bv4", "Kinderarzt", "🩺", dauerMin = 45, ort = "Praxis Dr. Sommer", erinnerungen = listOf(60), sortierung = 4),
        Vorlage("bv5", "Schwimmkurs", "🏊", von = LocalTime.of(11, 0), dauerMin = 60, personen = listOf("lena", "max"), ort = "Hallenbad", sortierung = 5),
    )
}
