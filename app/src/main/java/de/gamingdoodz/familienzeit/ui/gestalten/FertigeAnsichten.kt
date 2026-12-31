package de.gamingdoodz.familienzeit.ui.gestalten

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.heute.Baustein
import de.gamingdoodz.familienzeit.ui.heute.Bausteinart
import de.gamingdoodz.familienzeit.ui.heute.Startseite
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.ui.kalender.Ansicht
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import de.gamingdoodz.familienzeit.ui.einstellungen.Kachel as SymbolKreis

/**
 * Fertige Ansichten: Leiste, Ausgeblendetes und die Seite „Heute“ passend zusammen. Danach lässt sich alles ändern.
 * Die Ansichten oben im Kalender bleiben, wie sie sind ([auf]).
 */
enum class FertigeAnsicht(val titel: String, val text: String) {
    KALENDER("Nur Kalender", "Termine und Geburtstage. Listen wie Einkauf und Aufgaben sind ausgeblendet."),
    KINDER("Familie mit Kindern", "Kalender, Einkauf und Aufgaben. Essen, Infos, Pinnwand und Kinderansicht liegen im Ordner „Zu Hause“."),
    ZU_ZWEIT("Haushalt zu zweit", "Kalender, Einkauf, Aufgaben und Essen gleich unten in der Leiste."),
    UEBERBLICK("Alles im Blick", "Die App beginnt mit „Heute“: Termine, Listen und mehr auf einer Seite."),
    ;

    val gestaltung: Gestaltung
        get() = when (this) {
            KALENDER -> Gestaltung(
                listOf(Einzeln(Kachel.KALENDER), Einzeln(Kachel.GEBURTSTAGE)),
                versteckt = setOf(Kachel.EINKAUF, Kachel.AUFGABEN, Kachel.ESSEN, Kachel.PINNWAND, Kachel.KINDER),
            )
            KINDER -> Gestaltung(
                listOf(
                    Einzeln(Kachel.KALENDER), Einzeln(Kachel.EINKAUF), Einzeln(Kachel.AUFGABEN),
                    Ordner(1, "Zu Hause", OrdnerSymbol.HAUS, listOf(Kachel.ESSEN, Kachel.INFOS, Kachel.PINNWAND, Kachel.KINDER)),
                ),
            )
            ZU_ZWEIT -> Gestaltung.standard().verstecken(Kachel.KINDER)
            UEBERBLICK -> Gestaltung(listOf(Kachel.HEUTE, Kachel.KALENDER, Kachel.EINKAUF, Kachel.AUFGABEN).map { Einzeln(it) })
        }

    fun auf(g: Gestaltung): Gestaltung = gestaltung.copy(ansichten = g.ansichten)

    /** Die Seite „Heute“ dazu. */
    val seite: Startseite
        get() = Startseite(
            when (this) {
                KALENDER -> listOf(Bausteinart.TERMINE, Bausteinart.COUNTDOWN, Bausteinart.MUELL, Bausteinart.GEBURTSTAGE, Bausteinart.MONAT)
                KINDER -> listOf(Bausteinart.TERMINE, Bausteinart.AUFGABEN, Bausteinart.EINKAUF, Bausteinart.ESSEN, Bausteinart.PINNWAND, Bausteinart.GEBURTSTAGE)
                ZU_ZWEIT -> listOf(Bausteinart.TERMINE, Bausteinart.EINKAUF, Bausteinart.ESSEN, Bausteinart.AUFGABEN, Bausteinart.GEBURTSTAGE)
                UEBERBLICK -> listOf(
                    Bausteinart.TERMINE, Bausteinart.EINKAUF, Bausteinart.ESSEN, Bausteinart.AUFGABEN, Bausteinart.MUELL,
                    Bausteinart.COUNTDOWN, Bausteinart.PINNWAND, Bausteinart.GEBURTSTAGE, Bausteinart.FRISTEN,
                )
            }.mapIndexed { i, a -> Baustein(i + 1, a, morgen = a == Bausteinart.ESSEN) },
        )

    companion object {
        /** Welche gerade eingestellt ist, null = etwas Eigenes. */
        fun wie(g: Gestaltung): FertigeAnsicht? = entries.firstOrNull { it.auf(g) == g.copy(folge = emptyList()) }

        fun passend(wer: Wer, was: Was): FertigeAnsicht = when (was) {
            Was.TERMINE -> KALENDER
            Was.ALLES -> UEBERBLICK
            Was.ALLTAG -> if (wer == Wer.KINDER) KINDER else ZU_ZWEIT
        }
    }
}

/** Die Antworten auf die zwei Fragen. */
enum class Wer(val titel: String, symbol: () -> ImageVector) {
    KINDER("Familie mit Kindern", { Symbole.Kinder }),
    OHNE("Zu zweit oder allein", { Symbole.Herz }),
    ;

