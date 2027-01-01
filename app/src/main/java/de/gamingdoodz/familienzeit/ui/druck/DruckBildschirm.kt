package de.gamingdoodz.familienzeit.ui.druck

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Info
import de.gamingdoodz.familienzeit.daten.Infos
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Woche
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.PersonenWahl
import de.gamingdoodz.familienzeit.ui.theme.Dialog
import de.gamingdoodz.familienzeit.ui.theme.DropdownMenu
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.Umschalter
import de.gamingdoodz.familienzeit.ui.theme.Zweispaltig
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Titel der Seite, der Kachel unter „Alle Funktionen“ und des Punkts in der Hilfe. */
const val DRUCKEN_TITEL = "Zum Aufhängen"

/** Was dort zu finden ist, als kleine Zeile zum Titel. */
const val DRUCKEN_ZEILE = "Kalender und Pläne drucken"

private val monatJahr = DateTimeFormatter.ofPattern("LLLL yyyy", Zeitraum.DEUTSCH)
private val tagKurz = DateTimeFormatter.ofPattern("d. MMM", Zeitraum.DEUTSCH)

/** Diese Blätter zeigen keine Termine, also auch keine privaten. */
private val OHNE_TERMINE = setOf(Druckvorlage.AUFGABEN, Druckvorlage.ESSEN, Druckvorlage.NOTFALL)

/** Womit eine Vorlage beginnt: meist will man vorausdrucken, darum gegen Ende des Zeitraums schon der nächste. */
internal fun druckBeginn(v: Druckvorlage, heute: LocalDate): LocalDate = when (v) {
    Druckvorlage.PLANER, Druckvorlage.MONAT -> heute.withDayOfMonth(1).plusMonths(if (heute.dayOfMonth > 20) 1 else 0)
    Druckvorlage.WOCHE, Druckvorlage.AUFGABEN, Druckvorlage.ESSEN -> Woche.beginn(heute).plusWeeks(if (heute.dayOfWeek >= DayOfWeek.FRIDAY) 1 else 0)
    Druckvorlage.JAHR -> heute.withDayOfYear(1).plusYears(if (heute.monthValue >= 9) 1 else 0)
    Druckvorlage.GEBURTSTAGE -> heute.withDayOfYear(1).plusYears(if (heute.monthValue == 12) 1 else 0)
    Druckvorlage.NOTFALL -> heute
}

/** Ab Werk kommt nur aufs Notfallblatt, was eine Nummer hat. WLAN-Passwort und Notizen muss man selbst dazunehmen. */
internal fun notfallNummern(infos: List<Info>, umgestellt: Collection<String>): List<String> =
    Infos.sortiert(infos).filter { (it.telefon.isNotBlank()) != (it.id in umgestellt) }.map { it.id }

private fun weiter(v: Druckvorlage, ab: LocalDate, um: Int): LocalDate = when (v) {
    Druckvorlage.PLANER, Druckvorlage.MONAT -> ab.plusMonths(um.toLong())
    Druckvorlage.WOCHE, Druckvorlage.AUFGABEN, Druckvorlage.ESSEN -> ab.plusWeeks(um.toLong())
    Druckvorlage.JAHR, Druckvorlage.GEBURTSTAGE -> ab.plusYears(um.toLong())
    Druckvorlage.NOTFALL -> ab
}

private fun zeitText(v: Druckvorlage, ab: LocalDate): String = when (v) {
    Druckvorlage.PLANER, Druckvorlage.MONAT -> monatJahr.format(ab)
    Druckvorlage.WOCHE, Druckvorlage.AUFGABEN, Druckvorlage.ESSEN -> "${Zeitraum.kwText(ab)} · ${tagKurz.format(ab)} bis ${tagKurz.format(ab.plusDays(6))}"
    Druckvorlage.JAHR, Druckvorlage.GEBURTSTAGE -> "${ab.year}"
    Druckvorlage.NOTFALL -> ""
}

