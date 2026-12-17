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
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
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
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import de.gamingdoodz.familienzeit.Absturzprotokoll
import de.gamingdoodz.familienzeit.FamilienZeit
import de.gamingdoodz.familienzeit.daten.AbgleichArbeit
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import java.time.LocalDate

// ================================================================ Einkaufsliste

/** Widget "Einkaufsliste": abhaken direkt auf dem Startbildschirm. */
class EinkaufWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(260.dp, 280.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val quelle = WidgetQuelle.laden(context)
        provideContent {
            val f = quelle.farben()
            if (!quelle.an(Funktion.EINKAUF)) AusInhalt("🛒", "Einkaufsliste", f) else EinkaufInhalt(quelle.einkauf(), f)
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { EinkaufInhalt(WidgetQuelle.beispielEinkauf(), WidgetFarben(Darstellung.SYSTEM)) }
    }
}

class EinkaufEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = EinkaufWidget()
}

@Composable
fun EinkaufInhalt(e: WidgetEinkauf, f: WidgetFarben, scrollen: Boolean = true) {
    val context = LocalContext.current
    val kompakt = LocalSize.current.width < 220.dp
    WidgetRahmen(f) {
        Kopf(
            oben = "Einkaufsliste",
            titel = when (e.offen.size) {
                0 -> "Alles da!"
                1 -> "1 Sache"
                else -> "${e.offen.size} Sachen"
            },
            f = f,
            klick = Ziele.liste(context, Ziele.EINKAUF),
            plus = if (e.darfSchreiben) Ziele.liste(context, Ziele.EINKAUF) else null,
            kompakt = kompakt,
            plusText = "Etwas eintragen",
        )
        Spacer(GlanceModifier.height(8.dp))
        val zeilen = buildList {
            if (e.offen.isEmpty()) add(null)
            addAll(e.offen)
            addAll(e.zuletzt)
        }
        val zeile: @Composable (WidgetArtikel?) -> Unit = { a ->
            if (a == null) LeerKarte("Die Liste ist leer. Tippe auf +, um etwas einzutragen.", f, Ziele.liste(context, Ziele.EINKAUF))
            else ArtikelZeile(a, f, kompakt, e.darfSchreiben)
        }
        ListenSpalte(zeilen, scrollen, zeile)
    }
}

@Composable
private fun ArtikelZeile(a: WidgetArtikel, f: WidgetFarben, kompakt: Boolean, darfSchreiben: Boolean) {
    val context = LocalContext.current
    val klick = if (darfSchreiben) {
        actionRunCallback<EinkaufAbhaken>(actionParametersOf(EinkaufAbhaken.ID to a.id, EinkaufAbhaken.ERLEDIGT to !a.erledigt))
    } else {
        Ziele.liste(context, Ziele.EINKAUF)
    }
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .flaeche(if (a.erledigt) f.hintergrund else f.karte, Form.KARTE)
                .padding(horizontal = 10.dp, vertical = if (kompakt) 7.dp else 9.dp)
                .clickable(klick)
                .semantics {
                    contentDescription = buildString {
                        append(a.titel)
                        if (a.menge.isNotBlank()) append(", ").append(a.menge)
                        append(if (a.erledigt) ", abgehakt. Tippen holt es zurück auf die Liste" else ", tippen zum Abhaken")
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Abhaken(a.erledigt, f.primaer, f, if (kompakt) 22.dp else 26.dp)
            Spacer(GlanceModifier.width(10.dp))
            Text(
                text = a.titel,
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(
                    color = if (a.erledigt) f.textLeise else f.text,
                    fontSize = if (kompakt) 14.sp else 16.sp,
                    fontWeight = if (a.erledigt) FontWeight.Normal else FontWeight.Medium,
                    textDecoration = if (a.erledigt) TextDecoration.LineThrough else TextDecoration.None,
                ),
            )
            if (a.menge.isNotBlank()) {
                Spacer(GlanceModifier.width(6.dp))
                Text(text = a.menge, maxLines = 1, style = TextStyle(color = f.textLeise, fontSize = if (kompakt) 12.sp else 13.sp))
            }
        }
        Spacer(GlanceModifier.height(5.dp))
    }
}

