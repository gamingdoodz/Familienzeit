package de.gamingdoodz.familienzeit.ui.gruss

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Wofür die Karte ist: Überschrift, passende Designs und Textvorschläge.
 * Feste mit [tag] rücken von selbst nach vorn, wenn sie bald sind (siehe [sortiert]).
 */
enum class Anlass(
    val titel: String,
    val ueberschrift: String,
    val designs: List<Design>,
    val texte: List<String>,
    /** So viele Tage danach passt der Gruß noch. */
    private val nachlauf: Long = 0,
    /** Tag im Jahr, bekommt Jahr und Ostersonntag. */
    private val tag: ((Int, LocalDate) -> LocalDate)? = null,
) {
    WEIHNACHTEN(
        "Weihnachten", "Frohe\nWeihnachten",
        listOf(Design.WINTERDORF, Design.BAUM, Design.SCHNEEMANN, Design.KUGELN, Design.RENTIER, Design.PINGUINE, Design.PLAETZCHEN, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Wir wünschen euch gemütliche Feiertage, leuchtende Augen und viel Zeit miteinander.",
            "Ein frohes Fest, leckeres Essen und ganz viel Ruhe zwischen den Jahren.",
            "Schön, dass es dich gibt! Hab wunderbare Weihnachten.",
            "Fröhliche Weihnachten euch allen. Wir denken an euch!",
            "Möge es bei euch heute warm, hell und fröhlich sein.",
        ),
        nachlauf = 2, tag = { jahr, _ -> LocalDate.of(jahr, 12, 24) },
    ),
    NEUJAHR(
        "Silvester", "Frohes\nneues Jahr",
        listOf(Design.FEUERWERK, Design.SEKT, Design.UHR, Design.SCHWEIN, Design.KATER, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Kommt gut rüber! Auf ein Jahr voller Glück, Gesundheit und schöner Momente.",
            "Wir wünschen euch einen guten Rutsch und freuen uns auf viele Treffen im neuen Jahr.",
            "Danke für das alte Jahr. Auf das, was kommt!",
            "Alles Gute fürs neue Jahr, vor allem Gesundheit und viel zu lachen.",
        ),
        nachlauf = 7, tag = { jahr, _ -> LocalDate.of(jahr, 12, 31) },
    ),
    VALENTINSTAG(
        "Valentinstag", "Ich hab\ndich lieb",
        listOf(Design.HERZEN, Design.STRAUSS, Design.BAER, Design.VOEGEL, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Mit dir ist jeder Tag ein bisschen schöner.",
            "Heute und an allen anderen Tagen: Danke, dass es dich gibt.",
            "Du machst mich glücklich. Alles Liebe zum Valentinstag!",
        ),
        tag = { jahr, _ -> LocalDate.of(jahr, 2, 14) },
    ),
    OSTERN(
        "Ostern", "Frohe\nOstern",
        listOf(Design.OSTERHASE, Design.OSTEREIER, Design.KUEKEN, Design.HUHN, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Viel Spaß beim Eiersuchen und sonnige Feiertage!",
            "Wir wünschen euch bunte Ostern und einen fleißigen Hasen.",
            "Frohe Ostern, viel Schokolade und Zeit füreinander.",
        ),
        nachlauf = 1, tag = { _, ostern -> ostern },
    ),
    MUTTERTAG(
        "Muttertag", "Danke,\nMama",
        listOf(Design.STRAUSS, Design.HERZEN, Design.BLUMEN, Design.BAER, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Für alles, was du jeden Tag für uns machst. Alles Liebe zum Muttertag!",
            "Du bist die Beste! Heute lass dich mal so richtig verwöhnen.",
            "Schön, dass du immer da bist. Wir haben dich lieb.",
        ),
        tag = { jahr, _ -> LocalDate.of(jahr, 5, 1).with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.SUNDAY)) },
    ),
    VATERTAG(
        "Vatertag", "Danke,\nPapa",
        listOf(Design.BERGE, Design.HERZEN, Design.GRILL, Design.FAULTIER, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Für jedes Abenteuer mit dir. Alles Liebe zum Vatertag!",
            "Du bist der Beste! Genieß deinen Tag.",
            "Schön, dass du immer für uns da bist. Wir haben dich lieb.",
        ),
        tag = { _, ostern -> ostern.plusDays(39) },
    ),
    HALLOWEEN(
        "Halloween", "Happy\nHalloween",
        listOf(Design.KUERBIS, Design.GESPENSTER, Design.MONDKATZE, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Süßes oder Saures? Wir wünschen euch einen herrlich gruseligen Abend!",
            "Viel Spaß beim Gruseln und volle Taschen beim Sammeln.",
            "Huuu! Schaurig schöne Grüße.",
        ),
        tag = { jahr, _ -> LocalDate.of(jahr, 10, 31) },
    ),
    ADVENT(
        "Advent", "Schönen\nAdvent",
        listOf(Design.KERZEN, Design.WINTERDORF, Design.PLAETZCHEN, Design.PINGUINE, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Mach es dir gemütlich, mit Kerzen, Plätzchen und einer Pause vom Trubel.",
            "Wir wünschen euch eine ruhige, helle Adventszeit.",
            "Einen lieben Gruß zum Advent!",
        ),
        // 1. Advent; danach passt der Gruß bis kurz vor Weihnachten
        nachlauf = 22, tag = { jahr, _ -> LocalDate.of(jahr, 12, 24).with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).minusWeeks(3) },
    ),
    NIKOLAUS(
        "Nikolaus", "Schönen\nNikolaustag",
        listOf(Design.STIEFEL, Design.NIKOLAUSMANN, Design.PLAETZCHEN, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Hoffentlich ist dein Stiefel heute randvoll!",
            "War der Nikolaus schon da? Wir wünschen dir einen süßen Tag.",
            "Nüsse, Mandarinen und Schokolade: Lass es dir schmecken!",
        ),
        tag = { jahr, _ -> LocalDate.of(jahr, 12, 6) },
    ),
    GEBURTSTAG(
        "Geburtstag", "Alles Gute zum Geburtstag",
        listOf(Design.BALLONS, Design.KONFETTI, Design.TORTE, Design.GIRLANDE, Design.STERNE, Design.BLUMEN, Design.KATER, Design.DINO, Design.RAKETE, Design.BALLONFAHRT, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Alles Liebe zu deinem Geburtstag! Hab einen wunderschönen Tag.",
            "Wir denken heute ganz fest an dich und wünschen dir einen Tag voller Freude.",
            "Lass dich heute so richtig feiern! Wir freuen uns, dich bald zu sehen.",
            "Auf ein neues Lebensjahr voller Glück, Gesundheit und schöner Momente.",
            "Für dich nur das Beste: viel Spaß, tolle Geschenke und leckeren Kuchen!",
            "Schön, dass es dich gibt! Genieß deinen Tag.",
        ),
    ),
    DANKE(
        "Danke", "Vielen\nDank",
        listOf(Design.STRAUSS, Design.SONNE, Design.HERZEN, Design.BAER, Design.REGENBOGEN, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Das war richtig lieb von dir!",
            "Danke für deine Hilfe. Ohne dich hätten wir das nicht geschafft.",
            "Danke für den schönen Tag und das tolle Geschenk!",
        ),
    ),
    BESSERUNG(
        "Gute Besserung", "Gute\nBesserung",
        listOf(Design.TEE, Design.SONNE, Design.BLUMEN, Design.BAER, Design.FAULTIER, Design.REGENBOGEN, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Ruh dich aus, trink viel Tee und werd schnell wieder gesund.",
            "Wir denken an dich und drücken dich ganz fest.",
            "Kopf hoch, bald geht es wieder bergauf!",
        ),
    ),
    GLUECK(
        "Viel Glück", "Viel\nGlück",
        listOf(Design.KLEEBLATT, Design.SONNE, Design.SCHWEIN, Design.RAKETE, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Wir drücken dir ganz fest die Daumen. Du schaffst das!",
            "Glaub an dich, wir tun es auch.",
            "Alles Gute für deinen großen Tag!",
        ),
    ),
    EINFACH_SO(
        "Einfach so", "Hab einen\nschönen Tag",
        listOf(Design.SONNE, Design.HERZEN, Design.STRAUSS, Design.FAULTIER, Design.REGENBOGEN, Design.WAL, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Ich hab gerade an dich gedacht.",
            "Ein kleiner Gruß, einfach so. Bis bald!",
            "Du fehlst uns. Wann sehen wir uns wieder?",
        ),
    ),
    HOCHZEIT(
        "Hochzeit", "Alles Gute\nzur Hochzeit",
        listOf(Design.RINGE, Design.HERZEN, Design.SEKT, Design.VOEGEL, Design.BALLONFAHRT, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Wir wünschen euch ein Leben voller Liebe, Lachen und gemeinsamer Abenteuer.",
            "Herzlichen Glückwunsch! Wir freuen uns so für euch.",
            "Auf die Liebe und auf euch zwei!",
        ),
    ),
    BABY(
        "Zur Geburt", "Willkommen,\nkleines Wunder",
        listOf(Design.WIEGE, Design.SONNE, Design.STORCH, Design.REGENBOGEN, Design.BAER, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Herzlichen Glückwunsch zu eurem Nachwuchs! Wir freuen uns riesig mit euch.",
            "Alles Liebe für die erste gemeinsame Zeit.",
            "Wir können es kaum erwarten, euch kennenzulernen.",
        ),
    ),
    EINSCHULUNG(
        "Einschulung", "Hurra,\nSchulkind!",
        listOf(Design.SCHULTUETE, Design.EULE, Design.DINO, Design.RAKETE, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Alles Gute zum ersten Schultag! Viel Spaß und tolle neue Freunde.",
            "Jetzt geht es los! Wir sind richtig stolz auf dich.",
            "Eine volle Schultüte und einen wunderbaren Start!",
        ),
    ),
    URLAUB(
        "Urlaubsgruß", "Liebe Grüße\nvon unterwegs",
        listOf(Design.STRAND, Design.BERGE, Design.FLAMINGO, Design.WAL, Design.BALLONFAHRT, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Uns geht es prima, das Wetter ist toll. Bis bald!",
            "Hier ist es wunderschön. Wir denken an euch!",
            "Sonne, Ruhe und gutes Essen: So lässt es sich leben.",
        ),
    ),
    ;

    /** Nächstes Mal ab [heute] (samt Nachlauf), null bei Anlässen ohne festen Tag. */
    fun naechster(heute: LocalDate, ostern: (Int) -> LocalDate): LocalDate? {
        val f = tag ?: return null
        return (heute.year - 1..heute.year + 1).map { f(it, ostern(it)) }.first { !it.plusDays(nachlauf).isBefore(heute) }
    }

    /** Steht genau heute an (ohne Nachlauf). */
    fun istHeute(heute: LocalDate, ostern: (Int) -> LocalDate): Boolean = tag?.invoke(heute.year, ostern(heute.year)) == heute

    companion object {
        /** Zu diesen Festen erinnert die App ans Grüßen. Bewusst nur die großen, höchstens einmal pro Fest. */
        val ERINNERT = listOf(WEIHNACHTEN, NEUJAHR, VALENTINSTAG, OSTERN, MUTTERTAG, VATERTAG)

        /** Das Fest, zu dem heute ein Gruß passt, sonst null. */
        fun festAm(tag: LocalDate, ostern: (Int) -> LocalDate): Anlass? = ERINNERT.firstOrNull { it.istHeute(tag, ostern) }

        /** Feste der nächsten sechs Wochen zuerst, dann was immer passt, dann der Rest des Jahres. */
        fun sortiert(heute: LocalDate, ostern: (Int) -> LocalDate): List<Anlass> {
            val tage = entries.associateWith { a -> a.naechster(heute, ostern)?.let { ChronoUnit.DAYS.between(heute, it) } }
            val (bald, spaeter) = entries.filter { tage[it] != null }.sortedBy { tage[it] }.partition { tage[it]!! <= 42 }
            return bald + entries.filter { tage[it] == null } + spaeter
        }
    }
}
