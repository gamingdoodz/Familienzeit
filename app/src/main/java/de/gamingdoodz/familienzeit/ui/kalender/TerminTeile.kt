package de.gamingdoodz.familienzeit.ui.kalender

import androidx.compose.ui.semantics.onLongClick
import de.gamingdoodz.familienzeit.ui.listen.oeffnen
import de.gamingdoodz.familienzeit.ui.listen.langeAuf
import de.gamingdoodz.familienzeit.ui.theme.frischGespeichert
import androidx.compose.ui.text.style.Hyphens
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.daten.Tonne
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.personen.fotoVon
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.LocalDesign
import de.gamingdoodz.familienzeit.ui.theme.TerminStil
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import de.gamingdoodz.familienzeit.ui.theme.terminFarben
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

val uhrzeit: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm", Zeitraum.DEUTSCH)

/** Personenfarbe passend zu Hell oder Dunkel. */
@Composable
@ReadOnlyComposable
fun farbeVon(person: Person?): Color {
    val dunkel = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    // Ohne Person (z. B. Müllabfuhr): Familienfarbe des Designs statt Grau, damit auch das farbig wirkt
    if (person == null) return LocalDesign.current.familie(dunkel)
    val farbe = PersonFarben[person.farbe.mod(PersonFarben.size)]
    return if (dunkel) farbe.dunkel else farbe.hell
}

@Composable
@ReadOnlyComposable
fun farbenVon(personen: List<Person>): List<Color> =
    if (personen.isEmpty()) listOf(farbeVon(null)) else personen.map { farbeVon(it) }

/** Farben eines Termins: Müllabfuhr in der Farbe der Tonne, sonst die der Personen. */
@Composable
@ReadOnlyComposable
fun farbenVon(termin: Termin, personen: List<Person>): List<Color> =
    Muell.tonneVon(termin)?.let { listOf(tonnenFarbeRoh(it)) } ?: farbenVon(personen)

@Composable
@ReadOnlyComposable
fun tonnenFarbeRoh(t: Tonne): Color =
    Color(if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) t.farbeDunkel else t.farbeHell)

/** Leicht versetztes Einblenden, damit Listen sanft aufgebaut werden. */
@Composable
fun Modifier.erscheinen(index: Int): Modifier {
    val sichtbar = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (index < 8) delay(index * 35L)
        launch { sichtbar.animateTo(1f, Bewegung.weich(Bewegung.DAUER + 100)) }
    }
    return graphicsLayer {
        alpha = sichtbar.value
        translationY = (1f - sichtbar.value) * 24.dp.toPx()
    }
}

/**
 * Rundes Personenbild: Foto mit Ring in der Personenfarbe, sonst Symbol oder Buchstabe auf zarter Personenfarbe.
 * Der helle Rand trennt überlappende Bilder voneinander. Für den Bildschirmleser nur Zierde (der Name steht daneben).
 */
@Composable
fun PersonBild(person: Person, groesse: Dp = 32.dp, modifier: Modifier = Modifier, rand: Color = MaterialTheme.colorScheme.surface) {
    val farbe = farbeVon(person)
    val foto = fotoVon(person)
    val ring = if (groesse >= 64.dp) 3.dp else 1.5.dp
    // Zeichen passen immer in den Kreis, auch bei großer Systemschrift.
    val dichte = LocalDensity.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clearAndSetSemantics {}
            .size(groesse)
            .border(2.dp, rand, CircleShape)
            .padding(2.dp)
            .clip(CircleShape)
            .background(farbe.copy(alpha = 0.22f).compositeOver(rand)),
    ) {
        if (foto != null) {
            Image(
                foto,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        } else if (person.istBuchstabe) {
            Text(
                person.zeichen,
                color = farbe,
                fontWeight = FontWeight.Bold,
                fontSize = with(dichte) { (groesse * 0.42f).toSp() },
                // Zeilenhöhe wie die Schrift, sonst ragt die Zeile bei großer Systemschrift aus dem Kreis
                lineHeight = with(dichte) { (groesse * 0.42f).toSp() },
                maxLines = 1,
            )
        } else {
            Bildsymbol(person.zeichen, groesse = groesse * 0.56f, farbe = farbe)
        }
        Box(Modifier.matchParentSize().border(ring, farbe, CircleShape))
    }
}

