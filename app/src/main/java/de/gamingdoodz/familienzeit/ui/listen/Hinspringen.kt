package de.gamingdoodz.familienzeit.ui.listen

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import kotlinx.coroutines.delay

/**
 * Aus der Suche hierher: scrollt zum Eintrag [zeige] und gibt seine id kurz zurück, damit er umrandet wird.
 * [stelle] ist der Platz in der Liste (-1 = gerade nicht zu sehen, dann bleibt die Liste oben).
 */
@Composable
fun hinspringen(liste: LazyListState, zeige: String?, onGezeigt: () -> Unit, stelle: (String) -> Int): String? =
    hinspringen(zeige, onGezeigt) { liste to stelle(it) }

/** Wie oben, für Seiten mit zwei Listen nebeneinander: [stelle] sagt auch, in welcher der Eintrag steht. */
@Composable
fun hinspringen(zeige: String?, onGezeigt: () -> Unit, stelle: (String) -> Pair<LazyListState, Int>): String? {
    var hell by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(zeige) {
        if (zeige == null) return@LaunchedEffect
        val (liste, nr) = stelle(zeige)
        if (nr >= 0) {
            // Einen Platz darüber anfangen, so bleibt die Überschrift sichtbar
            liste.scrollToItem((nr - 1).coerceAtLeast(0))
            hell = zeige
        }
        onGezeigt()
    }
    LaunchedEffect(hell) {
        if (hell != null) {
            delay(3000)
            hell = null
        }
    }
    return hell
}

/** Kurzer Rahmen um den gesuchten Eintrag, blendet weich aus. [seitlich]: so weit steht er links und rechts über. */
fun Modifier.gesucht(an: Boolean, form: Shape, seitlich: Dp = 0.dp): Modifier = composed {
    val farbe by animateColorAsState(MaterialTheme.colorScheme.primary.copy(alpha = if (an) 1f else 0f), Bewegung.weich(), label = "Gesucht")
    when {
        farbe.alpha <= 0f -> this
        seitlich == 0.dp -> border(3.dp, farbe, form)
        else -> drawWithContent {
            drawContent()
            val mehr = seitlich.toPx()
            val umriss = form.createOutline(Size(size.width + 2 * mehr, size.height), layoutDirection, this)
            translate(left = -mehr) { drawOutline(umriss, farbe, style = Stroke(3.dp.toPx())) }
        }
    }
}
