package de.gamingdoodz.familienzeit.daten

/**
 * Ein bekanntes Gericht: Name für Ideen, typische Zutaten, Stichwörter zum Erkennen.
 * [vegetarisch], [schnell] (gut in einer halben Stunde), [kinder] (mögen die meisten Kinder),
 * [idee] false = nur zum Erkennen, nicht als Idee (z. B. „Kuchen“, „Grillen“).
 */
data class Rezept(
    val name: String,
    val zutaten: String,
    val woerter: List<String>,
    val vegetarisch: Boolean = false,
    val schnell: Boolean = false,
    val kinder: Boolean = false,
    val idee: Boolean = true,
    /** Passt zum Frühstück (und sonst auch). */
    val fruehstueck: Boolean = false,
    /** Nur zum Frühstück. */
    val nurFruehstueck: Boolean = false,
    /** Aus dem Wikibooks-Kochbuch (CC BY-SA 4.0), nicht aus der eigenen Liste. */
    val kochbuch: Boolean = false,
)

/** Was die Familie beim Essen mag. Gilt für Ideen im Essensplan; nur auf dem Handy, je Familie. */
data class Vorlieben(
    val vegetarisch: Boolean = false,
    val schnell: Boolean = false,
    val kinder: Boolean = false,
    /** Schlüssel aus [Rezepte.MAG_NICHT]. */
    val magNicht: Set<String> = emptySet(),
) {
    val leer: Boolean get() = !vegetarisch && !schnell && !kinder && magNicht.isEmpty()
}

/**
 * Typische Zutaten bekannter Familiengerichte, fest in der App (ohne Internet, ohne KI-Dienst).
 * Wird nur gebraucht, wenn die Familie ein Gericht zum ersten Mal einträgt; danach gelten ihre eigenen Zutaten.
 * Mengen nur, wo sie beim Einkaufen helfen (für etwa 4 Personen). Getestet in EssenTest.
 */
object Rezepte {

    /** Merkmale als Buchstaben: V vegetarisch, S schnell, K Kinder mögen's, B auch Frühstück, F nur Frühstück, X keine Idee. */
    private fun r(name: String, merkmale: String, zutaten: String, vararg woerter: String) = Rezept(
        name, zutaten, woerter.toList(),
        vegetarisch = 'V' in merkmale, schnell = 'S' in merkmale, kinder = 'K' in merkmale, idee = 'X' !in merkmale,
        fruehstueck = 'B' in merkmale || 'F' in merkmale, nurFruehstueck = 'F' in merkmale,
    )

