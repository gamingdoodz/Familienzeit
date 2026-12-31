package de.gamingdoodz.familienzeit.einstellungen

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Entwurf
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.FreieZeit
import de.gamingdoodz.familienzeit.daten.Woche
import de.gamingdoodz.familienzeit.ui.gestalten.FertigeAnsicht
import de.gamingdoodz.familienzeit.ui.gestalten.Gestaltung
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.heute.Startseite
import de.gamingdoodz.familienzeit.ui.hilfe.Seitentipp
import de.gamingdoodz.familienzeit.ui.kalender.Ansicht
import de.gamingdoodz.familienzeit.ui.theme.Design
import de.gamingdoodz.familienzeit.ui.theme.Jahreszeit
import java.time.DayOfWeek
import java.time.LocalDate

enum class Darstellung(val titel: String) {
    SYSTEM("Wie Handy"),
    HELL("Hell"),
    DUNKEL("Dunkel"),
}

/** Teile der App, die man einzeln ausschalten kann. Ausgeschaltet verschwinden sie, die Einträge bleiben. */
enum class Funktion(val schluessel: String) {
    EINKAUF("einkauf"),
    AUFGABEN("aufgaben"),
    ESSEN("essen"),
    INFOS("infos"),
}

/** Schriftgröße in der App, zusätzlich zur Schriftgröße des Handys. */
enum class Schriftgroesse(val titel: String, val faktor: Float) {
    KLEIN("Klein", 0.88f),
    NORMAL("Normal", 1f),
    GROSS("Groß", 1.15f),
    SEHR_GROSS("Sehr groß", 1.3f),
}

/** Einstellungen, die nur auf diesem Handy gelten. */
class Einstellungen(context: Context) {
    private val speicher = context.getSharedPreferences("einstellungen", Context.MODE_PRIVATE)

    var darstellung by mutableStateOf(
        Darstellung.entries.firstOrNull { it.name == speicher.getString(DARSTELLUNG, null) }
            ?: Darstellung.SYSTEM,
    )
        private set

    var hintergrundFarben by mutableStateOf(speicher.getBoolean(HINTERGRUND_FARBEN, false))
        private set

    /** Mehr Kontrast: leise Texte und Ränder dunkler (hell) bzw. heller (dunkel). Kommt auch vom Handy (Android 14+). */
    var mehrKontrast by mutableStateOf(speicher.getBoolean(MEHR_KONTRAST, false))
        private set

    fun setzeMehrKontrast(wert: Boolean) {
        mehrKontrast = wert
        speicher.edit().putBoolean(MEHR_KONTRAST, wert).apply()
    }

    /** Selbst gewähltes Design; gilt, solange [mitJahreszeit] aus ist. */
    private var eigenesDesign by mutableStateOf(Design.aus(speicher.getString(DESIGN, null)))

    /** Das Design wechselt von selbst mit der Jahreszeit. */
    var mitJahreszeit by mutableStateOf(speicher.getBoolean(MIT_JAHRESZEIT, false))
        private set

    /** Geburtstage der angezeigten Familie; null, solange der Kalender noch nicht geladen ist. */
    private var feiernde: List<Person>? = null

    /**
     * Welche Jahreszeit oder welches Fest gerade ist. Neu geprüft, wenn die App nach vorn kommt und solange sie offen
     * ist ([jahreszeitPruefen]).
     */
    var jahreszeit by mutableStateOf(jahreszeitAm(LocalDate.now()))
        private set

    fun jahreszeitPruefen(heute: LocalDate = LocalDate.now()) { jahreszeit = jahreszeitAm(heute) }

    /**
     * Personen der Familie, sobald sie geladen sind oder sich ändern. Gemerkt wird nur der Tag des nächsten Geburtstags,
     * damit am Tag selbst schon der erste Bildschirm (und das Widget) richtig aussieht.
     */
    fun merkeGeburtstage(personen: List<Person>, heute: LocalDate = LocalDate.now()) {
        feiernde = personen
        val naechster = personen.mapNotNull { it.naechsterGeburtstag(heute) }.minOrNull()?.toString()
        if (naechster != speicher.getString(NAECHSTER_GEBURTSTAG, null)) speicher.edit().putString(NAECHSTER_GEBURTSTAG, naechster).apply()
        jahreszeitPruefen(heute)
    }

