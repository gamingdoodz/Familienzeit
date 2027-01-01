package de.gamingdoodz.familienzeit.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle

/** Widget "Woche": Leiste mit den nächsten 7 Tagen, darunter alle Termine nach Tagen. */
class WocheWidget : KalenderWidget(Ansicht.WOCHE)

class WocheEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = WocheWidget()
}

@Composable
fun WocheInhalt(i: WidgetInhalt, f: WidgetFarben, scrollen: Boolean = true) {
    val context = LocalContext.current
    val groesse = LocalSize.current
    // Schmal passen sieben Tage nicht nebeneinander: dann nur die Liste
    val mitLeiste = groesse.width >= 230.dp
    // Mittelhoch: kleiner Kopf, unter der Leiste trotzdem die nächsten Termine
    val hoch = groesse.height >= 240.dp || !mitLeiste
    val mitListe = hoch || groesse.height >= 180.dp
    // Heute nur, was noch kommt
    val tage = i.tage.map { t -> t.copy(termine = t.termine.filter { !it.vorbei }) }.filter { it.termine.isNotEmpty() }
    // Klein und ohne Leiste: der erste Tag steht gleich im Titel, so bleibt Platz für den Termin
    val tagImTitel = if (!mitLeiste && groesse.height < 150.dp) tage.firstOrNull() else null
    WidgetRahmen(f) {
        Kopf(
            // Flach: nur eine Zeile, damit die Leiste Platz hat
            oben = if (!hoch) "" else obenText(i.fuer, (if (i.beispiel) "Nächste 7 Tage · Beispiel" else "Nächste 7 Tage") + if (groesse.width >= 300.dp && i.fuer == null) " · " + de.gamingdoodz.familienzeit.ui.kalender.Zeitraum.kwText(i.heute) else ""),
            titel = tagImTitel?.kurzTitel ?: if (groesse.width < 300.dp) WidgetInhalt.kurzZeitraum(i.tage) else i.zeitraum,
            f = f,
            klick = Ziele.kalender(context),
            plus = if (i.darfSchreiben && hoch) Ziele.neu(context, i.heute) else null,
            kompakt = !hoch || !mitLeiste,
            obenFarbe = obenFarbe(i, f),
        )
        Spacer(GlanceModifier.height(if (hoch) 10.dp else 6.dp))
        if (mitLeiste) Wochenleiste(i, f, kreis = if (hoch) 32.dp else 28.dp)
        if (mitListe) {
            if (mitLeiste) Spacer(GlanceModifier.height(4.dp))
            val eintraege = buildList {
                if (tage.isEmpty()) add(Eintrag.Leer("Eine ruhige Woche", null))
                tage.forEach { tag ->
                    // Wenig Platz: „Heute“ ist schon in der Leiste hervorgehoben
                    if (tag != tagImTitel && (hoch || tag.tag != i.heute)) add(Eintrag.Tag(tag))
                    tag.termine.forEach { add(Eintrag.Termin(it)) }
                }
            }
            Liste(eintraege, f, kompakt = groesse.width < 280.dp, scrollen = scrollen)
        }
    }
}

/** Sieben Tage nebeneinander: Wochentag, Datum (heute als Kreis), Punkte in den Farben der Personen. */
@Composable
private fun Wochenleiste(i: WidgetInhalt, f: WidgetFarben, kreis: Dp) {
    val context = LocalContext.current
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        i.tage.forEach { tag ->
            val istHeute = tag.tag == i.heute
            val anzahl = tag.termine.size
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .padding(vertical = 2.dp)
                    .clickable(Ziele.tag(context, tag.tag))
                    .semantics {
                        contentDescription = buildString {
                            append(if (istHeute) "Heute, " else "")
                            append(WidgetInhalt.WOCHENTAG.format(tag.tag)).append(' ')
                            append(WidgetInhalt.DATUM.format(tag.tag)).append(", ")
                            append(
                                when (anzahl) {
                                    0 -> "keine Termine"
                                    1 -> "1 Termin"
                                    else -> "$anzahl Termine"
                                },
                            )
                            tag.besonderes?.let { append(", ").append(it) }
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = tag.kurz,
                    maxLines = 1,
                    style = TextStyle(
                        color = if (istHeute) f.primaer else if (tag.schulfrei) f.akzent else f.textLeise,
                        fontSize = 11.sp,
                        fontWeight = if (istHeute) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    ),
                )
                Spacer(GlanceModifier.height(2.dp))
                val rund = if (istHeute) GlanceModifier.size(kreis).flaeche(f.primaer, Form.KREIS) else GlanceModifier.size(kreis)
                Box(modifier = rund, contentAlignment = Alignment.Center) {
                    Text(
                        text = tag.tag.dayOfMonth.toString(),
                        maxLines = 1,
                        style = TextStyle(
                            color = when {
                                istHeute -> f.aufPrimaer
                                tag.schulfrei -> f.akzent
                                else -> f.text
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
                Spacer(GlanceModifier.height(3.dp))
                Row(modifier = GlanceModifier.height(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    tag.punkte.forEachIndexed { n, farbe ->
                        if (n > 0) Spacer(GlanceModifier.width(3.dp))
                        Punkt(f.person(farbe))
                    }
                }
            }
        }
    }
}
