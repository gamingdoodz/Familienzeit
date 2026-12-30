package de.gamingdoodz.familienzeit.ui.navigation

import de.gamingdoodz.familienzeit.ui.theme.DoppelBreite
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import de.gamingdoodz.familienzeit.MainActivity
import de.gamingdoodz.familienzeit.daten.FundArt
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.FamilienZeit
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import de.gamingdoodz.familienzeit.ui.familie.FamilienBlatt
import de.gamingdoodz.familienzeit.ui.familie.Wechsel
import de.gamingdoodz.familienzeit.ui.familie.WechselSchleier
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.daten.DatenBildschirm
import de.gamingdoodz.familienzeit.ui.daten.ImportBildschirm
import de.gamingdoodz.familienzeit.ui.daten.ImportQuelle
import de.gamingdoodz.familienzeit.ui.daten.Uebergabe
import de.gamingdoodz.familienzeit.ui.daten.UmzugBildschirm
import de.gamingdoodz.familienzeit.ui.daten.UmzugStand
import de.gamingdoodz.familienzeit.ui.foto.FotoBildschirm
import de.gamingdoodz.familienzeit.ui.foto.FotoUebergabe
import de.gamingdoodz.familienzeit.daten.KalenderLink
import de.gamingdoodz.familienzeit.daten.Textliste
import de.gamingdoodz.familienzeit.ui.einstellungen.EinstellungenBildschirm
import de.gamingdoodz.familienzeit.ui.einstellungen.PinAbfrage
import de.gamingdoodz.familienzeit.ui.einstellungen.Seite
import de.gamingdoodz.familienzeit.ui.kalender.Ansicht
import de.gamingdoodz.familienzeit.ui.einstellungen.ErlaubnisEinmalAnfragen
import de.gamingdoodz.familienzeit.ui.einkauf.EinkaufBildschirm
import de.gamingdoodz.familienzeit.ui.aufgaben.AufgabenBildschirm
import de.gamingdoodz.familienzeit.ui.essen.EssenBildschirm
import de.gamingdoodz.familienzeit.ui.infos.InfosBildschirm
import de.gamingdoodz.familienzeit.ui.pinnwand.PinnwandBildschirm
import de.gamingdoodz.familienzeit.ui.gruss.Anlass
import de.gamingdoodz.familienzeit.ui.gruss.GrussAuftrag
import de.gamingdoodz.familienzeit.ui.gruss.EinladungBildschirm
import de.gamingdoodz.familienzeit.ui.gruss.EinladungsAuftrag
import de.gamingdoodz.familienzeit.ui.gruss.Einladungskarte
import de.gamingdoodz.familienzeit.ui.gruss.GrussBildschirm
import de.gamingdoodz.familienzeit.ui.gruss.Kartenart
import de.gamingdoodz.familienzeit.ui.gruss.Grusskarte
import de.gamingdoodz.familienzeit.ui.gruss.KartenBildschirm
import de.gamingdoodz.familienzeit.ui.listen.Liste
import de.gamingdoodz.familienzeit.ui.listen.Werkzeuge
import de.gamingdoodz.familienzeit.ui.listen.Hauptrahmen
import de.gamingdoodz.familienzeit.daten.Aufgaben
import java.time.LocalDate
import de.gamingdoodz.familienzeit.ui.druck.DruckBildschirm
import de.gamingdoodz.familienzeit.ui.familie.EinladenBildschirm
import de.gamingdoodz.familienzeit.ui.familie.FamilieBildschirm
import de.gamingdoodz.familienzeit.ui.kalender.FREIE_ZEIT_WOCHEN
import de.gamingdoodz.familienzeit.ui.kalender.LocalUmfragen
import de.gamingdoodz.familienzeit.ui.kalender.WerKommt
import de.gamingdoodz.familienzeit.ui.kalender.WerKommtBildschirm
import de.gamingdoodz.familienzeit.ui.kalender.FreieZeitBildschirm
import de.gamingdoodz.familienzeit.ui.kalender.GeburtstagsBildschirm
import de.gamingdoodz.familienzeit.ui.kalender.KalenderBildschirm
import de.gamingdoodz.familienzeit.ui.kinder.KinderBildschirm
import de.gamingdoodz.familienzeit.ui.muell.MuellBildschirm
import de.gamingdoodz.familienzeit.ui.wand.WandBildschirm
import de.gamingdoodz.familienzeit.ui.konto.Schritt
import de.gamingdoodz.familienzeit.ui.konto.WillkommenBildschirm
import de.gamingdoodz.familienzeit.ui.termin.Auftrag
import de.gamingdoodz.familienzeit.ui.termin.Meldung
import de.gamingdoodz.familienzeit.ui.termin.TerminBearbeitenBildschirm
import de.gamingdoodz.familienzeit.ui.papierkorb.PapierkorbBildschirm
import de.gamingdoodz.familienzeit.ui.einstellungen.GoogleKalenderBildschirm
import de.gamingdoodz.familienzeit.ui.vorlagen.VorlageBearbeitenBildschirm
import de.gamingdoodz.familienzeit.ui.vorlagen.VorlagenBildschirm
import de.gamingdoodz.familienzeit.ui.personen.PersonBildschirm
import de.gamingdoodz.familienzeit.ui.suche.SucheBildschirm
import de.gamingdoodz.familienzeit.ui.daten.TerminAuswahl
import de.gamingdoodz.familienzeit.ui.daten.TerminAuswahlBildschirm
import de.gamingdoodz.familienzeit.ui.scanner.QrErgebnis
import de.gamingdoodz.familienzeit.ui.scanner.rememberQrScanner
import android.widget.Toast
import de.gamingdoodz.familienzeit.ui.suche.Suchfrage
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.hilfe.HILFE_TITEL
import de.gamingdoodz.familienzeit.ui.hilfe.HilfeBildschirm
import de.gamingdoodz.familienzeit.ui.hilfe.LocalTutorialStellen
import de.gamingdoodz.familienzeit.ui.hilfe.Tutorial
import de.gamingdoodz.familienzeit.ui.hilfe.TutorialStellen
import de.gamingdoodz.familienzeit.ui.hilfe.Vorschlag
import de.gamingdoodz.familienzeit.ui.hilfe.Weg
import de.gamingdoodz.familienzeit.ui.hilfe.rememberHilfeStand
import de.gamingdoodz.familienzeit.ui.hilfe.tutorialSchritte
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import androidx.compose.ui.semantics.clearAndSetSemantics
import de.gamingdoodz.familienzeit.ui.jahreszeit.Hintergrund
import de.gamingdoodz.familienzeit.ui.versteck.Versteck
import de.gamingdoodz.familienzeit.ui.versteck.VersteckSchicht
import de.gamingdoodz.familienzeit.ui.theme.LeseBreite
import de.gamingdoodz.familienzeit.ui.theme.MittigBegrenzt

