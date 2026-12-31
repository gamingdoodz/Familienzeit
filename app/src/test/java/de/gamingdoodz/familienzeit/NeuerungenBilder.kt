package de.gamingdoodz.familienzeit

import android.Manifest
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.aktualisierung.NeueVersion
import de.gamingdoodz.familienzeit.aktualisierung.NeueVersionHinweis
import de.gamingdoodz.familienzeit.aktualisierung.Neuerungen
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.einstellungen.EinstellungenBildschirm
import de.gamingdoodz.familienzeit.ui.einstellungen.NeuerungenHinweis
import de.gamingdoodz.familienzeit.ui.kalender.KalenderBildschirm
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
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
 * Neuerungen: Karte oben im Kalender nach einem Update, ausgeklappte Liste und Seite unter Über die App.
 * Größe wie Kevs Galaxy S25 Ultra (384 dp, Schrift 115 %). Dateien beginnen mit „nz_“.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class NeuerungenBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun schrift() = RuntimeEnvironment.setFontScale(1.15f)
    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)

    @Test fun karteNachUpdate() {
        kalender(dunkel = false, gesehen = "2026-12-17")
        compose.onAllNodesWithText("Neu in FamilienZeit").onFirst().assertExists()
        foto("nz_1_karte_hell")
        compose.onNode(hasText("Ansehen")).performSemanticsAction(SemanticsActions.OnClick); warten()
        foto("nz_2_liste_hell")
    }

    @Test fun karteDunkel() {
        kalender(dunkel = true, gesehen = "2026-12-18")
        foto("nz_3_karte_dunkel")
    }

    /** Neue Installation: nichts zeigen, alles still als gesehen merken. */
    @Test fun neueInstallation() {
        val einstellungen = kalender(dunkel = false, gesehen = null)
        assertEquals(0, compose.onAllNodesWithText("Neu in FamilienZeit").fetchSemanticsNodes().size)
        assertEquals(Neuerungen.laden(compose.activity).first().datum.toString(), einstellungen.neuerungenGesehen)
        assertEquals(Neuerungen.alleSchluessel(Neuerungen.laden(compose.activity)), einstellungen.neuerungenGesehenePunkte)
    }

    /** Hinweis auf ein Update: aus dem Play Store und als APK installiert. */
    @Test fun neueVersion() {
        var quelle by mutableStateOf(NeueVersion.Quelle.PLAY)
        var geoeffnet = 0
        var fertig = 0
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    NeueVersionHinweis(quelle, onOeffnen = { geoeffnet++ }, onFertig = { fertig++ })
                }
            }
        }
        warten()
        foto("nz_6_update_play")
        compose.onNode(hasText("Zum Play Store")).performSemanticsAction(SemanticsActions.OnClick); warten()
        assertEquals(1 to 1, geoeffnet to fertig)
        compose.onNode(hasText("Später")).performSemanticsAction(SemanticsActions.OnClick); warten()
        assertEquals(1 to 2, geoeffnet to fertig)
        quelle = NeueVersion.Quelle.APK; warten()
        compose.onNode(hasText("Herunterladen")).assertExists()
        foto("nz_7_update_apk")
    }

    @Test fun seite() {
        val konto = Konto(compose.activity)
        konto.willkommenFertig()
        val einstellungen = Einstellungen(compose.activity)
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = einstellungen.schrift.faktor) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    EinstellungenBildschirm(einstellungen, konto, onZurueck = {}, onWillkommen = {})
                }
            }
        }
        warten(1500)
        compose.onAllNodesWithText("Über die App").onFirst().performScrollTo().performSemanticsAction(SemanticsActions.OnClick); warten()
        foto("nz_4_ueber_hell")
        compose.onAllNodesWithText("Neuerungen").onFirst().performSemanticsAction(SemanticsActions.OnClick); warten()
        foto("nz_5_seite_hell")
        compose.onNode(hasText("30. Dezember 2026")).performScrollTo().performSemanticsAction(SemanticsActions.OnClick); warten()
        foto("nz_5_seite_ausgabe")
        compose.onNode(hasText("Und 18 Kleinigkeiten")).performScrollTo().performSemanticsAction(SemanticsActions.OnClick); warten()
        compose.onNode(hasText("Fristen")).assertExists()
        foto("nz_5_seite_kleinigkeiten")
    }

    private fun kalender(dunkel: Boolean, gesehen: String?): Einstellungen {
        val konto = Konto(compose.activity)
        konto.willkommenFertig()
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        compose.activity.getSharedPreferences("einstellungen", Context.MODE_PRIVATE).edit().apply {
            if (gesehen != null) putString("neuerungen_gesehen", gesehen) else remove("neuerungen_gesehen")
        }.commit()
        Shadows.shadowOf(compose.activity.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val einstellungen = Einstellungen(compose.activity)
        for (i in 0 until 50) {
            if (kalender.geladen && kalender.daten.termine.isNotEmpty()) break
            Thread.sleep(100); ShadowLooper.idleMainLooper()
        }
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel, schrift = einstellungen.schrift.faktor) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    KalenderBildschirm(
                        kalender = kalender,
                        darfSchreiben = true,
                        meldung = null,
                        onMeldungWeg = {},
                        onNeuerTermin = {},
                        onBearbeiten = {},
                        onFamilie = {},
                        hinweis = { NeuerungenHinweis(einstellungen) },
                    )
                }
            }
        }
        warten(2500)
        return einstellungen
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