/** Tippen auf eine Sache im Widget: abhaken oder zurück auf die Liste. */
class EinkaufAbhaken : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ID] ?: return
        val erledigt = parameters[ERLEDIGT] ?: true
        schreibenAusWidget(context, "Widget Einkauf abhaken") { app -> app.kalender.einkaufAbhaken(id, erledigt) }
    }

    companion object {
        val ID = ActionParameters.Key<String>("id")
        val ERLEDIGT = ActionParameters.Key<Boolean>("erledigt")
    }
}

// ================================================================ Aufgaben

/** Widget "Aufgaben": was heute zu tun ist, abhaken mit einem Tipp, Sterne der Woche. */
class AufgabenWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(260.dp, 280.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val quelle = WidgetQuelle.laden(context)
        WidgetWahl.laden(context)
        val nr = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            val f = quelle.farben()
            if (!quelle.an(Funktion.AUFGABEN)) AusInhalt("✅", "Aufgaben", f)
            else AufgabenInhalt(quelle.aufgaben(WidgetWahl.von(nr).person), f)
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { AufgabenInhalt(WidgetQuelle.beispielAufgaben(), WidgetFarben(Darstellung.SYSTEM)) }
    }
}

class AufgabenEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = AufgabenWidget()
}

@Composable
fun AufgabenInhalt(a: WidgetAufgaben, f: WidgetFarben, scrollen: Boolean = true) {
    val context = LocalContext.current
    val groesse = LocalSize.current
    val kompakt = groesse.width < 220.dp
    WidgetRahmen(f) {
        Kopf(
            oben = obenText(a.fuer, "Aufgaben heute"),
            titel = when {
                a.zeilen.isEmpty() -> "Nichts zu tun"
                a.offen == 0 -> "Alles erledigt!"
                a.offen == 1 -> "Noch 1 Aufgabe"
                else -> "Noch ${a.offen} Aufgaben"
            },
            f = f,
            klick = Ziele.liste(context, Ziele.AUFGABEN),
            plus = null,
            kompakt = kompakt,
            obenFarbe = if (a.fuer != null) f.person(a.fuerFarbe) else null,
        )
        // Sterne der Woche: kleine Schilder je Person
        if (a.sterne.isNotEmpty() && groesse.height >= 160.dp) {
            Spacer(GlanceModifier.height(6.dp))
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                a.sterne.take(if (kompakt) 2 else 4).forEachIndexed { n, s ->
                    if (n > 0) Spacer(GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier.flaeche(f.personFlaeche(s.farbe), Form.KLEIN).padding(horizontal = 8.dp, vertical = 3.dp)
                            .semantics { contentDescription = "${s.name}: ${s.sterne} Sterne diese Woche" },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WBild(s.zeichen, 14.dp, f.person(s.farbe))
                            Spacer(GlanceModifier.width(4.dp))
                            if (!kompakt) {
                                Text(text = s.name, maxLines = 1, style = TextStyle(color = f.text, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                                Spacer(GlanceModifier.width(6.dp))
                            }
                            WBild("⭐", 13.dp, f.stern)
                            Spacer(GlanceModifier.width(2.dp))
                            Text(text = "${s.sterne}", maxLines = 1, style = TextStyle(color = f.text, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }
        Spacer(GlanceModifier.height(8.dp))
        val zeilen: List<WidgetAufgabe?> = a.zeilen.ifEmpty { listOf(null) }
        ListenSpalte(zeilen, scrollen) { z ->
            if (z == null) LeerKarte("Heute stehen keine Aufgaben an.", f, Ziele.liste(context, Ziele.AUFGABEN))
            else AufgabenZeile(z, f, kompakt)
        }
    }
}

@Composable
private fun AufgabenZeile(z: WidgetAufgabe, f: WidgetFarben, kompakt: Boolean) {
    val klick = actionRunCallback<AufgabeAbhaken>(actionParametersOf(AufgabeAbhaken.SCHLUESSEL to z.schluessel, AufgabeAbhaken.ERLEDIGT to !z.erledigt))
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .flaeche(if (z.erledigt) f.hintergrund else f.personFlaeche(z.farbe), Form.KARTE)
                .padding(horizontal = 10.dp, vertical = if (kompakt) 7.dp else 8.dp)
                .clickable(klick)
                .semantics {
                    contentDescription = buildString {
                        append(z.titel)
                        if (z.wer.isNotBlank()) append(", ").append(z.wer)
                        if (z.sterne > 0) append(", ").append(z.sterne).append(if (z.sterne == 1) " Stern" else " Sterne")
                        if (z.hinweis.isNotBlank()) append(", ").append(z.hinweis)
                        append(if (z.erledigt) ", erledigt. Tippen nimmt den Haken zurück" else ", tippen zum Abhaken")
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Abhaken(z.erledigt, f.person(z.farbe), f, if (kompakt) 24.dp else 28.dp)
            Spacer(GlanceModifier.width(10.dp))
            WBild(z.bild, if (kompakt) 18.dp else 22.dp, if (z.erledigt) f.textLeise else f.person(z.farbe))
            Spacer(GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = z.titel,
                    maxLines = 1,
                    style = TextStyle(
                        color = if (z.erledigt) f.textLeise else f.text,
                        fontSize = if (kompakt) 14.sp else 16.sp,
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (z.erledigt) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                )
                val unten = listOf(z.wer, z.hinweis).filter { it.isNotBlank() }.joinToString(" · ")
                if (unten.isNotBlank() && !kompakt) {
                    Text(text = unten, maxLines = 1, style = TextStyle(color = f.textLeise, fontSize = 12.sp))
                }
            }
            if (z.sterne > 0) {
                Spacer(GlanceModifier.width(6.dp))
                WBild("⭐", 14.dp, f.stern)
                if (z.sterne > 1) {
                    Text(text = "${z.sterne}", maxLines = 1, style = TextStyle(color = f.text, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
        Spacer(GlanceModifier.height(5.dp))
    }
}

/** Tippen auf eine Aufgabe im Widget: abhaken (Sterne gibt es dabei wie in der App) oder Haken zurück. */
class AufgabeAbhaken : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val schluessel = parameters[SCHLUESSEL] ?: return
        val erledigt = parameters[ERLEDIGT] ?: true
        schreibenAusWidget(context, "Widget Aufgabe abhaken") { app ->
            val k = app.kalender
            val p = WidgetAufgaben.pflicht(k.daten, k.aufgaben, k.haken, LocalDate.now(), schluessel) ?: return@schreibenAusWidget
            k.aufgabeAbhaken(p, erledigt)
        }
    }

    companion object {
        val SCHLUESSEL = ActionParameters.Key<String>("schluessel")
        val ERLEDIGT = ActionParameters.Key<Boolean>("erledigt")
    }
}

// ================================================================ Countdown

/** Widget "Countdown": „Noch 5 Tage bis Urlaub“, mit Bild und Balken, der sich füllt. */
class CountdownWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(260.dp, 130.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val quelle = WidgetQuelle.laden(context)
        WidgetWahl.laden(context)
        val nr = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent { CountdownInhalt(quelle.countdowns(WidgetWahl.von(nr).countdown), quelle.farben()) }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { CountdownInhalt(WidgetQuelle.beispielCountdowns(), WidgetFarben(Darstellung.SYSTEM)) }
    }
}

class CountdownEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = CountdownWidget()
}

@Composable
fun CountdownInhalt(liste: List<WidgetCountdown>, f: WidgetFarben) {
    val context = LocalContext.current
    val groesse = LocalSize.current
    val c = liste.firstOrNull()
    WidgetRahmen(f) {
        if (c == null) {
            Column(modifier = GlanceModifier.fillMaxSize().clickable(Ziele.kalender(context)), verticalAlignment = Alignment.CenterVertically) {
                Text("⏳", style = TextStyle(fontSize = 28.sp))
                Spacer(GlanceModifier.height(4.dp))
                Text("Noch kein Countdown", maxLines = 1, style = TextStyle(color = f.text, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                Text(
                    "Im Termin „Tage bis dahin zählen“ einschalten",
                    maxLines = 2,
                    style = TextStyle(color = f.textLeise, fontSize = 13.sp),
                )
            }
            return@WidgetRahmen
        }
        val schmal = groesse.width < 220.dp
        if (schmal) CountdownKlein(c, f) else CountdownBreit(c, f)
        // Groß genug: die nächsten Countdowns darunter
        val weitere = liste.drop(1)
        if (weitere.isNotEmpty() && groesse.height >= 230.dp) {
            Spacer(GlanceModifier.height(10.dp))
            val platz = ((groesse.height.value - 150f) / 52f).toInt().coerceIn(1, 5)
            weitere.take(platz).forEach { w -> CountdownZeile(w, f) }
        }
    }
}

@Composable
private fun CountdownKlein(c: WidgetCountdown, f: WidgetFarben) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier.fillMaxWidth().clickable(Ziele.countdown(context, c)).semantics { contentDescription = "${c.titel}: ${c.text}" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WBild(c.bild, 32.dp, f.person(c.farbe))
        Text(
            text = zahl(c),
            maxLines = 1,
            style = TextStyle(color = f.primaer, fontSize = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
        )
        Text(text = einheit(c), maxLines = 1, style = TextStyle(color = f.textLeise, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
        Spacer(GlanceModifier.height(4.dp))
        Text(text = c.titel, maxLines = 2, style = TextStyle(color = f.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center))
    }
}

@Composable
private fun CountdownBreit(c: WidgetCountdown, f: WidgetFarben) {
    val context = LocalContext.current
    Row(
        modifier = GlanceModifier.fillMaxWidth().clickable(Ziele.countdown(context, c)).semantics { contentDescription = "${c.titel}: ${c.text}, ${c.datum}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = GlanceModifier.size(64.dp).flaeche(f.personFlaeche(c.farbe), Form.KREIS), contentAlignment = Alignment.Center) {
            WBild(c.bild, 32.dp, f.person(c.farbe))
        }
        Spacer(GlanceModifier.width(14.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            // Große Zahl rechts zeigt die Tage, oben dann nur das Datum (sonst „Morgen“, „Heute“ …)
            val mitZahl = c.tage > 1 && !c.laeuft
            Text(
                text = (if (mitZahl) c.datum else "${c.text} · ${c.datum}").uppercase(),
                maxLines = 1,
                style = TextStyle(color = f.primaer, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            )
            Text(text = c.titel, maxLines = 1, style = TextStyle(color = f.text, fontSize = 20.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.height(8.dp))
            LinearProgressIndicator(
                progress = if (c.laeuft || c.tage == 0) 1f else c.fortschritt,
                modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                color = f.person(c.farbe),
                backgroundColor = f.linie,
            )
        }
        if (c.tage > 1 && !c.laeuft) {
            Spacer(GlanceModifier.width(12.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = c.tage.toString(), maxLines = 1, style = TextStyle(color = f.primaer, fontSize = 34.sp, fontWeight = FontWeight.Bold))
                Text(text = "Tage", maxLines = 1, style = TextStyle(color = f.textLeise, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun CountdownZeile(c: WidgetCountdown, f: WidgetFarben) {
    val context = LocalContext.current
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().flaeche(f.karte, Form.KARTE).padding(horizontal = 10.dp, vertical = 8.dp)
                .clickable(Ziele.countdown(context, c)).semantics { contentDescription = "${c.titel}: ${c.text}" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WBild(c.bild, 20.dp, f.person(c.farbe))
            Spacer(GlanceModifier.width(10.dp))
            Text(c.titel, maxLines = 1, modifier = GlanceModifier.defaultWeight(), style = TextStyle(color = f.text, fontSize = 15.sp, fontWeight = FontWeight.Medium))
            Spacer(GlanceModifier.width(6.dp))
            Text(c.text, maxLines = 1, style = TextStyle(color = f.primaer, fontSize = 13.sp, fontWeight = FontWeight.Bold))
        }
        Spacer(GlanceModifier.height(6.dp))
    }
}

private fun zahl(c: WidgetCountdown): String = when {
    c.laeuft -> "Jetzt"
    c.tage == 0 -> "Heute"
    c.tage == 1 -> "Morgen"
    else -> c.tage.toString()
}

private fun einheit(c: WidgetCountdown): String = if (c.tage > 1 && !c.laeuft) "TAGE" else ""

// ================================================================ gemeinsam

/** Runder Haken zum Antippen: leer = offen, gefüllt mit Haken = erledigt. */
@Composable
private fun Abhaken(an: Boolean, farbe: ColorProvider, f: WidgetFarben, groesse: Dp) {
    Box(modifier = GlanceModifier.size(groesse).flaeche(farbe, Form.KREIS), contentAlignment = Alignment.Center) {
        if (an) {
            WBild("✓", groesse * 0.62f, f.aufPrimaer)
        } else {
            // Innen hell: wirkt wie ein Ring
            Box(modifier = GlanceModifier.size(groesse - 5.dp).flaeche(f.karte, Form.KREIS)) {}
        }
    }
}

/** Liste, die auf dem Handy scrollt ([scrollen] = false nur für die Bilder im Workflow). */
@Composable
private fun <T> ColumnScope.ListenSpalte(zeilen: List<T>, scrollen: Boolean, zeile: @Composable (T) -> Unit) {
    val m = GlanceModifier.fillMaxWidth().defaultWeight()
    if (scrollen) {
        LazyColumn(modifier = m) { zeilen.forEach { z -> item { zeile(z) } } }
    } else {
        Column(modifier = m) { zeilen.take(8).forEach { zeile(it) } }
    }
}

/** Funktion ist in den Einstellungen ausgeschaltet: freundlicher Hinweis statt leerer Liste. */
@Composable
fun AusInhalt(bild: String, name: String, f: WidgetFarben) {
    val context = LocalContext.current
    WidgetRahmen(f) {
        Column(modifier = GlanceModifier.fillMaxSize().clickable(Ziele.kalender(context)), verticalAlignment = Alignment.CenterVertically) {
            WBild(bild, 30.dp, f.textLeise)
            Spacer(GlanceModifier.height(4.dp))
            Text("$name ist ausgeschaltet", maxLines = 2, style = TextStyle(color = f.text, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            Text("Einschalten in der App unter Einstellungen → Funktionen", maxLines = 3, style = TextStyle(color = f.textLeise, fontSize = 13.sp))
        }
    }
}

/**
 * Änderung direkt aus dem Widget (ohne die App zu öffnen): wartet, bis der Kalender geladen ist,
 * speichert auf dem Handy und lässt Android den Abgleich erledigen, sobald Netz da ist.
 */
private suspend fun schreibenAusWidget(context: Context, name: String, block: suspend (FamilienZeit) -> Unit) {
    val app = context.applicationContext as FamilienZeit
    WidgetQuelle.laden(context)
    Absturzprotokoll.sicher(name) {
        runCatching { block(app) }
        AbgleichArbeit.planen(context)
        Widgets.aktualisieren(context)
    }
}
