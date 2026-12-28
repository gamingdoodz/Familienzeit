package de.gamingdoodz.familienzeit.ui.gruss

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Feiertage
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.theme.Nunito
import de.gamingdoodz.familienzeit.ui.theme.Pacifico
import java.io.Serializable
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Was auf der Einladung steht: worum es geht, wann und wo. */
data class Einladung(
    val titel: String,
    val tag: LocalDate,
    /** Letzter Tag, wenn es mehrere sind. */
    val bis: LocalDate? = null,
    val von: LocalTime? = null,
    val ende: LocalTime? = null,
    val ort: String = "",
) : Serializable {
    val mehrtaegig: Boolean get() = bis != null && bis.isAfter(tag)

    /** „15 bis 18 Uhr“, „ab 15:30 Uhr“ oder null ohne Uhrzeit. */
    val uhrzeit: String? get() = when {
        von == null -> null
        ende == null || ende == von || mehrtaegig -> "ab ${kurz(von)} Uhr"
        else -> "${kurz(von)} bis ${kurz(ende)} Uhr"
    }

    val tage: String get() = when {
        !mehrtaegig -> LANG.format(tag)
        tag.month == bis!!.month && tag.year == bis.year -> "${tag.dayOfMonth}. bis ${LANG_OHNE.format(bis)}"
        else -> "${LANG_OHNE.format(tag)} bis ${LANG_OHNE.format(bis)}"
    }

    /** Steht als Text neben dem Bild, damit sich Tag und Adresse antippen und kopieren lassen. */
    fun alsText(): String = listOfNotNull(
        titel.trim().ifEmpty { null },
        listOfNotNull(tage, uhrzeit).joinToString(", "),
        ort.trim().ifEmpty { null },
    ).joinToString("\n")

    /** Alter aus „Leas 6. Geburtstag“ oder „Lea wird 6“, für Torte und Konfetti. */
    val alter: Int? get() = ALTER.find(titel)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toIntOrNull()?.takeIf { it in 1..120 }

    companion object {
        private val LANG = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)
        private val LANG_OHNE = DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN)
        private val ALTER = Regex("""(\d{1,3})\.\s*Geburtstag|\bwird\s+(\d{1,3})\b""", RegexOption.IGNORE_CASE)
        internal fun kurz(z: LocalTime): String = if (z.minute == 0) "${z.hour}" else "%d:%02d".format(z.hour, z.minute)
    }
}

/** Einladungskarte öffnen: aus einem Termin oder aus der Auswahl unter „Karten“ (dann ohne [ausTermin]). */
data class EinladungsAuftrag(val art: Einladungsart, val einladung: Einladung, val ausTermin: Boolean) : Serializable

object Einladungskarte {
    /** Gesetzt, wenn die Karte geöffnet werden soll; die App zeigt sie und setzt zurück. */
    var auftrag by mutableStateOf<EinladungsAuftrag?>(null)

    /** Einladung zu diesem Termin (dem angetippten Vorkommen). Notiz und Personen kommen nicht auf die Karte. */
    fun oeffnen(termin: Termin) {
        auftrag = EinladungsAuftrag(Einladungsart.zu(termin), aus(termin), ausTermin = true)
    }

    fun aus(t: Termin): Einladung {
        val ohneZeit = t.ganztaegig || t.istGeburtstag
        return Einladung(
            titel = titel(t),
            tag = t.beginn,
            bis = t.ende.takeIf { it.isAfter(t.beginn) },
            von = t.von.takeUnless { ohneZeit },
            ende = t.bis.takeUnless { ohneZeit },
            ort = t.ort.orEmpty(),
        )
    }

    /** Beim Geburtstag „Leas 6. Geburtstag“ statt nur des Namens. */
    private fun titel(t: Termin): String {
        if (!t.istGeburtstag) return t.titel.trim()
        val name = (t.geburtstagName ?: t.titel.substringBeforeLast(" wird ")).trim()
        if (name.isEmpty()) return t.titel.trim()
        val wessen = if (name.last().lowercaseChar() in "sxzß") "$name’" else name + "s"
        return if (t.alter != null) "$wessen ${t.alter}. Geburtstag" else "$wessen Geburtstag"
    }

