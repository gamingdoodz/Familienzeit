package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.snapshots.Snapshot
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

/** Ein offener Dialog mit Textfeld darf auf dem Gerät nicht ständig neu zeichnen (Akku). */
@RunWith(AndroidJUnit4::class)
class DialogRuhe {
    @Test fun dialogMitTextfeldWirdRuhig() {
        val geschrieben = AtomicInteger()
        val melder = Snapshot.registerGlobalWriteObserver { geschrieben.incrementAndGet() }
        ActivityScenario.launch(ComponentActivity::class.java).use { s ->
            s.onActivity {
                it.setContent {
                    AlertDialog(
                        onDismissRequest = {},
                        confirmButton = { Text("OK") },
                        text = {
                            Column {
                                OutlinedTextField("Nudeln", {}, label = { Text("Gericht") })
                                OutlinedTextField("", {}, label = { Text("Zutaten") })
                            }
                        },
                    )
                }
            }
            Thread.sleep(5_000)
            val anfang = geschrieben.getAndSet(0)
            Thread.sleep(5_000)
            val ruhe = geschrieben.get()
            android.util.Log.i("DialogRuhe", "RUHE am Anfang $anfang, danach in 5 s $ruhe")
            assertTrue("Dialog hat Zustände geschrieben: $anfang", anfang > 0)
            assertTrue("Dialog kommt nicht zur Ruhe: $ruhe Änderungen in 5 s", ruhe < 50)
        }
        melder.dispose()
    }
}
