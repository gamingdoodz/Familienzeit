package de.gamingdoodz.familienzeit.daten

/**
 * Umzug aus anderen Apps: was welche App hergibt und wie man es herausbekommt.
 * Stand der Recherche 16.12.2026 (Hilfeseiten der Apps), siehe KONTEXT.md.
 */
object Umzug {
    /** Was übernommen werden kann. */
    enum class Teil(val titel: String, val zeichen: String) {
        TERMINE("Termine", "📅"),
        EINKAUF("Einkaufsliste", "🛒"),
        AUFGABEN("Aufgaben", "✅"),
    }

    /** Wie die Termine herauskommen. */
    enum class Weg {
        /** Kalender-Link (iCal) kopieren und einfügen. */
        LINK,

        /** Die App gleicht mit dem Handy-Kalender ab: von dort holen. */
        HANDY,

        /** Kalenderdatei (.ics) wählen, oder Link. */
        DATEI,

        /** Die App gibt Termine nicht heraus. */
        KEINER,

        /** Liste als Text teilen oder kopieren, dann einfügen. */
        TEXT,
    }

    data class Anleitung(val weg: Weg, val schritte: List<String>, val hinweis: String? = null)

    data class App(
        val schluessel: String,
        val name: String,
        /** Kurzer Text unter dem Namen. */
        val unter: String,
        /** Anfangsbuchstabe/Zeichen und Farbe der Kachel (kein fremdes Logo). */
        val zeichen: String,
        val farbe: Long,
        val anleitungen: Map<Teil, Anleitung>,
    ) {
        /** Was sich aus dieser App übernehmen lässt (Termine bei TimeTree nur mit Hinweis). */
        val teile: List<Teil> get() = Teil.entries.filter { it in anleitungen }
    }

    private fun liste(app: String, extra: String? = null) = Anleitung(
        Weg.TEXT,
        listOfNotNull(
            "Öffne die Liste in $app.",
            "Tippe auf Teilen (oder ⋮ → Teilen) und wähle FamilienZeit. Geht das nicht: Einträge markieren und kopieren.",
            "Füge sie hier ein. Abgehaktes, Überschriften und Links lässt FamilienZeit weg.",
            extra,
        ),
    )

    private val ABTIPPEN = "Kein Teilen? Dann tipp die Sachen einfach mit Komma ein: „Milch, Brot, 6 Eier“."

