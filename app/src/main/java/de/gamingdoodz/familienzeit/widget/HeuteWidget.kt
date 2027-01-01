package de.gamingdoodz.familienzeit.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Widget "Heute": was heute noch ansteht, danach morgen. */
class HeuteWidget : KalenderWidget(Ansicht.HEUTE)

class HeuteEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = HeuteWidget()
}

private val KURZ = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)

@Composable
fun HeuteInhalt(i: WidgetInhalt, f: WidgetFarben, scrollen: Boolean = true) {
    val context = LocalContext.current
    val kompakt = LocalSize.current.width < 200.dp
    val heute = i.heuteTag
    val plus = if (i.darfSchreiben) Ziele.neu(context, i.heute) else null
    WidgetRahmen(f) {
        Kopf(
            // Kalenderwoche nur, wenn sie ganz daneben passt
            oben = obenText(i.fuer, WidgetInhalt.WOCHENTAG.format(i.heute) + if (LocalSize.current.width >= 250.dp) " · " + de.gamingdoodz.familienzeit.ui.kalender.Zeitraum.kwText(i.heute) else ""),
            titel = if (LocalSize.current.width < 260.dp) KURZ.format(i.heute) else WidgetInhalt.DATUM.format(i.heute),
            f = f,
            klick = Ziele.tag(context, i.heute),
            plus = plus,
            kompakt = kompakt,
            obenFarbe = obenFarbe(i, f),
        )
        val schilder = listOfNotNull(heute.besonderes, "Beispielfamilie".takeIf { i.beispiel })
        // Flach: der Termin ist wichtiger als das Schild
        val niedrig = LocalSize.current.height < 150.dp
        if (schilder.isNotEmpty() && !kompakt && !niedrig) {
            Spacer(GlanceModifier.height(6.dp))
            Row {
                schilder.forEachIndexed { n, s ->
                    if (n > 0) Spacer(GlanceModifier.width(6.dp))
                    Schild(s, f)
                }
            }
        }
        Spacer(GlanceModifier.height(if (niedrig) 4.dp else 10.dp))
        val noch = i.nochHeute
        val morgen = i.morgen
        val eintraege = buildList {
            if (noch.isEmpty()) {
                add(Eintrag.Leer(if (heute.termine.isEmpty()) "Heute ist nichts geplant" else "Für heute ist alles geschafft", i.heute))
            }
            noch.forEach { add(Eintrag.Termin(it)) }
            if (morgen != null && morgen.termine.isNotEmpty()) {
                add(Eintrag.Tag(morgen))
                morgen.termine.forEach { add(Eintrag.Termin(it)) }
            }
        }
        Liste(eintraege, f, kompakt, scrollen)
    }
}
