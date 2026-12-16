package de.gamingdoodz.familienzeit.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.ui.theme.DunklesSchema
import de.gamingdoodz.familienzeit.ui.theme.HellesSchema
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben

/**
 * Farben der Widgets, dieselben wie in der App.
 * Folgt der Darstellung aus den Einstellungen: "Wie Handy" wechselt mit dem Handy zwischen Hell und Dunkel.
 */
class WidgetFarben(private val darstellung: Darstellung) {
    private fun farbe(hell: Color, dunkel: Color): ColorProvider = when (darstellung) {
        Darstellung.SYSTEM -> ColorProvider(day = hell, night = dunkel)
        Darstellung.HELL -> ColorProvider(hell)
        Darstellung.DUNKEL -> ColorProvider(dunkel)
    }

    private val h = HellesSchema
    private val d = DunklesSchema

    val hintergrund = farbe(h.surface, d.surfaceContainerLow)
    val karte = farbe(Color(0xFFFFFFFF), d.surfaceContainerHigh)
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
        if (index < 0) return primaer
        val p = PersonFarben[index.mod(PersonFarben.size)]
        return farbe(p.hell, p.dunkel)
    }

    /** Sanfte Fläche in der Personenfarbe für Terminzeilen (wie in der App). */
    fun personFlaeche(index: Int): ColorProvider {
        if (index < 0) return karte
        val p = PersonFarben[index.mod(PersonFarben.size)]
        return farbe(
            p.hell.copy(alpha = 0.12f).compositeOver(Color(0xFFFFFFFF)),
            p.dunkel.copy(alpha = 0.16f).compositeOver(d.surfaceContainerHigh),
        )
    }
}
