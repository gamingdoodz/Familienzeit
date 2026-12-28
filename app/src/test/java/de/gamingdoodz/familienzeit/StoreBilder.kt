package de.gamingdoodz.familienzeit

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Ferientabelle
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * Bilder für aufklappbare Handys im Store-Eintrag (Google-Pflicht ab April 2027), genau in den verlangten Formaten:
 * innen 1:1 und 4:3, außen 10:16, dazu ein Handy quer 16:9. Jede Seite 960 bis 3840 Pixel. Dateien beginnen mit „store_“,
 * werkzeuge/storebilder.py übernimmt sie nach play/eintrag/bilder.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37])
class StoreBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "de-rDE-w880dp-h880dp-xhdpi")
    @Test fun innenQuadrat() = bild("Woche", "store_falt_1_innen_1zu1")

    @Config(qualifiers = "de-rDE-w960dp-h720dp-land-xhdpi")
    @Test fun innenVierZuDrei() = bild("Monat", "store_falt_2_innen_4zu3")

    @Config(qualifiers = "de-rDE-w450dp-h720dp-port-xhdpi")
    @Test fun aussen() = bild("Woche", "store_falt_3_aussen_10zu16")

    @Config(qualifiers = "de-rDE-w960dp-h540dp-land-xhdpi")
    @Test fun handyQuer() = bild("Woche", "store_quer_16zu9")

    private fun bild(ansicht: String, datei: String) {
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        val ferien = Ferientabelle.lesen(java.io.File("../server/daten/ferien.json").readText()).von(Bundesland.NW)
        kalender.besondereSetzen(BesondereTage(Bundesland.NW, feiertage = true, ferien = ferien))
        Shadows.shadowOf(compose.activity.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        compose.setContent { FamilienZeitTheme(dunkel = false) { FamilienZeitApp(Einstellungen(compose.activity), konto, kalender) } }
        for (i in 0 until 50) {
            if (kalender.geladen && kalender.daten.termine.isNotEmpty()) break
            Thread.sleep(100); warten(100)
        }
        warten()
        compose.onNode(hasText(ansicht) and isSelectable()).performSemanticsAction(SemanticsActions.OnClick)
        warten()
        captureScreenRoboImage("build/bilder/$datei.png")
    }

    private fun warten(ms: Long = 1500) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }
}
