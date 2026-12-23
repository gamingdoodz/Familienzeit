package de.gamingdoodz.familienzeit.ui.einstellungen

import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Design
import de.gamingdoodz.familienzeit.ui.theme.LocalDesign
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import de.gamingdoodz.familienzeit.ui.theme.istDunkel
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.terminFarben

/** Auswahl des Designs: je eine kleine Vorschau in den echten Farben, Schriften und Formen. Zwei nebeneinander. */
@Composable
fun DesignWahl(einstellungen: Einstellungen, designs: List<Design>) {
    val haptik = rememberHaptik()
    val dunkel = istDunkel()
    val auswahl = MaterialTheme.colorScheme.primary
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        designs.chunked(2).forEach { reihe ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                reihe.forEach { d ->
                    DesignKachel(
                        d, dunkel, gewaehlt = einstellungen.design == d, auswahl = auswahl,
                        onClick = { haptik.tippen(); einstellungen.setzeDesign(d) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (reihe.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DesignKachel(d: Design, dunkel: Boolean, gewaehlt: Boolean, auswahl: Color, onClick: () -> Unit, modifier: Modifier) {
    val w = d.werte
    val schema = w.schema(dunkel)
    val form = RoundedCornerShape(20.dp)
    // Die Kachel zeigt sich im eigenen Design, so sieht man vorher, wie es wirkt
    MaterialTheme(colorScheme = schema, typography = w.schrift, shapes = w.formen) {
        CompositionLocalProvider(LocalDesign provides w, LocalContentColor provides schema.onSurface) {
            Column(
                modifier
                    .clip(form)
                    .background(schema.surface)
                    .border(if (gewaehlt) 3.dp else 1.dp, if (gewaehlt) auswahl else schema.outlineVariant, form)
                    .selectable(selected = gewaehlt, role = Role.RadioButton, onClick = onClick)
                    .semantics { contentDescription = "Design ${d.titel}: ${d.text}" }
                    .padding(10.dp),
            ) {
                Vorschau()
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clearAndSetSemantics {}) {
                    Text(
                        d.titel,
                        style = MaterialTheme.typography.titleMedium,
                        color = schema.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (gewaehlt) {
                        Box(Modifier.size(24.dp).background(auswahl, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Symbole.Haken, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Text(
                    d.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = schema.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

/** Mini-Woche: eine Tageskarte mit Datum und zwei Terminen in Personenfarben. */
@Composable
private fun Vorschau() {
    val schema = MaterialTheme.colorScheme
    val dunkel = istDunkel()
    val karte = kartenFarbe()
    val design = LocalDesign.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(karte)
            .then(if (design.schatten == null) Modifier.border(1.dp, schema.outlineVariant, MaterialTheme.shapes.medium) else Modifier)
            .padding(6.dp)
            .clearAndSetSemantics {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(30.dp, 38.dp).clip(MaterialTheme.shapes.small).background(schema.primary),
            contentAlignment = Alignment.Center,
        ) {
            // Kleine Vorschau: Schrift wächst nur begrenzt mit
            BegrenzteSchrift { Text("17", style = MaterialTheme.typography.labelLarge, color = schema.onPrimary, maxLines = 1) }
        }
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(1, 5).forEach { i ->
                val p = PersonFarben[i]
                val f = if (dunkel) p.dunkel else p.hell
                val tf = terminFarben(f)
                Row(
                    Modifier.fillMaxWidth().height(14.dp).clip(MaterialTheme.shapes.extraSmall).background(tf.flaeche),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (tf.streifen) Box(Modifier.width(3.dp).height(14.dp).background(f))
                    Spacer(Modifier.width(4.dp))
                    Box(Modifier.width(if (i == 1) 34.dp else 24.dp).height(5.dp).clip(CircleShape).background(tf.text.copy(alpha = 0.7f)))
                }
            }
        }
    }
}
