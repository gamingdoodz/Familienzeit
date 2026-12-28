package de.gamingdoodz.familienzeit.konto

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.gamingdoodz.familienzeit.MainActivity
import kotlinx.coroutines.delay
import java.io.File

/**
 * Mehrere Familien auf einem Handy, zum Beispiel die eigene und die von Freunden.
 *
 * Jede Familie hat einen eigenen „Platz“ mit eigenem unsichtbarem Gerätekonto, eigener Datenbank und eigenen
 * Einstellungen für Abgleich, Fotos und Spiegelung. Platz 0 ist das Hauptkonto von früher (an seinen Dateien ändert
 * sich nichts, bestehende Nutzer verlieren nichts). Die Konten der weiteren Plätze sind aus dem Hauptkonto abgeleitet
 * ([Ableitung]), darum gilt ein Wiederherstellungscode für alle.
 *
 * Angezeigt wird immer eine Familie (die aktive). Erinnerungen und Hinweise kommen aus allen.
 * Wechseln startet die App kurz neu, damit alle Teile (Widgets, Spiegelung, Feiertage) sauber zur Familie passen.
 */
class Familien(private val context: Context) {
    private val speicher = context.getSharedPreferences("familien", Context.MODE_PRIVATE)
    private val konten = mutableMapOf<Int, Konto>()

    /** Das Hauptkonto (Platz 0). Gibt es immer. */
    val haupt: Konto = Konto(context, 0).also { konten[0] = it }

    /** Belegte Plätze, 0 immer zuerst. */
    var plaetze: List<Int> by mutableStateOf(ladePlaetze())
        private set

    /** Nach dem Wiederherstellen kamen weitere Familien dazu: App sollte neu starten. */
    var neustart by mutableStateOf(false)
        private set

    /** Die Familie, die diese App-Sitzung zeigt. Ändert sich nur durch [wechseln] (mit Neustart). */
    val aktiv: Int = startPlatz()

    /** Dieses Handy wurde auf einem anderen abgemeldet und hat alles vergessen: App startet neu (siehe App). */
    var abgemeldet by mutableStateOf(false)
        private set

    init {
        haupt.nachWiederherstellen = { weitereSuchen() }
        haupt.nachCodeNeu = { pw -> zugaengeErneuern(pw) }
        haupt.nachAbmeldung = {
            diesesHandyTrennen()
            haupt.hinweis = ABGEMELDET
            speicher.edit().putBoolean(ABGEMELDET_MERKEN, true).commit()
            abgemeldet = true
        }
        if (speicher.getBoolean(ABGEMELDET_MERKEN, false) && !haupt.willkommenErledigt) haupt.hinweis = ABGEMELDET
        if (haupt.willkommenErledigt) speicher.edit().remove(ABGEMELDET_MERKEN).apply()
        speicher.edit().putInt(AKTIV, aktiv).apply()
    }

    /** Nach einem neuen Wiederherstellungscode: abgeleitete Zugänge der weiteren Familien austauschen (der Server hat sie schon umgestellt). */
    private fun zugaengeErneuern(neuesPasswort: String) {
        for (nr in plaetze) if (nr != 0) {
            val (k, p) = Ableitung.zugang(neuesPasswort, nr)
            konto(nr).passwortErsetzen(k, p)
        }
    }

    fun konto(nr: Int): Konto = konten.getOrPut(nr) { Konto(context, nr, haupt) }

    val aktivesKonto: Konto get() = konto(aktiv)

    /** Gehört der Platz zu einer Familie, auch wenn das Konto dort gerade gesperrt ist oder noch auf die Bestätigung wartet? */
    private fun belegt(nr: Int): Boolean = konto(nr).let { it.hatFamilie || it.gesperrtIn != null || it.wartetAuf != null }

    /** Weitere Familien, deren Ersteller den Beitritt noch bestätigen muss. */
    val wartende: List<Konto> get() = plaetze.filter { it != aktiv }.map(::konto).filter { it.wartetAuf != null }

    /** Andere Plätze mit Familie (für Erinnerungen und Hinweise), auch gesperrte und wartende: die sehen nach, ob es weitergeht. */
    val andere: List<Int> get() = plaetze.filter { it != aktiv && belegt(it) }

    /** Mehr als eine Familie? Dann zeigt die App den Wechsel. */
    val mehrere: Boolean get() = plaetze.count { konto(it).hatFamilie } > 1

    /** Noch Platz für eine weitere Familie? */
    val weitereMoeglich: Boolean get() = (1..Ableitung.GROESSTER_PLATZ).any { it !in plaetze }

    data class Eintrag(val platz: Int, val name: String, val aktiv: Boolean, val rolle: Rolle?)

