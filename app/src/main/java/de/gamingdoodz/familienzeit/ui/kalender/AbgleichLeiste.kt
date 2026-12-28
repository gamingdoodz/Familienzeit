package de.gamingdoodz.familienzeit.ui.kalender

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.AbgleichZustand
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.konto.Beitritt
import de.gamingdoodz.familienzeit.ui.theme.Bewegung

/** Was die kleine Leiste über dem Kalender gerade sagt. */
private data class Meldung(val text: String, val punkt: Color, val antippen: (() -> Unit)?)

/** „Ben möchte beitreten“ */
internal fun moechteBeitreten(wer: List<Beitritt>): String {
    val namen = wer.map { it.name.ifBlank { "Jemand" } }
    return when (namen.size) {
        1 -> "${namen[0]} möchte beitreten"
        2 -> "${namen[0]} und ${namen[1]} möchten beitreten"
        else -> "${namen.size} Personen möchten beitreten"
    }
}

/**
 * Ruhige Hinweisleiste über dem Kalender. Erscheint nur, wenn es etwas zu sagen gibt:
 * Beispielfamilie, offline, Server gestört oder eine abgelehnte Änderung. Sonst unsichtbar.
 */
@Composable
fun AbgleichLeiste(kalender: Kalender, onFamilie: () -> Unit) {
    val farben = MaterialTheme.colorScheme
    val warten = kalender.wartend
    val meldung: Meldung? = when {
        kalender.konto.gesperrtIn != null -> Meldung("Du bist in deiner Familie gerade gesperrt. Tippe hier für mehr.", farben.error, onFamilie)
        kalender.konto.wartetAuf != null -> Meldung("Deine Anfrage zum Beitreten wartet auf Bestätigung. Tippe hier für mehr.", farben.primary, onFamilie)
        kalender.konto.beitritte.isNotEmpty() -> Meldung(moechteBeitreten(kalender.konto.beitritte) + ". Tippe hier zum Bestätigen.", farben.primary, onFamilie)
        kalender.daten.beispiel && kalender.beispielHinweis -> Meldung(
            "Beispielfamilie zum Umsehen. Tippe hier, um deine Familie zu gründen.",
            farben.primary,
            onFamilie,
        )
        kalender.hinweis != null -> Meldung(kalender.hinweis!!, farben.error) { kalender.hinweis = null }
        kalender.zustand == AbgleichZustand.OFFLINE -> Meldung(
            when (warten) {
                0 -> "Offline. Du siehst den letzten Stand."
                1 -> "Offline. Eine Änderung wird später übertragen."
                else -> "Offline. $warten Änderungen werden später übertragen."
            },
            farben.tertiary,
            null,
        )
        kalender.zustand == AbgleichZustand.SCHLUESSEL -> Meldung(
            "Eure Daten sind verschlüsselt. Der Schlüssel kommt, sobald jemand aus der Familie FamilienZeit öffnet.",
            farben.primary,
            null,
        )
        kalender.zustand == AbgleichZustand.STOERUNG -> Meldung(
            if (warten > 0) "Server gerade nicht erreichbar. Deine Änderungen sind sicher gespeichert." else "Server gerade nicht erreichbar. Du siehst den letzten Stand.",
            farben.tertiary,
            null,
        )
        else -> null
    }
    AnimatedVisibility(
        visible = meldung != null,
        enter = expandVertically(Bewegung.weich()) + fadeIn(Bewegung.weich()),
        exit = shrinkVertically(Bewegung.weich()) + fadeOut(Bewegung.weich()),
    ) {
        AnimatedContent(
            targetState = meldung,
            transitionSpec = { fadeIn(Bewegung.weich()).togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2))) },
            label = "Meldung",
        ) { m ->
            if (m == null) return@AnimatedContent
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = farben.surfaceContainerHigh,
                    modifier = if (m.antippen != null) Modifier.clip(RoundedCornerShape(50)).clickable(onClick = m.antippen) else Modifier,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.size(10.dp).background(m.punkt, CircleShape))
                        Text(m.text, style = MaterialTheme.typography.bodyMedium, color = farben.onSurface)
                    }
                }
            }
        }
    }
}