/** Personenbilder leicht überlappend, wie Karten auf dem Tisch. */
@Composable
fun PersonenStapel(personen: List<Person>, groesse: Dp = 32.dp, max: Int = 3, rand: Color = MaterialTheme.colorScheme.surface) {
    val zeigen = personen.take(max)
    val rest = personen.size - zeigen.size
    Row(horizontalArrangement = Arrangement.spacedBy(-(groesse / 3)), modifier = Modifier.clearAndSetSemantics {}) {
        zeigen.forEach { PersonBild(it, groesse, rand = rand) }
        if (rest > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(groesse)
                    .border(2.dp, rand, CircleShape)
                    .padding(2.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
            ) {
                // Feste Größe passend zum Kreis (die Zahl wird nicht vorgelesen, der Termin nennt alle Personen)
                val dichte = LocalDensity.current
                val schrift = with(dichte) { (groesse * 0.36f).toSp() }
                Text("+$rest", style = MaterialTheme.typography.labelSmall.copy(fontSize = schrift, lineHeight = schrift), maxLines = 1)
            }
        }
    }
}

/** Senkrechter Streifen, bei mehreren Personen in deren Farben geteilt. */
@Composable
fun FarbStreifen(farben: List<Color>, modifier: Modifier = Modifier, breite: Dp = 6.dp) {
    val pinsel = if (farben.size == 1) {
        Brush.verticalGradient(listOf(farben[0], farben[0]))
    } else {
        // Harte Übergänge: jede Person bekommt ein gleich großes Stück.
        val stops = farben.flatMapIndexed { i, f ->
            listOf(i.toFloat() / farben.size to f, (i + 1).toFloat() / farben.size to f)
        }
        Brush.verticalGradient(colorStops = stops.toTypedArray())
    }
    Box(
        modifier
            .width(breite)
            .clip(RoundedCornerShape(breite / 2))
            .background(pinsel),
    )
}

fun zeitText(termin: Termin, tag: LocalDate): String = when {
    termin.istGeburtstag -> "Geburtstag"
    termin.mehrtaegig -> {
        val nr = ChronoUnit.DAYS.between(termin.beginn, tag) + 1
        val alle = ChronoUnit.DAYS.between(termin.beginn, termin.ende) + 1
        "Tag $nr von $alle"
    }
    termin.ganztaegig -> "Ganztägig"
    termin.bis != null -> "${uhrzeit.format(termin.von)} – ${uhrzeit.format(termin.bis)}"
    else -> uhrzeit.format(termin.von)
}

/** Ganzer Satz für den Bildschirmleser, zum Beispiel "Turnen, 15:00 bis 16:00 Uhr, Ort Turnhalle, mit Lena". */
fun terminBeschreibung(termin: Termin, tag: LocalDate, personen: List<Person>, vorbei: Boolean): String = buildList {
    add(termin.titel)
    add(
        when {
            termin.mehrtaegig || termin.ganztaegig -> zeitText(termin, tag)
            termin.bis != null -> "${uhrzeit.format(termin.von)} bis ${uhrzeit.format(termin.bis)} Uhr"
            else -> "${uhrzeit.format(termin.von)} Uhr"
        },
    )
    termin.ort?.let { add("Ort $it") }
    if (personen.isNotEmpty()) add("mit " + personenText(personen.map { it.name }))
    if (termin.privat) add("privat, nicht alle sehen ihn")
    if (vorbei) add("vorbei")
}.joinToString(", ")

private fun personenText(namen: List<String>): String =
    if (namen.size <= 1) namen.joinToString() else namen.dropLast(1).joinToString(", ") + " und " + namen.last()

/** Vergangenes wird blasser, bleibt aber gut lesbar (Kontrast). */
const val VORBEI_ALPHA = 0.85f

/** Ist der Termin an diesem Tag schon vorbei? */
fun istVorbei(termin: Termin, tag: LocalDate, heute: LocalDate, jetzt: LocalTime): Boolean = when {
    tag.isBefore(heute) -> true
    tag.isAfter(heute) -> false
    termin.ganztaegig -> false
    // über Nacht (z. B. 22–6 Uhr): am ersten Tag noch nicht vorbei
    termin.ende.isAfter(tag) -> false
    else -> (termin.bis ?: termin.von ?: return false).isBefore(jetzt)
}

