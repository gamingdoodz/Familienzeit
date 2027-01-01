package de.gamingdoodz.familienzeit.ui.daten

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import androidx.compose.ui.semantics.stateDescription
import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.FamilienZeit
import de.gamingdoodz.familienzeit.daten.FremderTermin
import de.gamingdoodz.familienzeit.daten.HandyKalender
import de.gamingdoodz.familienzeit.daten.Ergaenzen
import de.gamingdoodz.familienzeit.daten.Ics
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.KalenderLink
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Sicherung
import de.gamingdoodz.familienzeit.daten.Stammbaum
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Uebernahme
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.kalender.uhrzeit
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.PersonenWahl
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter

/** Eine Kalenderdatei, die mit FamilienZeit geöffnet wurde (aus Mail, WhatsApp, Dateien …). */
object Uebergabe {
    var datei by mutableStateOf<Uri?>(null)

    /** Zu [datei] noch weitere: Manche Handys teilen mehrere Kontakte einzeln. Vor [datei] setzen. */
    var weitere: List<Uri> = emptyList()

    /** Text, der an FamilienZeit geteilt wurde (Liste aus einer anderen App, Kalender-Link oder Kalendertext). */
    var text by mutableStateOf<String?>(null)
}

/** Woher die Termine kommen. */
sealed interface ImportQuelle {
    /** Kalender auf dem Handy (Google, Samsung, Outlook …). */
    data object Handy : ImportQuelle

    /** ICS-Datei (gewählt oder mit FamilienZeit geöffnet). */
    data class Datei(val uri: Uri, /** Mehrere geteilte Kontakte. */ val weitere: List<Uri> = emptyList()) : ImportQuelle

    /** Kalender-Link einer anderen App (FamilyWall, Cozi, iCloud …), wird einmal abgeholt. */
    data class Link(val url: String, val name: String? = null) : ImportQuelle

    /** Kalendertext, z. B. an FamilienZeit geteilt. */
    data class Text(val ics: String) : ImportQuelle

    /** Geburtstage aus einem Stammbaum: erst die Anleitung, dann die Datei. */
    data object Stammbaum : ImportQuelle

    /** Geburtstage aus den Kontakten: nur die, die man auswählt, ohne Zugriff auf das Adressbuch. */
    data object Kontakte : ImportQuelle

    /** Gescannter QR-Code, auch von Fremden: was kein Termin ist, wird nie geöffnet. */
    data class QrCode(val text: String) : ImportQuelle
}

internal enum class ImportSchritt { ERLAUBNIS, KALENDER, ANLEITUNG, LADEN, STAMMBAUM, VORSCHAU, FERTIG, FEHLER }

/** Höchstens so viele Termine auf einmal (mehr ist kein Familienkalender, sondern ein Versehen). */
private const val HOECHSTENS = 3000

/** In einem QR-Code steckt höchstens eine Handvoll Termine. */
private const val HOECHSTENS_QR = 20

