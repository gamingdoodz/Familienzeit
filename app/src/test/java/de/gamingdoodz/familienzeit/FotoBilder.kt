package de.gamingdoodz.familienzeit

import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.FotoVorschlag
import de.gamingdoodz.familienzeit.daten.Fototext
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.PaketZustand
import de.gamingdoodz.familienzeit.daten.Planerfoto
import de.gamingdoodz.familienzeit.ui.foto.FotoFamilie
import de.gamingdoodz.familienzeit.ui.foto.FotoInhalt
import de.gamingdoodz.familienzeit.ui.foto.FotoPlaner
import de.gamingdoodz.familienzeit.ui.foto.FotoSchritt
import de.gamingdoodz.familienzeit.ui.foto.FotoZustand
import de.gamingdoodz.familienzeit.ui.sprache.PaketAnzeige
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Bilder von „Termine vom Foto“ in Kevs Handygröße, hell und dunkel (f*.png). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class FotoBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val heute = LocalDate.now()
    private val bsp = Beispieldaten.erzeugen(heute)
    private val daten = Kalenderdaten(bsp.personen, emptyList())
    private var schrift by mutableStateOf(1f)
    private var paket by mutableStateOf(PaketAnzeige(PaketZustand.FEHLT))

    @Test fun hell() = alle(dunkel = false)

    @Test fun dunkel() = alle(dunkel = true)

    private fun alle(dunkel: Boolean) {
        val m = if (dunkel) "dunkel" else "hell"
        val z = FotoZustand()
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, schrift)) {
                FamilienZeitTheme(dunkel = dunkel) {
                    FotoInhalt(z, darfSchreiben = true, paket = paket, onPaketLaden = {}, onPaketAbbrechen = {}, onZurueck = {}, onKamera = {}, onGalerie = {}, onFamilie = { z.familie = it }, onEintragen = {}, onRueckgaengig = {}, onSelbst = {})
                }
            }
        }
        warten(1500)
        foto("f1_start_$m")
        if (!dunkel) pruefeBedienbar("Start")

        File("src/androidTest/assets/fotos/druck_schulkalender.jpg").takeIf { it.exists() }?.let { z.bild = BitmapFactory.decodeFile(it.path)?.asImageBitmap() }
        // Beim ersten Foto: Texterkennung einmal laden
        z.schritt = FotoSchritt.PAKET
        warten(1200)
        foto("f8_texterkennung_laden_$m")
        if (!dunkel) pruefeBedienbar("Texterkennung laden")
        paket = PaketAnzeige(PaketZustand.LAEDT, 0.42f)
        warten(700)
        foto("f9_texterkennung_laedt_$m")

        z.schritt = FotoSchritt.LESEN
        warten(700)
        foto("f2_lesen_$m")

        // Ganzer Schulkalender
        val jahr = heute.year + 1
        val text = """
            Grundschule am Lindenhof
            Termine 2. Halbjahr – Schuljahr ${jahr - 1}/${jahr % 100}
            Mo 11.01. Unterrichtsbeginn nach den Ferien
            Do 21.01. Elternabend Klasse 2b, 19:30 Uhr
            Fr 29.01. Zeugnisausgabe, Schulschluss 11:15 Uhr
            01.02. - 05.02. Winterferien
            Di 16.02. Faschingsfeier in der Turnhalle Lena
            Mi 10.03. Schulfotograf
        """.trimIndent()
        val e = Fototext.lesen(text, heute)
        z.familien = listOf(FotoFamilie(0, "Familie Sommer", daten.personen))
        z.familie = 0
        z.text = e.text
        z.vorschlaege = FotoVorschlag.aus(e.funde, daten, heute)
        z.schritt = FotoSchritt.VORSCHAU
        warten(1500)
        foto("f3_vorschau_$m")
        if (!dunkel) pruefeBedienbar("Vorschau")

        // Zwei Familien, Lena für alle
        z.familien = listOf(FotoFamilie(0, "Familie Sommer", daten.personen), FotoFamilie(1, "Oma und Opa", emptyList()))
        z.fuerAlle = listOf("lena")
        z.vorschlaege = FotoVorschlag.personenFuerAlle(z.vorschlaege, listOf("lena")).mapIndexed { i, v -> if (i == 5) v.copy(an = false) else v }
        warten(1200)
        foto("f4_familien_$m")

        // Einzelne Terminkarte
        val karte = Fototext.lesen("Kinderarztpraxis Dr. Sommer\nBahnhofstraße 7, 79098 Freiburg\nIhr nächster Termin:\nMittwoch, 20.01.$jahr um 9:45 Uhr\nU-Heft mitbringen", heute)
        z.familien = listOf(FotoFamilie(0, "Familie Sommer", daten.personen))
        z.fuerAlle = emptyList()
        z.vorschlaege = FotoVorschlag.aus(karte.funde, daten, heute)
        warten(1200)
        foto("f5_karte_$m")

        // Familienplaner von der Wand: Monat, Spalten und Uhrzeiten ohne Text
        val monat = YearMonth.from(heute).plusMonths(1)
        fun f(tag: Int, spalten: List<String>, titel: String, von: String? = null, bis: String? = null, bisTag: Int = tag) = Fototext.Fund(
            titel.ifEmpty { "Termin" }, monat.atDay(tag), monat.atDay(bisTag), von?.let(LocalTime::parse), bis?.let(LocalTime::parse),
            quelle = titel, ohneTitel = titel.isEmpty(), spalten = spalten,
        )
        val planer = Planerfoto.Ergebnis(
            monat, true, listOf("Mama", "Papa", "Lena", "Alle"),
            listOf(
                f(3, listOf("Mama"), "", "16:00", "10:00", 4), f(5, listOf("Papa"), "Turnen", "15:30"), f(7, listOf("Mama"), "", "09:30", "12:30"),
                f(8, listOf("Lena"), "Ferien", bisTag = 12), f(18, listOf("Mama", "Papa"), "Elternabend", "19:00"), f(22, listOf("Alle"), "Oma Besuch"),
            ),
            "",
        )
        val zuordnung = FotoVorschlag.zuordnen(planer.spalten, daten.personen)
        z.vorschlaege = FotoVorschlag.aus(planer.funde, daten, heute, zuordnung)
        z.planer = FotoPlaner.aus(planer, z.vorschlaege, zuordnung)
        warten(1200)
        foto("f10_planer_$m")
        if (!dunkel) {
            pruefeBedienbar("Familienplaner")
            schrift = 1.6f
            warten(1200)
            foto("f10_planer_grosse_schrift")
            schrift = 1f
        }
        z.planer = null

        z.schritt = FotoSchritt.NICHTS
        warten(1200)
        foto("f6_nichts_$m")

        z.eingetragen = 6
        z.schritt = FotoSchritt.FERTIG
        warten(1500)
        foto("f7_fertig_$m")

        if (!dunkel) {
            z.vorschlaege = FotoVorschlag.aus(e.funde, daten, heute)
            z.schritt = FotoSchritt.VORSCHAU
            schrift = 1.6f
            warten(1500)
            foto("f3_vorschau_grosse_schrift")
            schrift = 1f
        }
    }

    /** Alles Antippbare hat einen Namen und ist mindestens 48 dp groß. */
    private fun pruefeBedienbar(ansicht: String) {
        val mindestens = with(compose.density) { 48.dp.toPx() } - 1f
        compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .filter { it.boundsInRoot.width > 0f && it.boundsInRoot.height > 0f }
            .forEach { knoten ->
                val name = (knoten.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                    knoten.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }).joinToString(" ")
                val flaeche = knoten.touchBoundsInRoot
                assertTrue("$ansicht: Knopf ohne Namen bei ${knoten.boundsInRoot}: ${knoten.config}", name.isNotBlank())
                val breite = maxOf(flaeche.width, knoten.size.width.toFloat())
                val hoehe = maxOf(flaeche.height, knoten.size.height.toFloat())
                assertTrue("$ansicht: „$name“ ist zu klein ($breite x $hoehe px)", breite >= mindestens && hoehe >= mindestens)
            }
    }

    private fun warten(ms: Long = 1000) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    private fun foto(name: String) {
        captureScreenRoboImage("build/bilder/$name.png")
    }
}
