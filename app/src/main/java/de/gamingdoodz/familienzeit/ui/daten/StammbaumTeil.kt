package de.gamingdoodz.familienzeit.ui.daten

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Stammbaum
import de.gamingdoodz.familienzeit.daten.Umzug
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Name des Wegs: Kachel unter Importieren, Seitentitel und Hilfe. */
const val STAMMBAUM_TITEL = "Aus dem Stammbaum"

/** Was die Auswahl zeigt (Stammbaum oder Kontakte): alle mit Geburtstag und wie viele wegen fehlender Angaben nicht dabei sind. */
data class StammbaumStand(val eintraege: List<Stammbaum.Eintrag>, val unvollstaendig: Int, val ausKontakten: Boolean = false)

// ---------------- Anleitung ----------------

/** So kommt man an die Datei, je nach Seite, darunter „Datei auswählen“. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StammbaumAnleitung(onDatei: () -> Unit) {
    val haptik = rememberHaptik()
    var seite by rememberSaveable { mutableStateOf(Umzug.STAMMBAEUME.first().name) }
    val gewaehlt = Umzug.STAMMBAEUME.first { it.name == seite }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Hol dir zuerst deinen Stammbaum als Datei. Wen du übernimmst, suchst du danach aus.",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Umzug.STAMMBAEUME.forEach { s ->
                    FilterChip(
                        selected = s == gewaehlt,
                        onClick = { haptik.tippen(); seite = s.name },
                        label = { KnopfText(s.name, style = MaterialTheme.typography.titleSmall) },
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Anleitung(gewaehlt.anleitung)
            gewaehlt.anleitung.hinweis?.let { Hinweis(it) }
            Hinweis("Die Datei wird nur auf diesem Handy gelesen und nicht hochgeladen.")
        }
        Unterleiste {
            Button(onClick = onDatei, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                KnopfText("Datei auswählen", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// ---------------- Wen übernehmen? ----------------

private val datum = DateTimeFormatter.ofPattern("d. MMMM yyyy", Zeitraum.DEUTSCH)

private val datumOhneJahr = DateTimeFormatter.ofPattern("d. MMMM", Zeitraum.DEUTSCH)

/** Ab so vielen Personen gibt es ein Suchfeld. */
private const val SUCHE_AB = 12

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StammbaumWahl(
    stand: StammbaumStand,
    /** Stellen in [StammbaumStand.eintraege]. */
    gewaehlt: Set<Int>,
    onWaehlen: (Set<Int>) -> Unit,
    onWeiter: () -> Unit,
    heute: LocalDate = LocalDate.now(),
) {
    var suche by rememberSaveable { mutableStateOf("") }
    val alle = remember(stand) { stand.eintraege.withIndex().toList() }
    val gezeigt = remember(alle, suche) {
        val woerter = suche.lowercase().split(" ").filter { it.isNotBlank() }
        alle.filter { (_, e) ->
            val text = with(e.mensch) { "${e.name} $vornamen ${geburtsname.orEmpty()} $nachname" }.lowercase()
            woerter.all { it in text }
        }
    }
    val (tote, lebende) = gezeigt.partition { it.value.verstorben }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            item(key = "kopf") {
                Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Wer soll in den Kalender?", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    if (stand.unvollstaendig > 0) {
                        Text(
                            if (stand.ausKontakten) {
                                if (stand.unvollstaendig == 1) "Bei 1 Kontakt steht kein Geburtstag, er fehlt hier." else "Bei ${stand.unvollstaendig} Kontakten steht kein Geburtstag, sie fehlen hier."
                            } else if (stand.unvollstaendig == 1) {
                                "1 Person fehlt hier, weil im Stammbaum Name oder genauer Geburtstag fehlt."
                            } else {
                                "${stand.unvollstaendig} Personen fehlen hier, weil im Stammbaum Name oder genauer Geburtstag fehlt."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (alle.size >= SUCHE_AB) {
                item(key = "suche") {
                    OutlinedTextField(
                        value = suche,
                        onValueChange = { suche = it },
                        placeholder = { Text("Name suchen") },
                        leadingIcon = { Icon(Symbole.Lupe, contentDescription = null) },
                        trailingIcon = {
                            if (suche.isNotEmpty()) IconButton(onClick = { suche = "" }) { Icon(Symbole.Schliessen, contentDescription = "Suche leeren") }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = kartenFarbe(),
                            focusedContainerColor = kartenFarbe(),
                            unfocusedBorderColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (gezeigt.isEmpty()) {
                item(key = "leer") {
                    Text("Niemand mit diesem Namen.", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(4.dp))
                }
            }
            listOf((if (stand.ausKontakten) "Kontakte" else "Familie") to lebende, "Verstorben oder über ${Stammbaum.HOECHSTALTER}" to tote).forEach { (titel, liste) ->
                if (liste.isEmpty()) return@forEach
                item(key = "k_$titel") {
                    // Gilt für die gezeigten: mit der Suche lassen sich so alle „Berger“ auf einmal anhaken
                    val waehlbar = liste.filter { it.value.waehlbar }.map { it.index }.toSet()
                    val alleAn = gewaehlt.containsAll(waehlbar)
                    FlowRow(
                        Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "$titel (${liste.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (waehlbar.isNotEmpty()) {
                            TextButton(
                                onClick = { onWaehlen(if (alleAn) gewaehlt - waehlbar else gewaehlt + waehlbar) },
                                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "$titel: ${if (alleAn) "Keinen anhaken" else "Alle anhaken"}" },
                            ) { KnopfText(if (alleAn) "Keinen anhaken" else "Alle anhaken") }
                        }
                    }
                }
                items(liste, key = { it.index }) { (i, e) ->
                    MenschZeile(e, i in gewaehlt, heute) { an -> onWaehlen(if (an) gewaehlt + i else gewaehlt - i) }
                }
            }
        }
        Unterleiste {
            Button(onClick = onWeiter, enabled = gewaehlt.isNotEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                KnopfText(
                    when {
                        gewaehlt.size == 1 -> "Weiter mit 1 Geburtstag"
                        gewaehlt.isNotEmpty() -> "Weiter mit ${gewaehlt.size} Geburtstagen"
                        stand.eintraege.none { it.waehlbar } -> "Alle schon im Kalender"
                        else -> "Jemanden anhaken"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun MenschZeile(e: Stammbaum.Eintrag, an: Boolean, heute: LocalDate, onAn: (Boolean) -> Unit) {
    val schema = MaterialTheme.colorScheme
    val m = e.mensch
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (an) schema.secondaryContainer else schema.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = an, enabled = e.waehlbar, role = Role.Checkbox, onValueChange = rememberHaptik().schalterMit(onAn))
            .semantics(mergeDescendants = true) { stateDescription = if (an) "kommt dazu" else "kommt nicht dazu" },
    ) {
        Row(Modifier.heightIn(min = 64.dp).padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Checkbox(checked = an, onCheckedChange = null, enabled = e.waehlbar) }
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val alter = if (e.verstorben || !m.jahrBekannt) null else alterText(m.geburt, heute)
                Text(
                    listOfNotNull((if (m.jahrBekannt) datum else datumOhneJahr).format(m.geburt), alter).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (an) schema.onSecondaryContainer else schema.onSurfaceVariant,
                )
                // Zum Wiedererkennen bei gleichen Namen
                val geboren = m.geburtsname?.takeIf { !e.name.endsWith(it) }?.let { "geb. $it" }
                val vornamen = m.vornamen.takeIf { v -> !e.name.startsWith(v) }
                listOfNotNull(vornamen, geboren).takeIf { it.isNotEmpty() }?.let {
                    Text(it.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = if (an) schema.onSecondaryContainer else schema.onSurfaceVariant)
                }
                val hinweis = when (e.stand) {
                    Stammbaum.Stand.NEU -> null
                    Stammbaum.Stand.ERGAENZT -> "Schon im Kalender, Jahr kommt dazu"
                    Stammbaum.Stand.VIELLEICHT -> "Vielleicht schon im Kalender"
                    Stammbaum.Stand.DA -> "Schon im Kalender"
                    Stammbaum.Stand.FAMILIE -> "Schon unter Familie"
                }
                if (hinweis != null) {
                    Surface(shape = MaterialTheme.shapes.medium, color = schema.surfaceContainerHighest, modifier = Modifier.padding(top = 6.dp)) {
                        Text(hinweis, style = MaterialTheme.typography.labelLarge, color = schema.onSurfaceVariant, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
            }
        }
    }
}

/** „wird 35“ am nächsten Geburtstag (heute zählt mit), beim ersten Mal nichts. */
private fun alterText(geburt: LocalDate, heute: LocalDate): String? {
    val jahre = heute.year - geburt.year
    val alter = if (geburt.plusYears(jahre.toLong()).isBefore(heute)) jahre + 1 else jahre
    return if (alter > 0) "wird $alter" else null
}
