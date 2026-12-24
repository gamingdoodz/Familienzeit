package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Bausteine für aufgeklappte Foldables und Tablets quer: Listen und Formulare in zwei Spalten,
 * jede etwa so breit wie ein Handy. Auf dem Handy bleibt alles eine Spalte in derselben Reihenfolge.
 */

/** Platz für zwei Spalten: ab 840 dp Breite und nicht Handy quer. */
@Composable
fun doppelt(): Boolean = fenster().zweiSpalten && !niedrig()

/** Größte Breite, wenn eine Seite zwei Spalten hat. */
val DoppelBreite: Dp = 1100.dp

/** Formular: [links] und [rechts] nebeneinander, auf dem Handy untereinander. Scrollt nicht selbst. */
@Composable
fun Zweispaltig(
    abstand: Dp = 0.dp,
    waagerecht: Alignment.Horizontal = Alignment.Start,
    /** Auch auf dem Handy im Querformat nebeneinander. */
    auchQuer: Boolean = false,
    links: @Composable ColumnScope.() -> Unit,
    rechts: @Composable ColumnScope.() -> Unit,
) {
    val senkrecht = Arrangement.spacedBy(abstand)
    if (doppelt() || auchQuer && niedrig()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f), senkrecht, waagerecht, links)
            Column(Modifier.weight(1f), senkrecht, waagerecht, rechts)
        }
    } else {
        Column(Modifier.fillMaxWidth(), senkrecht, waagerecht) {
            links()
            rechts()
        }
    }
}

/**
 * Karten abwechselnd links und rechts (feste Plätze: klappt eine Karte auf, springt keine andere hinüber).
 * Eine einzelne Karte bekommt die ganze Breite, auf dem Handy stehen alle untereinander.
 */
@Composable
fun KartenSpalten(inhalt: @Composable () -> Unit) {
    val zwei = doppelt()
    Layout(content = inhalt) { teile, grenzen ->
        val spalten = if (zwei && teile.size > 1) 2 else 1
        val breite = grenzen.maxWidth / spalten
        val karten = teile.map { it.measure(grenzen.copy(minWidth = 0, maxWidth = breite, minHeight = 0)) }
        val hoehen = IntArray(spalten)
        val oben = karten.mapIndexed { i, k -> hoehen[i % spalten].also { hoehen[i % spalten] += k.height } }
        layout(grenzen.maxWidth, hoehen.max().coerceIn(grenzen.minHeight, grenzen.maxHeight)) {
            karten.forEachIndexed { i, k -> k.placeRelative((i % spalten) * breite, oben[i]) }
        }
    }
}

/** Zwei Listen nebeneinander, jede scrollt für sich. */
@Composable
fun ZweiListen(
    linkerStand: LazyListState,
    rechterStand: LazyListState,
    raender: PaddingValues,
    abstand: Dp,
    modifier: Modifier = Modifier,
    links: LazyListScope.() -> Unit,
    rechts: LazyListScope.() -> Unit,
) {
    // Der Rand jeder Liste gibt zugleich den Schatten der Karten Platz
    Row(modifier.fillMaxSize()) {
        listOf(linkerStand to links, rechterStand to rechts).forEach { (stand, inhalt) ->
            LazyColumn(
                state = stand,
                contentPadding = raender,
                verticalArrangement = Arrangement.spacedBy(abstand),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                content = inhalt,
            )
        }
    }
}

/** Einträge einer Liste, bei [zwei] je zwei nebeneinander. */
fun <T> LazyListScope.paarweise(
    liste: List<T>,
    zwei: Boolean,
    key: (T) -> String,
    abstand: Dp = 10.dp,
    inhalt: @Composable LazyItemScope.(T, Modifier) -> Unit,
) {
    if (!zwei) {
        items(liste, key = key) { inhalt(it, Modifier.animateItem()) }
        return
    }
    items(liste.chunked(2), key = { paar -> key(paar.first()) }) { paar ->
        Row(Modifier.animateItem().fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(abstand)) {
            paar.forEach { Box(Modifier.weight(1f)) { inhalt(it, Modifier) } }
            if (paar.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}
