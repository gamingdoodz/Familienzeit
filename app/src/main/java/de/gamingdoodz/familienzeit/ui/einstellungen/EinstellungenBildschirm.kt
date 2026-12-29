package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.gruss.KARTEN_TITEL
import de.gamingdoodz.familienzeit.ui.theme.KartenSpalten
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import de.gamingdoodz.familienzeit.ui.versteck.Spass
import de.gamingdoodz.familienzeit.ui.versteck.Versteck
import de.gamingdoodz.familienzeit.ui.versteck.geheimTipp
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import de.gamingdoodz.familienzeit.ui.theme.Umschalter
import de.gamingdoodz.familienzeit.ui.theme.Design
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.semantics.Role
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import de.gamingdoodz.familienzeit.FamilienZeit
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.ui.konto.Bestaetigen
import de.gamingdoodz.familienzeit.ui.konto.CodeKarte
import de.gamingdoodz.familienzeit.ui.konto.GeraetVerbindenDialog
import de.gamingdoodz.familienzeit.ui.konto.KONTO_HOLEN
import de.gamingdoodz.familienzeit.ui.konto.KontoSymbole
import de.gamingdoodz.familienzeit.ui.konto.NameAendern
import de.gamingdoodz.familienzeit.ui.konto.Schritt
import de.gamingdoodz.familienzeit.ui.konto.kopieren
import de.gamingdoodz.familienzeit.ui.konto.rememberAktion
import de.gamingdoodz.familienzeit.ui.druck.DRUCKEN_TITEL
import de.gamingdoodz.familienzeit.ui.fuehrung.FUEHRUNG_TITEL
import de.gamingdoodz.familienzeit.ui.daten.TERMINE_TEILEN_TITEL
import de.gamingdoodz.familienzeit.ui.daten.TerminAuswahl
import de.gamingdoodz.familienzeit.ui.kalender.ABSTIMMUNGEN_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.FREIE_ZEIT_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.WerKommt
import de.gamingdoodz.familienzeit.ui.kalender.GEBURTSTAGE_TITEL
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.hintergrundFarbenMoeglich

/** Unterseiten der Einstellungen. Die Startseite zeigt nur Kacheln mit kurzen Namen. */
internal enum class Seite(val titel: String) {
    AUSSEHEN("Aussehen"),
    KALENDER("Kalender"),
    BENACHRICHTIGUNGEN("Erinnerungen"),
    FUNKTIONEN("Funktionen"),
    KINDER("Kinder und Wand"),
    KONTO("Konto und Geräte"),
    UEBER("Über die App"),
    NEUERUNGEN("Neuerungen"),
    LIZENZEN("Lizenzen und Quellen"),
    IMPRESSUM("Impressum"),
}

/** Was eine Kachel oder ein Suchtreffer öffnet: eine Unterseite oder einen eigenen Bildschirm. */
private enum class Ziel { FAMILIE, AUSSEHEN, KALENDER, BENACHRICHTIGUNGEN, FUNKTIONEN, KINDER, KONTO, UEBER, VORLAGEN, PAPIERKORB, MUELL, DATEN, GOOGLE, FUEHRUNG, GEBURTSTAGE, FREIE_ZEIT, DRUCKEN, KARTEN, ABSTIMMUNGEN, TERMINE_TEILEN, INFOS, SICHERHEIT }

private fun Ziel.seite(): Seite? = when (this) {
    Ziel.AUSSEHEN -> Seite.AUSSEHEN
    Ziel.KALENDER -> Seite.KALENDER
    Ziel.BENACHRICHTIGUNGEN -> Seite.BENACHRICHTIGUNGEN
    Ziel.FUNKTIONEN -> Seite.FUNKTIONEN
    Ziel.KINDER -> Seite.KINDER
    Ziel.KONTO -> Seite.KONTO
    Ziel.UEBER -> Seite.UEBER
    else -> null
}

/** Eine Kachel der Startseite: kurzer Name, ein Symbol. */
private data class KachelEintrag(val ziel: Ziel, val symbol: ImageVector, val titel: String)