    val symbol: ImageVector by lazy(symbol)
}

enum class Was(val titel: String, symbol: () -> ImageVector) {
    TERMINE("Nur Termine", { Symbole.Heute }),
    ALLTAG("Termine und Haushalt", { Symbole.Einkauf }),
    ALLES("Alles auf einer Seite", { Symbole.Kacheln }),
    ;

    val symbol: ImageVector by lazy(symbol)
}

/**
 * Einmal beim ersten Öffnen: zwei kurze Fragen, daraus ein Vorschlag mit Bild. [onFertig] bekommt die gewählte Ansicht
 * (null = überspringen, dann bleibt die übliche Leiste). Alles lässt sich später unter „Anpassen“ wechseln.
 */
@Composable
fun AnfangsAuswahl(lage: Lage, grossRuhig: Boolean, onGrossRuhig: (Boolean) -> Unit, onFertig: (FertigeAnsicht?) -> Unit) {
    val haptik = rememberHaptik()
    var wer by rememberSaveable { mutableStateOf<Wer?>(null) }
    var was by rememberSaveable { mutableStateOf<Was?>(null) }
    var ansicht by rememberSaveable { mutableStateOf<FertigeAnsicht?>(null) }
    val gezeigt = ansicht
    BackHandler { if (gezeigt != null) ansicht = null else onFertig(null) }
    Scaffold(
        bottomBar = {
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).navigationsRand(), contentAlignment = Alignment.Center) {
                Row(Modifier.widthIn(max = 560.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val knopf = Modifier.weight(1f).heightIn(min = 52.dp)
                    if (gezeigt == null) {
                        FilledTonalButton(onClick = { onFertig(null) }, modifier = knopf) { KnopfText("Überspringen") }
                        Button(
                            onClick = { haptik.tippen(); ansicht = FertigeAnsicht.passend(wer!!, was!!) },
                            enabled = wer != null && was != null,
                            modifier = knopf,
                        ) { KnopfText("Weiter") }
                    } else {
                        FilledTonalButton(onClick = { ansicht = null }, modifier = knopf) { KnopfText("Zurück") }
                        Button(onClick = { haptik.fertig(); onFertig(gezeigt) }, modifier = knopf) { KnopfText("Übernehmen") }
                    }
                }
            }
        },
    ) { innen ->
        Box(Modifier.padding(innen).fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp)) {
                if (gezeigt == null) {
                    Kopf("Wie nutzt du die App?", "Zwei kurze Fragen, dann richten wir sie passend ein.")
                    ZweiFragen(wer, was, { haptik.tippen(); wer = it }, { haptik.tippen(); was = it })
                } else {
                    Kopf("Das passt zu dir", "Tippe eine andere an, wenn dir die besser gefällt. Wechseln geht später unter „$ANPASSEN_TITEL“.")
                    AnsichtWahl(gezeigt, lage, { haptik.tippen(); ansicht = it }, grossRuhig, { haptik.tippen(); onGrossRuhig(it) })
                }
            }
        }
    }
}

/** Die zwei Fragen, beim ersten Öffnen und später unter „Schnell einrichten“. */
@Composable
internal fun ZweiFragen(wer: Wer?, was: Was?, onWer: (Wer) -> Unit, onWas: (Was) -> Unit) {
    Frage("Für wen ist der Kalender?", Wer.entries, wer, { it.titel }, { it.symbol }, onWer)
    Frage("Was möchtest du sehen?", Was.entries, was, { it.titel }, { it.symbol }, onWas)
}

@Composable
private fun Kopf(titel: String, text: String) {
    Text(titel, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() })
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 8.dp),
    )
}

@Composable
private fun <T> Frage(titel: String, antworten: List<T>, gewaehlt: T?, name: (T) -> String, symbol: (T) -> ImageVector, onWahl: (T) -> Unit) {
    val schema = MaterialTheme.colorScheme
    GruppenTitel(titel)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        antworten.forEach { a ->
            val an = a == gewaehlt
            val form = MaterialTheme.shapes.large
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .weicherSchatten(form, 3.dp)
                    .clip(form)
                    .background(if (an) schema.primaryContainer else kartenFarbe())
                    .selectable(an, role = Role.RadioButton) { onWahl(a) }
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                SymbolKreis(symbol(a))
                Spacer(Modifier.width(14.dp))
                Text(name(a), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (an) Icon(Symbole.Haken, contentDescription = null, tint = schema.primary, modifier = Modifier.padding(start = 8.dp).size(24.dp))
            }
        }
    }
}

