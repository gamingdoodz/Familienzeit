package de.gamingdoodz.familienzeit.aktualisierung

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import de.gamingdoodz.familienzeit.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Hinweis „Neue Version verfügbar“. Fragt beim Öffnen und solange die App offen ist ab und zu beim eigenen Server nach.
 * - Als APK von Hand installiert: höchstens einmal pro Stunde, welcher Build als APK bereitliegt. Jede neue Version wird
 *   sofort gemeldet, an dieselbe Version wird höchstens einmal am Tag erinnert.
 * - Aus Google Play: höchstens alle sechs Stunden, welche Version Play schon anbietet (der Server nennt sie erst eine Weile
 *   nach der Freigabe, meist hat Play bis dahin von selbst aktualisiert). Höchstens ein Hinweis am Tag.
 */
object NeueVersion {
    /** Woher die App kommt: bestimmt, welche Version zählt und wohin der Hinweis führt. */
    enum class Quelle(internal val feld: String, internal val abstand: Long, internal val speicher: String) {
        APK("build", ABSTAND_MS, "neue_version"),
        PLAY("play", 6 * ABSTAND_MS, "neue_version_play"),
    }

    data class Hinweis(val build: Int, val quelle: Quelle)

    /** Fester Link: zeigt immer auf die neueste signierte APK von main. */
    val LINK = "https://${BuildConfig.WEB_HOST}/laden/FamilienZeit.apk"
    private val ABFRAGE = "https://${BuildConfig.WEB_HOST}/api/familienzeit/version"
    /** So oft wird höchstens nachgefragt (APK) */
    const val ABSTAND_MS = 60L * 60 * 1000
    private const val TAG_MS = 24 * ABSTAND_MS
    private const val PLAY_STORE = "com.android.vending"

    /** SHA-256 des Upload-Zertifikats, mit dem die APK vom Server signiert ist (wie FINGERABDRUECKE in server/pb_hooks/lib.js). */
    private const val APK_ZERTIFIKAT = "51CD5132D150FD1B14CB5BED989C829CE5CE07201568F0927BA316668D43405D"

