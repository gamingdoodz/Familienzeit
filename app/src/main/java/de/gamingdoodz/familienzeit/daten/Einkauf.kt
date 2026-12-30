package de.gamingdoodz.familienzeit.daten

import org.json.JSONObject
import java.text.Normalizer
import java.time.Instant

/** Eine Sache auf der gemeinsamen Einkaufsliste (`shopping` auf dem Server). */
data class Artikel(
    val id: String,
    val titel: String,
    /** Freier Text, z. B. "2 l" oder "500 g". Leer = ohne Menge. */
    val menge: String = "",
    /** Schlüssel der [Abteilung]. */
    val abteilung: String = Einkauf.SONSTIGES.schluessel,
    val erledigt: Boolean = false,
    /** Konto, das die Sache eingetragen hat (setzt der Server). */
    val von: String? = null,
    val geaendert: Instant? = null,
    /** Freie Notiz, z. B. "die blaue Packung". */
    val notiz: String = "",
)

/** Abteilung im Laden, in der Reihenfolge eines typischen Einkaufs. */
data class Abteilung(val schluessel: String, val name: String, val zeichen: String)

/**
 * Regeln der Einkaufsliste ohne Oberfläche: Eingabe zerlegen ("2 l Milch, Brot"), Abteilung erraten,
 * sortieren und Vorschläge. Getestet in EinkaufTest.
 */
object Einkauf {
    val OBST = Abteilung("obst", "Obst und Gemüse", "🥦")
    val BROT = Abteilung("brot", "Brot und Backwaren", "🥖")
    val KUEHL = Abteilung("kuehl", "Kühlregal", "🧀")
    val FLEISCH = Abteilung("fleisch", "Fleisch und Fisch", "🍗")
    val VORRAT = Abteilung("vorrat", "Vorrat", "🍝")
    val TIEFKUEHL = Abteilung("tk", "Tiefkühl", "🧊")
    val SUESS = Abteilung("suess", "Süßes und Knabbern", "🍫")
    val GETRAENKE = Abteilung("getraenke", "Getränke", "🧃")
    val BABY = Abteilung("baby", "Baby und Kind", "🍼")
    val DROGERIE = Abteilung("drogerie", "Drogerie", "🧴")
    val HAUSHALT = Abteilung("haushalt", "Haushalt", "🧽")
    val SONSTIGES = Abteilung("sonst", "Sonstiges", "🛒")

    val ABTEILUNGEN = listOf(OBST, BROT, KUEHL, FLEISCH, VORRAT, TIEFKUEHL, SUESS, GETRAENKE, BABY, DROGERIE, HAUSHALT, SONSTIGES)

    fun abteilung(schluessel: String?): Abteilung = ABTEILUNGEN.firstOrNull { it.schluessel == schluessel } ?: SONSTIGES

    const val MAX_NOTIZ = 120

    /** Häufige Sachen für eine leere Liste. */
    val GRUNDVORRAT = listOf("Milch", "Brot", "Eier", "Butter", "Bananen", "Äpfel", "Käse", "Nudeln", "Joghurt", "Klopapier")

