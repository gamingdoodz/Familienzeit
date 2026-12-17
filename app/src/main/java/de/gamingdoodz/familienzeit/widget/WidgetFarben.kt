package de.gamingdoodz.familienzeit.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.ui.theme.Design
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import de.gamingdoodz.familienzeit.ui.theme.TerminStil

/**
 * Farben der Widgets, dieselben wie in der App.
 * Folgt der Darstellung aus den Einstellungen: "Wie Handy" wechselt mit dem Handy zwischen Hell und Dunkel.
 */
class WidgetFarben(private val darstellung: Darstellung, design: Design = Design.STANDARD) {
    private fun farbe(hell: Color, dunkel: Color): ColorProvider = when (darstellung) {
        Darstellung.SYSTEM -> ColorProvider(day = hell, night = dunkel)
        Darstellung.HELL -> ColorProvider(hell)
        Darstellung.DUNKEL -> ColorProvider(dunkel)
    }

    private val w = design.werte
    private val h = w.hell
    private val d = w.dunkel

    /** Wie kräftig Termine in der Personenfarbe erscheinen (wie in der App, Text bleibt dunkel bzw. hell). */
    private val staerke = when (w.stil) {
        TerminStil.SANFT -> 0.14f
        TerminStil.LINIE -> 0.08f
        TerminStil.KRAEFTIG -> 0.26f
        TerminStil.VOLL -> 0.34f
    }

    val hintergrund = farbe(h.surface, d.surfaceContainerLow)
    val karte = farbe(h.surfaceContainerLowest, d.surfaceContainerHigh)
    val karteJetzt = farbe(h.primaryContainer, d.primaryContainer)
    val aufKarteJetzt = farbe(h.onPrimaryContainer, d.onPrimaryContainer)
    val text = farbe(h.onSurface, d.onSurface)
    val textLeise = farbe(h.onSurfaceVariant, d.onSurfaceVariant)
    /** Tage außerhalb des Monats. */
    val textBlass = farbe(h.onSurfaceVariant.copy(alpha = 0.4f), d.onSurfaceVariant.copy(alpha = 0.4f))
    val primaer = farbe(h.primary, d.primary)
    val aufPrimaer = farbe(h.onPrimary, d.onPrimary)
    val akzent = farbe(h.tertiary, d.tertiary)
    val schild = farbe(h.tertiaryContainer, d.tertiaryContainer)
    val aufSchild = farbe(h.onTertiaryContainer, d.onTertiaryContainer)
    val stern = farbe(Color(0xFFF0A202), Color(0xFFF0A202))
    val linie = farbe(h.outlineVariant, d.outlineVariant)
    val heuteRing = farbe(h.primaryContainer, d.primaryContainer)

    /** Personenfarbe (Index in [PersonFarben]); -1 = Farbe der App. */
    fun person(index: Int): ColorProvider {
        if (index < 0) return farbe(w.familieHell, w.familieDunkel)
        val p = PersonFarben[index.mod(PersonFarben.size)]
        return farbe(p.hell, p.dunkel)
    }

    /** Sanfte Fläche in der Personenfarbe für Terminzeilen (wie in der App). */
    fun personFlaeche(index: Int): ColorProvider {
        val (hell, dunkel) = if (index < 0) w.familieHell to w.familieDunkel
        else PersonFarben[index.mod(PersonFarben.size)].let { it.hell to it.dunkel }
        return farbe(
            hell.copy(alpha = staerke).compositeOver(h.surfaceContainerLowest),
            dunkel.copy(alpha = staerke + 0.04f).compositeOver(d.surfaceContainerHigh),
        )
    }
}
