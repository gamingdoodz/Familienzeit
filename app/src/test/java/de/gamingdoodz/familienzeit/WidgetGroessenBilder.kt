package de.gamingdoodz.familienzeit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Ferientabelle
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.widget.AufgabenInhalt
import de.gamingdoodz.familienzeit.widget.AusInhalt
import de.gamingdoodz.familienzeit.widget.CountdownInhalt
import de.gamingdoodz.familienzeit.widget.EinkaufInhalt
import de.gamingdoodz.familienzeit.widget.FamilieInhalt
import de.gamingdoodz.familienzeit.widget.HeuteInhalt
import de.gamingdoodz.familienzeit.widget.MonatInhalt
import de.gamingdoodz.familienzeit.widget.PlanerInhalt
import de.gamingdoodz.familienzeit.widget.TermineInhalt
import de.gamingdoodz.familienzeit.widget.WidgetCountdown
import de.gamingdoodz.familienzeit.widget.WidgetFamilie
import de.gamingdoodz.familienzeit.widget.WidgetFarben
import de.gamingdoodz.familienzeit.widget.WidgetInhalt
import de.gamingdoodz.familienzeit.widget.WidgetMonat
import de.gamingdoodz.familienzeit.widget.WidgetPlaner
import de.gamingdoodz.familienzeit.widget.WidgetQuelle
import de.gamingdoodz.familienzeit.widget.WocheInhalt
import de.gamingdoodz.familienzeit.widget.HeuteSeiteInhalt
import de.gamingdoodz.familienzeit.widget.KnoepfeInhalt
import de.gamingdoodz.familienzeit.widget.KnoepfeWidget
import de.gamingdoodz.familienzeit.ui.heute.Baustein
import de.gamingdoodz.familienzeit.ui.heute.Bausteinart
import de.gamingdoodz.familienzeit.ui.heute.HeuteDaten
import de.gamingdoodz.familienzeit.ui.heute.Startseite
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/**
 * Jedes Widget in allen üblichen Größen auf dem Startbildschirm, mit normaler und großer Schrift (130 %).
 * Pro Widget ein Bogen (g_*.png), dazu g_0_pruefung.png: alle Texte, die gekürzt („…“) oder abgeschnitten sind.
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w400dp-h800dp-xhdpi")
class WidgetGroessenBilder {

    private val jetzt = LocalDate.now().atTime(10, 0)

    private val daten by lazy {
        val ferien = Ferientabelle.lesen(File("../server/daten/ferien.json").readText()).von(Bundesland.BY)
        Beispieldaten.erzeugen(jetzt.toLocalDate()).mit(BesondereTage(Bundesland.BY, feiertage = true, ferien = ferien))
    }

    /** Wie bei Kev: niemand hat „Tage bis dahin zählen“ eingeschaltet, Geburtstage weit weg. */
    private val ohneCountdown by lazy {
        Kalenderdaten(daten.personen.map { it.copy(geburtstag = null) }, daten.termine.map { it.copy(countdown = false) }, besondere = daten.besondere)
    }

    private val f = WidgetFarben(Darstellung.HELL)

    private val normal = listOf(
        DpSize(110.dp, 110.dp), DpSize(150.dp, 170.dp), DpSize(200.dp, 200.dp), DpSize(250.dp, 110.dp),
        DpSize(250.dp, 200.dp), DpSize(330.dp, 110.dp), DpSize(330.dp, 200.dp), DpSize(330.dp, 360.dp), DpSize(140.dp, 320.dp),
    )
    private val countdownGroessen = listOf(DpSize(110.dp, 60.dp), DpSize(170.dp, 80.dp), DpSize(270.dp, 90.dp), DpSize(150.dp, 130.dp)) + normal

    private val funde = mutableListOf<String>()

    private fun inhalt(anzahl: Int = WidgetInhalt.TAGE) = WidgetInhalt.erstellen(daten, jetzt, darfSchreiben = true, anzahl = anzahl).copy(beispiel = false)

    @Test fun alleWidgets() {
        val voll = WidgetQuelle.beispielHeute()
        val eigene = Startseite(
            Startseite.STANDARD.bausteine + Baustein(20, Bausteinart.UEBERSCHRIFT, text = "Nicht vergessen") + Baustein(21, Bausteinart.TEXT, text = "Oma anrufen") +
                Baustein(22, Bausteinart.COUNTDOWN) + Baustein(23, Bausteinart.KNOEPFE, kacheln = Startseite.KNOEPFE),
        ).bausteine
        bogen("heute_seite", normal + DpSize(330.dp, 700.dp)) { HeuteSeiteInhalt(voll, eigene, f, scrollen = false) }
        bogen("heute_seite_knoepfe", listOf(DpSize(200.dp, 300.dp), DpSize(330.dp, 300.dp))) { HeuteSeiteInhalt(voll, eigene.drop(5), f, scrollen = false) }
        bogen("heute_seite_leer") { HeuteSeiteInhalt(HeuteDaten(Kalenderdaten(emptyList(), emptyList()), jetzt = jetzt), eigene.take(5), f, scrollen = false) }
        val reihe = listOf(DpSize(70.dp, 60.dp), DpSize(150.dp, 60.dp), DpSize(150.dp, 110.dp), DpSize(330.dp, 60.dp), DpSize(330.dp, 90.dp), DpSize(330.dp, 200.dp), DpSize(110.dp, 330.dp))
        bogen("knoepfe", reihe) { KnoepfeInhalt(KnoepfeWidget.STANDARD, f, scrollen = false) }
        bogen("knoepfe_viele", reihe) { KnoepfeInhalt(KnoepfeWidget.WAEHLBAR.take(KnoepfeWidget.HOECHSTENS), f, scrollen = false) }
        bogen("knoepfe_leer", reihe) { KnoepfeInhalt(emptyList(), f, scrollen = false) }
        bogen("heute") { HeuteInhalt(inhalt(), f, scrollen = false) }
        bogen("woche") { WocheInhalt(inhalt(), f, scrollen = false) }
        bogen("monat") { MonatInhalt(WidgetMonat.erstellen(daten, YearMonth.from(jetzt), jetzt.toLocalDate()), f, darfSchreiben = true, versatz = 0) }
        bogen("termine") { TermineInhalt(inhalt(28), f, scrollen = false) }
        bogen("familie") { FamilieInhalt(WidgetFamilie.erstellen(daten, jetzt, true), inhalt(), f, scrollen = false) }
        bogen("planer") { PlanerInhalt(WidgetPlaner.erstellen(daten, jetzt, darfSchreiben = true).copy(beispiel = false), f) }
        bogen("einkauf") { EinkaufInhalt(WidgetQuelle.beispielEinkauf(), f, scrollen = false) }
        bogen("aufgaben") { AufgabenInhalt(WidgetQuelle.beispielAufgaben(), f, scrollen = false) }
        bogen("aus") { AusInhalt("🛒", "Einkaufsliste", f) }
        val heute = jetzt.toLocalDate()
        bogen("countdown", countdownGroessen) { CountdownInhalt(WidgetCountdown.fuerWidget(daten, heute, true, null), f) }
        bogen("countdown_automatisch", countdownGroessen) { CountdownInhalt(WidgetCountdown.fuerWidget(ohneCountdown, heute, true, null), f) }
        bogen("countdown_leer", countdownGroessen) { CountdownInhalt(emptyList(), f) }
        pruefung()
    }

    /** Ein Bogen: oben normale Schrift, unten 130 %, jede Größe nebeneinander. */
    private fun bogen(name: String, groessen: List<DpSize> = normal, inhalt: @Composable () -> Unit) {
        val reihen = listOf(1.0f, 1.3f).map { schrift ->
            groessen.map { g -> zeichnen("$name ${g.width.value.toInt()}×${g.height.value.toInt()} Schrift ${(schrift * 100).toInt()} %", g, schrift, inhalt) }
        }
        val abstand = 24
        val beschriftung = 34
        val breite = reihen.maxOf { r -> r.sumOf { it.width + abstand } } + abstand
        val hoehe = reihen.sumOf { r -> r.maxOf { it.height } + beschriftung + abstand } + abstand
        val bild = Bitmap.createBitmap(breite, hoehe, Bitmap.Config.ARGB_8888)
        val c = Canvas(bild)
        c.drawColor(Color.parseColor("#C9DAD5"))
        val stift = Paint().apply { color = Color.BLACK; textSize = 22f; isAntiAlias = true }
        var y = abstand
        reihen.forEachIndexed { i, r ->
            var x = abstand
            r.forEachIndexed { j, b ->
                val g = groessen[j]
                c.drawText("${g.width.value.toInt()}×${g.height.value.toInt()}${if (i == 1) " (130 %)" else ""}", x.toFloat(), (y + 24).toFloat(), stift)
                c.drawBitmap(b, x.toFloat(), (y + beschriftung).toFloat(), null)
                x += b.width + abstand
            }
            y += r.maxOf { it.height } + beschriftung + abstand
        }
        speichern(bild, "g_$name")
    }

    private fun zeichnen(titel: String, groesse: DpSize, schrift: Float, inhalt: @Composable () -> Unit): Bitmap {
        RuntimeEnvironment.setFontScale(schrift)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ergebnis = runBlocking { GlanceRemoteViews().compose(activity, groesse) { inhalt() } }
        val dichte = activity.resources.displayMetrics.density
        val buehne = FrameLayout(activity)
        val widget = ergebnis.remoteViews.apply(activity, buehne)
        val w = (groesse.width.value * dichte).toInt()
        val h = (groesse.height.value * dichte).toInt()
        buehne.addView(widget, FrameLayout.LayoutParams(w, h))
        activity.setContentView(buehne, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        repeat(3) {
            ShadowLooper.idleMainLooper()
            buehne.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            buehne.layout(0, 0, w, h)
        }
        pruefen(titel, widget, widget)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        buehne.draw(Canvas(b))
        RuntimeEnvironment.setFontScale(1f)
        return b
    }

    /** Sucht Texte, die mit „…“ enden oder vom Rand/Elternteil abgeschnitten werden. */
    private fun pruefen(titel: String, v: View, wurzel: View) {
        if (v.visibility != View.VISIBLE) return
        if (v is ViewGroup) for (i in 0 until v.childCount) pruefen(titel, v.getChildAt(i), wurzel)
        if (v !is TextView || v.text.isNullOrBlank() || v.width == 0) return
        val text = v.text.toString().replace("\n", " ")
        val l = v.layout
        val gekuerzt = l != null && (0 until l.lineCount).any { l.getEllipsisCount(it) > 0 }
        val r = Rect(0, 0, v.width, v.height)
        var cur: View = v
        var sichtbar = true
        while (cur !== wurzel) {
            r.offset(cur.left - cur.scrollX, cur.top - cur.scrollY)
            val p = cur.parent as? View ?: break
            if (!r.intersect(0, 0, p.width, p.height)) { sichtbar = false; break }
            cur = p
        }
        // Unten abgeschnittene Zeilen zählen nicht (Listen scrollen auf dem Handy), seitlich schon
        val seitlich = sichtbar && r.width() < v.width - 2
        if (gekuerzt || seitlich) {
            val was = listOfNotNull("gekürzt".takeIf { gekuerzt }, "seitlich abgeschnitten".takeIf { seitlich }).joinToString("+")
            funde += "$titel|$text|$was"
        }
    }

    /** Zusammengefasst: je Widget und Text die Größen, in denen er nicht ganz zu sehen ist. */
    private fun pruefung() {
        val gruppen = funde.distinct().map { it.split("|") }.groupBy { (t, text, was) -> Triple(t.substringBefore(" "), text, was) }
        val zeilen = listOf("Nicht ganz sichtbare Texte: ${gruppen.size} (in ${funde.distinct().size} Fällen)", "") +
            gruppen.map { (k, l) -> "${k.first}: „${k.second.take(40)}“ ${k.third} – " + l.joinToString(", ") { it[0].substringAfter(" ").replace("Schrift ", "") } }
        println(zeilen.joinToString("\n"))
        val stift = Paint().apply { color = Color.BLACK; textSize = 20f; isAntiAlias = true }
        val breite = (zeilen.maxOf { stift.measureText(it) } + 40).toInt().coerceIn(400, 6000)
        val bild = Bitmap.createBitmap(breite, zeilen.size * 26 + 40, Bitmap.Config.ARGB_8888)
        val c = Canvas(bild)
        c.drawColor(Color.WHITE)
        zeilen.forEachIndexed { i, z -> c.drawText(z, 20f, 40f + i * 26, stift) }
        speichern(bild, "g_0_pruefung")
    }

    private fun speichern(b: Bitmap, name: String) {
        val datei = File("build/bilder/$name.png")
        datei.parentFile?.mkdirs()
        datei.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
