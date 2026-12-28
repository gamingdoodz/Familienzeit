package de.gamingdoodz.familienzeit.ui.gruss

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Feiertage
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.Umschalter
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import java.time.LocalDate

/** Titel der Seite, der Kachel in den Einstellungen und in „Das kann die App“. */
const val KARTEN_TITEL = "Karten"

/** Was die Seite gerade zeigt. */
enum class Kartenart(val titel: String) { GRUESSE("Grüße"), EINLADUNGEN("Einladungen") }

/** Grüße und Einladungen auf einer Seite: alle Anlässe als Karten zum Antippen, was bald ansteht zuerst. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KartenBildschirm(
    onZurueck: () -> Unit,
    onAnlass: (Anlass) -> Unit,
    art: Kartenart = Kartenart.GRUESSE,
    onArt: (Kartenart) -> Unit = {},
    onEinladung: (Einladungsart) -> Unit = {},
    stand: LazyGridState = rememberLazyGridState(),
    einladungenStand: LazyGridState = rememberLazyGridState(),
    heute: LocalDate = LocalDate.now(),
) {
    val messer = rememberTextMeasurer(cacheSize = 64)
    val anlaesse = remember(heute) { Anlass.sortiert(heute, Feiertage::ostern) }
    val einladungen = remember(heute) { Einladungsart.sortiert(heute) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(KARTEN_TITEL, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { innen ->
        Column(Modifier.padding(innen).fillMaxSize()) {
            Umschalter(Kartenart.entries, art, { it.titel }, onArt, Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                state = if (art == Kartenart.GRUESSE) stand else einladungenStand,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                when (art) {
                    Kartenart.GRUESSE -> items(anlaesse, key = { it.name }) { a ->
                        val karte = remember(a) { Karte(a.designs.first(), "", a.texte.first(), "", anlass = a) }
                        Kartenkachel(karte, a.titel, a.designs.size, messer) { onAnlass(a) }
                    }
                    Kartenart.EINLADUNGEN -> items(einladungen, key = { "e_" + it.name }) { a ->
                        val karte = remember(a, heute) { einladungsKarte(a, Einladungskarte.leer(a, heute), a.designs.first(), a.texte.first(), "") }
                        Kartenkachel(karte, a.titel, a.designs.size, messer) { onEinladung(a) }
                    }
                }
            }
        }
    }
}

/** Die Karte ist nur Bild, vorgelesen wird der Anlass darunter. */
@Composable
private fun Kartenkachel(karte: Karte, titel: String, anzahl: Int, messer: TextMeasurer, onClick: () -> Unit) {
    val haptik = rememberHaptik()
    val form = RoundedCornerShape(16.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(form)
            .clickable(role = Role.Button) {
                haptik.tippen()
                onClick()
            }
            .padding(4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(Grusskarte.BREITE / Grusskarte.HOEHE.toFloat())
                .weicherSchatten(form, 4.dp)
                .clip(form),
        ) { Canvas(Modifier.fillMaxSize()) { grusskarteZeichnen(karte, messer) } }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            KnopfText(titel, style = MaterialTheme.typography.titleMedium)
            KnopfText("$anzahl Karten", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
