package de.gamingdoodz.familienzeit

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import de.gamingdoodz.familienzeit.ui.gestalten.ALLE_FUNKTIONEN_TITEL

private fun ComposeTestRule.da(was: String) = onAllNodes(hasText(was)).fetchSemanticsNodes().isNotEmpty()

/** Die drei Striche oben rechts antippen. */
internal fun ComposeTestRule.dreiStriche() {
    onAllNodes(hasContentDescription("Menü") and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
    ruhe()
}

/** „Alle Funktionen“ über die drei Striche öffnen; ist die Seite schon offen, passiert nichts. */
internal fun ComposeTestRule.menueOeffnen() {
    if (da("Was möchtest du tun?")) return
    dreiStriche()
    menuePunkt(ALLE_FUNKTIONEN_TITEL)
}

/** Einstellungen über die drei Striche, alles andere (Kachel, Anpassen, Hilfe) über „Alle Funktionen“ öffnen. */
internal fun ComposeTestRule.ausMenue(punkt: String) {
    if (punkt == "Einstellungen") dreiStriche() else menueOeffnen()
    menuePunkt(punkt)
}

/** Kachel oder Knopf auf „Alle Funktionen“ antippen. */
internal fun ComposeTestRule.menuePunkt(punkt: String) {
    onNode((hasContentDescription(punkt) or hasText(punkt)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
    ruhe()
}

private fun ComposeTestRule.ruhe() {
    waitForIdle()
    mainClock.advanceTimeBy(1000)
    waitForIdle()
}