/** Große Terminkarte für Tag, Monat und Liste. */
@Composable
fun TerminKarte(
    termin: Termin,
    tag: LocalDate,
    daten: Kalenderdaten,
    vorbei: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Enge Spalte (Monat auf dem Handy quer): weniger Personenbilder, damit Uhrzeit und Titel Platz haben. */
    schmal: Boolean = false,
) {
    val personen = daten.personenVon(termin)
    val farben = farbenVon(termin, personen)
    val tonne = Muell.tonneVon(termin)
    val schema = MaterialTheme.colorScheme
    val beschreibung = terminBeschreibung(termin, tag, personen, vorbei)
    val form = MaterialTheme.shapes.large
    val tf = terminFarben(farben.first(), kraeftig = termin.ganztaegig, vorbei = vorbei)
    Surface(
        shape = form,
        color = tf.flaeche,
        contentColor = tf.text,
        modifier = modifier
            .frischGespeichert(termin.id)
            .weicherSchatten(form, 3.dp)
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = beschreibung }
            .graphicsLayer { alpha = if (vorbei) VORBEI_ALPHA else 1f }
            .clip(form)
            .oeffnen(langeAuf(termin, onClick), "Details öffnen", onClick),
    ) {
        Row(
            Modifier
                .clearAndSetSemantics {}
                .height(IntrinsicSize.Min)
                .heightIn(min = 72.dp)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (tf.streifen || (farben.size > 1 && LocalDesign.current.stil != TerminStil.VOLL)) {
                FarbStreifen(farben, Modifier.fillMaxHeight())
                Spacer(Modifier.width(14.dp))
            } else {
                Spacer(Modifier.width(6.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    zeitText(termin, tag),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = tf.leise,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (tonne != null) {
                        Bildsymbol(tonne.symbol, groesse = 22.dp, farbe = tf.text)
                        Spacer(Modifier.width(6.dp))
                    }
                    if (termin.privat) {
                        Icon(Symbole.Schloss, contentDescription = null, tint = tf.leise, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        termin.titel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, hyphens = Hyphens.Auto),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                termin.ort?.let { ort ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Symbole.Ort, null, Modifier.size(16.dp), tint = tf.leise)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            ort,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tf.leise,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (personen.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                if (schmal) PersonenStapel(personen, groesse = 30.dp, max = if (personen.size > 2) 1 else 2, rand = tf.bildRand)
                else PersonenStapel(personen, groesse = 36.dp, rand = tf.bildRand)
            }
        }
    }
}

/**
 * Einzeilige Terminzeile für die Wochenansicht: eine weiche Pille in der Farbe der Person,
 * so sieht man auf einen Blick, wem was gehört.
 */
@Composable
fun TerminZeile(termin: Termin, tag: LocalDate, daten: Kalenderdaten, vorbei: Boolean, zeilen: Int = 1, onClick: () -> Unit) {
    val personen = daten.personenVon(termin)
    val lange = langeAuf(termin, onClick)
    val farben = farbenVon(termin, personen)
    val tonne = Muell.tonneVon(termin)
    val schema = MaterialTheme.colorScheme
    val beschreibung = terminBeschreibung(termin, tag, personen, vorbei)
    val form = MaterialTheme.shapes.medium
    val tf = terminFarben(farben.first(), kraeftig = termin.ganztaegig, vorbei = vorbei)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .frischGespeichert(termin.id)
            // Mindestens 48 dp hoch, damit man auch mit dickem Finger sicher trifft.
            .heightIn(min = 48.dp)
            .graphicsLayer { alpha = if (vorbei) VORBEI_ALPHA else 1f }
            .clip(form)
            .clearAndSetSemantics {
                contentDescription = beschreibung
                role = Role.Button
                onClick(label = "Details öffnen") { onClick(); true }
                lange?.let { l -> onLongClick(label = "Bearbeiten") { l(); true } }
            }
            .oeffnen(lange, onClick = onClick)
            .background(tf.flaeche)
            .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
    ) {
        if (tf.streifen || (farben.size > 1 && LocalDesign.current.stil != TerminStil.VOLL)) {
            FarbStreifen(farben, Modifier.height(26.dp), breite = 4.dp)
            Spacer(Modifier.width(10.dp))
        } else {
            Spacer(Modifier.width(6.dp))
        }
        if (!termin.ganztaegig) {
            Text(
                uhrzeit.format(termin.von),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = tf.text,
                // Breite wächst mit der Schrift, so stehen die Titel unter „8:00“ und „14:00“ gleich
                modifier = Modifier.widthIn(min = with(LocalDensity.current) { 52.sp.toDp() }).padding(end = 8.dp),
            )
        }
        if (tonne != null) {
            Bildsymbol(tonne.symbol, groesse = 20.dp, farbe = tf.text)
            Spacer(Modifier.width(6.dp))
        }
        if (termin.privat) {
            Icon(Symbole.Schloss, contentDescription = null, tint = tf.leise, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            termin.titel,
            color = tf.text,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, hyphens = if (zeilen > 1) Hyphens.Auto else Hyphens.None),
            maxLines = zeilen,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (personen.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            PersonenStapel(personen, groesse = 26.dp, max = 2, rand = tf.bildRand)
        }
    }
}

/** Linie "Jetzt" in der Tagesansicht. */
@Composable
fun JetztLinie(jetzt: LocalTime) {
    val farbe = MaterialTheme.colorScheme.tertiary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clearAndSetSemantics { contentDescription = "Jetzt, ${uhrzeit.format(jetzt)} Uhr" },
    ) {
        Text(
            "Jetzt ${uhrzeit.format(jetzt)}",
            style = MaterialTheme.typography.labelMedium,
            color = farbe,
        )
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(10.dp).background(farbe, CircleShape))
        Box(Modifier.weight(1f).height(2.dp).offset(x = (-1).dp).background(farbe))
    }
}