/** Bild der gewählten Ansicht, darunter alle vier zum Antippen und der Schalter für große Schrift. */
@Composable
internal fun AnsichtWahl(
    gewaehlt: FertigeAnsicht,
    lage: Lage,
    onWahl: (FertigeAnsicht) -> Unit,
    grossRuhig: Boolean,
    onGrossRuhig: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val schema = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        AnsichtBild(gewaehlt, lage)
        Text(
            gewaehlt.text,
            style = MaterialTheme.typography.bodyMedium,
            color = schema.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 12.dp),
        )
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FertigeAnsicht.entries.chunked(2).forEach { reihe ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    reihe.forEach { a ->
                        val an = a == gewaehlt
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(MaterialTheme.shapes.medium)
                                .background(if (an) schema.primaryContainer else kartenFarbe())
                                .border(2.dp, if (an) schema.primary else schema.outlineVariant, MaterialTheme.shapes.medium)
                                .selectable(an, role = Role.RadioButton) { onWahl(a) }
                                .heightIn(min = 52.dp)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                        ) { KnopfText(a.titel, style = MaterialTheme.typography.titleSmall, color = if (an) schema.onPrimaryContainer else schema.onSurface) }
                    }
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .toggleable(grossRuhig, role = Role.Switch) { onGrossRuhig(it) }
                .heightIn(min = 60.dp)
                .padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Groß und ruhig", style = MaterialTheme.typography.titleMedium)
                Text("Größere Schrift und sanfte Farben", style = MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = grossRuhig, onCheckedChange = null)
        }
    }
}

/** Kleines Bild vom Handy: womit die App beginnt und was unten steht. */
@Composable
private fun AnsichtBild(a: FertigeAnsicht, lage: Lage) {
    val schema = MaterialTheme.colorScheme
    val g = a.gestaltung
    val leiste = g.sichtbareLeiste(lage)
    val start = g.start(lage)
    val rahmen = RoundedCornerShape(24.dp)
    BegrenzteSchrift(1f) {
        Column(
            Modifier
                .widthIn(max = 300.dp)
                .fillMaxWidth()
                .clip(rahmen)
                .background(schema.background)
                .border(2.dp, schema.outlineVariant, rahmen)
                .clearAndSetSemantics {
                    contentDescription = "Vorschau ${a.titel}: beginnt mit ${start.titel}, unten stehen " +
                        leiste.joinToString(", ") { if (it is Ordner) "der Ordner ${it.titel}" else it.inhalt.first().titel }
                },
        ) {
            Text(start.titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 14.dp, top = 10.dp))
            Column(Modifier.height(168.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (start == Kachel.HEUTE) {
                    Startseite.reihen(a.seite.bausteine.filter { it.art.geht(lage, g.versteckt) }).take(4).forEach { reihe ->
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            reihe.forEach { b ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f).fillMaxHeight().background(kartenFarbe(), MaterialTheme.shapes.small).padding(horizontal = 8.dp),
                                ) {
                                    Icon(b.art.symbol, contentDescription = null, tint = schema.primary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    KnopfText(b.art.titel.substringAfterLast(' '), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                            }
                        }
                    }
                } else {
                    WOCHE.forEach { (tag, breiten) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth().background(kartenFarbe(), MaterialTheme.shapes.small).padding(horizontal = 8.dp),
                        ) {
                            Text(tag, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(22.dp))
                            val farben = listOf(schema.primaryContainer, schema.secondaryContainer, schema.tertiaryContainer)
                            breiten.forEach { (farbe, breite) -> Box(Modifier.weight(breite).height(16.dp).background(farben[farbe], CircleShape)) }
                            breiten.sumOf { it.second.toDouble() }.let { if (it < 1.0) Spacer(Modifier.weight(1f - it.toFloat())) }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().background(kartenFarbe()).padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                val mitte = (leiste.size + 1) / 2
                leiste.forEachIndexed { i, p ->
                    if (i == mitte) Plus()
                    Column(Modifier.weight(1f).padding(horizontal = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(if (p is Ordner) p.symbol.symbol else p.inhalt.first().symbol, contentDescription = null, tint = schema.primary, modifier = Modifier.size(20.dp))
                        KnopfText(if (p is Ordner) p.titel else p.inhalt.first().kurz, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                if (leiste.size <= mitte) Plus()
            }
        }
    }
}

@Composable
private fun Plus() {
    val schema = MaterialTheme.colorScheme
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 2.dp).size(34.dp).background(schema.primary, CircleShape)) {
        Icon(Symbole.PlusRund, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(18.dp))
    }
}

/** Erfundene Woche für das Bild: Tag, dazu Farbe und Länge der Termine. */
private val WOCHE = listOf(
    "Mo" to listOf(0 to 0.6f),
    "Di" to listOf(1 to 0.45f, 2 to 0.4f),
    "Mi" to listOf(2 to 0.8f),
    "Do" to listOf(0 to 0.35f, 1 to 0.5f),
)
