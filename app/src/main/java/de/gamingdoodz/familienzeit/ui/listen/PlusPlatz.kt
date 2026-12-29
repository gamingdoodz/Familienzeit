package de.gamingdoodz.familienzeit.ui.listen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.hilfe.Stelle
import de.gamingdoodz.familienzeit.ui.hilfe.tutorialStelle
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten

/**
 * Was der Plus-Knopf in der Leiste gerade tut („Neuer Termin“, „Neue Aufgabe“ …).
 * Der Plus sitzt fest in der Leiste unten (bzw. oben in der seitlichen Leiste), damit er nie etwas verdeckt.
 */
@Stable
class PlusAktion(
    val beschreibung: String,
    val langeBeschreibung: String?,
    val onLange: (() -> Unit)?,
    val onClick: () -> Unit,
)

/** Platz in der Leiste, in den sich der gerade sichtbare Bereich mit seinem Plus einträgt. */
@Stable
class PlusPlatz {
    var aktion by mutableStateOf<PlusAktion?>(null)
}

val LocalPlusPlatz = staticCompositionLocalOf<PlusPlatz?> { null }

/**
 * Trägt den Plus des Bereichs in die Leiste ein. Gibt false zurück, wenn es keine Leiste gibt
 * (alle Listen ausgeschaltet, Bilder ohne Rahmen): dann zeigt der Bereich seinen Plus selbst.
 * [aktiv] false (z. B. Kinder dürfen nichts anlegen): kein Plus.
 */
@Composable
fun plusInLeiste(
    beschreibung: String,
    aktiv: Boolean = true,
    langeBeschreibung: String? = null,
    onLange: (() -> Unit)? = null,
    onClick: () -> Unit,
): Boolean {
    val platz = LocalPlusPlatz.current ?: return false
    val klick by rememberUpdatedState(onClick)
    val lange by rememberUpdatedState(onLange)
    val aktion = remember(platz, beschreibung, langeBeschreibung, onLange != null) {
        PlusAktion(beschreibung, langeBeschreibung, if (onLange != null) ({ lange?.invoke() }) else null) { klick() }
    }
    DisposableEffect(platz, aktion, aktiv) {
        if (aktiv) platz.aktion = aktion
        onDispose { if (platz.aktion === aktion) platz.aktion = null }
    }
    return true
}

/** Runder Plus: gibt beim Drücken leicht nach und vibriert kurz; lange drücken, wenn der Bereich das kann. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RunderPlus(aktion: PlusAktion, modifier: Modifier = Modifier, groesse: Dp = 56.dp) {
    val haptik = rememberHaptik()
    val druck = remember { MutableInteractionSource() }
    val gedrueckt by druck.collectIsPressedAsState()
    val faktor by animateFloatAsState(if (gedrueckt) 0.9f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "Plus")
    val schema = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .tutorialStelle(Stelle.PLUS)
            .graphicsLayer { scaleX = faktor; scaleY = faktor }
            .size(groesse)
            .weicherSchatten(CircleShape, 8.dp)
            .clip(CircleShape)
            .background(schema.primary)
            .combinedClickable(
                interactionSource = druck,
                indication = ripple(color = schema.onPrimary),
                role = Role.Button,
                onClickLabel = aktion.beschreibung,
                onLongClickLabel = aktion.langeBeschreibung,
                onLongClick = aktion.onLange?.let { l -> { haptik.deutlich(); l() } },
                onClick = { haptik.tippen(); aktion.onClick() },
            )
            .semantics { contentDescription = aktion.beschreibung },
    ) {
        Icon(Symbole.PlusRund, contentDescription = null, tint = schema.onPrimary, modifier = Modifier.size(groesse * 0.46f))
    }
}