private val GRUPPEN: List<Pair<String, List<KachelEintrag>>> by lazy {
    listOf(
        "Du und deine Familie" to listOf(
            KachelEintrag(Ziel.FAMILIE, Symbole.Familie, "Familie"),
            KachelEintrag(Ziel.KONTO, Symbole.Person, Seite.KONTO.titel),
        ),
        // Gilt nur auf diesem Handy
        "Dieses Handy" to listOf(
            KachelEintrag(Ziel.KALENDER, Symbole.Kalender, "Kalender"),
            KachelEintrag(Ziel.BENACHRICHTIGUNGEN, Symbole.Glocke, "Erinnerungen"),
            KachelEintrag(Ziel.AUSSEHEN, Symbole.Sonne, "Aussehen"),
            KachelEintrag(Ziel.FUNKTIONEN, Symbole.Listen, "Funktionen"),
        ),
        "Termine" to listOf(
            KachelEintrag(Ziel.MUELL, Symbole.Muell, "Müllkalender"),
            KachelEintrag(Ziel.VORLAGEN, Symbole.Vorlage, "Vorlagen"),
            KachelEintrag(Ziel.GOOGLE, Symbole.Heute, "Andere Kalender"),
            KachelEintrag(Ziel.PAPIERKORB, Symbole.Loeschen, "Papierkorb"),
        ),
        "Mehr" to listOf(
            KachelEintrag(Ziel.KINDER, Symbole.Kinder, "Kinder und Wand"),
            KachelEintrag(Ziel.DATEN, Symbole.Sicherung, "Sichern und Umziehen"),
            KachelEintrag(Ziel.UEBER, Symbole.Herz, "Über die App"),
        ),
    )
}

/** Suchbare Einstellungen: was man eintippt, wie es heißt, wohin es führt. */
private data class Treffer(val titel: String, val wo: String, val ziel: Ziel, val woerter: String = "")

private const val ALTE_TERMINE = "Alte Termine aufräumen"

