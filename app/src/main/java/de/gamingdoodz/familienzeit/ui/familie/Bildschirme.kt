package de.gamingdoodz.familienzeit.ui.familie

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import de.gamingdoodz.familienzeit.ui.scanner.QrErgebnis
import de.gamingdoodz.familienzeit.ui.scanner.SCANNER_FEHLT
import de.gamingdoodz.familienzeit.ui.scanner.rememberQrScanner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.BuildConfig
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.konto.Bildschirm
import de.gamingdoodz.familienzeit.konto.BildschirmCode
import de.gamingdoodz.familienzeit.konto.BildschirmInfo
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Rolle
import de.gamingdoodz.familienzeit.konto.ServerFehler
import de.gamingdoodz.familienzeit.konto.bildschirmInfo
import de.gamingdoodz.familienzeit.konto.bildschirmKoppeln
import de.gamingdoodz.familienzeit.konto.bildschirmTrennen
import de.gamingdoodz.familienzeit.ui.konto.Bestaetigen
import de.gamingdoodz.familienzeit.ui.konto.FehlerText
import de.gamingdoodz.familienzeit.ui.konto.rememberAktion
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik

/** Adresse der Web-Oberfläche (zum Vorlesen und Abtippen), der Server leitet zu /web/ weiter. */
const val WEB_ADRESSE = BuildConfig.WEB_HOST

/** Dieselbe Adresse zum Anzeigen: bricht bei Platzmangel nur nach einem Punkt um, nie mitten im Wort und nie vor der Endung. */
internal val webAdresseAnzeige = WEB_ADRESSE.replace(Regex("\\.(?=[^.]*\\.)"), ".\u200B")

/** Darf dieses Handy Bildschirme verbinden und trennen? (Erwachsene, kein Kinderschutz) */
private val Konto.darfBildschirme: Boolean get() = darfSchreiben && (rolle == Rolle.ERSTELLER || rolle == Rolle.ERWACHSENER)

/**
 * Karte „Bildschirme“ im Familie-Bildschirm: verbundene Browser (PC, Tablet, Wandbildschirm), Trennen und Verbinden.
 * „Bildschirm verbinden“ setzt [Konto.offeneKopplung], den Dialog zeigt [BildschirmKopplung].
 */
