package de.gamingdoodz.familienzeit.aktualisierung

import android.content.Context
import android.os.Build
import de.gamingdoodz.familienzeit.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Hinweis „Neue Version verfügbar“ nur für Handys, auf denen die App als APK von Hand installiert wurde
 * (nicht aus Google Play, dort aktualisiert Play selbst). Fragt höchstens einmal am Tag bei GitHub nach,
 * welcher Build gerade als APK bereitliegt, und erinnert höchstens alle 3 Tage.
 */
object NeueVersion {
    /** Fester Link: zeigt immer auf die neueste signierte APK von main. */
    const val LINK = "https://github.com/gamingdoodz/familienzeit/releases/download/test/FamilienZeit.apk"
    private const val ABFRAGE = "https://api.github.com/repos/gamingdoodz/familienzeit/releases/tags/test"
    private const val TAG_MS = 24L * 60 * 60 * 1000
    private const val ERINNERN_MS = 3 * TAG_MS

    /** Als APK von Hand installiert? Play, adb (Emulator, Tests) und Debug-Versionen zählen nicht. */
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
        }.getOrNull() ?: return false
        return von != "com.android.vending"
    }

    /** Build-Nummer der neueren Version, wenn jetzt daran erinnert werden soll, sonst null. */
    suspend fun pruefen(context: Context): Int? {
        if (!alsApkInstalliert(context)) return null
        val speicher = context.getSharedPreferences("neue_version", Context.MODE_PRIVATE)
        val jetzt = System.currentTimeMillis()
        if (jetzt - speicher.getLong("gezeigt", 0) < ERINNERN_MS) return null
        var neueste = speicher.getInt("neueste", 0)
        if (jetzt - speicher.getLong("geprueft", 0) >= TAG_MS) {
            neueste = withContext(Dispatchers.IO) { runCatching { abfragen() }.getOrNull() } ?: return null
            speicher.edit().putLong("geprueft", jetzt).putInt("neueste", neueste).apply()
        }
        return neueste.takeIf { it > BuildConfig.VERSION_CODE }
    }

    /** Nach dem Anzeigen merken, damit der Hinweis nicht ständig kommt. */
    fun gezeigt(context: Context) {
        context.getSharedPreferences("neue_version", Context.MODE_PRIVATE)
            .edit().putLong("gezeigt", System.currentTimeMillis()).apply()
    }

    private fun abfragen(): Int? {
        val verbindung = (URL(ABFRAGE).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            if (verbindung.responseCode != 200) return null
            val text = verbindung.inputStream.bufferedReader().use { it.readText() }
            return buildNummer(JSONObject(text).optString("name"))
        } finally {
            verbindung.disconnect()
        }
    }

    /** „Testversion (Build 297)“ → 297 */
    fun buildNummer(titel: String): Int? = Regex("""Build (\d+)""").find(titel)?.groupValues?.get(1)?.toIntOrNull()
}