    /** Einladung ohne Termin: nächster Samstag, Uhrzeit nach Anlass. */
    fun leer(art: Einladungsart, heute: LocalDate): Einladung {
        val samstag = generateSequence(heute.plusDays(1)) { it.plusDays(1) }.first { it.dayOfWeek.value == 6 }
        val fest = art.fest?.naechster(heute, Feiertage::ostern)?.takeIf { it.isAfter(heute) && ChronoUnit.DAYS.between(heute, it) <= 42 }
        return Einladung(art.vorschlag, fest ?: samstag, von = art.ab)
    }
}

/** Wozu eingeladen wird: passende Designs und Textvorschläge. [grund] gibt Farben und Linienbild von „Gold“ und „Schlicht“. */
enum class Einladungsart(
    val titel: String,
    val vorschlag: String,
    val designs: List<Design>,
    val texte: List<String>,
    val grund: Anlass,
    val ab: LocalTime,
    private val woerter: String,
    /** Fest im Jahr: rückt nach vorn, wenn es bald ist, sonst ans Ende. */
    val fest: Anlass? = null,
) {
    KINDERGEBURTSTAG(
        "Kindergeburtstag", "Ich werde 6!",
        listOf(Design.SCHATZ, Design.EINHORN, Design.FUSSBALL, Design.SCHLOSS, Design.MEER, Design.FEUERWEHR, Design.DINO, Design.RAKETE, Design.GIRLANDE, Design.BALLONS),
        listOf(
            "Wir feiern und du bist dabei! Ich freue mich auf dich.",
            "Es gibt Kuchen, Spiele und ganz viel Spaß. Kommst du?",
            "Bring gute Laune mit, um den Rest kümmern wir uns.",
            "Ohne dich ist es nur halb so lustig!",
        ),
        Anlass.GEBURTSTAG, LocalTime.of(15, 0), "kindergeburtstag|kinderparty|kinderfest",
    ),
    GEBURTSTAG(
        "Geburtstag", "Ich feiere Geburtstag",
        listOf(Design.LICHTER, Design.KONFETTI, Design.DISCO, Design.TORTE, Design.FORMEN, Design.KREIDE, Design.KATER, Design.BLUMEN, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Das möchte ich mit euch feiern. Ich freue mich auf euch!",
            "Kommt vorbei, stoßt mit mir an und bringt gute Laune mit.",
            "Geschenke sind kein Muss, ihr schon!",
            "Für Essen und Getränke ist gesorgt.",
        ),
        Anlass.GEBURTSTAG, LocalTime.of(18, 0), "geburtstag|\\bwird \\d",
    ),
    GRILLEN(
        "Grillen und Garten", "Wir grillen!",
        listOf(Design.GRILL, Design.LICHTER, Design.KREIDE, Design.FLAMINGO, Design.SONNE, Design.ZELT, Design.FORMEN, Design.SCHLICHT),
        listOf(
            "Der Grill ist heiß, die Getränke sind kalt. Kommt vorbei!",
            "Wir kümmern uns um das Fleisch und freuen uns über Salate.",
            "Bei Regen rücken wir drinnen zusammen.",
        ),
        Anlass.EINFACH_SO, LocalTime.of(17, 0), "grill|garten(fest|party)|sommerfest|straßenfest|nachbarschaftsfest",
    ),
    ESSEN(
        "Essen", "Kommt zum Essen",
        listOf(Design.GEDECK, Design.KREIDE, Design.LICHTER, Design.BLAETTER, Design.FORMEN, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Wir kochen, ihr bringt Hunger mit.",
            "Ein schöner Abend mit gutem Essen und lieben Menschen.",
            "Gebt kurz Bescheid, wenn ihr etwas nicht esst.",
        ),
        Anlass.NEUJAHR, LocalTime.of(19, 0), "abendessen|mittagessen|\\bessen\\b|brunch|frühstück|raclette|fondue|kochabend|pizza",
    ),
    KAFFEE(
        "Kaffee und Kuchen", "Kaffee und Kuchen",
        listOf(Design.KUCHEN, Design.TEE, Design.BLUMEN, Design.STRAUSS, Design.BLAETTER, Design.SCHLICHT),
        listOf(
            "Der Kuchen steht bereit. Wir freuen uns auf euch!",
            "Endlich wieder Zeit zum Reden. Kommt ihr?",
            "Einfach gemütlich zusammensitzen, mehr braucht es nicht.",
        ),
        Anlass.BESSERUNG, LocalTime.of(15, 0), "kaffee|kuchen",
    ),
    PARTY(
        "Party", "Wir feiern!",
        listOf(Design.DISCO, Design.TICKET, Design.KONFETTI, Design.SEKT, Design.LICHTER, Design.KATER, Design.FORMEN, Design.GOLD),
        listOf(
            "Musik, gutes Essen und die besten Leute. Seid dabei!",
            "Bequeme Schuhe an, es wird getanzt.",
            "Bringt gute Laune mit, der Rest ist da.",
        ),
        Anlass.NEUJAHR, LocalTime.of(19, 0), "party|\\bfeier|\\bfete\\b|polterabend|\\bfest\\b|abschied|jubiläum",
    ),
    EINWEIHUNG(
        "Einweihung", "Wir weihen ein!",
        listOf(Design.HAUS, Design.LICHTER, Design.SEKT, Design.KREIDE, Design.FORMEN, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Die Kisten sind (fast) ausgepackt. Kommt und schaut euch um!",
            "Neues Zuhause, alte Freunde. Wir freuen uns auf euch.",
            "Brot und Salz haben wir, bringt einfach euch selbst mit.",
        ),
        Anlass.NEUJAHR, LocalTime.of(16, 0), "einweih|einzug|housewarming|richtfest",
    ),
    HOCHZEIT(
        "Hochzeit", "Wir heiraten",
        listOf(Design.BLAETTER, Design.RINGE, Design.VOEGEL, Design.HERZEN, Design.LICHTER, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Diesen Tag möchten wir mit euch feiern.",
            "Wir trauen uns! Seid dabei, wenn wir Ja sagen.",
            "Mit euch an unserer Seite wird es perfekt.",
        ),
        Anlass.HOCHZEIT, LocalTime.of(14, 0), "hochzeit|trauung|heirat|standesamt|verlobung",
    ),
    TAUFE(
        "Taufe", "Einladung zur Taufe",
        listOf(Design.TAUBE, Design.WIEGE, Design.REGENBOGEN, Design.BLAETTER, Design.WAL, Design.BLUMEN, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Wir freuen uns, diesen besonderen Tag mit euch zu feiern.",
            "Schön, wenn ihr uns an diesem Tag begleitet.",
            "Danach feiern wir gemeinsam bei gutem Essen weiter.",
        ),
        Anlass.BABY, LocalTime.of(11, 0), "taufe|babyparty|babyshower",
    ),
    KOMMUNION(
        "Kommunion, Konfirmation", "Ich lade euch ein",
        listOf(Design.TAUBE, Design.BLAETTER, Design.REGENBOGEN, Design.BLUMEN, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Ein großer Tag für mich. Ich freue mich, wenn ihr dabei seid.",
            "Nach dem Gottesdienst feiern wir gemeinsam weiter.",
            "Mit euch wird dieser Tag besonders schön.",
        ),
        Anlass.DANKE, LocalTime.of(10, 0), "kommunion|konfirmation|firmung|jugendweihe",
    ),
    EINSCHULUNG(
        "Einschulung", "Ich komme in die Schule!",
        listOf(Design.SCHULTUETE, Design.DINO, Design.EULE, Design.RAKETE, Design.KREIDE, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Feiert mit mir meinen ersten Schultag!",
            "Schultüte, Kuchen und ihr. Dann ist der Tag perfekt.",
            "Nach der Feier in der Schule geht es bei uns weiter.",
        ),
        Anlass.EINSCHULUNG, LocalTime.of(10, 0), "einschulung|schulanfang|schultüte",
    ),
    SPIELE(
        "Spieleabend", "Spieleabend",
        listOf(Design.SPIELE, Design.KREIDE, Design.FORMEN, Design.LICHTER, Design.SCHLICHT),
        listOf(
            "Snacks stehen bereit, die Würfel auch. Wer gewinnt?",
            "Bringt gern euer Lieblingsspiel mit.",
            "Ein Abend ohne Bildschirm, dafür mit euch.",
        ),
        Anlass.GLUECK, LocalTime.of(19, 0), "spieleabend|spielenachmittag",
    ),
    FILM(
        "Filmabend", "Filmabend",
        listOf(Design.KINO, Design.TICKET, Design.LICHTER, Design.STERNE, Design.FORMEN),
        listOf(
            "Film ab! Popcorn gibt es bei uns.",
            "Macht es euch gemütlich, wir kümmern uns um die Snacks.",
            "Welcher Film läuft, entscheiden wir zusammen.",
        ),
        Anlass.EINFACH_SO, LocalTime.of(19, 0), "filmabend|kinoabend|\\bkino\\b|\\bfilm\\b",
    ),
    AUSFLUG(
        "Ausflug und Zelten", "Wir machen einen Ausflug",
        listOf(Design.ZELT, Design.BERGE, Design.STRAND, Design.BALLONFAHRT, Design.SONNE, Design.SCHLICHT),
        listOf(
            "Rucksack packen, wir ziehen los. Kommst du mit?",
            "Wetterfeste Kleidung und gute Laune genügen.",
            "Draußen ist es am schönsten, vor allem zusammen.",
        ),
        Anlass.URLAUB, LocalTime.of(10, 0), "ausflug|zelten|camping|wandern|wanderung|radtour|lagerfeuer|picknick|übernachtung",
    ),
    VEREIN(
        "Sport und Verein", "Kommt zum Spiel",
        listOf(Design.FUSSBALL, Design.TICKET, Design.FORMEN, Design.KREIDE, Design.SCHLICHT),
        listOf(
            "Kommt vorbei und feuert uns an!",
            "Wir freuen uns über alle, die dabei sind.",
            "Für Getränke und Kuchen ist gesorgt.",
        ),
        Anlass.GLUECK, LocalTime.of(14, 0), "turnier|fußball|heimspiel|\\bspiel\\b|vereins|mannschaft|training",
    ),
    ALLGEMEIN(
        "Etwas anderes", "Kommt vorbei",
        listOf(Design.FORMEN, Design.GIRLANDE, Design.KREIDE, Design.TICKET, Design.BLAETTER, Design.SONNE, Design.LICHTER, Design.BLUMEN, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Wir freuen uns auf euch!",
            "Schön, wenn ihr dabei seid.",
            "Gebt kurz Bescheid, ob ihr kommt.",
        ),
        Anlass.EINFACH_SO, LocalTime.of(15, 0), "",
    ),
    WEIHNACHTSFEIER(
        "Advent und Weihnachten", "Weihnachtsfeier",
        listOf(Design.KUGELN, Design.PLAETZCHEN, Design.WINTERDORF, Design.KERZEN, Design.RENTIER, Design.PINGUINE, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Bei Plätzchen und Kerzenlicht machen wir es uns gemütlich.",
            "Lasst uns zusammen feiern und das Jahr ausklingen.",
            "Mit Punsch, Musik und lieben Menschen.",
        ),
        Anlass.WEIHNACHTEN, LocalTime.of(17, 0), "weihnacht|advent|nikolaus|plätzchen|heiligabend|punsch", Anlass.WEIHNACHTEN,
    ),
    SILVESTER(
        "Silvester", "Silvesterparty",
        listOf(Design.FEUERWERK, Design.SEKT, Design.UHR, Design.KATER, Design.SCHWEIN, Design.GOLD, Design.SCHLICHT),
        listOf(
            "Lasst uns gemeinsam ins neue Jahr feiern!",
            "Um Mitternacht stoßen wir an. Seid dabei!",
            "Raclette, Musik und ein guter Rutsch.",
        ),
        Anlass.NEUJAHR, LocalTime.of(19, 0), "silvester|neujahr", Anlass.NEUJAHR,
    ),
    OSTERN(
        "Ostern", "Ostern bei uns",
        listOf(Design.OSTEREIER, Design.OSTERHASE, Design.KUEKEN, Design.HUHN, Design.SCHLICHT),
        listOf(
            "Erst Eier suchen, dann gemütlich frühstücken. Kommt ihr?",
            "Der Hase hat bei uns schon alles versteckt.",
        ),
        Anlass.OSTERN, LocalTime.of(10, 0), "\\boster", Anlass.OSTERN,
    ),
    HALLOWEEN(
        "Halloween", "Halloweenparty",
        listOf(Design.KUERBIS, Design.GESPENSTER, Design.MONDKATZE, Design.GOLD),
        listOf(
            "Traust du dich? Komm verkleidet!",
            "Es wird gruselig, lustig und ziemlich süß.",
        ),
        Anlass.HALLOWEEN, LocalTime.of(17, 0), "halloween|kürbis|grusel", Anlass.HALLOWEEN,
    ),
    ;

    private val muster: Regex? = woerter.ifEmpty { null }?.let { Regex(it, RegexOption.IGNORE_CASE) }

    companion object {
        /** Reihenfolge beim Erkennen: das Genaue vor dem Allgemeinen (Weihnachtsfeier vor Feier, Kindergeburtstag vor Kuchen). */
        private val ERKENNEN = listOf(
            KINDERGEBURTSTAG, HOCHZEIT, TAUFE, KOMMUNION, EINSCHULUNG, WEIHNACHTSFEIER, SILVESTER, HALLOWEEN, OSTERN,
            GEBURTSTAG, EINWEIHUNG, GRILLEN, SPIELE, FILM, AUSFLUG, KAFFEE, ESSEN, PARTY, VEREIN,
        )

        /** Anlass aus dem Titel, bis 12 Jahre wird aus dem Geburtstag ein Kindergeburtstag. */
        fun zu(titel: String, alter: Int? = null): Einladungsart {
            val art = ERKENNEN.firstOrNull { it.muster!!.containsMatchIn(titel) } ?: if (alter != null) GEBURTSTAG else ALLGEMEIN
            return if (art == GEBURTSTAG && alter != null && alter <= 12) KINDERGEBURTSTAG else art
        }

        fun zu(t: Termin): Einladungsart {
            val e = Einladungskarte.aus(t)
            return zu(e.titel, t.alter ?: e.alter)
        }

        /** Feste der nächsten sechs Wochen zuerst, die übrigen Feste ans Ende. */
        fun sortiert(heute: LocalDate): List<Einladungsart> {
            val tage = entries.associateWith { a -> a.fest?.naechster(heute, Feiertage::ostern)?.let { ChronoUnit.DAYS.between(heute, it) } }
            val (bald, spaeter) = entries.filter { tage[it] != null }.sortedBy { tage[it] }.partition { tage[it]!! in 0..42 }
            return bald + entries.filter { tage[it] == null } + spaeter
        }
    }
}