    private fun jahreszeitAm(tag: LocalDate): Jahreszeit = Jahreszeit.am(
        tag,
        geburtstag = feiernde?.any { it.naechsterGeburtstag(tag) == tag } ?: (speicher.getString(NAECHSTER_GEBURTSTAG, null) == tag.toString()),
    )

    /** Design der App (Farben, Schrift, Formen), das gerade gilt. */
    val design: Design get() = if (mitJahreszeit) jahreszeit.design else eigenesDesign

    /** Von Hand gewählt: ab jetzt wieder fest, nicht mehr mit der Jahreszeit. */
    fun setzeDesign(wert: Design) {
        eigenesDesign = wert
        mitJahreszeit = false
        speicher.edit().putString(DESIGN, wert.name).putBoolean(MIT_JAHRESZEIT, false).apply()
    }

    /** Aus: wieder das Design, das vorher gewählt war. */
    fun setzeMitJahreszeit(wert: Boolean) {
        jahreszeitPruefen()
        mitJahreszeit = wert
        speicher.edit().putBoolean(MIT_JAHRESZEIT, wert).apply()
    }

    /** Animationen in der App (Wechseln, Abhaken, Aufspringen, Hintergrund). Aus: alles sofort, nichts bewegt sich von selbst. */
    var animationen by mutableStateOf(speicher.getBoolean(ANIMATIONEN, true))
        private set

    fun setzeAnimationen(wert: Boolean) {
        animationen = wert
        speicher.edit().putBoolean(ANIMATIONEN, wert).apply()
    }

    private var hintergrundBewegung by mutableStateOf(
        if (speicher.contains(HINTERGRUND_BEWEGUNG)) speicher.getBoolean(HINTERGRUND_BEWEGUNG, false) else null,
    )

    /**
     * Schnee, Blüten, Ballons oder Fledermäuse ziehen leise hinter den Karten vorbei. Geht mit jedem Design. Ohne eigene Wahl
     * nur bei den Jahreszeiten-Designs an, damit sich für niemanden ungefragt etwas ändert.
     */
    val bewegterHintergrund: Boolean get() = hintergrundBewegung ?: (design.jahreszeit != null)

    fun setzeBewegterHintergrund(wert: Boolean) {
        hintergrundBewegung = wert
        speicher.edit().putBoolean(HINTERGRUND_BEWEGUNG, wert).apply()
    }

    /** Schrift in der App größer oder kleiner als im Rest des Handys. */
    var schrift by mutableStateOf(
        Schriftgroesse.entries.firstOrNull { it.name == speicher.getString(SCHRIFT, null) } ?: Schriftgroesse.NORMAL,
    )
        private set

    fun setzeSchrift(wert: Schriftgroesse) { schrift = wert; speicher.edit().putString(SCHRIFT, wert.name).apply() }

    // ---------------- Kalender ----------------

    /** Erster Tag der Woche: Montag (Standard) oder Sonntag. */
    var wochenstart by mutableStateOf(
        if (speicher.getString(WOCHENSTART, null) == DayOfWeek.SUNDAY.name) DayOfWeek.SUNDAY else DayOfWeek.MONDAY,
    )
        private set

    fun setzeWochenstart(wert: DayOfWeek) {
        wochenstart = wert
        Woche.start = wert
        speicher.edit().putString(WOCHENSTART, wert.name).apply()
    }

    /** Ansicht beim Öffnen (Name aus ui.kalender.Ansicht, z. B. "WOCHE"). */
    var startAnsicht by mutableStateOf(speicher.getString(START_ANSICHT, "WOCHE") ?: "WOCHE")
        private set

