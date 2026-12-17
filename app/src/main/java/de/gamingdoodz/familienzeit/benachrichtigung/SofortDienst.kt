package de.gamingdoodz.familienzeit.benachrichtigung

import de.gamingdoodz.familienzeit.FamilienZeit
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage

/**
 * Empfängt das Wecksignal vom UnifiedPush-Verteiler (z. B. ntfy). Das Signal hat keinen Inhalt:
 * es heißt nur „bei der Familie hat sich etwas getan“, die App gleicht dann sofort ab ([NachsehenArbeit.sofort]).
 */
class SofortDienst : PushService() {
    private val sofort: Sofort? get() = (applicationContext as? FamilienZeit)?.sofort

    override fun onNewEndpoint(endpoint: PushEndpoint, instance: String) {
        sofort?.neueAdresse(endpoint.url)
    }

    override fun onMessage(message: PushMessage, instance: String) {
        NachsehenArbeit.sofort(applicationContext)
    }

    override fun onRegistrationFailed(reason: FailedReason, instance: String) {
        sofort?.abgemeldet()
    }

    override fun onUnregistered(instance: String) {
        sofort?.abgemeldet()
    }
}