    /** Stichwörter wie [Einkauf.schluessel] (ohne Leerzeichen). */
    val ALLE: List<Rezept> = listOf(
        r("Spaghetti Bolognese", "K", "Spaghetti, 500 g Hackfleisch, Zwiebel, Knoblauch, Passierte Tomaten, Tomatenmark, Parmesan, Olivenöl, Salz, Pfeffer", "bolognese", "spaghettibolo"),
        r("Spaghetti Carbonara", "SK", "Spaghetti, Speck, Eier, Parmesan, Pfeffer, Salz", "carbonara"),
        r("Lasagne", "K", "Lasagneplatten, 500 g Hackfleisch, Passierte Tomaten, Zwiebel, Milch, Butter, Mehl, Geriebener Käse, Salz, Pfeffer", "lasagne"),
        r("Nudeln mit Tomatensoße", "VSK", "Nudeln, Passierte Tomaten, Zwiebel, Knoblauch, Parmesan, Olivenöl, Salz", "tomatensosse", "nudelnmittomate", "spaghettimittomate"),
        r("Nudeln mit Pesto", "VSK", "Nudeln, Pesto, Parmesan", "pesto"),
        r("Nudelauflauf", "K", "Nudeln, Kochschinken, Sahne, Eier, Geriebener Käse, Salz, Pfeffer", "nudelauflauf"),
        r("Käsespätzle", "VK", "Spätzle, Bergkäse, Zwiebeln, Butter, Salz", "kaesespaetzle", "kasspatzen"),
        r("Maultaschen mit Ei", "S", "Maultaschen, Zwiebeln, Eier, Butter", "maultaschen"),
        r("Pizza", "K", "Pizzateig, Passierte Tomaten, Mozzarella, Salami, Oregano", "pizza"),
        r("Flammkuchen", "S", "Flammkuchenteig, Schmand, Speck, Zwiebeln", "flammkuchen"),
        r("Chili con Carne", "", "500 g Hackfleisch, Kidneybohnen, Mais, Passierte Tomaten, Zwiebel, Paprika, Chili, Reis", "chiliconcarne", "chili"),
        r("Gulasch mit Nudeln", "", "1 kg Gulasch, Zwiebeln, Paprikapulver, Tomatenmark, Nudeln, Öl, Salz", "gulasch"),
        r("Rouladen mit Rotkohl", "", "Rinderrouladen, Speck, Gewürzgurken, Senf, Zwiebeln, Rotkohl, Klöße", "rouladen"),
        r("Schnitzel mit Pommes", "K", "Schnitzel, Paniermehl, Eier, Mehl, Pommes, Zitrone, Öl", "schnitzel"),
        r("Frikadellen mit Kartoffeln", "K", "500 g Hackfleisch, Brötchen, Zwiebel, Eier, Senf, Kartoffeln, Salz, Pfeffer", "frikadelle", "bulette", "fleischpflanzerl"),
        r("Hackbraten", "", "1 kg Hackfleisch, Brötchen, Zwiebel, Eier, Senf, Kartoffeln, Soße", "hackbraten"),
        r("Currywurst mit Pommes", "SK", "Bratwurst, Currysoße, Pommes", "currywurst"),
        r("Würstchen mit Kartoffelsalat", "SK", "Würstchen, Kartoffelsalat, Senf", "bratwurst", "wuerstchen", "wiener"),
        r("Kartoffelsalat", "X", "2 kg Kartoffeln, Gewürzgurken, Zwiebel, Mayonnaise, Würstchen, Salz", "kartoffelsalat"),
        r("Kartoffelbrei", "X", "Kartoffeln, Milch, Butter, Salz, Muskat", "kartoffelbrei", "kartoffelpueree", "stampf"),
        r("Bratkartoffeln mit Spiegelei", "S", "Kartoffeln, Zwiebeln, Speck, Eier, Öl, Salz", "bratkartoffel"),
        r("Kartoffelsuppe", "", "Kartoffeln, Suppengrün, Würstchen, Brühe, Sahne, Salz", "kartoffelsuppe"),
        r("Reibekuchen mit Apfelmus", "VK", "Kartoffeln, Zwiebel, Eier, Mehl, Apfelmus, Öl", "reibekuchen", "kartoffelpuffer", "roesti"),
        r("Ofenkartoffeln mit Gemüse", "V", "Kartoffeln, Paprika, Zucchini, Kräuterquark, Olivenöl, Salz", "ofenkartoffel", "ofengemuese"),
        r("Pellkartoffeln mit Quark", "VS", "Kartoffeln, Quark, Schnittlauch, Leinöl, Salz", "pellkartoffel"),
        r("Hähnchen-Curry mit Reis", "S", "Hähnchenbrust, Kokosmilch, Currypaste, Paprika, Zwiebel, Reis", "haehnchencurry", "huehnchencurry", "chickencurry", "curry"),
        r("Hähnchen aus dem Ofen", "K", "Hähnchen, Kartoffeln, Paprika, Öl, Salz, Pfeffer", "haehnchen", "huhn", "haehnchenbrust", "chicken", "haendl"),
        r("Chicken Nuggets mit Pommes", "SK", "Chicken Nuggets, Pommes, Ketchup", "chickennuggets", "nuggets"),
        r("Fischstäbchen mit Kartoffeln und Spinat", "SK", "Fischstäbchen, Kartoffeln, Spinat, Butter", "fischstaebchen"),
        r("Lachs mit Reis und Brokkoli", "S", "Lachs, Reis, Brokkoli, Zitrone, Butter", "lachs"),
        r("Fisch", "X", "Fisch, Kartoffeln, Zitrone, Butter", "fisch"),
        r("Risotto", "V", "Risottoreis, Zwiebel, Brühe, Parmesan, Butter, Weißwein", "risotto"),
        r("Milchreis", "VSK", "Milchreis, 1 l Milch, Zucker, Zimt, Apfelmus", "milchreis"),
        r("Gebratener Reis", "VS", "Reis, Eier, Erbsen, Möhren, Frühlingszwiebeln, Sojasoße", "gebratenerreis", "bratreis"),
        r("Risi-Pisi", "X", "Reis, Erbsen, Butter, Salz", "risipisi"),
        r("Gemüsepfanne mit Reis", "VS", "Paprika, Brokkoli, Möhren, Zucchini, Sojasoße, Reis, Öl", "gemuesepfanne", "wok"),
        r("Tacos", "SK", "Tacoschalen, 500 g Hackfleisch, Salat, Tomaten, Mais, Geriebener Käse, Saure Sahne, Tacogewürz", "tacos", "taco"),
        r("Wraps", "SK", "Tortillas, Hähnchenbrust, Paprika, Salat, Tomaten, Saure Sahne, Geriebener Käse", "wrap", "burrito", "fajita"),
        r("Burger", "K", "Burgerbrötchen, 500 g Hackfleisch, Käsescheiben, Salat, Tomaten, Gurke, Zwiebel, Ketchup", "burger"),
        r("Hotdogs", "SK", "Hotdog-Brötchen, Würstchen, Röstzwiebeln, Gurken, Ketchup, Senf", "hotdog"),
        r("Gyros mit Tzatziki", "S", "Gyros, Fladenbrot, Tzatziki, Tomaten, Gurke, Zwiebel, Salat", "doener", "gyros"),
        r("Raclette", "X", "Raclettekäse, Kartoffeln, Kochschinken, Salami, Gewürzgurken, Silberzwiebeln, Paprika, Champignons, Baguette", "raclette"),
        r("Fondue", "X", "Fondue-Fleisch, Baguette, Brühe, Soßen, Salat", "fondue"),
        r("Grillen", "X", "Grillfleisch, Bratwurst, Baguette, Kartoffelsalat, Ketchup, Senf, Grillkohle", "grillen", "grill", "bbq"),
        r("Tomatensuppe", "VS", "Passierte Tomaten, Zwiebel, Brühe, Sahne, Baguette", "tomatensuppe"),
        r("Kürbissuppe", "V", "Hokkaido-Kürbis, Zwiebel, Kartoffeln, Kokosmilch, Brühe", "kuerbissuppe"),
        r("Linseneintopf", "", "Linsen, Suppengrün, Kartoffeln, Würstchen, Essig, Brühe", "linsensuppe", "linseneintopf", "linsenmitspaetzle"),
        r("Erbseneintopf", "", "Erbsen, Suppengrün, Kartoffeln, Würstchen, Brühe", "erbsensuppe", "erbseneintopf"),
        r("Hühnersuppe mit Nudeln", "K", "Suppenhuhn, Suppengrün, Suppennudeln, Salz", "nudelsuppe", "huehnersuppe", "huehnerbruehe"),
        r("Gulaschsuppe", "", "Gulasch, Zwiebeln, Paprika, Kartoffeln, Tomatenmark, Paprikapulver, Brühe", "gulaschsuppe"),
        r("Gemüsesuppe", "V", "Suppengrün, Kartoffeln, Bohnen, Erbsen, Brühe", "gemuesesuppe", "eintopf"),
        r("Pfannkuchen", "VSKB", "Mehl, 500 ml Milch, Eier, Zucker, Apfelmus, Butter", "pfannkuchen", "pfannekuchen", "eierkuchen", "pancake", "crepe", "palatschinken"),
        r("Kaiserschmarrn", "VSK", "Mehl, Milch, Eier, Zucker, Rosinen, Puderzucker, Apfelmus, Butter", "kaiserschmarrn"),
        r("Waffeln", "VSKB", "Mehl, Milch, Eier, Butter, Zucker, Puderzucker", "waffel"),
        r("Arme Ritter", "VSKB", "Toastbrot, Eier, Milch, Zimt, Zucker, Butter", "armeritter"),
        r("Rührei mit Brot", "VSKB", "Eier, Milch, Brot, Butter, Schnittlauch", "ruehrei", "spiegelei", "omelett"),
        r("Abendbrot", "X", "Brot, Butter, Aufschnitt, Käse, Gurke, Tomaten", "abendbrot", "brotzeit", "vesper"),
        r("Toast Hawaii", "SK", "Toastbrot, Kochschinken, Käsescheiben, Butter", "toast", "sandwich"),
        r("Müsli mit Obst", "VSKF", "Haferflocken, Milch, Obst, Joghurt", "muesli", "porridge", "haferbrei"),
        r("Brötchen-Frühstück", "SKF", "Brötchen, Butter, Marmelade, Käse, Aufschnitt, Eier", "broetchen", "fruehstueck"),
        r("Salat", "X", "Salat, Tomaten, Gurke, Paprika, Dressing", "salat"),
        r("Griechischer Salat", "VS", "Salat, Tomaten, Gurke, Feta, Oliven, Zwiebel, Olivenöl", "griechischersalat", "bauernsalat"),
        r("Quiche", "", "Mürbeteig, Speck, Lauch, Eier, Sahne, Geriebener Käse", "quiche"),
        r("Kartoffelauflauf", "K", "Kartoffeln, Sahne, Geriebener Käse, Brokkoli, Kochschinken", "auflauf", "gratin"),
        r("Gefüllte Paprika", "", "Paprika, 500 g Hackfleisch, Reis, Passierte Tomaten, Zwiebel, Geriebener Käse", "gefuelltepaprika"),
        r("Kohlrouladen", "", "Weißkohl, 500 g Hackfleisch, Zwiebel, Speck, Kartoffeln", "kohlroulade"),
        r("Kassler mit Sauerkraut", "", "Sauerkraut, Kassler, Kartoffeln", "sauerkraut"),
        r("Leberkäse mit Kartoffelsalat", "S", "Leberkäse, Kartoffelsalat, Senf", "leberkaese"),
        r("Weißwurst mit Brezen", "SB", "Weißwürste, Brezen, Süßer Senf", "weisswurst"),
        r("Schupfnudeln mit Sauerkraut", "S", "Schupfnudeln, Sauerkraut, Speck, Zwiebeln", "schupfnudel"),
        r("Gnocchi mit Tomate und Mozzarella", "VS", "Gnocchi, Tomaten, Mozzarella, Basilikum, Olivenöl", "gnocchi"),
        r("Tortellini in Sahnesoße", "SK", "Tortellini, Sahne, Kochschinken, Erbsen, Parmesan", "tortellini"),
        r("Ravioli", "X", "Ravioli, Parmesan", "ravioli"),
        r("Sushi", "", "Sushireis, Noriblätter, Lachs, Gurke, Avocado, Sojasoße, Reisessig", "sushi"),
        r("Spinat mit Ei und Kartoffeln", "VSK", "Spinat, Eier, Kartoffeln, Butter", "spinatmitei", "spinat"),
        r("Kuchen", "X", "Mehl, Zucker, Eier, Butter, Backpulver", "kuchen"),
    )