/** Die Karte zur Einladung. „Gold“, „Schlicht“ und die Fotokarten richten sich nach dem Grund-Anlass. */
fun einladungsKarte(art: Einladungsart, e: Einladung, design: Design, text: String, von: String, foto: Kartenfoto? = null) =
    Karte(design, "", text, von, alter = e.alter, anlass = art.grund, foto = foto, einladung = e)

private val WOCHENTAG = DateTimeFormatter.ofPattern("EEEE", Locale.GERMAN)
private val MONAT = DateTimeFormatter.ofPattern("MMMM", Locale.GERMAN)

/** Ein Stück der Karte: Höhe samt Abstand und wie es gezeichnet wird. */
private class Block(val hoehe: Float, val malen: DrawScope.(Float) -> Unit)

/**
 * Titel in Schreibschrift, darunter Text, der Tag groß zwischen zwei Linien, Uhrzeit, Ort und Absender.
 * Passt es nicht, wird alles gemeinsam kleiner; zuletzt weicht der Text, nie Tag, Uhrzeit oder Ort.
 */
internal fun DrawScope.einladungsTexte(e: Einladung, k: Karte, messer: TextMeasurer, feld: Feld) {
    val f = feld.farben
    val hoehe = feld.unten - feld.oben
    var s = 1.12f
    var bloecke = bloecke(e, k, messer, feld, s, mitText = true)
    while (bloecke.sumOf { it.hoehe.toDouble() } > hoehe && s > 0.72f) {
        s -= 0.04f
        bloecke = bloecke(e, k, messer, feld, s, mitText = true)
    }
    if (bloecke.sumOf { it.hoehe.toDouble() } > hoehe) {
        s = 0.96f
        bloecke = bloecke(e, k, messer, feld, s, mitText = false)
        while (bloecke.sumOf { it.hoehe.toDouble() } > hoehe && s > 0.6f) {
            s -= 0.04f
            bloecke = bloecke(e, k, messer, feld, s, mitText = false)
        }
    }
    val rest = (hoehe - bloecke.sumOf { it.hoehe.toDouble() }.toFloat()).coerceAtLeast(0f)
    // Übrigen Platz zur Hälfte zwischen die Teile geben, sonst klebt alles in der Mitte
    val luft = if (bloecke.size > 1) (rest * 0.5f / (bloecke.size - 1)).coerceAtMost(9f) else 0f
    var y = feld.oben + (rest - luft * (bloecke.size - 1)) / 2f
    bloecke.forEach {
        it.malen(this, y)
        y += it.hoehe + luft
    }
}

