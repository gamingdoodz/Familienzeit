package de.gamingdoodz.familienzeit.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.lazy.LazyColumn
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

/** Widget "Planer": Tage als Zeilen, für jede Person eine Spalte, wie der Familienplaner an der Wand. */
class PlanerWidget : KalenderWidget(Ansicht.PLANER)

class PlanerEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = PlanerWidget()
}

private val DATUM_BREITE = 40.dp

@Composable
fun PlanerInhalt(p: WidgetPlaner, f: WidgetFarben, scrollen: Boolean = true) {
    val context = LocalContext.current
    val groesse = LocalSize.current
    val kompakt = groesse.width < 260.dp
    val i = p.inhalt
    WidgetRahmen(f) {
        Kopf(
            oben = if (i.beispiel) "Planer · Beispiel" else "Planer",
            titel = i.zeitraum,
            f = f,
            klick = Ziele.kalender(context),
            plus = if (i.darfSchreiben && !kompakt) Ziele.neu(context, i.heute) else null,
            kompakt = kompakt,
        )
        Spacer(GlanceModifier.height(8.dp))
        // Köpfe der Spalten: Kreis mit Buchstabe oder Symbol in der Personenfarbe, darunter der Name
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(GlanceModifier.width(DATUM_BREITE))
            p.spalten.forEach { s ->
                Column(
                    modifier = GlanceModifier.defaultWeight().semantics { contentDescription = s.name },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val rund = if (kompakt) 24.dp else 28.dp
                    Box(modifier = GlanceModifier.size(rund).flaeche(f.person(s.farbe), Form.KREIS), contentAlignment = Alignment.Center) {
                        Text(
                            text = s.zeichen,
                            maxLines = 1,
                            style = TextStyle(color = f.aufPrimaer, fontSize = if (kompakt) 12.sp else 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                        )
                    }
                    if (!kompakt) {
                        Text(
                            text = s.name,
                            maxLines = 1,
                            style = TextStyle(color = f.textLeise, fontSize = 11.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center),
                        )
                    }
                }
            }
        }
        Spacer(GlanceModifier.height(6.dp))
        val m = GlanceModifier.fillMaxWidth().defaultWeight()
        val zeile: @Composable (PlanerZeile) -> Unit = { z -> PlanerTag(z, p.spalten, i, f, kompakt) }
        if (scrollen) {
            LazyColumn(modifier = m) { p.zeilen.forEach { z -> item { zeile(z) } } }
        } else {
            Column(modifier = m) { p.zeilen.forEach { zeile(it) } }
        }
    }
}

/** Ein Tag: links Wochentag und Datum, daneben je Person die Termine als kleine Farbflächen. */
@Composable
private fun PlanerTag(z: PlanerZeile, spalten: List<PlanerSpalte>, i: WidgetInhalt, f: WidgetFarben, kompakt: Boolean) {
    val context = LocalContext.current
    val tag = z.tag
    val istHeute = tag.tag == i.heute
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .flaeche(if (istHeute) f.karteJetzt else f.karte, Form.KARTE)
                .padding(vertical = 5.dp, horizontal = 3.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = GlanceModifier
                    .width(DATUM_BREITE - 3.dp)
                    .clickable(Ziele.tag(context, tag.tag))
                    .semantics {
                        val anzahl = tag.termine.size
                        contentDescription = buildString {
                            if (istHeute) append("Heute, ")
                            append(WidgetInhalt.WOCHENTAG.format(tag.tag)).append(' ').append(WidgetInhalt.DATUM.format(tag.tag)).append(", ")
                            append(if (anzahl == 0) "keine Termine" else if (anzahl == 1) "1 Termin" else "$anzahl Termine")
                            tag.besonderes?.let { append(", ").append(it) }
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (istHeute) "Heute" else tag.kurz,
                    maxLines = 1,
                    style = TextStyle(
                        color = if (istHeute) f.aufKarteJetzt else if (tag.schulfrei) f.akzent else f.textLeise,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    ),
                )
                Text(
                    text = tag.tag.dayOfMonth.toString(),
                    maxLines = 1,
                    style = TextStyle(
                        color = if (istHeute) f.aufKarteJetzt else if (tag.schulfrei) f.akzent else f.text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
            z.zellen.forEachIndexed { n, termine -> Zelle(termine, spalten[n].farbe, tag, f, kompakt) }
        }
        Spacer(GlanceModifier.height(4.dp))
    }
}

@Composable
private fun androidx.glance.layout.RowScope.Zelle(termine: List<WidgetTermin>, spaltenFarbe: Int, tag: WidgetTag, f: WidgetFarben, kompakt: Boolean) {
    val context = LocalContext.current
    val zeigen = if (termine.size > 2) termine.take(1) else termine
    Column(modifier = GlanceModifier.defaultWeight().padding(horizontal = 2.dp)) {
        if (termine.isEmpty()) {
            // Leere Zelle: Tippen öffnet den Tag
            Box(modifier = GlanceModifier.fillMaxWidth().height(34.dp).clickable(Ziele.tag(context, tag.tag))) {}
        }
        zeigen.forEachIndexed { n, t ->
            if (n > 0) Spacer(GlanceModifier.height(3.dp))
            Pille(t, spaltenFarbe, f, kompakt)
        }
        if (termine.size > 2) {
            Spacer(GlanceModifier.height(3.dp))
            Box(
                modifier = GlanceModifier.fillMaxWidth().flaeche(f.linie, Form.KLEIN).padding(vertical = 2.dp).clickable(Ziele.tag(context, tag.tag)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+${termine.size - 1}",
                    maxLines = 1,
                    style = TextStyle(color = f.text, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                )
            }
        }
    }
}

/** Kleiner Termin: Uhrzeit fett, darunter der Titel, auf einer Fläche in der Personenfarbe. */
@Composable
private fun Pille(t: WidgetTermin, spaltenFarbe: Int, f: WidgetFarben, kompakt: Boolean) {
    val context = LocalContext.current
    // In der Spalte einer Person in deren Farbe, unter „Alle“ in der Farbe der App
    val farbe = spaltenFarbe
    val uhr = t.zeit.substringBefore(" ").takeIf { it.length in 4..5 && it[it.length - 3] == ':' }
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .flaeche(f.personFlaeche(farbe), Form.KLEIN)
            .padding(horizontal = 4.dp, vertical = 3.dp)
            .clickable(Ziele.termin(context, t))
            .semantics { contentDescription = t.beschreibung },
    ) {
        if (uhr != null && !kompakt) {
            Text(
                text = uhr,
                maxLines = 1,
                style = TextStyle(color = f.person(farbe), fontSize = 10.sp, fontWeight = FontWeight.Bold),
            )
        }
        Text(
            text = t.titel.ifBlank { "Termin" },
            maxLines = 2,
            style = TextStyle(
                color = if (t.vorbei) f.textLeise else f.text,
                fontSize = if (kompakt) 10.sp else 11.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}
