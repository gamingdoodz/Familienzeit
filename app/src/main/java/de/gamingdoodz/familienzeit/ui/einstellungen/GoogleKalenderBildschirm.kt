package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.gamingdoodz.familienzeit.daten.Abo
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Spiegel
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.daten.wann
import de.gamingdoodz.familienzeit.ui.konto.kopieren
import de.gamingdoodz.familienzeit.ui.konto.teilen
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.PersonenWahl
import kotlinx.coroutines.launch
import java.time.Instant

/** Zustand der Spiegelung, wie ihn der Bildschirm zeigt (für die Bilder auch ohne Handy-Kalender). */
data class SpiegelAnsicht(
    val an: Boolean,
    val kalenderId: Long?,
    val kalenderName: String?,
    val personen: Set<String>,
    val geburtstage: Boolean,
    val anzahl: Int,
    val zuletzt: Instant?,
    val fehler: String?,
    /** Kalender auf dem Handy, null = noch keine Erlaubnis. */
    val ziele: List<Spiegel.Ziel>?,
)

/**
 * Andere Kalender: Termine automatisch in einen Kalender des Handys spiegeln (Google Kalender für Assistant, Gemini,
 * Nest, Google TV, Android Auto, Alexa, oder FamilienZeits eigenen Kalender ohne Konto, z. B. auf Jolla/Sailfish
 * oder ohne Google-Dienste) und einen Abo-Link für andere Kalender-Apps holen.
 */
@Composable
fun GoogleKalenderBildschirm(kalender: Kalender, spiegel: Spiegel, konto: Konto, onZurueck: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val leiste = remember { SnackbarHostState() }
    var ziele by remember { mutableStateOf(if (spiegel.erlaubt) spiegel.ziele() else null) }
    var waehlen by remember { mutableStateOf(false) }
    var abgelehnt by remember { mutableStateOf(false) }
    var abos by remember { mutableStateOf<List<Abo.Link>?>(null) }
    var aboFehler by remember { mutableStateOf<String?>(null) }
    var aboLaeuft by remember { mutableStateOf(false) }

    fun melden(text: String) {
        scope.launch {
            leiste.currentSnackbarData?.dismiss()
            leiste.showSnackbar(text)
        }
    }

    // Zurück aus Google Kalender (neuen Kalender angelegt) oder den Einstellungen: Liste neu lesen
    LifecycleResumeEffect(Unit) {
        ziele = if (spiegel.erlaubt) spiegel.ziele() else null
        onPauseOrDispose { }
    }
    LaunchedEffect(konto.familieId) {
        if (konto.familieId == null) return@LaunchedEffect
        runCatching { Abo.laden(konto, kalender.tresor) }
            .onSuccess { l -> abos = l; aboFehler = null; kalender.aboAktiv = l.any { !it.abgelaufen() } }
            .onFailure { aboFehler = "Abo-Links gerade nicht erreichbar." }
    }

    val erlauben = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { erg ->
        if (erg.values.all { it }) {
            abgelehnt = false
            ziele = spiegel.ziele()
            waehlen = true
        } else {
            abgelehnt = true
        }
    }

    fun aboAktion(fertig: String, fuellen: Boolean = false, tun: suspend () -> Unit) {
        aboLaeuft = true
        scope.launch {
            var gefuellt = true
            runCatching {
                tun()
                if (fuellen) gefuellt = kalender.aboFuellen()
                Abo.laden(konto, kalender.tresor)
            }.onSuccess {
                abos = it
                kalender.aboAktiv = it.any { l -> !l.abgelaufen() }
                aboFehler = null
                melden(if (gefuellt) fertig else "Link ist da, die Termine folgen. Bitte FamilienZeit kurz offen lassen.")
            }.onFailure { melden(it.message ?: "Das hat nicht geklappt.") }
            aboLaeuft = false
        }
    }
    val aboAktionen = AboAktionen(
        anlegen = { person, name, bis -> aboAktion("Abo-Link ist fertig", fuellen = true) { Abo.anlegen(konto, kalender.tresor, person, name, bis) } },
        erneuern = { link -> aboAktion("Neuer Link. Der alte gilt nicht mehr.", fuellen = true) { Abo.erneuern(konto, kalender.tresor, link) } },
        ablauf = { link, bis -> aboAktion("Gespeichert", fuellen = true) { Abo.ablauf(konto, link, bis) } },
        sperren = { link -> aboAktion("Abo-Link abgeschaltet") { Abo.sperren(konto, link) } },
    )

    GoogleKalenderInhalt(
        ansicht = SpiegelAnsicht(
            an = spiegel.an,
            kalenderId = spiegel.kalenderId,
            kalenderName = spiegel.kalenderName,
            personen = spiegel.personen,
            geburtstage = spiegel.geburtstage,
            anzahl = spiegel.anzahl,
            zuletzt = spiegel.zuletzt,
            fehler = spiegel.fehler,
            ziele = ziele,
        ),
        personenListe = kalender.daten.personen,
        mitFamilie = konto.familieId != null && !kalender.daten.beispiel,
        waehlen = waehlen,
        abgelehnt = abgelehnt,
        abos = abos,
        aboFehler = aboFehler,
        aboLaeuft = aboLaeuft,
        leiste = leiste,
        onZurueck = onZurueck,
        onSchalter = { an ->
            if (an) {
                if (spiegel.erlaubt) {
                    ziele = spiegel.ziele()
                    waehlen = true
                } else {
                    erlauben.launch(Spiegel.RECHTE)
                }
            } else {
                waehlen = false
                scope.launch {
                    spiegel.ausschalten()
                    melden("Aus dem Kalender genommen")
                }
            }
        },
        onZiel = { z ->
            waehlen = false
            scope.launch {
                spiegel.einschalten(z)
                melden(if (spiegel.fehler == null) "Termine stehen jetzt in „${z.name}“" else spiegel.fehler!!)
            }
        },
        onPersonen = spiegel::setzePersonen,
        onGeburtstage = spiegel::setzeGeburtstage,
        onEinstellungen = {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        },
        onKalenderAnlegen = { oeffnen(context, NEUER_KALENDER) },
        onEigener = {
            waehlen = false
            scope.launch {
                val z = spiegel.eigenerKalender()
                if (z == null) {
                    melden("Der Kalender ließ sich nicht anlegen.")
                } else {
                    spiegel.einschalten(z)
                    ziele = spiegel.ziele()
                    melden(if (spiegel.fehler == null) "Termine stehen jetzt im Kalender „${z.name}“" else spiegel.fehler!!)
                }
            }
        },
        aboAktionen = aboAktionen,
        onKopieren = { url ->
            kopieren(context, url)
            melden("Link kopiert")
        },
        onTeilen = { url -> teilen(context, url) },
        onBeiGoogle = { url -> oeffnen(context, Abo.beiGoogle(url)) },
    )
}

