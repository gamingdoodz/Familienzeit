package de.gamingdoodz.familienzeit.ui.gestalten

import androidx.compose.ui.graphics.vector.ImageVector
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.ui.daten.TERMINE_TEILEN_TITEL
import de.gamingdoodz.familienzeit.ui.druck.DRUCKEN_TITEL
import de.gamingdoodz.familienzeit.ui.druck.DRUCKEN_ZEILE
import de.gamingdoodz.familienzeit.ui.gruss.KARTEN_TITEL
import de.gamingdoodz.familienzeit.ui.heute.HEUTE_TITEL
import de.gamingdoodz.familienzeit.ui.hilfe.HILFE_TITEL
import de.gamingdoodz.familienzeit.ui.hilfe.Hilfe
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.ui.hilfe.Weg
import de.gamingdoodz.familienzeit.ui.kalender.ABSTIMMUNGEN_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.Ansicht
import de.gamingdoodz.familienzeit.ui.kalender.FREIE_ZEIT_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.GEBURTSTAGE_TITEL
import de.gamingdoodz.familienzeit.ui.pinnwand.PINNWAND_TITEL
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import org.json.JSONArray
import org.json.JSONObject

const val ALLE_FUNKTIONEN_TITEL = "Alle Funktionen"
const val ANPASSEN_TITEL = "Anpassen"

/** So viele Plätze hat die Leiste neben dem Plus, und so viel passt in einen Ordner. */
const val PLAETZE = 4
const val IM_ORDNER = 8
const val ORDNER_NAME_LAENGE = 14

/** Überschriften auf „Alle Funktionen“. Dort steht nur, was man immer wieder benutzt; was man einmal einrichtet, bleibt in den Einstellungen (Kev 30.12.). */
enum class KachelGruppe(val titel: String) {
    KALENDER("Kalender"),
    TEILEN("Teilen"),
    ZUHAUSE("Für zu Hause"),
}

/**
 * Alles, was man in der App öffnen kann. Neue Funktionen hier eintragen: dann stehen sie von selbst unter
 * [ALLE_FUNKTIONEN_TITEL], lassen sich in die Leiste legen und werden von der Lupe gefunden.
 *
 * [titel] heißt wie die Seite selbst.
 * [kurz] steht in der Leiste. [gruppe] null = nur über die Suche und die Einstellungen.
 * [bereich] true = eigener Hauptbereich mit Leiste, sonst eine Seite darüber.
 * [ohnePin] true = auch mit Kinderschutz ohne PIN.
 */