    fun setzeStartAnsicht(name: String) { startAnsicht = name; speicher.edit().putString(START_ANSICHT, name).apply() }

    /** Erinnerung für neue Termine mit Uhrzeit, Minuten vorher. -1 = keine. */
    var erinnerungUhrzeit by mutableStateOf(speicher.getInt(ERINNERUNG_UHRZEIT, Entwurf.ERINNERUNG_UHRZEIT))
        private set

    /** Erinnerung für neue ganztägige Termine (0 = am Tag 9 Uhr, 1440 = Vortag 9 Uhr). -1 = keine. */
    var erinnerungGanztags by mutableStateOf(speicher.getInt(ERINNERUNG_GANZTAGS, Entwurf.ERINNERUNG_GANZTAGS))
        private set

    fun setzeErinnerungUhrzeit(minuten: Int) {
        erinnerungUhrzeit = minuten
        speicher.edit().putInt(ERINNERUNG_UHRZEIT, minuten).apply()
        vorschlaegeUebernehmen()
    }

    fun setzeErinnerungGanztags(minuten: Int) {
        erinnerungGanztags = minuten
        speicher.edit().putInt(ERINNERUNG_GANZTAGS, minuten).apply()
        vorschlaegeUebernehmen()
    }

    private fun vorschlaegeUebernehmen() {
        Entwurf.vorschlagUhrzeit = if (erinnerungUhrzeit < 0) emptyList() else listOf(erinnerungUhrzeit)
        Entwurf.vorschlagGanztags = if (erinnerungGanztags < 0) emptyList() else listOf(erinnerungGanztags)
    }

    init {
        Woche.start = wochenstart
        vorschlaegeUebernehmen()
    }

    // ---------------- Funktionen ----------------

    /** Ausgeschaltete Funktionen (neu ist alles an). */
    var aus by mutableStateOf(
        speicher.getStringSet(FUNKTIONEN_AUS, emptySet()).orEmpty().mapNotNull { s -> Funktion.entries.firstOrNull { it.schluessel == s } }.toSet(),
    )
        private set

    /** Eingeschaltete Funktionen. */
    val funktionen: Set<Funktion> get() = Funktion.entries.toSet() - aus

    fun an(f: Funktion): Boolean = f !in aus

    fun setzeFunktion(f: Funktion, an: Boolean) {
        aus = if (an) aus - f else aus + f
        speicher.edit().putStringSet(FUNKTIONEN_AUS, aus.map { it.schluessel }.toSet()).apply()
    }

    // ---------------- Leiste, Ordner und Kacheln ----------------

    private var eigeneGestaltung by mutableStateOf(Gestaltung.aus(speicher.getString(GESTALTUNG, null)))

    /** Wer nichts anpasst, behält die übliche Leiste. Ausgeschaltete Funktionen sind immer auch ausgeblendet. */
    val gestaltung: Gestaltung
        get() {
            val g = eigeneGestaltung ?: return uebliche(aus)
            val weg = aus.map { Kachel.fuer(it) }
            val rest = g.versteckt.filter { it.funktion == null }.toSet()
            return weg.fold(g) { x, k -> x.heraus(k) }.copy(versteckt = rest + weg)
        }

    /** Die Einrichtung, wenn man nichts anpasst. */
    fun uebliche(aus: Set<Funktion> = emptySet()): Gestaltung = Gestaltung.standard(aus, if (neuerNutzer) Gestaltung.WENIGE_ANSICHTEN else Ansicht.entries)

    /** Speichert die Einrichtung. Ausgeblendete Listen (Einkauf …) sind damit überall aus, auch in Suche und Hinweisen. */
    fun setzeGestaltung(wert: Gestaltung?) {
        eigeneGestaltung = wert
        speicher.edit().putString(GESTALTUNG, wert?.json()).apply()
        Funktion.entries.forEach { f ->
            val an = wert == null || Kachel.fuer(f) !in wert.versteckt
            if (an != an(f)) setzeFunktion(f, an)
        }
    }

