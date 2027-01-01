package de.gamingdoodz.familienzeit.ui.kalender

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import de.gamingdoodz.familienzeit.ui.theme.fenster
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Besonderes
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.terminFarben
import de.gamingdoodz.familienzeit.ui.theme.LocalDesign
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import de.gamingdoodz.familienzeit.ui.theme.lesbarUnter
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import de.gamingdoodz.familienzeit.ui.theme.aufgeklappt
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.ceil

// Platz unten unter dem letzten Eintrag. Sitzt der Plus in der Leiste, verdeckt nichts die Liste: wenig Abstand.
// Ohne Leiste schwebt der Plus rechts unten (60 dp + Rand): dann so viel Platz, dass der letzte Eintrag frei bleibt.
val PlatzFuerKnopf: Dp
    @Composable get() = if (de.gamingdoodz.familienzeit.ui.listen.LocalPlusPlatz.current != null) 32.dp else 150.dp
private val tagLang = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Zeitraum.DEUTSCH)
private val tagMittel = DateTimeFormatter.ofPattern("EE, d. MMMM", Zeitraum.DEUTSCH)
private val tagUndMonat = DateTimeFormatter.ofPattern("d. MMMM", Zeitraum.DEUTSCH)
private val monatJahr = DateTimeFormatter.ofPattern("LLLL yyyy", Zeitraum.DEUTSCH)

private fun wochentagKurz(tag: LocalDate) =
    tag.dayOfWeek.getDisplayName(TextStyle.SHORT, Zeitraum.DEUTSCH).removeSuffix(".")

/** "Heute", "Morgen", "Gestern" oder der Wochentag mit Datum. */
fun tagName(tag: LocalDate, heute: LocalDate): String = when (tag) {
    heute -> "Heute · " + tagLang.format(tag)
    heute.plusDays(1) -> "Morgen · " + tagLang.format(tag)
    heute.minusDays(1) -> "Gestern · " + tagLang.format(tag)
    else -> tagLang.format(tag)
}

/** Wie [tagName], aber kurz genug für eine Zeile neben einem Knopf: „Heute, 27. Dezember“ oder „Di., 29. Dezember“. */
fun tagNameKurz(tag: LocalDate, heute: LocalDate): String = when (tag) {
    heute -> "Heute, " + tagUndMonat.format(tag)
    heute.plusDays(1) -> "Morgen, " + tagUndMonat.format(tag)
    heute.minusDays(1) -> "Gestern, " + tagUndMonat.format(tag)
    else -> tagMittel.format(tag)
}

@Composable
private fun DatumsKreis(tag: Int, istHeute: Boolean, gedimmt: Boolean = false, groesse: Int = 44, feiertag: Boolean = false) {
    val farben = MaterialTheme.colorScheme
    // Die Zahl allein sagt dem Bildschirmleser wenig, das ganze Datum steht jeweils außen dran.
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clearAndSetSemantics {}
            .size(groesse.dp)
            .background(if (istHeute) farben.primary else Color.Transparent, CircleShape)
            .then(if (feiertag && !istHeute) Modifier.border(1.5.dp, farben.tertiary.copy(alpha = if (gedimmt) 0.45f else 1f), CircleShape) else Modifier),
    ) {
        // Im kleinen Kreis des Monats wächst die Zahl kaum mit, sonst stößt sie an den Ring der Feiertage
        BegrenzteSchrift(if (groesse < 36) 1.1f else 1.3f) { Text(
            text = tag.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = when {
                istHeute -> farben.onPrimary
                gedimmt -> (if (feiertag) farben.tertiary else farben.onSurfaceVariant).copy(alpha = 0.75f)
                feiertag -> farben.tertiary
                else -> farben.onSurface
            },
        ) }
    }
}

/** Freundlicher Hinweis, wenn nichts ansteht. */
@Composable
private fun FreierTag(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Symbole.Sonne, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(text, style = MaterialTheme.typography.titleMedium)
        Text(
            "Tippe auf Plus, um etwas einzutragen.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

// ---------- Tag ----------

@Composable
fun TagSeite(
    tag: LocalDate,
    heute: LocalDate,
    jetzt: LocalTime,
    daten: Kalenderdaten,
    onTermin: (Termin) -> Unit,
) {
    val termine = remember(tag, daten) { daten.am(tag) }
    val besonderes = remember(tag, daten) { daten.besondereAm(tag) }
    val ganztags = termine.filter { it.ganztaegig }
    val mitZeit = termine.filter { !it.ganztaegig }
    // Die Jetzt-Linie steht vor dem ersten Termin, der noch nicht begonnen hat.
    val jetztVor = if (tag == heute) mitZeit.indexOfFirst { !it.von!!.isBefore(jetzt) }.let { if (it < 0) mitZeit.size else it } else -1

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = PlatzFuerKnopf),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "kopf") {
            val anzahl = when (termine.size) {
                0 -> "Nichts geplant"
                1 -> "1 Termin"
                else -> "${termine.size} Termine"
            }
            // Tag und Datum stehen schon groß in der Kopfzeile: hier nur, was dort fehlt
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
                    .clearAndSetSemantics {
                        heading()
                        contentDescription = listOf(tagName(tag, heute), anzahl, besondereText(besonderes)).filter { it.isNotBlank() }.joinToString(", ")
                    },
            ) {
                if (termine.isNotEmpty()) {
                    Text(
                        anzahl,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                besonderes?.let { BesondereSchilder(it) }
            }
        }
        if (termine.isEmpty()) {
            item(key = "frei") { FreierTag(if (tag == heute) "Heute ist nichts geplant" else "Ein freier Tag", Modifier.erscheinen(0)) }
        }
        itemsIndexed(ganztags, key = { _, t -> "g" + t.id }) { i, t ->
            TerminKarte(t, tag, daten, vorbei = tag.isBefore(heute), onClick = { onTermin(t) }, modifier = Modifier.erscheinen(i))
        }
        mitZeit.forEachIndexed { i, t ->
            if (i == jetztVor) item(key = "jetzt") { JetztLinie(jetzt) }
            item(key = "z" + t.id) {
                TerminKarte(
                    t, tag, daten,
                    vorbei = istVorbei(t, tag, heute, jetzt),
                    onClick = { onTermin(t) },
                    modifier = Modifier.erscheinen(ganztags.size + i),
                )
            }
        }
        if (jetztVor == mitZeit.size && mitZeit.isNotEmpty()) item(key = "jetzt") { JetztLinie(jetzt) }
    }
}

// ---------- Woche ----------