@Composable
fun FamilienZeitApp(einstellungen: Einstellungen, konto: Konto, kalender: Kalender) {
    val familien = (LocalContext.current.applicationContext as de.gamingdoodz.familienzeit.FamilienZeit).familien
    // Seitliche Systemleisten (Handy quer: Navigationstasten rechts, Kamera-Aussparung) gelten für jeden Bildschirm:
    // hier einmal Abstand halten, dann rutscht nirgends ein Knopf darunter.
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        StartOderKalender(einstellungen, konto, kalender)
        // Wechsel zu einer anderen Familie: kurzer ruhiger Übergang, dann Neustart
        WechselSchleier(familien)
        VersteckSchicht()
    }
}

@Composable
private fun StartOderKalender(einstellungen: Einstellungen, konto: Konto, kalender: Kalender) {
    // Erster Start: Begrüßung statt Kalender. Danach nie wieder von selbst.
    AnimatedContent(
        targetState = konto.willkommenErledigt,
        transitionSpec = {
            (fadeIn(Bewegung.weich()) + scaleIn(Bewegung.weich(), initialScale = 0.96f))
                .togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2)))
        },
        label = "Start",
    ) { erledigt ->
        if (erledigt) {
            CompositionLocalProvider(LocalUmfragen provides kalender.umfragen.liste) { Hauptteil(einstellungen, konto, kalender) }
        } else {
            WillkommenBildschirm(
                konto,
                start = if (konto.offeneEinladung != null) Schritt.BEITRETEN else Schritt.START,
                onFertig = {},
                onNeu = einstellungen::fuehrungVormerken,
            )
        }
    }
}

