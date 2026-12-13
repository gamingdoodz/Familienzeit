package de.gamingdoodz.familienzeit.daten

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
 */
object Zustandsmelder {
    private val gestartet = AtomicBoolean(false)
    private val geplant = AtomicBoolean(false)

    fun starten(scope: CoroutineScope) {
        if (!gestartet.compareAndSet(false, true)) return
        Snapshot.registerGlobalWriteObserver {
            if (geplant.compareAndSet(false, true)) {
                scope.launch {
                    geplant.set(false)
                    Snapshot.sendApplyNotifications()
                }
            }
        }
    }
}
