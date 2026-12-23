package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.konto.Geraet
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.ServerFehler
import de.gamingdoodz.familienzeit.ui.konto.Bestaetigen
import de.gamingdoodz.familienzeit.ui.konto.CodeKarte
import de.gamingdoodz.familienzeit.ui.konto.FehlerText
import de.gamingdoodz.familienzeit.ui.konto.KontoSymbole
import de.gamingdoodz.familienzeit.ui.konto.kopieren
import de.gamingdoodz.familienzeit.ui.konto.rememberAktion
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Einstellungen → Konto → Meine Geräte: alle Handys mit diesem Konto. Ein verlorenes oder weitergegebenes Handy lässt
 * sich hier abmelden. Danach gibt es gleich einen neuen Wiederherstellungscode (den alten kannte das Handy), und die
 * Familie wechselt beim nächsten Abgleich den Schlüssel.
 */
@Composable
internal fun MeineGeraeteSeite(
    konto: Konto,
    onCodeEingeben: () -> Unit,
    gruppe: @Composable (@Composable ColumnScope.() -> Unit) -> Unit,
    ueberschrift: @Composable (String) -> Unit,
) {
    val context = LocalContext.current
    var geraete by remember { mutableStateOf<List<Geraet>?>(null) }
    var fehler by remember { mutableStateOf<String?>(null) }
    var stand by remember { mutableStateOf(0) }
    var abmelden by remember { mutableStateOf<Geraet?>(null) }
    var neuerCodeFragen by remember { mutableStateOf(false) }
    var neuerCode by remember { mutableStateOf<String?>(null) }
    var codeFehler by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(stand) {
        fehler = null
        try {
            geraete = konto.geraeteLaden()
        } catch (e: ServerFehler) {
            fehler = e.message
        } catch (e: Exception) {
            fehler = "Das hat nicht geklappt."
        }
    }
    MeineGeraeteInhalt(
        geraete = geraete,
        fehler = fehler,
        codeVeraltet = konto.codeVeraltet,
        codeFehler = codeFehler,
        onAbmelden = { abmelden = it },
        onNeuerCode = { neuerCodeFragen = true },
        onCodeEingeben = onCodeEingeben,
        gruppe = gruppe,
        ueberschrift = ueberschrift,
    )
    abmelden?.let { g ->
        val a = rememberAktion()
        Bestaetigen(
            titel = "„${g.name}“ abmelden?",
            text = "Dieses Handy kommt danach nicht mehr an deinen Kalender. Sobald es Internet hat, löscht FamilienZeit dort alles. " +
                "Zur Sicherheit bekommst du gleich einen neuen Wiederherstellungscode, und deine Familie bekommt einen neuen Schlüssel.",
            knopf = "Abmelden",
            aktion = a,
            symbol = KontoSymbole.Verlassen,
            onJa = {
                a.starte({ abmelden = null; stand++ }) {
                    konto.geraetAbmelden(g)
                    codeFehler = null
                    if (!konto.codeVeraltet) {
                        try {
                            neuerCode = konto.codeErneuern()
                        } catch (e: Exception) {
                            codeFehler = "Abgemeldet. Der neue Code hat noch nicht geklappt: bitte unten „Neuen Code erstellen“ tippen."
                        }
                    }
                }
            },
            onAbbrechen = { abmelden = null },
        )
    }
    if (neuerCodeFragen) {
        val a = rememberAktion()
        Bestaetigen(
            titel = "Neuen Code erstellen?",
            text = "Dein bisheriger Wiederherstellungscode gilt danach nirgends mehr. Deine Handys bleiben angemeldet. " +
                "Schreib dir den neuen Code gleich auf.",
            knopf = "Neuer Code",
            aktion = a,
            symbol = KontoSymbole.Schluessel,
            gefaehrlich = false,
            onJa = {
                a.starte({ neuerCodeFragen = false }) {
                    neuerCode = konto.codeErneuern()
                    codeFehler = null
                }
            },
            onAbbrechen = { neuerCodeFragen = false },
        )
    }
    neuerCode?.let { code ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Dein neuer Code") },
            text = {
                Column {
                    Text("Der alte Code gilt ab jetzt nicht mehr.", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                    CodeKarte(code, onKopieren = { kopieren(context, code, geheim = true) })
                }
            },
            confirmButton = { TextButton(onClick = { neuerCode = null }) { KnopfText("Aufgeschrieben") } },
        )
    }
}