    /** Startseite „Heute“ dieses Handys. */
    var startseite by mutableStateOf(Startseite.aus(speicher.getString(STARTSEITE, null)) ?: Startseite.STANDARD)
        private set

    fun setzeStartseite(wert: Startseite) {
        startseite = wert
        speicher.edit().putString(STARTSEITE, wert.json()).apply()
    }

    /** Fertige Ansicht: die Seite „Heute“ kommt mit, außer jemand hat sie schon selbst eingerichtet. */
    fun nimmSeite(a: FertigeAnsicht) {
        if (startseite == Startseite.STANDARD || FertigeAnsicht.entries.any { it.seite == startseite }) setzeStartseite(a.seite)
    }

    /** Große Schrift und ruhige Farben zusammen, zum Beispiel für ältere Menschen. */
    val grossRuhig: Boolean get() = schrift >= Schriftgroesse.GROSS && design == Design.RUHIG

    fun setzeGrossRuhig(an: Boolean) {
        setzeSchrift(if (an) maxOf(schrift, Schriftgroesse.GROSS) else Schriftgroesse.NORMAL)
        setzeDesign(if (an) Design.RUHIG else Design.SONNIG)
    }

    /** Wann welche Funktion zuletzt geöffnet wurde (Epochensekunden). Bleibt nur auf diesem Handy. */
    var benutzt by mutableStateOf(
        speicher.getString(BENUTZT, null).orEmpty().split(',').mapNotNull { e ->
            val (name, zeit) = e.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
            Kachel.aus(name)?.let { k -> zeit.toLongOrNull()?.let { k to it } }
        }.toMap(),
    )
        private set

    fun merkeBenutzt(k: Kachel, jetzt: Long = System.currentTimeMillis() / 1000) {
        benutzt = benutzt + (k to jetzt)
        speicher.edit().putString(BENUTZT, benutzt.entries.joinToString(",") { "${it.key.name}:${it.value}" }).apply()
    }

    // ---------------- Benachrichtigungen ----------------

    /** Erinnerungen an Termine (Zeitpunkte stehen am Termin). */
    var erinnerungen by mutableStateOf(speicher.getBoolean(ERINNERUNGEN, true))
        private set

    /** Erinnerungen nur für Termine, bei denen ich dabei bin (bringe, abhole) oder die allen gehören. */
    var nurMeine by mutableStateOf(speicher.getBoolean(NUR_MEINE, false))
        private set

    /** Hinweis, wenn jemand aus der Familie einen Termin einträgt, ändert oder löscht. */
    var aenderungen by mutableStateOf(speicher.getBoolean(AENDERUNGEN, true))
        private set

    /** Morgens eine kurze Übersicht des Tages. */
    var morgen by mutableStateOf(speicher.getBoolean(MORGEN, false))
        private set

    /** Uhrzeit der Morgenübersicht in Minuten nach Mitternacht. */
    var morgenZeit by mutableStateOf(speicher.getInt(MORGEN_ZEIT, 7 * 60))
        private set

    /** Abends kurz, was morgen ansteht (Termine, Geburtstage, Aufgaben, Essen). */
    var abend by mutableStateOf(speicher.getBoolean(ABEND, true))
        private set

    /** Am Geburtstag morgens ein Hinweis mit Knopf „Gruß senden“. */
    var geburtstage by mutableStateOf(speicher.getBoolean(GEBURTSTAGE, true))
        private set

    /** An großen Festen ein Hinweis mit Knopf „Gruß senden“, höchstens einer pro Fest. */
    var feste by mutableStateOf(speicher.getBoolean(FESTE, true))
        private set

    fun setzeFeste(wert: Boolean) { feste = wert; speicher.edit().putBoolean(FESTE, wert).apply() }

    fun setzeGeburtstage(wert: Boolean) { geburtstage = wert; speicher.edit().putBoolean(GEBURTSTAGE, wert).apply() }