    val APPS: List<App> = listOf(
        App(
            "familywall", "FamilyWall", "Termine per iCal-Link, Listen per Einfügen", "F", 0xFF2FA4D8,
            mapOf(
                Teil.TERMINE to Anleitung(
                    Weg.LINK,
                    listOf(
                        "Öffne in FamilyWall den Kalender.",
                        "Tippe oben rechts auf das Symbol für die Kalender-Einstellungen.",
                        "Tippe auf den Kalender mit dem Namen eurer Familie.",
                        "Tippe auf „iCal generieren“ und kopiere den Link.",
                    ),
                ),
                Teil.EINKAUF to liste("FamilyWall", ABTIPPEN),
                Teil.AUFGABEN to liste("FamilyWall", ABTIPPEN),
            ),
        ),
        App(
            "cozi", "Cozi", "Termine per Cozi-Link, Listen per Einfügen", "C", 0xFF1E88C7,
            mapOf(
                Teil.TERMINE to Anleitung(
                    Weg.LINK,
                    listOf(
                        "Öffne Cozi (App oder my.cozi.com) → Einstellungen → „Geteilte Cozi-Kalender“.",
                        "Stell „Alle Familienmitglieder“ auf „Geteilt“.",
                        "Tippe auf „Cozi-URL anzeigen oder senden“ → „Cozi-URL kopieren“.",
                    ),
                ),
                Teil.EINKAUF to liste("Cozi", ABTIPPEN),
                Teil.AUFGABEN to liste("Cozi", ABTIPPEN),
            ),
        ),
        App(
            "google", "Google", "Kalender, Notizen (Keep) und Tasks", "G", 0xFF4285F4,
            mapOf(
                Teil.TERMINE to Anleitung(
                    Weg.HANDY,
                    listOf(
                        "Der Google Kalender ist meist schon auf dem Handy.",
                        "Tippe unten auf „Kalender auswählen“ und hak die Google-Kalender an.",
                    ),
                    hinweis = "Fehlt ein Kalender? In der Google-Kalender-App im Menü den Kalender einblenden und „Synchronisieren“ anschalten.",
                ),
                Teil.EINKAUF to liste("Google Notizen (Keep)"),
                Teil.AUFGABEN to Anleitung(
                    Weg.TEXT,
                    listOf(
                        "Öffne die Liste in Google Notizen oder Google Tasks.",
                        "Notizen: ⋮ → „Senden“ → FamilienZeit. Tasks: Aufgaben markieren und kopieren.",
                        "Füge sie hier ein.",
                    ),
                ),
            ),
        ),
        App(
            "samsung", "Samsung Kalender", "Termine direkt vom Handy", "S", 0xFF1428A0,
            mapOf(
                Teil.TERMINE to Anleitung(Weg.HANDY, listOf("Tippe unten auf „Kalender auswählen“ und hak die Samsung-Kalender an.")),
            ),
        ),
        App(
            "outlook", "Outlook", "Termine vom Handy oder per Link", "O", 0xFF0F6CBD,
            mapOf(
                Teil.TERMINE to Anleitung(
                    Weg.HANDY,
                    listOf(
                        "In der Outlook-App: Einstellungen → dein Konto → „Kalender synchronisieren“ anschalten.",
                        "Dann hier „Kalender auswählen“ und die Outlook-Kalender anhaken.",
                    ),
                    hinweis = "Ohne Outlook-App: Im Web unter Einstellungen → Kalender → Freigegebene Kalender → „Kalender veröffentlichen“ den ICS-Link kopieren und bei „Andere App“ einfügen.",
                ),
                Teil.AUFGABEN to liste("Microsoft To Do"),
            ),
        ),
        App(
            "apple", "Apple / iCloud", "Termine per öffentlichem Link", "", 0xFF5F6368,
            mapOf(
                Teil.TERMINE to Anleitung(
                    Weg.LINK,
                    listOf(
                        "Am iPhone: Kalender-App → unten „Kalender“ → ⓘ neben dem Kalender.",
                        "„Öffentlicher Kalender“ anschalten und „Link teilen“ → kopieren.",
                        "Den Link hier einfügen (z. B. per WhatsApp an dich selbst schicken).",
                    ),
                ),
                Teil.EINKAUF to liste("Erinnerungen oder Notizen"),
                Teil.AUFGABEN to liste("Erinnerungen"),
            ),
        ),
        App(
            "timetree", "TimeTree", "Gibt Termine leider nicht heraus", "T", 0xFF4CAF50,
            mapOf(
                Teil.TERMINE to Anleitung(
                    Weg.KEINER,
                    listOf(
                        "TimeTree bietet keinen Export und keinen Kalender-Link an (laut TimeTree-Hilfe).",
                        "Am schnellsten: Termin per Sprache anlegen. Lange auf den Plus-Knopf drücken und sagen, z. B. „Jeden Dienstag 16 Uhr Turnen Lena“.",
                    ),
                ),
            ),
        ),
        App(
            "listen", "Bring! und andere Listen-Apps", "Einkaufslisten und Aufgaben per Teilen", "🛒", 0xFFE6894B,
            mapOf(
                Teil.EINKAUF to liste("der App", ABTIPPEN),
                Teil.AUFGABEN to liste("der App", ABTIPPEN),
            ),
        ),
        App(
            "andere", "Andere App oder Datei", "Kalender-Link, .ics-Datei oder Text", "…", 0xFF7A8A8F,
            mapOf(
                Teil.TERMINE to Anleitung(
                    Weg.DATEI,
                    listOf(
                        "Such in der App nach „Exportieren“, „iCal“, „ICS“ oder „Kalender teilen“.",
                        "Bekommst du einen Link, füg ihn hier ein. Bekommst du eine Datei, wähl sie aus.",
                    ),
                ),
                Teil.EINKAUF to liste("der App", ABTIPPEN),
                Teil.AUFGABEN to liste("der App", ABTIPPEN),
            ),
        ),
    )

    fun app(schluessel: String?): App? = APPS.firstOrNull { it.schluessel == schluessel }
}
