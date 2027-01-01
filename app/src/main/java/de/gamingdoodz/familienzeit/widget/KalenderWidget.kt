package de.gamingdoodz.familienzeit.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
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
import androidx.glance.unit.ColorProvider
import de.gamingdoodz.familienzeit.R
import de.gamingdoodz.familienzeit.einstellungen.Darstellung

/**
 * Grundlage aller Kalender-Widgets. Jedes Widget startet mit seiner Ansicht ([standard]);
 * beim Einrichten (und später über „Einstellungen“ am Widget) lassen sich Ansicht und Person ändern.
 */
abstract class KalenderWidget(private val standard: Ansicht) : GlanceAppWidget() {
    // Genaue Größe: das Widget passt sich beim Größerziehen an (Monat füllt, Liste zeigt mehr)
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = SizeMode.Responsive(setOf(vorschauGroesse(standard)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val quelle = WidgetQuelle.laden(context)
        WidgetWahl.laden(context)
        val nr = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            val wahl = WidgetWahl.von(nr)
            val f = quelle.farben()
            val ansicht = wahl.ansicht ?: standard
            val person = wahl.person.takeIf { ansicht.mitPerson }
            when (ansicht) {
                Ansicht.HEUTE -> HeuteInhalt(quelle.inhalt(person), f)
                Ansicht.WOCHE -> WocheInhalt(quelle.inhalt(person), f)
                Ansicht.MONAT -> MonatInhalt(quelle.monat(wahl.versatz, person), f, quelle.darfSchreiben(), wahl.versatz)
                Ansicht.TERMINE -> TermineInhalt(quelle.inhalt(person, TERMINE_TAGE), f)
                Ansicht.FAMILIE -> FamilieInhalt(quelle.familie(), quelle.inhalt(), f)
                Ansicht.PLANER -> PlanerInhalt(quelle.planer(), f)
            }
        }
    }

    // Vorschau in der Widget-Auswahl (ab Android 15): mit der Beispielfamilie
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { Vorschau(standard, WidgetFarben(Darstellung.SYSTEM)) }
    }

    companion object {
        const val TERMINE_TAGE = 28

        fun vorschauGroesse(a: Ansicht): DpSize = when (a) {
            Ansicht.HEUTE -> DpSize(260.dp, 200.dp)
            Ansicht.WOCHE -> DpSize(320.dp, 300.dp)
            Ansicht.MONAT -> DpSize(320.dp, 320.dp)
            Ansicht.TERMINE -> DpSize(280.dp, 300.dp)
            Ansicht.FAMILIE -> DpSize(280.dp, 260.dp)
            Ansicht.PLANER -> DpSize(330.dp, 360.dp)
        }
    }
}

/** Gemeinsamer Empfänger: räumt die Einstellungen eines entfernten Widgets weg. */
abstract class KalenderEmpfaenger : GlanceAppWidgetReceiver() {
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        WidgetWahl.entfernen(context, appWidgetIds)
    }
}

/** Widget "Monat": der ganze Monat als Raster mit Punkten in den Personenfarben, zum Blättern. */
class MonatWidget : KalenderWidget(Ansicht.MONAT)

class MonatEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = MonatWidget()
}

/** Widget "Nächste Termine": alles der nächsten 4 Wochen als Liste, leere Tage fallen weg. */
class TermineWidget : KalenderWidget(Ansicht.TERMINE)

class TermineEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = TermineWidget()
}

/** Widget "Wer hat was": jede Person mit ihrem nächsten Termin. */
class FamilieWidget : KalenderWidget(Ansicht.FAMILIE)

class FamilieEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = FamilieWidget()
}

/** Widget "Planer": Tage als Zeilen, jede Person eine Spalte. */
class PlanerWidget : KalenderWidget(Ansicht.PLANER)

class PlanerEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = PlanerWidget()
}

/** Bilder für die Widget-Auswahl. */
@Composable
internal fun Vorschau(a: Ansicht, f: WidgetFarben) {
    when (a) {
        Ansicht.HEUTE -> HeuteInhalt(WidgetQuelle.beispiel(), f)
        Ansicht.WOCHE -> WocheInhalt(WidgetQuelle.beispiel(), f)
        Ansicht.MONAT -> MonatInhalt(WidgetQuelle.beispielMonat(), f, darfSchreiben = true, versatz = 0)
        Ansicht.TERMINE -> TermineInhalt(WidgetQuelle.beispiel(KalenderWidget.TERMINE_TAGE), f)
        Ansicht.FAMILIE -> FamilieInhalt(WidgetQuelle.beispielFamilie(), WidgetQuelle.beispiel(), f)
        Ansicht.PLANER -> PlanerInhalt(WidgetQuelle.beispielPlaner(), f)
    }
}

