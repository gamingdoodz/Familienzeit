package de.gamingdoodz.familienzeit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import de.gamingdoodz.familienzeit.ui.theme.Design
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import de.gamingdoodz.familienzeit.ui.theme.kontrast
import de.gamingdoodz.familienzeit.ui.theme.lesbarUnter
import org.junit.Assert.assertTrue
import org.junit.Test

/** Alle Designs müssen gut lesbar sein (WCAG AA: 4,5 : 1 für Text), hell und dunkel. */
class DesignKontrastTest {
    private fun pruefe(name: String, a: Color, b: Color, min: Float = 4.5f) {
        val k = kontrast(a, b)
        assertTrue("$name: Kontrast $k < $min", k >= min)
    }

    @Test fun grundfarben() {
        Design.entries.forEach { d ->
            listOf(false, true).forEach { dunkel ->
                val s = d.werte.schema(dunkel)
                val n = "${d.titel} ${if (dunkel) "dunkel" else "hell"}"
                pruefe("$n Text", s.onSurface, s.surface, 7f)
                pruefe("$n leiser Text", s.onSurfaceVariant, s.surface)
                pruefe("$n Text auf Karte", s.onSurface, if (dunkel) s.surfaceContainer else s.surfaceContainerLowest, 7f)
                pruefe("$n Knopf", s.onPrimary, s.primary)
                pruefe("$n Akzent", s.tertiary, s.surface)
                pruefe("$n Grundfarbe als Text", s.primary, s.surface)
                pruefe("$n Fläche", s.onPrimaryContainer, s.primaryContainer)
            }
        }
    }

    @Test fun vollGefuellteTermine() {
        // Design „Bunt“: weiße Schrift auf jeder Personenfarbe
        (PersonFarben.map { it.hell } + Design.BUNT.werte.familieHell).forEach { f ->
            pruefe("Weiß auf $f", Color.White, lesbarUnter(f, Color.White))
        }
        val karte = Design.BUNT.werte.dunkel.surfaceContainer
        (PersonFarben.map { it.dunkel } + Design.BUNT.werte.familieDunkel).forEach { f ->
            val dunkelText = Color(0xFF14102A)
            pruefe("Dunkel auf $f", dunkelText, lesbarUnter(lerp(karte, f, 0.8f), dunkelText))
        }
    }

    @Test fun zarteFlaechen() {
        // Sanft (Ruhig) und Kräftig (Sonnig) hell: normaler Text auf getönter Fläche
        Design.entries.forEach { d ->
            val s = d.werte.hell
            PersonFarben.forEach { p ->
                val flaeche = p.hell.copy(alpha = 0.36f).compositeOver(Color.White)
                pruefe("${d.titel}: Text auf ${p.name}", s.onSurface, flaeche)
            }
        }
    }
}