/** Woche mit den Schulferien einmal fest darüber (statt an jedem Tag). */
@Composable
fun WochenSeite(
    montag: LocalDate,
    heute: LocalDate,
    jetzt: LocalTime,
    daten: Kalenderdaten,
    onTag: (LocalDate) -> Unit,
    onTermin: (Termin) -> Unit,
    onNaechste: () -> Unit = {},
) {
    val ferien = remember(montag, daten) { (0L..6L).mapNotNull { daten.besondere.ferienAm(montag.plusDays(it)) }.distinct() }
    Column(Modifier.fillMaxSize()) {
        if (ferien.isNotEmpty()) FerienBand(ferien, Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 4.dp))
        Box(Modifier.weight(1f)) { WochenTage(montag, heute, jetzt, daten, onTag, onTermin, onNaechste) }
    }
}

@Composable
private fun WochenTage(
    montag: LocalDate,
    heute: LocalDate,
    jetzt: LocalTime,
    daten: Kalenderdaten,
    onTag: (LocalDate) -> Unit,
    onTermin: (Termin) -> Unit,
    onNaechste: () -> Unit,
) {
    if (aufgeklappt()) {
        WochenDoppelseite(montag, heute, jetzt, daten, onTag, onTermin, onNaechste)
        return
    }
    val tage = remember(montag) { (0L..6L).map { montag.plusDays(it) } }
    // In der aktuellen Woche so weit scrollen, dass heute sicher sichtbar ist (zwei Tage davor bleiben im Blick).
    val heuteNr = tage.indexOf(heute)
    // Tablet und Foldable: Tage nebeneinander in Spalten (Mo Di / Mi Do …), so passt die ganze Woche auf einen Blick
    if (fenster().gross) {
        val raster = rememberLazyGridState(initialFirstVisibleItemIndex = if (heuteNr > 3) heuteNr - 2 else 0)
        HeuteZeigen(heuteNr, raster, bildEnde = { raster.layoutInfo.run { viewportEndOffset - afterContentPadding } }, zuHeute = { raster.scrollToItem(heuteNr) }) {
            raster.layoutInfo.visibleItemsInfo.map { Triple(it.index, it.offset.y, it.size.height) }
        }
        LazyVerticalGrid(
            // 310 dp: so stehen auch auf einem großen Handy quer zwei Tage nebeneinander
            columns = GridCells.Adaptive(310.dp),
            state = raster,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = PlatzFuerKnopf),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(tage, key = { _, t -> t.toEpochDay() }) { i, tag ->
                TagKarte(tag, heute, jetzt, daten, onTag, onTermin, Modifier.erscheinen(i))
            }
        }
        return
    }
    val liste = rememberLazyListState(initialFirstVisibleItemIndex = if (heuteNr > 2) heuteNr - 2 else 0)
    HeuteZeigen(heuteNr, liste, bildEnde = { liste.layoutInfo.run { viewportEndOffset - afterContentPadding } }, zuHeute = { liste.scrollToItem(heuteNr) }) {
        liste.layoutInfo.visibleItemsInfo.map { Triple(it.index, it.offset, it.size) }
    }
    LazyColumn(
        state = liste,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = PlatzFuerKnopf),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(tage, key = { _, t -> t.toEpochDay() }) { i, tag ->
            TagKarte(tag, heute, jetzt, daten, onTag, onTermin, Modifier.erscheinen(i))
        }
    }
}

/**
 * Heute ganz zeigen: Ragt die Karte von heute unten aus dem Bild, rutscht die Liste so weit hoch, dass sie ganz zu
 * sehen ist (höchstens bis heute oben steht). Kommen Ferien, Termine oder Countdowns erst nach dem Öffnen an, werden
 * die Karten höher: dann noch einmal, aber nur solange niemand selbst gescrollt hat.
 * [karten]: Nummer, Oberkante und Höhe der sichtbaren Karten.
 */
@Composable
private fun HeuteZeigen(
    heuteNr: Int,
    liste: ScrollableState,
    bildEnde: () -> Int,
    zuHeute: suspend () -> Unit,
    karten: () -> List<Triple<Int, Int, Int>>,
) {
    if (heuteNr < 0) return
    val dichte = LocalDensity.current
    LaunchedEffect(heuteNr) {
        val luft = with(dichte) { 8.dp.toPx() }
        // Scrollt jemand selbst (Finger oder Bildschirmleser), bleibt die Liste ab da in Ruhe
        var eigenes = false
        var fremdes = false
        launch { snapshotFlow { liste.isScrollInProgress }.collect { if (it && !eigenes) fremdes = true } }
        snapshotFlow { bildEnde() to karten().map { it.first to it.third } }
            .distinctUntilChanged()
            .collect { (_, sichtbar) ->
                if (sichtbar.isEmpty()) return@collect
                // Erst nach dem Messen scrollen (sonst kann der Sprung mitten im Messen landen)
                withFrameNanos { }
                if (fremdes || liste.isScrollInProgress) return@collect
                eigenes = true
                if (karten().none { it.first == heuteNr }) zuHeute()
                karten().firstOrNull { it.first == heuteNr }?.let { (_, oben, hoehe) ->
                    val weg = minOf(oben + hoehe - bildEnde() + luft, oben.toFloat())
                    // Der oberste Tag bleibt nicht halb verdeckt: weiter bis zum Anfang des nächsten (spätestens heute)
                    if (weg > 1f) liste.scrollBy(karten().filter { it.second >= weg }.minOfOrNull { it.second }?.toFloat() ?: weg)
                }
                eigenes = false
            }
    }
}

/**
 * Aufgeklapptes Foldable: die Woche wie ein Buchkalender, links die ersten vier Tage, rechts die letzten drei
 * und darunter, was in der Woche danach kommt. Lange Titel dürfen zwei Zeilen haben.
 */
@Composable
private fun WochenDoppelseite(
    montag: LocalDate,
    heute: LocalDate,
    jetzt: LocalTime,
    daten: Kalenderdaten,
    onTag: (LocalDate) -> Unit,
    onTermin: (Termin) -> Unit,
    onNaechste: () -> Unit,
) {
    val rollen = rememberScrollState()
    // Volle Woche, die nicht ins Bild passt: heute beim Öffnen ganz zeigen (Ober- und Unterkante der Karte)
    var heuteLage by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val dichte = LocalDensity.current
    LaunchedEffect(Unit) {
        val luft = with(dichte) { 16.dp.roundToPx() }
        var verlassen: Int? = null
        // Wie bei der einfachen Woche: nachziehen, wenn die Karten später höher werden, bis jemand selbst scrollt
        snapshotFlow { heuteLage to rollen.viewportSize }
            .takeWhile { verlassen == null || verlassen == rollen.value }
            .collect { (lage, hoehe) ->
                if (lage == null || hoehe == 0) return@collect
                withFrameNanos { }
                val weg = minOf(lage.second + luft - rollen.viewportSize, lage.first)
                if (weg > rollen.value) rollen.scrollTo(weg)
                verlassen = rollen.value
            }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rollen)
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = PlatzFuerKnopf),
    ) {
        listOf(0..3, 4..6).forEach { haelfte ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                haelfte.forEach { i ->
                    val tag = montag.plusDays(i.toLong())
                    TagKarte(
                        tag, heute, jetzt, daten, onTag, onTermin,
                        Modifier
                            .then(
                                if (tag == heute) Modifier.onPlaced {
                                    val y = it.positionInParent().y.toInt()
                                    heuteLage = y to y + it.size.height
                                } else Modifier,
                            )
                            .erscheinen(i),
                    )
                }
                if (haelfte.last == 6) DieWocheDanach(montag.plusWeeks(1), heute, jetzt, daten, onNaechste, onTermin, Modifier.erscheinen(7))
            }
        }
    }
}