/** Termine übernehmen: Quelle wählen, Vorschau mit Für-wen, übernehmen, bei Bedarf rückgängig. */
@Composable
fun ImportBildschirm(
    kalender: Kalender,
    darfSchreiben: Boolean,
    quelle: ImportQuelle,
    onFertig: () -> Unit,
    /** So viele Termine wurden übernommen (0 nach Rückgängig), für den Umzugs-Assistenten. */
    onUebernommen: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as FamilienZeit
    val handy = remember { HandyKalender(context) }
    val scope = rememberCoroutineScope()

    var schritt by remember {
        mutableStateOf(
            when (quelle) {
                ImportQuelle.Handy -> ImportSchritt.ERLAUBNIS
                ImportQuelle.Stammbaum, ImportQuelle.Kontakte -> ImportSchritt.ANLEITUNG
                else -> ImportSchritt.LADEN
            },
        )
    }
    // Aus der Stammbaum-Anleitung heraus gewählte Datei
    var stammbaumDatei by remember { mutableStateOf<Uri?>(null) }
    var stammbaum by remember { mutableStateOf<StammbaumStand?>(null) }
    var menschen by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var fehler by remember { mutableStateOf("") }
    var quellen by remember { mutableStateOf<List<HandyKalender.Quelle>>(emptyList()) }
    var gewaehlt by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var fremde by remember { mutableStateOf<List<FremderTermin>>(emptyList()) }
    var name by remember { mutableStateOf("") }
    var fuer by remember { mutableStateOf<List<String>>(emptyList()) }
    var nurKommende by remember { mutableStateOf(true) }
    var ergebnis by remember { mutableStateOf<Uebernahme.Ergebnis?>(null) }
    var laeuft by remember { mutableStateOf(false) }
    var uebernommen by remember { mutableStateOf<List<Termin>>(emptyList()) }
    var ergaenzt by remember { mutableStateOf<List<Ergaenzen.Ergaenzung>>(emptyList()) }

    fun kalenderLaden() {
        schritt = ImportSchritt.LADEN
        scope.launch {
            quellen = withContext(Dispatchers.IO) { handy.quellen() }
            gewaehlt = quellen.filter { it.art == HandyKalender.Art.NORMAL && it.anzahl > 0 }.map { it.id }.toSet()
            schritt = ImportSchritt.KALENDER
        }
    }

    val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ja ->
        if (ja) kalenderLaden() else fehler = "verweigert"
    }

    // Ist es ein Stammbaum, kommt erst die Auswahl der Personen
    suspend fun alsStammbaum(uri: Uri): Boolean {
        val datei = Dateien.stammbaum(context, uri) ?: return false
        val eintraege = withContext(Dispatchers.Default) { Stammbaum.eintraege(datei, kalender.daten) }
        if (eintraege.isEmpty()) {
            fehler = "In diesem Stammbaum steht bei niemandem ein vollständiger Geburtstag."
            schritt = ImportSchritt.FEHLER
        } else {
            stammbaum = StammbaumStand(eintraege, datei.unvollstaendig)
            menschen = eintraege.indices.filter { eintraege[it].vorgewaehlt }.toSet()
            name = "Aus dem Stammbaum"
            schritt = ImportSchritt.STAMMBAUM
        }
        return true
    }

    /** Geburtstage aus Kontakten, null = ließ sich nicht lesen. Mit [ausgesucht] sind sie schon einzeln gewählt. */
    suspend fun kontakteZeigen(datei: Stammbaum.Datei?, ausgesucht: Boolean) {
        val eintraege = datei?.let { withContext(Dispatchers.Default) { Stammbaum.eintraege(it, kalender.daten) } }.orEmpty()
        if (datei == null || eintraege.isEmpty()) {
            fehler = if (datei == null) "Das ist keine Kontaktdatei. Sie endet auf .vcf." else "Bei diesen Kontakten steht kein Geburtstag."
            schritt = ImportSchritt.FEHLER
            return
        }
        val stand = StammbaumStand(eintraege, datei.unvollstaendig, ausKontakten = true)
        stammbaum = stand
        menschen = eintraege.indices.filter { eintraege[it].vorgewaehlt }.toSet()
        name = KONTAKTE_TITEL
        // Gerade erst ausgewählt: nur noch einmal fragen, wenn nicht alle dazukommen
        if (ausgesucht && datei.unvollstaendig == 0 && menschen.size == eintraege.size) {
            ergebnis = null
            fremde = Stammbaum.fremde(eintraege)
            schritt = ImportSchritt.VORSCHAU
        } else {
            schritt = ImportSchritt.STAMMBAUM
        }
    }

    // Auswahl von Android (ab 17): FamilienZeit bekommt nur Name und Geburtstag der angetippten Kontakte
    var auswahlGeht by remember { mutableStateOf(KontaktAuswahl.moeglich) }
    val kontakteWaehlen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { e ->
        val uri = e.data?.data?.takeIf { e.resultCode == Activity.RESULT_OK }
        if (uri != null) {
            schritt = ImportSchritt.LADEN
            scope.launch { kontakteZeigen(KontaktAuswahl.lesen(context, uri) ?: Stammbaum.Datei(emptyList(), 0), ausgesucht = true) }
        }
    }
    val kontaktDatei = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            schritt = ImportSchritt.LADEN
            scope.launch { kontakteZeigen(Dateien.kontakte(context, listOf(uri)), ausgesucht = false) }
        }
    }

    val stammbaumWaehlen = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) stammbaumDatei = uri }
    LaunchedEffect(stammbaumDatei) {
        val uri = stammbaumDatei ?: return@LaunchedEffect
        schritt = ImportSchritt.LADEN
        if (!alsStammbaum(uri)) {
            fehler = "Das ist keine Stammbaum-Datei. Sie endet auf .ged, manchmal auf .zip."
            schritt = ImportSchritt.FEHLER
        }
        stammbaumDatei = null
    }

    // Einen Schritt zurück statt gleich ganz hinaus, die Haken bleiben
    val einenZurueck: (() -> Unit)? = when {
        laeuft -> null
        schritt == ImportSchritt.VORSCHAU && stammbaum != null -> {
            { schritt = ImportSchritt.STAMMBAUM }
        }
        (quelle == ImportQuelle.Stammbaum || quelle == ImportQuelle.Kontakte) && (schritt == ImportSchritt.STAMMBAUM || schritt == ImportSchritt.FEHLER) -> {
            { schritt = ImportSchritt.ANLEITUNG }
        }
        else -> null
    }
    BackHandler(enabled = einenZurueck != null) { einenZurueck?.invoke() }

    // Start: Datei lesen bzw. prüfen, ob die Kalender schon gelesen werden dürfen
    LaunchedEffect(quelle) {
        when (quelle) {
            ImportQuelle.Handy -> if (handy.erlaubt) kalenderLaden()
            ImportQuelle.Stammbaum, ImportQuelle.Kontakte -> Unit
            else -> {
                if (quelle is ImportQuelle.Datei && alsStammbaum(quelle.uri)) return@LaunchedEffect
                // Kontakte an FamilienZeit geteilt
                if (quelle is ImportQuelle.Datei) {
                    Dateien.kontakte(context, listOf(quelle.uri) + quelle.weitere)?.let {
                        kontakteZeigen(it, ausgesucht = false)
                        return@LaunchedEffect
                    }
                }
                var text: String? = null
                var ohneText = "Die Datei ließ sich nicht öffnen."
                when (quelle) {
                    is ImportQuelle.Datei -> text = Dateien.lesen(context, quelle.uri)
                    is ImportQuelle.Text -> text = quelle.ics
                    is ImportQuelle.QrCode -> text = quelle.text
                    is ImportQuelle.Link -> text = withContext(Dispatchers.IO) {
                        runCatching { KalenderLink.laden(quelle.url) }
                            .onFailure { ohneText = (it as? KalenderLink.Fehler)?.satz ?: "Der Kalender ließ sich nicht holen." }
                            .getOrNull()
                    }
                    ImportQuelle.Handy, ImportQuelle.Stammbaum, ImportQuelle.Kontakte -> Unit
                }
                val datei = text?.let { t -> withContext(Dispatchers.Default) { runCatching { Ics.lesen(t) }.getOrNull() } }
                if (datei == null || datei.termine.isEmpty()) {
                    fehler = when {
                        text == null -> ohneText
                        quelle is ImportQuelle.Link && datei != null -> "Der Kalender ist leer."
                        quelle is ImportQuelle.QrCode -> "In diesem QR-Code steckt kein Termin."
                        else -> "Darin sind keine Termine. Ist es eine Kalenderdatei (.ics)?"
                    }
                    schritt = ImportSchritt.FEHLER
                } else {
                    fremde = if (quelle is ImportQuelle.QrCode) datei.termine.take(HOECHSTENS_QR) else datei.termine
                    name = (quelle as? ImportQuelle.Link)?.name ?: datei.name ?: when (quelle) {
                        is ImportQuelle.QrCode -> "Aus dem QR-Code"
                        is ImportQuelle.Text -> "Aus einer anderen App"
                        else -> "Kalenderdatei"
                    }
                    schritt = ImportSchritt.VORSCHAU
                }
            }
        }
    }

    // Vorschau neu rechnen, wenn sich Für-wen oder "nur kommende" ändern
    LaunchedEffect(fremde, fuer, nurKommende, schritt == ImportSchritt.VORSCHAU) {
        if (schritt != ImportSchritt.VORSCHAU) return@LaunchedEffect
        val daten = kalender.daten
        ergebnis = withContext(Dispatchers.Default) { Uebernahme.umwandeln(fremde, daten, fuer, nurKommende) }
    }

    ImportInhalt(
        schritt = schritt,
        quelle = quelle,
        fehler = fehler,
        quellen = quellen,
        gewaehlt = gewaehlt,
        onWaehlen = { gewaehlt = it },
        onErlauben = {
            fehler = ""
            erlaubnis.launch(Manifest.permission.READ_CALENDAR)
        },
        onEinstellungen = {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
            )
        },
        onKalenderWeiter = {
            schritt = ImportSchritt.LADEN
            scope.launch {
                fremde = withContext(Dispatchers.IO) { runCatching { handy.termine(gewaehlt, geburtstage = quellen.filter { it.art == HandyKalender.Art.GEBURTSTAGE }.map { it.id }.toSet()) }.getOrDefault(emptyList()) }
                name = quellen.filter { it.id in gewaehlt }.joinToString(", ") { it.name }
                schritt = ImportSchritt.VORSCHAU
            }
        },
        name = name,
        ergebnis = ergebnis,
        personen = kalender.daten.personen.takeIf { !kalender.daten.beispiel }.orEmpty(),
        fuer = fuer,
        onFuer = { fuer = it },
        nurKommende = nurKommende,
        onNurKommende = { nurKommende = it },
        ohneFamilie = app.konto.familieId == null,
        darfSchreiben = darfSchreiben,
        laeuft = laeuft,
        onUebernehmen = { auswahl, ergaenzen ->
            laeuft = true
            scope.launch {
                runCatching {
                    // Vorher sichern: so lässt sich auch später alles zurückholen
                    if (auswahl.size + ergaenzen.size >= 20) app.sicherung.sichern(Sicherung.VOR_IMPORT)
                    val neue = if (auswahl.isEmpty()) emptyList() else kalender.mehrereSpeichern(emptyList(), auswahl.take(HOECHSTENS))
                    // Schon gemerkt, falls beim Ergänzen etwas schiefgeht
                    uebernommen = neue
                    ergaenzt = kalender.ergaenzen(ergaenzen)
                    neue
                }.onSuccess {
                    onUebernommen(it.size)
                    schritt = ImportSchritt.FERTIG
                }.onFailure {
                    fehler = it.message ?: "Das hat nicht geklappt."
                    schritt = ImportSchritt.FEHLER
                }
                laeuft = false
            }
        },
        anzahl = uebernommen.size,
        ergaenzt = ergaenzt.size,
        onRueckgaengig = {
            laeuft = true
            scope.launch {
                runCatching { if (uebernommen.isNotEmpty()) kalender.mehrereLoeschen(uebernommen.map { it.id }) }
                runCatching { kalender.ergaenzenZurueck(ergaenzt) }
                onUebernommen(0)
                laeuft = false
                onFertig()
            }
        },
        onFertig = onFertig,
        stammbaum = stammbaum,
        menschen = menschen,
        onMenschen = { menschen = it },
        onStammbaumDatei = { stammbaumWaehlen.launch(arrayOf("*/*")) },
        auswahlGeht = auswahlGeht,
        onKontakte = {
            // Fehlt die Auswahl trotz Android 17, bleibt der Weg über Teilen
            try {
                kontakteWaehlen.launch(KontaktAuswahl.intent())
            } catch (_: ActivityNotFoundException) {
                auswahlGeht = false
            }
        },
        onKontaktDatei = { kontaktDatei.launch(arrayOf("*/*")) },
        onStammbaumWeiter = {
            val s = stammbaum
            if (s != null) {
                ergebnis = null
                fremde = Stammbaum.fremde(menschen.sorted().map { s.eintraege[it] })
                schritt = ImportSchritt.VORSCHAU
            }
        },
        onZurueck = einenZurueck ?: onFertig,
    )
}