private fun bloecke(e: Einladung, k: Karte, messer: TextMeasurer, feld: Feld, s: Float, mitText: Boolean): List<Block> = buildList {
    val f = feld.farben
    val breite = feld.breite - 26f
    fun mitte(t: TextLayoutResult, abstand: Float) = Block(t.size.height + abstand) { y -> drawText(t, topLeft = Offset((W - t.size.width) / 2f, y)) }

    if (!e.titel.contains("einladung", ignoreCase = true) && !e.titel.contains("lade", ignoreCase = true)) {
        add(mitte(messer.zeile("EINLADUNG", 13f * s, FontWeight.ExtraBold, f.ueberschrift, 300f, abstand = 0.26f), 0f))
    }
    add(titelBlock(e.titel.trim().ifEmpty { "Kommt vorbei" }, messer, feld, s))
    if (mitText && k.text.isNotBlank()) {
        add(mitte(messer.ausgewogen(k.text, 15.5f * s, f.text, breite, zeilen = 5, hoehe = 20f * s), 7f * s))
    }
    add(if (e.mehrtaegig) mehrereTage(e, messer, f, s) else einTag(e, messer, f, s))
    e.uhrzeit?.let { add(mitte(messer.zeile(it, 20f * s, FontWeight.ExtraBold, f.name, 340f), 0f)) }
    if (e.ort.isNotBlank()) add(mitte(messer.ort(e.ort.trim(), 15.5f * s, f.text, breite, 19.5f * s), 4f * s))
    if (k.von.isNotBlank()) add(mitte(messer.zeile(k.von.trim(), 16f * s, FontWeight.ExtraBold, f.von, 320f), 0f))
}

