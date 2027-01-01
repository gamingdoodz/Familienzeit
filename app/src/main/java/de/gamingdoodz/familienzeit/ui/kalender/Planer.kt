package de.gamingdoodz.familienzeit.ui.kalender

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onLongClick
import de.gamingdoodz.familienzeit.ui.listen.oeffnen
import de.gamingdoodz.familienzeit.ui.listen.langeAuf
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.zIndex
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.terminFarben
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private val DATUM_SPALTE = 52.dp
private val MIN_SPALTE = 72.dp

/** Eine Spalte im Planer: eine Person oder „Alle“ für Termine ohne Person. */
private data class PlanerSpalte(val person: Person?) {
    val name: String get() = person?.name ?: "Alle"
    fun zeigt(t: Termin): Boolean = if (person == null) t.personen.isEmpty() else person.id in t.personen
}

/** Planer: so viele Wochen vor heute stehen schon in der Liste, danach geht es noch so weit weiter. */
const val PLANER_WOCHEN_ZURUECK = 12
const val PLANER_WOCHEN = PLANER_WOCHEN_ZURUECK + 104

/** Einträge je Woche in der Liste: Trenner + 7 Tage. */
const val PLANER_JE_WOCHE = 8

/** Index des Trenners der Woche mit [versatz] (0 = diese Woche). */
fun planerIndex(versatz: Int): Int = (PLANER_WOCHEN_ZURUECK + versatz) * PLANER_JE_WOCHE

/** Wochenversatz (0 = diese Woche) zum obersten sichtbaren Eintrag. */
fun planerVersatz(index: Int): Int = index / PLANER_JE_WOCHE - PLANER_WOCHEN_ZURUECK

private val nurTag = DateTimeFormatter.ofPattern("d.", Zeitraum.DEUTSCH)
private val tagMonatKurz = DateTimeFormatter.ofPattern("d. MMM", Zeitraum.DEUTSCH)

/**
 * Familienplaner wie an der Kühlschranktür: Zeilen sind die Tage, Spalten die Personen.
 * Läuft fortlaufend nach unten weiter, jede Woche mit einem Trenner. Die Personen stehen fest oben.
 * Ein Termin mehrerer Personen ist ein breiter Balken, wo ihre Spalten nebeneinander liegen, sonst steht er in jeder Spalte. Bei vielen Personen lässt sich seitlich schieben.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlanerSeite(
    liste: LazyListState,
    heute: LocalDate,
    jetzt: LocalTime,
    daten: Kalenderdaten,
    onTag: (LocalDate) -> Unit,
    onTermin: (Termin) -> Unit,
) {
    val erster = remember(heute) { Zeitraum.montag(heute).minusWeeks(PLANER_WOCHEN_ZURUECK.toLong()) }
    // „Alle“ (Termine ohne Person) am Ende, sobald es irgendwo solche Termine gibt: so sind die Spalten
    // in jeder Woche gleich, und Familien ohne solche Termine sparen sich die Spalte.
    val spalten = remember(daten) {
        val alle = daten.personen.isEmpty() || daten.termine.any { it.personen.isEmpty() }
        daten.personen.map { PlanerSpalte(it) } + if (alle) listOf(PlanerSpalte(null)) else emptyList()
    }
    val seitlich = rememberScrollState()
    val form = MaterialTheme.shapes.large

    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        val platz = maxWidth - DATUM_SPALTE
        val breite = max(MIN_SPALTE, platz / spalten.size)
        Column(
            Modifier
                .padding(top = 6.dp)
                .weicherSchatten(form, 4.dp)
                .clip(form)
                .background(kartenFarbe())
                .fillMaxSize(),
        ) {
            PlanerKopf(spalten, breite, seitlich)
            LazyColumn(
                state = liste,
                contentPadding = PaddingValues(bottom = PlatzFuerKnopf),
                modifier = Modifier.fillMaxSize(),
            ) {
                for (w in 0 until PLANER_WOCHEN) {
                    val montag = erster.plusWeeks(w.toLong())
                    stickyHeader(key = "w${montag.toEpochDay()}") { WochenTrenner(montag, heute) }
                    for (d in 0L..6L) {
                        val tag = montag.plusDays(d)
                        item(key = tag.toEpochDay()) {
                            val termine = remember(tag, daten) { daten.am(tag) }
                            PlanerZeile(
                                tag = tag,
                                heute = heute,
                                jetzt = jetzt,
                                daten = daten,
                                termine = termine,
                                spalten = spalten,
                                breite = breite,
                                seitlich = seitlich,
                                onTag = onTag,
                                onTermin = onTermin,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Band zwischen den Wochen, bleibt beim Scrollen oben stehen: „KW 52 · Diese Woche · 21.–27. Dez.“. */
