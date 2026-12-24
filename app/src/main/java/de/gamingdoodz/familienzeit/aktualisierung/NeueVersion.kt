package de.gamingdoodz.familienzeit.aktualisierung

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import de.gamingdoodz.familienzeit.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Hinweis „Neue Version verfügbar“ nur für Handys, auf denen die App als APK von Hand installiert wurde
 * (nicht aus Google Play, dort aktualisiert Play selbst). Fragt beim Öffnen und solange die App offen ist höchstens
 * einmal pro Stunde beim eigenen Server nach, welcher Build als APK bereitliegt. Jede neue Version wird sofort
 * gemeldet, an dieselbe Version wird höchstens einmal am Tag erinnert.
 */
object NeueVersion {
    /** Fester Link: zeigt immer auf die neueste signierte APK von main. */
    val LINK = "https://${BuildConfig.WEB_HOST}/laden/FamilienZeit.apk"
    private val ABFRAGE = "https://${BuildConfig.WEB_HOST}/api/familienzeit/version"
    /** So oft wird höchstens nachgefragt */
    const val ABSTAND_MS = 60L * 60 * 1000
    private const val TAG_MS = 24 * ABSTAND_MS

    /** SHA-256 des Upload-Zertifikats, mit dem die APK vom Server signiert ist (wie FINGERABDRUECKE in server/pb_hooks/lib.js). */
    private const val APK_ZERTIFIKAT = "51CD5132D150FD1B14CB5BED989C829CE5CE07201568F0927BA316668D43405D"

    /** Als APK von Hand installiert? Play, Debug-Versionen und Testläufe zählen nicht. */
    fun alsApkInstalliert(context: Context): Boolean {
        if (BuildConfig.DEBUG) return false
        val pm = context.packageManager
        val von = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(context.packageName)
            }
        }.getOrNull()
        return vonHand(von, runCatching { mitUploadSchluessel(context) }.getOrDefault(false))
    }

    /**
     * Entscheidend ist die Unterschrift: Play verteilt die App mit einem anderen Schlüssel, die APK vom Server ließe sich
     * darüber gar nicht installieren. Wer installiert hat, ist nicht überall bekannt (null, z. B. möglich unter Sailfish OS).
     */
    fun vonHand(installiertVon: String?, uploadSchluessel: Boolean): Boolean =
        uploadSchluessel && installiertVon != "com.android.vending"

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

    private fun speicher(context: Context) = context.getSharedPreferences("neue_version", Context.MODE_PRIVATE)

    /** Build-Nummer der neueren Version, wenn jetzt daran erinnert werden soll, sonst null. */
    suspend fun pruefen(context: Context): Int? {
        if (!alsApkInstalliert(context)) return null
        val speicher = speicher(context)
        val jetzt = System.currentTimeMillis()
        var neueste = speicher.getInt("neueste", 0)
        if (vorbei(speicher.getLong("geprueft", 0), ABSTAND_MS, jetzt)) {
            // Ohne Internet gilt, was zuletzt bekannt war; beim nächsten Öffnen wird wieder gefragt
            withContext(Dispatchers.IO) { runCatching { abfragen() }.getOrNull() }?.let {
                neueste = it
                speicher.edit().putLong("geprueft", jetzt).putInt("neueste", it).apply()
            }
        }
        return neueste.takeIf {
            erinnern(BuildConfig.VERSION_CODE, it, speicher.getInt("gezeigter_build", 0), speicher.getLong("gezeigt", 0), jetzt)
        }
    }

    /** Neuere Version noch nie gezeigt: sofort. Schon gezeigt: nach einem Tag wieder. */
    fun erinnern(eigener: Int, neueste: Int, gezeigterBuild: Int, gezeigtUm: Long, jetzt: Long): Boolean =
        neueste > eigener && (neueste > gezeigterBuild || vorbei(gezeigtUm, TAG_MS, jetzt))

    /** Auch wahr, wenn die Uhr zurückgestellt wurde, sonst käme der Hinweis lange nicht mehr. */
    private fun vorbei(seit: Long, dauer: Long, jetzt: Long) = jetzt - seit !in 0 until dauer

    /** Nach dem Antippen merken, damit der Hinweis zu dieser Version nicht ständig kommt. */
    fun gezeigt(context: Context, build: Int) {
        speicher(context).edit().putInt("gezeigter_build", build).putLong("gezeigt", System.currentTimeMillis()).apply()
    }

    private fun abfragen(): Int? {
        val verbindung = (URL(ABFRAGE).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
        }
        try {
            if (verbindung.responseCode != 200) return null
            val text = verbindung.inputStream.bufferedReader().use { it.readText() }
            return buildNummer(text)
        } finally {
            verbindung.disconnect()
        }
    }

    /** {"build":297} → 297, null solange der Server keine APK hat */
    fun buildNummer(antwort: String): Int? =
        runCatching { JSONObject(antwort).optInt("build") }.getOrNull()?.takeIf { it > 0 }
}