/** Kleine Zeile über dem Titel, mit dem Namen, wenn das Widget nur eine Person zeigt: "LENA · MITTWOCH". */
internal fun obenText(fuer: String?, text: String): String = if (fuer == null) text else "$fuer · $text"

internal fun obenFarbe(i: WidgetInhalt, f: WidgetFarben): ColorProvider? = if (i.fuer != null) f.person(i.fuerFarbe) else null

// ---------------------------------------------------------------- Monat

@Composable
fun MonatInhalt(m: WidgetMonat, f: WidgetFarben, darfSchreiben: Boolean, versatz: Int) {
    val context = LocalContext.current
    val groesse = LocalSize.current
    val kompakt = groesse.width < 260.dp || groesse.height < 250.dp
    WidgetRahmen(f) {
        Kopf(
            oben = when {
                kompakt -> ""
                !m.istAktuell -> "Zurück zu heute"
                // Statt „Monat“ die Kalenderwoche von heute
                else -> obenText(m.fuer, de.gamingdoodz.familienzeit.ui.kalender.Zeitraum.kwText(m.heute))
            },
            titel = m.titel,
            titelKurz = m.titelKurz,
            f = f,
            klick = if (m.istAktuell) Ziele.kalender(context) else blaettern(0),
            plus = null,
            kompakt = kompakt,
            obenFarbe = if (m.fuer != null) f.person(m.fuerFarbe) else null,
            rechts = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pfeil(R.drawable.widget_pfeil_zurueck, "Monat davor", f, blaettern(-1), if (kompakt) 34.dp else 40.dp)
                    Spacer(GlanceModifier.width(6.dp))
                    Pfeil(R.drawable.widget_pfeil_vor, "Nächster Monat", f, blaettern(1), if (kompakt) 34.dp else 40.dp)
                }
            },
        )
        Spacer(GlanceModifier.height(if (kompakt) 4.dp else 8.dp))
        if (groesse.width < 175.dp || groesse.height < 150.dp) {
            ZuKlein("📅", "Für den Monat das Widget etwas größer ziehen", f, Ziele.kalender(context))
            return@WidgetRahmen
        }
        // Wochentage
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            WidgetMonat.WOCHENTAGE.forEach { (w, wochenende) ->
                Text(
                    text = w,
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(
                        color = if (wochenende) f.akzent else f.textLeise,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }
        Spacer(GlanceModifier.height(2.dp))
        // Kreis und Punkte nach der Höhe einer Zeile, damit nichts abgeschnitten wird
        val schrift = context.resources.configuration.fontScale.coerceAtLeast(1f)
        val kopf = (if (kompakt) 86f else 110f) + 14f * (schrift - 1f) * 3
        val zeile = ((groesse.height.value - kopf) / m.wochen.size.coerceAtLeast(1)).coerceAtLeast(16f)
        val mitPunkten = zeile >= 34f
        val kreis = (zeile - if (mitPunkten) 9f else 2f).coerceIn(16f, 30f).dp
        Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            m.wochen.forEach { woche ->
                Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                    woche.forEach { tag -> MonatsZelle(tag, f, kreis, mitPunkten) }
                }
            }
        }
    }
}

