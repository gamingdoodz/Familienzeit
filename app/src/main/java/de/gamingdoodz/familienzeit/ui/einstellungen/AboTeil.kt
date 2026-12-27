package de.gamingdoodz.familienzeit.ui.einstellungen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Abo
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.daten.wann
import de.gamingdoodz.familienzeit.ui.konto.KontoSymbole
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.PersonChip
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Was sich mit Abo-Links tun lässt. */
class AboAktionen(
    val anlegen: (person: String, name: String, bis: Instant?) -> Unit = { _, _, _ -> },
    val erneuern: (Abo.Link) -> Unit = {},
    val ablauf: (Abo.Link, Instant?) -> Unit = { _, _ -> },
    val sperren: (Abo.Link) -> Unit = {},
)

/** Wie lange ein Abo-Link gilt. */
private enum class Dauer(val titel: String) {
    MONAT("1 Monat"), JAHR("1 Jahr"), OHNE("Ohne Ende");

    fun bis(heute: LocalDate = LocalDate.now()): Instant? = when (this) {
        MONAT -> heute.plusMonths(1)
        JAHR -> heute.plusYears(1)
        OHNE -> null
    }?.plusDays(1)?.atStartOfDay(ZoneId.systemDefault())?.toInstant() // der letzte Tag gilt noch ganz
}

private val datum = DateTimeFormatter.ofPattern("d. MMMM yyyy", Zeitraum.DEUTSCH)

private fun gueltig(link: Abo.Link): String {
    val bis = link.bis ?: return "Gilt ohne Ende"
    val tag = datum.format(bis.minusSeconds(1).atZone(ZoneId.systemDefault()))
    return if (link.abgelaufen()) "Abgelaufen seit $tag" else "Gilt bis $tag"
}