/** Mehrere Zeilen etwa gleich lang, damit unten kein einzelnes Wort steht: so schmal, wie es ohne weitere Zeile geht. */
private fun TextMeasurer.ausgewogen(text: String, groesse: Float, farbe: Color, breite: Float, zeilen: Int, hoehe: Float): TextLayoutResult {
    fun bei(b: Float) = zeile(text, groesse, FontWeight.Bold, farbe, b, zeilen = zeilen, hoehe = hoehe)
    var bestes = bei(breite)
    if (bestes.lineCount == 1 || bestes.hasVisualOverflow) return bestes
    var b = breite - 12f
    while (b > breite * 0.5f) {
        val t = bei(b)
        if (t.lineCount > bestes.lineCount || t.hasVisualOverflow) break
        bestes = t
        b -= 12f
    }
    return bestes
}

/** Ort und Adresse: passt es nicht auf eine Zeile, wird am Komma getrennt („Zur Linde, Marktplatz 12“ bleibt zusammen). */
private fun TextMeasurer.ort(ort: String, groesse: Float, farbe: Color, breite: Float, hoehe: Float): TextLayoutResult {
    val teile = ort.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    if (teile.size > 1 && zeile(ort, groesse, FontWeight.Bold, farbe, breite, zeilen = 2, hoehe = hoehe).lineCount > 1) {
        val schnitt = (1 until teile.size).minBy { maxOf(teile.take(it).sumOf { w -> w.length }, teile.drop(it).sumOf { w -> w.length }) }
        val t = zeile(teile.take(schnitt).joinToString(", ") + "\n" + teile.drop(schnitt).joinToString(", "), groesse, FontWeight.Bold, farbe, breite, zeilen = 2, hoehe = hoehe)
        if (!t.hasVisualOverflow) return t
    }
    return ausgewogen(ort, groesse, farbe, breite, zeilen = 2, hoehe = hoehe)
}

