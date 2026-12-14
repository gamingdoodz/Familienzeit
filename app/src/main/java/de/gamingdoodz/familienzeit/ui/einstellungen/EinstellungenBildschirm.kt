package de.gamingdoodz.familienzeit.ui.einstellungen

import androidx.compose.foundation.clickable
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
            Ueberschrift("Darstellung")
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                val alle = Darstellung.entries
                alle.forEachIndexed { index, wert ->
                    SegmentedButton(
                        selected = einstellungen.darstellung == wert,
                        onClick = { einstellungen.setzeDarstellung(wert) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = alle.size),
                    ) {
                        Text(wert.titel)
                    }
                }
            }
            if (hintergrundFarbenMoeglich) {
                ListItem(
                    headlineContent = { Text("Farben vom Hintergrundbild") },
                    supportingContent = { Text("Die App übernimmt die Farben deines Handys.") },
                    trailingContent = {
                        Switch(
                            checked = einstellungen.hintergrundFarben,
                            onCheckedChange = einstellungen::setzeHintergrundFarben,
                        )
                    },
                )
            }
            Ueberschrift("Termine")
            ListItem(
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
                leadingContent = { Icon(Symbole.Vorlage, contentDescription = null) },
                trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onVorlagen),
            )
            ListItem(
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
                leadingContent = { Icon(Symbole.Loeschen, contentDescription = null) },
                trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onPapierkorb),
            )
            ListItem(
                headlineContent = { Text("Import, Export und Sicherung") },
                supportingContent = { Text("Termine aus anderen Kalendern holen, mitnehmen, zurückholen") },
                leadingContent = { Icon(Symbole.Wiederholen, contentDescription = null) },
                trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onDaten),
            )
            ListItem(
                headlineContent = { Text("Google Kalender und Abo") },
                supportingContent = { Text("Für Assistant, Gemini, Nest, Android Auto und andere Kalender") },
                leadingContent = { Icon(Symbole.Heute, contentDescription = null) },
                trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onGoogle),
            )
            KinderEinstellungen(einstellungen, onKinder) { Ueberschrift(it) }
            FeiertagsEinstellungen(einstellungen, konto) { Ueberschrift(it) }
            BenachrichtigungsEinstellungen(einstellungen) { Ueberschrift(it) }
            Ueberschrift("Konto")
            ListItem(
                headlineContent = { Text("Dein Name") },
                supportingContent = { Text(konto.name.ifBlank { "Noch kein Name" }) },
                leadingContent = { Bild(konto.name.ifBlank { "?" }, konto.nutzerId ?: "ich", 40.dp) },
                trailingContent = { Icon(KontoSymbole.Bearbeiten, contentDescription = null) },
                modifier = Modifier.clickable { dialog = NAME },
            )
            ListItem(
                headlineContent = { Text("Wiederherstellungscode") },
                supportingContent = {
                    Text(if (konto.code != null) "Damit holst du dein Konto auf ein neues Handy." else "Wird angelegt, sobald Internet da ist.")
                },
                leadingContent = { Icon(KontoSymbole.Schluessel, contentDescription = null) },
                modifier = Modifier.clickable(enabled = konto.code != null) { dialog = CODE },
            )
            ListItem(
                headlineContent = { Text("Konto vom alten Handy holen") },
                leadingContent = { Icon(KontoSymbole.Wolke, contentDescription = null) },
                modifier = Modifier.clickable { onWillkommen(Schritt.WIEDERHERSTELLEN) },
            )
            ListItem(
                headlineContent = { Text("Konto und Daten löschen", color = MaterialTheme.colorScheme.error) },
                supportingContent = { Text("Löscht alles von dir auf dem Server.") },
                leadingContent = { Icon(KontoSymbole.Loeschen, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                modifier = Modifier.clickable { dialog = LOESCHEN },
            )
            Ueberschrift("Über")
            ListItem(
                headlineContent = { Text("FamilienZeit") },
                supportingContent = { Text("Der Familienkalender von gamingdoodz") },
            )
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
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 4.dp),
    )
}

private const val NAME = "name"
private const val CODE = "code"
private const val LOESCHEN = "loeschen"

@Composable
private fun KontoDialoge(konto: Konto, dialog: String?, onSchliessen: () -> Unit) {
    val context = LocalContext.current
    when (dialog) {
        NAME -> {
            val a = rememberAktion()
            NameAendern(
                titel = "Dein Name",
                alt = konto.name,
                aktion = a,
                onSpeichern = { neu -> a.starte(onSchliessen) { konto.nameAendern(neu) } },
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
                text = if (konto.istErsteller) {
                    "Du hast ${konto.familienName} gegründet. Die ganze Familie mit allen Terminen wird für alle gelöscht. " +
                        "Das lässt sich nicht rückgängig machen."
                } else {
                    "Dein Konto wird vom Server gelöscht. Das lässt sich nicht rückgängig machen."
                },
                knopf = "Endgültig löschen",
                aktion = a,
                symbol = KontoSymbole.Loeschen,
                onJa = { a.starte(onSchliessen) { konto.kontoLoeschen() } },
                onAbbrechen = onSchliessen,
            )
        }
    }
}