@Composable
private fun Hauptteil(einstellungen: Einstellungen, konto: Konto, kalender: Kalender) {
    // Auf Wunsch (zum Beispiel Tablet der Kinder) gleich die Kinderansicht, mit dem Kalender dahinter
    val navigator = rememberNavigator(
        when {
            // Erster Start: das Tutorial liegt über dem Kalender
            einstellungen.fuehrungOffen -> listOf(Ziel.KALENDER)
            einstellungen.wandStart -> listOf(Ziel.KALENDER, Ziel.WAND)
            einstellungen.kinderStart -> listOf(Ziel.KALENDER, Ziel.KINDER)
            else -> listOf(Ziel.KALENDER)
        },
    )
    // Termin anlegen oder bearbeiten: was genau, und die Rückmeldung danach (mit Rückgängig)
    var auftrag by rememberSaveable(stateSaver = Auftrag.Saver) { mutableStateOf<Auftrag?>(null) }
    var meldung by remember { mutableStateOf<Meldung?>(null) }
    val oeffneTermin = { a: Auftrag ->
        auftrag = a
        navigator.geheZu(Ziel.TERMIN)
    }
    // Plus-Knopf im Widget: Formular für einen neuen Termin öffnen (Kinder dürfen nichts anlegen)
    LaunchedEffect(kalender.neuAnlegen) {
        val tag = kalender.neuAnlegen ?: return@LaunchedEffect
        kalender.neuAnlegen = null
        if (konto.darfSchreiben && navigator.aktuell != Ziel.WILLKOMMEN) oeffneTermin(Auftrag(null, tag))
    }
    var willkommenStart by rememberSaveable { mutableStateOf(Schritt.START) }
    // Person, die gerade bearbeitet wird ("" = neue Person)
    var personId by rememberSaveable { mutableStateOf("") }
    // Vorlage, die gerade bearbeitet wird ("" = neue Vorlage)
    var vorlageId by rememberSaveable { mutableStateOf("") }
    // Suche: bleibt stehen, solange man von dort aus einen Termin bearbeitet
    var suchText by rememberSaveable { mutableStateOf("") }
    var suchPersonen by rememberSaveable { mutableStateOf("") }
    // Bereich der unteren Leiste: null = Kalender, sonst eine Liste
    var bereich by rememberSaveable { mutableStateOf<Liste?>(null) }
    val bereiche = rememberSaveableStateHolder()
    // Aus der Suche angetippter Eintrag (id): der Bereich springt hin und zeigt ihn kurz umrandet
    var zeige by remember { mutableStateOf<String?>(null) }
    val gezeigt = { zeige = null }
    // Einkaufs- oder Aufgaben-Widget: gleich diesen Bereich zeigen
    LaunchedEffect(kalender.oeffneListe) {
        val name = kalender.oeffneListe ?: return@LaunchedEffect
        if (name == MainActivity.LISTE_FAMILIE) return@LaunchedEffect // siehe unten, die Seite kann eine PIN brauchen
        kalender.oeffneListe = null
        if (navigator.aktuell == Ziel.WILLKOMMEN) return@LaunchedEffect
        Liste.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?.takeIf { it in Liste.an(einstellungen.funktionen) }
            ?.let { bereich = it }
        while (navigator.aktuell != Ziel.KALENDER && navigator.kannZurueck) navigator.zurueck()
        if (name == MainActivity.LISTE_PINNWAND) navigator.geheZu(Ziel.PINNWAND)
    }
    val zeigeWillkommen = { s: Schritt ->
        willkommenStart = s
        navigator.geheZu(Ziel.WILLKOMMEN)
    }
    // Weitere Familie auf diesem Handy: eigenes Konto für Gründen/Beitreten, zählt erst mit Familie
    val context = LocalContext.current
    val app = context.applicationContext as de.gamingdoodz.familienzeit.FamilienZeit
    val familien = app.familien
    val scope = rememberCoroutineScope()
    var weitereKonto by remember { mutableStateOf<Konto?>(null) }
    var weitereFehler by remember { mutableStateOf<String?>(null) }
    var familienBlatt by remember { mutableStateOf(false) }
    val starteWeitere = { schritt: Schritt, code: String? ->
        scope.launch {
            try {
                val neu = familien.neuerPlatz()
                code?.let { neu.offeneEinladung = it }
                weitereKonto = neu
                zeigeWillkommen(schritt)
            } catch (e: Exception) {
                weitereFehler = e.message ?: "Das hat nicht geklappt."
            }
        }
        Unit
    }
    weitereKonto?.let { w -> LaunchedEffect(w.hatFamilie, w.wartetAuf) { if (w.hatFamilie || w.wartetAuf != null) familien.aufnehmen(w.platz) } }
    // Angezeigte Familie verlassen oder entfernt: zu einer anderen wechseln, wenn es eine gibt
    LaunchedEffect(konto.hatFamilie) { if (!konto.hatFamilie) familien.nachVerlust(context as? android.app.Activity) }
    // Auf einem anderen Handy abgemeldet (Meine Geräte): alles ist vergessen, App fängt neu an
    LaunchedEffect(familien.abgemeldet) { if (familien.abgemeldet) familien.wechseln(0, activity = context as? android.app.Activity) }
    // Einladungslink geöffnet: ohne Familie gleich zum Beitreten, sonst als weitere Familie anbieten.
    var zusaetzlich by remember { mutableStateOf<String?>(null) }
    // Kinderschutz: Einstellungen und Familie (Mitglieder, Familie löschen) erst nach der PIN
    var pinFuer by remember { mutableStateOf<Ziel?>(null) }
    val geschuetzt = { ziel: Ziel -> if (konto.kinderschutz) pinFuer = ziel else navigator.geheZu(ziel) }
    val oeffneEinstellungen = { geschuetzt(Ziel.EINSTELLUNGEN) }
    // „Ben möchte beitreten“ angetippt: zur Seite Familie, dort wird bestätigt
    LaunchedEffect(kalender.oeffneListe) {
        if (kalender.oeffneListe != MainActivity.LISTE_FAMILIE) return@LaunchedEffect
        kalender.oeffneListe = null
        if (navigator.aktuell != Ziel.FAMILIE && navigator.aktuell != Ziel.WILLKOMMEN) geschuetzt(Ziel.FAMILIE)
    }
    pinFuer?.let { ziel ->
        PinAbfrage(
            konto,
            onRichtig = {
                pinFuer = null
                navigator.geheZu(ziel)
            },
            onAbbrechen = { pinFuer = null },
            // Oben ist kein Platz für ein fünftes Symbol, darum geht die Kinderansicht von hier aus ohne PIN auf
            onKinder = {
                pinFuer = null
                navigator.geheZu(Ziel.KINDER)
            },
        )
    }
    LaunchedEffect(konto.offeneEinladung) {
        if (konto.offeneEinladung == null || navigator.aktuell == Ziel.WILLKOMMEN) return@LaunchedEffect
        if (konto.hatFamilie) {
            zusaetzlich = konto.offeneEinladung
            konto.offeneEinladung = null
        } else {
            zeigeWillkommen(Schritt.BEITRETEN)
        }
    }
    // QR-Code eines Bildschirms (Web-Oberfläche) gescannt: zur Familie, dort wird nachgefragt
    LaunchedEffect(konto.offeneKopplung) {
        if (konto.offeneKopplung != null && konto.hatFamilie && navigator.aktuell != Ziel.FAMILIE) geschuetzt(Ziel.FAMILIE)
    }
    // Termine übernehmen: woher (Handy oder Datei). Eine mit FamilienZeit geöffnete .ics-Datei startet gleich.
    var importQuelle by remember { mutableStateOf<ImportQuelle?>(null) }
    val oeffneImport = { q: ImportQuelle ->
        importQuelle = q
        navigator.geheZu(Ziel.IMPORT)
    }
    LaunchedEffect(Uebergabe.datei) {
        val uri = Uebergabe.datei ?: return@LaunchedEffect
        val weitere = Uebergabe.weitere
        Uebergabe.datei = null
        Uebergabe.weitere = emptyList()
        if (navigator.aktuell == Ziel.IMPORT) navigator.zurueck()
        oeffneImport(ImportQuelle.Datei(uri, weitere))
    }
    // Termine vom Foto: aus dem neuen Termin, dem Import-Assistenten oder ein an FamilienZeit geteiltes Bild
    var fotoStart by remember { mutableStateOf<android.net.Uri?>(null) }
    val oeffneFoto = { navigator.geheZu(Ziel.FOTO) }
    LaunchedEffect(FotoUebergabe.bild) {
        val uri = FotoUebergabe.bild ?: return@LaunchedEffect
        FotoUebergabe.bild = null
        if (navigator.aktuell == Ziel.FOTO) navigator.zurueck()
        fotoStart = uri
        navigator.geheZu(Ziel.FOTO)
    }
    // Termin als QR-Code scannen. Was darin steht, kommt von Fremden: immer erst die Vorschau, nichts wird geöffnet.
    val kontext = LocalContext.current
    val scanneTermin = rememberQrScanner(eintippen = false) { e ->
        when (e) {
            is QrErgebnis.Gelesen -> {
                // Aus dem neuen Termin heraus gescannt: das leere Formular braucht es dann nicht mehr
                if (navigator.aktuell == Ziel.TERMIN) navigator.zurueck()
                oeffneImport(ImportQuelle.QrCode(e.text))
            }
            QrErgebnis.NichtVerfuegbar -> Toast.makeText(kontext, "Scannen geht auf diesem Gerät nicht.", Toast.LENGTH_LONG).show()
            QrErgebnis.Abgebrochen -> Unit
        }
    }
    // Mehrere Termine ankreuzen und als Kalenderdatei schicken
    var auswahlVorn by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(TerminAuswahl.auftrag) {
        val vorn = TerminAuswahl.auftrag ?: return@LaunchedEffect
        TerminAuswahl.auftrag = null
        if (navigator.aktuell == Ziel.AUSWAHL) navigator.zurueck()
        auswahlVorn = vorn
        navigator.geheZu(Ziel.AUSWAHL)
    }
    // „Wer kommt?“ und Abstimmungen: aus dem Termin, dem Menü oder einer Benachrichtigung
    var werKommtTermin by rememberSaveable { mutableStateOf("") }
    var werKommtTag by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(WerKommt.auftrag, kalender.geladen) {
        val stelle = WerKommt.auftrag ?: return@LaunchedEffect
        if (!kalender.geladen || navigator.aktuell == Ziel.WILLKOMMEN) return@LaunchedEffect
        WerKommt.auftrag = null
        if (navigator.aktuell == Ziel.WER_KOMMT) navigator.zurueck()
        werKommtTermin = stelle.termin
        werKommtTag = stelle.tag?.toString().orEmpty()
        navigator.geheZu(Ziel.WER_KOMMT)
    }
    // Text an FamilienZeit geteilt: Kalendertext oder -Link übernehmen, sonst als Liste in den Umzugs-Assistenten
    LaunchedEffect(Uebergabe.text) {
        val text = Uebergabe.text ?: return@LaunchedEffect
        Uebergabe.text = null
        if (navigator.aktuell == Ziel.IMPORT) navigator.zurueck()
        val link = KalenderLink.finden(text)
        when {
            Textliste.istKalender(text) -> oeffneImport(ImportQuelle.Text(text))
            // Nur ein Kalender-Link (evtl. mit kurzem Begleittext)
            link != null && text.length < link.length + 80 -> oeffneImport(ImportQuelle.Link(link))
            else -> {
                UmzugStand.mitText(text)
                navigator.geheZu(Ziel.UMZUG)
            }
        }
    }
    // Grußkarte zum Geburtstag: aus der Benachrichtigung oder vom Geburtstag im Kalender
    var grussName by rememberSaveable { mutableStateOf("") }
    var grussAlter by rememberSaveable { mutableStateOf(-1) }
    var grussAnlass by rememberSaveable { mutableStateOf(Anlass.GEBURTSTAG) }
    // Einladungskarte: aus einem Termin oder aus der Auswahl unter „Karten“
    var einladung by rememberSaveable { mutableStateOf<EinladungsAuftrag?>(null) }
    var kartenArt by rememberSaveable { mutableStateOf(Kartenart.GRUESSE) }
    val kartenStand = rememberLazyGridState()
    val einladungenStand = rememberLazyGridState()
    LaunchedEffect(Einladungskarte.auftrag) {
        val e = Einladungskarte.auftrag ?: return@LaunchedEffect
        Einladungskarte.auftrag = null
        if (navigator.aktuell == Ziel.WILLKOMMEN) return@LaunchedEffect
        einladung = e
        navigator.geheZu(Ziel.EINLADUNGSKARTE)
    }
    LaunchedEffect(Grusskarte.auftrag) {
        val g = Grusskarte.auftrag ?: return@LaunchedEffect
        Grusskarte.auftrag = null
        if (navigator.aktuell == Ziel.WILLKOMMEN) return@LaunchedEffect
        if (navigator.aktuell == Ziel.GRUSS) navigator.zurueck()
        grussName = g.name
        grussAnlass = g.anlass
        grussAlter = g.alter ?: -1
        navigator.geheZu(Ziel.GRUSS)
    }
    // Termin, Tag oder Woche aus Benachrichtigung, Widget oder Handy-Kalender angetippt: von überall zum Kalender,
    // der zeigt es dann. Ein offenes Formular geht zu wie mit der Zurück-Taste, fragt also bei Eingaben erst nach.
    // Wer weiter bearbeitet, bekommt den Termin danach zu sehen.
    val zurueckTaste = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    LaunchedEffect(kalender.angetippt, navigator.aktuell) {
        if (kalender.oeffnen == null && kalender.oeffneWoche == null) return@LaunchedEffect
        if (navigator.aktuell == Ziel.WILLKOMMEN) return@LaunchedEffect
        pinFuer = null
        familienBlatt = false
        if (navigator.aktuell in FORMULARE && zurueckTaste != null) {
            zurueckTaste.onBackPressed()
            return@LaunchedEffect
        }
        bereich = null
        while (navigator.aktuell != Ziel.KALENDER && navigator.kannZurueck) navigator.zurueck()
    }
    zusaetzlich?.let { code ->
        ZusaetzlichBeitreten(
            familie = konto.familienName,
            moeglich = familien.weitereMoeglich,
            onJa = { zusaetzlich = null; starteWeitere(Schritt.BEITRETEN, code) },
            onNein = { zusaetzlich = null },
        )
    }
    if (familienBlatt) {
        FamilienBlatt(familien, onWeitere = { starteWeitere(Schritt.START, null) }, onSchliessen = { familienBlatt = false })
    }
    weitereFehler?.let { text ->
        AlertDialog(
            onDismissRequest = { weitereFehler = null },
            title = { Text("Gerade nicht möglich") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { weitereFehler = null }) { KnopfText("OK") } },
        )
    }
    // Hilfe: Stelle, Suche und aufgeklapptes Thema; von dort geöffnet auch die Unterseite der Einstellungen
    val hilfeStand = rememberHilfeStand()
    val oeffneHilfe: () -> Unit = {
        scope.launch { hilfeStand.vonVorn() }
        geschuetzt(Ziel.HILFE)
    }
    // Tutorial über dem Kalender: beim ersten Start von selbst, später aus der Hilfe
    var tutorial by rememberSaveable { mutableStateOf(false) }
    val tutorialStellen = remember { TutorialStellen() }
    val tutorialAn = (einstellungen.fuehrungOffen || tutorial) && navigator.aktuell == Ziel.KALENDER
    LaunchedEffect(tutorialAn) { if (tutorialAn) bereich = null }
    // Aus der Hilfe angetippte Ansicht (Tag, Woche …), der Kalender übernimmt sie
    var zeigeAnsicht by remember { mutableStateOf<Ansicht?>(null) }
    var einstellungsSeite by rememberSaveable { mutableStateOf<Seite?>(null) }
    // Einstellungen merken Unterseite und Stelle, solange man von dort aus woanders hingeht (Kinderansicht, Papierkorb …)
    LaunchedEffect(navigator.aktuell) {
        if (navigator.aktuell == Ziel.KALENDER) {
            einstellungsSeite = null
            (Seite.entries + null).forEach { bereiche.removeState(einstellungsPlatz(it)) }
        }
    }
    // Geburtstagskalender: Stelle bleibt, wenn man von dort aus einen Geburtstag bearbeitet
    val geburtstagsStand = rememberLazyListState()
    val oeffneGeburtstage: () -> Unit = {
        scope.launch { geburtstagsStand.scrollToItem(0) }
        navigator.geheZu(Ziel.GEBURTSTAGE)
    }
    // Freie Zeit: Stelle und Wochen bleiben, wenn man von dort aus etwas einträgt
    val freieZeitStand = rememberLazyListState()
    var freieZeitWochen by rememberSaveable { mutableStateOf(FREIE_ZEIT_WOCHEN) }
    val oeffneFreieZeit: () -> Unit = {
        scope.launch { freieZeitStand.scrollToItem(0) }
        freieZeitWochen = FREIE_ZEIT_WOCHEN
        navigator.geheZu(Ziel.FREIE_ZEIT)
    }
    val oeffneKarten: () -> Unit = {
        scope.launch { kartenStand.scrollToItem(0) }
        navigator.geheZu(Ziel.KARTEN)
    }
    val oeffneInfos = { navigator.geheZu(Ziel.INFOS) }.takeIf { einstellungen.an(Funktion.INFOS) }
    // Termine der anderen Familien auf diesem Handy, wenn sie mit im Kalender stehen sollen
    val fremde = {
        if (einstellungen.familienZusammen) app.andereFamilien() else emptyList()
    }
    val zumBereich: (Liste?) -> Unit = { l ->
        bereich = l
        while (navigator.aktuell != Ziel.KALENDER && navigator.kannZurueck) navigator.zurueck()
    }
    val zurAnsicht: (Ansicht) -> Unit = { a ->
        zeigeAnsicht = a
        zumBereich(null)
    }
    val zurSeite: (Seite) -> Unit = { seite ->
        einstellungsSeite = seite
        navigator.geheZu(Ziel.EINSTELLUNGEN)
    }
    // Anklickbare Wörter der Hilfe
    val hilfeZu: (Weg) -> Unit = { w ->
        when (w) {
            Weg.TUTORIAL -> {
                tutorial = true
                zumBereich(null)
            }
            Weg.TAG -> zurAnsicht(Ansicht.TAG)
            Weg.WOCHE -> zurAnsicht(Ansicht.WOCHE)
            Weg.MONAT -> zurAnsicht(Ansicht.MONAT)
            Weg.PLANER -> zurAnsicht(Ansicht.PLANER)
            Weg.AGENDA -> zurAnsicht(Ansicht.LISTE)
            Weg.EINKAUF -> zumBereich(Liste.EINKAUF)
            Weg.AUFGABEN -> zumBereich(Liste.AUFGABEN)
            Weg.ESSEN -> zumBereich(Liste.ESSEN)
            Weg.NEUER_TERMIN -> oeffneTermin(Auftrag(null, LocalDate.now()))
            Weg.SUCHE -> {
                suchText = ""
                suchPersonen = ""
                navigator.geheZu(Ziel.SUCHE)
            }
            Weg.INFOS -> navigator.geheZu(Ziel.INFOS)
            Weg.PINNWAND -> navigator.geheZu(Ziel.PINNWAND)
            Weg.FAMILIE -> navigator.geheZu(Ziel.FAMILIE)
            Weg.EINLADEN -> navigator.geheZu(Ziel.EINLADEN)
            Weg.MUELL -> navigator.geheZu(Ziel.MUELL)
            Weg.IMPORTIEREN -> {
                UmzugStand.neu()
                navigator.geheZu(Ziel.UMZUG)
            }
            Weg.SICHERN -> navigator.geheZu(Ziel.DATEN)
            Weg.FOTO -> oeffneFoto()
            Weg.VORLAGEN -> navigator.geheZu(Ziel.VORLAGEN)
            Weg.PAPIERKORB -> navigator.geheZu(Ziel.PAPIERKORB)
            Weg.KINDER -> navigator.geheZu(Ziel.KINDER)
            Weg.WAND -> navigator.geheZu(Ziel.WAND)
            Weg.DRUCKEN -> navigator.geheZu(Ziel.DRUCKEN)
            Weg.GEBURTSTAGE -> oeffneGeburtstage()
            Weg.FREIE_ZEIT -> oeffneFreieZeit()
            Weg.KARTEN -> oeffneKarten()
            Weg.ABSTIMMUNGEN -> WerKommt.oeffnenAbstimmungen()
            Weg.TERMINE_TEILEN -> TerminAuswahl.oeffnen()
            Weg.KINDER_UND_WAND -> zurSeite(Seite.KINDER)
            Weg.ERINNERUNGEN -> zurSeite(Seite.BENACHRICHTIGUNGEN)
            Weg.AUSSEHEN -> zurSeite(Seite.AUSSEHEN)
            Weg.KALENDER_EINSTELLUNGEN -> zurSeite(Seite.KALENDER)
            Weg.FUNKTIONEN -> zurSeite(Seite.FUNKTIONEN)
            Weg.KONTO -> zurSeite(Seite.KONTO)
            Weg.SICHERHEIT -> navigator.geheZu(Ziel.SICHERHEIT)
            Weg.ANDERE_KALENDER -> navigator.geheZu(Ziel.GOOGLE)
            // Erledigt die Hilfe selbst
            Weg.FERIEN, Weg.SPRACHE, Weg.WIDGET -> Unit
        }
    }
    // Sobald es eine Familie gibt, einmal um Erlaubnis für Benachrichtigungen bitten (nicht mitten im Tutorial)
    ErlaubnisEinmalAnfragen(aktiv = konto.hatFamilie && !einstellungen.fuehrungOffen && !tutorialAn)
    BackHandler(enabled = navigator.kannZurueck && navigator.aktuell != Ziel.WILLKOMMEN) { navigator.zurueck() }
    // In einer Liste führt Zurück erst zum Kalender
    BackHandler(enabled = navigator.aktuell == Ziel.KALENDER && bereich != null) { bereich = null }

    CompositionLocalProvider(LocalTutorialStellen provides tutorialStellen) { Box(Modifier.fillMaxSize()) {
    AnimatedContent(
        targetState = navigator.aktuell,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            // Unter dem Tutorial ist nichts bedienbar, also liest auch TalkBack dort nichts vor
            .then(if (tutorialAn) Modifier.clearAndSetSemantics {} else Modifier),
        transitionSpec = {
            val dauer = Bewegung.DAUER
            when {
                // Neuer Termin fährt von unten herein, wie ein Blatt Papier.
                targetState == Ziel.TERMIN || targetState == Ziel.PERSON || targetState == Ziel.VORLAGE ->
                    (slideInVertically(Bewegung.weich(dauer)) { it / 3 } + fadeIn(Bewegung.weich(dauer)))
                        .togetherWith(fadeOut(Bewegung.weich(dauer / 2)))
                initialState == Ziel.TERMIN || initialState == Ziel.PERSON || initialState == Ziel.VORLAGE ->
                    fadeIn(Bewegung.weich(dauer / 2))
                        .togetherWith(slideOutVertically(Bewegung.weich(dauer)) { it / 3 } + fadeOut(Bewegung.weich(dauer)))
                navigator.vorwaerts ->
                    (slideInHorizontally(Bewegung.weich(dauer)) { it / 4 } + fadeIn(Bewegung.weich(dauer)))
                        .togetherWith(slideOutHorizontally(Bewegung.weich(dauer)) { -it / 4 } + fadeOut(Bewegung.weich(dauer)))
                else ->
                    (slideInHorizontally(Bewegung.weich(dauer)) { -it / 4 } + fadeIn(Bewegung.weich(dauer)))
                        .togetherWith(slideOutHorizontally(Bewegung.weich(dauer)) { it / 4 } + fadeOut(Bewegung.weich(dauer)))
            }
        },
        label = "Bildschirm",
    ) { ziel ->
        Rahmen(ziel) {
        when (ziel) {
            // Hauptseite: unten Kalender und die eingeschalteten Listen. Zustand jedes Bereichs bleibt erhalten
            // (Ansicht, Blätterstand), auch wenn man zwischendurch einen Termin öffnet.
            Ziel.KALENDER -> {
                val ids = kalender.daten.personen.map { it.id }.toSet()
                val listen = Liste.an(einstellungen.funktionen)
                val aktiv = bereich?.takeIf { it in listen }
                // Oben rechts in jedem Hauptbereich gleich: Suche und Menü (Geburtstage, Freie Zeit, Grußkarten, Infos, Einstellungen)
                val werkzeuge = Werkzeuge(
                    onSuche = {
                        suchText = ""
                        suchPersonen = ""
                        navigator.geheZu(Ziel.SUCHE)
                    },
                    onEinstellungen = oeffneEinstellungen,
                    onGeburtstage = oeffneGeburtstage,
                    onFreieZeit = oeffneFreieZeit,
                    onDrucken = { navigator.geheZu(Ziel.DRUCKEN) },
                    onKarten = oeffneKarten,
                    onInfos = oeffneInfos,
                    onHilfe = oeffneHilfe,
                )
                Hauptrahmen(
                    bereich = aktiv,
                    werkzeuge = werkzeuge,
                    listen = listen,
                    onBereich = { bereich = it },
                    onVersteck = {
                        val heute = LocalDate.now()
                        Versteck.zeigen(Versteck.zumTag(heute, kalender.daten.personen.any { it.geburtstagIm(heute.year) == heute }))
                    },
                    // Bild nur zum passenden Design; die Bewegung geht mit jedem Design und folgt sonst dem Kalender
                    hintergrund = einstellungen.design.jahreszeit.let { bild ->
                        val bewegung = if (einstellungen.animationen && einstellungen.bewegterHintergrund) bild ?: einstellungen.jahreszeit else null
                        if (bild != null || bewegung != null) Hintergrund(bild, bewegung) else null
                    },
                    zahl = { l ->
                        when (l) {
                            Liste.EINKAUF -> kalender.einkauf.count { !it.erledigt }
                            Liste.AUFGABEN -> Aufgaben.liste(kalender.aufgaben, kalender.haken, LocalDate.now(), personen = ids).offenHeute
                            Liste.ESSEN, Liste.INFOS -> 0
                        }
                    },
                ) { b ->
                    bereiche.SaveableStateProvider(b?.name ?: "kalender") {
                        when (b) {
                            null -> KalenderBildschirm(
                                kalender = kalender,
                                darfSchreiben = konto.darfSchreiben,
                                meldung = meldung,
                                onMeldungWeg = { meldung = null },
                                onNeuerTermin = { tag -> oeffneTermin(Auftrag(null, tag)) },
                                onBearbeiten = oeffneTermin,
                                onMeldung = { meldung = it },
                                onFamilie = { geschuetzt(Ziel.FAMILIE) },
                                onEinstellungen = werkzeuge.onEinstellungen,
                                startAnsicht = Ansicht.entries.firstOrNull { it.name == einstellungen.startAnsicht } ?: Ansicht.WOCHE,
                                onSuche = werkzeuge.onSuche,
                                onGeburtstage = werkzeuge.onGeburtstage,
                                onFreieZeit = werkzeuge.onFreieZeit,
                                onDrucken = werkzeuge.onDrucken,
                                onKarten = werkzeuge.onKarten,
                                onInfos = werkzeuge.onInfos,
                                countdown = einstellungen.countdownZeigen,
                                geburtstagCountdown = einstellungen.geburtstagCountdown,
                                familie = konto.familienName.ifBlank { "Familie" }.takeIf { familien.mehrere },
                                onFamilienwahl = { familienBlatt = true },
                                onHilfe = oeffneHilfe,
                                zeige = zeigeAnsicht,
                                onGezeigt = { zeigeAnsicht = null },
                                hinweis = {
                                    androidx.compose.foundation.layout.Column {
                                        de.gamingdoodz.familienzeit.ui.einstellungen.NeuerungenHinweis(einstellungen) { oeffneHilfe() }
                                        de.gamingdoodz.familienzeit.ui.einstellungen.BundeslandHinweis(einstellungen, konto)
                                        de.gamingdoodz.familienzeit.ui.einstellungen.SperreHinweis(einstellungen, konto.hatFamilie)
                                    }
                                },
                                fremde = fremde(),
                            )
                            Liste.EINKAUF -> EinkaufBildschirm(
                                kalender, konto.darfSchreiben, onZurueck = null, darfAbhaken = konto.darfAbhaken,
                                essen = einstellungen.an(Funktion.ESSEN),
                                zeige = zeige.takeIf { aktiv == Liste.EINKAUF }, onGezeigt = gezeigt,
                            )
                            Liste.AUFGABEN -> AufgabenBildschirm(
                                kalender, konto.darfSchreiben, onZurueck = null,
                                zeige = zeige.takeIf { aktiv == Liste.AUFGABEN }, onGezeigt = gezeigt,
                            )
                            Liste.ESSEN -> EssenBildschirm(
                                kalender, konto.darfSchreiben, onZurueck = null,
                                einkauf = einstellungen.an(Funktion.EINKAUF), onZurEinkaufsliste = { bereich = Liste.EINKAUF },
                                zeige = zeige.takeIf { aktiv == Liste.ESSEN }, onGezeigt = gezeigt,
                            )
                            Liste.INFOS -> InfosBildschirm(kalender, konto.darfSchreiben, onZurueck = null)
                        }
                    }
                }
            }
            Ziel.SUCHE -> SucheBildschirm(
                kalender,
                arten = Liste.an(einstellungen.funktionen).mapNotNull { fundArt(it) }.toSet(),
                zuerst = bereich?.let { fundArt(it) },
                onListe = { t ->
                    bereich = Liste.entries.first { fundArt(it) == t.art }
                    zeige = t.id
                    while (navigator.aktuell != Ziel.KALENDER && navigator.kannZurueck) navigator.zurueck()
                },
                darfSchreiben = konto.darfSchreiben,
                frage = Suchfrage(suchText, suchPersonen.split(',').filter { it.isNotBlank() }.toSet()),
                onFrage = { f ->
                    suchText = f.text
                    suchPersonen = f.personen.joinToString(",")
                },
                onZurueck = navigator::zurueck,
                onBearbeiten = oeffneTermin,
            )
            Ziel.KINDER -> KinderBildschirm(kalender, einstellungen, onZurueck = navigator::zurueck)
            Ziel.WAND -> WandBildschirm(kalender, einstellungen, onZurueck = navigator::zurueck)
            Ziel.TERMIN -> {
                val a = auftrag
                if (a == null) {
                    LaunchedEffect(Unit) { navigator.zurueck() }
                } else {
                    TerminBearbeitenBildschirm(
                        kalender,
                        a,
                        onFertig = { m ->
                            meldung = m
                            navigator.zurueck()
                        },
                        onFoto = {
                            navigator.zurueck()
                            oeffneFoto()
                        },
                        onQr = scanneTermin,
                    )
                }
            }
            Ziel.FAMILIE -> FamilieBildschirm(
                konto,
                kalender,
                onZurueck = navigator::zurueck,
                onWillkommen = zeigeWillkommen,
                onEinladen = { navigator.geheZu(Ziel.EINLADEN) },
                onPerson = { id ->
                    personId = id
                    navigator.geheZu(Ziel.PERSON)
                },
                onWeitere = { starteWeitere(Schritt.START, null) },
            )
            Ziel.SICHERHEIT -> de.gamingdoodz.familienzeit.ui.einstellungen.SicherheitBildschirm(
                konto,
                kalender,
                (LocalContext.current.applicationContext as FamilienZeit).spiegel,
                onZurueck = navigator::zurueck,
                onAndereKalender = { navigator.geheZu(Ziel.GOOGLE) },
                onFamilie = { navigator.geheZu(Ziel.FAMILIE) },
            )
            Ziel.INFOS -> InfosBildschirm(kalender, konto.darfSchreiben, onZurueck = navigator::zurueck)
            Ziel.PINNWAND -> PinnwandBildschirm(kalender, konto.darfSchreiben, onZurueck = navigator::zurueck)
            Ziel.KARTEN -> KartenBildschirm(
                onZurueck = navigator::zurueck,
                onAnlass = {
                    grussName = ""
                    grussAlter = -1
                    grussAnlass = it
                    navigator.geheZu(Ziel.GRUSS)
                },
                art = kartenArt,
                onArt = { kartenArt = it },
                onEinladung = { Einladungskarte.auftrag = EinladungsAuftrag(it, Einladungskarte.leer(it, LocalDate.now()), ausTermin = false) },
                stand = kartenStand,
                einladungenStand = einladungenStand,
            )
            Ziel.EINLADUNGSKARTE -> einladung?.let { e ->
                val ich = kalender.daten.personen.firstOrNull { it.nutzer != null && it.nutzer == konto.nutzerId }?.name
                key(e) { EinladungBildschirm(e, von = ich ?: konto.name, daten = kalender.daten, onZurueck = navigator::zurueck) }
            }
            Ziel.GRUSS -> {
                // Absender: eigene Person in der Familie, sonst der Name im Konto
                val ich = kalender.daten.personen.firstOrNull { it.nutzer != null && it.nutzer == konto.nutzerId }?.name
                // Kommt ein neuer Gruß, während schon eine Karte offen ist, fängt sie von vorn an
                key(grussName, grussAnlass) {
                    GrussBildschirm(
                        GrussAuftrag(grussName, grussAlter.takeIf { it > 0 }, grussAnlass),
                        von = ich ?: konto.name,
                        onZurueck = navigator::zurueck,
                    )
                }
            }
            Ziel.PERSON -> PersonBildschirm(kalender, konto, personId, onZurueck = navigator::zurueck)
            Ziel.EINLADEN -> EinladenBildschirm(konto, onZurueck = navigator::zurueck)
            Ziel.EINSTELLUNGEN -> bereiche.SaveableStateProvider(remember { einstellungsPlatz(einstellungsSeite) }) { EinstellungenBildschirm(
                einstellungen,
                konto,
                onZurueck = {
                    einstellungsSeite = null
                    navigator.zurueck()
                },
                onWillkommen = zeigeWillkommen,
                papierkorb = kalender.daten.papierkorb.size,
                onPapierkorb = { navigator.geheZu(Ziel.PAPIERKORB) },
                vorlagen = kalender.daten.vorlagen.size,
                onVorlagen = { navigator.geheZu(Ziel.VORLAGEN) },
                onKinder = { navigator.geheZu(Ziel.KINDER) },
                onWand = { navigator.geheZu(Ziel.WAND) },
                onDaten = { navigator.geheZu(Ziel.DATEN) },
                onGoogle = { navigator.geheZu(Ziel.GOOGLE) },
                onMuell = { navigator.geheZu(Ziel.MUELL) },
                onFamilie = { navigator.geheZu(Ziel.FAMILIE) },
                onSicherheit = { navigator.geheZu(Ziel.SICHERHEIT) },
                onHilfe = oeffneHilfe,
                onGeburtstage = oeffneGeburtstage,
                onFreieZeit = oeffneFreieZeit,
                onDrucken = { navigator.geheZu(Ziel.DRUCKEN) },
                onKarten = oeffneKarten,
                onInfos = oeffneInfos,
                startSeite = einstellungsSeite,
                kalender = kalender,
            ) }
            Ziel.GEBURTSTAGE -> {
                val eigene = kalender.daten
                val andere = fremde()
                GeburtstagsBildschirm(
                    remember(eigene, andere) { de.gamingdoodz.familienzeit.daten.Gemeinsam.zusammen(eigene, andere) },
                    darfSchreiben = konto.darfSchreiben,
                    onZurueck = navigator::zurueck,
                    onTermin = oeffneTermin,
                    meldung = meldung,
                    onMeldungWeg = { meldung = null },
                    stand = geburtstagsStand,
                    onStammbaum = { oeffneImport(ImportQuelle.Stammbaum) },
                    onKontakte = { oeffneImport(ImportQuelle.Kontakte) },
                )
            }
            Ziel.DRUCKEN -> DruckBildschirm(kalender.daten, kalender.aufgaben, kalender.essen, onZurueck = navigator::zurueck, haken = kalender.haken, infos = kalender.infos)
            Ziel.AUSWAHL -> {
                val eigene = kalender.daten
                val andere = fremde()
                TerminAuswahlBildschirm(
                    remember(eigene, andere) { de.gamingdoodz.familienzeit.daten.Gemeinsam.zusammen(eigene, andere) },
                    vorn = auswahlVorn,
                    onZurueck = navigator::zurueck,
                )
            }
            Ziel.WER_KOMMT -> {
                val roh = kalender.daten.termin(werKommtTermin)?.takeIf { !it.imPapierkorb }
                // Inzwischen gelöscht (auch von jemand anderem): zurück
                LaunchedEffect(roh == null) { if (werKommtTermin.isNotEmpty() && roh == null && navigator.aktuell == Ziel.WER_KOMMT) navigator.zurueck() }
                val tag = werKommtTag.ifEmpty { null }?.let(LocalDate::parse)
                // key: beim Wechsel zu einem anderen Termin fängt die Seite frisch an
                if (werKommtTermin.isEmpty() || roh != null) key(werKommtTermin, werKommtTag) {
                    WerKommtBildschirm(
                        kalender.umfragen,
                        kalender.daten,
                        ich = konto.nutzerId,
                        meinName = konto.name,
                        darfSchreiben = konto.darfSchreiben,
                        // Serie: das angetippte Mal
                        termin = roh?.let { t -> if (t.wiederholung != null && tag != null) t.vorkommenAm(tag) ?: t else t },
                        onZurueck = navigator::zurueck,
                        onTermin = oeffneTermin,
                        onVerschieben = { kalender.terminSpeichern(it) },
                    )
                }
            }
            Ziel.FREIE_ZEIT -> FreieZeitBildschirm(
                kalender.daten,
                einstellungen,
                darfSchreiben = konto.darfSchreiben,
                onZurueck = navigator::zurueck,
                onTermin = oeffneTermin,
                wochen = freieZeitWochen,
                onMehrWochen = { freieZeitWochen += FREIE_ZEIT_WOCHEN },
                meldung = meldung,
                onMeldungWeg = { meldung = null },
                stand = freieZeitStand,
            )
            Ziel.HILFE -> HilfeBildschirm(
                einstellungen,
                konto,
                kalender,
                stand = hilfeStand,
                onWeg = hilfeZu,
                onTermin = oeffneTermin,
                onZurueck = navigator::zurueck,
                meldung = meldung,
                onMeldung = { meldung = it },
            )
            Ziel.MUELL -> MuellBildschirm(
                (LocalContext.current.applicationContext as FamilienZeit).muell,
                kalender,
                konto,
                onZurueck = navigator::zurueck,
                onFoto = oeffneFoto,
            )
            Ziel.GOOGLE -> GoogleKalenderBildschirm(
                kalender,
                (LocalContext.current.applicationContext as FamilienZeit).spiegel,
                konto,
                onZurueck = navigator::zurueck,
            )
            Ziel.VORLAGEN -> VorlagenBildschirm(kalender, konto.darfSchreiben, onZurueck = navigator::zurueck, onBearbeiten = { id ->
                vorlageId = id
                navigator.geheZu(Ziel.VORLAGE)
            })
            Ziel.VORLAGE -> VorlageBearbeitenBildschirm(kalender, vorlageId, onZurueck = navigator::zurueck)
            Ziel.PAPIERKORB -> PapierkorbBildschirm(kalender, konto.darfSchreiben, onZurueck = navigator::zurueck)
            Ziel.DATEN -> DatenBildschirm(kalender, konto.darfSchreiben, onZurueck = navigator::zurueck, onImport = oeffneImport, onImportieren = {
                UmzugStand.neu()
                navigator.geheZu(Ziel.UMZUG)
            })
            Ziel.UMZUG -> UmzugBildschirm(kalender, konto.darfSchreiben, onZurueck = navigator::zurueck, onImport = oeffneImport, onFoto = oeffneFoto, onQr = scanneTermin)
            Ziel.FOTO -> FotoBildschirm(
                kalender,
                konto.darfSchreiben,
                start = fotoStart,
                onFertig = {
                    fotoStart = null
                    navigator.zurueck()
                },
                onSelbst = {
                    fotoStart = null
                    navigator.zurueck()
                    oeffneTermin(Auftrag(null, LocalDate.now()))
                },
            )
            Ziel.IMPORT -> {
                val q = importQuelle
                if (q == null) {
                    LaunchedEffect(Unit) { navigator.zurueck() }
                } else {
                    ImportBildschirm(kalender, konto.darfSchreiben, q, onUebernommen = UmzugStand::termineFertig, onFertig = {
                        navigator.zurueck()
                        // Datei, Link oder Handy-Kalender direkt übernommen: nicht noch einmal „Woher?“ zeigen
                        if (navigator.aktuell == Ziel.UMZUG && UmzugStand.direktFertig) {
                            UmzugStand.neu()
                            navigator.zurueck()
                        }
                    })
                }
            }
            Ziel.WILLKOMMEN -> {
                val w = weitereKonto
                if (w == null) {
                    WillkommenBildschirm(
                        konto,
                        start = willkommenStart,
                        onFertig = {
                            navigator.zurueck()
                            // Gerade gegründet oder beigetreten: zum Kalender, dort beginnt das Tutorial
                            if (einstellungen.fuehrungOffen) zumBereich(null)
                        },
                        onAbbrechen = navigator::zurueck,
                        onNeu = einstellungen::fuehrungVormerken,
                    )
                } else {
                    // Weitere Familie: nach dem Gründen/Beitreten gleich dorthin wechseln
                    WillkommenBildschirm(
                        w,
                        start = willkommenStart,
                        weitere = true,
                        onFertig = {
                            familien.aufnehmen(w.platz)
                            Wechsel.starten(familien, w.platz)
                        },
                        onAbbrechen = {
                            // Wartet noch: neu starten, damit die App für diese Familie im Hintergrund mit nachsieht
                            if (w.wartetAuf != null) familien.wechseln(familien.aktiv, activity = context as? android.app.Activity)
                            weitereKonto = null
                            scope.launch { familien.verwerfen(w.platz) }
                            navigator.zurueck()
                        },
                    )
                }
            }
        }
        }
    }
    if (tutorialAn) {
        val fertig: () -> Unit = {
            tutorial = false
            if (einstellungen.fuehrungOffen) einstellungen.fuehrungFertig()
        }
        Tutorial(
            schritte = tutorialSchritte(konto.darfSchreiben, Liste.an(einstellungen.funktionen).map { it.titel }),
            stellen = tutorialStellen,
            vorschlaege = buildList {
                if (konto.hatFamilie && konto.istErsteller) add(Vorschlag(Symbole.PersonPlus, "Jemanden einladen") { fertig(); navigator.geheZu(Ziel.EINLADEN) })
                if (konto.darfSchreiben) add(Vorschlag(Symbole.Muell, "Müllkalender einrichten") { fertig(); navigator.geheZu(Ziel.MUELL) })
                add(Vorschlag(Symbole.Frage, HILFE_TITEL) { fertig(); oeffneHilfe() })
            },
            onFertig = fertig,
        )
    }
    } }
}

