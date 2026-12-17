package de.gamingdoodz.familienzeit.ui.termin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Sicht
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik

/**
 * „Wer sieht das?“: Alle, Nur ich oder Alle außer … (z. B. das Geburtstagskind beim Geschenk).
 * [andere] sind die Personen der Familie ohne die eigene (vor sich selbst verbergen geht nicht).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SichtWahl(t: Termin, andere: List<Person>, onAendern: (Termin) -> Unit) {
    val haptik = rememberHaptik()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SichtChip("Alle", Symbole.Familie, t.sicht == Sicht.ALLE) {
                haptik.tippen(); onAendern(t.copy(sicht = Sicht.ALLE, verborgenVor = emptyList()))
            }
            SichtChip("Nur ich", Symbole.Schloss, t.sicht == Sicht.NUR_ICH) {
                haptik.tippen(); onAendern(t.copy(sicht = Sicht.NUR_ICH, verborgenVor = emptyList()))
            }
            if (andere.isNotEmpty()) {
                SichtChip("Alle außer …", Symbole.AugeZu, t.sicht == Sicht.OHNE) {
                    haptik.tippen(); onAendern(t.copy(sicht = Sicht.OHNE))
                }
            }
        }

        AnimatedVisibility(
            visible = t.sicht == Sicht.OHNE,
            enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
            exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Wer soll es nicht sehen?", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    andere.forEach { p ->
                        val an = p.id in t.verborgenVor
                        PersonChip(p, an) {
                            haptik.tippen()
                            onAendern(t.copy(verborgenVor = if (an) t.verborgenVor - p.id else t.verborgenVor + p.id))
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = t.privat,
            enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
            exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
        ) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.tertiaryContainer) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Symbole.Schloss, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        sichtErklaerung(t, andere),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun SichtChip(text: String, symbol: ImageVector, an: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = an,
        onClick = onClick,
        label = { Text(text, style = MaterialTheme.typography.titleSmall) },
        leadingIcon = { Icon(symbol, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) },
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

/** Kurzer Satz, was die Wahl bewirkt. */
fun sichtErklaerung(t: Termin, personen: List<Person>): String {
    val nicht = "Nicht an der Wand, in der Kinderansicht, im Abo-Link oder bei Google."
    return when (t.sicht) {
        Sicht.ALLE -> ""
        Sicht.NUR_ICH -> "Nur du siehst diesen Termin, auch auf keinem anderen Handy. $nicht"
        Sicht.OHNE -> {
            val namen = personen.filter { it.id in t.verborgenVor }.map { it.name }
            when {
                namen.isEmpty() -> "Tippe an, wer ihn nicht sehen soll."
                else -> "${aufzaehlen(namen)} ${if (namen.size == 1) "sieht" else "sehen"} diesen Termin nicht, auch nicht auf dem eigenen Handy. $nicht"
            }
        }
    }
}

/** Kurzform für Details und Listen: „Nur für dich“, „Nicht für Lena“. */
fun sichtKurz(t: Termin, personen: List<Person>): String? = when (t.sicht) {
    Sicht.ALLE -> null
    Sicht.NUR_ICH -> "Nur für dich"
    Sicht.OHNE -> personen.filter { it.id in t.verborgenVor }.map { it.name }.takeIf { it.isNotEmpty() }
        ?.let { "Nicht für ${aufzaehlen(it)}" } ?: "Nicht für alle"
}

private fun aufzaehlen(namen: List<String>): String =
    if (namen.size <= 1) namen.joinToString() else namen.dropLast(1).joinToString(", ") + " und " + namen.last()
