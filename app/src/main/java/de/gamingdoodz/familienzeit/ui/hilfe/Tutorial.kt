package de.gamingdoodz.familienzeit.ui.hilfe

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.einstellungen.Kachel
import de.gamingdoodz.familienzeit.ui.gestalten.ALLE_FUNKTIONEN_TITEL
import de.gamingdoodz.familienzeit.ui.gestalten.ANPASSEN_TITEL
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import kotlin.math.roundToInt

/** Teile des Hauptbildschirms, auf die das Tutorial zeigt. */
enum class Stelle { ANSICHTEN, PLUS, LEISTE, MENUE }

/** Wo diese Teile gerade auf dem Bildschirm sind; sie melden sich selbst mit [tutorialStelle]. */
@Stable
class TutorialStellen {
    val orte = mutableStateMapOf<Stelle, Rect>()
}

val LocalTutorialStellen = staticCompositionLocalOf<TutorialStellen?> { null }

/** Meldet, wo dieser Teil liegt, damit das Tutorial ihn hervorheben kann (hochkant, quer und Tablet). */
@Composable
fun Modifier.tutorialStelle(stelle: Stelle): Modifier {
    val stellen = LocalTutorialStellen.current ?: return this
    return onGloballyPositioned { teil ->
        val ort = teil.boundsInWindow()
        if (stellen.orte[stelle] != ort) stellen.orte[stelle] = ort
    }
}

/** Ein Schritt des Tutorials. [stelle] null = Karte in der Mitte. */
data class TutorialSchritt(val stelle: Stelle?, val titel: String, val text: String)

/** Die Schritte, passend zu dem, was auf diesem Handy zu sehen ist. [listen] sind die Bereiche neben dem Kalender. */
fun tutorialSchritte(schreiben: Boolean, listen: List<String>): List<TutorialSchritt> = buildList {
    add(TutorialSchritt(null, "Schön, dass du da bist", "Wir zeigen dir kurz, wo du was findest. Das dauert eine Minute."))
    add(TutorialSchritt(Stelle.ANSICHTEN, "Dein Kalender", "Hier wechselst du die Ansicht. Im Planer hat jede Person eine eigene Spalte, die Agenda zeigt alles, was kommt."))
    if (schreiben) add(TutorialSchritt(Stelle.PLUS, "Termin eintragen", "Antippen und eintragen. Oder lange drücken und einfach sagen: „Morgen 15 Uhr Turnen“."))
    if (listen.isNotEmpty()) {
        val namen = if (listen.size == 1) listen[0] else listen.dropLast(1).joinToString(", ") + " und " + listen.last()
        add(TutorialSchritt(Stelle.LEISTE, "Alles für die Familie", "$namen findest du unten. Was dort steht, sehen alle in der Familie."))
    }
    add(TutorialSchritt(Stelle.MENUE, "Suche und alles andere", "Die Lupe findet alles wieder. Hinter den drei Strichen stehen „$ALLE_FUNKTIONEN_TITEL“, zum Beispiel Geburtstage und Karten, und die Einstellungen."))
    add(TutorialSchritt(null, "Das war es schon", "Was unten in der Leiste steht, bestimmst du selbst: unter „$ALLE_FUNKTIONEN_TITEL“ auf „$ANPASSEN_TITEL“. Dort ist auch die Hilfe, in der du das Tutorial wiederholen kannst."))
}

/** Womit es nach dem Tutorial weitergehen kann. */
class Vorschlag(val symbol: ImageVector, val titel: String, val onOeffnen: () -> Unit)

/**
 * Tutorial über dem Kalender: der Bildschirm wird dunkel, der erklärte Teil bleibt hell, daneben steht eine kurze Karte.
 * Alles darunter ist so lange gesperrt. [onFertig] auch beim Überspringen.
 */