/** Wie viele Blätter auf einmal. Leer: feste Zahl. */
private fun mengen(v: Druckvorlage): List<Int> = when (v) {
    Druckvorlage.PLANER, Druckvorlage.MONAT -> listOf(1, 3, 12)
    Druckvorlage.WOCHE, Druckvorlage.AUFGABEN, Druckvorlage.ESSEN -> listOf(1, 2, 4)
    else -> emptyList()
}

/**
 * Kalender und Pläne zum Ausdrucken: Vorlage und Zeitraum wählen, die Vorschau zeigt genau das Blatt, dann drucken oder als PDF
 * speichern und verschicken. Alles entsteht auf dem Handy, nichts davon geht an den Server.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DruckBildschirm(
    daten: Kalenderdaten,
    aufgaben: List<Aufgabe>,
    essen: List<Gericht>,
    onZurueck: () -> Unit,
    heute: LocalDate = LocalDate.now(),
    haken: List<Haken> = emptyList(),
    infos: List<Info> = emptyList(),
) {
    val context = LocalContext.current
    val haptik = rememberHaptik()
    val scope = rememberCoroutineScope()
    val schriften = LocalFontFamilyResolver.current
    var vorlage by rememberSaveable { mutableStateOf(Druckvorlage.PLANER) }
    var versatz by rememberSaveable { mutableIntStateOf(0) }
    var anzahl by rememberSaveable { mutableIntStateOf(1) }
    var papier by rememberSaveable { mutableStateOf(Papier.A4) }
    // Abgewählte merken: neue Personen sind von selbst dabei
    var ohne by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var mitTerminen by rememberSaveable { mutableStateOf(true) }
    var mitNamen by rememberSaveable { mutableStateOf(true) }
    var mitPrivaten by rememberSaveable { mutableStateOf(false) }
    var design by rememberSaveable { mutableStateOf(Druckdesign.JAHRESZEIT) }
    var mitEssen by rememberSaveable { mutableStateOf(true) }
    var mitAufgaben by rememberSaveable { mutableStateOf(true) }
    // Nummern, die anders angehakt sind als ab Werk: neue sind so von selbst richtig dabei
    var umgestellt by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var mitNotizen by rememberSaveable { mutableStateOf(true) }
    var fotoUris by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var seite by rememberSaveable { mutableIntStateOf(0) }
    var arbeitet by remember { mutableStateOf(false) }
    var meldung by remember { mutableStateOf<String?>(null) }
    var gross by rememberSaveable { mutableStateOf(false) }

    val ab = weiter(vorlage, druckBeginn(vorlage, heute), versatz)
    val auftrag = Druckauftrag(
        vorlage, ab, anzahl, daten.personen.map { it.id }.filter { it !in ohne }, papier,
        mitTerminen, mitPrivaten, design, mitEssen, mitAufgaben, mitNamen, notfallNummern(infos, umgestellt), mitNotizen,
    )
    val fotos = remember(fotoUris) { if (fotoUris.isEmpty()) null else GalerieFotos(context.applicationContext, fotoUris) }
    val sortiert = remember(infos) { Infos.sortiert(infos) }
    // Jeder Ablauf bekommt seinen eigenen Textmesser: Vorschau und Druck laufen auch gleichzeitig
    fun bauen(a: Druckauftrag = auftrag) = Druck(a, daten, aufgaben, essen, fotos, haken, sortiert, TextMeasurer(schriften, Density(1f), LayoutDirection.Ltr, cacheSize = 0))

    val nr = seite.coerceIn(0, auftrag.seiten - 1)
    // Neue Vorlage: erst wieder leer, das alte Blatt hat ein anderes Format
    var vorschau by remember(vorlage) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(auftrag, nr, daten, aufgaben, essen, fotos, haken, sortiert) {
        vorschau = withContext(Dispatchers.Default) { runCatching { Druckausgabe.bild(bauen(), nr, 1100) }.getOrNull() }
    }

    fun erledigen(tun: suspend () -> Unit) {
        haptik.tippen()
        arbeitet = true
        meldung = null
        scope.launch {
            try {
                tun()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                meldung = "Das hat nicht geklappt. Versuch es noch einmal."
            } finally {
                arbeitet = false
            }
        }
    }
    val speichern = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { ziel ->
        if (ziel != null) erledigen {
            Druckausgabe.speichern(context, bauen(), ziel)
            meldung = "PDF gespeichert"
        }
    }
    val galerie = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(12)) { uris ->
        if (uris.isNotEmpty()) fotoUris = uris.map { it.toString() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(DRUCKEN_TITEL, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                        Text(DRUCKEN_ZEILE, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    meldung?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PdfKnopf(
                            enabled = !arbeitet,
                            onSpeichern = {
                                haptik.tippen()
                                runCatching { speichern.launch(Druckausgabe.name(auftrag) + ".pdf") }
                                    .onFailure { meldung = "Hier lässt sich keine Datei speichern. Nimm „Verschicken“." }
                            },
                            onTeilen = { erledigen { Druckausgabe.teilen(context, bauen()) } },
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                haptik.fertig()
                                val ging = Druckausgabe.drucken(context, auftrag) { bauen() }
                                meldung = if (ging) null else "Dieses Gerät kann nicht direkt drucken. Nimm das PDF."
                            },
                            enabled = !arbeitet,
                            modifier = Modifier.weight(1.4f).heightIn(min = 56.dp),
                        ) {
                            if (arbeitet) CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(22.dp))
                            else Icon(Symbole.Drucker, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            KnopfText(if (arbeitet) "PDF entsteht …" else "Drucken", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        },
    ) { innen ->
        Column(
            Modifier.padding(innen).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        ) {
            Zweispaltig(abstand = 16.dp, auchQuer = true, links = {
                val leute = daten.personen.map { it.id }
                BlattWahl(
                    remember(daten, heute, infos) {
                        Druckvorlage.entries.map { it to Druckauftrag(it, druckBeginn(it, heute), personen = leute, nummern = notfallNummern(infos, emptyList())) }
                    },
                    vorlage, { it.titel }, 84.dp, ::bauen, listOf(daten, aufgaben, essen, infos),
                ) { v ->
                    haptik.tippen()
                    if (v != vorlage) {
                        vorlage = v
                        versatz = 0
                        anzahl = 1
                        seite = 0
                    }
                }
                Vorschau(vorschau, auftrag, nr, onSeite = { seite = it }, onGross = { gross = true })
            }, rechts = {
                Karte {
                    Ueberschrift("Design")
                    BlattWahl(
                        remember(auftrag.copy(design = Druckdesign.JAHRESZEIT, anzahl = 1, papier = Papier.A4)) {
                            Druckdesign.entries.map { it to auftrag.copy(design = it, anzahl = 1, papier = Papier.A4) }
                        },
                        design, { it.titel }, if (vorlage.quer) 72.dp else 104.dp, ::bauen, listOf(daten, aufgaben, essen, infos),
                    ) {
                        haptik.tippen()
                        design = it
                    }
                }
                Karte {
                    Umschalter(
                        listOf(true, false), mitTerminen,
                        { mit ->
                            when {
                                !mit -> "Leer"
                                vorlage == Druckvorlage.JAHR || vorlage == Druckvorlage.GEBURTSTAGE -> "Mit Geburtstagen"
                                vorlage == Druckvorlage.AUFGABEN -> "Mit Aufgaben"
                                vorlage == Druckvorlage.ESSEN -> "Mit Gerichten"
                                vorlage == Druckvorlage.NOTFALL -> "Mit Nummern"
                                else -> "Mit Terminen"
                            }
                        },
                        { mitTerminen = it },
                    )
                    if (!mitTerminen) {
                        Leise(
                            when (vorlage) {
                                Druckvorlage.GEBURTSTAGE, Druckvorlage.AUFGABEN, Druckvorlage.ESSEN -> "Zum Selberschreiben."
                                Druckvorlage.NOTFALL -> "Zum Selberschreiben. Nur die Notrufe stehen schon da."
                                else -> "Zum Selberschreiben. Nur Feiertage und Ferien stehen schon da."
                            },
                        )
                    }
                }
                if (vorlage == Druckvorlage.NOTFALL && mitTerminen) Karte {
                    Ueberschrift("Was soll drauf?")
                    if (sortiert.isEmpty()) {
                        Leise("Eure Nummern kommen aus „Wichtige Infos“. Dort steht noch nichts, darum bleibt auf dem Blatt Platz zum Schreiben.")
                    } else {
                        sortiert.forEach { i ->
                            val an = i.id in auftrag.nummern
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(an, role = Role.Checkbox) {
                                    haptik.tippen()
                                    umgestellt = if (i.id in umgestellt) umgestellt - i.id else umgestellt + i.id
                                },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = an, onCheckedChange = null)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(Infos.titelOhneBild(i), style = MaterialTheme.typography.bodyLarge)
                                    Leise(i.telefon.ifBlank { "Ohne Nummer" })
                                }
                            }
                        }
                        Schalter("Notizen dazu", "Zum Beispiel Adresse und Sprechzeiten", mitNotizen) { mitNotizen = it }
                    }
                }
                Karte {
                    if (vorlage != Druckvorlage.NOTFALL) Row(verticalAlignment = Alignment.CenterVertically) {
                        Pfeil("Früher", zurueck = true) { versatz--; seite = 0 }
                        KnopfText(zeitText(vorlage, ab), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(horizontal = 6.dp))
                        Pfeil("Später", zurueck = false) { versatz++; seite = 0 }
                    }
                    val mengen = mengen(vorlage)
                    if (mengen.isNotEmpty()) {
                        val (eins, viele) = if (vorlage.wochenweise) "Woche" to "Wochen" else "Monat" to "Monate"
                        Umschalter(mengen, anzahl, { if (it == 1) "1 $eins" else "$it $viele" }, { anzahl = it; seite = 0 })
                    }
                    Ueberschrift("Papier")
                    Umschalter(Papier.entries, papier, { it.titel }, { papier = it })
                    if (papier == Papier.A3) Leise("Doppelt so groß wie A4. Kann dein Drucker das nicht, speichere das PDF und drucke es im Copyshop.")
                }
                if (daten.personen.isNotEmpty() && (vorlage == Druckvorlage.PLANER || vorlage == Druckvorlage.AUFGABEN || mitTerminen && (vorlage == Druckvorlage.MONAT || vorlage == Druckvorlage.WOCHE))) Karte {
                    Ueberschrift(if (vorlage == Druckvorlage.PLANER) "Wer bekommt eine Spalte?" else "Wer soll drauf?")
                    PersonenWahl(daten.personen, auftrag.personen) { neu -> ohne = daten.personen.map { it.id } - neu.toSet() }
                    if (!mitTerminen) Schalter("Namen drucken", if (mitNamen) null else "Auf dem Blatt bleibt Platz für Namen", mitNamen) { mitNamen = it }
                }
                if (vorlage == Druckvorlage.JAHR) Karte {
                    Ueberschrift("Bilder")
                    Leise(
                        when {
                            fotoUris.isEmpty() -> "Jeder Monat hat eine Zeichnung. Oder nimm bis zu zwölf eigene Fotos."
                            fotoUris.size < 12 -> "${fotoUris.size} eigene Fotos, sie wiederholen sich. Mit zwölf hat jeder Monat sein eigenes."
                            else -> "Jeder Monat hat ein eigenes Foto."
                        },
                    )
                    OutlinedButton(
                        onClick = { runCatching { galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Symbole.Galerie, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText(if (fotoUris.isEmpty()) "Eigene Fotos" else "Andere Fotos")
                    }
                    if (fotoUris.isNotEmpty()) TextButton(onClick = { fotoUris = emptyList() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { KnopfText("Wieder Zeichnungen") }
                }
                if (vorlage == Druckvorlage.WOCHE || mitTerminen && vorlage !in OHNE_TERMINE) Karte {
                    if (vorlage == Druckvorlage.WOCHE) {
                        Schalter("Essensplan", if (mitTerminen) null else "Ein Feld zum Eintragen", mitEssen) { mitEssen = it }
                        if (mitTerminen) Schalter("Aufgaben", "Mit Kästchen zum Abhaken", mitAufgaben) { mitAufgaben = it }
                    }
                    if (mitTerminen) Schalter("Private Termine", "Auch drucken, was nicht alle in der Familie sehen", mitPrivaten) { mitPrivaten = it }
                }
            })
        }
    }
    if (gross) GrosseVorschau(auftrag, nr, ::bauen) { gross = false }
}

/** Auswahl aus kleinen Blättern mit den eigenen Terminen, drei nebeneinander. [auftraege]: was auf dem Blatt der Kachel steht. */
@Composable
private fun <T> BlattWahl(
    auftraege: List<Pair<T, Druckauftrag>>, gewaehlt: T, titel: (T) -> String, hoehe: Dp,
    bauen: (Druckauftrag) -> Druck, daten: Any, onWahl: (T) -> Unit,
) {
    val bilder = remember { mutableStateMapOf<T, ImageBitmap>() }
    LaunchedEffect(auftraege, daten) {
        auftraege.forEach { (wert, a) ->
            withContext(Dispatchers.Default) {
                // Beim Jahreskalender zeigt ein Monatsblatt mehr als das Deckblatt
                runCatching { Druckausgabe.bild(bauen(a), if (a.vorlage == Druckvorlage.JAHR) 1 else 0, 260) }.getOrNull()
            }?.let { bilder[wert] = it }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        auftraege.map { it.first }.chunked(3).forEach { reihe ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                reihe.forEach { v ->
                    val an = v == gewaehlt
                    val form = MaterialTheme.shapes.medium
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(form)
                            .background(if (an) MaterialTheme.colorScheme.primaryContainer else kartenFarbe())
                            .border(if (an) 2.dp else 1.dp, if (an) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, form)
                            .clickable(role = Role.RadioButton) { onWahl(v) }
                            .semantics { selected = an }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().height(hoehe), contentAlignment = Alignment.Center) {
                            bilder[v]?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.border(1.dp, Color(0x22000000))) }
                        }
                        KnopfText(titel(v), style = MaterialTheme.typography.labelMedium, color = if (an) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                    }
                }
                repeat(3 - reihe.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Das Blatt, wie es aus dem Drucker kommt. Antippen zeigt es groß, bei mehreren Blättern blättern die Pfeile. */
@Composable
private fun Vorschau(bild: ImageBitmap?, auftrag: Druckauftrag, nr: Int, onSeite: (Int) -> Unit, onGross: () -> Unit) {
    val hoehe = LocalConfiguration.current.screenHeightDp
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val verhaeltnis = auftrag.breite / auftrag.hoehe.toFloat()
        Box(
            Modifier
                // Handy quer: das ganze Blatt soll auf einmal zu sehen sein
                .then(if (niedrig()) Modifier.widthIn(max = ((hoehe - 150).coerceAtLeast(180) * verhaeltnis).dp) else Modifier.widthIn(max = 460.dp))
                .fillMaxWidth(if (auftrag.vorlage.quer) 1f else 0.86f)
                .aspectRatio(verhaeltnis)
                .weicherSchatten(MaterialTheme.shapes.extraSmall, 6.dp)
                .background(Color.White)
                .clickable(role = Role.Button, onClickLabel = "Groß ansehen", onClick = onGross)
                .semantics { contentDescription = "Vorschau: ${Druckausgabe.name(auftrag)}" + if (auftrag.seiten > 1) ", Blatt ${nr + 1} von ${auftrag.seiten}" else "" },
            contentAlignment = Alignment.Center,
        ) {
            if (bild == null) CircularProgressIndicator() else Image(bild, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
        if (auftrag.seiten > 1) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pfeil("Voriges Blatt", zurueck = true, enabled = nr > 0) { onSeite(nr - 1) }
                Text("Blatt ${nr + 1} von ${auftrag.seiten}", style = MaterialTheme.typography.titleSmall)
                Pfeil("Nächstes Blatt", zurueck = false, enabled = nr < auftrag.seiten - 1) { onSeite(nr + 1) }
            }
        } else {
            Leise("Antippen zeigt das Blatt groß", mittig = true)
        }
    }
}

/** Das Blatt so groß, dass man jeden Termin lesen kann; man schiebt es mit dem Finger. */
@Composable
private fun GrosseVorschau(auftrag: Druckauftrag, nr: Int, bauen: (Druckauftrag) -> Druck, onZu: () -> Unit) {
    var bild by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(auftrag, nr) {
        // A4 zeigt das größte sinnvolle Bild, mehr Pixel braucht nur mehr Speicher
        bild = withContext(Dispatchers.Default) { runCatching { Druckausgabe.bild(bauen(auftrag), nr, if (auftrag.vorlage.quer) 2400 else 1700) }.getOrNull() }
    }
    Dialog(onDismissRequest = onZu, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
                    IconButton(onClick = onZu) { Icon(Symbole.Schliessen, contentDescription = "Schließen") }
                    Text("Vorschau", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                }
                Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState())) {
                    bild?.let {
                        Image(
                            it, contentDescription = "Blatt groß", contentScale = ContentScale.FillWidth,
                            modifier = Modifier.width(if (auftrag.vorlage.quer) 1100.dp else 780.dp).aspectRatio(it.width / it.height.toFloat()),
                        )
                    } ?: CircularProgressIndicator(Modifier.padding(48.dp))
                }
            }
        }
    }
}

