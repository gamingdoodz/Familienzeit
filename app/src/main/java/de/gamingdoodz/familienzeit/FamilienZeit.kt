package de.gamingdoodz.familienzeit

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.compose.runtime.snapshotFlow
import de.gamingdoodz.familienzeit.benachrichtigung.Benachrichtigungen
import de.gamingdoodz.familienzeit.daten.Feriendienst
import de.gamingdoodz.familienzeit.daten.Gemeinsam
import de.gamingdoodz.familienzeit.daten.Gruppenabgleich
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Muellkalender
import de.gamingdoodz.familienzeit.daten.Zustandsmelder
import de.gamingdoodz.familienzeit.daten.Sicherung
import de.gamingdoodz.familienzeit.daten.Spiegel
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.theme.AnimationsTempo
import de.gamingdoodz.familienzeit.konto.Familien
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus

/** Hält Konto, Kalender, Einstellungen und Benachrichtigungen für die ganze App (eins pro Handy). */
open class FamilienZeit : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + Absturzprotokoll.auffangen)

    override fun onCreate() {
        super.onCreate()
        Absturzprotokoll.installieren(this)
        // Teile mit Compose-Zuständen gleich hier anlegen, außerhalb jedes Snapshots. Entstehen sie erst in einem
        // snapshotFlow, sind ihre Zustände danach ungültig ("Reading a state that was created after the snapshot
        // was taken", Absturz auf Kevs Samsung durch die Spiegelung). Die Konstruktoren lesen nur Einstellungen.
        familien
        konto
        einstellungen
        AnimationsTempo.einrichten(tempo)
        spiegel
        muell
        // Auch ohne Bildschirm (Wecker, Hintergrund) Zustandsänderungen weitergeben
        // (Main statt Main.immediate: nicht mitten im Schreiben melden, sonst kann die App einfrieren)
        Zustandsmelder.starten(scope + Dispatchers.Main)
        registerActivityLifecycleCallbacks(ersterBildschirm)
    }

    /** Beendet den [Zustandsmelder], sobald der erste Bildschirm im Fenster hängt (erst dann läuft der von Compose). */
    private val ersterBildschirm = object : ActivityLifecycleCallbacks {
        override fun onActivityResumed(activity: Activity) {
            unregisterActivityLifecycleCallbacks(this)
            activity.window.decorView.post { Zustandsmelder.beenden() }
        }
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    /** Alle Familien auf diesem Handy (meist eine). */
    val familien: Familien by lazy { Familien(this) }
    /** Konto der Familie, die gerade angezeigt wird. */
    val konto: Konto by lazy { familien.aktivesKonto }
    val einstellungen: Einstellungen by lazy { Einstellungen(this) }
    /** Tempo aller Animationen (Schalter „Animationen“, Handy-Einstellung). */
    val tempo: AnimationsTempo by lazy { AnimationsTempo(this) { einstellungen.animationen } }
    val benachrichtigungen: Benachrichtigungen by lazy { Benachrichtigungen(this, konto, einstellungen, scope) }
    /** Feiertage und Ferien. */
    val feriendienst: Feriendienst by lazy { Feriendienst(this, konto, einstellungen, scope) }
    /** Widgets auf dem Startbildschirm. */
    val widgets: Widgets by lazy { Widgets(this, scope) }
    val kalender: Kalender by lazy {
        Kalender(this, konto, scope).also {
            benachrichtigungen.start(it, weitere)
            feriendienst.start(it)
            widgets.start(it)
            spiegel.start(it)
            muell.start(it)
            geburtstageMelden(it)
            // Nicht über „gruppen“: das bräuchte den Kalender, der hier gerade erst entsteht
            abgleichDerGruppen = Gruppenabgleich(listOf(it) + weitere).apply { start() }
        }
    }

    /** Das Geburtstags-Design richtet sich nach den Personen der angezeigten Familie, nicht nach der Beispielfamilie. */
    private fun geburtstageMelden(kalender: Kalender) {
        scope.launch {
            snapshotFlow { if (kalender.geladen) kalender.daten.let { if (it.beispiel) emptyList() else it.personen } else null }
                .filterNotNull()
                .distinctUntilChanged()
                .collect { einstellungen.merkeGeburtstage(it) }
        }
    }
    /**
     * Kalender der anderen Familien auf diesem Handy. Sie werden nicht angezeigt, aber im Hintergrund
     * abgeglichen, damit Erinnerungen und Hinweise aus allen Familien kommen.
     */
    val weitere: List<Kalender> by lazy { familien.andere.map { Kalender(this, familien.konto(it), scope) } }

    /** „Auch zeigen in“: geteilte Termine zwischen den Familien auf diesem Handy. */
    val gruppen: Gruppenabgleich get() = kalender.let { abgleichDerGruppen }
    private lateinit var abgleichDerGruppen: Gruppenabgleich

    /** Termine der anderen Familien auf diesem Handy (für die gemeinsame Ansicht und den Hinweis auf gleiche Termine). */
    fun andereFamilien(): List<Gemeinsam.Fremd> =
        weitere.filter { it.konto.familieId != null }.map { Gemeinsam.Fremd(it.konto.platz, it.konto.familienName, it.daten) }

    /** Alle Kalender, der angezeigte zuerst. */
    val alleKalender: List<Kalender> get() = listOf(kalender) + weitere

    /** Termine in einen Google Kalender auf dem Handy spiegeln. */
    val spiegel: Spiegel by lazy { Spiegel(this, konto, scope) }
    /** Müllkalender: Abholtermine automatisch eintragen und aktuell halten. */
    val muell: Muellkalender by lazy { Muellkalender(this, konto, scope) }
    /** Tägliche Sicherung auf dem Handy und Wiederherstellen. */
    val sicherung: Sicherung by lazy { Sicherung(this, konto, kalender) }
}