private val SUCHE = listOf(
    Treffer(FUEHRUNG_TITEL, "Einstellungen", Ziel.FUEHRUNG, "führung hilfe anleitung rundgang tour funktionen erklärung start"),
    Treffer("Familie und Mitglieder", "Familie", Ziel.FAMILIE, "einladen mitglied person code entfernen verlassen sperren entsperren gesperrt blockieren beitritt beitreten bestätigen freigeben anfrage"),
    Treffer("Wichtige Infos", "Im Menü oben rechts", Ziel.INFOS, "kinderarzt kita wlan telefon nummer"),
    Treffer("Personen", "Familie", Ziel.FAMILIE, "farbe foto geburtstag kind ohne handy"),
    Treffer(SICHERHEIT_TITEL, "Einstellungen", Ziel.SICHERHEIT, "verschlüsselung verschlüsselt datensicherheit privat server sieht lesen sicher schlüssel hacker bildschirmsperre abo-link"),
    Treffer("Design", "Aussehen", Ziel.AUSSEHEN, "farben sonnig ruhig bunt klar thema"),
    Treffer("Mit der Jahreszeit wechseln", "Aussehen", Ziel.AUSSEHEN, "frühling sommer herbst winter weihnachten advent silvester neujahr geburtstag ostern karneval fasching halloween valentinstag feste design thema"),
    Treffer("Animationen", "Aussehen", Ziel.AUSSEHEN, "bewegung ruhig aus"),
    Treffer("Bewegter Hintergrund", "Aussehen", Ziel.AUSSEHEN, "animation schnee blüten blätter feuerwerk ballons konfetti herzen schmetterlinge fledermäuse jahreszeit"),
    Treffer("Hell oder dunkel", "Aussehen", Ziel.AUSSEHEN, "dunkelmodus nacht schwarz"),
    Treffer("Schriftgröße", "Aussehen", Ziel.AUSSEHEN, "schrift größer kleiner lesen text"),
    Treffer("Mehr Kontrast", "Aussehen", Ziel.AUSSEHEN, "lesbar sehen"),
    Treffer("Farben vom Hintergrundbild", "Aussehen", Ziel.AUSSEHEN, "material you"),
    Treffer("Erinnerungen an Termine", "Erinnerungen", Ziel.BENACHRICHTIGUNGEN, "benachrichtigung ton"),
    Treffer("Nur meine Termine", "Erinnerungen", Ziel.BENACHRICHTIGUNGEN),
    Treffer("Wenn jemand etwas ändert", "Erinnerungen", Ziel.BENACHRICHTIGUNGEN, "hinweis neu geändert gelöscht"),
    Treffer("Geburtstage", "Erinnerungen", Ziel.BENACHRICHTIGUNGEN, "gruß karte"),
    Treffer("Grüße zu Festen", "Erinnerungen", Ziel.BENACHRICHTIGUNGEN, "gruß karte weihnachten silvester valentinstag ostern muttertag vatertag hinweis"),
    Treffer("Abends: was morgen ansteht", "Erinnerungen", Ziel.BENACHRICHTIGUNGEN, "müll aufgaben"),
    Treffer("Morgens: was heute ansteht", "Erinnerungen", Ziel.BENACHRICHTIGUNGEN, "morgenübersicht tag"),
    Treffer("Sonntags: nächste Woche", "Erinnerungen", Ziel.BENACHRICHTIGUNGEN, "wochenvorschau wochenübersicht vorschau sonntag abend"),
    Treffer("Ruhezeit", "Erinnerungen", Ziel.BENACHRICHTIGUNGEN, "nacht still leise lautlos"),
    Treffer("Beim Öffnen zeigen", "Kalender", Ziel.KALENDER, "startansicht woche tag monat planer agenda"),
    Treffer("Woche beginnt am", "Kalender", Ziel.KALENDER, "montag sonntag"),
    Treffer("Erinnerung für neue Termine", "Erinnerungen", Ziel.BENACHRICHTIGUNGEN, "vorher minuten ganztägig standard"),
    Treffer("Countdown", "Kalender", Ziel.KALENDER, "urlaub tage zählen"),
    Treffer("Bundesland", "Kalender", Ziel.KALENDER, "land region"),
    Treffer("Feiertage und Schulferien", "Kalender", Ziel.KALENDER, "ferien schule"),
    Treffer(ALTE_TERMINE, "Kalender", Ziel.KALENDER, "vergangene vergangenheit behalten löschen automatisch jahre datenschutz"),
    Treffer("Dein Name", "Konto und Geräte", Ziel.KONTO, "umbenennen heißen"),
    Treffer("Wiederherstellungscode", "Konto und Geräte", Ziel.KONTO, "neues handy code passwort"),
    Treffer("Weiteres Gerät verbinden", "Konto und Geräte", Ziel.KONTO, "tablet zweites handy gerät qr zwei geräte"),
    Treffer(KONTO_HOLEN, "Konto und Geräte", Ziel.KONTO, "umzug neues handy wechsel tablet zweites gerät"),
    Treffer("Meine Geräte", "Konto und Geräte", Ziel.KONTO, "handy verloren kaputt gestohlen abmelden liste neuer code"),
    Treffer("Dieses Handy abmelden", "Konto und Geräte", Ziel.KONTO, "trennen ausloggen weitergeben verschenken kind"),
    Treffer("Konto und Daten löschen", "Konto und Geräte", Ziel.KONTO, "abmelden entfernen"),
    Treffer("Einkauf, Aufgaben, Essen, Infos", "Funktionen", Ziel.FUNKTIONEN, "ausschalten einschalten einkaufsliste essensplan wichtige"),
    Treffer("Kinderansicht", "Kinder und Wand", Ziel.KINDER, "kinder schlafen"),
    Treffer("Wandmodus", "Kinder und Wand", Ziel.KINDER, "tablet wand fernseher bildschirm"),
    Treffer("Kinderschutz und PIN", "Kinder und Wand", Ziel.KINDER, "pin sperre kind"),
    Treffer(GEBURTSTAGE_TITEL, "Im Menü oben rechts", Ziel.GEBURTSTAGE, "geburtstage alter liste alle jubiläum"),
    Treffer(FREIE_ZEIT_TITEL, "Im Menü oben rechts", Ziel.FREIE_ZEIT, "gemeinsam zeit haben frei lücke termin finden ausflug"),
    Treffer(DRUCKEN_TITEL, "Im Menü oben rechts", Ziel.DRUCKEN, "drucker ausdrucken papier pdf wandkalender familienplaner jahreskalender kühlschrank fotokalender a4 a3"),
    Treffer(KARTEN_TITEL, "Im Menü oben rechts", Ziel.KARTEN, "weihnachten silvester neujahr ostern muttertag geburtstag danke whatsapp gif gruß grußkarten karte verschicken einladung einladungskarte einladen kindergeburtstag hochzeit taufe party grillen"),
    Treffer(ABSTIMMUNGEN_TITEL, "Im Menü oben rechts", Ziel.ABSTIMMUNGEN, "abstimmen umfrage zusage absage wer kommt einladen gäste link doodle termin finden"),
    Treffer(TERMINE_TEILEN_TITEL, "Im Menü oben rechts", Ziel.TERMINE_TEILEN, "kalenderdatei ics verschicken senden schicken weitergeben mehrere alle kalender auswählen whatsapp"),
    Treffer("Müllkalender", "Termine", Ziel.MUELL, "müll tonne abfall abholung"),
    Treffer("Vorlagen", "Termine", Ziel.VORLAGEN, "häufige termine schnell"),
    Treffer("Importieren", "Sichern und Umziehen", Ziel.DATEN, "import ics ical datei link foto umzug familywall cozi timetree bring apple outlook samsung google"),
    Treffer("Exportieren", "Sichern und Umziehen", Ziel.DATEN, "export ics ical datei weitergeben teilen"),
    Treffer("Sicherung", "Sichern und Umziehen", Ziel.DATEN, "backup zurückholen wiederherstellen"),
    Treffer("Google Kalender", "Andere Kalender", Ziel.GOOGLE, "spiegeln assistant gemini nest auto alexa"),
    Treffer("Im Kalender des Handys", "Andere Kalender", Ziel.GOOGLE, "handy kalender normal samsung eigener ohne google spiegeln"),
    Treffer("Abo-Link", "Andere Kalender", Ziel.GOOGLE, "outlook apple iphone thunderbird ics link jolla sailfish abonnieren"),
    Treffer("Papierkorb", "Termine", Ziel.PAPIERKORB, "gelöscht zurückholen"),
    Treffer("Neuerungen", "Über die App", Ziel.UEBER, "neu was ist neu version update aktualisierung versionshinweise änderungen"),
    Treffer("Fehlerbericht", "Über die App", Ziel.UEBER, "fehler absturz"),
    Treffer("Lizenzen und Quellen", "Über die App", Ziel.UEBER, "open source lizenz quellen schriften symbole"),
    Treffer("Datenschutzerklärung", SICHERHEIT_TITEL, Ziel.SICHERHEIT, "dsgvo daten privatsphäre"),
    Treffer("Impressum", "Über die App", Ziel.UEBER, "anbieter kontakt anschrift entwickler"),
)

