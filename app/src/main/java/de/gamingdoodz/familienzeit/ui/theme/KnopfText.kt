package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/** So weit darf die Schrift in Knöpfen schrumpfen, bevor doch umgebrochen wird. */
private const val KLEINSTE = 0.75f

/**
 * Beschriftung für Knöpfe und Chips: bleibt einzeilig, damit der Knopf nicht höher wird als seine Nachbarn.
 * Reicht der Platz nicht, wird die Schrift etwas kleiner. Erst wenn auch das nicht reicht (sehr große
 * Schrift, langer Text), wird umgebrochen, aber nie mitten im Wort.
 */
@Composable
fun KnopfText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign = TextAlign.Center,
) {
    val volle = if (fontSize != TextUnit.Unspecified) fontSize else style.fontSize
    Text(
        text,
        modifier = modifier,
        color = color,
        style = style,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = maxLines,
        softWrap = softWrap,
        overflow = overflow,
        textAlign = textAlign,
        autoSize = if (volle.isSp) Einzeilig(volle) else null,
    )
}

/**
 * Für Kacheln, die alle gleich hoch sein sollen (`height(IntrinsicSize.Max)`): [KnopfText] meldet sonst die Höhe der
 * vollen Schrift, also zwei Zeilen, obwohl er danach kleiner auf eine passt. Dann bliebe unten ein leerer Streifen.
 */
@Composable
fun Modifier.echteHoehe(text: String, style: TextStyle): Modifier {
    val messer = rememberTextMeasurer()
    return this then EchteHoehe { breite ->
        val grenzen = Constraints(maxWidth = breite)
        var ohneWortbruch: TextLayoutResult? = null
        var letzte: TextLayoutResult? = null
        var faktor = 1f
        while (faktor >= KLEINSTE - 0.001f) {
            val r = messer.measure(AnnotatedString(text), style.copy(fontSize = style.fontSize * faktor), constraints = grenzen)
            if (r.lineCount <= 1 && !r.hasVisualOverflow) return@EchteHoehe r.size.height
            if (ohneWortbruch == null && !r.trenntWort()) ohneWortbruch = r
            letzte = r
            faktor -= 0.05f
        }
        (ohneWortbruch ?: letzte)?.size?.height ?: 0
    }
}

private class EchteHoehe(private val rechne: (Int) -> Int) : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val p = measurable.measure(constraints)
        return layout(p.width, p.height) { p.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
        if (width == Constraints.Infinity || width <= 0) measurable.maxIntrinsicHeight(width) else rechne(width)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int = maxIntrinsicHeight(measurable, width)
}

private data class Einzeilig(private val volle: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        var ohneWortbruch: TextUnit? = null
        var faktor = 1f
        while (faktor >= KLEINSTE - 0.001f) {
            val groesse = volle * faktor
            val r = performLayout(constraints, text, groesse)
            if (r.lineCount <= 1 && !r.hasVisualOverflow && !(r.lineCount == 1 && r.isLineEllipsized(0))) return groesse
            if (ohneWortbruch == null && r.layoutInput.maxLines > 1 && !r.trenntWort()) ohneWortbruch = groesse
            faktor -= 0.05f
        }
        return ohneWortbruch ?: (volle * KLEINSTE)
    }
}

/** Steht ein Zeilenende mitten in einem Wort („Buchstab-e“)? */
fun TextLayoutResult.trenntWort(): Boolean {
    val text = layoutInput.text.text
    return (0 until lineCount - 1).any { zeile ->
        val ende = getLineEnd(zeile)
        ende in 1 until text.length && text[ende - 1].isLetterOrDigit() && text[ende].isLetterOrDigit()
    }
}

/**
 * Umschalter aus wenigen Wörtern („Symbol | Buchstabe | Foto“): alle Teile gleich hoch und gleich große Schrift.
 * Lange Wörter bekommen mehr Platz; reicht auch das nicht, wird die Schrift in allen Teilen kleiner.
 * Ohne Haken, die Füllung zeigt die Wahl.
 */
@Composable
fun <T> Umschalter(
    werte: List<T>,
    gewaehlt: T,
    titel: (T) -> String,
    onWahl: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val stil = MaterialTheme.typography.labelLarge
    val messer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val rand = with(LocalDensity.current) { 10.dp.toPx() } * 2
        fun breiten(faktor: Float) = werte.map { messer.measure(titel(it), stil.copy(fontSize = stil.fontSize * faktor), softWrap = false, maxLines = 1).size.width + 2f }
        val platz = constraints.maxWidth.toFloat()
        val passtGleich = breiten(1f).max() + rand <= platz / werte.size
        // Nachmessen statt rechnen: große Schrift wächst auf neueren Handys nicht gleichmäßig
        var faktor = 1f
        while (!passtGleich && faktor > 0.5f && breiten(faktor).sum() + rand * werte.size > platz) faktor -= 0.05f
        val woerter = breiten(faktor)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            werte.forEachIndexed { i, wert ->
                SegmentedButton(
                    selected = wert == gewaehlt,
                    onClick = { onWahl(wert) },
                    enabled = enabled,
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = werte.size),
                    modifier = Modifier.weight(if (passtGleich) 1f else woerter[i] + rand).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    icon = {},
                ) {
                    Text(titel(wert), fontSize = stil.fontSize * faktor, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
