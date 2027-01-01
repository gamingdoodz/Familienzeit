package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.niedrig
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik

/**
 * Kinderschutz für dieses Handy: Kinder können ansehen und abhaken (Aufgaben, Einkauf), aber nichts anlegen,
 * ändern oder löschen. Die Einstellungen öffnen sich dann nur mit der PIN.
 */
@Composable
fun KinderschutzEinstellungen(konto: Konto, ueberschrift: @Composable (String) -> Unit) {
    val haptik = rememberHaptik()
    var pinNeu by rememberSaveable { mutableStateOf(false) }
    ueberschrift("Kinderschutz")
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text("Mit PIN schützen") },
        supportingContent = {
            Text(
                if (konto.kinderschutz) "An: Einstellungen nur mit PIN"
                else "Kinder können nur ansehen und abhaken",
            )
        },
        leadingContent = { Kachel(Symbole.Schloss) },
        trailingContent = { Switch(checked = konto.kinderschutz, onCheckedChange = null) },
        modifier = Modifier.toggleable(value = konto.kinderschutz, role = Role.Switch) { an ->
            haptik.schalter(an)
            if (an) pinNeu = true else konto.kinderschutzAus()
        },
    )
    if (pinNeu) {
        PinFestlegen(
            onFertig = { pin ->
                konto.kinderschutzAn(pin)
                haptik.fertig()
                pinNeu = false
            },
            onAbbrechen = { pinNeu = false },
        )
    }
}

/** PIN zweimal eingeben (4 bis 8 Ziffern). */
@Composable
private fun PinFestlegen(onFertig: (String) -> Unit, onAbbrechen: () -> Unit) {
    var erste by rememberSaveable { mutableStateOf<String?>(null) }
    var pin by rememberSaveable { mutableStateOf("") }
    var fehler by rememberSaveable { mutableStateOf<String?>(null) }
    val ok = pin.length in 4..8
    fun weiter() {
        if (!ok) return
        val e = erste
        when {
            e == null -> { erste = pin; pin = ""; fehler = null }
            e == pin -> onFertig(pin)
            else -> { erste = null; pin = ""; fehler = "Die PINs waren verschieden. Bitte noch einmal." }
        }
    }
    AlertDialog(
        onDismissRequest = onAbbrechen,
        icon = { Icon(Symbole.Schloss, contentDescription = null) },
        title = { Text(if (erste == null) "PIN für Erwachsene" else "PIN wiederholen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (erste == null) "Mit dieser PIN schaltest du den Kinderschutz wieder aus und öffnest die Einstellungen. 4 bis 8 Ziffern."
                    else "Bitte gib die PIN noch einmal ein.",
                )
                PinFeld(pin, fehler) { pin = it; fehler = null }
            }
        },
        confirmButton = { TextButton(onClick = ::weiter, enabled = ok) { KnopfText(if (erste == null) "Weiter" else "Einschalten") } },
        dismissButton = { TextButton(onClick = onAbbrechen) { KnopfText("Abbrechen") } },
    )
}

/**
 * Fragt nach der PIN, bevor die Einstellungen aufgehen. Wer sie vergessen hat, kann den
 * Wiederherstellungscode eingeben. Die Kinderansicht geht ohne PIN auf.
 */
@Composable
fun PinAbfrage(konto: Konto, onRichtig: () -> Unit, onAbbrechen: () -> Unit, onKinder: () -> Unit) {
    val haptik = rememberHaptik()
    var eingabe by rememberSaveable { mutableStateOf("") }
    var vergessen by rememberSaveable { mutableStateOf(false) }
    var fehler by rememberSaveable { mutableStateOf<String?>(null) }
    fun pruefen() {
        if (konto.pinStimmt(eingabe)) {
            haptik.fertig()
            onRichtig()
        } else {
            haptik.deutlich()
            eingabe = ""
            fehler = if (vergessen) "Der Code stimmt nicht." else "Falsche PIN."
        }
    }
    AlertDialog(
        onDismissRequest = onAbbrechen,
        // Handy quer: ohne Bild, damit PIN und Kinderansicht zu sehen sind
        icon = if (niedrig()) {
            null
        } else {
            {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(56.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                ) { Icon(Symbole.Schloss, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
            }
        },
        title = { Text("Kinderschutz ist an") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (vergessen) "Gib den Wiederherstellungscode deines Kontos ein."
                    else "Die Einstellungen sind für Erwachsene. Bitte gib die PIN ein.",
                )
                PinFeld(eingabe, fehler, ziffern = !vergessen) { eingabe = it; fehler = null }
                if (!vergessen) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { vergessen = true; eingabe = ""; fehler = null }) { KnopfText("PIN vergessen?") }
                    }
                    FilledTonalButton(onClick = onKinder, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Icon(Symbole.Kinder, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText("Kinderansicht")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = ::pruefen, enabled = eingabe.isNotBlank()) { KnopfText("Öffnen") } },
        dismissButton = { TextButton(onClick = onAbbrechen) { KnopfText("Abbrechen") } },
    )
}

@Composable
private fun PinFeld(wert: String, fehler: String?, ziffern: Boolean = true, onAendern: (String) -> Unit) {
    val fokus = remember { FocusRequester() }
    LaunchedEffect(ziffern) { runCatching { fokus.requestFocus() } }
    OutlinedTextField(
        value = wert,
        onValueChange = { neu -> onAendern(if (ziffern) neu.filter { it.isDigit() }.take(8) else neu.take(40)) },
        singleLine = true,
        label = { Text(if (ziffern) "PIN" else "Wiederherstellungscode") },
        isError = fehler != null,
        supportingText = fehler?.let { { Text(it) } },
        visualTransformation = if (ziffern) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (ziffern) KeyboardType.NumberPassword else KeyboardType.Password),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).focusRequester(fokus),
    )
}