/** Titel auf einer Zeile so groß wie möglich, lange auf zwei. */
private fun titelBlock(titel: String, messer: TextMeasurer, feld: Feld, s: Float): Block {
    fun zeile(text: String, g: Float) = messer.measure(
        AnnotatedString(text), style = TextStyle(fontFamily = Pacifico, fontSize = g.sp, color = feld.farben.name), softWrap = false, maxLines = 1,
        overflow = TextOverflow.Ellipsis, constraints = Constraints(maxWidth = feld.breite.toInt() + 10), density = EINS,
    )
    fun passt(text: String, g: Float) = messer.measure(
        AnnotatedString(text), style = TextStyle(fontFamily = Pacifico, fontSize = g.sp), softWrap = false, maxLines = 1, density = EINS,
    ).size.width <= feld.breite
    val worte = titel.split(Regex("\\s+"))
    var g = 46f * s
    while (g > 31f * s && !passt(titel, g)) g -= 1.5f
    var zeilen = listOf(titel)
    if (!passt(titel, g) && worte.size > 1) {
        // Dort trennen, wo beide Zeilen möglichst gleich lang werden
        val schnitt = (1 until worte.size).minBy { maxOf(worte.take(it).sumOf { w -> w.length + 1 }, worte.drop(it).sumOf { w -> w.length + 1 }) }
        zeilen = listOf(worte.take(schnitt).joinToString(" "), worte.drop(schnitt).joinToString(" "))
        g = 37f * s
    }
    while (g > 16f && !zeilen.all { passt(it, g) }) g -= 1f
    val gemessen = zeilen.map { zeile(it, g) }
    val schritt = g * if (zeilen.first().any { it in "gjpqyß" }) 1.28f else 1.16f
    return Block(g * 1.42f + schritt * (zeilen.size - 1)) { y ->
        gemessen.forEachIndexed { i, z -> drawText(z, topLeft = Offset((W - z.size.width) / 2f, y + g * 1.0f + i * schritt - z.firstBaseline)) }
    }
}