    // Stichwörter (ohne Umlaute, klein). Gewinnt das längste passende Wort, so wird "Milchschokolade" Süßes.
    private val STICHWOERTER: Map<String, Abteilung> = buildMap {
        fun rein(a: Abteilung, vararg w: String) = w.forEach { put(it, a) }
        rein(
            OBST, "apfel", "aepfel", "banane", "birne", "orange", "mandarine", "clementine", "zitrone", "limette", "traube",
            "erdbeer", "himbeer", "heidelbeer", "blaubeer", "kiwi", "mango", "ananas", "melone", "pfirsich", "nektarine",
            "pflaume", "kirsche", "obst", "gemuese", "salat", "gurke", "tomate", "paprika", "zucchini", "aubergine",
            "karotte", "moehre", "kartoffel", "zwiebel", "knoblauch", "lauch", "porree", "brokkoli", "blumenkohl",
            "kohl", "spinat", "pilz", "champignon", "avocado", "radieschen", "sellerie", "kuerbis", "mais", "ingwer",
            "petersilie", "schnittlauch", "basilikum", "kraeuter", "rucola", "fenchel", "spargel", "bohne", "erbse",
        )
        rein(
            BROT, "brot", "broetchen", "semmel", "toast", "baguette", "brezel", "laugen", "croissant", "kuchen",
            "zwieback", "knaeckebrot", "wrap", "tortilla", "aufbackbroetchen",
        )
        rein(
            KUEHL, "milch", "joghurt", "jogurt", "quark", "sahne", "schmand", "creme fraiche", "butter", "margarine",
            "kaese", "gouda", "mozzarella", "feta", "parmesan", "frischkaese", "eier", "ei", "skyr", "pudding", "kefir",
            "buttermilch", "aufschnitt", "wurst", "salami", "schinken", "lyoner", "tofu", "hefe", "teig", "kaesestange",
            "fruchtzwerg", "milchreis",
        )
        rein(
            FLEISCH, "fleisch", "hack", "haehnchen", "huhn", "pute", "schnitzel", "steak", "rind", "schwein", "wuerstchen",
            "bratwurst", "frikadelle", "fisch", "lachs", "thunfisch", "garnele", "forelle", "kassler", "gulasch", "speck",
            "chicken", "nuggets",
        )
        rein(
            VORRAT, "nudel", "spaghetti", "pasta", "reis", "mehl", "zucker", "salz", "pfeffer", "oel", "essig", "senf",
            "ketchup", "mayo", "tomatenmark", "passierte", "dose", "konserve", "linsen", "muesli", "muesli", "haferflocken",
            "cornflakes", "flakes", "honig", "marmelade", "konfituere", "nutella", "nuss nougat", "kaffee", "tee", "kakao",
            "bruehe", "gewuerz", "sosse", "sauce", "pesto", "backpulver", "vanillezucker", "suppe", "couscous", "gnocchi",
        )
        rein(TIEFKUEHL, "tiefkuehl", "tk ", "pizza", "pommes", "eis", "fischstaebchen", "gefroren", "spinat tk", "kroketten")
        rein(
            SUESS, "schokolade", "schoko", "milchschokolade", "keks", "gummibaer", "bonbon", "chips", "flips", "salzstangen",
            "nuesse", "erdnuss", "popcorn", "suessigkeit", "riegel", "lakritz", "waffel", "kekse", "praline",
        )
        rein(
            GETRAENKE, "wasser", "sprudel", "saft", "schorle", "cola", "limo", "limonade", "fanta", "sprite", "bier",
            "wein", "sekt", "eistee", "apfelschorle", "getraenk", "kiste", "smoothie", "hafermilch", "sojamilch",
        )
        rein(BABY, "windel", "feuchttuecher", "babybrei", "brei", "pre milch", "folgemilch", "quetschie", "schnuller", "babynahrung")
        rein(
            DROGERIE, "zahnpasta", "zahncreme", "zahnbuerste", "shampoo", "duschgel", "seife", "deo", "creme", "sonnencreme",
            "pflaster", "taschentuch", "taschentuecher", "klopapier", "toilettenpapier", "watte", "rasier", "tampon",
            "binden", "haargummi", "zahnseide", "lotion", "spuelung", "kosmetik",
        )
        rein(
            HAUSHALT, "spuelmittel", "spueli", "tabs", "waschmittel", "weichspueler", "muellbeutel", "muelltuete",
            "kuechenrolle", "kuechenpapier", "alufolie", "frischhaltefolie", "backpapier", "schwamm", "putzmittel",
            "reiniger", "batterie", "gluehbirne", "kerze", "serviette", "gefrierbeutel", "lappen", "entkalker",
        )
        // Getränke-Milch und Vorrat-Kaffee sollen nicht von kürzeren Wörtern überstimmt werden
        put("kaffeesahne", KUEHL)
        put("eistee", GETRAENKE)
        put("eisbergsalat", OBST)
        put("wassermelone", OBST)
        put("eier", KUEHL)
    }

    private val EINHEITEN = "x|stk\\.?|stück|stueck|kg|g|gr|l|ml|liter|pack|packung|packungen|pck\\.?|pkg\\.?|dose|dosen|" +
        "flasche|flaschen|becher|glas|gläser|bund|netz|tüte|tüten|beutel|kiste|kisten|rolle|rollen|tafel|tafeln|stange|stangen"
    private val MENGE = "\\d+(?:[.,]\\d+)?\\s*(?:$EINHEITEN)?\\.?"
    private val VORNE = Regex("^($MENGE)\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val HINTEN = Regex("^(.+?)\\s+($MENGE)$", RegexOption.IGNORE_CASE)
    private val VORNE_X = Regex("^(\\d+)\\s*x\\s*(.+)$", RegexOption.IGNORE_CASE)

    /** Titel und Menge aus einer Zeile wie "2 l Milch", "Milch 2l", "3x Joghurt" oder "Brot". */
    fun zerlegen(zeile: String): Pair<String, String> {
        val t = zeile.trim().replace(Regex("\\s+"), " ")
        VORNE.matchEntire(t)?.let { return gross(it.groupValues[2]) to mengeSchoen(it.groupValues[1]) }
        VORNE_X.matchEntire(t)?.let { return gross(it.groupValues[2]) to "${it.groupValues[1]}x" }
        HINTEN.matchEntire(t)?.let { return gross(it.groupValues[1]) to mengeSchoen(it.groupValues[2]) }
        return gross(t) to ""
    }

    /** Eine Eingabe in einzelne Sachen teilen: Komma, Semikolon oder neue Zeile. */
    fun eingabe(text: String): List<Pair<String, String>> =
        text.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }.map(::zerlegen)
            .filter { it.first.isNotBlank() }
            .map { (titel, menge) -> titel.take(120) to menge.take(40) }
            .distinctBy { schluessel(it.first) }

