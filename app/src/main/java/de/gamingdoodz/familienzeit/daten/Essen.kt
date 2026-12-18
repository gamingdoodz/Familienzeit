package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbole
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Mahlzeit am Tag. Wert wie auf dem Server (`meals.slot`). */
enum class Mahlzeit(val wert: String, val text: String, val bild: String) {
    FRUEH("frueh", "Frühstück", "🥐"),
    MITTAG("mittag", "Mittag", "🍝"),
    ABEND("abend", "Abend", "🍲"),
    ;

    companion object {
        fun aus(wert: String?): Mahlzeit = entries.firstOrNull { it.wert == wert } ?: ABEND
    }
}

/** Ein Gericht im Essensplan (`meals` auf dem Server). */
data class Gericht(
    val id: String,
    val tag: LocalDate,
    val mahlzeit: Mahlzeit = Mahlzeit.ABEND,
    val titel: String,
    /** Zutaten als Text, wie für die Einkaufsliste: "500 g Hackfleisch, Nudeln, Tomaten". */
    val zutaten: String = "",
    val von: String? = null,
)

/**
 * Eine Zutat in „Was fehlt noch?“: [fehlt] heißt angehakt (kommt auf die Liste). Vorrat (Salz, Öl …) und was die Familie
 * für dieses Gericht schon als „hab ich“ abgewählt hat, sind zuerst nicht angehakt. [schonDrauf]: steht offen auf der Liste.
 */
data class ZutatWahl(
    val titel: String,
    val menge: String,
    /** Für welche Gerichte („für Lasagne, Pizza“). */
    val fuer: String,
    val gerichte: List<String>,
    val fehlt: Boolean,
    val schonDrauf: Boolean,
) {
    val schluessel: String get() = Einkauf.schluessel(titel)
    val eingabe: String get() = if (menge.isBlank()) titel else "$menge $titel"
}

/** Vorschlag aus früheren Gerichten: Titel, zuletzt benutzte Zutaten, wie oft gekocht. */
data class Lieblingsgericht(val titel: String, val zutaten: String, val anzahl: Int)

/**
 * Regeln für den Essensplan ohne Oberfläche: Woche, Vorschläge aus früheren Gerichten, Zutaten für die
 * Einkaufsliste. Getestet in EssenTest.
 */
object Essen {

    /** Gerichte einer Woche ab [montag], je Tag nach Mahlzeit sortiert. */
    fun woche(gerichte: List<Gericht>, montag: LocalDate): List<Pair<LocalDate, List<Gericht>>> =
        (0L until 7L).map { d ->
            val tag = montag.plusDays(d)
            tag to gerichte.filter { it.tag == tag }.sortedWith(compareBy({ it.mahlzeit.ordinal }, { it.titel.lowercase() }))
        }

    /**
     * Lieblingsgerichte: häufig gekochte zuerst, mit den zuletzt benutzten Zutaten.
     * Ohne Gerichte, die in der Woche schon geplant sind ([schonDa]).
     */
    fun lieblinge(gerichte: List<Gericht>, schonDa: Collection<String> = emptyList(), anzahl: Int = 8): List<Lieblingsgericht> {
        val weg = schonDa.map(Einkauf::schluessel).toSet()
        return gerichte.groupBy { Einkauf.schluessel(it.titel) }
            .filterKeys { it.isNotBlank() && it !in weg }
            .map { (_, l) ->
                val neu = l.sortedByDescending { it.tag }
                Lieblingsgericht(neu.first().titel.trim(), neu.firstOrNull { it.zutaten.isNotBlank() }?.zutaten.orEmpty(), l.size)
            }
            .sortedWith(compareByDescending<Lieblingsgericht> { it.anzahl }.thenBy { it.titel.lowercase() })
            .take(anzahl)
    }

    /** Zutaten des zuletzt gekochten Gerichts mit diesem Titel (zum Vorausfüllen). */
    fun zutatenVon(gerichte: List<Gericht>, titel: String): String {
        val k = Einkauf.schluessel(titel)
        if (k.isBlank()) return ""
        return gerichte.filter { Einkauf.schluessel(it.titel) == k && it.zutaten.isNotBlank() }.maxByOrNull { it.tag }?.zutaten.orEmpty()
    }

    /**
     * Zutaten zum Vorausfüllen beim Eintragen: was die Familie für dieses Gericht zuletzt hatte,
     * sonst typische Zutaten aus [Rezepte] (fest in der App). Unbekannt: leer.
     */
    fun zutatenVorschlag(gerichte: List<Gericht>, titel: String): String =
        zutatenVon(gerichte, titel).ifBlank { Rezepte.zutaten(titel) }

