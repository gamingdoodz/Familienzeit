package de.gamingdoodz.familienzeit

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.gamingdoodz.familienzeit.ui.sprache.Sprachmodell
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.vosk.Model
import org.vosk.Recognizer

/**
 * Spracherkennung ohne Google (Vosk über JNA) auf einem echten Android: Sprachpaket laden, Modell öffnen, Ton auswerten.
 * Findet Unverträglichkeiten der fremden Bibliotheken mit einem neuen Android (Speicherseiten, Zugriff auf Java-Felder).
 */
@RunWith(AndroidJUnit4::class)
class SpracheOffline {
    @Test fun modellLaeuft() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        runBlocking { Sprachmodell.jetztLaden(app) }
        Model(Sprachmodell.pfad(app)!!.path).use { modell ->
            Recognizer(modell, 16000f).use { r ->
                repeat(10) { r.acceptWaveForm(ByteArray(3200), 3200) }
                assertTrue("Antwort ohne Text", JSONObject(r.finalResult).has("text"))
            }
        }
    }
}
