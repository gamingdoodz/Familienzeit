package de.gamingdoodz.familienzeit

import de.gamingdoodz.familienzeit.ui.kalender.nachbarn
import org.junit.Assert.assertEquals
import org.junit.Test

/** Gemeinsame Termine liegen im Planer über allen Spalten, die nebeneinander stehen. */
class PlanerTest {
    @Test fun stueckeAusNachbarn() {
        assertEquals(listOf(0..1, 3..3), nachbarn(listOf(true, true, false, true)))
        assertEquals(listOf(0..2), nachbarn(listOf(true, true, true)))
        assertEquals(listOf(1..1), nachbarn(listOf(false, true, false)))
        assertEquals(emptyList<IntRange>(), nachbarn(listOf(false, false)))
        assertEquals(emptyList<IntRange>(), nachbarn(emptyList()))
    }
}
