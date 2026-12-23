package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Wie viel Platz die App hat (Grenzen wie bei Material: 600 und 840 dp).
 * SCHMAL: Handy hochkant. MITTEL: kleines Tablet, aufgeklapptes Foldable, Tablet hochkant.
 * BREIT: Tablet quer, großes Tablet, Handy quer.
 */
enum class Fenster {
    SCHMAL, MITTEL, BREIT;

    /** Leiste seitlich statt unten, Woche in zwei Spalten. */
    val gross: Boolean get() = this != SCHMAL

    /** Zweite Spalte neben dem Kalender (Termin-Details, Agenda). */
    val zweiSpalten: Boolean get() = this == BREIT

    companion object {
        fun aus(breiteDp: Int): Fenster = when {
            breiteDp >= 840 -> BREIT
            breiteDp >= 600 -> MITTEL
            else -> SCHMAL
        }

        /** Siehe [aufgeklappt]. */
        fun aufgeklappt(breiteDp: Int, hoeheDp: Int): Boolean = breiteDp in 840 until 1100 && hoeheDp >= 480
    }
}

/** Platz des ganzen Fensters (folgt Drehen, Aufklappen und geteiltem Bildschirm). */
@Composable
fun fenster(): Fenster = Fenster.aus(LocalConfiguration.current.screenWidthDp)

/**
 * Handy quer: wenig Höhe (unter 480 dp, z. B. 891 x 411 dp). Dann steht der Kopf in einer Zeile,
 * der Kalender bekommt keine zweite Spalte (sonst wird beides zu eng) und die seitliche Leiste ist kompakt.
 */
@Composable
fun niedrig(): Boolean = LocalConfiguration.current.screenHeightDp < 480

/**
 * Fast quadratischer Bildschirm, z. B. aufgeklapptes Foldable (851 x 882 dp): breit genug für zwei Spalten,
 * aber zu schmal für den Kalender plus feste Spalte daneben (dem Kalender blieben nur rund 350 dp).
 * Der Kalender nutzt darum die ganze Breite: Woche als Doppelseite, Blättern in der Kopfzeile, zweite Spalte nur in „Tag“.
 */
@Composable
fun aufgeklappt(): Boolean = LocalConfiguration.current.let { Fenster.aufgeklappt(it.screenWidthDp, it.screenHeightDp) }

/** Größte Breite für Formulare und Listen: auf dem Tablet mittig statt über die ganze Breite gezogen. */
val LeseBreite: Dp = 760.dp

/** Inhalt höchstens [max] breit und mittig (auf dem Handy ändert sich nichts). */
@Composable
fun MittigBegrenzt(max: Dp = LeseBreite, inhalt: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = max).fillMaxSize()) { inhalt() }
    }
}