@Composable
private fun androidx.glance.layout.RowScope.MonatsZelle(tag: MonatsTag, f: WidgetFarben, kreis: androidx.compose.ui.unit.Dp, mitPunkten: Boolean) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .defaultWeight()
            .fillMaxHeight()
            .clickable(Ziele.tag(context, tag.tag))
            .semantics {
                contentDescription = buildString {
                    if (tag.heute) append("Heute, ")
                    append(WidgetInhalt.WOCHENTAG.format(tag.tag)).append(' ').append(WidgetInhalt.DATUM.format(tag.tag)).append(", ")
                    append(
                        when (tag.anzahl) {
                            0 -> "keine Termine"
                            1 -> "1 Termin"
                            else -> "${tag.anzahl} Termine"
                        },
                    )
                    tag.besonderes?.let { append(", ").append(it) }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val rund = when {
            tag.heute -> GlanceModifier.size(kreis).flaeche(f.primaer, Form.KREIS)
            tag.besonderes != null && tag.imMonat -> GlanceModifier.size(kreis).flaeche(f.schild, Form.KREIS)
            else -> GlanceModifier.size(kreis)
        }
        Box(modifier = rund, contentAlignment = Alignment.Center) {
            Text(
                text = tag.tag.dayOfMonth.toString(),
                maxLines = 1,
                style = TextStyle(
                    color = when {
                        tag.heute -> f.aufPrimaer
                        !tag.imMonat -> f.textBlass
                        tag.besonderes != null -> f.aufSchild
                        else -> f.text
                    },
                    fontSize = if (kreis < 22.dp) 12.sp else if (kreis < 28.dp) 13.sp else 15.sp,
                    fontWeight = if (tag.heute || tag.anzahl > 0) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                ),
            )
        }
        if (mitPunkten) {
            Spacer(GlanceModifier.height(2.dp))
            Row(modifier = GlanceModifier.height(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (tag.imMonat) {
                    tag.punkte.forEachIndexed { n, farbe ->
                        if (n > 0) Spacer(GlanceModifier.width(2.dp))
                        Punkt(f.person(farbe))
                    }
                }
            }
        }
    }
}

private fun blaettern(schritt: Int): Action =
    actionRunCallback<MonatBlaettern>(actionParametersOf(MonatBlaettern.SCHRITT to schritt))

@Composable
private fun Pfeil(bild: Int, text: String, f: WidgetFarben, klick: Action, groesse: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = GlanceModifier.size(groesse).flaeche(f.karte, Form.KREIS).clickable(klick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(bild),
            contentDescription = text,
            modifier = GlanceModifier.size(groesse / 2),
            colorFilter = ColorFilter.tint(f.primaer),
        )
    }
}

// ---------------------------------------------------------------- Nächste Termine

@Composable
fun TermineInhalt(i: WidgetInhalt, f: WidgetFarben, scrollen: Boolean = true) {
    val context = LocalContext.current
    val kompakt = LocalSize.current.width < 240.dp
    val tage = i.tage.map { t -> t.copy(termine = t.termine.filter { !it.vorbei }) }.filter { it.termine.isNotEmpty() }
    // Flach: der erste Tag steht gleich im Titel, so bleibt Platz für den Termin
    val tagImTitel = if (LocalSize.current.height < 150.dp) tage.firstOrNull() else null
    WidgetRahmen(f) {
        Kopf(
            oben = obenText(i.fuer, if (i.beispiel) "Nächste Termine · Beispiel" else "Nächste Termine"),
            titel = tagImTitel?.titel ?: if (LocalSize.current.width < 300.dp) "Was ansteht" else "Was bei uns ansteht",
            titelKurz = tagImTitel?.kurzTitel ?: if (LocalSize.current.width < 180.dp) "Termine" else "Was ansteht",
            f = f,
            klick = Ziele.kalender(context),
            plus = if (i.darfSchreiben) Ziele.neu(context, i.heute) else null,
            kompakt = kompakt,
            obenFarbe = obenFarbe(i, f),
        )
        Spacer(GlanceModifier.height(4.dp))
        val eintraege = buildList {
            if (tage.isEmpty()) add(Eintrag.Leer("Die nächsten 4 Wochen sind frei", null))
            tage.forEach { tag ->
                if (tag != tagImTitel) add(Eintrag.Tag(tag))
                tag.termine.forEach { add(Eintrag.Termin(it)) }
            }
        }
        Liste(eintraege, f, kompakt, scrollen)
    }
}

// ---------------------------------------------------------------- Wer hat was

