package de.gamingdoodz.familienzeit

import android.app.Application
import androidx.compose.runtime.snapshots.Snapshot
import de.gamingdoodz.familienzeit.benachrichtigung.Benachrichtigungen
import de.gamingdoodz.familienzeit.daten.Feriendienst
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Zustandsmelder
import de.gamingdoodz.familienzeit.daten.Sicherung
import de.gamingdoodz.familienzeit.daten.Spiegel
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Hält Konto, Kalender, Einstellungen und Benachrichtigungen für die ganze App (eins pro Handy). */
class FamilienZeit : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + Absturzprotokoll.auffangen)

    override fun onCreate() {
        super.onCreate()
        Absturzprotokoll.installieren(this)
        // Auch ohne Bildschirm (Wecker, Hintergrund) Zustandsänderungen weitergeben
        Zustandsmelder.starten(scope)
    }
    val konto: Konto by lazy { Snapshot.global { Konto(this) } }
    val einstellungen: Einstellungen by lazy { Snapshot.global { Einstellungen(this) } }
    val benachrichtigungen: Benachrichtigungen by lazy { Snapshot.global { Benachrichtigungen(this, konto, einstellungen, scope) } }
    /** Feiertage und Ferien. */
    val feriendienst: Feriendienst by lazy { Snapshot.global { Feriendienst(this, konto, einstellungen, scope) } }
    /** Widgets auf dem Startbildschirm. */
    val widgets: Widgets by lazy { Snapshot.global { Widgets(this, scope) } }
    val kalender: Kalender by lazy {
        // Außerhalb jedes Snapshots anlegen: wird der Kalender (oder ein Teil mit Zuständen) zum ersten Mal
        // in einem snapshotFlow oder einer Oberfläche gebraucht, wären seine Zustände sonst später ungültig
        // ("Reading a state that was created after the snapshot was taken", Absturz auf Kevs Samsung).
        Snapshot.global {
            konto; einstellungen; spiegel
            Kalender(this, konto, scope).also {
                benachrichtigungen.start(it)
                feriendienst.start(it)
                widgets.start(it)
                spiegel.start(it)
            }
        }
    }
    /** Termine in einen Google Kalender auf dem Handy spiegeln. */
    val spiegel: Spiegel by lazy { Snapshot.global { Spiegel(this, konto, scope) } }
    /** Tägliche Sicherung auf dem Handy und Wiederherstellen. */
    val sicherung: Sicherung by lazy { Snapshot.global { Sicherung(this, konto, kalender) } }
}
