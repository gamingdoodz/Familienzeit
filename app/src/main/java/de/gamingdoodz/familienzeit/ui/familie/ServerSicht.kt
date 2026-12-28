package de.gamingdoodz.familienzeit.ui.familie

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.BuildConfig
import de.gamingdoodz.familienzeit.konto.Tresor
import de.gamingdoodz.familienzeit.ui.einstellungen.Gruppe
import de.gamingdoodz.familienzeit.ui.einstellungen.Kachel
import de.gamingdoodz.familienzeit.ui.symbole.Symbole

internal const val SERVER_SICHT_TITEL = "Was sieht der Server?"

/** Kurzer Stand der Verschlüsselung (Zeile unter Familie). */
internal fun verschluesselungKurz(stand: Tresor.Stand?): String = when (stand) {
    Tresor.Stand.BEREIT -> "Ende-zu-Ende verschlüsselt"
    Tresor.Stand.WARTET -> "Verschlüsselt, Schlüssel kommt noch"
    else -> "Noch nicht verschlüsselt"
}

/**
 * „Was sieht der Server?“: in einfachen Worten, was dort verschlüsselt und was lesbar liegt.
 * Muss zu daten/Geheimfelder.kt und zur Datenschutzerklärung (server/pb_hooks/datenschutz.js) passen.
 * Solange die Familie noch nicht verschlüsselt ist ([Tresor.Stand.OFFEN]), steht das ganz oben.
 * [stufe] kommt aus [Tresor.stufe]: Erst ab 2 sind auch Personen, Fälligkeiten und wer etwas eingetragen hat verschlüsselt.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerSichtBildschirm(stand: Tresor.Stand?, stufe: Int = 1, onZurueck: () -> Unit) {
    val context = LocalContext.current
    val verschluesselt = stand == Tresor.Stand.BEREIT || stand == Tresor.Stand.WARTET
    val alles = verschluesselt && stufe >= 2
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(SERVER_SICHT_TITEL, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
            )
        },
    ) { innen ->
        Column(Modifier.padding(innen).fillMaxSize().verticalScroll(rememberScrollState())) {
            Text(
                "Der Server gleicht euren Kalender zwischen euren Geräten ab. Andere Familien sehen nichts davon.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            if (!verschluesselt) {
                Hinweis(
                    "Noch nicht verschlüsselt",
                    "Im Moment kann der Server alles lesen, was ihr eintragt. Die Verschlüsselung startet von selbst, " +
                        "sobald alle in der Familie die neueste FamilienZeit geöffnet haben.",
                )
            } else if (stand == Tresor.Stand.WARTET) {
                Hinweis(
                    "Schlüssel kommt noch",
                    "Dieses Gerät bekommt ihn, sobald jemand aus der Familie FamilienZeit öffnet.",
                )
            }
            Karte(
                Symbole.Schloss,
                if (verschluesselt) "Nicht lesbar" else "Danach nicht mehr lesbar",
                "Verschlüsselt. Den Schlüssel haben nur eure Geräte.",
            ) {
                Punkt("Termine: Titel, Zeit, Ort und Notiz")
                Punkt("Was auf der Einkaufsliste, bei Aufgaben, im Essensplan und in den Infos steht")
                Punkt("Personen: Name im Kalender, Geburtstag und Foto")
                if (alles) SpaeterVerschluesselt()
            }
            if (!alles) {
                Karte(
                    Symbole.Schloss,
                    "Noch lesbar, bald verschlüsselt",
                    "Startet von selbst, etwa zwei Tage nachdem alle in der Familie die neueste FamilienZeit haben.",
                ) { SpaeterVerschluesselt() }
            }
            Karte(
                Symbole.Info,
                if (verschluesselt) "Lesbar" else "Bleibt lesbar",
                "Damit Einladungen und Abgleich funktionieren.",
            ) {
                Punkt("Familienname, eure Kontonamen und wer dazugehört")
                Punkt("Bundesland, Farben und wie lange ihr alte Termine behaltet")
                Punkt("Namen eurer Geräte und wann sie zuletzt da waren")
                Punkt("Wer einen Termin sehen darf, wenn ihr das einschränkt")
                Punkt("Sterne, was erledigt ist und welches Kind etwas abgehakt hat, aber nicht, was es war")
                Punkt("Wann zuletzt etwas geändert wurde, aber nicht, was")
            }
            Karte(Symbole.Schluessel, "Wo wird auf- und zugeschlossen?", null) {
                Punkt("Auf dem Handy: Hier werden eure Daten verschlüsselt, bevor sie losgehen, und hier wieder lesbar gemacht.")
                Punkt("Auf dem Server: Dort liegen sie nur verschlüsselt. Der Server hat keinen Schlüssel dafür.")
                Punkt("Im Browser und an der Wand: genauso wie auf dem Handy. Erst der Browser, den ihr selbst verbunden habt, macht sie lesbar.")
            }
            Karte(Symbole.Link, "Abo-Link für andere Kalender", null) {
                Punkt("Gibt es nur, wenn jemand von euch einen einschaltet.")
                Punkt("Auch dafür liegen die Termine verschlüsselt auf dem Server. Der Schlüssel steckt im Link, der Server speichert ihn nicht.")
                Punkt("Holt ein Kalender die Termine ab, schließt der Server sie dafür kurz auf und vergisst sie gleich wieder.")
                Punkt("Wer den Link hat, kann diese Termine lesen. Jeder Link lässt sich einzeln abschalten.")
                Punkt("Links von früher stellt die App von selbst um.")
            }
            Karte(Symbole.Info, "Was niemand versprechen kann", null) {
                Punkt("Wer ein entsperrtes Handy von euch in der Hand hat, sieht den Kalender.")
                Punkt("Kommt jemand neu dazu, sagt euch die App Bescheid. Kennt ihr den Namen nicht, entfernt ihn unter Familie.")
                Punkt("Ganz unangreifbar ist kein Server. Wer dort einbricht, findet aber nur Verschlüsseltes und das, was oben unter „Lesbar“ steht.")
            }
            TextButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("${BuildConfig.SERVER.trimEnd('/')}/datenschutz")))
                    }
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).heightIn(min = 48.dp),
            ) { KnopfText("Alles genau in der Datenschutzerklärung") }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Was erst mit Stufe 2 verschlüsselt ist (BUENDEL2 in daten/Geheimfelder.kt). */
@Composable
private fun SpaeterVerschluesselt() {
    Punkt("Welche Personen zu einem Termin oder einer Aufgabe gehören, wer bringt und wer abholt")
    Punkt("Wann etwas fällig, geplant oder erledigt ist")
    Punkt("Wer etwas eingetragen oder geändert hat")
}

@Composable
private fun Hinweis(titel: String, text: String) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(Symbole.Schluessel, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(titel, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Karte(symbol: ImageVector, titel: String, text: String?, inhalt: @Composable ColumnScope.() -> Unit) {
    Gruppe {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
            Kachel(symbol)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(titel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        inhalt()
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun Punkt(text: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text("•", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}