/** SAMSTAG | 14 | MAI, die äußeren Teile zwischen feinen Linien. */
private fun einTag(e: Einladung, messer: TextMeasurer, f: Farben, s: Float): Block {
    val zahl = messer.measure(
        AnnotatedString("${e.tag.dayOfMonth}"),
        style = TextStyle(fontFamily = Nunito, fontSize = (50f * s).sp, fontWeight = FontWeight.ExtraBold, color = f.name, letterSpacing = (-0.02).em, textAlign = TextAlign.Center),
        softWrap = false, density = EINS,
    )
    // „DONNERSTAG“ und „SEPTEMBER“ sind lang: beide Seiten gleich groß, so dass das längere Wort passt
    val woerter = listOf(WOCHENTAG.format(e.tag), MONAT.format(e.tag)).map { it.uppercase(Locale.GERMAN) }
    var g = 14.5f * s
    while (g > 8f && woerter.any { messer.zeile(it, g, FontWeight.ExtraBold, f.ueberschrift, 116f, abstand = 0.06f).hasVisualOverflow }) g -= 0.5f
    fun seite(text: String) = messer.zeile(text, g, FontWeight.ExtraBold, f.ueberschrift, 122f, abstand = 0.06f)
    val links = seite(woerter[0])
    val rechts = seite(woerter[1])
    return Block(54f * s) { y ->
        val mitte = y + 25f * s
        drawText(zahl, topLeft = Offset(200f - zahl.size.width / 2f, mitte - zahl.size.height / 2f))
        val halb = 15f * s
        for ((x, z) in listOf(98f to links, 302f to rechts)) {
            drawText(z, topLeft = Offset(x - z.size.width / 2f, mitte - z.size.height / 2f))
            for (dy in listOf(-halb, halb)) drawLine(f.ueberschrift.copy(alpha = 0.55f), Offset(x - 58f, mitte + dy), Offset(x + 58f, mitte + dy), 1.5f, StrokeCap.Round)
        }
    }
}

private fun mehrereTage(e: Einladung, messer: TextMeasurer, f: Farben, s: Float): Block {
    val z = messer.zeile(e.tage, 24f * s, FontWeight.ExtraBold, f.name, 344f)
    return Block(z.size.height + 16f * s) { y ->
        drawText(z, topLeft = Offset((W - z.size.width) / 2f, y + 6f * s))
        for (dy in listOf(2f, z.size.height + 10f * s)) drawLine(f.ueberschrift.copy(alpha = 0.55f), Offset(110f, y + dy), Offset(290f, y + dy), 1.5f, StrokeCap.Round)
    }
}
