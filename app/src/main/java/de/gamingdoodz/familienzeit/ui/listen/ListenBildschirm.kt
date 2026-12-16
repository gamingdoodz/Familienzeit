package de.gamingdoodz.familienzeit.ui.listen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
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
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten

/** Die Listen der Familie, unten in der Hauptleiste neben dem Kalender. */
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
 * Hauptrahmen der App: oben der gewählte Bereich, unten die Leiste mit Kalender und den Listen
 * (wie bei den bekannten Familien-Apps: alles Wichtige mit einem Tipp, nichts versteckt).
 * [bereich] null = Kalender. [zahl] ist die offene Anzahl je Liste (kleine Zahl am Reiter).
 * [listen] sind die eingeschalteten; ist keine an, gibt es keine Leiste.
 */
@Composable
fun Hauptrahmen(
    bereich: Liste?,
    onBereich: (Liste?) -> Unit,
    zahl: (Liste) -> Int,
    listen: List<Liste> = Liste.entries,
    inhalt: @Composable (Liste?) -> Unit,
) {
    val haptik = rememberHaptik()
    Column(Modifier.fillMaxSize()) {
        // Die Leiste unten hält schon Abstand zur Gestenleiste des Handys; darüber nicht noch einmal
        val unten = if (listen.isNotEmpty()) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier
        Box(Modifier.weight(1f).fillMaxWidth().then(unten)) {
            AnimatedContent(
                targetState = bereich,
                transitionSpec = { fadeIn(Bewegung.weich()).togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2))) },
                label = "Bereich",
                modifier = Modifier.fillMaxSize(),
            ) { b -> inhalt(b) }
        }
        if (listen.isNotEmpty()) NavigationBar(
            containerColor = kartenFarbe(),
            tonalElevation = 0.dp,
            modifier = Modifier.weicherSchatten(RectangleShape, 12.dp),
        ) {
            val farben = NavigationBarItemDefaults.colors(
                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                selectedIconColor = MaterialTheme.colorScheme.primary,
            )
            val schrift: @Composable (String) -> Unit = { t ->
                // Fünf Reiter auf 384 dp: etwas kleinere Schrift, die nur wenig mitwächst, damit „Aufgaben“ ganz passt
                BegrenzteSchrift(1.1f) { Text(t, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }
            }
            NavigationBarItem(
                selected = bereich == null,
                onClick = { if (bereich != null) haptik.tippen(); onBereich(null) },
                icon = { Icon(Symbole.Heute, contentDescription = null) },
                label = { schrift("Kalender") },
                colors = farben,
            )
            listen.forEach { l ->
                val n = zahl(l)
                NavigationBarItem(
                    selected = bereich == l,
                    onClick = { if (bereich != l) haptik.tippen(); onBereich(l) },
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
                    label = { schrift(l.titel) },
                    colors = farben,
                    modifier = Modifier.semantics { contentDescription = if (n > 0) "${l.titel}, $n offen" else l.titel },
                )
            }
        }
    }
}
