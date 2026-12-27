package de.gamingdoodz.familienzeit.ui.einstellungen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.gamingdoodz.familienzeit.FamilienZeit
import de.gamingdoodz.familienzeit.ui.konto.Bild
import de.gamingdoodz.familienzeit.ui.konto.KONTO_HOLEN
import kotlinx.coroutines.CancellationException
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
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Einstellungen → Konto und Geräte: Name, alle Handys mit diesem Konto (gleich sichtbar, ohne Unterseite),
 * Wiederherstellungscode, Konto löschen. Ein verlorenes oder weitergegebenes Handy lässt sich hier abmelden. Danach gibt
 * es gleich einen neuen Wiederherstellungscode (den alten kannte das Handy), und die Familie wechselt beim nächsten
 * Abgleich den Schlüssel.
 */
@Composable
internal fun KontoSeite(
    konto: Konto,
    onName: () -> Unit,
    onCode: () -> Unit,
    onVerbinden: () -> Unit,
    onHolen: () -> Unit,
    onDiesesAbmelden: () -> Unit,
    onLoeschen: () -> Unit,
    gruppe: @Composable (@Composable ColumnScope.() -> Unit) -> Unit,
    ueberschrift: @Composable (String) -> Unit,
) {
    val context = LocalContext.current
    // Geräte und Code gehören zum Hauptkonto (die weiteren Familien auf einem Handy hängen daran)
    val haupt = (context.applicationContext as FamilienZeit).familien.haupt
    var geraete by remember { mutableStateOf<List<Geraet>?>(null) }
    var fehler by remember { mutableStateOf<String?>(null) }
    var stand by remember { mutableIntStateOf(0) }
    var abmelden by remember { mutableStateOf<Geraet?>(null) }
    var neuerCodeFragen by remember { mutableStateOf(false) }
    var neuerCode by remember { mutableStateOf<String?>(null) }
    var codeFehler by remember { mutableStateOf<String?>(null) }
    var verloren by remember { mutableStateOf(false) }
    LaunchedEffect(stand, haupt.nutzerId) {
        fehler = null
        // Noch kein Konto (nur umgesehen): es gibt nur dieses Handy, nichts zu laden
        if (haupt.nutzerId == null) {
            geraete = emptyList()
            return@LaunchedEffect
        }
        try {
            geraete = haupt.geraeteLaden()
        } catch (e: CancellationException) {
            throw e
        } catch (e: ServerFehler) {
            fehler = e.message
        } catch (e: Exception) {
            fehler = "Das hat nicht geklappt."
        }
    }
    KontoInhalt(
        name = konto.name,
        bildSchluessel = konto.nutzerId ?: "ich",
        geraete = mitDiesemHandy(geraete.orEmpty(), haupt.geraetName),
        laedt = geraete == null && fehler == null,
        fehler = fehler,
        code = when {
            haupt.codeVeraltet -> CodeLage.VERALTET
            haupt.code != null -> CodeLage.DA
            else -> CodeLage.FEHLT
        },
        codeFehler = codeFehler,
        onName = onName,
        onAbmelden = { if (it.diesesHandy) onDiesesAbmelden() else abmelden = it },
        onNochmal = { stand++ },
        onVerbinden = onVerbinden,
        onHolen = onHolen,
        onVerloren = { verloren = true },
        onCode = onCode,
        onNeuerCode = { neuerCodeFragen = true },
        onLoeschen = onLoeschen,
        gruppe = gruppe,
        ueberschrift = ueberschrift,
        sperreFehlt = sperreFehlt(),
        onSperre = { sperreEinrichten(context) },
    )
    abmelden?.let { g ->
        val a = rememberAktion()
        Bestaetigen(
            titel = "„${g.name}“ abmelden?",
            text = "Dieses Handy kommt danach nicht mehr an deinen Kalender. Sobald es Internet hat, löscht FamilienZeit dort alles.\n\n" +
                "Zur Sicherheit bekommst du gleich einen neuen Wiederherstellungscode.",
            knopf = "Abmelden",
            aktion = a,
            symbol = KontoSymbole.Verlassen,
            onJa = {
                a.starte({ abmelden = null; stand++ }) {
                    haupt.geraetAbmelden(g)
                    codeFehler = null
                    if (!haupt.codeVeraltet) {
                        try {
                            neuerCode = haupt.codeErneuern()
                        } catch (e: Exception) {
                            codeFehler = "Abgemeldet. Der neue Code hat noch nicht geklappt: bitte „Neuen Code erstellen“ tippen."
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
                    neuerCode = haupt.codeErneuern()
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
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Der alte Code gilt ab jetzt nicht mehr.", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                    CodeKarte(code, onKopieren = { kopieren(context, code, geheim = true) })
                }
            },
            confirmButton = { TextButton(onClick = { neuerCode = null }) { KnopfText("Aufgeschrieben") } },
        )
    }
    if (verloren) {
        AlertDialog(
            onDismissRequest = { verloren = false },
            icon = { Icon(Symbole.Handy, contentDescription = null) },
            title = { Text("Handy verloren oder kaputt?") },
            text = {
                Text(
                    "Du hast noch ein anderes Handy mit FamilienZeit: Tippe dort hier in der Liste beim verlorenen auf „Abmelden“.\n\n" +
                        "Es war dein einziges: Wähle auf dem neuen Handy „Ich nutze FamilienZeit schon“ und gib deinen " +
                        "Wiederherstellungscode ein. Dann melde hier das alte ab.\n\n" +
                        "FamilienZeit löscht auf dem verlorenen Handy alles, sobald es Internet hat. Bis dahin schützt es die Bildschirmsperre.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = { verloren = false }) { KnopfText("Verstanden") } },
        )
    }
}

/** Gibt es den Wiederherstellungscode auf diesem Handy? VERALTET: auf einem anderen Handy erneuert. */
internal enum class CodeLage { FEHLT, DA, VERALTET }

/** Dieses Handy steht immer in der Liste, auch ohne Internet oder bevor der Server es kennt. */
internal fun mitDiesemHandy(geraete: List<Geraet>, name: String): List<Geraet> =
    if (geraete.any { it.diesesHandy }) geraete else listOf(Geraet("", name, "", true)) + geraete

/** Inhalt ohne Server (auch für die Bilder und die Prüfung der Barrierefreiheit). */
@Composable
internal fun KontoInhalt(
    name: String,
    bildSchluessel: String,
    geraete: List<Geraet>,
    laedt: Boolean,
    fehler: String?,
    code: CodeLage,
    codeFehler: String?,
    onName: () -> Unit,
    onAbmelden: (Geraet) -> Unit,
    onNochmal: () -> Unit,
    onVerbinden: () -> Unit,
    onHolen: () -> Unit,
    onVerloren: () -> Unit,
    onCode: () -> Unit,
    onNeuerCode: () -> Unit,
    onLoeschen: () -> Unit,
    gruppe: @Composable (@Composable ColumnScope.() -> Unit) -> Unit,
    ueberschrift: @Composable (String) -> Unit,
    sperreFehlt: Boolean = false,
    onSperre: () -> Unit = {},
) {
    val farblos = ListItemDefaults.colors(containerColor = Color.Transparent)
    val grau = MaterialTheme.colorScheme.onSurfaceVariant
    gruppe {
        ListItem(
            colors = farblos,
            headlineContent = { Text("Dein Name") },
            supportingContent = { Text(name.ifBlank { "Noch kein Name" }) },
            leadingContent = { Bild(name.ifBlank { "?" }, bildSchluessel, 40.dp) },
            trailingContent = { Icon(KontoSymbole.Bearbeiten, contentDescription = null) },
            modifier = Modifier.clickable(role = Role.Button, onClick = onName).padding(top = 6.dp),
        )
    }
    gruppe {
        ueberschrift("Meine Geräte")
        geraete.forEach { g ->
            ListItem(
                colors = farblos,
                headlineContent = { Text(g.name) },
                supportingContent = { Text(if (g.diesesHandy) "Dieses Handy" else "Zuletzt ${zuletztText(g.zuletzt)}") },
                leadingContent = { Kachel(Symbole.Handy) },
                trailingContent = {
                    TextButton(onClick = { onAbmelden(g) }, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "${g.name} abmelden" }) {
                        KnopfText("Abmelden", maxLines = 1, softWrap = false)
                    }
                },
            )
        }
        if (laedt) Text("Weitere Geräte werden geladen …", color = grau, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        if (fehler != null) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("Weitere Geräte sind gerade nicht zu sehen. $fehler", color = grau, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onNochmal, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Nochmal versuchen") }
            }
        }
        KontoZeile(
            KontoSymbole.QrCode,
            "Weiteres Gerät verbinden",
            if (code == CodeLage.DA) "Zeigt hier einen QR-Code" else "Geht, sobald dein Code da ist",
            an = code == CodeLage.DA,
            onClick = onVerbinden,
        )
        KontoZeile(KontoSymbole.Scannen, KONTO_HOLEN, "Scannt dessen QR-Code", onClick = onHolen)
        KontoZeile(Symbole.Info, "Handy verloren oder kaputt?", "Was du jetzt tun kannst", onClick = onVerloren)
    }
    gruppe {
        ueberschrift("Wiederherstellungscode")
        when (code) {
            CodeLage.DA -> {
                KontoZeile(KontoSymbole.Schluessel, "Code ansehen", "Falls dein Handy weg ist. Am besten aufschreiben.", onClick = onCode)
                KontoZeile(KontoSymbole.Neu, "Neuen Code erstellen", "Falls ihn jemand kennt", onClick = onNeuerCode)
            }
            CodeLage.VERALTET ->
                KontoZeile(KontoSymbole.Schluessel, "Neuen Code eingeben", "Dein Code wurde auf einem anderen Handy erneuert", onClick = onHolen)
            CodeLage.FEHLT ->
                KontoZeile(KontoSymbole.Schluessel, "Code ansehen", "Wird angelegt, sobald Internet da ist", an = false, onClick = onCode)
        }
        // Auch auf Handys ohne Google richtig: dort gibt es nie eine Android-Sicherung, der Code ist der einzige Weg zurück
        if (sperreFehlt) {
            KontoZeile(
                Symbole.Schloss,
                "Keine Bildschirmsperre gefunden",
                "Ohne sie sichert Android die App nicht mit. Dann hilft auf einem neuen Handy nur dieser Code.",
                onClick = onSperre,
            )
        }
        codeFehler?.let { Column(Modifier.padding(horizontal = 16.dp)) { FehlerText(it) } }
    }
    gruppe {
        ListItem(
            colors = farblos,
            headlineContent = { Text("Konto und Daten löschen", color = MaterialTheme.colorScheme.error) },
            supportingContent = { Text("Überall und endgültig") },
            leadingContent = { Kachel(KontoSymbole.Loeschen, warnung = true) },
            modifier = Modifier.clickable(role = Role.Button, onClick = onLoeschen).padding(top = 6.dp),
        )
    }
}

@Composable
private fun KontoZeile(symbol: ImageVector, titel: String, text: String, an: Boolean = true, onClick: () -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(titel) },
        supportingContent = { Text(text) },
        leadingContent = { Kachel(symbol) },
        trailingContent = { if (an) Icon(Symbole.Weiter, contentDescription = null) },
        modifier = Modifier.clickable(enabled = an, role = Role.Button, onClick = onClick),
    )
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
