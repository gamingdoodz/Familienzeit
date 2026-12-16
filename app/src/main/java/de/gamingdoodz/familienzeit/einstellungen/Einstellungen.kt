package de.gamingdoodz.familienzeit.einstellungen

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.gamingdoodz.familienzeit.daten.Bundesland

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

    /** Abends kurz, was morgen wichtig ist (Geburtstage, Aufgaben, Essen). */
    var abend by mutableStateOf(speicher.getBoolean(ABEND, true))
        private set

    /** Uhrzeit des Abend-Hinweises in Minuten nach Mitternacht (Standard 18 Uhr). */
    var abendZeit by mutableStateOf(speicher.getInt(ABEND_ZEIT, 18 * 60))
        private set

    fun setzeAbendZeit(minuten: Int) {
        abendZeit = minuten.coerceIn(0, 24 * 60 - 1)
        speicher.edit().putInt(ABEND_ZEIT, abendZeit).apply()
    }

    fun setzeAbend(wert: Boolean) { abend = wert; speicher.edit().putBoolean(ABEND, wert).apply() }

    // ---------------- Feiertage und Ferien ----------------

    /** Bundesland, solange es keine Familie gibt (mit Familie gilt das der Familie). */
    var bundesland by mutableStateOf(Bundesland.aus(speicher.getString(BUNDESLAND, null)))
        private set

    var feiertageZeigen by mutableStateOf(speicher.getBoolean(FEIERTAGE, true))
        private set

    var ferienZeigen by mutableStateOf(speicher.getBoolean(FERIEN, true))
        private set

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
        const val HINTERGRUND_FARBEN = "hintergrund_farben"
        const val ERINNERUNGEN = "erinnerungen"
        const val NUR_MEINE = "nur_meine"
        const val AENDERUNGEN = "aenderungen"
        const val MORGEN = "morgen"
        const val MORGEN_ZEIT = "morgen_zeit"
        const val ABEND = "abend"
        const val ABEND_ZEIT = "abend_zeit"
        const val FUNKTIONEN_AUS = "funktionen_aus"
        const val WAND_START = "wand_start"
        const val BUNDESLAND = "bundesland"
        const val FEIERTAGE = "feiertage"
        const val FERIEN = "ferien"
        const val FAMILIEN_ZUSAMMEN = "familien_zusammen"
        const val COUNTDOWN = "countdown"
        const val GEBURTSTAG_COUNTDOWN = "geburtstag_countdown"
        const val KINDER_PERSON = "kinder_person"
        const val KINDER_START = "kinder_start"
    }
}