enum class Kachel(
    val gruppe: KachelGruppe?,
    val titel: String,
    symbol: () -> ImageVector,
    val weg: Weg?,
    kurz: String? = null,
    val woerter: String = "",
    val bereich: Boolean = false,
    val ohnePin: Boolean = bereich,
    val funktion: Funktion? = null,
    /** Kleine Zeile unter dem Namen, wo er allein nicht reicht. */
    val unter: String? = null,
) {
    KALENDER(KachelGruppe.KALENDER, "Kalender", { Symbole.Heute }, null, bereich = true, woerter = "termine woche monat tag planer agenda"),
    HEUTE(KachelGruppe.KALENDER, HEUTE_TITEL, { Symbole.Sonne }, Weg.HEUTE, bereich = true, woerter = "startseite übersicht bausteine widgets tag anfang"),
    GEBURTSTAGE(KachelGruppe.KALENDER, GEBURTSTAGE_TITEL, { Symbole.Torte }, Weg.GEBURTSTAGE, "Geburtstage", "alter liste jubiläum", bereich = true),
    FREIE_ZEIT(KachelGruppe.KALENDER, FREIE_ZEIT_TITEL, { Symbole.Uhr }, Weg.FREIE_ZEIT, woerter = "gemeinsam frei lücke ausflug", bereich = true),

    ABSTIMMUNGEN(KachelGruppe.TEILEN, ABSTIMMUNGEN_TITEL, { Symbole.Aufgaben }, Weg.ABSTIMMUNGEN, "Abstimmen", "umfrage wer kommt zusage absage gäste doodle", ohnePin = true),
    KARTEN(KachelGruppe.TEILEN, KARTEN_TITEL, { Symbole.Post }, Weg.KARTEN, woerter = "grußkarte grüße einladung einladungskarte geburtstag weihnachten ostern party gif whatsapp", ohnePin = true),
    TERMINE_TEILEN(KachelGruppe.TEILEN, TERMINE_TEILEN_TITEL, { Symbole.Teilen }, Weg.TERMINE_TEILEN, "Teilen", "ics kalenderdatei verschicken senden whatsapp", ohnePin = true),
    DRUCKEN(KachelGruppe.TEILEN, DRUCKEN_TITEL, { Symbole.Drucker }, Weg.DRUCKEN, "Aufhängen", "drucken ausdrucken drucker aufgabenplan putzplan essensplan notfallblatt babysitter papier pdf wandkalender familienplaner a4 a3", ohnePin = true, unter = DRUCKEN_ZEILE),

    EINKAUF(KachelGruppe.ZUHAUSE, "Einkauf", { Symbole.Einkauf }, Weg.EINKAUF, woerter = "einkaufsliste einkaufszettel supermarkt", bereich = true, funktion = Funktion.EINKAUF),
    AUFGABEN(KachelGruppe.ZUHAUSE, "Aufgaben", { Symbole.Aufgaben }, Weg.AUFGABEN, woerter = "todo haushalt sterne putzplan", bereich = true, funktion = Funktion.AUFGABEN),
    ESSEN(KachelGruppe.ZUHAUSE, "Essen", { Symbole.Essen }, Weg.ESSEN, woerter = "essensplan kochen rezept gericht", bereich = true, funktion = Funktion.ESSEN),
    INFOS(KachelGruppe.ZUHAUSE, "Wichtige Infos", { Symbole.Info }, Weg.INFOS, "Infos", "kinderarzt kita wlan telefon nummer notruf frist tüv ausweis versicherung vertrag", bereich = true, funktion = Funktion.INFOS),

    PINNWAND(KachelGruppe.ZUHAUSE, PINNWAND_TITEL, { Symbole.Pin }, Weg.PINNWAND, woerter = "zettel notiz nachricht aushang merken", bereich = true),
    KINDER(KachelGruppe.ZUHAUSE, "Kinderansicht", { Symbole.Kinder }, Weg.KINDER, "Kinder", "bilder schlafen", ohnePin = true),

    /** Die Seite mit den Kacheln selbst: Bereich wie die anderen, erreichbar über die drei Striche. */
    ALLE_FUNKTIONEN(null, ALLE_FUNKTIONEN_TITEL, { Symbole.Kacheln }, Weg.ALLE_FUNKTIONEN, woerter = "menü übersicht", bereich = true),

    // Zum Einrichten: steht in den Einstellungen, die Lupe findet es
    ANPASSEN(null, ANPASSEN_TITEL, { Symbole.Stift }, Weg.ANPASSEN, woerter = "leiste ordner ausblenden sortieren gestalten funktionen"),
    MUELL(null, "Müllkalender", { Symbole.Muell }, Weg.MUELL, "Müll", "tonne abfall abholung"),
    FERIEN(null, "Ferien und Feiertage", { Symbole.Ballon }, Weg.FERIEN, "Ferien", "bundesland schule schulferien"),
    VORLAGEN(null, "Vorlagen", { Symbole.Vorlage }, Weg.VORLAGEN, woerter = "häufig schnell"),
    FAMILIE(null, "Familie", { Symbole.Familie }, Weg.FAMILIE, woerter = "personen mitglieder kind farbe foto"),
    EINLADEN(null, "Einladen", { Symbole.PersonPlus }, Weg.EINLADEN, woerter = "code beitreten mitglied oma partner"),
    MEHRERE_FAMILIEN(null, "Mehrere Familien", { Symbole.Herz }, Weg.MEHRERE_FAMILIEN, "Familien", "gruppe freunde zweite wechseln weitere"),
    COMPUTER(null, "PC und Fernseher", { Symbole.Computer }, Weg.COMPUTER, "PC", "computer browser web laptop bildschirm"),
    WIDGET(null, "Widget", { Symbole.Widget }, Weg.WIDGET, woerter = "startbildschirm homescreen"),
    IMPORTIEREN(null, "Importieren", { Symbole.Importieren }, Weg.IMPORTIEREN, "Import", "ics datei link umzug google outlook samsung familywall stammbaum kontakte"),
    SICHERN(null, "Sichern und Umziehen", { Symbole.Sicherung }, Weg.SICHERN, "Sichern", "backup sicherung export exportieren wiederherstellen"),
    FOTO(null, "Termine vom Foto", { Symbole.Kamera }, Weg.FOTO, "Foto", "kamera brief abfotografieren scannen planer"),
    SPRACHE(null, "Termin sprechen", { Symbole.Mikrofon }, Weg.SPRACHE, "Sprechen", "mikrofon sprache diktieren"),
    PAPIERKORB(null, "Papierkorb", { Symbole.Loeschen }, Weg.PAPIERKORB, woerter = "gelöscht zurückholen"),
    WAND(null, "Wandmodus", { Symbole.Wand }, Weg.WAND, "Wand", "tablet küche flur"),
    HILFE(null, HILFE_TITEL, { Symbole.Frage }, Weg.HILFE, woerter = "tutorial anleitung erklärung"),
    EINSTELLUNGEN(null, "Einstellungen", { Symbole.Einstellungen }, Weg.EINSTELLUNGEN, woerter = "optionen"),
    AUSSEHEN(null, "Aussehen", { Symbole.Sonne }, Weg.AUSSEHEN, woerter = "design farben dunkel schrift größe jahreszeit"),
    ERINNERUNGEN(null, "Erinnerungen", { Symbole.Glocke }, Weg.ERINNERUNGEN, woerter = "benachrichtigung ruhezeit ton hinweis"),
    KONTO(null, "Konto und Geräte", { Symbole.Handy }, Weg.KONTO, woerter = "wiederherstellungscode neues handy tablet"),
    ANDERE_KALENDER(null, "Andere Kalender", { Symbole.Link }, Weg.ANDERE_KALENDER, woerter = "google outlook iphone alexa abo link"),
    SICHERHEIT(null, "Sicherheit und Datenschutz", { Symbole.Schloss }, Weg.SICHERHEIT, woerter = "verschlüsselung privat"),
    KINDERSCHUTZ(null, "Kinderschutz", { Symbole.Schluessel }, Weg.KINDER_UND_WAND, woerter = "pin sperre"),
    ;

    val kurz: String = kurz ?: titel
    val symbol: ImageVector by lazy(symbol)

    /** Geht das auf diesem Handy und für diese Person? (Ausgeblendet zählt hier nicht.) */
    fun geht(lage: Lage): Boolean = weg == null || Hilfe.geht(weg, lage.copy(funktionen = Funktion.entries.toSet()))

    companion object {
        val waehlbar: List<Kachel> = entries.filter { it.gruppe != null }
        fun aus(name: String?): Kachel? = entries.firstOrNull { it.name == name }
        fun fuer(f: Funktion): Kachel = entries.first { it.funktion == f }

        private fun normal(s: String) = s.lowercase().replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("ß", "ss")

        /** Funktionen zur Lupe: jedes Wort muss am Anfang eines Wortes stehen; Treffer im Namen zuerst. */
        fun suchen(frage: String, lage: Lage): List<Kachel> {
            val woerter = normal(frage).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }
            if (woerter.isEmpty() || woerter.all { it.length < 2 }) return emptyList()
            fun passt(text: String) = " " + normal(text).replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            return entries.filter { k -> k.geht(lage) && passt("${k.titel} ${k.kurz} ${k.woerter}").let { t -> woerter.all { " $it" in t } } }
                .sortedBy { k -> if (passt("${k.titel} ${k.kurz}").let { t -> woerter.all { " $it" in t } }) 0 else 1 }
        }
    }
}

