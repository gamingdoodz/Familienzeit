package de.gamingdoodz.familienzeit.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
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
import de.gamingdoodz.familienzeit.einstellungen.Darstellung

/** Widget "Woche": Leiste mit den nächsten 7 Tagen, darunter alle Termine nach Tagen. */
class WocheWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(GROESSEN)
    override val previewSizeMode = SizeMode.Responsive(GROESSEN)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val quelle = WidgetQuelle.laden(context)
        provideContent { WocheInhalt(quelle.inhalt(), quelle.farben()) }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { WocheInhalt(WidgetQuelle.beispiel(), WidgetFarben(Darstellung.SYSTEM)) }
    }

    companion object {
        val GROESSEN = setOf(DpSize(250.dp, 110.dp), DpSize(250.dp, 200.dp), DpSize(320.dp, 300.dp))
    }
}

class WocheEmpfaenger : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WocheWidget()
}

@Composable
fun WocheInhalt(i: WidgetInhalt, f: WidgetFarben, scrollen: Boolean = true) {
    val context = LocalContext.current
    val groesse = LocalSize.current
    val mitListe = groesse.height >= 180.dp
    WidgetRahmen(f) {
        Kopf(
            // Flach: nur eine Zeile, damit die Leiste Platz hat
            oben = if (!mitListe) "" else if (i.beispiel) "Nächste 7 Tage · Beispiel" else "Nächste 7 Tage",
            titel = i.zeitraum,
            f = f,
            klick = Ziele.kalender(context),
            plus = if (i.darfSchreiben && mitListe) Ziele.neu(context, i.heute) else null,
            kompakt = !mitListe,
        )
        Spacer(GlanceModifier.height(if (mitListe) 10.dp else 6.dp))
        Wochenleiste(i, f, kreis = if (mitListe) 32.dp else 28.dp)
        if (mitListe) {
            Spacer(GlanceModifier.height(4.dp))
            // Heute nur, was noch kommt
            val tage = i.tage.map { t -> t.copy(termine = t.termine.filter { !it.vorbei }) }.filter { it.termine.isNotEmpty() }
            val eintraege = buildList {
                if (tage.isEmpty()) add(Eintrag.Leer("Eine ruhige Woche 🌿", null))
                tage.forEach { tag ->
                    add(Eintrag.Tag(tag))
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
