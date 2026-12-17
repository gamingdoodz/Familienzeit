package de.gamingdoodz.familienzeit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.ui.gruss.Design
import de.gamingdoodz.familienzeit.ui.gruss.GrussAuftrag
import de.gamingdoodz.familienzeit.ui.gruss.GrussBildschirm
import de.gamingdoodz.familienzeit.ui.gruss.Grusskarte
import de.gamingdoodz.familienzeit.ui.gruss.Karte
import de.gamingdoodz.familienzeit.ui.gruss.grusskarteBild
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** Grußkarte zum Geburtstag: Bildschirm in Kevs Handygröße (g*.png) und jede Karte so, wie sie verschickt wird. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class GrussBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun hell() = bildschirm(dunkel = false)

    @Test fun dunkel() = bildschirm(dunkel = true)

    private fun bildschirm(dunkel: Boolean) {
        val m = if (dunkel) "dunkel" else "hell"
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                GrussBildschirm(GrussAuftrag("Lena", 8), von = "Kev", onZurueck = {})
            }
        }
        warten()
        foto("g1_gruss_$m")
        if (!dunkel) {
            pruefeBedienbar()
            compose.onNodeWithContentDescription("Design Sternenhimmel").performClick()
            warten()
            foto("g2_gruss_sterne_$m")
            compose.onNodeWithContentDescription("Anderer Text").performClick()
            compose.onNodeWithContentDescription("Design Torte").performClick()
            warten()
            foto("g3_gruss_torte_$m")
        }
    }

    /** Jede Karte in voller Größe (1080 x 1350), dazu eine Übersicht aller Designs. */
    @Test fun karten() {
        var messer: TextMeasurer? = null
        compose.setContent { messer = rememberTextMeasurer() }
        warten(200)
        val tm = messer!!
        val beispiele = listOf(
            Karte(Design.BALLONS, "Lena", Grusskarte.texte[0], "Kev", 8),
            Karte(Design.KONFETTI, "Opa Heinz", Grusskarte.texte[3], "Kev und Familie", 75),
            Karte(Design.TORTE, "Mia", Grusskarte.texte[4], "Papa", 5),
            Karte(Design.GIRLANDE, "Tante Sabine", Grusskarte.texte[1], "Kev, Lisa und die Kinder"),
            Karte(Design.STERNE, "Jonas", Grusskarte.texte[2], "Kev", 13),
            Karte(Design.BLUMEN, "Oma Gisela", Grusskarte.texte[5], "Deine Enkel", 80),
        )
        val bilder = beispiele.map { k ->
            val b = grusskarteBild(k, tm).asAndroidBitmap()
            assertEquals(Grusskarte.BREITE, b.width)
            assertEquals(Grusskarte.HOEHE, b.height)
            speichern(b, "karte_${k.design.name.lowercase()}")
            b
        }
        // Sehr langer Name und Text dürfen nicht überlaufen (wird kleiner)
        speichern(
            grusskarteBild(Karte(Design.GIRLANDE, "Maximilian-Alexander", "a ".repeat(100), "Kev"), tm).asAndroidBitmap(),
            "karte_lang",
        )

        // Übersicht: 3 x 2
        val w = 540
        val h = 675
        val rand = 30
        val alle = Bitmap.createBitmap(rand + 3 * (w + rand), rand + 2 * (h + rand), Bitmap.Config.ARGB_8888)
        val c = Canvas(alle)
        c.drawColor(0xFFF7F6F2.toInt())
        val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        bilder.forEachIndexed { i, b ->
            val x = rand + (i % 3) * (w + rand)
            val y = rand + (i / 3) * (h + rand)
            c.drawBitmap(b, null, Rect(x, y, x + w, y + h), p)
        }
        speichern(alle, "karten_uebersicht")
    }

    private fun speichern(b: Bitmap, name: String) {
        val datei = File("build/bilder/$name.png")
        datei.parentFile?.mkdirs()
        datei.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun pruefeBedienbar() {
        val mindestens = with(compose.density) { 48.dp.toPx() } - 1f
        compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .filter { it.boundsInRoot.width > 0f && it.boundsInRoot.height > 0f }
            .forEach { knoten ->
                val name = (knoten.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                    knoten.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }).joinToString(" ")
                val flaeche = knoten.touchBoundsInRoot
                assertTrue("Knopf ohne Namen bei ${knoten.boundsInRoot}", name.isNotBlank())
                val breite = maxOf(flaeche.width, knoten.size.width.toFloat())
                val hoehe = maxOf(flaeche.height, knoten.size.height.toFloat())
                assertTrue("„$name“ ist zu klein ($breite x $hoehe px)", breite >= mindestens && hoehe >= mindestens)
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
