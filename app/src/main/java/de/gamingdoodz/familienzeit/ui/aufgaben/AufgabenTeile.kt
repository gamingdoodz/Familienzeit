package de.gamingdoodz.familienzeit.ui.aufgaben

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.symbole.SternZahl
import de.gamingdoodz.familienzeit.daten.AufgabenArt
import de.gamingdoodz.familienzeit.daten.namenListe
import de.gamingdoodz.familienzeit.ui.symbole.Sterne
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.AufgabenTakt
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Pflicht
import de.gamingdoodz.familienzeit.ui.kalender.PersonBild
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import de.gamingdoodz.familienzeit.ui.theme.istDunkel
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters


/** Beschreibung unter dem Titel: wann, wie oft. */
private fun unterzeile(p: Pflicht, heute: LocalDate): String = buildList {
    val a = p.aufgabe
    when {
        a.wiederkehrend && p.tag != null && p.tag != heute -> add(Aufgaben.wann(p.tag, heute))
        !a.wiederkehrend && p.tag != null && !p.istErledigt -> add(Aufgaben.wann(p.tag, heute))
    }
    if (a.wiederkehrend) add(if (a.takt == AufgabenTakt.WOECHENTLICH) "jeden ${WOCHENTAG_LANG[(a.tag?.dayOfWeek ?: DayOfWeek.MONDAY).value - 1]}" else a.takt.text)
}.joinToString(" · ")

/** „Zusammen“ bei Gemeinsam, „Danach Tim“ bei Abwechselnd. */
private fun artHinweis(p: Pflicht, personen: List<Person>, heute: LocalDate): String {
    val a = p.aufgabe
    return when (a.wirkArt) {
        AufgabenArt.GEMEINSAM -> "Zusammen"
        AufgabenArt.ABWECHSELND -> {
            val ids = personen.map { it.id }.toSet()
            val leute = a.personen.filter { it in ids }
            if (leute.size < 2) return ""
            val naechster = Aufgaben.naechsterTag(a, (p.tag ?: heute).plusDays(1)) ?: return "Abwechselnd"
            val wer = Aufgaben.dranIst(a, naechster, leute)?.let { id -> personen.firstOrNull { it.id == id }?.name }
            if (wer != null) "Danach $wer" else "Abwechselnd"
        }
        AufgabenArt.JEDER -> ""
    }
}

private val WOCHENTAG_LANG = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")
private val WOCHENTAG_KURZ = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