/** Symbole für Ordner. */
enum class OrdnerSymbol(val titel: String, symbol: () -> ImageVector) {
    ORDNER("Ordner", { Symbole.Ordner }),
    HAUS("Haus", { Symbole.Haus }),
    HERZ("Herz", { Symbole.Herz }),
    STERN("Stern", { Symbole.Stern }),
    KINDER("Gesicht", { Symbole.Kinder }),
    RUCKSACK("Rucksack", { Symbole.Rucksack }),
    KACHELN("Kacheln", { Symbole.Kacheln }),
    GESCHENK("Geschenk", { Symbole.Geschenk }),
    ;

    val symbol: ImageVector by lazy(symbol)
}

/** Zeilen im Termin, die man ausblenden kann. Steht etwas darin, sind sie trotzdem zu sehen. */
enum class TerminFeld(val titel: String, val wozu: String, symbol: () -> ImageVector) {
    WIEDERHOLEN("Wiederholen", "Jede Woche, jeden Monat, jedes Jahr", { Symbole.Wiederholen }),
    ERINNERN("Erinnern", "Hinweis vor dem Termin", { Symbole.Glocke }),
    ORT("Ort", "Adresse mit Knopf zur Karte", { Symbole.Ort }),
    NOTIZ("Notiz", "Was man mitbringen soll", { Symbole.Notiz }),
    FAHRT("Bringen und abholen", "Wer fährt hin, wer zurück", { Symbole.Auto }),
    SICHT("Wer sieht das?", "Private Termine", { Symbole.Schloss }),
    COUNTDOWN("Countdown", "Tage zählen bis zum Termin", { Symbole.Sanduhr }),
    ;