    /** Uhrzeit des Abend-Hinweises in Minuten nach Mitternacht (Standard 18 Uhr). */
    var abendZeit by mutableStateOf(speicher.getInt(ABEND_ZEIT, 18 * 60))
        private set

    fun setzeAbendZeit(minuten: Int) {
        abendZeit = minuten.coerceIn(0, 24 * 60 - 1)
        speicher.edit().putInt(ABEND_ZEIT, abendZeit).apply()
    }

    // „Freie Zeit“ merkt sich die letzte Suche

    /** Personen (ids), auf die es bei der gemeinsamen Zeit nicht ankommt. Neue Personen zählen von selbst mit. */
    var freieZeitOhne by mutableStateOf(speicher.getStringSet(FREIE_ZEIT_OHNE, null).orEmpty().toSet())
        private set
    var freieZeitDauer by mutableStateOf(
        FreieZeit.Dauer.entries.firstOrNull { it.name == speicher.getString(FREIE_ZEIT_DAUER, null) } ?: FreieZeit.Dauer.ZWEI,
    )
        private set
    var freieZeitWochenende by mutableStateOf(speicher.getBoolean(FREIE_ZEIT_WOCHENENDE, false))
        private set

    /** Ab wann Montag bis Freitag zählt, in Minuten nach Mitternacht. */
    var freieZeitWerktags by mutableStateOf(speicher.getInt(FREIE_ZEIT_WERKTAGS, 16 * 60))
        private set

    fun setzeFreieZeitOhne(wert: Set<String>) { freieZeitOhne = wert; speicher.edit().putStringSet(FREIE_ZEIT_OHNE, wert).apply() }

    fun setzeFreieZeitDauer(wert: FreieZeit.Dauer) { freieZeitDauer = wert; speicher.edit().putString(FREIE_ZEIT_DAUER, wert.name).apply() }

    fun setzeFreieZeitWochenende(wert: Boolean) { freieZeitWochenende = wert; speicher.edit().putBoolean(FREIE_ZEIT_WOCHENENDE, wert).apply() }

    fun setzeFreieZeitWerktags(minuten: Int) {
        freieZeitWerktags = minuten.coerceIn(0, 24 * 60 - 1)
        speicher.edit().putInt(FREIE_ZEIT_WERKTAGS, freieZeitWerktags).apply()
    }

    /** Sonntagabends kurz, was in der nächsten Woche ansteht. */
    var wochenvorschau by mutableStateOf(speicher.getBoolean(WOCHENVORSCHAU, true))
        private set

    /** Uhrzeit der Wochenvorschau in Minuten nach Mitternacht (Standard 19 Uhr, nach dem Abend-Hinweis). */
    var wochenvorschauZeit by mutableStateOf(speicher.getInt(WOCHENVORSCHAU_ZEIT, 19 * 60))
        private set

    fun setzeWochenvorschau(wert: Boolean) { wochenvorschau = wert; speicher.edit().putBoolean(WOCHENVORSCHAU, wert).apply() }

    fun setzeWochenvorschauZeit(minuten: Int) {
        wochenvorschauZeit = minuten.coerceIn(0, 24 * 60 - 1)
        speicher.edit().putInt(WOCHENVORSCHAU_ZEIT, wochenvorschauZeit).apply()
    }

    /** Ruhezeit: Benachrichtigungen kommen ohne Ton und Vibration. */
    var ruhe by mutableStateOf(speicher.getBoolean(RUHE, false))
        private set

    /** Beginn und Ende der Ruhezeit in Minuten nach Mitternacht (Standard 22 bis 7 Uhr). */
    var ruheVon by mutableStateOf(speicher.getInt(RUHE_VON, 22 * 60))
        private set

    var ruheBis by mutableStateOf(speicher.getInt(RUHE_BIS, 7 * 60))
        private set

    fun setzeRuhe(wert: Boolean) { ruhe = wert; speicher.edit().putBoolean(RUHE, wert).apply() }