/** Meine Abo-Links als Karten, darunter ein neuer für die Familie oder eine Person. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AboTeil(
    personenListe: List<Person>,
    mitFamilie: Boolean,
    abos: List<Abo.Link>?,
    fehler: String?,
    laeuft: Boolean,
    aktionen: AboAktionen,
    onKopieren: (String) -> Unit,
    onTeilen: (String) -> Unit,
    onBeiGoogle: (String) -> Unit,
) {
    val schema = MaterialTheme.colorScheme
    var wer by remember { mutableStateOf("") }
    // Wer den Link hat, kann mitlesen: vor Einschalten und Weitergeben deutlich nachfragen
    var einschaltenFragen by remember { mutableStateOf(false) }
    var weitergeben by remember { mutableStateOf<(() -> Unit)?>(null) }
    var neuFragen by remember { mutableStateOf<Abo.Link?>(null) }
    var ablaufFragen by remember { mutableStateOf<Abo.Link?>(null) }
    var sperrenFragen by remember { mutableStateOf<Abo.Link?>(null) }
    fun fuerWen(person: String) = if (person == "") "die ganze Familie" else personenListe.firstOrNull { it.id == person }?.name ?: "diese Person"
    fun titel(link: Abo.Link) = link.name.ifBlank { "Abo-Link für ${fuerWen(link.person)}" }

    Text(
        "Für iPhone, Outlook, Jolla und andere. Der andere Kalender holt sich Änderungen selbst, meist alle paar Stunden.",
        style = MaterialTheme.typography.bodyMedium,
        color = schema.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
    if (!mitFamilie) {
        Hinweis("Abo-Links gibt es, sobald du in einer Familie bist.")
        return
    }
    when {
        abos == null && fehler != null -> Hinweis(fehler)
        abos == null -> Box(Modifier.fillMaxWidth().heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(28.dp))
        }
        else -> {
            abos.forEach { link ->
                AboKarte(
                    link,
                    titel = titel(link),
                    fuer = if (link.name.isBlank()) null else "Zeigt die Termine für ${fuerWen(link.person)}",
                    laeuft = laeuft,
                    onKopieren = { url -> weitergeben = { onKopieren(url) } },
                    onTeilen = { url -> weitergeben = { onTeilen(url) } },
                    onBeiGoogle = onBeiGoogle,
                    onNeu = { neuFragen = link },
                    onAblauf = { ablaufFragen = link },
                    onSperren = { sperrenFragen = link },
                )
            }
            if (abos.isNotEmpty()) {
                Text(
                    "Noch ein Link",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp).semantics { heading() },
                )
                Text(
                    "Am besten jedem einen eigenen geben. Dann kannst du einen abschalten, ohne dass die anderen etwas merken.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = schema.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            if (personenListe.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FamilieChip(an = wer == "") { wer = "" }
                    personenListe.forEach { p -> PersonChip(p, wer == p.id) { wer = p.id } }
                }
            }
            Button(
                onClick = { einschaltenFragen = true },
                enabled = !laeuft,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Icon(KontoSymbole.Link, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                KnopfText("Abo-Link für ${fuerWen(wer)} erstellen", textAlign = TextAlign.Center)
            }
        }
    }
    Anleitungen()
    Surface(shape = MaterialTheme.shapes.large, color = schema.errorContainer, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(14.dp)) {
            Icon(KontoSymbole.Schluessel, contentDescription = null, tint = schema.onErrorContainer, modifier = Modifier.size(20.dp).padding(top = 2.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "$ABO_WARNUNG Verlässt du die Familie, gelten deine Links nicht mehr.",
                style = MaterialTheme.typography.bodyMedium,
                color = schema.onErrorContainer,
            )
        }
    }

    if (einschaltenFragen) {
        var name by remember { mutableStateOf("") }
        var dauer by remember { mutableStateOf(Dauer.JAHR) }
        AlertDialog(
            onDismissRequest = { einschaltenFragen = false },
            icon = { Icon(KontoSymbole.Schluessel, contentDescription = null) },
            title = { Text("Abo-Link einschalten?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Wer diesen Link hat, kann die Termine für ${fuerWen(wer)} lesen, ohne App und ohne Anmeldung. Alles andere bleibt für ihn zu.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        "Auf dem Server liegen die Termine auch dafür nur verschlüsselt. Der Schlüssel steckt im Link selbst.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        label = { Text("Für wen? (z. B. Oma)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Wie lange soll er gelten?", style = MaterialTheme.typography.titleSmall)
                    DauerWahl(dauer) { dauer = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    einschaltenFragen = false
                    aktionen.anlegen(wer, name, dauer.bis())
                }) { KnopfText("Einschalten") }
            },
            dismissButton = { TextButton(onClick = { einschaltenFragen = false }) { KnopfText("Abbrechen") } },
        )
    }
    ablaufFragen?.let { link ->
        var dauer by remember(link.id) { mutableStateOf(if (link.bis == null) Dauer.OHNE else Dauer.JAHR) }
        AlertDialog(
            onDismissRequest = { ablaufFragen = null },
            icon = { Icon(Symbole.Heute, contentDescription = null) },
            title = { Text("Wie lange soll der Link gelten?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Ab heute gerechnet. Der Link selbst bleibt gleich, danach zeigt er keine Termine mehr.", style = MaterialTheme.typography.bodyLarge)
                    DauerWahl(dauer) { dauer = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    ablaufFragen = null
                    aktionen.ablauf(link, dauer.bis())
                }) { KnopfText("Speichern") }
            },
            dismissButton = { TextButton(onClick = { ablaufFragen = null }) { KnopfText("Abbrechen") } },
        )
    }
    weitergeben?.let { aktion ->
        Frage(KontoSymbole.Schluessel, "Nur an Menschen, denen du vertraust", ABO_WARNUNG, "Verstanden", onZu = { weitergeben = null }, onJa = aktion)
    }
    neuFragen?.let { link ->
        Frage(
            KontoSymbole.Neu, "Neuen Link machen?",
            "Der alte Link hört sofort auf zu gehen. Kalender, die ihn abonniert haben, brauchen dann den neuen.",
            "Neuer Link", onZu = { neuFragen = null }, onJa = { aktionen.erneuern(link) },
        )
    }
    sperrenFragen?.let { link ->
        Frage(
            KontoSymbole.Link, "Link abschalten?",
            "„${titel(link)}“ zeigt dann sofort nichts mehr und lässt sich nicht wieder einschalten. Deine anderen Links laufen weiter.",
            "Abschalten", onZu = { sperrenFragen = null }, onJa = { aktionen.sperren(link) },
        )
    }
}

@Composable
private fun Frage(symbol: ImageVector, titel: String, text: String, ja: String, onZu: () -> Unit, onJa: () -> Unit) {
    AlertDialog(
        onDismissRequest = onZu,
        icon = { Icon(symbol, contentDescription = null) },
        title = { Text(titel) },
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            TextButton(onClick = {
                onZu()
                onJa()
            }) { KnopfText(ja) }
        },
        dismissButton = { TextButton(onClick = onZu) { KnopfText("Abbrechen") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DauerWahl(dauer: Dauer, onDauer: (Dauer) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
        Dauer.entries.forEach { d ->
            FilterChip(
                selected = dauer == d,
                onClick = { onDauer(d) },
                label = { KnopfText(d.titel, maxLines = 1) },
                shape = CircleShape,
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun AboKarte(
    link: Abo.Link,
    titel: String,
    fuer: String?,
    laeuft: Boolean,
    onKopieren: (String) -> Unit,
    onTeilen: (String) -> Unit,
    onBeiGoogle: (String) -> Unit,
    onNeu: () -> Unit,
    onAblauf: () -> Unit,
    onSperren: () -> Unit,
) {
    val schema = MaterialTheme.colorScheme
    val abgelaufen = link.abgelaufen()
    Surface(shape = MaterialTheme.shapes.large, color = schema.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text(titel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                if (fuer != null) Text(fuer, style = MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant)
                Text(gueltig(link), style = MaterialTheme.typography.bodyMedium, color = if (abgelaufen) schema.error else schema.onSurfaceVariant)
                Text(
                    link.abgerufen?.let { "Zuletzt von einem Kalender geholt: ${wann(it)}" } ?: "Noch von keinem Kalender geholt",
                    style = MaterialTheme.typography.bodyMedium,
                    color = schema.onSurfaceVariant,
                )
            }
            val url = link.url
            if (url == null) {
                Text(
                    "Dieses Handy kann die Adresse des Links nicht mehr anzeigen. Kalender, die ihn schon haben, laufen weiter. " +
                        "Zum Weitergeben mach einen neuen Link.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else if (!abgelaufen) {
                Surface(shape = MaterialTheme.shapes.medium, color = schema.surfaceContainerHighest, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        url,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onKopieren(url) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                        Icon(KontoSymbole.Kopieren, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        KnopfText("Kopieren", maxLines = 1)
                    }
                    Button(onClick = { onTeilen(url) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                        Icon(KontoSymbole.Teilen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        KnopfText("Teilen", maxLines = 1)
                    }
                }
                OutlinedButton(onClick = { onBeiGoogle(url) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    KnopfText("Bei Google Kalender abonnieren", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // Links von früher bekommen ein Ablaufdatum, sobald sie umgestellt sind (macht der nächste Abgleich)
            if (link.umgestellt) {
                OutlinedButton(onClick = onAblauf, enabled = !laeuft, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    KnopfText(if (abgelaufen) "Verlängern" else "Ablauf ändern", maxLines = 1)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onNeu, enabled = !laeuft, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { KnopfText("Neuer Link", maxLines = 1) }
                TextButton(onClick = onSperren, enabled = !laeuft, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    KnopfText("Abschalten", color = schema.error, maxLines = 1)
                }
            }
        }
    }
}

/** Wo der Abo-Link hin muss, je Gerät. Sailfish sieht keine Android-Kalender, darum dort der Link. */
internal val ABO_ANLEITUNGEN = listOf(
    "Jolla / Sailfish" to listOf(
        "Oben „Kopieren“ antippen. Der Link muss mit https:// anfangen und mit .ics enden.",
        "In Sailfish: Einstellungen → Konten → Konto hinzufügen → Webkalender.",
        "Link einfügen und speichern. Fehlt etwas vom Link, meldet Sailfish, dass es keinen Kalender findet.",
        "Noch keine Termine da? In den Sailfish-Einstellungen das Webkalender-Konto öffnen und von Hand synchronisieren. Im Sailfish-Kalender muss FamilienZeit unter „Kalender verwalten“ eingeschaltet sein.",
        "Hier in der App steht unter dem Link, ob ihn schon ein Kalender geholt hat.",
        "Der Sailfish-Kalender sieht keine Android-Kalender, darum hier der Link und nicht die Spiegelung oben. Braucht Sailfish OS 3.3 oder neuer.",
    ),
    "iPhone und iPad" to listOf(
        "Link kopieren und aufs iPhone schicken.",
        "Einstellungen → Kalender → Accounts → Account hinzufügen → Andere → Kalenderabo hinzufügen.",
        "Link einfügen, Weiter, Sichern.",
    ),
    "Outlook" to listOf(
        "Im Outlook-Kalender: Kalender hinzufügen → Aus dem Internet abonnieren.",
        "Link einfügen, Namen „FamilienZeit“ geben, Importieren.",
    ),
    "Thunderbird" to listOf(
        "Kalender → Neuer Kalender → Im Netzwerk.",
        "Link einfügen, Weiter, Abonnieren.",
    ),
    "Android ohne Google" to listOf(
        "Am einfachsten oben „Termine spiegeln“ mit dem eigenen Kalender „FamilienZeit“: sofort aktuell, ohne Link.",
    ),
)

