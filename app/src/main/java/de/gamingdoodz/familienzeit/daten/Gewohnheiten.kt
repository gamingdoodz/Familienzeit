package de.gamingdoodz.familienzeit.daten

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Ein Einkauf aus der Vergangenheit: was wurde wann abgehakt. Bleibt nur auf dem Handy. */
data class Kauf(val id: String, val titel: String, val menge: String, val abteilung: String, val tag: LocalDate)

/**
 * Was die App über die Einkäufe der Familie weiß: frühere Käufe und selbst gewählte Abteilungen
 * (z. B. „Hafer-Drink“ gehört bei uns zu Getränke). Nur auf dem Handy, nichts geht an einen Dienst.
 */
data class Gedaechtnis(
    val kaeufe: List<Kauf> = emptyList(),
    /** Schlüssel des Titels → Abteilung, wie die Familie sie gewählt hat. */
    val abteilungen: Map<String, String> = emptyMap(),
    /**
     * Zutaten, die die Familie für ein geplantes Gericht als „hab ich“ abgewählt hat: „Gericht-id|Schlüssel“ → Tag des
     * Gerichts. Die kommen nicht mehr als „Für den Essensplan“-Vorschlag. Verfällt nach dem Tag.
     */
    val vorhanden: Map<String, LocalDate> = emptyMap(),
) {
    companion object { val LEER = Gedaechtnis() }
}

/** Ein Vorschlag zum Eintragen. [grund] erklärt kurz, warum er kommt („jede Woche“, „für Lasagne“). */
data class Vorschlag(val titel: String, val menge: String = "", val grund: String = "") {
    /** Text für [Einkauf.eingabe]: Menge vorne, damit sie mitkommt. */
    val eingabe: String get() = if (menge.isBlank()) titel else "$menge $titel"
}

/** Alle Vorschläge für die Liste auf einmal. */
data class Einkaufsvorschlaege(
    /** Wird bald wieder gebraucht (nach dem üblichen Rhythmus der Familie). */
    val faellig: List<Vorschlag> = emptyList(),
    /** Zutaten aus dem Essensplan der nächsten Tage, die noch fehlen. */
    val essen: List<Vorschlag> = emptyList(),
    /** Oft oder zuletzt gekauft, sonst Grundvorrat. */
    val oft: List<Vorschlag> = emptyList(),
) {
    val leer: Boolean get() = faellig.isEmpty() && essen.isEmpty() && oft.isEmpty()
}

/**
 * Die Einkaufsliste lernt aus den Gewohnheiten der Familie, ganz ohne Server oder KI-Dienst:
 * - merkt sich jeden Einkauf (auch die der anderen, sobald sie abgehakt ankommen),
 * - schlägt vor, was nach dem üblichen Rhythmus wieder fällig ist („Milch, jede Woche“),
 * - ergänzt beim Tippen aus eigenen Käufen und gängigen Sachen,
 * - holt fehlende Zutaten aus dem Essensplan,
 * - merkt sich Abteilungen, die jemand von Hand geändert hat.
 * Getestet in GewohnheitenTest.
 */
object Gewohnheiten {
    /** So viele Käufe bleiben gespeichert (etwa ein Jahr einer Familie). */
    const val MAX_KAEUFE = 1500
    const val MAX_TAGE = 400L

    // ---------------- merken ----------------

    /** Einen eigenen Haken festhalten (sofort, noch bevor der Server die Zeit kennt). */
    fun gekauft(g: Gedaechtnis, a: Artikel, heute: LocalDate): Gedaechtnis {
        if (g.kaeufe.any { it.id == a.id && it.tag == heute }) return g
        return g.copy(kaeufe = kuerzen(g.kaeufe + Kauf(a.id, a.titel.trim(), a.menge.trim(), a.abteilung, heute), heute))
    }

    /** Haken wieder weg: ein Versehen von heute wird vergessen. */
    fun nichtGekauft(g: Gedaechtnis, id: String, heute: LocalDate): Gedaechtnis {
        val neu = g.kaeufe.filterNot { it.id == id && it.tag == heute }
        return if (neu.size == g.kaeufe.size) g else g.copy(kaeufe = neu)
    }