@Composable
fun FamilieInhalt(personen: List<PersonNaechstes>, i: WidgetInhalt, f: WidgetFarben, scrollen: Boolean = true) {
    val context = LocalContext.current
    val kompakt = LocalSize.current.width < 240.dp
    WidgetRahmen(f) {
        Kopf(
            oben = if (i.beispiel) "Wer hat was · Beispiel" else "Wer hat was",
            titel = if (LocalSize.current.width < 300.dp) WidgetInhalt.WOCHENTAG.format(i.heute) else WidgetInhalt.WOCHENTAG.format(i.heute) + ", ${i.heute.dayOfMonth}.${i.heute.monthValue}.",
            titelKurz = if (LocalSize.current.width < 180.dp) "Heute" else null,
            f = f,
            klick = Ziele.kalender(context),
            plus = if (i.darfSchreiben && !kompakt) Ziele.neu(context, i.heute) else null,
            kompakt = kompakt,
        )
        Spacer(GlanceModifier.height(8.dp))
        val zeile: @Composable (PersonNaechstes) -> Unit = { p -> PersonZeile(p, f, kompakt) }
        val m = GlanceModifier.fillMaxWidth().defaultWeight()
        if (personen.isEmpty()) {
            LeerKarte("Noch keine Personen in der Familie", f, Ziele.kalender(context))
        } else if (scrollen) {
            LazyColumn(modifier = m) { personen.forEach { p -> item { zeile(p) } } }
        } else {
            Column(modifier = m) { personen.take(6).forEach { zeile(it) } }
        }
    }
}

