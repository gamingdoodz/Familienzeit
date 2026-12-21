package de.gamingdoodz.familienzeit

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * Führung „Das kann die App“ nach dem Gründen oder Beitreten, und die Wege von dort und zurück.
 * Größe wie Kevs Galaxy S25 Ultra (384 dp, Schrift 115 %). Dateien beginnen mit „fz_“.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class FuehrungBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var einstellungen: Einstellungen

    @Before fun schrift() = RuntimeEnvironment.setFontScale(1.15f)
    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)

    @Test fun ersteller() {
        starten("ersteller")
        assertTrue(da("Müllkalender"))
        foto("fz_1_gegruendet_hell")
        punkt("Wandmodus").performScrollTo(); warten()
        foto("fz_2_mitte_hell")
        punkt("Andere Kalender").performScrollTo(); warten()
        foto("fz_3_ende_hell")
    }

    @Test fun dunkel() {
        starten("ersteller", dunkel = true)
        foto("fz_4_gegruendet_dunkel")
    }

    @Test fun beigetreten() {
        starten("erwachsener")
        assertFalse(da("Jemanden einladen"))
        foto("fz_5_beigetreten_hell")
    }

    @Test fun kind() {
        starten("kind")
        assertFalse(da("Müllkalender"))
        foto("fz_6_kind_hell")
    }

    @Config(qualifiers = "de-rDE-w1280dp-h800dp-land-240dpi")
    @Test fun tablet() {
        starten("ersteller")
        foto("fz_7_tablet")
    }

    /** Punkt öffnen, zurück zur Führung, dann zum Kalender: danach kommt sie nicht wieder von selbst. */
    @Test fun wege() {
        starten("ersteller")
        punkt("Müllkalender").tippen(); warten()
        assertFalse(da("Zum Kalender"))
        zurueck()
        assertTrue(da("Zum Kalender"))
        // Unterseite der Einstellungen: Zurück führt wieder zur Führung, nicht zur Startseite der Einstellungen
        punkt("Aussehen").tippen(); warten()
        assertTrue(compose.onAllNodes(hasText("Hell oder dunkel")).fetchSemanticsNodes().isNotEmpty())
        zurueck()
        assertTrue(da("Zum Kalender"))
        punkt("Zum Kalender").tippen(); warten()
        assertTrue(compose.onAllNodes(hasContentDescription("Einstellungen")).fetchSemanticsNodes().isNotEmpty())
        assertFalse(einstellungen.fuehrungOffen)
        einstellungen.fuehrungVormerken()
        assertFalse(einstellungen.fuehrungOffen)
        // Später: oben in den Einstellungen, ohne „Zum Kalender“
        compose.onAllNodes(hasContentDescription("Einstellungen") and hasClickAction()).onFirst().tippen(); warten()
        punkt("Das kann die App").tippen(); warten()
        assertTrue(da("Müllkalender"))
        assertFalse(da("Zum Kalender"))
        zurueck()
        assertEquals(1, compose.onAllNodes(hasText("Einstellung suchen")).fetchSemanticsNodes().size)
        foto("fz_8_einstellungen_hell")
    }

    private fun starten(rolle: String, dunkel: Boolean = false) {
        compose.activity.getSharedPreferences("konto", Context.MODE_PRIVATE).edit().clear()
            .putString("nutzer", "kev").putString("name", "Kev")
            .putString("familie", "fam1").putString("familien_name", "Familie Sonnenschein")
            .putString("rolle", rolle)
            .putString("mitglieder", """[{"id":"kev","name":"Kev","role":"$rolle"}]""")
            .commit()
        val konto = Konto(compose.activity)
        konto.willkommenFertig()
        Shadows.shadowOf(compose.activity.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Shadows.shadowOf(AppWidgetManager.getInstance(compose.activity)).setRequestPinAppWidgetSupported(true)
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        einstellungen = Einstellungen(compose.activity)
        einstellungen.fuehrungVormerken()
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel, schrift = einstellungen.schrift.faktor) {
                FamilienZeitApp(einstellungen, konto, kalender)
            }
        }
        warten(2000)
    }

    private fun da(text: String) = compose.onAllNodes(hasText(text) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()

    private fun punkt(text: String) = compose.onAllNodes(hasText(text) and hasClickAction()).onFirst()

    private fun SemanticsNodeInteraction.tippen() {
        performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun zurueck() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        warten()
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