private fun normal(s: String) = s.lowercase().replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("ß", "ss")

private fun suchen(frage: String): List<Treffer> {
    val woerter = normal(frage).split(Regex("\\s+")).filter { it.isNotBlank() }
    if (woerter.isEmpty()) return emptyList()
    fun text(t: Treffer) = normal(t.titel + " " + t.wo + " " + t.woerter)
    // Ganze Wortanfänge zuerst: „nacht“ meint die Ruhezeit, nicht „Weihnachten“
    return SUCHE.filter { t -> woerter.all { it in text(t) } }
        .sortedByDescending { t -> woerter.all { " $it" in " " + text(t) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EinstellungenBildschirm(
    einstellungen: Einstellungen,
    konto: Konto,
    onZurueck: () -> Unit,
    onWillkommen: (Schritt) -> Unit,
    papierkorb: Int = 0,
    onPapierkorb: () -> Unit = {},
    vorlagen: Int = 0,
    onVorlagen: () -> Unit = {},
    onKinder: () -> Unit = {},
    onWand: () -> Unit = {},
    onDaten: () -> Unit = {},
    onGoogle: () -> Unit = {},
    onMuell: () -> Unit = {},
    onFamilie: () -> Unit = {},
    onSicherheit: () -> Unit = {},
    onFuehrung: () -> Unit = {},
    onGeburtstage: () -> Unit = {},
    onFreieZeit: () -> Unit = {},
    onDrucken: () -> Unit = {},
    onKarten: () -> Unit = {},
    /** null = ausgeschaltet: dann führt die Suche zu den Funktionen. */
    onInfos: (() -> Unit)? = null,
    /** Gleich diese Unterseite zeigen; Zurück führt dann wieder dorthin, wo man herkam. */
    startSeite: Seite? = null,
    /** Für „Alte Termine“ (wie viele es sind); null nur in Bildern und Tests. */
    kalender: Kalender? = null,
) {
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    var seite by rememberSaveable { mutableStateOf(startSeite) }
    var frage by rememberSaveable { mutableStateOf("") }
    // Zurück von einer Unterseite: die Startseite steht noch da, wo man sie verlassen hat
    val startRollen = rememberScrollState()
    val oeffnen: (Ziel) -> Unit = { z ->
        when (z) {
            Ziel.VORLAGEN -> onVorlagen()
            Ziel.PAPIERKORB -> onPapierkorb()
            Ziel.MUELL -> onMuell()
            Ziel.FAMILIE -> onFamilie()
            Ziel.SICHERHEIT -> onSicherheit()
            Ziel.DATEN -> onDaten()
            Ziel.GOOGLE -> onGoogle()
            Ziel.FUEHRUNG -> onFuehrung()
            Ziel.GEBURTSTAGE -> onGeburtstage()
            Ziel.FREIE_ZEIT -> onFreieZeit()
            Ziel.DRUCKEN -> onDrucken()
            Ziel.KARTEN -> onKarten()
            Ziel.ABSTIMMUNGEN -> WerKommt.oeffnenAbstimmungen()
            Ziel.TERMINE_TEILEN -> TerminAuswahl.oeffnen()
            Ziel.INFOS -> if (onInfos != null) onInfos() else seite = Seite.FUNKTIONEN
            else -> seite = z.seite()
        }
    }
    // Zurück-Taste: erst von der Unterseite zur Startseite, dann Suche leeren
    val hoch: () -> Unit = {
        when {
            seite == Seite.LIZENZEN || seite == Seite.IMPRESSUM || seite == Seite.NEUERUNGEN -> seite = Seite.UEBER
            startSeite != null && seite == startSeite -> onZurueck()
            else -> seite = null
        }
    }
    BackHandler(enabled = seite != null || frage.isNotEmpty()) { if (seite != null) hoch() else frage = "" }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(seite?.titel ?: "Einstellungen", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = {
                    IconButton(onClick = { if (seite != null) hoch() else onZurueck() }) {
                        Icon(Symbole.Zurueck, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innen ->
        AnimatedContent(
            targetState = seite,
            transitionSpec = {
                val hin = targetState != null
                (fadeIn(Bewegung.weich()) + slideInHorizontally(Bewegung.weich()) { if (hin) it / 5 else -it / 5 })
                    .togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2)))
            },
            label = "Seite",
            modifier = Modifier.padding(innen),
        ) { s ->
            Column(Modifier.fillMaxSize().verticalScroll(if (s == null) startRollen else rememberScrollState())) {
                Spacer(Modifier.height(4.dp))
                if (s == null) Startseite(einstellungen, konto, kalender, papierkorb, frage, { frage = it }, oeffnen)
                // Foldable und Tablet quer: Karten in zwei Spalten
                else KartenSpalten { when (s) {
                    Seite.AUSSEHEN -> AussehenEinstellungen(einstellungen)
                    Seite.KALENDER -> {
                        Gruppe { KalenderEinstellungen(einstellungen) { Ueberschrift(it) } }
                        Gruppe { FeiertagsEinstellungen(einstellungen, konto) { Ueberschrift(it) } }
                        Gruppe { CountdownEinstellungen(einstellungen) { Ueberschrift(it) } }
                        if (konto.hatFamilie && kalender != null) Gruppe { AlteTermineEinstellungen(konto, kalender) { Ueberschrift(it) } }
                    }
                    Seite.BENACHRICHTIGUNGEN -> {
                        BenachrichtigungsEinstellungen(einstellungen) { Ueberschrift(it) }
                    }
                    Seite.FUNKTIONEN -> Gruppe { FunktionsEinstellungen(einstellungen) { Ueberschrift(it) } }
                    Seite.KINDER -> {
                        Gruppe { KinderEinstellungen(einstellungen, onKinder) { Ueberschrift(it) } }
                        Gruppe { WandEinstellungen(einstellungen, onWand) { Ueberschrift(it) } }
                        Gruppe { KinderschutzEinstellungen(konto) { Ueberschrift(it) } }
                    }
                    Seite.KONTO -> KontoSeite(
                        konto = konto,
                        onName = { dialog = NAME },
                        onCode = { dialog = CODE },
                        onVerbinden = { dialog = GERAET },
                        onHolen = { onWillkommen(Schritt.WIEDERHERSTELLEN) },
                        onDiesesAbmelden = { dialog = TRENNEN },
                        onLoeschen = { dialog = LOESCHEN },
                        gruppe = { Gruppe(it) },
                        ueberschrift = { Ueberschrift(it) },
                    )
                    Seite.UEBER -> Gruppe {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { Text("FamilienZeit") },
                            supportingContent = {
                                Text(
                                    "Der Familienkalender von gamingdoodz\nKostenlos, ohne Werbung und ohne Tracking\n" +
                                        "Version ${de.gamingdoodz.familienzeit.BuildConfig.VERSION_NAME} · Build ${de.gamingdoodz.familienzeit.BuildConfig.VERSION_CODE}",
                                )
                            },
                            leadingContent = { HerzKachel() },
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        Eintrag(Symbole.Stern, "Neuerungen", "Was zuletzt dazukam") { seite = Seite.NEUERUNGEN }
                        Eintrag(Symbole.Info, "Lizenzen und Quellen", "Freie Bausteine, Schriften, Symbole und Daten") { seite = Seite.LIZENZEN }
                        Eintrag(Symbole.Person, "Impressum", "Wer die App anbietet, Kontakt") { seite = Seite.IMPRESSUM }
                        Fehlerbericht()
                    }
                    Seite.LIZENZEN -> LizenzenSeite({ Gruppe(it) }) { Ueberschrift(it) }
                    Seite.IMPRESSUM -> ImpressumSeite({ Gruppe(it) }) { Ueberschrift(it) }
                    Seite.NEUERUNGEN -> NeuerungenSeite({ Gruppe(it) }) { Ueberschrift(it) }
                } }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    KontoDialoge(konto, dialog) { dialog = null }
}

/**
 * Startseite: Suchfeld, dann Gruppen mit großen Kacheln (Symbol und kurzer Name, kein Erklärtext).
 * Beim Tippen ins Suchfeld stehen statt der Kacheln die passenden Einstellungen da.
 */
@Composable
private fun Startseite(
    einstellungen: Einstellungen,
    konto: Konto,
    kalender: Kalender?,
    papierkorb: Int,
    frage: String,
    onFrage: (String) -> Unit,
    onOeffnen: (Ziel) -> Unit,
) {
    val haptik = rememberHaptik()
    OutlinedTextField(
        value = frage,
        onValueChange = onFrage,
        placeholder = { Text("Einstellung suchen") },
        leadingIcon = { Icon(Symbole.Lupe, contentDescription = null) },
        trailingIcon = {
            if (frage.isNotEmpty()) IconButton(onClick = { onFrage("") }) { Icon(Symbole.Schliessen, contentDescription = "Suche leeren") }
        },
        singleLine = true,
        shape = RoundedCornerShape(50),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = kartenFarbe(),
            focusedContainerColor = kartenFarbe(),
            unfocusedBorderColor = Color.Transparent,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    )
    if (frage.isNotBlank()) {
        // „Alte Termine“ gibt es erst mit Familie
        val treffer = suchen(frage).filter { konto.hatFamilie || it.titel != ALTE_TERMINE }
        Gruppe {
            if (treffer.isEmpty()) {
                Text(
                    "Nichts gefunden. Versuch es mit einem anderen Wort.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
            treffer.forEach { t ->
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(t.titel) },
                    supportingContent = { Text(t.wo) },
                    trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
                    modifier = Modifier.clickable(role = Role.Button) { haptik.tippen(); onOeffnen(t.ziel) },
                )
            }
        }
        return
    }
    // Ganz oben, damit man auch findet, was man noch nicht kennt
    Gruppe {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { Text(FUEHRUNG_TITEL, fontWeight = FontWeight.SemiBold) },
            leadingContent = { Kachel(Symbole.Stern) },
            trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
            modifier = Modifier.clickable(role = Role.Button) { haptik.tippen(); onOeffnen(Ziel.FUEHRUNG) }.padding(top = 6.dp),
        )
    }
    val spalten = if (LocalConfiguration.current.screenWidthDp >= 600) 4 else 2
    GRUPPEN.forEachIndexed { i, (name, kacheln) ->
        Text(
            name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
        )
        kacheln.chunked(spalten).forEach { reihe ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                reihe.forEach { k ->
                    val zusatz = when (k.ziel) {
                        Ziel.PAPIERKORB -> if (papierkorb > 0) "$papierkorb" else null
                        Ziel.KINDER -> if (konto.kinderschutz) "PIN an" else null
                        Ziel.BENACHRICHTIGUNGEN -> if (einstellungen.ruhe) "Ruhezeit" else null
                        else -> null
                    }
                    GrosseKachel(k, zusatz, Modifier.weight(1f).fillMaxHeight()) { haptik.tippen(); onOeffnen(k.ziel) }
                }
                repeat(spalten - reihe.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        // Zu „Du und deine Familie“: breit, damit der Stand daneben Platz hat
        if (i == 0) SicherheitKarte(konto, kalender) { haptik.tippen(); onOeffnen(Ziel.SICHERHEIT) }
    }
}

/** „Sicherheit und Datenschutz“ mit dem Stand auf einen Blick. */
@Composable
private fun SicherheitKarte(konto: Konto, kalender: Kalender?, onClick: () -> Unit) {
    val app = LocalContext.current.applicationContext as FamilienZeit
    @Suppress("UNUSED_VARIABLE") val neuZeichnen = kalender?.zustand // Stand ändert sich mit dem Abgleich
    val familie = konto.familieId
    val tresor = kalender?.tresor
    Gruppe {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { Text(SICHERHEIT_TITEL, fontWeight = FontWeight.SemiBold) },
            supportingContent = {
                Text(
                    sicherheitKurz(
                        stand = if (familie != null) tresor?.stand(familie) else null,
                        stufe = if (familie != null) tresor?.stufe(familie) ?: 1 else 1,
                        sperreFehlt = sperreFehlt(),
                        spiegel = spiegelZielJetzt(app.spiegel),
                        aboAktiv = kalender?.aboAktiv,
                    ),
                )
            },
            leadingContent = { Kachel(Symbole.Schloss) },
            trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
            modifier = Modifier.clickable(role = Role.Button, onClick = onClick).padding(top = 6.dp),
        )
    }
}

/** Große Kachel: Symbol im Kreis, darunter der Name (höchstens zwei Zeilen), optional ein kleines Schild. */
@Composable
private fun GrosseKachel(k: KachelEintrag, zusatz: String?, modifier: Modifier, onClick: () -> Unit) {
    val form = MaterialTheme.shapes.large
    val schema = MaterialTheme.colorScheme
    Column(
        modifier
            .weicherSchatten(form, 3.dp)
            .clip(form)
            .background(kartenFarbe())
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 112.dp)
            .padding(14.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(48.dp).background(schema.primaryContainer.copy(alpha = 0.8f), CircleShape),
            ) { Icon(k.symbol, contentDescription = null, tint = schema.primary, modifier = Modifier.size(26.dp)) }
            Spacer(Modifier.weight(1f))
            if (zusatz != null) {
                Text(
                    zusatz,
                    style = MaterialTheme.typography.labelLarge,
                    color = schema.onSecondaryContainer,
                    maxLines = 1,
                    modifier = Modifier.background(schema.secondaryContainer, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            k.titel,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Eine Zeile der Übersicht: Symbol, Titel, kurzer Stand, Pfeil. */
@Composable
private fun Eintrag(symbol: ImageVector, titel: String, text: String, onClick: () -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(titel) },
        supportingContent = { Text(text) },
        leadingContent = { Kachel(symbol) },
        trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
private fun AussehenEinstellungen(einstellungen: Einstellungen) {
    val haptik = rememberHaptik()
    // Was man am häufigsten sucht, zuerst; auf dem Foldable steht es links, die Designs rechts
    Column {
        Gruppe {
            Ueberschrift("Hell oder dunkel")
            Umschalter(
                Darstellung.entries,
                einstellungen.darstellung,
                titel = { it.titel },
                onWahl = einstellungen::setzeDarstellung,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        Gruppe {
            Ueberschrift("Gut lesbar")
            SchriftEinstellung(einstellungen)
            Schaltzeile("Mehr Kontrast", "Leichter zu lesen", einstellungen.mehrKontrast, einstellungen::setzeMehrKontrast)
        }
    }
    Column {
        Gruppe {
            Ueberschrift("Design")
            DesignWahl(einstellungen, Design.entries.filter { it.jahreszeit == null })
            if (hintergrundFarbenMoeglich) {
                Schaltzeile("Farben vom Hintergrundbild", "Farben deines Handys", einstellungen.hintergrundFarben, einstellungen::setzeHintergrundFarben)
            }
        }
        Gruppe {
            Ueberschrift("Jahreszeiten und Feste")
            Schaltzeile("Mit der Jahreszeit wechseln", "Gerade ${einstellungen.jahreszeit.titel}", einstellungen.mitJahreszeit, einstellungen::setzeMitJahreszeit)
            // Die vielen Kacheln erst auf Wunsch, außer eine davon ist fest gewählt
            var alle by rememberSaveable { mutableStateOf(!einstellungen.mitJahreszeit && einstellungen.design.jahreszeit != null) }
            if (alle) {
                Unterzeile("Jahreszeiten")
                DesignWahl(einstellungen, Design.entries.filter { it.jahreszeit?.fest == false })
                Unterzeile("Feste")
                DesignWahl(einstellungen, Design.entries.filter { it.jahreszeit?.fest == true })
            } else {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text("Selbst eine aussuchen") },
                    supportingContent = { Text("Von Frühling bis Halloween") },
                    trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
                    modifier = Modifier.clickable(role = Role.Button) { haptik.tippen(); alle = true },
                )
            }
        }
        Gruppe {
            Ueberschrift("Bewegung")
            Schaltzeile("Animationen", "Beim Wechseln, Abhaken und Eintragen", einstellungen.animationen, einstellungen::setzeAnimationen)
            if (einstellungen.animationen) {
                Schaltzeile("Bewegter Hintergrund", "Zum Beispiel Schnee, Blätter oder Ballons", einstellungen.bewegterHintergrund, einstellungen::setzeBewegterHintergrund)
            }
        }
    }
}

@Composable
private fun Schaltzeile(titel: String, text: String, an: Boolean, onAendern: (Boolean) -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(titel) },
        supportingContent = { Text(text) },
        trailingContent = { Switch(checked = an, onCheckedChange = null) },
        modifier = Modifier.schalterZeile(an, onAendern),
    )
}

@Composable
private fun Ueberschrift(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 2.dp).semantics { heading() },
    )
}

/** Kleine Überschrift innerhalb einer Karte. */
@Composable
private fun Unterzeile(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).semantics { heading() },
    )
}

/** Zusammengehörige Einstellungen auf einer weißen Karte. */
@Composable
internal fun Gruppe(inhalt: @Composable ColumnScope.() -> Unit) {
    val form = MaterialTheme.shapes.large
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .weicherSchatten(form, 3.dp)
            .fillMaxWidth()
            .clip(form)
            .background(kartenFarbe())
            .padding(bottom = 6.dp),
        content = inhalt,
    )
}

/** Symbol auf einer kleinen, zart gefärbten Kachel. */
@Composable
internal fun Kachel(symbol: ImageVector, warnung: Boolean = false) {
    val schema = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .background(if (warnung) schema.errorContainer else schema.primaryContainer.copy(alpha = 0.7f), MaterialTheme.shapes.small),
    ) {
        Icon(symbol, contentDescription = null, tint = if (warnung) schema.error else schema.primary, modifier = Modifier.size(22.dp))
    }
}

/** Herz auf „Über die App“: klopft beim Antippen, und bei sieben schnellen Tipps steigen Herzen auf. */
@Composable
private fun HerzKachel() {
    val haptik = de.gamingdoodz.familienzeit.ui.theme.rememberHaptik()
    val klopfen = remember { androidx.compose.animation.core.Animatable(1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Box(
        Modifier
            .geheimTipp(
                anzahl = 7,
                onTipp = {
                    haptik.tippen()
                    scope.launch {
                        klopfen.snapTo(1.18f)
                        klopfen.animateTo(1f, Bewegung.weich())
                    }
                },
            ) {
                haptik.fertig()
                Versteck.zeigen(Spass.HERZEN)
            }
            .graphicsLayer {
                scaleX = klopfen.value
                scaleY = klopfen.value
            },
    ) { Kachel(Symbole.Herz) }
}

private const val NAME = "name"
private const val CODE = "code"
private const val GERAET = "geraet"
private const val TRENNEN = "trennen"
private const val LOESCHEN = "loeschen"

@Composable
private fun KontoDialoge(konto: Konto, dialog: String?, onSchliessen: () -> Unit) {
    val context = LocalContext.current
    val familien = (context.applicationContext as de.gamingdoodz.familienzeit.FamilienZeit).familien
    when (dialog) {
        NAME -> {
            val a = rememberAktion()
            NameAendern(
                titel = "Dein Name",
                alt = konto.name,
                aktion = a,
                // Der eigene Name gilt in allen Familien auf diesem Handy
                onSpeichern = { neu -> a.starte(onSchliessen) { familien.nameAendern(neu) } },
                onAbbrechen = onSchliessen,
            )
        }
        CODE -> konto.code?.let { code ->
            AlertDialog(
                onDismissRequest = onSchliessen,
                confirmButton = { TextButton(onClick = onSchliessen) { KnopfText("Fertig") } },
                text = { CodeKarte(code, onKopieren = { kopieren(context, code, geheim = true) }) },
            )
        }
        GERAET -> konto.code?.let { code -> GeraetVerbindenDialog(code, onSchliessen) }
        TRENNEN -> {
            val a = rememberAktion()
            Bestaetigen(
                titel = "Dieses Handy abmelden?",
                text = "FamilienZeit vergisst auf diesem Handy dein Konto, deine Familie und alle Termine. " +
                    "Auf dem Server bleibt alles: Du bleibst in der Familie, deine anderen Handys merken nichts. " +
                    "Danach fängt das Handy neu an, z. B. mit einem eigenen Konto für ein Kind.\n\n" +
                    "Ist das dein einziges Handy? Dann schreib dir vorher den Wiederherstellungscode auf.",
                knopf = "Abmelden",
                aktion = a,
                symbol = KontoSymbole.Verlassen,
                onJa = {
                    a.starte(onSchliessen) {
                        familien.diesesHandyAbmelden()
                        familien.wechseln(0, activity = context as? android.app.Activity)
                    }
                },
                onAbbrechen = onSchliessen,
            )
        }
        LOESCHEN -> {
            val a = rememberAktion()
            Bestaetigen(
                titel = "Konto und Daten löschen?",
                text = run {
                    // Alle Familien auf diesem Handy: gegründete verschwinden für alle
                    val eintraege = familien.liste()
                    val gegruendet = eintraege.filter { it.rolle == de.gamingdoodz.familienzeit.konto.Rolle.ERSTELLER }.map { it.name }
                    val weg = if (gegruendet.isEmpty()) "" else
                        "Du hast ${gegruendet.joinToString(" und ")} gegründet. Diese Familie wird mit allen Terminen für alle gelöscht. "
                    val alle = if (eintraege.size > 1) "Du verlässt dabei alle ${eintraege.size} Familien. " else ""
                    "Dein Konto wird vom Server gelöscht. " + weg + alle + "Das lässt sich nicht rückgängig machen."
                },
                knopf = "Endgültig löschen",
                aktion = a,
                symbol = KontoSymbole.Loeschen,
                onJa = {
                    a.starte(onSchliessen) {
                        if (familien.allesLoeschen()) familien.wechseln(0, activity = context as? android.app.Activity)
                    }
                },
                onAbbrechen = onSchliessen,
            )
        }
    }
}

/**
 * Nur sichtbar, wenn die App einen Fehler festgehalten hat: Bericht teilen (z. B. per WhatsApp an den Entwickler)
 * oder löschen. Der Bericht bleibt auf dem Handy, bis man ihn selbst teilt.
 */
@Composable
private fun Fehlerbericht() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var text by remember { mutableStateOf(de.gamingdoodz.familienzeit.Absturzprotokoll.text()) }
    val bericht = text ?: return
    val anzahl = Regex("^=== ", RegexOption.MULTILINE).findAll(bericht).count()
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Fehlerbericht teilen") },
        supportingContent = {
            Text(if (anzahl == 1) "Die App hat einen Fehler bemerkt. Teilen hilft, ihn zu beheben." else "Die App hat $anzahl Fehler bemerkt. Teilen hilft, sie zu beheben.")
        },
        leadingContent = { Kachel(Symbole.Warnung, warnung = true) },
        trailingContent = {
            androidx.compose.material3.TextButton(onClick = {
                de.gamingdoodz.familienzeit.Absturzprotokoll.leeren()
                text = null
            }) { Text("Löschen") }
        },
        modifier = Modifier.clickable {
            val senden = android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(android.content.Intent.EXTRA_SUBJECT, "FamilienZeit Fehlerbericht")
                .putExtra(android.content.Intent.EXTRA_TEXT, bericht)
            context.startActivity(android.content.Intent.createChooser(senden, "Fehlerbericht teilen"))
        },
    )
}
