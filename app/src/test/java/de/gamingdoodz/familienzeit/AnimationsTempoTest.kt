package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import de.gamingdoodz.familienzeit.ui.theme.AnimationsTempo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Schalter „Animationen“: aus = jede Animation ist sofort am Ziel. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnimationsTempoTest {
    private var an = true
    private val tempo = AnimationsTempo(RuntimeEnvironment.getApplication()) { an }

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>(effectContext = tempo)

    @Test fun ausHeisstSofortAmZiel() {
        an = false
        assertEquals(1f, nachKurzerZeit(), 0f)
    }

    @Test fun anBewegtSich() {
        val wert = nachKurzerZeit()
        assertTrue("$wert", wert > 0f && wert < 1f)
    }

    /** Wert einer Animation von 0 nach 1 (eine Sekunde lang) nach 200 ms. */
    private fun nachKurzerZeit(): Float {
        var ziel by mutableStateOf(0f)
        var wert = 0f
        compose.setContent {
            val jetzt by animateFloatAsState(ziel, tween(1000), label = "Probe")
            wert = jetzt
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        ziel = 1f
        compose.mainClock.advanceTimeBy(200)
        return wert
    }
}