    /**
     * Zutaten für ein Gericht nach seinem Namen („Spaghetti Bolognese“ → Spaghetti, Hackfleisch …).
     * Das längste passende Stichwort gewinnt („Gulaschsuppe“ vor „Gulasch“). Unbekannt: leer.
     */
    fun zutaten(titel: String): String = erkennen(titel)?.zutaten.orEmpty()

    /**
     * Das bekannte Gericht zu einem Namen: zuerst die eigene Liste (längstes passendes Stichwort), dann das
     * Kochbuch (gleicher Name, sonst der längste Kochbuch-Name, der im Titel steckt). Sonst null.
     */
    fun erkennen(titel: String): Rezept? {
        val k = Einkauf.schluessel(Bildwahl.ohneEmoji(titel))
        if (k.length < 3) return null
        var beste: Pair<String, Rezept>? = null
        for (r in ALLE) {
            for (w in r.woerter) {
                if (k.contains(w) && (beste == null || w.length > beste.first.length)) beste = w to r
            }
        }
        beste?.let { return it.second }
        nachSchluessel[k]?.let { return it }
        return nachSchluessel.entries.filter { it.key.length >= 6 && k.contains(it.key) }.maxByOrNull { it.key.length }?.value
    }

    // ---------------- Kochbuch ----------------

