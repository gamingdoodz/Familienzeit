package de.gamingdoodz.familienzeit.ui.termin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.FamilienZeit
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Teilen
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.kalender.uhrzeit
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.schalterZeile
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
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

/**
 * „Auch zeigen in“: Termin zusätzlich in anderen eigenen Gruppen zeigen ([Teilen]). Eine Zeile mit dem Stand, Antippen zeigt
 * die Gruppen mit Schaltern. Zeigt nichts, wenn es keine andere Gruppe gibt, man hier nicht schreiben darf oder nicht alle
 * den Termin sehen dürfen.
 */
@Composable
fun GruppenTeilen(termin: Termin, modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext as? FamilienZeit ?: return
    val kalender = app.kalender
    if (termin.familie != null || termin.geburtstagVon != null || !app.konto.darfSchreiben) return
    // Bei Serien ist [termin] nur das angetippte Mal, geteilt wird die ganze Serie
    val original = kalender.termin(termin.id)?.takeIf { !it.kopie && !it.privat && !it.imPapierkorb } ?: return
    val ziele: List<Kalender> = app.gruppen.ziele(kalender)
    if (ziele.isEmpty()) return
    val scope = rememberCoroutineScope()
    var laeuft by remember { mutableStateOf(false) }
    var fehler by remember { mutableStateOf<String?>(null) }
    GruppenZeile(
        gruppen = ziele.map { z ->
            val an = app.gruppen.zeigt(original, z)
            Gruppenschalter(z.konto.familienName.ifBlank { "Familie" }, an, if (an) null else Teilen.gleiche(original, z.daten).firstOrNull()?.termin)
        },
        serie = original.wiederholung != null,
        fehler = fehler,
        modifier = modifier,
    ) { nr, an ->
        if (laeuft) return@GruppenZeile
        laeuft = true
        fehler = null
        scope.launch {
            try {
                app.gruppen.setzen(kalender, original.id, ziele[nr], an)
            } catch (e: Exception) {
                fehler = e.message ?: "Das hat nicht geklappt."
            } finally {
                laeuft = false
            }
        }
    }
}

@Composable
fun GruppenZeile(
    gruppen: List<Gruppenschalter>,
    serie: Boolean,
    modifier: Modifier = Modifier,
    fehler: String? = null,
    offenAmAnfang: Boolean = false,
    onSetzen: (Int, Boolean) -> Unit,
) {
    var offen by rememberSaveable { mutableStateOf(offenAmAnfang) }
    val schema = MaterialTheme.colorScheme
    val form = MaterialTheme.shapes.large
    Surface(shape = form, color = kartenFarbe(), modifier = modifier.weicherSchatten(form, 3.dp).fillMaxWidth()) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = if (offen) "Zuklappen" else "Aufklappen") { offen = !offen }
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Symbole.Familie, contentDescription = null, tint = schema.primary, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Auch zeigen in", style = MaterialTheme.typography.titleMedium)
                    Text(gruppenStand(gruppen), style = MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant)
                }
                Spacer(Modifier.width(10.dp))
                Icon(Symbole.Weiter, contentDescription = null, modifier = Modifier.size(20.dp).rotate(if (offen) 90f else 0f))
            }
            AnimatedVisibility(
                visible = offen,
                enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
                exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
            ) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    gruppen.forEachIndexed { nr, g ->
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).schalterZeile(g.an) { onSetzen(nr, it) }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(g.name, style = MaterialTheme.typography.bodyLarge)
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
                    Text(
                        fehler ?: ((if (serie) "Gilt für die ganze Serie. " else "") +
                            "Dort stehen nur Titel, Zeit, Ort und Notiz. Woher der Termin kommt, sieht niemand."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (fehler != null) schema.error else schema.onSurfaceVariant,
                    )
                }
            }
        }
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
