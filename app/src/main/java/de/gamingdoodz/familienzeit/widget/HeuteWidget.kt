package de.gamingdoodz.familienzeit.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Widget "Heute": was heute noch ansteht, danach morgen. */
class HeuteWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(GROESSEN)
    override val previewSizeMode = SizeMode.Responsive(GROESSEN)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val quelle = WidgetQuelle.laden(context)
        provideContent { HeuteInhalt(quelle.inhalt(), quelle.farben()) }
    }

    // Vorschau in der Widget-Auswahl (ab Android 15): mit der Beispielfamilie
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { HeuteInhalt(WidgetQuelle.beispiel(), WidgetFarben(Darstellung.SYSTEM)) }
    }

    companion object {
        val GROESSEN = setOf(DpSize(120.dp, 120.dp), DpSize(200.dp, 120.dp), DpSize(260.dp, 200.dp))
    }
}

class HeuteEmpfaenger : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HeuteWidget()
}

private val KURZ = DateTimeFormatter.ofPattern("EE, d. MMM", Locale.GERMAN)

@Composable
fun HeuteInhalt(i: WidgetInhalt, f: WidgetFarben) {
    val context = LocalContext.current
    val kompakt = LocalSize.current.width < 200.dp
    val heute = i.heuteTag
    val plus = if (i.darfSchreiben) Ziele.neu(context, i.heute) else null
    WidgetRahmen(f) {
        Kopf(
            oben = if (kompakt) "Heute" else WidgetInhalt.WOCHENTAG.format(i.heute),
            titel = if (kompakt) KURZ.format(i.heute) else WidgetInhalt.DATUM.format(i.heute),
            f = f,
            klick = Ziele.tag(context, i.heute),
            plus = plus,
            kompakt = kompakt,
        )
        val schilder = listOfNotNull(heute.besonderes, "Beispielfamilie".takeIf { i.beispiel })
        if (schilder.isNotEmpty() && !kompakt) {
            Spacer(GlanceModifier.height(6.dp))
            Row {
                schilder.forEachIndexed { n, s ->
                    if (n > 0) Spacer(GlanceModifier.width(6.dp))
                    Schild(s, f)
                }
            }
        }
        Spacer(GlanceModifier.height(10.dp))
        val noch = i.nochHeute
        val morgen = i.morgen
        LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            if (noch.isEmpty()) {
                item {
                    LeerKarte(
                        text = if (heute.termine.isEmpty()) "Heute ist nichts geplant ☀️" else "Für heute ist alles geschafft 🌙",
                        f = f,
                        klick = Ziele.tag(context, i.heute),
                    )
                }
            }
            noch.forEach { t -> item { TerminZeile(t, f, kompakt, Ziele.termin(context, t)) } }
            if (morgen != null && morgen.termine.isNotEmpty()) {
                item { Abschnitt(morgen, f, Ziele.tag(context, morgen.tag)) }
                morgen.termine.forEach { t -> item { TerminZeile(t, f, kompakt, Ziele.termin(context, t)) } }
            }
        }
    }
}