/** Der sichtbare Teil, ohne Kalender (so lässt er sich auch für die Bilder zeigen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ImportInhalt(
    schritt: ImportSchritt,
    quelle: ImportQuelle,
    fehler: String,
    quellen: List<HandyKalender.Quelle>,
    gewaehlt: Set<Long>,
    onWaehlen: (Set<Long>) -> Unit,
    onErlauben: () -> Unit,
    onEinstellungen: () -> Unit,
    onKalenderWeiter: () -> Unit,
    name: String,
    ergebnis: Uebernahme.Ergebnis?,
    personen: List<Person>,
    fuer: List<String>,
    onFuer: (List<String>) -> Unit,
    nurKommende: Boolean,
    onNurKommende: (Boolean) -> Unit,
    ohneFamilie: Boolean,
    darfSchreiben: Boolean,
    laeuft: Boolean,
    /** Mit den Terminen, die dazukommen (auch angehakte „Vielleicht schon da“), und den vorhandenen, die ergänzt werden. */
    onUebernehmen: (List<Termin>, List<Ergaenzen.Ergaenzung>) -> Unit,
    anzahl: Int,
    onRueckgaengig: () -> Unit,
    onFertig: () -> Unit,
    /** So viele vorhandene Termine wurden ergänzt. */
    ergaenzt: Int = 0,
    /** Aus einem Stammbaum: wer zur Auswahl steht. */
    stammbaum: StammbaumStand? = null,
    menschen: Set<Int> = emptySet(),
    onMenschen: (Set<Int>) -> Unit = {},
    onStammbaumDatei: () -> Unit = {},
    onStammbaumWeiter: () -> Unit = {},
    /** Kontakte: Android kann sie zur Auswahl zeigen (ab 17). */
    auswahlGeht: Boolean = false,
    onKontakte: () -> Unit = {},
    onKontaktDatei: () -> Unit = {},
    /** Pfeil oben links. */
    onZurueck: () -> Unit = onFertig,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            quelle == ImportQuelle.Kontakte || stammbaum?.ausKontakten == true -> KONTAKTE_TITEL
                            quelle == ImportQuelle.Stammbaum || stammbaum != null -> STAMMBAUM_TITEL
                            else -> when (quelle) {
                                ImportQuelle.Handy -> "Vom Handy holen"
                                is ImportQuelle.Link -> "Kalender übernehmen"
                                is ImportQuelle.QrCode, is ImportQuelle.Text -> "Termin übernehmen"
                                else -> "Datei übernehmen"
                            }
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (schritt != ImportSchritt.FERTIG) {
                        IconButton(onClick = onZurueck, enabled = !laeuft) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { innen ->
        AnimatedContent(
            targetState = schritt,
            transitionSpec = {
                (fadeIn(Bewegung.weich()) + scaleIn(Bewegung.weich(), initialScale = 0.97f))
                    .togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2)))
            },
            modifier = Modifier.padding(innen).fillMaxSize(),
            label = "Import",
        ) { s ->
            when {
                !darfSchreiben -> Mitte(Symbole.Warnung, "Nur ansehen", "Kinder können keine Termine übernehmen. Frag einen Erwachsenen aus deiner Familie.") {
                    Button(onClick = onFertig, modifier = Modifier.heightIn(min = 52.dp)) { KnopfText("Zurück") }
                }
                s == ImportSchritt.ERLAUBNIS -> Mitte(
                    Symbole.Heute,
                    "Termine vom Handy holen",
                    "FamilienZeit liest einmal die Kalender, die du gleich auswählst: Google, Samsung, Outlook und alle anderen auf diesem Handy. " +
                        "Dort wird nichts verändert.",
                ) {
                    Button(onClick = onErlauben, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        KnopfText("Kalender auswählen", style = MaterialTheme.typography.titleMedium)
                    }
                    if (fehler.isNotEmpty()) {
                        Text(
                            "Ohne Erlaubnis kann FamilienZeit die Kalender nicht lesen. Du kannst sie in den Einstellungen erlauben.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                        OutlinedButton(onClick = onEinstellungen, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                            KnopfText("Einstellungen öffnen")
                        }
                    }
                }
                s == ImportSchritt.ANLEITUNG && quelle == ImportQuelle.Kontakte -> KontakteAnleitung(auswahlGeht, onKontakte, onKontaktDatei)
                s == ImportSchritt.ANLEITUNG -> StammbaumAnleitung(onStammbaumDatei)
                s == ImportSchritt.STAMMBAUM -> stammbaum?.let { StammbaumWahl(it, menschen, onMenschen, onStammbaumWeiter) }
                s == ImportSchritt.LADEN -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(16.dp))
                        Text(if (quelle is ImportQuelle.Link) "Kalender wird abgeholt …" else if (quelle == ImportQuelle.Stammbaum) "Stammbaum wird gelesen …" else if (quelle == ImportQuelle.Kontakte) "Geburtstage werden gelesen …" else "Termine werden gelesen …", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                s == ImportSchritt.KALENDER -> KalenderWahl(quellen, gewaehlt, onWaehlen, onKalenderWeiter)
                s == ImportSchritt.VORSCHAU -> Vorschau(
                    name, ergebnis, personen, fuer, onFuer, nurKommende, onNurKommende, ohneFamilie, laeuft, onUebernehmen,
                    geburtstage = stammbaum != null,
                )
                s == ImportSchritt.FERTIG -> Fertig(anzahl, ergaenzt, ohneFamilie, laeuft, onRueckgaengig, onFertig, if (stammbaum != null) "Geburtstag" else "Termin")
                else -> Mitte(Symbole.Warnung, "Das hat nicht geklappt", fehler.ifBlank { "Bitte versuch es noch einmal." }) {
                    Button(onClick = onZurueck, modifier = Modifier.heightIn(min = 52.dp)) { KnopfText("Zurück") }
                }
            }
        }
    }
}

