package de.gamingdoodz.familienzeit

import android.Manifest
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import de.gamingdoodz.familienzeit.ui.einstellungen.BundeslandHinweis
import de.gamingdoodz.familienzeit.ui.kalender.KalenderBildschirm
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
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
 * Hinweis „Feiertage und Schulferien zeigen?“ oben im Kalender: Ersteller einer Familie ohne Bundesland.
 * Größe wie Kevs Galaxy S25 Ultra (384 dp, Schrift 115 %). Dateien beginnen mit „ferien_“.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class FerienHinweisBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun schrift() = RuntimeEnvironment.setFontScale(1.15f)
    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)

    @Test fun hinweis() {
        starten(dunkel = false)
        compose.onNodeWithText("Feiertage und Ferien zeigen?").assertExists()
        foto("ferien_1_hinweis_hell")
        compose.onNode(hasText("Wählen")).performSemanticsAction(SemanticsActions.OnClick); warten()
        foto("ferien_2_auswahl_hell")
    }

    @Test fun hinweisDunkel() {
        starten(dunkel = true)
        foto("ferien_3_hinweis_dunkel")
    }

    /** Karte „Keine Bildschirmsperre gefunden“ (Handy ohne PIN, Muster oder Passwort). */
    @Test fun sperreFehlt() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    de.gamingdoodz.familienzeit.ui.einstellungen.SperreKarte(sichtbar = true, onVerstanden = {}, onEinrichten = {})
                }
            }
        }
        warten()
        compose.onNodeWithText("Keine Bildschirmsperre gefunden").assertExists()
        foto("ferien_4_sperre_hell")
    }

    private fun starten(dunkel: Boolean) {
        // Kalender mit der Beispielfamilie (Termine ohne Server) …
        val beispiel = Konto(compose.activity)
        beispiel.willkommenFertig()
        val kalender = Kalender(compose.activity, beispiel, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        // … und für den Hinweis ein Konto als Ersteller einer Familie, noch ohne Bundesland
        compose.activity.getSharedPreferences("konto", Context.MODE_PRIVATE).edit()
            .putString("nutzer", "ich").putString("name", "Kev")
            .putString("familie", "fam1").putString("familien_name", "Familie Sonnenschein")
            .putString("rolle", "ersteller").commit()
        val ersteller = Konto(compose.activity)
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
                        onEinstellungen = {},
                        hinweis = { BundeslandHinweis(einstellungen, ersteller) },
                    )
                }
            }
        }
        warten(2500)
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