/**
 * Tablet und Foldable: Formulare und Einstellungen mittig und höchstens [LeseBreite] breit,
 * statt über den ganzen Bildschirm gezogen. Kalender, Kinderansicht und Wandmodus nutzen die ganze Breite.
 */
@Composable
private fun Rahmen(ziel: Ziel, inhalt: @Composable () -> Unit) {
    if (ziel == Ziel.KALENDER || ziel == Ziel.KINDER || ziel == Ziel.WAND) inhalt()
    else MittigBegrenzt(if (doppelt() && ziel in ZWEISPALTIG) DoppelBreite else LeseBreite, inhalt)
}

/** Formulare, die beim Zurückgehen nachfragen, wenn etwas eingegeben ist. */
private val FORMULARE = setOf(Ziel.TERMIN, Ziel.PERSON, Ziel.VORLAGE)

/** Seiten, die auf Foldable und Tablet quer zwei Spalten haben. */
private val ZWEISPALTIG = setOf(
    Ziel.TERMIN, Ziel.VORLAGE, Ziel.PERSON, Ziel.FAMILIE, Ziel.INFOS, Ziel.PINNWAND, Ziel.EINSTELLUNGEN, Ziel.VORLAGEN, Ziel.PAPIERKORB, Ziel.SUCHE, Ziel.GEBURTSTAGE, Ziel.FREIE_ZEIT, Ziel.DRUCKEN, Ziel.KARTEN, Ziel.GRUSS, Ziel.EINLADUNGSKARTE, Ziel.SICHERHEIT, Ziel.WER_KOMMT, Ziel.HILFE,
)

