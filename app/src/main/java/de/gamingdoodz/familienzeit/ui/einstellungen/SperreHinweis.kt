package de.gamingdoodz.familienzeit.ui.einstellungen

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten

private const val EIN_TAG = 24 * 3600 * 1000L

/** Karte im Kalender: ohne Bildschirmsperre, in einer Familie, nicht gleich am ersten Tag und nur bis „Verstanden“. */
internal fun zeigeSperreHinweis(sperreFehlt: Boolean, hatFamilie: Boolean, installiertSeit: Long, weggetippt: Boolean): Boolean =
    sperreFehlt && hatFamilie && installiertSeit >= EIN_TAG && !weggetippt

/** Findet Android keine PIN, kein Muster und kein Passwort? Neu geprüft, sobald man aus den Einstellungen zurückkommt. */
@Composable
internal fun sperreFehlt(): Boolean {
    val context = LocalContext.current
    fun pruefen() = runCatching { !context.getSystemService(KeyguardManager::class.java).isDeviceSecure }.getOrDefault(false)
    var fehlt by remember { mutableStateOf(pruefen()) }
    LifecycleResumeEffect(Unit) {
        fehlt = pruefen()
        onPauseOrDispose { }
    }
    return fehlt
}

internal fun sperreEinrichten(context: Context) {
    runCatching { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
        .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } }
}

/** Unaufdringliche Karte oben im Kalender, wenn das Handy keine Bildschirmsperre hat. */
@Composable
fun SperreHinweis(einstellungen: Einstellungen, hatFamilie: Boolean) {
    val context = LocalContext.current
    val seit = remember {
        System.currentTimeMillis() - runCatching { context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime }.getOrDefault(System.currentTimeMillis())
    }
    SperreKarte(
        sichtbar = zeigeSperreHinweis(sperreFehlt(), hatFamilie, seit, einstellungen.sperreHinweisWeg),
        onVerstanden = einstellungen::setzeSperreHinweisWeg,
        onEinrichten = { sperreEinrichten(context) },
    )
}

@Composable
internal fun SperreKarte(sichtbar: Boolean, onVerstanden: () -> Unit, onEinrichten: () -> Unit) {
    val haptik = rememberHaptik()
    AnimatedVisibility(
        visible = sichtbar,
        enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
        exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
    ) {
        val form = RoundedCornerShape(20.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .weicherSchatten(form, 3.dp)
                .background(kartenFarbe(), form)
                .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Kachel(Symbole.Schloss)
                Column(Modifier.weight(1f)) {
                    Text("Keine Bildschirmsperre gefunden", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text(
                        "Ohne sie kann jeder, der dieses Handy hat, euren Kalender lesen. Auch sichert Android die App dann nicht mit. " +
                            "Schreib dir den Wiederherstellungscode auf: Damit kommst du auf einem neuen Handy wieder hinein " +
                            "(Einstellungen → Konto und Geräte).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { haptik.tippen(); onVerstanden() }, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Verstanden") }
                Button(onClick = { haptik.tippen(); onEinrichten() }, modifier = Modifier.heightIn(min = 48.dp)) { KnopfText("Einrichten") }
            }
        }
    }
}
