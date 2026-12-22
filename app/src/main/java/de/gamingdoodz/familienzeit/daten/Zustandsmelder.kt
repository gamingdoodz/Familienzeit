package de.gamingdoodz.familienzeit.daten

import androidx.compose.runtime.snapshots.ObserverHandle
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Sorgt dafür, dass `snapshotFlow` Änderungen auch ohne sichtbare Oberfläche bemerkt.
 *
 * Compose meldet Änderungen an Zuständen nur, solange ein Bildschirm da ist. Läuft die App im Hintergrund
 * (Wecker, Nachsehen, Abgleich), würden Kalender und Benachrichtigungen sonst nichts mitbekommen,
 * z. B. dass die lokalen Daten fertig geladen sind oder die Familie gewechselt hat.
 *
 * Gemeldet wird erst nach dem Schreiben, nie mittendrin: Während der Beobachter läuft, hält Compose eine
 * Sperre. Wer dann gleich meldet (Main.immediate), wartet auf den Recomposer, und räumt der gerade in einem
 * anderen Thread auf (z. B. ein Widget), warten beide für immer aufeinander und die App friert ein.
 *
 * Sobald der erste Bildschirm steht, hört er auf: Compose hat dann bis zum Ende der App einen eigenen Melder.
 * Beide zusammen stoßen doppelte Durchgänge an (Dialoge mit Textfeld kamen in den Tests nie zur Ruhe).
 */
object Zustandsmelder {
    private val gestartet = AtomicBoolean(false)
    private val geplant = AtomicBoolean(false)

    private var beobachter: ObserverHandle? = null

    /** [scope] darf nicht sofort ausführen (kein `Main.immediate`, kein `Unconfined`), siehe oben. */
    fun starten(scope: CoroutineScope) {
        if (!gestartet.compareAndSet(false, true)) return
        geplant.set(false)
        beobachter = Snapshot.registerGlobalWriteObserver {
            if (geplant.compareAndSet(false, true)) {
                scope.launch {
                    geplant.set(false)
                    Snapshot.sendApplyNotifications()
                }
            }
        }
    }

    /** Der erste Bildschirm ist da, ab jetzt meldet Compose selbst. */
    fun beenden() {
        beobachter?.dispose()
        beobachter = null
        gestartet.set(false)
    }
}