    /** Abteilung zum Titel raten. */
    fun abteilungFuer(titel: String): Abteilung {
        val n = " " + normal(titel) + " "
        var beste: String? = null
        for (w in STICHWOERTER.keys) {
            if (w.length <= 2) {
                // kurze Wörter nur als ganzes Wort ("Ei", nicht "Reis")
                if (!Regex("\\b${Regex.escape(w)}\\b").containsMatchIn(n)) continue
            } else if (!n.contains(w)) continue
            if (beste == null || w.length > beste.length) beste = w
        }
        return beste?.let { STICHWOERTER[it] } ?: SONSTIGES
    }

    /** Vergleichsschlüssel: Groß/klein, Umlaute und Leerzeichen egal. */
    fun schluessel(titel: String): String = normal(titel).replace(" ", "")

    /** Offene Sachen nach Abteilungen in Laden-Reihenfolge, darin alphabetisch. */
    fun nachAbteilung(liste: List<Artikel>): List<Pair<Abteilung, List<Artikel>>> =
        liste.filter { !it.erledigt }
            .groupBy { abteilung(it.abteilung) }
            .toList()
            .sortedBy { ABTEILUNGEN.indexOf(it.first) }
            .map { (a, l) -> a to l.sortedBy { normal(it.titel) } }

    /** Abgehakte Sachen, zuletzt geänderte zuerst. */
    fun erledigte(liste: List<Artikel>): List<Artikel> =
        liste.filter { it.erledigt }.sortedWith(compareByDescending<Artikel> { it.geaendert ?: Instant.MAX }.thenBy { normal(it.titel) })

    /**
     * Vorschläge zum schnellen Eintragen: zuletzt Gekauftes, aufgefüllt mit dem Grundvorrat,
     * ohne was schon offen auf der Liste steht.
     */
    fun vorschlaege(liste: List<Artikel>, anzahl: Int = 8): List<String> {
        val offen = liste.filter { !it.erledigt }.map { schluessel(it.titel) }.toSet()
        return (erledigte(liste).map { it.titel } + GRUNDVORRAT)
            .distinctBy { schluessel(it) }
            .filter { schluessel(it) !in offen }
            .take(anzahl)
    }

    // ---------------- Server ↔ App ----------------

    fun artikel(j: JSONObject): Artikel = Artikel(
        id = j.getString("id"),
        titel = j.optString("title"),
        menge = j.optString("amount"),
        abteilung = j.optString("category").ifBlank { abteilungFuer(j.optString("title")).schluessel },
        erledigt = j.optBoolean("done"),
        von = j.optString("created_by").ifBlank { null },
        geaendert = Umwandlung.zeit(j.optString("updated")),
        notiz = j.optString("note"),
    )

    fun felder(a: Artikel): JSONObject = JSONObject()
        .put("title", a.titel.trim().take(120))
        .put("amount", a.menge.trim().take(40))
        .put("category", a.abteilung.take(40))
        .put("done", a.erledigt)
        .put("note", a.notiz.trim().take(MAX_NOTIZ))

    // ---------------- intern ----------------

    private fun gross(t: String) = t.trim().replaceFirstChar { it.uppercase() }

    private fun mengeSchoen(m: String): String {
        val t = m.trim().trimEnd('.')
        // "2l" → "2 l", "3x" bleibt
        val r = Regex("^(\\d+(?:[.,]\\d+)?)\\s*(.*)$").matchEntire(t) ?: return t
        val (zahl, einheit) = r.destructured
        return when {
            einheit.isBlank() -> zahl
            einheit.equals("x", ignoreCase = true) -> "${zahl}x"
            else -> "$zahl ${einheit.lowercase().let { if (it == "stueck" || it == "stück") "Stück" else it }}"
        }
    }

    private fun normal(t: String): String {
        val klein = t.lowercase().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
        return Normalizer.normalize(klein, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").replace(Regex("\\s+"), " ").trim()
    }
}
