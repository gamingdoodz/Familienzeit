package de.gamingdoodz.familienzeit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import de.gamingdoodz.familienzeit.ui.theme.Design
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import de.gamingdoodz.familienzeit.ui.theme.kontrast
import de.gamingdoodz.familienzeit.ui.theme.lesbarUnter
import de.gamingdoodz.familienzeit.ui.theme.terminFarbenFuer
import de.gamingdoodz.familienzeit.ui.theme.mitMehrKontrast
import de.gamingdoodz.familienzeit.ui.kalender.VORBEI_ALPHA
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

    /** Leiser Text (Uhrzeit, Hinweise) auf allen Flächen, die die App benutzt, und Ränder (3 : 1 für Bedienelemente). */
    @Test fun flaechenUndRaender() {
        Design.entries.forEach { d ->
            listOf(false, true).forEach { dunkel ->
                val s = d.werte.schema(dunkel)
                val n = "${d.titel} ${if (dunkel) "dunkel" else "hell"}"
                listOf(
                    "Karte" to (if (dunkel) s.surfaceContainer else s.surfaceContainerLowest),
                    "Grund" to s.surface, "Container" to s.surfaceContainer, "Container hoch" to s.surfaceContainerHigh,
                    "Container höchst" to s.surfaceContainerHighest, "Variante" to s.surfaceVariant,
                ).forEach { (f, farbe) ->
                    pruefe("$n leiser Text auf $f", s.onSurfaceVariant, farbe)
                    pruefe("$n Text auf $f", s.onSurface, farbe)
                }
                pruefe("$n Rand auf Grund", s.outline, s.surface, 3f)
                pruefe("$n Rand auf Karte", s.outline, if (dunkel) s.surfaceContainer else s.surfaceContainerLowest, 3f)
                pruefe("$n Schalter an", s.primary, s.surface, 3f)
                pruefe("$n Zweitfläche", s.onSecondaryContainer, s.secondaryContainer)
                pruefe("$n Drittfläche", s.onTertiaryContainer, s.tertiaryContainer)
                pruefe("$n Fehler", s.error, s.surface)
            }
        }
    }

    /** Termine in jeder Personenfarbe, jedem Design, hell und dunkel, normal und ganztägig, auch wenn sie vorbei sind. */
    @Test fun termineInAllenDesigns() {
        Design.entries.forEach { d ->
            listOf(false, true).forEach { dunkel ->
                val s = d.werte.schema(dunkel)
                val karte = if (dunkel) s.surfaceContainer else s.surfaceContainerLowest
                val farben = PersonFarben.map { it.name to if (dunkel) it.dunkel else it.hell } + ("Familie" to d.werte.familie(dunkel))
                farben.forEach { (pn, p) ->
                    listOf(false, true).forEach { kraeftig ->
                        val t = terminFarbenFuer(d.werte.stil, dunkel, s, p, kraeftig, karte)
                        val flaeche = t.flaeche.compositeOver(karte)
                        val n = "${d.titel} ${if (dunkel) "dunkel" else "hell"} $pn${if (kraeftig) " ganztägig" else ""}"
                        pruefe("$n Titel", t.text, flaeche)
                        pruefe("$n leise", t.leise.compositeOver(flaeche), flaeche)
                        // Vorbei: der ganze Termin wird etwas durchsichtig, Text muss trotzdem lesbar bleiben
                        val v = terminFarbenFuer(d.werte.stil, dunkel, s, p, kraeftig, karte, vorbei = true)
                        val vf = v.flaeche.compositeOver(karte)
                        val vfBlass = vf.copy(alpha = VORBEI_ALPHA).compositeOver(karte)
                        pruefe("$n vorbei Titel", v.text.compositeOver(vf).copy(alpha = VORBEI_ALPHA).compositeOver(vfBlass), vfBlass)
                        pruefe("$n vorbei leise", v.leise.compositeOver(vf).copy(alpha = VORBEI_ALPHA).compositeOver(vfBlass), vfBlass)
                    }
                }
            }
        }
    }

    /** „Mehr Kontrast“: leise Texte wie normaler Text (7 : 1), Ränder mindestens 4,5 : 1. */
    @Test fun mehrKontrast() {
        Design.entries.forEach { d ->
            listOf(false, true).forEach { dunkel ->
                val s = mitMehrKontrast(d.werte.schema(dunkel))
                val n = "${d.titel} ${if (dunkel) "dunkel" else "hell"} mehr Kontrast"
                pruefe("$n leiser Text", s.onSurfaceVariant, s.surface, 7f)
                pruefe("$n Rand", s.outline, s.surface)
            }
        }
    }
}