    /**
     * Stand der gemeinsamen Liste übernehmen: Abgehaktes von anderen Handys wird zum Kauf,
     * heute wieder Aufgemachtes vergessen, von Hand gewählte Abteilungen gemerkt.
     */
    fun merken(g: Gedaechtnis, liste: List<Artikel>, heute: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Gedaechtnis {
        val kaeufe = g.kaeufe.toMutableList()
        val abteilungen = g.abteilungen.toMutableMap()
        var geaendert = false
        for (a in liste) {
            val k = Einkauf.schluessel(a.titel)
            if (k.isBlank()) continue
            // Abteilung von Hand anders gewählt als geraten: merken. Zurück auf die geratene: vergessen.
            val geraten = Einkauf.abteilungFuer(a.titel).schluessel
            if (a.abteilung != geraten && abteilungen[k] != a.abteilung) {
                abteilungen[k] = a.abteilung; geaendert = true
            } else if (a.abteilung == geraten && abteilungen.containsKey(k) && a.abteilung != abteilungen[k]) {
                abteilungen.remove(k); geaendert = true
            }
            if (a.erledigt) {
                val tag = a.geaendert?.atZone(zone)?.toLocalDate() ?: continue
                if (tag.isAfter(heute) || tag.isBefore(heute.minusDays(MAX_TAGE))) continue
                // Dieselbe Sache kurz vorher schon gemerkt (eigener Haken, Änderung danach): nicht doppelt
                if (kaeufe.any { it.id == a.id && it.tag > tag.minusDays(2) }) continue
                kaeufe += Kauf(a.id, a.titel.trim(), a.menge.trim(), a.abteilung, tag)
                geaendert = true
            } else if (kaeufe.removeAll { it.id == a.id && it.tag == heute }) {
                geaendert = true
            }
        }
        if (!geaendert && g.kaeufe.none { it.tag.isBefore(heute.minusDays(MAX_TAGE)) }) return g
        return Gedaechtnis(kuerzen(kaeufe, heute), abteilungen, g.vorhanden)
    }

    /**
     * Auswahl „Was fehlt noch?“ merken: abgewählte Zutaten gelten für diese Gerichte als vorhanden,
     * angehakte nicht mehr. Abgelaufene (Gericht vorbei) fallen weg.
     */
    fun vorhandenMerken(g: Gedaechtnis, auswahl: List<ZutatWahl>, gerichte: List<Gericht>, heute: LocalDate): Gedaechtnis {
        val tage = gerichte.associate { it.id to it.tag }
        val neu = g.vorhanden.filterValues { !it.isBefore(heute) }.toMutableMap()
        for (z in auswahl) for (id in z.gerichte) {
            val schluessel = "$id|${z.schluessel}"
            if (z.fehlt || z.schonDrauf) neu.remove(schluessel) else tage[id]?.let { neu[schluessel] = it }
        }
        return if (neu == g.vorhanden) g else g.copy(vorhanden = neu)
    }

    /** Abteilung für einen neuen Eintrag: wie die Familie sie gewählt hat, sonst geraten. */
    fun abteilung(g: Gedaechtnis, titel: String): String =
        g.abteilungen[Einkauf.schluessel(titel)] ?: Einkauf.abteilungFuer(titel).schluessel

    // ---------------- vorschlagen ----------------

    /** Alle Vorschläge für die Liste, ohne Doppelte zwischen den Gruppen und ohne was schon offen drauf steht. */
    fun vorschlaege(
        g: Gedaechtnis,
        liste: List<Artikel>,
        heute: LocalDate,
        gerichte: List<Gericht> = emptyList(),
        anzahl: Int = 6,
    ): Einkaufsvorschlaege {
        val faellig = faellig(g, liste, heute, anzahl)
        val fKeys = faellig.map { Einkauf.schluessel(it.titel) }.toSet()
        val essen = ausEssensplan(gerichte, g, liste, heute, anzahl + 2 + fKeys.size).filter { Einkauf.schluessel(it.titel) !in fKeys }.take(anzahl + 2)
        val schon = (faellig + essen).map { Einkauf.schluessel(it.titel) }.toSet()
        val oft = oft(g, liste, heute, anzahl + schon.size).filter { Einkauf.schluessel(it.titel) !in schon }.take(anzahl)
        return Einkaufsvorschlaege(faellig, essen, oft)
    }

    /**
     * Wieder fällig: mindestens dreimal an verschiedenen Tagen gekauft, und seit dem letzten Kauf ist
     * fast so viel Zeit vergangen wie sonst zwischen zwei Käufen. Am dringendsten zuerst.
     */
    fun faellig(g: Gedaechtnis, liste: List<Artikel>, heute: LocalDate, anzahl: Int = 6): List<Vorschlag> {
        val offen = offeneSchluessel(liste)
        return g.kaeufe.groupBy { Einkauf.schluessel(it.titel) }
            .filterKeys { it.isNotBlank() && it !in offen }
            .mapNotNull { (_, l) ->
                val tage = l.map { it.tag }.distinct().sorted()
                if (tage.size < 3) return@mapNotNull null
                val rhythmus = median(tage.zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b).toInt() }).coerceAtLeast(2)
                if (rhythmus > 62) return@mapNotNull null
                val seit = ChronoUnit.DAYS.between(tage.last(), heute).toInt()
                // noch zu früh, oder die Gewohnheit ist eingeschlafen
                if (seit < (rhythmus * 0.85).roundToInt().coerceAtLeast(1)) return@mapNotNull null
                if (seit > rhythmus * 4 && seit > 28) return@mapNotNull null
                val letzte = l.maxBy { it.tag }
                Triple(Vorschlag(letzte.titel, ueblicheMenge(l), rhythmusText(rhythmus)), seit.toDouble() / rhythmus, l.size)
            }
            .sortedWith(compareByDescending<Triple<Vorschlag, Double, Int>> { it.second }.thenByDescending { it.third })
            .take(anzahl)
            .map { it.first }
    }

    /**
     * Oft gekauft (letzte 4 Monate, mindestens zweimal), dann zuletzt Abgehaktes, dann Grundvorrat.
     * So ist die Leiste auch am ersten Tag nicht leer.
     */
    fun oft(g: Gedaechtnis, liste: List<Artikel>, heute: LocalDate, anzahl: Int = 6): List<Vorschlag> {
        val offen = offeneSchluessel(liste)
        val ab = heute.minusDays(120)
        val haeufig = g.kaeufe.filter { !it.tag.isBefore(ab) }
            .groupBy { Einkauf.schluessel(it.titel) }
            .filterValues { l -> l.map { it.tag }.distinct().size >= 2 }
            .map { (_, l) -> l.maxBy { it.tag } to l.size }
            .sortedWith(compareByDescending<Pair<Kauf, Int>> { it.second }.thenByDescending { it.first.tag })
            .map { (k, _) -> Vorschlag(k.titel, "") }
        val zuletzt = Einkauf.erledigte(liste).map { Vorschlag(it.titel.trim()) } +
            g.kaeufe.sortedByDescending { it.tag }.map { Vorschlag(it.titel) }
        val grund = Einkauf.GRUNDVORRAT.map { Vorschlag(it) }
        return (haeufig + zuletzt + grund)
            .filter { Einkauf.schluessel(it.titel).let { k -> k.isNotBlank() && k !in offen } }
            .distinctBy { Einkauf.schluessel(it.titel) }
            .take(anzahl)
    }

    /**
     * Zutaten der Gerichte von heute bis in 6 Tagen, die weder offen auf der Liste stehen
     * noch in den letzten 3 Tagen gekauft wurden. [Vorschlag.grund] nennt das Gericht.
     */
    fun ausEssensplan(gerichte: List<Gericht>, g: Gedaechtnis, liste: List<Artikel>, heute: LocalDate, anzahl: Int = 8): List<Vorschlag> {
        val offen = offeneSchluessel(liste)
        val frischGekauft = g.kaeufe.filter { !it.tag.isBefore(heute.minusDays(3)) }.map { Einkauf.schluessel(it.titel) }.toSet() +
            liste.filter { it.erledigt }.map { Einkauf.schluessel(it.titel) }
        return gerichte.filter { !it.tag.isBefore(heute) && it.tag.isBefore(heute.plusDays(7)) && it.zutaten.isNotBlank() }
            .sortedWith(compareBy({ it.tag }, { it.mahlzeit.ordinal }))
            .flatMap { gericht ->
                Einkauf.eingabe(gericht.zutaten)
                    .filter { (titel, _) -> "${gericht.id}|${Einkauf.schluessel(titel)}" !in g.vorhanden }
                    .map { (titel, menge) -> Vorschlag(titel, menge, "für " + Essen.titelOhneBild(gericht).trim()) }
            }
            .filter { Einkauf.schluessel(it.titel).let { k -> k.isNotBlank() && k !in offen && k !in frischGekauft } }
            .distinctBy { Einkauf.schluessel(it.titel) }
            .take(anzahl)
    }

    /**
     * Ergänzen beim Tippen: passt zum letzten Teil der Eingabe (nach dem letzten Komma, ohne Menge).
     * Eigene Käufe zuerst (häufige vorne), dann gängige Sachen. Wortanfang vor Wortteil.
     */
    fun ergaenzen(g: Gedaechtnis, liste: List<Artikel>, text: String, anzahl: Int = 4): List<Vorschlag> {
        val teil = letzterTeil(text)
        if (teil.isBlank()) return emptyList()
        val (titel, _) = Einkauf.zerlegen(teil)
        val suche = Einkauf.schluessel(titel)
        if (suche.isEmpty()) return emptyList()
        val offen = offeneSchluessel(liste)
        val eigene = g.kaeufe.groupBy { Einkauf.schluessel(it.titel) }
            .map { (_, l) -> Vorschlag(l.maxBy { it.tag }.titel, ueblicheMenge(l)) to l.size }
            .sortedByDescending { it.second }
            .map { it.first }
        val gaengig = (Einkauf.erledigte(liste).map { Vorschlag(it.titel.trim()) } + ALLTAG.map { Vorschlag(it) })
        val alle = (eigene + gaengig).distinctBy { Einkauf.schluessel(it.titel) }
            .filter { Einkauf.schluessel(it.titel).let { k -> k.isNotBlank() && k !in offen } }
        fun woerter(t: String) = t.split(' ', '-').map { Einkauf.schluessel(it) }
        val vorne = alle.filter { Einkauf.schluessel(it.titel).startsWith(suche) }
        val wortanfang = alle.filter { v -> v !in vorne && woerter(v.titel).any { it.startsWith(suche) } }
        val drin = if (suche.length >= 3) alle.filter { v -> v !in vorne && v !in wortanfang && Einkauf.schluessel(v.titel).contains(suche) } else emptyList()
        // Genau das Getippte ohne Mehrwert (keine Menge) braucht keinen Vorschlag
        return (vorne + wortanfang + drin)
            .filterNot { Einkauf.schluessel(it.titel) == suche && it.menge.isBlank() && it.titel.trim() == titel.trim() }
            .take(anzahl)
    }

    /** Eingabe mit dem gewählten Vorschlag statt des letzten Teils. Getippte Menge gewinnt. */
    fun mitVorschlag(text: String, v: Vorschlag): String {
        val i = text.indexOfLast { it == ',' || it == ';' || it == '\n' }
        val vorne = if (i >= 0) text.substring(0, i + 1) + " " else ""
        val getippt = Einkauf.zerlegen(letzterTeil(text)).second
        val menge = getippt.ifBlank { v.menge }
        return (vorne + if (menge.isBlank()) v.titel else "$menge ${v.titel}").trim()
    }

    /** „jede Woche“, „alle 3 Tage“, „alle 2 Wochen“, „etwa jeden Monat“. */
    fun rhythmusText(tage: Int): String = when {
        tage <= 1 -> "jeden Tag"
        tage in 6..8 -> "jede Woche"
        tage < 10 -> "alle $tage Tage"
        tage < 26 -> "alle ${(tage / 7.0).roundToInt()} Wochen"
        tage <= 35 -> "etwa jeden Monat"
        else -> "alle ${(tage / 30.0).roundToInt()} Monate"
    }

    // ---------------- speichern ----------------

    fun alsJson(g: Gedaechtnis): String = JSONObject()
        .put("k", JSONArray().apply { g.kaeufe.forEach { put(JSONArray().put(it.id).put(it.titel).put(it.menge).put(it.abteilung).put(it.tag.toString())) } })
        .put("a", JSONObject().apply { g.abteilungen.forEach { (k, v) -> put(k, v) } })
        .put("v", JSONObject().apply { g.vorhanden.forEach { (k, v) -> put(k, v.toString()) } })
        .toString()

    fun ausJson(text: String?): Gedaechtnis {
        if (text.isNullOrBlank()) return Gedaechtnis.LEER
        return runCatching {
            val j = JSONObject(text)
            val k = j.optJSONArray("k") ?: JSONArray()
            val kaeufe = (0 until k.length()).mapNotNull { i ->
                val e = k.optJSONArray(i) ?: return@mapNotNull null
                runCatching { Kauf(e.getString(0), e.getString(1), e.optString(2), e.optString(3), LocalDate.parse(e.getString(4))) }.getOrNull()
            }
            val a = j.optJSONObject("a")
            val abteilungen = a?.keys()?.asSequence()?.associateWith { a.optString(it) }?.filterValues { it.isNotBlank() }.orEmpty()
            val v = j.optJSONObject("v")
            val vorhanden = v?.keys()?.asSequence()?.mapNotNull { k -> runCatching { k to LocalDate.parse(v.getString(k)) }.getOrNull() }?.toMap().orEmpty()
            Gedaechtnis(kaeufe, abteilungen, vorhanden)
        }.getOrDefault(Gedaechtnis.LEER)
    }

    // ---------------- intern ----------------

    private fun kuerzen(l: List<Kauf>, heute: LocalDate): List<Kauf> =
        l.filter { !it.tag.isBefore(heute.minusDays(MAX_TAGE)) }.sortedBy { it.tag }.takeLast(MAX_KAEUFE)

    private fun offeneSchluessel(liste: List<Artikel>) = liste.filter { !it.erledigt }.map { Einkauf.schluessel(it.titel) }.toSet()

    private fun letzterTeil(text: String): String = text.substringAfterLast(',').substringAfterLast(';').substringAfterLast('\n').trim()

    /** Menge, die zuletzt zweimal hintereinander genommen wurde (sonst keine). */
    private fun ueblicheMenge(l: List<Kauf>): String {
        val s = l.sortedByDescending { it.tag }
        val m = s.firstOrNull()?.menge.orEmpty()
        return if (m.isNotBlank() && s.getOrNull(1)?.menge == m) m else ""
    }

    private fun median(l: List<Int>): Int {
        val s = l.sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else ((s[s.size / 2 - 1] + s[s.size / 2]) / 2.0).roundToInt()
    }

    /** Gängige Sachen fürs Ergänzen beim Tippen, schön geschrieben. */
    val ALLTAG = listOf(
        "Äpfel", "Ananas", "Avocado", "Bananen", "Birnen", "Blumenkohl", "Brokkoli", "Champignons", "Clementinen", "Erdbeeren",
        "Frühlingszwiebeln", "Gurke", "Heidelbeeren", "Himbeeren", "Ingwer", "Karotten", "Kartoffeln", "Kiwis", "Knoblauch",
        "Kohlrabi", "Lauch", "Mais", "Mandarinen", "Mango", "Melone", "Möhren", "Nektarinen", "Orangen", "Paprika", "Petersilie",
        "Pilze", "Radieschen", "Rucola", "Salat", "Schnittlauch", "Spinat", "Süßkartoffeln", "Tomaten", "Trauben", "Zitronen",
        "Zucchini", "Zwiebeln", "Baguette", "Brot", "Brötchen", "Brezeln", "Croissants", "Knäckebrot", "Toast", "Vollkornbrot",
        "Wraps", "Aufschnitt", "Butter", "Buttermilch", "Eier", "Feta", "Frischkäse", "Gouda", "H-Milch", "Joghurt", "Käse",
        "Kefir", "Margarine", "Milch", "Mozzarella", "Parmesan", "Pudding", "Quark", "Reibekäse", "Sahne", "Salami", "Schinken",
        "Schmand", "Skyr", "Tofu", "Vollmilch", "Wurst", "Bratwurst", "Hackfleisch", "Hähnchenbrust", "Lachs", "Putenbrust",
        "Schnitzel", "Speck", "Thunfisch", "Würstchen", "Backpulver", "Brühe", "Couscous", "Essig", "Haferflocken", "Honig",
        "Kaffee", "Kakao", "Ketchup", "Linsen", "Marmelade", "Mayonnaise", "Mehl", "Müsli", "Nudeln", "Nutella", "Olivenöl",
        "Öl", "Passierte Tomaten", "Pesto", "Pfeffer", "Reis", "Salz", "Senf", "Spaghetti", "Tee", "Tomatenmark", "Zucker",
        "Fischstäbchen", "Pizza", "Pommes", "Rahmspinat", "Speiseeis", "TK-Gemüse", "Chips", "Gummibärchen", "Kekse",
        "Salzstangen", "Schokolade", "Apfelsaft", "Apfelschorle", "Bier", "Cola", "Eistee", "Hafermilch", "Mineralwasser",
        "Orangensaft", "Saft", "Sprudel", "Wasser", "Wein", "Babybrei", "Feuchttücher", "Quetschies", "Windeln", "Deo",
        "Duschgel", "Klopapier", "Pflaster", "Rasierer", "Seife", "Shampoo", "Sonnencreme", "Taschentücher", "Zahnbürste",
        "Zahnpasta", "Alufolie", "Backpapier", "Batterien", "Frischhaltefolie", "Gefrierbeutel", "Küchenrolle", "Müllbeutel",
        "Schwämme", "Servietten", "Spülmaschinentabs", "Spülmittel", "Waschmittel", "Weichspüler",
    )
}
