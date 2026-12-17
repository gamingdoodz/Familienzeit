package de.gamingdoodz.familienzeit.benachrichtigung

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.gamingdoodz.familienzeit.Absturzprotokoll
import de.gamingdoodz.familienzeit.FamilienZeit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import org.unifiedpush.android.connector.UnifiedPush

/**
 * Sofort-Hinweise ohne Firebase. Ist ein UnifiedPush-Verteiler auf dem Handy (meist die kostenlose App ntfy),
 * meldet FamilienZeit dessen Adresse beim Server. Trägt jemand aus der Familie einen Termin ein oder ändert ihn,
 * schickt der Server nur ein leeres Wecksignal (ohne Inhalt, ohne Namen). Das Handy gleicht dann sofort ab und
 * zeigt den gewohnten Hinweis ([Benachrichtigungen.aenderungenPruefen]). Ohne Verteiler bleibt alles wie vorher:
 * [NachsehenArbeit] sieht etwa alle 15 Minuten nach.
 */
class Sofort(private val context: Context, private val scope: CoroutineScope) {
    enum class Stand { AN, VERBINDET, KEIN_BOTE, AUS }

    private val speicher = context.getSharedPreferences("sofort", Context.MODE_PRIVATE)
    private val sperre = Mutex()

    /** Für die Einstellungen. */
    var stand by mutableStateOf(Stand.AUS)
        private set

    private var gewollt = false

    val endpoint: String? get() = speicher.getString(ENDPOINT, null)

    /** Wird bei jeder Änderung von Einstellungen/Familien aufgerufen; [an] = Hinweise bei Änderungen gewünscht. */
    fun einrichten(an: Boolean) {
        gewollt = an
        if (!an) {
            if (speicher.getBoolean(ANGEMELDET, false)) {
                runCatching { UnifiedPush.unregister(context) }
                speicher.edit().remove(ENDPOINT).putBoolean(ANGEMELDET, false).apply()
            }
            stand = Stand.AUS
            melden()
            return
        }
        val bote = runCatching { boteWaehlen() }.getOrNull()
        if (bote == null) {
            if (speicher.getBoolean(ANGEMELDET, false)) speicher.edit().remove(ENDPOINT).putBoolean(ANGEMELDET, false).apply()
            stand = Stand.KEIN_BOTE
            melden()
            return
        }
        if (!speicher.getBoolean(ANGEMELDET, false) || endpoint == null) {
            runCatching { UnifiedPush.register(context, messageForDistributor = "FamilienZeit: neue Termine der Familie") }
                .onFailure { Absturzprotokoll.merken(it, "Sofort anmelden") }
            speicher.edit().putBoolean(ANGEMELDET, true).apply()
        }
        stand = if (endpoint != null) Stand.AN else Stand.VERBINDET
        melden()
    }

    /** Noch einmal prüfen (z. B. zurück aus dem Play Store, ntfy frisch installiert). */
    fun nochmal() {
        if (gewollt) einrichten(true)
    }

    /** Gespeicherten oder (falls noch keiner) einen installierten Verteiler nehmen, ntfy bevorzugt. */
    private fun boteWaehlen(): String? {
        val alle = UnifiedPush.getDistributors(context).filter { it != context.packageName }
        val gespeichert = UnifiedPush.getSavedDistributor(context)
        if (gespeichert != null && gespeichert in alle) return gespeichert
        val wahl = alle.firstOrNull { it == NTFY } ?: alle.firstOrNull() ?: return null
        UnifiedPush.saveDistributor(context, wahl)
        speicher.edit().putBoolean(ANGEMELDET, false).apply()
        return wahl
    }

    /** Neue Adresse vom Verteiler. */
    fun neueAdresse(url: String) {
        speicher.edit().putString(ENDPOINT, url).apply()
        scope.launch(Dispatchers.Main) {
            if (gewollt) stand = Stand.AN
            melden()
        }
    }

    /** Der Verteiler hat abgemeldet (z. B. ntfy deinstalliert). */
    fun abgemeldet() {
        speicher.edit().remove(ENDPOINT).putBoolean(ANGEMELDET, false).apply()
        scope.launch(Dispatchers.Main) {
            if (gewollt) stand = Stand.KEIN_BOTE
            melden()
        }
    }

    /** Adresse (oder "" = keine) bei jedem Konto dieses Handys am Server hinterlegen, nur wenn sie sich geändert hat. */
    fun melden() {
        val app = context.applicationContext as? FamilienZeit ?: return
        val url = if (gewollt) endpoint.orEmpty() else ""
        scope.launch(Dispatchers.IO) {
            sperre.withLock {
                for (k in runCatching { app.alleKalender.map { it.konto } }.getOrDefault(emptyList())) {
                    val nutzer = k.nutzerId ?: continue
                    if (k.familieId == null) continue
                    val schluessel = GEMELDET + nutzer
                    if (speicher.getString(schluessel, null) == url) continue
                    runCatching { k.anfrage("POST", "/api/familienzeit/wecker", JSONObject().put("endpoint", url)) }
                        .onSuccess { speicher.edit().putString(schluessel, url).apply() }
                }
            }
        }
    }

    companion object {
        const val NTFY = "io.heckel.ntfy"
        private const val ENDPOINT = "endpoint"
        private const val ANGEMELDET = "angemeldet"
        private const val GEMELDET = "gemeldet_"

        /** ntfy im Play Store öffnen (kostenlos, quelloffen). */
        fun ntfyHolen(context: Context) {
            val markt = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$NTFY")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$NTFY")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(markt) }.onFailure { runCatching { context.startActivity(web) } }
        }
    }
}
