package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.konto.Bestaetigen
import de.gamingdoodz.familienzeit.ui.konto.Bild
import de.gamingdoodz.familienzeit.ui.konto.CodeKarte
import de.gamingdoodz.familienzeit.ui.konto.KontoSymbole
import de.gamingdoodz.familienzeit.ui.konto.NameAendern
import de.gamingdoodz.familienzeit.ui.konto.Schritt
import de.gamingdoodz.familienzeit.ui.konto.kopieren
import de.gamingdoodz.familienzeit.ui.konto.rememberAktion
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.hintergrundFarbenMoeglich

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EinstellungenBildschirm(
    einstellungen: Einstellungen,
    konto: Konto,
    onZurueck: () -> Unit,
    onWillkommen: (Schritt) -> Unit,
    papierkorb: Int = 0,
    onPapierkorb: () -> Unit = {},
    vorlagen: Int = 0,
    onVorlagen: () -> Unit = {},
    onKinder: () -> Unit = {},
    onWand: () -> Unit = {},
    onDaten: () -> Unit = {},
    onGoogle: () -> Unit = {},
) {
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Einstellungen", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onZurueck) {
                        Icon(Symbole.Zurueck, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innen ->
        Column(
            Modifier
                .padding(innen)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(4.dp))
            Gruppe {
            Ueberschrift("Darstellung")
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                val alle = Darstellung.entries
                alle.forEachIndexed { index, wert ->
                    SegmentedButton(
                        selected = einstellungen.darstellung == wert,
                        onClick = { einstellungen.setzeDarstellung(wert) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = alle.size),
                        // „Wie Handy“ ist länger als „Hell“ und „Dunkel“ und bekommt mehr Platz
                        modifier = Modifier.weight(if (index == 0) 1.4f else 1f),
                        // Ohne Haken: sonst bricht „Wie Handy“ auf schmalen Handys um. Die Füllung zeigt die Wahl.
                        icon = {},
                    ) {
                        Text(wert.titel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            SchriftEinstellung(einstellungen)
            if (hintergrundFarbenMoeglich) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text("Farben vom Hintergrundbild") },
                    supportingContent = { Text("Die App übernimmt die Farben deines Handys.") },
                    trailingContent = {
                        Switch(
                            checked = einstellungen.hintergrundFarben,
                            onCheckedChange = rememberHaptik().schalterMit(einstellungen::setzeHintergrundFarben),
                        )
                    },
                )
            }
            }
            Gruppe { KalenderEinstellungen(einstellungen) { Ueberschrift(it) } }
            Gruppe {
            Ueberschrift("Termine")
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text("Vorlagen") },
                supportingContent = {
                    Text(
                        when (vorlagen) {
                            0 -> "Häufige Termine mit einem Tipp eintragen"
                            1 -> "1 Vorlage für häufige Termine"
                            else -> "$vorlagen Vorlagen für häufige Termine"
                        },
                    )
                },
                leadingContent = { Kachel(Symbole.Vorlage) },
                trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onVorlagen),
            )
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text("Papierkorb") },
                supportingContent = {
                    Text(
                        when (papierkorb) {
                            0 -> "Leer. Gelöschtes bleibt 30 Tage hier."
                            1 -> "1 gelöschter Termin, 30 Tage zurückholbar"
                            else -> "$papierkorb gelöschte Termine, 30 Tage zurückholbar"
                        },
                    )
                },
                leadingContent = { Kachel(Symbole.Loeschen) },
                trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onPapierkorb),
            )
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text("Import, Export und Sicherung") },
                supportingContent = { Text("Termine aus anderen Kalendern holen, mitnehmen, zurückholen") },
                leadingContent = { Kachel(Symbole.Wiederholen) },
                trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onDaten),
            )
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text("Google Kalender und Abo") },
                supportingContent = { Text("Für Assistant, Gemini, Nest, Android Auto und andere Kalender") },
                leadingContent = { Kachel(Symbole.Heute) },
                trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onGoogle),
            )
            }
            Gruppe { FunktionsEinstellungen(einstellungen) { Ueberschrift(it) } }
            Gruppe { KinderEinstellungen(einstellungen, onKinder, onWand) { Ueberschrift(it) } }
            Gruppe { KinderschutzEinstellungen(konto) { Ueberschrift(it) } }
            Gruppe { FeiertagsEinstellungen(einstellungen, konto) { Ueberschrift(it) } }
            Gruppe { BenachrichtigungsEinstellungen(einstellungen) { Ueberschrift(it) } }
            Gruppe {
            Ueberschrift("Konto")
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text("Dein Name") },
                supportingContent = { Text(konto.name.ifBlank { "Noch kein Name" }) },
                leadingContent = { Bild(konto.name.ifBlank { "?" }, konto.nutzerId ?: "ich", 40.dp) },
                trailingContent = { Icon(KontoSymbole.Bearbeiten, contentDescription = null) },
                modifier = Modifier.clickable { dialog = NAME },
            )
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text("Wiederherstellungscode") },
                supportingContent = {
                    Text(if (konto.code != null) "Damit holst du dein Konto auf ein neues Handy." else "Wird angelegt, sobald Internet da ist.")
                },
                leadingContent = { Kachel(KontoSymbole.Schluessel) },
                modifier = Modifier.clickable(enabled = konto.code != null) { dialog = CODE },
            )
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text("Konto vom alten Handy holen") },
                leadingContent = { Kachel(KontoSymbole.Wolke) },
                modifier = Modifier.clickable { onWillkommen(Schritt.WIEDERHERSTELLEN) },
            )
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text("Konto und Daten löschen", color = MaterialTheme.colorScheme.error) },
                supportingContent = { Text("Löscht alles von dir auf dem Server.") },
                leadingContent = { Kachel(KontoSymbole.Loeschen, warnung = true) },
                modifier = Modifier.clickable { dialog = LOESCHEN },
            )
            }
            Gruppe {
            Ueberschrift("Über")
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text("FamilienZeit") },
                supportingContent = { Text("Der Familienkalender von gamingdoodz\nSymbole: Phosphor Icons (MIT) · Schrift: Nunito (SIL OFL)") },
            )
            Fehlerbericht()
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    KontoDialoge(konto, dialog) { dialog = null }
}