    /** Rezepte aus dem Wikibooks-Kochbuch (resources/rezepte.json, Workflow „Rezepte“). Beim ersten Gebrauch geladen. */
    val kochbuch: List<Rezept> by lazy { kochbuchLesen() }

    private val nachSchluessel: Map<String, Rezept> by lazy { kochbuch.associateBy { Einkauf.schluessel(it.name) } }

    private fun kochbuchLesen(): List<Rezept> = runCatching {
        val text = Rezepte::class.java.getResourceAsStream("/rezepte.json")?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: return emptyList()
        val liste = org.json.JSONObject(text).getJSONArray("rezepte")
        (0 until liste.length()).mapNotNull { i ->
            val o = liste.optJSONObject(i) ?: return@mapNotNull null
            val m = o.optString("m")
            val name = o.optString("n").trim()
            val zutaten = o.optString("z").trim()
            if (name.isBlank() || zutaten.isBlank()) null
            else Rezept(name, zutaten, emptyList(), vegetarisch = 'V' in m, schnell = 'S' in m, idee = 'X' !in m, kochbuch = true)
        }
    }.getOrDefault(emptyList())

    // ---------------- Ideen ----------------

    /** „Mag bei uns keiner“: Name zum Anzeigen → Stichwörter in Zutaten oder Namen. */
    val MAG_NICHT: List<Pair<String, List<String>>> = listOf(
        "Fisch" to listOf("fisch", "lachs", "thunfisch", "forelle", "hering", "kabeljau", "garnele", "krabbe", "shrimp", "muschel", "sardelle", "sushi"),
        "Pilze" to listOf("pilz", "champignon", "pfifferling", "steinpilz"),
        "Schwein" to listOf("schwein", "speck", "schinken", "salami", "kassler", "bacon", "leberkaese", "weisswurst"),
        "Rind" to listOf("rind", "roulade", "gulasch"),
        "Scharfes" to listOf("chili", "curry", "jalapeno", "peperoni", "sambal"),
        "Spinat" to listOf("spinat"),
        "Paprika" to listOf("paprika"),
        "Zwiebeln" to listOf("zwiebel"),
        "Tomaten" to listOf("tomate"),
        "Käse" to listOf("kaese", "mozzarella", "parmesan", "feta", "raclette", "gouda"),
        "Nüsse" to listOf("nuss", "nuesse", "mandel", "erdnuss", "pesto"),
        "Kohl" to listOf("kohl", "sauerkraut"),
    )