    /**
     * Zutaten der [gerichte] zum Auswählen („Was fehlt noch?“), Doppelte zusammengefasst.
     * [liste] ist die Einkaufsliste (offen Stehendes wird markiert und nicht noch mal eingetragen),
     * [vorhanden] die Paare „Gericht-id|Schlüssel“, die schon als „hab ich“ abgewählt wurden.
     */
    fun auswahl(gerichte: List<Gericht>, liste: List<Artikel> = emptyList(), vorhanden: Set<String> = emptySet()): List<ZutatWahl> {
        val offen = liste.filter { !it.erledigt }.map { Einkauf.schluessel(it.titel) }.toSet()
        val teile = gerichte.flatMap { g -> Einkauf.eingabe(g.zutaten).map { (titel, menge) -> Triple(g, titel, menge) } }
        return teile.groupBy { Einkauf.schluessel(it.second) }
            .filterKeys { it.isNotBlank() }
            .map { (k, l) ->
                val ids = l.map { it.first.id }.distinct()
                val drauf = k in offen
                ZutatWahl(
                    titel = l.first().second,
                    menge = l.first().third.ifBlank { l.firstOrNull { it.third.isNotBlank() }?.third.orEmpty() },
                    fuer = l.map { titelOhneBild(it.first).trim() }.distinct().joinToString(", "),
                    gerichte = ids,
                    fehlt = !drauf && !Rezepte.istVorrat(l.first().second) && ids.none { "$it|$k" in vorhanden },
                    schonDrauf = drauf,
                )
            }
    }

    /** Zutaten mehrerer Gerichte als eine Eingabe für die Einkaufsliste (Doppelte nur einmal). */
    fun einkaufText(gerichte: List<Gericht>): String =
        gerichte.flatMap { Einkauf.eingabe(it.zutaten) }
            .distinctBy { Einkauf.schluessel(it.first) }
            .joinToString(", ") { (titel, menge) -> if (menge.isBlank()) titel else "$menge $titel" }

    /** Zutaten zählen ("3 Zutaten"). */
    fun anzahlZutaten(g: Gericht): Int = Einkauf.eingabe(g.zutaten).size

    /** Bild zum Gericht: Emoji im Titel, sonst nach Stichwort, sonst das der Mahlzeit. */
    fun bild(g: Gericht): String = Bildwahl.emoji(g.titel)?.takeIf { Bildsymbole.kennt(it) } ?: stichwort(g.titel) ?: g.mahlzeit.bild

    fun titelOhneBild(g: Gericht): String = Bildwahl.ohneEmoji(g.titel).ifBlank { g.titel }

    private val STICHWOERTER = listOf(
        "pizza" to "🍕", "burger" to "🍔", "pommes" to "🍟", "spaghetti" to "🍝", "nudel" to "🍝", "pasta" to "🍝",
        "lasagne" to "🍝", "bolognese" to "🍝", "suppe" to "🍲", "eintopf" to "🍲", "chili" to "🌶️", "curry" to "🍛",
        "reis" to "🍚", "sushi" to "🍣", "fisch" to "🐟", "lachs" to "🐟", "haehnchen" to "🍗", "huhn" to "🍗",
        "chicken" to "🍗", "schnitzel" to "🥩", "steak" to "🥩", "wurst" to "🌭", "wuerstchen" to "🌭", "salat" to "🥗",
        "pfannkuchen" to "🥞", "pancake" to "🥞", "waffel" to "🧇", "ei" to "🍳", "omelett" to "🍳", "brot" to "🥪",
        "toast" to "🥪", "sandwich" to "🥪", "taco" to "🌮", "wrap" to "🌯", "doener" to "🥙", "kartoffel" to "🥔",
        "auflauf" to "🥘", "gratin" to "🥘", "quiche" to "🥧", "kuchen" to "🍰", "grill" to "🍖", "raclette" to "🧀",
        "fondue" to "🧀", "kaese" to "🧀", "gemuese" to "🥦", "muesli" to "🥣", "porridge" to "🥣", "obst" to "🍎",
    )

    private fun stichwort(titel: String): String? {
        val n = Einkauf.schluessel(titel)
        // "ei" nur als ganzes Wort, sonst wäre jeder "Brei" ein Ei
        val woerter = titel.lowercase().split(Regex("[^\\p{L}]+"))
        return STICHWOERTER.firstOrNull { (k, _) -> if (k.length <= 2) k in woerter else n.contains(k) }?.second
    }

    /** "Heute", "Morgen", sonst leer (der Wochentag steht schon da). */
    fun hinweis(tag: LocalDate, heute: LocalDate): String = when (ChronoUnit.DAYS.between(heute, tag)) {
        0L -> "Heute"
        1L -> "Morgen"
        else -> ""
    }

    // ---------------- Server ↔ App ----------------

    fun gericht(j: JSONObject): Gericht? {
        val tag = j.optString("day").takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        return Gericht(
            id = j.getString("id"),
            tag = tag,
            mahlzeit = Mahlzeit.aus(j.optString("slot")),
            titel = j.optString("title"),
            zutaten = j.optString("ingredients"),
            von = j.optString("created_by").ifBlank { null },
        )
    }

    fun felder(g: Gericht): JSONObject = JSONObject()
        .put("day", g.tag.toString())
        .put("slot", g.mahlzeit.wert)
        .put("title", g.titel.trim().take(120))
        .put("ingredients", g.zutaten.trim().take(1000))
}
