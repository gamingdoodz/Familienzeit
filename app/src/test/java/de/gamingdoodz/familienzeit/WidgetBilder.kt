package de.gamingdoodz.familienzeit

import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import com.github.takahirom.roborazzi.captureRoboImage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Ferientabelle
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.widget.HeuteInhalt
import de.gamingdoodz.familienzeit.widget.WidgetFarben
import de.gamingdoodz.familienzeit.widget.WidgetInhalt
import de.gamingdoodz.familienzeit.widget.WocheInhalt
import de.gamingdoodz.familienzeit.widget.MonatInhalt
import de.gamingdoodz.familienzeit.widget.TermineInhalt
import de.gamingdoodz.familienzeit.widget.FamilieInhalt
import de.gamingdoodz.familienzeit.widget.WidgetMonat
import de.gamingdoodz.familienzeit.widget.WidgetFamilie
import java.time.YearMonth
import de.gamingdoodz.familienzeit.widget.AufgabenInhalt
import de.gamingdoodz.familienzeit.widget.AusInhalt
import de.gamingdoodz.familienzeit.widget.PlanerInhalt
import de.gamingdoodz.familienzeit.widget.CountdownInhalt
import de.gamingdoodz.familienzeit.widget.EinkaufInhalt
import de.gamingdoodz.familienzeit.widget.WidgetQuelle
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate

/**
 * Bilder der Widgets in Hell und Dunkel, ohne Handy (Workflow "Bilder", landen in app/build/bilder).
 * Die Widgets werden wie auf dem Handy als RemoteViews gebaut und dann gezeichnet.
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w400dp-h800dp-xxhdpi")
class WidgetBilder {

    @Test fun heuteHell() = heute(Darstellung.HELL)

    @Test fun heuteDunkel() = heute(Darstellung.DUNKEL)

    @Test fun wocheHell() = woche(Darstellung.HELL)

    @Test fun wocheDunkel() = woche(Darstellung.DUNKEL)

    @Test fun ansichtenHell() = ansichten(Darstellung.HELL)

    @Test fun ansichtenDunkel() = ansichten(Darstellung.DUNKEL)

    /** Neue Ansichten: Monat, Nächste Termine, Wer hat was, und Woche nur für Lena. */
    private fun ansichten(d: Darstellung) {
        val f = WidgetFarben(d)
        bild("w5_monat_${name(d)}", DpSize(330.dp, 330.dp), d) { MonatInhalt(monat(), f, darfSchreiben = true, versatz = 0) }
        bild("w6_monat_klein_${name(d)}", DpSize(200.dp, 200.dp), d) { MonatInhalt(monat(), f, darfSchreiben = true, versatz = 0) }
        bild("w7_termine_${name(d)}", DpSize(300.dp, 360.dp), d) { TermineInhalt(inhalt(anzahl = 28), f, scrollen = false) }
        bild("w8_familie_${name(d)}", DpSize(300.dp, 300.dp), d) { FamilieInhalt(familie(), inhalt(), f, scrollen = false) }
        bild("w16_planer_${name(d)}", DpSize(340.dp, 380.dp), d) { PlanerInhalt(WidgetQuelle.beispielPlaner(), f) }
        bild("w17_planer_klein_${name(d)}", DpSize(260.dp, 260.dp), d) { PlanerInhalt(WidgetQuelle.beispielPlaner(), f) }
        bild("w9_woche_lena_${name(d)}", DpSize(330.dp, 360.dp), d) { WocheInhalt(inhalt(person = "lena"), f, scrollen = false) }
    }

    @Test fun listenHell() = listen(Darstellung.HELL)

    @Test fun listenDunkel() = listen(Darstellung.DUNKEL)

    /** Einkaufsliste, Aufgaben mit Sternen, Countdown (groß, flach und klein). */
    private fun listen(d: Darstellung) {
        val f = WidgetFarben(d)
        bild("w10_einkauf_${name(d)}", DpSize(300.dp, 330.dp), d) { EinkaufInhalt(WidgetQuelle.beispielEinkauf(), f, scrollen = false) }
        bild("w11_aufgaben_${name(d)}", DpSize(300.dp, 330.dp), d) { AufgabenInhalt(WidgetQuelle.beispielAufgaben(), f, scrollen = false) }
        bild("w12_countdown_${name(d)}", DpSize(320.dp, 300.dp), d) { CountdownInhalt(WidgetQuelle.beispielCountdowns(), f) }
        bild("w13_countdown_flach_${name(d)}", DpSize(320.dp, 120.dp), d) { CountdownInhalt(WidgetQuelle.beispielCountdowns(), f) }
        bild("w14_countdown_klein_${name(d)}", DpSize(150.dp, 170.dp), d) { CountdownInhalt(WidgetQuelle.beispielCountdowns(), f) }
        // Ohne „Tage bis dahin zählen“: von selbst Geburtstag, Ferien, Feiertag
        val ohne = de.gamingdoodz.familienzeit.daten.Kalenderdaten(daten.personen, daten.termine.map { it.copy(countdown = false) }, besondere = daten.besondere)
        val auto = de.gamingdoodz.familienzeit.widget.WidgetCountdown.fuerWidget(ohne, jetzt.toLocalDate(), true, null)
        bild("w18_countdown_auto_${name(d)}", DpSize(320.dp, 300.dp), d) { CountdownInhalt(auto, f) }
        bild("w19_countdown_auto_klein_${name(d)}", DpSize(150.dp, 170.dp), d) { CountdownInhalt(auto, f) }
        bild("w20_countdown_auto_flach_${name(d)}", DpSize(270.dp, 90.dp), d) { CountdownInhalt(auto, f) }
        bild("w15_einkauf_aus_${name(d)}", DpSize(220.dp, 180.dp), d) { AusInhalt("🛒", "Einkaufsliste", f) }
    }

    private fun heute(d: Darstellung) {
        val f = WidgetFarben(d)
        bild("w1_heute_${name(d)}", DpSize(330.dp, 300.dp), d) { HeuteInhalt(inhalt(), f, scrollen = false) }
        bild("w2_heute_klein_${name(d)}", DpSize(160.dp, 170.dp), d) { HeuteInhalt(inhalt(), f, scrollen = false) }
    }

    private fun woche(d: Darstellung) {
        val f = WidgetFarben(d)
        bild("w3_woche_${name(d)}", DpSize(330.dp, 360.dp), d) { WocheInhalt(inhalt(), f, scrollen = false) }
        bild("w4_woche_flach_${name(d)}", DpSize(330.dp, 130.dp), d) { WocheInhalt(inhalt(), f, scrollen = false) }
    }

    /** Vorschau für die Widget-Auswahl bis Android 14 (durchsichtiger Rand, kommt nach res/drawable-nodpi). */
    @Test fun vorschau() {
        val f = WidgetFarben(Darstellung.HELL)
        bild("vorschau_heute", DpSize(250.dp, 250.dp), null) { HeuteInhalt(inhalt(), f, scrollen = false) }
        bild("vorschau_woche", DpSize(330.dp, 300.dp), null) { WocheInhalt(inhalt(), f, scrollen = false) }
        bild("vorschau_monat", DpSize(320.dp, 320.dp), null) { MonatInhalt(monat(), f, darfSchreiben = true, versatz = 0) }
        bild("vorschau_termine", DpSize(290.dp, 320.dp), null) { TermineInhalt(inhalt(anzahl = 28), f, scrollen = false) }
        bild("vorschau_familie", DpSize(290.dp, 270.dp), null) { FamilieInhalt(familie(), inhalt(), f, scrollen = false) }
        bild("vorschau_planer", DpSize(330.dp, 360.dp), null) { PlanerInhalt(WidgetQuelle.beispielPlaner(), f) }
        bild("vorschau_heute_seite", DpSize(290.dp, 330.dp), null) {
            de.gamingdoodz.familienzeit.widget.HeuteSeiteInhalt(WidgetQuelle.beispielHeute(), de.gamingdoodz.familienzeit.ui.heute.Startseite.STANDARD.bausteine, f, scrollen = false)
        }
        bild("vorschau_knoepfe", DpSize(290.dp, 110.dp), null) { de.gamingdoodz.familienzeit.widget.KnoepfeInhalt(de.gamingdoodz.familienzeit.widget.KnoepfeWidget.STANDARD, f, scrollen = false) }
        bild("vorschau_einkauf", DpSize(270.dp, 290.dp), null) { EinkaufInhalt(WidgetQuelle.beispielEinkauf(), f, scrollen = false) }
        bild("vorschau_aufgaben", DpSize(270.dp, 290.dp), null) { AufgabenInhalt(WidgetQuelle.beispielAufgaben(), f, scrollen = false) }
        bild("vorschau_countdown", DpSize(300.dp, 130.dp), null) { CountdownInhalt(WidgetQuelle.beispielCountdowns(), f) }
    }

    private fun name(d: Darstellung) = if (d == Darstellung.DUNKEL) "dunkel" else "hell"

    /** Beispielfamilie um 10 Uhr, mit Feiertagen und Schulferien (NRW) wie in der App. */
    private val jetzt = LocalDate.now().atTime(10, 0)

    private val daten by lazy {
        val ferien = Ferientabelle.lesen(java.io.File("../server/daten/ferien.json").readText()).von(Bundesland.NW)
        Beispieldaten.erzeugen(jetzt.toLocalDate()).mit(BesondereTage(Bundesland.NW, feiertage = true, ferien = ferien))
    }

    private fun inhalt(person: String? = null, anzahl: Int = WidgetInhalt.TAGE): WidgetInhalt =
        WidgetInhalt.erstellen(daten, jetzt, darfSchreiben = true, person = person?.let { p -> daten.personen.first { it.id == p || it.name.equals(p, true) }.id }, anzahl = anzahl)
            .copy(beispiel = false)

    private fun monat() = WidgetMonat.erstellen(daten, YearMonth.from(jetzt), jetzt.toLocalDate())

    private fun familie() = WidgetFamilie.erstellen(daten, jetzt, darfSchreiben = true)

    private fun bild(name: String, groesse: DpSize, d: Darstellung?, inhalt: @Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ergebnis = runBlocking { GlanceRemoteViews().compose(activity, groesse) { inhalt() } }
        val dichte = activity.resources.displayMetrics.density
        val rand = if (d == null) 0 else (20 * dichte).toInt()
        // Hintergrund wie ein ruhiges Startbildschirm-Bild, damit die runden Ecken zu sehen sind
        val buehne = FrameLayout(activity).apply {
            setBackgroundColor(
                when (d) {
                    null -> Color.TRANSPARENT
                    Darstellung.DUNKEL -> Color.parseColor("#0B1211")
                    else -> Color.parseColor("#C9DAD5")
                },
            )
            setPadding(rand, rand, rand, rand)
        }
        val widget = ergebnis.remoteViews.apply(activity, buehne)
        buehne.addView(widget, FrameLayout.LayoutParams((groesse.width.value * dichte).toInt(), (groesse.height.value * dichte).toInt()))
        activity.setContentView(buehne, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        repeat(3) {
            ShadowLooper.idleMainLooper()
            buehne.measure(
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            )
            buehne.layout(0, 0, buehne.measuredWidth, buehne.measuredHeight)
        }
        buehne.captureRoboImage("build/bilder/$name.png")
    }
}