    /** Alle Familien zum Anzeigen, die aktive zuerst. */
    fun liste(): List<Eintrag> = plaetze.map(::konto).filter { it.hatFamilie }
        .map { Eintrag(it.platz, it.familienName.ifBlank { "Familie" }, it.platz == aktiv, it.rolle) }
        .sortedByDescending { it.aktiv }

    // ---------------- Weitere Familie ----------------

    /**
     * Neuen Platz vorbereiten (Gründen oder Beitreten folgt). Er zählt erst nach [aufnehmen].
     * Braucht das Hauptkonto (sonst gibt es nichts zum Ableiten), darum ohne Netz ein Fehler.
     */
    suspend fun neuerPlatz(): Konto {
        val nr = (1..Ableitung.GROESSTER_PLATZ).firstOrNull { it !in plaetze }
            ?: throw ServerFehler(400, "Mehr als ${Ableitung.GROESSTER_PLATZ + 1} Familien gehen nicht.")
        val pw = haupt.hauptPasswort() ?: throw ServerFehler(0, Server.KEINE_VERBINDUNG)
        val (k, p) = Ableitung.zugang(pw, nr)
        dateienLoeschen(nr)
        val neu = Konto(context, nr, haupt)
        neu.zugangSetzen(k, p, haupt.name)
        konten[nr] = neu
        return neu
    }

    /** Gründen oder Beitreten hat geklappt: Platz gehört jetzt dazu. */
    fun aufnehmen(nr: Int) {
        if (nr !in plaetze) plaetzeSpeichern(plaetze + nr)
    }

    /** Abgebrochen: Platz wieder freigeben (ein schon angelegtes, leeres Konto am Server löschen). */
    suspend fun verwerfen(nr: Int) {
        if (nr == 0 || nr in plaetze) return
        val k = konto(nr)
        if (!k.hatFamilie) runCatching { if (k.nutzerId != null) k.kontoLoeschen() }
        konten.remove(nr)
        dateienLoeschen(nr)
    }

    // ---------------- Wechseln ----------------

    /**
     * Zu einer anderen Familie wechseln: merken und die App neu starten. [extras] gehen an den neuen Start
     * (z. B. ein Termin aus einer Erinnerung), [hinweis] zeigt die App danach an.
     */
    fun wechseln(nr: Int, extras: Intent? = null, hinweis: String? = null, activity: Activity? = null) {
        speicher.edit().putInt(AKTIV, nr).commit()
        val i = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        extras?.extras?.let(i::putExtras)
        i.putExtra(MainActivity.GEWECHSELT, true)
        hinweis?.let { i.putExtra(MainActivity.HINWEIS, it) }
        (activity ?: context).startActivity(i)
        activity?.finishAffinity()
        Runtime.getRuntime().exit(0)
    }

    /**
     * Die aktive Familie ist weg (verlassen, entfernt, gelöscht): zu einer anderen wechseln, wenn es eine gibt.
     * Gibt true zurück, wenn gewechselt wird.
     */
    fun nachVerlust(activity: Activity?): Boolean {
        if (aktivesKonto.hatFamilie) return false
        val ziel = plaetze.firstOrNull { it != aktiv && konto(it).hatFamilie } ?: return false
        val hinweis = aktivesKonto.hinweis
        if (aktiv != 0 && !belegt(aktiv)) plaetzeSpeichern(plaetze - aktiv)
        wechseln(ziel, hinweis = hinweis, activity = activity)
        return true
    }

    // ---------------- Wiederherstellen, Name, Löschen ----------------

    /**
     * Nach dem Wiederherstellen: weitere Familien desselben Codes suchen. Der Server bremst Anmeldungen
     * (2 in 3 Sekunden), darum mit kleinen Pausen. Gibt die Zahl der gefundenen Familien zurück.
     */
    suspend fun weitereSuchen(): Int {
        val pw = haupt.hauptPasswort() ?: return 0
        var gefunden = 0
        for (nr in 1..Ableitung.GROESSTER_PLATZ) {
            if (nr in plaetze) continue
            val (k, p) = Ableitung.zugang(pw, nr)
            val probe = Konto(context, nr, haupt)
            dateienLoeschen(nr)
            probe.zugangSetzen(k, p, haupt.name)
            var ok = false
            for (versuch in 0..2) {
                delay(1_600)
                try {
                    ok = probe.nurAnmelden()
                    break
                } catch (e: ServerFehler) {
                    if (e.status != 429) break
                }
            }
            if (ok && (probe.hatFamilie || probe.gesperrtIn != null || probe.wartetAuf != null)) {
                runCatching { probe.mitgliederLaden() }
                konten[nr] = probe
                plaetzeSpeichern(plaetze + nr)
                gefunden++
            } else {
                dateienLoeschen(nr)
            }
        }
        if (gefunden > 0) neustart = true
        return gefunden
    }