@Composable
private fun ZusaetzlichBeitreten(familie: String, moeglich: Boolean, onJa: () -> Unit, onNein: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNein,
        title = { Text(if (moeglich) "Weitere Familie beitreten?" else "Schon genug Familien") },
        text = {
            Text(
                if (moeglich) {
                    "Du bist schon in ${familie.ifBlank { "einer Familie" }}. Du kannst trotzdem beitreten, zum Beispiel " +
                        "der Familie von Freunden. Deine Familie bleibt, du wechselst einfach zwischen euren Kalendern."
                } else {
                    "Auf diesem Handy sind schon 5 Familien. Verlasse zuerst eine unter Einstellungen → Familie."
                },
            )
        },
        confirmButton = {
            if (moeglich) TextButton(onClick = onJa) { KnopfText("Beitreten") } else TextButton(onClick = onNein) { KnopfText("Verstanden") }
        },
        dismissButton = { if (moeglich) TextButton(onClick = onNein) { KnopfText("Abbrechen") } },
    )
}

/** Unter diesem Namen merkt sich die App die Einstellungen; von der Hilfe aus geöffnete Unterseiten für sich. */
private fun einstellungsPlatz(start: Seite?) = "einstellungen-${start?.name.orEmpty()}"

/** Was die Suche in dieser Liste findet (Infos noch nicht). */
private fun fundArt(liste: Liste): FundArt? = when (liste) {
    Liste.EINKAUF -> FundArt.EINKAUF
    Liste.AUFGABEN -> FundArt.AUFGABE
    Liste.ESSEN -> FundArt.GERICHT
    Liste.INFOS -> null
}
