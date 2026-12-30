package de.gamingdoodz.familienzeit.daten

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock

/** Meldet, solange die App offen ist, wenn das Handy wieder richtig im Internet ist. Fragt nichts ab, Android ruft an. */
internal class Netzwacht(context: Context, private val wiederDa: () -> Unit) {
    private val verbindungen = context.getSystemService(ConnectivityManager::class.java)
    private var horcht = false
    private var zuletzt = 0L

    private val horcher = object : ConnectivityManager.NetworkCallback() {
        // Kommt auch, wenn sich nur der Empfang ändert, darum höchstens alle paar Sekunden weitersagen
        override fun onCapabilitiesChanged(network: Network, kann: NetworkCapabilities) {
            if (!kann.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return
            val jetzt = SystemClock.elapsedRealtime()
            if (zuletzt != 0L && jetzt - zuletzt < ABSTAND_MS) return
            zuletzt = jetzt
            wiederDa()
        }

        override fun onLost(network: Network) {
            zuletzt = 0L
        }
    }

    fun beobachten() {
        if (horcht) return
        horcht = runCatching { verbindungen?.registerDefaultNetworkCallback(horcher) ?: error("kein Netzdienst") }.isSuccess
    }

    fun beenden() {
        if (!horcht) return
        horcht = false
        runCatching { verbindungen?.unregisterNetworkCallback(horcher) }
    }

    private companion object {
        const val ABSTAND_MS = 10_000L
    }
}