/** Vorschau auf die Woche ab [montag]: Feiertage und die ersten Termine. Tippen blättert dorthin. */
@Composable
private fun DieWocheDanach(
    montag: LocalDate,
    heute: LocalDate,
    jetzt: LocalTime,
    daten: Kalenderdaten,
    onOeffnen: () -> Unit,
    onTermin: (Termin) -> Unit,
    modifier: Modifier = Modifier,
) {
    val farben = MaterialTheme.colorScheme
    val form = MaterialTheme.shapes.large
    // Mehrtägige nur am ersten Tag der Woche oder an ihrem Beginn
    val tage = remember(montag, daten) {
        (0L..6L).map { i ->
            val tag = montag.plusDays(i)
            Triple(tag, daten.besondere.feiertagAm(tag), daten.am(tag).filter { it.beginn == tag || i == 0L })
        }
    }
    val anzahl = tage.sumOf { it.third.size }
    val titel = Zeitraum.wocheRelativ(montag, heute) ?: "Die Woche danach"
    Surface(
        onClick = onOeffnen,
        shape = form,
        color = farben.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "$titel, ${Zeitraum.kwText(montag)}, " + if (anzahl == 1) "1 Termin" else "$anzahl Termine" },
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 4.dp).clearAndSetSemantics {}) {
                Text(titel, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(Zeitraum.kwText(montag), style = MaterialTheme.typography.labelMedium, color = farben.onSurfaceVariant, maxLines = 1, softWrap = false)
                Icon(Symbole.Weiter, null, Modifier.size(20.dp), tint = farben.primary)
            }
            var frei = 4
            tage.forEach { (tag, feiertag, termine) ->
                val zeigen = termine.take(frei)
                if (feiertag == null && zeigen.isEmpty()) return@forEach
                frei -= zeigen.size
                Row {
                    BegrenzteSchrift {
                        Text(
                            "${wochentagKurz(tag)} ${tag.dayOfMonth}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (feiertag != null) farben.tertiary else farben.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.width(52.dp).padding(top = if (feiertag != null) 4.dp else 14.dp).clearAndSetSemantics {},
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        feiertag?.let { BesondereSchilder(Besonderes(it, null)) }
                        zeigen.forEach { t ->
                            TerminZeile(t, tag, daten, vorbei = istVorbei(t, tag, heute, jetzt), zeilen = 2, onClick = { onTermin(t) })
                        }
                    }
                }
            }
            val rest = anzahl - (4 - frei)
            if (anzahl == 0 || rest > 0) {
                Text(
                    if (anzahl == 0) "Noch nichts geplant" else if (rest == 1) "und 1 weiterer Termin" else "und $rest weitere Termine",
                    style = MaterialTheme.typography.bodyMedium,
                    color = farben.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

@Composable
private fun TagKarte(
    tag: LocalDate,
    heute: LocalDate,
    jetzt: LocalTime,
    daten: Kalenderdaten,
    onTag: (LocalDate) -> Unit,
    onTermin: (Termin) -> Unit,
    modifier: Modifier = Modifier,
    // Lange Titel dürfen umbrechen, statt mit „…“ zu enden
    zeilen: Int = 3,
) {
    val farben = MaterialTheme.colorScheme
    val istHeute = tag == heute
    val wochenende = tag.dayOfWeek == DayOfWeek.SATURDAY || tag.dayOfWeek == DayOfWeek.SUNDAY
    val termine = remember(tag, daten) { daten.am(tag) }
    val besonderes = remember(tag, daten) { daten.besondereAm(tag) }
    val beschreibung = tagName(tag, heute) + ", " + when (termine.size) {
        0 -> "frei"
        1 -> "1 Termin"
        else -> "${termine.size} Termine"
    } + besondereText(besonderes).let { if (it.isBlank()) "" else ", $it" }
    val form = MaterialTheme.shapes.large
    val feiertag = besonderes?.feiertag != null
    val vorbei = tag.isBefore(heute)
    Surface(
        onClick = { onTag(tag) },
        shape = form,
        color = when {
            istHeute -> farben.primaryContainer.copy(alpha = 0.35f).compositeOver(kartenFarbe())
            wochenende -> farben.tertiaryContainer.copy(alpha = 0.16f).compositeOver(kartenFarbe())
            else -> kartenFarbe()
        },
        modifier = modifier
            .weicherSchatten(form, if (istHeute) 10.dp else 4.dp)
            .fillMaxWidth()
            .semantics { contentDescription = beschreibung }
            .then(if (istHeute) Modifier.border(1.5.dp, farben.primary.copy(alpha = 0.6f), form) else Modifier),
    ) {
        // Design „Bunt“: jeder Wochentag hat seine Farbe (Streifen links und Wochentag)
        val tagFarbe = LocalDesign.current.tagFarben?.getOrNull(tag.dayOfWeek.value - 1)?.takeIf { !istHeute }
        val karte = kartenFarbe()
        Row(
            Modifier
                .then(if (tagFarbe != null) Modifier.drawBehind { drawRect(tagFarbe, size = Size(7.dp.toPx(), size.height)) } else Modifier)
                .padding(start = if (tagFarbe != null) 14.dp else 10.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        ) {
            // Datumsspalte: heute als kräftige Kachel, sonst ruhig
            Column(
                Modifier
                    .width(58.dp)
                    .clearAndSetSemantics {}
                    .clip(MaterialTheme.shapes.medium)
                    // Ferientage in derselben Farbe wie im Monat
                    .background(if (istHeute) farben.primary else if (besonderes?.ferien != null) ferienFarbe().copy(alpha = 0.55f) else Color.Transparent)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BegrenzteSchrift {
                    // Heute steht direkt in der Kachel, statt als eigene Zeile daneben
                    // (Schrift dafür nur wenig vergrößert, damit „Heute“ nie abgeschnitten wird)
                    BegrenzteSchrift(if (istHeute) 1.1f else 1.3f) {
                        Text(
                            text = if (istHeute) "Heute" else wochentagKurz(tag).uppercase(Zeitraum.DEUTSCH),
                            style = if (istHeute) MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold) else MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            color = when {
                                istHeute -> farben.onPrimary.copy(alpha = 0.9f)
                                feiertag -> farben.tertiary
                                tagFarbe != null -> lesbarUnter(tagFarbe, karte)
                                else -> farben.onSurfaceVariant
                            }.copy(alpha = if (vorbei) VORBEI_ALPHA else 1f),
                        )
                    }
                    Text(
                        text = tag.dayOfMonth.toString(),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = when {
                            istHeute -> farben.onPrimary
                            feiertag -> farben.tertiary
                            vorbei -> farben.onSurfaceVariant.copy(alpha = 0.75f)
                            else -> farben.onSurface
                        },
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                besonderes?.feiertag?.let { BesondereSchilder(Besonderes(it), Modifier.padding(start = 8.dp, top = 2.dp, bottom = 4.dp).clearAndSetSemantics {}) }
                if (termine.isEmpty()) {
                    Text(
                        "Frei",
                        style = MaterialTheme.typography.bodyLarge,
                        color = farben.onSurfaceVariant,
                        modifier = Modifier
                            .padding(start = 8.dp, top = if (feiertag) 0.dp else 12.dp)
                            .clearAndSetSemantics {},
                    )
                } else {
                    termine.forEach { t ->
                        TerminZeile(t, tag, daten, vorbei = istVorbei(t, tag, heute, jetzt), zeilen = zeilen, onClick = { onTermin(t) })
                    }
                }
            }
        }
    }
}

/**
 * Handy quer: Blättern als runder Pfeil in der Kopfzeile statt einer eigenen Zeile unter dem Kopf.
 * Spart eine ganze Zeile Höhe; Bedienung und Namen für TalkBack wie bei [Blaettern].
 */
@Composable
fun BlaetternPfeil(beschreibung: String, richtung: Int, onBlaettern: (Int) -> Unit) {
    val haptik = rememberHaptik()
    IconButton(
        onClick = { haptik.tippen(); onBlaettern(richtung) },
        modifier = Modifier.semantics { contentDescription = beschreibung },
    ) {
        Icon(
            Symbole.Weiter,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = if (richtung < 0) 180f else 0f },
        )
    }
}

/** „Heute“ neben den Pfeilen in der Kopfzeile (nur wenn weggeblättert), auf schmalen Handys und quer nur das Symbol. */
@Composable
fun HeuteKnopf(onHeute: () -> Unit, mitText: Boolean = false) {
    val haptik = rememberHaptik()
    Surface(
        onClick = { haptik.tippen(); onHeute() },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = (if (mitText) Modifier.height(48.dp) else Modifier.size(48.dp)).padding(3.dp),
    ) {
        if (mitText) Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) { KnopfText("Heute", style = MaterialTheme.typography.labelLarge) }
        else Box(contentAlignment = Alignment.Center) { Icon(Symbole.Heute, contentDescription = "Heute", modifier = Modifier.size(22.dp)) }
    }
}

/**
 * Zwei Knöpfe zum Blättern: zurück und weiter. Stehen fest über der Seite und nicht in der Liste,
 * damit nichts sie verdeckt (Plus- und Einkaufsknopf) und kein Scrollen oder Dehn-Effekt Tipps schluckt.
 */
@Composable
fun Blaettern(
    zurueck: String,
    weiter: String,
    onBlaettern: (Int) -> Unit,
    modifier: Modifier = Modifier,
    kurzZurueck: String = zurueck,
    kurzWeiter: String = weiter,
    immerKurz: Boolean = false,
    onHeute: (() -> Unit)? = null,
) {
    BegrenzteSchrift(1.3f) {
        Row(
            modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Weggeblättert: „Heute“ in der Mitte, die Seiten kürzer, damit nichts abgeschnitten wird
            val z = if (immerKurz || onHeute != null) kurzZurueck else zurueck
            val w = if (immerKurz || onHeute != null) kurzWeiter else weiter
            TextButton(
                onClick = { onBlaettern(-1) },
                modifier = Modifier.weight(1f, fill = false).heightIn(min = 48.dp).clearAndSetSemantics {
                    contentDescription = zurueck; role = Role.Button; onClick { onBlaettern(-1); true }
                },
            ) {
                Icon(Symbole.Weiter, null, Modifier.size(20.dp).graphicsLayer { rotationZ = 180f })
                Spacer(Modifier.width(4.dp))
                KnopfText(z, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            AnimatedVisibility(
                visible = onHeute != null,
                enter = fadeIn(Bewegung.weich()) + scaleIn(Bewegung.weich()),
                exit = fadeOut(Bewegung.weich()) + scaleOut(Bewegung.weich()),
            ) {
                val haptik = rememberHaptik()
                val letztes = remember { mutableStateOf(onHeute) }
                if (onHeute != null) letztes.value = onHeute
                Surface(
                    onClick = { haptik.tippen(); letztes.value?.invoke() },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 4.dp).heightIn(min = 48.dp).padding(vertical = 4.dp),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Symbole.Heute, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Heute", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
            TextButton(
                onClick = { onBlaettern(1) },
                modifier = Modifier.weight(1f, fill = false).heightIn(min = 48.dp).clearAndSetSemantics {
                    contentDescription = weiter; role = Role.Button; onClick { onBlaettern(1); true }
                },
            ) {
                KnopfText(w, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(4.dp))
                Icon(Symbole.Weiter, null, Modifier.size(20.dp))
            }
        }
    }
}

// ---------- Monat ----------

private val WOCHENTAG_KURZ = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

/** Breite der schmalen Spalte mit den Kalenderwochen im Monat. */
private val KW_BREITE = 22.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MonatsSeite(
    monat: YearMonth,
    heute: LocalDate,
    jetzt: LocalTime,
    daten: Kalenderdaten,
    onTag: (LocalDate) -> Unit,
    onTermin: (Termin) -> Unit,
) {
    val start = Zeitraum.montag(monat.atDay(1))
    val quer = niedrig() && fenster().gross
    // Foldable aufgeklappt: höhere Zeilen, damit der Monat den Bildschirm füllt
    val zeileMin = if (aufgeklappt()) 96.dp else 56.dp
    val wochen = ((monat.atEndOfMonth().toEpochDay() - start.toEpochDay()) / 7 + 1).toInt()
    var gewaehlt by rememberSaveable(monat) {
        mutableStateOf(if (YearMonth.from(heute) == monat) heute.toEpochDay() else monat.atDay(1).toEpochDay())
    }
    val gewaehlterTag = LocalDate.ofEpochDay(gewaehlt)
    val liste = rememberLazyListState()
    val dichte = LocalDensity.current
    // Oberkante der Zeile mit dem gewählten Tag (im Raster) und Höhe des Bereichs „gewählter Tag“ unten
    var zeileOben by remember { mutableIntStateOf(0) }
    val zeilen = remember(monat) { IntArray(6) }
    var kopfHoehe by remember { mutableIntStateOf(0) }
    var auswahlGemessen by remember { mutableStateOf(-1L to 0) }
    var getippt by remember { mutableIntStateOf(0) }
    var extraUnten by remember(monat) { mutableStateOf(0.dp) }
    // Nach dem Antippen so weit scrollen, dass die Termine des Tages zu sehen sind, ohne die Zeile
    // mit dem Tag selbst aus dem Bild zu schieben. Passt alles schon, bewegt sich nichts.
    LaunchedEffect(getippt) {
        if (getippt == 0 || quer) return@LaunchedEffect
        val ziel = gewaehlt
        val hoehe = withTimeoutOrNull(600) {
            snapshotFlow { auswahlGemessen }.first { it.first == ziel }.second
        } ?: return@LaunchedEffect
        val info = liste.layoutInfo
        val raster = info.visibleItemsInfo.firstOrNull { it.key == "raster" } ?: return@LaunchedEffect
        val ende = info.viewportEndOffset - info.afterContentPadding
        val auswahlOben = info.visibleItemsInfo.firstOrNull { it.key == "auswahl" }?.offset
            ?: info.visibleItemsInfo.last().let { it.offset + it.size }
        val luft = with(dichte) { 8.dp.toPx() }
        val noetig = auswahlOben + minOf(hoehe, ende - kopfHoehe) - ende + luft
        // Die Wochentage kleben am oberen Rand (über dem Innenabstand)
        val oben = kopfHoehe - info.beforeContentPadding
        val erlaubt = raster.offset + zeileOben - oben - luft
        if (noetig <= 1f) return@LaunchedEffect
        // Nur ganze Wochen nach oben schieben, damit keine Zeile halb unter den Wochentagen hängt
        val weg = (0 until wochen)
            .map { raster.offset + zeilen[it] - oben.toFloat() }
            .filter { it >= noetig && it <= erlaubt + luft }
            .minOrNull() ?: erlaubt
        // Reicht der Inhalt darunter nicht, kommt unten etwas Leerraum dazu, damit die Woche sauber oben anliegt
        val moeglich = auswahlOben + hoehe + with(dichte) { extraUnten.toPx() } - ende
        if (weg > moeglich) {
            extraUnten = with(dichte) { (weg - moeglich).toDp() } + extraUnten
            withFrameNanos { }
            withFrameNanos { }
        }
        if (weg > 1f) liste.animateScrollBy(weg, Bewegung.weich())
    }

    // Bausteine der Seite: im Hochformat untereinander, auf dem Handy quer nebeneinander
    val kopf: @Composable () -> Unit = {
            BegrenzteSchrift {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().onSizeChanged { kopfHoehe = it.height }) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clearAndSetSemantics {}) {
                // Über der Spalte mit den Kalenderwochen
                // Schrift wächst hier nicht mit, damit „KW“ in die schmale Spalte passt
                Box(Modifier.width(KW_BREITE).align(Alignment.CenterVertically), contentAlignment = Alignment.Center) {
                    BegrenzteSchrift(1f) {
                        Text(
                            "KW",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                de.gamingdoodz.familienzeit.daten.Woche.tage().map { WOCHENTAG_KURZ[it.value - 1] }.forEach {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            }
            }
    }
    // [zeile]: feste Zeilenhöhe (Handy quer, damit der ganze Monat in die Höhe passt), sonst null
    val raster: @Composable (Dp?) -> Unit = { zeile ->
            // Im engen Raster wächst die Schrift nur begrenzt mit, die Zeilen dürfen höher werden.
            BegrenzteSchrift { BoxWithConstraints(Modifier.fillMaxWidth()) {
                val beschriftung = if (zeile == null) rememberMonatsText((maxWidth - KW_BREITE) / 7) else null
                val verteilt = remember(start, daten, beschriftung, zeileMin) {
                    if (beschriftung == null) emptyList() else (0 until wochen).map { w ->
                        val montag = start.plusDays(w * 7L)
                        MonatsWoche.verteilen(
                            montag, (0..6L).map { daten.am(montag.plusDays(it)) },
                            hoechstens = 4, mindestens = if (zeileMin > 90.dp) 3 else 2,
                        ) { beschriftung(it).zeilen }
                    }
                }
                Column { repeat(wochen) { woche ->
                    val zeileHatAuswahl = (0..6).any { start.plusDays((woche * 7 + it).toLong()) == gewaehlterTag }
                    val inhalt = verteilt.getOrNull(woche)
                    val linie = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(zeile ?: maxOf(zeileMin, MONAT_KOPF + (reihenHoehe() + REIHEN_LUFT) * (inhalt?.reihen ?: 0) + 4.dp))
                            // Feine Linie zwischen den Wochen: in vollen Monaten sieht man sofort, was zu welcher Zeile gehört
                            .drawBehind { if (zeile == null && woche > 0) drawRect(linie, size = Size(size.width, 1.dp.toPx())) }
                            .onPlaced {
                                zeilen[woche] = it.positionInParent().y.toInt()
                                if (zeileHatAuswahl) zeileOben = zeilen[woche]
                            },
                    ) {
                    Row(Modifier.fillMaxSize()) {
                        // Kalenderwoche vorn in jeder Zeile, schmal und leise
                        val wocheStart = start.plusDays((woche * 7).toLong())
                        Box(
                            contentAlignment = Alignment.TopCenter,
                            modifier = Modifier
                                .width(KW_BREITE)
                                .fillMaxHeight()
                                .padding(top = if (quer) 8.dp else 12.dp)
                                .clearAndSetSemantics {},
                        ) {
                            Text(
                                Zeitraum.kw(wocheStart).toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        repeat(7) { spalte ->
                            val tag = start.plusDays((woche * 7 + spalte).toLong())
                            MonatsZelle(
                                tag = tag,
                                imMonat = tag.month == monat.month,
                                istHeute = tag == heute,
                                gewaehlt = tag == gewaehlterTag,
                                daten = daten,
                                kompakt = quer,
                                kreis = 30,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    // Zweites Tippen öffnet den Tag.
                                    if (tag == gewaehlterTag) onTag(tag) else {
                                        gewaehlt = tag.toEpochDay()
                                        getippt++
                                    }
                                },
                            )
                        }
                    }
                    if (inhalt != null && beschriftung != null) {
                        WochenTermine(
                            inhalt, daten, beschriftung,
                            imMonat = { start.plusDays(woche * 7L + it).month == monat.month },
                            modifier = Modifier.matchParentSize().padding(start = KW_BREITE, top = MONAT_KOPF),
                        )
                    }
                    }
                } }
            } }
    }
    val legende: @Composable () -> Unit = {
            val (ferien, feiertag) = remember(monat, daten) {
                val tage = (1..monat.lengthOfMonth()).map { daten.besondereAm(monat.atDay(it)) }
                tage.any { it?.ferien != null } to tage.any { it?.feiertag != null }
            }
            MonatsLegende(ferien, feiertag)
    }
    val auswahl: @Composable () -> Unit = {
            AnimatedContent(
                targetState = gewaehlterTag,
                transitionSpec = { fadeIn(Bewegung.weich()).togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2))) },
                label = "Auswahl",
            ) { tag ->
                val termine = remember(tag, daten) { daten.am(tag) }
                val besonderes = remember(tag, daten) { daten.besondereAm(tag) }
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.onSizeChanged { if (tag == gewaehlterTag) auswahlGemessen = tag.toEpochDay() to it.height },
                ) {
                    // Große Schrift: Überschrift wächst nur begrenzt mit, sonst quetscht sie „Tag öffnen“ an den Rand
                    BegrenzteSchrift(1.2f) {
                    if (quer) {
                        // Schmale Spalte: Überschrift über die ganze Breite, „Tag öffnen“ darunter (sonst bricht sie mitten im Wort)
                        Column(Modifier.padding(start = 4.dp)) {
                            Text(
                                tagNameKurz(tag, heute),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.semantics { heading(); contentDescription = tagName(tag, heute) },
                            )
                            TextButton(onClick = { onTag(tag) }, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(start = 0.dp, end = 8.dp)) {
                                KnopfText("Tag öffnen", maxLines = 1, softWrap = false)
                                Icon(Symbole.Weiter, null, Modifier.size(20.dp))
                            }
                        }
                    } else
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
                        Text(
                            tagNameKurz(tag, heute),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f).semantics { heading(); contentDescription = tagName(tag, heute) },
                        )
                        TextButton(onClick = { onTag(tag) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            KnopfText("Tag öffnen", maxLines = 1, softWrap = false)
                            Icon(Symbole.Weiter, null, Modifier.size(20.dp))
                        }
                    }
                    }
                    besonderes?.let { BesondereSchilder(it, Modifier.padding(start = 4.dp)) }
                    if (termine.isEmpty()) {
                        Text(
                            "Nichts geplant",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                    termine.forEach { t ->
                        TerminKarte(t, tag, daten, vorbei = istVorbei(t, tag, heute, jetzt), onClick = { onTermin(t) }, schmal = quer)
                    }
                }
            }
    }

    // Handy quer: der Monat links, die Termine des gewählten Tages rechts daneben (untereinander wäre kein Platz)
    if (quer) {
        Row(Modifier.fillMaxSize()) {
            // Zeilen so hoch, dass alle Wochen ohne Scrollen ins Bild passen (Datum bleibt ganz lesbar: mind. 44 dp)
            BoxWithConstraints(Modifier.weight(1.5f).fillMaxHeight()) {
                val kopfDp = with(dichte) { kopfHoehe.toDp() }.coerceAtLeast(24.dp)
                val zeile = ((maxHeight - kopfDp - 12.dp) / wochen).coerceIn(44.dp, 56.dp)
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    stickyHeader(key = "kopf") { kopf() }
                    item(key = "raster") { raster(zeile) }
                }
            }
            // Rechts: Termine des gewählten Tages, darunter die Erklärung der Farben
            LazyColumn(
                contentPadding = PaddingValues(start = 6.dp, end = 12.dp, top = 8.dp, bottom = PlatzFuerKnopf),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) {
                item(key = "auswahl") { auswahl() }
                item(key = "legende") { legende() }
            }
        }
        return
    }

    LazyColumn(
        state = liste,
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = PlatzFuerKnopf),
        modifier = Modifier.fillMaxSize(),
    ) {
        // Wochentage bleiben oben stehen, auch wenn das Raster ein Stück hochrutscht
        stickyHeader(key = "kopf") { kopf() }
        item(key = "raster") { raster(null) }
        item(key = "legende") { legende() }
        item(key = "trenner") {
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
        item(key = "auswahl") { auswahl() }
        item(key = "unten") { Spacer(Modifier.height(extraUnten)) }
    }
}

@Composable
private fun MonatsZelle(
    tag: LocalDate,
    imMonat: Boolean,
    istHeute: Boolean,
    gewaehlt: Boolean,
    daten: Kalenderdaten,
    modifier: Modifier,
    kompakt: Boolean = false,
    kreis: Int = 30,
    onClick: () -> Unit,
) {
    val schema = MaterialTheme.colorScheme
    val termine = remember(tag, daten) { daten.am(tag) }
    val besonderes = remember(tag, daten) { daten.besondereAm(tag) }
    // Ferien als durchgehendes Band hinter den Tagen (ohne Lücke zwischen den Zellen)
    val ferien = besonderes?.ferien != null
    val band = ferienFarbe().copy(alpha = if (imMonat) 0.55f else 0.25f)
    val bandForm = remember(tag, daten) {
        val links = tag.dayOfWeek == de.gamingdoodz.familienzeit.daten.Woche.start || daten.besondere.ferienAm(tag.minusDays(1)) == null
        val rechts = tag.dayOfWeek == de.gamingdoodz.familienzeit.daten.Woche.ende || daten.besondere.ferienAm(tag.plusDays(1)) == null
        RoundedCornerShape(
            topStart = if (links) 12.dp else 0.dp, bottomStart = if (links) 12.dp else 0.dp,
            topEnd = if (rechts) 12.dp else 0.dp, bottomEnd = if (rechts) 12.dp else 0.dp,
        )
    }
    val beschreibung = buildString {
        append(tagLang.format(tag))
        if (istHeute) append(", heute")
        append(
            when (termine.size) {
                0 -> ", frei"
                1 -> ", 1 Termin"
                else -> ", ${termine.size} Termine"
            },
        )
        besondereText(besonderes).takeIf { it.isNotBlank() }?.let { append(", $it") }
    }
    val hintergrund by animateColorAsState(
        if (gewaehlt) schema.secondaryContainer else Color.Transparent,
        Bewegung.weich(),
        label = "Zelle",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .then(if (ferien) Modifier.padding(vertical = 2.dp).background(band, bandForm) else Modifier)
            .padding(horizontal = if (gewaehlt) 0.dp else 1.dp, vertical = if (ferien) 0.dp else 2.dp)
            .clip(MaterialTheme.shapes.small)
            .background(hintergrund)
            // Rand, weil sich der gewählte Tag sonst kaum vom Ferienband abhebt
            .then(if (gewaehlt) Modifier.border(1.5.dp, schema.primary.copy(alpha = 0.6f), MaterialTheme.shapes.small) else Modifier)
            .clearAndSetSemantics {
                contentDescription = beschreibung
                selected = gewaehlt
                role = Role.Button
                onClick(label = if (gewaehlt) "Tag öffnen" else "Auswählen") { onClick(); true }
            }
            .clickable(onClick = onClick)
            .padding(top = if (kompakt) 2.dp else 4.dp),
    ) {
        DatumsKreis(tag.dayOfMonth, istHeute, gedimmt = !imMonat, groesse = kreis, feiertag = besonderes?.feiertag != null)
        Spacer(Modifier.height(if (kompakt) 1.dp else 2.dp))
        // Hochkant und auf großen Bildschirmen liegen die Termine als [WochenTermine] über der ganzen Zeile.
        // Handy quer (wenig Höhe): Punkte in Personenfarbe statt Titeln, damit der ganze Monat ins Bild passt.
        // Die Termine des gewählten Tages stehen daneben in der rechten Spalte.
        if (kompakt) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().height(8.dp).graphicsLayer { alpha = if (imMonat) 1f else 0.45f },
            ) {
                termine.take(4).forEach { t ->
                    val farbe = farbenVon(t, daten.personenVon(t)).first()
                    Box(Modifier.size(7.dp).clip(CircleShape).background(farbe))
                }
                if (termine.size > 4) Icon(Symbole.PlusRund, null, Modifier.size(8.dp), tint = schema.onSurfaceVariant)
            }
        }
    }
}

/** Abstand von der Oberkante einer Woche bis zum ersten Termin (Rand und Datumskreis). */
private val MONAT_KOPF = 38.dp

/** Lücke zwischen zwei Terminen im Monatsraster. */
private val REIHEN_LUFT = 2.dp

/** So viel wächst die Schrift der kleinen Termine höchstens mit, die Kästchen sind schmal. */
private const val MINI_SCHRIFT = 1.15f

/** Etwas kleinere Schrift, wenn ein Titel nur knapp nicht passt („Wochen-einkauf“ statt „Wochenei“), nie unter 9 sp. */
private val MINI_GROESSEN = listOf(1f, 0.9f, 0.82f)

/** Text eines Termins im Monatsraster, die Zeilen, die er braucht (1 bis 3), und seine Schriftgröße (aus [MINI_GROESSEN]). */
private data class MonatsText(val text: String, val zeilen: Int, val groesse: Float = 1f)

/** Höhe eines einzeiligen Termins im Monatsraster (gemessen, jede Schriftart ist anders hoch). */
@Composable
private fun reihenHoehe(): Dp {
    val messer = rememberTextMeasurer(1)
    val stil = miniStil()
    val dichte = LocalDensity.current.let { Density(it.density, minOf(it.fontScale, MINI_SCHRIFT)) }
    return remember(stil, dichte) { with(dichte) { messer.measure("Ag", stil, density = dichte).size.height.toDp() } } + 2.dp
}

@Composable
private fun miniStil(groesse: Float = 1f) = MaterialTheme.typography.labelSmall.copy(
    fontWeight = FontWeight.SemiBold,
    fontSize = 10.sp * groesse,
    lineHeight = 12.sp * groesse,
    letterSpacing = 0.sp,
    hyphens = Hyphens.Auto,
    lineBreak = LineBreak.Simple,
)

private fun mitTorte(t: Termin) = t.istGeburtstag || t.titel.contains("geburtstag", ignoreCase = true)

/** Text eines Termins im Kästchen der Breite [zelle]. */
@Composable
private fun rememberMonatsText(zelle: Dp): (Termin) -> MonatsText {
    val messer = rememberTextMeasurer(0)
    val stil = miniStil()
    val streifen = terminFarben(MaterialTheme.colorScheme.primary).streifen
    val dichte = LocalDensity.current.let { Density(it.density, minOf(it.fontScale, MINI_SCHRIFT)) }
    return remember(zelle, stil, streifen, dichte, messer) {
        val gemerkt = HashMap<Pair<String, Boolean>, MonatsText>()
        val breiten = HashMap<String, Int>()
        val breite = { s: String -> breiten.getOrPut(s) { messer.measure(s, stil, softWrap = false, maxLines = 1, density = dichte).size.width } }
        val text: (Termin) -> MonatsText = { t ->
            // Die Torte sagt schon „Geburtstag“: im engen Kästchen nur der Name
            val name = if (t.geburtstagVon != null) t.titel.substringBefore(" wird ")
            else t.geburtstagName ?: t.titel.replace(Regex("(?i)^(kinder)?geburtstag(\\s+(von|vom|bei))?\\s+"), "").ifBlank { t.titel }
            val torte = mitTorte(t)
            gemerkt.getOrPut(name to torte) {
                // Abzug: Rand 2 x 1,5, Innenabstand 2 x 2, dazu Torte, Streifen oder 1 dp Luft, 1 px fürs Runden
                val platz = with(dichte) { (zelle - 7.dp - if (torte) 13.dp else if (streifen) 3.dp else 1.dp).toPx() } - 1f
                val ganz = breite(name)
                val groessen = MINI_GROESSEN.filter { it * 10 * dichte.fontScale >= 9f }
                groessen.take(2).firstOrNull { ganz * it <= if (it < 1f) platz * 0.95f else platz }?.let { return@getOrPut MonatsText(name, 1, it) }
                groessen.forEach { g ->
                    MonatsWoche.trennbar(name) { breite(it) * g <= platz }
                        ?.let { return@getOrPut MonatsText(it, ceil(ganz * g / platz).toInt().coerceIn(2, 3), g) }
                }
                // Ein einzelnes langes Wort ohne gute Trennstelle: lieber eine ruhige Zeile als mitten im Wort umbrechen
                MonatsText(name, if (' ' in name) 2 else 1)
            }
        }
        text
    }
}

/**
 * Die Termine einer Woche im Monatsraster, über den Tagen: mehrtägige als ein durchgehender Balken, einzelne im
 * Kästchen ihres Tages, was nicht passt als „+2“. Antippen geht hindurch auf den Tag darunter, vorgelesen wird der Tag.
 */
@Composable
private fun WochenTermine(
    woche: MonatsWoche,
    daten: Kalenderdaten,
    beschriftung: (Termin) -> MonatsText,
    imMonat: (Int) -> Boolean,
    modifier: Modifier,
) {
    val reihe = reihenHoehe() + REIHEN_LUFT
    BegrenzteSchrift(MINI_SCHRIFT) {
        Layout(
            modifier = modifier.clearAndSetSemantics {},
            content = {
                woche.stuecke.forEach { s ->
                    val hell = (s.spalte until s.spalte + s.breite).any(imMonat)
                    MiniTermin(s, daten, beschriftung(s.termin), Modifier.graphicsLayer { alpha = if (hell) 1f else 0.45f })
                }
                woche.mehr.forEachIndexed { i, n ->
                    Text(
                        if (n > 0) "+$n" else "",
                        style = miniStil().copy(fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (imMonat(i)) 1f else 0.6f),
                        maxLines = 1,
                    )
                }
            },
        ) { teile, platz ->
            val zelle = platz.maxWidth / 7f
            val rand = 1.5.dp.roundToPx()
            val luft = REIHEN_LUFT.roundToPx()
            val fertig = teile.mapIndexed { i, m ->
                val breite = woche.stuecke.getOrNull(i)?.breite ?: 1
                m.measure(Constraints.fixedWidth((zelle * breite).toInt() - 2 * rand))
            }
            layout(platz.maxWidth, platz.maxHeight) {
                var unten = 0
                fertig.forEachIndexed { i, p ->
                    val s = woche.stuecke.getOrNull(i)
                    val spalte = s?.spalte ?: (i - woche.stuecke.size)
                    val y = if (s?.folgt == true) unten + luft else ((s?.reihe ?: (woche.reihen - 1)) * reihe.toPx()).toInt()
                    p.place((zelle * spalte).toInt() + rand, y)
                    unten = y + p.height
                }
            }
        }
    }
}

/** Ein Termin im Monatsraster: kurzer Titel auf Personenfarbe, Geburtstag mit Torte und Name. */
@Composable
private fun MiniTermin(s: MonatsStueck, daten: Kalenderdaten, inhalt: MonatsText, modifier: Modifier) {
    val t = s.termin
    val farbe = farbenVon(t, daten.personenVon(t)).first()
    val geburtstag = mitTorte(t)
    val tf = terminFarben(farbe, kraeftig = t.ganztaegig || geburtstag)
    // Geht der Balken in der Nachbarwoche weiter, ist er dort gerade abgeschnitten
    val links = if (s.offenLinks) 0.dp else 5.dp
    val rechts = if (s.offenRechts) 0.dp else 5.dp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(topStart = links, bottomStart = links, topEnd = rechts, bottomEnd = rechts))
            .background(tf.flaeche)
            .padding(horizontal = 2.dp, vertical = 1.dp),
    ) {
        if (geburtstag) {
            Icon(Symbole.Torte, null, Modifier.size(12.dp), tint = if (tf.streifen) farbe else tf.text)
            Spacer(Modifier.width(1.dp))
        } else if (tf.streifen) {
            Box(Modifier.width(2.dp).height(10.dp).clip(RoundedCornerShape(1.dp)).background(farbe))
            Spacer(Modifier.width(1.dp))
        } else {
            Spacer(Modifier.width(1.dp))
        }
        // Über mehrere Tage ist genug Platz für die normale Größe
        val stil = miniStil(if (s.breite > 1) 1f else inhalt.groesse)
        if (s.zeilen > 1) {
            Text(inhalt.text, style = stil, color = tf.text, maxLines = s.zeilen, overflow = TextOverflow.Ellipsis)
        } else {
            // Zu lang für eine Zeile: läuft weich aus, so sind mehr Buchstaben zu lesen als mit „…“
            var ende by remember(inhalt) { mutableFloatStateOf(0f) }
            BasicText(
                inhalt.text.replace("\u00AD", ""),
                style = if (ende > 0f) stil.copy(brush = Brush.horizontalGradient(0.7f to tf.text, 1f to tf.text.copy(alpha = 0.05f), endX = ende)) else stil.copy(color = tf.text),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                onTextLayout = { ende = if (it.hasVisualOverflow) it.size.width.toFloat() else 0f },
            )
        }
    }
}

// ---------- Liste ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListenSeite(
    heute: LocalDate,
    jetzt: LocalTime,
    daten: Kalenderdaten,
    onTermin: (Termin) -> Unit,
    unten: Dp = PlatzFuerKnopf,
    grund: Color = MaterialTheme.colorScheme.surface,
    /** Erster gezeigter Tag (Standard heute). */
    ab: LocalDate = heute,
) {
    // Kommende Termine. Mehrtägige nur am ersten Tag (oder heute, wenn sie schon laufen).
    // Dazu Feiertage und der Beginn von Ferien (laufende Ferien heute).
    val tage = remember(heute, daten, ab) {
        (0L..180L).mapNotNull { i ->
            val tag = ab.plusDays(i)
            val zeigen = daten.am(tag).filter { it.beginn == tag || tag == ab }
            val feiertag = daten.besondere.feiertagAm(tag)
            val ferien = daten.besondere.ferienAm(tag)?.takeIf { it.von == tag || tag == ab }
            if (zeigen.isEmpty() && feiertag == null && ferien == null) null
            else ListenTag(tag, zeigen, Besonderes(feiertag, ferien?.name).takeIf { it.schulfrei }, ferien?.bis)
        }
    }
    if (tage.isEmpty()) {
        FreierTag("Noch keine Termine")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = unten),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        var letzterMonat: YearMonth? = null
        var letzteWoche: LocalDate? = null
        var nr = 0
        tage.forEach { (tag, termine, besonderes, ferienBis) ->
            // Am ersten Tag jeder Woche steht rechts die Kalenderwoche
            val wochenStart = Zeitraum.montag(tag)
            val kwHier = if (wochenStart != letzteWoche) Zeitraum.kwText(tag) else null
            letzteWoche = wochenStart
            val monat = YearMonth.from(tag)
            if (monat != letzterMonat) {
                letzterMonat = monat
                item(key = "m$monat") {
                    Text(
                        monatJahr.format(monat),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp, start = 4.dp).semantics { heading() },
                    )
                }
            }
            stickyHeader(key = "t${tag.toEpochDay()}") {
                Surface(color = grund, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clearAndSetSemantics {
                                heading()
                                contentDescription = listOf(tagName(tag, heute), besondereText(besonderes), kwHier.orEmpty()).filter { it.isNotBlank() }.joinToString(", ")
                            },
                    ) {
                        // Passt „Weihnachtsferien“ nicht mehr neben den Tag, rutscht es in eine eigene Zeile statt abgeschnitten zu werden
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                        DatumsKreis(tag.dayOfMonth, istHeute = tag == heute, groesse = 36, feiertag = besonderes?.feiertag != null)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            tagName(tag, heute).substringBefore(','),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (tag == heute) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        }
                        if (besonderes != null) BesondereSchilder(besonderes, ferienBis = ferienBis)
                        }
                        if (kwHier != null) {
                            Spacer(Modifier.width(10.dp))
                            Text(
                                kwHier,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
            val erster = nr
            nr += termine.size
            itemsIndexed(termine, key = { _, t -> "l${tag.toEpochDay()}-${t.id}" }) { i, t ->
                TerminKarte(
                    t, tag, daten,
                    vorbei = istVorbei(t, tag, heute, jetzt),
                    onClick = { onTermin(t) },
                    modifier = Modifier.erscheinen(erster + i),
                )
            }
        }
    }
}

private data class ListenTag(val tag: LocalDate, val termine: List<Termin>, val besonderes: Besonderes?, val ferienBis: LocalDate?)

/** Feiertag und Ferien als Text für den Bildschirmleser. */
private fun besondereText(b: Besonderes?): String =
    listOfNotNull(b?.feiertag?.let { "Feiertag $it" }, b?.ferien?.let { "Schulferien: $it" }).joinToString(", ")