@Composable
private fun Ueberschrift(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 2.dp),
    )
}

/** Zusammengehörige Einstellungen auf einer weißen Karte. */
@Composable
private fun Gruppe(inhalt: @Composable ColumnScope.() -> Unit) {
    val form = MaterialTheme.shapes.large
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .weicherSchatten(form, 3.dp)
            .fillMaxWidth()
            .clip(form)
            .background(kartenFarbe())
            .padding(bottom = 6.dp),
        content = inhalt,
    )
}

/** Symbol auf einer kleinen, zart gefärbten Kachel. */
@Composable
internal fun Kachel(symbol: ImageVector, warnung: Boolean = false) {
    val schema = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .background(if (warnung) schema.errorContainer else schema.primaryContainer.copy(alpha = 0.7f), MaterialTheme.shapes.small),
    ) {
        Icon(symbol, contentDescription = null, tint = if (warnung) schema.error else schema.primary, modifier = Modifier.size(22.dp))
    }
}

private const val NAME = "name"
private const val CODE = "code"
private const val LOESCHEN = "loeschen"

@Composable
private fun KontoDialoge(konto: Konto, dialog: String?, onSchliessen: () -> Unit) {
    val context = LocalContext.current
    val familien = (context.applicationContext as de.gamingdoodz.familienzeit.FamilienZeit).familien
    when (dialog) {
        NAME -> {
            val a = rememberAktion()
            NameAendern(
                titel = "Dein Name",
                alt = konto.name,
                aktion = a,
                // Der eigene Name gilt in allen Familien auf diesem Handy
                onSpeichern = { neu -> a.starte(onSchliessen) { familien.nameAendern(neu) } },
                onAbbrechen = onSchliessen,
            )
        }
        CODE -> konto.code?.let { code ->
            AlertDialog(
                onDismissRequest = onSchliessen,
                confirmButton = { TextButton(onClick = onSchliessen) { Text("Fertig") } },
                text = { CodeKarte(code, onKopieren = { kopieren(context, code, geheim = true) }) },
            )
        }
        LOESCHEN -> {
            val a = rememberAktion()
            Bestaetigen(
                titel = "Konto und Daten löschen?",
                text = run {
                    // Alle Familien auf diesem Handy: gegründete verschwinden für alle
                    val eintraege = familien.liste()
                    val gegruendet = eintraege.filter { it.rolle == de.gamingdoodz.familienzeit.konto.Rolle.ERSTELLER }.map { it.name }
                    val weg = if (gegruendet.isEmpty()) "" else
                        "Du hast ${gegruendet.joinToString(" und ")} gegründet. Diese Familie wird mit allen Terminen für alle gelöscht. "
                    val alle = if (eintraege.size > 1) "Du verlässt dabei alle ${eintraege.size} Familien. " else ""
                    "Dein Konto wird vom Server gelöscht. " + weg + alle + "Das lässt sich nicht rückgängig machen."
                },
                knopf = "Endgültig löschen",
                aktion = a,
                symbol = KontoSymbole.Loeschen,
                onJa = {
                    a.starte(onSchliessen) {
                        if (familien.allesLoeschen()) familien.wechseln(0, activity = context as? android.app.Activity)
                    }
                },
                onAbbrechen = onSchliessen,
            )
        }
    }
}

/**
 * Nur sichtbar, wenn die App einen Fehler festgehalten hat: Bericht teilen (z. B. per WhatsApp an den Entwickler)
 * oder löschen. Der Bericht bleibt auf dem Handy, bis man ihn selbst teilt.
 */
@Composable
private fun Fehlerbericht() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var text by remember { mutableStateOf(de.gamingdoodz.familienzeit.Absturzprotokoll.text()) }
    val bericht = text ?: return
    val anzahl = Regex("^=== ", RegexOption.MULTILINE).findAll(bericht).count()
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Fehlerbericht teilen") },
        supportingContent = {
            Text(if (anzahl == 1) "Die App hat einen Fehler bemerkt. Teilen hilft, ihn zu beheben." else "Die App hat $anzahl Fehler bemerkt. Teilen hilft, sie zu beheben.")
        },
        leadingContent = { Kachel(Symbole.Warnung, warnung = true) },
        trailingContent = {
            androidx.compose.material3.TextButton(onClick = {
                de.gamingdoodz.familienzeit.Absturzprotokoll.leeren()
                text = null
            }) { Text("Löschen") }
        },
        modifier = Modifier.clickable {
            val senden = android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(android.content.Intent.EXTRA_SUBJECT, "FamilienZeit Fehlerbericht")
                .putExtra(android.content.Intent.EXTRA_TEXT, bericht)
            context.startActivity(android.content.Intent.createChooser(senden, "Fehlerbericht teilen"))
        },
    )
}
