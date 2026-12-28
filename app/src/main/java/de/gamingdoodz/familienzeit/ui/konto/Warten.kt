package de.gamingdoodz.familienzeit.ui.konto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.einstellungen.rememberErlaubnis
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import kotlinx.coroutines.delay

/** Bestätigt, aber die Familie ließ sich noch nicht laden (Netz weg)? Dann das nachholen. */
private suspend fun nachsehen(konto: Konto) {
    runCatching { if (konto.hatFamilie) konto.mitgliederLaden() else konto.sperreNachsehen() }
}

/**
 * Einladung eingelöst, der Ersteller muss noch zustimmen. Solange das zu sehen ist, sieht die App alle paar Sekunden nach;
 * was nach der Antwort kommt, entscheidet, wer es anzeigt ([Konto.familieId], [Konto.wartetAuf]).
 */
@Composable
internal fun WartenAufBestaetigung(konto: Konto, /** „Erst mal umsehen“ oder „Zurück zum Kalender“, null = ohne. */ weiter: Pair<String, () -> Unit>? = null) {
    val leben = LocalLifecycleOwner.current
    LaunchedEffect(konto, leben) {
        leben.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(10_000)
                nachsehen(konto)
            }
        }
    }
    val aktion = rememberAktion()
    val hinweise = rememberErlaubnis()
    // Gleich nach dem Bestätigen ist der Text am Konto schon weg, die Seite aber noch kurz zu sehen
    val text = remember { konto.wartetText.orEmpty() }
    var zurueckziehen by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FamilienBild()
        Text(
            "Warten auf Bestätigung",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            if (hinweise.erlaubt) "Du kannst die App schließen, dein Handy sagt dir dann Bescheid." else "Darf dir dein Handy Bescheid sagen? Dann kannst du die App so lange schließen.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        FehlerText(aktion.fehler)
        Spacer(Modifier.height(28.dp))
        GrosserKnopf("Jetzt nachsehen", laeuft = aktion.laeuft) { aktion.starte { konto.sperreNachsehen() } }
        if (!hinweise.erlaubt) {
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = hinweise.anfragen, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
                KnopfText("Bescheid sagen lassen", style = MaterialTheme.typography.titleSmall)
            }
        }
        weiter?.let { (knopf, los) ->
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = los, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
                KnopfText(knopf, style = MaterialTheme.typography.titleSmall)
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { zurueckziehen = true }, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Anfrage zurückziehen") }
    }
    if (zurueckziehen) AnfrageZurueckziehen(konto) { zurueckziehen = false }
}

@Composable
private fun AnfrageZurueckziehen(konto: Konto, onSchliessen: () -> Unit) {
    val a = rememberAktion()
    Bestaetigen(
        titel = "Anfrage zurückziehen?",
        text = "Zum Beitreten brauchst du danach eine neue Einladung.",
        knopf = "Zurückziehen",
        aktion = a,
        gefaehrlich = false,
        onJa = { a.starte(onSchliessen) { konto.anfrageZurueckziehen() } },
        onAbbrechen = onSchliessen,
    )
}

/** Weitere Familie auf diesem Handy, deren Ersteller noch zustimmen muss (Seite Familie). */
@Composable
internal fun WartendeFamilie(konto: Konto, modifier: Modifier = Modifier) {
    var zurueckziehen by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Symbole.Sanduhr, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                Spacer(Modifier.size(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(konto.wartetName.ifBlank { "Weitere Familie" }, style = MaterialTheme.typography.titleMedium)
                    Text("Wartet auf Bestätigung", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            FilledTonalButton(onClick = { zurueckziehen = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { KnopfText("Anfrage zurückziehen") }
        }
    }
    if (zurueckziehen) AnfrageZurueckziehen(konto) { zurueckziehen = false }
}
