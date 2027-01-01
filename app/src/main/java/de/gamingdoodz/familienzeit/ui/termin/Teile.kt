package de.gamingdoodz.familienzeit.ui.termin

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.clickable
import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.DatePickerDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Countdown
import de.gamingdoodz.familienzeit.daten.Entwurf
import androidx.compose.foundation.selection.toggleable
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Ueberschneidung
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.ui.kalender.PersonBild
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.kalender.farbeVon
import de.gamingdoodz.familienzeit.ui.kalender.uhrzeit
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val datumKurz = DateTimeFormatter.ofPattern("EE, d. MMM", Zeitraum.DEUTSCH)
private val datumMitJahr = DateTimeFormatter.ofPattern("EE, d. MMM yyyy", Zeitraum.DEUTSCH)

private fun datum(tag: LocalDate): String =
    if (tag.year == LocalDate.now().year) datumKurz.format(tag) else datumMitJahr.format(tag)

/** Ein Abschnitt als weiche Karte mit Symbol und Überschrift. */
@Composable
fun Abschnitt(symbol: ImageVector, titel: String, inhalt: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = kartenFarbe(),
        modifier = Modifier.weicherSchatten(MaterialTheme.shapes.large, 3.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(symbol, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(titel, style = MaterialTheme.typography.titleMedium)
            }
            inhalt()
        }
    }
}