@Composable
fun Tutorial(schritte: List<TutorialSchritt>, stellen: TutorialStellen, vorschlaege: List<Vorschlag>, onFertig: () -> Unit) {
    var nr by rememberSaveable { mutableIntStateOf(0) }
    val i = nr.coerceIn(schritte.indices)
    val schritt = schritte[i]
    // Zurück-Taste: ein Schritt zurück, am Anfang überspringen
    BackHandler { if (i > 0) nr = i - 1 else onFertig() }

    val dichte = LocalDensity.current
    val raender = WindowInsets.safeDrawing
    val oben = raender.getTop(dichte)
    val unten = raender.getBottom(dichte)
    val rand = with(dichte) { 16.dp.roundToPx() }
    val luft = with(dichte) { 6.dp.toPx() }
    var ecke by remember { mutableStateOf(Offset.Zero) }
    var mitte by remember { mutableStateOf(Offset.Zero) }
    val loch = schritt.stelle?.let { stellen.orte[it] }?.takeIf { !it.isEmpty }?.translate(-ecke.x, -ecke.y)?.inflate(luft)
        // Leisten reichen bis an den Rand: der Ring bleibt ganz im Bild
        ?.let { l -> if (mitte == Offset.Zero) l else l.intersect(Rect(luft / 2, luft / 2, mitte.x * 2 - luft / 2, mitte.y * 2 - luft / 2)) }
    // Ohne Ziel zieht sich der helle Fleck in der Mitte zusammen
    val hell by animateRectAsState(loch ?: Rect(mitte, 0f), Bewegung.weich(), label = "Tutorial")
    val ring = MaterialTheme.colorScheme.primary

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                ecke = it.positionInWindow()
                mitte = Offset(it.size.width / 2f, it.size.height / 2f)
            },
    ) {
        Box(
            Modifier
                .matchParentSize()
                // Nichts darunter antippen
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }
                .drawBehind {
                    if (hell.width < 2f || hell.height < 2f) {
                        drawRect(SCHLEIER)
                        return@drawBehind
                    }
                    val rund = CornerRadius(minOf(28.dp.toPx(), hell.width / 2, hell.height / 2))
                    val form = Path().apply { addRoundRect(RoundRect(hell, rund)) }
                    clipPath(form, ClipOp.Difference) { drawRect(SCHLEIER) }
                    drawPath(form, Color.White, style = Stroke(5.dp.toPx()))
                    drawPath(form, ring, style = Stroke(3.dp.toPx()))
                },
        )
        Layout(content = { key(i) { TutorialKarte(schritte, i, vorschlaege, onWeiter = { nr = i + 1 }, onFertig = onFertig) } }) { teile, grenzen ->
            val flaeche = IntSize(grenzen.maxWidth, grenzen.maxHeight)
            // Hohe seitliche Leiste (Tablet, Handy quer): die Karte steht daneben, darum nur der Platz rechts davon
            val links = if (loch != null && loch.height > flaeche.height / 2f) loch.right.roundToInt() else 0
            val karte = teile.single().measure(
                Constraints(
                    maxWidth = (flaeche.width - links - 2 * rand).coerceIn(0, 420.dp.roundToPx()),
                    maxHeight = (flaeche.height - oben - unten - 2 * rand).coerceAtLeast(0),
                ),
            )
            layout(flaeche.width, flaeche.height) {
                karte.place(kartenPlatz(flaeche, IntSize(karte.width, karte.height), loch, rand, oben, unten))
            }
        }
    }
}

private val SCHLEIER = Color.Black.copy(alpha = 0.62f)

/**
 * Wo die Karte steht, ohne das Hervorgehobene zu verdecken: darunter, darüber, rechts oder links davon.
 * Ohne [loch] oder wenn nirgends Platz ist: in der Mitte.
 */
internal fun kartenPlatz(flaeche: IntSize, karte: IntSize, loch: Rect?, rand: Int, oben: Int = 0, unten: Int = 0): IntOffset {
    val minY = oben + rand
    val maxY = (flaeche.height - unten - rand - karte.height).coerceAtLeast(minY)
    val maxX = (flaeche.width - rand - karte.width).coerceAtLeast(rand)
    val mittig = IntOffset(((flaeche.width - karte.width) / 2).coerceIn(rand, maxX), ((flaeche.height - karte.height) / 2).coerceIn(minY, maxY))
    if (loch == null) return mittig
    val x = (loch.center.x - karte.width / 2f).roundToInt().coerceIn(rand, maxX)
    val y = (loch.center.y - karte.height / 2f).roundToInt().coerceIn(minY, maxY)
    val darunter = loch.bottom.roundToInt() + rand
    val darueber = loch.top.roundToInt() - rand - karte.height
    val rechts = loch.right.roundToInt() + rand
    val links = loch.left.roundToInt() - rand - karte.width
    return when {
        darunter <= maxY -> IntOffset(x, darunter)
        darueber >= minY -> IntOffset(x, darueber)
        rechts <= maxX -> IntOffset(rechts, y)
        links >= rand -> IntOffset(links, y)
        else -> mittig
    }
}

@Composable
private fun TutorialKarte(schritte: List<TutorialSchritt>, i: Int, vorschlaege: List<Vorschlag>, onWeiter: () -> Unit, onFertig: () -> Unit) {
    val haptik = rememberHaptik()
    val schema = MaterialTheme.colorScheme
    val schritt = schritte[i]
    val letzter = i == schritte.lastIndex
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(kartenFarbe())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)
            .semantics { paneTitle = "Tutorial" },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Sehr große Schrift oder Handy quer: der Text scrollt, die Knöpfe bleiben stehen
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(schritt.titel, style = MaterialTheme.typography.titleLarge, color = schema.onSurface, modifier = Modifier.semantics { heading() })
            Text(
                schritt.text,
                style = MaterialTheme.typography.bodyLarge,
                color = schema.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (letzter) vorschlaege.forEach { v ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable(role = Role.Button) { haptik.tippen(); v.onOeffnen() }
                        .heightIn(min = 56.dp),
                ) {
                    Kachel(v.symbol)
                    KnopfText(v.titel, Modifier.weight(1f), color = schema.onSurface, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Start)
                    Icon(Symbole.Weiter, contentDescription = null, tint = schema.onSurfaceVariant)
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics { contentDescription = "Schritt ${i + 1} von ${schritte.size}" },
        ) {
            schritte.indices.forEach { Box(Modifier.size(8.dp).background(if (it == i) schema.primary else schema.outlineVariant, CircleShape)) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            if (letzter) {
                Button(onClick = { haptik.fertig(); onFertig() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { KnopfText("Zum Kalender") }
            } else {
                TextButton(onClick = { haptik.tippen(); onFertig() }) { KnopfText("Überspringen") }
                Button(onClick = { haptik.tippen(); onWeiter() }) { KnopfText("Weiter") }
            }
        }
    }
}