    val symbol: ImageVector by lazy(symbol)
}

/** Was langes Drücken auf den Plus tut, in jedem Bereich gleich. [plus] ist der Plus des Bereichs [bereich], der dann gedrückt wird. */
enum class PlusLang(val titel: String, symbol: () -> ImageVector, val bereich: Kachel? = null, val plus: String? = null) {
    SPRECHEN("Termin sprechen", { Symbole.Mikrofon }),
    TERMIN("Neuer Termin", { Symbole.Heute }),
    EINKAUF("Etwas einkaufen", { Symbole.Einkauf }, Kachel.EINKAUF, "Etwas eintragen"),
    AUFGABE("Neue Aufgabe", { Symbole.Aufgaben }, Kachel.AUFGABEN, "Neue Aufgabe"),
    ESSEN("Gericht eintragen", { Symbole.Essen }, Kachel.ESSEN, "Gericht eintragen"),
    FOTO("Termin vom Foto", { Symbole.Kamera }),
    NICHTS("Nichts", { Symbole.MinusKreis }),
    ;

    val symbol: ImageVector by lazy(symbol)
}

/** Fertige Einrichtungen zum Antippen, danach lässt sich alles weiter anpassen. */
enum class FertigeVorlage(val titel: String, val text: String, symbol: () -> ImageVector) {
    EINFACH("Einfach", "Kalender, Einkauf, Geburtstage und Infos. Alles andere ist ausgeblendet.", { Symbole.Heute }),
    KINDER("Familie mit Kindern", "Kalender, Einkauf und Aufgaben, dazu ein Ordner mit allem für zu Hause.", { Symbole.Kinder }),
    ALLES("Alles", "Jede Funktion ist zu sehen, wie am Anfang.", { Symbole.Kacheln }),
    ;

    val symbol: ImageVector by lazy(symbol)

    val gestaltung: Gestaltung
        get() = when (this) {
            EINFACH -> listOf(Kachel.KALENDER, Kachel.EINKAUF, Kachel.GEBURTSTAGE, Kachel.INFOS).let { da ->
                Gestaltung(
                    da.map { Einzeln(it) },
                    versteckt = Kachel.waehlbar.toSet() - da.toSet(),
                    ansichten = listOf(Ansicht.WOCHE, Ansicht.MONAT, Ansicht.LISTE),
                    felderAus = setOf(TerminFeld.FAHRT, TerminFeld.SICHT, TerminFeld.COUNTDOWN),
                )
            }
            KINDER -> Gestaltung(
                listOf(
                    Einzeln(Kachel.KALENDER), Einzeln(Kachel.EINKAUF), Einzeln(Kachel.AUFGABEN),
                    Ordner(1, "Zu Hause", OrdnerSymbol.HAUS, listOf(Kachel.ESSEN, Kachel.INFOS, Kachel.GEBURTSTAGE, Kachel.KINDER)),
                ),
            )
            ALLES -> Gestaltung.standard()
        }
}

/** Ein Platz in der Leiste: eine Funktion oder ein Ordner. */
sealed interface Platz {
    val inhalt: List<Kachel>
}

data class Einzeln(val kachel: Kachel) : Platz {
    override val inhalt get() = listOf(kachel)
}

data class Ordner(val nr: Int, val name: String, val symbol: OrdnerSymbol, override val inhalt: List<Kachel>) : Platz {
    val titel: String get() = name.ifBlank { "Ordner" }
}

/**
 * Wie jemand die App auf diesem Handy eingerichtet hat. Unveränderlich, jede Änderung gibt eine neue Fassung zurück.
 * Jede Funktion steht genau einmal: in der Leiste, in einem Ordner, als Kachel oder ausgeblendet.
 */