private const val NEUER_KALENDER = "https://calendar.google.com/calendar/r/settings/createcalendar"

private fun oeffnen(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

/** Der sichtbare Teil, ohne Handy-Kalender und Server (so lässt er sich auch für die Bilder zeigen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleKalenderInhalt(
    ansicht: SpiegelAnsicht,
    personenListe: List<Person>,
    mitFamilie: Boolean,
    waehlen: Boolean,
    abgelehnt: Boolean,
    abos: List<Abo.Link>?,
    aboFehler: String?,
    aboLaeuft: Boolean,
    onZurueck: () -> Unit,
    onSchalter: (Boolean) -> Unit,
    onZiel: (Spiegel.Ziel) -> Unit,
    onPersonen: (Set<String>) -> Unit,
    onGeburtstage: (Boolean) -> Unit,
    onEinstellungen: () -> Unit,
    onKalenderAnlegen: () -> Unit,
    onKopieren: (String) -> Unit,
    onTeilen: (String) -> Unit,
    onBeiGoogle: (String) -> Unit,
    aboAktionen: AboAktionen = AboAktionen(),
    onEigener: () -> Unit = {},
    leiste: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            TopAppBar(
                title = { Text("Andere Kalender", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { innen ->
        Column(
            Modifier
                .padding(innen)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Kopf()
            Ueberschrift("Im Kalender des Handys")
            SpiegelTeil(ansicht, personenListe, mitFamilie, waehlen, abgelehnt, onSchalter, onZiel, onPersonen, onGeburtstage, onEinstellungen, onKalenderAnlegen, onEigener)
            Ueberschrift("Abo-Link für andere Kalender")
            AboTeil(personenListe, mitFamilie, abos, aboFehler, aboLaeuft, aboAktionen, onKopieren, onTeilen, onBeiGoogle)
        }
    }
}

@Composable
private fun Kopf() {
    val schema = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = schema.primaryContainer, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Box(Modifier.background(Brush.linearGradient(listOf(schema.primaryContainer, schema.tertiaryContainer.copy(alpha = 0.75f))))) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(56.dp).background(schema.surface.copy(alpha = 0.65f), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Symbole.Heute, contentDescription = null, tint = schema.primary, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.width(16.dp))
                    Text("Eure Termine überall", style = MaterialTheme.typography.titleLarge, color = schema.onPrimaryContainer)
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    "Im normalen Kalender des Handys, bei Google und Alexa, auf dem iPhone oder am Computer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = schema.onPrimaryContainer,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpiegelTeil(
    a: SpiegelAnsicht,
    personenListe: List<Person>,
    mitFamilie: Boolean,
    waehlen: Boolean,
    abgelehnt: Boolean,
    onSchalter: (Boolean) -> Unit,
    onZiel: (Spiegel.Ziel) -> Unit,
    onPersonen: (Set<String>) -> Unit,
    onGeburtstage: (Boolean) -> Unit,
    onEinstellungen: () -> Unit,
    onKalenderAnlegen: () -> Unit,
    onEigener: () -> Unit,
) {
    val schema = MaterialTheme.colorScheme
    val status = when {
        !mitFamilie -> "Geht, sobald du in einer Familie bist."
        a.an && a.fehler != null -> a.fehler
        a.an -> buildString {
            append(if (a.anzahl == 1) "1 Eintrag" else "${a.anzahl} Einträge")
            append(" in „${a.kalenderName ?: "Kalender"}“")
            a.zuletzt?.let { append(" · ${wann(it)}") }
        }
        else -> "In den Google Kalender oder einen eigenen Kalender auf diesem Handy."
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (a.an) schema.secondaryContainer else schema.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .toggleable(value = a.an || waehlen, enabled = mitFamilie, role = Role.Switch, onValueChange = rememberHaptik().schalterMit(onSchalter))
                .padding(16.dp)
                .heightIn(min = 48.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Termine spiegeln", style = MaterialTheme.typography.titleMedium)
                Text(
                    status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (a.an && a.fehler != null) schema.error else schema.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = a.an || waehlen, onCheckedChange = null, enabled = mitFamilie)
        }
    }
    if (abgelehnt) {
        Hinweis(
            "FamilienZeit braucht die Erlaubnis für deine Kalender, um die Termine dort einzutragen. Gelesen wird nichts weiter.",
            knopf = "In den Einstellungen erlauben",
            onKnopf = onEinstellungen,
        )
    }
    AnimatedVisibility(visible = mitFamilie && (a.an || waehlen), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("In welchen Kalender?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
            val ziele = a.ziele.orEmpty()
            val google = ziele.filter { it.google }
            val eigener = ziele.firstOrNull { it.eigen }
            // Google zuerst (Assistant und Co.), dann FamilienZeits eigener Kalender, dann der Rest
            google.forEach { z -> ZielZeile(z, gewaehlt = a.an && z.id == a.kalenderId) { onZiel(z) } }
            EigenerZeile(gewaehlt = a.an && eigener != null && eigener.id == a.kalenderId, name = eigener?.name) {
                if (eigener != null) onZiel(eigener) else onEigener()
            }
            ziele.filter { !it.google && !it.eigen }.forEach { z -> ZielZeile(z, gewaehlt = a.an && z.id == a.kalenderId) { onZiel(z) } }
            if (google.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
                    Text(
                        "Tipp: Ein Google-Kalender „Familie“ hält alles getrennt.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = schema.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onKalenderAnlegen, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Anlegen") }
                }
            }
            if (a.an && personenListe.isNotEmpty()) {
                Text("Wessen Termine?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
                PersonenWahl(personenListe, a.personen.toList()) { onPersonen(it.toSet()) }
                Text(
                    if (a.personen.isEmpty()) "Nichts gewählt: die ganze Familie." else "Termine dieser Personen und Termine für alle.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = schema.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            if (a.an) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .toggleable(value = a.geburtstage, role = Role.Switch, onValueChange = rememberHaptik().schalterMit(onGeburtstage))
                        .padding(start = 4.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Geburtstage mitnehmen", style = MaterialTheme.typography.titleMedium)
                        Text("Jedes Jahr als ganztägiger Termin", style = MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant)
                    }
                    Switch(checked = a.geburtstage, onCheckedChange = null)
                }
                Text(
                    "Nur in eine Richtung: Ändern geht in FamilienZeit, der Kalender zieht nach. Erinnerungen kommen weiter von FamilienZeit. " +
                        "Private Termine bleiben draußen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = schema.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

/** FamilienZeits eigener Kalender: geht ohne Google-Konto, jede Kalender-App auf dem Handy sieht ihn. */
@Composable
private fun EigenerZeile(gewaehlt: Boolean, name: String?, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (gewaehlt) schema.primaryContainer.copy(alpha = 0.55f) else schema.surfaceContainerLow,
        border = if (gewaehlt) BorderStroke(2.dp, schema.primary) else null,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = gewaehlt, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).background(schema.primary.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Symbole.Handy, contentDescription = null, tint = schema.primary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (name != null) name else "Eigener Kalender „FamilienZeit“",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "Ohne Google-Konto. Jede Kalender-App auf diesem Handy zeigt ihn.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = schema.onSurfaceVariant,
                )
            }
            RadioButton(selected = gewaehlt, onClick = null)
        }
    }
}

@Composable
private fun ZielZeile(z: Spiegel.Ziel, gewaehlt: Boolean, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (gewaehlt) schema.primaryContainer.copy(alpha = 0.55f) else schema.surfaceContainerLow,
        border = if (gewaehlt) BorderStroke(2.dp, schema.primary) else null,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = gewaehlt, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(18.dp).background(Color(z.farbe), CircleShape))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(z.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (z.google) {
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = CircleShape, color = schema.tertiaryContainer) {
                            Text("Google", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                }
                Text(
                    if (z.lokal) "Nur auf diesem Handy, nicht bei Google" else z.konto,
                    style = MaterialTheme.typography.bodyMedium,
                    color = schema.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RadioButton(selected = gewaehlt, onClick = null)
        }
    }
}

@Composable
internal fun Hinweis(text: String, knopf: String? = null, onKnopf: () -> Unit = {}) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            if (knopf != null) {
                TextButton(onClick = onKnopf, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText(knopf) }
            }
        }
    }
}

@Composable
private fun Ueberschrift(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp).semantics { heading() },
    )
}