    /** null: Debug-Versionen, Testläufe und Installationen aus anderen Quellen, dort gibt es keinen Hinweis. */
    fun quelle(context: Context): Quelle? {
        if (BuildConfig.DEBUG) return null
        val pm = context.packageManager
        val von = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(context.packageName)
            }
        }.getOrNull()
        return quelle(von, runCatching { mitUploadSchluessel(context) }.getOrDefault(false))
    }

    fun quelle(installiertVon: String?, uploadSchluessel: Boolean): Quelle? = when {
        vonHand(installiertVon, uploadSchluessel) -> Quelle.APK
        installiertVon == PLAY_STORE -> Quelle.PLAY
        else -> null
    }

    /**
     * Entscheidend ist die Unterschrift: Play verteilt die App mit einem anderen Schlüssel, die APK vom Server ließe sich
     * darüber gar nicht installieren. Wer installiert hat, ist nicht überall bekannt (null, z. B. möglich unter Sailfish OS).
     */
    fun vonHand(installiertVon: String?, uploadSchluessel: Boolean): Boolean =
        uploadSchluessel && installiertVon != PLAY_STORE

    private fun mitUploadSchluessel(context: Context): Boolean {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val soll = APK_ZERTIFIKAT.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            return pm.hasSigningCertificate(context.packageName, soll, PackageManager.CERT_INPUT_SHA256)
        }
        @Suppress("DEPRECATION")
        val zertifikate = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures.orEmpty()
        return zertifikate.any { z ->
            MessageDigest.getInstance("SHA-256").digest(z.toByteArray()).joinToString("") { "%02X".format(it) } == APK_ZERTIFIKAT
        }
    }

    private fun speicher(context: Context, quelle: Quelle) = context.getSharedPreferences(quelle.speicher, Context.MODE_PRIVATE)

    /** Hinweis auf eine neuere Version, wenn jetzt daran erinnert werden soll, sonst null. */
    suspend fun pruefen(context: Context): Hinweis? {
        val quelle = quelle(context) ?: return null
        val speicher = speicher(context, quelle)
        val jetzt = System.currentTimeMillis()
        var neueste = speicher.getInt("neueste", 0)
        if (vorbei(speicher.getLong("geprueft", 0), quelle.abstand, jetzt)) {
            // Ohne Internet gilt, was zuletzt bekannt war; beim nächsten Öffnen wird wieder gefragt
            withContext(Dispatchers.IO) { runCatching { abfragen(quelle) }.getOrNull() }?.let {
                neueste = it
                speicher.edit().putLong("geprueft", jetzt).putInt("neueste", it).apply()
            }
        }
        val gezeigt = speicher.getLong("gezeigt", 0)
        val dran = when (quelle) {
            Quelle.APK -> erinnern(BuildConfig.VERSION_CODE, neueste, speicher.getInt("gezeigter_build", 0), gezeigt, jetzt)
            Quelle.PLAY -> erinnernPlay(BuildConfig.VERSION_CODE, neueste, gezeigt, jetzt)
        }
        return if (dran) Hinweis(neueste, quelle) else null
    }

    /** Neuere Version noch nie gezeigt: sofort. Schon gezeigt: nach einem Tag wieder. */
    fun erinnern(eigener: Int, neueste: Int, gezeigterBuild: Int, gezeigtUm: Long, jetzt: Long): Boolean =
        neueste > eigener && (neueste > gezeigterBuild || vorbei(gezeigtUm, TAG_MS, jetzt))

    /** Play aktualisiert meist selbst, darum auch bei mehreren neuen Versionen höchstens einmal am Tag. */
    fun erinnernPlay(eigener: Int, neueste: Int, gezeigtUm: Long, jetzt: Long): Boolean =
        neueste > eigener && vorbei(gezeigtUm, TAG_MS, jetzt)

    /** Auch wahr, wenn die Uhr zurückgestellt wurde, sonst käme der Hinweis lange nicht mehr. */
    private fun vorbei(seit: Long, dauer: Long, jetzt: Long) = jetzt - seit !in 0 until dauer

    /** Nach dem Antippen merken, damit der Hinweis zu dieser Version nicht ständig kommt. */
    fun gezeigt(context: Context, hinweis: Hinweis) {
        speicher(context, hinweis.quelle).edit().putInt("gezeigter_build", hinweis.build).putLong("gezeigt", System.currentTimeMillis()).apply()
    }

    /** Öffnet den Download der APK oder die Seite der App im Play Store. */
    fun oeffnen(context: Context, quelle: Quelle) {
        fun auf(adresse: String, paket: String? = null) =
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adresse)).setPackage(paket)) }
        when (quelle) {
            Quelle.APK -> auf(LINK)
            Quelle.PLAY -> auf("market://details?id=${context.packageName}", PLAY_STORE)
                .onFailure { auf("https://play.google.com/store/apps/details?id=${context.packageName}") }
        }
    }

    private fun abfragen(quelle: Quelle): Int? {
        val verbindung = (URL(ABFRAGE).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
        }
        try {
            if (verbindung.responseCode != 200) return null
            val text = verbindung.inputStream.bufferedReader().use { it.readText() }
            return buildNummer(text, quelle)
        } finally {
            verbindung.disconnect()
        }
    }

    /**
     * {"build":297,"play":290} → 297 (APK) oder 290 (Play), null solange der Server keine APK hat oder Play nicht kennt.
     * 0 bei Play ist eine Antwort (noch nichts freigegeben oder zurückgezogen): dann vergisst die App, was sie vorher wusste.
     */
    fun buildNummer(antwort: String, quelle: Quelle): Int? =
        runCatching { JSONObject(antwort).optInt(quelle.feld, -1) }.getOrNull()
            ?.takeIf { it > 0 || (it == 0 && quelle == Quelle.PLAY) }
}
