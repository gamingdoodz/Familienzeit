package de.gamingdoodz.familienzeit.daten

import android.os.SystemClock

/** Welcher Termin gerade eben auf diesem Handy gespeichert wurde (für ein kurzes Aufspringen im Kalender). */
object Frisch {
    private const val DAUER = 2_500L
    @Volatile private var zuletzt: Pair<String, Long>? = null

    fun merken(id: String) { zuletzt = id to SystemClock.uptimeMillis() }

    fun ist(id: String): Boolean = zuletzt?.let { (i, seit) -> i == id && SystemClock.uptimeMillis() - seit < DAUER } == true
}