@Composable
private fun WochenTrenner(montag: LocalDate, heute: LocalDate) {
    val schema = MaterialTheme.colorScheme
    val sonntag = montag.plusDays(6)
    // Kurz („14.–20. Dez.“ / „28.12.–3.1.“), damit neben der KW nichts abgeschnitten wird
    val spanne = if (montag.month == sonntag.month) nurTag.format(montag) + "–" + tagMonatKurz.format(sonntag)
    else "${montag.dayOfMonth}.${montag.monthValue}.–${sonntag.dayOfMonth}.${sonntag.monthValue}."
    val wann = Zeitraum.wocheName(montag, heute)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(schema.primaryContainer.copy(alpha = 0.45f).compositeOver(kartenFarbe()))
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        Text(wann, style = MaterialTheme.typography.labelLarge, color = schema.primary)
        // Bei sehr großer Schrift reicht der Platz nur für die KW, die Tage stehen ja links
        if (LocalDensity.current.fontScale <= 1.35f) KnopfText(
            "  ·  $spanne",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = schema.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlanerKopf(spalten: List<PlanerSpalte>, breite: Dp, seitlich: ScrollState) {
    val schema = MaterialTheme.colorScheme
    Row(
        Modifier
            .zIndex(1f)
            .shadow(3.dp, RectangleShape, clip = false)
            .fillMaxWidth()
            .background(schema.primaryContainer.copy(alpha = 0.18f).compositeOver(kartenFarbe()))
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(DATUM_SPALTE))
        Row(Modifier.horizontalScroll(seitlich)) {
            spalten.forEach { s ->
                Column(
                    Modifier.width(breite).semantics(mergeDescendants = true) { heading() },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (s.person != null) {
                        PersonBild(s.person, groesse = 38.dp, rand = kartenFarbe())
                    } else {
                        Box(
                            Modifier.size(40.dp).background(schema.surfaceContainerHigh, androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Symbole.Familie, null, Modifier.size(22.dp), tint = schema.onSurfaceVariant) }
                    }
                    Spacer(Modifier.height(4.dp))
                    BegrenzteSchrift {
                        Text(
                            s.name,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (s.person != null) farbeVon(s.person) else schema.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanerZeile(
    tag: LocalDate,
    heute: LocalDate,
    jetzt: LocalTime,
    daten: Kalenderdaten,
    termine: List<Termin>,
    spalten: List<PlanerSpalte>,
    breite: Dp,
    seitlich: ScrollState,
    onTag: (LocalDate) -> Unit,
    onTermin: (Termin) -> Unit,
    modifier: Modifier = Modifier,
) {
    val schema = MaterialTheme.colorScheme
    val istHeute = tag == heute
    val vorbei = tag.isBefore(heute)
    val wochenende = tag.dayOfWeek == DayOfWeek.SATURDAY || tag.dayOfWeek == DayOfWeek.SUNDAY
    val besonderes = remember(tag, daten) { daten.besondereAm(tag) }
    val feiertag = besonderes?.feiertag != null
    val linie = schema.outlineVariant.copy(alpha = 0.55f)
    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(linie))
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .heightIn(min = 64.dp)
                .background(
                    when {
                        istHeute -> schema.primaryContainer.copy(alpha = 0.30f)
                        wochenende -> schema.tertiaryContainer.copy(alpha = 0.14f)
                        else -> Color.Transparent
                    },
                ),
        ) {
            // Datum: Tippen öffnet den Tag
            val beschreibung = buildString {
                append(tagName(tag, heute))
                besonderes?.feiertag?.let { append(", Feiertag $it") }
                besonderes?.ferien?.let { append(", Schulferien: $it") }
                append(if (termine.isEmpty()) ", frei" else ", ${termine.size} Termine")
            }
            Column(
                Modifier
                    .width(DATUM_SPALTE)
                    .fillMaxHeight()
                    .clearAndSetSemantics {
                        contentDescription = beschreibung
                        role = Role.Button
                        onClick(label = "Tag öffnen") { onTag(tag); true }
                    }
                    .clickable { onTag(tag) }
                    .then(if (besonderes?.ferien != null) Modifier.background(ferienFarbe().copy(alpha = 0.6f)) else Modifier)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BegrenzteSchrift {
                    Text(
                        tag.dayOfWeek.getDisplayName(TextStyle.SHORT, Zeitraum.DEUTSCH).removeSuffix(".").uppercase(Zeitraum.DEUTSCH),
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            istHeute -> schema.primary
                            feiertag -> schema.tertiary
                            else -> schema.onSurfaceVariant
                        },
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .background(if (istHeute) schema.primary else Color.Transparent, androidx.compose.foundation.shape.CircleShape),
                    ) {
                        Text(
                            tag.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = when {
                                istHeute -> schema.onPrimary
                                feiertag -> schema.tertiary
                                vorbei -> schema.onSurfaceVariant.copy(alpha = 0.75f)
                                else -> schema.onSurface
                            },
                        )
                    }
                }
            }
            val stuecke = remember(termine, spalten) { termine.flatMap { t -> nachbarn(spalten.map { it.zeigt(t) }).map { t to it } } }
            Row(Modifier.fillMaxHeight().horizontalScroll(seitlich)) {
                Layout(
                    modifier = Modifier.fillMaxHeight().drawBehind {
                        repeat(spalten.size) { i -> drawRect(linie, Offset(i * breite.toPx(), 0f), Size(1.dp.toPx(), size.height)) }
                    },
                    content = {
                        stuecke.forEach { (t, teil) ->
                            PlanerEintrag(
                                t, tag, daten, spalten.subList(teil.first, teil.last + 1).mapNotNull { it.person },
                                vorbei = istVorbei(t, tag, heute, jetzt), onClick = { onTermin(t) },
                            )
                        }
                    },
                ) { messbar, grenzen ->
                    val spalte = breite.toPx()
                    val rand = 3.dp.roundToPx()
                    val strich = 1.dp.roundToPx()
                    val luecke = 4.dp.roundToPx()
                    // Jeder Balken rutscht so weit nach oben, wie es alle seine Spalten zulassen
                    val voll = IntArray(spalten.size) { rand }
                    val orte = messbar.mapIndexed { i, m ->
                        val teil = stuecke[i].second
                        val b = (spalte * teil.count() - 2 * rand - strich).toInt().coerceAtLeast(0)
                        val p = m.measure(Constraints(minWidth = b, maxWidth = b))
                        val y = teil.maxOf { voll[it] }
                        teil.forEach { voll[it] = y + p.height + luecke }
                        Triple(p, (spalte * teil.first).toInt() + strich + rand, y)
                    }
                    val hoehe = if (orte.isEmpty()) 0 else voll.max() - luecke + rand
                    layout((spalte * spalten.size).toInt(), hoehe.coerceIn(grenzen.minHeight, grenzen.maxHeight)) { orte.forEach { (p, x, y) -> p.place(x, y) } }
                }
            }
        }
    }
}

/** Zusammenhängende Stücke aus [dabei]: [ja, ja, nein, ja] gibt 0..1 und 3..3. */
internal fun nachbarn(dabei: List<Boolean>): List<IntRange> = buildList {
    var anfang = -1
    dabei.forEachIndexed { i, an ->
        if (an && anfang < 0) anfang = i
        if (!an && anfang >= 0) { add(anfang until i); anfang = -1 }
    }
    if (anfang >= 0) add(anfang..dabei.lastIndex)
}

/** Kleiner Termin im Planer: Uhrzeit und Titel auf zarter Personenfarbe. [leute]: über deren Spalten er liegt, ihre Farben stehen am Rand. */
@Composable
private fun PlanerEintrag(termin: Termin, tag: LocalDate, daten: Kalenderdaten, leute: List<Person>, vorbei: Boolean, onClick: () -> Unit) {
    val personen = daten.personenVon(termin)
    val lange = langeAuf(termin, onClick)
    val farben = if (leute.isNotEmpty()) leute.map { farbeVon(it) } else farbenVon(termin, personen).take(1)
    val farbe = farben.first()
    val schema = MaterialTheme.colorScheme
    val beschreibung = terminBeschreibung(termin, tag, personen, vorbei)
    val tf = terminFarben(farbe, kraeftig = termin.ganztaegig, vorbei = vorbei)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clearAndSetSemantics {
                contentDescription = beschreibung
                role = Role.Button
                onClick(label = "Details öffnen") { onClick(); true }
                lange?.let { l -> onLongClick(label = "Bearbeiten") { l(); true } }
            }
            .oeffnen(lange, onClick = onClick)
            .background(tf.flaeche)
            .graphicsLayer { alpha = if (vorbei) VORBEI_ALPHA else 1f }
            .height(IntrinsicSize.Min),
    ) {
        // Gemeinsamer Termin: ein Streifen je Person, auch in Designs, die sonst keinen haben
        if (tf.streifen || farben.size > 1) Column(Modifier.width(4.dp).fillMaxHeight()) {
            farben.forEach { Box(Modifier.weight(1f).fillMaxWidth().background(it)) }
        } else Spacer(Modifier.width(2.dp))
        Column(Modifier.padding(start = 5.dp, end = 3.dp, top = 5.dp, bottom = 5.dp)) {
            BegrenzteSchrift {
                // Ganztägiges braucht keine Zeile „Ganztags“: die kräftigere Farbe zeigt es schon
                if (termin.istGeburtstag) {
                    Icon(Symbole.Torte, contentDescription = null, tint = if (tf.streifen) farbe else tf.text, modifier = Modifier.size(14.dp))
                }
                val oben = when {
                    termin.istGeburtstag || termin.ganztaegig -> null
                    else -> uhrzeit.format(termin.von)
                }
                if (oben != null) Text(
                    oben,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 0.sp),
                    color = tf.leise,
                    maxLines = 1,
                )
                Text(
                    termin.titel,
                    color = tf.text,
                    // Schmale Spalten: lieber richtig trennen („Eltern-abend“) als mitten im Wort umbrechen
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        hyphens = Hyphens.Auto,
                        lineBreak = LineBreak.Paragraph,
                        localeList = LocaleList("de-DE"),
                    ),
                    maxLines = if (oben == null) 3 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
