package de.gamingdoodz.familienzeit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.gruss.Einladung
import de.gamingdoodz.familienzeit.ui.gruss.EinladungBildschirm
import de.gamingdoodz.familienzeit.ui.gruss.EinladungsAuftrag
import de.gamingdoodz.familienzeit.ui.gruss.Einladungsart
import de.gamingdoodz.familienzeit.ui.gruss.Einladungskarte
import de.gamingdoodz.familienzeit.ui.gruss.KartenBildschirm
import de.gamingdoodz.familienzeit.ui.gruss.Kartenart
import de.gamingdoodz.familienzeit.ui.gruss.einladungsKarte
import de.gamingdoodz.familienzeit.ui.gruss.grusskarteBild
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/** Einladungskarten wie auf Kevs Handy (384 dp, Schrift 115 %) und alle Karten auf einem Blatt. Dateien „e_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class EinladungBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val daten = Beispieldaten.erzeugen(LocalDate.now())
    private val termin = Termin("g", "Leas 6. Geburtstag", LocalDate.of(2027, 5, 8), von = LocalTime.of(15, 0), bis = LocalTime.of(18, 0), ort = "Kletterhalle, Gartenweg 5")

    @Test fun hell() = karte(false)
    @Test fun dunkel() = karte(true)

    private fun karte(dunkel: Boolean) {
        val m = if (dunkel) "dunkel" else "hell"
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel, schrift = 1.15f) {
                EinladungBildschirm(EinladungsAuftrag(Einladungsart.zu(termin), Einladungskarte.aus(termin), true), von = "Familie Berg", daten = daten, onZurueck = {})
            }
        }
        foto("1_karte_$m")
        compose.onNodeWithText("Bewegt verschicken").performScrollTo()
        foto("2_felder_$m")
        compose.onNodeWithText("Drucken").performClick()
        compose.onNodeWithText("Klappkarte").assertExists()
        foto("2_drucken_$m")
        compose.onNodeWithText("Klappkarte").performClick()
        compose.waitForIdle()
        if (dunkel) return
        // Anderer Anlass: andere Designs, der Text wechselt mit
        compose.onNodeWithContentDescription("Anlass Kindergeburtstag, ändern").performScrollTo().performClick()
        foto("3_anlass")
        compose.onNodeWithText("Hochzeit").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(Einladungsart.HOCHZEIT.texte[0]).assertExists()
        foto("4_hochzeit")
    }

    /** Ohne Termin: einen aus dem Kalender nehmen. */
    @Test fun ausDemKalender() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = 1.15f) {
                EinladungBildschirm(EinladungsAuftrag(Einladungsart.GRILLEN, Einladungskarte.leer(Einladungsart.GRILLEN, LocalDate.now()), false), von = "Kev", daten = daten, onZurueck = {})
            }
        }
        compose.onNodeWithText("Aus dem Kalender nehmen").performScrollTo().performClick()
        foto("5_termin_waehlen")
    }

    @Test fun auswahl() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = 1.15f) { KartenBildschirm(onZurueck = {}, onAnlass = {}, art = Kartenart.EINLADUNGEN, heute = LocalDate.of(2027, 5, 1)) }
        }
        foto("6_auswahl")
    }

    @Test fun alleKarten() {
        var messer: TextMeasurer? = null
        compose.setContent { messer = rememberTextMeasurer() }
        compose.waitForIdle()
        val orte = listOf("Kita Sonnenblume, Gartenweg 5", "Bei uns zu Hause", "Gasthaus Zur Linde, Marktplatz 12, 12345 Musterstadt")
        val karten = Einladungsart.entries.flatMap { a ->
            a.designs.mapIndexed { i, d ->
                einladungsKarte(a, Einladung(a.vorschlag, LocalDate.of(2027, 9, 27).plusDays(i % 7L), von = LocalTime.of(15, 0), ende = LocalTime.of(18, 30).takeIf { i % 2 == 0 }, ort = orte[i % 3]), d, a.texte[i % a.texte.size], "Familie Berg")
            }
        }
        val w = 240
        val h = 300
        val spalten = 12
        val blatt = Bitmap.createBitmap(spalten * w, (karten.size + spalten - 1) / spalten * h, Bitmap.Config.ARGB_8888)
        val c = Canvas(blatt)
        val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        karten.forEachIndexed { i, k ->
            val x = i % spalten * w
            val y = i / spalten * h
            c.drawBitmap(grusskarteBild(k, messer!!).asAndroidBitmap(), null, Rect(x, y, x + w, y + h), p)
        }
        val datei = File("build/bilder/e_alle_karten.png")
        datei.parentFile?.mkdirs()
        datei.outputStream().use { blatt.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun foto(name: String) {
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500); compose.waitForIdle()
        captureScreenRoboImage("build/bilder/e_$name.png")
    }
}