@Composable
fun BildschirmeKarte(konto: Konto, modifier: Modifier = Modifier) {
    var trennen by remember { mutableStateOf<Bildschirm?>(null) }
    val haptik = rememberHaptik()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
    ) {
        Column(Modifier.padding(18.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Symbole.Bildschirm, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                Spacer(Modifier.size(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Am PC und an der Wand", style = MaterialTheme.typography.titleMedium)
                    Text(
                        webAdresseAnzeige,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            for (b in konto.bildschirme) {
                HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Symbole.Bildschirm, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(b.name.ifBlank { "Bildschirm" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            (if (b.nurAnsehen) "Nur ansehen" else "Ansehen und ändern") +
                                (konto.mitglieder.firstOrNull { it.id == b.gekoppeltVon }?.let { " · von ${it.name}" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (konto.darfBildschirme) {
                        TextButton(onClick = { haptik.tippen(); trennen = b }) {
                            KnopfText("Trennen", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            if (konto.darfBildschirme) {
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = { haptik.tippen(); konto.offeneKopplung = "" },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    KnopfText("Bildschirm verbinden")
                }
            }
        }
    }

    trennen?.let { b ->
        val aktion = rememberAktion()
        Bestaetigen(
            titel = "${b.name.ifBlank { "Bildschirm" }} trennen?",
            text = "Der Browser zeigt danach nichts mehr an. Zur Sicherheit bekommt eure Familie einen neuen Schlüssel.",
            knopf = "Trennen",
            aktion = aktion,
            symbol = Symbole.Bildschirm,
            onJa = { aktion.starte(nachErfolg = { trennen = null }) { konto.bildschirmTrennen(b) } },
            onAbbrechen = { trennen = null },
        )
    }
}

/**
 * Dialog zum Verbinden, außerhalb der Liste platziert (die Karte ist beim Öffnen evtl. noch nicht sichtbar).
 * Öffnet sich bei einem gescannten QR-Code ([Konto.offeneKopplung]) oder über den Knopf der Karte.
 */
@Composable
fun BildschirmKopplung(konto: Konto, kalender: Kalender) {
    var verbinden by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(konto.offeneKopplung) {
        konto.offeneKopplung?.let { if (konto.darfBildschirme) verbinden = it; konto.offeneKopplung = null }
    }
    verbinden?.let { start ->
        BildschirmVerbinden(konto, kalender, start, onFertig = { verbinden = null })
    }
}

/** Verbinden in zwei Schritten: Code (aus QR-Code oder abgetippt), dann Name und was der Bildschirm darf. */
@Composable
private fun BildschirmVerbinden(konto: Konto, kalender: Kalender, start: String, onFertig: () -> Unit) {
    val aktion = rememberAktion()
    val haptik = rememberHaptik()
    val vorgabe = BildschirmCode.aus(start)
    var eingabe by rememberSaveable { mutableStateOf(vorgabe?.first?.let { it.take(4) + "-" + it.drop(4) }.orEmpty()) }
    var info by remember { mutableStateOf<BildschirmInfo?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var nurAnsehen by rememberSaveable { mutableStateOf(false) }
    var fertig by remember { mutableStateOf(false) }
    var fp by rememberSaveable { mutableStateOf(vorgabe?.second) }

    fun pruefen() {
        val code = BildschirmCode.aus(eingabe)?.first ?: run { aktion.fehler = "Der Code hat 8 Zeichen."; return }
        aktion.starte {
            val i = konto.bildschirmInfo(code)
            if (fp != null && i.fingerabdruck != fp) throw ServerFehler(400, "Der Code passt nicht zu diesem Bildschirm. Bitte neu scannen.")
            info = i
            if (name.isBlank()) name = "Bildschirm"
        }
    }
    // Aus dem QR-Code: gleich nachsehen
    LaunchedEffect(Unit) { if (vorgabe != null) pruefen() }
    // Eigener QR-Scanner (Kamera + ZXing, ohne Google)
    val scannen = rememberQrScanner { q ->
        when (q) {
            is QrErgebnis.Gelesen -> {
                val c = BildschirmCode.aus(q.text)
                if (c == null) aktion.fehler = "Das ist kein Bildschirm-Code."
                else { eingabe = c.first.take(4) + "-" + c.first.drop(4); fp = c.second; pruefen() }
            }
            QrErgebnis.NichtVerfuegbar -> aktion.fehler = SCANNER_FEHLT
            QrErgebnis.Abgebrochen -> {}
        }
    }

    AlertDialog(
        onDismissRequest = { if (!aktion.laeuft) onFertig() },
        icon = { Icon(Symbole.Bildschirm, contentDescription = null) },
        title = { Text(if (fertig) "Verbunden" else if (info == null) "Bildschirm verbinden" else "Diesen Bildschirm verbinden?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    fertig -> Text(
                        "Der Bildschirm lädt jetzt euren Kalender. Den Schlüssel dafür hat er gerade verschlüsselt von diesem Handy bekommen.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    info == null -> {
                        Text(
                            "Öffne $webAdresseAnzeige am PC, Tablet oder Wandbildschirm. Scanne dort den QR-Code oder tippe den Code ein.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            "Eure Daten bleiben auch dabei verschlüsselt. Lesbar macht sie erst der Browser, den du hier verbindest.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            enabled = !aktion.laeuft,
                            onClick = {
                                haptik.tippen()
                                scannen()
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            Icon(Symbole.Scannen, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.size(8.dp))
                            KnopfText("QR-Code scannen")
                        }
                        OutlinedTextField(
                            value = eingabe,
                            onValueChange = { eingabe = it.uppercase().take(9); aktion.fehler = null },
                            label = { Text("Code vom Bildschirm") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    else -> {
                        Text(info!!.geraet.ifBlank { "Browser" }, style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.take(40) },
                            label = { Text("Name, z. B. Küche oder Büro") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Column(Modifier.selectableGroup()) {
                            Wahl("Ansehen und ändern", "Termine, Einkauf und Aufgaben eintragen", !nurAnsehen) { nurAnsehen = false }
                            Wahl("Nur ansehen", "Gut für den Wandbildschirm im Flur", nurAnsehen) { nurAnsehen = true }
                        }
                    }
                }
                FehlerText(aktion.fehler)
            }
        },
        confirmButton = {
            Button(
                enabled = !aktion.laeuft,
                onClick = {
                    haptik.tippen()
                    when {
                        fertig -> onFertig()
                        info == null -> pruefen()
                        else -> aktion.starte(nachErfolg = { haptik.fertig(); fertig = true }) {
                            konto.bildschirmKoppeln(info!!.code, fp ?: info!!.fingerabdruck, name, nurAnsehen)
                            // Gleich abgleichen: dabei bekommt der Bildschirm den Familienschlüssel
                            runCatching { kalender.abgleichen(vonHand = true) }
                        }
                    }
                },
            ) { KnopfText(if (fertig) "Fertig" else if (info == null) "Weiter" else "Verbinden") }
        },
        dismissButton = if (fertig) null else {
            { TextButton(onClick = onFertig, enabled = !aktion.laeuft) { KnopfText("Abbrechen") } }
        },
    )
}

@Composable
private fun Wahl(titel: String, text: String, an: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = an, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = an, onClick = null)
        Spacer(Modifier.size(10.dp))
        Column {
            Text(titel, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