@Composable
private fun PersonZeile(p: PersonNaechstes, f: WidgetFarben, kompakt: Boolean) {
    val context = LocalContext.current
    val t = p.termin
    val klick = if (t != null) Ziele.termin(context, t) else Ziele.kalender(context)
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .flaeche(f.personFlaeche(p.farbe), Form.KARTE)
                .padding(horizontal = 8.dp, vertical = 7.dp)
                .clickable(klick)
                .semantics {
                    contentDescription = if (t == null) "${p.name}: diese Woche keine Termine" else "${p.name}: ${p.wann}, ${t.beschreibung}"
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Ganz schmal: ohne Bild (die Karte hat schon die Farbe der Person), damit der Text Platz hat
            if (LocalSize.current.width >= 170.dp) {
                val rund = if (kompakt) 32.dp else 38.dp
                Box(modifier = GlanceModifier.size(rund).flaeche(f.karte, Form.KREIS), contentAlignment = Alignment.Center) {
                    WBild(p.zeichen, if (kompakt) 20.dp else 24.dp, f.person(p.farbe))
                }
                Spacer(GlanceModifier.width(10.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = if (t == null) p.name else t.titel,
                    maxLines = 2,
                    style = TextStyle(color = f.text, fontSize = if (kompakt) 14.sp else 15.sp, fontWeight = FontWeight.Medium),
                )
                if (LocalSize.current.height >= 150.dp) Text(
                    text = when {
                        t == null -> "Diese Woche frei"
                        kompakt -> "${p.wann} · ${t.zeit}"
                        else -> "${p.name} · ${p.wann} · ${t.zeit}"
                    },
                    maxLines = 2,
                    style = TextStyle(color = f.textLeise, fontSize = if (kompakt) 12.sp else 13.sp),
                )
            }
            if (p.heuteNoch > 1 && LocalSize.current.width >= 300.dp) {
                Spacer(GlanceModifier.width(6.dp))
                Box(modifier = GlanceModifier.flaeche(f.person(p.farbe), Form.KLEIN).padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text(
                        text = "+${p.heuteNoch - 1} heute",
                        maxLines = 1,
                        style = TextStyle(color = f.aufPrimaer, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
        Spacer(GlanceModifier.height(6.dp))
    }
}

// ---------------------------------------------------------------- Planer

@Composable
fun PlanerInhalt(p: WidgetPlaner, f: WidgetFarben) {
    val context = LocalContext.current
    val groesse = LocalSize.current
    val schrift = context.resources.configuration.fontScale.coerceAtLeast(1f)
    val kompakt = groesse.width < 300.dp
    val niedrig = groesse.height < 150.dp
    val tagBreite = if (kompakt) 34.dp else 42.dp
    // Breite einer Personen-Spalte; zu schmal oder zu niedrig: zum Größerziehen einladen
    val spalte = (groesse.width.value - 28f - tagBreite.value) / p.spalten.size.coerceAtLeast(1)
    val mitNamen = spalte >= 44f * schrift
    val kopf = 24f + (if (niedrig) 28f else 48f) * schrift + 8f + (if (kompakt) 26f else 30f) + (if (mitNamen) 15f * schrift else 0f) + 4f
    val minZeile = 22f * schrift
    val tageAnzahl = ((groesse.height.value - kopf) / minZeile).toInt().coerceIn(0, p.tage.size)
    WidgetRahmen(f) {
        Kopf(
            oben = (if (p.beispiel) "Planer · Beispiel" else "Planer") + " · " + de.gamingdoodz.familienzeit.ui.kalender.Zeitraum.kwText(p.heute),
            titel = if (groesse.width < 300.dp) WidgetInhalt.kurzZeitraum(p.tage) else WidgetInhalt.erstellenZeitraum(p.tage),
            f = f,
            klick = Ziele.kalender(context),
            plus = if (p.darfSchreiben) Ziele.neu(context, p.heute) else null,
            kompakt = kompakt,
        )
        Spacer(GlanceModifier.height(8.dp))
        if (spalte < 30f || tageAnzahl < 1) {
            ZuKlein("🧑‍🤝‍🧑", "Für den Planer das Widget größer ziehen", f, Ziele.kalender(context))
            return@WidgetRahmen
        }
        // Köpfe der Spalten: Bild der Person, darunter der Name
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(GlanceModifier.width(tagBreite))
            p.spalten.forEach { s ->
                Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = GlanceModifier.size(if (kompakt) 26.dp else 30.dp).flaeche(f.personFlaeche(s.farbe), Form.KREIS), contentAlignment = Alignment.Center) {
                        WBild(s.zeichen, if (kompakt) 16.dp else 19.dp, f.person(s.farbe))
                    }
                    if (mitNamen) {
                        Text(s.name, maxLines = 1, style = TextStyle(color = f.textLeise, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
                    }
                }
            }
        }
        Spacer(GlanceModifier.height(4.dp))
        // So viele Tage wie gut hineinpassen (ab heute); sonst wird alles gequetscht
        val tage = p.tage.take(tageAnzahl)
        val zeile = (groesse.height.value - kopf) / tage.size
        val zweizeilig = zeile >= 40f * schrift
        val proZelle = if (zeile >= 70f * schrift) 2 else 1
        val mitUhr = spalte >= 90f
        Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            tage.forEachIndexed { n, tag ->
                val istHeute = tag.tag == p.heute
                val farbe = if (istHeute) f.aufKarteJetzt else if (tag.schulfrei) f.akzent else f.text
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                        .then(if (istHeute) GlanceModifier.flaeche(f.karteJetzt, Form.KLEIN) else GlanceModifier),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = GlanceModifier.width(tagBreite).clickable(Ziele.tag(context, tag.tag)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (zweizeilig) {
                            Text(tag.kurz, maxLines = 1, style = TextStyle(color = if (istHeute) f.aufKarteJetzt else if (tag.schulfrei) f.akzent else f.textLeise, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
                            Text(tag.tag.dayOfMonth.toString(), maxLines = 1, style = TextStyle(color = farbe, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
                        } else {
                            // Niedrige Zeilen: nur die Zahl, der Wochentag steht in der Beschreibung
                            Text(tag.tag.dayOfMonth.toString(), maxLines = 1, style = TextStyle(color = farbe, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
                        }
                    }
                    p.spalten.forEachIndexed { s, sp ->
                        val termine = p.zellen[n][s]
                        Column(
                            modifier = GlanceModifier.defaultWeight().fillMaxHeight().padding(horizontal = 1.5.dp, vertical = 2.dp)
                                .clickable(termine.firstOrNull()?.let { Ziele.termin(context, it) } ?: Ziele.tag(context, tag.tag)),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            termine.take(proZelle).forEach { t -> PlanerPille(t, sp.farbe, f, kompakt, mitUhr, zeilen = if (zweizeilig && proZelle == 1) 2 else 1) }
                            if (termine.size > proZelle) {
                                Text("+${termine.size - proZelle}", maxLines = 1, style = TextStyle(color = f.textLeise, fontSize = 10.sp, fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanerPille(t: WidgetTermin, farbe: Int, f: WidgetFarben, kompakt: Boolean, mitUhr: Boolean, zeilen: Int) {
    val uhr = t.zeit.substringBefore(" ").takeIf { it.contains(':') }
    Box(
        modifier = GlanceModifier.fillMaxWidth().flaeche(f.personFlaeche(farbe), Form.KLEIN).padding(horizontal = 4.dp, vertical = 2.dp)
            .semantics { contentDescription = t.beschreibung },
    ) {
        Text(
            text = if (uhr != null && mitUhr) "${uhr.removeSuffix(":00")} ${t.titel}" else t.titel,
            maxLines = zeilen,
            style = TextStyle(color = f.text, fontSize = if (kompakt) 10.sp else 11.sp, fontWeight = FontWeight.Medium),
        )
    }
    Spacer(GlanceModifier.height(2.dp))
}
