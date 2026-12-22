package de.gamingdoodz.familienzeit

import androidx.compose.runtime.snapshots.Snapshot
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Robolectric nimmt diese Klasse von selbst statt [FamilienZeit] (Name mit „Test“ davor).
 *
 * Dialoge mit Textfeld kommen in Robolectric sonst nie zur Ruhe („Compose did not get idle“): Das Textfeld
 * schreibt bei jedem Layout Zustände, die Meldung darüber stößt das nächste Layout an. Auf einem echten
 * Android passiert das nicht. Darum wird hier gleich beim Schreiben gemeldet. In der App selbst ist das
 * verboten (siehe Zustandsmelder), hier geht es, weil alles in einem Thread läuft.
 */
class TestFamilienZeit : FamilienZeit() {
    override fun onCreate() {
        super.onCreate()
        if (!gestartet.compareAndSet(false, true)) return
        Snapshot.registerGlobalWriteObserver { Snapshot.sendApplyNotifications() }
    }

    private companion object {
        val gestartet = AtomicBoolean(false)
    }
}