    /** Eigener Name gilt in allen Familien. */
    suspend fun nameAendern(neu: String) {
        aktivesKonto.nameAendern(neu)
        for (nr in plaetze) if (nr != aktiv) runCatching { konto(nr).nameAendern(neu) }
    }

    /**
     * Konto und alle Daten löschen, in allen Familien. Zuerst die weiteren Konten, zuletzt das Hauptkonto
     * (danach ließen sich die weiteren nicht mehr finden). Gibt true zurück, wenn die App neu starten sollte.
     */
    suspend fun allesLoeschen(): Boolean {
        val weitere = plaetze.filter { it != 0 }
        for (nr in weitere) {
            konto(nr).kontoLoeschen()
            konten.remove(nr)
        }
        haupt.kontoLoeschen()
        if (weitere.isEmpty()) return false
        plaetzeSpeichern(listOf(0))
        speicher.edit().putInt(AKTIV, 0).commit()
        weitere.forEach(::dateienLoeschen)
        return true
    }

    /**
     * Wie [diesesHandyTrennen], vorher verschwindet das Handy (wenn Internet da ist) auch unter „Meine Geräte“.
     * Die Familie wechselt danach den Schlüssel, die anderen eigenen Handys melden sich still neu an.
     */
    suspend fun diesesHandyAbmelden(): Boolean {
        haupt.eigenesGeraetAbmelden()
        return diesesHandyTrennen()
    }

    /** Nur dieses Handy trennen (alle Familien), auf dem Server bleibt alles. True: weitere Familien waren da. */
    fun diesesHandyTrennen(): Boolean {
        val weitere = plaetze.filter { it != 0 }
        for (nr in weitere) {
            konto(nr).diesesHandyTrennen()
            konten.remove(nr)
        }
        haupt.diesesHandyTrennen()
        if (weitere.isEmpty()) return false
        plaetzeSpeichern(listOf(0))
        speicher.edit().putInt(AKTIV, 0).commit()
        weitere.forEach(::dateienLoeschen)
        return true
    }

    // ---------------- intern ----------------

    private fun ladePlaetze(): List<Int> {
        val roh = speicher.getString(PLAETZE, "0").orEmpty()
        val liste = roh.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 0..Ableitung.GROESSTER_PLATZ }
        return (listOf(0) + liste).distinct()
    }

    private fun plaetzeSpeichern(neu: List<Int>) {
        plaetze = (listOf(0) + neu).distinct()
        speicher.edit().putString(PLAETZE, plaetze.joinToString(",")).commit()
    }

    /**
     * Beim Start: weitere Plätze ohne Familie (verlassen, entfernt) aufräumen, dann die gemerkte Familie nehmen,
     * sonst die erste mit Familie, sonst das Hauptkonto.
     */
    private fun startPlatz(): Int {
        val leer = plaetze.filter { it != 0 && !belegt(it) }
        if (leer.isNotEmpty()) {
            plaetzeSpeichern(plaetze - leer.toSet())
            leer.forEach { konten.remove(it); dateienLoeschen(it) }
        }
        val gemerkt = speicher.getInt(AKTIV, 0)
        return when {
            gemerkt in plaetze && konto(gemerkt).hatFamilie -> gemerkt
            else -> plaetze.firstOrNull { konto(it).hatFamilie } ?: 0
        }
    }

    /** Alles eines weiteren Platzes vom Handy entfernen (nie Platz 0). */
    private fun dateienLoeschen(nr: Int) {
        if (nr == 0) return
        runCatching { context.deleteDatabase(name("familienzeit", nr) + ".db") }
        for (p in PREF_NAMEN) runCatching { context.deleteSharedPreferences(name(p, nr)) }
        for (o in ORDNER) runCatching { File(context.filesDir, name(o, nr)).deleteRecursively() }
    }

    companion object {
        private const val PLAETZE = "plaetze"
        private const val AKTIV = "aktiv"
        private const val ABGEMELDET_MERKEN = "abgemeldet"

        /** Alles, was pro Familie auf dem Handy liegt (Platz 0 ohne Zusatz, wie bisher). */
        private val PREF_NAMEN = listOf("konto", "kalender", "fotos", "spiegel")
        private val ORDNER = listOf("fotos", "sicherungen")

        /** Name einer Datei oder Einstellung für Platz [nr]: Platz 0 ohne Zusatz, sonst „name_nr“. */
        fun name(basis: String, nr: Int): String = if (nr == 0) basis else "${basis}_$nr"
    }
}
