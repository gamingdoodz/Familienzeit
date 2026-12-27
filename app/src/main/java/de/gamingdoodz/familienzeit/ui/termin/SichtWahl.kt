package de.gamingdoodz.familienzeit.ui.termin

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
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

/** Eine Zeile für den zugeklappten Zustand. */
fun sichtKurz(t: Termin): String = when (t.sicht) {
    Sicht.ALLE -> "Alle"
    Sicht.NUR_ICH -> "Nur ich"
    Sicht.NUR_FUER -> "Nur für …"
    Sicht.OHNE -> "Alle außer …"
}

/**
 * „Wer sieht das?“: Alle, Nur ich, Nur für … (nur gewählte Personen) oder Alle außer … (z. B. das Geburtstagskind
 * beim Geschenk). [andere] sind die Personen der Familie ohne die eigene (wer es einstellt, sieht es immer).
 * [mitMoeglich]: der Server kennt „Nur für …“ schon.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SichtWahl(t: Termin, andere: List<Person>, mitMoeglich: Boolean = true, onAendern: (Termin) -> Unit) {
    val haptik = rememberHaptik()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SichtChip("Alle", Symbole.Familie, t.sicht == Sicht.ALLE) {
                haptik.tippen(); onAendern(t.copy(sicht = Sicht.ALLE))
            }
            SichtChip("Nur ich", Symbole.Schloss, t.sicht == Sicht.NUR_ICH) {
                haptik.tippen(); onAendern(t.copy(sicht = Sicht.NUR_ICH))
            }
            if (andere.isNotEmpty() && (mitMoeglich || t.sicht == Sicht.NUR_FUER)) {
                SichtChip("Nur für …", Symbole.Person, t.sicht == Sicht.NUR_FUER) {
                    haptik.tippen(); onAendern(t.copy(sicht = Sicht.NUR_FUER))
                }
            }
            if (andere.isNotEmpty()) {
                SichtChip("Alle außer …", Symbole.AugeZu, t.sicht == Sicht.OHNE) {
                    haptik.tippen(); onAendern(t.copy(sicht = Sicht.OHNE))
                }
            }
        }

        PersonenAuswahl(t.sicht == Sicht.NUR_FUER, "Wer darf es noch sehen?", andere, t.nurFuer) {
            haptik.tippen(); onAendern(t.copy(nurFuer = it))
        }
        PersonenAuswahl(t.sicht == Sicht.OHNE, "Wer soll es nicht sehen?", andere, t.verborgenVor) {
            haptik.tippen(); onAendern(t.copy(verborgenVor = it))
        }

        AnimatedVisibility(
            visible = t.privat,
            enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
            exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Hinweis(Symbole.Schloss, sichtErklaerung(t, andere), warnung = false)
                ohneHandyWarnung(t, andere)?.let { Hinweis(Symbole.Warnung, it, warnung = "zweimal" in it) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonenAuswahl(sichtbar: Boolean, titel: String, personen: List<Person>, gewaehlt: List<String>, onAendern: (List<String>) -> Unit) {
    AnimatedVisibility(
        visible = sichtbar,
        enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
        exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titel, style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                personen.forEach { p ->
                    val an = p.id in gewaehlt
                    PersonChip(p, an) { onAendern(if (an) gewaehlt - p.id else gewaehlt + p.id) }
                }
            }
        }
    }
}

@Composable
private fun Hinweis(symbol: ImageVector, text: String, warnung: Boolean) {
    val schema = MaterialTheme.colorScheme
    val hinter = if (warnung) schema.errorContainer else schema.tertiaryContainer
    val vorne = if (warnung) schema.onErrorContainer else schema.onTertiaryContainer
    Surface(shape = MaterialTheme.shapes.extraLarge, color = hinter) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(symbol, contentDescription = null, tint = vorne, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = vorne)
        }
    }
}

@Composable
private fun SichtChip(text: String, symbol: ImageVector, an: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = an,
        onClick = onClick,
        label = { KnopfText(text, style = MaterialTheme.typography.titleSmall) },
        leadingIcon = { Icon(symbol, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) },
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

/** Kurzer Satz, was die Wahl bewirkt. */
fun sichtErklaerung(t: Termin, personen: List<Person>): String {
    return when (t.sicht) {
        Sicht.ALLE -> ""
        Sicht.NUR_ICH -> "Nur du siehst ihn. Kein anderes Handy, nicht an der Wand."
        Sicht.NUR_FUER -> {
            val namen = personen.filter { it.id in t.nurFuer }.map { it.name }
            if (namen.isEmpty()) "Tippe an, wer ihn noch sehen darf. Sonst siehst nur du ihn."
            else "Nur du und ${aufzaehlen(namen)} seht ihn. Alle anderen nicht, auch nicht an der Wand."
        }
        Sicht.OHNE -> {
            val namen = personen.filter { it.id in t.verborgenVor }.map { it.name }
            when {
                namen.isEmpty() -> "Tippe an, wer ihn nicht sehen soll."
                else -> "${aufzaehlen(namen)} ${if (namen.size == 1) "sieht" else "sehen"} ihn nicht, auch nicht auf dem eigenen Handy oder an der Wand."
            }
        }
    }
}

/**
 * „Alle außer …“ wirkt nur auf Handys, die mit der Person verbunden sind. Steht jemand doppelt in der Familie
 * (von Hand angelegt und später selbst beigetreten) oder hat kein eigenes Handy verbunden, sieht er den Termin
 * womöglich doch. Dann warnen und „Nur für …“ empfehlen.
 */
fun ohneHandyWarnung(t: Termin, personen: List<Person>): String? {
    if (t.sicht != Sicht.OHNE) return null
    val gewaehlt = personen.filter { it.id in t.verborgenVor }
    fun gleich(a: Person, b: Person) = a.name.trim().equals(b.name.trim(), ignoreCase = true)
    val doppelt = gewaehlt.firstOrNull { p -> personen.any { it.id != p.id && it.id !in t.verborgenVor && gleich(it, p) } }
    if (doppelt != null) return "${doppelt.name} steht zweimal in der Familie. Tippe beide an, sonst sieht ${doppelt.name} den Termin vielleicht doch."
    val ohne = gewaehlt.filter { it.nutzer == null }.map { it.name }
    if (ohne.isEmpty()) return null
    return "${aufzaehlen(ohne)} ${if (ohne.size == 1) "hat" else "haben"} kein Handy mit FamilienZeit verbunden. " +
        "Nutzt ${if (ohne.size == 1) "sie oder er" else "jemand davon"} die App doch, ist sicherer: „Nur für …“."
}

/** Kurzform für Details und Listen: „Nur für dich“, „Nur für Papa“, „Nicht für Lena“. */
fun sichtKurz(t: Termin, personen: List<Person>): String? = when (t.sicht) {
    Sicht.ALLE -> null
    Sicht.NUR_ICH -> "Nur für dich"
    Sicht.NUR_FUER -> personen.filter { it.id in t.nurFuer }.map { it.name }.takeIf { it.isNotEmpty() }
        ?.let { "Nur für ${aufzaehlen(it)}" } ?: "Nur für dich"
    Sicht.OHNE -> personen.filter { it.id in t.verborgenVor }.map { it.name }.takeIf { it.isNotEmpty() }
        ?.let { "Nicht für ${aufzaehlen(it)}" } ?: "Nicht für alle"
}

private fun aufzaehlen(namen: List<String>): String =
    if (namen.size <= 1) namen.joinToString() else namen.dropLast(1).joinToString(", ") + " und " + namen.last()