@Composable
fun HinweisKarte(symbol: ImageVector, text: String) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(symbol, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// ---------------- Personen ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonenWahl(personen: List<Person>, gewaehlt: List<String>, onAendern: (List<String>) -> Unit) {
    if (personen.isEmpty()) {
        Text(
            "Noch keine Personen. Lege sie unter Einstellungen → Familie an, dann kannst du hier wählen, wem der Termin gehört.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val haptik = rememberHaptik()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        personen.forEach { p ->
            val an = p.id in gewaehlt
            PersonChip(p, an) { haptik.tippen(); onAendern(if (an) gewaehlt - p.id else gewaehlt + p.id) }
        }
        if (personen.size > 2) {
            val alle = personen.all { it.id in gewaehlt }
            FilterChip(
                selected = alle,
                onClick = { haptik.tippen(); onAendern(if (alle) emptyList() else personen.map { it.id }) },
                label = { KnopfText("Alle", style = MaterialTheme.typography.titleSmall) },
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

/** Person zum Antippen: Bild und Name, gewählt in der Farbe der Person mit Haken. */
@Composable
fun PersonChip(person: Person, an: Boolean, onClick: () -> Unit) {
    val farbe = farbeVon(person)
    val hinter by animateColorAsState(if (an) farbe.copy(alpha = 0.22f) else Color.Transparent, Bewegung.weich(), label = "Hintergrund")
    val rand by animateColorAsState(if (an) farbe else MaterialTheme.colorScheme.outlineVariant, Bewegung.weich(), label = "Rand")
    val groesse by animateFloatAsState(if (an) 1f else 0.97f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "Größe")
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = hinter,
        border = BorderStroke(if (an) 2.dp else 1.dp, rand),
        modifier = Modifier
            .scale(groesse)
            .semantics {
                selected = an
                role = Role.Checkbox
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Box {
                PersonBild(person, groesse = 40.dp)
                androidx.compose.animation.AnimatedVisibility(
                    visible = an,
                    enter = scaleIn(spring(dampingRatio = 0.45f)) + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(18.dp).background(farbe, CircleShape),
                    ) {
                        Icon(Symbole.Haken, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(12.dp))
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(person.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---------------- Wann ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WannTeil(t: Termin, ohneWiederholung: Boolean, geburtstag: Boolean = false, onAendern: (Termin) -> Unit) {
    var dialog by remember { mutableStateOf<Wahl?>(null) }
    var letzteZeit by remember { mutableStateOf(t.von) }

    // Ein Geburtstag ist immer ein ganzer Tag: dann reicht das Datum
    if (!geburtstag) Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().schalterZeile(t.ganztaegig) { an ->
            if (an) letzteZeit = t.von
            onAendern(Entwurf.ganztaegig(t, an, letzteZeit))
        },
    ) {
        Text("Ganztägig", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = t.ganztaegig, onCheckedChange = null)
    }

    ZeitZeile(
        if (geburtstag) "Am" else "Beginn",
        datum(t.beginn),
        t.von?.let { uhrzeit.format(it) },
        onDatum = { dialog = Wahl.BEGINN_TAG },
        onZeit = { dialog = Wahl.BEGINN_ZEIT },
    )
    if (!geburtstag) ZeitZeile(
        "Ende",
        datum(t.ende),
        // Ende um Mitternacht als „24:00“, sonst stünde dort 0:00 am selben Tag (sieht aus wie vor dem Beginn)
        t.bis?.let { if (it == java.time.LocalTime.MIDNIGHT) "24:00" else uhrzeit.format(it) },
        onDatum = { dialog = Wahl.ENDE_TAG },
        onZeit = { dialog = Wahl.ENDE_ZEIT },
    )

    // Schnell eine Länge wählen bzw. sehen, wie lang es ist
    if (t.ganztaegig) {
        val tage = ChronoUnit.DAYS.between(t.beginn, t.ende) + 1
        if (tage > 1) {
            Text("$tage Tage", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    } else {
        val dauer = Entwurf.dauer(t)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(30L to "30 Min.", 60L to "1 Std.", 90L to "1½ Std.", 120L to "2 Std.", 180L to "3 Std.").forEach { (min, name) ->
                FilterChip(
                    selected = dauer.toMinutes() == min,
                    onClick = { onAendern(Entwurf.laenge(t, Duration.ofMinutes(min))) },
                    label = { KnopfText(name) },
                    shape = MaterialTheme.shapes.extraLarge,
                )
            }
        }
    }

    if (!ohneWiederholung) {
        Spacer(Modifier.size(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Symbole.Wiederholen, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Wiederholen", style = MaterialTheme.typography.bodyLarge)
        }
        WiederholungsWahl(t, onAendern)
    }

    when (val d = dialog) {
        Wahl.BEGINN_TAG -> TagDialog(t.beginn, null, { dialog = null }) { onAendern(Entwurf.beginnTag(t, it)) }
        Wahl.ENDE_TAG -> TagDialog(t.ende, t.beginn, { dialog = null }) { onAendern(Entwurf.endeTag(t, it)) }
        Wahl.BEGINN_ZEIT, Wahl.ENDE_ZEIT -> {
            val start = (if (d == Wahl.BEGINN_ZEIT) t.von else t.bis) ?: LocalTime.of(10, 0)
            ZeitDialog(start, if (d == Wahl.BEGINN_ZEIT) "Beginn" else "Ende", { dialog = null }) { z ->
                onAendern(if (d == Wahl.BEGINN_ZEIT) Entwurf.beginnZeit(t, z) else Entwurf.endeZeit(t, z))
            }
        }
        null -> {}
    }
}

/** Wie oft und bis wann sich der Termin wiederholt. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WiederholungsWahl(t: Termin, onAendern: (Termin) -> Unit) {
    var bisWaehlen by remember { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FilterChip(
            selected = t.wiederholung == null,
            onClick = { onAendern(t.copy(wiederholung = null)) },
            label = { KnopfText("Nie") },
            shape = MaterialTheme.shapes.extraLarge,
        )
        Wiederholung.entries.forEach { w ->
            FilterChip(
                selected = t.wiederholung == w,
                onClick = { onAendern(t.copy(wiederholung = w)) },
                label = { KnopfText(w.titel) },
                shape = MaterialTheme.shapes.extraLarge,
            )
        }
    }
    AnimatedVisibility(
        visible = t.wiederholung != null,
        enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
        exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Bis", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Pille(t.wiederholenBis?.let(::datum) ?: "Ohne Ende", onClick = { bisWaehlen = true })
            AnimatedVisibility(visible = t.wiederholenBis != null) {
                TextButton(onClick = { onAendern(t.copy(wiederholenBis = null)) }) { KnopfText("Kein Ende") }
            }
        }
    }
    if (bisWaehlen) {
        TagDialog(t.wiederholenBis ?: t.beginn.plusMonths(3), t.beginn, { bisWaehlen = false }) { onAendern(t.copy(wiederholenBis = it)) }
    }
}

private enum class Wahl { BEGINN_TAG, BEGINN_ZEIT, ENDE_TAG, ENDE_ZEIT }

@Composable
private fun ZeitZeile(name: String, tag: String, zeit: String?, onDatum: () -> Unit, onZeit: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        // Bei langem Datum und großer Schrift wird es eng: lieber etwas kleiner als mitten im Wort getrennt
        KnopfText(name, style = MaterialTheme.typography.bodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Start, modifier = Modifier.weight(1f))
        Pille(tag, onDatum)
        AnimatedVisibility(
            visible = zeit != null,
            enter = fadeIn(Bewegung.weich()) + androidx.compose.animation.expandHorizontally(Bewegung.weich()),
            exit = fadeOut(Bewegung.weich()) + androidx.compose.animation.shrinkHorizontally(Bewegung.weich()),
        ) {
            Row {
                Spacer(Modifier.width(8.dp))
                Pille(zeit ?: "", onZeit, betont = true)
            }
        }
    }
}

/** Runder Knopf mit Datum oder Uhrzeit. */
@Composable
internal fun Pille(text: String, onClick: () -> Unit, betont: Boolean = false) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (betont) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (betont) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        // Uhrzeiten gleich breit, damit Beginn und Ende sauber untereinander stehen
        modifier = Modifier.heightIn(min = 48.dp).then(if (betont) Modifier.widthIn(min = 84.dp) else Modifier),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp)) {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TagDialog(start: LocalDate, fruehestens: LocalDate?, onWeg: () -> Unit, onTag: (LocalDate) -> Unit) {
    val ab = fruehestens?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
    val zustand = rememberDatePickerState(
        initialSelectedDateMillis = start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = ab == null || utcTimeMillis >= ab
        },
    )
    DatePickerDialog(
        onDismissRequest = onWeg,
        confirmButton = {
            TextButton(onClick = {
                zustand.selectedDateMillis?.let { onTag(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onWeg()
            }) { KnopfText("OK") }
        },
        dismissButton = { TextButton(onClick = onWeg) { KnopfText("Abbrechen") } },
    ) {
        DatePicker(zustand, showModeToggle = false)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ZeitDialog(start: LocalTime, titel: String, onWeg: () -> Unit, onZeit: (LocalTime) -> Unit) {
    val zustand = rememberTimePickerState(initialHour = start.hour, initialMinute = start.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onWeg,
        title = { Text(titel) },
        text = { TimePicker(zustand) },
        confirmButton = {
            TextButton(onClick = {
                onZeit(LocalTime.of(zustand.hour, zustand.minute))
                onWeg()
            }) { KnopfText("OK") }
        },
        dismissButton = { TextButton(onClick = onWeg) { KnopfText("Abbrechen") } },
    )
}

// ---------------- Überschneidung ----------------

@Composable
fun UeberschneidungsKarte(liste: List<Ueberschneidung>) {
    val schema = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = schema.tertiaryContainer, contentColor = schema.onTertiaryContainer) {
        Row(Modifier.padding(16.dp).fillMaxWidth()) {
            Icon(Symbole.Warnung, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Zur selben Zeit", style = MaterialTheme.typography.titleSmall)
                liste.take(3).forEach { u ->
                    val zeit = buildString {
                        if (u.tag != LocalDate.now()) append(datumKurz.format(u.tag)).append(", ")
                        append(uhrzeit.format(u.termin.von))
                        u.termin.bis?.let { append("–").append(uhrzeit.format(it)) }
                    }
                    Text("${u.person.name} hat schon „${u.termin.titel}“ ($zeit)", style = MaterialTheme.typography.bodyMedium)
                }
                if (liste.size > 3) {
                    Text("und ${liste.size - 3} weitere", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

// ---------------- Weitere Angaben: je eine Zeile, Antippen klappt auf ----------------

/** Karte für alles, was man nur manchmal braucht. Jede Zeile zeigt, was gerade gilt. */
@Composable
fun MehrKarte(inhalt: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = kartenFarbe(),
        modifier = Modifier.weicherSchatten(MaterialTheme.shapes.large, 3.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 4.dp), content = inhalt)
    }
}

@Composable
fun KlappZeile(symbol: ImageVector, titel: String, wert: String, inhalt: @Composable ColumnScope.() -> Unit) {
    var offen by rememberSaveable(titel) { mutableStateOf(false) }
    val schema = MaterialTheme.colorScheme
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = if (offen) "Zuklappen" else "Aufklappen") { offen = !offen }
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(symbol, contentDescription = null, tint = schema.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(titel, style = MaterialTheme.typography.titleMedium)
            Text(
                if (offen) "" else wert,
                style = MaterialTheme.typography.bodyMedium,
                color = schema.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            )
            val drehung by animateFloatAsState(if (offen) 90f else 0f, Bewegung.weich(), label = "Pfeil")
            Icon(Symbole.Weiter, contentDescription = null, modifier = Modifier.size(20.dp).rotate(drehung))
        }
        AnimatedVisibility(
            visible = offen,
            enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
            exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
        ) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = inhalt,
            )
        }
    }
}

fun wiederholungKurz(t: Termin): String =
    t.wiederholung?.let { w -> w.titel + t.wiederholenBis?.let { " bis ${datum(it)}" }.orEmpty() } ?: "Nie"

fun fahrtKurz(t: Termin, personen: List<Person>): String = listOfNotNull(
    personen.firstOrNull { it.id == t.bringt }?.let { "${it.name} bringt" },
    personen.firstOrNull { it.id == t.holtAb }?.let { "${it.name} holt ab" },
).joinToString(", ")

fun erinnerungKurz(t: Termin): String {
    val namen = if (t.ganztaegig) ganztags else mitUhrzeit
    return t.erinnerungen.sorted().joinToString(", ") { min -> namen.firstOrNull { it.first == min }?.second ?: "$min Min." }.ifEmpty { "Keine" }
}

@Composable
fun BringtHoltTeil(t: Termin, personen: List<Person>, onAendern: (Termin) -> Unit) {
    EinePerson("Bringt", personen, t.bringt) { onAendern(t.copy(bringt = it)) }
    EinePerson("Holt ab", personen, t.holtAb) { onAendern(t.copy(holtAb = it)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EinePerson(name: String, personen: List<Person>, gewaehlt: String?, onWahl: (String?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            personen.forEach { p ->
                val an = p.id == gewaehlt
                PersonChip(p, an) { onWahl(if (an) null else p.id) }
            }
        }
    }
}

// ---------------- Erinnerung ----------------

private val mitUhrzeit = listOf(0 to "Pünktlich", 5 to "5 Min.", 15 to "15 Min.", 30 to "30 Min.", 60 to "1 Std.", 1440 to "1 Tag")
private val ganztags = listOf(0 to "Am Tag, 9 Uhr", 1440 to "Am Vortag, 9 Uhr", 10080 to "1 Woche vorher")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ErinnerungsWahl(t: Termin, onAendern: (List<Int>) -> Unit) {
    val auswahl = if (t.ganztaegig) ganztags else mitUhrzeit
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FilterChip(
            selected = t.erinnerungen.isEmpty(),
            onClick = { onAendern(emptyList()) },
            label = { KnopfText("Keine") },
            shape = MaterialTheme.shapes.extraLarge,
        )
        auswahl.forEach { (min, name) ->
            val an = min in t.erinnerungen
            FilterChip(
                selected = an,
                onClick = { onAendern(if (an) t.erinnerungen - min else t.erinnerungen + min) },
                label = { KnopfText(name) },
                leadingIcon = if (an) {
                    { Icon(Symbole.Haken, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
                shape = MaterialTheme.shapes.extraLarge,
            )
        }
    }
}

// ---------------- Countdown ----------------

private val vorfreudeWoerter = listOf(
    "urlaub", "ferien", "geburtstag", "reise", "party", "feier", "fest", "weihnacht", "ausflug", "zoo", "zirkus",
    "kino", "konzert", "hochzeit", "freizeitpark", "camping", "zelten", "oma", "opa", "besuch", "einschulung", "silvester",
)

/** Schalter "Tage bis dahin zählen" mit Vorschau. Bei Urlaub, Geburtstag und Co. ein kleiner Tipp. */
@Composable
fun CountdownWahl(t: Termin, heute: LocalDate, onAendern: (Boolean) -> Unit) {
    val passt = remember(t.titel) { t.titel.lowercase().let { titel -> vorfreudeWoerter.any { it in titel } } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(value = t.countdown, role = Role.Switch, onValueChange = rememberHaptik().schalterMit(onAendern)),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Tage bis dahin zählen", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Oben im Kalender und für Kinder als „wie oft noch schlafen“",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = t.countdown, onCheckedChange = null)
        }
        val tage = Countdown.schlafen(heute, Entwurf.naechstesMal(t, heute).beginn)
        AnimatedVisibility(
            visible = t.countdown || (passt && t.beginn.isAfter(heute)),
            enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
            exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
        ) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.tertiaryContainer) {
                Text(
                    when {
                        !t.countdown -> "Tipp: Darauf freut ihr euch sicher. Mit Countdown seht ihr, wie lange es noch dauert."
                        tage == 0 -> "Es ist schon heute!"
                        tage == 1 -> "Nur noch 1 × schlafen"
                        else -> "Noch $tage Tage, also $tage × schlafen"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}
