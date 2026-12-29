package de.gamingdoodz.familienzeit

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import de.gamingdoodz.familienzeit.ui.listen.TEILEN_DRUCKEN_TITEL

/** Menü oben rechts aufklappen. */
internal fun ComposeTestRule.menueOeffnen() {
    onNodeWithContentDescription("Menü").performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
    mainClock.advanceTimeBy(1000)
    waitForIdle()
}

/** Menü oben rechts aufklappen und einen Punkt antippen, z. B. „Einstellungen“, auch wenn er unter „Teilen und drucken“ liegt. */
internal fun ComposeTestRule.ausMenue(punkt: String) {
    menueOeffnen()
    val ziel = hasText(punkt) and hasClickAction() and hasAnyAncestor(isPopup())
    if (onAllNodes(ziel).fetchSemanticsNodes().isEmpty()) menuePunkt(TEILEN_DRUCKEN_TITEL)
    menuePunkt(punkt)
}

/** Punkt im offenen Menü antippen. */
internal fun ComposeTestRule.menuePunkt(punkt: String) {
    onNode(hasText(punkt) and hasClickAction() and hasAnyAncestor(isPopup())).performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
    mainClock.advanceTimeBy(300)
    waitForIdle()
}
