package de.gamingdoodz.familienzeit

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction

/** Menü oben rechts aufklappen. */
internal fun ComposeTestRule.menueOeffnen() {
    onNodeWithContentDescription("Menü").performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
    mainClock.advanceTimeBy(1000)
    waitForIdle()
}

/** Menü oben rechts aufklappen und einen Punkt antippen, z. B. „Einstellungen“. */
internal fun ComposeTestRule.ausMenue(punkt: String) {
    menueOeffnen()
    onNode(hasText(punkt) and hasClickAction() and hasAnyAncestor(isPopup())).performSemanticsAction(SemanticsActions.OnClick)
}
