package de.gamingdoodz.familienzeit.ui.listen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten

/** Die Listen der Familie, unten als Reiter. Der runde Knopf über dem Plus führt hierher. */
enum class Liste(val titel: String, val bild: String, val funktion: Funktion) {
    EINKAUF("Einkauf", "🛒", Funktion.EINKAUF),
    AUFGABEN("Aufgaben", "✅", Funktion.AUFGABEN),
    ESSEN("Essen", "🍽️", Funktion.ESSEN),
    INFOS("Infos", "📌", Funktion.INFOS),
    ;

    companion object {
        /** Die eingeschalteten Listen, in der Reihenfolge der Reiter. */
        fun an(funktionen: Set<Funktion>): List<Liste> = entries.filter { it.funktion in funktionen }
    }
}

/**
 * Rahmen für die Listen: oben der jeweilige Bildschirm, unten die Reiter.
 * [inhalt] zeichnet die gewählte Liste, [zahl] die offene Anzahl je Liste (für die kleine Zahl am Reiter).
 * [listen] sind die eingeschalteten; bei nur einer gibt es keine Reiter.
 */
@Composable
fun ListenRahmen(
    liste: Liste,
    onListe: (Liste) -> Unit,
    zahl: (Liste) -> Int,
    listen: List<Liste> = Liste.entries,
    inhalt: @Composable (Liste) -> Unit,
) {
    val haptik = rememberHaptik()
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = liste,
                transitionSpec = { fadeIn(Bewegung.weich()).togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2))) },
                label = "Liste",
                modifier = Modifier.fillMaxSize(),
            ) { l -> inhalt(l) }
        }
        if (listen.size > 1) NavigationBar(
            containerColor = kartenFarbe(),
            tonalElevation = 0.dp,
            modifier = Modifier.weicherSchatten(RectangleShape, 12.dp),
        ) {
            listen.forEach { l ->
                val n = zahl(l)
                NavigationBarItem(
                    selected = liste == l,
                    onClick = { if (liste != l) haptik.tippen(); onListe(l) },
                    icon = {
                        Box {
                            Text(l.bild, fontSize = 22.sp)
                            if (n > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary,
                                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-4).dp),
                                ) { Text(if (n > 99) "99+" else "$n", style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                    },
                    label = { BegrenzteSchrift(1.3f) { Text(l.titel, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) } },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.semantics { contentDescription = if (n > 0) "${l.titel}, $n offen" else l.titel },
                )
            }
        }
    }
}