@Composable
private fun PdfKnopf(enabled: Boolean, onSpeichern: () -> Unit, onTeilen: () -> Unit, modifier: Modifier) {
    var offen by remember { mutableStateOf(false) }
    Box(modifier) {
        FilledTonalButton(onClick = { offen = true }, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            KnopfText("Als PDF", style = MaterialTheme.typography.titleMedium)
        }
        DropdownMenu(expanded = offen, onDismissRequest = { offen = false }, containerColor = kartenFarbe()) {
            DropdownMenuItem(
                text = { KnopfText("Speichern", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start) },
                leadingIcon = { Icon(Symbole.Importieren, contentDescription = null) },
                onClick = { offen = false; onSpeichern() },
            )
            DropdownMenuItem(
                text = { KnopfText("Verschicken", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start) },
                leadingIcon = { Icon(Symbole.Teilen, contentDescription = null) },
                onClick = { offen = false; onTeilen() },
            )
        }
    }
}

@Composable
private fun Pfeil(text: String, zurueck: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val haptik = rememberHaptik()
    FilledTonalIconButton(onClick = { haptik.tippen(); onClick() }, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(Symbole.Weiter, contentDescription = text, modifier = Modifier.size(22.dp).graphicsLayer { if (zurueck) rotationZ = 180f })
    }
}

@Composable
private fun Karte(inhalt: @Composable () -> Unit) {
    val form = MaterialTheme.shapes.large
    Surface(shape = form, color = kartenFarbe(), modifier = Modifier.weicherSchatten(form, 3.dp).fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { inhalt() }
    }
}

@Composable
private fun Ueberschrift(text: String) = Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })

@Composable
private fun Leise(text: String, mittig: Boolean = false) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = if (mittig) TextAlign.Center else TextAlign.Start)

@Composable
private fun Schalter(titel: String, text: String?, an: Boolean, onAendern: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).schalterZeile(an, onAendern), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titel, style = MaterialTheme.typography.bodyLarge)
            text?.let { Leise(it) }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = an, onCheckedChange = null)
    }
}
