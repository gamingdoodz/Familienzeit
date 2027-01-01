package de.gamingdoodz.familienzeit.ui.einstellungen

import androidx.compose.material3.FilledTonalButton
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.aktualisierung.Neuerungen
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.hilfe.HILFE_TITEL
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.ModalBottomSheet
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import java.time.LocalDate

/** Unterseite „Neuerungen“ in „Über die App“: alle Ausgaben, neueste oben. */
@Composable
internal fun NeuerungenSeite(gruppe: @Composable (@Composable ColumnScope.() -> Unit) -> Unit, ueberschrift: @Composable (String) -> Unit) {
    val context = LocalContext.current
    val alle = remember { Neuerungen.laden(context) }
    NeuerungenListe(alle, gruppe, ueberschrift)
}

@Composable
private fun NeuerungenListe(
    ausgaben: List<Neuerungen.Ausgabe>,
    gruppe: @Composable (@Composable ColumnScope.() -> Unit) -> Unit,
    ueberschrift: @Composable (String) -> Unit,
) {
    // Kurz halten (Kev 31.12.): die neueste Ausgabe ist offen, ältere und Kleinigkeiten klappen erst beim Antippen auf
    ausgaben.forEachIndexed { i, a ->
        gruppe {
            if (i == 0) {
                ueberschrift(Neuerungen.datumText(a.datum))
                Ausgabe(a)
            } else {
                Aufklappen("ausgabe ${a.datum}", Neuerungen.datumText(a.datum), a.wichtig.ifEmpty { a.punkte }.joinToString(", ") { it.titel }) { Ausgabe(a) }
            }
        }
    }
}

@Composable
private fun Ausgabe(a: Neuerungen.Ausgabe) {
    a.wichtig.forEach { PunktZeile(it) }
    val klein = a.kleinigkeiten
    when {
        klein.isEmpty() -> Unit
        klein.size == 1 -> PunktZeile(klein[0])
        else -> Aufklappen("klein ${a.datum}", if (a.wichtig.isEmpty()) "${klein.size} Kleinigkeiten" else "Und ${klein.size} Kleinigkeiten", null) { klein.forEach { PunktZeile(it) } }
    }
}

@Composable
private fun PunktZeile(p: Neuerungen.Punkt) = ListItem(
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    headlineContent = { Text(p.titel) },
    supportingContent = { Text(p.text) },
)

/** Eine Zeile, die beim Antippen ihren Inhalt zeigt. */
@Composable
private fun Aufklappen(name: String, titel: String, text: String?, inhalt: @Composable ColumnScope.() -> Unit) {
    var offen by rememberSaveable(name) { mutableStateOf(false) }
    val haptik = rememberHaptik()
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(titel, color = MaterialTheme.colorScheme.primary) },
        supportingContent = if (text == null || offen) null else ({ Text(text, maxLines = 2, overflow = TextOverflow.Ellipsis) }),
        trailingContent = { Icon(if (offen) Symbole.Hoch else Symbole.Runter, contentDescription = null, modifier = Modifier.size(20.dp)) },
        modifier = Modifier
            .clickable(role = Role.Button, onClickLabel = if (offen) "zuklappen" else "aufklappen") { haptik.tippen(); offen = !offen }
            .semantics { stateDescription = if (offen) "aufgeklappt" else "zugeklappt" },
    )
    AnimatedVisibility(offen, enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()), exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich())) {
        Column(content = inhalt)
    }
}

/** Frisch installiert (nicht aktualisiert)? Dann gibt es nichts „Neues“ zu zeigen. */
private fun frischInstalliert(context: Context): Boolean = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    info.lastUpdateTime - info.firstInstallTime < 60_000
}.getOrDefault(true)

/**
 * Karte oben im Kalender nach einem Update: was neu ist, bis „Gelesen“ oder „Ansehen“.
 * Bei einer neuen Installation wird alles still als gesehen gemerkt. Gibt zurück, ob die Karte gerade da ist.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeuerungenHinweis(einstellungen: Einstellungen, onHilfe: (() -> Unit)? = null): Boolean {
    val context = LocalContext.current
    val alle = remember { Neuerungen.laden(context) }
    val neueste = alle.firstOrNull()?.datum ?: return false
    val gesehenAm = einstellungen.neuerungenGesehen?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val alleSchluessel = remember(alle) { Neuerungen.alleSchluessel(alle) }
    val merken = { einstellungen.setzeNeuerungenGesehen(alleSchluessel, neueste) }
    LaunchedEffect(Unit) {
        if (einstellungen.neuerungenGesehenePunkte == null && einstellungen.neuerungenGesehen == null && frischInstalliert(context)) merken()
    }
    val neu = Neuerungen.ungelesen(alle, einstellungen.neuerungenGesehenePunkte, gesehenAm)
    val punkte = neu.flatMap { it.punkte }
    var offen by rememberSaveable { mutableStateOf(false) }
    val haptik = rememberHaptik()
    AnimatedVisibility(
        visible = punkte.isNotEmpty() && !offen,
        enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
        exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
    ) {
        val form = RoundedCornerShape(20.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .weicherSchatten(form, 3.dp)
                .background(kartenFarbe(), form)
                .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Kachel(Symbole.Stern)
                Column(Modifier.weight(1f)) {
                    Text("Neu in FamilienZeit", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    // Nur das Wichtigste; wie viel sonst noch dabei ist, muss hier niemand lesen
                    val zeigen = punkte.sortedBy { it.klein }.take(3)
                    Text(
                        zeigen.joinToString("\n") { it.titel } + if (punkte.size > zeigen.size) "\nund mehr" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { haptik.tippen(); merken() }) { KnopfText("Gelesen") }
                FilledTonalButton(onClick = { haptik.tippen(); offen = true }) { KnopfText("Ansehen") }
            }
        }
    }
    if (offen) {
        val fertig = { offen = false; merken() }
        ModalBottomSheet(onDismissRequest = fertig, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Neu in FamilienZeit",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp).semantics { heading() },
                )
                NeuerungenListe(
                    neu,
                    gruppe = { inhalt -> Column(Modifier.padding(vertical = 4.dp), content = inhalt) },
                    ueberschrift = { t ->
                        Text(
                            t,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp).semantics { heading() },
                        )
                    },
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onHilfe != null) TextButton(onClick = { haptik.tippen(); fertig(); onHilfe() }) { KnopfText(HILFE_TITEL) }
                    Button(onClick = { haptik.tippen(); fertig() }) { KnopfText("Fertig") }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
    return punkte.isNotEmpty()
}
