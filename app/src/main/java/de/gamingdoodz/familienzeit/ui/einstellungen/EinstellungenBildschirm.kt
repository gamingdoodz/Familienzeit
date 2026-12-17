package de.gamingdoodz.familienzeit.ui.einstellungen

import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.semantics.Role
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.ui.kalender.Ansicht
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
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
import de.gamingdoodz.familienzeit.FamilienZeit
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

/** Unterseiten der Einstellungen. Die Übersicht zeigt nur wenige, klar benannte Einträge. */
internal enum class Seite(val titel: String) {
    AUSSEHEN("Design und Aussehen"),
    KALENDER("Kalender"),
    BENACHRICHTIGUNGEN("Benachrichtigungen"),
    FUNKTIONEN("Funktionen"),
    KINDER("Kinder und Wand"),
    KONTO("Konto"),
}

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
    onMuell: () -> Unit = {},
) {
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    var seite by rememberSaveable { mutableStateOf<Seite?>(null) }
    // Zurück-Taste: erst von der Unterseite zur Übersicht
    BackHandler(enabled = seite != null) { seite = null }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(seite?.titel ?: "Einstellungen", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = {
                    IconButton(onClick = { if (seite != null) seite = null else onZurueck() }) {
                        Icon(Symbole.Zurueck, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innen ->
        AnimatedContent(
            targetState = seite,
            transitionSpec = {
                val hin = targetState != null
                (fadeIn(Bewegung.weich()) + slideInHorizontally(Bewegung.weich()) { if (hin) it / 5 else -it / 5 })
                    .togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2)))
            },
            label = "Seite",
            modifier = Modifier.padding(innen),
        ) { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(4.dp))
                when (s) {
                    null -> Uebersicht(einstellungen, konto, papierkorb, vorlagen, onPapierkorb, onVorlagen, onDaten, onGoogle, onMuell) { seite = it }
                    Seite.AUSSEHEN -> Gruppe { AussehenEinstellungen(einstellungen) }
                    Seite.KALENDER -> {
                        Gruppe { KalenderEinstellungen(einstellungen) { Ueberschrift(it) } }
                        Gruppe { CountdownEinstellungen(einstellungen) { Ueberschrift(it) } }
                        Gruppe { FeiertagsEinstellungen(einstellungen, konto) { Ueberschrift(it) } }
                    }
                    Seite.BENACHRICHTIGUNGEN -> Gruppe { BenachrichtigungsEinstellungen(einstellungen) { Ueberschrift(it) } }
                    Seite.FUNKTIONEN -> Gruppe { FunktionsEinstellungen(einstellungen) { Ueberschrift(it) } }
                    Seite.KINDER -> {
                        Gruppe { WandEinstellungen(einstellungen, onWand) { Ueberschrift(it) } }
                        Gruppe { KinderEinstellungen(einstellungen, onKinder) { Ueberschrift(it) } }
                    }
                    Seite.KONTO -> Gruppe { KontoEinstellungen(konto, onWillkommen) { dialog = it } }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    KontoDialoge(konto, dialog) { dialog = null }
}

/** Startseite der Einstellungen: oben das eigene Konto, darunter drei Gruppen mit je wenigen Einträgen. */
@Composable
private fun Uebersicht(
    einstellungen: Einstellungen,
    konto: Konto,
    papierkorb: Int,
    vorlagen: Int,
    onPapierkorb: () -> Unit,
    onVorlagen: () -> Unit,
    onDaten: () -> Unit,
    onGoogle: () -> Unit,
    onMuell: () -> Unit,
    onSeite: (Seite) -> Unit,
) {
    // Konto als Kopf-Karte: Name und Bild, Tippen öffnet Konto und Wiederherstellungscode
    Gruppe {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { Text(konto.name.ifBlank { "Dein Konto" }, style = MaterialTheme.typography.titleMedium) },
            supportingContent = { Text("Name und Wiederherstellungscode") },
            leadingContent = { Bild(konto.name.ifBlank { "?" }, konto.nutzerId ?: "ich", 48.dp) },
            trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
            modifier = Modifier.padding(top = 6.dp).clickable(role = Role.Button) { onSeite(Seite.KONTO) },
        )
    }
    Gruppe {
        Ueberschrift("Allgemein")
        Eintrag(Symbole.Sonne, "Design und Aussehen", "Design ${einstellungen.design.titel} · ${einstellungen.darstellung.titel} · Schrift ${einstellungen.schrift.titel}") { onSeite(Seite.AUSSEHEN) }
        val start = Ansicht.entries.firstOrNull { it.name == einstellungen.startAnsicht }?.titel ?: "Woche"
        val wochenstart = if (einstellungen.wochenstart == java.time.DayOfWeek.SUNDAY) "Sonntag" else "Montag"
        Eintrag(Symbole.Kalender, "Kalender", "$start · ab $wochenstart · Feiertage") { onSeite(Seite.KALENDER) }
        val glocke = when {
            !einstellungen.erinnerungen && !einstellungen.aenderungen && !einstellungen.morgen && !einstellungen.abend -> "Alles aus"
            einstellungen.ruhe -> "Ruhezeit an"
            else -> "Erinnerungen und Hinweise"
        }
        Eintrag(Symbole.Glocke, "Benachrichtigungen", glocke) { onSeite(Seite.BENACHRICHTIGUNGEN) }
    }
    Gruppe {
        Ueberschrift("Familie")
        val an = einstellungen.funktionen.size
        Eintrag(Symbole.Listen, "Funktionen", if (an == Funktion.entries.size) "Alle an" else "$an von ${Funktion.entries.size} an") { onSeite(Seite.FUNKTIONEN) }
        Eintrag(Symbole.Wand, "Kinder und Wand", "Kinderansicht, Wandmodus") { onSeite(Seite.KINDER) }
        KinderschutzEinstellungen(konto) {}
    }
    Gruppe {
        Ueberschrift("Termine und Daten")
        Eintrag(
            Symbole.Vorlage,
            "Vorlagen",
            when (vorlagen) {
                0 -> "Häufige Termine mit einem Tipp"
                1 -> "1 Vorlage"
                else -> "$vorlagen Vorlagen"
            },
            onVorlagen,
        )
        Eintrag(
            Symbole.Loeschen,
            "Papierkorb",
            when (papierkorb) {
                0 -> "Leer"
                1 -> "1 gelöschter Termin"
                else -> "$papierkorb gelöschte Termine"
            },
            onPapierkorb,
        )
        val muell = (LocalContext.current.applicationContext as? FamilienZeit)?.muell?.einrichtung
        Eintrag(Symbole.Muell, "Müllkalender", muell?.quelle?.adresse ?: "Abholtermine automatisch eintragen", onMuell)
        Eintrag(Symbole.Wiederholen, "Import, Export und Sicherung", "Umziehen und sichern", onDaten)
        Eintrag(Symbole.Heute, "Google Kalender und Abo", "Für Assistant, Alexa, Auto", onGoogle)
    }
    Gruppe {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { Text("FamilienZeit") },
            supportingContent = { Text("Der Familienkalender von gamingdoodz\nSymbole: Phosphor Icons (MIT) · Schriften: Nunito, Fredoka, Inter (SIL OFL)") },
            leadingContent = { Kachel(Symbole.Herz) },
            modifier = Modifier.padding(top = 6.dp),
        )
        Fehlerbericht()
    }
}