/** Inhalt ohne Server (auch für die Prüfung der Barrierefreiheit). [geraete] null = lädt noch. */
@Composable
internal fun MeineGeraeteInhalt(
    geraete: List<Geraet>?,
    fehler: String?,
    codeVeraltet: Boolean,
    codeFehler: String?,
    onAbmelden: (Geraet) -> Unit,
    onNeuerCode: () -> Unit,
    onCodeEingeben: () -> Unit,
    gruppe: @Composable (@Composable ColumnScope.() -> Unit) -> Unit,
    ueberschrift: @Composable (String) -> Unit,
) {
    val farblos = ListItemDefaults.colors(containerColor = Color.Transparent)
    gruppe {
        ueberschrift("Deine Handys")
        when {
            fehler != null && geraete == null -> Text(fehler, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            geraete == null -> Text("Wird geladen …", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            geraete.isEmpty() -> Text("Noch keine Handys eingetragen.", modifier = Modifier.padding(16.dp))
            else -> geraete.forEach { g ->
                ListItem(
                    colors = farblos,
                    headlineContent = { Text(g.name) },
                    supportingContent = { Text(if (g.diesesHandy) "Dieses Handy" else "Zuletzt da: ${zuletztText(g.zuletzt)}") },
                    leadingContent = { Kachel(Symbole.Handy) },
                    trailingContent = if (g.diesesHandy) null else {
                        {
                            TextButton(onClick = { onAbmelden(g) }) {
                                KnopfText("Abmelden", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    },
                )
            }
        }
        Text(
            "Handys mit einer älteren App-Version erscheinen hier erst nach dem Update. " +
                "Dieses Handy selbst trennst du unter Konto → „Dieses Handy trennen“.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp),
        )
    }
    gruppe {
        ueberschrift("Wiederherstellungscode")
        if (codeVeraltet) {
            ListItem(
                colors = farblos,
                headlineContent = { Text("Neuen Code hier eingeben") },
                supportingContent = { Text("Dein Code wurde auf einem anderen Handy erneuert. Der alte gilt nicht mehr.") },
                leadingContent = { Kachel(KontoSymbole.Schluessel) },
                modifier = Modifier.clickable(onClick = onCodeEingeben),
            )
        } else {
            ListItem(
                colors = farblos,
                headlineContent = { Text("Neuen Code erstellen") },
                supportingContent = { Text("Wenn jemand deinen Code kennt oder ein Handy weg ist. Der alte gilt dann nicht mehr.") },
                leadingContent = { Kachel(KontoSymbole.Schluessel) },
                modifier = Modifier.clickable(onClick = onNeuerCode),
            )
        }
        codeFehler?.let { Column(Modifier.padding(horizontal = 16.dp)) { FehlerText(it) } }
    }
    gruppe {
        ueberschrift("Handy verloren oder kaputt?")
        Text(
            "Hast du noch ein anderes Handy mit FamilienZeit: dort hier das verlorene abmelden. " +
                "Ist es dein einziges: auf einem neuen Handy „Ich nutze FamilienZeit schon“ wählen, den Wiederherstellungscode " +
                "eingeben und dann hier das alte abmelden.\n\n" +
                "Was schon auf dem verlorenen Handy war, bleibt dort, solange es kein Internet hat. Die Bildschirmsperre schützt es. " +
                "Sobald es wieder online ist, löscht FamilienZeit dort alles.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
        )
    }
}

/** „heute, 14:20“, „gestern, 9:05“ oder „3. Dezember 2026“. Zeit vom Server (PocketBase, UTC). */
internal fun zuletztText(zeit: String, heute: LocalDate = LocalDate.now()): String {
    val wann = runCatching { Instant.parse(zeit.trim().replace(' ', 'T')).atZone(ZoneId.systemDefault()) }.getOrNull() ?: return "unbekannt"
    val uhr = wann.format(DateTimeFormatter.ofPattern("H:mm"))
    return when (wann.toLocalDate()) {
        heute -> "heute, $uhr"
        heute.minusDays(1) -> "gestern, $uhr"
        else -> wann.format(DateTimeFormatter.ofPattern("d. MMMM yyyy", java.util.Locale.GERMAN))
    }
}