    fun setzeRuheVon(minuten: Int) { ruheVon = minuten.coerceIn(0, 24 * 60 - 1); speicher.edit().putInt(RUHE_VON, ruheVon).apply() }

    fun setzeRuheBis(minuten: Int) { ruheBis = minuten.coerceIn(0, 24 * 60 - 1); speicher.edit().putInt(RUHE_BIS, ruheBis).apply() }

    /** Gerade Ruhezeit? (Liest den Speicher direkt, damit es auch im Hintergrund stimmt.) */
    fun istRuhezeit(jetzt: java.time.LocalTime = java.time.LocalTime.now()): Boolean =
        ruhe && de.gamingdoodz.familienzeit.daten.Ruhezeit.aktiv(ruheVon, ruheBis, jetzt)

    fun setzeAbend(wert: Boolean) { abend = wert; speicher.edit().putBoolean(ABEND, wert).apply() }

    // ---------------- Feiertage und Ferien ----------------

    /** Bundesland, solange es keine Familie gibt (mit Familie gilt das der Familie). */
    var bundesland by mutableStateOf(Bundesland.aus(speicher.getString(BUNDESLAND, null)))
        private set

    var feiertageZeigen by mutableStateOf(speicher.getBoolean(FEIERTAGE, true))
        private set

    var ferienZeigen by mutableStateOf(speicher.getBoolean(FERIEN, true))
        private set

    /** Hinweis „Bundesland wählen“ im Kalender weggetippt. */
    var bundeslandHinweisWeg by mutableStateOf(speicher.getBoolean(BUNDESLAND_HINWEIS_WEG, false))
        private set

    fun setzeBundeslandHinweisWeg() { bundeslandHinweisWeg = true; speicher.edit().putBoolean(BUNDESLAND_HINWEIS_WEG, true).apply() }

    /** Hinweis „Keine Bildschirmsperre gefunden“ im Kalender weggetippt. */
    var sperreHinweisWeg by mutableStateOf(speicher.getBoolean(SPERRE_HINWEIS_WEG, false))
        private set

    fun setzeSperreHinweisWeg() { sperreHinweisWeg = true; speicher.edit().putBoolean(SPERRE_HINWEIS_WEG, true).apply() }

    /** Alt (bis Dez. 2026): Datum (ISO) der zuletzt gesehenen Neuerungen. Nur noch gelesen, solange [neuerungenGesehenePunkte] fehlt. */
    var neuerungenGesehen by mutableStateOf(speicher.getString(NEUERUNGEN_GESEHEN, null))
        private set

    /** Schlüssel (Neuerungen.schluessel) aller schon gesehenen Punkte, null = noch nie gemerkt. */
    var neuerungenGesehenePunkte by mutableStateOf(speicher.getStringSet(NEUERUNGEN_PUNKTE, null)?.toSet())
        private set

    fun setzeNeuerungenGesehen(schluessel: Set<String>, neueste: java.time.LocalDate) {
        neuerungenGesehenePunkte = schluessel; neuerungenGesehen = neueste.toString()
        speicher.edit().putStringSet(NEUERUNGEN_PUNKTE, schluessel).putString(NEUERUNGEN_GESEHEN, neueste.toString()).apply()
    }

    /** Das Tutorial steht noch aus (gerade gegründet, beigetreten oder „Erst mal umsehen“), bis es fertig oder übersprungen ist. */
    var fuehrungOffen by mutableStateOf(speicher.getString(FUEHRUNG, null) == "offen")
        private set

    /** Hat mit dieser oder einer späteren Fassung begonnen: weniger Ansichten, Fragen am Anfang, mehr kurze Tipps. */
    var neuerNutzer by mutableStateOf(speicher.getBoolean(NEUER_NUTZER, false))
        private set

    /** Welche [Seitentipp]s schon mit „Verstanden“ weg sind. */
    var tippsGesehen by mutableStateOf(speicher.getStringSet(TIPPS, null).orEmpty().toSet())
        private set