data class Gestaltung(
    val leiste: List<Platz>,
    val versteckt: Set<Kachel> = emptySet(),
    /** Eigene Reihenfolge der Kacheln; was fehlt, steht dahinter in der üblichen. */
    val folge: List<Kachel> = emptyList(),
    /** Ansichten oben im Kalender, in dieser Reihenfolge. Mindestens eine. */
    val ansichten: List<Ansicht> = Ansicht.entries,
    /** Ausgeblendete Zeilen im Termin. */
    val felderAus: Set<TerminFeld> = emptySet(),
    val plusLang: PlusLang = PlusLang.SPRECHEN,
) {
    /** Alles, was über die Leiste erreichbar ist. */
    val inDerLeiste: List<Kachel> get() = leiste.flatMap { it.inhalt }

    val voll: Boolean get() = leiste.size >= PLAETZE

    fun ordner(nr: Int): Ordner? = leiste.filterIsInstance<Ordner>().firstOrNull { it.nr == nr }

    /** Was von der Leiste auf diesem Handy zu sehen ist: ohne Unmögliches und ohne leere Ordner. */
    fun sichtbareLeiste(lage: Lage): List<Platz> = leiste.mapNotNull { p ->
        when (p) {
            is Einzeln -> p.takeIf { it.kachel.geht(lage) }
            is Ordner -> p.copy(inhalt = p.inhalt.filter { it.geht(lage) }).takeIf { it.inhalt.isNotEmpty() }
        }
    }

    /** Kacheln einer Gruppe in der eigenen Reihenfolge. */
    fun kacheln(gruppe: KachelGruppe, lage: Lage): List<Kachel> {
        val belegt = inDerLeiste
        return Kachel.waehlbar
            .filter { it.gruppe == gruppe && it !in belegt && it !in versteckt && it.geht(lage) }
            .sortedBy { k -> folge.indexOf(k).let { if (it < 0) folge.size + k.ordinal else it } }
    }

    fun ausgeblendet(lage: Lage): List<Kachel> = Kachel.waehlbar.filter { it in versteckt && it.geht(lage) }

    /** Bereich, mit dem die App beginnt: der erste von links, auch aus einem Ordner. */
    fun start(lage: Lage): Kachel = sichtbareLeiste(lage).flatMap { it.inhalt }.firstOrNull { it.bereich } ?: Kachel.KALENDER

    /**
     * Mit [k] beginnen, also ganz links in die Leiste. Ist sie voll, macht der letzte Platz mit einer einzelnen Funktion
     * frei; die steht dann als Kachel da und kommt als Zweites zurück.
     */
    fun beginnenMit(k: Kachel): Pair<Gestaltung, Kachel?> {
        val frei = heraus(k)
        val weg = if (frei.voll) (frei.leiste.lastOrNull { it is Einzeln && it.kachel != Kachel.KALENDER } as? Einzeln)?.kachel else null
        return (if (weg != null) frei.heraus(weg) else frei).inLeiste(k, 0) to weg
    }

    /** Aus der Leiste oder dem Ordner nehmen: wird wieder eine Kachel. */
    fun heraus(k: Kachel): Gestaltung = copy(
        leiste = leiste.mapNotNull { p ->
            when (p) {
                is Einzeln -> p.takeIf { it.kachel != k }
                is Ordner -> p.copy(inhalt = p.inhalt - k)
            }
        },
    )

    /** In die Leiste, an Platz [an] (sonst ans Ende). Ist sie voll, ändert sich nichts. */
    fun inLeiste(k: Kachel, an: Int = PLAETZE): Gestaltung {
        val frei = heraus(k)
        if (frei.voll) return this
        return frei.copy(leiste = frei.leiste.toMutableList().apply { add(an.coerceIn(0, size), Einzeln(k)) }, versteckt = versteckt - k)
    }

    /**
     * Auf einen belegten Platz gelegt: in einen Ordner hinein, sonst wird getauscht. Was vorher dort war, geht dorthin,
     * wo [k] herkam (anderer Platz der Leiste), oder wird wieder eine Kachel.
     */
    fun aufPlatz(k: Kachel, an: Int): Gestaltung {
        val ziel = leiste.getOrNull(an) ?: return inLeiste(k)
        if (ziel is Ordner) return inOrdner(k, ziel.nr)
        val von = leiste.indexOfFirst { it is Einzeln && it.kachel == k }
        if (von >= 0) return tauschen(von, an)
        // Aus einem Ordner heraus: der Ordner bleibt an seinem Platz
        val frei = heraus(k)
        return frei.copy(leiste = frei.leiste.toMutableList().apply { this[an] = Einzeln(k) }, versteckt = versteckt - k)
    }

    fun tauschen(a: Int, b: Int): Gestaltung {
        if (a !in leiste.indices || b !in leiste.indices || a == b) return this
        return copy(leiste = leiste.toMutableList().apply { val x = this[a]; this[a] = this[b]; this[b] = x })
    }

    fun inOrdner(k: Kachel, nr: Int): Gestaltung {
        val o = ordner(nr) ?: return this
        if (k in o.inhalt || o.inhalt.size >= IM_ORDNER) return this
        return heraus(k).aendern(nr) { it.copy(inhalt = it.inhalt + k) }.copy(versteckt = versteckt - k)
    }

    fun aendern(nr: Int, wie: (Ordner) -> Ordner): Gestaltung =
        copy(leiste = leiste.map { if (it is Ordner && it.nr == nr) wie(it) else it })

    private val naechsteNr: Int get() = (leiste.filterIsInstance<Ordner>().maxOfOrNull { it.nr } ?: 0) + 1

    /** Leerer Ordner am Ende der Leiste, dazu seine Nummer. null = kein Platz. */
    fun mitOrdner(): Pair<Gestaltung, Int>? {
        if (voll) return null
        val nr = naechsteNr
        return copy(leiste = leiste + Ordner(nr, "", OrdnerSymbol.ORDNER, emptyList())) to nr
    }

    /** Macht aus dem Platz [an] einen Ordner mit dem, was dort war. */
    fun zuOrdner(an: Int): Pair<Gestaltung, Int>? {
        val p = leiste.getOrNull(an) as? Einzeln ?: return null
        val nr = naechsteNr
        return copy(leiste = leiste.toMutableList().apply { this[an] = Ordner(nr, "", OrdnerSymbol.ORDNER, p.inhalt) }) to nr
    }

    /** Ordner auflösen: sein Inhalt wird wieder zu Kacheln. */
    fun ohneOrdner(nr: Int): Gestaltung = copy(leiste = leiste.filterNot { it is Ordner && it.nr == nr })

    /** Ausblenden. Der Kalender bleibt immer erreichbar. */
    fun verstecken(k: Kachel): Gestaltung = if (k == Kachel.KALENDER) this else heraus(k).copy(versteckt = versteckt + k)

    fun zeigen(k: Kachel): Gestaltung = copy(versteckt = versteckt - k)

    /** Kachel [k] vor oder hinter [neben] einsortieren (gleiche Gruppe, sonst keine Änderung). */
    fun kachelNeben(k: Kachel, neben: Kachel, dahinter: Boolean, lage: Lage): Gestaltung {
        val gruppe = k.gruppe ?: return this
        if (k == neben || neben.gruppe != gruppe) return this
        val reihe = kacheln(gruppe, lage).toMutableList()
        if (!reihe.remove(k)) return this
        val i = reihe.indexOf(neben)
        if (i < 0) return this
        reihe.add(if (dahinter) i + 1 else i, k)
        return copy(folge = folge - reihe.toSet() + reihe)
    }

    fun json(): String = JSONObject()
        .put("v", 1)
        .put(
            "leiste",
            JSONArray().apply {
                leiste.forEach { p ->
                    when (p) {
                        is Einzeln -> put(p.kachel.name)
                        is Ordner -> put(
                            JSONObject().put("nr", p.nr).put("name", p.name).put("symbol", p.symbol.name)
                                .put("inhalt", JSONArray(p.inhalt.map { it.name })),
                        )
                    }
                }
            },
        )
        .put("versteckt", JSONArray(versteckt.map { it.name }))
        .put("folge", JSONArray(folge.map { it.name }))
        .put("ansichten", JSONArray(ansichten.map { it.name }))
        .put("felderAus", JSONArray(felderAus.map { it.name }))
        .put("plusLang", plusLang.name)
        .toString()

    /** Als kurzer Text für den QR-Code zum Weitergeben. */
    fun code(): String {
        val roh = json().toByteArray()
        val aus = java.io.ByteArrayOutputStream()
        java.util.zip.DeflaterOutputStream(aus, java.util.zip.Deflater(9)).use { it.write(roh) }
        return CODE + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(aus.toByteArray())
    }

    companion object {
        private const val CODE = "familienzeit-einrichtung:"

        /** Liest den QR-Code von einem anderen Handy. null = ist keiner von FamilienZeit. */
        fun ausCode(text: String): Gestaltung? = runCatching {
            val daten = java.util.Base64.getUrlDecoder().decode(text.trim().takeIf { it.startsWith(CODE) }?.removePrefix(CODE) ?: return null)
            // Mehr als das kann keine echte Einrichtung sein
            val roh = java.util.zip.InflaterInputStream(daten.inputStream()).use { ein ->
                val puffer = ByteArray(50_000)
                var n = 0
                while (n < puffer.size) { val r = ein.read(puffer, n, puffer.size - n); if (r < 0) break; n += r }
                puffer.copyOf(n)
            }
            aus(roh.decodeToString())
        }.getOrNull()

        /**
         * Aus der Frage am Anfang „Wofür nutzt du die App?“: das Gewählte kommt in die Leiste (die ersten drei neben
         * dem Kalender), was gefragt und nicht gewählt wurde, wird ausgeblendet. Nichts gewählt = alles bleibt.
         */
        fun fuerAuswahl(gefragt: List<Kachel>, gewaehlt: Set<Kachel>): Gestaltung? {
            val da = gefragt.filter { it in gewaehlt }
            if (da.isEmpty()) return null
            return Gestaltung(
                (listOf(Kachel.KALENDER) + da).take(PLAETZE).map { Einzeln(it) },
                versteckt = gefragt.toSet() - gewaehlt,
            )
        }

        /** Wie die App ohne eigene Einrichtung aussieht: Kalender, Einkauf, Plus, Aufgaben, Essen, ohne Ausgeschaltetes. */
        fun standard(aus: Set<Funktion> = emptySet()): Gestaltung = Gestaltung(
            listOf(Kachel.KALENDER, Kachel.EINKAUF, Kachel.AUFGABEN, Kachel.ESSEN).filter { it.funktion !in aus }.map { Einzeln(it) },
            aus.map { Kachel.fuer(it) }.toSet(),
        )

        /** Liest eine gespeicherte Einrichtung. Unbekanntes und Doppeltes fällt weg, null = nicht lesbar. */
        fun aus(text: String?): Gestaltung? = runCatching {
            val o = JSONObject(text ?: return null)
            val gesehen = mutableSetOf<Kachel>()
            fun nimm(name: String) = Kachel.aus(name)?.takeIf { it.gruppe != null && gesehen.add(it) }
            fun JSONArray?.texte() = if (this == null) emptyList() else (0 until length()).map { getString(it) }
            val leiste = o.getJSONArray("leiste").let { a ->
                val nummern = mutableSetOf<Int>()
                (0 until a.length()).mapNotNull { i ->
                    when (val x = a.get(i)) {
                        is JSONObject -> {
                            var nr = x.optInt("nr", 1)
                            while (!nummern.add(nr)) nr++
                            Ordner(
                                nr,
                                x.optString("name").take(ORDNER_NAME_LAENGE),
                                OrdnerSymbol.entries.firstOrNull { it.name == x.optString("symbol") } ?: OrdnerSymbol.ORDNER,
                                x.optJSONArray("inhalt").texte().mapNotNull(::nimm).take(IM_ORDNER),
                            )
                        }
                        else -> nimm(x.toString())?.let { Einzeln(it) }
                    }
                }.take(PLAETZE)
            }
            val belegt = leiste.flatMap { it.inhalt }.toSet()
            Gestaltung(
                leiste,
                o.optJSONArray("versteckt").texte().mapNotNull { Kachel.aus(it) }.filter { it.gruppe != null && it != Kachel.KALENDER }.toSet() - belegt,
                o.optJSONArray("folge").texte().mapNotNull { Kachel.aus(it) }.distinct(),
                o.optJSONArray("ansichten").texte().mapNotNull { n -> Ansicht.entries.firstOrNull { it.name == n } }.distinct().ifEmpty { Ansicht.entries },
                o.optJSONArray("felderAus").texte().mapNotNull { n -> TerminFeld.entries.firstOrNull { it.name == n } }.toSet(),
                PlusLang.entries.firstOrNull { it.name == o.optString("plusLang") } ?: PlusLang.SPRECHEN,
            )
        }.getOrNull()
    }
}
