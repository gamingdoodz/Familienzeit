package de.gamingdoodz.familienzeit.ui.termin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.FamilienZeit
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Teilen
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.kalender.uhrzeit
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

/** Eine andere eigene Gruppe, in der ein Termin auch erscheinen kann. [gleich]: dort steht vielleicht schon derselbe. */
data class Gruppenschalter(val name: String, val an: Boolean, val gleich: Termin? = null)

private val datumKurz = DateTimeFormatter.ofPattern("EE d. MMM", Zeitraum.DEUTSCH)

/** „Sa 2. Jan., 18:00 Uhr“ */
private fun wannKurz(t: Termin): String = datumKurz.format(t.beginn) + (t.von?.let { ", ${uhrzeit.format(it)} Uhr" } ?: "")

/** Was unter „Auch zeigen in“ steht. */
fun gruppenStand(gruppen: List<Gruppenschalter>): String =
    gruppen.filter { it.an }.joinToString(", ") { it.name }.ifEmpty { "Nur in dieser Gruppe" }

/** Stand für „Auch zeigen in“: die anderen Gruppen und was beim Umlegen passiert (Nummer der Gruppe, an). */
class Gruppenwahl(val gruppen: List<Gruppenschalter>, val serie: Boolean, val fehler: String?, val onSetzen: (Int, Boolean) -> Unit)

/**
 * „Auch zeigen in“: Termin zusätzlich in anderen eigenen Gruppen zeigen ([Teilen]). null, wenn es keine andere Gruppe gibt,
 * man hier nicht schreiben darf oder nicht alle den Termin sehen dürfen.
 */
@Composable
fun gruppenwahl(termin: Termin): Gruppenwahl? {
    val scope = rememberCoroutineScope()
    var laeuft by remember(termin.id) { mutableStateOf(false) }
    var fehler by remember(termin.id) { mutableStateOf<String?>(null) }
    val app = LocalContext.current.applicationContext as? FamilienZeit ?: return null
    val kalender = app.kalender
    if (termin.familie != null || termin.geburtstagVon != null || !app.konto.darfSchreiben) return null
    // Bei Serien ist [termin] nur das angetippte Mal, geteilt wird die ganze Serie
    val original = kalender.termin(termin.id)?.takeIf { !it.kopie && !it.privat && !it.imPapierkorb } ?: return null
    val ziele: List<Kalender> = app.gruppen.ziele(kalender)
    if (ziele.isEmpty()) return null
    return Gruppenwahl(
        gruppen = ziele.map { z ->
            val an = app.gruppen.zeigt(original, z)
            Gruppenschalter(z.konto.familienName.ifBlank { "Familie" }, an, if (an) null else Teilen.gleiche(original, z.daten).firstOrNull()?.termin)
        },
        serie = original.wiederholung != null,
        fehler = fehler,
    ) { nr, an ->
        if (!laeuft) {
            laeuft = true
            fehler = null
            scope.launch {
                try {
                    app.gruppen.setzen(kalender, original.id, ziele[nr], an)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    fehler = e.message ?: "Das hat nicht geklappt."
                } finally {
                    laeuft = false
                }
            }
        }
    }
}

/** Die Gruppen mit Schaltern, eigene Seite im Teilen-Blatt. */
@Composable
fun GruppenInhalt(wahl: Gruppenwahl, modifier: Modifier = Modifier) {
    val schema = MaterialTheme.colorScheme
    val form = MaterialTheme.shapes.large
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        wahl.gruppen.forEachIndexed { nr, g ->
            Surface(shape = form, color = kartenFarbe(), modifier = Modifier.weicherSchatten(form, 3.dp).fillMaxWidth()) {
                Row(
                    Modifier.schalterZeile(g.an) { wahl.onSetzen(nr, it) }.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(g.name, style = MaterialTheme.typography.titleMedium)
                        g.gleich?.let {
                            Text(
                                "Vielleicht schon da: „${it.titel}“, ${wannKurz(it)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = schema.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(checked = g.an, onCheckedChange = null)
                }
            }
        }
        Text(
            wahl.fehler ?: ((if (wahl.serie) "Gilt für die ganze Serie. " else "") +
                "Dort stehen nur Titel, Zeit, Ort und Notiz. Woher der Termin kommt, sieht niemand."),
            style = MaterialTheme.typography.bodyMedium,
            color = if (wahl.fehler != null) schema.error else schema.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/** Beim Eintragen: Am selben Tag steht schon ein gleicher oder ähnlicher Termin. Nur ein Hinweis, Speichern geht trotzdem. */
@Composable
fun GleicheKarte(liste: List<Teilen.Gleicher>) {
    HinweisKarte(Symbole.Info, gleicheText(liste))
}

fun gleicheText(liste: List<Teilen.Gleicher>): String =
    "Vielleicht schon da: " + liste.take(2).joinToString(" und ") { g -> "„${g.termin.titel}“, ${wannKurz(g.termin)}" + (g.gruppe?.let { " in $it" } ?: "") } +
        if (liste.size > 2) " und ${liste.size - 2} weitere" else ""