/** Eine Zeile der Übersicht: Symbol, Titel, kurzer Stand, Pfeil. */
@Composable
private fun Eintrag(symbol: ImageVector, titel: String, text: String, onClick: () -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(titel) },
        supportingContent = { Text(text) },
        leadingContent = { Kachel(symbol) },
        trailingContent = { Icon(Symbole.Weiter, contentDescription = null) },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
private fun AussehenEinstellungen(einstellungen: Einstellungen) {
    Ueberschrift("Design")
    DesignWahl(einstellungen)
    Ueberschrift("Hell oder dunkel")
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
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Mehr Kontrast") },
        supportingContent = { Text("Graue Texte und Ränder werden dunkler und damit leichter zu lesen.") },
        trailingContent = { Switch(checked = einstellungen.mehrKontrast, onCheckedChange = null) },
        modifier = Modifier.schalterZeile(einstellungen.mehrKontrast, einstellungen::setzeMehrKontrast),
    )
    if (hintergrundFarbenMoeglich) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { Text("Farben vom Hintergrundbild") },
            supportingContent = { Text("Die App übernimmt die Farben deines Handys statt der Farben des Designs.") },
            trailingContent = { Switch(checked = einstellungen.hintergrundFarben, onCheckedChange = null) },
            modifier = Modifier.schalterZeile(einstellungen.hintergrundFarben, einstellungen::setzeHintergrundFarben),
        )
    }
}

@Composable
private fun KontoEinstellungen(konto: Konto, onWillkommen: (Schritt) -> Unit, onDialog: (String) -> Unit) {
    Ueberschrift("Dein Konto")
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Dein Name") },
        supportingContent = { Text(konto.name.ifBlank { "Noch kein Name" }) },
        leadingContent = { Bild(konto.name.ifBlank { "?" }, konto.nutzerId ?: "ich", 40.dp) },
        trailingContent = { Icon(KontoSymbole.Bearbeiten, contentDescription = null) },
        modifier = Modifier.clickable { onDialog(NAME) },
    )
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Wiederherstellungscode") },
        supportingContent = {
            Text(if (konto.code != null) "Damit holst du dein Konto auf ein neues Handy." else "Wird angelegt, sobald Internet da ist.")
        },
        leadingContent = { Kachel(KontoSymbole.Schluessel) },
        modifier = Modifier.clickable(enabled = konto.code != null) { onDialog(CODE) },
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
        modifier = Modifier.clickable { onDialog(LOESCHEN) },
    )
}

@Composable
private fun Ueberschrift(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 2.dp).semantics { heading() },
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