    /** Passt das Gericht zu den Vorlieben? */
    fun passt(r: Rezept, v: Vorlieben): Boolean {
        if (v.vegetarisch && !r.vegetarisch) return false
        if (v.schnell && !r.schnell) return false
        if (v.magNicht.isNotEmpty()) {
            val text = Einkauf.schluessel(r.name + " " + r.zutaten)
            if (MAG_NICHT.any { (name, woerter) -> name in v.magNicht && woerter.any { text.contains(it) } }) return false
        }
        return true
    }

    /**
     * Ideen, was man kochen könnte: passend zu Vorlieben und Mahlzeit, nichts, was diese Woche schon geplant
     * oder in den letzten drei Wochen gekocht wurde ([gekocht] = Titel). Mischung aus der eigenen Liste
     * (bekannte Familiengerichte, mit „Kinder mögen's“ nur diese) und dem Kochbuch. [runde] mischt neu („Andere Ideen“).
     */
    fun ideen(v: Vorlieben, fruehstueck: Boolean, gekocht: Collection<String>, tag: Long, runde: Int, anzahl: Int = 6): List<Rezept> {
        val weg = gekocht.map(Einkauf::schluessel).toSet()
        fun frei(r: Rezept) = Einkauf.schluessel(r.name) !in weg && r.woerter.none { w -> weg.any { it.contains(w) } }
        val zufall = kotlin.random.Random(tag * 31 + runde)
        val eigene = ALLE.filter { it.idee && passt(it, v) && frei(it) && (if (fruehstueck) it.fruehstueck else !it.nurFruehstueck) }
            .filter { !v.kinder || it.kinder }
            .shuffled(zufall)
        // Frühstück kennt das Kochbuch nicht sicher: dort nur die eigene Liste
        val buch = if (fruehstueck) emptyList() else kochbuch.filter { it.idee && passt(it, v) && frei(it) }.shuffled(zufall)
        val anteilBuch = when {
            buch.isEmpty() -> 0
            v.kinder -> anzahl / 3
            else -> anzahl / 2
        }
        val aus = eigene.take(anzahl - anteilBuch) + buch.take(anzahl)
        return aus.distinctBy { Einkauf.schluessel(it.name) }.take(anzahl)
    }

    /**
     * Was die meisten zu Hause haben (Gewürze, Öl, Mehl …): in der Auswahl „Was fehlt noch?“
     * zuerst nicht angehakt, damit nur das auf die Liste kommt, was wirklich fehlt.
     */
    private val VORRAT = setOf(
        "salz", "pfeffer", "oel", "olivenoel", "sonnenblumenoel", "rapsoel", "leinoel", "essig", "zucker", "mehl",
        "backpulver", "paprikapulver", "oregano", "zimt", "muskat", "currypulver", "bruehe", "gemuesebruehe", "senf",
        "ketchup", "sojasosse", "tomatenmark", "puderzucker", "gewuerze", "basilikum", "knoblauch", "speisestaerke", "vanillezucker",
    )

    fun istVorrat(titel: String): Boolean = Einkauf.schluessel(titel) in VORRAT
}