@Composable
private fun Anleitungen() {
    val schema = MaterialTheme.colorScheme
    var offen by remember { mutableStateOf<String?>(null) }
    Text("So abonnierst du den Link", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
    Surface(shape = MaterialTheme.shapes.large, color = schema.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column {
            ABO_ANLEITUNGEN.forEach { (geraet, schritte) ->
                val auf = offen == geraet
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = auf, role = Role.Button) { offen = if (auf) null else geraet }
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 16.dp),
                ) {
                    Text(geraet, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Icon(
                        Symbole.Weiter,
                        contentDescription = null,
                        tint = schema.onSurfaceVariant,
                        modifier = Modifier.size(22.dp).rotate(if (auf) -90f else 90f),
                    )
                }
                AnimatedVisibility(visible = auf, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        schritte.forEachIndexed { i, schritt ->
                            Row {
                                Text(
                                    if (schritte.size > 1) "${i + 1}." else "•",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = schema.primary,
                                    modifier = Modifier.width(22.dp),
                                )
                                Text(schritt, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Warnhinweis zum Abo-Link (Kevs Wunsch): Weitergeben gibt Termine frei. */
private const val ABO_WARNUNG =
    "Jeder, der diesen Link hat, kann diese Termine lesen, ohne App und ohne Anmeldung. Gib ihn nur an Menschen, denen du vertraust. " +
        "Zu weit weitergegeben? „Abschalten“ oder „Neuer Link“ macht ihn sofort ungültig."

@Composable
private fun FamilieChip(an: Boolean, onClick: () -> Unit) {
    val schema = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = if (an) schema.primary.copy(alpha = 0.18f) else Color.Transparent,
        border = BorderStroke(if (an) 2.dp else 1.dp, if (an) schema.primary else schema.outlineVariant),
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp)) {
            Box(Modifier.size(40.dp).background(schema.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Symbole.Familie, contentDescription = null, tint = schema.onPrimaryContainer, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text("Ganze Familie", style = MaterialTheme.typography.titleSmall)
        }
    }
}
