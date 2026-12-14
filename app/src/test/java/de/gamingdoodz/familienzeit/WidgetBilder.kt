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
    }

    private fun name(d: Darstellung) = if (d == Darstellung.DUNKEL) "dunkel" else "hell"

    /** Beispielfamilie um 10 Uhr, mit Feiertagen und Schulferien (NRW) wie in der App. */
    private fun inhalt(): WidgetInhalt {
        val jetzt = LocalDate.now().atTime(10, 0)
        val ferien = Ferientabelle.lesen(java.io.File("../server/daten/ferien.json").readText()).von(Bundesland.NW)
        val daten = Beispieldaten.erzeugen(jetzt.toLocalDate()).mit(BesondereTage(Bundesland.NW, feiertage = true, ferien = ferien))
        return WidgetInhalt.erstellen(daten, jetzt, darfSchreiben = true).copy(beispiel = false)
    }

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
