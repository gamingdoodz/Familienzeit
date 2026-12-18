package de.gamingdoodz.familienzeit.ui.sprache

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Spracherkennung ganz auf dem Handy mit dem geladenen Sprachpaket (Vosk), für Handys ohne eigene
 * Erkennung. Hört übers Mikrofon zu, bis der Knopf gedrückt wird oder nach dem Sprechen kurz Ruhe ist.
 * Aufnahmen werden nicht gespeichert und verlassen das Handy nicht.
 */
class OfflineErkenner(private val modellOrdner: File, private val melder: Melder) {

    interface Melder {
        fun bereit()
        fun pegel(wert: Float)
        fun teil(text: String)
        fun ende()
        fun ergebnis(saetze: List<String>)
        fun fehler(code: Int)
    }

    @Volatile private var laeuft = false
    @Volatile private var fertigGesprochen = false
    private var faden: Thread? = null
    private val haupt = Handler(Looper.getMainLooper())

    fun starten() {
        laeuft = true
        fertigGesprochen = false
        faden = Thread({ arbeiten() }, "Spracherkennung").also { it.start() }
    }

    /** Fertig gesprochen: Rest auswerten. */
    fun stoppen() { fertigGesprochen = true }

    /** Ganz abbrechen, ohne Ergebnis. */
    fun abbrechen() { laeuft = false }

    private fun melde(block: Melder.() -> Unit) = haupt.post { if (laeuft) melder.block() }

    @SuppressLint("MissingPermission") // Erlaubnis prüft das Sprachblatt vorher
    private fun arbeiten() {
        val modell = try {
            LibVosk.setLogLevel(LogLevel.WARNINGS)
            modellCache(modellOrdner)
        } catch (_: Throwable) {
            melde { fehler(FEHLER_PAKET) }
            return
        }
        val rate = 16000
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val aufnahme = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, rate))
                .takeIf { it.state == AudioRecord.STATE_INITIALIZED }
        } catch (_: Throwable) { null }
        if (aufnahme == null) {
            melde { fehler(3) }
            return
        }
        var erkenner: Recognizer? = null
        try {
            erkenner = Recognizer(modell, rate.toFloat()).apply { setMaxAlternatives(3) }
            aufnahme.startRecording()
            melde { bereit() }
            val puffer = ShortArray(rate / 10) // 0,1 Sekunden
            val saetze = mutableListOf<String>()
            var gesprochen = false
            var stilleMs = 0
            var gesamtMs = 0
            while (laeuft && !fertigGesprochen) {
                val n = aufnahme.read(puffer, 0, puffer.size)
                if (n <= 0) continue
                gesamtMs += n * 1000 / rate
                val db = lautstaerke(puffer, n)
                melde { pegel(((db - 35f) / 40f).coerceIn(0f, 1f)) }
                if (db > 50f) { gesprochen = true; stilleMs = 0 } else stilleMs += n * 1000 / rate
                if (erkenner.acceptWaveForm(puffer, n)) {
                    besterText(erkenner.result).firstOrNull()?.let { saetze += it }
                } else {
                    val stueck = JSONObject(erkenner.partialResult).optString("partial")
                    val bisher = (saetze + stueck).filter { it.isNotBlank() }.joinToString(" ")
                    if (bisher.isNotBlank()) melde { teil(bisher) }
                }
                // Nach dem Sprechen 1,6 Sekunden Ruhe, zu Beginn höchstens 8 Sekunden warten, insgesamt höchstens 30
                if (gesprochen && stilleMs >= 1600) break
                if (!gesprochen && gesamtMs >= 8000) break
                if (gesamtMs >= 30000) break
            }
            runCatching { aufnahme.stop() }
            if (!laeuft) return
            melde { ende() }
            val letzte = besterText(erkenner.finalResult)
            val vorne = saetze.joinToString(" ")
            val moeglich = (if (letzte.isEmpty()) listOf("") else letzte)
                .map { listOf(vorne, it).filter { s -> s.isNotBlank() }.joinToString(" ") }
                .filter { it.isNotBlank() }
                .distinct()
                .map { vorbereiten(it) }
            melde { if (moeglich.isEmpty()) fehler(7) else ergebnis(moeglich) }
        } catch (_: Throwable) {
            melde { fehler(5) }
        } finally {
            runCatching { aufnahme.release() }
            runCatching { erkenner?.close() }
        }
    }

    companion object {
        /** Eigener Fehler: Sprachpaket lässt sich nicht öffnen. */
        const val FEHLER_PAKET = 100

        // Das Modell zu laden dauert ein, zwei Sekunden: einmal geladen bleibt es, solange die App läuft.
        private var modell: Model? = null
        private var modellPfad: String? = null

        @Synchronized
        private fun modellCache(ordner: File): Model {
            if (modellPfad != ordner.path || modell == null) {
                modell?.close()
                modell = Model(ordner.path)
                modellPfad = ordner.path
            }
            return modell!!
        }

        /** Sprachpaket entfernt: Speicher freigeben. */
        @Synchronized
        fun freigeben() {
            modell?.close()
            modell = null
            modellPfad = null
        }

        /** Lautstärke in dB (ungefähr 30 leise bis 80 laut). */
        fun lautstaerke(puffer: ShortArray, n: Int): Float {
            var summe = 0.0
            for (i in 0 until n) summe += puffer[i].toDouble() * puffer[i]
            val rms = sqrt(summe / n)
            return if (rms < 1) 0f else (20 * log10(rms)).toFloat()
        }

        /** Mögliche Sätze aus der Antwort von Vosk, wahrscheinlichster zuerst. */
        fun besterText(json: String): List<String> {
            val o = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
            val alt = o.optJSONArray("alternatives")
            if (alt != null) {
                return (0 until alt.length()).mapNotNull { alt.optJSONObject(it)?.optString("text")?.trim() }.filter { it.isNotBlank() }
            }
            return listOfNotNull(o.optString("text").trim().takeIf { it.isNotBlank() })
        }

        /** Vosk liefert alles klein: Satzanfang groß, damit es im Textfeld ordentlich aussieht. */
        fun vorbereiten(s: String): String = s.trim().replaceFirstChar { it.uppercase() }
    }
}
