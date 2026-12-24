package de.gamingdoodz.familienzeit.ui.einstellungen

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.BuildConfig

/** Impressum, auch ohne Internet lesbar. ANSCHRIFT und KONTAKT wie in server/pb_hooks/lib.js, der Name kommt beim Bauen dazu. */
internal object Impressum {
    const val NAME = BuildConfig.ANBIETER
    /** Ladungsfähige Anschrift, Zeilen mit \n. Leer = wird weggelassen. */
    const val ANSCHRIFT = ""
    const val KONTAKT = "hitradar.app@gmail.com"
}

/** Unterseite „Impressum“ in „Über die App“. */
@Composable
internal fun ImpressumSeite(gruppe: @Composable (@Composable ColumnScope.() -> Unit) -> Unit, ueberschrift: @Composable (String) -> Unit) {
    @Composable
    fun Absatz(text: String, fett: Boolean = false) = Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (fett) FontWeight.Bold else null,
        color = if (fett) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
    gruppe {
        ueberschrift("Anbieter")
        Absatz(listOf(Impressum.NAME, Impressum.ANSCHRIFT).filter { it.isNotBlank() }.joinToString("\n"), fett = true)
        Absatz("FamilienZeit ist ein privates, kostenloses Projekt ohne Werbung und ohne Einnahmen.")
        Absatz("E-Mail: ${Impressum.KONTAKT}")
    }
    gruppe {
        ueberschrift("Müll-Abholtermine")
        Absatz("Die Abholtermine holt die App direkt beim Abfallbetrieb oder Landkreis ab und übernimmt sie unverändert. Angaben ohne Gewähr: Maßgeblich sind immer die Angaben des Abfallbetriebs.")
    }
}