// ---------------- Kalender wählen ----------------

@Composable
private fun KalenderWahl(
    quellen: List<HandyKalender.Quelle>,
    gewaehlt: Set<Long>,
    onWaehlen: (Set<Long>) -> Unit,
    onWeiter: () -> Unit,
) {
    if (quellen.isEmpty()) {
        Mitte(Symbole.Heute, "Keine Kalender gefunden", "Auf diesem Handy gibt es keinen Kalender. Nimm stattdessen eine Kalenderdatei (.ics).") {}
        return
    }
    val anzahl = quellen.filter { it.id in gewaehlt }.sumOf { it.anzahl }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            item {
                Text(
                    "Welche Kalender sollen in FamilienZeit?",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp).semantics { heading() },
                )
            }
            quellen.groupBy { it.konto }.forEach { (konto, liste) ->
                item(key = "k_$konto") {
                    Text(
                        konto,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 4.dp, top = 10.dp).semantics { heading() },
                    )
                }
                items(liste, key = { it.id }) { q ->
                    val an = q.id in gewaehlt
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = if (an) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = an, role = Role.Checkbox) { onWaehlen(if (it) gewaehlt + q.id else gewaehlt - q.id) },
                    ) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = an, onCheckedChange = null)
                            Spacer(Modifier.width(12.dp))
                            Box(Modifier.size(14.dp).background(Color(q.farbe or 0xFF000000.toInt()), CircleShape))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(q.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    when (q.art) {
                                        HandyKalender.Art.FEIERTAGE -> "Feiertage zeigt FamilienZeit schon selbst"
                                        HandyKalender.Art.GEBURTSTAGE -> "Kommen als Geburtstage mit Alter"
                                        HandyKalender.Art.NORMAL -> when (q.anzahl) {
                                            0 -> "Leer"
                                            1 -> "1 Termin"
                                            else -> "${q.anzahl} Termine"
                                        }
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        Unterleiste {
            Button(
                onClick = onWeiter,
                enabled = gewaehlt.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                KnopfText(if (gewaehlt.isEmpty()) "Kalender auswählen" else "Weiter mit $anzahl Terminen", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// ---------------- Vorschau ----------------

private val tagZahl = DateTimeFormatter.ofPattern("d", Zeitraum.DEUTSCH)
private val monatKurz = DateTimeFormatter.ofPattern("MMM", Zeitraum.DEUTSCH)
private val wochentag = DateTimeFormatter.ofPattern("EEEE", Zeitraum.DEUTSCH)
private val mitJahr = DateTimeFormatter.ofPattern("MMMM yyyy", Zeitraum.DEUTSCH)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Vorschau(
    name: String,
    ergebnis: Uebernahme.Ergebnis?,
    personen: List<Person>,
    fuer: List<String>,
    onFuer: (List<String>) -> Unit,
    nurKommende: Boolean,
    onNurKommende: (Boolean) -> Unit,
    ohneFamilie: Boolean,
    laeuft: Boolean,
    onUebernehmen: (List<Termin>, List<Ergaenzen.Ergaenzung>) -> Unit,
    /** Nur Geburtstage aus einem Stammbaum: heißt auch so, „Für wen“ und „Nur kommende“ entfallen. */
    geburtstage: Boolean = false,
) {
    val wort = if (geburtstage) "Geburtstag" else "Termin"
    // Angehakte „Vielleicht schon da“ (Stelle in ergebnis.vielleicht), erst einmal keine
    var dazu by remember(ergebnis) { mutableStateOf(emptySet<Int>()) }
    val vielleicht = ergebnis?.vielleicht.orEmpty()
    // „Vielleicht schon da“, aber doch derselbe: dem vorhandenen geben, was fehlt (auch erst einmal keine)
    var derselbe by remember(ergebnis) { mutableStateOf(emptySet<Int>()) }
    // Sicher derselbe: wird ergänzt, außer man hakt es ab (Stelle in ergebnis.ergaenzt)
    var nicht by remember(ergebnis) { mutableStateOf(emptySet<Int>()) }
    val ergaenzbar = ergebnis?.ergaenzt.orEmpty()
    val ergaenzen = ergaenzbar.filterIndexed { i, _ -> i !in nicht } + derselbe.sorted().mapNotNull { vielleicht[it].ergaenzung }
    val zahl = ((ergebnis?.termine?.size ?: 0) + dazu.size).coerceAtMost(HOECHSTENS)
    // Kommt nichts Neues dazu, zählt oben, was ergänzt wird (statt einer großen Null)
    val nurErgaenzt = zahl == 0 && ergaenzen.isNotEmpty()
    val gezeigt by animateIntAsState(if (nurErgaenzt) ergaenzen.size else zahl, tween(600), label = "Anzahl")
    val liste = remember(ergebnis) { Uebernahme.vorschau(ergebnis?.termine.orEmpty()) }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            item(key = "kopf") {
                // Große Zahl: so viele Termine kommen dazu
                val schema = MaterialTheme.colorScheme
                Surface(shape = MaterialTheme.shapes.extraLarge, color = schema.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.background(Brush.linearGradient(listOf(schema.primaryContainer, schema.tertiaryContainer.copy(alpha = 0.7f))))) {
                        Column(
                            Modifier
                                .padding(20.dp)
                                .semantics(mergeDescendants = true) {},
                        ) {
                            Text(name, style = MaterialTheme.typography.labelLarge, color = schema.onPrimaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            // Bei großer Schrift rutscht der Text unter die Zahl statt sie zu quetschen
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.Bottom) {
                                Text(
                                    "$gezeigt",
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = schema.onPrimaryContainer,
                                )
                                Text(
                                    if (nurErgaenzt) { if (ergaenzen.size == 1) "$wort wird ergänzt" else "${wort}e werden ergänzt" } else if (zahl == 1) "$wort kommt dazu" else "${wort}e kommen dazu",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = schema.onPrimaryContainer,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                            ergebnis?.let { e ->
                                val notizen = buildList {
                                    if (e.serien > 0 && !geburtstage) add(if (e.serien == 1) "1 Serie" else "${e.serien} Serien")
                                    if (ergaenzen.isNotEmpty() && !nurErgaenzt) add(if (ergaenzen.size == 1) "1 wird ergänzt" else "${ergaenzen.size} werden ergänzt")
                                    if (e.doppelt > 0) add("${e.doppelt} schon da")
                                    if (e.vergangen > 0) add("${e.vergangen} vergangen")
                                    if (e.abgesagt > 0) add("${e.abgesagt} abgesagt")
                                    if (e.geburtstage > 0) add("${e.geburtstage} Geburtstage über Personen")
                                }
                                if (notizen.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        notizen.forEach { n ->
                                            Surface(shape = CircleShape, color = schema.surface.copy(alpha = 0.6f)) {
                                                Text(n, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                            }
                                        }
                                    }
                                }
                                if (e.aufgeloest > 0) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "Besondere Wiederholungen (z. B. jeden 2. Dienstag) kommen als einzelne Termine für die nächsten zwei Jahre.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = schema.onPrimaryContainer,
                                    )
                                }
                                if (e.termine.size + dazu.size > HOECHSTENS) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "Es werden die ersten $HOECHSTENS übernommen.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = schema.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (ergaenzbar.isNotEmpty()) {
                item(key = "e_kopf") {
                    Column(Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Wird ergänzt", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        Text(
                            "Steht schon im Kalender, hier ist mehr dabei. Was schon eingetragen ist, bleibt.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                ergaenzbar.take(60).forEachIndexed { i, e ->
                    item(key = "e_$i") {
                        ErgaenztZeile(e, personen, an = i !in nicht) { an -> nicht = if (an) nicht - i else nicht + i }
                    }
                }
                if (ergaenzbar.size > 60) {
                    item(key = "e_mehr") {
                        Text(
                            "… und ${ergaenzbar.size - 60} weitere",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                        )
                    }
                }
            }
            if (vielleicht.isNotEmpty()) {
                item(key = "v_kopf") {
                    Column(Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Vielleicht schon da", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        Text(
                            "An dem Tag steht schon etwas Ähnliches. Anhaken, wenn es trotzdem dazukommen soll.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                vielleicht.forEachIndexed { i, p ->
                    item(key = "v_$i") {
                        VielleichtZeile(
                            p, personen,
                            an = i in dazu,
                            onAn = { an ->
                                dazu = if (an) dazu + i else dazu - i
                                if (an) derselbe = derselbe - i
                            },
                            derselbe = i in derselbe,
                            onDerselbe = { an ->
                                derselbe = if (an) derselbe + i else derselbe - i
                                if (an) dazu = dazu - i
                            },
                        )
                    }
                }
            }
            if (personen.isNotEmpty() && !geburtstage) {
                item(key = "fuer") {
                    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Für wen sind die Termine?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        PersonenWahl(personen, fuer, onFuer)
                        Text(
                            if (fuer.isEmpty()) "Du musst niemanden auswählen. Ändern kannst du es später bei jedem Termin." else "Gilt für alle übernommenen Termine.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (!geburtstage) item(key = "kommend") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .toggleable(value = nurKommende, role = Role.Switch, onValueChange = rememberHaptik().schalterMit(onNurKommende))
                        .heightIn(min = 56.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Nur kommende Termine", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Vergangenes bleibt weg, der Kalender bleibt übersichtlich.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(checked = nurKommende, onCheckedChange = null)
                }
            }
            if (ohneFamilie) {
                item(key = "familie") {
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            "Die ${wort}e bleiben erst einmal auf diesem Handy. Wenn du eine Familie gründest, kommen sie mit.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            if (liste.isNotEmpty()) {
                item(key = "u") {
                    Text(
                        "Vorschau",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 12.dp).semantics { heading() },
                    )
                }
                var monat = ""
                liste.take(60).forEachIndexed { i, t ->
                    val m = mitJahr.format(t.beginn).replaceFirstChar { it.uppercase() }
                    if (m != monat) {
                        monat = m
                        item(key = "m_$i") {
                            Text(m, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                        }
                    }
                    item(key = "t_$i") { VorschauZeile(t) }
                }
                if (liste.size > 60) {
                    item(key = "mehr") {
                        Text(
                            "… und ${liste.size - 60} weitere",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                        )
                    }
                }
            }
        }
        Unterleiste {
            Button(
                onClick = { ergebnis?.let { e -> onUebernehmen(e.termine + dazu.sorted().map { vielleicht[it].neu }, ergaenzen) } },
                enabled = ergebnis != null && (zahl > 0 || ergaenzen.isNotEmpty()) && !laeuft,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                if (laeuft) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.5.dp)
                } else {
                    KnopfText(
                        when {
                            ergebnis == null -> "Einen Moment …"
                            zahl == 0 && ergaenzen.isEmpty() -> "Nichts Neues dabei"
                            zahl == 0 -> if (ergaenzen.size == 1) "1 $wort ergänzen" else "${ergaenzen.size} ${wort}e ergänzen"
                            ergaenzen.isNotEmpty() -> "$zahl übernehmen, ${ergaenzen.size} ergänzen"
                            zahl == 1 -> "1 $wort übernehmen"
                            else -> "$zahl ${wort}e übernehmen"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

private fun wannText(t: Termin): String = when {
    t.mehrtaegig -> "bis " + DateTimeFormatter.ofPattern("EE d. MMM", Zeitraum.DEUTSCH).format(t.ende)
    t.ganztaegig -> "Ganztägig"
    t.bis != null -> "${uhrzeit.format(t.von)} – ${uhrzeit.format(t.bis)} Uhr"
    else -> "${uhrzeit.format(t.von)} Uhr"
}

/** Neuer Termin mit Haken, darunter der ähnliche aus dem Kalender. */
@Composable
private fun VielleichtZeile(
    p: Uebernahme.Paar,
    personen: List<Person>,
    an: Boolean,
    onAn: (Boolean) -> Unit,
    derselbe: Boolean,
    onDerselbe: (Boolean) -> Unit,
) {
    val t = p.neu
    val schema = MaterialTheme.colorScheme
    val form = MaterialTheme.shapes.large
    Surface(
        shape = form,
        color = if (an) kartenFarbe() else schema.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (an) Modifier.weicherSchatten(form, 3.dp) else Modifier),
    ) {
        Column {
            Row(
                Modifier
                    .toggleable(value = an, role = Role.Checkbox, onValueChange = rememberHaptik().schalterMit(onAn))
                    .semantics(mergeDescendants = true) {
                        stateDescription = if (an) "kommt dazu" else "kommt nicht dazu"
                    }
                    .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
                    .heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Checkbox(checked = an, onCheckedChange = null) }
                Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tagZahl.format(t.beginn), style = MaterialTheme.typography.titleLarge, color = if (an) schema.primary else schema.onSurfaceVariant)
                    Text(monatKurz.format(t.beginn), style = MaterialTheme.typography.labelMedium, color = schema.onSurfaceVariant)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.titel, style = MaterialTheme.typography.titleMedium)
                    Text(
                        wochentag.format(t.beginn).replaceFirstChar { it.uppercase() } + " · " + wannText(t),
                        style = MaterialTheme.typography.bodyMedium,
                        color = schema.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(shape = MaterialTheme.shapes.medium, color = schema.surfaceContainerHighest) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Symbole.Heute, contentDescription = null, tint = schema.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Im Kalender: ${p.vorhanden.titel} · ${wannText(p.vorhanden)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = schema.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            p.ergaenzung?.let { e ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(value = derselbe, role = Role.Checkbox, onValueChange = rememberHaptik().schalterMit(onDerselbe))
                        .semantics(mergeDescendants = true) {
                            stateDescription = if (derselbe) "wird ergänzt" else "wird nicht ergänzt"
                        }
                        .padding(start = 4.dp, end = 12.dp, bottom = 8.dp)
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Checkbox(checked = derselbe, onCheckedChange = null) }
                    Column(Modifier.weight(1f)) {
                        Text("Ist derselbe, nur ergänzen", style = MaterialTheme.typography.titleSmall)
                        Dazu(Ergaenzen.inWorten(e, personen))
                    }
                }
            }
        }
    }
}

/** Vorhandener Termin, dem der Import etwas dazugibt. */
@Composable
private fun ErgaenztZeile(e: Ergaenzen.Ergaenzung, personen: List<Person>, an: Boolean, onAn: (Boolean) -> Unit) {
    val schema = MaterialTheme.colorScheme
    val t = remember(e, an) { Uebernahme.vorschau(listOf(if (an) e.nachher else e.vorher)).first() }
    Surface(shape = MaterialTheme.shapes.large, color = schema.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .toggleable(value = an, role = Role.Checkbox, onValueChange = rememberHaptik().schalterMit(onAn))
                .semantics(mergeDescendants = true) {
                    stateDescription = if (an) "wird ergänzt" else "wird nicht ergänzt"
                }
                .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
                .heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Checkbox(checked = an, onCheckedChange = null) }
            Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tagZahl.format(t.beginn), style = MaterialTheme.typography.titleLarge, color = if (an) schema.primary else schema.onSurfaceVariant)
                Text(monatKurz.format(t.beginn), style = MaterialTheme.typography.labelMedium, color = schema.onSurfaceVariant)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t.titel, style = MaterialTheme.typography.titleMedium)
                Dazu(Ergaenzen.inWorten(e, personen))
            }
        }
    }
}

/** Was dazukommt, je Angabe eine Zeile. */
@Composable
private fun Dazu(angaben: List<String>) {
    angaben.forEach {
        Text(
            "+ $it",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VorschauZeile(t: Termin) {
    val wann = if (t.istGeburtstag) "Geburtstag" else wannText(t)
    val serie = t.wiederholung?.titel
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "${t.titel}, ${wochentag.format(t.beginn)} ${t.beginn.dayOfMonth}. ${monatKurz.format(t.beginn)}, $wann" +
                    (serie?.let { ", $it" } ?: "")
            },
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tagZahl.format(t.beginn), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Text(monatKurz.format(t.beginn), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.titel, style = MaterialTheme.typography.titleMedium)
                Text(
                    wochentag.format(t.beginn).replaceFirstChar { it.uppercase() } + " · " + wann,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (t.istGeburtstag) {
                Spacer(Modifier.width(8.dp))
                Icon(Symbole.Torte, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            } else if (serie != null) {
                Spacer(Modifier.width(8.dp))
                Icon(Symbole.Wiederholen, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

// ---------------- Fertig ----------------

@Composable
private fun Fertig(anzahl: Int, ergaenzt: Int, ohneFamilie: Boolean, laeuft: Boolean, onRueckgaengig: () -> Unit, onFertig: () -> Unit, wort: String) {
    val groesse = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { groesse.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 300f)) }
    Mitte(
        Symbole.Haken,
        when {
            anzahl == 0 && ergaenzt == 1 -> "1 $wort ist ergänzt"
            anzahl == 0 && ergaenzt > 1 -> "$ergaenzt ${wort}e sind ergänzt"
            anzahl == 1 -> "1 $wort ist im Kalender"
            else -> "$anzahl ${wort}e sind im Kalender"
        },
        when {
            anzahl == 0 || ergaenzt == 0 -> ""
            ergaenzt == 1 -> "1 vorhandener ist ergänzt. "
            else -> "$ergaenzt vorhandene sind ergänzt. "
        } + if (ohneFamilie) "Sie kommen mit, sobald du eine Familie gründest." else "Deine Familie sieht sie gleich auch.",
        symbolGroesse = groesse.value,
    ) {
        Button(onClick = onFertig, enabled = !laeuft, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            KnopfText("Fertig", style = MaterialTheme.typography.titleMedium)
        }
        TextButton(onClick = onRueckgaengig, enabled = !laeuft, modifier = Modifier.heightIn(min = 48.dp)) {
            if (laeuft) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else KnopfText("Rückgängig machen")
        }
    }
}

// ---------------- Bausteine ----------------

/** Bild im Kreis, Überschrift, Text und Knöpfe in der Mitte. */
@Composable
internal fun Mitte(
    symbol: ImageVector,
    titel: String,
    text: String,
    symbolGroesse: Float = 1f,
    knoepfe: @Composable () -> Unit,
) {
    val schema = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(156.dp).background(Brush.radialGradient(listOf(schema.primary.copy(alpha = 0.16f), Color.Transparent)), CircleShape))
            Box(
                Modifier.size(96.dp).scale(symbolGroesse).background(schema.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(symbol, contentDescription = null, tint = schema.onPrimaryContainer, modifier = Modifier.size(44.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(titel, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = schema.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) { knoepfe() }
    }
}

/** Fester Bereich unten für den Hauptknopf. */
@Composable
internal fun Unterleiste(inhalt: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) { inhalt() }
    }
}
