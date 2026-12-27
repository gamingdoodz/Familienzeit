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
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Feiertage
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import java.time.LocalDate

/** Titel der Seite, der Kachel in den Einstellungen und in „Das kann die App“. */
const val KARTEN_TITEL = "Grußkarten"

/** Alle Anlässe als Karten zum Antippen, was bald ansteht zuerst. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KartenBildschirm(
    onZurueck: () -> Unit,
    onAnlass: (Anlass) -> Unit,
    stand: LazyGridState = rememberLazyGridState(),
    heute: LocalDate = LocalDate.now(),
) {
    val haptik = rememberHaptik()
    val messer = rememberTextMeasurer(cacheSize = 64)
    val anlaesse = remember(heute) { Anlass.sortiert(heute, Feiertage::ostern) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(KARTEN_TITEL, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { innen ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            state = stand,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(innen).fillMaxSize(),
        ) {
            items(anlaesse, key = { it.name }) { a ->
                val form = RoundedCornerShape(16.dp)
                // Die Karte ist nur Bild, vorgelesen wird der Anlass darunter
                val karte = remember(a) { Karte(a.designs.first(), "", a.texte.first(), "", anlass = a) }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(form)
                        .clickable(role = Role.Button) {
                            haptik.tippen()
                            onAnlass(a)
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
                        KnopfText(a.titel, style = MaterialTheme.typography.titleMedium)
                        KnopfText("${a.designs.size} Karten", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
