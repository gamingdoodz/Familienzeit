package de.gamingdoodz.familienzeit.daten

/**
 * Typische Zutaten bekannter Familiengerichte, fest in der App (ohne Internet, ohne KI-Dienst).
 * Wird nur gebraucht, wenn die Familie ein Gericht zum ersten Mal einträgt; danach gelten ihre eigenen Zutaten.
 * Mengen nur, wo sie beim Einkaufen helfen (für etwa 4 Personen). Getestet in EssenTest.
 */
object Rezepte {

    /** Stichwörter (wie [Einkauf.schluessel], ohne Leerzeichen) → Zutaten als Text für die Einkaufsliste. */
    private val GERICHTE: List<Pair<List<String>, String>> = listOf(
        listOf("bolognese", "spaghettibolo") to "Spaghetti, 500 g Hackfleisch, Zwiebel, Knoblauch, Passierte Tomaten, Tomatenmark, Parmesan, Olivenöl, Salz, Pfeffer",
        listOf("carbonara") to "Spaghetti, Speck, Eier, Parmesan, Pfeffer, Salz",
        listOf("lasagne") to "Lasagneplatten, 500 g Hackfleisch, Passierte Tomaten, Zwiebel, Milch, Butter, Mehl, Geriebener Käse, Salz, Pfeffer",
        listOf("tomatensosse", "nudelnmittomate", "spaghettimittomate") to "Nudeln, Passierte Tomaten, Zwiebel, Knoblauch, Parmesan, Olivenöl, Salz",
        listOf("pesto") to "Nudeln, Pesto, Parmesan",
        listOf("nudelauflauf") to "Nudeln, Kochschinken, Sahne, Eier, Geriebener Käse, Salz, Pfeffer",
        listOf("kaesespaetzle", "kasspatzen") to "Spätzle, Bergkäse, Zwiebeln, Butter, Salz",
        listOf("maultaschen") to "Maultaschen, Zwiebeln, Eier, Butter",
        listOf("pizza") to "Pizzateig, Passierte Tomaten, Mozzarella, Salami, Oregano",
        listOf("flammkuchen") to "Flammkuchenteig, Schmand, Speck, Zwiebeln",
        listOf("chiliconcarne", "chili") to "500 g Hackfleisch, Kidneybohnen, Mais, Passierte Tomaten, Zwiebel, Paprika, Chili, Reis",
        listOf("gulasch") to "1 kg Gulasch, Zwiebeln, Paprikapulver, Tomatenmark, Nudeln, Öl, Salz",
        listOf("rouladen") to "Rinderrouladen, Speck, Gewürzgurken, Senf, Zwiebeln, Rotkohl, Klöße",
        listOf("schnitzel") to "Schnitzel, Paniermehl, Eier, Mehl, Pommes, Zitrone, Öl",
        listOf("frikadelle", "bulette", "fleischpflanzerl") to "500 g Hackfleisch, Brötchen, Zwiebel, Eier, Senf, Kartoffeln, Salz, Pfeffer",
        listOf("hackbraten") to "1 kg Hackfleisch, Brötchen, Zwiebel, Eier, Senf, Kartoffeln, Soße",
        listOf("currywurst") to "Bratwurst, Currysoße, Pommes",
        listOf("bratwurst", "wuerstchen", "wiener") to "Würstchen, Kartoffelsalat, Senf",
        listOf("kartoffelsalat") to "2 kg Kartoffeln, Gewürzgurken, Zwiebel, Mayonnaise, Würstchen, Salz",
        listOf("kartoffelbrei", "kartoffelpueree", "stampf") to "Kartoffeln, Milch, Butter, Salz, Muskat",
        listOf("bratkartoffel") to "Kartoffeln, Zwiebeln, Speck, Eier, Öl, Salz",
        listOf("kartoffelsuppe") to "Kartoffeln, Suppengrün, Würstchen, Brühe, Sahne, Salz",
        listOf("reibekuchen", "kartoffelpuffer", "roesti") to "Kartoffeln, Zwiebel, Eier, Mehl, Apfelmus, Öl",
        listOf("ofenkartoffel", "ofengemuese") to "Kartoffeln, Paprika, Zucchini, Kräuterquark, Olivenöl, Salz",
        listOf("pellkartoffel") to "Kartoffeln, Quark, Schnittlauch, Leinöl, Salz",
        listOf("haehnchencurry", "huehnchencurry", "chickencurry", "curry") to "Hähnchenbrust, Kokosmilch, Currypaste, Paprika, Zwiebel, Reis",
        listOf("haehnchen", "huhn", "haehnchenbrust", "chicken", "haendl") to "Hähnchen, Kartoffeln, Paprika, Öl, Salz, Pfeffer",
        listOf("chickennuggets", "nuggets") to "Chicken Nuggets, Pommes, Ketchup",
        listOf("fischstaebchen") to "Fischstäbchen, Kartoffeln, Spinat, Butter",
        listOf("lachs") to "Lachs, Reis, Brokkoli, Zitrone, Butter",
        listOf("fisch") to "Fisch, Kartoffeln, Zitrone, Butter",
        listOf("risotto") to "Risottoreis, Zwiebel, Brühe, Parmesan, Butter, Weißwein",
        listOf("milchreis") to "Milchreis, 1 l Milch, Zucker, Zimt, Apfelmus",
        listOf("gebratenerreis", "bratreis") to "Reis, Eier, Erbsen, Möhren, Frühlingszwiebeln, Sojasoße",
        listOf("risipisi") to "Reis, Erbsen, Butter, Salz",
        listOf("gemuesepfanne", "wok") to "Paprika, Brokkoli, Möhren, Zucchini, Sojasoße, Reis, Öl",
        listOf("tacos", "taco") to "Tacoschalen, 500 g Hackfleisch, Salat, Tomaten, Mais, Geriebener Käse, Saure Sahne, Tacogewürz",
        listOf("wrap", "burrito", "fajita") to "Tortillas, Hähnchenbrust, Paprika, Salat, Tomaten, Saure Sahne, Geriebener Käse",
        listOf("burger") to "Burgerbrötchen, 500 g Hackfleisch, Käsescheiben, Salat, Tomaten, Gurke, Zwiebel, Ketchup",
        listOf("hotdog") to "Hotdog-Brötchen, Würstchen, Röstzwiebeln, Gurken, Ketchup, Senf",
        listOf("doener", "gyros") to "Gyros, Fladenbrot, Tzatziki, Tomaten, Gurke, Zwiebel, Salat",
        listOf("raclette") to "Raclettekäse, Kartoffeln, Kochschinken, Salami, Gewürzgurken, Silberzwiebeln, Paprika, Champignons, Baguette",
        listOf("fondue") to "Fondue-Fleisch, Baguette, Brühe, Soßen, Salat",
        listOf("grillen", "grill", "bbq") to "Grillfleisch, Bratwurst, Baguette, Kartoffelsalat, Ketchup, Senf, Grillkohle",
        listOf("tomatensuppe") to "Passierte Tomaten, Zwiebel, Brühe, Sahne, Baguette",
        listOf("kuerbissuppe") to "Hokkaido-Kürbis, Zwiebel, Kartoffeln, Kokosmilch, Brühe",
        listOf("linsensuppe", "linseneintopf", "linsenmitspaetzle") to "Linsen, Suppengrün, Kartoffeln, Würstchen, Essig, Brühe",
        listOf("erbsensuppe", "erbseneintopf") to "Erbsen, Suppengrün, Kartoffeln, Würstchen, Brühe",
        listOf("nudelsuppe", "huehnersuppe", "huehnerbruehe") to "Suppenhuhn, Suppengrün, Suppennudeln, Salz",
        listOf("gulaschsuppe") to "Gulasch, Zwiebeln, Paprika, Kartoffeln, Tomatenmark, Paprikapulver, Brühe",
        listOf("gemuesesuppe", "eintopf") to "Suppengrün, Kartoffeln, Bohnen, Erbsen, Brühe",
        listOf("pfannkuchen", "pfannekuchen", "eierkuchen", "pancake", "crepe", "palatschinken") to "Mehl, 500 ml Milch, Eier, Zucker, Apfelmus, Butter",
        listOf("kaiserschmarrn") to "Mehl, Milch, Eier, Zucker, Rosinen, Puderzucker, Apfelmus, Butter",
        listOf("waffel") to "Mehl, Milch, Eier, Butter, Zucker, Puderzucker",
        listOf("armeritter") to "Toastbrot, Eier, Milch, Zimt, Zucker, Butter",
        listOf("ruehrei", "spiegelei", "omelett") to "Eier, Milch, Brot, Butter, Schnittlauch",
        listOf("abendbrot", "brotzeit", "vesper") to "Brot, Butter, Aufschnitt, Käse, Gurke, Tomaten",
        listOf("toast", "sandwich") to "Toastbrot, Kochschinken, Käsescheiben, Butter",
        listOf("muesli", "porridge", "haferbrei") to "Haferflocken, Milch, Obst, Joghurt",
        listOf("broetchen", "fruehstueck") to "Brötchen, Butter, Marmelade, Käse, Aufschnitt, Eier",
        listOf("salat") to "Salat, Tomaten, Gurke, Paprika, Dressing",
        listOf("griechischersalat", "bauernsalat") to "Salat, Tomaten, Gurke, Feta, Oliven, Zwiebel, Olivenöl",
        listOf("quiche") to "Mürbeteig, Speck, Lauch, Eier, Sahne, Geriebener Käse",
        listOf("auflauf", "gratin") to "Kartoffeln, Sahne, Geriebener Käse, Brokkoli, Kochschinken",
        listOf("gefuelltepaprika") to "Paprika, 500 g Hackfleisch, Reis, Passierte Tomaten, Zwiebel, Geriebener Käse",
        listOf("kohlroulade") to "Weißkohl, 500 g Hackfleisch, Zwiebel, Speck, Kartoffeln",
        listOf("sauerkraut") to "Sauerkraut, Kassler, Kartoffeln",
        listOf("leberkaese") to "Leberkäse, Kartoffelsalat, Senf",
        listOf("weisswurst") to "Weißwürste, Brezen, Süßer Senf",
        listOf("schupfnudel") to "Schupfnudeln, Sauerkraut, Speck, Zwiebeln",
        listOf("gnocchi") to "Gnocchi, Tomaten, Mozzarella, Basilikum, Olivenöl",
        listOf("tortellini") to "Tortellini, Sahne, Kochschinken, Erbsen, Parmesan",
        listOf("ravioli") to "Ravioli, Parmesan",
        listOf("sushi") to "Sushireis, Noriblätter, Lachs, Gurke, Avocado, Sojasoße, Reisessig",
        listOf("spinatmitei", "spinat") to "Spinat, Eier, Kartoffeln, Butter",
        listOf("kuchen") to "Mehl, Zucker, Eier, Butter, Backpulver",
    )

    /**
     * Zutaten für ein Gericht nach seinem Namen („Spaghetti Bolognese“ → Spaghetti, Hackfleisch …).
     * Das längste passende Stichwort gewinnt („Gulaschsuppe“ vor „Gulasch“). Unbekannt: leer.
     */
    fun zutaten(titel: String): String {
        val k = Einkauf.schluessel(Bildwahl.ohneEmoji(titel))
        if (k.length < 3) return ""
        var beste: Pair<String, String>? = null
        for ((woerter, zutaten) in GERICHTE) {
            for (w in woerter) {
                if (k.contains(w) && (beste == null || w.length > beste.first.length)) beste = w to zutaten
            }
        }
        return beste?.second.orEmpty()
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
