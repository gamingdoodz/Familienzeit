package de.gamingdoodz.familienzeit.ui.einstellungen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Bildwahl
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.gestalten.speicherfrage
import de.gamingdoodz.familienzeit.ui.jahreszeit.Zart
import de.gamingdoodz.familienzeit.ui.jahreszeit.landschaft
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.kalender.farbenVon
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.Design
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.LocalDesign
import de.gamingdoodz.familienzeit.ui.theme.Umschalter
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.theme.hintergrundFarbenMoeglich
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.terminFarben
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Heißt überall gleich: der Knopf bei „Anpassen“, die Zeile unter „Aussehen“ und die Seite selbst. */
const val DESIGN_TITEL = "Design"

/** Was gerade ausprobiert wird. Gilt erst mit „Speichern“. */
private data class Probe(val design: Design, val mitJahreszeit: Boolean, val darstellung: Darstellung, val hintergrundFarben: Boolean)

private val PROBE = listSaver<Probe, String>(
    save = { listOf(it.design.name, "${it.mitJahreszeit}", it.darstellung.name, "${it.hintergrundFarben}") },
    restore = { Probe(Design.aus(it[0]), it[1].toBoolean(), Darstellung.valueOf(it[2]), it[3].toBoolean()) },
)

/**
 * Design aussuchen: oben bleibt eine Vorschau des eigenen Kalenders stehen, darunter stehen alle Designs zusammen.
 * Antippen ändert nur die Vorschau, erst „Speichern“ übernimmt es für die App (wie bei „Anpassen“).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesignBildschirm(einstellungen: Einstellungen, daten: Kalenderdaten?, onZurueck: () -> Unit) {
    val jetzt = Probe(einstellungen.design, einstellungen.mitJahreszeit, einstellungen.darstellung, einstellungen.hintergrundFarben)
    var probe by rememberSaveable(stateSaver = PROBE) { mutableStateOf(jetzt) }
    val haptik = rememberHaptik()
    val speichern = {
        if (probe.darstellung != jetzt.darstellung) einstellungen.setzeDarstellung(probe.darstellung)
        if (probe.hintergrundFarben != jetzt.hintergrundFarben) einstellungen.setzeHintergrundFarben(probe.hintergrundFarben)
        when {
            probe.mitJahreszeit -> if (!jetzt.mitJahreszeit) einstellungen.setzeMitJahreszeit(true)
            probe.design != jetzt.design || jetzt.mitJahreszeit -> einstellungen.setzeDesign(probe.design)
        }
    }
    val verlassen = speicherfrage(aktiv = true, geaendert = probe != jetzt, onSpeichern = speichern, onVerwerfen = { probe = jetzt })
    BackHandler { verlassen(onZurueck) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { KnopfText(DESIGN_TITEL, maxLines = 1, textAlign = TextAlign.Start, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = { verlassen(onZurueck) }) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                actions = {
                    BegrenzteSchrift(1.4f) {
                        Button(onClick = { haptik.fertig(); speichern(); onZurueck() }, modifier = Modifier.padding(end = 12.dp)) { KnopfText("Speichern") }
                    }
                },
            )
        },
    ) { innen ->
        val vorschau: @Composable (Modifier) -> Unit = { m -> Kalendervorschau(einstellungen, probe, daten, m) }
        val wahl: @Composable (Modifier) -> Unit = { m ->
            Column(m.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
                Spacer(Modifier.height(12.dp))
                Umschalter(Darstellung.entries, probe.darstellung, titel = { it.titel }, onWahl = { haptik.tippen(); probe = probe.copy(darstellung = it) })
                val nimm: (Design) -> Unit = { haptik.tippen(); probe = probe.copy(design = it, mitJahreszeit = false) }
                Abschnitt("Für jeden Tag")
                Designs(Design.entries.filter { it.jahreszeit == null }, probe, nimm)
                Abschnitt("Jahreszeiten")
                Designs(Design.entries.filter { it.jahreszeit?.fest == false }, probe, nimm)
                Abschnitt("Feste")
                Designs(Design.entries.filter { it.jahreszeit?.fest == true }, probe, nimm)
                Spacer(Modifier.height(18.dp))
                Gruppe(rand = false) {
                    Schaltzeile("Mit der Jahreszeit wechseln", "Die App sucht das passende Design aus, gerade ${einstellungen.jahreszeit.titel}", probe.mitJahreszeit) { an ->
                        probe = probe.copy(mitJahreszeit = an, design = if (an) einstellungen.jahreszeit.design else if (jetzt.mitJahreszeit) probe.design else jetzt.design)
                    }
                    if (hintergrundFarbenMoeglich) {
                        Schaltzeile("Farben vom Hintergrundbild", "Farben deines Handys", probe.hintergrundFarben) { probe = probe.copy(hintergrundFarben = it) }
                    }
                }
            }
        }
        if (niedrig() || doppelt()) {
            Row(Modifier.padding(innen).fillMaxSize()) {
                vorschau(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 8.dp, bottom = 16.dp))
                wahl(Modifier.weight(1f))
            }
        } else {
            Column(Modifier.padding(innen).fillMaxSize()) {
                vorschau(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                wahl(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Abschnitt(titel: String) = Text(
    titel,
    style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 10.dp).semantics { heading() },
)

/** Die Designs nebeneinander, vier auf einem Handy, bei großer Schrift weniger. */
@Composable
private fun Designs(designs: List<Design>, probe: Probe, onWahl: (Design) -> Unit) {
    val dunkel = istDunkel(probe.darstellung)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val spalten = (maxWidth / (82.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f))).toInt().coerceIn(2, 6)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            designs.chunked(spalten).forEach { reihe ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    reihe.forEach { d -> DesignKachel(d, dunkel, gewaehlt = d == probe.design, Modifier.weight(1f)) { onWahl(d) } }
                    repeat(spalten - reihe.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun DesignKachel(d: Design, dunkel: Boolean, gewaehlt: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    val form = RoundedCornerShape(18.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(form)
            .selectable(selected = gewaehlt, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Design ${d.titel}: ${d.text}" }
            .padding(bottom = 4.dp),
    ) {
        Box {
            // Die Kachel zeigt sich in den eigenen Farben
            val eigene = d.werte.schema(dunkel)
            Row(
                Modifier.fillMaxWidth().height(60.dp).clip(form).background(eigene.surface)
                    .border(if (gewaehlt) 3.dp else 1.dp, if (gewaehlt) schema.primary else schema.outlineVariant, form)
                    .padding(11.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.width(18.dp).height(38.dp).background(eigene.primary, RoundedCornerShape(7.dp)))
                Column(Modifier.weight(1f).height(38.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(eigene.secondaryContainer, eigene.primaryContainer).forEach { Box(Modifier.weight(1f).fillMaxWidth().background(it, RoundedCornerShape(5.dp))) }
                }
            }
            if (gewaehlt) {
                Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(20.dp).background(schema.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Symbole.Haken, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(14.dp))
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        BegrenzteSchrift(1.5f) {
            KnopfText(
                d.titel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (gewaehlt) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (gewaehlt) schema.primary else schema.onSurface,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun istDunkel(d: Darstellung): Boolean = when (d) {
    Darstellung.SYSTEM -> isSystemInDarkTheme()
    Darstellung.HELL -> false
    Darstellung.DUNKEL -> true
}

/** Erfundene Termine für die Vorschau, solange im eigenen Kalender nichts ansteht. */
private fun beispiel(heute: LocalDate) = Kalenderdaten(
    listOf(Person("v1", "Mia", 1), Person("v2", "Paul", 5)),
    listOf(
        Termin("v1", "Turnen", heute, von = LocalTime.of(15, 0), personen = listOf("v1")),
        Termin("v2", "Essen bei Oma", heute, von = LocalTime.of(18, 0), personen = listOf("v2")),
        Termin("v3", "Zahnarzt", heute.plusDays(1), von = LocalTime.of(9, 30), personen = listOf("v1")),
    ),
)

private val zeit = DateTimeFormatter.ofPattern("H:mm")
private val wochentag = DateTimeFormatter.ofPattern("EE", Zeitraum.DEUTSCH)
private val monat = DateTimeFormatter.ofPattern("LLLL", Zeitraum.DEUTSCH)

/** Ein Stück Kalender im ausprobierten Design, mit den nächsten eigenen Terminen. Nur zum Ansehen. */
@Composable
private fun Kalendervorschau(einstellungen: Einstellungen, probe: Probe, daten: Kalenderdaten?, modifier: Modifier) {
    val heute = LocalDate.now()
    val (quelle, tage) = remember(daten, heute) {
        fun von(d: Kalenderdaten) = (0L..13L).map { heute.plusDays(it) }.map { it to d.am(it).take(2) }.filter { it.second.isNotEmpty() }.take(2)
        daten?.let { d -> von(d).takeIf { it.isNotEmpty() }?.let { d to it } } ?: beispiel(heute).let { it to von(it) }
    }
    FamilienZeitTheme(istDunkel(probe.darstellung), probe.design, probe.hintergrundFarben, einstellungen.mehrKontrast) {
        val schema = MaterialTheme.colorScheme
        val form = RoundedCornerShape(24.dp)
        BegrenzteSchrift(1.2f) {
            Box(
                modifier
                    .clip(form)
                    .background(schema.background)
                    .border(1.dp, schema.outlineVariant, form)
                    .clearAndSetSemantics { contentDescription = "Vorschau: Design ${probe.design.titel}, ${probe.design.text}" },
            ) {
                probe.design.jahreszeit?.let { j ->
                    val farben = remember(schema) { Zart(schema) }
                    Canvas(Modifier.matchParentSize()) { landschaft(j, farben, 0f) }
                }
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(start = 4.dp)) {
                            Text(probe.design.titel, style = MaterialTheme.typography.labelLarge, color = schema.primary)
                            Text(monat.format(heute), style = MaterialTheme.typography.titleLarge)
                        }
                        Box(Modifier.size(36.dp).background(schema.primary, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Symbole.PlusRund, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                    tage.forEach { (tag, termine) -> Vorschautag(tag, tag == heute, termine, quelle) }
                }
            }
        }
    }
}

@Composable
private fun Vorschautag(tag: LocalDate, istHeute: Boolean, termine: List<Termin>, daten: Kalenderdaten) {
    val schema = MaterialTheme.colorScheme
    val form = MaterialTheme.shapes.medium
    Row(
        Modifier.fillMaxWidth().clip(form).background(kartenFarbe())
            .then(if (LocalDesign.current.schatten == null) Modifier.border(1.dp, schema.outlineVariant, form) else Modifier)
            .padding(7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(44.dp).background(if (istHeute) schema.primary else Color.Transparent, MaterialTheme.shapes.small).padding(vertical = 3.dp),
        ) {
            val farbe = if (istHeute) schema.onPrimary else schema.onSurface
            Text(wochentag.format(tag).removeSuffix(".").uppercase(), style = MaterialTheme.typography.labelSmall, color = farbe, maxLines = 1)
            Text("${tag.dayOfMonth}", style = MaterialTheme.typography.titleMedium, color = farbe, maxLines = 1)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            termine.forEach { t ->
                val farbe = farbenVon(t, daten.personenVon(t)).first()
                val tf = terminFarben(farbe)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(tf.flaeche).heightIn(min = 24.dp),
                ) {
                    if (tf.streifen) Box(Modifier.width(4.dp).height(24.dp).background(farbe))
                    Text(
                        listOfNotNull(t.von?.takeIf { !t.ganztaegig }?.let(zeit::format), Bildwahl.titel(t, daten)).joinToString(" "),
                        style = MaterialTheme.typography.labelMedium,
                        color = tf.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}
