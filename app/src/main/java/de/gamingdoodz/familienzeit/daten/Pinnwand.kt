package de.gamingdoodz.familienzeit.daten

import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Ein Zettel an der Pinnwand (`notes` auf dem Server): „Schlüssel liegt bei Oma“. */
data class Zettel(
    val id: String,
    val text: String,
    /** Letzter Tag, an dem er hängt. null = nicht lesbar, dann hängt er, bis ihn jemand abnimmt oder der Server aufräumt. */
    val bis: LocalDate?,
    /** Konto, das ihn geschrieben hat. */
    val von: String? = null,
    /** null, solange er noch nicht beim Server ist. */
    val erstellt: Instant? = null,
)

/** Wie lange ein neuer Zettel hängt. Mit Absicht kein „für immer“: Bleibendes gehört zu den Wichtigen Infos. */
enum class Haengedauer(val titel: String, val tage: Long) {
    HEUTE("Nur heute", 0),
    DREI_TAGE("3 Tage", 3),
    WOCHE("1 Woche", 7),
    ZWEI_WOCHEN("2 Wochen", 14),
    ;

    fun bis(heute: LocalDate): LocalDate = heute.plusDays(tage)
}

/** Regeln der Pinnwand ohne Oberfläche, getestet in PinnwandTest. */
object Pinnwand {
    const val LAENGE = 300

    fun vorbei(z: Zettel, heute: LocalDate): Boolean = z.bis != null && z.bis < heute

    /** Was gerade hängt, das Neueste zuerst (noch nicht Gesendetes ganz oben). */
    fun haengend(alle: List<Zettel>, heute: LocalDate): List<Zettel> =
        alle.filter { it.text.isNotBlank() && !vorbei(it, heute) }
            .sortedWith(compareByDescending<Zettel> { it.erstellt ?: Instant.MAX }.thenBy { it.id })

    /** Zettel anderer, die nach [seit] dazukamen und noch hängen, der älteste zuerst. */
    fun neue(alle: List<Zettel>, seit: Instant, ich: String?, heute: LocalDate): List<Zettel> =
        haengend(alle, heute).filter { it.erstellt?.isAfter(seit) == true && it.von != null && it.von != ich }.reversed()

    fun person(z: Zettel, personen: List<Person>): Person? = z.von?.let { v -> personen.firstOrNull { it.nutzer == v } }

    fun name(z: Zettel, personen: List<Person>): String? = person(z, personen)?.name?.ifBlank { null }

    /** „nur heute“, „bis morgen“, „bis Samstag“, „bis 12. Januar“. */
    fun bisText(bis: LocalDate, heute: LocalDate): String = when (ChronoUnit.DAYS.between(heute, bis)) {
        in Long.MIN_VALUE..0L -> "nur heute"
        1L -> "bis morgen"
        in 2L..6L -> "bis " + bis.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.GERMAN)
        else -> "bis ${bis.dayOfMonth}. " + bis.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.GERMAN)
    }

    // ---------------- Server ↔ App ----------------

    fun zettel(j: JSONObject): Zettel = Zettel(
        id = j.getString("id"),
        text = j.optString("title"),
        bis = runCatching { LocalDate.parse(j.optString("bis")) }.getOrNull(),
        von = j.optString("created_by").ifBlank { null },
        erstellt = Umwandlung.zeit(j.optString("created")),
    )

    fun felder(z: Zettel): JSONObject = JSONObject()
        .put("title", z.text.trim().take(LAENGE))
        .put("bis", z.bis?.toString().orEmpty())
}