/**
 * Eine Aufgabe auf der Liste: großer runder Haken, Bild, Titel fett, darunter wann und wie oft,
 * rechts Sterne und wer. [gross] = kindgerecht für die Kinderansicht.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AufgabeZeile(
    p: Pflicht,
    personen: List<Person>,
    heute: LocalDate,
    zeigePerson: Boolean,
    onAbhaken: (Boolean) -> Unit,
    onBearbeiten: (() -> Unit)?,
    modifier: Modifier = Modifier,
    gross: Boolean = false,
) {
    val schema = MaterialTheme.colorScheme
    val form = if (gross) RoundedCornerShape(28.dp) else MaterialTheme.shapes.large
    val person = p.person?.let { id -> personen.firstOrNull { it.id == id } }
    val erledigt = p.istErledigt
    val kreis by animateColorAsState(if (erledigt) schema.primary else Color.Transparent, Bewegung.weich(), label = "Haken")
    val groesse by animateFloatAsState(if (erledigt) 1f else 0.4f, Bewegung.weich(), label = "Haken")
    val dunkel = istDunkel()
    // Zart in der Personenfarbe, wie die Termine im Kalender
    val grund = person?.let { PersonFarben.getOrNull(it.farbe)?.let { f -> if (dunkel) f.dunkel else f.hell } }
    val flaeche = when {
        erledigt -> kartenFarbe().copy(alpha = 0.55f)
        grund != null -> grund.copy(alpha = if (dunkel) 0.28f else 0.16f).compositeOver(kartenFarbe())
        else -> kartenFarbe()
    }
    val mit = p.gemeinsam.mapNotNull { id -> personen.firstOrNull { it.id == id } }
    val unter = listOf(unterzeile(p, heute), artHinweis(p, personen, heute)).filter { it.isNotBlank() }.joinToString(" · ")
    val titel = Aufgaben.titelOhneBild(p.aufgabe)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .weicherSchatten(form, if (erledigt) 0.dp else 3.dp)
            .background(flaeche, form)
            .heightIn(min = if (gross) 84.dp else 64.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = if (gross) 84.dp else 64.dp)
                .toggleable(value = erledigt, role = Role.Checkbox) { onAbhaken(it) }
                .semantics(mergeDescendants = true) {
                    contentDescription = buildList {
                        add(titel)
                        person?.let { add("für ${it.name}") }
                        if (mit.isNotEmpty()) add("für ${namenListe(mit.map { it.name })} zusammen")
                        if (unter.isNotBlank()) add(unter)
                        if (p.aufgabe.sterne > 0) add(if (p.aufgabe.sterne == 1) "1 Stern" else "${p.aufgabe.sterne} Sterne")
                    }.joinToString(", ")
                }
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        ) {
            val k = if (gross) 40.dp else 30.dp
            Box(
                Modifier
                    .size(k)
                    .background(kreis, CircleShape)
                    .border(2.dp, if (erledigt) schema.primary else schema.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (erledigt) Icon(Symbole.Haken, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(k * 0.66f).scale(groesse))
            }
            Spacer(Modifier.width(12.dp))
            Bildsymbol(Aufgaben.bild(p.aufgabe), groesse = if (gross) 36.dp else 28.dp, farbe = if (erledigt) schema.onSurfaceVariant else grund ?: schema.primary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    titel,
                    style = (if (gross) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
                        .copy(fontWeight = if (erledigt) FontWeight.Normal else FontWeight.Bold),
                    textDecoration = if (erledigt) TextDecoration.LineThrough else null,
                    color = if (erledigt) schema.onSurfaceVariant else schema.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                // Sterne stehen unter dem Titel, damit der Titel rechts genug Platz hat (nichts abgeschnitten)
                if ((unter.isNotBlank() || p.aufgabe.sterne > 0) && !gross) {
                    // Passt der Text nicht neben die Sterne, rutscht er ganz darunter (statt schmal umzubrechen)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        if (p.aufgabe.sterne > 0) Sterne(p.aufgabe.sterne, 16.dp)
                        if (unter.isNotBlank()) {
                            Text(
                                unter,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (p.tag != null && p.tag < heute && !erledigt) schema.error else schema.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (p.aufgabe.sterne > 0 && gross) {
                Spacer(Modifier.width(6.dp))
                Sterne(p.aufgabe.sterne, 22.dp)
            }
            if (person != null && zeigePerson) {
                Spacer(Modifier.width(8.dp))
                PersonBild(person, groesse = if (gross) 36.dp else 28.dp)
            }
            if (mit.isNotEmpty()) {
                // Gemeinsam: Bilder leicht übereinander, damit klar ist, dass es eine Aufgabe für alle ist
                Spacer(Modifier.width(8.dp))
                val bildGroesse = if (gross) 36.dp else 28.dp
                Box {
                    mit.take(3).forEachIndexed { i, m ->
                        PersonBild(m, groesse = bildGroesse, rand = kartenFarbe(), modifier = Modifier.padding(start = bildGroesse * 0.62f * i))
                    }
                }
                if (mit.size > 3) {
                    Text("+${mit.size - 3}", style = MaterialTheme.typography.labelMedium, color = schema.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp))
                }
            }
        }
        if (onBearbeiten != null) {
            IconButton(onClick = onBearbeiten) {
                Icon(Symbole.Stift, contentDescription = "$titel ändern", tint = schema.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}

private fun Color.compositeOver(unten: Color): Color {
    val a = alpha
    return Color(
        red = red * a + unten.red * (1 - a),
        green = green * a + unten.green * (1 - a),
        blue = blue * a + unten.blue * (1 - a),
        alpha = 1f,
    )
}

/** Rundes Bild zum Auswählen (Alle oder eine Person), darunter Name und Sterne der Woche. */
@Composable
fun PersonWahl(person: Person?, name: String, sterne: Int?, an: Boolean, groesse: Dp = 44.dp, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    val grund by animateColorAsState(if (an) schema.secondaryContainer else Color.Transparent, Bewegung.weich(), label = "Wahl")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = 64.dp)
            .background(grund, RoundedCornerShape(20.dp))
            .selectable(selected = an, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = buildString {
                    append(if (person == null) "Alle zeigen" else "Nur ${person.name}")
                    if (sterne != null && sterne > 0) append(", $sterne Sterne diese Woche")
                }
            }
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        if (person == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(groesse).background(schema.primaryContainer, CircleShape)) {
                Icon(Symbole.Familie, contentDescription = null, tint = schema.onPrimaryContainer, modifier = Modifier.size(groesse * 0.5f))
            }
        } else {
            PersonBild(person, groesse)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (an) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 76.dp),
        )
        if (sterne != null && sterne > 0) {
            SternZahl(sterne, 14.dp, textFarbe = schema.onSurfaceVariant, stil = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Häufige Ämtchen zum schnellen Ausfüllen. */
private val VORSCHLAEGE = listOf(
    "Zimmer aufräumen", "Tisch decken", "Spülmaschine ausräumen", "Müll rausbringen", "Hausaufgaben",
    "Blumen gießen", "Haustier füttern", "Bett machen",
)

/** Neue Aufgabe anlegen oder ändern: was, für wen, wie oft, wann, Sterne. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AufgabeBearbeiten(
    aufgabe: Aufgabe,
    personen: List<Person>,
    heute: LocalDate,
    onSpeichern: (Aufgabe) -> Unit,
    onLoeschen: (() -> Unit)?,
    onAbbrechen: () -> Unit,
) {
    var titel by remember { mutableStateOf(aufgabe.titel) }
    var wer by remember { mutableStateOf(aufgabe.personen.toSet()) }
    var art by remember { mutableStateOf(aufgabe.art) }
    var takt by remember { mutableStateOf(aufgabe.takt) }
    var tag by remember { mutableStateOf(aufgabe.tag) }
    var wochentag by remember { mutableStateOf(aufgabe.tag?.dayOfWeek ?: heute.dayOfWeek) }
    var sterne by remember { mutableStateOf(if (aufgabe.id.isBlank() && aufgabe.titel.isBlank()) 1 else aufgabe.sterne) }
    var tagWaehlen by remember { mutableStateOf(false) }
    val neu = aufgabe.id.isBlank()

    fun fertig(): Aufgabe {
        val t = when (takt) {
            AufgabenTakt.EINMAL -> tag
            AufgabenTakt.WOECHENTLICH -> heute.with(TemporalAdjusters.nextOrSame(wochentag))
            // Jeden Tag / werktags: ab heute (beim Ändern den alten Beginn behalten).
            // Abwechselnd braucht einen Start, damit der Erste heute dran ist.
            else -> if (aufgabe.wiederkehrend && aufgabe.tag != null && aufgabe.takt == takt) aufgabe.tag
            else if (art == AufgabenArt.ABWECHSELND) heute else null
        }
        val leute = personen.map { it.id }.filter { it in wer }
        // Was nicht passt (eine Person, Abwechselnd ohne Wiederholung), wird zu „Jeder für sich“
        val a = aufgabe.copy(titel = titel.trim(), personen = leute, takt = takt, tag = t, sterne = sterne, art = art)
        return a.copy(art = a.wirkArt)
    }

    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(if (neu) "Neue Aufgabe" else "Aufgabe ändern") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = titel,
                    onValueChange = { titel = it.take(120) },
                    label = { Text("Was ist zu tun?") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (neu && titel.isBlank()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VORSCHLAEGE.forEach { v ->
                            SuggestionChip(
                                onClick = { titel = v },
                                label = { KnopfText(v, maxLines = 1) },
                                icon = { Bildsymbol(Aufgaben.bild(Aufgabe("", v)), groesse = 18.dp) },
                                shape = CircleShape,
                            )
                        }
                    }
                }
                if (personen.isNotEmpty()) {
                    Text("Für wen", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        personen.forEach { p ->
                            FilterChip(
                                selected = p.id in wer,
                                onClick = { wer = if (p.id in wer) wer - p.id else wer + p.id },
                                label = { KnopfText(p.name, maxLines = 1) },
                                leadingIcon = { PersonBild(p, groesse = 24.dp) },
                                shape = CircleShape,
                            )
                        }
                    }
                    if (wer.isEmpty()) {
                        Text(
                            "Niemand gewählt: egal wer, einer hakt ab.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text("Wie oft", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AufgabenTakt.entries.forEach { t ->
                        FilterChip(
                            selected = takt == t,
                            onClick = {
                                takt = t
                                if (t == AufgabenTakt.EINMAL && art == AufgabenArt.ABWECHSELND) art = AufgabenArt.JEDER
                            },
                            label = { KnopfText(t.text, maxLines = 1) },
                            shape = CircleShape,
                        )
                    }
                }
                if (wer.size > 1) {
                    Text("Wie aufteilen", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AufgabenArt.entries.forEach { x ->
                            val geht = x != AufgabenArt.ABWECHSELND || takt != AufgabenTakt.EINMAL
                            FilterChip(
                                selected = art == x,
                                onClick = { art = x },
                                enabled = geht,
                                label = { KnopfText(x.text, maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        when (x) {
                                            AufgabenArt.JEDER -> Symbole.Person
                                            AufgabenArt.ABWECHSELND -> Symbole.Wiederholen
                                            AufgabenArt.GEMEINSAM -> Symbole.Familie
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                shape = CircleShape,
                            )
                        }
                    }
                    val namen = personen.filter { it.id in wer }.map { it.name }
                    Text(
                        when (art) {
                            AufgabenArt.JEDER -> "Jeder hakt für sich ab und bekommt seine Sterne."
                            AufgabenArt.ABWECHSELND ->
                                if (takt == AufgabenTakt.EINMAL) "Abwechselnd geht bei Aufgaben, die sich wiederholen."
                                else "Reihum: ${namen.joinToString(", ")}. " +
                                    (if (takt == AufgabenTakt.WOECHENTLICH) "Jede Woche ist ein anderer dran." else "Jedes Mal ist ein anderer dran.")
                            AufgabenArt.GEMEINSAM -> "Einer hakt für alle ab, jeder bekommt die Sterne."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when (takt) {
                    AufgabenTakt.EINMAL -> {
                        Text("Bis wann", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val morgen = heute.plusDays(1)
                            FilterChip(selected = tag == null, onClick = { tag = null }, label = { KnopfText("Irgendwann") }, shape = CircleShape)
                            FilterChip(selected = tag == heute, onClick = { tag = heute }, label = { KnopfText("Heute") }, shape = CircleShape)
                            FilterChip(selected = tag == morgen, onClick = { tag = morgen }, label = { KnopfText("Morgen") }, shape = CircleShape)
                            val anders = tag != null && tag != heute && tag != morgen
                            FilterChip(
                                selected = anders,
                                onClick = { tagWaehlen = true },
                                label = { KnopfText(if (anders) Aufgaben.wann(tag, heute) else "Tag wählen …", maxLines = 1) },
                                shape = CircleShape,
                            )
                        }
                    }
                    AufgabenTakt.WOECHENTLICH -> {
                        Text("An welchem Tag", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DayOfWeek.entries.forEach { d ->
                                FilterChip(
                                    selected = wochentag == d,
                                    onClick = { wochentag = d },
                                    label = { KnopfText(WOCHENTAG_KURZ[d.value - 1]) },
                                    shape = CircleShape,
                                    modifier = Modifier.semantics { contentDescription = WOCHENTAG_LANG[d.value - 1] },
                                )
                            }
                        }
                    }
                    else -> Unit
                }
                Text("Sterne fürs Erledigen", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..3).forEach { n ->
                        FilterChip(
                            selected = sterne == n,
                            onClick = { sterne = n },
                            label = { if (n == 0) KnopfText("Keine", maxLines = 1) else Sterne(n, 18.dp) },
                            shape = CircleShape,
                            modifier = Modifier.semantics { contentDescription = if (n == 0) "Keine Sterne" else if (n == 1) "1 Stern" else "$n Sterne" },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSpeichern(fertig()) }, enabled = titel.isNotBlank()) { KnopfText("Speichern") }
        },
        dismissButton = {
            Row {
                if (onLoeschen != null) {
                    TextButton(onClick = onLoeschen, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        KnopfText("Löschen")
                    }
                }
                TextButton(onClick = onAbbrechen) { KnopfText("Abbrechen") }
            }
        },
    )

    if (tagWaehlen) {
        val zustand = rememberDatePickerState(
            initialSelectedDateMillis = (tag ?: heute.plusDays(2)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { tagWaehlen = false },
            confirmButton = {
                TextButton(onClick = {
                    zustand.selectedDateMillis?.let { tag = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    tagWaehlen = false
                }) { KnopfText("OK") }
            },
            dismissButton = { TextButton(onClick = { tagWaehlen = false }) { KnopfText("Abbrechen") } },
        ) { DatePicker(state = zustand) }
    }
}
