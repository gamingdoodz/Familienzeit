package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Die ganze Zeile ist der Schalter: großer Tippbereich, und TalkBack liest Beschriftung und Zustand
 * zusammen („Ganztägig, Schalter, aus“). Den Switch in der Zeile dann mit `onCheckedChange = null` zeichnen.
 */
@Composable
fun Modifier.schalterZeile(an: Boolean, onAendern: (Boolean) -> Unit): Modifier {
    val haptik = rememberHaptik()
    return this
        .heightIn(min = 48.dp)
        .toggleable(value = an, role = Role.Switch) { neu -> haptik.schalter(neu); onAendern(neu) }
}