    fun tippVerstanden(t: Seitentipp) {
        tippsGesehen = tippsGesehen + t.name
        speicher.edit().putStringSet(TIPPS, tippsGesehen).apply()
    }

    /** Beim ersten Öffnen des Kalenders: Tutorial zeigen, aber nur einmal pro Handy. [neu] = die App ist gerade erst da. */
    fun fuehrungVormerken(neu: Boolean = false) {
        if (neu) {
            neuerNutzer = true
            speicher.edit().putBoolean(NEUER_NUTZER, true).apply()
        }
        if (speicher.contains(FUEHRUNG)) return
        fuehrungOffen = true
        speicher.edit().putString(FUEHRUNG, "offen").apply()
    }

    fun fuehrungFertig() {
        fuehrungOffen = false
        speicher.edit().putString(FUEHRUNG, "fertig").apply()
    }

    // ---------------- Kinderansicht und Countdown ----------------

    /** Countdowns oben im Kalender (Woche und Liste). */
    var countdownZeigen by mutableStateOf(speicher.getBoolean(COUNTDOWN, true))
        private set

    /** Nahe Geburtstage zählen von selbst mit. */
    var geburtstagCountdown by mutableStateOf(speicher.getBoolean(GEBURTSTAG_COUNTDOWN, true))
        private set

    /** Für wen die Kinderansicht ist (Person-id), leer = alle. */
    var kinderPerson by mutableStateOf(speicher.getString(KINDER_PERSON, "").orEmpty())
        private set

    /** Beim Öffnen gleich die Kinderansicht zeigen (zum Beispiel auf dem Tablet der Kinder). */
    var kinderStart by mutableStateOf(speicher.getBoolean(KINDER_START, false))
        private set

    /** Mehrere Familien auf dem Handy: Termine der anderen im Kalender mit zeigen (eigene Farbe, nur ansehen). */
    var familienZusammen by mutableStateOf(speicher.getBoolean(FAMILIEN_ZUSAMMEN, true))
        private set

    fun setzeFamilienZusammen(wert: Boolean) { familienZusammen = wert; speicher.edit().putBoolean(FAMILIEN_ZUSAMMEN, wert).apply() }

    fun setzeCountdownZeigen(wert: Boolean) { countdownZeigen = wert; speicher.edit().putBoolean(COUNTDOWN, wert).apply() }

    fun setzeGeburtstagCountdown(wert: Boolean) { geburtstagCountdown = wert; speicher.edit().putBoolean(GEBURTSTAG_COUNTDOWN, wert).apply() }

    fun setzeKinderPerson(id: String) { kinderPerson = id; speicher.edit().putString(KINDER_PERSON, id).apply() }

    /** Beim Öffnen gleich den Wandmodus zeigen (Tablet an der Wand). */
    var wandStart by mutableStateOf(speicher.getBoolean(WAND_START, false))
        private set

    fun setzeWandStart(wert: Boolean) { wandStart = wert; speicher.edit().putBoolean(WAND_START, wert).apply() }

    fun setzeKinderStart(wert: Boolean) { kinderStart = wert; speicher.edit().putBoolean(KINDER_START, wert).apply() }

    fun setzeBundesland(wert: Bundesland?) { bundesland = wert; speicher.edit().putString(BUNDESLAND, wert?.name).apply() }

    fun setzeFeiertageZeigen(wert: Boolean) { feiertageZeigen = wert; speicher.edit().putBoolean(FEIERTAGE, wert).apply() }

    fun setzeFerienZeigen(wert: Boolean) { ferienZeigen = wert; speicher.edit().putBoolean(FERIEN, wert).apply() }

    fun setzeErinnerungen(wert: Boolean) { erinnerungen = wert; speicher.edit().putBoolean(ERINNERUNGEN, wert).apply() }

    fun setzeNurMeine(wert: Boolean) { nurMeine = wert; speicher.edit().putBoolean(NUR_MEINE, wert).apply() }

