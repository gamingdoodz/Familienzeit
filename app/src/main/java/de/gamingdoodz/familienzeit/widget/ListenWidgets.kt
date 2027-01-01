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
            else ArtikelZeile(a, a.id != zeilen.first()?.id, f, kompakt, e.darfSchreiben)
        }
        ListenSpalte(zeilen, scrollen, zeile = zeile)
    }
}

@Composable
private fun ArtikelZeile(a: WidgetArtikel, linie: Boolean, f: WidgetFarben, kompakt: Boolean, darfSchreiben: Boolean) {
    val context = LocalContext.current
    val klick = if (darfSchreiben) {
        actionRunCallback<EinkaufAbhaken>(actionParametersOf(EinkaufAbhaken.ID to a.id, EinkaufAbhaken.ERLEDIGT to !a.erledigt))
    } else {
        Ziele.liste(context, Ziele.EINKAUF)
    }
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        if (linie) Trennlinie(f)
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = if (kompakt) 7.dp else 9.dp)
                .clickable(klick)
                .semantics {
                    contentDescription = buildString {
                        append(a.titel)
                        if (a.menge.isNotBlank()) append(", ").append(a.menge)
                        if (a.notiz.isNotBlank()) append(", ").append(a.notiz)
                        append(if (a.erledigt) ", abgehakt. Tippen holt es zurück auf die Liste" else ", tippen zum Abhaken")
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val eng = LocalSize.current.width < 200.dp
            Abhaken(a.erledigt, f.primaer, f, if (eng) 20.dp else if (kompakt) 22.dp else 26.dp)
            Spacer(GlanceModifier.width(if (eng) 6.dp else 10.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text(
                    // Schmal: Menge mit in den Text, der darf umbrechen
                    text = if (eng && a.menge.isNotBlank()) "${a.titel} (${a.menge})" else a.titel,
                    maxLines = if (eng) 3 else 2,
                    style = TextStyle(
                        color = if (a.erledigt) f.textLeise else f.text,
                        fontSize = if (eng) ganzeWoerter(a.titel, 13, 60.dp) else if (kompakt) 14.sp else 16.sp,
                        fontWeight = if (a.erledigt) FontWeight.Normal else FontWeight.Medium,
                        textDecoration = if (a.erledigt) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                )
                if (a.notiz.isNotBlank() && !a.erledigt && LocalSize.current.height >= 150.dp) {
                    Text(a.notiz, maxLines = 3, style = TextStyle(color = f.textLeise, fontSize = if (eng) 12.sp else 13.sp))
                }
            }
            if (a.menge.isNotBlank() && !eng) {
                Spacer(GlanceModifier.width(6.dp))
                Text(text = a.menge, maxLines = 1, style = TextStyle(color = f.textLeise, fontSize = if (kompakt) 12.sp else 13.sp))
            }
        }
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
            titelKurz = when {
                a.zeilen.isEmpty() -> "Frei"
                a.offen == 0 -> "Fertig!"
                else -> "Noch ${a.offen}"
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
                a.sterne.take(if (groesse.width < 180.dp) 1 else if (kompakt) 2 else 4).forEachIndexed { n, s ->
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
            else AufgabenZeile(z, z !== zeilen.first(), f, kompakt)
        }
    }
}

@Composable
private fun AufgabenZeile(z: WidgetAufgabe, linie: Boolean, f: WidgetFarben, kompakt: Boolean) {
    val g = LocalSize.current
    val eng = g.width < 200.dp
    val klick = actionRunCallback<AufgabeAbhaken>(actionParametersOf(AufgabeAbhaken.SCHLUESSEL to z.schluessel, AufgabeAbhaken.ERLEDIGT to !z.erledigt))
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        if (linie) Trennlinie(f)
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = if (kompakt) 7.dp else 8.dp)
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
            Abhaken(z.erledigt, f.person(z.farbe), f, if (eng) 20.dp else if (kompakt) 24.dp else 28.dp)
            Spacer(GlanceModifier.width(if (eng) 6.dp else 10.dp))
            // Ganz schmal ohne Bild, damit der Name der Aufgabe Platz hat
            if (LocalSize.current.width >= 180.dp) {
                WBild(z.bild, if (kompakt) 18.dp else 22.dp, if (z.erledigt) f.textLeise else f.person(z.farbe))
                Spacer(GlanceModifier.width(8.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = z.titel,
                    maxLines = 3,
                    style = TextStyle(
                        color = if (z.erledigt) f.textLeise else f.text,
                        fontSize = if (eng) ganzeWoerter(z.titel, 13, if (g.width >= 180.dp) 90.dp else 60.dp) else if (kompakt) 14.sp else 16.sp,
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (z.erledigt) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                )
                val unten = listOf(z.wer, z.hinweis).filter { it.isNotBlank() }.joinToString(" · ")
                if (unten.isNotBlank() && !kompakt && g.height >= 150.dp) {
                    Text(text = unten, maxLines = 2, style = TextStyle(color = f.textLeise, fontSize = 12.sp))
                }
            }
            if (z.sterne > 0 && !eng) {
                Spacer(GlanceModifier.width(6.dp))
                WBild("⭐", 14.dp, f.stern)
                if (z.sterne > 1) {
                    Text(text = "${z.sterne}", maxLines = 1, style = TextStyle(color = f.text, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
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

/**
 * Widget "Countdown": „Noch 5 Tage bis Urlaub“, mit Bild und Balken, der sich füllt.
 * Ohne Countdown zeigt es von selbst den nächsten Geburtstag, Ferien, Feiertag oder Termin; Tippen öffnet dann die Auswahl.
 */
class CountdownWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(260.dp, 130.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val quelle = WidgetQuelle.laden(context)
        WidgetWahl.laden(context)
        val nr = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            CountdownInhalt(quelle.countdowns(WidgetWahl.von(nr).countdown), quelle.farben(), waehlen = Ziele.einrichten(context, nr))
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { CountdownInhalt(WidgetQuelle.beispielCountdowns(), WidgetFarben(Darstellung.SYSTEM)) }
    }
}

class CountdownEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = CountdownWidget()
}

/** [waehlen] öffnet die Auswahl „Welcher Countdown?“ (null nur in Bildern und Vorschau). */
@Composable
fun CountdownInhalt(liste: List<WidgetCountdown>, f: WidgetFarben, waehlen: Action? = null) {
    val context = LocalContext.current
    val groesse = LocalSize.current
    val c = liste.firstOrNull()
    WidgetRahmen(f) {
        if (c == null) {
            CountdownLeer(f, waehlen ?: Ziele.kalender(context), groesse)
            return@WidgetRahmen
        }
        // Automatisch gewählt: Tippen öffnet die Auswahl, sonst den Termin
        val klick = if (c.automatisch && waehlen != null) waehlen else Ziele.countdown(context, c)
        when {
            groesse.height < 100.dp -> CountdownFlach(c, f, klick, groesse)
            groesse.width < 220.dp -> CountdownKlein(c, f, klick, groesse)
            else -> CountdownBreit(c, f, klick, groesse)
        }
        // Groß genug: die nächsten darunter
        val weitere = liste.drop(1)
        if (weitere.isNotEmpty() && groesse.width >= 220.dp && groesse.height >= 230.dp) {
            Spacer(GlanceModifier.height(10.dp))
            val platz = ((groesse.height.value - 150f) / 52f).toInt().coerceIn(1, 5)
            weitere.take(platz).forEach { w -> CountdownZeile(w, f, if (w.automatisch && waehlen != null) waehlen else Ziele.countdown(context, w)) }
        }
    }
}

/** Steht gar nichts an: freundlich zum Auswählen einladen. */
@Composable
private fun CountdownLeer(f: WidgetFarben, klick: Action, groesse: DpSize) {
    val flach = groesse.height < 100.dp
    val schmal = groesse.width < 160.dp
    val m = GlanceModifier.fillMaxSize().clickable(klick).semantics { contentDescription = "Countdown wählen" }
    if (flach) {
        Row(modifier = m, verticalAlignment = Alignment.CenterVertically) {
            WBild("⏳", 26.dp, f.primaer)
            Spacer(GlanceModifier.width(10.dp))
            Text(if (schmal) "Wählen" else "Countdown wählen", maxLines = 2, modifier = GlanceModifier.defaultWeight(), style = TextStyle(color = f.text, fontSize = 15.sp, fontWeight = FontWeight.Bold))
        }
        return
    }
    Column(modifier = m, verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
        WBild("⏳", if (schmal) 28.dp else 34.dp, f.primaer)
        Spacer(GlanceModifier.height(6.dp))
        Text(
            if (schmal) "Wählen" else "Countdown wählen",
            maxLines = 2,
            style = TextStyle(color = f.text, fontSize = if (schmal) 14.sp else 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
        )
        if (groesse.height >= 150.dp) {
            Text(
                "Termin aussuchen",
                maxLines = 2,
                style = TextStyle(color = f.textLeise, fontSize = 12.sp, textAlign = TextAlign.Center),
            )
        }
    }
}

/** Kleine Zeile über dem Titel: bei automatischen „Nächster Geburtstag“, sonst das Datum. */
private fun oben(c: WidgetCountdown): String = c.datum

/** Nur eine Zeile hoch (bis 100 dp): Bild, Titel, rechts die Tage. */
@Composable
private fun CountdownFlach(c: WidgetCountdown, f: WidgetFarben, klick: Action, groesse: DpSize) {
    val mitBild = groesse.width >= 200.dp
    // Winzig: nur Bild und Tage (der Titel steht in der Beschreibung für TalkBack)
    if (groesse.width < 150.dp) {
        Row(
            modifier = GlanceModifier.fillMaxSize().clickable(klick).semantics { contentDescription = beschreibung(c) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WBild(c.bild, 24.dp, f.person(c.farbe))
            Spacer(GlanceModifier.width(8.dp))
            TageBlock(c, f, gross = 24.sp)
        }
        return
    }
    Row(
        modifier = GlanceModifier.fillMaxSize().clickable(klick).semantics { contentDescription = beschreibung(c) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mitBild) {
            Box(modifier = GlanceModifier.size(40.dp).flaeche(f.personFlaeche(c.farbe), Form.KREIS), contentAlignment = Alignment.Center) {
                WBild(c.bild, 22.dp, f.person(c.farbe))
            }
            Spacer(GlanceModifier.width(10.dp))
        }
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(c.titel, maxLines = 2, style = TextStyle(color = f.text, fontSize = 14.sp, fontWeight = FontWeight.Bold))
        }
        Spacer(GlanceModifier.width(8.dp))
        TageBlock(c, f, gross = 26.sp)
    }
}

/** Schmal (unter 220 dp): Zahl groß, Titel darunter; niedrig mit Bild und Zahl nebeneinander. */
@Composable
private fun CountdownKlein(c: WidgetCountdown, f: WidgetFarben, klick: Action, groesse: DpSize) {
    val eng = groesse.width < 140.dp
    val titelGroesse = if (eng) 13.sp else 14.sp
    val m = GlanceModifier.fillMaxSize().clickable(klick).semantics { contentDescription = beschreibung(c) }
    if (groesse.height >= 165.dp) {
        Column(modifier = m, verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
            WBild(c.bild, 28.dp, f.person(c.farbe))
            TageBlock(c, f, gross = if (eng) 30.sp else 34.sp)
            Spacer(GlanceModifier.height(4.dp))
            Text(c.titel, maxLines = 2, style = TextStyle(color = f.text, fontSize = titelGroesse, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
            Text(
                oben(c),
                maxLines = 1,
                style = TextStyle(color = f.textLeise, fontSize = 11.sp, textAlign = TextAlign.Center),
            )
        }
        return
    }
    Column(modifier = m, verticalAlignment = Alignment.CenterVertically) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (!eng) {
                WBild(c.bild, 26.dp, f.person(c.farbe))
                Spacer(GlanceModifier.width(8.dp))
            }
            TageBlock(c, f, gross = if (eng) 22.sp else 28.sp, nebeneinander = true, modifier = GlanceModifier.defaultWeight())
        }
        Spacer(GlanceModifier.height(4.dp))
        Text(c.titel, maxLines = 2, style = TextStyle(color = f.text, fontSize = titelGroesse, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun CountdownBreit(c: WidgetCountdown, f: WidgetFarben, klick: Action, groesse: DpSize) {
    val hoch = groesse.height >= 130.dp
    Row(
        modifier = (if (groesse.height < 230.dp) GlanceModifier.fillMaxSize() else GlanceModifier.fillMaxWidth())
            .clickable(klick).semantics { contentDescription = beschreibung(c) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val bild = if (groesse.width >= 260.dp) 64.dp else 52.dp
        Box(modifier = GlanceModifier.size(bild).flaeche(f.personFlaeche(c.farbe), Form.KREIS), contentAlignment = Alignment.Center) {
            WBild(c.bild, bild / 2, f.person(c.farbe))
        }
        Spacer(GlanceModifier.width(12.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            // Große Zahl rechts zeigt die Tage, oben dann Art/Datum (sonst „Morgen“, „Heute“ …)
            if (hoch) {
                Text(oben(c).uppercase(), maxLines = 1, style = TextStyle(color = f.primaer, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            }
            Text(c.titel, maxLines = 2, style = TextStyle(color = f.text, fontSize = 18.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.height(6.dp))
            LinearProgressIndicator(
                progress = if (c.laeuft || c.tage == 0) 1f else c.fortschritt,
                modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                color = f.person(c.farbe),
                backgroundColor = f.linie,
            )
        }
        Spacer(GlanceModifier.width(10.dp))
        TageBlock(c, f, gross = 32.sp)
    }
}

/**
 * Die Tage: große Zahl mit „Tage“ darunter (oder daneben), bei Heute/Morgen/Jetzt das Wort etwas kleiner,
 * damit es auch in schmalen Widgets ganz zu lesen ist.
 */
@Composable
private fun TageBlock(
    c: WidgetCountdown,
    f: WidgetFarben,
    gross: androidx.compose.ui.unit.TextUnit,
    nebeneinander: Boolean = false,
    modifier: GlanceModifier = GlanceModifier,
) {
    val zahl = c.tage > 1 && !c.laeuft
    val wort = when {
        c.laeuft -> "Jetzt"
        c.tage == 0 -> "Heute"
        c.tage == 1 -> "Morgen"
        else -> c.tage.toString()
    }
    val stil = TextStyle(color = f.primaer, fontSize = if (zahl) gross else (gross.value * 0.62f).sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    val einheit = TextStyle(color = f.textLeise, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    if (nebeneinander) {
        Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            Text(wort, maxLines = 1, style = stil)
            if (zahl) {
                Spacer(GlanceModifier.width(4.dp))
                Text("Tage", maxLines = 1, style = einheit)
            }
        }
    } else {
        Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(wort, maxLines = 1, style = stil)
            if (zahl) Text("Tage", maxLines = 1, style = einheit)
        }
    }
}

@Composable
private fun CountdownZeile(c: WidgetCountdown, f: WidgetFarben, klick: Action) {
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().flaeche(f.karte, Form.KARTE).padding(horizontal = 10.dp, vertical = 8.dp)
                .clickable(klick).semantics { contentDescription = beschreibung(c) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WBild(c.bild, 20.dp, f.person(c.farbe))
            Spacer(GlanceModifier.width(10.dp))
            Text(c.titel, maxLines = 2, modifier = GlanceModifier.defaultWeight(), style = TextStyle(color = f.text, fontSize = 15.sp, fontWeight = FontWeight.Medium))
            Spacer(GlanceModifier.width(6.dp))
            Text(kurz(c), maxLines = 1, style = TextStyle(color = f.primaer, fontSize = 13.sp, fontWeight = FontWeight.Bold))
        }
        Spacer(GlanceModifier.height(6.dp))
    }
}

/** Rechts in der Zeile: „7 Tage“, „Morgen“, „Heute“, „Jetzt“. */
private fun kurz(c: WidgetCountdown): String = when {
    c.laeuft -> "Jetzt"
    c.tage == 0 -> "Heute"
    c.tage == 1 -> "Morgen"
    else -> "${c.tage} Tage"
}

private fun beschreibung(c: WidgetCountdown): String =
    "${if (c.automatisch) c.quelle.art + ": " else ""}${c.titel}, ${c.text}, ${c.datum}" + if (c.automatisch) ". Tippen, um einen Termin zu wählen" else ""

// ================================================================ gemeinsam

/** Runder Haken zum Antippen: leer = offen, gefüllt mit Haken = erledigt. */
@Composable
internal fun Abhaken(an: Boolean, farbe: ColorProvider, f: WidgetFarben, groesse: Dp) {
    Box(modifier = GlanceModifier.size(groesse).flaeche(farbe, Form.KREIS), contentAlignment = Alignment.Center) {
        if (an) {
            WBild("✓", groesse * 0.62f, f.aufPrimaer)
        } else {
            // Innen hell: wirkt wie ein Ring
            Box(modifier = GlanceModifier.size(groesse - 5.dp).flaeche(f.hintergrund, Form.KREIS)) {}
        }
    }
}

/** Liste, die auf dem Handy scrollt ([scrollen] = false nur für die Bilder im Workflow). */
@Composable
internal fun <T> ColumnScope.ListenSpalte(zeilen: List<T>, scrollen: Boolean, hoechstens: Int = 8, zeile: @Composable (T) -> Unit) {
    val m = GlanceModifier.fillMaxWidth().defaultWeight()
    if (scrollen) {
        LazyColumn(modifier = m) { zeilen.forEach { z -> item { zeile(z) } } }
    } else {
        Column(modifier = m) { zeilen.take(hoechstens).forEach { zeile(it) } }
    }
}

/** Funktion ist in den Einstellungen ausgeschaltet: freundlicher Hinweis statt leerer Liste. */
@Composable
fun AusInhalt(bild: String, name: String, f: WidgetFarben) {
    val context = LocalContext.current
    WidgetRahmen(f) {
        Column(modifier = GlanceModifier.fillMaxSize().clickable(Ziele.kalender(context)), verticalAlignment = Alignment.CenterVertically) {
            val g = LocalSize.current
            val schmal = g.width < 200.dp
            WBild(bild, if (g.height < 150.dp) 24.dp else 30.dp, f.textLeise)
            Spacer(GlanceModifier.height(4.dp))
            Text(if (g.width < 150.dp) "Ist aus" else if (schmal) "Ausgeschaltet" else "$name ist ausgeschaltet", maxLines = 2, style = TextStyle(color = f.text, fontSize = if (schmal) 14.sp else 16.sp, fontWeight = FontWeight.Bold))
            if (g.height >= 150.dp) {
                Text(
                    if (schmal) "In der App unter Anpassen einblenden" else "Einblenden in der App unter Alle Funktionen → Anpassen",
                    maxLines = 3,
                    style = TextStyle(color = f.textLeise, fontSize = if (schmal) 12.sp else 13.sp),
                )
            }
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