    fun setzeAenderungen(wert: Boolean) { aenderungen = wert; speicher.edit().putBoolean(AENDERUNGEN, wert).apply() }

    fun setzeMorgen(wert: Boolean) { morgen = wert; speicher.edit().putBoolean(MORGEN, wert).apply() }

    fun setzeMorgenZeit(minuten: Int) {
        morgenZeit = minuten.coerceIn(0, 24 * 60 - 1)
        speicher.edit().putInt(MORGEN_ZEIT, morgenZeit).apply()
    }

    fun setzeDarstellung(wert: Darstellung) {
        darstellung = wert
        speicher.edit().putString(DARSTELLUNG, wert.name).apply()
    }

    fun setzeHintergrundFarben(wert: Boolean) {
        hintergrundFarben = wert
        speicher.edit().putBoolean(HINTERGRUND_FARBEN, wert).apply()
    }

    private companion object {
        const val DARSTELLUNG = "darstellung"
        const val FUEHRUNG = "fuehrung"
        const val NEUER_NUTZER = "neuer_nutzer"
        const val TIPPS = "tipps_gesehen"
        const val SCHRIFT = "schrift"
        const val WOCHENSTART = "wochenstart"
        const val START_ANSICHT = "start_ansicht"
        const val ERINNERUNG_UHRZEIT = "erinnerung_uhrzeit"
        const val ERINNERUNG_GANZTAGS = "erinnerung_ganztags"
        const val RUHE = "ruhe"
        const val RUHE_VON = "ruhe_von"
        const val RUHE_BIS = "ruhe_bis"
        const val HINTERGRUND_FARBEN = "hintergrund_farben"
        const val MEHR_KONTRAST = "mehr_kontrast"
        const val DESIGN = "design"
        const val MIT_JAHRESZEIT = "design_jahreszeit"
        const val NAECHSTER_GEBURTSTAG = "naechster_geburtstag"
        const val ANIMATIONEN = "animationen"
        const val HINTERGRUND_BEWEGUNG = "hintergrund_bewegung"
        const val ERINNERUNGEN = "erinnerungen"
        const val NUR_MEINE = "nur_meine"
        const val AENDERUNGEN = "aenderungen"
        const val MORGEN = "morgen"
        const val MORGEN_ZEIT = "morgen_zeit"
        const val ABEND = "abend"
        const val GEBURTSTAGE = "geburtstage_hinweis"
        const val FESTE = "feste_hinweis"
        const val ABEND_ZEIT = "abend_zeit"
        const val WOCHENVORSCHAU = "wochenvorschau"
        const val WOCHENVORSCHAU_ZEIT = "wochenvorschau_zeit"
        const val FUNKTIONEN_AUS = "funktionen_aus"
        const val GESTALTUNG = "gestaltung"
        const val STARTSEITE = "startseite"
        const val BENUTZT = "benutzt"
        const val WAND_START = "wand_start"
        const val BUNDESLAND = "bundesland"
        const val BUNDESLAND_HINWEIS_WEG = "bundesland_hinweis_weg"
        const val SPERRE_HINWEIS_WEG = "sperre_hinweis_weg"
        const val NEUERUNGEN_GESEHEN = "neuerungen_gesehen"
        const val NEUERUNGEN_PUNKTE = "neuerungen_punkte"
        const val FEIERTAGE = "feiertage"
        const val FERIEN = "ferien"
        const val FAMILIEN_ZUSAMMEN = "familien_zusammen"
        const val COUNTDOWN = "countdown"
        const val GEBURTSTAG_COUNTDOWN = "geburtstag_countdown"
        const val KINDER_PERSON = "kinder_person"
        const val FREIE_ZEIT_OHNE = "freie_zeit_ohne"
        const val FREIE_ZEIT_DAUER = "freie_zeit_dauer"
        const val FREIE_ZEIT_WOCHENENDE = "freie_zeit_wochenende"
        const val FREIE_ZEIT_WERKTAGS = "freie_zeit_werktags"
        const val KINDER_START = "kinder_start"
    }
}
